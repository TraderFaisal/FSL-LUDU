package com.example.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: String = "user_master",
    val username: String = "LudoPro_77",
    val email: String = "player@fslludo.com",
    val avatarId: Int = 1,
    val level: Int = 12,
    val xp: Int = 3450,
    val coins: Int = 18500,
    val gems: Int = 420,
    val totalMatches: Int = 250,
    val wins: Int = 180,
    val losses: Int = 70,
    val winRate: Int = 72,
    val longestStreak: Int = 15,
    val currentStreak: Int = 4,
    val tokensCaptured: Int = 340,
    val sixesRolled: Int = 890,
    val equippedBoardTheme: String = "Classic",
    val equippedDiceSkin: String = "Golden Ruby",
    val equippedTokenSkin: String = "Royal Crown",
    val equippedFrame: String = "Gold Dragon",
    val country: String = "🇧🇩 Bangladesh",
    val isGuest: Boolean = false
)

@Entity(tableName = "match_records")
data class MatchRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: String,
    val timestamp: Long = System.currentTimeMillis(),
    val rank: Int,
    val coinsEarned: Int,
    val xpEarned: Int,
    val tokensCaptured: Int = 0
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val currentProgress: Int,
    val isClaimed: Boolean = false
)

@Dao
interface UserDao {
    @Query("SELECT * FROM user_profile WHERE id = :id LIMIT 1")
    fun getUserProfile(id: String = "user_master"): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserProfile(profile: UserProfileEntity)
}

@Dao
interface MatchDao {
    @Query("SELECT * FROM match_records ORDER BY timestamp DESC LIMIT 20")
    fun getRecentMatches(): Flow<List<MatchRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatch(match: MatchRecordEntity)
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements")
    fun getAllAchievements(): Flow<List<AchievementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun updateAchievement(item: AchievementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AchievementEntity>)
}

@Database(
    entities = [UserProfileEntity::class, MatchRecordEntity::class, AchievementEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun matchDao(): MatchDao
    abstract fun achievementDao(): AchievementDao
}
