package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.ReminderSettings
import com.example.data.EcoBadgeCatalog
import com.example.data.UserProfile
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoOutlinedButton
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoGold
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoRed
import com.example.ui.theme.FredokaFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSettingsSheet(
    profile: UserProfile?,
    reminderSettings: ReminderSettings,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveProfile: (displayName: String, accountType: String, nurseryName: String, location: String) -> Unit,
    onUpdateReminder: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onSignOut: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var displayName by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var accountType by remember(profile?.accountType) { mutableStateOf(profile?.accountType ?: "GROWER") }
    var nurseryName by remember(profile?.nurseryName) { mutableStateOf(profile?.nurseryName ?: "") }
    var location by remember(profile?.location) { mutableStateOf(profile?.location ?: "") }

    var reminderEnabled by remember(reminderSettings.enabled) { mutableStateOf(reminderSettings.enabled) }
    var reminderHour by remember(reminderSettings.hour) { mutableIntStateOf(reminderSettings.hour) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            reminderEnabled = true
            onUpdateReminder(true, reminderHour, 0)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Profile",
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall
            )

            // Account Role Chips
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilterChip(
                    selected = accountType == "GROWER",
                    onClick = { accountType = "GROWER" },
                    label = { Text("Grower") },
                    modifier = Modifier.testTag("profile_role_grower")
                )
                FilterChip(
                    selected = accountType == "NURSERY",
                    onClick = { accountType = "NURSERY" },
                    label = { Text("Nursery / Farm") },
                    modifier = Modifier.testTag("profile_role_nursery")
                )
            }

            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it },
                label = { Text("Name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            if (accountType == "NURSERY") {
                OutlinedTextField(
                    value = nurseryName,
                    onValueChange = { nurseryName = it },
                    label = { Text("Nursery / Farm name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_nursery_input")
                )
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it },
                label = { Text("City / Region") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            DuoButton(
                text = "Save",
                enabled = !isBusy && displayName.trim().isNotEmpty(),
                onClick = {
                    onSaveProfile(displayName.trim(), accountType, nurseryName.trim(), location.trim())
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_profile_button")
            )

            // Daily Reminder Card
            DuoCard(borderColor = DuoBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = DuoBlue
                        )
                        Text("Daily Reminder", style = MaterialTheme.typography.titleSmall)
                    }
                    Switch(
                        checked = reminderEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                reminderEnabled = wantEnable
                                onUpdateReminder(wantEnable, reminderHour, 0)
                            }
                        },
                        modifier = Modifier.testTag("reminder_toggle")
                    )
                }
                if (reminderEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7 to "7:00 AM", 12 to "12:00 PM", 18 to "6:00 PM").forEach { (h, label) ->
                            FilterChip(
                                selected = reminderHour == h,
                                onClick = {
                                    reminderHour = h
                                    onUpdateReminder(true, h, 0)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // Badges Showcase
            val unlocked = profile?.badges.orEmpty().toSet()
            Text(
                text = "Badges (${unlocked.size}/${EcoBadgeCatalog.all.size})",
                style = MaterialTheme.typography.titleMedium
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EcoBadgeCatalog.all.chunked(2).forEach { rowBadges ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowBadges.forEach { badge ->
                            val isUnlocked = badge.id in unlocked
                            DuoCard(
                                modifier = Modifier.weight(1f),
                                borderColor = if (isUnlocked) DuoGold else MaterialTheme.colorScheme.outline
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(if (isUnlocked) DuoGold else MaterialTheme.colorScheme.outline),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EmojiEvents,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = badge.title,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = badge.requirementLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isUnlocked) DuoOrange else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            DuoOutlinedButton(
                text = "Sign Out",
                icon = Icons.AutoMirrored.Filled.Logout,
                accentColor = DuoRed,
                onClick = {
                    onDismiss()
                    onSignOut()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sign_out_button")
            )

            Spacer(Modifier.height(20.dp))
        }
    }
}
