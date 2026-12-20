package com.example.ui.events

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DraftParticipant
import com.example.data.EventRepository
import com.example.data.PlayerRepository
import com.example.data.local.EventEntity
import com.example.data.local.EventFixtureEntity
import com.example.data.local.EventParticipantEntity
import com.example.data.local.PlayerEntity
import com.example.data.local.PreferencesManager
import com.example.data.remote.CloudResult
import com.example.data.remote.SupabaseClient
import com.example.engine.RotationEngine
import com.example.model.DeuceRule
import com.example.model.EventStatus
import com.example.model.EventType
import com.example.model.Gender
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.PartnerMode
import com.example.model.PointsServeRule
import com.example.model.Sport
import com.example.model.StandingRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EventsHubViewModel(
    private val eventRepository: EventRepository
) : ViewModel() {

    val events: StateFlow<List<EventEntity>> = eventRepository.allEvents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun deleteEvent(eventId: Long) {
        viewModelScope.launch { eventRepository.deleteEvent(eventId) }
    }
}

data class EventSetupUiState(
    val title: String = "Friday Social",
    val sport: Sport = Sport.PADEL,
    val eventType: EventType = EventType.AMERICANO_INDIVIDUAL,
    val partnerMode: PartnerMode = PartnerMode.FIXED_PARTNER,
    val courtsCount: Int = 2,
    val groupCount: Int = 2,
    val advancePerGroup: Int = 2,
    val includeThirdPlace: Boolean = true,
    val byeCompensation: Boolean = true,
    val totalRounds: Int = 5,
    val matchMode: MatchMode = MatchMode.TOTAL_POINTS,
    val targetPoints: Int = 24,
    val targetGames: Int = 4,
    val deuceRule: DeuceRule = DeuceRule.GOLDEN_POINT,
    val pointsServeRule: PointsServeRule = PointsServeRule.EVERY_4,
    val draftParticipants: List<DraftParticipant> = defaultParticipants(EventType.AMERICANO_INDIVIDUAL, PartnerMode.FIXED_PARTNER),
    val errorMessage: String? = null,
    val isCreating: Boolean = false
)

private fun defaultParticipants(type: EventType, partnerMode: PartnerMode): List<DraftParticipant> {
    if (type.isIndividualRotation) {
        return listOf("Alex", "Ben", "Cara", "Dana", "Eli", "Fay", "Gabe", "Hana").mapIndexed { idx, n ->
            val g = if (idx % 2 == 0) Gender.MALE else Gender.FEMALE
            DraftParticipant(teamLabel = n, player1Name = n, player1Gender = g)
        }
    }
    return when (partnerMode) {
        PartnerMode.SINGLES -> listOf("Alex", "Ben", "Cara", "Dana").map {
            DraftParticipant(teamLabel = it, player1Name = it, player1Gender = Gender.UNSPECIFIED)
        }
        PartnerMode.FIXED_MIXED_PARTNER -> listOf(
            DraftParticipant("Alex / Mia", "Alex", "Mia", player1Gender = Gender.MALE, player2Gender = Gender.FEMALE),
            DraftParticipant("Ben / Zoe", "Ben", "Zoe", player1Gender = Gender.MALE, player2Gender = Gender.FEMALE),
            DraftParticipant("Leo / Eva", "Leo", "Eva", player1Gender = Gender.MALE, player2Gender = Gender.FEMALE),
            DraftParticipant("Sam / Lia", "Sam", "Lia", player1Gender = Gender.MALE, player2Gender = Gender.FEMALE)
        )
        PartnerMode.FIXED_PARTNER -> listOf(
            DraftParticipant("Alex / Ben", "Alex", "Ben"),
            DraftParticipant("Cara / Dana", "Cara", "Dana"),
            DraftParticipant("Eli / Fay", "Eli", "Fay"),
            DraftParticipant("Gabe / Hana", "Gabe", "Hana")
        )
    }
}

