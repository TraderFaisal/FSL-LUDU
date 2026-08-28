package com.example.model

data class UserProfile(
    val id: String = "user_master",
    val username: String = "LudoPro_77",
    val email: String = "player@fslludo.com",
    val avatarId: Int = 1,
    val level: Int = 12,
    val xp: Int = 3450,
    val xpToNextLevel: Int = 5000,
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

data class FriendUser(
    val id: String,
    val name: String,
    val avatarId: Int,
    val level: Int,
    val status: FriendStatus, // ONLINE, IN_GAME, OFFLINE
    val winRate: Int,
    val country: String
)

enum class FriendStatus(val label: String) {
    ONLINE("Online"),
    IN_GAME("In Game"),
    OFFLINE("Offline")
}

data class LeaderboardEntry(
    val rank: Int,
    val userId: String,
    val username: String,
    val avatarId: Int,
    val level: Int,
    val wins: Int,
    val points: Int,
    val country: String = "🇧🇩"
)

enum class ShopCategory {
    BOARD_THEMES,
    DICE_SKINS,
    TOKEN_SKINS,
    PROFILE_FRAMES,
    COIN_PACKS
}

data class ShopItem(
    val id: String,
    val name: String,
    val category: ShopCategory,
    val priceCoins: Int = 0,
    val priceGems: Int = 0,
    val isUnlocked: Boolean = false,
    val isEquipped: Boolean = false,
    val previewIcon: String,
    val description: String
)

data class AchievementItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val currentProgress: Int,
    val maxProgress: Int,
    val coinReward: Int,
    val xpReward: Int,
    val isClaimed: Boolean = false
) {
    val isCompleted: Boolean
        get() = currentProgress >= maxProgress
}

data class DailyRewardDay(
    val dayNumber: Int,
    val coins: Int,
    val gems: Int = 0,
    val isSpecial: Boolean = false,
    val isClaimed: Boolean = false,
    val isToday: Boolean = false
)

data class TournamentItem(
    val id: String,
    val title: String,
    val type: String, // Daily, Weekly, Grand Championship
    val entryFee: Int,
    val prizePool: Int,
    val maxPlayers: Int = 16,
    val registeredPlayers: Int = 12,
    val startsInMinutes: Int = 15,
    val rounds: List<String> = listOf("Quarter Finals", "Semi Finals", "Grand Final")
)

data class NotificationItem(
    val id: String,
    val title: String,
    val message: String,
    val timeAgo: String,
    val type: String, // INVITE, REWARD, SYSTEM, TOURNAMENT
    val isRead: Boolean = false
)
