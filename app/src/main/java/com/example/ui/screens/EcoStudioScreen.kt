package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.BotanicalImageResolution
import com.example.data.PlantedTree
import com.example.data.UserProfile
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoOutlinedButton
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoBlueShadow
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenShadow
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoOrangeShadow
import com.example.ui.theme.DuoPurple
import com.example.ui.theme.DuoPurpleShadow
import com.example.ui.theme.FredokaFontFamily
import com.example.viewmodel.BotanicalArtUiState
import com.example.viewmodel.EcoAiViewModel
import com.example.viewmodel.MissionUiState
import com.example.viewmodel.PhotoDiagnosisUiState

@Composable
fun EcoStudioScreen(
    aiViewModel: EcoAiViewModel,
    profile: UserProfile?,
    trees: List<PlantedTree>,
    prefilledArtPrompt: String?,
    onClearPrefilledArtPrompt: () -> Unit,
    onCompleteMissionAsHabit: (category: String, title: String, description: String, points: Long) -> Unit
) {
    val context = LocalContext.current

    val messages by aiViewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by aiViewModel.streamingReply.collectAsStateWithLifecycle()
    val coachLoading by aiViewModel.coachLoading.collectAsStateWithLifecycle()
    val coachError by aiViewModel.coachError.collectAsStateWithLifecycle()
    val missionState by aiViewModel.missionState.collectAsStateWithLifecycle()
    val photoState by aiViewModel.photoDiagnosisState.collectAsStateWithLifecycle()
    val selectedResolution by aiViewModel.selectedResolution.collectAsStateWithLifecycle()
    val artState by aiViewModel.artState.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf("COACH") } // COACH | SCAN | ART
    var chatInput by remember { mutableStateOf("") }
    var artPrompt by remember {
        mutableStateOf("A flourishing indigenous Croton tree in golden morning sunlight")
    }
    var scannedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(prefilledArtPrompt) {
        if (!prefilledArtPrompt.isNullOrBlank()) {
            artPrompt = prefilledArtPrompt
            activeTab = "ART"
            onClearPrefilledArtPrompt()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }.getOrNull()
            if (bitmap != null) {
                scannedBitmap = bitmap
                val summary = trees.firstOrNull()?.let { "${it.name} (${it.species}, ${it.heightCm}cm)" }
                    ?: "Young planted tree"
                aiViewModel.analyzeTreePhoto(bitmap, summary)
            }
        }
    }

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
                Text(
                    text = "AI Studio",
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // 3 Tactile Mode Buttons: Coach | Scan | Art
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioTabButton(
                        label = "Coach",
                        selected = activeTab == "COACH",
                        color = DuoGreen,
                        shadow = DuoGreenShadow,
                        onClick = { activeTab = "COACH" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_tab_coach")
                    )
                    StudioTabButton(
                        label = "Scan",
                        selected = activeTab == "SCAN",
                        color = DuoBlue,
                        shadow = DuoBlueShadow,
                        onClick = { activeTab = "SCAN" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_tab_scan")
                    )
                    StudioTabButton(
                        label = "Art",
                        selected = activeTab == "ART",
                        color = DuoPurple,
                        shadow = DuoPurpleShadow,
                        onClick = { activeTab = "ART" },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_tab_art")
                    )
                }
            }

            when (activeTab) {
                "COACH" -> {
                    // Daily Quest Generator Card
                    item {
                        DuoCard(borderColor = DuoOrange) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = DuoOrange,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Text(
                                        text = "Daily Quest",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                DuoButton(
                                    text = "New",
                                    containerColor = DuoOrange,
                                    shadowColor = DuoOrangeShadow,
                                    loading = missionState is MissionUiState.Loading,
                                    onClick = {
                                        val ctx = "${trees.size} trees, ${profile?.currentStreak ?: 0}d streak, ${profile?.location.orEmpty()}"
                                        aiViewModel.generateDailyMission(ctx)
                                    },
                                    modifier = Modifier.testTag("generate_mission_button")
                                )
                            }

                            when (val m = missionState) {
                                is MissionUiState.Success -> {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = m.mission.title,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = m.mission.actionStep,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    DuoButton(
                                        text = "Complete +${m.mission.suggestedPoints} XP",
                                        onClick = {
                                            onCompleteMissionAsHabit(
                                                m.mission.category,
                                                m.mission.title,
                                                m.mission.actionStep,
                                                m.mission.suggestedPoints
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("complete_mission_button")
                                    )
                                }

                                is MissionUiState.Error -> {
                                    Spacer(Modifier.height(6.dp))
                                    Text(m.message, color = MaterialTheme.colorScheme.error)
                                }

                                else -> Unit
                            }
                        }
                    }

                    // Coach Chat Bubbles
                    items(messages, key = { it.id }) { msg ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = if (msg.fromUser) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 18.dp,
                                    topEnd = 18.dp,
                                    bottomStart = if (msg.fromUser) 18.dp else 4.dp,
                                    bottomEnd = if (msg.fromUser) 4.dp else 18.dp
                                ),
                                color = if (msg.fromUser) DuoGreen else MaterialTheme.colorScheme.surface,
                                border = if (msg.fromUser) null else androidx.compose.foundation.BorderStroke(
                                    2.dp,
                                    MaterialTheme.colorScheme.outline
                                ),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (msg.fromUser) Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }

                    if (!streamingReply.isNullOrBlank()) {
                        item {
                            DuoCard(borderColor = DuoGreen) {
                                Text(
                                    text = streamingReply.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    if (coachError != null) {
                        item {
                            Text(
                                text = coachError.orEmpty(),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = chatInput,
                                onValueChange = { chatInput = it },
                                placeholder = { Text("Ask Eco Coach...") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("coach_chat_input")
                            )
                            Surface(
                                shape = CircleShape,
                                color = DuoGreen
                            ) {
                                IconButton(
                                    onClick = {
                                        val q = chatInput.trim()
                                        if (q.isNotEmpty()) {
                                            chatInput = ""
                                            aiViewModel.sendCoachMessage(q)
                                        }
                                    },
                                    enabled = !coachLoading && chatInput.isNotBlank(),
                                    modifier = Modifier.testTag("coach_send_button")
                                ) {
                                    if (coachLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = "Send",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                "SCAN" -> {
                    item {
                        DuoButton(
                            text = "Pick Tree Photo",
                            icon = Icons.Filled.CameraAlt,
                            containerColor = DuoBlue,
                            shadowColor = DuoBlueShadow,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_tree_photo_button")
                        )
                    }

                    scannedBitmap?.let { bmp ->
                        item {
                            DuoCard(borderColor = DuoBlue) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Selected tree photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(4f / 3f)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                        }
                    }

                    when (val state = photoState) {
                        is PhotoDiagnosisUiState.Loading -> {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(color = DuoBlue)
                                }
                            }
                        }

                        is PhotoDiagnosisUiState.Streaming -> {
                            item {
                                DuoCard(borderColor = DuoBlue) {
                                    Text(state.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        is PhotoDiagnosisUiState.Success -> {
                            item {
                                DuoCard(borderColor = DuoGreen) {
                                    Text(state.text, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }

                        is PhotoDiagnosisUiState.Error -> {
                            item {
                                DuoCard { Text(state.message, color = MaterialTheme.colorScheme.error) }
                            }
                        }

                        PhotoDiagnosisUiState.Idle -> Unit
                    }
                }

                "ART" -> {
                    item {
                        DuoCard(borderColor = DuoPurple) {
                            OutlinedTextField(
                                value = artPrompt,
                                onValueChange = { artPrompt = it },
                                label = { Text("Tree vision") },
                                maxLines = 3,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("botanical_art_prompt_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BotanicalImageResolution.entries.forEach { res ->
                                    FilterChip(
                                        selected = selectedResolution == res,
                                        onClick = { aiViewModel.setImageResolution(res) },
                                        label = { Text(res.label) },
                                        modifier = Modifier.testTag("art_res_${res.label}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            DuoButton(
                                text = "Generate",
                                icon = Icons.Filled.Palette,
                                containerColor = DuoPurple,
                                shadowColor = DuoPurpleShadow,
                                loading = artState is BotanicalArtUiState.Loading,
                                enabled = artPrompt.isNotBlank() && artState !is BotanicalArtUiState.Loading,
                                onClick = { aiViewModel.generateBotanicalArt(artPrompt) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("generate_art_button")
                            )
                        }
                    }

                    when (val a = artState) {
                        is BotanicalArtUiState.Success -> {
                            item {
                                DuoCard(borderColor = DuoPurple) {
                                    Image(
                                        bitmap = a.bitmap.asImageBitmap(),
                                        contentDescription = a.promptUsed,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(16.dp))
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = a.resolution.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = DuoPurple
                                    )
                                }
                            }
                        }

                        is BotanicalArtUiState.Error -> {
                            item {
                                DuoCard { Text(a.message, color = MaterialTheme.colorScheme.error) }
                            }
                        }

                        else -> Unit
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun StudioTabButton(
    label: String,
    selected: Boolean,
    color: Color,
    shadow: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        DuoButton(
            text = label,
            containerColor = color,
            shadowColor = shadow,
            onClick = onClick,
            modifier = modifier
        )
    } else {
        DuoOutlinedButton(
            text = label,
            accentColor = color,
            onClick = onClick,
            modifier = modifier
        )
    }
}
