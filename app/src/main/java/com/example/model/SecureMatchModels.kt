package com.example.model

enum class MatchEnvironment(val title: String, val badgeText: String) {
    PUBLIC_COMPETITIVE("Public Competitive", "PUBLIC"),
    LOCAL_PASS_PLAY("Local Pass & Play", "LOCAL"),
    PRIVATE_TESTING("Private Admin Testing", "TEST SANDBOX")
}

enum class RoomType(val title: String, val badgeText: String) {
    PUBLIC("Public Room", "PUBLIC"),
    PRIVATE("Private Room", "PRIVATE"),
    FRIENDS("Friends Room", "FRIENDS"),
    CUSTOM("Custom Room", "CUSTOM"),
    TOURNAMENT("Tournament Room", "TOURNAMENT"),
    PRIVATE_TEST("Private Test Lab", "TEST LAB");

    companion object {
        fun fromString(raw: String?): RoomType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PUBLIC

        fun defaultFor(mode: GameMode, environment: MatchEnvironment): RoomType {
            if (environment == MatchEnvironment.PRIVATE_TESTING) return PRIVATE_TEST
            return when (mode) {
                GameMode.TOURNAMENT -> TOURNAMENT
                GameMode.ONLINE_MULTIPLAYER -> PUBLIC
                GameMode.TEAM_UP, GameMode.PASS_AND_PLAY -> CUSTOM
                GameMode.CLASSIC_2P, GameMode.CLASSIC_3P, GameMode.CLASSIC_4P, GameMode.PLAY_WITH_AI -> PRIVATE
            }
        }
    }
}

enum class MatchStatus(val label: String) {
    WAITING("WAITING"),
    ACTIVE("ACTIVE"),
    PAUSED("PAUSED"),
    COMPLETED("COMPLETED"),
    CANCELLED("CANCELLED");

    fun isTerminal(): Boolean = this == COMPLETED || this == CANCELLED
}

enum class DiceValidationStatus(val label: String) {
    VERIFIED("VERIFIED"),
    TEST_OVERRIDE("TEST_OVERRIDE"),
    REJECTED_REPLAY("REJECTED_REPLAY"),
    REJECTED_TURN("REJECTED_TURN"),
    REJECTED_FORGERY("REJECTED_FORGERY");

    companion object {
        fun fromString(raw: String?): DiceValidationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: VERIFIED
    }
}

