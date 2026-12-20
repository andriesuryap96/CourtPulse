package com.example.ui.events

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.EventFixtureEntity
import com.example.data.remote.SupabaseClient
import com.example.engine.RotationEngine
import com.example.engine.TournamentEngine
import com.example.model.EventStage
import com.example.model.EventStatus
import com.example.model.EventType
import com.example.model.FixtureStatus
import com.example.model.StandingRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.util.ExportRenderer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailScreen(
    viewModel: EventDetailViewModel,
    supabaseClient: SupabaseClient,
    onBack: () -> Unit,
    onLaunchLiveMatch: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val event = state.event
    val eventType = event?.let { runCatching { EventType.valueOf(it.eventType) }.getOrNull() }
    val showBracketTab = eventType == EventType.KNOCKOUT || eventType == EventType.GROUPS_TO_KNOCKOUT

    val tabs = remember(showBracketTab) {
        if (showBracketTab) listOf("Matches", "Standings", "Bracket")
        else listOf("Courts", "Standings")
    }
    var selectedTab by remember { mutableIntStateOf(0) }
    var quickScoreFixture by remember { mutableStateOf<EventFixtureEntity?>(null) }

    LaunchedEffect(state.cloudMessage) {
        state.cloudMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearCloudMessage()
        }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = event?.title?.uppercase() ?: "EVENT",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        event?.let {
                            Text(
                                text = buildString {
                                    append(eventType?.shortLabel ?: it.eventType)
                                    if (!it.roomCode.isNullOrBlank()) append(" · LIVE: ${it.roomCode}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (!it.roomCode.isNullOrBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    event?.let { ev ->
                        IconButton(
                            onClick = { viewModel.goLiveAndPublish() },
                            modifier = Modifier.testTag("event_go_live_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.LiveTv,
                                contentDescription = "Go Live & Publish",
                                tint = if (!ev.roomCode.isNullOrBlank()) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onBackground
                            )
                        }
                        IconButton(
                            onClick = {
                                if (showBracketTab && selectedTab == 2) {
                                    ExportRenderer.shareBracketPng(
                                        context = context,
                                        title = ev.title,
                                        subtitle = eventType?.label.orEmpty(),
                                        fixtures = state.fixtures,
                                        roomCode = ev.roomCode
                                    )
                                } else {
                                    ExportRenderer.shareStandingsPng(
                                        context = context,
                                        title = ev.title,
                                        subtitle = eventType?.label.orEmpty(),
                                        standings = state.standings,
                                        isSocialPoints = eventType?.isSocialRotation == true,
                                        roomCode = ev.roomCode
                                    )
                                }
                            },
                            modifier = Modifier.testTag("export_png_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Image,
                                contentDescription = "Export PNG Graphic",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!ev.roomCode.isNullOrBlank()) {
                            IconButton(onClick = {
                                val url = supabaseClient.buildWebWatchUrl(ev.roomCode)
                                val text = buildString {
                                    appendLine("Follow ${ev.title} live on CourtPulse!")
                                    appendLine("Room Code: ${ev.roomCode}")
                                    if (url != null) appendLine("Web Link: $url")
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, text.trim())
                                        },
                                        "Share Live Event"
                                    )
                                )
                            }) {
                                Icon(Icons.Default.Share, contentDescription = "Share Live Code")
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TabRow(
                selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.coerceIn(0, tabs.lastIndex)]),
                        color = MaterialTheme.colorScheme.primary
                    )
                },
                modifier = Modifier.widthIn(max = 680.dp)
            ) {
                tabs.forEachIndexed { idx, title ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(title, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            if (event == null || eventType == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading event...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                when (selectedTab) {
                    0 -> CourtsAndMatchesTab(
                        eventType = eventType,
                        currentRound = event.currentRound,
                        totalRounds = event.totalRounds,
                        status = event.status,
                        fixtures = state.fixtures,
                        participants = state.participants,
                        onScoreLive = { fix -> viewModel.launchLiveMatch(fix.id, onLaunchLiveMatch) },
                        onQuickScore = { fix -> quickScoreFixture = fix },
                        onGenerateNextRound = viewModel::generateNextRound,
                        onLockGroups = viewModel::lockGroupsAndSeedKnockout,
                        onFinishEvent = viewModel::finishEvent
                    )
                    1 -> StandingsTab(
                        eventType = eventType,
                        standings = state.standings,
                        groupStandings = state.groupStandings
                    )
                    2 -> BracketTab(
                        fixtures = state.fixtures,
                        onScoreLive = { fix -> viewModel.launchLiveMatch(fix.id, onLaunchLiveMatch) },
                        onQuickScore = { fix -> quickScoreFixture = fix }
                    )
                }
            }
        }
    }

    quickScoreFixture?.let { fix ->
        QuickScoreDialog(
            fixture = fix,
            onDismiss = { quickScoreFixture = null },
            onSave = { a, b ->
                viewModel.recordQuickScore(fix.id, a, b)
                quickScoreFixture = null
            }
        )
    }
}

@Composable
private fun CourtsAndMatchesTab(
    eventType: EventType,
    currentRound: Int,
    totalRounds: Int,
    status: String,
    fixtures: List<EventFixtureEntity>,
    participants: List<com.example.data.local.EventParticipantEntity>,
    onScoreLive: (EventFixtureEntity) -> Unit,
    onQuickScore: (EventFixtureEntity) -> Unit,
    onGenerateNextRound: () -> Unit,
    onLockGroups: () -> Unit,
    onFinishEvent: () -> Unit
) {
    val grouped = fixtures.groupBy {
        if (it.stage == EventStage.GROUP.name && it.groupIndex != null) {
            "${TournamentEngine.groupName(it.groupIndex)} · Round ${it.roundNumber}"
        } else if (it.stage in listOf("QF", "SF", "FINAL", "THIRD_PLACE")) {
            runCatching { EventStage.valueOf(it.stage).label }.getOrDefault(it.stage)
        } else {
            "Round ${it.roundNumber}"
        }
    }

    val currentRoundFixes = fixtures.filter { it.roundNumber == currentRound && it.stage == EventStage.ROUND.name }
    val allCurrentComplete = currentRoundFixes.isNotEmpty() && currentRoundFixes.all { it.status == FixtureStatus.COMPLETED.name }
    val activeIdsThisRound = currentRoundFixes.flatMap {
        RotationEngine.parseIdList(it.sideAParticipantIdsJson) + RotationEngine.parseIdList(it.sideBParticipantIdsJson)
    }.toSet()
    val restingThisRound = if (eventType.isSocialRotation) {
        participants.filterNot { it.id in activeIdsThisRound }
    } else emptyList()

    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (restingThisRound.isNotEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Resting / Bye (R$currentRound)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                        Text(
                            text = restingThisRound.joinToString(", ") { if (eventType.isIndividualRotation) it.player1Name else it.teamLabel },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        if (eventType.isSocialRotation && status != EventStatus.COMPLETED.name && allCurrentComplete) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onGenerateNextRound,
                        modifier = Modifier.weight(1.3f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Next Round (${currentRound + 1})", fontWeight = FontWeight.Bold)
                    }
                    if (currentRound >= totalRounds) {
                        OutlinedButton(
                            onClick = onFinishEvent,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Finish")
                        }
                    }
                }
            }
        }

        if (eventType == EventType.GROUPS_TO_KNOCKOUT && fixtures.none { it.stage in listOf("QF", "SF", "FINAL") }) {
            val groupFixes = fixtures.filter { it.stage == EventStage.GROUP.name }
            val allGroupsDone = groupFixes.isNotEmpty() && groupFixes.all { it.status == FixtureStatus.COMPLETED.name }
            item {
                Button(
                    onClick = onLockGroups,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (allGroupsDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = if (allGroupsDone) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (allGroupsDone) "Seed Knockout Bracket" else "Lock Groups & Seed Bracket Now", fontWeight = FontWeight.Bold)
                }
            }
        }

        grouped.forEach { (header, groupFixes) ->
            item { SectionHeader(header, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) }
            items(groupFixes, key = { it.id }) { fix ->
                FixtureCourtCard(
                    fixture = fix,
                    onScoreLive = { onScoreLive(fix) },
                    onQuickScore = { onQuickScore(fix) }
                )
            }
        }
    }
}

