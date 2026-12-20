package com.example.ui.summary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.LoadedMatch
import com.example.data.MatchRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SummaryUiState(
    val isLoading: Boolean = true,
    val loadedMatch: LoadedMatch? = null
)

class SummaryViewModel(
    private val repository: MatchRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SummaryUiState())
    val uiState: StateFlow<SummaryUiState> = _uiState.asStateFlow()

    fun load(matchId: Long) {
        viewModelScope.launch {
            _uiState.value = SummaryUiState(isLoading = true)
            val match = repository.loadMatch(matchId)
            _uiState.value = SummaryUiState(isLoading = false, loadedMatch = match)
        }
    }

    fun deleteMatch(matchId: Long, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteMatch(matchId)
            onDeleted()
        }
    }
}
