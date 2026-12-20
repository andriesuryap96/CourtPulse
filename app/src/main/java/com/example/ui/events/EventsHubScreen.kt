package com.example.ui.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.EventEntity
import com.example.model.EventStatus
import com.example.model.EventType
import com.example.model.PartnerMode
import com.example.model.Sport
import com.example.ui.components.SectionHeader
import com.example.ui.components.SportBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMatchDate
import com.example.ui.theme.BarlowCondensedFamily

@Composable
fun EventsHubScreen(
    viewModel: EventsHubViewModel,
    onCreateEvent: (EventType?) -> Unit,
    onOpenEvent: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val events by viewModel.events.collectAsStateWithLifecycle()
    var pendingDeleteId by remember { mutableStateOf<Long?>(null) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "EVENTS",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 36.sp,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Social rotations & full tournaments",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onCreateEvent(null) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("create_event_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(4.dp))
                        Text("New", fontWeight = FontWeight.Bold)
                    }
                }
            }

            item {
                SectionHeader("Quick Launch Format", modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickFormatTile(
                        title = "AMERICANO",
                        subtitle = "Rotating pairs · Multi-court",
                        accent = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Default.Groups,
                        onClick = { onCreateEvent(EventType.AMERICANO_INDIVIDUAL) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickFormatTile(
                        title = "MEXICANO",
                        subtitle = "Live 1+4 vs 2+3 balancing",
                        accent = MaterialTheme.colorScheme.tertiary,
                        icon = Icons.Default.Groups,
                        onClick = { onCreateEvent(EventType.MEXICANO_INDIVIDUAL) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickFormatTile(
                        title = "GROUPS → KO",
                        subtitle = "Fixed / Mixed · Auto-seed",
                        accent = MaterialTheme.colorScheme.primary,
                        icon = Icons.Default.EmojiEvents,
                        onClick = { onCreateEvent(EventType.GROUPS_TO_KNOCKOUT) },
                        modifier = Modifier.weight(1f)
                    )
                    QuickFormatTile(
                        title = "KNOCKOUT",
                        subtitle = "Single elim · Bracket PNG",
                        accent = MaterialTheme.colorScheme.error,
                        icon = Icons.Default.EmojiEvents,
                        onClick = { onCreateEvent(EventType.KNOCKOUT) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionHeader("Your Events", modifier = Modifier.fillMaxWidth())
            }

            if (events.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No events created yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Launch an Americano, Mexicano, Round Robin, or Knockout tournament above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(events, key = { it.id }) { event ->
                    EventSummaryCard(
                        event = event,
                        onClick = { onOpenEvent(event.id) },
                        onDelete = { pendingDeleteId = event.id }
                    )
                }
            }
        }
    }

    pendingDeleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete event?") },
            text = { Text("This deletes the event, leaderboard, and fixtures from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteEvent(id)
                    pendingDeleteId = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickFormatTile(
    title: String,
    subtitle: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(98.dp)
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            Column {
                Text(
                    text = title,
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EventSummaryCard(
    event: EventEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val sport = runCatching { Sport.valueOf(event.sport) }.getOrDefault(Sport.PADEL)
    val eventType = runCatching { EventType.valueOf(event.eventType) }.getOrDefault(EventType.AMERICANO_INDIVIDUAL)
    val partnerMode = runCatching { PartnerMode.valueOf(event.partnerMode) }.getOrDefault(PartnerMode.FIXED_PARTNER)
    val isLive = event.status == EventStatus.ACTIVE.name

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isLive) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SportBadge(sport = sport)
                    StatusPill(
                        text = eventType.shortLabel,
                        accentColor = if (isLive) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!eventType.isIndividualRotation && partnerMode == PartnerMode.FIXED_MIXED_PARTNER) {
                        StatusPill(text = "MIXED", accentColor = MaterialTheme.colorScheme.error)
                    }
                    if (!event.roomCode.isNullOrBlank()) {
                        StatusPill(text = event.roomCode, accentColor = MaterialTheme.colorScheme.secondary, showDot = true)
                    }
                }
                Text(
                    text = event.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Round ${event.currentRound}/${event.totalRounds} · ${event.courtsCount} Court(s) · ${formatMatchDate(event.updatedAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete event",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
