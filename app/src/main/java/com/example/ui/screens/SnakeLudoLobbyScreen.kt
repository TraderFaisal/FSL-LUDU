package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun SnakeLudoLobbyScreen(
    userProfile: UserProfile,
    canFreeSpinToday: Boolean = false,
    passPlayControl: PassPlayAdminControl = PassPlayAdminControl(),
    onStartSnakeGame: (
        mode: GameMode,
        playerCount: Int,
        ruleVariant: SnakeLudoRuleVariant,
        customSeats: List<SeatConfig>?,
        stakeCoins: Int
    ) -> Unit,
    onNavigate: (String) -> Unit,
    onBackToLudoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    var setupTargetMode by remember { mutableStateOf<GameMode?>(null) }
    var showRulesDialog by remember { mutableStateOf(false) }

    val tealCardGradient = remember { listOf(Color(0xFF00897B), Color(0xFF004D40)) }
    val tealCircleGradient = remember { listOf(Color(0xFF00796B), Color(0xFF004D40)) }

    val bottomTabs = remember {
        listOf(
            KingNavTab("snake_home", "HOME", Icons.Rounded.Home),
            KingNavTab("friends", "FRIENDS", Icons.Rounded.Groups),
            KingNavTab("leaderboard", "RANKS", Icons.Rounded.Leaderboard),
            KingNavTab("dice_studio", "DICE FX", Icons.Rounded.Casino),
            KingNavTab("shop", "STORE", Icons.Rounded.ShoppingCart)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawSnakeLudoMosaicBackdrop() }
            .statusBarsPadding()
            .testTag("snake_ludo_lobby_screen")
    ) {
        SnakeLudoTopHeader(
            userProfile = userProfile,
            onProfileClick = { onNavigate("profile") },
            onShopClick = { onNavigate("shop") }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Left Floating VIP & Paid Plans badges + Center SNAKES AND LADDERS Emblem
            StaggeredEntrance(index = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.width(62.dp)
                    ) {
                        SideFloatingBadge(
                            label = "VIP",
                            iconKey = "CROWN",
                            accent = Color(0xFFFACC15),
                            onClick = { onNavigate("shop") },
                            testTag = "snake_badge_vip"
                        )
                        SideFloatingBadge(
                            label = "PLANS",
                            iconKey = "VIP",
                            accent = Color(0xFF4ADE80),
                            onClick = { onNavigate("shop_paid_plans") },
                            testTag = "snake_badge_plans"
                        )
                    }

                    SnakesAndLaddersHeroEmblem(modifier = Modifier.weight(1f))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.width(62.dp)
                    ) {
                        SideFloatingBadge(
                            label = "RULES",
                            iconKey = "BOOK",
                            accent = Color(0xFFFACC15),
                            onClick = { showRulesDialog = true },
                            testTag = "snake_badge_rules"
                        )
                        SideFloatingBadge(
                            label = "LUDO",
                            iconKey = "BOARD",
                            accent = SecondaryNeon,
                            onClick = onBackToLudoHome,
                            testTag = "snake_badge_ludo_home"
                        )
                    }
                }
            }

            // 2x2 Teal-and-Gold Mode Grid (Exact Reference Photo 2 Layout!)
            StaggeredEntrance(index = 1) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(horizontal = 10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LudoKingModeTile(
                            title = "PLAY ONLINE",
                            playerStat = "Players: 90",
                            topColors = tealCardGradient,
                            onClick = {
                                onStartSnakeGame(
                                    GameMode.ONLINE_MULTIPLAYER,
                                    4,
                                    SnakeLudoRuleVariant.CLASSIC_EXACT,
                                    null,
                                    0
                                )
                            },
                            testTag = "snake_btn_online",
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.PhoneAndroid, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                                Icon(Icons.Rounded.Public, null, tint = Color(0xFF4ADE80), modifier = Modifier.size(28.dp))
                                Icon(Icons.Rounded.PhoneAndroid, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                            }
                        }

                        LudoKingModeTile(
                            title = "PLAY WITH FRIENDS",
                            playerStat = "Players: 105",
                            topColors = tealCardGradient,
                            onClick = { setupTargetMode = GameMode.PASS_AND_PLAY },
                            testTag = "snake_btn_friends",
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.PhoneAndroid, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                                Icon(Icons.Rounded.Favorite, null, tint = LudoRed, modifier = Modifier.size(26.dp))
                                Icon(Icons.Rounded.PhoneAndroid, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LudoKingModeTile(
                            title = "COMPUTER",
                            topColors = tealCardGradient,
                            onClick = { setupTargetMode = GameMode.PLAY_WITH_AI },
                            testTag = "snake_btn_computer",
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFD97706))))
                                    .border(1.5.dp, Color(0xFF78350F), RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = "VS",
                                    color = Color(0xFF064E3B),
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }

                        LudoKingModeTile(
                            title = "PASS N PLAY",
                            topColors = tealCardGradient,
                            onClick = { setupTargetMode = GameMode.PASS_AND_PLAY },
                            testTag = "snake_btn_pass_play",
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Person, null, tint = Color(0xFFFDE047), modifier = Modifier.size(25.dp))
                                SnakeAndLadderIconBadge(size = 26.dp)
                                Icon(Icons.Rounded.Person, null, tint = Color(0xFFFDE047), modifier = Modifier.size(25.dp))
                            }
                        }
                    }
                }
            }

            // 3 Circular Teal-Gold Buttons: Leaderboard | Settings | Classic LUDO Switcher
            StaggeredEntrance(index = 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularGoldEmblemButton(
                        label = "RANKS",
                        ringGradient = tealCircleGradient,
                        onClick = { onNavigate("leaderboard") },
                        testTag = "snake_circle_ranks"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Leaderboard,
                            contentDescription = "Leaderboard",
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    CircularGoldEmblemButton(
                        label = "SETTINGS",
                        ringGradient = tealCircleGradient,
                        onClick = { onNavigate("settings") },
                        testTag = "snake_circle_settings"
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = Color(0xFFFACC15),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    CircularGoldEmblemButton(
                        label = "LUDO",
                        ringGradient = listOf(Color(0xFF1E3A8A), Color(0xFF0F172A)),
                        onClick = onBackToLudoHome,
                        testTag = "snake_circle_ludo"
                    ) {
                        VectorBoardMiniIcon(size = 34.dp, tint = Color.White, animated = false)
                    }
                }
            }

            // Bottom FREE Reward & SPIN Wheel corners matching Reference Photo 2
            StaggeredEntrance(index = 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF064E3B).copy(alpha = 0.85f))
                            .border(1.5.dp, Color(0xFFFACC15), RoundedCornerShape(14.dp))
                            .clickable { onNavigate("daily_rewards") }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("snake_btn_free")
                    ) {
                        Text("FREE", color = Color(0xFFFACC15), fontFamily = DisplayFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        VectorCoinIcon(size = 24.dp, animated = true)
                        Text("+1,200", color = Color.White, fontFamily = MonoFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF064E3B).copy(alpha = 0.85f))
                            .border(1.5.dp, if (canFreeSpinToday) AccentEmerald else Color(0xFFFACC15), RoundedCornerShape(14.dp))
                            .clickable { onNavigate("spin_wheel") }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("snake_btn_spin")
                    ) {
                        VectorSpinWheelIcon(size = 26.dp, animated = true)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (canFreeSpinToday) "FREE SPIN" else "SPIN",
                            color = if (canFreeSpinToday) Color(0xFF4ADE80) else Color(0xFFFDE047),
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        LudoKingBottomNavBar(
            tabs = bottomTabs,
            selectedRoute = "snake_home",
            barColor = Color(0xFF004D40),
            activeTabColor = Color(0xFF00897B),
            onTabClicked = { route ->
                when (route) {
                    "snake_home" -> onBackToLudoHome()
                    else -> onNavigate(route)
                }
            }
        )
    }

    setupTargetMode?.let { mode ->
        SnakeLudoSetupDialog(
            mode = mode,
            userProfile = userProfile,
            passPlayControl = passPlayControl,
            onDismiss = { setupTargetMode = null },
            onStart = { count, variant, seats, stake ->
                setupTargetMode = null
                onStartSnakeGame(mode, count, variant, seats, stake)
            }
        )
    }

    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            containerColor = SurfaceCard,
            title = {
                Text(
                    text = "SNAKES & LADDERS RULES",
                    color = CoinGold,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Black
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("1. Tap your dedicated player dice to roll (1-6) and hop from square 1 toward 100.", color = TextWhite, fontSize = 13.sp)
                    Text("2. Land on the bottom of a Ladder to climb straight to the top!", color = AccentEmerald, fontSize = 13.sp)
                    Text("3. Land on a Snake's head and slide down to its tail!", color = LudoRedLight, fontSize = 13.sp)
                    Text("4. Roll a 6 for a Bonus Turn (3 sixes in a row skips turn).", color = TextMuted, fontSize = 12.sp)
                    Text("5. First player to reach square 100 wins the match & coins!", color = PrimaryGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            },
            confirmButton = {
                TextButton(onClick = { showRulesDialog = false }) {
                    Text("GOT IT", color = CoinGold, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SnakeLudoSetupDialog(
    mode: GameMode,
    userProfile: UserProfile,
    passPlayControl: PassPlayAdminControl,
    onDismiss: () -> Unit,
    onStart: (Int, SnakeLudoRuleVariant, List<SeatConfig>?, Int) -> Unit
) {
    val isPassPlay = mode == GameMode.PASS_AND_PLAY
    var playerCount by remember { mutableIntStateOf(2) }
    var ruleVariant by remember { mutableStateOf(SnakeLudoRuleVariant.CLASSIC_EXACT) }
    var stake by remember { mutableIntStateOf(0) }
    val seatNames = remember {
        mutableStateMapOf(
            0 to userProfile.username,
            1 to "Player 2",
            2 to "Player 3",
            3 to "Player 4"
        )
    }
    val seatBots = remember {
        mutableStateMapOf(0 to false, 1 to !isPassPlay, 2 to !isPassPlay, 3 to !isPassPlay)
    }
    val colors = remember(playerCount) { PlayerColor.forPlayerCount(playerCount) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0A2E2A),
        title = {
            Column {
                Text(
                    text = if (isPassPlay) "SNAK LUDU • PASS & PLAY" else "SNAK LUDU • VS COMPUTER",
                    color = Color(0xFFFACC15),
                    fontFamily = DisplayFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                )
                if (isPassPlay) {
                    Text(
                        text = "Fair SecureRandom Dice Active",
                        color = AccentEmerald,
                        fontSize = 11.sp
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("PLAYERS (2 - 4)", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(2, 3, 4).forEach { cnt ->
                        val active = playerCount == cnt
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF00897B) else Color(0xFF041F1C))
                                .border(1.5.dp, if (active) Color(0xFFFACC15) else Color.White.copy(0.15f), RoundedCornerShape(10.dp))
                                .clickable { playerCount = cnt }
                                .padding(vertical = 8.dp)
                                .testTag("snake_player_count_$cnt")
                        ) {
                            Text(
                                text = "$cnt P",
                                color = if (active) Color.White else TextMuted,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }

                Text("RULE VARIANT", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SnakeLudoRuleVariant.entries.forEach { variant ->
                        val active = ruleVariant == variant
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF00897B).copy(alpha = 0.45f) else Color(0xFF041F1C))
                                .border(1.dp, if (active) Color(0xFFFACC15) else Color.White.copy(0.12f), RoundedCornerShape(10.dp))
                                .clickable { ruleVariant = variant }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(variant.title, color = if (active) Color(0xFFFACC15) else TextWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(variant.subtitle, color = TextMuted, fontSize = 10.sp)
                            }
                            if (active) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = Color(0xFFFACC15), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                if (isPassPlay) {
                    Text("SEATS & NAMES", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    colors.forEachIndexed { idx, col ->
                        val isBot = seatBots[idx] ?: false
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(col.primaryColor)
                                    .border(1.dp, Color.White, CircleShape)
                            )
                            OutlinedTextField(
                                value = seatNames[idx] ?: "Player ${idx + 1}",
                                onValueChange = { if (it.length <= 12) seatNames[idx] = it },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = TextWhite,
                                    unfocusedTextColor = TextWhite,
                                    focusedBorderColor = col.primaryColor,
                                    unfocusedBorderColor = Color.White.copy(0.18f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isBot) AccentPurple.copy(0.25f) else AccentEmerald.copy(0.25f))
                                    .clickable { seatBots[idx] = !isBot }
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (isBot) "BOT" else "HUMAN",
                                    color = if (isBot) AccentPurple else AccentEmerald,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                    }
                }

                Text("ENTRY STAKE", color = TextMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0, 250, 1000).forEach { s ->
                        val active = stake == s
                        val canAfford = s == 0 || userProfile.coins >= s
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) PrimaryGold.copy(0.25f) else Color(0xFF041F1C))
                                .border(1.dp, if (active) PrimaryGold else Color.White.copy(0.12f), RoundedCornerShape(8.dp))
                                .clickable(enabled = canAfford) { stake = s }
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = if (s == 0) "Free" else "$s",
                                color = if (active) PrimaryGold else TextWhite,
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            GamingButton(
                text = "START SNAK LUDU",
                icon = "DICE",
                onClick = {
                    val seats = if (isPassPlay) {
                        colors.mapIndexed { idx, col ->
                            SeatConfig(
                                color = col,
                                name = seatNames[idx]?.trim()?.ifBlank { "Player ${idx + 1}" } ?: "Player ${idx + 1}",
                                isAI = seatBots[idx] ?: false,
                                avatarId = idx + 1
                            )
                        }
                    } else null
                    onStart(playerCount, ruleVariant, seats, stake)
                },
                testTag = "snake_start_match_button"
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        }
    )
}
