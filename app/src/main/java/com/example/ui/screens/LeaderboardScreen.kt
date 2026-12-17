package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.model.LeaderboardEntry
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorCrownIcon
import com.example.ui.theme.*

@Composable
fun LeaderboardScreen(
    leaderboard: List<LeaderboardEntry>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableStateOf("Global") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("leaderboard_screen")
    ) {
        // High Density Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                    .clickable { onBack() }
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = strings.leaderboard,
                color = TextWhite,
                fontSize = 20.sp,
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold
            )
        }

        // Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCard)
                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                .padding(4.dp)
        ) {
            listOf("Global", "Bangladesh", "Friends").forEach { tab ->
                val isSelected = selectedTab == tab
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) AccentBlue else Color.Transparent)
                        .clickable { selectedTab = tab }
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = tab,
                        color = if (isSelected) Color.White else TextMuted,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Leaderboard List
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(leaderboard) { idx, entry ->
                val isTop3 = entry.rank in 1..3
                val rankColor = when (entry.rank) {
                    1 -> CoinGold
                    2 -> Color(0xFFE2E8F0)
                    3 -> Color(0xFFFB923C)
                    else -> TextMuted
                }

                StaggeredEntrance(index = idx) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isTop3) SurfaceCard else Color(0xFF0F172A))
                            .border(
                                1.dp,
                                if (isTop3) rankColor.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.05f),
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "#${entry.rank}",
                            color = rankColor,
                            fontSize = 15.sp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.width(34.dp)
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF0B1120))
                                .border(1.dp, rankColor.copy(alpha = 0.4f), CircleShape)
                        ) {
                            VectorCrownIcon(size = 18.dp, tint = rankColor)
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = entry.username,
                                    color = TextWhite,
                                    fontSize = 13.sp,
                                    fontFamily = TitleFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AnimatedSemanticIcon(
                                    iconKey = entry.country,
                                    tint = rankColor,
                                    size = 17.dp,
                                    animated = false
                                )
                            }
                            Text(
                                text = "Lv.${entry.level} • ${entry.wins} Wins",
                                color = TextMuted,
                                fontSize = 11.sp
                            )
                        }

                        Text(
                            text = "${entry.points} pts",
                            color = CoinGold,
                            fontSize = 13.sp,
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
