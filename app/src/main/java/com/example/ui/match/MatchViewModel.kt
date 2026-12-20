package com.example.ui.match

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.EventRepository
import com.example.data.MatchRepository
import com.example.data.PlayerRepository
import com.example.data.local.MatchEntity
import com.example.data.local.PointEventEntity
import com.example.data.local.PreferencesManager
import com.example.data.remote.CloudResult
import com.example.data.remote.SupabaseClient
import com.example.data.toData
import com.example.engine.ScoringEngine
import com.example.model.LiveMatchDetail
import com.example.model.LiveRoomSnapshot
import com.example.model.MatchConfig
import com.example.model.MatchSnapshot
import com.example.model.StatTag
import com.example.model.TeamSide
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VoiceCue(
    val id: Long,
    val isFault: Boolean = false,
    val isDoubleFault: Boolean = false,
    val lastWinner: TeamSide? = null
)

data class LiveMatchUiState(
    val isLoading: Boolean = true,
    val matchEntity: MatchEntity? = null,
    val config: MatchConfig = MatchConfig(),
    val points: List<PointEventEntity> = emptyList(),
    val snapshot: MatchSnapshot = MatchSnapshot(),
    val serveAttempt: Int = 1,
    val isSidesSwapped: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val isTimerPaused: Boolean = false,
    val showQuickTags: Boolean = true,
    val lastPulseTeam: TeamSide? = null,
    val pulseTick: Int = 0,
    val voiceCue: VoiceCue? = null,
    val liveMessage: String? = null
) {
    val lastPoint: PointEventEntity?
        get() = points.lastOrNull()
}

