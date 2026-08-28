package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.model.UserProfile
import com.example.ui.components.GamingHeaderBar
import com.example.ui.theme.*

@Composable
fun HomeScreen(
    userProfile: UserProfile,
    onNavigate: (String) -> Unit,
    onPlayNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .testTag("home_screen")
    ) {
        // High Density Header
        GamingHeaderBar(
            userProfile = userProfile,
            onProfileClick = { onNavigate("profile") },
            onSettingsClick = { onNavigate("settings") },
            onNotificationsClick = { onNavigate("notifications") }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // High Density Hero Event Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .shadow(12.dp, RoundedCornerShape(24.dp), spotColor = AccentIndigo.copy(alpha = 0.5f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(HeroBannerGradient)
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp))
                    .clickable { onPlayNow() }
                    .testTag("hero_banner_play_now")
            ) {
                // Background subtle art / image
                Image(
                    painter = painterResource(id = R.drawable.img_ludo_hero_banner),
                    contentDescription = "Hero event banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.35f
                )

                // High Density Content
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Event Badge
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.3f))
                                .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(AccentEmerald)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SEASON 4 ARENA",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }

                        // Prize Pool Chip
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color(0xFFFBBF24).copy(alpha = 0.2f))
                                .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(text = "🪙 100K PRIZE", color = Color(0xFFFDE68A), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Column {
                        Text(
                            text = "GRAND VICTORY CHAMPIONSHIP",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.3.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Compete globally, roll double 6s, and climb the master ladder",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ends in 2d 14h",
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.White)
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "🎲 " + strings.playNow,
                                color = Color(0xFF4338CA),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            // High Density Mode Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BATTLE ARENAS",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = "🟢 1,420 Online",
                    color = AccentEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // 1. Play Now (Rose Gradient)
            HighDensityGameModeCard(
                title = strings.playNow,
                subtitle = "Fast 4-player classic Ludo match",
                icon = "🎲",
                badgeText = "QUICK PLAY",
                gradient = PlayNowGradient,
                accentColor = AccentRose,
                playerStat = "Instant Match",
                onClick = { onPlayNow() },
                testTag = "home_btn_play_now"
            )

            // 2. Play with Friends (Blue Gradient)
            HighDensityGameModeCard(
                title = strings.playWithFriends,
                subtitle = "Create private room or pass & play",
                icon = "👥",
                badgeText = "CUSTOM ROOM",
                gradient = FriendsGradient,
                accentColor = AccentBlue,
                playerStat = "2-4 Players",
                onClick = { onNavigate("game_mode_friends") },
                testTag = "home_btn_play_friends"
            )

            // 3. Online Multiplayer (Emerald Gradient)
            HighDensityGameModeCard(
                title = strings.onlineMultiplayer,
                subtitle = "Compete with players worldwide",
                icon = "🌐",
                badgeText = "RANKED",
                gradient = MultiplayerGradient,
                accentColor = AccentEmerald,
                playerStat = "Global Pool",
                onClick = { onNavigate("online_multiplayer") },
                testTag = "home_btn_online_multiplayer"
            )

            // 4. Play with AI (Amber/Orange Gradient)
            HighDensityGameModeCard(
                title = strings.playWithAI,
                subtitle = "Smart AI bot opponents offline",
                icon = "🤖",
                badgeText = "OFFLINE",
                gradient = AIGradient,
                accentColor = PrimaryGold,
                playerStat = "3 Bot Tiers",
                onClick = { onNavigate("game_mode_ai") },
                testTag = "home_btn_play_ai"
            )

            // 5. Tournaments
            HighDensityGameModeCard(
                title = strings.tournament,
                subtitle = "Knockout cup with massive prize pools",
                icon = "🏆",
                badgeText = "CUP TOURNAMENT",
                gradient = Brush.verticalGradient(listOf(Color(0xFF6366F1), Color(0xFF4338CA))),
                accentColor = AccentIndigo,
                playerStat = "100K Coins",
                onClick = { onNavigate("tournament") },
                testTag = "home_btn_tournaments"
            )

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Bottom Navigation Bar
        HomeBottomNavBar(
            onItemClicked = { route -> onNavigate(route) }
        )
    }
}

@Composable
private fun HighDensityGameModeCard(
    title: String,
    subtitle: String,
    icon: String,
    badgeText: String,
    gradient: Brush,
    accentColor: Color,
    playerStat: String,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(18.dp), spotColor = Color.Black.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(14.dp)
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            // Frosted Icon Container
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            ) {
                Text(text = icon, fontSize = 24.sp)
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.25f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = subtitle,
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "• $playerStat",
                        color = Color.White.copy(alpha = 0.95f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Text(text = "➔", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun HomeBottomNavBar(
    onItemClicked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val navItems = listOf(
        Triple("home", "🏠", strings.home),
        Triple("shop", "🛒", strings.shop),
        Triple("daily_rewards", "🎁", strings.dailyReward),
        Triple("leaderboard", "🏅", strings.leaderboard),
        Triple("friends", "👥", strings.friends),
        Triple("achievements", "🎯", strings.achievements)
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF0F172A))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .navigationBarsPadding()
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        navItems.forEach { (route, icon, label) ->
            val isSelected = route == "home"
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSelected) AccentBlue.copy(alpha = 0.15f) else Color.Transparent)
                    .clickable { onItemClicked(route) }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("nav_item_$route")
            ) {
                Text(text = icon, fontSize = 19.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    color = if (isSelected) AccentBlue else TextMuted,
                    fontSize = 10.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}