enum class MatchVerificationStatus(val label: String) {
    PENDING("PENDING"),
    VERIFIED("VERIFIED"),
    OWNER_MODIFIED("OWNER_MODIFIED"),
    DISPUTED("DISPUTED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromString(raw: String?): MatchVerificationStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class OwnerTokenControlAction(val label: String) {
    RELEASE("Release to Start"),
    MOVE_STEP("Advance +Step"),
    SAFE_ZONE("Move to Safe Zone"),
    FINISH("Move to Finish"),
    RESET("Reset to Base")
}

data class DiceProbabilityConfig(
    val face1Pct: Int = 17,
    val face2Pct: Int = 17,
    val face3Pct: Int = 17,
    val face4Pct: Int = 17,
    val face5Pct: Int = 16,
    val face6Pct: Int = 16,
    val isPaused: Boolean = false,
    val presetName: String = "Fair Uniform"
) {
    fun weightsList(): List<Int> = listOf(face1Pct, face2Pct, face3Pct, face4Pct, face5Pct, face6Pct)
    fun weightFor(face: Int): Int = when (face) {
        1 -> face1Pct
        2 -> face2Pct
        3 -> face3Pct
        4 -> face4Pct
        5 -> face5Pct
        6 -> face6Pct
        else -> 0
    }
    fun totalPercent(): Int = weightsList().sum()
    fun isValid(): Boolean = weightsList().all { it in 0..100 } && totalPercent() == 100
    fun isUniform(): Boolean = face1Pct == 17 && face2Pct == 17 && face3Pct == 17 && face4Pct == 17 && face5Pct == 16 && face6Pct == 16

    fun summaryText(): String =
        "1:${face1Pct}% 2:${face2Pct}% 3:${face3Pct}% 4:${face4Pct}% 5:${face5Pct}% 6:${face6Pct}% ($presetName)"

    companion object {
        val FAIR_UNIFORM = DiceProbabilityConfig(17, 17, 17, 17, 16, 16, false, "Fair Uniform")
        val HIGH_SIX_30 = DiceProbabilityConfig(12, 12, 14, 14, 18, 30, false, "High 6 (30%)")
        val CLUTCH_FIVE_SIX = DiceProbabilityConfig(10, 10, 12, 18, 22, 28, false, "Clutch 5-6 (50%)")
        val AGGRESSIVE_START = DiceProbabilityConfig(22, 12, 12, 12, 14, 28, false, "Fast Unlock (1/6)")
    }
}

enum class MatchEventType(val label: String) {
    ROOM_CREATED("ROOM_CREATED"),
    DICE_ROLL("DICE_ROLL"),
    CLIENT_DICE_REJECTED("CLIENT_DICE_REJECTED"),
    TOKEN_MOVE("TOKEN_MOVE"),
    CAPTURE("CAPTURE"),
    TURN_PASS("TURN_PASS"),
    PLAYER_DISCONNECT("PLAYER_DISCONNECT"),
    PLAYER_RECONNECT("PLAYER_RECONNECT"),
    PLAYER_REMOVED("PLAYER_REMOVED"),
    MATCH_PAUSED("MATCH_PAUSED"),
    MATCH_RESUMED("MATCH_RESUMED"),
    MATCH_CANCELLED("MATCH_CANCELLED"),
    ROOM_CLOSED("ROOM_CLOSED"),
    ROOM_EXPIRED("ROOM_EXPIRED"),
    MATCH_WON("MATCH_WON"),
    WINNER_VERIFIED("WINNER_VERIFIED"),
    TEST_ACTION("TEST_ACTION"),
    TEST_RESET("TEST_RESET"),
    TEST_REPLAY("TEST_REPLAY"),
    SUSPICIOUS_FLAG("SUSPICIOUS_FLAG")
}

enum class AntiCheatEventType(val title: String, val defaultSeverityWeight: Int) {
    REPEATED_INVALID_DICE("Repeated Invalid Dice Request", 20),
    OUT_OF_TURN_ACTION("Out-of-Turn Action", 15),
    DUPLICATE_MOVE_REQUEST("Duplicate Move / Nonce Replay", 22),
    IMPOSSIBLE_TOKEN_POSITION("Impossible Token Position", 35),
    MODIFIED_PAYLOAD("Client Dice / Modified Payload", 30),
    ABNORMAL_EVENT_FREQUENCY("Abnormal Event Frequency", 18),
    RECONNECT_ABUSE("Disconnect / Reconnect Abuse", 15),
    INVALID_STATE_TRANSITION("Invalid State Transition", 25),
    ADMIN_ESCALATION_ATTEMPT("Unauthorized Admin Escalation", 40);

    companion object {
        fun fromString(raw: String?): AntiCheatEventType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: INVALID_STATE_TRANSITION
    }
}

enum class SuspiciousReviewStatus(val label: String) {
    PENDING_REVIEW("PENDING REVIEW"),
    CONFIRMED_ABUSE("CONFIRMED ABUSE"),
    DISMISSED("DISMISSED");