class EventSetupViewModel(
    private val eventRepository: EventRepository,
    playerRepository: PlayerRepository
) : ViewModel() {

    val savedPlayers: StateFlow<List<PlayerEntity>> = playerRepository.allPlayers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _uiState = MutableStateFlow(EventSetupUiState())
    val uiState: StateFlow<EventSetupUiState> = _uiState.asStateFlow()

    fun setTitle(t: String) = _uiState.update { it.copy(title = t, errorMessage = null) }
    fun setSport(s: Sport) = _uiState.update { it.copy(sport = s) }

    fun setEventType(type: EventType) = _uiState.update { state ->
        val pm = when {
            type.isIndividualRotation -> PartnerMode.FIXED_PARTNER
            type == EventType.AMERICANO_TEAM || type == EventType.MEXICANO_TEAM ->
                if (state.partnerMode == PartnerMode.SINGLES) PartnerMode.FIXED_PARTNER else state.partnerMode
            else -> state.partnerMode
        }
        val mode = if (type.isSocialRotation) MatchMode.TOTAL_POINTS else MatchMode.RACE_TO_GAMES
        state.copy(
            eventType = type,
            partnerMode = pm,
            matchMode = mode,
            draftParticipants = defaultParticipants(type, pm),
            errorMessage = null
        )
    }

    fun setPartnerMode(mode: PartnerMode) = _uiState.update { state ->
        state.copy(
            partnerMode = mode,
            draftParticipants = defaultParticipants(state.eventType, mode),
            errorMessage = null
        )
    }

    fun setCourtsCount(c: Int) = _uiState.update { it.copy(courtsCount = c.coerceIn(1, 6)) }
    fun setGroupCount(g: Int) = _uiState.update { it.copy(groupCount = g.coerceIn(2, 4)) }
    fun setAdvancePerGroup(a: Int) = _uiState.update { it.copy(advancePerGroup = a.coerceIn(1, 2)) }
    fun setIncludeThirdPlace(v: Boolean) = _uiState.update { it.copy(includeThirdPlace = v) }
    fun setByeCompensation(v: Boolean) = _uiState.update { it.copy(byeCompensation = v) }
    fun setTotalRounds(r: Int) = _uiState.update { it.copy(totalRounds = r.coerceIn(1, 15)) }
    fun setMatchMode(m: MatchMode) = _uiState.update { it.copy(matchMode = m) }
    fun setTargetPoints(p: Int) = _uiState.update { it.copy(targetPoints = p.coerceIn(4, 60)) }
    fun setTargetGames(g: Int) = _uiState.update { it.copy(targetGames = g.coerceIn(2, 16)) }
    fun setDeuceRule(d: DeuceRule) = _uiState.update { it.copy(deuceRule = d) }
    fun setPointsServeRule(r: PointsServeRule) = _uiState.update { it.copy(pointsServeRule = r) }

    fun addParticipant(p: DraftParticipant) {
        _uiState.update { it.copy(draftParticipants = it.draftParticipants + p, errorMessage = null) }
    }

    fun removeParticipant(index: Int) {
        _uiState.update { state ->
            state.copy(draftParticipants = state.draftParticipants.filterIndexed { i, _ -> i != index })
        }
    }

    fun shuffleParticipants() {
        _uiState.update { it.copy(draftParticipants = it.draftParticipants.shuffled()) }
    }

    fun autoPairMixedFromRoster(players: List<PlayerEntity>) {
        val males = players.filter { it.gender == Gender.MALE.name }.shuffled()
        val females = players.filter { it.gender == Gender.FEMALE.name }.shuffled()
        val count = minOf(males.size, females.size)
        if (count < 2) {
            _uiState.update { it.copy(errorMessage = "Add at least 2 Male and 2 Female players in the Players tab to auto-pair mixed teams.") }
            return
        }
        val pairs = (0 until count).map { i ->
            val m = males[i]; val f = females[i]
            DraftParticipant(
                teamLabel = "${m.displayName} / ${f.displayName}",
                player1Name = m.displayName,
                player2Name = f.displayName,
                player1Id = m.id,
                player2Id = f.id,
                player1Gender = Gender.MALE,
                player2Gender = Gender.FEMALE
            )
        }
        _uiState.update { it.copy(draftParticipants = pairs, errorMessage = null) }
    }

    fun createEvent(onCreated: (Long) -> Unit) {
        val state = _uiState.value
        val minCount = when {
            state.eventType.isIndividualRotation -> 4
            state.eventType == EventType.GROUPS_TO_KNOCKOUT -> state.groupCount * 2
            else -> 2
        }
        if (state.draftParticipants.size < minCount) {
            _uiState.update { it.copy(errorMessage = "Need at least $minCount entries for ${state.eventType.shortLabel}.") }
            return
        }
        if (!state.eventType.isIndividualRotation && state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER) {
            val invalid = state.draftParticipants.any { p ->
                val pair = setOf(p.player1Gender, p.player2Gender)
                !(Gender.MALE in pair && Gender.FEMALE in pair)
            }
            if (invalid) {
                _uiState.update { it.copy(errorMessage = "Mixed Partner mode requires 1 Male + 1 Female in every team.") }
                return
            }
        }
        if (state.isCreating) return
        _uiState.update { it.copy(isCreating = true, errorMessage = null) }

        val cfg = MatchConfig(
            sport = state.sport,
            isDoubles = state.eventType.isIndividualRotation || state.partnerMode != PartnerMode.SINGLES,
            isMixedDoubles = !state.eventType.isIndividualRotation && state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER,
            matchMode = state.matchMode,
            targetPoints = state.targetPoints,
            targetGames = state.targetGames,
            deuceRule = state.deuceRule,
            pointsServeRule = state.pointsServeRule,
            setsToWin = 1,
            gamesPerSet = 6
        )

        viewModelScope.launch {
            val id = eventRepository.createEvent(
                title = state.title,
                sport = state.sport,
                eventType = state.eventType,
                partnerMode = state.partnerMode,
                courtsCount = state.courtsCount,
                groupCount = state.groupCount,
                advancePerGroup = state.advancePerGroup,
                includeThirdPlace = state.includeThirdPlace,
                byeCompensation = state.byeCompensation,
                totalRounds = state.totalRounds,
                fixtureConfig = cfg,
                draftParticipants = state.draftParticipants
            )
            _uiState.update { it.copy(isCreating = false) }
            onCreated(id)
        }
    }
}

