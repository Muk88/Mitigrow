package com.example.data

import kotlinx.coroutines.flow.Flow

interface MitiDataSource {
    fun observeUserProfile(userId: String): Flow<UserProfile?>

    suspend fun ensureUserProfile(
        displayName: String,
        pendingProfile: PendingSignUpProfile? = null
    ): Result<Unit>

    suspend fun updateAccountProfile(
        displayName: String,
        accountType: String,
        nurseryName: String,
        location: String,
        currentProfile: UserProfile
    ): Result<Unit>

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>>
    fun observeTrees(userId: String): Flow<List<PlantedTree>>
    fun observeGrowthLogs(userId: String, treeId: String): Flow<List<GrowthLog>>

    suspend fun plantNewTree(
        name: String,
        species: String,
        locationName: String,
        heightCm: Long,
        notes: String,
        profile: UserProfile
    ): Result<String>

    suspend fun logTreeCare(
        tree: PlantedTree,
        actionType: String,
        newHeightCm: Long,
        healthStatus: String,
        note: String,
        profile: UserProfile
    ): Result<Unit>

    suspend fun deleteTree(treeId: String, profile: UserProfile): Result<Unit>
    fun observeEcoActivities(userId: String): Flow<List<EcoActivity>>

    suspend fun logEcoHabit(
        category: String,
        title: String,
        description: String,
        points: Long,
        profile: UserProfile
    ): Result<Unit>

    suspend fun growPointsIntoCoins(profile: UserProfile, pointsToConvert: Long = 100L): Result<Long>
    fun observeMarketplaceItems(): Flow<List<MarketplaceItem>>
    fun observeRedemptions(userId: String): Flow<List<RedemptionRecord>>

    suspend fun createMarketplaceItem(
        title: String,
        description: String,
        category: String,
        coinPrice: Long,
        cashPriceLabel: String,
        stockCount: Long,
        profile: UserProfile
    ): Result<Unit>

    suspend fun redeemMarketplaceItem(
        item: MarketplaceItem,
        profile: UserProfile
    ): Result<String>

    fun observeCommunityEvents(): Flow<List<CommunityEvent>>

    suspend fun createCommunityEvent(
        groupName: String,
        title: String,
        description: String,
        location: String,
        eventDateLabel: String,
        eventType: String,
        profile: UserProfile
    ): Result<Unit>

    suspend fun toggleJoinCommunityEvent(
        event: CommunityEvent,
        profile: UserProfile
    ): Result<Boolean>
}