@Composable
private fun FixtureCourtCard(
    fixture: EventFixtureEntity,
    onScoreLive: () -> Unit,
    onQuickScore: () -> Unit
) {
    val isDone = fixture.status == FixtureStatus.COMPLETED.name
    val isTbd = fixture.sideALabel == "TBD" || fixture.sideBLabel == "TBD" || fixture.sideALabel == "BYE" || fixture.sideBLabel == "BYE"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isDone) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = "COURT ${fixture.courtNumber}",
                    accentColor = MaterialTheme.colorScheme.secondary
                )
                StatusPill(
                    text = if (isDone) "FINAL" else if (fixture.status == FixtureStatus.LIVE.name) "LIVE" else "READY",
                    accentColor = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    showDot = fixture.status == FixtureStatus.LIVE.name
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = fixture.sideALabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (fixture.winnerSide == "TEAM_A") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = fixture.scoreA?.toString() ?: "—",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = if (fixture.winnerSide == "TEAM_A") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = fixture.sideBLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (fixture.winnerSide == "TEAM_B") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = fixture.scoreB?.toString() ?: "—",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = if (fixture.winnerSide == "TEAM_B") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                )
            }

            if (!isTbd) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onQuickScore,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isDone) "Edit" else "Quick Score")
                    }
                    Button(
                        onClick = onScoreLive,
                        modifier = Modifier.weight(1.2f).height(44.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isDone) "View Match" else "Score Live")
                    }
                }
            }
        }
    }
}

