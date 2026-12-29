package com.example.data.local

import com.example.core.LocalAccountSession
import com.example.data.CommunityEvent
import com.example.data.EcoActivity
import com.example.data.EcoBadgeCatalog
import com.example.data.EcoFormatters
import com.example.data.GrowthLog
import com.example.data.LeaderboardEntry
import com.example.data.MarketplaceItem
import com.example.data.MitiDataSource
import com.example.data.PendingSignUpProfile
import com.example.data.PlantedTree
import com.example.data.RedemptionRecord
import com.example.data.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.random.Random

class LocalMitiRepository(
    private val dao: MitiLocalDao,
    private val activeUserId: String
) : MitiDataSource {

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

    private fun parseBadges(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private fun parseUids(csv: String): List<String> =
        csv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    private fun LocalUserEntity.toProfile(): UserProfile = UserProfile(
        id = userId,
        userId = userId,
        displayName = displayName,
        accountType = accountType,
        nurseryName = nurseryName,
        location = location,
        ecoPoints = ecoPoints,
        ecoCoins = ecoCoins,
        currentStreak = currentStreak,
        longestStreak = longestStreak,
        treesPlantedCount = treesPlantedCount,
        wasteActionsCount = wasteActionsCount,
        lastActivityDate = lastActivityDate,
        badges = parseBadges(badgesCsv),
        createdAt = Timestamp(Date(updatedAtMs)),
        updatedAt = Timestamp(Date(updatedAtMs))
    )

    override fun observeUserProfile(userId: String): Flow<UserProfile?> =
        dao.observeUser(userId).map { it?.toProfile() }

    override suspend fun ensureUserProfile(
        displayName: String,
        pendingProfile: PendingSignUpProfile?
    ): Result<Unit> = runCatching {
        val existing = dao.getUserById(activeUserId)
        val now = System.currentTimeMillis()
        if (existing == null) {
            val safeName = (pendingProfile?.displayName?.trim()?.takeIf { it.isNotBlank() }
                ?: displayName.trim().ifBlank { "Eco Grower" }).take(60)
            val safeType = if (pendingProfile?.accountType == "NURSERY") "NURSERY" else "GROWER"
            val safeNursery = (pendingProfile?.nurseryName ?: "").trim().take(80)
            val safeLocation = (pendingProfile?.location ?: "").trim().ifBlank { "East Africa" }.take(80)
            val initialBadges = if (safeType == "NURSERY") "nursery_partner" else ""
            dao.upsertUser(
                LocalUserEntity(
                    userId = activeUserId,
                    email = "",
                    displayName = safeName,
                    accountType = safeType,
                    nurseryName = safeNursery,
                    location = safeLocation,
                    ecoPoints = 25L,
                    ecoCoins = 5L,
                    currentStreak = 1L,
                    longestStreak = 1L,
                    treesPlantedCount = 0L,
                    wasteActionsCount = 0L,
                    lastActivityDate = todayIso(),
                    badgesCsv = initialBadges,
                    updatedAtMs = now
                )
            )
        }
    }

    override suspend fun updateAccountProfile(
        displayName: String,
        accountType: String,
        nurseryName: String,
        location: String,
        currentProfile: UserProfile
    ): Result<Unit> = runCatching {
        val existing = dao.getUserById(activeUserId)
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
        dao.upsertUser(
            LocalUserEntity(
                userId = activeUserId,
                email = existing?.email.orEmpty(),
                displayName = safeName,
                accountType = safeType,
                nurseryName = safeNursery,
                location = safeLocation,
                ecoPoints = currentProfile.ecoPoints,
                ecoCoins = currentProfile.ecoCoins,
                currentStreak = currentProfile.currentStreak,
                longestStreak = currentProfile.longestStreak,
                treesPlantedCount = currentProfile.treesPlantedCount,
                wasteActionsCount = currentProfile.wasteActionsCount,
                lastActivityDate = currentProfile.lastActivityDate.ifBlank { todayIso() },
                badgesCsv = badges.joinToString(","),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    override fun observeLeaderboard(): Flow<List<LeaderboardEntry>> =
        dao.observeAllUsersRanked().map { list ->
            list.map { u ->
                LeaderboardEntry(
                    id = u.userId,
                    userId = u.userId,
                    displayName = if (u.accountType == "NURSERY" && u.nurseryName.isNotBlank()) {
                        u.nurseryName
                    } else u.displayName,
                    accountType = u.accountType,
                    location = u.location,
                    ecoPoints = u.ecoPoints,
                    currentStreak = u.currentStreak,
                    treesPlantedCount = u.treesPlantedCount,
                    visibility = "PUBLIC"
                )
            }
        }

    override fun observeTrees(userId: String): Flow<List<PlantedTree>> =
        dao.observeTrees(userId).map { list ->
            list.map { t ->
                PlantedTree(
                    id = t.id,
                    userId = t.userId,
                    name = t.name,
                    species = t.species,
                    locationName = t.locationName,
                    stage = t.stage,
                    heightCm = t.heightCm,
                    healthStatus = t.healthStatus,
                    careCount = t.careCount,
                    lastWateredDate = t.lastWateredDate,
                    notes = t.notes,
                    updatedAt = Timestamp(Date(t.updatedAtMs))
                )
            }
        }

    override fun observeGrowthLogs(userId: String, treeId: String): Flow<List<GrowthLog>> =
        dao.observeGrowthLogs(userId, treeId).map { list ->
            list.map { g ->
                GrowthLog(
                    id = g.id,
                    userId = g.userId,
                    treeId = g.treeId,
                    actionType = g.actionType,
                    heightCm = g.heightCm,
                    note = g.note,
                    pointsEarned = g.pointsEarned,
                    createdAt = Timestamp(Date(g.createdAtMs))
                )
            }
        }

    override suspend fun plantNewTree(
        name: String,
        species: String,
        locationName: String,
        heightCm: Long,
        notes: String,
        profile: UserProfile
    ): Result<String> = try {
        val safeName = name.trim().take(60)
        val safeSpecies = species.trim().take(80)
        require(safeName.isNotBlank()) { "Please give your tree a name." }
        require(safeSpecies.isNotBlank()) { "Please choose or enter a tree species." }
        val clampedHeight = heightCm.coerceIn(1L, 5000L)
        val stage = EcoFormatters.inferStageFromHeight(clampedHeight)
        val today = todayIso()
        val now = System.currentTimeMillis()
        val treeId = UUID.randomUUID().toString()

        dao.upsertTree(
            LocalTreeEntity(
                id = treeId,
                userId = activeUserId,
                name = safeName,
                species = safeSpecies,
                locationName = locationName.trim().take(80),
                stage = stage,
                heightCm = clampedHeight,
                healthStatus = "THRIVING",
                careCount = 1L,
                lastWateredDate = today,
                notes = notes.trim().take(400),
                updatedAtMs = now
            )
        )
        dao.insertGrowthLog(
            LocalGrowthLogEntity(
                id = UUID.randomUUID().toString(),
                userId = activeUserId,
                treeId = treeId,
                actionType = "MILESTONE",
                heightCm = clampedHeight,
                note = "Planted $safeName ($safeSpecies).",
                pointsEarned = 50L,
                createdAtMs = now
            )
        )
        dao.insertActivity(
            LocalEcoActivityEntity(
                id = UUID.randomUUID().toString(),
                userId = activeUserId,
                category = "PLANTING",
                title = "Planted $safeName ($safeSpecies)",
                description = "${clampedHeight}cm",
                pointsEarned = 50L,
                activityDate = today,
                createdAtMs = now
            )
        )
        awardProgress(profile, pointsDelta = 50L, treesDelta = 1L, wasteDelta = 0L)
        Result.success(treeId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun logTreeCare(
        tree: PlantedTree,
        actionType: String,
        newHeightCm: Long,
        healthStatus: String,
        note: String,
        profile: UserProfile
    ): Result<Unit> = try {
        val clampedHeight = newHeightCm.coerceIn(1L, 5000L)
        val updatedStage = EcoFormatters.inferStageFromHeight(clampedHeight)
        val points = when (actionType) {
            "MEASUREMENT" -> 25L
            "MILESTONE" -> 35L
            "MULCHING" -> 20L
            else -> 15L
        }
        val today = todayIso()
        val now = System.currentTimeMillis()

        dao.upsertTree(
            LocalTreeEntity(
                id = tree.id,
                userId = activeUserId,
                name = tree.name,
                species = tree.species,
                locationName = tree.locationName,
                stage = updatedStage,
                heightCm = clampedHeight,
                healthStatus = healthStatus,
                careCount = tree.careCount + 1L,
                lastWateredDate = today,
                notes = tree.notes,
                updatedAtMs = now
            )
        )
        dao.insertGrowthLog(
            LocalGrowthLogEntity(
                id = UUID.randomUUID().toString(),
                userId = activeUserId,
                treeId = tree.id,
                actionType = actionType,
                heightCm = clampedHeight,
                note = note.trim().ifBlank { "Checked in on ${tree.name}." }.take(300),
                pointsEarned = points,
                createdAtMs = now
            )
        )
        dao.insertActivity(
            LocalEcoActivityEntity(
                id = UUID.randomUUID().toString(),
                userId = activeUserId,
                category = "TREE_CARE",
                title = "Cared for ${tree.name}",
                description = "${clampedHeight}cm",
                pointsEarned = points,
                activityDate = today,
                createdAtMs = now
            )
        )
        awardProgress(profile, pointsDelta = points, treesDelta = 0L, wasteDelta = 0L)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun deleteTree(treeId: String, profile: UserProfile): Result<Unit> = runCatching {
        dao.deleteTree(treeId, activeUserId)
        dao.deleteLogsForTree(treeId, activeUserId)
        val existing = dao.getUserById(activeUserId)
        if (existing != null) {
            dao.upsertUser(
                existing.copy(
                    treesPlantedCount = (existing.treesPlantedCount - 1L).coerceAtLeast(0L),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    override fun observeEcoActivities(userId: String): Flow<List<EcoActivity>> =
        dao.observeActivities(userId).map { list ->
            list.map { a ->
                EcoActivity(
                    id = a.id,
                    userId = a.userId,
                    category = a.category,
                    title = a.title,
                    description = a.description,
                    pointsEarned = a.pointsEarned,
                    activityDate = a.activityDate,
                    createdAt = Timestamp(Date(a.createdAtMs))
                )
            }
        }

    override suspend fun logEcoHabit(
        category: String,
        title: String,
        description: String,
        points: Long,
        profile: UserProfile
    ): Result<Unit> = try {
        val safeTitle = title.trim().take(100)
        require(safeTitle.isNotBlank()) { "Please enter an activity title." }
        val safePoints = points.coerceIn(1L, 500L)
        val today = todayIso()
        dao.insertActivity(
            LocalEcoActivityEntity(
                id = UUID.randomUUID().toString(),
                userId = activeUserId,
                category = category,
                title = safeTitle,
                description = description.trim().take(300),
                pointsEarned = safePoints,
                activityDate = today,
                createdAtMs = System.currentTimeMillis()
            )
        )
        val isWaste = category in listOf("WASTE_SORTING", "COMPOSTING", "RECYCLING", "CLEANUP")
        awardProgress(profile, pointsDelta = safePoints, treesDelta = 0L, wasteDelta = if (isWaste) 1L else 0L)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun growPointsIntoCoins(profile: UserProfile, pointsToConvert: Long): Result<Long> = try {
        require(pointsToConvert >= 50L && pointsToConvert % 10L == 0L) { "Convert at least 50 XP." }
        require(profile.ecoPoints >= pointsToConvert) { "Not enough XP yet." }
        val coinsGained = pointsToConvert / 10L
        val existing = dao.getUserById(activeUserId)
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
        if (existing != null) {
            dao.upsertUser(
                existing.copy(
                    ecoPoints = newPoints,
                    ecoCoins = newCoins,
                    badgesCsv = badges.joinToString(","),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        Result.success(coinsGained)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeMarketplaceItems(): Flow<List<MarketplaceItem>> =
        dao.observeActiveMarketplaceItems().map { list ->
            list.map { item ->
                MarketplaceItem(
                    id = item.id,
                    sellerId = item.sellerId,
                    sellerName = item.sellerName,
                    sellerLocation = item.sellerLocation,
                    title = item.title,
                    description = item.description,
                    category = item.category,
                    coinPrice = item.coinPrice,
                    cashPriceLabel = item.cashPriceLabel,
                    stockCount = item.stockCount,
                    status = item.status,
                    createdAt = Timestamp(Date(item.createdAtMs))
                )
            }
        }

    override fun observeRedemptions(userId: String): Flow<List<RedemptionRecord>> =
        dao.observeRedemptions(userId).map { list ->
            list.map { r ->
                RedemptionRecord(
                    id = r.id,
                    userId = r.userId,
                    itemId = r.itemId,
                    itemTitle = r.itemTitle,
                    category = r.category,
                    coinsSpent = r.coinsSpent,
                    voucherCode = r.voucherCode,
                    sellerName = r.sellerName,
                    createdAt = Timestamp(Date(r.createdAtMs))
                )
            }
        }

    override suspend fun createMarketplaceItem(
        title: String,
        description: String,
        category: String,
        coinPrice: Long,
        cashPriceLabel: String,
        stockCount: Long,
        profile: UserProfile
    ): Result<Unit> = try {
        val safeTitle = title.trim().take(100)
        val safeDesc = description.trim().take(500)
        require(safeTitle.length >= 3) { "Listing title too short." }
        require(safeDesc.length >= 3) { "Please add details." }
        val sellerName = if (profile.accountType == "NURSERY" && profile.nurseryName.isNotBlank()) {
            profile.nurseryName
        } else profile.displayName
        dao.upsertMarketplaceItem(
            LocalMarketplaceItemEntity(
                id = UUID.randomUUID().toString(),
                sellerId = activeUserId,
                sellerName = sellerName.ifBlank { "Community Nursery" },
                sellerLocation = profile.location,
                title = safeTitle,
                description = safeDesc,
                category = category,
                coinPrice = coinPrice.coerceIn(1L, 100000L),
                cashPriceLabel = cashPriceLabel.trim().take(40),
                stockCount = stockCount.coerceIn(1L, 100000L),
                status = "ACTIVE",
                createdAtMs = System.currentTimeMillis()
            )
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun redeemMarketplaceItem(
        item: MarketplaceItem,
        profile: UserProfile
    ): Result<String> = try {
        require(item.stockCount >= 1L) { "Out of stock." }
        require(profile.ecoCoins >= item.coinPrice) { "Need ${item.coinPrice} Eco-Coins." }
        val nextStock = (item.stockCount - 1L).coerceAtLeast(0L)
        val voucherCode = "MITI-${Random.nextInt(1000, 9999)}"
        dao.upsertMarketplaceItem(
            LocalMarketplaceItemEntity(
                id = item.id,
                sellerId = item.sellerId,
                sellerName = item.sellerName,
                sellerLocation = item.sellerLocation,
                title = item.title,
                description = item.description,
                category = item.category,
                coinPrice = item.coinPrice,
                cashPriceLabel = item.cashPriceLabel,
                stockCount = nextStock,
                status = if (nextStock == 0L) "SOLD_OUT" else "ACTIVE",
                createdAtMs = System.currentTimeMillis()
            )
        )
        dao.insertRedemption(
            LocalRedemptionEntity(
                id = UUID.randomUUID().toString(),
                userId = activeUserId,
                itemId = item.id,
                itemTitle = item.title,
                category = item.category,
                coinsSpent = item.coinPrice,
                voucherCode = voucherCode,
                sellerName = item.sellerName.ifBlank { "MitiGrow Partner" },
                createdAtMs = System.currentTimeMillis()
            )
        )
        val existing = dao.getUserById(activeUserId)
        if (existing != null) {
            dao.upsertUser(
                existing.copy(
                    ecoCoins = (existing.ecoCoins - item.coinPrice).coerceAtLeast(0L),
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
        Result.success(voucherCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override fun observeCommunityEvents(): Flow<List<CommunityEvent>> =
        dao.observeOpenCommunityEvents().map { list ->
            list.map { e ->
                CommunityEvent(
                    id = e.id,
                    organizerId = e.organizerId,
                    organizerName = e.organizerName,
                    groupName = e.groupName,
                    title = e.title,
                    description = e.description,
                    location = e.location,
                    eventDateLabel = e.eventDateLabel,
                    eventType = e.eventType,
                    participantUids = parseUids(e.participantUidsCsv),
                    participantCount = e.participantCount,
                    status = e.status,
                    createdAt = Timestamp(Date(e.createdAtMs))
                )
            }
        }

    override suspend fun createCommunityEvent(
        groupName: String,
        title: String,
        description: String,
        location: String,
        eventDateLabel: String,
        eventType: String,
        profile: UserProfile
    ): Result<Unit> = try {
        require(groupName.trim().isNotEmpty()) { "Enter group name." }
        require(title.trim().length >= 3) { "Enter event title." }
        dao.upsertCommunityEvent(
            LocalCommunityEventEntity(
                id = UUID.randomUUID().toString(),
                organizerId = activeUserId,
                organizerName = profile.displayName.ifBlank { "Community Lead" },
                groupName = groupName.trim().take(80),
                title = title.trim().take(100),
                description = description.trim().take(500),
                location = location.trim().take(100),
                eventDateLabel = eventDateLabel.trim().take(60),
                eventType = eventType,
                participantUidsCsv = activeUserId,
                participantCount = 1L,
                status = "OPEN",
                createdAtMs = System.currentTimeMillis()
            )
        )
        awardProgress(profile, pointsDelta = 30L, treesDelta = 0L, wasteDelta = 1L)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    override suspend fun toggleJoinCommunityEvent(
        event: CommunityEvent,
        profile: UserProfile
    ): Result<Boolean> = try {
        val alreadyJoined = activeUserId in event.participantUids
        val updatedUids = if (alreadyJoined) {
            event.participantUids.filterNot { it == activeUserId }
        } else {
            event.participantUids + activeUserId
        }
        dao.upsertCommunityEvent(
            LocalCommunityEventEntity(
                id = event.id,
                organizerId = event.organizerId,
                organizerName = event.organizerName,
                groupName = event.groupName,
                title = event.title,
                description = event.description,
                location = event.location,
                eventDateLabel = event.eventDateLabel,
                eventType = event.eventType,
                participantUidsCsv = updatedUids.joinToString(","),
                participantCount = updatedUids.size.toLong(),
                status = event.status,
                createdAtMs = System.currentTimeMillis()
            )
        )
        if (!alreadyJoined) {
            dao.insertActivity(
                LocalEcoActivityEntity(
                    id = UUID.randomUUID().toString(),
                    userId = activeUserId,
                    category = "CLEANUP",
                    title = "Joined ${event.title}",
                    description = event.groupName,
                    pointsEarned = 30L,
                    activityDate = todayIso(),
                    createdAtMs = System.currentTimeMillis()
                )
            )
            awardProgress(profile, pointsDelta = 30L, treesDelta = 0L, wasteDelta = 1L)
        }
        Result.success(!alreadyJoined)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun awardProgress(
        profile: UserProfile,
        pointsDelta: Long,
        treesDelta: Long,
        wasteDelta: Long
    ) {
        val existing = dao.getUserById(activeUserId) ?: return
        val today = todayIso()
        val nextStreak = computeNextStreak(existing.lastActivityDate, existing.currentStreak)
        val nextLongest = maxOf(existing.longestStreak, nextStreak)
        val nextPoints = (existing.ecoPoints + pointsDelta).coerceAtLeast(0L)
        val bonusCoin = if (existing.lastActivityDate != today) 2L else 0L
        val nextCoins = (existing.ecoCoins + bonusCoin).coerceAtLeast(0L)
        val nextTrees = (existing.treesPlantedCount + treesDelta).coerceAtLeast(0L)
        val nextWaste = (existing.wasteActionsCount + wasteDelta).coerceAtLeast(0L)
        val nextBadges = EcoBadgeCatalog.evaluateBadges(
            existing = parseBadges(existing.badgesCsv),
            treesCount = nextTrees,
            streak = nextStreak,
            wasteCount = nextWaste,
            ecoCoins = nextCoins,
            ecoPoints = nextPoints,
            accountType = existing.accountType
        )
        dao.upsertUser(
            existing.copy(
                ecoPoints = nextPoints,
                ecoCoins = nextCoins,
                currentStreak = nextStreak,
                longestStreak = nextLongest,
                treesPlantedCount = nextTrees,
                wasteActionsCount = nextWaste,
                lastActivityDate = today,
                badgesCsv = nextBadges.joinToString(","),
                updatedAtMs = System.currentTimeMillis()
            )
        )
    }

    companion object {
        suspend fun createOrLoadManualAccount(
            dao: MitiLocalDao,
            email: String,
            displayName: String,
            accountType: String,
            nurseryName: String,
            location: String
        ): LocalAccountSession {
            val normalizedEmail = email.trim().lowercase(Locale.US)
            val existing = dao.getUserByEmail(normalizedEmail)
            val now = System.currentTimeMillis()
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

            if (existing != null) {
                val updated = existing.copy(
                    displayName = displayName.trim().ifBlank { existing.displayName }.take(60),
                    accountType = if (accountType == "NURSERY") "NURSERY" else existing.accountType,
                    nurseryName = nurseryName.trim().ifBlank { existing.nurseryName }.take(80),
                    location = location.trim().ifBlank { existing.location }.take(80),
                    updatedAtMs = now
                )
                dao.upsertUser(updated)
                return LocalAccountSession(
                    userId = updated.userId,
                    email = updated.email,
                    displayName = updated.displayName,
                    accountType = updated.accountType,
                    nurseryName = updated.nurseryName,
                    location = updated.location
                )
            }

            val uid = "local_${UUID.randomUUID()}"
            val safeName = displayName.trim().ifBlank { "Eco Grower" }.take(60)
            val safeType = if (accountType == "NURSERY") "NURSERY" else "GROWER"
            val safeNursery = nurseryName.trim().take(80)
            val safeLoc = location.trim().ifBlank { "East Africa" }.take(80)
            val entity = LocalUserEntity(
                userId = uid,
                email = normalizedEmail,
                displayName = safeName,
                accountType = safeType,
                nurseryName = safeNursery,
                location = safeLoc,
                ecoPoints = 25L,
                ecoCoins = 5L,
                currentStreak = 1L,
                longestStreak = 1L,
                treesPlantedCount = 0L,
                wasteActionsCount = 0L,
                lastActivityDate = today,
                badgesCsv = if (safeType == "NURSERY") "nursery_partner" else "",
                updatedAtMs = now
            )
            dao.upsertUser(entity)
            return LocalAccountSession(
                userId = uid,
                email = normalizedEmail,
                displayName = safeName,
                accountType = safeType,
                nurseryName = safeNursery,
                location = safeLoc
            )
        }

        suspend fun signInByEmail(dao: MitiLocalDao, email: String): LocalAccountSession? {
            val normalizedEmail = email.trim().lowercase(Locale.US)
            val user = dao.getUserByEmail(normalizedEmail) ?: return null
            return LocalAccountSession(
                userId = user.userId,
                email = user.email,
                displayName = user.displayName,
                accountType = user.accountType,
                nurseryName = user.nurseryName,
                location = user.location
            )
        }
    }
}
