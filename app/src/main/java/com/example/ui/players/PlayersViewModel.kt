package com.example.ui.players

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRepository
import com.example.data.PlayerRepository
import com.example.data.local.PlayerEntity
import com.example.data.local.RatingHistoryEntity
import com.example.engine.EloRatingEngine
import com.example.model.Gender
import com.example.model.HeadToHeadSummary
import com.example.model.Sport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlayersUiState(
    val players: List<PlayerEntity> = emptyList(),
    val selectedPlayerAId: Long? = null,
    val selectedPlayerBId: Long? = null,
    val headToHead: HeadToHeadSummary? = null,
    val expandedPlayerId: Long? = null,
    val expandedHistory: List<RatingHistoryEntity> = emptyList(),
    val sportFilter: Sport? = null,
    val message: String? = null
)

class PlayersViewModel(
    private val playerRepository: PlayerRepository,
    private val matchRepository: MatchRepository
) : ViewModel() {

    private val localState = MutableStateFlow(
        LocalSelection(null, null, null, emptyList(), null, null)
    )

    private data class LocalSelection(
        val selectedA: Long?,
        val selectedB: Long?,
        val expandedId: Long?,
        val expandedHistory: List<RatingHistoryEntity>,
        val sportFilter: Sport?,
        val message: String?
    )

    val uiState: StateFlow<PlayersUiState> = combine(
        playerRepository.allPlayers,
        matchRepository.completedMatches,
        localState
    ) { players, completedMatches, sel ->
        val filteredPlayers = when (sel.sportFilter) {
            null -> players
            Sport.PADEL -> players.sortedByDescending { it.eloPadel }
            Sport.TENNIS -> players.sortedByDescending { it.eloTennis }
        }
        val effectiveA = sel.selectedA?.takeIf { id -> players.any { it.id == id } } ?: players.getOrNull(0)?.id
        val effectiveB = sel.selectedB?.takeIf { id -> players.any { it.id == id && it.id != effectiveA } }
            ?: players.firstOrNull { it.id != effectiveA }?.id

        val h2h = if (effectiveA != null && effectiveB != null && effectiveA != effectiveB) {
            val pA = players.find { it.id == effectiveA }
            val pB = players.find { it.id == effectiveB }
            if (pA != null && pB != null) {
                val decodedMatches = completedMatches.map { entity ->
                    entity to matchRepository.decodeConfig(entity.configJson)
                }
                EloRatingEngine.computeHeadToHead(
                    playerAId = pA.id,
                    playerAName = pA.displayName,
                    playerBId = pB.id,
                    playerBName = pB.displayName,
                    matches = decodedMatches
                )
            } else null
        } else null

        PlayersUiState(
            players = filteredPlayers,
            selectedPlayerAId = effectiveA,
            selectedPlayerBId = effectiveB,
            headToHead = h2h,
            expandedPlayerId = sel.expandedId,
            expandedHistory = sel.expandedHistory,
            sportFilter = sel.sportFilter,
            message = sel.message
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayersUiState())

    fun addPlayer(
        name: String,
        nickname: String,
        gender: Gender,
        preferredSport: Sport
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            playerRepository.addPlayer(name, nickname, gender, preferredSport)
            localState.update { it.copy(message = "Added ${name.trim()} to roster") }
        }
    }

    fun deletePlayer(id: Long) {
        viewModelScope.launch {
            playerRepository.deletePlayer(id)
            localState.update {
                it.copy(
                    expandedId = if (it.expandedId == id) null else it.expandedId,
                    message = "Player removed"
                )
            }
        }
    }

    fun selectPlayerA(id: Long) {
        localState.update { it.copy(selectedA = id) }
    }

    fun selectPlayerB(id: Long) {
        localState.update { it.copy(selectedB = id) }
    }

    fun setSportFilter(sport: Sport?) {
        localState.update { it.copy(sportFilter = sport) }
    }

    fun toggleExpandPlayer(id: Long) {
        val currentExpanded = localState.value.expandedId
        if (currentExpanded == id) {
            localState.update { it.copy(expandedId = null, expandedHistory = emptyList()) }
            return
        }
        localState.update { it.copy(expandedId = id, expandedHistory = emptyList()) }
        viewModelScope.launch {
            playerRepository.observeRatingHistory(id).collect { history ->
                if (localState.value.expandedId == id) {
                    localState.update { it.copy(expandedHistory = history.take(6)) }
                }
            }
        }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
