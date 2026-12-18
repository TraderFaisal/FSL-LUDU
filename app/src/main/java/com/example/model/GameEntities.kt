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
    val equippedDiceColor: String = "Classic Ivory",
    val equippedDiceAnim: String = "3D Spin",
    val equippedVictoryEffect: String = "Classic Confetti",
    val equippedTokenSkin: String = "Royal Crown",
    val equippedFrame: String = "Gold Dragon",
    val country: String = "BD Bangladesh",
    val isGuest: Boolean = false,
    val isVip: Boolean = false,
    val vipDaysRemaining: Int = 0
)

enum class DiceColorStyle(
    val id: String,
    val title: String,
    val description: String,
    val topHex: Long,
    val midHex: Long,
    val bottomHex: Long,
    val pipHex: Long,
    val borderHex: Long,
    val priceCoins: Int,
    val priceGems: Int,
    val priceBdt: Int
) {
    CLASSIC_IVORY(
        "dc_ivory", "Classic Ivory", "Crisp pearl-white dice with deep obsidian pips & steel rim",
        0xFFFFFFFF, 0xFFF1F5F9, 0xFFD5DCE6, 0xFF0F172A, 0xFF64748B,
        0, 0, 0
    ),
    CRIMSON_RUBY(
        "dc_ruby", "Crimson Ruby", "Deep ruby jewel surface with gilded champagne pips",
        0xFFFB7185, 0xFFE11D48, 0xFF881337, 0xFFFEF08A, 0xFFFDA4AF,
        2000, 20, 39
    ),
    CYBER_CYAN(
        "dc_cyan", "Cyber Cyan", "Obsidian carbon core lit by electric cyan lasers",
        0xFF0F172A, 0xFF1E293B, 0xFF020617, 0xFF38BDF8, 0xFF22D3EE,
        2800, 30, 49
    ),
    EMERALD_JADE(
        "dc_jade", "Emerald Jade", "Imperial green jade stone with luminous pearl dots",
        0xFF34D399, 0xFF059669, 0xFF064E3B, 0xFFECFDF5, 0xFF6EE7B7,
        3200, 35, 59
    ),
    ROYAL_GOLD(
        "dc_gold", "Royal 24K Gold", "Solid bullion gold cube with sapphire pips",
        0xFFFDE68A, 0xFFF59E0B, 0xFFB45309, 0xFF1E3A8A, 0xFFFEF9C3,
        4500, 50, 79
    ),
    OBSIDIAN_NEON(
        "dc_obsidian", "Obsidian Neon", "Stealth matte black accented with hyper magenta pips",
        0xFF18181B, 0xFF09090B, 0xFF000000, 0xFFF472B6, 0xFFEC4899,
        5000, 55, 89
    ),
    GALAXY_VIOLET(
        "dc_violet", "Galaxy Violet", "Cosmic nebula crystal with glowing plasma pips",
        0xFFC084FC, 0xFF7C3AED, 0xFF3B0764, 0xFFE0F2FE, 0xFFD8B4FE,
        6000, 65, 99
    ),
    SUNSET_EMBER(
        "dc_ember", "Sunset Ember", "Molten amber-orange alloy with blazing white pips",
        0xFFFDBA74, 0xFFEA580C, 0xFF7C2D12, 0xFFFFFFFF, 0xFFFED7AA,
        6500, 70, 109
    );

    companion object {
        fun resolve(nameOrId: String): DiceColorStyle {
            return entries.firstOrNull {
                it.title.equals(nameOrId, ignoreCase = true) ||
                    it.id.equals(nameOrId, ignoreCase = true) ||
                    it.name.equals(nameOrId, ignoreCase = true)
            } ?: CLASSIC_IVORY
        }
    }
}

enum class DiceAnimStyle(
    val id: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
    val priceGems: Int,
    val priceBdt: Int
) {
    SPIN_3D("da_spin", "3D Spin", "Smooth orbital 360 rotation with pulse scale", 0, 0, 0),
    ELASTIC_BOUNCE("da_bounce", "Elastic Bounce", "Spring-loaded high bounce & squash landing", 2500, 25, 45),
    HYPER_WARP("da_warp", "Hyper Warp", "Rapid horizontal 3D flip with neon burst", 4000, 45, 69),
    VORTEX_TWIST("da_vortex", "Vortex Twist", "Dual-axis twist + floating orbital aura", 5500, 60, 89),
    PULSE_SLAM("da_slam", "Thunder Slam", "Dramatic windup pop followed by impact slam", 7000, 80, 119);

    companion object {
        fun resolve(nameOrId: String): DiceAnimStyle {
            return entries.firstOrNull {
                it.title.equals(nameOrId, ignoreCase = true) ||
                    it.id.equals(nameOrId, ignoreCase = true) ||
                    it.name.equals(nameOrId, ignoreCase = true)
            } ?: SPIN_3D
        }
    }
}

