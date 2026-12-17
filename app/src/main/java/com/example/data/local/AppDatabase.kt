package com.example.data.local

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    val country: String = "Bangladesh",
    val isGuest: Boolean = false,
    val isVip: Boolean = false,
    val vipDaysRemaining: Int = 0
)

@Entity(tableName = "payment_orders")
data class PaymentOrderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val username: String,
    val packageId: String,
    val packageName: String,
    val packageType: String,
    val amountBdt: Int,
    val rewardCoins: Int = 0,
    val rewardGems: Int = 0,
    val rewardItemId: String? = null,
    val senderBkashNumber: String,
    val transactionId: String,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = "PENDING",
    val rejectionReason: String? = null,
    val adminNote: String? = null
)

@Entity(tableName = "admin_settings")
data class AdminSettingsEntity(
    @PrimaryKey val id: String = "config_master",
    val bkashNumber: String = "01876543210",
    val bkashAccountType: String = "Personal (Send Money)",
    val isAutoApprove: Boolean = false,
    val noticeMessage: String = "Official bKash Manual Payment Gateway is Active. Orders processed within 2-5 minutes!",
    val coinBonusMultiplier: Float = 1.0f,
    val gemBonusMultiplier: Float = 1.0f,
    val adminPin: String = "",
    val adminPasscodeHash: String = "",
    val adminPasscodeSalt: String = ""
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

@Entity(
    tableName = "match_rooms",
    indices = [
        Index(value = ["displayCode"]),
        Index(value = ["matchSessionId"]),
        Index(value = ["statusName"]),
        Index(value = ["roomTypeName"]),
        Index(value = ["startedAtMs"])
    ]
)
data class MatchRoomEntity(
    @PrimaryKey val roomId: String,
    val displayCode: String,
    val modeName: String,
    val variantName: String,
    val environmentName: String,
    val statusName: String,
    val playersPayload: String,
    val currentTurnIndex: Int,
    val currentTurnPlayerId: String,
    val currentTurnPlayerName: String,
    val turnCount: Int,
    val totalRolls: Int,
    val diceHistoryPayload: String,
    val startedAtMs: Long,
    val endedAtMs: Long? = null,
    val pausedDurationMs: Long = 0L,
    val pauseStartedAtMs: Long? = null,
    val winnerSummary: String? = null,
    val isTeamMode: Boolean = false,
    val winningTeamId: Int? = null,
    val matchSessionId: String = "",
    val roomTypeName: String = "PUBLIC",
    val lastActivityAtMs: Long = 0L,
    val winnerVerificationPayload: String = "",
    val riskScore: Int = 0,
    val suspiciousCount: Int = 0,
    val cancellationReason: String? = null
)

@Entity(
    tableName = "match_events",
    indices = [
        Index(value = ["roomId"]),
        Index(value = ["matchSessionId"]),
        Index(value = ["actorId"]),
        Index(value = ["timestampMs"])
    ]
)
data class MatchEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roomId: String,
    val sequenceNumber: Int,
    val eventType: String,
    val actorId: String,
    val actorColor: String,
    val diceValue: Int? = null,
    val rollNonce: String? = null,
    val stateHash: String,
    val details: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val eventId: String = "",
    val matchSessionId: String = "",
    val validationStatus: String = "VERIFIED",
    val fromStep: Int? = null,
    val toStep: Int? = null
)

