package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class DiceStudioTab(val title: String) {
    COLORS("Dice Colors"),
    ANIMATIONS("Roll FX"),
    VICTORY("Victory FX")
}

@Composable
fun DiceStudioScreen(
    userProfile: UserProfile,
    unlockedDiceFx: Set<String>,
    adminConfig: AdminConfig,
    onEquipColor: (DiceColorStyle) -> Unit,
    onUnlockColor: (DiceColorStyle, Boolean) -> Boolean,
    onEquipAnim: (DiceAnimStyle) -> Unit,
    onUnlockAnim: (DiceAnimStyle, Boolean) -> Boolean,
    onEquipVictory: (VictoryEffectStyle) -> Unit,
    onUnlockVictory: (VictoryEffectStyle, Boolean) -> Boolean,
    onSubmitBdtPurchase: (PremiumPackage, ManualPaymentMethod, String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by remember { mutableStateOf(DiceStudioTab.COLORS) }
    var previewColor by remember(userProfile.equippedDiceColor) {
        mutableStateOf(DiceColorStyle.resolve(userProfile.equippedDiceColor))
    }
    var previewAnim by remember(userProfile.equippedDiceAnim) {
        mutableStateOf(DiceAnimStyle.resolve(userProfile.equippedDiceAnim))
    }
    var previewVictory by remember(userProfile.equippedVictoryEffect) {
        mutableStateOf(VictoryEffectStyle.resolve(userProfile.equippedVictoryEffect))
    }

    var previewDiceValue by remember { mutableIntStateOf(6) }
    var isPreviewRolling by remember { mutableStateOf(false) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var bdtCheckoutPkg by remember { mutableStateOf<PremiumPackage?>(null) }

    fun triggerPreviewRoll() {
        if (isPreviewRolling) return
        scope.launch {
            isPreviewRolling = true
            delay(650L)
            previewDiceValue = (1..6).random()
            isPreviewRolling = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("dice_studio_screen")
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .clickable { onBack() }
                        .testTag("dice_studio_back")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "DICE & FX STUDIO",
                        color = TextWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Custom Dice Colors, Roll Animations & bKash Unlock",
                        color = SecondaryNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, CoinGold.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                VectorCoinIcon(size = 14.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${userProfile.coins}",
                    color = CoinGold,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Live Interactive Dice Preview Arena
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            Color(previewColor.bottomHex).copy(alpha = 0.55f),
                            SurfaceCard,
                            Color(0xFF0B1120)
                        )
                    )
                )
                .border(1.dp, Color(previewColor.borderHex).copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                .padding(14.dp)
        ) {
            if (activeTab == DiceStudioTab.VICTORY) {
                ConfettiCelebration(
                    effectName = previewVictory.title,
                    modifier = Modifier.matchParentSize()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "LIVE PREVIEW STAGE",
                        color = SecondaryNeon,
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${previewColor.title} + ${previewAnim.title}",
                        color = TextWhite,
                        fontFamily = TitleFontFamily,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Victory FX: ${previewVictory.title}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(AccentBlue)
                            .clickable { triggerPreviewRoll() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                            .testTag("test_roll_preview_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Test Roll",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isPreviewRolling) "ROLLING..." else "TEST ROLL",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Animated3DDice(
                    value = previewDiceValue,
                    isRolling = isPreviewRolling,
                    playerColor = PlayerColor.YELLOW,
                    isMyTurn = true,
                    canRoll = !isPreviewRolling,
                    onRollClicked = { triggerPreviewRoll() },
                    diceColorName = previewColor.title,
                    diceAnimName = previewAnim.title,
                    diceSize = 72.dp,
                    showRollTag = false,
                    testTagOverride = "dice_studio_preview_cube"
                )
            }
        }

        if (feedbackMsg != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = feedbackMsg!!,
                color = PrimaryGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Studio Category Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(SurfaceCard)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DiceStudioTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (selected) AccentBlue else Color.Transparent)
                        .clickable { activeTab = tab }
                        .padding(vertical = 9.dp)
                        .testTag("dice_tab_${tab.name.lowercase()}")
                ) {
                    Text(
                        text = tab.title,
                        color = if (selected) Color.White else TextMuted,
                        fontFamily = TitleFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Catalog List
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            when (activeTab) {
                DiceStudioTab.COLORS -> {
                    items(DiceColorStyle.entries, key = { it.id }) { style ->
                        val unlocked = userProfile.isVip || style.priceCoins == 0 || unlockedDiceFx.contains(style.id)
                        val equipped = DiceColorStyle.resolve(userProfile.equippedDiceColor) == style
                        DiceFxOptionCard(
                            title = style.title,
                            subtitle = style.description,
                            accentColor = Color(style.borderHex),
                            previewColors = listOf(Color(style.topHex), Color(style.midHex), Color(style.pipHex)),
                            isUnlocked = unlocked,
                            isEquipped = equipped,
                            priceCoins = style.priceCoins,
                            priceGems = style.priceGems,
                            priceBdt = style.priceBdt,
                            showBdtButton = adminConfig.manualPaymentBdtEnabled,
                            onPreview = {
                                previewColor = style
                                triggerPreviewRoll()
                            },
                            onEquip = {
                                onEquipColor(style)
                                previewColor = style
                                feedbackMsg = "${style.title} equipped for all player dice!"
                            },
                            onUnlockCoins = {
                                val ok = onUnlockColor(style, false)
                                feedbackMsg = if (ok) "${style.title} unlocked & equipped!" else "Need ${style.priceCoins} Coins!"
                            },
                            onBuyBdt = {
                                bdtCheckoutPkg = PremiumPackage(
                                    id = "fx_${style.id}",
                                    title = "${style.title} Dice Color",
                                    category = PremiumCategory.PREMIUM_SKINS,
                                    priceBdt = style.priceBdt,
                                    rewardItemName = style.id,
                                    icon = "DICE",
                                    description = style.description,
                                    tag = "DICE COLOR"
                                )
                            },
                            testTag = "dice_color_${style.id}"
                        )
                    }
                }
                DiceStudioTab.ANIMATIONS -> {
                    items(DiceAnimStyle.entries, key = { it.id }) { style ->
                        val unlocked = userProfile.isVip || style.priceCoins == 0 || unlockedDiceFx.contains(style.id)
                        val equipped = DiceAnimStyle.resolve(userProfile.equippedDiceAnim) == style
                        DiceFxOptionCard(
                            title = style.title,
                            subtitle = style.description,
                            accentColor = SecondaryNeon,
                            previewColors = listOf(AccentBlue, SecondaryNeon, AccentPurple),
                            isUnlocked = unlocked,
                            isEquipped = equipped,
                            priceCoins = style.priceCoins,
                            priceGems = style.priceGems,
                            priceBdt = style.priceBdt,
                            showBdtButton = adminConfig.manualPaymentBdtEnabled,
                            onPreview = {
                                previewAnim = style
                                triggerPreviewRoll()
                            },
                            onEquip = {
                                onEquipAnim(style)
                                previewAnim = style
                                feedbackMsg = "${style.title} roll animation equipped!"
                            },
                            onUnlockCoins = {
                                val ok = onUnlockAnim(style, false)
                                feedbackMsg = if (ok) "${style.title} unlocked & equipped!" else "Need ${style.priceCoins} Coins!"
                            },
                            onBuyBdt = {
                                bdtCheckoutPkg = PremiumPackage(
                                    id = "fx_${style.id}",
                                    title = "${style.title} Roll FX",
                                    category = PremiumCategory.PREMIUM_SKINS,
                                    priceBdt = style.priceBdt,
                                    rewardItemName = style.id,
                                    icon = "FX",
                                    description = style.description,
                                    tag = "ANIMATION"
                                )
                            },
                            testTag = "dice_anim_${style.id}"
                        )
                    }
                }
                DiceStudioTab.VICTORY -> {
                    items(VictoryEffectStyle.entries, key = { it.id }) { style ->
                        val unlocked = userProfile.isVip || style.priceCoins == 0 || unlockedDiceFx.contains(style.id)
                        val equipped = VictoryEffectStyle.resolve(userProfile.equippedVictoryEffect) == style
                        DiceFxOptionCard(
                            title = style.title,
                            subtitle = style.description,
                            accentColor = PrimaryGold,
                            previewColors = listOf(PrimaryGold, AccentRose, AccentEmerald),
                            isUnlocked = unlocked,
                            isEquipped = equipped,
                            priceCoins = style.priceCoins,
                            priceGems = style.priceGems,
                            priceBdt = style.priceBdt,
                            showBdtButton = adminConfig.manualPaymentBdtEnabled,
                            onPreview = { previewVictory = style },
                            onEquip = {
                                onEquipVictory(style)
                                previewVictory = style
                                feedbackMsg = "${style.title} victory celebration equipped!"
                            },
                            onUnlockCoins = {
                                val ok = onUnlockVictory(style, false)
                                feedbackMsg = if (ok) "${style.title} unlocked & equipped!" else "Need ${style.priceCoins} Coins!"
                            },
                            onBuyBdt = {
                                bdtCheckoutPkg = PremiumPackage(
                                    id = "fx_${style.id}",
                                    title = "${style.title} Victory FX",
                                    category = PremiumCategory.PREMIUM_SKINS,
                                    priceBdt = style.priceBdt,
                                    rewardItemName = style.id,
                                    icon = "TROPHY",
                                    description = style.description,
                                    tag = "VICTORY FX"
                                )
                            },
                            testTag = "victory_fx_${style.id}"
                        )
                    }
                }
            }
        }
    }

    if (bdtCheckoutPkg != null) {
        ManualBdtPaymentDialog(
            pkg = bdtCheckoutPkg!!,
            adminConfig = adminConfig,
            onDismiss = { bdtCheckoutPkg = null },
            onSubmitOrder = { method, num, trx ->
                onSubmitBdtPurchase(bdtCheckoutPkg!!, method, num, trx)
                feedbackMsg = "Submitted ${method.title} payment for ${bdtCheckoutPkg!!.title}!"
                Toast.makeText(context, "BDT Order Submitted! Track in Shop > My Orders.", Toast.LENGTH_LONG).show()
                bdtCheckoutPkg = null
            }
        )
    }
}

@Composable
private fun DiceFxOptionCard(
    title: String,
    subtitle: String,
    accentColor: Color,
    previewColors: List<Color>,
    isUnlocked: Boolean,
    isEquipped: Boolean,
    priceCoins: Int,
    priceGems: Int,
    priceBdt: Int,
    showBdtButton: Boolean,
    onPreview: () -> Unit,
    onEquip: () -> Unit,
    onUnlockCoins: () -> Unit,
    onBuyBdt: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceCard)
            .border(
                width = if (isEquipped) 1.8.dp else 1.dp,
                color = if (isEquipped) accentColor else SurfaceCardBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onPreview() }
            .padding(12.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                    previewColors.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        color = TextWhite,
                        fontFamily = TitleFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }

            if (isEquipped) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AccentEmerald.copy(alpha = 0.2f))
                        .border(1.dp, AccentEmerald, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "EQUIPPED",
                        color = AccentEmerald,
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isUnlocked) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isEquipped) SurfaceDark else AccentBlue)
                        .clickable(enabled = !isEquipped) { onEquip() }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = if (isEquipped) "ACTIVE STYLE" else "EQUIP NOW",
                        color = if (isEquipped) TextMuted else Color.White,
                        fontFamily = DisplayFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AccentBlue)
                        .clickable { onUnlockCoins() }
                        .padding(vertical = 8.dp)
                ) {
                    VectorCoinIcon(size = 13.dp, animated = false)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$priceCoins",
                        color = Color.White,
                        fontFamily = MonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (showBdtButton && priceBdt > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFE2136E))
                            .clickable { onBuyBdt() }
                            .padding(vertical = 8.dp)
                            .testTag("${testTag}_bdt")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Payment,
                            contentDescription = "Buy with bKash",
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "bKash ৳$priceBdt",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
