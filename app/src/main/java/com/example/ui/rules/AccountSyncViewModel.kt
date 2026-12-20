package com.example.ui.rules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRepository
import com.example.data.PlayerRepository
import com.example.data.local.CloudSession
import com.example.data.local.PreferencesManager
import com.example.data.remote.CloudResult
import com.example.data.remote.SupabaseClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountSyncUiState(
    val isConfigured: Boolean = false,
    val hasWebViewerUrl: Boolean = false,
    val session: CloudSession = CloudSession(),
    val voiceDefaultEnabled: Boolean = false,
    val isBusy: Boolean = false,
    val statusMessage: String? = null
)

class AccountSyncViewModel(
    private val supabaseClient: SupabaseClient,
    private val preferencesManager: PreferencesManager,
    private val playerRepository: PlayerRepository,
    private val matchRepository: MatchRepository
) : ViewModel() {

    private val localBusy = MutableStateFlow(false)
    private val localMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<AccountSyncUiState> = combine(
        preferencesManager.cloudSession,
        preferencesManager.voiceDefaultEnabled,
        localBusy,
        localMessage
    ) { session, voiceDefault, busy, message ->
        AccountSyncUiState(
            isConfigured = supabaseClient.isConfigured,
            hasWebViewerUrl = supabaseClient.hasWebViewerUrl,
            session = session,
            voiceDefaultEnabled = voiceDefault,
            isBusy = busy,
            statusMessage = message
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AccountSyncUiState(
            isConfigured = supabaseClient.isConfigured,
            hasWebViewerUrl = supabaseClient.hasWebViewerUrl
        )
    )

    fun setVoiceDefault(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setVoiceDefault(enabled)
        }
    }

    fun signIn(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            localMessage.value = "Enter a valid email and password (min 6 chars)."
            return
        }
        viewModelScope.launch {
            localBusy.value = true
            localMessage.value = null
            when (val res = supabaseClient.signIn(email, password)) {
                is CloudResult.Success -> {
                    preferencesManager.saveSession(res.value)
                    localMessage.value = "Signed in as ${res.value.email}"
                }
                is CloudResult.Error -> localMessage.value = res.message
            }
            localBusy.value = false
        }
    }

    fun signUp(email: String, password: String) {
        if (email.isBlank() || password.length < 6) {
            localMessage.value = "Enter a valid email and password (min 6 chars)."
            return
        }
        viewModelScope.launch {
            localBusy.value = true
            localMessage.value = null
            when (val res = supabaseClient.signUp(email, password)) {
                is CloudResult.Success -> {
                    preferencesManager.saveSession(res.value)
                    localMessage.value = "Organizer account created & signed in."
                }
                is CloudResult.Error -> localMessage.value = res.message
            }
            localBusy.value = false
        }
    }

    fun signOut() {
        viewModelScope.launch {
            preferencesManager.clearSession()
            localMessage.value = "Signed out. Local offline data is still safe on device."
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val session = preferencesManager.cloudSession.first()
            if (!session.isSignedIn) {
                localMessage.value = "Sign in first to sync to Supabase."
                return@launch
            }
            localBusy.value = true
            var syncedPlayers = 0
            var syncedMatches = 0
            var lastError: String? = null

            val players = playerRepository.getAllPlayers()
            players.forEach { p ->
                when (val res = supabaseClient.syncPlayerProfile(
                    session = session,
                    localId = p.id,
                    displayName = p.displayName,
                    gender = p.gender,
                    eloTennis = p.eloTennis,
                    eloPadel = p.eloPadel,
                    matchesPlayed = p.matchesPlayed,
                    wins = p.wins,
                    losses = p.losses,
                    draws = p.draws
                )) {
                    is CloudResult.Success -> syncedPlayers++
                    is CloudResult.Error -> lastError = res.message
                }
            }

            val matches = matchRepository.completedMatches.first()
            matches.forEach { m ->
                when (val res = supabaseClient.syncMatchRecord(
                    session = session,
                    localId = m.id,
                    sport = m.sport,
                    teamAName = m.teamAName,
                    teamBName = m.teamBName,
                    winnerTeam = m.winnerTeam,
                    isDraw = m.isDraw,
                    finalScoreSummary = m.finalScoreSummary,
                    formatBadge = m.formatBadge,
                    durationSeconds = m.durationSeconds
                )) {
                    is CloudResult.Success -> syncedMatches++
                    is CloudResult.Error -> lastError = res.message
                }
            }

            val now = System.currentTimeMillis()
            if (lastError == null) {
                preferencesManager.updateLastSync(now)
                localMessage.value = "Synced $syncedPlayers players & $syncedMatches matches."
            } else {
                localMessage.value = "Synced $syncedPlayers players, $syncedMatches matches. Issue: $lastError"
            }
            localBusy.value = false
        }
    }

    fun clearMessage() {
        localMessage.update { null }
    }
}
