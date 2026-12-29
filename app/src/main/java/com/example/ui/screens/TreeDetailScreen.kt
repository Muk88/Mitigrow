package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.Height
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Nature
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.EcoFormatters
import com.example.data.GrowthLog
import com.example.data.PlantedTree
import com.example.data.UiState
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoProgressBar
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoGold
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenShadow
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoPurple
import com.example.ui.theme.DuoPurpleShadow
import com.example.ui.theme.DuoRed
import com.example.ui.theme.DuoRedShadow
import com.example.ui.theme.FredokaFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TreeDetailScreen(
    tree: PlantedTree,
    logsState: UiState<List<GrowthLog>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onLogCare: (actionType: String, heightCm: Long, healthStatus: String, note: String) -> Unit,
    onVisualizeInStudio: (PlantedTree) -> Unit,
    onDeleteTree: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showCareDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val stageColor = when (tree.stage) {
        "SEEDLING" -> DuoGreen
        "SAPLING" -> DuoBlue
        "YOUNG_TREE" -> DuoOrange
        "MATURE" -> DuoGold
        else -> DuoGreen
    }
    val stageIcon = when (tree.stage) {
        "SEEDLING" -> Icons.Filled.Spa
        "SAPLING" -> Icons.Filled.Nature
        "YOUNG_TREE" -> Icons.Filled.Park
        "MATURE" -> Icons.Filled.Forest
        else -> Icons.Filled.Spa
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = tree.name,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("tree_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_tree_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove tree",
                            tint = DuoRed
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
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
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tactile Tree Status Hero Card
                item {
                    DuoCard(borderColor = stageColor) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(stageColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = stageIcon,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(38.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${tree.heightCm} cm",
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.displaySmall,
                                    color = stageColor
                                )
                                Text(
                                    text = tree.species,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (tree.locationName.isNotBlank()) {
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
                                            text = tree.locationName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = EcoFormatters.stageLabel(tree.stage),
                                style = MaterialTheme.typography.labelLarge,
                                color = stageColor
                            )
                            Text(
                                text = "${tree.careCount} check-ins • ${EcoFormatters.healthLabel(tree.healthStatus)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        DuoProgressBar(
                            progress = EcoFormatters.stageProgress(tree.stage),
                            fillColor = stageColor,
                            height = 14.dp
                        )
                    }
                }

                // Action Buttons
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DuoButton(
                            text = "Log Care",
                            icon = Icons.Filled.WaterDrop,
                            enabled = !isBusy,
                            containerColor = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            onClick = { showCareDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("log_tree_care_button")
                        )
                        DuoButton(
                            text = "Art Studio",
                            icon = Icons.Filled.AutoAwesome,
                            containerColor = DuoPurple,
                            shadowColor = DuoPurpleShadow,
                            onClick = { onVisualizeInStudio(tree) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("visualize_tree_button")
                        )
                    }
                }

                item {
                    Text(
                        text = "Timeline",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                when (logsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = DuoGreen)
                            }
                        }
                    }

                    is UiState.Error -> {
                        item {
                            Text(text = logsState.message, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    is UiState.Success -> {
                        items(logsState.data, key = { it.id }) { log ->
                            DuoCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(DuoBlue.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Height,
                                                contentDescription = null,
                                                tint = DuoBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = log.actionType.lowercase().replace('_', ' ')
                                                    .replaceFirstChar { it.uppercase() },
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "${log.heightCm} cm",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = DuoGreen.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "+${log.pointsEarned} XP",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DuoGreenShadow,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (log.note.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = log.note,
                                        style = MaterialTheme.typography.bodySmall,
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

    if (showCareDialog) {
        LogTreeCareDialog(
            currentHeightCm = tree.heightCm,
            currentHealth = tree.healthStatus,
            onDismiss = { showCareDialog = false },
            onSave = { actionType, heightCm, healthStatus, note ->
                showCareDialog = false
                onLogCare(actionType, heightCm, healthStatus, note)
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove ${tree.name}?", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
            confirmButton = {
                DuoButton(
                    text = "Remove",
                    containerColor = DuoRed,
                    shadowColor = DuoRedShadow,
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteTree()
                    },
                    modifier = Modifier.testTag("confirm_delete_tree_button")
                )
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LogTreeCareDialog(
    currentHeightCm: Long,
    currentHealth: String,
    onDismiss: () -> Unit,
    onSave: (actionType: String, heightCm: Long, healthStatus: String, note: String) -> Unit
) {
    val actions = listOf(
        "WATERING" to "Water",
        "MEASUREMENT" to "Measure",
        "MULCHING" to "Mulch",
        "MILESTONE" to "Milestone"
    )
    val healthOptions = listOf(
        "THRIVING" to "Thriving",
        "NEEDS_WATER" to "Thirsty",
        "NEEDS_CARE" to "Care"
    )
    var actionType by remember { mutableStateOf("WATERING") }
    var healthStatus by remember { mutableStateOf(currentHealth) }
    var heightText by remember { mutableStateOf(currentHeightCm.toString()) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Care", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(actions) { (key, label) ->
                        FilterChip(
                            selected = actionType == key,
                            onClick = { actionType = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = heightText,
                    onValueChange = { heightText = it.filter(Char::isDigit) },
                    label = { Text("Height (cm)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("care_height_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(healthOptions) { (key, label) ->
                        FilterChip(
                            selected = healthStatus == key,
                            onClick = { healthStatus = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            DuoButton(
                text = "Save",
                onClick = {
                    val h = heightText.toLongOrNull()?.coerceIn(1L, 5000L) ?: currentHeightCm
                    onSave(actionType, h, healthStatus, note.trim())
                },
                modifier = Modifier.testTag("confirm_tree_care_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