enum class VictoryEffectStyle(
    val id: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
    val priceGems: Int,
    val priceBdt: Int
) {
    CLASSIC_CONFETTI("vf_confetti", "Classic Confetti", "Colorful arcade ribbons raining down", 0, 0, 0),
    GOLD_SHOWER("vf_gold", "Golden Coin Shower", "24K gold coins & starburst particles", 3500, 35, 59),
    CYBER_PULSE("vf_cyber", "Cyber Laser Storm", "Electric cyan & magenta neon geometry", 5000, 55, 89),
    ROYAL_FIREWORKS("vf_royal", "Royal Fireworks", "Triple-burst celebratory rings & embers", 7500, 85, 119);

    companion object {
        fun resolve(nameOrId: String): VictoryEffectStyle {
            return entries.firstOrNull {
                it.title.equals(nameOrId, ignoreCase = true) ||
                    it.id.equals(nameOrId, ignoreCase = true) ||
                    it.name.equals(nameOrId, ignoreCase = true)
            } ?: CLASSIC_CONFETTI
        }
    }
}

enum class PaymentOrderStatus(val displayName: String, val badgeColorHex: Long) {
    PENDING("PENDING", 0xFFF59E0B),
    APPROVED("APPROVED", 0xFF10B981),
    REJECTED("REJECTED", 0xFFEF4444)
}

enum class ManualPaymentMethod(val title: String, val badge: String, val accentHex: Long) {
    BKASH("bKash", "bK", 0xFFE2136E),
    NAGAD("Nagad", "NG", 0xFFF97316),
    ROCKET("Rocket", "RK", 0xFF8B5CF6)
}

enum class PremiumCategory(val title: String, val icon: String) {
    PAID_PLANS("Paid Plans", "VIP"),
    COIN_BUNDLES("Coin Bundles", "COIN"),
    GEM_POUCHES("Gems Store", "GEM"),
    POWER_UPS("Power-Ups", "BOLT"),
    VIP_PASSES("VIP Passes", "VIP"),
    SPECIAL_BUNDLES("Combo Bundles", "GIFT"),
    PREMIUM_SKINS("Skins & Dice FX", "FX")
}

data class PremiumPackage(
    val id: String,
    val title: String,
    val category: PremiumCategory,
    val priceBdt: Int,
    val rewardCoins: Int = 0,
    val rewardGems: Int = 0,
    val rewardItemName: String? = null,
    val rewardItemCategory: ShopCategory? = null,
    val icon: String,
    val description: String,
    val tag: String? = null, // "POPULAR", "BEST VALUE", "VIP", "PAID PLAN"
    val isVipPass: Boolean = false,
    val vipDays: Int = 0,
    val rewardPowerUpsCount: Int = 0,
    val unlockAllItems: Boolean = false
)

data class PaymentOrder(
    val id: String,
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
    val status: PaymentOrderStatus = PaymentOrderStatus.PENDING,
    val rejectionReason: String? = null,
    val adminNote: String? = null
)

