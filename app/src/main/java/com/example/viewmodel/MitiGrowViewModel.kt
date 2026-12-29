package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.ReminderPreferences
import com.example.core.ReminderSettings
import com.example.data.CommunityEvent
import com.example.data.EcoActivity
import com.example.data.GrowthLog
import com.example.data.LeaderboardEntry
import com.example.data.MarketplaceItem
import com.example.data.MitiDataSource
import com.example.data.MitiRepository
import com.example.data.PendingSignUpProfile
import com.example.data.PlantedTree
import com.example.data.RedemptionRecord
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.local.LocalMitiRepository
import com.example.data.local.MitiLocalDatabase
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MitiGrowVM"
private const val STOP_TIMEOUT_MS = 5000L

class MitiGrowViewModel(
    private val repository: MitiDataSource,
    private val reminderPreferences: ReminderPreferences,
    val currentUserId: String,
    initialDisplayName: String,
    pendingSignUpProfile: PendingSignUpProfile? = null
) : ViewModel() {

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _celebrationMessage = MutableStateFlow<String?>(null)
    val celebrationMessage: StateFlow<String?> = _celebrationMessage.asStateFlow()

    private val _selectedTreeId = MutableStateFlow<String?>(null)
    val selectedTreeId: StateFlow<String?> = _selectedTreeId.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun triggerCelebration(message: String) {
        viewModelScope.launch {
            _celebrationMessage.value = message
            delay(1450L)
            if (_celebrationMessage.value == message) {
                _celebrationMessage.value = null
            }
        }
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).asUiState("profile")

    val treesState: StateFlow<UiState<List<PlantedTree>>> =
        repository.observeTrees(currentUserId).asUiState("trees")

    val activitiesState: StateFlow<UiState<List<EcoActivity>>> =
        repository.observeEcoActivities(currentUserId).asUiState("eco activities")

    val redemptionsState: StateFlow<UiState<List<RedemptionRecord>>> =
        repository.observeRedemptions(currentUserId).asUiState("vouchers")

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeLeaderboard().asUiState("leaderboard")

    val marketplaceState: StateFlow<UiState<List<MarketplaceItem>>> =
        repository.observeMarketplaceItems().asUiState("marketplace")

    val eventsState: StateFlow<UiState<List<CommunityEvent>>> =
        repository.observeCommunityEvents().asUiState("community events")

    @OptIn(ExperimentalCoroutinesApi::class)
    val selectedTreeLogsState: StateFlow<UiState<List<GrowthLog>>> =
        _selectedTreeId.flatMapLatest { treeId ->
            if (treeId.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                repository.observeGrowthLogs(currentUserId, treeId)
            }
        }.asUiState("growth logs")

    val reminderSettings: StateFlow<ReminderSettings> =
        reminderPreferences.settingsFlow.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = ReminderSettings()
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, pendingSignUpProfile).onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not initialize eco profile.")
            }
        }
    }

    private fun currentProfileOrDefault(): UserProfile {
        val loaded = (userProfileState.value as? UiState.Success)?.data
        return loaded ?: UserProfile(id = currentUserId, userId = currentUserId)
    }

    fun selectTree(treeId: String?) {
        _selectedTreeId.value = treeId
    }

    fun plantTree(
        name: String,
        species: String,
        locationName: String,
        heightCm: Long,
        notes: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.plantNewTree(
                    name = name,
                    species = species,
                    locationName = locationName,
                    heightCm = heightCm,
                    notes = notes,
                    profile = currentProfileOrDefault()
                )
                result.onSuccess {
                    triggerCelebration("+50 XP!")
                    _snackbarEvents.tryEmit("Planted \"$name\"!")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not save tree.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun logTreeCare(
        tree: PlantedTree,
        actionType: String,
        newHeightCm: Long,
        healthStatus: String,
        note: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.logTreeCare(
                    tree = tree,
                    actionType = actionType,
                    newHeightCm = newHeightCm,
                    healthStatus = healthStatus,
                    note = note,
                    profile = currentProfileOrDefault()
                )
                result.onSuccess {
                    val pts = when (actionType) {
                        "MEASUREMENT" -> 25
                        "MILESTONE" -> 35
                        "MULCHING" -> 20
                        else -> 15
                    }
                    triggerCelebration("+$pts XP!")
                    _snackbarEvents.tryEmit("Checked in on ${tree.name}!")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not log tree check-in.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun deleteTree(treeId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.deleteTree(treeId, currentProfileOrDefault())
                result.onSuccess {
                    _selectedTreeId.value = null
                    _snackbarEvents.tryEmit("Tree removed from your grove.")
                    onDeleted()
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not delete tree.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun logEcoHabit(category: String, title: String, description: String, points: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.logEcoHabit(
                    category = category,
                    title = title,
                    description = description,
                    points = points,
                    profile = currentProfileOrDefault()
                )
                result.onSuccess {
                    triggerCelebration("+$points XP!")
                    _snackbarEvents.tryEmit("Logged \"$title\"!")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not log eco habit.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun growPointsIntoCoins(pointsToConvert: Long = 100L) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.growPointsIntoCoins(currentProfileOrDefault(), pointsToConvert)
                result.onSuccess { coins ->
                    triggerCelebration("+$coins Coins!")
                    _snackbarEvents.tryEmit("+$coins Eco-Coins harvested!")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Not enough Eco-Points yet.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateProfile(
        displayName: String,
        accountType: String,
        nurseryName: String,
        location: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.updateAccountProfile(
                    displayName = displayName,
                    accountType = accountType,
                    nurseryName = nurseryName,
                    location = location,
                    currentProfile = currentProfileOrDefault()
                )
                result.onSuccess {
                    val modeLabel = if (accountType == "NURSERY") "Nursery / Farm" else "Individual Grower"
                    _snackbarEvents.tryEmit("Profile updated ($modeLabel mode).")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not update profile.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createMarketplaceListing(
        title: String,
        description: String,
        category: String,
        coinPrice: Long,
        cashPriceLabel: String,
        stockCount: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.createMarketplaceItem(
                    title = title,
                    description = description,
                    category = category,
                    coinPrice = coinPrice,
                    cashPriceLabel = cashPriceLabel,
                    stockCount = stockCount,
                    profile = currentProfileOrDefault()
                )
                result.onSuccess {
                    _snackbarEvents.tryEmit("Published \"$title\" to the Eco Marketplace!")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not publish listing.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun redeemMarketplaceItem(item: MarketplaceItem) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.redeemMarketplaceItem(item, currentProfileOrDefault())
                result.onSuccess { code ->
                    _snackbarEvents.tryEmit("Redeemed ${item.title}! Voucher code: $code")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not complete redemption.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createCommunityEvent(
        groupName: String,
        title: String,
        description: String,
        location: String,
        eventDateLabel: String,
        eventType: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.createCommunityEvent(
                    groupName = groupName,
                    title = title,
                    description = description,
                    location = location,
                    eventDateLabel = eventDateLabel,
                    eventType = eventType,
                    profile = currentProfileOrDefault()
                )
                result.onSuccess {
                    triggerCelebration("+30 XP!")
                    _snackbarEvents.tryEmit("Published \"$title\"!")
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not publish community event.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun toggleJoinEvent(event: CommunityEvent) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.toggleJoinCommunityEvent(event, currentProfileOrDefault())
                result.onSuccess { joined ->
                    if (joined) {
                        triggerCelebration("+30 XP!")
                        _snackbarEvents.tryEmit("Joined ${event.title}!")
                    } else {
                        _snackbarEvents.tryEmit("Updated RSVP.")
                    }
                }.onFailure { err ->
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "Could not update RSVP.")
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun updateDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            reminderPreferences.updateReminder(enabled, hour, minute)
            if (enabled) {
                val hh = hour.toString().padStart(2, '0')
                val mm = minute.toString().padStart(2, '0')
                _snackbarEvents.tryEmit("Daily eco-reminder scheduled for $hh:$mm.")
            } else {
                _snackbarEvents.tryEmit("Daily eco-reminder turned off.")
            }
        }
    }

    companion object {
        fun provideFactory(
            context: Context,
            userId: String,
            displayName: String,
            isLocalAccount: Boolean = false,
            pendingSignUpProfile: PendingSignUpProfile? = null
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val dataSource: MitiDataSource = if (isLocalAccount) {
                    LocalMitiRepository(
                        dao = MitiLocalDatabase.getInstance(appContext).dao(),
                        activeUserId = userId
                    )
                } else {
                    val databaseId = appContext.getString(R.string.firestore_database_id)
                    MitiRepository(FirebaseFirestore.getInstance(databaseId))
                }
                MitiGrowViewModel(
                    repository = dataSource,
                    reminderPreferences = ReminderPreferences(appContext),
                    currentUserId = userId,
                    initialDisplayName = displayName,
                    pendingSignUpProfile = pendingSignUpProfile
                )
            }
        }
    }
}