@Entity(
    tableName = "admin_audit_logs",
    indices = [
        Index(value = ["action"]),
        Index(value = ["targetRoomId"]),
        Index(value = ["timestampMs"])
    ]
)
data class AdminAuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,
    val targetRoomId: String? = null,
    val actorRole: String,
    val authorized: Boolean,
    val rateLimited: Boolean,
    val details: String,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "suspicious_events",
    indices = [
        Index(value = ["roomId"]),
        Index(value = ["playerId"]),
        Index(value = ["reviewStatus"]),
        Index(value = ["timestampMs"])
    ]
)
data class SuspiciousActivityEntity(
    @PrimaryKey val eventId: String,
    val roomId: String,
    val matchSessionId: String,
    val playerId: String,
    val playerName: String,
    val eventType: String,
    val severityWeight: Int,
    val details: String,
    val reviewStatus: String,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    val timestampMs: Long = System.currentTimeMillis()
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
    @Query("SELECT * FROM match_records ORDER BY timestamp DESC LIMIT 50")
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

@Dao
interface PaymentOrderDao {
    @Query("SELECT * FROM payment_orders ORDER BY timestamp DESC")
    fun getAllOrders(): Flow<List<PaymentOrderEntity>>

    @Query("SELECT * FROM payment_orders WHERE userId = :userId ORDER BY timestamp DESC")
    fun getUserOrders(userId: String): Flow<List<PaymentOrderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrder(order: PaymentOrderEntity)

    @Update
    suspend fun updateOrder(order: PaymentOrderEntity)

    @Query("DELETE FROM payment_orders WHERE id = :id")
    suspend fun deleteOrder(id: String)

    @Query("DELETE FROM payment_orders")
    suspend fun clearAllOrders()
}

@Dao
interface AdminSettingsDao {
    @Query("SELECT * FROM admin_settings WHERE id = :id LIMIT 1")
    fun getSettings(id: String = "config_master"): Flow<AdminSettingsEntity?>

    @Query("SELECT * FROM admin_settings WHERE id = :id LIMIT 1")
    suspend fun getSettingsOnce(id: String = "config_master"): AdminSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AdminSettingsEntity)
}

@Dao
interface MatchRoomDao {
    @Query("SELECT * FROM match_rooms ORDER BY startedAtMs DESC LIMIT 100")
    fun getRecentRooms(): Flow<List<MatchRoomEntity>>

    @Query("SELECT * FROM match_rooms ORDER BY startedAtMs DESC LIMIT 100")
    suspend fun getRecentRoomsOnce(): List<MatchRoomEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRoom(room: MatchRoomEntity)
}

@Dao
interface MatchEventDao {
    @Query("SELECT * FROM match_events ORDER BY timestampMs DESC LIMIT 300")
    fun getRecentEvents(): Flow<List<MatchEventEntity>>

    @Query("SELECT * FROM match_events ORDER BY timestampMs DESC LIMIT 300")
    suspend fun getRecentEventsOnce(): List<MatchEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvent(event: MatchEventEntity)
}

@Dao
interface AdminAuditDao {
    @Query("SELECT * FROM admin_audit_logs ORDER BY timestampMs DESC LIMIT 200")
    fun getRecentLogs(): Flow<List<AdminAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AdminAuditLogEntity)
}

@Dao
interface SuspiciousActivityDao {
    @Query("SELECT * FROM suspicious_events ORDER BY timestampMs DESC LIMIT 200")
    fun getRecentSuspiciousEvents(): Flow<List<SuspiciousActivityEntity>>

    @Query("SELECT * FROM suspicious_events ORDER BY timestampMs DESC LIMIT 200")
    suspend fun getRecentSuspiciousEventsOnce(): List<SuspiciousActivityEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: SuspiciousActivityEntity)
}

