package com.example.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DeuceRule
import com.example.model.FinalSetRule
import com.example.model.MatchConfig
import com.example.model.MatchMode
import com.example.model.PointsServeRule
import com.example.model.RaceToCapRule
import com.example.model.RecreationalPresets
import com.example.model.Sport
import com.example.model.TeamSide
import com.example.model.TotalGamesTieRule
import com.example.model.TotalPointsTieRule
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    onBack: () -> Unit,
    onMatchCreated: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val config = state.config
    val accent = if (config.sport == Sport.TENNIS) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "MATCH SETUP",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 26.sp,
                        letterSpacing = 0.8.sp
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("setup_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    Box(modifier = Modifier.padding(end = 12.dp)) {
                        StatusPill(text = config.formatBadgeText(), accentColor = accent)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Button(
                        onClick = { viewModel.startMatch(onMatchCreated) },
                        enabled = !state.isCreating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .height(54.dp)
                            .testTag("start_match_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.isCreating) "STARTING..." else "START MATCH",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Sport & Format toggle
                item {
                    SetupCard {
                        SectionHeader("Sport & Side Size")
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SegmentOption(
                                label = "PADEL",
                                selected = config.sport == Sport.PADEL,
                                accent = MaterialTheme.colorScheme.secondary,
                                onClick = { viewModel.selectSport(Sport.PADEL) },
                                modifier = Modifier.weight(1f).testTag("sport_padel_chip")
                            )
                            SegmentOption(
                                label = "TENNIS",
                                selected = config.sport == Sport.TENNIS,
                                accent = MaterialTheme.colorScheme.primary,
                                onClick = { viewModel.selectSport(Sport.TENNIS) },
                                modifier = Modifier.weight(1f).testTag("sport_tennis_chip")
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SegmentOption(
                                label = "Doubles (2v2)",
                                selected = config.isDoubles,
                                accent = accent,
                                onClick = { viewModel.setDoubles(true) },
                                modifier = Modifier.weight(1f)
                            )
                            SegmentOption(
                                label = "Singles (1v1)",
                                selected = !config.isDoubles,
                                accent = accent,
                                onClick = { viewModel.setDoubles(false) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // One-tap presets
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Recreational Presets", modifier = Modifier.fillMaxWidth())
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(RecreationalPresets, key = { it.id }) { preset ->
                                val isSelected = state.selectedPresetId == preset.id
                                Surface(
                                    modifier = Modifier
                                        .clickable { viewModel.applyPreset(preset) }
                                        .testTag("setup_preset_${preset.id}"),
                                    color = if (isSelected) accent.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSelected) accent else MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = preset.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = preset.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Match Format Mode
                item {
                    SetupCard {
                        SectionHeader("Match Mode")
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MatchMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = config.matchMode == mode,
                                    onClick = { viewModel.setMatchMode(mode) },
                                    label = {
                                        Text(
                                            text = mode.shortLabel,
                                            maxLines = 1,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.18f),
                                        selectedLabelColor = accent
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = config.matchMode == mode,
                                        selectedBorderColor = accent
                                    ),
                                    modifier = Modifier.testTag("mode_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))

                        when (config.matchMode) {
                            MatchMode.SETS -> SetsModeConfig(config, accent, viewModel)
                            MatchMode.RACE_TO_GAMES -> RaceToGamesConfig(config, accent, viewModel)
                            MatchMode.TOTAL_GAMES -> TotalGamesConfig(config, accent, viewModel)
                            MatchMode.RACE_TO_POINTS -> RaceToPointsConfig(config, accent, viewModel)
                            MatchMode.TOTAL_POINTS -> TotalPointsConfig(config, accent, viewModel)
                        }
                    }
                }

                // Deuce Rule (for game-based modes) OR Serve Rotation (for points-only modes)
                if (config.matchMode.isGameBased) {
                    item {
                        SetupCard {
                            SectionHeader("Deuce & Golden Point Rule")
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Choose how many advantage cycles happen at 40–40 before a deciding sudden-death point.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DeuceRule.entries.forEach { rule ->
                                    val desc = when (rule) {
                                        DeuceRule.GOLDEN_POINT -> "No advantage — next point at 40–40 wins the game immediately"
                                        DeuceRule.ONE_DEUCE_GOLDEN -> "Play 1 advantage cycle; on the 2nd deuce, next point wins"
                                        DeuceRule.STAR_POINT -> "2026 FIP rule: 2 advantage cycles, then 3rd deuce is sudden death"
                                        DeuceRule.ADVANTAGE -> "Traditional unlimited deuces until a team wins by 2 points"
                                    }
                                    RuleChoiceRow(
                                        title = rule.label,
                                        subtitle = desc,
                                        selected = config.deuceRule == rule,
                                        accent = if (rule == DeuceRule.ADVANTAGE) accent else MaterialTheme.colorScheme.tertiary,
                                        onClick = { viewModel.setDeuceRule(rule) },
                                        modifier = Modifier.testTag("deuce_${rule.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        SetupCard {
                            SectionHeader("Point Serve Rotation")
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                PointsServeRule.entries.forEach { rule ->
                                    val desc = when (rule) {
                                        PointsServeRule.TIEBREAK_1_THEN_2 -> "First server serves 1 pt, then teams rotate every 2 pts"
                                        PointsServeRule.EVERY_2 -> "Rotate server after every 2 points played"
                                        PointsServeRule.EVERY_4 -> "Rotate server after every 4 points played (casual friendly)"
                                    }
                                    RuleChoiceRow(
                                        title = rule.label,
                                        subtitle = desc,
                                        selected = config.pointsServeRule == rule,
                                        accent = accent,
                                        onClick = { viewModel.setPointsServeRule(rule) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Team Names & First Server
                item {
                    SetupCard {
                        SectionHeader("Teams & First Server")
                        Spacer(modifier = Modifier.height(10.dp))
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            cursorColor = accent
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = config.teamAName,
                                onValueChange = viewModel::setTeamAName,
                                label = { Text("Team A") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f).testTag("team_a_name_input")
                            )
                            OutlinedTextField(
                                value = config.teamBName,
                                onValueChange = viewModel::setTeamBName,
                                label = { Text("Team B") },
                                singleLine = true,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f).testTag("team_b_name_input")
                            )
                        }
                        if (config.isDoubles) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = config.teamAPlayer1,
                                    onValueChange = viewModel::setTeamAPlayer1,
                                    label = { Text("A1 Name") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = config.teamBPlayer1,
                                    onValueChange = viewModel::setTeamBPlayer1,
                                    label = { Text("B1 Name") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = config.teamAPlayer2,
                                    onValueChange = viewModel::setTeamAPlayer2,
                                    label = { Text("A2 Name") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = config.teamBPlayer2,
                                    onValueChange = viewModel::setTeamBPlayer2,
                                    label = { Text("B2 Name") },
                                    singleLine = true,
                                    colors = fieldColors,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "FIRST SERVER",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SegmentOption(
                                label = config.displayName(TeamSide.TEAM_A),
                                selected = config.initialServingTeam == TeamSide.TEAM_A,
                                accent = MaterialTheme.colorScheme.primary,
                                onClick = { viewModel.setInitialServingTeam(TeamSide.TEAM_A) },
                                modifier = Modifier.weight(1f)
                            )
                            SegmentOption(
                                label = config.displayName(TeamSide.TEAM_B),
                                selected = config.initialServingTeam == TeamSide.TEAM_B,
                                accent = MaterialTheme.colorScheme.secondary,
                                onClick = { viewModel.setInitialServingTeam(TeamSide.TEAM_B) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (config.isDoubles) {
                            Spacer(modifier = Modifier.height(8.dp))
                            val srvTeam = config.initialServingTeam
                            val currentIdx = if (srvTeam == TeamSide.TEAM_A) config.initialServerIndexA else config.initialServerIndexB
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SegmentOption(
                                    label = config.playerName(srvTeam, 0),
                                    selected = currentIdx == 0,
                                    accent = accent,
                                    onClick = {
                                        if (srvTeam == TeamSide.TEAM_A) viewModel.setInitialServerIndexA(0)
                                        else viewModel.setInitialServerIndexB(0)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                SegmentOption(
                                    label = config.playerName(srvTeam, 1),
                                    selected = currentIdx == 1,
                                    accent = accent,
                                    onClick = {
                                        if (srvTeam == TeamSide.TEAM_A) viewModel.setInitialServerIndexA(1)
                                        else viewModel.setInitialServerIndexB(1)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Live options
                item {
                    SetupCard {
                        SectionHeader("Courtside Preferences")
                        Spacer(modifier = Modifier.height(6.dp))
                        PreferenceToggleRow(
                            title = "Keep screen awake",
                            subtitle = "Prevent phone from dimming during live play",
                            checked = config.keepScreenOn,
                            onCheckedChange = viewModel::setKeepScreenOn
                        )
                        PreferenceToggleRow(
                            title = "Haptic tap feedback",
                            subtitle = "Crisp vibration pulse on every scored point",
                            checked = config.hapticsEnabled,
                            onCheckedChange = viewModel::setHapticsEnabled
                        )
                        PreferenceToggleRow(
                            title = "Changeover alerts",
                            subtitle = "Highlight when to switch court ends",
                            checked = config.changeoverAlerts,
                            onCheckedChange = viewModel::setChangeoverAlerts
                        )
                        PreferenceToggleRow(
                            title = "Voice score announcements",
                            subtitle = "Speak points, faults, and deciding points offline",
                            checked = config.voiceAnnouncements,
                            onCheckedChange = viewModel::setVoiceAnnouncements
                        )
                        if (config.isDoubles) {
                            PreferenceToggleRow(
                                title = "Mixed doubles rule",
                                subtitle = "Show same-gender receiver cue on Golden / Star Points",
                                checked = config.isMixedDoubles,
                                onCheckedChange = viewModel::setMixedDoubles
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetsModeConfig(config: MatchConfig, accent: Color, viewModel: SetupViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("MATCH LENGTH", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(1 to "1 Set", 2 to "Best of 3", 3 to "Best of 5").forEach { (sets, label) ->
                SegmentOption(
                    label = label,
                    selected = config.setsToWin == sets,
                    accent = accent,
                    onClick = { viewModel.setSetsToWin(sets) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text("GAMES PER SET", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(4 to "4 Games (Fast)", 6 to "6 Games (Standard)").forEach { (g, label) ->
                SegmentOption(
                    label = label,
                    selected = config.gamesPerSet == g,
                    accent = accent,
                    onClick = { viewModel.setGamesPerSet(g) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Text("FINAL SET RULE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            FinalSetRule.entries.forEach { rule ->
                SegmentOption(
                    label = rule.shortLabel,
                    selected = config.finalSetRule == rule,
                    accent = accent,
                    onClick = { viewModel.setFinalSetRule(rule) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RaceToGamesConfig(config: MatchConfig, accent: Color, viewModel: SetupViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberStepperWithChips(
            label = "FIRST TEAM TO GAMES",
            value = config.targetGames,
            quickValues = listOf(3, 4, 5, 6, 8),
            min = 2,
            max = 16,
            accent = accent,
            onValueChange = viewModel::setTargetGames
        )
        Text("IF TIED AT END", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            RaceToCapRule.entries.forEach { rule ->
                val text = when (rule) {
                    RaceToCapRule.TIEBREAK_AT_MINUS_ONE -> "Tiebreak at ${config.targetGames - 1}–${config.targetGames - 1}"
                    RaceToCapRule.TIEBREAK_AT_TARGET -> "Tiebreak at ${config.targetGames}–${config.targetGames}"
                    RaceToCapRule.WIN_BY_2 -> "Play out (must win by 2 games)"
                }
                RuleChoiceRow(
                    title = text,
                    subtitle = rule.shortLabel,
                    selected = config.raceToCapRule == rule,
                    accent = accent,
                    onClick = { viewModel.setRaceToCapRule(rule) }
                )
            }
        }
    }
}

@Composable
private fun TotalGamesConfig(config: MatchConfig, accent: Color, viewModel: SetupViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberStepperWithChips(
            label = "COMBINED GAMES PLAYED",
            value = config.targetGames,
            quickValues = listOf(4, 6, 8, 10, 12),
            min = 2,
            max = 16,
            accent = accent,
            onValueChange = viewModel::setTargetGames
        )
        Text("WHEN TIED AT ${config.targetGames} GAMES TOTAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TotalGamesTieRule.entries.forEach { rule ->
                SegmentOption(
                    label = rule.label,
                    selected = config.totalGamesTieRule == rule,
                    accent = accent,
                    onClick = { viewModel.setTotalGamesTieRule(rule) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun RaceToPointsConfig(config: MatchConfig, accent: Color, viewModel: SetupViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberStepperWithChips(
            label = "FIRST TEAM TO POINTS",
            value = config.targetPoints,
            quickValues = listOf(7, 10, 11, 15, 21),
            min = 4,
            max = 50,
            accent = accent,
            onValueChange = viewModel::setTargetPoints
        )
        Text("WIN MARGIN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SegmentOption(
                label = "Win by 2",
                selected = config.pointsWinByTwo,
                accent = accent,
                onClick = { viewModel.setPointsWinByTwo(true) },
                modifier = Modifier.weight(1f)
            )
            SegmentOption(
                label = "Sudden Death",
                selected = !config.pointsWinByTwo,
                accent = MaterialTheme.colorScheme.tertiary,
                onClick = { viewModel.setPointsWinByTwo(false) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TotalPointsConfig(config: MatchConfig, accent: Color, viewModel: SetupViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NumberStepperWithChips(
            label = "COMBINED POINTS PLAYED",
            value = config.targetPoints,
            quickValues = listOf(12, 16, 20, 24, 32),
            min = 4,
            max = 60,
            accent = accent,
            onValueChange = viewModel::setTargetPoints
        )
        Text("IF TIED AT ${config.targetPoints} POINTS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TotalPointsTieRule.entries.forEach { rule ->
                SegmentOption(
                    label = rule.label,
                    selected = config.totalPointsTieRule == rule,
                    accent = accent,
                    onClick = { viewModel.setTotalPointsTieRule(rule) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun NumberStepperWithChips(
    label: String,
    value: Int,
    quickValues: List<Int>,
    min: Int,
    max: Int,
    accent: Color,
    onValueChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    IconButton(onClick = { onValueChange((value - 1).coerceAtLeast(min)) }) {
                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                    }
                }
                Text(
                    text = "$value",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    IconButton(onClick = { onValueChange((value + 1).coerceAtMost(max)) }) {
                        Icon(Icons.Default.Add, contentDescription = "Increase")
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            quickValues.forEach { presetVal ->
                SegmentOption(
                    label = "$presetVal",
                    selected = value == presetVal,
                    accent = accent,
                    onClick = { onValueChange(presetVal) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SetupCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SegmentOption(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(onClick = onClick),
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun RuleChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (selected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) accent else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PreferenceToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}