@Composable
private fun StandingsTab(
    eventType: EventType,
    standings: List<StandingRow>,
    groupStandings: Map<Int, List<StandingRow>>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (groupStandings.isNotEmpty()) {
            groupStandings.entries.sortedBy { it.key }.forEach { (gIdx, rows) ->
                item { SectionHeader(TournamentEngine.groupName(gIdx)) }
                item { StandingsTableCard(rows = rows, isSocialPoints = false) }
            }
        } else {
            item {
                StandingsTableCard(
                    rows = standings,
                    isSocialPoints = eventType.isSocialRotation
                )
            }
        }
    }
}

@Composable
private fun StandingsTableCard(rows: List<StandingRow>, isSocialPoints: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)) {
                Text("#", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(28.dp))
                Text("PLAYER / TEAM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text("W-D-L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(56.dp))
                Text("DIFF", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(44.dp))
                Text(if (isSocialPoints) "PTS" else "TB", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(42.dp))
            }
            rows.forEach { row ->
                val rankColor = when (row.rank) {
                    1 -> MaterialTheme.colorScheme.primary
                    2 -> MaterialTheme.colorScheme.secondary
                    3 -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${row.rank}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = rankColor,
                            modifier = Modifier.width(28.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(row.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (row.bonusComp > 0) {
                                Text("+${row.bonusComp} bye comp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        Text("${row.wins}-${row.draws}-${row.losses}", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, modifier = Modifier.width(56.dp))
                        val diffText = if (row.diff > 0) "+${row.diff}" else "${row.diff}"
                        Text(diffText, fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, modifier = Modifier.width(44.dp))
                        Text(
                            text = "${if (isSocialPoints) row.totalScore else row.tablePoints}",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            color = rankColor,
                            modifier = Modifier.width(42.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BracketTab(
    fixtures: List<EventFixtureEntity>,
    onScoreLive: (EventFixtureEntity) -> Unit,
    onQuickScore: (EventFixtureEntity) -> Unit
) {
    val koFixes = fixtures.filter { it.stage in listOf("QF", "SF", "FINAL", "THIRD_PLACE") }
    if (koFixes.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Lock groups to generate the Knockout Bracket.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val rounds = koFixes.filter { it.stage != "THIRD_PLACE" }.groupBy { it.roundNumber }.toSortedMap()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .horizontalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        rounds.entries.forEach { (_, colFixes) ->
            val stageName = colFixes.firstOrNull()?.stage?.let {
                runCatching { EventStage.valueOf(it).label.uppercase() }.getOrDefault(it)
            }.orEmpty()
            Column(
                modifier = Modifier.width(230.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SectionHeader(stageName)
                colFixes.sortedBy { it.bracketSlot }.forEach { fix ->
                    BracketNodeCard(fix, onQuickScore = { onQuickScore(fix) }, onScoreLive = { onScoreLive(fix) })
                }
            }
        }
        koFixes.find { it.stage == "THIRD_PLACE" }?.let { third ->
            Column(modifier = Modifier.width(230.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SectionHeader("3RD PLACE")
                BracketNodeCard(third, onQuickScore = { onQuickScore(third) }, onScoreLive = { onScoreLive(third) })
            }
        }
    }
}

@Composable
private fun BracketNodeCard(
    fix: EventFixtureEntity,
    onQuickScore: () -> Unit,
    onScoreLive: () -> Unit
) {
    val isFinal = fix.stage == EventStage.FINAL.name
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = fix.sideALabel != "TBD" && fix.sideBLabel != "TBD" && fix.sideALabel != "BYE" && fix.sideBLabel != "BYE") {
                onQuickScore()
            },
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (isFinal) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = fix.sideALabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (fix.winnerSide == "TEAM_A") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = fix.scoreA?.toString() ?: "-",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = fix.sideBLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (fix.winnerSide == "TEAM_B") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = fix.scoreB?.toString() ?: "-",
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (fix.sideALabel != "TBD" && fix.sideBLabel != "TBD" && fix.sideALabel != "BYE" && fix.sideBLabel != "BYE") {
                TextButton(
                    onClick = onScoreLive,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Score Live", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun QuickScoreDialog(
    fixture: EventFixtureEntity,
    onDismiss: () -> Unit,
    onSave: (Int, Int) -> Unit
) {
    var scoreA by remember { mutableStateOf(fixture.scoreA?.toString().orEmpty()) }
    var scoreB by remember { mutableStateOf(fixture.scoreB?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Enter Result") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = scoreA,
                    onValueChange = { scoreA = it.filter(Char::isDigit).take(3) },
                    label = { Text(fixture.sideALabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = scoreB,
                    onValueChange = { scoreB = it.filter(Char::isDigit).take(3) },
                    label = { Text(fixture.sideBLabel) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val a = scoreA.toIntOrNull()
                val b = scoreB.toIntOrNull()
                if (a != null && b != null) onSave(a, b)
            }) { Text("Save", color = MaterialTheme.colorScheme.primary) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
