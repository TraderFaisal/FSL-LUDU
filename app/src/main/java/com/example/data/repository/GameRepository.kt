package com.example.data.repository

import android.content.Context
import androidx.room.Room
import com.example.data.local.*
import com.example.data.remote.FirestoreRepository
import com.example.model.*
import com.example.security.AdminAuthService
import com.example.security.AntiCheatEngine
import com.example.security.MatchAuthorityService
import com.example.security.SecureMatchCodec
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class GameRepository(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.IO)
    private val prefs by lazy {
        context.applicationContext.getSharedPreferences("fsl_ludo_extras", Context.MODE_PRIVATE)
    }

    private val db: AppDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "fsl_ludo_db"
        ).addMigrations(AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4).build()
    }

    private val _adminAuditLogs = MutableStateFlow<List<AdminAuditRecord>>(emptyList())
    val adminAuditLogs: StateFlow<List<AdminAuditRecord>> = _adminAuditLogs.asStateFlow()

    val adminAuthService: AdminAuthService = AdminAuthService(
        auditSink = { record ->
            _adminAuditLogs.value = (listOf(record) + _adminAuditLogs.value).take(150)
            scope.launch {
                db.adminAuditDao().insertLog(
                    AdminAuditLogEntity(
                        action = record.action,
                        targetRoomId = record.targetRoomId,
                        actorRole = record.actorRole,
                        authorized = record.authorized,
                        rateLimited = record.rateLimited,
                        details = record.details,
                        timestampMs = record.timestampMs
                    )
                )
            }
        }
    )

    val adminAuthStatus: StateFlow<AdminAuthStatus> = adminAuthService.authStatus

    val antiCheatEngine: AntiCheatEngine = AntiCheatEngine(
        onPersistEvent = { ev ->
            scope.launch {
                db.suspiciousActivityDao().upsertEvent(
                    SuspiciousActivityEntity(
                        eventId = ev.eventId,
                        roomId = ev.roomId,
                        matchSessionId = ev.matchSessionId,
                        playerId = ev.playerId,
                        playerName = ev.playerName,
                        eventType = ev.eventType.name,
                        severityWeight = ev.severityWeight,
                        details = ev.details,
                        reviewStatus = ev.reviewStatus.name,
                        reviewedBy = ev.reviewedBy,
                        reviewNote = ev.reviewNote,
                        timestampMs = ev.timestampMs
                    )
                )
                firestoreRepo?.syncSuspiciousEvent(ev)
            }
        }
    )

    val matchAuthorityService: MatchAuthorityService = MatchAuthorityService(
        adminAuth = adminAuthService,
        antiCheatEngine = antiCheatEngine,
        persistRoomCallback = { snap ->
            scope.launch {
                db.matchRoomDao().upsertRoom(
                    MatchRoomEntity(
                        roomId = snap.roomId,
                        displayCode = snap.displayCode,
                        modeName = snap.mode.name,
                        variantName = snap.variant.name,
                        environmentName = snap.environment.name,
                        statusName = snap.status.name,
                        playersPayload = SecureMatchCodec.encodePlayers(snap.players),
                        currentTurnIndex = snap.currentTurnIndex,
                        currentTurnPlayerId = snap.currentTurnPlayerId,
                        currentTurnPlayerName = snap.currentTurnPlayerName,
                        turnCount = snap.turnCount,
                        totalRolls = snap.totalRolls,
                        diceHistoryPayload = SecureMatchCodec.encodeDiceHistory(snap.diceHistory),
                        startedAtMs = snap.startedAtMs,
                        endedAtMs = snap.endedAtMs,
                        pausedDurationMs = snap.pausedDurationMs,
                        pauseStartedAtMs = snap.pauseStartedAtMs,
                        winnerSummary = snap.winnerSummary,
                        isTeamMode = snap.isTeamMode,
                        winningTeamId = snap.winningTeamId,
                        matchSessionId = snap.matchSessionId,
                        roomTypeName = snap.roomType.name,
                        lastActivityAtMs = snap.lastActivityAtMs,
                        winnerVerificationPayload = snap.winnerVerification?.let {
                            SecureMatchCodec.encodeVerification(it)
                        } ?: "",
                        riskScore = snap.riskScore,
                        suspiciousCount = snap.suspiciousCount,
                        cancellationReason = snap.cancellationReason
                    )
                )
                firestoreRepo?.syncRoomSnapshot(snap)
            }
        },
        persistEventCallback = { ev ->
            scope.launch {
                db.matchEventDao().insertEvent(
                    MatchEventEntity(
                        roomId = ev.roomId,
                        sequenceNumber = ev.sequenceNumber,
                        eventType = ev.eventType.name,
                        actorId = ev.actorId,
                        actorColor = ev.actorColor,
                        diceValue = ev.diceValue,
                        rollNonce = ev.rollNonce,
                        stateHash = ev.stateHash,
                        details = ev.details,
                        timestampMs = ev.timestampMs,
                        eventId = ev.eventId,
                        matchSessionId = ev.matchSessionId,
                        validationStatus = ev.validationStatus,
                        fromStep = ev.fromStep,
                        toStep = ev.toStep
                    )
                )
            }
        }
    )

    val suspiciousEvents: StateFlow<List<SuspiciousActivityEvent>> = matchAuthorityService.suspiciousEvents
    val playerRiskProfiles: StateFlow<List<PlayerRiskProfile>> = matchAuthorityService.playerRiskProfiles

    private val _userProfile = MutableStateFlow(UserProfile())
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private val _friends = MutableStateFlow<List<FriendUser>>(emptyList())
    val friends: StateFlow<List<FriendUser>> = _friends.asStateFlow()

    private val _achievements = MutableStateFlow<List<AchievementItem>>(emptyList())
    val achievements: StateFlow<List<AchievementItem>> = _achievements.asStateFlow()

    private val _shopItems = MutableStateFlow<List<ShopItem>>(emptyList())
    val shopItems: StateFlow<List<ShopItem>> = _shopItems.asStateFlow()

    private val _dailyRewards = MutableStateFlow<List<DailyRewardDay>>(emptyList())
    val dailyRewards: StateFlow<List<DailyRewardDay>> = _dailyRewards.asStateFlow()

    private val _tournaments = MutableStateFlow<List<TournamentItem>>(emptyList())
    val tournaments: StateFlow<List<TournamentItem>> = _tournaments.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationItem>>(emptyList())
    val notifications: StateFlow<List<NotificationItem>> = _notifications.asStateFlow()

    private val _leaderboard = MutableStateFlow<List<LeaderboardEntry>>(emptyList())
    val leaderboard: StateFlow<List<LeaderboardEntry>> = _leaderboard.asStateFlow()

    private val _premiumPackages = MutableStateFlow<List<PremiumPackage>>(emptyList())
    val premiumPackages: StateFlow<List<PremiumPackage>> = _premiumPackages.asStateFlow()

    private val _paymentOrders = MutableStateFlow<List<PaymentOrder>>(emptyList())
    val paymentOrders: StateFlow<List<PaymentOrder>> = _paymentOrders.asStateFlow()

    private val _adminConfig = MutableStateFlow(AdminConfig())
    val adminConfig: StateFlow<AdminConfig> = _adminConfig.asStateFlow()

    private val _recentMatches = MutableStateFlow<List<MatchRecordEntity>>(emptyList())
    val recentMatches: StateFlow<List<MatchRecordEntity>> = _recentMatches.asStateFlow()

    private val _unlockedBoards = MutableStateFlow<Set<String>>(setOf("Classic Royal Wood", "Classic", "Classic Board", "Cyber Neon Arena", "Cyber Neon Theme"))
    val unlockedBoards: StateFlow<Set<String>> = _unlockedBoards.asStateFlow()

    private val _unlockedDiceFx = MutableStateFlow<Set<String>>(
        setOf(
            DiceColorStyle.CLASSIC_IVORY.id,
            DiceAnimStyle.SPIN_3D.id,
            VictoryEffectStyle.CLASSIC_CONFETTI.id
        )
    )
    val unlockedDiceFx: StateFlow<Set<String>> = _unlockedDiceFx.asStateFlow()

    private val _powerUps = MutableStateFlow(PowerUpInventory())
    val powerUps: StateFlow<PowerUpInventory> = _powerUps.asStateFlow()

    private val _missions = MutableStateFlow<List<MissionItem>>(emptyList())
    val missions: StateFlow<List<MissionItem>> = _missions.asStateFlow()

    private val _lastFreeSpinDay = MutableStateFlow("")
    val canFreeSpinToday: Boolean
        get() = _lastFreeSpinDay.value != todayKey()

    private val _passPlayControl = MutableStateFlow(PassPlayAdminControl())
    val passPlayControl: StateFlow<PassPlayAdminControl> = _passPlayControl.asStateFlow()

    // ================= Cloud Firestore State & Analytics =================

    val firestoreRepo: FirestoreRepository? by lazy {
        runCatching {
            if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) {
                FirestoreRepository(context.applicationContext)
            } else null
        }.getOrNull()
    }

    private var boundUid: String? = null
    private var staffListenersStartedForUid: String? = null
    private val cloudSessionJobs = mutableListOf<Job>()
    private val staffListenerJobs = mutableListOf<Job>()
    private var profileMirrorJob: Job? = null

    private val _cloudUserProfile = MutableStateFlow<UserCloudProfile?>(null)
    val cloudUserProfile: StateFlow<UserCloudProfile?> = _cloudUserProfile.asStateFlow()

    private val _myAdminRoleRecord = MutableStateFlow<AdminRoleRecord?>(null)
    val myAdminRoleRecord: StateFlow<AdminRoleRecord?> = _myAdminRoleRecord.asStateFlow()

    private val _appSettings = MutableStateFlow(AppSettingsCloud())
    val appSettings: StateFlow<AppSettingsCloud> = _appSettings.asStateFlow()

    private val _allUsersCloud = MutableStateFlow<List<UserCloudProfile>>(emptyList())
    val allUsersCloud: StateFlow<List<UserCloudProfile>> = _allUsersCloud.asStateFlow()

    private val _allAdminRoles = MutableStateFlow<List<AdminRoleRecord>>(emptyList())
    val allAdminRoles: StateFlow<List<AdminRoleRecord>> = _allAdminRoles.asStateFlow()

    private val _allRoomsCloud = MutableStateFlow<List<CloudRoomRecord>>(emptyList())
    val allRoomsCloud: StateFlow<List<CloudRoomRecord>> = _allRoomsCloud.asStateFlow()

    private val _allMatchesCloud = MutableStateFlow<List<CloudMatchRecord>>(emptyList())
    val allMatchesCloud: StateFlow<List<CloudMatchRecord>> = _allMatchesCloud.asStateFlow()

    private val _allTicketsCloud = MutableStateFlow<List<SupportTicket>>(emptyList())
    val allTicketsCloud: StateFlow<List<SupportTicket>> = _allTicketsCloud.asStateFlow()

    private val _myTicketsCloud = MutableStateFlow<List<SupportTicket>>(emptyList())
    val myTicketsCloud: StateFlow<List<SupportTicket>> = _myTicketsCloud.asStateFlow()

    private val _allReportsCloud = MutableStateFlow<List<UserReport>>(emptyList())
    val allReportsCloud: StateFlow<List<UserReport>> = _allReportsCloud.asStateFlow()

    private val _allAiUsageCloud = MutableStateFlow<List<AiUsageRecord>>(emptyList())
    val allAiUsageCloud: StateFlow<List<AiUsageRecord>> = _allAiUsageCloud.asStateFlow()

    private val _myAiUsageCloud = MutableStateFlow<List<AiUsageRecord>>(emptyList())
    val myAiUsageCloud: StateFlow<List<AiUsageRecord>> = _myAiUsageCloud.asStateFlow()

    private val _cloudAuditLogs = MutableStateFlow<List<AdminActivityCloudLog>>(emptyList())
    val cloudAuditLogs: StateFlow<List<AdminActivityCloudLog>> = _cloudAuditLogs.asStateFlow()

    private val _loginActivitiesCloud = MutableStateFlow<List<LoginActivityRecord>>(emptyList())
    val loginActivitiesCloud: StateFlow<List<LoginActivityRecord>> = _loginActivitiesCloud.asStateFlow()

    private val _cloudPaymentOrders = MutableStateFlow<List<PaymentOrder>>(emptyList())
    val cloudPaymentOrders: StateFlow<List<PaymentOrder>> = _cloudPaymentOrders.asStateFlow()

    private val _allSuspiciousCloud = MutableStateFlow<List<CloudSuspiciousEvent>>(emptyList())
    val allSuspiciousCloud: StateFlow<List<CloudSuspiciousEvent>> = _allSuspiciousCloud.asStateFlow()

    private val _realAnalyticsSummary = MutableStateFlow(RealAnalyticsSummary())
    val realAnalyticsSummary: StateFlow<RealAnalyticsSummary> = _realAnalyticsSummary.asStateFlow()

    private val _cloudSyncError = MutableStateFlow<String?>(null)
    val cloudSyncError: StateFlow<String?> = _cloudSyncError.asStateFlow()

    val spinSlices: List<SpinSlice> = listOf(
        SpinSlice("s1", "500 Coins", "COIN", 0xFF3B82F6, coins = 500),
        SpinSlice("s2", "20 Gems", "GEM", 0xFF06B6D4, gems = 20),
        SpinSlice("s3", "2,500 Coins", "COIN", 0xFFF59E0B, coins = 2500),
        SpinSlice("s4", "2x Rerolls", "REROLL", 0xFF8B5CF6, powerUp = PowerUpType.REROLL),
        SpinSlice("s5", "1,000 Coins", "COIN", 0xFF10B981, coins = 1000),
        SpinSlice("s6", "50 Gems", "GEM", 0xFFEC4899, gems = 50),
        SpinSlice("s7", "2x Shields", "SHIELD", 0xFF6366F1, powerUp = PowerUpType.SHIELD),
        SpinSlice("s8", "JACKPOT 10K", "CROWN", 0xFFEF4444, coins = 10000, gems = 25)
    )

    init {
        initDefaultData()
    }

    private fun initDefaultData() {
        scope.launch {
            // Load or initialize user profile from DB
            db.userDao().getUserProfile().collect { entity ->
                if (entity != null) {
                    _userProfile.value = mapEntityToProfile(entity)
                } else {
                    val defaultEntity = UserProfileEntity()
                    db.userDao().saveUserProfile(defaultEntity)
                    _userProfile.value = mapEntityToProfile(defaultEntity)
                }
            }
        }

        // Load bKash orders from DB
        scope.launch {
            db.paymentOrderDao().getAllOrders().collect { orderEntities ->
                _paymentOrders.value = orderEntities.map { mapEntityToOrder(it) }
            }
        }

        // Load Admin Settings from DB + extra Paid Plan / Nagad / Rocket prefs
        scope.launch {
            db.adminSettingsDao().getSettings().collect { configEntity ->
                val paidPlansOn = prefs.getBoolean("admin_paid_plans_enabled", true)
                val manualBdtOn = prefs.getBoolean("admin_manual_bdt_enabled", true)
                val nagadNum = prefs.getString("admin_nagad_number", "01712345678") ?: "01712345678"
                val rocketNum = prefs.getString("admin_rocket_number", "019123456789") ?: "019123456789"
                if (configEntity != null) {
                    adminAuthService.loadPersistedCredential(
                        hash = configEntity.adminPasscodeHash,
                        salt = configEntity.adminPasscodeSalt
                    )
                    _adminConfig.value = AdminConfig(
                        bkashNumber = configEntity.bkashNumber,
                        bkashAccountType = configEntity.bkashAccountType,
                        nagadNumber = nagadNum,
                        rocketNumber = rocketNum,
                        paidPlansEnabled = paidPlansOn,
                        manualPaymentBdtEnabled = manualBdtOn,
                        isAutoApprove = configEntity.isAutoApprove,
                        noticeMessage = configEntity.noticeMessage,
                        coinBonusMultiplier = configEntity.coinBonusMultiplier,
                        gemBonusMultiplier = configEntity.gemBonusMultiplier,
                        isAdminPasscodeConfigured = configEntity.adminPasscodeHash.isNotBlank() && configEntity.adminPasscodeSalt.isNotBlank()
                    )
                } else {
                    val defaultConfig = AdminSettingsEntity()
                    db.adminSettingsDao().saveSettings(defaultConfig)
                }
            }
        }

        // Hydrate secure match rooms, events, suspicious events, and audit logs from Room DB
        scope.launch {
            val savedRooms = db.matchRoomDao().getRecentRoomsOnce().map { e ->
                AdminRoomSnapshot(
                    roomId = e.roomId,
                    displayCode = e.displayCode,
                    mode = runCatching { GameMode.valueOf(e.modeName) }.getOrDefault(GameMode.PLAY_WITH_AI),
                    variant = runCatching { GameVariant.valueOf(e.variantName) }.getOrDefault(GameVariant.CLASSIC),
                    environment = runCatching { MatchEnvironment.valueOf(e.environmentName) }.getOrDefault(MatchEnvironment.LOCAL_PASS_PLAY),
                    status = runCatching { MatchStatus.valueOf(e.statusName) }.getOrDefault(MatchStatus.COMPLETED),
                    players = SecureMatchCodec.decodePlayers(e.playersPayload),
                    currentTurnIndex = e.currentTurnIndex,
                    currentTurnPlayerId = e.currentTurnPlayerId,
                    currentTurnPlayerName = e.currentTurnPlayerName,
                    turnCount = e.turnCount,
                    totalRolls = e.totalRolls,
                    diceHistory = SecureMatchCodec.decodeDiceHistory(e.diceHistoryPayload),
                    startedAtMs = e.startedAtMs,
                    endedAtMs = e.endedAtMs,
                    pausedDurationMs = e.pausedDurationMs,
                    pauseStartedAtMs = e.pauseStartedAtMs,
                    winnerSummary = e.winnerSummary,
                    isTeamMode = e.isTeamMode,
                    winningTeamId = e.winningTeamId,
                    forcedTestDice = null,
                    matchSessionId = e.matchSessionId.ifBlank { e.roomId },
                    roomType = RoomType.fromString(e.roomTypeName),
                    lastActivityAtMs = if (e.lastActivityAtMs > 0L) e.lastActivityAtMs else (e.endedAtMs ?: e.startedAtMs),
                    winnerVerification = SecureMatchCodec.decodeVerification(e.winnerVerificationPayload),
                    riskScore = e.riskScore,
                    suspiciousCount = e.suspiciousCount,
                    cancellationReason = e.cancellationReason
                )
            }
            val savedEvents = db.matchEventDao().getRecentEventsOnce().map { e ->
                MatchEventRecord(
                    id = e.id,
                    roomId = e.roomId,
                    sequenceNumber = e.sequenceNumber,
                    eventType = runCatching { MatchEventType.valueOf(e.eventType) }.getOrDefault(MatchEventType.TEST_ACTION),
                    actorId = e.actorId,
                    actorColor = e.actorColor,
                    diceValue = e.diceValue,
                    rollNonce = e.rollNonce,
                    stateHash = e.stateHash,
                    details = e.details,
                    timestampMs = e.timestampMs,
                    eventId = e.eventId.ifBlank { "EVT-${e.roomId}-${e.sequenceNumber}" },
                    matchSessionId = e.matchSessionId.ifBlank { e.roomId },
                    validationStatus = e.validationStatus.ifBlank { "VERIFIED" },
                    fromStep = e.fromStep,
                    toStep = e.toStep
                )
            }
            val savedSuspicious = db.suspiciousActivityDao().getRecentSuspiciousEventsOnce().map { s ->
                SuspiciousActivityEvent(
                    eventId = s.eventId,
                    roomId = s.roomId,
                    matchSessionId = s.matchSessionId,
                    playerId = s.playerId,
                    playerName = s.playerName,
                    eventType = AntiCheatEventType.fromString(s.eventType),
                    severityWeight = s.severityWeight,
                    details = s.details,
                    reviewStatus = SuspiciousReviewStatus.fromString(s.reviewStatus),
                    reviewedBy = s.reviewedBy,
                    reviewNote = s.reviewNote,
                    timestampMs = s.timestampMs
                )
            }
            matchAuthorityService.hydratePersistedHistory(savedRooms, savedEvents, savedSuspicious)
        }

        scope.launch {
            db.adminAuditDao().getRecentLogs().collect { logs ->
                _adminAuditLogs.value = logs.map {
                    AdminAuditRecord(
                        id = it.id,
                        action = it.action,
                        targetRoomId = it.targetRoomId,
                        actorRole = it.actorRole,
                        authorized = it.authorized,
                        rateLimited = it.rateLimited,
                        details = it.details,
                        timestampMs = it.timestampMs
                    )
                }
            }
        }

        // Load Match History from Room
        scope.launch {
            db.matchDao().getRecentMatches().collect { list ->
                _recentMatches.value = list
            }
        }

        loadExtrasFromPrefs()

        // Friends seed data
        _friends.value = listOf(
            FriendUser("f1", "Tanvir_King", 2, 18, FriendStatus.ONLINE, 78, "BD"),
            FriendUser("f2", "Sarah_LudoQueen", 3, 14, FriendStatus.IN_GAME, 69, "BD"),
            FriendUser("f3", "Alex_ProGamer", 4, 22, FriendStatus.ONLINE, 82, "GB"),
            FriendUser("f4", "Rahim_Challenger", 1, 9, FriendStatus.OFFLINE, 61, "BD"),
            FriendUser("f5", "Zubair_Master", 5, 25, FriendStatus.ONLINE, 88, "BD")
        )

        // Shop Items catalog (EVERY item now has direct BDT manual purchase support!)
        val unlockedBoardsSet = _unlockedBoards.value
        val unlockedShopSet = prefs.getStringSet("unlocked_shop_items", emptySet()) ?: emptySet()
        fun isUnlocked(name: String, defaultFree: Boolean = false): Boolean =
            defaultFree || unlockedBoardsSet.contains(name) || unlockedShopSet.contains(name)

        _shopItems.value = listOf(
            ShopItem("t1", "Classic Royal Wood", ShopCategory.BOARD_THEMES, 0, 0, true, true, "BOARD", "Warm walnut craftsmanship with ivory track tiles & brass trim", priceBdt = 0),
            ShopItem("t2", "Cyber Neon Arena", ShopCategory.BOARD_THEMES, 5000, 50, true, false, "BOLT", "High-voltage obsidian grid with glowing cyan circuit lines", priceBdt = 49),
            ShopItem("t3", "Royal Gold Palace", ShopCategory.BOARD_THEMES, 12000, 150, isUnlocked("Royal Gold Palace"), false, "CROWN", "Imperial 24k gold marble tiles with sovereign crown safe spots", priceBdt = 149),
            ShopItem("t4", "Dark Velvet Mystic", ShopCategory.BOARD_THEMES, 8000, 80, isUnlocked("Dark Velvet Mystic"), false, "STAR", "Deep plum obsidian board with ultraviolet mystic sigils", priceBdt = 99),
            ShopItem("t5", "Dhaka Jamdani Art", ShopCategory.BOARD_THEMES, 4000, 40, isUnlocked("Dhaka Jamdani Art"), false, "HEX", "Bangladeshi Alpona & Jamdani craft with lotus safe tiles", priceBdt = 59),
            ShopItem("t6", "Midnight Galaxy", ShopCategory.BOARD_THEMES, 6500, 65, isUnlocked("Midnight Galaxy"), false, "STAR", "Deep-space starfield track with nebula glow", priceBdt = 79),
            ShopItem("t7", "Diamond Ice Frost", ShopCategory.BOARD_THEMES, 7000, 70, isUnlocked("Diamond Ice Frost"), false, "GEM", "Glacial crystal tiles with snowflake sanctuaries", priceBdt = 89),
            ShopItem("t8", "Volcanic Dragon", ShopCategory.BOARD_THEMES, 9500, 95, isUnlocked("Volcanic Dragon"), false, "FIRE", "Basalt stones forged over glowing molten magma seams", priceBdt = 119),
            ShopItem("t9", "Emerald Temple", ShopCategory.BOARD_THEMES, 5500, 55, isUnlocked("Emerald Temple"), false, "SHIELD", "Ancient jade ruins carved with temple gold", priceBdt = 69),
            ShopItem("t10", "Sakura Zen Garden", ShopCategory.BOARD_THEMES, 6000, 60, isUnlocked("Sakura Zen Garden"), false, "STAR", "Twilight slate paired with warm blossom paper", priceBdt = 75),

            ShopItem("d1", "Golden Ruby Dice", ShopCategory.DICE_SKINS, 0, 0, true, true, "DICE", "Crafted with pure polished 24k gold", priceBdt = 0),
            ShopItem("d2", "Neon Cyber Dice", ShopCategory.DICE_SKINS, 3000, 30, isUnlocked("Neon Cyber Dice"), false, "DICE", "Holographic rolling dice with laser trails", priceBdt = 49),
            ShopItem("d3", "Dragon Flame Dice", ShopCategory.DICE_SKINS, 7500, 90, isUnlocked("Dragon Flame Dice"), false, "FIRE", "Blazing fiery animated surface", priceBdt = 99),
            ShopItem("d4", "Diamond Frost Dice", ShopCategory.DICE_SKINS, 10000, 120, isUnlocked("Diamond Frost Dice"), false, "GEM", "Sparkling icy crystal facets", priceBdt = 129),

            ShopItem("k1", "Royal Crown Tokens", ShopCategory.TOKEN_SKINS, 0, 0, true, true, "CROWN", "Regal golden crown tokens", priceBdt = 0),
            ShopItem("k2", "Cosmic Orb Tokens", ShopCategory.TOKEN_SKINS, 4500, 45, isUnlocked("Cosmic Orb Tokens"), false, "STAR", "Floating spherical energy spheres", priceBdt = 59),
            ShopItem("k3", "Knight Helm Tokens", ShopCategory.TOKEN_SKINS, 6000, 60, isUnlocked("Knight Helm Tokens"), false, "SHIELD", "Medieval warrior armor pawns", priceBdt = 79),
            ShopItem("k4", "Shadow Tornado Tokens", ShopCategory.TOKEN_SKINS, 7500, 75, isUnlocked("Shadow Tornado Tokens"), false, "TORNADO", "Ninja umbrella-hat spinning vortex pawns with glowing eyes", priceBdt = 89),

            ShopItem("f1", "Gold Dragon Frame", ShopCategory.PROFILE_FRAMES, 0, 0, true, true, "TROPHY", "Legendary golden dragon avatar border", priceBdt = 0),
            ShopItem("f2", "Neon Hex Frame", ShopCategory.PROFILE_FRAMES, 2500, 25, isUnlocked("Neon Hex Frame"), false, "HEX", "Pulsing high-tech cyber avatar ring", priceBdt = 39),
            ShopItem("f3", "Crown Master Frame", ShopCategory.PROFILE_FRAMES, 9000, 100, isUnlocked("Crown Master Frame"), false, "CROWN", "Top 100 champion grand frame", priceBdt = 109),

            ShopItem("c1", "Pouch of Coins (10k)", ShopCategory.COIN_PACKS, 0, 50, false, false, "COIN", "+10,000 Gold Coins", priceBdt = 25),
            ShopItem("c2", "Chest of Coins (50k)", ShopCategory.COIN_PACKS, 0, 200, false, false, "COIN", "+50,000 Gold Coins", priceBdt = 50),
            ShopItem("c3", "Mountain of Coins (150k)", ShopCategory.COIN_PACKS, 0, 500, false, false, "COIN", "+150,000 Gold Coins", priceBdt = 120)
        )

        // Paid Plans & BDT Manual Store Catalog
        _premiumPackages.value = listOf(
            PremiumPackage("plan_starter", "Starter Pro Plan (7 Days)", PremiumCategory.PAID_PLANS, 99, rewardCoins = 50000, rewardGems = 100, icon = "STAR", description = "7 Days VIP Badge + All Boards Open + 5x Power-Up Pack", tag = "PAID PLAN", isVipPass = true, vipDays = 7, rewardPowerUpsCount = 5),
            PremiumPackage("plan_royalty", "Royalty VIP Plan (30 Days)", PremiumCategory.PAID_PLANS, 299, rewardCoins = 150000, rewardGems = 350, icon = "CROWN", description = "30 Days Royalty VIP + All Boards + 15x Power-Ups", tag = "POPULAR", isVipPass = true, vipDays = 30, rewardPowerUpsCount = 15),
            PremiumPackage("plan_emperor", "Emperor VIP Plan (90 Days)", PremiumCategory.PAID_PLANS, 699, rewardCoins = 400000, rewardGems = 1000, icon = "TROPHY", description = "90 Days Emperor VIP + 400K Coins + 30x Power-Ups", tag = "BEST VALUE", isVipPass = true, vipDays = 90, rewardPowerUpsCount = 30),
            PremiumPackage("plan_lifetime", "Lifetime Legend All-Access", PremiumCategory.PAID_PLANS, 1499, rewardCoins = 1500000, rewardGems = 3000, rewardItemName = "ALL_ACCESS", icon = "GEM", description = "Unlocks ALL Boards, Dice Colors, Roll FX & 365D VIP", tag = "ALL UNLOCK", isVipPass = true, vipDays = 365, rewardPowerUpsCount = 50, unlockAllItems = true),

            PremiumPackage("b_c1", "50,000 Coins", PremiumCategory.COIN_BUNDLES, 50, rewardCoins = 50000, icon = "COIN", description = "Starter bundle to join big league matches", tag = "HOT"),
            PremiumPackage("b_c2", "200,000 Coins", PremiumCategory.COIN_BUNDLES, 150, rewardCoins = 200000, icon = "COIN", description = "High roller coin stack with 25% bonus", tag = "POPULAR"),
            PremiumPackage("b_c3", "600,000 Coins", PremiumCategory.COIN_BUNDLES, 350, rewardCoins = 600000, icon = "COIN", description = "Pro tournament player reserve bank", tag = "BEST VALUE"),
            PremiumPackage("b_c4", "2,000,000 Coins", PremiumCategory.COIN_BUNDLES, 999, rewardCoins = 2000000, icon = "CROWN", description = "Grand Master billionaire treasury", tag = "MEGA"),

            PremiumPackage("b_g1", "100 Emerald Gems", PremiumCategory.GEM_POUCHES, 60, rewardGems = 100, icon = "GEM", description = "Buy premium skins & special tournament passes"),
            PremiumPackage("b_g2", "350 Emerald Gems", PremiumCategory.GEM_POUCHES, 180, rewardGems = 350, icon = "GEM", description = "Popular gem pack with 50 bonus gems", tag = "POPULAR"),
            PremiumPackage("b_g3", "1,000 Emerald Gems", PremiumCategory.GEM_POUCHES, 450, rewardGems = 1000, icon = "GEM", description = "Unlock luxury animated boards & dice", tag = "BEST VALUE"),
            PremiumPackage("b_g4", "3,000 Emerald Gems", PremiumCategory.GEM_POUCHES, 1200, rewardGems = 3000, icon = "CROWN", description = "Ultimate collector vault for top masters"),

            PremiumPackage("b_pu1", "Tactical Power-Up Pack", PremiumCategory.POWER_UPS, 49, rewardCoins = 10000, icon = "BOLT", description = "+10 Rerolls, +10 Shields & +10 Turbo 2x Boosts", tag = "HOT", rewardPowerUpsCount = 10),
            PremiumPackage("b_pu2", "Mega Power-Up Vault", PremiumCategory.POWER_UPS, 129, rewardCoins = 30000, rewardGems = 50, icon = "SHIELD", description = "+30 Rerolls, +30 Shields & +30 Turbo 2x Boosts", tag = "PRO", rewardPowerUpsCount = 30),

            PremiumPackage("b_combo_gold", "Royal Gold Combo Bundle", PremiumCategory.SPECIAL_BUNDLES, 399, rewardCoins = 250000, rewardGems = 400, rewardItemName = "Royal Gold Palace", rewardItemCategory = ShopCategory.BOARD_THEMES, icon = "GIFT", description = "Royal Gold Palace Board + 250K Coins + 400 Gems", tag = "SAVE 40%"),
            PremiumPackage("b_combo_dragon", "Dragon Slayer Ultra Pack", PremiumCategory.SPECIAL_BUNDLES, 599, rewardCoins = 500000, rewardGems = 800, rewardItemName = "Dragon Flame Dice", rewardItemCategory = ShopCategory.DICE_SKINS, icon = "FIRE", description = "Dragon Flame Dice + 500K Coins + 800 Gems", tag = "EXCLUSIVE"),

            PremiumPackage("b_skin_jamdani", "Dhaka Jamdani Board", PremiumCategory.PREMIUM_SKINS, 59, rewardCoins = 10000, rewardItemName = "Dhaka Jamdani Art", rewardItemCategory = ShopCategory.BOARD_THEMES, icon = "HEX", description = "Permanent unlock for Dhaka Jamdani Art Board"),
            PremiumPackage("b_skin_volcanic", "Volcanic Dragon Board", PremiumCategory.PREMIUM_SKINS, 119, rewardCoins = 25000, rewardItemName = "Volcanic Dragon", rewardItemCategory = ShopCategory.BOARD_THEMES, icon = "FIRE", description = "Permanent unlock for Volcanic Dragon Board"),
            PremiumPackage("b_dice_cyber_cyan", "Cyber Cyan Dice Color", PremiumCategory.PREMIUM_SKINS, 49, rewardCoins = 5000, rewardItemName = DiceColorStyle.CYBER_CYAN.id, icon = "DICE", description = "Electric cyan dice body & glowing laser pips", tag = "DICE COLOR"),
            PremiumPackage("b_dice_royal_gold", "Royal 24K Gold Dice", PremiumCategory.PREMIUM_SKINS, 79, rewardCoins = 12000, rewardItemName = DiceColorStyle.ROYAL_GOLD.id, icon = "DICE", description = "Bullion 24K gold dice with sapphire pips", tag = "DICE COLOR"),
            PremiumPackage("b_anim_vortex", "Vortex Twist Roll FX", PremiumCategory.PREMIUM_SKINS, 89, rewardCoins = 10000, rewardItemName = DiceAnimStyle.VORTEX_TWIST.id, icon = "FX", description = "Dual-axis vortex roll animation for your dice", tag = "ANIMATION"),
            PremiumPackage("b_anim_slam", "Thunder Slam Roll FX", PremiumCategory.PREMIUM_SKINS, 119, rewardCoins = 18000, rewardItemName = DiceAnimStyle.PULSE_SLAM.id, icon = "BOLT", description = "Dramatic windup & thunder slam dice animation", tag = "ANIMATION"),
            PremiumPackage("b_vfx_gold", "Golden Coin Shower FX", PremiumCategory.PREMIUM_SKINS, 59, rewardCoins = 15000, rewardItemName = VictoryEffectStyle.GOLD_SHOWER.id, icon = "TROPHY", description = "24K gold coins rain victory celebration", tag = "VICTORY FX"),
            PremiumPackage("b_skin_tokens", "Cosmic Orb Tokens", PremiumCategory.PREMIUM_SKINS, 59, rewardCoins = 15000, rewardItemName = "Cosmic Orb Tokens", rewardItemCategory = ShopCategory.TOKEN_SKINS, icon = "STAR", description = "Permanent unlock for Cosmic Orb Token Skin"),
            PremiumPackage("b_skin_tornado", "Shadow Tornado Tokens", PremiumCategory.PREMIUM_SKINS, 89, rewardCoins = 20000, rewardItemName = "Shadow Tornado Tokens", rewardItemCategory = ShopCategory.TOKEN_SKINS, icon = "TORNADO", description = "Ninja-hat spinning vortex token skin (Blue, Red, Green, Yellow) + 20K Coins", tag = "PREMIUM")
        )

        // Achievements
        _achievements.value = listOf(
            AchievementItem("a1", "First Victory", "Win your first Ludo game", "TROPHY", 1, 1, 1000, 200, true),
            AchievementItem("a2", "Win 5 Games", "Achieve 5 match victories", "FIRE", 5, 5, 2500, 450, true),
            AchievementItem("a3", "Win 10 Games", "Dominate with 10 total victories", "FIRE", 10, 10, 5000, 1000, false),
            AchievementItem("a4", "Centurion Winner", "Win 100 Ludo matches", "CROWN", 64, 100, 25000, 5000, false),
            AchievementItem("a5", "Token Hunter", "Capture 50 opponent tokens", "SWORD", 50, 50, 3000, 600, true),
            AchievementItem("a6", "Master of Sixes", "Roll 100 natural 6s", "DICE", 100, 100, 4000, 800, false),
            AchievementItem("a7", "Ludo Grandmaster", "Reach Player Level 20", "MEDAL", 12, 20, 15000, 3000, false)
        )

        // Daily Rewards Calendar
        _dailyRewards.value = listOf(
            DailyRewardDay(1, 200, 5, false, true, false),
            DailyRewardDay(2, 400, 10, false, true, false),
            DailyRewardDay(3, 750, 15, false, true, false),
            DailyRewardDay(4, 1200, 25, false, false, true), // Today
            DailyRewardDay(5, 2000, 40, false, false, false),
            DailyRewardDay(6, 3500, 60, false, false, false),
            DailyRewardDay(7, 10000, 150, true, false, false) // Mystery Box
        )

        // Tournaments
        _tournaments.value = listOf(
            TournamentItem("t_daily", "Daily Blitz Cup", "Daily Knockout", 500, 4000, 16, 14, 10),
            TournamentItem("t_weekly", "Dhaka Champions Trophy", "Weekly Major", 2500, 20000, 32, 28, 45),
            TournamentItem("t_grand", "FSL World Championship", "Grand Master", 10000, 100000, 64, 52, 120)
        )

        // Notifications
        _notifications.value = listOf(
            NotificationItem("n1", "Game Invitation", "Tanvir_King invited you to a 4-Player match in Room FSL772!", "5m ago", "INVITE"),
            NotificationItem("n2", "bKash Payment Gateway", "Premium Store is now LIVE with instant bKash payment verification!", "30m ago", "SYSTEM"),
            NotificationItem("n3", "Daily Reward Ready", "Day 4 rewards are waiting for you! Claim +1,200 Coins & 25 Gems.", "1h ago", "REWARD"),
            NotificationItem("n4", "Tournament Alert", "Daily Blitz Cup starts in 10 minutes. Check your bracket!", "2h ago", "TOURNAMENT")
        )

        // Leaderboard
        _leaderboard.value = listOf(
            LeaderboardEntry(1, "u1", "Faisal_LudoKing", 1, 35, 420, 12500, "BD"),
            LeaderboardEntry(2, "u2", "Zubair_Master", 5, 31, 380, 11200, "BD"),
            LeaderboardEntry(3, "u3", "QueenOfDice", 3, 28, 340, 9800, "US"),
            LeaderboardEntry(4, "u4", "Alex_ProGamer", 4, 25, 310, 8900, "GB"),
            LeaderboardEntry(5, "u5", "Tanvir_King", 2, 22, 275, 7600, "BD"),
            LeaderboardEntry(6, "u6", "LudoPro_77 (You)", 1, 12, 180, 5200, "BD"),
            LeaderboardEntry(7, "u7", "Sultana_Dice", 2, 11, 160, 4800, "BD"),
            LeaderboardEntry(8, "u8", "CyberKnight", 3, 10, 145, 4100, "JP")
        )
    }

    private fun mapEntityToProfile(e: UserProfileEntity): UserProfile {
        val diceColor = prefs.getString("eq_dice_color", DiceColorStyle.CLASSIC_IVORY.title) ?: DiceColorStyle.CLASSIC_IVORY.title
        val diceAnim = prefs.getString("eq_dice_anim", DiceAnimStyle.SPIN_3D.title) ?: DiceAnimStyle.SPIN_3D.title
        val victoryFx = prefs.getString("eq_victory_fx", VictoryEffectStyle.CLASSIC_CONFETTI.title) ?: VictoryEffectStyle.CLASSIC_CONFETTI.title
        return UserProfile(
            id = e.id,
            username = e.username,
            email = e.email,
            avatarId = e.avatarId,
            level = e.level,
            xp = e.xp,
            coins = e.coins,
            gems = e.gems,
            totalMatches = e.totalMatches,
            wins = e.wins,
            losses = e.losses,
            winRate = e.winRate,
            longestStreak = e.longestStreak,
            currentStreak = e.currentStreak,
            tokensCaptured = e.tokensCaptured,
            sixesRolled = e.sixesRolled,
            equippedBoardTheme = e.equippedBoardTheme,
            equippedDiceSkin = e.equippedDiceSkin,
            equippedDiceColor = diceColor,
            equippedDiceAnim = diceAnim,
            equippedVictoryEffect = victoryFx,
            equippedTokenSkin = e.equippedTokenSkin,
            equippedFrame = e.equippedFrame,
            country = e.country,
            isGuest = e.isGuest,
            isVip = e.isVip,
            vipDaysRemaining = e.vipDaysRemaining
        )
    }

    private fun mapEntityToOrder(e: PaymentOrderEntity): PaymentOrder {
        val statusEnum = when (e.status.uppercase()) {
            "APPROVED" -> PaymentOrderStatus.APPROVED
            "REJECTED" -> PaymentOrderStatus.REJECTED
            else -> PaymentOrderStatus.PENDING
        }
        return PaymentOrder(
            id = e.id,
            userId = e.userId,
            username = e.username,
            packageId = e.packageId,
            packageName = e.packageName,
            packageType = e.packageType,
            amountBdt = e.amountBdt,
            rewardCoins = e.rewardCoins,
            rewardGems = e.rewardGems,
            rewardItemId = e.rewardItemId,
            senderBkashNumber = e.senderBkashNumber,
            transactionId = e.transactionId,
            timestamp = e.timestamp,
            status = statusEnum,
            rejectionReason = e.rejectionReason,
            adminNote = e.adminNote
        )
    }

    fun updateProfile(updater: (UserProfile) -> UserProfile) {
        val current = _userProfile.value
        val updated = updater(current)
        _userProfile.value = updated
        scope.launch {
            db.userDao().saveUserProfile(
                UserProfileEntity(
                    id = updated.id,
                    username = updated.username,
                    email = updated.email,
                    avatarId = updated.avatarId,
                    level = updated.level,
                    xp = updated.xp,
                    coins = updated.coins,
                    gems = updated.gems,
                    totalMatches = updated.totalMatches,
                    wins = updated.wins,
                    losses = updated.losses,
                    winRate = updated.winRate,
                    longestStreak = updated.longestStreak,
                    currentStreak = updated.currentStreak,
                    tokensCaptured = updated.tokensCaptured,
                    sixesRolled = updated.sixesRolled,
                    equippedBoardTheme = updated.equippedBoardTheme,
                    equippedDiceSkin = updated.equippedDiceSkin,
                    equippedTokenSkin = updated.equippedTokenSkin,
                    equippedFrame = updated.equippedFrame,
                    country = updated.country,
                    isGuest = updated.isGuest,
                    isVip = updated.isVip,
                    vipDaysRemaining = updated.vipDaysRemaining
                )
            )
        }
        scheduleProfileCloudMirror(updated)
    }

    private fun scheduleProfileCloudMirror(profile: UserProfile) {
        val uid = boundUid ?: return
        val repo = firestoreRepo ?: return
        if (uid.isBlank()) return
        profileMirrorJob?.cancel()
        profileMirrorJob = scope.launch {
            kotlinx.coroutines.delay(500L)
            repo.syncUserProfileToCloud(
                profile = profile,
                language = prefs.getString("app_language", "ENGLISH") ?: "ENGLISH",
                soundEnabled = prefs.getBoolean("sound_enabled", true),
                vibrationEnabled = prefs.getBoolean("vibration_enabled", true)
            )
        }
    }

    fun bindAuthenticatedSession(user: FirebaseUser) {
        val uid = user.uid
        if (uid.isBlank()) return
        if (boundUid == uid && cloudSessionJobs.isNotEmpty()) return

        clearCloudSession()
        boundUid = uid
        val repo = firestoreRepo ?: return

        cloudSessionJobs += scope.launch {
            val onboardResult = repo.ensureUserOnboarded(user, _userProfile.value)
            onboardResult.onSuccess { profile ->
                _cloudUserProfile.value = profile
                applyCloudProfileLocally(profile)
                val isStaff = user.isEmailVerified && (
                    user.email.equals(INITIAL_SUPER_ADMIN_EMAIL, ignoreCase = true) ||
                        profile.roleEnum().isStaff()
                    )
                if (isStaff) {
                    startStaffListenersIfNeeded(uid)
                }
            }.onFailure { err ->
                _cloudSyncError.value = err.localizedMessage ?: "Cloud onboarding error"
            }
        }

        cloudSessionJobs += scope.launch {
            repo.observeCurrentUser(uid).collect { profile ->
                if (profile != null) {
                    _cloudUserProfile.value = profile
                    applyCloudProfileLocally(profile)
                    val isStaff = user.isEmailVerified && (
                        user.email.equals(INITIAL_SUPER_ADMIN_EMAIL, ignoreCase = true) ||
                            profile.roleEnum().isStaff()
                        )
                    if (isStaff) {
                        startStaffListenersIfNeeded(uid)
                    }
                    recomputeAnalytics()
                }
            }
        }

        cloudSessionJobs += scope.launch {
            repo.observeMyAdminRecord(uid).collect { record ->
                _myAdminRoleRecord.value = record
                if (record != null && user.isEmailVerified && record.roleEnum().isStaff()) {
                    startStaffListenersIfNeeded(uid)
                }
            }
        }

        cloudSessionJobs += scope.launch {
            repo.observeAppSettings().collect { settings ->
                _appSettings.value = settings
                _adminConfig.value = _adminConfig.value.copy(
                    bkashNumber = settings.bkashNumber,
                    nagadNumber = settings.nagadNumber,
                    rocketNumber = settings.rocketNumber,
                    paidPlansEnabled = settings.paidPlansEnabled,
                    manualPaymentBdtEnabled = settings.manualPaymentBdtEnabled,
                    noticeMessage = settings.activeAnnouncement.ifBlank { _adminConfig.value.noticeMessage }
                )
                if (settings.activeAnnouncement.isNotBlank()) {
                    val alreadyListed = _notifications.value.any { it.message == settings.activeAnnouncement }
                    if (!alreadyListed) {
                        _notifications.value = listOf(
                            NotificationItem(
                                id = "cloud_announce_${settings.activeAnnouncement.hashCode()}",
                                title = "System Announcement",
                                message = settings.activeAnnouncement,
                                timeAgo = "Live",
                                type = "SYSTEM"
                            )
                        ) + _notifications.value
                    }
                }
            }
        }

        cloudSessionJobs += scope.launch {
            repo.observeMySupportTickets(uid).collect { tickets ->
                _myTicketsCloud.value = tickets
            }
        }

        cloudSessionJobs += scope.launch {
            repo.observeMyAiUsage(uid).collect { usage ->
                _myAiUsageCloud.value = usage
            }
        }
    }

    private fun startStaffListenersIfNeeded(uid: String) {
        if (staffListenersStartedForUid == uid) return
        val repo = firestoreRepo ?: return
        staffListenersStartedForUid = uid
        if (!_appSettings.value.requireAdminMfa) {
            val currentAuth = runCatching {
                if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) Firebase.auth.currentUser else null
            }.getOrNull()
            val email = _cloudUserProfile.value?.email ?: currentAuth?.email.orEmpty()
            val role = effectiveUserRole(currentAuth)
            if (role.isStaff() && adminAuthService.getActiveSessionTokenOrNull() == null) {
                adminAuthService.issueSessionForVerifiedRbacStaff(email, role.name)
            }
        }
        staffListenerJobs.forEach { it.cancel() }
        staffListenerJobs.clear()

        staffListenerJobs += scope.launch {
            repo.observeAllUsers().collect { users ->
                _allUsersCloud.value = users
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAdmins().collect { admins ->
                _allAdminRoles.value = admins
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAllRooms().collect { rooms ->
                _allRoomsCloud.value = rooms
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAllMatches().collect { matches ->
                _allMatchesCloud.value = matches
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAllTickets().collect { tickets ->
                _allTicketsCloud.value = tickets
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAllReports().collect { reports ->
                _allReportsCloud.value = reports
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAllAiUsage().collect { usage ->
                _allAiUsageCloud.value = usage
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAdminActivityLogs().collect { logs ->
                _cloudAuditLogs.value = logs
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeLoginActivities().collect { logins ->
                _loginActivitiesCloud.value = logins
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeAllPaymentOrders().collect { orders ->
                _cloudPaymentOrders.value = orders
                recomputeAnalytics()
            }
        }
        staffListenerJobs += scope.launch {
            repo.observeSuspiciousEvents().collect { susp ->
                _allSuspiciousCloud.value = susp
                val hydrated = susp.map { c ->
                    SuspiciousActivityEvent(
                        eventId = c.eventId.ifBlank { c.docId },
                        roomId = c.roomId,
                        matchSessionId = c.matchSessionId,
                        playerId = c.playerId,
                        playerName = c.playerName,
                        eventType = AntiCheatEventType.fromString(c.eventType),
                        severityWeight = c.severityWeight,
                        details = c.details,
                        reviewStatus = SuspiciousReviewStatus.fromString(c.reviewStatus),
                        reviewedBy = c.reviewedByUid,
                        reviewNote = c.reviewNote,
                        timestampMs = c.timestampMs
                    )
                }
                antiCheatEngine.hydrateEvents(hydrated)
            }
        }
    }

    private fun recomputeAnalytics() {
        val effectiveOrders = if (_cloudPaymentOrders.value.isNotEmpty()) _cloudPaymentOrders.value else _paymentOrders.value
        val effectiveAi = if (_allAiUsageCloud.value.isNotEmpty()) _allAiUsageCloud.value else _myAiUsageCloud.value
        _realAnalyticsSummary.value = AnalyticsCalculator.computeSummary(
            users = _allUsersCloud.value,
            rooms = _allRoomsCloud.value,
            matches = _allMatchesCloud.value,
            orders = effectiveOrders,
            aiUsage = effectiveAi,
            tickets = _allTicketsCloud.value,
            reports = _allReportsCloud.value,
            loginActivities = _loginActivitiesCloud.value
        )
    }

    private fun applyCloudProfileLocally(cloud: UserCloudProfile) {
        val current = _userProfile.value
        _userProfile.value = current.copy(
            username = cloud.displayName.ifBlank { current.username },
            email = cloud.email.ifBlank { current.email },
            isGuest = false
        )
    }

    fun clearCloudSession() {
        boundUid = null
        staffListenersStartedForUid = null
        profileMirrorJob?.cancel()
        cloudSessionJobs.forEach { it.cancel() }
        cloudSessionJobs.clear()
        staffListenerJobs.forEach { it.cancel() }
        staffListenerJobs.clear()
        _cloudUserProfile.value = null
        _myAdminRoleRecord.value = null
        _allUsersCloud.value = emptyList()
        _allAdminRoles.value = emptyList()
        _allRoomsCloud.value = emptyList()
        _allMatchesCloud.value = emptyList()
        _allTicketsCloud.value = emptyList()
        _myTicketsCloud.value = emptyList()
        _allReportsCloud.value = emptyList()
        _allAiUsageCloud.value = emptyList()
        _myAiUsageCloud.value = emptyList()
        _cloudAuditLogs.value = emptyList()
        _loginActivitiesCloud.value = emptyList()
        _cloudPaymentOrders.value = emptyList()
        _allSuspiciousCloud.value = emptyList()
        _realAnalyticsSummary.value = RealAnalyticsSummary()
        _cloudSyncError.value = null
    }

    fun clearCloudError() {
        _cloudSyncError.value = null
    }

    fun effectiveUserRole(authUser: FirebaseUser? = null): UserRole {
        val current = authUser ?: runCatching {
            if (FirebaseApp.getApps(context.applicationContext).isNotEmpty()) Firebase.auth.currentUser else null
        }.getOrNull()
        val emailVerifiedSuper = current != null &&
            current.isEmailVerified &&
            current.email.equals(INITIAL_SUPER_ADMIN_EMAIL, ignoreCase = true)
        if (emailVerifiedSuper) return UserRole.SUPER_ADMIN

        val adminRecordRole = _myAdminRoleRecord.value?.roleEnum()
        if (adminRecordRole != null && adminRecordRole.isStaff() && current?.isEmailVerified == true) {
            return adminRecordRole
        }

        val cloudRole = _cloudUserProfile.value?.roleEnum()
        if (cloudRole != null && cloudRole.isStaff() && current?.isEmailVerified == true) {
            return cloudRole
        }
        return UserRole.USER
    }

    fun isStaffUser(authUser: FirebaseUser? = null): Boolean = effectiveUserRole(authUser).isStaff()

    fun isSuperAdminUser(authUser: FirebaseUser? = null): Boolean =
        effectiveUserRole(authUser) == UserRole.SUPER_ADMIN

    // ================= bKash Payment Order Operations =================

    fun createPackageForShopItem(item: ShopItem): PremiumPackage {
        val coinPackCoins = when (item.id) {
            "c1" -> 10000
            "c2" -> 50000
            "c3" -> 150000
            else -> 0
        }
        val bdtPrice = if (item.priceBdt > 0) item.priceBdt else maxOf(29, item.priceGems.coerceAtLeast(30))
        return PremiumPackage(
            id = "direct_${item.id}",
            title = item.name,
            category = PremiumCategory.PREMIUM_SKINS,
            priceBdt = bdtPrice,
            rewardCoins = coinPackCoins,
            rewardGems = 0,
            rewardItemName = if (item.category != ShopCategory.COIN_PACKS) item.name else null,
            rewardItemCategory = item.category,
            icon = item.previewIcon,
            description = item.description,
            tag = "BDT DIRECT"
        )
    }

    fun submitBkashPaymentOrder(
        pkg: PremiumPackage,
        senderNumber: String,
        trxId: String
    ): PaymentOrder = submitManualBdtPaymentOrder(pkg, ManualPaymentMethod.BKASH, senderNumber, trxId)

    fun submitManualBdtPaymentOrder(
        pkg: PremiumPackage,
        paymentMethod: ManualPaymentMethod,
        senderNumber: String,
        trxId: String
    ): PaymentOrder {
        val currentUser = _userProfile.value
        val orderId = "FSL-" + (1000..9999).random() + "-" + (10..99).random()
        val autoApprove = _adminConfig.value.isAutoApprove
        val formattedSender = "${paymentMethod.title} • ${senderNumber.trim()}"

        val newOrder = PaymentOrder(
            id = orderId,
            userId = currentUser.id,
            username = currentUser.username,
            packageId = pkg.id,
            packageName = pkg.title,
            packageType = pkg.category.name,
            amountBdt = pkg.priceBdt,
            rewardCoins = pkg.rewardCoins,
            rewardGems = pkg.rewardGems,
            rewardItemId = pkg.rewardItemName,
            senderBkashNumber = formattedSender,
            transactionId = trxId.uppercase().trim(),
            timestamp = System.currentTimeMillis(),
            status = if (autoApprove) PaymentOrderStatus.APPROVED else PaymentOrderStatus.PENDING
        )

        scope.launch {
            db.paymentOrderDao().insertOrder(
                PaymentOrderEntity(
                    id = newOrder.id,
                    userId = newOrder.userId,
                    username = newOrder.username,
                    packageId = newOrder.packageId,
                    packageName = newOrder.packageName,
                    packageType = newOrder.packageType,
                    amountBdt = newOrder.amountBdt,
                    rewardCoins = newOrder.rewardCoins,
                    rewardGems = newOrder.rewardGems,
                    rewardItemId = newOrder.rewardItemId,
                    senderBkashNumber = newOrder.senderBkashNumber,
                    transactionId = newOrder.transactionId,
                    timestamp = newOrder.timestamp,
                    status = newOrder.status.name,
                    rejectionReason = null,
                    adminNote = if (autoApprove) "Auto-approved (${paymentMethod.title})" else null
                )
            )

            if (autoApprove) {
                applyOrderRewards(newOrder)
            }
            firestoreRepo?.syncPaymentOrderCreate(newOrder)
        }

        val notification = NotificationItem(
            id = UUID.randomUUID().toString(),
            title = "${paymentMethod.title} Order Submitted: ${pkg.title}",
            message = "Order #${newOrder.id} with TrxID: $trxId submitted for ৳${pkg.priceBdt}. Verification usually takes 2-5 mins.",
            timeAgo = "Just now",
            type = "PAYMENT"
        )
        _notifications.value = listOf(notification) + _notifications.value

        return newOrder
    }

    fun approvePaymentOrder(
        orderId: String,
        adminNote: String? = null,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "APPROVE_PAYMENT_ORDER", orderId)
        if (gate !is AdminActionResult.Success) return gate

        val order = _paymentOrders.value.find { it.id == orderId }
            ?: return AdminActionResult.Rejected("Order not found.")
        val updatedOrder = order.copy(
            status = PaymentOrderStatus.APPROVED,
            adminNote = adminNote ?: "Approved by Admin"
        )

        scope.launch {
            db.paymentOrderDao().updateOrder(
                PaymentOrderEntity(
                    id = updatedOrder.id,
                    userId = updatedOrder.userId,
                    username = updatedOrder.username,
                    packageId = updatedOrder.packageId,
                    packageName = updatedOrder.packageName,
                    packageType = updatedOrder.packageType,
                    amountBdt = updatedOrder.amountBdt,
                    rewardCoins = updatedOrder.rewardCoins,
                    rewardGems = updatedOrder.rewardGems,
                    rewardItemId = updatedOrder.rewardItemId,
                    senderBkashNumber = updatedOrder.senderBkashNumber,
                    transactionId = updatedOrder.transactionId,
                    timestamp = updatedOrder.timestamp,
                    status = "APPROVED",
                    rejectionReason = null,
                    adminNote = updatedOrder.adminNote
                )
            )

            applyOrderRewards(updatedOrder)
            firestoreRepo?.syncPaymentOrderStatus(orderId, PaymentOrderStatus.APPROVED, updatedOrder.adminNote, null)
            firestoreRepo?.logAdminActivity("APPROVE_PAYMENT_ORDER", orderId, "Approved ৳${order.amountBdt} (${order.packageName})")
        }
        adminAuthService.logAuthorizedAction("APPROVE_PAYMENT_ORDER", orderId, "Approved ৳${order.amountBdt} (${order.packageName})")
        return AdminActionResult.Success(Unit)
    }

    fun rejectPaymentOrder(
        orderId: String,
        reason: String,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "REJECT_PAYMENT_ORDER", orderId)
        if (gate !is AdminActionResult.Success) return gate

        val order = _paymentOrders.value.find { it.id == orderId }
            ?: return AdminActionResult.Rejected("Order not found.")
        val updatedOrder = order.copy(
            status = PaymentOrderStatus.REJECTED,
            rejectionReason = reason
        )

        scope.launch {
            db.paymentOrderDao().updateOrder(
                PaymentOrderEntity(
                    id = updatedOrder.id,
                    userId = updatedOrder.userId,
                    username = updatedOrder.username,
                    packageId = updatedOrder.packageId,
                    packageName = updatedOrder.packageName,
                    packageType = updatedOrder.packageType,
                    amountBdt = updatedOrder.amountBdt,
                    rewardCoins = updatedOrder.rewardCoins,
                    rewardGems = updatedOrder.rewardGems,
                    rewardItemId = updatedOrder.rewardItemId,
                    senderBkashNumber = updatedOrder.senderBkashNumber,
                    transactionId = updatedOrder.transactionId,
                    timestamp = updatedOrder.timestamp,
                    status = "REJECTED",
                    rejectionReason = reason,
                    adminNote = "Rejected by Admin"
                )
            )
            firestoreRepo?.syncPaymentOrderStatus(orderId, PaymentOrderStatus.REJECTED, "Rejected by Admin", reason)
            firestoreRepo?.logAdminActivity("REJECT_PAYMENT_ORDER", orderId, "Rejected: $reason")
        }

        val notification = NotificationItem(
            id = UUID.randomUUID().toString(),
            title = "Payment Rejected: ${order.packageName}",
            message = "Order #${order.id} was rejected. Reason: $reason. Please verify your TrxID & bKash number.",
            timeAgo = "Just now",
            type = "PAYMENT"
        )
        _notifications.value = listOf(notification) + _notifications.value
        adminAuthService.logAuthorizedAction("REJECT_PAYMENT_ORDER", orderId, "Rejected: $reason")
        return AdminActionResult.Success(Unit)
    }

    fun deletePaymentOrder(
        orderId: String,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "DELETE_PAYMENT_ORDER", orderId)
        if (gate !is AdminActionResult.Success) return gate

        scope.launch {
            db.paymentOrderDao().deleteOrder(orderId)
        }
        adminAuthService.logAuthorizedAction("DELETE_PAYMENT_ORDER", orderId, "Removed order record")
        return AdminActionResult.Success(Unit)
    }

    private fun applyOrderRewards(order: PaymentOrder) {
        val cfg = _adminConfig.value
        val matchedPkg = _premiumPackages.value.find { it.id == order.packageId }
        val bonusCoins = (order.rewardCoins * cfg.coinBonusMultiplier).toInt()
        val bonusGems = (order.rewardGems * cfg.gemBonusMultiplier).toInt()

        updateProfile { p ->
            val newCoins = p.coins + bonusCoins
            val newGems = p.gems + bonusGems
            var isVip = p.isVip
            var vipDays = p.vipDaysRemaining

            val isVipOrder = (matchedPkg?.isVipPass == true) ||
                order.packageType == PremiumCategory.VIP_PASSES.name ||
                order.packageType == PremiumCategory.PAID_PLANS.name ||
                order.packageName.contains("VIP", ignoreCase = true) ||
                order.packageName.contains("Plan", ignoreCase = true)

            if (isVipOrder) {
                isVip = true
                val planDays = matchedPkg?.vipDays ?: when {
                    order.packageName.contains("365") || order.packageName.contains("Lifetime", true) -> 365
                    order.packageName.contains("90") -> 90
                    order.packageName.contains("7") -> 7
                    else -> 30
                }
                vipDays = maxOf(vipDays, planDays)
            }

            p.copy(
                coins = newCoins,
                gems = newGems,
                isVip = isVip,
                vipDaysRemaining = vipDays
            )
        }

        // Credit Power-Ups if included in the plan/pack
        val powerUpCount = matchedPkg?.rewardPowerUpsCount ?: 0
        if (powerUpCount > 0) {
            addPowerUp(PowerUpType.REROLL, powerUpCount)
            addPowerUp(PowerUpType.SHIELD, powerUpCount)
            addPowerUp(PowerUpType.DOUBLE_STEP, powerUpCount)
        }

        // Unlock ALL items if Lifetime All-Access plan
        if (matchedPkg?.unlockAllItems == true || order.rewardItemId == "ALL_ACCESS") {
            grantAllShopItemsInternal()
        } else if (!order.rewardItemId.isNullOrBlank()) {
            val targetName = order.rewardItemId
            val diceColor = DiceColorStyle.entries.firstOrNull {
                it.id.equals(targetName, true) || it.title.equals(targetName, true)
            }
            val diceAnim = DiceAnimStyle.entries.firstOrNull {
                it.id.equals(targetName, true) || it.title.equals(targetName, true)
            }
            val victoryFx = VictoryEffectStyle.entries.firstOrNull {
                it.id.equals(targetName, true) || it.title.equals(targetName, true)
            }
            if (diceColor != null) {
                markDiceFxUnlocked(diceColor.id)
                equipDiceColor(diceColor)
            } else if (diceAnim != null) {
                markDiceFxUnlocked(diceAnim.id)
                equipDiceAnim(diceAnim)
            } else if (victoryFx != null) {
                markDiceFxUnlocked(victoryFx.id)
                equipVictoryEffect(victoryFx)
            } else {
                markShopItemUnlocked(targetName)
                markBoardUnlocked(targetName)
                val list = _shopItems.value.map { item ->
                    if (item.name.equals(targetName, ignoreCase = true)) {
                        item.copy(isUnlocked = true)
                    } else item
                }
                _shopItems.value = list
                val boughtShopItem = list.find { it.name.equals(targetName, ignoreCase = true) }
                if (boughtShopItem != null) {
                    equipShopItem(boughtShopItem)
                }
            }
        }

        val notification = NotificationItem(
            id = UUID.randomUUID().toString(),
            title = "Order Approved: ${order.packageName}",
            message = "Your manual BDT payment (৳${order.amountBdt}) is verified! Rewards (+$bonusCoins Coins, +$bonusGems Gems) credited.",
            timeAgo = "Just now",
            type = "PAYMENT"
        )
        _notifications.value = listOf(notification) + _notifications.value
    }

    // ================= Admin Auth & Control Actions =================

    fun claimInitialAdminPasscode(newPasscode: String): AdminActionResult<String> {
        return adminAuthService.claimInitialPasscode(newPasscode) { hash, salt ->
            _adminConfig.value = _adminConfig.value.copy(isAdminPasscodeConfigured = true)
            scope.launch {
                val existing = db.adminSettingsDao().getSettingsOnce() ?: AdminSettingsEntity()
                db.adminSettingsDao().saveSettings(
                    existing.copy(
                        adminPin = "",
                        adminPasscodeHash = hash,
                        adminPasscodeSalt = salt
                    )
                )
            }
        }
    }

    fun authenticateAdmin(passcode: String): AdminActionResult<String> {
        return adminAuthService.authenticate(passcode)
    }

    fun rotateAdminPasscode(
        currentPasscode: String,
        newPasscode: String,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<String> {
        return adminAuthService.rotatePasscode(
            sessionToken = sessionToken,
            currentPasscode = currentPasscode,
            newPasscode = newPasscode
        ) { hash, salt ->
            scope.launch {
                val existing = db.adminSettingsDao().getSettingsOnce() ?: AdminSettingsEntity()
                db.adminSettingsDao().saveSettings(
                    existing.copy(
                        adminPin = "",
                        adminPasscodeHash = hash,
                        adminPasscodeSalt = salt
                    )
                )
            }
        }
    }

    fun updateAdminConfig(
        config: AdminConfig,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "UPDATE_GATEWAY_CONFIG", null)
        if (gate !is AdminActionResult.Success) return gate

        _adminConfig.value = config.copy(isAdminPasscodeConfigured = adminAuthService.isConfigured())
        prefs.edit()
            .putBoolean("admin_paid_plans_enabled", config.paidPlansEnabled)
            .putBoolean("admin_manual_bdt_enabled", config.manualPaymentBdtEnabled)
            .putString("admin_nagad_number", config.nagadNumber)
            .putString("admin_rocket_number", config.rocketNumber)
            .apply()
        scope.launch {
            val existing = db.adminSettingsDao().getSettingsOnce() ?: AdminSettingsEntity()
            db.adminSettingsDao().saveSettings(
                existing.copy(
                    bkashNumber = config.bkashNumber,
                    bkashAccountType = config.bkashAccountType,
                    isAutoApprove = config.isAutoApprove,
                    noticeMessage = config.noticeMessage,
                    coinBonusMultiplier = config.coinBonusMultiplier,
                    gemBonusMultiplier = config.gemBonusMultiplier,
                    adminPin = ""
                )
            )
        }
        adminAuthService.logAuthorizedAction("UPDATE_GATEWAY_CONFIG", null, "Updated BDT gateway configuration")
        return AdminActionResult.Success(Unit)
    }

    fun adminAddCoins(
        amount: Int,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_ADJUST_COINS", null)
        if (gate !is AdminActionResult.Success) return gate
        updateProfile { p ->
            p.copy(coins = maxOf(0, p.coins + amount))
        }
        adminAuthService.logAuthorizedAction("ADMIN_ADJUST_COINS", null, "Adjusted coins by $amount")
        return AdminActionResult.Success(Unit)
    }

    fun adminAddGems(
        amount: Int,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_ADJUST_GEMS", null)
        if (gate !is AdminActionResult.Success) return gate
        updateProfile { p ->
            p.copy(gems = maxOf(0, p.gems + amount))
        }
        adminAuthService.logAuthorizedAction("ADMIN_ADJUST_GEMS", null, "Adjusted gems by $amount")
        return AdminActionResult.Success(Unit)
    }

    fun adminSetLevel(
        level: Int,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_SET_LEVEL", null)
        if (gate !is AdminActionResult.Success) return gate
        updateProfile { p ->
            p.copy(level = level, xp = (level - 1) * 500)
        }
        adminAuthService.logAuthorizedAction("ADMIN_SET_LEVEL", null, "Set player level to $level")
        return AdminActionResult.Success(Unit)
    }

    fun adminSetVip(
        isVip: Boolean,
        days: Int = 30,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_SET_VIP", null)
        if (gate !is AdminActionResult.Success) return gate
        updateProfile { p ->
            p.copy(isVip = isVip, vipDaysRemaining = if (isVip) days else 0)
        }
        adminAuthService.logAuthorizedAction("ADMIN_SET_VIP", null, "VIP=$isVip (${days}d)")
        return AdminActionResult.Success(Unit)
    }

    fun adminUnlockAllShopItems(
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_UNLOCK_ALL_SHOP", null)
        if (gate !is AdminActionResult.Success) return gate
        grantAllShopItemsInternal()
        adminAuthService.logAuthorizedAction("ADMIN_UNLOCK_ALL_SHOP", null, "Unlocked all shop themes, dice & skins")
        return AdminActionResult.Success(Unit)
    }

    private fun grantAllShopItemsInternal() {
        val list = _shopItems.value.map { it.copy(isUnlocked = true) }
        _shopItems.value = list
        list.forEach {
            markShopItemUnlocked(it.name)
            if (it.category == ShopCategory.BOARD_THEMES) {
                markBoardUnlocked(it.name)
            }
        }
        val allDiceIds = DiceColorStyle.entries.map { it.id } +
            DiceAnimStyle.entries.map { it.id } +
            VictoryEffectStyle.entries.map { it.id }
        val updatedFx = _unlockedDiceFx.value + allDiceIds
        _unlockedDiceFx.value = updatedFx
        prefs.edit().putStringSet("unlocked_dice_fx", updatedFx).apply()
    }

    fun adminResetProfile(
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_RESET_PROFILE", null)
        if (gate !is AdminActionResult.Success) return gate
        updateProfile {
            UserProfile(
                id = "user_master",
                username = "LudoPro_77",
                coins = 10000,
                gems = 100,
                level = 1,
                xp = 0,
                totalMatches = 0,
                wins = 0,
                losses = 0,
                winRate = 0,
                longestStreak = 0,
                currentStreak = 0,
                tokensCaptured = 0,
                sixesRolled = 0
            )
        }
        adminAuthService.logAuthorizedAction("ADMIN_RESET_PROFILE", null, "Reset user profile to factory defaults")
        return AdminActionResult.Success(Unit)
    }

    fun adminBroadcastNotification(
        title: String,
        message: String,
        type: String = "SYSTEM",
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_BROADCAST", null)
        if (gate !is AdminActionResult.Success) return gate
        val notification = NotificationItem(
            id = UUID.randomUUID().toString(),
            title = title,
            message = message,
            timeAgo = "Just now",
            type = type
        )
        _notifications.value = listOf(notification) + _notifications.value
        adminAuthService.logAuthorizedAction("ADMIN_BROADCAST", null, "Broadcasted [$type]: $title")
        scope.launch {
            firestoreRepo?.logAdminActivity("ADMIN_BROADCAST", "global", "Broadcasted [$type]: $title")
            if (type == "SYSTEM") {
                val updated = _appSettings.value.copy(activeAnnouncement = "$title — $message".take(500))
                firestoreRepo?.saveAppSettings(updated)
            }
        }
        return AdminActionResult.Success(Unit)
    }

    fun adminSimulateDemoOrder(
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<Unit> {
        val gate = adminAuthService.authorizeAction(sessionToken, "ADMIN_SIMULATE_ORDER", null)
        if (gate !is AdminActionResult.Success) return gate
        val samplePackages = _premiumPackages.value
        if (samplePackages.isEmpty()) return AdminActionResult.Rejected("No packages available")
        val pkg = samplePackages.random()
        val randomPhone = "017" + (10000000..99999999).random()
        val randomTrx = "9K" + (10000000..99999999).random().toString(36).uppercase()

        submitBkashPaymentOrder(pkg, randomPhone, randomTrx)
        adminAuthService.logAuthorizedAction("ADMIN_SIMULATE_ORDER", null, "Simulated test order for ${pkg.title}")
        return AdminActionResult.Success(Unit)
    }

    // ================= Standard Gameplay & Rewards =================

    fun reviewSuspiciousActivity(
        eventId: String,
        decision: SuspiciousReviewStatus,
        note: String,
        sessionToken: String? = adminAuthService.getActiveSessionTokenOrNull()
    ): AdminActionResult<SuspiciousActivityEvent> {
        val reviewer = _cloudUserProfile.value?.email?.ifBlank { _userProfile.value.username } ?: _userProfile.value.username
        val res = matchAuthorityService.reviewSuspiciousActivity(
            sessionToken = sessionToken,
            eventId = eventId,
            decision = decision,
            note = note,
            reviewerIdentity = reviewer
        )
        if (res is AdminActionResult.Success) {
            scope.launch {
                firestoreRepo?.updateSuspiciousReview(eventId, decision, note)
            }
        }
        return res
    }

    fun recordMatchResult(
        won: Boolean,
        coinsEarned: Int,
        xpEarned: Int,
        capturesCount: Int,
        mode: String,
        roomId: String = "local_${System.currentTimeMillis()}",
        matchSessionId: String = roomId,
        roomType: RoomType = RoomType.CUSTOM,
        totalRolls: Int = 0,
        durationMs: Long = 0L,
        verificationStatus: MatchVerificationStatus = MatchVerificationStatus.VERIFIED,
        stateHash: String = "",
        winnerSummary: String = ""
    ) {
        updateProfile { p ->
            val newWins = if (won) p.wins + 1 else p.wins
            val newLosses = if (!won) p.losses + 1 else p.losses
            val newTotal = p.totalMatches + 1
            val newWinRate = if (newTotal > 0) (newWins * 100) / newTotal else 0
            val newStreak = if (won) p.currentStreak + 1 else 0
            val newLongest = maxOf(p.longestStreak, newStreak)
            val newCoins = p.coins + coinsEarned
            val newXp = p.xp + xpEarned
            val newLevel = 1 + (newXp / 500)
            val newCaptures = p.tokensCaptured + capturesCount

            p.copy(
                wins = newWins,
                losses = newLosses,
                totalMatches = newTotal,
                winRate = newWinRate,
                currentStreak = newStreak,
                longestStreak = newLongest,
                coins = newCoins,
                xp = newXp,
                level = newLevel,
                tokensCaptured = newCaptures
            )
        }

        scope.launch {
            db.matchDao().insertMatch(
                MatchRecordEntity(
                    mode = mode,
                    rank = if (won) 1 else 2,
                    coinsEarned = coinsEarned,
                    xpEarned = xpEarned,
                    tokensCaptured = capturesCount
                )
            )
            firestoreRepo?.syncMatchResult(
                roomId = roomId,
                mode = mode,
                won = won,
                coinsEarned = coinsEarned,
                xpEarned = xpEarned,
                capturesCount = capturesCount,
                matchSessionId = matchSessionId,
                roomType = roomType,
                totalRolls = totalRolls,
                durationMs = durationMs,
                verificationStatus = verificationStatus,
                stateHash = stateHash,
                winnerSummary = winnerSummary
            )
        }
    }

    fun claimDailyReward(dayNumber: Int) {
        val list = _dailyRewards.value.map { day ->
            if (day.dayNumber == dayNumber) {
                updateProfile { p ->
                    p.copy(
                        coins = p.coins + day.coins,
                        gems = p.gems + day.gems
                    )
                }
                day.copy(isClaimed = true, isToday = false)
            } else day
        }
        _dailyRewards.value = list
    }

    fun claimAchievement(achievementId: String) {
        val list = _achievements.value.map { a ->
            if (a.id == achievementId && !a.isClaimed && a.isCompleted) {
                updateProfile { p ->
                    p.copy(
                        coins = p.coins + a.coinReward,
                        xp = p.xp + a.xpReward
                    )
                }
                a.copy(isClaimed = true)
            } else a
        }
        _achievements.value = list
    }

    fun buyShopItem(item: ShopItem): Boolean {
        val profile = _userProfile.value
        if (profile.coins >= item.priceCoins && profile.gems >= item.priceGems) {
            updateProfile { p ->
                p.copy(
                    coins = p.coins - item.priceCoins,
                    gems = p.gems - item.priceGems
                )
            }
            val list = _shopItems.value.map {
                if (it.id == item.id) it.copy(isUnlocked = true) else it
            }
            _shopItems.value = list
            markShopItemUnlocked(item.name)
            if (item.category == ShopCategory.BOARD_THEMES) {
                markBoardUnlocked(item.name)
            }
            equipShopItem(item.copy(isUnlocked = true))
            return true
        }
        return false
    }

    fun equipShopItem(item: ShopItem) {
        val list = _shopItems.value.map {
            if (it.category == item.category) {
                it.copy(isEquipped = (it.id == item.id))
            } else it
        }
        _shopItems.value = list
        updateProfile { p ->
            when (item.category) {
                ShopCategory.BOARD_THEMES -> p.copy(equippedBoardTheme = item.name)
                ShopCategory.DICE_SKINS -> p.copy(equippedDiceSkin = item.name)
                ShopCategory.TOKEN_SKINS -> p.copy(equippedTokenSkin = item.name)
                ShopCategory.PROFILE_FRAMES -> p.copy(equippedFrame = item.name)
                ShopCategory.COIN_PACKS -> p
            }
        }
    }

    // ================= Board Studio, PowerUps, Missions & Spin Wheel =================

    private fun todayKey(): String {
        val cal = java.util.Calendar.getInstance()
        return "${cal.get(java.util.Calendar.YEAR)}-${cal.get(java.util.Calendar.DAY_OF_YEAR)}"
    }

    private fun loadExtrasFromPrefs() {
        val savedBoards = prefs.getStringSet("unlocked_boards", null)
        if (savedBoards != null) {
            _unlockedBoards.value = savedBoards
        }
        _powerUps.value = PowerUpInventory(
            rerolls = prefs.getInt("pu_reroll", 3),
            shields = prefs.getInt("pu_shield", 2),
            doubleSteps = prefs.getInt("pu_double", 2)
        )
        _lastFreeSpinDay.value = prefs.getString("last_spin_day", "") ?: ""

        val ctrlModeName = prefs.getString("pp_ctrl_mode", PassPlayControlMode.AUTO_RANDOM.name)
        val ctrlMode = runCatching { PassPlayControlMode.valueOf(ctrlModeName ?: "") }.getOrDefault(PassPlayControlMode.AUTO_RANDOM)
        val favName = prefs.getString("pp_fav_color", PlayerColor.RED.name)
        val favColor = favName?.let { runCatching { PlayerColor.valueOf(it) }.getOrNull() }
        val loseName = prefs.getString("pp_lose_color", null)
        val loseColor = loseName?.let { runCatching { PlayerColor.valueOf(it) }.getOrNull() }
        val forced = prefs.getInt("pp_forced_dice", 0).let { if (it in 1..6) it else null }
        _passPlayControl.value = PassPlayAdminControl(
            controlMode = ctrlMode,
            favoredWinnerColor = favColor,
            loseNerfedColor = loseColor,
            winBiasStrength = prefs.getInt("pp_bias_strength", 80),
            forcedNextDice = forced,
            applyToAllOfflineModes = prefs.getBoolean("pp_apply_all", false)
        )

        val savedDiceFx = prefs.getStringSet("unlocked_dice_fx", null)
        if (savedDiceFx != null) {
            _unlockedDiceFx.value = _unlockedDiceFx.value + savedDiceFx
        }

        _missions.value = listOf(
            MissionItem("m1", "Roll 10 Sixes", "Roll the lucky 6 across any match", "DICE", MissionPeriod.DAILY, prefs.getInt("m1_prog", 0), 10, 1200, 15, isClaimed = prefs.getBoolean("m1_claimed", false)),
            MissionItem("m2", "Capture 5 Tokens", "Knock opponent pieces back to base", "SWORD", MissionPeriod.DAILY, prefs.getInt("m2_prog", 0), 5, 1800, 20, rewardPowerUp = PowerUpType.SHIELD, isClaimed = prefs.getBoolean("m2_claimed", false)),
            MissionItem("m3", "Play 3 Matches", "Finish 3 matches in any mode", "GAME", MissionPeriod.DAILY, prefs.getInt("m3_prog", 0), 3, 1500, 10, rewardPowerUp = PowerUpType.REROLL, isClaimed = prefs.getBoolean("m3_claimed", false)),
            MissionItem("m4", "Victory Streak", "Win 2 Ludo matches today", "TROPHY", MissionPeriod.DAILY, prefs.getInt("m4_prog", 0), 2, 2500, 30, rewardPowerUp = PowerUpType.DOUBLE_STEP, isClaimed = prefs.getBoolean("m4_claimed", false)),
            MissionItem("m5", "Weekly Conqueror", "Win 10 total matches", "CROWN", MissionPeriod.WEEKLY, prefs.getInt("m5_prog", 0), 10, 8000, 100, isClaimed = prefs.getBoolean("m5_claimed", false)),
            MissionItem("m6", "Lucky Spinner", "Spin the Lucky Wheel twice", "SPIN", MissionPeriod.WEEKLY, prefs.getInt("m6_prog", 0), 2, 2000, 25, isClaimed = prefs.getBoolean("m6_claimed", false))
        )
    }

    private fun markShopItemUnlocked(itemName: String) {
        val current = prefs.getStringSet("unlocked_shop_items", emptySet()) ?: emptySet()
        prefs.edit().putStringSet("unlocked_shop_items", current + itemName).apply()
    }

    private fun markBoardUnlocked(boardName: String) {
        val updated = _unlockedBoards.value + boardName
        _unlockedBoards.value = updated
        prefs.edit().putStringSet("unlocked_boards", updated).apply()
    }

    fun isBoardUnlocked(boardName: String, shopMatchName: String): Boolean {
        if (_userProfile.value.isVip) return true
        val set = _unlockedBoards.value
        return set.contains(boardName) || set.contains(shopMatchName)
    }

    fun unlockAndEquipBoard(boardName: String, shopMatchName: String, coinCost: Int, gemCost: Int): Boolean {
        if (isBoardUnlocked(boardName, shopMatchName)) {
            equipBoardByName(boardName)
            return true
        }
        val profile = _userProfile.value
        val canAffordCoins = coinCost > 0 && profile.coins >= coinCost
        val canAffordGems = gemCost > 0 && profile.gems >= gemCost
        if (!canAffordCoins && !canAffordGems) return false

        updateProfile { p ->
            if (canAffordCoins) p.copy(coins = p.coins - coinCost)
            else p.copy(gems = p.gems - gemCost)
        }
        markBoardUnlocked(boardName)
        markBoardUnlocked(shopMatchName)
        _shopItems.value = _shopItems.value.map {
            if (it.name.equals(boardName, true) || it.name.equals(shopMatchName, true)) {
                it.copy(isUnlocked = true)
            } else it
        }
        equipBoardByName(boardName)
        return true
    }

    fun equipBoardByName(boardName: String) {
        updateProfile { it.copy(equippedBoardTheme = boardName) }
        _shopItems.value = _shopItems.value.map {
            if (it.category == ShopCategory.BOARD_THEMES) {
                it.copy(isEquipped = it.name.equals(boardName, true))
            } else it
        }
    }

    fun consumePowerUp(type: PowerUpType): Boolean {
        val current = _powerUps.value
        if (current.countFor(type) <= 0) return false
        val updated = when (type) {
            PowerUpType.REROLL -> current.copy(rerolls = current.rerolls - 1)
            PowerUpType.SHIELD -> current.copy(shields = current.shields - 1)
            PowerUpType.DOUBLE_STEP -> current.copy(doubleSteps = current.doubleSteps - 1)
        }
        _powerUps.value = updated
        savePowerUps(updated)
        return true
    }

    fun addPowerUp(type: PowerUpType, count: Int = 1) {
        val current = _powerUps.value
        val updated = when (type) {
            PowerUpType.REROLL -> current.copy(rerolls = current.rerolls + count)
            PowerUpType.SHIELD -> current.copy(shields = current.shields + count)
            PowerUpType.DOUBLE_STEP -> current.copy(doubleSteps = current.doubleSteps + count)
        }
        _powerUps.value = updated
        savePowerUps(updated)
    }

    fun buyPowerUpPack(type: PowerUpType, coinCost: Int = 600): Boolean {
        if (_userProfile.value.coins < coinCost) return false
        updateProfile { it.copy(coins = it.coins - coinCost) }
        addPowerUp(type, 2)
        return true
    }

    private fun savePowerUps(inv: PowerUpInventory) {
        prefs.edit()
            .putInt("pu_reroll", inv.rerolls)
            .putInt("pu_shield", inv.shields)
            .putInt("pu_double", inv.doubleSteps)
            .apply()
    }

    fun recordMissionProgress(missionId: String, increment: Int = 1) {
        val updated = _missions.value.map { m ->
            if (m.id == missionId && !m.isClaimed) {
                val nextProg = (m.currentProgress + increment).coerceAtMost(m.targetProgress)
                prefs.edit().putInt("${m.id}_prog", nextProg).apply()
                m.copy(currentProgress = nextProg)
            } else m
        }
        _missions.value = updated
    }

    fun claimMission(missionId: String) {
        val updated = _missions.value.map { m ->
            if (m.id == missionId && m.isCompleted && !m.isClaimed) {
                updateProfile { p ->
                    p.copy(coins = p.coins + m.rewardCoins, gems = p.gems + m.rewardGems)
                }
                m.rewardPowerUp?.let { addPowerUp(it, 1) }
                prefs.edit().putBoolean("${m.id}_claimed", true).apply()
                m.copy(isClaimed = true)
            } else m
        }
        _missions.value = updated
    }

    fun claimAllCompletedMissions() {
        _missions.value.filter { it.isCompleted && !it.isClaimed }.forEach { claimMission(it.id) }
    }

    fun awardSpinResult(slice: SpinSlice, isFreeSpin: Boolean) {
        if (isFreeSpin) {
            val today = todayKey()
            _lastFreeSpinDay.value = today
            prefs.edit().putString("last_spin_day", today).apply()
        } else {
            if (_userProfile.value.coins < 500) return
            updateProfile { it.copy(coins = it.coins - 500) }
        }
        updateProfile { p ->
            p.copy(coins = p.coins + slice.coins, gems = p.gems + slice.gems)
        }
        slice.powerUp?.let { addPowerUp(it, 2) }
        recordMissionProgress("m6", 1)
    }

    fun updateUsernameAndAvatar(newName: String, avatarId: Int) {
        val clean = newName.trim().take(18)
        if (clean.isNotEmpty()) {
            updateProfile { it.copy(username = clean, avatarId = avatarId) }
        }
    }

    fun updatePassPlayControl(control: PassPlayAdminControl) {
        _passPlayControl.value = control
        prefs.edit()
            .putString("pp_ctrl_mode", control.controlMode.name)
            .putString("pp_fav_color", control.favoredWinnerColor?.name)
            .putString("pp_lose_color", control.loseNerfedColor?.name)
            .putInt("pp_bias_strength", control.winBiasStrength)
            .putInt("pp_forced_dice", control.forcedNextDice ?: 0)
            .putBoolean("pp_apply_all", control.applyToAllOfflineModes)
            .apply()
    }

    fun clearForcedNextDice() {
        val cur = _passPlayControl.value
        if (cur.forcedNextDice != null) {
            updatePassPlayControl(cur.copy(forcedNextDice = null))
        }
    }

    // ================= Dice Colors, Animations & Victory FX =================

    private fun markDiceFxUnlocked(fxId: String) {
        val updated = _unlockedDiceFx.value + fxId
        _unlockedDiceFx.value = updated
        prefs.edit().putStringSet("unlocked_dice_fx", updated).apply()
    }

    fun isDiceFxUnlocked(fxId: String, defaultFree: Boolean = false): Boolean {
        if (defaultFree || _userProfile.value.isVip) return true
        return _unlockedDiceFx.value.contains(fxId)
    }

    fun equipDiceColor(style: DiceColorStyle) {
        prefs.edit().putString("eq_dice_color", style.title).apply()
        updateProfile { it.copy(equippedDiceColor = style.title) }
    }

    fun unlockAndEquipDiceColor(style: DiceColorStyle, useGems: Boolean = false): Boolean {
        if (isDiceFxUnlocked(style.id, style.priceCoins == 0)) {
            equipDiceColor(style)
            return true
        }
        val profile = _userProfile.value
        if (useGems) {
            if (profile.gems < style.priceGems) return false
            updateProfile { it.copy(gems = it.gems - style.priceGems) }
        } else {
            if (profile.coins < style.priceCoins) return false
            updateProfile { it.copy(coins = it.coins - style.priceCoins) }
        }
        markDiceFxUnlocked(style.id)
        equipDiceColor(style)
        return true
    }

    fun equipDiceAnim(style: DiceAnimStyle) {
        prefs.edit().putString("eq_dice_anim", style.title).apply()
        updateProfile { it.copy(equippedDiceAnim = style.title) }
    }

    fun unlockAndEquipDiceAnim(style: DiceAnimStyle, useGems: Boolean = false): Boolean {
        if (isDiceFxUnlocked(style.id, style.priceCoins == 0)) {
            equipDiceAnim(style)
            return true
        }
        val profile = _userProfile.value
        if (useGems) {
            if (profile.gems < style.priceGems) return false
            updateProfile { it.copy(gems = it.gems - style.priceGems) }
        } else {
            if (profile.coins < style.priceCoins) return false
            updateProfile { it.copy(coins = it.coins - style.priceCoins) }
        }
        markDiceFxUnlocked(style.id)
        equipDiceAnim(style)
        return true
    }

    fun equipVictoryEffect(style: VictoryEffectStyle) {
        prefs.edit().putString("eq_victory_fx", style.title).apply()
        updateProfile { it.copy(equippedVictoryEffect = style.title) }
    }

    fun unlockAndEquipVictoryEffect(style: VictoryEffectStyle, useGems: Boolean = false): Boolean {
        if (isDiceFxUnlocked(style.id, style.priceCoins == 0)) {
            equipVictoryEffect(style)
            return true
        }
        val profile = _userProfile.value
        if (useGems) {
            if (profile.gems < style.priceGems) return false
            updateProfile { it.copy(gems = it.gems - style.priceGems) }
        } else {
            if (profile.coins < style.priceCoins) return false
            updateProfile { it.copy(coins = it.coins - style.priceCoins) }
        }
        markDiceFxUnlocked(style.id)
        equipVictoryEffect(style)
        return true
    }
}
