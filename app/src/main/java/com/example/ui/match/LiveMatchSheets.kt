package com.example.ui.match

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PointEventEntity
import com.example.engine.ScoringEngine
import com.example.model.MatchConfig
import com.example.model.MatchSnapshot
import com.example.model.StatTag
import com.example.model.TeamSide
import com.example.ui.components.StatusPill
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianNight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveStatsBottomSheet(
    config: MatchConfig,
    snapshot: MatchSnapshot,
    points: List<PointEventEntity>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE STATS",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    StatusPill(text = "${snapshot.stats.totalPointsPlayed} PTS", accentColor = MaterialTheme.colorScheme.primary)
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = config.displayName(TeamSide.TEAM_A),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = config.displayName(TeamSide.TEAM_B),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val a = snapshot.stats.teamA
                        val b = snapshot.stats.teamB
                        StatComparisonBar("Total Points", a.totalPointsWon, b.totalPointsWon)
                        if (config.matchMode.isGameBased) {
                            StatComparisonBar("Games Won", a.gamesWon, b.gamesWon)
                            StatComparisonBar("Service Hold %", a.holdPct, b.holdPct, suffix = "%")
                        }
                        StatComparisonBar("Serve Pts Won %", a.serviceWinPct, b.serviceWinPct, suffix = "%")
                        StatComparisonBar("Aces", a.aces, b.aces)
                        StatComparisonBar("Winners", a.winners, b.winners)
                        StatComparisonBar("Double Faults", a.doubleFaults, b.doubleFaults)
                        StatComparisonBar("Unforced Errors", a.unforcedErrors, b.unforcedErrors)
                        StatComparisonBar("Longest Streak", a.longestPointStreak, b.longestPointStreak)
                    }
                }
            }

            if (points.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "RECENT POINTS",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(points.reversed().take(12), key = { it.id }) { pt ->
                    val wSide = runCatching { TeamSide.valueOf(pt.winnerTeam) }.getOrDefault(TeamSide.TEAM_A)
                    val tag = runCatching { StatTag.valueOf(pt.statTag) }.getOrDefault(StatTag.NONE)
                    val accent = if (wSide == TeamSide.TEAM_A) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "#${pt.sequenceIndex + 1}",
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(accent)
                                )
                                Text(
                                    text = config.displayName(wSide),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (tag != StatTag.NONE) {
                                    StatusPill(text = tag.shortLabel, accentColor = MaterialTheme.colorScheme.tertiary)
                                }
                                Text(
                                    text = ScoringEngine.formatDuration(pt.elapsedMatchSeconds),
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatComparisonBar(
    label: String,
    valueA: Int,
    valueB: Int,
    suffix: String = ""
) {
    val total = (valueA + valueB).coerceAtLeast(1)
    val fracA = valueA.toFloat() / total.toFloat()
    val fracB = valueB.toFloat() / total.toFloat()

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$valueA$suffix",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$valueB$suffix",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (valueA > 0) {
                Box(
                    modifier = Modifier
                        .weight(fracA.coerceAtLeast(0.05f))
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            if (valueB > 0) {
                Box(
                    modifier = Modifier
                        .weight(fracB.coerceAtLeast(0.05f))
                        .height(6.dp)
                        .background(MaterialTheme.colorScheme.secondary)
                )
            }
        }
    }
}

@Composable
fun MatchCompleteOverlay(
    config: MatchConfig,
    snapshot: MatchSnapshot,
    durationSeconds: Long,
    onViewSummary: () -> Unit,
    onUndoLastPoint: () -> Unit,
    onBackHome: () -> Unit
) {
    val accent = when {
        snapshot.isDraw -> MaterialTheme.colorScheme.tertiary
        snapshot.winnerTeam == TeamSide.TEAM_A -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.secondary
    }

    Box(
        modifier = Modifier
            .background(ObsidianNight.copy(alpha = 0.88f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = RoundedCornerShape(26.dp),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (snapshot.isDraw) Icons.Default.Handshake else Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                StatusPill(
                    text = if (snapshot.isDraw) "MATCH DRAW" else "GAME · SET · MATCH",
                    accentColor = accent
                )
                Text(
                    text = if (snapshot.isDraw) "EVEN MATCH" else config.displayName(snapshot.winnerTeam ?: TeamSide.TEAM_A).uppercase(),
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 38.sp,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = snapshot.finalScoreSummary,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = accent
                )
                Text(
                    text = "${config.formatBadgeText()} · ${ScoringEngine.formatDuration(durationSeconds)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onViewSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("view_summary_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = ObsidianNight
                    ),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "VIEW FULL SUMMARY",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        letterSpacing = 0.8.sp
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onUndoLastPoint,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Undo, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Undo")
                    }
                    TextButton(
                        onClick = onBackHome,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Home")
                    }
                }
            }
        }
    }
}
