package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Compost
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Forest
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Nature
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import com.example.core.ReminderSettings
import com.example.data.EcoActivity
import com.example.data.EcoFormatters
import com.example.data.PlantedTree
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.ui.components.BouncingMascot
import com.example.ui.components.DuoButton
import com.example.ui.components.DuoCard
import com.example.ui.components.DuoOutlinedButton
import com.example.ui.components.DuoPathNode
import com.example.ui.components.DuoProgressBar
import com.example.ui.components.DuoTopHud
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoBlueShadow
import com.example.ui.theme.DuoGold
import com.example.ui.theme.DuoGoldShadow
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoGreenShadow
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoOrangeShadow
import com.example.ui.theme.DuoPurple
import com.example.ui.theme.DuoPurpleShadow
import com.example.ui.theme.FredokaFontFamily
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeGroveScreen(
    profileState: UiState<UserProfile?>,
    treesState: UiState<List<PlantedTree>>,
    activitiesState: UiState<List<EcoActivity>>,
    reminderSettings: ReminderSettings,
    isBusy: Boolean,
    onOpenProfile: () -> Unit,
    onOpenTreeDetail: (String) -> Unit,
    onPlantTree: (name: String, species: String, location: String, heightCm: Long, notes: String) -> Unit,
    onQuickWaterTree: (PlantedTree) -> Unit,
    onLogEcoHabit: (category: String, title: String, description: String, points: Long) -> Unit,
    onConvertPointsToCoins: () -> Unit,
    onOpenAiCoach: () -> Unit
) {
    var showPlantDialog by remember { mutableStateOf(false) }
    var showHabitDialog by remember { mutableStateOf(false) }
    var quickActionTree by remember { mutableStateOf<PlantedTree?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val trees = (treesState as? UiState.Success)?.data.orEmpty()
    val activities = (activitiesState as? UiState.Success)?.data.orEmpty()

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                DuoTopHud(
                    treesCount = (profile?.treesPlantedCount ?: trees.size.toLong()).toInt(),
                    streakDays = (profile?.currentStreak ?: 0L).toInt(),
                    ecoCoins = (profile?.ecoCoins ?: 0L).toInt(),
                    onProfileClick = onOpenProfile
                )
            }

            // Compact Points -> Eco-Coins Progress Card
            item {
                val points = profile?.ecoPoints ?: 0L
                val progress = (points.coerceAtMost(100L) / 100f)
                val canGrow = points >= 100L

                DuoCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    borderColor = if (canGrow) DuoGold else MaterialTheme.colorScheme.outline
                ) {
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
                                imageVector = Icons.Filled.MonetizationOn,
                                contentDescription = null,
                                tint = DuoGold,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = "$points XP",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (canGrow) {
                            DuoButton(
                                text = "+10 Coins",
                                onClick = onConvertPointsToCoins,
                                enabled = !isBusy,
                                containerColor = DuoGold,
                                shadowColor = DuoGoldShadow,
                                contentColor = Color(0xFF3A2900),
                                modifier = Modifier.testTag("grow_coins_button")
                            )
                        } else {
                            Text(
                                text = "${points.coerceAtMost(100L)}/100",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    DuoProgressBar(
                        progress = progress,
                        fillColor = if (canGrow) DuoGold else DuoGreen,
                        height = 14.dp
                    )
                }
            }

            // Daily Eco-Habits Quick Tiles
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        QuickHabitTile(
                            label = "Sort",
                            pointsLabel = "+20",
                            icon = Icons.Filled.DeleteSweep,
                            color = DuoBlue,
                            shadowColor = DuoBlueShadow,
                            enabled = !isBusy,
                            onClick = { onLogEcoHabit("WASTE_SORTING", "Sorted waste", "", 20L) },
                            modifier = Modifier.testTag("quick_habit_sort")
                        )
                    }
                    item {
                        QuickHabitTile(
                            label = "Compost",
                            pointsLabel = "+20",
                            icon = Icons.Filled.Compost,
                            color = DuoGreen,
                            shadowColor = DuoGreenShadow,
                            enabled = !isBusy,
                            onClick = { onLogEcoHabit("COMPOSTING", "Composted organics", "", 20L) },
                            modifier = Modifier.testTag("quick_habit_compost")
                        )
                    }
                    item {
                        QuickHabitTile(
                            label = "Recycle",
                            pointsLabel = "+20",
                            icon = Icons.Filled.Recycling,
                            color = DuoOrange,
                            shadowColor = DuoOrangeShadow,
                            enabled = !isBusy,
                            onClick = { onLogEcoHabit("RECYCLING", "Recycled plastics", "", 20L) },
                            modifier = Modifier.testTag("quick_habit_recycle")
                        )
                    }
                    item {
                        QuickHabitTile(
                            label = "Clean-Up",
                            pointsLabel = "+25",
                            icon = Icons.Filled.CleaningServices,
                            color = DuoPurple,
                            shadowColor = DuoPurpleShadow,
                            enabled = !isBusy,
                            onClick = { onLogEcoHabit("CLEANUP", "Local clean-up", "", 25L) },
                            modifier = Modifier.testTag("quick_habit_cleanup")
                        )
                    }
                    item {
                        QuickHabitTile(
                            label = "Custom",
                            pointsLabel = "+",
                            icon = Icons.Filled.Add,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowColor = MaterialTheme.colorScheme.outline,
                            enabled = !isBusy,
                            onClick = { showHabitDialog = true },
                            modifier = Modifier.testTag("log_habit_button")
                        )
                    }
                }
            }

            // Duolingo Unit Banner for the Living Grove Path
            item {
                GroveUnitBanner(
                    treesCount = trees.size,
                    onPlantClick = { showPlantDialog = true },
                    onAiCoachClick = onOpenAiCoach
                )
            }

            // Winding Duolingo Grove Path
            when (treesState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = DuoGreen)
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        DuoCard(modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(
                                text = treesState.message,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    item {
                        WindingGrovePath(
                            trees = trees,
                            onTreeTap = { quickActionTree = it },
                            onPlantTap = { showPlantDialog = true }
                        )
                    }
                }
            }

            // Recent Activity Feed (compact, zero prose)
            if (activities.isNotEmpty()) {
                item {
                    Text(
                        text = "Recent",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
                items(activities.take(5), key = { it.id }) { act ->
                    DuoCard(modifier = Modifier.padding(horizontal = 16.dp)) {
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
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(DuoGreen.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Eco,
                                        contentDescription = null,
                                        tint = DuoGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = act.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = act.activityDate,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = DuoGreen.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = "+${act.pointsEarned} XP",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DuoGreenShadow,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Tree Action Bottom Sheet (Water or Open Growth Journal)
    val selectedForSheet = quickActionTree
    if (selectedForSheet != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { quickActionTree = null },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = selectedForSheet.name,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${selectedForSheet.species} • ${selectedForSheet.heightCm} cm",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = stageAccentColor(selectedForSheet.stage).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = EcoFormatters.stageLabel(selectedForSheet.stage),
                            style = MaterialTheme.typography.labelMedium,
                            color = stageAccentColor(selectedForSheet.stage),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                DuoProgressBar(
                    progress = EcoFormatters.stageProgress(selectedForSheet.stage),
                    fillColor = stageAccentColor(selectedForSheet.stage),
                    height = 14.dp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DuoButton(
                        text = "Water +15",
                        icon = Icons.Filled.WaterDrop,
                        containerColor = DuoBlue,
                        shadowColor = DuoBlueShadow,
                        enabled = !isBusy,
                        onClick = {
                            onQuickWaterTree(selectedForSheet)
                            quickActionTree = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("water_tree_${selectedForSheet.id}")
                    )
                    DuoOutlinedButton(
                        text = "Journal",
                        accentColor = DuoGreen,
                        onClick = {
                            val id = selectedForSheet.id
                            quickActionTree = null
                            onOpenTreeDetail(id)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("open_tree_${selectedForSheet.id}")
                    )
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showPlantDialog) {
        PlantTreeDialog(
            onDismiss = { showPlantDialog = false },
            onSave = { name, species, loc, height, notes ->
                showPlantDialog = false
                onPlantTree(name, species, loc, height, notes)
            }
        )
    }

    if (showHabitDialog) {
        LogEcoHabitDialog(
            onDismiss = { showHabitDialog = false },
            onSave = { category, title, desc, pts ->
                showHabitDialog = false
                onLogEcoHabit(category, title, desc, pts)
            }
        )
    }
}

@Composable
private fun GroveUnitBanner(
    treesCount: Int,
    onPlantClick: () -> Unit,
    onAiCoachClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(DuoGreenShadow)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(DuoGreen)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "GROVE PATH",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(
                    text = "$treesCount ${if (treesCount == 1) "Tree" else "Trees"}",
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.22f),
                    border = BorderStroke(2.dp, Color.White.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onAiCoachClick)
                        .testTag("open_ai_coach_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "AI Studio",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onPlantClick)
                        .testTag("plant_tree_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Plant Tree",
                            tint = DuoGreenShadow,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WindingGrovePath(
    trees: List<PlantedTree>,
    onTreeTap: (PlantedTree) -> Unit,
    onPlantTap: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        trees.forEachIndexed { index, tree ->
            val xShift = (sin(index * 1.15f) * 74f).dp
            val accent = stageAccentColor(tree.stage)
            val shadow = stageShadowColor(tree.stage)

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                // Playful mascot watching from the opposite side of the path on row 0
                if (index == 0) {
                    BouncingMascot(
                        size = 86.dp,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 22.dp)
                    )
                }

                DuoPathNode(
                    icon = stageIcon(tree.stage),
                    label = tree.name,
                    badgeText = "${tree.heightCm}cm",
                    nodeColor = accent,
                    shadowColor = shadow,
                    pulsing = index == 0,
                    onClick = { onTreeTap(tree) },
                    modifier = Modifier
                        .offset(x = xShift)
                        .testTag("tree_card_${tree.id}")
                )
            }

            // Stepping dots between nodes
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.outline)
                    )
                }
            }
        }

        // Plant Next Tree Node directly on the winding path
        val plantShift = (sin(trees.size * 1.15f) * 74f).dp
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (trees.isEmpty()) {
                BouncingMascot(
                    size = 100.dp,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 24.dp)
                )
            }
            DuoPathNode(
                icon = Icons.Filled.Add,
                label = "Plant",
                badgeText = "+50",
                nodeColor = DuoGreen,
                shadowColor = DuoGreenShadow,
                pulsing = trees.isEmpty(),
                onClick = onPlantTap,
                modifier = Modifier
                    .offset(x = plantShift)
                    .testTag("path_plant_node")
            )
        }
    }
}

@Composable
private fun QuickHabitTile(
    label: String,
    pointsLabel: String,
    icon: ImageVector,
    color: Color,
    shadowColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val dy by animateDpAsState(
        targetValue = if (pressed && enabled) 4.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "habit_tile_press"
    )

    Box(
        modifier = modifier
            .width(86.dp)
            .height(92.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(shadowColor)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .offset(y = dy)
                .padding(bottom = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(color)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = pointsLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

private fun stageAccentColor(stage: String): Color = when (stage) {
    "SEEDLING" -> DuoGreen
    "SAPLING" -> DuoBlue
    "YOUNG_TREE" -> DuoOrange
    "MATURE" -> DuoGold
    else -> DuoGreen
}

private fun stageShadowColor(stage: String): Color = when (stage) {
    "SEEDLING" -> DuoGreenShadow
    "SAPLING" -> DuoBlueShadow
    "YOUNG_TREE" -> DuoOrangeShadow
    "MATURE" -> DuoGoldShadow
    else -> DuoGreenShadow
}

private fun stageIcon(stage: String): ImageVector = when (stage) {
    "SEEDLING" -> Icons.Filled.Spa
    "SAPLING" -> Icons.Filled.Nature
    "YOUNG_TREE" -> Icons.Filled.Park
    "MATURE" -> Icons.Filled.Forest
    else -> Icons.Filled.Spa
}

@Composable
private fun PlantTreeDialog(
    onDismiss: () -> Unit,
    onSave: (name: String, species: String, location: String, heightCm: Long, notes: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var species by remember { mutableStateOf("Croton megalocarpus") }
    var location by remember { mutableStateOf("") }
    var heightText by remember { mutableStateOf("25") }
    var notes by remember { mutableStateOf("") }

    val quickSpecies = listOf("Croton", "Avocado", "Acacia", "Mango", "Baobab", "Moringa")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Plant Tree", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tree name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tree_name_input")
                )
                OutlinedTextField(
                    value = species,
                    onValueChange = { species = it },
                    label = { Text("Species") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tree_species_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickSpecies) { sp ->
                        FilterChip(
                            selected = species.contains(sp, ignoreCase = true),
                            onClick = { species = sp },
                            label = { Text(sp) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = location,
                        onValueChange = { location = it },
                        label = { Text("Location") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter(Char::isDigit) },
                        label = { Text("cm") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.9f)
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Note") },
                    maxLines = 2,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            DuoButton(
                text = "Plant",
                enabled = name.trim().isNotEmpty() && species.trim().isNotEmpty(),
                onClick = {
                    val h = heightText.toLongOrNull()?.coerceIn(1L, 5000L) ?: 25L
                    onSave(name.trim(), species.trim(), location.trim(), h, notes.trim())
                },
                modifier = Modifier.testTag("confirm_plant_tree_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LogEcoHabitDialog(
    onDismiss: () -> Unit,
    onSave: (category: String, title: String, description: String, points: Long) -> Unit
) {
    val categories = listOf(
        "WASTE_SORTING" to "Sort",
        "COMPOSTING" to "Compost",
        "RECYCLING" to "Recycle",
        "CLEANUP" to "Clean-Up",
        "TREE_CARE" to "Tree Care"
    )
    var selectedCategory by remember { mutableStateOf("WASTE_SORTING") }
    var title by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Eco Habit", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { (key, label) ->
                        FilterChip(
                            selected = selectedCategory == key,
                            onClick = { selectedCategory = key },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Activity") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("habit_title_input")
                )
            }
        },
        confirmButton = {
            DuoButton(
                text = "Log +20 XP",
                enabled = title.trim().isNotEmpty(),
                onClick = { onSave(selectedCategory, title.trim(), "", 20L) },
                modifier = Modifier.testTag("confirm_log_habit_button")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
