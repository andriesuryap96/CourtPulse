package com.example.ui.spectator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.remote.CloudResult
import com.example.data.remote.SupabaseClient
import com.example.model.LiveRoomSnapshot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SpectatorUiState(
    val roomCode: String = "",
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val snapshot: LiveRoomSnapshot? = null,
    val errorMessage: String? = null,
    val isCloudConfigured: Boolean = true
)

class SpectatorViewModel(
    private val supabaseClient: SupabaseClient
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SpectatorUiState(isCloudConfigured = supabaseClient.isConfigured)
    )
    val uiState: StateFlow<SpectatorUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var currentCode: String = ""

    fun startWatching(rawCode: String) {
        val code = supabaseClient.sanitizeRoomCode(rawCode)
        if (code == currentCode && pollingJob?.isActive == true) return
        currentCode = code
        _uiState.value = SpectatorUiState(
            roomCode = code,
            isLoading = true,
            isCloudConfigured = supabaseClient.isConfigured
        )
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            while (isActive) {
                fetchOnce(isInitial = _uiState.value.snapshot == null)
                delay(4_000L)
            }
        }
    }

    fun refreshNow() {
        viewModelScope.launch {
            fetchOnce(isInitial = false)
        }
    }

    private suspend fun fetchOnce(isInitial: Boolean) {
        if (!supabaseClient.isConfigured) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isRefreshing = false,
                    isCloudConfigured = false,
                    errorMessage = "Online live viewing needs SUPABASE_URL and SUPABASE_ANON_KEY in AI Studio Secrets."
                )
            }
            return
        }
        _uiState.update {
            it.copy(isLoading = isInitial, isRefreshing = !isInitial)
        }
        when (val result = supabaseClient.fetchLiveRoom(currentCode)) {
            is CloudResult.Success -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        snapshot = result.value,
                        errorMessage = null
                    )
                }
            }
            is CloudResult.Error -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = result.message
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pollingJob?.cancel()
    }
}
