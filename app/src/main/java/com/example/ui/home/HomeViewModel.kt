package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRepository
import com.example.data.local.MatchEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val activeMatch: MatchEntity? = null,
    val recentMatches: List<MatchEntity> = emptyList(),
    val totalCompletedCount: Int = 0,
    val tennisCount: Int = 0,
    val padelCount: Int = 0
)

class HomeViewModel(
    private val repository: MatchRepository
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        repository.activeMatch,
        repository.completedMatches
    ) { active, completed ->
        HomeUiState(
            activeMatch = active,
            recentMatches = completed.take(3),
            totalCompletedCount = completed.size,
            tennisCount = completed.count { it.sport == "TENNIS" },
            padelCount = completed.count { it.sport == "PADEL" }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun discardActiveMatch(matchId: Long) {
        viewModelScope.launch {
            repository.abandonMatch(matchId)
        }
    }
}
