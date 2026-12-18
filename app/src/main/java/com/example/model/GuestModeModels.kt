package com.example.model

/**
 * Configurable Guest Mode rules & quotas.
 * Defaults can be overridden via app settings or persisted local preferences.
 */
data class GuestModeConfig(
    val aiCoachDailyLimit: Int = DEFAULT_AI_COACH_DAILY_LIMIT,
    val localHistoryLimit: Int = DEFAULT_LOCAL_HISTORY_LIMIT,
    val allowLocalMatches: Boolean = true,
    val allowAiCoachLimited: Boolean = true,
    val allowCloudSync: Boolean = false,
    val allowGlobalLeaderboard: Boolean = false,
    val allowOnlineMultiplayer: Boolean = false,
    val allowCloudHistory: Boolean = false,
    val allowBkashPayments: Boolean = false,
    val allowPremiumBoards: Boolean = false
) {
    companion object {
        const val DEFAULT_AI_COACH_DAILY_LIMIT = 3
        const val DEFAULT_LOCAL_HISTORY_LIMIT = 10

        val BASIC_FREE_BOARDS: Set<String> = setOf(
            "Classic Royal Wood",
            "Classic",
            "Classic Board"
        )

        fun isBasicFreeBoard(boardName: String, shopMatchName: String = "", coinCost: Int = 0): Boolean {
            if (coinCost == 0 && BASIC_FREE_BOARDS.any { it.equals(boardName, ignoreCase = true) || it.equals(shopMatchName, ignoreCase = true) }) {
                return true
            }
            return BASIC_FREE_BOARDS.any {
                it.equals(boardName, ignoreCase = true) ||
                    (shopMatchName.isNotBlank() && it.equals(shopMatchName, ignoreCase = true))
            }
        }
    }
}

enum class GuestRestrictedFeature(
    val title: String,
    val message: String
) {
    CLOUD_SYNC(
        title = "Cloud Profile Sync",
        message = "Sign in with Google to save your coins, stats, and unlocks across devices."
    ),
    GLOBAL_LEADERBOARD(
        title = "Global Leaderboard",
        message = "Sign in with Google to view live global rankings and compete for top spots."
    ),
    ONLINE_MULTIPLAYER(
        title = "Online Multiplayer",
        message = "Sign in with Google to create or join live online rooms and tournaments."
    ),
    PAYMENTS_BKASH(
        title = "Store Payments & bKash",
        message = "Sign in with Google to purchase VIP plans, coins, or submit bKash/Nagad/Rocket orders."
    ),
    PREMIUM_BOARDS(
        title = "Premium Boards & Skins",
        message = "Guest Mode includes basic boards. Sign in with Google to unlock premium arenas and skins."
    ),
    CLOUD_HISTORY(
        title = "Full Cloud Match History",
        message = "Guest Mode keeps your last 10 local matches. Sign in with Google for unlimited cloud history."
    ),
    SUPPORT_TICKETS(
        title = "Cloud Support Tickets",
        message = "Sign in with Google to submit support tickets and player reports synced to our team."
    ),
    AI_COACH_LIMIT(
        title = "AI Coach Daily Limit",
        message = "You've reached your Guest Mode daily AI Coach limit. Sign in with Google for extended access."
    )
}

data class GuestMigrationSnapshot(
    val preferredLanguage: String,
    val soundEnabled: Boolean,
    val vibrationEnabled: Boolean,
    val eligibleNonPremiumBoards: Set<String>,
    val localMatchKeysCount: Int
)

data class GuestMigrationResult(
    val migrated: Boolean,
    val alreadyMigrated: Boolean = false,
    val cloudProfileExisted: Boolean = false,
    val migratedMatchCount: Int = 0,
    val preservedLocalSettings: Boolean = false
)
