package com.example.ui.match

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.VoiceOverOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.util.VoiceAnnouncer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.engine.ScoringEngine
import com.example.model.MatchConfig
import com.example.model.MatchSnapshot
import com.example.model.StatTag
import com.example.model.TeamSide
import com.example.ui.components.StatusPill
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ElectricLime
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.PadelCyan
import com.example.ui.theme.TeamAZoneBottom
import com.example.ui.theme.TeamAZoneTop
import com.example.ui.theme.TeamBZoneBottom
import com.example.ui.theme.TeamBZoneTop
import kotlinx.coroutines.delay

@Composable
fun LiveMatchScreen(
    viewModel: MatchViewModel,
    onBack: () -> Unit,
    onOpenSummary: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val voiceAnnouncer = remember(context) { VoiceAnnouncer(context) }

    var showStatsSheet by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showEndEarlyConfirm by remember { mutableStateOf(false) }
    var activePulseTeam by remember { mutableStateOf<TeamSide?>(null) }

    DisposableEffect(Unit) {
        onDispose { voiceAnnouncer.shutdown() }
    }

    DisposableEffect(state.config.keepScreenOn) {
        view.keepScreenOn = state.config.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(state.voiceCue?.id) {
        val cue = state.voiceCue ?: return@LaunchedEffect
        if (cue.isFault) {
            voiceAnnouncer.announceFault(cue.isDoubleFault)
        } else {
            voiceAnnouncer.announceScore(state.config, state.snapshot, cue.lastWinner)
        }
    }

    LaunchedEffect(state.liveMessage) {
        state.liveMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearLiveMessage()
        }
    }

    LaunchedEffect(state.pulseTick) {
        if (state.pulseTick > 0) {
            activePulseTeam = state.lastPulseTeam
            delay(170L)
            activePulseTeam = null
        }
    }

    BackHandler {
        viewModel.persistDuration()
        onBack()
    }

    val firstSide = if (state.isSidesSwapped) TeamSide.TEAM_B else TeamSide.TEAM_A
    val secondSide = firstSide.other

    val onTapTeam: (TeamSide) -> Unit = { team ->
        if (!state.snapshot.isMatchOver) {
            if (state.config.hapticsEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            viewModel.scorePoint(team)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isLandscapeOrWide = maxWidth >= maxHeight

            if (isLandscapeOrWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CourtTapZone(
                        team = firstSide,
                        config = state.config,
                        snapshot = state.snapshot,
                        serveAttempt = state.serveAttempt,
                        isPulsing = activePulseTeam == firstSide,
                        isCompactHeight = true,
                        onTap = { onTapTeam(firstSide) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("score_zone_${firstSide.name.lowercase()}")
                    )
                    LandscapeControlRail(
                        state = state,
                        onBack = {
                            viewModel.persistDuration()
                            onBack()
                        },
                        onUndo = viewModel::undoLastPoint,
                        onFault = {
                            if (state.config.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            viewModel.recordFault()
                        },
                        onSwap = viewModel::swapSides,
                        onToggleTimer = viewModel::toggleTimerPaused,
                        onOpenStats = { showStatsSheet = true },
                        onOpenMenu = { showOverflowMenu = true },
                        onTagClick = viewModel::tagLastPoint,
                        showOverflowMenu = showOverflowMenu,
                        onDismissMenu = { showOverflowMenu = false },
                        onSwitchServer = viewModel::switchInitialServer,
                        onToggleVoice = viewModel::toggleVoiceAnnouncements,
                        onGoLive = viewModel::goLiveMatch,
                        onResetClick = { showResetConfirm = true },
                        onEndEarlyClick = { showEndEarlyConfirm = true }
                    )
                    CourtTapZone(
                        team = secondSide,
                        config = state.config,
                        snapshot = state.snapshot,
                        serveAttempt = state.serveAttempt,
                        isPulsing = activePulseTeam == secondSide,
                        isCompactHeight = true,
                        onTap = { onTapTeam(secondSide) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("score_zone_${secondSide.name.lowercase()}")
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CourtTapZone(
                        team = firstSide,
                        config = state.config,
                        snapshot = state.snapshot,
                        serveAttempt = state.serveAttempt,
                        isPulsing = activePulseTeam == firstSide,
                        isCompactHeight = false,
                        onTap = { onTapTeam(firstSide) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("score_zone_${firstSide.name.lowercase()}")
                    )

                    PortraitControlBar(
                        state = state,
                        onBack = {
                            viewModel.persistDuration()
                            onBack()
                        },
                        onUndo = viewModel::undoLastPoint,
                        onFault = {
                            if (state.config.hapticsEnabled) {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            viewModel.recordFault()
                        },
                        onSwap = viewModel::swapSides,
                        onToggleTimer = viewModel::toggleTimerPaused,
                        onOpenStats = { showStatsSheet = true },
                        onOpenMenu = { showOverflowMenu = true },
                        onTagClick = viewModel::tagLastPoint,
                        showOverflowMenu = showOverflowMenu,
                        onDismissMenu = { showOverflowMenu = false },
                        onSwitchServer = viewModel::switchInitialServer,
                        onToggleVoice = viewModel::toggleVoiceAnnouncements,
                        onGoLive = viewModel::goLiveMatch,
                        onResetClick = { showResetConfirm = true },
                        onEndEarlyClick = { showEndEarlyConfirm = true }
                    )

                    CourtTapZone(
                        team = secondSide,
                        config = state.config,
                        snapshot = state.snapshot,
                        serveAttempt = state.serveAttempt,
                        isPulsing = activePulseTeam == secondSide,
                        isCompactHeight = false,
                        onTap = { onTapTeam(secondSide) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("score_zone_${secondSide.name.lowercase()}")
                    )
                }
            }
        }

        // Match complete overlay
        if (state.snapshot.isMatchOver && state.matchEntity != null) {
            Box(modifier = Modifier.fillMaxSize()) {
                MatchCompleteOverlay(
                    config = state.config,
                    snapshot = state.snapshot,
                    durationSeconds = state.elapsedSeconds,
                    onViewSummary = {
                        viewModel.persistDuration()
                        onOpenSummary(state.matchEntity!!.id)
                    },
                    onUndoLastPoint = viewModel::undoLastPoint,
                    onBackHome = {
                        viewModel.persistDuration()
                        onBack()
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
        )
    }

    if (showStatsSheet) {
        LiveStatsBottomSheet(
            config = state.config,
            snapshot = state.snapshot,
            points = state.points,
            onDismiss = { showStatsSheet = false }
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Reset scoreboard to 0–0?") },
            text = { Text("All recorded points in this match will be cleared, keeping the same teams and format.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.resetMatch()
                    showResetConfirm = false
                }) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showEndEarlyConfirm) {
        AlertDialog(
            onDismissRequest = { showEndEarlyConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Finish & save match?") },
            text = { Text("This marks the match complete at the current score and saves it to your local History.") },
            confirmButton = {
                TextButton(onClick = {
                    showEndEarlyConfirm = false
                    viewModel.saveAndFinishEarly(onOpenSummary)
                }) {
                    Text("Finish & Save", color = MaterialTheme.colorScheme.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndEarlyConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CourtTapZone(
    team: TeamSide,
    config: MatchConfig,
    snapshot: MatchSnapshot,
    serveAttempt: Int,
    isPulsing: Boolean,
    isCompactHeight: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTeamA = team == TeamSide.TEAM_A
    val accent = if (isTeamA) ElectricLime else PadelCyan
    val bgTop = if (isTeamA) TeamAZoneTop else TeamBZoneTop
    val bgBottom = if (isTeamA) TeamAZoneBottom else TeamBZoneBottom
    val isServing = snapshot.servingTeam == team
    val displayScore = if (isTeamA) snapshot.displayScoreA else snapshot.displayScoreB
    val currentGames = if (isTeamA) snapshot.currentGamesA else snapshot.currentGamesB
    val setsWon = if (isTeamA) snapshot.setsWonA else snapshot.setsWonB
    val isMatchPt = if (isTeamA) snapshot.isMatchPointA else snapshot.isMatchPointB
    val isSetPt = if (isTeamA) snapshot.isSetPointA else snapshot.isSetPointB
    val isBreakPt = if (isTeamA) snapshot.isBreakPointA else snapshot.isBreakPointB
    val serverName = config.playerName(team, snapshot.servingPlayerIndex)

    val scale by animateFloatAsState(
        targetValue = if (isPulsing) 0.985f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
        label = "zoneScale"
    )

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = accent.copy(alpha = 0.35f)),
                onClick = onTap
            ),
        color = Color.Transparent,
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(
            width = if (isMatchPt || isServing) 2.dp else 1.dp,
            color = when {
                isMatchPt -> MaterialTheme.colorScheme.tertiary
                isServing -> accent.copy(alpha = 0.85f)
                else -> accent.copy(alpha = 0.22f)
            }
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
        ) {
            // Subtle court geometry lines
            Canvas(modifier = Modifier.fillMaxSize()) {
                val lineColor = accent.copy(alpha = if (isServing) 0.12f else 0.06f)
                drawLine(
                    color = lineColor,
                    start = Offset(size.width * 0.08f, size.height * 0.5f),
                    end = Offset(size.width * 0.92f, size.height * 0.5f),
                    strokeWidth = 2f
                )
                drawLine(
                    color = lineColor,
                    start = Offset(size.width * 0.5f, size.height * 0.16f),
                    end = Offset(size.width * 0.5f, size.height * 0.84f),
                    strokeWidth = 2f
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header row: Name + Serve status + Set boxes
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = config.displayName(team).uppercase(),
                                fontFamily = BarlowCondensedFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isCompactHeight) 24.sp else 28.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isServing) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                            }
                        }

                        if (isServing) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = if (serveAttempt == 2) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
                                    else accent.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        1.dp,
                                        if (serveAttempt == 2) MaterialTheme.colorScheme.tertiary else accent.copy(alpha = 0.6f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SportsTennis,
                                            contentDescription = stringResource(R.string.cd_serve_indicator),
                                            tint = if (serveAttempt == 2) MaterialTheme.colorScheme.tertiary else accent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                append(if (serveAttempt == 2) "2ND" else "SERVE")
                                                if (config.isDoubles) append(" · $serverName")
                                            }.uppercase(),
                                            fontFamily = JetBrainsMonoFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = if (serveAttempt == 2) MaterialTheme.colorScheme.tertiary else accent,
                                            maxLines = 1
                                        )
                                    }
                                }

                                // Side indicator or serve pips in tiebreak/points mode
                                if (snapshot.isInTiebreak || snapshot.isPointsOnlyMode) {
                                    ServeTurnPips(
                                        total = snapshot.servesTotalInTurn,
                                        remaining = snapshot.servesRemainingInTurn,
                                        accent = accent
                                    )
                                } else {
                                    StatusPill(
                                        text = if (snapshot.isDecidingPoint) "PICK SIDE" else snapshot.courtSide.name,
                                        accentColor = if (snapshot.isDecidingPoint) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            // Subtle receiver label
                            Text(
                                text = if (snapshot.isDecidingPoint) "RECEIVES · CHOOSE SIDE" else "TAP TO SCORE POINT",
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp,
                                color = if (snapshot.isDecidingPoint) MaterialTheme.colorScheme.tertiary else accent.copy(alpha = 0.45f)
                            )
                        }
                    }

                    // Set & Game numeric boxes (only shown for game-based modes)
                    if (!snapshot.isPointsOnlyMode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            snapshot.completedSets.forEach { set ->
                                val g = if (isTeamA) set.gamesA else set.gamesB
                                ScoreMiniBox(
                                    label = "S",
                                    value = "$g",
                                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                                    highlighted = false
                                )
                            }
                            if (!snapshot.isMatchOver) {
                                ScoreMiniBox(
                                    label = "G",
                                    value = "$currentGames",
                                    accent = accent,
                                    highlighted = true
                                )
                            }
                            if (config.matchMode.name == "SETS" && config.setsToWin > 1) {
                                ScoreMiniBox(
                                    label = "SET",
                                    value = "$setsWon",
                                    accent = MaterialTheme.colorScheme.tertiary,
                                    highlighted = false
                                )
                            }
                        }
                    }
                }

                // Colossal center score digit
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val digitSize: TextUnit = when {
                        displayScore.length >= 2 && isCompactHeight -> 108.sp
                        isCompactHeight -> 124.sp
                        displayScore.length >= 2 -> 126.sp
                        else -> 150.sp
                    }
                    AnimatedContent(
                        targetState = displayScore,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.88f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 1.08f))
                        },
                        label = "scoreRoll"
                    ) { scoreText ->
                        Text(
                            text = scoreText,
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = digitSize,
                            lineHeight = digitSize,
                            color = if (snapshot.isDecidingPoint) MaterialTheme.colorScheme.tertiary else accent
                        )
                    }
                }

                // Bottom row: Contextual point callout chips (Match Pt / Set Pt / Break Pt)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isMatchPt) {
                            StatusPill(
                                text = "MATCH POINT",
                                accentColor = MaterialTheme.colorScheme.tertiary,
                                containerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f),
                                showDot = true
                            )
                        } else if (isSetPt) {
                            StatusPill(
                                text = "SET POINT",
                                accentColor = accent,
                                showDot = true
                            )
                        }
                        if (isBreakPt && !isMatchPt) {
                            StatusPill(
                                text = "BREAK POINT",
                                accentColor = MaterialTheme.colorScheme.error,
                                showDot = true
                            )
                        }
                        if (snapshot.isDecidingPoint && !isMatchPt && !isSetPt && !isBreakPt) {
                            StatusPill(
                                text = snapshot.decidingPointLabel ?: "GOLDEN POINT",
                                accentColor = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    Text(
                        text = "+1",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = accent.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ServeTurnPips(
    total: Int,
    remaining: Int,
    accent: Color
) {
    val used = (total - remaining).coerceAtLeast(0)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(total) { idx ->
            val filled = idx >= used
            Box(
                modifier = Modifier
                    .size(width = 12.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (filled) accent else accent.copy(alpha = 0.22f))
            )
        }
    }
}

@Composable
private fun ScoreMiniBox(
    label: String,
    value: String,
    accent: Color,
    highlighted: Boolean
) {
    Surface(
        color = if (highlighted) accent.copy(alpha = 0.16f) else ObsidianNight.copy(alpha = 0.6f),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (highlighted) accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 8.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp,
                color = accent
            )
        }
    }
}

@Composable
private fun PortraitControlBar(
    state: LiveMatchUiState,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onFault: () -> Unit,
    onSwap: () -> Unit,
    onToggleTimer: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenMenu: () -> Unit,
    onTagClick: (StatTag) -> Unit,
    showOverflowMenu: Boolean,
    onDismissMenu: () -> Unit,
    onSwitchServer: () -> Unit,
    onToggleVoice: () -> Unit,
    onGoLive: () -> Unit,
    onResetClick: () -> Unit,
    onEndEarlyClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Dynamic alert banner
        AnimatedVisibility(visible = state.snapshot.statusLine != null) {
            val alertColor = when {
                state.snapshot.isDecidingPoint || state.snapshot.isNextPointWins -> MaterialTheme.colorScheme.tertiary
                state.snapshot.isChangeEnds -> MaterialTheme.colorScheme.secondary
                state.snapshot.isLastGame || state.snapshot.isLastPoint -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.primary
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = alertColor.copy(alpha = 0.14f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, alertColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = state.snapshot.statusLine.orEmpty(),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    color = alertColor,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("match_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Progress pill + clickable timer
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleTimer)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        state.snapshot.progressPillText?.let {
                            StatusPill(text = it, accentColor = MaterialTheme.colorScheme.primary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(
                                imageVector = if (state.isTimerPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = stringResource(R.string.cd_pause_timer),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = ScoringEngine.formatDuration(state.elapsedSeconds),
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (state.isTimerPaused) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Box {
                        IconButton(onClick = onOpenMenu, modifier = Modifier.testTag("match_menu_button")) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.cd_more_options),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        MatchOverflowMenu(
                            expanded = showOverflowMenu,
                            voiceEnabled = state.config.voiceAnnouncements,
                            liveRoomCode = state.config.liveRoomCode,
                            onDismiss = onDismissMenu,
                            onToggleVoice = onToggleVoice,
                            onGoLive = onGoLive,
                            onSwitchServer = onSwitchServer,
                            onEndEarly = onEndEarlyClick,
                            onReset = onResetClick
                        )
                    }
                }

                // Action row + optional stat quick-tag strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onUndo,
                            enabled = state.points.isNotEmpty() || state.serveAttempt == 2,
                            modifier = Modifier.testTag("undo_point_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                contentDescription = stringResource(R.string.cd_undo_point),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // Fault button (1st -> 2nd -> Double Fault)
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .height(40.dp)
                                .clickable(onClick = onFault)
                                .testTag("fault_button"),
                            color = if (state.serveAttempt == 2) MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.serveAttempt == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Text(
                                    text = if (state.serveAttempt == 2) "DF" else "FAULT",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (state.serveAttempt == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        IconButton(onClick = onSwap, modifier = Modifier.testTag("swap_sides_button")) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = stringResource(R.string.cd_swap_ends),
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(onClick = onOpenStats, modifier = Modifier.testTag("live_stats_button")) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = stringResource(R.string.cd_live_stats),
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Retroactive quick-tag chips for the last scored point
                    val activeTag = state.lastPoint?.let {
                        runCatching { StatTag.valueOf(it.statTag) }.getOrDefault(StatTag.NONE)
                    } ?: StatTag.NONE
                    if (state.lastPoint != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            QuickTagChip("ACE", activeTag == StatTag.ACE) { onTagClick(StatTag.ACE) }
                            QuickTagChip("WIN", activeTag == StatTag.WINNER) { onTagClick(StatTag.WINNER) }
                            QuickTagChip("UE", activeTag == StatTag.UNFORCED_ERROR) { onTagClick(StatTag.UNFORCED_ERROR) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LandscapeControlRail(
    state: LiveMatchUiState,
    onBack: () -> Unit,
    onUndo: () -> Unit,
    onFault: () -> Unit,
    onSwap: () -> Unit,
    onToggleTimer: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenMenu: () -> Unit,
    onTagClick: (StatTag) -> Unit,
    showOverflowMenu: Boolean,
    onDismissMenu: () -> Unit,
    onSwitchServer: () -> Unit,
    onToggleVoice: () -> Unit,
    onGoLive: () -> Unit,
    onResetClick: () -> Unit,
    onEndEarlyClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .width(88.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = ScoringEngine.formatDuration(state.elapsedSeconds),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable(onClick = onToggleTimer)
                )
                if (state.snapshot.isDecidingPoint) {
                    Text(
                        text = "★ GP",
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onUndo, enabled = state.points.isNotEmpty() || state.serveAttempt == 2) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.cd_undo_point))
                }
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(36.dp)
                        .clickable(onClick = onFault),
                    color = if (state.serveAttempt == 2) MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (state.serveAttempt == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = if (state.serveAttempt == 2) "DF" else "FLT",
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = if (state.serveAttempt == 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                IconButton(onClick = onSwap) {
                    Icon(Icons.Default.SwapVert, contentDescription = stringResource(R.string.cd_swap_ends))
                }
                IconButton(onClick = onOpenStats) {
                    Icon(Icons.Default.BarChart, contentDescription = stringResource(R.string.cd_live_stats), tint = MaterialTheme.colorScheme.secondary)
                }
            }

            Box {
                IconButton(onClick = onOpenMenu) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
                }
                MatchOverflowMenu(
                    expanded = showOverflowMenu,
                    voiceEnabled = state.config.voiceAnnouncements,
                    liveRoomCode = state.config.liveRoomCode,
                    onDismiss = onDismissMenu,
                    onToggleVoice = onToggleVoice,
                    onGoLive = onGoLive,
                    onSwitchServer = onSwitchServer,
                    onEndEarly = onEndEarlyClick,
                    onReset = onResetClick
                )
            }
        }
    }
}

@Composable
private fun QuickTagChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f)
        else MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MatchOverflowMenu(
    expanded: Boolean,
    voiceEnabled: Boolean,
    liveRoomCode: String?,
    onDismiss: () -> Unit,
    onToggleVoice: () -> Unit,
    onGoLive: () -> Unit,
    onSwitchServer: () -> Unit,
    onEndEarly: () -> Unit,
    onReset: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        DropdownMenuItem(
            text = { Text(if (voiceEnabled) "Voice Calls: ON" else "Voice Calls: OFF") },
            leadingIcon = {
                Icon(
                    imageVector = if (voiceEnabled) Icons.Default.RecordVoiceOver else Icons.Default.VoiceOverOff,
                    contentDescription = null
                )
            },
            onClick = { onDismiss(); onToggleVoice() }
        )
        DropdownMenuItem(
            text = { Text(if (liveRoomCode != null) "Sync Live Room ($liveRoomCode)" else "Broadcast Live Room") },
            leadingIcon = { Icon(Icons.Default.LiveTv, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
            onClick = { onDismiss(); onGoLive() }
        )
        DropdownMenuItem(
            text = { Text("Rotate / Fix Server") },
            leadingIcon = { Icon(Icons.Default.SportsTennis, contentDescription = null) },
            onClick = { onDismiss(); onSwitchServer() }
        )
        DropdownMenuItem(
            text = { Text("Finish & Save Now") },
            leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
            onClick = { onDismiss(); onEndEarly() }
        )
        DropdownMenuItem(
            text = { Text("Reset Scoreboard", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { onDismiss(); onReset() }
        )
    }
}
