package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.core.LocalAccountSessionStore
import com.example.core.authStateFlow
import com.example.core.signOutUser
import com.example.data.PendingSignUpProfile
import com.example.data.UiState
import com.example.ui.components.EcoCelebrationBurst
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.EcoStudioScreen
import com.example.ui.screens.HomeGroveScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.ProfileSettingsSheet
import com.example.ui.screens.TreeDetailScreen
import com.example.ui.theme.DuoBlue
import com.example.ui.theme.DuoGreen
import com.example.ui.theme.DuoOrange
import com.example.ui.theme.DuoPurple
import com.example.viewmodel.EcoAiViewModel
import com.example.viewmodel.MitiGrowViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private enum class MitiDestination(
    val routeTag: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val accentColor: Color
) {
    GROVE("nav_grove", R.string.nav_grove, Icons.Filled.Park, Icons.Outlined.Park, DuoGreen),
    MARKET("nav_market", R.string.nav_market, Icons.Filled.Storefront, Icons.Outlined.Storefront, DuoOrange),
    COMMUNITY("nav_community", R.string.nav_community, Icons.Filled.Groups, Icons.Outlined.Groups, DuoBlue),
    STUDIO("nav_studio", R.string.nav_studio, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, DuoPurple)
}

@Composable
fun MitiGrowApp() {
    val context = LocalContext.current
    val auth = Firebase.auth
    val sessionStore = remember(context) { LocalAccountSessionStore(context) }

    val firebaseUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val localSession by sessionStore.activeSessionFlow.collectAsStateWithLifecycle(initialValue = null)
    var pendingSignUpProfile by remember { mutableStateOf<PendingSignUpProfile?>(null) }

    when {
        firebaseUser != null -> {
            val user = firebaseUser!!
            key("cloud_${user.uid}") {
                AuthenticatedMitiGrowShell(
                    currentUserId = user.uid,
                    initialDisplayName = user.displayName ?: "Eco Grower",
                    isLocalAccount = false,
                    pendingSignUpProfile = pendingSignUpProfile,
                    sessionStore = sessionStore
                )
            }
        }

        localSession != null -> {
            val session = localSession!!
            key("local_${session.userId}") {
                AuthenticatedMitiGrowShell(
                    currentUserId = session.userId,
                    initialDisplayName = session.displayName,
                    isLocalAccount = true,
                    pendingSignUpProfile = PendingSignUpProfile(
                        displayName = session.displayName,
                        accountType = session.accountType,
                        nurseryName = session.nurseryName,
                        location = session.location
                    ),
                    sessionStore = sessionStore
                )
            }
        }

        else -> {
            AuthScreen(
                onGoogleAuthSuccess = { pending ->
                    pendingSignUpProfile = pending
                },
                onLocalAuthSuccess = { /* LocalAccountSessionStore flow reactively switches to AuthenticatedMitiGrowShell */ }
            )
        }
    }
}

