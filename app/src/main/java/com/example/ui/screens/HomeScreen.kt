package com.example.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.example.core.localization.LocalAppStrings
import com.example.model.AdSettingRecord
import com.example.model.AppSettingsCloud
import com.example.model.MonetagPlacement
import com.example.model.UserProfile
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    appSettings: AppSettingsCloud = AppSettingsCloud(),
    isGuestMode: Boolean = false,
    onUpgradeToGoogle: () -> Unit = {},
    canFreeSpinToday: Boolean = false,
    readyMissionsCount: Int = 0,
    monetagConfig: AdSettingRecord? = null,
    onMonetagTriggered: (MonetagPlacement, Boolean, String?) -> Unit = { _, _, _ -> },
    onNavigate: (String) -> Unit,
    onPlayNow: () -> Unit,
    onOpenAiCoach: () -> Unit = {},
    onOpenSupport: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var showRulesDialog by remember { mutableStateOf(false) }

    val navTabs = remember(strings) {
        listOf(
            KingNavTab("home", strings.home.uppercase(), Icons.Rounded.Home),
            KingNavTab("missions", "EVENT", Icons.Rounded.EventAvailable),
            KingNavTab("board_studio", "BOARDS", Icons.Rounded.GridView, badge = "NEW"),
            KingNavTab("dice_studio", "DICE FX", Icons.Rounded.Casino),
            KingNavTab("friends", "SOCIAL", Icons.Rounded.Forum)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawLudoMosaicBackdrop() }
            .statusBarsPadding()
            .testTag("home_screen")
    ) {
        LudoKingTopHeader(
            userProfile = userProfile,
            unreadCount = if (readyMissionsCount > 0) readyMissionsCount else 1,
            onProfileClick = { onNavigate("profile") },
            onSettingsClick = { onNavigate("settings") },
            onNotificationsClick = { onNavigate("notifications") },
            onShopClick = { onNavigate("shop") }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isGuestMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF102447).copy(alpha = 0.92f))
                        .border(1.dp, PrimaryGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                        .clickable { onUpgradeToGoogle() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("home_guest_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = "Guest Mode",
                            tint = PrimaryGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Guest Mode • Local play active",
                            color = TextWhite,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "SIGN IN",
                        color = PrimaryGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (appSettings.activeAnnouncement.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A2859).copy(alpha = 0.92f))
                        .border(1.dp, PrimaryGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("home_announcement_banner")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Campaign,
                        contentDescription = "Announcement",
                        tint = PrimaryGold,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = appSettings.activeAnnouncement,
                        color = TextWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Hero Centerpiece flanked by Left & Right Floating Action Rails (Exact Ludo King Reference!)
            StaggeredEntrance(index = 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left Side Rail: Paid Plans, VIP Crown, History, AI Coach
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(62.dp)
                    ) {
                        SideFloatingBadge(
                            label = "PLANS",
                            iconKey = "VIP",
                            accent = Color(0xFFFACC15),
                            onClick = {
                                if (appSettings.paidPlansEnabled) {
                                    onNavigate("shop_paid_plans")
                                } else {
                                    Toast.makeText(context, "Paid Plans are currently disabled by Admin", Toast.LENGTH_SHORT).show()
                                }
                            },
                            testTag = "hub_paid_plans"
                        )
                        SideFloatingBadge(
                            label = "STORE",
                            iconKey = "CROWN",
                            accent = Color(0xFFFDE047),
                            onClick = { onNavigate("shop") },
                            testTag = "hub_vip_store"
                        )
                        SideFloatingBadge(
                            label = "HISTORY",
                            iconKey = "HISTORY",
                            accent = SecondaryNeon,
                            onClick = { onNavigate("match_history") },
                            testTag = "hub_match_history"
                        )
                        SideFloatingBadge(
                            label = "AI COACH",
                            iconKey = "FIRE",
                            accent = if (appSettings.aiEnabled) SecondaryNeon else TextMuted,
                            onClick = {
                                if (appSettings.aiEnabled) {
                                    onOpenAiCoach()
                                } else {
                                    Toast.makeText(context, "AI Coach is currently disabled by Admin", Toast.LENGTH_SHORT).show()
                                }
                            },
                            testTag = "hub_ai_coach"
                        )
                    }

                    // Centerpiece Ludo King Logo + 3D Board & Pawns
                    LudoKingHeroEmblem(
                        onClick = onPlayNow,
                        modifier = Modifier.weight(1f)
                    )

                    // Right Side Rail: Boards, Dice FX, Missions, Rules ?
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(62.dp)
                    ) {
                        SideFloatingBadge(
                            label = "BOARDS",
                            iconKey = "BOARD",
                            accent = SecondaryNeon,
                            onClick = { onNavigate("board_studio") },
                            testTag = "hub_board_studio"
                        )
                        SideFloatingBadge(
                            label = "DICE FX",
                            iconKey = "DICE",
                            accent = Color(0xFFE2136E),
                            onClick = { onNavigate("dice_studio") },
                            testTag = "hub_dice_studio"
                        )
                        SideFloatingBadge(
                            label = if (readyMissionsCount > 0) "$readyMissionsCount READY" else "QUESTS",
                            iconKey = "STAR",
                            accent = AccentEmerald,
                            onClick = { onNavigate("missions") },
                            testTag = "hub_missions"
                        )
                        SideFloatingBadge(
                            label = "RULES",
                            iconKey = "BOOK",
                            accent = CoinGold,
                            onClick = { showRulesDialog = true },
                            testTag = "hub_how_to_play"
                        )
                        SideFloatingBadge(
                            label = "SUPPORT",
                            iconKey = "SHIELD",
                            accent = AccentEmerald,
                            onClick = onOpenSupport,
                            testTag = "hub_support_center"
                        )
                    }
                }
            }

            // Row 1: 3 Glossy Blue & Gold Tiles — ONLINE | TEAM UP (2v2 / 3v3) | FRIENDS
            StaggeredEntrance(index = 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LudoKingModeTile(
                        title = "ONLINE",
                        playerStat = if (appSettings.onlineMultiplayerEnabled) "Players: 91,540" else "Disabled",
                        onClick = {
                            if (appSettings.onlineMultiplayerEnabled) {
                                onNavigate("online_multiplayer")
                            } else {
                                Toast.makeText(context, "Online Multiplayer is currently disabled by Admin", Toast.LENGTH_SHORT).show()
                            }
                        },
                        testTag = "home_btn_online_multiplayer",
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
                        title = "TEAM UP",
                        playerStat = if (appSettings.teamModeEnabled) "Players: 1,488" else "Disabled",
                        badgePill = "2v2 / 3v3",
                        onClick = {
                            if (appSettings.teamModeEnabled) {
                                onNavigate("game_mode_team")
                            } else {
                                Toast.makeText(context, "Team Up mode is currently disabled by Admin", Toast.LENGTH_SHORT).show()
                            }
                        },
                        testTag = "home_btn_team_up",
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Place, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                            Icon(Icons.Rounded.Shield, null, tint = Color(0xFFFEF08A), modifier = Modifier.size(28.dp))
                            Icon(Icons.Rounded.Place, null, tint = LudoRed, modifier = Modifier.size(18.dp))
                        }
                    }

                    LudoKingModeTile(
                        title = "FRIENDS",
                        playerStat = "Players: 4,275",
                        onClick = { onNavigate("game_mode_friends") },
                        testTag = "home_btn_play_friends",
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
            }

            // Row 2: 2 Wide Glossy Tiles — COMPUTER (VS AI) & PASS N PLAY (2-6P)
            StaggeredEntrance(index = 2) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LudoKingModeTile(
                        title = "COMPUTER",
                        onClick = { onNavigate("game_mode_ai") },
                        testTag = "home_btn_play_ai",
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
                                color = Color(0xFF1E293B),
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    LudoKingModeTile(
                        title = "PASS N PLAY",
                        onClick = { onNavigate("game_mode_pass_play") },
                        testTag = "home_btn_pass_play",
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.Person, null, tint = Color(0xFFFDE047), modifier = Modifier.size(26.dp))
                            VectorBoardMiniIcon(size = 24.dp, tint = Color.White, animated = false)
                            Icon(Icons.Rounded.Person, null, tint = Color(0xFFFDE047), modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }

            // Row 3: Dice Studio (Left Circle) | TOURNAMENT Emblem (Center) | SNAKES & LADDERS (Right Circle)
            StaggeredEntrance(index = 3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 460.dp)
                        .padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularGoldEmblemButton(
                        label = "DICE FX",
                        onClick = { onNavigate("dice_studio") },
                        testTag = "home_btn_dice_cup"
                    ) {
                        VectorDiceMiniIcon(size = 34.dp, tint = Color(0xFFFDE047), animated = true)
                    }

                    // Prominent Tournament Shield Emblem matching Reference Photo 1
                    val tourneyInteraction = remember { MutableInteractionSource() }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springBounceClick(tourneyInteraction)
                            .clickable(interactionSource = tourneyInteraction, indication = null) {
                                if (appSettings.tournamentEnabled) {
                                    onNavigate("tournament")
                                } else {
                                    Toast.makeText(context, "Tournaments are currently disabled by Admin", Toast.LENGTH_SHORT).show()
                                }
                            }
                            .testTag("home_btn_tournaments")
                    ) {
                        VectorCrownIcon(size = 28.dp, tint = CoinGold, animated = true)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .shadow(8.dp, RoundedCornerShape(10.dp))
                                .clip(RoundedCornerShape(10.dp))
                                .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309))))
                                .border(2.dp, Color(0xFF0A2859), RoundedCornerShape(10.dp))
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "TOURNAMENT",
                                color = Color(0xFF0A244B),
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }

                    // Right Circular Button -> SNAKES AND LADDERS ("Snak Ludu") Mode!
                    CircularGoldEmblemButton(
                        label = "SNAK LUDU",
                        onClick = {
                            if (appSettings.snakeLudoEnabled) {
                                onNavigate("snake_ludo_lobby")
                            } else {
                                Toast.makeText(context, "Snake Ludo is currently disabled by Admin", Toast.LENGTH_SHORT).show()
                            }
                        },
                        testTag = "home_btn_snake_ludo"
                    ) {
                        SnakeAndLadderIconBadge(size = 42.dp)
                    }
                }
            }

            // Season Pass / Claim Banner + Bottom Corner FREE & SPIN Rewards
            StaggeredEntrance(index = 4) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Bottom-Left FREE Daily Chest
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF07234F).copy(alpha = 0.85f))
                            .border(1.5.dp, Color(0xFFFACC15), RoundedCornerShape(14.dp))
                            .clickable { onNavigate("daily_rewards") }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("home_btn_free_daily")
                    ) {
                        Text(
                            text = "FREE",
                            color = Color(0xFFFACC15),
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
                        )
                        VectorCoinIcon(size = 24.dp, animated = true)
                        Text(
                            text = "REWARD",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
                        )
                    }

                    // Center Gold SEASON CLAIM Banner
                    val claimInteraction = remember { MutableInteractionSource() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .springBounceClick(claimInteraction)
                            .shadow(8.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B))))
                            .border(2.dp, Color(0xFF78350F), RoundedCornerShape(16.dp))
                            .clickable(interactionSource = claimInteraction, indication = null) {
                                onNavigate("missions")
                            }
                            .padding(horizontal = 14.dp, vertical = 9.dp)
                            .testTag("home_btn_season_claim")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF6D28D9))
                                .border(1.dp, Color.White, RoundedCornerShape(8.dp))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "S4",
                                color = Color(0xFFFDE047),
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (readyMissionsCount > 0) "CLAIM ($readyMissionsCount)" else "CLAIM",
                            color = Color(0xFF451A03),
                            fontFamily = DisplayFontFamily,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp
                        )
                    }

                    // Bottom-Right SPIN Wheel
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF07234F).copy(alpha = 0.85f))
                            .border(1.5.dp, if (canFreeSpinToday) AccentEmerald else Color(0xFFFACC15), RoundedCornerShape(14.dp))
                            .clickable { onNavigate("spin_wheel") }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("hub_spin_wheel")
                    ) {
                        VectorSpinWheelIcon(size = 26.dp, animated = true)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (canFreeSpinToday) "FREE SPIN" else "SPIN",
                            color = if (canFreeSpinToday) Color(0xFF4ADE80) else Color(0xFFFDE047),
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
                        )
                    }
                }
            }

            if (monetagConfig != null) {
                MonetagAdSlotBanner(
                    config = monetagConfig,
                    onTriggered = onMonetagTriggered,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(4.dp))
        }

        LudoKingBottomNavBar(
            tabs = navTabs,
            selectedRoute = "home",
            barColor = Color(0xFF0A3987),
            activeTabColor = Color(0xFF2563EB),
            onTabClicked = { route -> onNavigate(route) }
        )
    }

    if (showRulesDialog) {
        HowToPlayGuideDialog(onDismiss = { showRulesDialog = false })
    }
}
