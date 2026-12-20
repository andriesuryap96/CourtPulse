package com.example.ui.events

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DraftParticipant
import com.example.model.DeuceRule
import com.example.model.EventType
import com.example.model.Gender
import com.example.model.MatchMode
import com.example.model.PartnerMode
import com.example.model.PointsServeRule
import com.example.model.Sport
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventSetupScreen(
    viewModel: EventSetupViewModel,
    onBack: () -> Unit,
    onEventCreated: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val savedPlayers by viewModel.savedPlayers.collectAsStateWithLifecycle()

    var newName1 by remember { mutableStateOf("") }
    var newName2 by remember { mutableStateOf("") }
    var newGender1 by remember { mutableStateOf(Gender.MALE) }
    var newGender2 by remember { mutableStateOf(Gender.FEMALE) }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "NEW EVENT",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 26.sp
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = { viewModel.createEvent(onEventCreated) },
                        enabled = !state.isCreating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .height(54.dp)
                            .testTag("launch_event_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CREATE & GENERATE DRAW",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 21.sp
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    EventSectionCard {
                        SectionHeader("Event Info & Sport")
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = state.title,
                            onValueChange = viewModel::setTitle,
                            label = { Text("Event Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Sport.entries.forEach { sport ->
                                val selected = state.sport == sport
                                val accent = if (sport == Sport.TENNIS) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .clickable { viewModel.setSport(sport) },
                                    color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = sport.displayName.uppercase(),
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    EventSectionCard {
                        SectionHeader("Format")
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EventType.entries.forEach { type ->
                                val selected = state.eventType == type
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.setEventType(type) },
                                    label = { Text(type.shortLabel, fontWeight = FontWeight.SemiBold) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                        selectedLabelColor = MaterialTheme.colorScheme.primary
                                    )
                                )
                            }
                        }

                        if (!state.eventType.isIndividualRotation) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "PARTNER CATEGORY",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PartnerMode.entries.forEach { pm ->
                                    if (state.eventType.isSocialRotation && pm == PartnerMode.SINGLES) return@forEach
                                    val selected = state.partnerMode == pm
                                    val accent = if (pm == PartnerMode.FIXED_MIXED_PARTNER) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .clickable { viewModel.setPartnerMode(pm) },
                                        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                            Text(
                                                text = pm.shortLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    EventSectionCard {
                        SectionHeader("Courts & Match Rules")
                        Spacer(modifier = Modifier.height(10.dp))
                        MiniStepper("Courts Available", state.courtsCount, 1, 6, viewModel::setCourtsCount)
                        if (state.eventType.isSocialRotation) {
                            MiniStepper("Target Rounds", state.totalRounds, 1, 15, viewModel::setTotalRounds)
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Bye Compensation", style = MaterialTheme.typography.titleSmall)
                                    Text("Award average pts for resting rounds", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = state.byeCompensation, onCheckedChange = viewModel::setByeCompensation)
                            }
                        }
                        if (state.eventType == EventType.GROUPS_TO_KNOCKOUT) {
                            MiniStepper("Groups", state.groupCount, 2, 4, viewModel::setGroupCount)
                            MiniStepper("Advance per Group", state.advancePerGroup, 1, 2, viewModel::setAdvancePerGroup)
                        }
                        if (state.eventType == EventType.KNOCKOUT || state.eventType == EventType.GROUPS_TO_KNOCKOUT) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Include 3rd-Place Playoff", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = state.includeThirdPlace, onCheckedChange = viewModel::setIncludeThirdPlace)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("SCORING PER MATCH", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                MatchMode.TOTAL_POINTS to "Total Pts",
                                MatchMode.RACE_TO_POINTS to "Race Pts",
                                MatchMode.TOTAL_GAMES to "Total Games",
                                MatchMode.RACE_TO_GAMES to "Race Games"
                            ).forEach { (mode, lbl) ->
                                FilterChip(
                                    selected = state.matchMode == mode,
                                    onClick = { viewModel.setMatchMode(mode) },
                                    label = { Text(lbl) }
                                )
                            }
                        }
                        if (state.matchMode.isPointsOnly) {
                            MiniStepper("Target Points", state.targetPoints, 4, 60, viewModel::setTargetPoints)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                PointsServeRule.entries.forEach { sr ->
                                    FilterChip(
                                        selected = state.pointsServeRule == sr,
                                        onClick = { viewModel.setPointsServeRule(sr) },
                                        label = { Text(sr.shortLabel) }
                                    )
                                }
                            }
                        } else {
                            MiniStepper("Target Games", state.targetGames, 2, 12, viewModel::setTargetGames)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DeuceRule.entries.forEach { dr ->
                                    FilterChip(
                                        selected = state.deuceRule == dr,
                                        onClick = { viewModel.setDeuceRule(dr) },
                                        label = { Text(dr.shortLabel) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Participants list
                item {
                    EventSectionCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader("Entries (${state.draftParticipants.size})")
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (!state.eventType.isIndividualRotation && state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER && savedPlayers.size >= 4) {
                                    TextButton(onClick = { viewModel.autoPairMixedFromRoster(savedPlayers) }) {
                                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Auto-Pair")
                                    }
                                }
                                IconButton(onClick = viewModel::shuffleParticipants) {
                                    Icon(Icons.Default.Shuffle, contentDescription = "Shuffle seeds")
                                }
                            }
                        }

                        if (!state.eventType.isIndividualRotation && state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER) {
                            StatusPill(
                                text = "MIXED: 1 MALE + 1 FEMALE REQUIRED PER PAIR",
                                accentColor = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.draftParticipants.forEachIndexed { idx, p ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = "#${idx + 1}",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Column {
                                                Text(p.teamLabel, style = MaterialTheme.typography.titleSmall)
                                                if (!state.eventType.isIndividualRotation && state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER) {
                                                    Text(
                                                        text = "${p.player1Name} (${p.player1Gender.shortCode}) + ${p.player2Name} (${p.player2Gender.shortCode})",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                        IconButton(onClick = { viewModel.removeParticipant(idx) }) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        val isPairEntry = !state.eventType.isIndividualRotation && state.partnerMode != PartnerMode.SINGLES
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = newName1,
                                onValueChange = { newName1 = it },
                                label = { Text(if (isPairEntry) "Player 1" else "Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (isPairEntry) {
                                OutlinedTextField(
                                    value = newName2,
                                    onValueChange = { newName2 = it },
                                    label = { Text("Player 2") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val a = newName1.trim()
                                val b = newName2.trim()
                                if (a.isNotBlank() && (!isPairEntry || b.isNotBlank())) {
                                    viewModel.addParticipant(
                                        DraftParticipant(
                                            teamLabel = if (isPairEntry) "$a / $b" else a,
                                            player1Name = a,
                                            player2Name = if (isPairEntry) b else "",
                                            player1Gender = if (state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER) newGender1 else Gender.UNSPECIFIED,
                                            player2Gender = if (state.partnerMode == PartnerMode.FIXED_MIXED_PARTNER) newGender2 else Gender.UNSPECIFIED
                                        )
                                    )
                                    newName1 = ""
                                    newName2 = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPairEntry) "Add Pair" else "Add Player")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventSectionCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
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
private fun MiniStepper(label: String, value: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onChange((value - 1).coerceAtLeast(min)) }) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease $label")
            }
            Text(
                text = "$value",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(onClick = { onChange((value + 1).coerceAtMost(max)) }) {
                Icon(Icons.Default.Add, contentDescription = "Increase $label")
            }
        }
    }
}