class MatchViewModel(
    private val repository: MatchRepository,
    private val eventRepository: EventRepository,
    private val playerRepository: PlayerRepository,
    private val supabaseClient: SupabaseClient,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveMatchUiState())
    val uiState: StateFlow<LiveMatchUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var loadedMatchId: Long = -1L

    fun loadMatch(matchId: Long) {
        if (loadedMatchId == matchId && !_uiState.value.isLoading) return
        loadedMatchId = matchId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val loaded = repository.loadMatch(matchId)
            if (loaded != null) {
                _uiState.value = LiveMatchUiState(
                    isLoading = false,
                    matchEntity = loaded.entity,
                    config = loaded.config,
                    points = loaded.pointEntities,
                    snapshot = loaded.snapshot,
                    serveAttempt = 1,
                    elapsedSeconds = loaded.entity.durationSeconds,
                    isTimerPaused = loaded.snapshot.isMatchOver
                )
                startTimerIfNeeded()
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun startTimerIfNeeded() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                val current = _uiState.value
                if (!current.isTimerPaused && !current.snapshot.isMatchOver && current.matchEntity != null) {
                    _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1L) }
                }
            }
        }
    }

    fun toggleTimerPaused() {
        _uiState.update { it.copy(isTimerPaused = !it.isTimerPaused) }
    }

    fun toggleQuickTags() {
        _uiState.update { it.copy(showQuickTags = !it.showQuickTags) }
    }

    fun swapSides() {
        _uiState.update { it.copy(isSidesSwapped = !it.isSidesSwapped) }
    }

    fun toggleVoiceAnnouncements() {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        val updatedConfig = current.config.copy(voiceAnnouncements = !current.config.voiceAnnouncements)
        viewModelScope.launch {
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = updatedConfig,
                snapshot = current.snapshot,
                durationSeconds = current.elapsedSeconds
            )
            _uiState.update {
                it.copy(
                    matchEntity = savedMatch,
                    config = updatedConfig,
                    liveMessage = if (updatedConfig.voiceAnnouncements) "Voice calls ON" else "Voice calls OFF"
                )
            }
        }
    }

    fun clearLiveMessage() {
        _uiState.update { it.copy(liveMessage = null) }
    }

    fun goLiveMatch() {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        if (!supabaseClient.isConfigured) {
            _uiState.update { it.copy(liveMessage = "Add Supabase secrets first to broadcast live rooms.") }
            return
        }
        viewModelScope.launch {
            val session = preferencesManager.cloudSession.first()
            if (!session.isSignedIn) {
                _uiState.update { it.copy(liveMessage = "Sign in under Rules → Cloud Sync to broadcast live.") }
                return@launch
            }
            val roomCode = current.config.liveRoomCode ?: supabaseClient.generateRoomCode()
            val updatedConfig = current.config.copy(liveRoomCode = roomCode)
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = updatedConfig,
                snapshot = current.snapshot,
                durationSeconds = current.elapsedSeconds
            )
            _uiState.update { it.copy(matchEntity = savedMatch, config = updatedConfig) }
            when (val res = pushMatchLiveRoom(updatedConfig, current.snapshot, roomCode)) {
                is CloudResult.Success -> {
                    val webUrl = supabaseClient.buildWebWatchUrl(roomCode)
                    val msg = if (webUrl != null) "Live room $roomCode · $webUrl" else "Live room $roomCode is broadcasting!"
                    _uiState.update { it.copy(liveMessage = msg) }
                }
                is CloudResult.Error -> {
                    _uiState.update { it.copy(liveMessage = res.message) }
                }
            }
        }
    }

    private suspend fun pushMatchLiveRoom(
        config: MatchConfig,
        snapshot: MatchSnapshot,
        roomCode: String
    ): CloudResult<String> {
        val session = preferencesManager.cloudSession.first()
        if (!supabaseClient.isConfigured || !session.isSignedIn) {
            return CloudResult.Error("Not signed in")
        }
        val setsSummary = "${snapshot.setsWonA}-${snapshot.setsWonB}"
        val roomSnapshot = LiveRoomSnapshot(
            roomCode = roomCode,
            roomType = "MATCH",
            title = "${config.displayName(TeamSide.TEAM_A)} vs ${config.displayName(TeamSide.TEAM_B)}",
            subtitle = config.formatBadgeText(),
            sport = config.sport.name,
            partnerMode = if (config.isMixedDoubles) "Mixed Pairs" else if (config.isDoubles) "Doubles" else "Singles",
            status = if (snapshot.isMatchOver) "COMPLETED" else "LIVE",
            updatedAtMs = System.currentTimeMillis(),
            matchDetail = LiveMatchDetail(
                teamA = config.displayName(TeamSide.TEAM_A),
                teamB = config.displayName(TeamSide.TEAM_B),
                scoreA = snapshot.displayScoreA,
                scoreB = snapshot.displayScoreB,
                gamesA = snapshot.currentGamesA,
                gamesB = snapshot.currentGamesB,
                setsSummary = setsSummary,
                servingTeam = snapshot.servingTeam.name,
                serverName = if (config.isDoubles) config.playerName(snapshot.servingTeam, snapshot.servingPlayerIndex) else "",
                courtSide = snapshot.courtSide.name,
                statusBanner = snapshot.statusLine,
                progressText = snapshot.progressPillText,
                isMatchOver = snapshot.isMatchOver,
                isDraw = snapshot.isDraw,
                winnerName = snapshot.winnerTeam?.let { config.displayName(it) }
            )
        )
        return supabaseClient.publishLiveRoom(session, roomSnapshot)
    }

    private suspend fun syncCompletionSideEffects(
        matchId: Long,
        config: MatchConfig,
        snapshot: MatchSnapshot
    ) {
        // 1. Update linked tournament/event fixture if launched from an Event
        config.eventFixtureId?.let { fixtureId ->
            val scoreA: Int
            val scoreB: Int
            when {
                snapshot.isPointsOnlyMode -> {
                    scoreA = snapshot.rawPointsA
                    scoreB = snapshot.rawPointsB
                }
                config.matchMode.name == "SETS" && snapshot.setsWonA != snapshot.setsWonB -> {
                    scoreA = snapshot.setsWonA
                    scoreB = snapshot.setsWonB
                }
                snapshot.completedSets.isNotEmpty() && snapshot.currentGamesA == 0 && snapshot.currentGamesB == 0 -> {
                    val lastSet = snapshot.completedSets.last()
                    scoreA = lastSet.gamesA
                    scoreB = lastSet.gamesB
                }
                else -> {
                    scoreA = snapshot.currentGamesA
                    scoreB = snapshot.currentGamesB
                }
            }
            eventRepository.recordFixtureResult(
                fixtureId = fixtureId,
                scoreA = scoreA,
                scoreB = scoreB,
                linkedMatchId = matchId
            )
        }

        // 2. Update ELO ratings idempotently for any linked player profiles
        playerRepository.recordMatchResultForPlayers(
            matchId = matchId,
            config = config,
            winnerTeam = snapshot.winnerTeam,
            isDraw = snapshot.isDraw,
            isTournament = config.eventFixtureId != null
        )
    }

    fun scorePoint(winner: TeamSide, autoTag: StatTag = StatTag.NONE) {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        if (current.snapshot.isMatchOver) return

        val wasSecondServe = current.serveAttempt == 2
        val seq = current.points.size
        val srvTeam = current.snapshot.servingTeam
        val srvPlayer = current.snapshot.servingPlayerIndex
        val elapsed = current.elapsedSeconds

        viewModelScope.launch {
            val newId = repository.addPoint(
                matchId = entity.id,
                sequenceIndex = seq,
                winnerTeam = winner,
                serverTeam = srvTeam,
                serverPlayerIndex = srvPlayer,
                wasSecondServe = wasSecondServe,
                statTag = autoTag,
                elapsedMatchSeconds = elapsed
            )
            val newEntity = PointEventEntity(
                id = newId,
                matchId = entity.id,
                sequenceIndex = seq,
                winnerTeam = winner.name,
                serverTeam = srvTeam.name,
                serverPlayerIndex = srvPlayer,
                wasSecondServe = wasSecondServe,
                statTag = autoTag.name,
                timestampMs = System.currentTimeMillis(),
                elapsedMatchSeconds = elapsed
            )
            val updatedPoints = current.points + newEntity
            val updatedSnapshot = ScoringEngine.evaluate(current.config, updatedPoints.map { it.toData() })
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = current.config,
                snapshot = updatedSnapshot,
                durationSeconds = elapsed
            )
            val voiceCue = if (current.config.voiceAnnouncements) {
                VoiceCue(id = System.nanoTime(), lastWinner = winner)
            } else null

            _uiState.update {
                it.copy(
                    matchEntity = savedMatch,
                    points = updatedPoints,
                    snapshot = updatedSnapshot,
                    serveAttempt = 1,
                    isTimerPaused = updatedSnapshot.isMatchOver || it.isTimerPaused,
                    lastPulseTeam = winner,
                    pulseTick = it.pulseTick + 1,
                    voiceCue = voiceCue
                )
            }

            if (updatedSnapshot.isMatchOver) {
                syncCompletionSideEffects(entity.id, current.config, updatedSnapshot)
            }
            current.config.liveRoomCode?.let { code ->
                pushMatchLiveRoom(current.config, updatedSnapshot, code)
            }
        }
    }

    fun recordFault() {
        val current = _uiState.value
        if (current.snapshot.isMatchOver || current.matchEntity == null) return
        if (current.serveAttempt == 1) {
            _uiState.update {
                it.copy(
                    serveAttempt = 2,
                    voiceCue = if (current.config.voiceAnnouncements) {
                        VoiceCue(id = System.nanoTime(), isFault = true, isDoubleFault = false)
                    } else null
                )
            }
        } else {
            val receiver = current.snapshot.servingTeam.other
            if (current.config.voiceAnnouncements) {
                _uiState.update {
                    it.copy(voiceCue = VoiceCue(id = System.nanoTime(), isFault = true, isDoubleFault = true))
                }
            }
            scorePoint(winner = receiver, autoTag = StatTag.DOUBLE_FAULT)
        }
    }

    fun tagLastPoint(tag: StatTag) {
        val current = _uiState.value
        val last = current.lastPoint ?: return
        val entity = current.matchEntity ?: return
        val currentTag = runCatching { StatTag.valueOf(last.statTag) }.getOrDefault(StatTag.NONE)
        val newTag = if (currentTag == tag) StatTag.NONE else tag

        viewModelScope.launch {
            repository.updatePointTag(last.id, newTag)
            val updatedPoints = current.points.dropLast(1) + last.copy(statTag = newTag.name)
            val updatedSnapshot = ScoringEngine.evaluate(current.config, updatedPoints.map { it.toData() })
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = current.config,
                snapshot = updatedSnapshot,
                durationSeconds = current.elapsedSeconds
            )
            _uiState.update {
                it.copy(
                    matchEntity = savedMatch,
                    points = updatedPoints,
                    snapshot = updatedSnapshot
                )
            }
        }
    }

    fun undoLastPoint() {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        if (current.serveAttempt == 2) {
            _uiState.update { it.copy(serveAttempt = 1) }
            return
        }
        if (current.points.isEmpty()) return

        viewModelScope.launch {
            repository.undoLastPoint(entity.id)
            val updatedPoints = current.points.dropLast(1)
            val updatedSnapshot = ScoringEngine.evaluate(current.config, updatedPoints.map { it.toData() })
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = current.config,
                snapshot = updatedSnapshot,
                durationSeconds = current.elapsedSeconds,
                forceComplete = false
            )
            _uiState.update {
                it.copy(
                    matchEntity = savedMatch,
                    points = updatedPoints,
                    snapshot = updatedSnapshot,
                    serveAttempt = 1,
                    isTimerPaused = false
                )
            }
            current.config.liveRoomCode?.let { code ->
                pushMatchLiveRoom(current.config, updatedSnapshot, code)
            }
        }
    }

    fun switchInitialServer() {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        val c = current.config
        val updatedConfig = if (c.isDoubles) {
            when {
                c.initialServingTeam == TeamSide.TEAM_A && c.initialServerIndexA == 0 ->
                    c.copy(initialServingTeam = TeamSide.TEAM_B, initialServerIndexB = 0)
                c.initialServingTeam == TeamSide.TEAM_B && c.initialServerIndexB == 0 ->
                    c.copy(initialServingTeam = TeamSide.TEAM_A, initialServerIndexA = 1)
                c.initialServingTeam == TeamSide.TEAM_A && c.initialServerIndexA == 1 ->
                    c.copy(initialServingTeam = TeamSide.TEAM_B, initialServerIndexB = 1)
                else ->
                    c.copy(initialServingTeam = TeamSide.TEAM_A, initialServerIndexA = 0)
            }
        } else {
            c.copy(initialServingTeam = c.initialServingTeam.other)
        }
        viewModelScope.launch {
            val updatedSnapshot = ScoringEngine.evaluate(updatedConfig, current.points.map { it.toData() })
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = updatedConfig,
                snapshot = updatedSnapshot,
                durationSeconds = current.elapsedSeconds
            )
            _uiState.update {
                it.copy(
                    matchEntity = savedMatch,
                    config = updatedConfig,
                    snapshot = updatedSnapshot
                )
            }
        }
    }

    fun resetMatch() {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        viewModelScope.launch {
            repository.clearPoints(entity.id)
            val freshSnapshot = ScoringEngine.evaluate(current.config, emptyList())
            val savedMatch = repository.updateMatchSnapshot(
                entity = entity,
                config = current.config,
                snapshot = freshSnapshot,
                durationSeconds = 0L,
                forceComplete = false
            )
            _uiState.update {
                it.copy(
                    matchEntity = savedMatch,
                    points = emptyList(),
                    snapshot = freshSnapshot,
                    serveAttempt = 1,
                    elapsedSeconds = 0L,
                    isTimerPaused = false
                )
            }
        }
    }

    fun saveAndFinishEarly(onFinished: (Long) -> Unit) {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        viewModelScope.launch {
            val snap = current.snapshot
            val computedWinner = when {
                snap.isMatchOver -> snap.winnerTeam
                snap.stats.teamA.gamesWon != snap.stats.teamB.gamesWon ->
                    if (snap.stats.teamA.gamesWon > snap.stats.teamB.gamesWon) TeamSide.TEAM_A else TeamSide.TEAM_B
                snap.stats.teamA.totalPointsWon != snap.stats.teamB.totalPointsWon ->
                    if (snap.stats.teamA.totalPointsWon > snap.stats.teamB.totalPointsWon) TeamSide.TEAM_A else TeamSide.TEAM_B
                else -> null
            }
            val finalizedSnap = snap.copy(
                isMatchOver = true,
                isDraw = computedWinner == null,
                winnerTeam = computedWinner
            )
            repository.updateMatchSnapshot(
                entity = entity,
                config = current.config,
                snapshot = finalizedSnap,
                durationSeconds = current.elapsedSeconds,
                forceComplete = true
            )
            syncCompletionSideEffects(entity.id, current.config, finalizedSnap)
            current.config.liveRoomCode?.let { code ->
                pushMatchLiveRoom(current.config, finalizedSnap, code)
            }
            _uiState.update {
                it.copy(snapshot = finalizedSnap, isTimerPaused = true)
            }
            onFinished(entity.id)
        }
    }

    fun persistDuration() {
        val current = _uiState.value
        val entity = current.matchEntity ?: return
        viewModelScope.launch {
            repository.updateMatchSnapshot(
                entity = entity,
                config = current.config,
                snapshot = current.snapshot,
                durationSeconds = current.elapsedSeconds
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