    companion object {
        fun fromString(raw: String?): SuspiciousReviewStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING_REVIEW
    }
}

data class DiceRollRecord(
    val sequenceNumber: Int,
    val turnNumber: Int,
    val playerId: String,
    val playerName: String,
    val playerColor: PlayerColor,
    val diceValue: Int,
    val rollNonce: String,
    val isTestOverride: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis(),
    val eventId: String = "EVT-$sequenceNumber",
    val roomId: String = "",
    val matchId: String = "",
    val validationStatus: DiceValidationStatus = if (isTestOverride) DiceValidationStatus.TEST_OVERRIDE else DiceValidationStatus.VERIFIED
)

data class PlayerPositionSnapshot(
    val playerId: String,
    val playerName: String,
    val color: PlayerColor,
    val isAI: Boolean,
    val isConnected: Boolean,
    val teamId: Int?,
    val tokenSummary: String,
    val finishedCount: Int,
    val totalSteps: Int,
    val capturedCount: Int = 0,
    val safeZoneTokens: Int = 0
)

data class PlayerRankingEntry(
    val rank: Int,
    val playerId: String,
    val playerName: String,
    val color: PlayerColor,
    val finishedTokens: Int,
    val totalSteps: Int,
    val teamId: Int? = null
)

data class MatchVerificationRecord(
    val roomId: String,
    val matchSessionId: String,
    val verifiedWinnerId: String?,
    val verifiedWinnerName: String?,
    val winningTeamId: Int? = null,
    val finalRankings: List<PlayerRankingEntry> = emptyList(),
    val completedTokensByPlayer: Map<String, Int> = emptyMap(),
    val totalDiceRolls: Int = 0,
    val matchDurationMs: Long = 0L,
    val verificationStatus: MatchVerificationStatus = MatchVerificationStatus.PENDING,
    val verificationNotes: String = "",
    val stateHash: String = "",
    val verifiedAtMs: Long = System.currentTimeMillis()
)

data class SuspiciousActivityEvent(
    val eventId: String,
    val roomId: String,
    val matchSessionId: String,
    val playerId: String,
    val playerName: String,
    val eventType: AntiCheatEventType,
    val severityWeight: Int,
    val details: String,
    val reviewStatus: SuspiciousReviewStatus = SuspiciousReviewStatus.PENDING_REVIEW,
    val reviewedBy: String = "",
    val reviewNote: String = "",
    val timestampMs: Long = System.currentTimeMillis()
)

data class PlayerRiskProfile(
    val playerId: String,
    val playerName: String,
    val riskScore: Int,
    val totalSuspiciousEvents: Int,
    val pendingReviewCount: Int,
    val confirmedAbuseCount: Int,
    val lastFlagAtMs: Long,
    val lastRoomId: String,
    val recentSignals: List<AntiCheatEventType> = emptyList()
)

data class DiceAnalyticsSummary(
    val totalVerifiedRolls: Int = 0,
    val testOverrideRolls: Int = 0,
    val rejectedAttempts: Int = 0,
    val distributionByFace: Map<Int, Int> = (1..6).associateWith { 0 },
    val sixRatePct: Float = 0f,
    val chiSquareDeviation: Float = 0f,
    val fairnessStatus: String = "FAIR (INSUFFICIENT SAMPLE)"
)

data class MatchHistoryAggregate(
    val totalMatches: Int = 0,
    val completedMatches: Int = 0,
    val cancelledMatches: Int = 0,
    val suspiciousMatches: Int = 0,
    val dailyMatches: Int = 0,
    val weeklyMatches: Int = 0,
    val monthlyMatches: Int = 0,
    val averageDurationMs: Long = 0L,
    val topActivePlayers: List<Pair<String, Int>> = emptyList()
)

data class AdminRoomSnapshot(
    val roomId: String,
    val displayCode: String,
    val mode: GameMode,
    val variant: GameVariant,
    val environment: MatchEnvironment,
    val status: MatchStatus,
    val players: List<PlayerPositionSnapshot>,
    val currentTurnIndex: Int,
    val currentTurnPlayerId: String,
    val currentTurnPlayerName: String,
    val turnCount: Int,
    val totalRolls: Int,
    val diceHistory: List<DiceRollRecord>,
    val startedAtMs: Long,
    val endedAtMs: Long?,
    val pausedDurationMs: Long,
    val pauseStartedAtMs: Long?,
    val winnerSummary: String?,
    val isTeamMode: Boolean,
    val winningTeamId: Int?,
    val forcedTestDice: Int?,
    val matchSessionId: String = roomId,
    val roomType: RoomType = RoomType.defaultFor(mode, environment),
    val lastActivityAtMs: Long = endedAtMs ?: startedAtMs,
    val winnerVerification: MatchVerificationRecord? = null,
    val riskScore: Int = 0,
    val suspiciousCount: Int = 0,
    val cancellationReason: String? = null,
    val isOwnerControlled: Boolean = false,
    val diceControlActive: Boolean = false,
    val diceControlSummary: String = "",
    val diceProbabilityConfig: DiceProbabilityConfig = DiceProbabilityConfig()
) {
    fun effectiveDurationMs(nowMs: Long = System.currentTimeMillis()): Long {
        val endOrNow = endedAtMs ?: nowMs
        val currentPause = if (status == MatchStatus.PAUSED && pauseStartedAtMs != null) {
            (endOrNow - pauseStartedAtMs).coerceAtLeast(0L)
        } else 0L
        return (endOrNow - startedAtMs - pausedDurationMs - currentPause).coerceAtLeast(0L)
    }
}

data class MatchEventRecord(
    val id: Long = 0,
    val roomId: String,
    val sequenceNumber: Int,
    val eventType: MatchEventType,
    val actorId: String,
    val actorColor: String,
    val diceValue: Int?,
    val rollNonce: String?,
    val stateHash: String,
    val details: String,
    val timestampMs: Long = System.currentTimeMillis(),
    val eventId: String = "EVT-$roomId-$sequenceNumber",
    val matchSessionId: String = roomId,
    val validationStatus: String = "VERIFIED",
    val fromStep: Int? = null,
    val toStep: Int? = null
)

data class AdminAuditRecord(
    val id: Long = 0,
    val action: String,
    val targetRoomId: String?,
    val actorRole: String,
    val authorized: Boolean,
    val rateLimited: Boolean,
    val details: String,
    val timestampMs: Long = System.currentTimeMillis()
)

data class AdminAuthStatus(
    val isPasscodeConfigured: Boolean = false,
    val isAuthenticated: Boolean = false,
    val sessionExpiresAtMs: Long = 0L,
    val lockoutRemainingSeconds: Int = 0,
    val failedAttempts: Int = 0
)

sealed class AdminActionResult<out T> {
    data class Success<T>(val data: T, val message: String = "OK") : AdminActionResult<T>()
    data class Unauthorized(val reason: String) : AdminActionResult<Nothing>()
    data class RateLimited(val retryAfterSeconds: Int, val reason: String) : AdminActionResult<Nothing>()
    data class Rejected(val reason: String) : AdminActionResult<Nothing>()
}

fun AdminActionResult<Unit>.asFailureOrNull(): AdminActionResult<Nothing>? = when (this) {
    is AdminActionResult.Success -> null
    is AdminActionResult.Unauthorized -> this
    is AdminActionResult.RateLimited -> this
    is AdminActionResult.Rejected -> this
}

data class AuthoritativeRollResult(
    val accepted: Boolean,
    val roomId: String,
    val diceValue: Int,
    val rollNonce: String,
    val nextExpectedNonce: String,
    val sequenceNumber: Int,
    val stateHash: String,
    val isTestOverride: Boolean = false,
    val rejectionReason: String? = null,
    val matchSessionId: String = "",
    val eventId: String = ""
)

data class PublicRoomSummary(
    val roomId: String,
    val displayCode: String,
    val environment: MatchEnvironment,
    val status: MatchStatus,
    val playerCount: Int,
    val turnCount: Int,
    val matchSessionId: String = roomId,
    val roomType: RoomType = RoomType.PUBLIC
)
