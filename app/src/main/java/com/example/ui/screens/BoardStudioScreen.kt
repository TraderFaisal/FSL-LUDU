package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

import android.widget.Toast
import androidx.compose.ui.platform.LocalContext

@Composable
fun BoardStudioScreen(
    userProfile: UserProfile,
    unlockedBoards: Set<String>,
    adminConfig: AdminConfig = AdminConfig(),
    onEquipBoard: (LudoBoardTheme) -> Unit,
    onUnlockBoard: (LudoBoardTheme) -> Boolean,
    onSubmitBdtPurchase: ((PremiumPackage, ManualPaymentMethod, String, String) -> Unit)? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val allThemes = BoardThemeCatalog.allThemes
    var selectedTheme by remember(userProfile.equippedBoardTheme) {
        mutableStateOf(BoardThemeCatalog.resolve(userProfile.equippedBoardTheme))
    }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, UNLOCKED, PREMIUM
    var feedbackMsg by remember { mutableStateOf<String?>(null) }
    var bdtCheckoutPkg by remember { mutableStateOf<PremiumPackage?>(null) }

    // Demo board preview players so users see real tokens, safe zones & home paths on every board
    val previewPlayers = remember {
        listOf(
            Player(
                "p1", "Red", 1, PlayerColor.RED,
                tokens = listOf(
                    Token(0, PlayerColor.RED, 0, TokenState.IN_BASE, 0),
                    Token(1, PlayerColor.RED, 1, TokenState.ON_TRACK, 9, isShielded = true),
                    Token(2, PlayerColor.RED, 2, TokenState.IN_HOME_PATH, 54),
                    Token(3, PlayerColor.RED, 3, TokenState.FINISHED, 56)
                )
            ),
            Player(
                "p2", "Green", 2, PlayerColor.GREEN,
                tokens = listOf(
                    Token(0, PlayerColor.GREEN, 0, TokenState.IN_BASE, 0),
                    Token(1, PlayerColor.GREEN, 1, TokenState.ON_TRACK, 15),
                    Token(2, PlayerColor.GREEN, 2, TokenState.IN_HOME_PATH, 53),
                    Token(3, PlayerColor.GREEN, 3, TokenState.IN_BASE, 0)
                )
            ),
            Player(
                "p3", "Yellow", 3, PlayerColor.YELLOW,
                tokens = listOf(
                    Token(0, PlayerColor.YELLOW, 0, TokenState.ON_TRACK, 22),
                    Token(1, PlayerColor.YELLOW, 1, TokenState.IN_BASE, 0),
                    Token(2, PlayerColor.YELLOW, 2, TokenState.IN_HOME_PATH, 52),
                    Token(3, PlayerColor.YELLOW, 3, TokenState.IN_BASE, 0)
                )
            ),
            Player(
                "p4", "Blue", 4, PlayerColor.BLUE,
                tokens = listOf(
                    Token(0, PlayerColor.BLUE, 0, TokenState.IN_BASE, 0),
                    Token(1, PlayerColor.BLUE, 1, TokenState.ON_TRACK, 35),
                    Token(2, PlayerColor.BLUE, 2, TokenState.IN_BASE, 0),
                    Token(3, PlayerColor.BLUE, 3, TokenState.FINISHED, 56)
                )
            )
        )
    }

    val filteredThemes = remember(filterMode, unlockedBoards, userProfile.isVip) {
        allThemes.filter { theme ->
            val unlocked = userProfile.isVip || unlockedBoards.contains(theme.name) || unlockedBoards.contains(theme.shopMatchName) || theme.priceCoins == 0
            when (filterMode) {
                "UNLOCKED" -> unlocked
                "PREMIUM" -> !unlocked
                else -> true
            }
        }
    }

    val isSelectedUnlocked = userProfile.isVip ||
        selectedTheme.priceCoins == 0 ||
        unlockedBoards.contains(selectedTheme.name) ||
        unlockedBoards.contains(selectedTheme.shopMatchName)

    val isSelectedEquipped = BoardThemeCatalog.resolve(userProfile.equippedBoardTheme).id == selectedTheme.id

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("board_studio_screen")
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
                        .testTag("board_studio_back")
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
                        text = "LUDO BOARD STUDIO",
                        color = TextWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allThemes.size} Custom Hand-Crafted Arenas",
                        color = SecondaryNeon,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Wallet mini badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, CoinGold.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                VectorCoinIcon(size = 13.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "${userProfile.coins}", color = CoinGold, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                VectorGemIcon(size = 13.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "${userProfile.gems}", color = GemCyan, fontFamily = MonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Filter Chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("ALL" to "All (${allThemes.size})", "UNLOCKED" to "Unlocked", "PREMIUM" to "Locked").forEach { (key, label) ->
                val active = filterMode == key
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) AccentBlue else SurfaceCard)
                        .border(1.dp, if (active) Color.White.copy(0.3f) else SurfaceCardBorder, RoundedCornerShape(12.dp))
                        .clickable { filterMode = key }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else TextMuted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Live Full Interactive Canvas Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .align(Alignment.CenterHorizontally)
        ) {
            LudoBoardCanvas(
                players = previewPlayers,
                currentTurnPlayerColor = PlayerColor.RED,
                selectableTokenIds = setOf(1),
                onTokenSelected = {},
                boardThemeName = selectedTheme.name,
                tokenSkinName = userProfile.equippedTokenSkin
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Selected Board Details & Action Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        listOf(SurfaceCard, selectedTheme.frameOuterColor.copy(alpha = 0.55f))
                    )
                )
                .border(1.dp, selectedTheme.frameInnerBorder.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    AnimatedSemanticIcon(
                        iconKey = selectedTheme.icon,
                        tint = selectedTheme.frameInnerBorder,
                        size = 26.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = selectedTheme.name,
                            color = TextWhite,
                            fontFamily = TitleFontFamily,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedTheme.description,
                            color = TextMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(selectedTheme.frameInnerBorder.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = selectedTheme.badge,
                        color = selectedTheme.frameInnerBorder,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (feedbackMsg != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = feedbackMsg!!,
                    color = CoinGold,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            when {
                isSelectedEquipped -> {
                    GamingButton(
                        text = "CURRENTLY EQUIPPED",
                        onClick = {},
                        gradient = MultiplayerGradient,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "board_equipped_btn"
                    )
                }
                isSelectedUnlocked -> {
                    GamingButton(
                        text = "EQUIP THIS BOARD",
                        icon = "STAR",
                        onClick = {
                            onEquipBoard(selectedTheme)
                            feedbackMsg = "${selectedTheme.name} equipped!"
                        },
                        gradient = GoldGradient,
                        textColor = TextDark,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "equip_board_btn"
                    )
                }
                else -> {
                    GamingButton(
                        text = "UNLOCK FOR ${selectedTheme.priceCoins} COINS",
                        icon = "COIN",
                        onClick = {
                            val ok = onUnlockBoard(selectedTheme)
                            feedbackMsg = if (ok) {
                                "${selectedTheme.name} unlocked & equipped!"
                            } else {
                                "Need ${selectedTheme.priceCoins} Coins or ${selectedTheme.priceGems} Gems."
                            }
                        },
                        gradient = HeroBannerGradient,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "unlock_board_btn"
                    )
                    if (adminConfig.manualPaymentBdtEnabled && onSubmitBdtPurchase != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val boardBdtPrice = maxOf(49, selectedTheme.priceGems)
                        GamingButton(
                            text = "BUY WITH BDT MANUAL (৳$boardBdtPrice)",
                            icon = "VIP",
                            onClick = {
                                bdtCheckoutPkg = PremiumPackage(
                                    id = "board_bdt_${selectedTheme.id}",
                                    title = "${selectedTheme.name} Board",
                                    category = PremiumCategory.PREMIUM_SKINS,
                                    priceBdt = boardBdtPrice,
                                    rewardItemName = selectedTheme.name,
                                    rewardItemCategory = ShopCategory.BOARD_THEMES,
                                    icon = selectedTheme.icon,
                                    description = selectedTheme.description,
                                    tag = "BDT DIRECT"
                                )
                            },
                            gradient = Brush.horizontalGradient(listOf(Color(0xFFE2136E), Color(0xFFB00D53))),
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "unlock_board_bdt_btn"
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "TAP ANY BOARD TO PREVIEW LIVE",
            color = TextMuted,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Horizontal Board Carousel
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(filteredThemes, key = { it.id }) { theme ->
                val isCurrent = theme.id == selectedTheme.id
                val unlocked = userProfile.isVip || theme.priceCoins == 0 || unlockedBoards.contains(theme.name) || unlockedBoards.contains(theme.shopMatchName)
                val equipped = BoardThemeCatalog.resolve(userProfile.equippedBoardTheme).id == theme.id

                Column(
                    modifier = Modifier
                        .width(134.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(theme.frameOuterColor, theme.boardSurfaceBottom)
                            )
                        )
                        .border(
                            width = if (isCurrent) 2.5.dp else 1.dp,
                            color = if (isCurrent) PrimaryGold else theme.frameInnerBorder.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            selectedTheme = theme
                            feedbackMsg = null
                        }
                        .padding(10.dp)
                        .testTag("board_card_${theme.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedSemanticIcon(
                            iconKey = theme.icon,
                            tint = theme.frameInnerBorder,
                            size = 20.dp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!equipped && !unlocked) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Locked",
                                    tint = CoinGold,
                                    modifier = Modifier.size(10.dp)
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                            }
                            Text(
                                text = when {
                                    equipped -> "ACTIVE"
                                    unlocked -> "OPEN"
                                    else -> "${theme.priceGems}G"
                                },
                                color = when {
                                    equipped -> AccentEmerald
                                    unlocked -> SecondaryNeon
                                    else -> CoinGold
                                },
                                fontFamily = DisplayFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Mini 4-color palette swatch
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(theme.redAccent, theme.greenAccent, theme.yellowAccent, theme.blueAccent).forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(c)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = theme.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = theme.badge,
                        color = theme.frameInnerBorder,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (bdtCheckoutPkg != null && onSubmitBdtPurchase != null) {
        ManualBdtPaymentDialog(
            pkg = bdtCheckoutPkg!!,
            adminConfig = adminConfig,
            onDismiss = { bdtCheckoutPkg = null },
            onSubmitOrder = { method, num, trx ->
                onSubmitBdtPurchase(bdtCheckoutPkg!!, method, num, trx)
                feedbackMsg = "Submitted ${method.title} payment for ${bdtCheckoutPkg!!.title}!"
                Toast.makeText(context, "BDT Payment Order Submitted! Track in Shop > My Orders.", Toast.LENGTH_LONG).show()
                bdtCheckoutPkg = null
            }
        )
    }
}