@Database(
    entities = [
        UserProfileEntity::class,
        MatchRecordEntity::class,
        AchievementEntity::class,
        PaymentOrderEntity::class,
        AdminSettingsEntity::class,
        MatchRoomEntity::class,
        MatchEventEntity::class,
        AdminAuditLogEntity::class,
        SuspiciousActivityEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun matchDao(): MatchDao
    abstract fun achievementDao(): AchievementDao
    abstract fun paymentOrderDao(): PaymentOrderDao
    abstract fun adminSettingsDao(): AdminSettingsDao
    abstract fun matchRoomDao(): MatchRoomDao
    abstract fun matchEventDao(): MatchEventDao
    abstract fun adminAuditDao(): AdminAuditDao
    abstract fun suspiciousActivityDao(): SuspiciousActivityDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE admin_settings ADD COLUMN adminPasscodeHash TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE admin_settings ADD COLUMN adminPasscodeSalt TEXT NOT NULL DEFAULT ''")
                // Wipe legacy plaintext default PIN if present
                db.execSQL("UPDATE admin_settings SET adminPin = ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS match_rooms (
                        roomId TEXT NOT NULL PRIMARY KEY,
                        displayCode TEXT NOT NULL,
                        modeName TEXT NOT NULL,
                        variantName TEXT NOT NULL,
                        environmentName TEXT NOT NULL,
                        statusName TEXT NOT NULL,
                        playersPayload TEXT NOT NULL,
                        currentTurnIndex INTEGER NOT NULL,
                        currentTurnPlayerId TEXT NOT NULL,
                        currentTurnPlayerName TEXT NOT NULL,
                        turnCount INTEGER NOT NULL,
                        totalRolls INTEGER NOT NULL,
                        diceHistoryPayload TEXT NOT NULL,
                        startedAtMs INTEGER NOT NULL,
                        endedAtMs INTEGER,
                        pausedDurationMs INTEGER NOT NULL,
                        pauseStartedAtMs INTEGER,
                        winnerSummary TEXT,
                        isTeamMode INTEGER NOT NULL,
                        winningTeamId INTEGER
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS match_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        roomId TEXT NOT NULL,
                        sequenceNumber INTEGER NOT NULL,
                        eventType TEXT NOT NULL,
                        actorId TEXT NOT NULL,
                        actorColor TEXT NOT NULL,
                        diceValue INTEGER,
                        rollNonce TEXT,
                        stateHash TEXT NOT NULL,
                        details TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS admin_audit_logs (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        action TEXT NOT NULL,
                        targetRoomId TEXT,
                        actorRole TEXT NOT NULL,
                        authorized INTEGER NOT NULL,
                        rateLimited INTEGER NOT NULL,
                        details TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN matchSessionId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN roomTypeName TEXT NOT NULL DEFAULT 'PUBLIC'")
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN lastActivityAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN winnerVerificationPayload TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN riskScore INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN suspiciousCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE match_rooms ADD COLUMN cancellationReason TEXT")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_rooms_displayCode ON match_rooms(displayCode)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_rooms_matchSessionId ON match_rooms(matchSessionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_rooms_statusName ON match_rooms(statusName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_rooms_roomTypeName ON match_rooms(roomTypeName)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_rooms_startedAtMs ON match_rooms(startedAtMs)")

                db.execSQL("ALTER TABLE match_events ADD COLUMN eventId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE match_events ADD COLUMN matchSessionId TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE match_events ADD COLUMN validationStatus TEXT NOT NULL DEFAULT 'VERIFIED'")
                db.execSQL("ALTER TABLE match_events ADD COLUMN fromStep INTEGER")
                db.execSQL("ALTER TABLE match_events ADD COLUMN toStep INTEGER")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_events_roomId ON match_events(roomId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_events_matchSessionId ON match_events(matchSessionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_events_actorId ON match_events(actorId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_match_events_timestampMs ON match_events(timestampMs)")

                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_audit_logs_action ON admin_audit_logs(action)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_audit_logs_targetRoomId ON admin_audit_logs(targetRoomId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_admin_audit_logs_timestampMs ON admin_audit_logs(timestampMs)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS suspicious_events (
                        eventId TEXT NOT NULL PRIMARY KEY,
                        roomId TEXT NOT NULL,
                        matchSessionId TEXT NOT NULL,
                        playerId TEXT NOT NULL,
                        playerName TEXT NOT NULL,
                        eventType TEXT NOT NULL,
                        severityWeight INTEGER NOT NULL,
                        details TEXT NOT NULL,
                        reviewStatus TEXT NOT NULL,
                        reviewedBy TEXT NOT NULL DEFAULT '',
                        reviewNote TEXT NOT NULL DEFAULT '',
                        timestampMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suspicious_events_roomId ON suspicious_events(roomId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suspicious_events_playerId ON suspicious_events(playerId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suspicious_events_reviewStatus ON suspicious_events(reviewStatus)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_suspicious_events_timestampMs ON suspicious_events(timestampMs)")
            }
        }
    }
}