data class EventDetailUiState(
    val event: EventEntity? = null,
    val participants: List<EventParticipantEntity> = emptyList(),
    val fixtures: List<EventFixtureEntity> = emptyList(),
    val standings: List<StandingRow> = emptyList(),
    val groupStandings: Map<Int, List<StandingRow>> = emptyMap(),
    val cloudMessage: String? = null,
    val isPublishing: Boolean = false
)

class EventDetailViewModel(
    private val eventRepository: EventRepository,
    private val supabaseClient: SupabaseClient,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(EventDetailUiState())
    val uiState: StateFlow<EventDetailUiState> = _uiState.asStateFlow()

    private var observingId: Long = -1L

    fun load(eventId: Long) {
        if (observingId == eventId) return
        observingId = eventId
        viewModelScope.launch {
            combine(
                eventRepository.observeEvent(eventId),
                eventRepository.observeParticipants(eventId),
                eventRepository.observeFixtures(eventId)
            ) { event, participants, fixtures ->
                if (event == null) {
                    EventDetailUiState()
                } else {
                    val eventType = runCatching { EventType.valueOf(event.eventType) }
                        .getOrDefault(EventType.AMERICANO_INDIVIDUAL)
                    val groupFixtures = fixtures.filter { it.stage == "GROUP" }
                    val groupStandings = if (eventType == EventType.GROUPS_TO_KNOCKOUT) {
                        participants.groupBy { it.groupIndex ?: 0 }.mapValues { (_, members) ->
                            RotationEngine.computeLeaderboard(eventType, members, groupFixtures, false)
                        }
                    } else emptyMap()
                    val standings = RotationEngine.computeLeaderboard(
                        eventType = eventType,
                        participants = participants,
                        fixtures = if (eventType == EventType.GROUPS_TO_KNOCKOUT) groupFixtures else fixtures,
                        byeCompensation = event.byeCompensation
                    )
                    EventDetailUiState(
                        event = event,
                        participants = participants,
                        fixtures = fixtures,
                        standings = standings,
                        groupStandings = groupStandings
                    )
                }
            }.collect { combined ->
                _uiState.update { prev ->
                    combined.copy(cloudMessage = prev.cloudMessage, isPublishing = prev.isPublishing)
                }
            }
        }
    }

    fun clearCloudMessage() = _uiState.update { it.copy(cloudMessage = null) }

    fun recordQuickScore(fixtureId: Long, scoreA: Int, scoreB: Int) {
        viewModelScope.launch {
            eventRepository.recordFixtureResult(fixtureId, scoreA, scoreB)
            pushLiveIfActive()
        }
    }

    fun launchLiveMatch(fixtureId: Long, onReady: (Long) -> Unit) {
        viewModelScope.launch {
            val matchId = eventRepository.launchLiveMatchForFixture(fixtureId)
            if (matchId != null) onReady(matchId)
        }
    }

    fun generateNextRound() {
        val eventId = _uiState.value.event?.id ?: return
        viewModelScope.launch {
            eventRepository.generateNextRound(eventId)
            pushLiveIfActive()
        }
    }

    fun lockGroupsAndSeedKnockout() {
        val eventId = _uiState.value.event?.id ?: return
        viewModelScope.launch {
            eventRepository.lockGroupsAndSeedKnockout(eventId)
            pushLiveIfActive()
        }
    }

    fun finishEvent() {
        val eventId = _uiState.value.event?.id ?: return
        viewModelScope.launch {
            eventRepository.completeSocialEvent(eventId)
            pushLiveIfActive()
        }
    }

    fun deleteEvent(onDeleted: () -> Unit) {
        val eventId = _uiState.value.event?.id ?: return
        viewModelScope.launch {
            eventRepository.deleteEvent(eventId)
            onDeleted()
        }
    }

    fun goLiveAndPublish() {
        val event = _uiState.value.event ?: return
        viewModelScope.launch {
            if (!supabaseClient.isConfigured) {
                _uiState.update { it.copy(cloudMessage = "Add SUPABASE_URL & SUPABASE_ANON_KEY in AI Studio Secrets to go live.") }
                return@launch
            }
            val session = preferencesManager.cloudSession.first()
            if (!session.isSignedIn) {
                _uiState.update { it.copy(cloudMessage = "Sign in under Rules → Cloud Sync to host a live room.") }
                return@launch
            }
            _uiState.update { it.copy(isPublishing = true, cloudMessage = null) }
            val code = event.roomCode ?: supabaseClient.generateRoomCode().also {
                eventRepository.setEventRoomCode(event.id, it)
            }
            val snapshot = eventRepository.buildLiveRoomSnapshot(event.id)
            if (snapshot == null) {
                _uiState.update { it.copy(isPublishing = false, cloudMessage = "Could not build live snapshot.") }
                return@launch
            }
            when (val res = supabaseClient.publishLiveRoom(session, snapshot)) {
                is CloudResult.Success -> {
                    val url = supabaseClient.buildWebWatchUrl(code)
                    val msg = if (url != null) "Live! Room $code · Link ready to share" else "Live! Spectators can watch with code $code"
                    _uiState.update { it.copy(isPublishing = false, cloudMessage = msg) }
                }
                is CloudResult.Error -> {
                    _uiState.update { it.copy(isPublishing = false, cloudMessage = res.message) }
                }
            }
        }
    }

    private suspend fun pushLiveIfActive() {
        val event = _uiState.value.event ?: return
        if (event.roomCode.isNullOrBlank() || !supabaseClient.isConfigured) return
        val session = preferencesManager.cloudSession.first()
        if (!session.isSignedIn) return
        eventRepository.buildLiveRoomSnapshot(event.id)?.let { snap ->
            supabaseClient.publishLiveRoom(session, snap)
        }
    }
}