data class AdminConfig(
    val bkashNumber: String = "01876543210",
    val bkashAccountType: String = "Personal (Send Money)",
    val nagadNumber: String = "01712345678",
    val rocketNumber: String = "019123456789",
    val paidPlansEnabled: Boolean = true,
    val manualPaymentBdtEnabled: Boolean = true,
    val isAutoApprove: Boolean = false,
    val noticeMessage: String = "Paid Plans & BDT Manual Payment (bKash / Nagad / Rocket) is ON! Orders processed in 2-5 mins.",
    val coinBonusMultiplier: Float = 1.0f,
    val gemBonusMultiplier: Float = 1.0f,
    val isAdminPasscodeConfigured: Boolean = false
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
    val country: String = "BD"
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
    val description: String,
    val priceBdt: Int = 0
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

enum class MissionPeriod(val label: String) {
    DAILY("Daily Quest"),
    WEEKLY("Weekly Challenge")
}

data class MissionItem(
    val id: String,
    val title: String,
    val description: String,
    val icon: String,
    val period: MissionPeriod,
    val currentProgress: Int,
    val targetProgress: Int,
    val rewardCoins: Int,
    val rewardGems: Int = 0,
    val rewardPowerUp: PowerUpType? = null,
    val isClaimed: Boolean = false
) {
    val isCompleted: Boolean get() = currentProgress >= targetProgress
}

data class PowerUpInventory(
    val rerolls: Int = 3,
    val shields: Int = 2,
    val doubleSteps: Int = 2
) {
    fun countFor(type: PowerUpType): Int = when (type) {
        PowerUpType.REROLL -> rerolls
        PowerUpType.SHIELD -> shields
        PowerUpType.DOUBLE_STEP -> doubleSteps
    }
}

data class SpinSlice(
    val id: String,
    val label: String,
    val icon: String,
    val colorHex: Long,
    val coins: Int = 0,
    val gems: Int = 0,
    val powerUp: PowerUpType? = null
)

enum class ProductAvailability(val label: String) {
    ACTIVE("Available"),
    INACTIVE("Disabled"),
    OUT_OF_STOCK("Out of Stock"),
    ARCHIVED("Archived");

    companion object {
        fun fromString(raw: String?): ProductAvailability =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

data class StoreProduct(
    val id: String,
    val name: String,
    val description: String,
    val category: String, // PremiumCategory or ShopCategory name
    val priceCoins: Int = 0,
    val priceGems: Int = 0,
    val basePriceBdt: Int = 0,
    val currentPrice: Int = 0,
    val salePrice: Int? = null,
    val discountPercent: Int = 0,
    val discountStartMs: Long = 0L,
    val discountEndMs: Long = 0L,
    val minAllowedPrice: Int = 0,
    val maxAllowedPrice: Int = 50000,
    val currency: String = "BDT",
    val isActive: Boolean = true,
    val availability: ProductAvailability = ProductAvailability.ACTIVE,
    val displayOrder: Int = 0,
    val stockCount: Int = -1, // -1 = unlimited digital stock
    val imageUrl: String = "",
    val iconKey: String = "GIFT",
    val rewardCoins: Int = 0,
    val rewardGems: Int = 0,
    val rewardPowerUpsCount: Int = 0,
    val vipDays: Int = 0,
    val unlockAllItems: Boolean = false,
    val linkedShopItemId: String? = null,
    val linkedPackageId: String? = null,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun hasActiveSale(nowMs: Long = System.currentTimeMillis()): Boolean {
        val sale = salePrice ?: return false
        if (sale <= 0 || sale >= currentPrice) return false
        val startOk = discountStartMs <= 0L || nowMs >= discountStartMs
        val endOk = discountEndMs <= 0L || nowMs <= discountEndMs
        return startOk && endOk
    }

    fun effectivePriceBdt(nowMs: Long = System.currentTimeMillis()): Int {
        if (!isActive || availability != ProductAvailability.ACTIVE) return currentPrice
        return if (hasActiveSale(nowMs)) (salePrice ?: currentPrice) else currentPrice
    }
}

data class ProductPriceHistoryRecord(
    val id: String,
    val productId: String,
    val productName: String,
    val previousPrice: Int,
    val newPrice: Int,
    val previousSalePrice: Int? = null,
    val newSalePrice: Int? = null,
    val changedByUid: String,
    val reason: String,
    val timestampMs: Long = System.currentTimeMillis()
)

enum class MonetagPlacement(val title: String, val description: String) {
    HOME("Home Screen Banner", "Non-intrusive banner below Home dashboard controls"),
    LOBBY("Lobby / Pre-Match", "Shown while waiting in Multiplayer Lobby before match start"),
    STORE("Store Offer Card", "Promoted offer strip in Store BDT tab"),
    MATCH_RESULT("Post-Match Result", "Shown strictly after match ends on Podium Result screen"),
    REWARD("Rewarded Direct Link", "User-initiated bonus reward link")
}

data class AdSettingRecord(
    val id: String,
    val provider: String = "MONETAG",
    val placement: MonetagPlacement,
    val enabled: Boolean = false,
    val zoneId: String = "",
    val directLinkUrl: String = "",
    val cooldownSeconds: Int = 120,
    val maxPerSession: Int = 4,
    val testMode: Boolean = false,
    val status: String = "INACTIVE", // ACTIVE, INACTIVE, CONFIG_MISSING, ERROR
    val sessionImpressions: Int = 0,
    val sessionClicks: Int = 0,
    val sessionErrors: Int = 0,
    val lastError: String = "",
    val updatedByUid: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class OwnerActionAuditRecord(
    val id: String,
    val ownerUid: String,
    val ownerEmail: String,
    val action: String,
    val targetType: String, // ROOM, DICE, COLOR, WINNER, STORE, PRICE, MONETAG, APP
    val targetId: String,
    val roomId: String? = null,
    val details: String,
    val timestampMs: Long = System.currentTimeMillis()
)

