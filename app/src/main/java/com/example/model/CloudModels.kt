package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val INITIAL_SUPER_ADMIN_EMAIL = "faisalahmed.help@gmail.com"

enum class UserRole(val title: String, val rank: Int) {
    SUPER_ADMIN("Super Admin", 4),
    ADMIN("Admin", 3),
    MODERATOR("Moderator", 2),
    USER("User", 1);

    fun isStaff(): Boolean = this != USER
    fun isAdminOrAbove(): Boolean = this == SUPER_ADMIN || this == ADMIN

    companion object {
        fun fromString(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: USER
    }
}

enum class AccountStatus(val title: String) {
    ACTIVE("Active"),
    SUSPENDED("Suspended"),
    BANNED("Banned");

    companion object {
        fun fromString(raw: String?): AccountStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserCloudProfile(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val displayName: String = "Ludo Player",
    val email: String = "",
    val photoUrl: String = "",
    val role: String = UserRole.USER.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val suspensionReason: String = "",
    val level: Int = 1,
    val xp: Int = 0,
    val coins: Int = 10000,
    val gems: Int = 100,
    val totalMatches: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val winRate: Int = 0,
    val longestStreak: Int = 0,
    val currentStreak: Int = 0,
    val tokensCaptured: Int = 0,
    val sixesRolled: Int = 0,
    val equippedBoardTheme: String = "Classic Royal Wood",
    val equippedDiceColor: String = "Classic Ivory",
    val equippedDiceAnim: String = "3D Spin",
    val equippedVictoryEffect: String = "Classic Confetti",
    val equippedTokenSkin: String = "Royal Crown Tokens",
    val equippedFrame: String = "Gold Dragon Frame",
    val country: String = "BD Bangladesh",
    val vip: Boolean = false,
    val vipDaysRemaining: Int = 0,
    val suspiciousFlags: Int = 0,
    val rateLimitedUntilMs: Long = 0L,
    val preferredLanguage: String = "ENGLISH",
    val soundEnabled: Boolean = true,
    val vibrationEnabled: Boolean = true,
    val lastLoginAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromString(role)
    fun statusEnum(): AccountStatus = AccountStatus.fromString(accountStatus)
}

@Keep
@IgnoreExtraProperties
data class AdminRoleRecord(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.MODERATOR.name,
    val mfaEnabled: Boolean = false,
    val grantedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole = UserRole.fromString(role)
}

@Keep
@IgnoreExtraProperties
data class CloudRoomRecord(
    @DocumentId val docId: String = "",
    val roomId: String = "",
    val displayCode: String = "",
    val matchSessionId: String = "",
    val roomType: String = RoomType.PUBLIC.name,
    val hostUid: String = "",
    val mode: String = "",
    val variant: String = "",
    val environment: String = MatchEnvironment.LOCAL_PASS_PLAY.name,
    val status: String = MatchStatus.ACTIVE.name,
    val maxPlayers: Int = 4,
    val teamMode: Boolean = false,
    val turnCount: Int = 1,
    val totalRolls: Int = 0,
    val currentTurnPlayerName: String = "",
    val playersSummary: String = "",
    val winnerSummary: String = "",
    val winnerVerificationSummary: String = "",
    val riskScore: Int = 0,
    val suspiciousCount: Int = 0,
    val reported: Boolean = false,
    val startedAtMs: Long = 0L,
    val lastActivityAtMs: Long = 0L,
    val endedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMatchRecord(
    @DocumentId val docId: String = "",
    val ownerUid: String = "",
    val roomId: String = "",
    val matchSessionId: String = "",
    val roomType: String = RoomType.PUBLIC.name,
    val mode: String = "",
    val rank: Int = 1,
    val coinsEarned: Int = 0,
    val xpEarned: Int = 0,
    val tokensCaptured: Int = 0,
    val totalRolls: Int = 0,
    val durationMs: Long = 0L,
    val verificationStatus: String = MatchVerificationStatus.VERIFIED.name,
    val stateHash: String = "",
    val winnerSummary: String = "",
    val reported: Boolean = false,
    val reportReason: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudSuspiciousEvent(
    @DocumentId val docId: String = "",
    val eventId: String = "",
    val roomId: String = "",
    val matchSessionId: String = "",
    val playerId: String = "",
    val playerName: String = "",
    val reportedByUid: String = "",
    val eventType: String = "",
    val severityWeight: Int = 0,
    val details: String = "",
    val reviewStatus: String = SuspiciousReviewStatus.PENDING_REVIEW.name,
    val reviewedByUid: String = "",
    val reviewNote: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminActivityCloudLog(
    @DocumentId val docId: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = UserRole.ADMIN.name,
    val action: String = "",
    val targetId: String = "",
    val details: String = "",
    val authorized: Boolean = true,
    val rateLimited: Boolean = false,
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSettingsCloud(
    @DocumentId val docId: String = "global",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "Scheduled maintenance in progress. Please check back shortly.",
    val aiEnabled: Boolean = true,
    val aiModel: String = "gemini-4-hydrogen",
    val aiFallbackModel: String = "gemini-3.5-flash-lite",
    val aiSystemInstruction: String = "You are FSL Ludo Coach, a concise, helpful assistant for Ludo rules, Snake Ludo strategy, and fair gameplay support.",
    val aiDailyUserQuota: Int = 25,
    val aiRateLimitPerMinute: Int = 6,
    val adsEnabled: Boolean = false,
    val adBannerEnabled: Boolean = false,
    val adRewardedEnabled: Boolean = false,
    val adInterstitialCooldownSec: Int = 120,
    val maxPlayersAllowed: Int = 6,
    val entryFeeCoins: Int = 0,
    val winnerRewardCoins: Int = 1000,
    val supportedLanguages: String = "EN,BN",
    val appVersion: String = "1.0.0",
    val minSupportedVersion: String = "1.0.0",
    val snakeLudoEnabled: Boolean = true,
    val teamModeEnabled: Boolean = true,
    val tournamentEnabled: Boolean = true,
    val onlineMultiplayerEnabled: Boolean = true,
    val activeAnnouncement: String = "",
    val bkashNumber: String = "01876543210",
    val nagadNumber: String = "01712345678",
    val rocketNumber: String = "019123456789",
    val paidPlansEnabled: Boolean = true,
    val manualPaymentBdtEnabled: Boolean = true,
    val requireAdminMfa: Boolean = false,
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiUsageRecord(
    @DocumentId val docId: String = "",
    val userUid: String = "",
    val feature: String = "PLAYER_CHAT",
    val model: String = "gemini-4-hydrogen",
    val status: String = "SUCCESS",
    val latencyMs: Long = 0L,
    val promptChars: Int = 0,
    val outputChars: Int = 0,
    val tokenEstimate: Int = 0,
    val errorMessage: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class TicketStatus(val label: String) {
    OPEN("Open"),
    IN_REVIEW("In Review"),
    RESOLVED("Resolved"),
    CLOSED("Closed");

    companion object {
        fun fromString(raw: String?): TicketStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: OPEN
    }
}

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val docId: String = "",
    val userUid: String = "",
    val userEmail: String = "",
    val userName: String = "",
    val subject: String = "",
    val message: String = "",
    val category: String = "General",
    val priority: String = "NORMAL",
    val status: String = TicketStatus.OPEN.name,
    val aiCategoryHint: String = "",
    val adminReply: String = "",
    val resolvedByUid: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): TicketStatus = TicketStatus.fromString(status)
}

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val docId: String = "",
    val reporterUid: String = "",
    val targetUid: String = "",
    val targetRoomId: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    val reviewedByUid: String = "",
    val resolutionNote: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LoginActivityRecord(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val email: String = "",
    val eventType: String = "GOOGLE_SIGN_IN",
    val deviceInfo: String = "",
    val suspicious: Boolean = false,
    val reason: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class RealAnalyticsSummary(
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val suspendedOrBannedUsers: Int = 0,
    val onlineUsersEstimate: Int = 0,
    val dauCount: Int = 0,
    val wauCount: Int = 0,
    val mauCount: Int = 0,
    val newRegistrations7d: Int = 0,
    val totalRooms: Int = 0,
    val activeRooms: Int = 0,
    val completedMatches: Int = 0,
    val ownerControlledMatches: Int = 0,
    val matchCompletionRatePct: Int = 0,
    val approvedRevenueBdt: Int = 0,
    val pendingOrdersCount: Int = 0,
    val totalPurchasesCount: Int = 0,
    val storeProductsCount: Int = 0,
    val monetagStatus: String = "DISABLED",
    val totalAiCalls: Int = 0,
    val aiErrorCount: Int = 0,
    val aiAvgLatencyMs: Long = 0L,
    val aiEstimatedTokens: Long = 0L,
    val openTicketsCount: Int = 0,
    val openReportsCount: Int = 0,
    val suspiciousEventsCount: Int = 0
)

@Keep
@IgnoreExtraProperties
data class CloudStoreProduct(
    @DocumentId val docId: String = "",
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val priceCoins: Int = 0,
    val priceGems: Int = 0,
    val basePriceBdt: Int = 0,
    val currentPrice: Int = 0,
    val salePrice: Int = 0,
    val discountPercent: Int = 0,
    val discountStartMs: Long = 0L,
    val discountEndMs: Long = 0L,
    val minAllowedPrice: Int = 0,
    val maxAllowedPrice: Int = 50000,
    val currency: String = "BDT",
    val isActive: Boolean = true,
    val availability: String = ProductAvailability.ACTIVE.name,
    val displayOrder: Int = 0,
    val stockCount: Int = -1,
    val imageUrl: String = "",
    val iconKey: String = "GIFT",
    val updatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudProductPriceHistory(
    @DocumentId val docId: String = "",
    val id: String = "",
    val productId: String = "",
    val productName: String = "",
    val previousPrice: Int = 0,
    val newPrice: Int = 0,
    val previousSalePrice: Int = 0,
    val newSalePrice: Int = 0,
    val changedByUid: String = "",
    val reason: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudAdSetting(
    @DocumentId val docId: String = "",
    val id: String = "",
    val provider: String = "MONETAG",
    val placement: String = MonetagPlacement.HOME.name,
    val enabled: Boolean = false,
    val zoneId: String = "",
    val directLinkUrl: String = "",
    val cooldownSeconds: Int = 120,
    val maxPerSession: Int = 4,
    val testMode: Boolean = false,
    val status: String = "INACTIVE",
    val updatedByUid: String = "",
    val updatedAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudOwnerAction(
    @DocumentId val docId: String = "",
    val id: String = "",
    val ownerUid: String = "",
    val ownerEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val roomId: String = "",
    val details: String = "",
    val timestampMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val text: String, val modelUsed: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

data class AiAdminDraftProposal(
    val kind: String,
    val title: String,
    val body: String,
    val categoryHint: String = "",
    val modelUsed: String = ""
)

data class PlayerAiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val modelUsed: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

object AnalyticsCalculator {
    fun computeSummary(
        users: List<UserCloudProfile>,
        rooms: List<CloudRoomRecord>,
        matches: List<CloudMatchRecord>,
        orders: List<PaymentOrder>,
        aiUsage: List<AiUsageRecord>,
        tickets: List<SupportTicket>,
        reports: List<UserReport>,
        loginActivities: List<LoginActivityRecord>,
        ownerControlledMatchesCount: Int = 0,
        storeProductsCount: Int = 0,
        monetagStatus: String = "DISABLED",
        nowMs: Long = System.currentTimeMillis()
    ): RealAnalyticsSummary {
        val dayMs = 86_400_000L
        val activeUsers = users.count { it.statusEnum() == AccountStatus.ACTIVE }
        val suspendedOrBanned = users.count { it.statusEnum() != AccountStatus.ACTIVE }
        val onlineEstimate = users.count { it.lastLoginAtMs >= nowMs - 15 * 60_000L }
        val dau = users.count { it.lastLoginAtMs >= nowMs - dayMs }
        val wau = users.count { it.lastLoginAtMs >= nowMs - 7L * dayMs }
        val mau = users.count { it.lastLoginAtMs >= nowMs - 30L * dayMs }
        val reg7d = users.count { user ->
            val createdMs = user.createdAt?.toDate()?.time ?: user.lastLoginAtMs
            createdMs >= nowMs - 7L * dayMs
        }

        val activeRooms = rooms.count {
            it.status == MatchStatus.ACTIVE.name || it.status == MatchStatus.WAITING.name
        }
        val completedRoomCount = rooms.count { it.status == MatchStatus.COMPLETED.name }
        val completedTotal = maxOf(completedRoomCount, matches.size)
        val completionPct = if (rooms.isEmpty()) {
            if (matches.isNotEmpty()) 100 else 0
        } else {
            ((completedRoomCount * 100) / rooms.size).coerceIn(0, 100)
        }

        val approvedOrders = orders.filter { it.status == PaymentOrderStatus.APPROVED }
        val approvedRevenue = approvedOrders.sumOf { it.amountBdt }
        val pendingOrders = orders.count { it.status == PaymentOrderStatus.PENDING }

        val aiErrors = aiUsage.count { it.status == "ERROR" || it.status == "BLOCKED_QUOTA" }
        val avgLatency = if (aiUsage.isEmpty()) 0L else aiUsage.map { it.latencyMs }.average().toLong()
        val estTokens = aiUsage.sumOf { it.tokenEstimate.toLong() }

        val openTickets = tickets.count {
            it.statusEnum() == TicketStatus.OPEN || it.statusEnum() == TicketStatus.IN_REVIEW
        }
        val openReports = reports.count { it.status.equals("OPEN", ignoreCase = true) }
        val suspiciousEvents = loginActivities.count { it.suspicious } + users.sumOf { it.suspiciousFlags }

        return RealAnalyticsSummary(
            totalUsers = users.size,
            activeUsers = activeUsers,
            suspendedOrBannedUsers = suspendedOrBanned,
            onlineUsersEstimate = onlineEstimate,
            dauCount = dau,
            wauCount = wau,
            mauCount = mau,
            newRegistrations7d = reg7d,
            totalRooms = rooms.size,
            activeRooms = activeRooms,
            completedMatches = completedTotal,
            ownerControlledMatches = ownerControlledMatchesCount,
            matchCompletionRatePct = completionPct,
            approvedRevenueBdt = approvedRevenue,
            pendingOrdersCount = pendingOrders,
            totalPurchasesCount = approvedOrders.size,
            storeProductsCount = storeProductsCount,
            monetagStatus = monetagStatus,
            totalAiCalls = aiUsage.size,
            aiErrorCount = aiErrors,
            aiAvgLatencyMs = avgLatency,
            aiEstimatedTokens = estTokens,
            openTicketsCount = openTickets,
            openReportsCount = openReports,
            suspiciousEventsCount = suspiciousEvents
        )
    }
}


