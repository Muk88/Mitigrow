package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class PendingSignUpProfile(
    val displayName: String,
    val accountType: String = "GROWER",
    val nurseryName: String = "",
    val location: String = ""
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Eco Grower",
    val accountType: String = "GROWER", // GROWER | NURSERY
    val nurseryName: String = "",
    val location: String = "",
    val ecoPoints: Long = 0L,
    val ecoCoins: Long = 0L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val treesPlantedCount: Long = 0L,
    val wasteActionsCount: Long = 0L,
    val lastActivityDate: String = "",
    val badges: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlantedTree(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val species: String = "",
    val locationName: String = "",
    val stage: String = "SEEDLING", // SEEDLING | SAPLING | YOUNG_TREE | MATURE
    val heightCm: Long = 20L,
    val healthStatus: String = "THRIVING", // THRIVING | NEEDS_WATER | NEEDS_CARE
    val careCount: Long = 1L,
    val lastWateredDate: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GrowthLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val treeId: String = "",
    val actionType: String = "WATERING", // WATERING | MEASUREMENT | MULCHING | HEALTH_CHECK | MILESTONE
    val heightCm: Long = 0L,
    val note: String = "",
    val pointsEarned: Long = 15L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EcoActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "WASTE_SORTING", // TREE_CARE | WASTE_SORTING | COMPOSTING | RECYCLING | CLEANUP | PLANTING
    val title: String = "",
    val description: String = "",
    val pointsEarned: Long = 20L,
    val activityDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RedemptionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemId: String = "",
    val itemTitle: String = "",
    val category: String = "SEEDLING",
    val coinsSpent: Long = 10L,
    val voucherCode: String = "",
    val sellerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val accountType: String = "GROWER",
    val location: String = "",
    val ecoPoints: Long = 0L,
    val currentStreak: Long = 0L,
    val treesPlantedCount: Long = 0L,
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MarketplaceItem(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerLocation: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "SEEDLING", // SEEDLING | ECO_PRODUCT | CARBON_OFFSET | STORE_DISCOUNT
    val coinPrice: Long = 10L,
    val cashPriceLabel: String = "",
    val stockCount: Long = 10L,
    val status: String = "ACTIVE", // ACTIVE | SOLD_OUT
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityEvent(
    @DocumentId val id: String = "",
    val organizerId: String = "",
    val organizerName: String = "",
    val groupName: String = "",
    val title: String = "",
    val description: String = "",
    val location: String = "",
    val eventDateLabel: String = "",
    val eventType: String = "CLEANUP", // CLEANUP | PLANTING_DRIVE | WORKSHOP
    val participantUids: List<String> = emptyList(),
    val participantCount: Long = 0L,
    val status: String = "OPEN", // OPEN | COMPLETED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class EcoBadge(
    val id: String,
    val title: String,
    val subtitle: String,
    val requirementLabel: String
)

object EcoBadgeCatalog {
    val all: List<EcoBadge> = listOf(
        EcoBadge("first_seedling", "First Root", "Planted and named your first tree", "1+ tree"),
        EcoBadge("grove_keeper", "Grove Keeper", "Nurturing a growing mini-forest", "5+ trees"),
        EcoBadge("streak_3", "3-Day Spark", "Kept your daily eco-habit alive 3 days", "3-day streak"),
        EcoBadge("streak_7", "Week Warrior", "Unbroken 7-day eco commitment", "7-day streak"),
        EcoBadge("zero_waste", "Waste Guardian", "Logged 5+ waste & recycling habits", "5+ waste logs"),
        EcoBadge("coin_grower", "Eco Alchemist", "Grew Eco-Points into Eco-Coins", "10+ Eco-Coins"),
        EcoBadge("nursery_partner", "Nursery Partner", "Activated a Nursery / Farm profile", "Nursery mode"),
        EcoBadge("eco_champion", "Canopy Champion", "Reached 500+ cumulative Eco-Points", "500+ points")
    )

    fun evaluateBadges(
        existing: List<String>,
        treesCount: Long,
        streak: Long,
        wasteCount: Long,
        ecoCoins: Long,
        ecoPoints: Long,
        accountType: String
    ): List<String> {
        val unlocked = existing.toMutableSet()
        if (treesCount >= 1) unlocked.add("first_seedling")
        if (treesCount >= 5) unlocked.add("grove_keeper")
        if (streak >= 3) unlocked.add("streak_3")
        if (streak >= 7) unlocked.add("streak_7")
        if (wasteCount >= 5) unlocked.add("zero_waste")
        if (ecoCoins >= 10) unlocked.add("coin_grower")
        if (accountType == "NURSERY") unlocked.add("nursery_partner")
        if (ecoPoints >= 500) unlocked.add("eco_champion")
        return unlocked.take(20)
    }
}

object EcoFormatters {
    fun stageLabel(stage: String): String = when (stage) {
        "SEEDLING" -> "Seedling"
        "SAPLING" -> "Sapling"
        "YOUNG_TREE" -> "Young Tree"
        "MATURE" -> "Mature Canopy"
        else -> "Seedling"
    }

    fun stageProgress(stage: String): Float = when (stage) {
        "SEEDLING" -> 0.25f
        "SAPLING" -> 0.50f
        "YOUNG_TREE" -> 0.75f
        "MATURE" -> 1.0f
        else -> 0.25f
    }

    fun inferStageFromHeight(heightCm: Long): String = when {
        heightCm >= 250 -> "MATURE"
        heightCm >= 120 -> "YOUNG_TREE"
        heightCm >= 50 -> "SAPLING"
        else -> "SEEDLING"
    }

    fun healthLabel(health: String): String = when (health) {
        "THRIVING" -> "Thriving"
        "NEEDS_WATER" -> "Needs Water"
        "NEEDS_CARE" -> "Needs Care"
        else -> "Thriving"
    }

    fun marketCategoryLabel(category: String): String = when (category) {
        "SEEDLING" -> "Seedling"
        "ECO_PRODUCT" -> "Eco Product"
        "CARBON_OFFSET" -> "Carbon Offset"
        "STORE_DISCOUNT" -> "Store Discount"
        else -> "Eco Item"
    }

    fun activityCategoryLabel(category: String): String = when (category) {
        "TREE_CARE" -> "Tree Care"
        "WASTE_SORTING" -> "Waste Sorting"
        "COMPOSTING" -> "Composting"
        "RECYCLING" -> "Recycling"
        "CLEANUP" -> "Clean-Up"
        "PLANTING" -> "Tree Planting"
        else -> "Eco Action"
    }

    fun eventTypeLabel(eventType: String): String = when (eventType) {
        "CLEANUP" -> "Clean-Up"
        "PLANTING_DRIVE" -> "Planting Drive"
        "WORKSHOP" -> "Workshop"
        else -> "Community"
    }
}