@Composable
private fun AuthenticatedMitiGrowShell(
    currentUserId: String,
    initialDisplayName: String,
    isLocalAccount: Boolean,
    pendingSignUpProfile: PendingSignUpProfile?,
    sessionStore: LocalAccountSessionStore
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val mainViewModel: MitiGrowViewModel = viewModel(
        key = "${if (isLocalAccount) "local" else "cloud"}_$currentUserId",
        factory = MitiGrowViewModel.provideFactory(
            context = context,
            userId = currentUserId,
            displayName = initialDisplayName,
            isLocalAccount = isLocalAccount,
            pendingSignUpProfile = pendingSignUpProfile
        )
    )
    val aiViewModel: EcoAiViewModel = viewModel(key = "ai_$currentUserId")

    val profileState by mainViewModel.userProfileState.collectAsStateWithLifecycle()
    val treesState by mainViewModel.treesState.collectAsStateWithLifecycle()
    val activitiesState by mainViewModel.activitiesState.collectAsStateWithLifecycle()
    val redemptionsState by mainViewModel.redemptionsState.collectAsStateWithLifecycle()
    val leaderboardState by mainViewModel.leaderboardState.collectAsStateWithLifecycle()
    val marketplaceState by mainViewModel.marketplaceState.collectAsStateWithLifecycle()
    val eventsState by mainViewModel.eventsState.collectAsStateWithLifecycle()
    val selectedTreeId by mainViewModel.selectedTreeId.collectAsStateWithLifecycle()
    val selectedTreeLogsState by mainViewModel.selectedTreeLogsState.collectAsStateWithLifecycle()
    val reminderSettings by mainViewModel.reminderSettings.collectAsStateWithLifecycle()
    val celebrationMessage by mainViewModel.celebrationMessage.collectAsStateWithLifecycle()
    val isBusy by mainViewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(mainViewModel) {
        mainViewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentDestination by rememberSaveable { mutableStateOf(MitiDestination.GROVE) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var prefilledArtPrompt by remember { mutableStateOf<String?>(null) }

    val profile = (profileState as? UiState.Success)?.data
    val trees = (treesState as? UiState.Success)?.data.orEmpty()
    val selectedTree = remember(trees, selectedTreeId) {
        trees.firstOrNull { it.id == selectedTreeId }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (selectedTree != null) {
            TreeDetailScreen(
                tree = selectedTree,
                logsState = selectedTreeLogsState,
                isBusy = isBusy,
                onBack = { mainViewModel.selectTree(null) },
                onLogCare = { actionType, heightCm, healthStatus, note ->
                    mainViewModel.logTreeCare(selectedTree, actionType, heightCm, healthStatus, note)
                },
                onVisualizeInStudio = { tree ->
                    prefilledArtPrompt = "A majestic mature ${tree.species} tree named ${tree.name} flourishing in ${tree.locationName.ifBlank { "a sunlit grove" }}"
                    mainViewModel.selectTree(null)
                    currentDestination = MitiDestination.STUDIO
                },
                onDeleteTree = { mainViewModel.deleteTree(selectedTree.id) }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            Column {
                                HorizontalDivider(
                                    thickness = 2.dp,
                                    color = MaterialTheme.colorScheme.outline
                                )
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    MitiDestination.entries.forEach { dest ->
                                        val selected = currentDestination == dest
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentDestination = dest },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            },
                                            label = { Text(stringResource(dest.labelRes)) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = dest.accentColor,
                                                selectedTextColor = dest.accentColor,
                                                indicatorColor = dest.accentColor.copy(alpha = 0.16f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag(dest.routeTag)
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                MitiDestination.entries.forEach { dest ->
                                    val selected = currentDestination == dest
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { currentDestination = dest },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(dest.labelRes)) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = dest.accentColor,
                                            selectedTextColor = dest.accentColor,
                                            indicatorColor = dest.accentColor.copy(alpha = 0.16f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(dest.routeTag)
                                    )
                                }
                            }
                        }

                        when (currentDestination) {
                            MitiDestination.GROVE -> {
                                HomeGroveScreen(
                                    profileState = profileState,
                                    treesState = treesState,
                                    activitiesState = activitiesState,
                                    reminderSettings = reminderSettings,
                                    isBusy = isBusy,
                                    onOpenProfile = { showProfileSheet = true },
                                    onOpenTreeDetail = { treeId -> mainViewModel.selectTree(treeId) },
                                    onPlantTree = { name, species, loc, height, notes ->
                                        mainViewModel.plantTree(name, species, loc, height, notes)
                                    },
                                    onQuickWaterTree = { tree ->
                                        mainViewModel.logTreeCare(
                                            tree = tree,
                                            actionType = "WATERING",
                                            newHeightCm = tree.heightCm,
                                            healthStatus = "THRIVING",
                                            note = "Daily watering"
                                        )
                                    },
                                    onLogEcoHabit = { cat, title, desc, pts ->
                                        mainViewModel.logEcoHabit(cat, title, desc, pts)
                                    },
                                    onConvertPointsToCoins = { mainViewModel.growPointsIntoCoins(100L) },
                                    onOpenAiCoach = { currentDestination = MitiDestination.STUDIO }
                                )
                            }

                            MitiDestination.MARKET -> {
                                MarketplaceScreen(
                                    profile = profile,
                                    itemsState = marketplaceState,
                                    redemptionsState = redemptionsState,
                                    isBusy = isBusy,
                                    onCreateListing = { title, desc, cat, coins, cashLabel, stock ->
                                        mainViewModel.createMarketplaceListing(title, desc, cat, coins, cashLabel, stock)
                                    },
                                    onRedeemItem = { item -> mainViewModel.redeemMarketplaceItem(item) },
                                    onOpenNurseryAccountSetup = { showProfileSheet = true }
                                )
                            }

                            MitiDestination.COMMUNITY -> {
                                CommunityScreen(
                                    currentUserId = currentUserId,
                                    profile = profile,
                                    eventsState = eventsState,
                                    leaderboardState = leaderboardState,
                                    isBusy = isBusy,
                                    onCreateEvent = { group, title, desc, loc, dateLabel, type ->
                                        mainViewModel.createCommunityEvent(group, title, desc, loc, dateLabel, type)
                                    },
                                    onToggleJoinEvent = { event -> mainViewModel.toggleJoinEvent(event) }
                                )
                            }

                            MitiDestination.STUDIO -> {
                                EcoStudioScreen(
                                    aiViewModel = aiViewModel,
                                    profile = profile,
                                    trees = trees,
                                    prefilledArtPrompt = prefilledArtPrompt,
                                    onClearPrefilledArtPrompt = { prefilledArtPrompt = null },
                                    onCompleteMissionAsHabit = { cat, title, desc, pts ->
                                        mainViewModel.logEcoHabit(cat, title, desc, pts)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        EcoCelebrationBurst(celebrationMessage = celebrationMessage)
    }

    if (showProfileSheet) {
        ProfileSettingsSheet(
            profile = profile,
            reminderSettings = reminderSettings,
            isBusy = isBusy,
            onDismiss = { showProfileSheet = false },
            onSaveProfile = { name, type, nursery, loc ->
                mainViewModel.updateProfile(name, type, nursery, loc)
            },
            onUpdateReminder = { enabled, hour, minute ->
                mainViewModel.updateDailyReminder(enabled, hour, minute)
            },
            onSignOut = {
                if (isLocalAccount) {
                    scope.launch { sessionStore.clearSession() }
                } else {
                    signOutUser(credentialManager = credentialManager, scope = scope)
                }
            }
        )
    }
}
