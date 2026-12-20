package com.example.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRepository
import com.example.data.local.MatchEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryFilter(val label: String) {
    ALL("All"),
    PADEL("Padel"),
    TENNIS("Tennis")
}

data class HistoryUiState(
    val matches: List<MatchEntity> = emptyList(),
    val filter: HistoryFilter = HistoryFilter.ALL,
    val searchQuery: String = "",
    val totalMatches: Int = 0,
    val totalMinutes: Long = 0L,
    val totalDraws: Int = 0
)

class HistoryViewModel(
    private val repository: MatchRepository
) : ViewModel() {

    private val _filter = MutableStateFlow(HistoryFilter.ALL)
    private val _query = MutableStateFlow("")

    val uiState: StateFlow<HistoryUiState> = combine(
        repository.completedMatches,
        _filter,
        _query
    ) { all, filter, query ->
        val filtered = all.filter { match ->
            val sportOk = when (filter) {
                HistoryFilter.ALL -> true
                HistoryFilter.PADEL -> match.sport == "PADEL"
                HistoryFilter.TENNIS -> match.sport == "TENNIS"
            }
            val q = query.trim().lowercase()
            val queryOk = q.isEmpty() ||
                match.teamAName.lowercase().contains(q) ||
                match.teamBName.lowercase().contains(q) ||
                match.formatBadge.lowercase().contains(q)
            sportOk && queryOk
        }
        HistoryUiState(
            matches = filtered,
            filter = filter,
            searchQuery = query,
            totalMatches = all.size,
            totalMinutes = all.sumOf { it.durationSeconds } / 60L,
            totalDraws = all.count { it.isDraw }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryUiState()
    )

    fun setFilter(filter: HistoryFilter) {
        _filter.value = filter
    }

    fun setSearchQuery(query: String) {
        _query.value = query
    }

    fun deleteMatch(matchId: Long) {
        viewModelScope.launch {
            repository.deleteMatch(matchId)
        }
    }
}
