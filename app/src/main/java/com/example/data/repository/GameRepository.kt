package com.example.data.repository

import android.content.Context
import androidx.room.Room
import com.example.data.local.AppDatabase
import com.example.data.local.MatchRecordEntity
import com.example.data.local.UserProfileEntity
import com.example.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class GameRepository(private val context: Context) {
    private val scope = CoroutineScope(Dispatchers.IO)

    private val db: AppDatabase by lazy {
        Room.databaseBuilder(
            context.applicationContext,
            AppDatabase::class.java,
            "fsl_ludo_db"
        ).fallbackToDestructiveMigration().build()
    }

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

        // Friends seed data
        _friends.value = listOf(
            FriendUser("f1", "Tanvir_King", 2, 18, FriendStatus.ONLINE, 78, "🇧🇩"),
            FriendUser("f2", "Sarah_LudoQueen", 3, 14, FriendStatus.IN_GAME, 69, "🇧🇩"),
            FriendUser("f3", "Alex_ProGamer", 4, 22, FriendStatus.ONLINE, 82, "🇬🇧"),
            FriendUser("f4", "Rahim_Challenger", 1, 9, FriendStatus.OFFLINE, 61, "🇧🇩"),
            FriendUser("f5", "Zubair_Master", 5, 25, FriendStatus.ONLINE, 88, "🇧🇩")
        )

        // Shop Items catalog
        _shopItems.value = listOf(
            ShopItem("t1", "Classic Board", ShopCategory.BOARD_THEMES, 0, 0, true, true, "🎨", "The authentic classic Ludo wood finish"),
            ShopItem("t2", "Cyber Neon Theme", ShopCategory.BOARD_THEMES, 5000, 50, true, false, "⚡", "Glowing futuristic neon electric arena"),
            ShopItem("t3", "Royal Gold Theme", ShopCategory.BOARD_THEMES, 12000, 150, false, false, "👑", "Luxury palace gold marble design"),
            ShopItem("t4", "Dark Velvet Theme", ShopCategory.BOARD_THEMES, 8000, 80, false, false, "🔮", "Deep mystery obsidian & purple aura"),

            ShopItem("d1", "Golden Ruby Dice", ShopCategory.DICE_SKINS, 0, 0, true, true, "🎲", "Crafted with pure polished 24k gold"),
            ShopItem("d2", "Neon Cyber Dice", ShopCategory.DICE_SKINS, 3000, 30, false, false, "💠", "Holographic rolling dice with laser trails"),
            ShopItem("d3", "Dragon Flame Dice", ShopCategory.DICE_SKINS, 7500, 90, false, false, "🔥", "Blazing fiery animated surface"),
            ShopItem("d4", "Diamond Frost Dice", ShopCategory.DICE_SKINS, 10000, 120, false, false, "💎", "Sparkling icy crystal facets"),

            ShopItem("k1", "Royal Crown Tokens", ShopCategory.TOKEN_SKINS, 0, 0, true, true, "👑", "Regal golden crown tokens"),
            ShopItem("k2", "Cosmic Orb Tokens", ShopCategory.TOKEN_SKINS, 4500, 45, false, false, "🪐", "Floating spherical energy spheres"),
            ShopItem("k3", "Knight Helm Tokens", ShopCategory.TOKEN_SKINS, 6000, 60, false, false, "🛡️", "Medieval warrior armor pawns"),

            ShopItem("f1", "Gold Dragon Frame", ShopCategory.PROFILE_FRAMES, 0, 0, true, true, "🐉", "Legendary golden dragon avatar border"),
            ShopItem("f2", "Neon Hex Frame", ShopCategory.PROFILE_FRAMES, 2500, 25, false, false, "✨", "Pulsing high-tech cyber avatar ring"),
            ShopItem("f3", "Crown Master Frame", ShopCategory.PROFILE_FRAMES, 9000, 100, false, false, "💎", "Top 100 champion grand frame"),

            ShopItem("c1", "Pouch of Coins (10k)", ShopCategory.COIN_PACKS, 0, 50, false, false, "🪙", "+10,000 Gold Coins"),
            ShopItem("c2", "Chest of Coins (50k)", ShopCategory.COIN_PACKS, 0, 200, false, false, "💰", "+50,000 Gold Coins"),
            ShopItem("c3", "Mountain of Coins (150k)", ShopCategory.COIN_PACKS, 0, 500, false, false, "🏦", "+150,000 Gold Coins")
        )

        // Achievements
        _achievements.value = listOf(
            AchievementItem("a1", "First Victory", "Win your first Ludo game", "🏆", 1, 1, 1000, 200, true),
            AchievementItem("a2", "Win 5 Games", "Achieve 5 match victories", "🔥", 5, 5, 2500, 450, true),
            AchievementItem("a3", "Win 10 Games", "Dominate with 10 total victories", "🔥🔥", 10, 10, 5000, 1000, false),
            AchievementItem("a4", "Centurion Winner", "Win 100 Ludo matches", "👑", 64, 100, 25000, 5000, false),
            AchievementItem("a5", "Token Hunter", "Capture 50 opponent tokens", "⚔️", 50, 50, 3000, 600, true),
            AchievementItem("a6", "Master of Sixes", "Roll 100 natural 6s", "🎲", 100, 100, 4000, 800, false),
            AchievementItem("a7", "Ludo Grandmaster", "Reach Player Level 20", "🏅", 12, 20, 15000, 3000, false)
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
            NotificationItem("n2", "Daily Reward Ready", "Day 4 rewards are waiting for you! Claim +1,200 Coins & 25 Gems.", "1h ago", "REWARD"),
            NotificationItem("n3", "Tournament Alert", "Daily Blitz Cup starts in 10 minutes. Check your bracket!", "2h ago", "TOURNAMENT"),
            NotificationItem("n4", "System Notice", "Welcome to FSL LUDO v1.0! Play, Compete & Win!", "1d ago", "SYSTEM", true)
        )

        // Leaderboard
        _leaderboard.value = listOf(
            LeaderboardEntry(1, "u1", "Faisal_LudoKing", 1, 35, 420, 12500, "🇧🇩"),
            LeaderboardEntry(2, "u2", "Zubair_Master", 5, 31, 380, 11200, "🇧🇩"),
            LeaderboardEntry(3, "u3", "QueenOfDice", 3, 28, 340, 9800, "🇺🇸"),
            LeaderboardEntry(4, "u4", "Alex_ProGamer", 4, 25, 310, 8900, "🇬🇧"),
            LeaderboardEntry(5, "u5", "Tanvir_King", 2, 22, 275, 7600, "🇧🇩"),
            LeaderboardEntry(6, "u6", "LudoPro_77 (You)", 1, 12, 180, 5200, "🇧🇩"),
            LeaderboardEntry(7, "u7", "Sultana_Dice", 2, 11, 160, 4800, "🇧🇩"),
            LeaderboardEntry(8, "u8", "CyberKnight", 3, 10, 145, 4100, "🇯🇵")
        )
    }

    private fun mapEntityToProfile(e: UserProfileEntity): UserProfile {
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
            equippedTokenSkin = e.equippedTokenSkin,
            equippedFrame = e.equippedFrame,
            country = e.country,
            isGuest = e.isGuest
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
                    isGuest = updated.isGuest
                )
            )
        }
    }

    fun recordMatchResult(
        won: Boolean,
        coinsEarned: Int,
        xpEarned: Int,
        capturesCount: Int,
        mode: String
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
}
