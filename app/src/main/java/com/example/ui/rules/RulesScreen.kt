package com.example.ui.rules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.StatusPill
import com.example.ui.theme.BarlowCondensedFamily

@Composable
fun RulesScreen(
    accountSyncViewModel: AccountSyncViewModel,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "RULES & CLOUD",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 36.sp,
                        letterSpacing = 0.8.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Scoring rules, tournament formats, voice calls & optional organizer sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                AccountSyncCard(viewModel = accountSyncViewModel)
            }

            item {
                RulesCard(
                    badge = "EVENTS & ROTATIONS",
                    accent = MaterialTheme.colorScheme.primary,
                    title = "Americano, Mexicano & Tournaments",
                    rows = listOf(
                        "Americano (Ind. / Team)" to "Balanced social rotation minimizing repeat partners & opponents across all courts, with fair bye rotation and optional average-points bye compensation.",
                        "Mexicano (Ind. / Team)" to "Dynamic live-seeded rounds: players or teams are ranked after each round and paired 1+4 vs 2+3 on each court for closer, more competitive matches.",
                        "Round Robin & Groups → KO" to "Circle-method schedules ensure every entry plays fairly. Lock Groups to auto-cross-seed A1 vs B2 (plus optional 3rd-place playoff).",
                        "Fixed Mixed Partner (M+F)" to "Pairs stay locked as Male + Female. On deciding Golden or Star Points in mixed doubles, the receiver must be the same gender as the server."
                    )
                )
            }

            item {
                RulesCard(
                    badge = "40–40 DEUCE MODES",
                    accent = MaterialTheme.colorScheme.tertiary,
                    title = "Advantage, Golden Point & Star Point",
                    rows = listOf(
                        "Golden Point (0 Deuces)" to "At 40–40, the very next point wins the game immediately. Receivers pick right or left side without swapping positions.",
                        "1 Deuce → Golden Pt" to "Play one full Advantage cycle at 40–40. If the score returns to deuce a second time, it becomes a sudden-death Golden Point.",
                        "Star Point (2026 FIP)" to "Official FIP & Premier Padel format: up to two Advantage cycles are allowed; the 3rd deuce triggers a sudden-death Star Point (★).",
                        "Unlimited Advantage" to "Traditional tennis/padel format: keep playing Advantage cycles until one team wins by 2 consecutive points."
                    )
                )
            }

            item {
                RulesCard(
                    badge = "AMATEUR FORMATS",
                    accent = MaterialTheme.colorScheme.primary,
                    title = "Flexible Recreational Modes",
                    rows = listOf(
                        "Race to N Games" to "First team to 4, 5, 6, or 8 games wins. Choose win-by-2 or a tiebreak at N–1 (e.g., 3–3) or N–N (e.g., 4–4).",
                        "Fixed Total Games" to "Play an exact number of games (e.g., Total 4 or 6 games). Match ends once combined games hit the cap, allowing a Draw or a deciding tiebreak.",
                        "Race to N Points" to "Pure tiebreak shootout (7, 10, 11, 15, 21, or custom). Toggle Win by 2 or Sudden Death.",
                        "Fixed Total Points" to "Social/Americano-style round: play exactly 12, 16, 20, 24, or 32 points combined. Great for timed court bookings."
                    )
                )
            }

            item {
                RulesCard(
                    badge = "SERVE & ROTATION",
                    accent = MaterialTheme.colorScheme.secondary,
                    title = "Serving Order & Court Sides",
                    rows = listOf(
                        "Deuce / Ad Sides" to "Even total points in a game (0, 2, 4…) are served from the right (Deuce) side. Odd totals are served from the left (Ad) side.",
                        "Doubles Rotation" to "Teams alternate serving every game, and partners alternate within each team (A1 → B1 → A2 → B2).",
                        "Tiebreak 1-2-2" to "First server serves 1 point from the Deuce side; thereafter every server serves 2 consecutive points (starting on the Ad side).",
                        "Every 2 / Every 4" to "Optional casual rotation rules available in standalone Points modes to keep social rotations simple."
                    )
                )
            }

            item {
                RulesCard(
                    badge = "CHANGEOVERS",
                    accent = MaterialTheme.colorScheme.error,
                    title = "When to Switch Ends",
                    rows = listOf(
                        "Sets & Game Modes" to "Change court ends after odd-numbered games (1, 3, 5…) and after every completed set.",
                        "Tiebreaks & Points" to "Change court ends after every 6 total points played (6, 12, 18…).",
                        "Receiver Choice" to "On a Golden Point or Star Point, the receiving team chooses whether the serve goes to the left or right court without changing partner positions."
                    )
                )
            }
        }
    }
}

@Composable
private fun RulesCard(
    badge: String,
    accent: Color,
    title: String,
    rows: List<Pair<String, String>>
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatusPill(text = badge, accentColor = accent)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            rows.forEach { (heading, body) ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerHigh,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = heading,
                        style = MaterialTheme.typography.titleSmall,
                        color = accent
                    )
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
