package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Park
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CommunityEvent
import com.example.data.EcoFormatters
import com.example.data.LeaderboardEntry
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoOutlinedButton
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoBlueShadow
import com.example.ui.theme.DuoGold
import com.example.ui.theme.DuoGoldShadow
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenShadow
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoPurple
import com.example.ui.theme.FredokaFontFamily

@Composable
fun CommunityScreen(
    currentUserId: String,
    profile: UserProfile?,
    eventsState: UiState<List<CommunityEvent>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    isBusy: Boolean,
    onCreateEvent: (
        groupName: String,
        title: String,
        description: String,
        location: String,
        eventDateLabel: String,
        eventType: String
    ) -> Unit,
    onToggleJoinEvent: (CommunityEvent) -> Unit
) {
    var activeTab by rememberSaveable { mutableStateOf("LEADERBOARD") } // LEADERBOARD | EVENTS
    var showEventDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Community",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (activeTab == "EVENTS") {
                        DuoButton(
                            text = "Host",
                            icon = Icons.Filled.Add,
                            containerColor = DuoBlue,
                            shadowColor = DuoBlueShadow,
                            enabled = !isBusy,
                            onClick = { showEventDialog = true },
                            modifier = Modifier.testTag("create_event_button")
                        )
                    }
                }
            }

            // Segmented Switch: Leagues | Clean-Ups
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeTab == "LEADERBOARD") {
                        DuoButton(
                            text = "League",
                            icon = Icons.Filled.EmojiEvents,
                            containerColor = DuoGold,
                            shadowColor = DuoGoldShadow,
                            contentColor = Color(0xFF3A2900),
                            onClick = { activeTab = "LEADERBOARD" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("community_tab_leaderboard")
                        )
                        DuoOutlinedButton(
                            text = "Clean-Ups",
                            icon = Icons.Filled.Groups,
                            accentColor = DuoBlue,
                            onClick = { activeTab = "EVENTS" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("community_tab_events")
                        )
                    } else {
                        DuoOutlinedButton(
                            text = "League",
                            icon = Icons.Filled.EmojiEvents,
                            accentColor = DuoGoldShadow,
                            onClick = { activeTab = "LEADERBOARD" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("community_tab_leaderboard")
                        )
                        DuoButton(
                            text = "Clean-Ups",
                            icon = Icons.Filled.Groups,
                            containerColor = DuoBlue,
                            shadowColor = DuoBlueShadow,
                            onClick = { activeTab = "EVENTS" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("community_tab_events")
                        )
                    }
                }
            }

            if (activeTab == "LEADERBOARD") {
                when (leaderboardState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DuoGold)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            DuoCard { Text(leaderboardState.message, color = MaterialTheme.colorScheme.error) }
                        }
                    }

                    is UiState.Success -> {
                        val entries = leaderboardState.data
                        if (entries.isEmpty()) {
                            item {
                                DuoCard {
                                    Text("No rankings yet", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        } else {
                            itemsIndexed(entries, key = { _, e -> e.id }) { idx, entry ->
                                val rank = idx + 1
                                val isMe = entry.userId == currentUserId
                                val rankColor = when (rank) {
                                    1 -> DuoGold
                                    2 -> Color(0xFFA0AEC0)
                                    3 -> DuoOrange
                                    else -> MaterialTheme.colorScheme.outline
                                }

                                DuoCard(
                                    borderColor = if (isMe) DuoGreen else MaterialTheme.colorScheme.outline,
                                    containerColor = if (isMe) DuoGreen.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(40.dp)
                                                    .clip(CircleShape)
                                                    .background(rankColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "$rank",
                                                    fontFamily = FredokaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                            }
                                            Column {
                                                Text(
                                                    text = entry.displayName + if (isMe) " (You)" else "",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Park,
                                                            contentDescription = null,
                                                            tint = DuoGreen,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = " ${entry.treesPlantedCount}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        Icon(
                                                            imageVector = Icons.Filled.LocalFireDepartment,
                                                            contentDescription = null,
                                                            tint = DuoOrange,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = " ${entry.currentStreak}d",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Text(
                                            text = "${entry.ecoPoints} XP",
                                            fontFamily = FredokaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = DuoGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                when (eventsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DuoBlue)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            DuoCard { Text(eventsState.message, color = MaterialTheme.colorScheme.error) }
                        }
                    }

                    is UiState.Success -> {
                        if (eventsState.data.isEmpty()) {
                            item {
                                DuoCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("No events yet", style = MaterialTheme.typography.titleMedium)
                                        DuoButton(
                                            text = "Host",
                                            containerColor = DuoBlue,
                                            shadowColor = DuoBlueShadow,
                                            onClick = { showEventDialog = true }
                                        )
                                    }
                                }
                            }
                        } else {
                            items(eventsState.data, key = { it.id }) { event ->
                                val joined = currentUserId in event.participantUids
                                val badgeColor = when (event.eventType) {
                                    "PLANTING_DRIVE" -> DuoGreen
                                    "WORKSHOP" -> DuoPurple
                                    else -> DuoBlue
                                }

                                DuoCard(borderColor = if (joined) DuoGreen else MaterialTheme.colorScheme.outline) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = badgeColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = EcoFormatters.eventTypeLabel(event.eventType),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = badgeColor,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                        Text(
                                            text = "${event.participantCount} going",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = event.groupName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = badgeColor
                                    )
                                    if (event.description.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = event.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.LocationOn,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = event.location,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.CalendarMonth,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = event.eventDateLabel,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }

                                        if (joined) {
                                            DuoOutlinedButton(
                                                text = "Going",
                                                icon = Icons.Filled.Check,
                                                accentColor = DuoGreen,
                                                enabled = !isBusy,
                                                onClick = { onToggleJoinEvent(event) },
                                                modifier = Modifier.testTag("rsvp_event_${event.id}")
                                            )
                                        } else {
                                            DuoButton(
                                                text = "Join +30",
                                                containerColor = DuoBlue,
                                                shadowColor = DuoBlueShadow,
                                                enabled = !isBusy,
                                                onClick = { onToggleJoinEvent(event) },
                                                modifier = Modifier.testTag("rsvp_event_${event.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showEventDialog) {
        CreateCommunityEventDialog(
            defaultLocation = profile?.location.orEmpty(),
            onDismiss = { showEventDialog = false },
            onSave = { group, title, desc, loc, dateLabel, type ->
                showEventDialog = false
                onCreateEvent(group, title, desc, loc, dateLabel, type)
            }
        )
    }
}

@Composable
private fun CreateCommunityEventDialog(
    defaultLocation: String,
    onDismiss: () -> Unit,
    onSave: (
        groupName: String,
        title: String,
        description: String,
        location: String,
        eventDateLabel: String,
        eventType: String
    ) -> Unit
) {
    val types = listOf(
        "CLEANUP" to "Clean-Up",
        "PLANTING_DRIVE" to "Planting",
        "WORKSHOP" to "Workshop"
    )
    var eventType by remember { mutableStateOf("CLEANUP") }
    var groupName by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var location by remember { mutableStateOf(defaultLocation) }
    var dateLabel by remember { mutableStateOf("Saturday, 9:00 AM") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Host Event", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(types) { (key, label) ->
                        FilterChip(
                            selected = eventType == key,
                            onClick = { eventType = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("Group name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_group_input")
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Details") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Date & time") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            DuoButton(
                text = "Publish",
                containerColor = DuoBlue,
                shadowColor = DuoBlueShadow,
                enabled = groupName.trim().isNotEmpty() &&
                    title.trim().length >= 3 &&
                    description.trim().length >= 3 &&
                    location.trim().length >= 2 &&
                    dateLabel.trim().length >= 2,
                onClick = {
                    onSave(
                        groupName.trim(),
                        title.trim(),
                        description.trim(),
                        location.trim(),
                        dateLabel.trim(),
                        eventType
                    )
                },
                modifier = Modifier.testTag("confirm_event_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
