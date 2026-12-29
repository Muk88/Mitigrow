package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "local_users")
data class LocalUserEntity(
    @PrimaryKey val userId: String,
    val email: String,
    val displayName: String,
    val accountType: String,
    val nurseryName: String,
    val location: String,
    val ecoPoints: Long,
    val ecoCoins: Long,
    val currentStreak: Long,
    val longestStreak: Long,
    val treesPlantedCount: Long,
    val wasteActionsCount: Long,
    val lastActivityDate: String,
    val badgesCsv: String,
    val updatedAtMs: Long
)

@Entity(tableName = "local_trees")
data class LocalTreeEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val species: String,
    val locationName: String,
    val stage: String,
    val heightCm: Long,
    val healthStatus: String,
    val careCount: Long,
    val lastWateredDate: String,
    val notes: String,
    val updatedAtMs: Long
)

@Entity(tableName = "local_growth_logs")
data class LocalGrowthLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val treeId: String,
    val actionType: String,
    val heightCm: Long,
    val note: String,
    val pointsEarned: Long,
    val createdAtMs: Long
)

@Entity(tableName = "local_eco_activities")
data class LocalEcoActivityEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val category: String,
    val title: String,
    val description: String,
    val pointsEarned: Long,
    val activityDate: String,
    val createdAtMs: Long
)

@Entity(tableName = "local_redemptions")
data class LocalRedemptionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val itemId: String,
    val itemTitle: String,
    val category: String,
    val coinsSpent: Long,
    val voucherCode: String,
    val sellerName: String,
    val createdAtMs: Long
)

@Entity(tableName = "local_marketplace_items")
data class LocalMarketplaceItemEntity(
    @PrimaryKey val id: String,
    val sellerId: String,
    val sellerName: String,
    val sellerLocation: String,
    val title: String,
    val description: String,
    val category: String,
    val coinPrice: Long,
    val cashPriceLabel: String,
    val stockCount: Long,
    val status: String,
    val createdAtMs: Long
)

@Entity(tableName = "local_community_events")
data class LocalCommunityEventEntity(
    @PrimaryKey val id: String,
    val organizerId: String,
    val organizerName: String,
    val groupName: String,
    val title: String,
    val description: String,
    val location: String,
    val eventDateLabel: String,
    val eventType: String,
    val participantUidsCsv: String,
    val participantCount: Long,
    val status: String,
    val createdAtMs: Long
)

@Dao
interface MitiLocalDao {
    @Query("SELECT * FROM local_users WHERE userId = :userId LIMIT 1")
    fun observeUser(userId: String): Flow<LocalUserEntity?>

    @Query("SELECT * FROM local_users WHERE userId = :userId LIMIT 1")
    suspend fun getUserById(userId: String): LocalUserEntity?

    @Query("SELECT * FROM local_users WHERE lower(email) = lower(:email) LIMIT 1")
    suspend fun getUserByEmail(email: String): LocalUserEntity?

    @Query("SELECT * FROM local_users ORDER BY ecoPoints DESC, treesPlantedCount DESC")
    fun observeAllUsersRanked(): Flow<List<LocalUserEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: LocalUserEntity)

    @Query("SELECT * FROM local_trees WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeTrees(userId: String): Flow<List<LocalTreeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTree(tree: LocalTreeEntity)

    @Query("DELETE FROM local_trees WHERE id = :treeId AND userId = :userId")
    suspend fun deleteTree(treeId: String, userId: String)

    @Query("SELECT * FROM local_growth_logs WHERE userId = :userId AND treeId = :treeId ORDER BY createdAtMs DESC")
    fun observeGrowthLogs(userId: String, treeId: String): Flow<List<LocalGrowthLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGrowthLog(log: LocalGrowthLogEntity)

    @Query("DELETE FROM local_growth_logs WHERE treeId = :treeId AND userId = :userId")
    suspend fun deleteLogsForTree(treeId: String, userId: String)

    @Query("SELECT * FROM local_eco_activities WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeActivities(userId: String): Flow<List<LocalEcoActivityEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(activity: LocalEcoActivityEntity)

    @Query("SELECT * FROM local_redemptions WHERE userId = :userId ORDER BY createdAtMs DESC")
    fun observeRedemptions(userId: String): Flow<List<LocalRedemptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRedemption(redemption: LocalRedemptionEntity)

    @Query("SELECT * FROM local_marketplace_items WHERE status = 'ACTIVE' ORDER BY createdAtMs DESC")
    fun observeActiveMarketplaceItems(): Flow<List<LocalMarketplaceItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarketplaceItem(item: LocalMarketplaceItemEntity)

    @Query("SELECT * FROM local_community_events WHERE status = 'OPEN' ORDER BY createdAtMs DESC")
    fun observeOpenCommunityEvents(): Flow<List<LocalCommunityEventEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCommunityEvent(event: LocalCommunityEventEntity)
}

@Database(
    entities = [
        LocalUserEntity::class,
        LocalTreeEntity::class,
        LocalGrowthLogEntity::class,
        LocalEcoActivityEntity::class,
        LocalRedemptionEntity::class,
        LocalMarketplaceItemEntity::class,
        LocalCommunityEventEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MitiLocalDatabase : RoomDatabase() {
    abstract fun dao(): MitiLocalDao

    companion object {
        @Volatile
        private var INSTANCE: MitiLocalDatabase? = null

        fun getInstance(context: Context): MitiLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MitiLocalDatabase::class.java,
                    "mitigrow_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
