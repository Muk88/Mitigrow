package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

class MitiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : MitiDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun yesterdayIso(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun computeNextStreak(lastDate: String, currentStreak: Long): Long {
        val today = todayIso()
        return when {
            lastDate == today -> currentStreak.coerceAtLeast(1L)
            lastDate == yesterdayIso() -> currentStreak + 1L
            else -> 1L
        }
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, op, path)
            }
            throw error
        }

    // --- PROFILE & LEADERBOARD ---

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile stream." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    override suspend fun ensureUserProfile(
        displayName: String,
        pendingProfile: PendingSignUpProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val userPath = "users/$uid"
        return try {
            val chosenName = pendingProfile?.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: displayName.trim().ifBlank { "Eco Grower" }
            val safeName = chosenName.take(60)
            val safeType = if (pendingProfile?.accountType == "NURSERY") "NURSERY" else "GROWER"
            val safeNursery = (pendingProfile?.nurseryName ?: "").trim().take(80)
            val safeLocation = (pendingProfile?.location ?: "").trim().ifBlank { "East Africa" }.take(80)
            val initialBadges = if (safeType == "NURSERY") listOf("nursery_partner") else emptyList()

            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "accountType" to safeType,
                    "nurseryName" to safeNursery,
                    "location" to safeLocation,
                    "ecoPoints" to 25L,
                    "ecoCoins" to 5L,
                    "currentStreak" to 1L,
                    "longestStreak" to 1L,
                    "treesPlantedCount" to 0L,
                    "wasteActionsCount" to 0L,
                    "lastActivityDate" to todayIso(),
                    "badges" to initialBadges,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()
                syncLeaderboardDoc(
                    uid = uid,
                    displayName = if (safeType == "NURSERY" && safeNursery.isNotBlank()) safeNursery else safeName,
                    accountType = safeType,
                    location = safeLocation,
                    ecoPoints = 25L,
                    currentStreak = 1L,
                    treesPlantedCount = 0L
                )
            } else {
                val existingProfile = snapshot.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingProfile != null) {
                    if (pendingProfile != null) {
                        val mergedBadges = EcoBadgeCatalog.evaluateBadges(
                            existing = existingProfile.badges,
                            treesCount = existingProfile.treesPlantedCount,
                            streak = existingProfile.currentStreak,
                            wasteCount = existingProfile.wasteActionsCount,
                            ecoCoins = existingProfile.ecoCoins,
                            ecoPoints = existingProfile.ecoPoints,
                            accountType = safeType
                        )
                        userRef.update(
                            mapOf(
                                "displayName" to safeName,
                                "accountType" to safeType,
                                "nurseryName" to safeNursery,
                                "location" to safeLocation,
                                "badges" to mergedBadges,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                        syncLeaderboardDoc(
                            uid = uid,
                            displayName = if (safeType == "NURSERY" && safeNursery.isNotBlank()) safeNursery else safeName,
                            accountType = safeType,
                            location = safeLocation,
                            ecoPoints = existingProfile.ecoPoints,
                            currentStreak = existingProfile.currentStreak,
                            treesPlantedCount = existingProfile.treesPlantedCount
                        )
                    } else {
                        val lbSnap = db.collection("leaderboard").document(uid).get().await()
                        if (!lbSnap.exists()) {
                            syncLeaderboardDoc(
                                uid = uid,
                                displayName = existingProfile.displayName.ifBlank { safeName },
                                accountType = existingProfile.accountType,
                                location = existingProfile.location,
                                ecoPoints = existingProfile.ecoPoints,
                                currentStreak = existingProfile.currentStreak,
                                treesPlantedCount = existingProfile.treesPlantedCount
                            )
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userPath)
            Result.failure(e)
        }
    }

    override suspend fun updateAccountProfile(
        displayName: String,
        accountType: String,
        nurseryName: String,
        location: String,
        currentProfile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val safeName = displayName.trim().ifBlank { currentProfile.displayName }.take(60)
            val safeType = if (accountType == "NURSERY") "NURSERY" else "GROWER"
            val safeNursery = nurseryName.trim().take(80)
            val safeLocation = location.trim().take(80)
            val badges = EcoBadgeCatalog.evaluateBadges(
                existing = currentProfile.badges,
                treesCount = currentProfile.treesPlantedCount,
                streak = currentProfile.currentStreak,
                wasteCount = currentProfile.wasteActionsCount,
                ecoCoins = currentProfile.ecoCoins,
                ecoPoints = currentProfile.ecoPoints,
                accountType = safeType
            )
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "accountType" to safeType,
                    "nurseryName" to safeNursery,
                    "location" to safeLocation,
                    "badges" to badges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncLeaderboardDoc(
                uid = uid,
                displayName = if (safeType == "NURSERY" && safeNursery.isNotBlank()) safeNursery else safeName,
                accountType = safeType,
                location = safeLocation,
                ecoPoints = currentProfile.ecoPoints,
                currentStreak = currentProfile.currentStreak,
                treesPlantedCount = currentProfile.treesPlantedCount
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun syncLeaderboardDoc(
        uid: String,
        displayName: String,
        accountType: String,
        location: String,
        ecoPoints: Long,
        currentStreak: Long,
        treesPlantedCount: Long
    ) {
        val lbRef = db.collection("leaderboard").document(uid)
        val snap = lbRef.get().await()
        val safeDisplay = displayName.trim().ifBlank { "Eco Grower" }.take(60)
        val safeLoc = location.trim().take(80)
        if (!snap.exists()) {
            lbRef.set(
                mapOf(
                    "userId" to uid,
                    "displayName" to safeDisplay,
                    "accountType" to accountType,
                    "location" to safeLoc,
                    "ecoPoints" to ecoPoints,
                    "currentStreak" to currentStreak,
                    "treesPlantedCount" to treesPlantedCount,
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            lbRef.update(
                mapOf(
                    "displayName" to safeDisplay,
                    "accountType" to accountType,
                    "location" to safeLoc,
                    "ecoPoints" to ecoPoints,
                    "currentStreak" to currentStreak,
                    "treesPlantedCount" to treesPlantedCount,
                    "visibility" to "PUBLIC",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(LeaderboardEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { it.ecoPoints }
                                .thenByDescending { it.treesPlantedCount }
                        )
                }
                .logFirestoreErrors(uid, OperationType.LIST, "leaderboard")
        )
    }

    // --- TREES & GROWTH LOGS ---

    override fun observeTrees(userId: String): Flow<List<PlantedTree>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user trees stream." }
        val path = "users/$uid/trees"
        emitAll(
            db.collection("users").document(uid).collection("trees")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PlantedTree::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    override fun observeGrowthLogs(userId: String, treeId: String): Flow<List<GrowthLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user growth_logs stream." }
        val path = "users/$uid/trees/$treeId/growth_logs"
        emitAll(
            db.collection("users").document(uid).collection("trees").document(treeId)
                .collection("growth_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(GrowthLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    override suspend fun plantNewTree(
        name: String,
        species: String,
        locationName: String,
        heightCm: Long,
        notes: String,
        profile: UserProfile
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trees"
        return try {
            val safeName = name.trim().take(60)
            val safeSpecies = species.trim().take(80)
            require(safeName.isNotBlank()) { "Please give your tree a name." }
            require(safeSpecies.isNotBlank()) { "Please choose or enter a tree species." }
            val clampedHeight = heightCm.coerceIn(1L, 5000L)
            val stage = EcoFormatters.inferStageFromHeight(clampedHeight)
            val today = todayIso()

            val treeRef = db.collection("users").document(uid).collection("trees").document()
            val treePayload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "species" to safeSpecies,
                "locationName" to locationName.trim().take(80),
                "stage" to stage,
                "heightCm" to clampedHeight,
                "healthStatus" to "THRIVING",
                "careCount" to 1L,
                "lastWateredDate" to today,
                "notes" to notes.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            treeRef.set(treePayload).await()

            val logRef = treeRef.collection("growth_logs").document()
            logRef.set(
                mapOf(
                    "userId" to uid,
                    "treeId" to treeRef.id,
                    "actionType" to "MILESTONE",
                    "heightCm" to clampedHeight,
                    "note" to "Planted $safeName ($safeSpecies) at ${locationName.ifBlank { "home grove" }}.",
                    "pointsEarned" to 50L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val actRef = db.collection("users").document(uid).collection("eco_activities").document()
            actRef.set(
                mapOf(
                    "userId" to uid,
                    "category" to "PLANTING",
                    "title" to "Planted $safeName ($safeSpecies)",
                    "description" to "Started growing a new $safeSpecies at ${clampedHeight}cm.",
                    "pointsEarned" to 50L,
                    "activityDate" to today,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            awardProgress(profile = profile, pointsDelta = 50L, treesDelta = 1L, wasteDelta = 0L)
            Result.success(treeRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun logTreeCare(
        tree: PlantedTree,
        actionType: String,
        newHeightCm: Long,
        healthStatus: String,
        note: String,
        profile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trees/${tree.id}"
        return try {
            require(tree.id.isNotBlank()) { "Tree ID is missing." }
            val clampedHeight = newHeightCm.coerceIn(1L, 5000L)
            val updatedStage = EcoFormatters.inferStageFromHeight(clampedHeight)
            val safeHealth = if (healthStatus in listOf("THRIVING", "NEEDS_WATER", "NEEDS_CARE")) {
                healthStatus
            } else "THRIVING"
            val safeAction = if (actionType in listOf("WATERING", "MEASUREMENT", "MULCHING", "HEALTH_CHECK", "MILESTONE")) {
                actionType
            } else "WATERING"
            val points = when (safeAction) {
                "MEASUREMENT" -> 25L
                "MILESTONE" -> 35L
                "MULCHING" -> 20L
                else -> 15L
            }
            val today = todayIso()

            val treeRef = db.collection("users").document(uid).collection("trees").document(tree.id)
            treeRef.update(
                mapOf(
                    "heightCm" to clampedHeight,
                    "stage" to updatedStage,
                    "healthStatus" to safeHealth,
                    "careCount" to (tree.careCount + 1L),
                    "lastWateredDate" to today,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            treeRef.collection("growth_logs").document().set(
                mapOf(
                    "userId" to uid,
                    "treeId" to tree.id,
                    "actionType" to safeAction,
                    "heightCm" to clampedHeight,
                    "note" to note.trim().ifBlank { "Checked in on ${tree.name}." }.take(300),
                    "pointsEarned" to points,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("users").document(uid).collection("eco_activities").document().set(
                mapOf(
                    "userId" to uid,
                    "category" to "TREE_CARE",
                    "title" to "Cared for ${tree.name}",
                    "description" to "${safeAction.lowercase().replace('_', ' ')} • ${clampedHeight}cm",
                    "pointsEarned" to points,
                    "activityDate" to today,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            awardProgress(profile = profile, pointsDelta = points, treesDelta = 0L, wasteDelta = 0L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTree(treeId: String, profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/trees/$treeId"
        return try {
            require(treeId.isNotBlank()) { "Tree ID is required." }
            db.collection("users").document(uid).collection("trees").document(treeId).delete().await()
            val newCount = (profile.treesPlantedCount - 1L).coerceAtLeast(0L)
            db.collection("users").document(uid).update(
                mapOf(
                    "treesPlantedCount" to newCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            syncLeaderboardDoc(
                uid = uid,
                displayName = if (profile.accountType == "NURSERY" && profile.nurseryName.isNotBlank()) {
                    profile.nurseryName
                } else profile.displayName,
                accountType = profile.accountType,
                location = profile.location,
                ecoPoints = profile.ecoPoints,
                currentStreak = profile.currentStreak,
                treesPlantedCount = newCount
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ECO HABITS & POINTS-TO-COINS ---

    override fun observeEcoActivities(userId: String): Flow<List<EcoActivity>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user eco_activities stream." }
        val path = "users/$uid/eco_activities"
        emitAll(
            db.collection("users").document(uid).collection("eco_activities")
                .snapshots()
                .map { snap ->
                    snap.toObjects(EcoActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    override suspend fun logEcoHabit(
        category: String,
        title: String,
        description: String,
        points: Long,
        profile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/eco_activities"
        return try {
            val safeCategory = if (category in listOf("TREE_CARE", "WASTE_SORTING", "COMPOSTING", "RECYCLING", "CLEANUP", "PLANTING")) {
                category
            } else "WASTE_SORTING"
            val safeTitle = title.trim().take(100)
            require(safeTitle.isNotBlank()) { "Please enter an activity title." }
            val safePoints = points.coerceIn(1L, 500L)
            val today = todayIso()

            db.collection("users").document(uid).collection("eco_activities").document().set(
                mapOf(
                    "userId" to uid,
                    "category" to safeCategory,
                    "title" to safeTitle,
                    "description" to description.trim().take(300),
                    "pointsEarned" to safePoints,
                    "activityDate" to today,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val isWasteAction = safeCategory in listOf("WASTE_SORTING", "COMPOSTING", "RECYCLING", "CLEANUP")
            awardProgress(
                profile = profile,
                pointsDelta = safePoints,
                treesDelta = 0L,
                wasteDelta = if (isWasteAction) 1L else 0L
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun growPointsIntoCoins(profile: UserProfile, pointsToConvert: Long): Result<Long> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            require(pointsToConvert >= 50L && pointsToConvert % 10L == 0L) {
                "Convert at least 50 Eco-Points at a time."
            }
            require(profile.ecoPoints >= pointsToConvert) {
                "You need at least $pointsToConvert Eco-Points to grow Eco-Coins."
            }
            val coinsGained = pointsToConvert / 10L
            val newPoints = profile.ecoPoints - pointsToConvert
            val newCoins = profile.ecoCoins + coinsGained
            val badges = EcoBadgeCatalog.evaluateBadges(
                existing = profile.badges,
                treesCount = profile.treesPlantedCount,
                streak = profile.currentStreak,
                wasteCount = profile.wasteActionsCount,
                ecoCoins = newCoins,
                ecoPoints = newPoints,
                accountType = profile.accountType
            )
            db.collection("users").document(uid).update(
                mapOf(
                    "ecoPoints" to newPoints,
                    "ecoCoins" to newCoins,
                    "badges" to badges,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(coinsGained)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun awardProgress(
        profile: UserProfile,
        pointsDelta: Long,
        treesDelta: Long,
        wasteDelta: Long
    ) {
        val uid = requireUserId()
        val today = todayIso()
        val nextStreak = computeNextStreak(profile.lastActivityDate, profile.currentStreak)
        val nextLongest = maxOf(profile.longestStreak, nextStreak)
        val nextPoints = (profile.ecoPoints + pointsDelta).coerceAtLeast(0L)
        // Bonus Eco-Coin automatically awarded on every streak milestone increment!
        val bonusCoin = if (profile.lastActivityDate != today) 2L else 0L
        val nextCoins = (profile.ecoCoins + bonusCoin).coerceAtLeast(0L)
        val nextTrees = (profile.treesPlantedCount + treesDelta).coerceAtLeast(0L)
        val nextWaste = (profile.wasteActionsCount + wasteDelta).coerceAtLeast(0L)
        val nextBadges = EcoBadgeCatalog.evaluateBadges(
            existing = profile.badges,
            treesCount = nextTrees,
            streak = nextStreak,
            wasteCount = nextWaste,
            ecoCoins = nextCoins,
            ecoPoints = nextPoints,
            accountType = profile.accountType
        )

        db.collection("users").document(uid).update(
            mapOf(
                "ecoPoints" to nextPoints,
                "ecoCoins" to nextCoins,
                "currentStreak" to nextStreak,
                "longestStreak" to nextLongest,
                "treesPlantedCount" to nextTrees,
                "wasteActionsCount" to nextWaste,
                "lastActivityDate" to today,
                "badges" to nextBadges,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        syncLeaderboardDoc(
            uid = uid,
            displayName = if (profile.accountType == "NURSERY" && profile.nurseryName.isNotBlank()) {
                profile.nurseryName
            } else profile.displayName,
            accountType = profile.accountType,
            location = profile.location,
            ecoPoints = nextPoints,
            currentStreak = nextStreak,
            treesPlantedCount = nextTrees
        )
    }

    // --- MARKETPLACE & NURSERIES ---

    override fun observeMarketplaceItems(): Flow<List<MarketplaceItem>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("marketplace_items")
                .whereEqualTo("status", "ACTIVE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MarketplaceItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "marketplace_items")
        )
    }

    override fun observeRedemptions(userId: String): Flow<List<RedemptionRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user redemptions stream." }
        val path = "users/$uid/redemptions"
        emitAll(
            db.collection("users").document(uid).collection("redemptions")
                .snapshots()
                .map { snap ->
                    snap.toObjects(RedemptionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    override suspend fun createMarketplaceItem(
        title: String,
        description: String,
        category: String,
        coinPrice: Long,
        cashPriceLabel: String,
        stockCount: Long,
        profile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "marketplace_items"
        return try {
            val safeTitle = title.trim().take(100)
            val safeDesc = description.trim().take(500)
            require(safeTitle.length >= 3) { "Listing title must be at least 3 characters." }
            require(safeDesc.length >= 3) { "Please add a short description." }
            val safeCategory = if (category in listOf("SEEDLING", "ECO_PRODUCT", "CARBON_OFFSET", "STORE_DISCOUNT")) {
                category
            } else "SEEDLING"
            val sellerName = if (profile.accountType == "NURSERY" && profile.nurseryName.isNotBlank()) {
                profile.nurseryName
            } else profile.displayName

            db.collection("marketplace_items").document().set(
                mapOf(
                    "sellerId" to uid,
                    "sellerName" to sellerName.trim().ifBlank { "Community Nursery" }.take(80),
                    "sellerLocation" to profile.location.trim().take(80),
                    "title" to safeTitle,
                    "description" to safeDesc,
                    "category" to safeCategory,
                    "coinPrice" to coinPrice.coerceIn(1L, 100000L),
                    "cashPriceLabel" to cashPriceLabel.trim().take(40),
                    "stockCount" to stockCount.coerceIn(1L, 100000L),
                    "status" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun redeemMarketplaceItem(
        item: MarketplaceItem,
        profile: UserProfile
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val itemPath = "marketplace_items/${item.id}"
        return try {
            require(item.id.isNotBlank()) { "Listing ID missing." }
            require(item.stockCount >= 1L) { "This listing is currently out of stock." }
            require(profile.ecoCoins >= item.coinPrice) {
                "You need ${item.coinPrice} Eco-Coins (you currently have ${profile.ecoCoins})."
            }

            val nextStock = (item.stockCount - 1L).coerceAtLeast(0L)
            val nextStatus = if (nextStock == 0L) "SOLD_OUT" else "ACTIVE"
            db.collection("marketplace_items").document(item.id).update(
                mapOf(
                    "stockCount" to nextStock,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val voucherCode = "MITI-${Random.nextInt(1000, 9999)}"
            db.collection("users").document(uid).collection("redemptions").document().set(
                mapOf(
                    "userId" to uid,
                    "itemId" to item.id,
                    "itemTitle" to item.title.take(100),
                    "category" to item.category,
                    "coinsSpent" to item.coinPrice,
                    "voucherCode" to voucherCode,
                    "sellerName" to item.sellerName.ifBlank { "MitiGrow Partner" }.take(80),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("users").document(uid).update(
                mapOf(
                    "ecoCoins" to (profile.ecoCoins - item.coinPrice).coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(voucherCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, itemPath)
            Result.failure(e)
        }
    }

    // --- COMMUNITY CLEAN-UP EVENTS ---

    override fun observeCommunityEvents(): Flow<List<CommunityEvent>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("community_events")
                .whereEqualTo("status", "OPEN")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, "community_events")
        )
    }

    override suspend fun createCommunityEvent(
        groupName: String,
        title: String,
        description: String,
        location: String,
        eventDateLabel: String,
        eventType: String,
        profile: UserProfile
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "community_events"
        return try {
            val safeGroup = groupName.trim().take(80)
            val safeTitle = title.trim().take(100)
            val safeDesc = description.trim().take(500)
            val safeLocation = location.trim().take(100)
            val safeDate = eventDateLabel.trim().take(60)
            require(safeGroup.isNotBlank()) { "Please enter your environmental group name." }
            require(safeTitle.length >= 3) { "Event title must be at least 3 characters." }
            require(safeDesc.length >= 3) { "Please add event details." }
            require(safeLocation.length >= 2) { "Please enter a meeting location." }
            require(safeDate.length >= 2) { "Please enter an event date and time." }

            val safeType = if (eventType in listOf("CLEANUP", "PLANTING_DRIVE", "WORKSHOP")) {
                eventType
            } else "CLEANUP"

            db.collection("community_events").document().set(
                mapOf(
                    "organizerId" to uid,
                    "organizerName" to profile.displayName.ifBlank { "Community Lead" }.take(80),
                    "groupName" to safeGroup,
                    "title" to safeTitle,
                    "description" to safeDesc,
                    "location" to safeLocation,
                    "eventDateLabel" to safeDate,
                    "eventType" to safeType,
                    "participantUids" to listOf(uid),
                    "participantCount" to 1L,
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            awardProgress(profile = profile, pointsDelta = 30L, treesDelta = 0L, wasteDelta = 1L)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleJoinCommunityEvent(
        event: CommunityEvent,
        profile: UserProfile
    ): Result<Boolean> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "community_events/${event.id}"
        return try {
            require(event.id.isNotBlank()) { "Event ID missing." }
            val alreadyJoined = uid in event.participantUids
            val updatedUids = if (alreadyJoined) {
                event.participantUids.filterNot { it == uid }
            } else {
                event.participantUids + uid
            }
            db.collection("community_events").document(event.id).update(
                mapOf(
                    "participantUids" to updatedUids,
                    "participantCount" to updatedUids.size.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (!alreadyJoined) {
                db.collection("users").document(uid).collection("eco_activities").document().set(
                    mapOf(
                        "userId" to uid,
                        "category" to "CLEANUP",
                        "title" to "Joined ${event.title}",
                        "description" to "${event.groupName} • ${event.location}",
                        "pointsEarned" to 30L,
                        "activityDate" to todayIso(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                awardProgress(profile = profile, pointsDelta = 30L, treesDelta = 0L, wasteDelta = 1L)
            }
            Result.success(!alreadyJoined)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
