package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MatchRecordEntity
import com.example.data.repository.GameRepository
import com.example.engine.LudoEngine
import com.example.firebase.FirebaseConfigState
import com.example.firebase.FirebaseConfigStatus
import com.example.model.AdminActionResult
import com.example.model.GuestModeConfig
import com.example.model.GuestRestrictedFeature
import com.example.model.ManualPaymentMethod
import com.example.model.Player
import com.example.model.PlayerColor
import com.example.model.PremiumCategory
import com.example.model.PremiumPackage
import com.example.model.ShopCategory
import com.example.model.ShopItem
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GuestModeAndFirebaseTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        FirebaseConfigStatus.resetCacheForTests()
        context.getSharedPreferences("fsl_ludo_extras", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    // 1. Firebase config available -> Available & Google Sign-In ready
    @Test
    fun firebaseConfigAvailable_reportsReady() {
        val options = FirebaseOptions.Builder()
            .setApplicationId("1:1234567890:android:abcdef1234567890")
            .setApiKey("real-test-key-value-123")
            .setProjectId("fsl-ludo-prod")
            .build()

        val state = FirebaseConfigStatus.evaluate(
            readStringRes = { key ->
                when (key) {
                    "google_app_id" -> "1:1234567890:android:abcdef1234567890"
                    "google_api_key" -> "real-test-key-value-123"
                    "project_id" -> "fsl-ludo-prod"
                    "default_web_client_id" -> "1234567890-abc.apps.googleusercontent.com"
                    else -> null
                }
            },
            isAppAlreadyInitialized = { true },
            initializeDefaultApp = { null },
            readActiveOptions = { options }
        )

        assertTrue(state is FirebaseConfigState.Available)
        assertTrue(state.isAvailable)
        assertTrue(state.isGoogleSignInReady)
    }

    // 2. Firebase config missing -> MissingConfig without throwing + Guest Mode usable
    @Test
    fun firebaseConfigMissing_returnsMissingConfig_andGuestModeWorks() {
        val state = FirebaseConfigStatus.evaluate(
            readStringRes = { null },
            isAppAlreadyInitialized = { false },
            initializeDefaultApp = { null },
            readActiveOptions = { null }
        )

        assertTrue(state is FirebaseConfigState.MissingConfig)
        assertFalse(state.isAvailable)
        assertFalse(state.isGoogleSignInReady)

        val repo = GameRepository(context)
        repo.enterGuestMode()
        assertTrue(repo.isGuestMode.value)
        assertTrue(repo.userProfile.value.isGuest)
        assertTrue(repo.isBoardUnlocked("Classic Royal Wood", "Classic"))
    }

    // 3. Firebase config invalid -> InvalidConfig without throwing + Guest Mode usable
    @Test
    fun firebaseConfigInvalid_returnsInvalidConfig_withoutCrash() {
        val placeholderState = FirebaseConfigStatus.evaluate(
            readStringRes = { key ->
                when (key) {
                    "google_app_id" -> "1:000:android:placeholder"
                    "google_api_key" -> "YOUR_API_KEY"
                    "project_id" -> "remixed-project-id"
                    else -> null
                }
            },
            isAppAlreadyInitialized = { false },
            initializeDefaultApp = { null },
            readActiveOptions = { null }
        )
        assertTrue(placeholderState is FirebaseConfigState.InvalidConfig)
        assertFalse(placeholderState.isAvailable)

        val malformedAppIdState = FirebaseConfigStatus.evaluate(
            readStringRes = { key ->
                when (key) {
                    "google_app_id" -> "not-a-valid-app-id"
                    "google_api_key" -> "AIzaSyValidLookingKey"
                    "project_id" -> "my-ludo-project"
                    else -> null
                }
            },
            isAppAlreadyInitialized = { false },
            initializeDefaultApp = { null },
            readActiveOptions = { null }
        )
        assertTrue(malformedAppIdState is FirebaseConfigState.InvalidConfig)
    }

    // 4. Offline Guest Mode -> local game engine, history cap (default 10), AI Coach daily limit (default 3)
    @Test
    fun guestModeOffline_supportsLocalGameplayHistoryCapAndAiQuota() {
        val repo = GameRepository(context)
        repo.enterGuestMode()

        // Local game engine initializes & rolls dice without network/Firebase
        val guestPlayer = Player(id = "p1", name = "Guest_Player", color = PlayerColor.RED)
        assertEquals(4, guestPlayer.tokens.size)
        assertEquals(setOf(0, 1, 2, 3), LudoEngine.getMovableTokenIds(guestPlayer, 6))
        assertTrue(LudoEngine.rollFairSecureDice() in 1..6)

        // Local history cap defaults to 10 for guests
        val fakeMatches = (1..15).map { idx ->
            MatchRecordEntity(
                id = idx.toLong(),
                mode = "VS AI",
                rank = if (idx % 2 == 0) 1 else 2,
                coinsEarned = 100 * idx,
                xpEarned = 50,
                tokensCaptured = idx % 4,
                timestamp = 1_700_000_000_000L + idx * 1000L
            )
        }
        assertEquals(GuestModeConfig.DEFAULT_LOCAL_HISTORY_LIMIT, repo.getVisibleMatchHistory(fakeMatches).size)

        // AI Coach daily quota defaults to 3/day and is strictly enforced
        assertEquals(3, repo.guestAiQuotaRemaining())
        assertTrue(repo.consumeGuestAiQuota().first)
        assertTrue(repo.consumeGuestAiQuota().first)
        assertTrue(repo.consumeGuestAiQuota().first)
        assertEquals(0, repo.guestAiQuotaRemaining())
        val blocked = repo.consumeGuestAiQuota()
        assertFalse(blocked.first)
        assertTrue(blocked.second!!.contains("limit", ignoreCase = true))

        // Configurable limit override works
        repo.updateGuestModeConfig(GuestModeConfig(aiCoachDailyLimit = 5, localHistoryLimit = 4))
        assertEquals(4, repo.getVisibleMatchHistory(fakeMatches).size)
        assertEquals(2, repo.guestAiQuotaRemaining()) // 5 limit - 3 already used today
    }

    // 5. Guest attempting premium features (premium boards, shop buy, online, leaderboard) -> blocked
    @Test
    fun guestMode_blocksPremiumBoardAndCloudFeatures() {
        val repo = GameRepository(context)
        repo.enterGuestMode()

        // Restricted feature matrix
        assertFalse(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.ONLINE_MULTIPLAYER))
        assertFalse(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.GLOBAL_LEADERBOARD))
        assertFalse(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.PAYMENTS_BKASH))
        assertFalse(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.PREMIUM_BOARDS))
        assertFalse(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.CLOUD_SYNC))
        assertFalse(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.CLOUD_HISTORY))

        // Basic board stays allowed
        assertTrue(repo.isBoardUnlocked("Classic Royal Wood", "Classic"))

        // Premium board stays locked and unlock/equip blocked
        val boardBefore = repo.userProfile.value.equippedBoardTheme
        assertTrue(GuestModeConfig.isBasicFreeBoard(boardBefore))
        assertFalse(repo.isBoardUnlocked("Cyber Neon Arena", "Cyber Neon Theme"))
        assertFalse(repo.unlockAndEquipBoard("Cyber Neon Arena", "Cyber Neon Theme", 5000, 50))
        val coinsBefore = repo.userProfile.value.coins
        repo.equipBoardByName("Cyber Neon Arena")
        assertEquals(boardBefore, repo.userProfile.value.equippedBoardTheme)
        assertEquals(coinsBefore, repo.userProfile.value.coins)

        // Shop buy blocked for guests
        val item = ShopItem(
            id = "test_board",
            name = "Volcanic Dragon",
            category = ShopCategory.BOARD_THEMES,
            priceCoins = 100,
            priceGems = 0,
            isUnlocked = false,
            previewIcon = "FIRE",
            description = "Premium"
        )
        assertFalse(repo.buyShopItem(item))
    }

    // 6. Guest attempting bKash / manual BDT payment -> blocked with 0 orders created
    @Test
    fun guestMode_blocksBkashPaymentAndCreatesNoOrders() {
        val repo = GameRepository(context)
        repo.enterGuestMode()

        val pkg = PremiumPackage(
            id = "vip_test",
            title = "VIP Pass",
            category = PremiumCategory.PAID_PLANS,
            priceBdt = 199,
            rewardCoins = 10000,
            rewardGems = 50,
            icon = "VIP",
            description = "Test VIP"
        )
        val result = repo.submitManualBdtPaymentOrderValidated(
            pkg = pkg,
            paymentMethod = ManualPaymentMethod.BKASH,
            senderNumber = "01712345678",
            trxId = "ABCD1234"
        )
        assertTrue(result is AdminActionResult.Unauthorized)
        assertEquals(0, repo.paymentOrders.value.size)

        var threwSecurityException = false
        try {
            repo.submitBkashPaymentOrder(pkg, "01712345678", "ABCD1234")
        } catch (_: SecurityException) {
            threwSecurityException = true
        }
        assertTrue(threwSecurityException)
        assertEquals(0, repo.paymentOrders.value.size)
    }

    // 7. Guest upgrading to Google account -> preserves eligible local data & prevents duplicate migration
    @Test
    fun guestUpgradeMigration_preservesLocalPrefsAndPreventsDuplicates() {
        val prefs = context.getSharedPreferences("fsl_ludo_extras", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("app_language", "BENGALI")
            .putBoolean("sound_enabled", false)
            .putBoolean("vibration_enabled", true)
            .apply()

        val repo = GameRepository(context)
        repo.enterGuestMode()

        val localMatches = listOf(
            MatchRecordEntity(id = 1L, mode = "VS AI", rank = 1, coinsEarned = 500, xpEarned = 100, tokensCaptured = 2, timestamp = 1_700_000_001_000L),
            MatchRecordEntity(id = 2L, mode = "VS AI", rank = 1, coinsEarned = 500, xpEarned = 100, tokensCaptured = 2, timestamp = 1_700_000_001_500L), // duplicate bucket
            MatchRecordEntity(id = 3L, mode = "Pass & Play", rank = 2, coinsEarned = 200, xpEarned = 60, tokensCaptured = 1, timestamp = 1_700_000_050_000L)
        )

        val firstMigration = repo.migrateGuestDataForUid(
            uid = "google_uid_123",
            localMatches = localMatches,
            cloudProfileExisted = true
        )
        assertTrue(firstMigration.migrated)
        assertFalse(firstMigration.alreadyMigrated)
        assertTrue(firstMigration.cloudProfileExisted)
        assertTrue(firstMigration.preservedLocalSettings)
        assertEquals(2, firstMigration.migratedMatchCount) // 3rd is unique, 2nd deduped with 1st

        // Local settings remain preserved
        assertEquals("BENGALI", prefs.getString("app_language", null))
        assertFalse(prefs.getBoolean("sound_enabled", true))
        assertTrue(prefs.getBoolean("vibration_enabled", false))

        // Repeat migration for same uid is safely skipped
        val secondMigration = repo.migrateGuestDataForUid(
            uid = "google_uid_123",
            localMatches = localMatches,
            cloudProfileExisted = true
        )
        assertFalse(secondMigration.migrated)
        assertTrue(secondMigration.alreadyMigrated)
    }

    // 8. Existing authenticated user returning -> guest mode cleared and features unlocked
    @Test
    fun returningAuthenticatedUser_exitsGuestModeAndRestoresAccess() {
        val repo = GameRepository(context)
        repo.enterGuestMode()
        assertTrue(repo.isGuestMode.value)

        repo.exitGuestMode()
        assertFalse(repo.isGuestMode.value)
        assertTrue(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.ONLINE_MULTIPLAYER))
        assertTrue(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.GLOBAL_LEADERBOARD))
        assertTrue(repo.isFeatureAllowedForCurrentSession(GuestRestrictedFeature.CLOUD_SYNC))
    }
}
