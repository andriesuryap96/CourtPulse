package com.example.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MatchRepository
import com.example.model.DeuceRule
import com.example.model.FinalSetRule
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.MatchPreset
import com.example.model.PointsServeRule
import com.example.model.RaceToCapRule
import com.example.model.RecreationalPresets
import com.example.model.Sport
import com.example.model.TeamSide
import com.example.model.TotalGamesTieRule
import com.example.model.TotalPointsTieRule
import com.example.data.local.PreferencesManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupUiState(
    val config: MatchConfig = MatchConfig(),
    val selectedPresetId: String? = "race_4",
    val isCreating: Boolean = false
)

class SetupViewModel(
    private val repository: MatchRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SetupUiState())
    val uiState: StateFlow<SetupUiState> = _uiState.asStateFlow()

    fun initialize(sport: Sport, presetId: String?) {
        val base = MatchConfig(
            sport = sport,
            isDoubles = if (sport == Sport.PADEL) true else false,
            teamAName = if (sport == Sport.PADEL) "Team A" else "Player A",
            teamBName = if (sport == Sport.PADEL) "Team B" else "Player B",
            deuceRule = if (sport == Sport.PADEL) DeuceRule.ONE_DEUCE_GOLDEN else DeuceRule.ADVANTAGE
        )
        val matched = presetId?.let { id -> RecreationalPresets.find { it.id == id } }
        val finalConfig = matched?.apply?.invoke(base) ?: base
        _uiState.value = SetupUiState(
            config = finalConfig,
            selectedPresetId = matched?.id
        )
        viewModelScope.launch {
            val defaultVoice = preferencesManager.voiceDefaultEnabled.first()
            _uiState.update { it.copy(config = it.config.copy(voiceAnnouncements = defaultVoice)) }
        }
    }

    fun initializeFromConfig(config: MatchConfig) {
        _uiState.value = SetupUiState(
            config = config,
            selectedPresetId = null
        )
    }

    fun selectSport(sport: Sport) {
        _uiState.update { state ->
            val current = state.config
            val isDoubles = if (sport == Sport.PADEL) true else current.isDoubles
            state.copy(
                config = current.copy(
                    sport = sport,
                    isDoubles = isDoubles,
                    teamAName = if (current.teamAName == "Team A" || current.teamAName == "Player A") {
                        if (isDoubles) "Team A" else "Player A"
                    } else current.teamAName,
                    teamBName = if (current.teamBName == "Team B" || current.teamBName == "Player B") {
                        if (isDoubles) "Team B" else "Player B"
                    } else current.teamBName
                )
            )
        }
    }

    fun setDoubles(isDoubles: Boolean) {
        _uiState.update { state ->
            val c = state.config
            state.copy(
                config = c.copy(
                    isDoubles = isDoubles,
                    teamAName = if (c.teamAName == "Team A" || c.teamAName == "Player A") {
                        if (isDoubles) "Team A" else "Player A"
                    } else c.teamAName,
                    teamBName = if (c.teamBName == "Team B" || c.teamBName == "Player B") {
                        if (isDoubles) "Team B" else "Player B"
                    } else c.teamBName
                )
            )
        }
    }

    fun applyPreset(preset: MatchPreset) {
        _uiState.update { state ->
            state.copy(
                config = preset.apply(state.config),
                selectedPresetId = preset.id
            )
        }
    }

    fun setMatchMode(mode: MatchMode) = updateConfig { it.copy(matchMode = mode) }
    fun setSetsToWin(setsToWin: Int) = updateConfig { it.copy(setsToWin = setsToWin) }
    fun setGamesPerSet(games: Int) = updateConfig { it.copy(gamesPerSet = games) }
    fun setTargetGames(games: Int) = updateConfig { it.copy(targetGames = games.coerceIn(2, 16)) }
    fun setRaceToCapRule(rule: RaceToCapRule) = updateConfig { it.copy(raceToCapRule = rule) }
    fun setTotalGamesTieRule(rule: TotalGamesTieRule) = updateConfig { it.copy(totalGamesTieRule = rule) }
    fun setTargetPoints(pts: Int) = updateConfig { it.copy(targetPoints = pts.coerceIn(4, 60)) }
    fun setPointsWinByTwo(winByTwo: Boolean) = updateConfig { it.copy(pointsWinByTwo = winByTwo) }
    fun setTotalPointsTieRule(rule: TotalPointsTieRule) = updateConfig { it.copy(totalPointsTieRule = rule) }
    fun setPointsServeRule(rule: PointsServeRule) = updateConfig { it.copy(pointsServeRule = rule) }
    fun setDeuceRule(rule: DeuceRule) = updateConfig { it.copy(deuceRule = rule) }
    fun setFinalSetRule(rule: FinalSetRule) = updateConfig { it.copy(finalSetRule = rule) }
    fun setTiebreakPoints(pts: Int) = updateConfig { it.copy(tiebreakPoints = pts) }
    fun setInitialServingTeam(team: TeamSide) = updateConfig { it.copy(initialServingTeam = team) }
    fun setInitialServerIndexA(idx: Int) = updateConfig { it.copy(initialServerIndexA = idx) }
    fun setInitialServerIndexB(idx: Int) = updateConfig { it.copy(initialServerIndexB = idx) }
    fun setTeamAName(name: String) = updateConfig(clearPreset = false) { it.copy(teamAName = name) }
    fun setTeamBName(name: String) = updateConfig(clearPreset = false) { it.copy(teamBName = name) }
    fun setTeamAPlayer1(name: String) = updateConfig(clearPreset = false) { it.copy(teamAPlayer1 = name) }
    fun setTeamAPlayer2(name: String) = updateConfig(clearPreset = false) { it.copy(teamAPlayer2 = name) }
    fun setTeamBPlayer1(name: String) = updateConfig(clearPreset = false) { it.copy(teamBPlayer1 = name) }
    fun setTeamBPlayer2(name: String) = updateConfig(clearPreset = false) { it.copy(teamBPlayer2 = name) }
    fun setKeepScreenOn(enabled: Boolean) = updateConfig(clearPreset = false) { it.copy(keepScreenOn = enabled) }
    fun setHapticsEnabled(enabled: Boolean) = updateConfig(clearPreset = false) { it.copy(hapticsEnabled = enabled) }
    fun setChangeoverAlerts(enabled: Boolean) = updateConfig(clearPreset = false) { it.copy(changeoverAlerts = enabled) }
    fun setMixedDoubles(enabled: Boolean) = updateConfig(clearPreset = false) { it.copy(isMixedDoubles = enabled) }
    fun setVoiceAnnouncements(enabled: Boolean) = updateConfig(clearPreset = false) { it.copy(voiceAnnouncements = enabled) }

    private fun updateConfig(clearPreset: Boolean = true, transform: (MatchConfig) -> MatchConfig) {
        _uiState.update { state ->
            state.copy(
                config = transform(state.config),
                selectedPresetId = if (clearPreset) null else state.selectedPresetId
            )
        }
    }

    fun startMatch(onCreated: (Long) -> Unit) {
        val current = _uiState.value
        if (current.isCreating) return
        _uiState.update { it.copy(isCreating = true) }
        viewModelScope.launch {
            val cleaned = current.config.let { c ->
                c.copy(
                    teamAName = c.teamAName.trim().ifBlank { if (c.isDoubles) "Team A" else "Player A" },
                    teamBName = c.teamBName.trim().ifBlank { if (c.isDoubles) "Team B" else "Player B" },
                    teamAPlayer1 = c.teamAPlayer1.trim().ifBlank { c.teamAName.ifBlank { "Player A1" } },
                    teamAPlayer2 = c.teamAPlayer2.trim().ifBlank { "Player A2" },
                    teamBPlayer1 = c.teamBPlayer1.trim().ifBlank { c.teamBName.ifBlank { "Player B1" } },
                    teamBPlayer2 = c.teamBPlayer2.trim().ifBlank { "Player B2" }
                )
            }
            val id = repository.createMatch(cleaned)
            _uiState.update { it.copy(isCreating = false) }
            onCreated(id)
        }
    }
}
