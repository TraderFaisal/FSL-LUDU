package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.localization.LocalAppStrings
import com.example.model.*
import com.example.ui.components.AdminAuthDialog
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.MonetagAdSlotBanner
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorCrownIcon
import com.example.ui.components.VectorGemIcon
import com.example.ui.components.VectorShadowTornadoIcon
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

private val BkashPink = Color(0xFFE2136E)
private val BkashGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFE2136E), Color(0xFFB00D53))
)

enum class ShopMainTab(val title: String, val icon: String) {
    BKASH_STORE("Paid Plans & BDT", "VIP"),
    COSMETICS("All Items & Skins", "FX"),
    MY_ORDERS("My Orders", "HISTORY")
}

@Composable
fun ShopScreen(
    shopItems: List<ShopItem>,
    premiumPackages: List<PremiumPackage>,
    paymentOrders: List<PaymentOrder>,
    adminConfig: AdminConfig,
    userProfile: UserProfile,
    isStaffUser: Boolean = false,
    adminAuthStatus: AdminAuthStatus = AdminAuthStatus(),
    onClaimAdminPasscode: (String) -> AdminActionResult<String> = { AdminActionResult.Rejected("Unavailable") },
    onAuthenticateAdmin: (String) -> AdminActionResult<String> = { AdminActionResult.Unauthorized("Unavailable") },
    initialMainTab: ShopMainTab = ShopMainTab.BKASH_STORE,
    initialPremiumCategory: PremiumCategory? = null,
    monetagConfig: AdSettingRecord? = null,
    onMonetagTriggered: (MonetagPlacement, Boolean, String?) -> Unit = { _, _, _ -> },
    onBuyOrEquip: (ShopItem) -> Unit,
    onCreatePackageForItem: (ShopItem) -> PremiumPackage = { item ->
        PremiumPackage(
            id = "direct_${item.id}",
            title = item.name,
            category = PremiumCategory.PREMIUM_SKINS,
            priceBdt = if (item.priceBdt > 0) item.priceBdt else 49,
            rewardItemName = if (item.category != ShopCategory.COIN_PACKS) item.name else null,
            rewardItemCategory = item.category,
            icon = item.previewIcon,
            description = item.description,
            tag = "BDT DIRECT"
        )
    },
    onSubmitBkashOrder: (PremiumPackage, String, String) -> Unit,
    onSubmitManualBdtOrder: (PremiumPackage, ManualPaymentMethod, String, String) -> Unit = { pkg, _, num, trx ->
        onSubmitBkashOrder(pkg, num, trx)
    },
    onSubmitManualBdtOrderValidated: ((PremiumPackage, ManualPaymentMethod, String, String) -> AdminActionResult<PaymentOrder>)? = null,
    onNavigateToAdmin: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var mainTab by remember { mutableStateOf(initialMainTab) }
    var selectedCosmeticCategory by remember { mutableStateOf(ShopCategory.BOARD_THEMES) }
    var selectedPremiumCategory by remember { mutableStateOf(initialPremiumCategory) }
    var selectedPackageForCheckout by remember { mutableStateOf<PremiumPackage?>(null) }
    var showAdminAuthDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("shop_screen")
    ) {
        // High Density Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                        .clickable {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onBack()
                        }
                        .testTag("shop_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = strings.shop,
                        color = TextWhite,
                        fontSize = 18.sp,
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (adminConfig.paidPlansEnabled) "Paid Plans ON • All BDT Store" else "Manual BDT & Skins",
                        color = if (adminConfig.paidPlansEnabled) AccentEmerald else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Balances & Admin entry point
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (isStaffUser) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(BkashPink.copy(alpha = 0.2f))
                            .border(1.dp, BkashPink.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                            .clickable {
                                if (adminAuthStatus.isAuthenticated) {
                                    onNavigateToAdmin()
                                } else {
                                    showAdminAuthDialog = true
                                }
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("shop_admin_panel_btn")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            VectorCrownIcon(size = 12.dp, tint = BkashPink)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(text = "Admin", color = BkashPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorCoinIcon(size = 12.dp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(text = "${userProfile.coins}", color = CoinGold, fontSize = 11.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorGemIcon(size = 12.dp)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(text = "${userProfile.gems}", color = GemCyan, fontSize = 11.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Shop Notice Banner (from Admin)
        if (adminConfig.noticeMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A))
                    .border(1.dp, BkashPink.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = null,
                        tint = BkashPink,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = adminConfig.noticeMessage,
                        color = TextWhite,
                        fontSize = 11.sp,
                        maxLines = 2
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Main Navigation Segmented Control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ShopMainTab.entries.forEach { tab ->
                val isSelected = mainTab == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) BkashPink else Color.Transparent)
                        .clickable {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            mainTab = tab
                        }
                        .padding(vertical = 8.dp)
                        .testTag("shop_tab_${tab.name.lowercase()}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedSemanticIcon(
                            iconKey = tab.icon,
                            tint = if (isSelected) Color.White else TextMuted,
                            size = 13.dp,
                            animated = isSelected
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = tab.title,
                            color = if (isSelected) Color.White else TextMuted,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Main Tab Content
        when (mainTab) {
            ShopMainTab.BKASH_STORE -> {
                BkashStoreView(
                    packages = premiumPackages,
                    adminConfig = adminConfig,
                    userProfile = userProfile,
                    selectedCategory = selectedPremiumCategory,
                    monetagConfig = monetagConfig,
                    onMonetagTriggered = onMonetagTriggered,
                    onSelectCategory = { selectedPremiumCategory = it },
                    onSelectPackage = { pkg ->
                        if (!adminConfig.manualPaymentBdtEnabled) {
                            Toast.makeText(context, "Manual BDT payments are currently paused by Admin.", Toast.LENGTH_SHORT).show()
                        } else {
                            selectedPackageForCheckout = pkg
                        }
                    }
                )
            }
            ShopMainTab.COSMETICS -> {
                CosmeticsStoreView(
                    shopItems = shopItems,
                    adminConfig = adminConfig,
                    selectedCategory = selectedCosmeticCategory,
                    onSelectCategory = { selectedCosmeticCategory = it },
                    onBuyOrEquip = onBuyOrEquip,
                    onBuyWithBdt = { item ->
                        if (!adminConfig.manualPaymentBdtEnabled) {
                            Toast.makeText(context, "Manual BDT payments are currently paused by Admin.", Toast.LENGTH_SHORT).show()
                        } else {
                            selectedPackageForCheckout = onCreatePackageForItem(item)
                        }
                    }
                )
            }
            ShopMainTab.MY_ORDERS -> {
                MyOrdersView(
                    orders = paymentOrders.filter { it.userId == userProfile.id || it.userId == "user_master" },
                    onCopyTrxId = { trx ->
                        clipboardManager.setText(AnnotatedString(trx))
                        Toast.makeText(context, "Copied TrxID: $trx", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    // Manual BDT Payment Checkout Dialog (bKash / Nagad / Rocket)
    if (selectedPackageForCheckout != null) {
        ManualBdtPaymentDialog(
            pkg = selectedPackageForCheckout!!,
            adminConfig = adminConfig,
            onDismiss = {
                focusManager.clearFocus()
                keyboardController?.hide()
                selectedPackageForCheckout = null
            },
            onSubmitOrder = { method, senderNum, trxId ->
                focusManager.clearFocus()
                keyboardController?.hide()
                val targetPkg = selectedPackageForCheckout!!
                if (onSubmitManualBdtOrderValidated != null) {
                    when (val res = onSubmitManualBdtOrderValidated.invoke(targetPkg, method, senderNum, trxId)) {
                        is AdminActionResult.Success -> {
                            selectedPackageForCheckout = null
                            mainTab = ShopMainTab.MY_ORDERS
                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                        }
                        is AdminActionResult.Rejected -> {
                            Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                        }
                        is AdminActionResult.Unauthorized -> {
                            Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                        }
                        is AdminActionResult.RateLimited -> {
                            Toast.makeText(context, res.reason, Toast.LENGTH_LONG).show()
                        }
                    }
                } else {
                    onSubmitManualBdtOrder(targetPkg, method, senderNum, trxId)
                    selectedPackageForCheckout = null
                    mainTab = ShopMainTab.MY_ORDERS
                    Toast.makeText(
                        context,
                        "${method.title} Order Submitted! Tracking in My Orders.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    if (showAdminAuthDialog) {
        AdminAuthDialog(
            authStatus = adminAuthStatus,
            onClaimPasscode = onClaimAdminPasscode,
            onAuthenticate = onAuthenticateAdmin,
            onAuthenticated = {
                showAdminAuthDialog = false
                onNavigateToAdmin()
            },
            onDismiss = { showAdminAuthDialog = false }
        )
    }
}

@Composable
private fun BkashStoreView(
    packages: List<PremiumPackage>,
    adminConfig: AdminConfig,
    userProfile: UserProfile,
    selectedCategory: PremiumCategory?,
    monetagConfig: AdSettingRecord? = null,
    onMonetagTriggered: (MonetagPlacement, Boolean, String?) -> Unit = { _, _, _ -> },
    onSelectCategory: (PremiumCategory?) -> Unit,
    onSelectPackage: (PremiumPackage) -> Unit
) {
    val visiblePackages = packages.filter { pkg ->
        val isPlan = pkg.category == PremiumCategory.PAID_PLANS || pkg.category == PremiumCategory.VIP_PASSES
        val catOk = selectedCategory == null || pkg.category == selectedCategory ||
            (selectedCategory == PremiumCategory.PAID_PLANS && pkg.category == PremiumCategory.VIP_PASSES)
        catOk && (adminConfig.paidPlansEnabled || !isPlan)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (monetagConfig != null) {
            MonetagAdSlotBanner(
                config = monetagConfig,
                onTriggered = onMonetagTriggered,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        // Paid Plan & Multi-Wallet Official Gateway Banner
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BkashGradient)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedSemanticIcon(iconKey = "BD", tint = Color.White, size = 18.dp, animated = false)
                        Spacer(modifier = Modifier.width(6.dp))
                        if (userProfile.isVip) {
                            VectorCrownIcon(size = 14.dp, tint = CoinGold)
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (userProfile.isVip) "VIP PAID PLAN ACTIVE (${userProfile.vipDaysRemaining}D)"
                            else if (adminConfig.paidPlansEnabled) "PAID PLANS ON • BUY WITH BDT (৳)"
                            else "BDT MANUAL PAYMENT GATEWAY",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontFamily = TitleFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "bKash: ${adminConfig.bkashNumber} • Nagad: ${adminConfig.nagadNumber}",
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 10.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.25f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (adminConfig.manualPaymentBdtEnabled) "BDT LIVE" else "PAUSED",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Category Filter Chips (Scrollable so ALL categories fit neatly)
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            val cats = buildList {
                add(null to ("All" to "STAR"))
                if (adminConfig.paidPlansEnabled) {
                    add(PremiumCategory.PAID_PLANS to ("Paid Plans" to "VIP"))
                }
                add(PremiumCategory.COIN_BUNDLES to ("Coins" to "COIN"))
                add(PremiumCategory.GEM_POUCHES to ("Gems" to "GEM"))
                add(PremiumCategory.POWER_UPS to ("Power-Ups" to "BOLT"))
                add(PremiumCategory.PREMIUM_SKINS to ("Skins & FX" to "FX"))
                add(PremiumCategory.SPECIAL_BUNDLES to ("Combos" to "GIFT"))
            }

            cats.forEach { (cat, meta) ->
                val (label, iconKey) = meta
                val isSelected = selectedCategory == cat
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) BkashPink else SurfaceCard)
                        .border(
                            1.dp,
                            if (isSelected) BkashPink else Color.White.copy(alpha = 0.1f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectCategory(cat) }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                        .testTag("shop_cat_${cat?.name?.lowercase() ?: "all"}")
                ) {
                    AnimatedSemanticIcon(
                        iconKey = iconKey,
                        tint = if (isSelected) Color.White else PrimaryGold,
                        size = 13.dp,
                        animated = isSelected
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Package Grid
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(visiblePackages, key = { it.id }) { pkg ->
                PremiumPackageCard(
                    pkg = pkg,
                    onBuyClick = { onSelectPackage(pkg) }
                )
            }
        }
    }
}

@Composable
private fun PremiumPackageCard(
    pkg: PremiumPackage,
    onBuyClick: () -> Unit
) {
    val isPaidPlan = pkg.isVipPass || pkg.category == PremiumCategory.PAID_PLANS || pkg.category == PremiumCategory.VIP_PASSES

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceCard)
            .border(
                1.dp,
                when {
                    pkg.unlockAllItems -> PrimaryGold.copy(alpha = 0.75f)
                    isPaidPlan -> BkashPink.copy(alpha = 0.65f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
                RoundedCornerShape(14.dp)
            )
            .padding(10.dp)
            .testTag("package_card_${pkg.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF071B3E))
                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            ) {
                if (pkg.icon == "TORNADO") {
                    FourColorShadowTornadoPreview(size = 38.dp)
                } else {
                    AnimatedSemanticIcon(
                        iconKey = pkg.icon,
                        tint = if (isPaidPlan) BkashPink else PrimaryGold,
                        size = 21.dp
                    )
                }
            }

            if (!pkg.tag.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            when {
                                pkg.unlockAllItems -> PrimaryGold
                                isPaidPlan -> BkashPink
                                else -> AccentBlue
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = pkg.tag,
                        color = if (pkg.unlockAllItems) Color.Black else Color.White,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = pkg.title,
            color = TextWhite,
            fontSize = 12.sp,
            fontFamily = TitleFontFamily,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )

        Text(
            text = pkg.description,
            color = TextMuted,
            fontSize = 9.sp,
            maxLines = 2,
            lineHeight = 12.sp,
            modifier = Modifier.padding(vertical = 2.dp)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp)
        ) {
            if (pkg.rewardCoins > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "+${pkg.rewardCoins / 1000}K", color = CoinGold, fontSize = 10.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(2.dp))
                    VectorCoinIcon(size = 11.dp)
                }
            }
            if (pkg.rewardGems > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "+${pkg.rewardGems}", color = GemCyan, fontSize = 10.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(2.dp))
                    VectorGemIcon(size = 11.dp)
                }
            }
            if (pkg.rewardPowerUpsCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "+${pkg.rewardPowerUpsCount}", color = AccentPurple, fontSize = 10.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    AnimatedSemanticIcon(iconKey = "BOLT", tint = AccentPurple, size = 11.dp)
                }
            }
            if (pkg.unlockAllItems) {
                Text(text = "ALL UNLOCK", color = PrimaryGold, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            } else if (pkg.rewardItemName != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedSemanticIcon(iconKey = "GIFT", tint = AccentEmerald, size = 11.dp)
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(text = "Unlock", color = AccentEmerald, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(BkashPink)
                .clickable { onBuyClick() }
                .padding(vertical = 8.dp)
                .testTag("buy_pkg_bdt_${pkg.id}")
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalanceWallet,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "৳ ${pkg.priceBdt} BDT",
                color = Color.White,
                fontSize = 12.sp,
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun CosmeticsStoreView(
    shopItems: List<ShopItem>,
    adminConfig: AdminConfig,
    selectedCategory: ShopCategory,
    onSelectCategory: (ShopCategory) -> Unit,
    onBuyOrEquip: (ShopItem) -> Unit,
    onBuyWithBdt: (ShopItem) -> Unit
) {
    val filteredItems = shopItems.filter { it.category == selectedCategory }

    Column(modifier = Modifier.fillMaxSize()) {
        // Category Tabs (Includes Coin Packs too so literally EVERY ShopCategory is reachable!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf(
                ShopCategory.BOARD_THEMES to "Boards",
                ShopCategory.DICE_SKINS to "Dice",
                ShopCategory.TOKEN_SKINS to "Tokens",
                ShopCategory.PROFILE_FRAMES to "Frames",
                ShopCategory.COIN_PACKS to "Coins"
            ).forEach { (cat, label) ->
                val isSelected = selectedCategory == cat
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) AccentBlue else Color.Transparent)
                        .clickable { onSelectCategory(cat) }
                        .padding(vertical = 7.dp)
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(filteredItems, key = { it.id }) { item ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceCard)
                        .border(
                            1.dp,
                            if (item.isEquipped) AccentBlue else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(10.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (item.previewIcon == "TORNADO") Color(0xFF071B3E) else Color(0xFF0F172A))
                    ) {
                        if (item.previewIcon == "TORNADO") {
                            FourColorShadowTornadoPreview(size = 44.dp)
                        } else {
                            AnimatedSemanticIcon(
                                iconKey = item.previewIcon,
                                tint = if (item.isEquipped) AccentBlue else PrimaryGold,
                                size = 24.dp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = item.name,
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontFamily = TitleFontFamily,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                    Text(
                        text = item.description,
                        color = TextMuted,
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        lineHeight = 12.sp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val btnBg = when {
                        item.isEquipped -> AccentBlue.copy(alpha = 0.25f)
                        item.isUnlocked -> SurfaceDark
                        else -> AccentBlue
                    }

                    val btnTextColor = when {
                        item.isEquipped -> AccentBlue
                        item.isUnlocked -> TextWhite
                        else -> Color.White
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(btnBg)
                            .border(
                                1.dp,
                                if (item.isEquipped) AccentBlue else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable { onBuyOrEquip(item) }
                            .padding(vertical = 7.dp)
                            .testTag("shop_item_coin_btn_${item.id}")
                    ) {
                        when {
                            item.isEquipped -> Text(text = "EQUIPPED", color = btnTextColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            item.isUnlocked -> Text(text = "EQUIP", color = btnTextColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            item.priceCoins > 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                                VectorCoinIcon(size = 12.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "${item.priceCoins}", color = btnTextColor, fontSize = 11.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            }
                            else -> Row(verticalAlignment = Alignment.CenterVertically) {
                                VectorGemIcon(size = 12.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "${item.priceGems}", color = btnTextColor, fontSize = 11.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Direct BDT Manual Payment Button for EVERY locked item & coin pack!
                    if (!item.isUnlocked && adminConfig.manualPaymentBdtEnabled && item.priceBdt > 0) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(BkashPink)
                                .clickable { onBuyWithBdt(item) }
                                .padding(vertical = 7.dp)
                                .testTag("shop_item_bdt_btn_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Buy ৳${item.priceBdt} BDT",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyOrdersView(
    orders: List<PaymentOrder>,
    onCopyTrxId: (String) -> Unit
) {
    if (orders.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .padding(24.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = BkashPink,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No Payment Orders Yet",
                    color = TextWhite,
                    fontSize = 15.sp,
                    fontFamily = TitleFontFamily,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Buy any Paid Plan, Coins, Gems, Boards or Skins with BDT (bKash / Nagad / Rocket).",
                    color = TextMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(orders, key = { it.id }) { order ->
                val dateStr = remember(order.timestamp) {
                    SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(order.timestamp))
                }

                val (badgeBg, badgeText, statusColor) = when (order.status) {
                    PaymentOrderStatus.PENDING -> Triple(Color(0xFFF59E0B).copy(alpha = 0.2f), "PENDING", Color(0xFFF59E0B))
                    PaymentOrderStatus.APPROVED -> Triple(Color(0xFF10B981).copy(alpha = 0.2f), "APPROVED", Color(0xFF10B981))
                    PaymentOrderStatus.REJECTED -> Triple(Color(0xFFEF4444).copy(alpha = 0.2f), "REJECTED", Color(0xFFEF4444))
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceCard)
                        .border(
                            1.dp,
                            if (order.status == PaymentOrderStatus.PENDING) Color(0xFFF59E0B).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp)
                        )
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "#${order.id}",
                            color = TextWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = MonoFontFamily
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(badgeBg)
                                .border(1.dp, statusColor, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(text = badgeText, color = statusColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = order.packageName, color = CoinGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(text = "৳${order.amountBdt}", color = BkashPink, fontSize = 14.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = "Via: ${order.senderBkashNumber}", color = TextMuted, fontSize = 10.sp)
                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFF0F172A))
                            .padding(6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TrxID: ${order.transactionId}",
                            color = TextWhite,
                            fontSize = 11.sp,
                            fontFamily = MonoFontFamily
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onCopyTrxId(order.transactionId) }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy TrxID",
                                tint = BkashPink,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Copy",
                                color = BkashPink,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (!order.rejectionReason.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = "Reason: ${order.rejectionReason}", color = Color(0xFFEF4444), fontSize = 10.sp)
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = dateStr, color = TextMuted, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
fun ManualBdtPaymentDialog(
    pkg: PremiumPackage,
    adminConfig: AdminConfig,
    onDismiss: () -> Unit,
    onSubmitOrder: (ManualPaymentMethod, String, String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var selectedMethod by remember { mutableStateOf(ManualPaymentMethod.BKASH) }
    var senderNumber by remember { mutableStateOf("") }
    var transactionId by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val receiverNumber = when (selectedMethod) {
        ManualPaymentMethod.BKASH -> adminConfig.bkashNumber
        ManualPaymentMethod.NAGAD -> adminConfig.nagadNumber
        ManualPaymentMethod.ROCKET -> adminConfig.rocketNumber
    }
    val methodAccent = Color(selectedMethod.accentHex)

    Dialog(
        onDismissRequest = {
            focusManager.clearFocus()
            keyboardController?.hide()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(1.dp, methodAccent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .testTag("manual_bdt_payment_dialog")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(methodAccent)
                    ) {
                        AnimatedSemanticIcon(iconKey = "BD", tint = Color.White, size = 20.dp, animated = false)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(text = "BDT Manual Payment", color = TextWhite, fontSize = 14.sp, fontFamily = TitleFontFamily, fontWeight = FontWeight.Bold)
                        Text(text = "bKash • Nagad • Rocket", color = methodAccent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close",
                    tint = TextMuted,
                    modifier = Modifier
                        .size(20.dp)
                        .clickable {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onDismiss()
                        }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Payment Method Picker (bKash / Nagad / Rocket)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ManualPaymentMethod.entries.forEach { method ->
                    val active = selectedMethod == method
                    val accent = Color(method.accentHex)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) accent.copy(alpha = 0.25f) else Color(0xFF0F172A))
                            .border(1.5.dp, if (active) accent else Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                            .clickable { selectedMethod = method }
                            .padding(vertical = 8.dp)
                            .testTag("pay_method_${method.name.lowercase()}")
                    ) {
                        Text(text = method.badge, fontSize = 13.sp)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = method.title,
                            color = if (active) Color.White else TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Package / Item Summary
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0F172A))
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = pkg.title, color = CoinGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(text = pkg.description, color = TextMuted, fontSize = 10.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "৳ ${pkg.priceBdt} BDT", color = methodAccent, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Official Receiver Box with Copy
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(methodAccent.copy(alpha = 0.12f))
                    .border(1.dp, methodAccent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    .padding(10.dp)
            ) {
                Text(
                    text = "Send ৳${pkg.priceBdt} to Official ${selectedMethod.title} Number:",
                    color = TextWhite,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                        Column {
                            Text(
                                text = receiverNumber,
                                color = methodAccent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = MonoFontFamily
                            )
                            Text(
                                text = if (selectedMethod == ManualPaymentMethod.BKASH) "Account Type: ${adminConfig.bkashAccountType}"
                                else "Personal (Send Money)",
                                color = TextMuted,
                                fontSize = 9.sp
                            )
                        }

                        Button(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(receiverNumber))
                                Toast.makeText(context, "Copied ${selectedMethod.title} Number: $receiverNumber", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = methodAccent),
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(text = "Copy", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "1. Send ৳${pkg.priceBdt} via ${selectedMethod.title} -> 2. Enter Sender Number & TrxID:",
                    color = TextMuted,
                    fontSize = 10.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "Your Sender ${selectedMethod.title} Number", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(3.dp))
                OutlinedTextField(
                    value = senderNumber,
                    onValueChange = {
                        senderNumber = it
                        errorMessage = null
                    },
                    placeholder = { Text(text = "e.g. 01712345678", color = TextMuted, fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bdt_sender_input"),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = methodAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                    )
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "${selectedMethod.title} Transaction ID (TrxID)", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(3.dp))
                OutlinedTextField(
                    value = transactionId,
                    onValueChange = {
                        transactionId = it
                        errorMessage = null
                    },
                    placeholder = { Text(text = "e.g. 9K7B2X8M01", color = TextMuted, fontSize = 11.sp) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bdt_trx_input"),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 12.sp, fontFamily = MonoFontFamily),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = methodAccent,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.2f)
                    )
                )

                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = errorMessage!!, color = Color(0xFFEF4444), fontSize = 10.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        val cleanPhone = senderNumber.trim()
                        val cleanTrx = transactionId.trim()

                        if (cleanPhone.length < 10) {
                            errorMessage = "Please enter a valid ${selectedMethod.title} sender phone number."
                            return@Button
                        }
                        if (cleanTrx.length < 4) {
                            errorMessage = "Please enter the Transaction ID (TrxID) from your SMS."
                            return@Button
                        }

                        onSubmitOrder(selectedMethod, cleanPhone, cleanTrx)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = methodAccent),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bdt_submit_payment_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Submit ৳${pkg.priceBdt} ${selectedMethod.title} Request", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
        }
    }
}

@Composable
private fun FourColorShadowTornadoPreview(size: Dp = 44.dp) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.size(size)
    ) {
        val half = (size - 2.dp) / 2
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            VectorShadowTornadoIcon(size = half, tint = Color(0xFF1E88E5), animated = true)
            VectorShadowTornadoIcon(size = half, tint = Color(0xFFE51A1A), animated = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            VectorShadowTornadoIcon(size = half, tint = Color(0xFF009B3A), animated = true)
            VectorShadowTornadoIcon(size = half, tint = Color(0xFFFFCC00), animated = true)
        }
    }
}

