package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.localization.LocalAppStrings
import com.example.model.DailyRewardDay
import com.example.ui.theme.*

@Composable
fun DailyRewardsScreen(
    dailyRewards: List<DailyRewardDay>,
    onClaimDay: (Int) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(16.dp)
            .testTag("daily_rewards_screen")
    ) {
        // High Density Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 16.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                    .clickable { onBack() }
            ) {
                Text(
                    text = "◀",
                    color = TextWhite,
                    fontSize = 14.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = strings.dailyReward,
                color = TextWhite,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            text = "Login daily to receive bonus coins and rare gems!",
            color = TextMuted,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(dailyRewards) { day ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (day.isToday) Color(0xFF1E293B) else Color(0xFF0F172A))
                        .border(
                            1.dp,
                            if (day.isToday) AccentBlue else if (day.isClaimed) AccentEmerald else Color.White.copy(alpha = 0.08f),
                            RoundedCornerShape(14.dp)
                        )
                        .clickable(enabled = day.isToday && !day.isClaimed) {
                            onClaimDay(day.dayNumber)
                        }
                        .padding(12.dp)
                ) {
                    Text(
                        text = "DAY ${day.dayNumber}",
                        color = if (day.isToday) AccentBlue else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(text = if (day.isSpecial) "🎁" else "🪙", fontSize = 26.sp)

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = "+${day.coins}",
                        color = CoinGold,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (day.gems > 0) {
                        Text(
                            text = "+${day.gems} 💎",
                            color = GemCyan,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val statusText = when {
                        day.isClaimed -> "CLAIMED ✓"
                        day.isToday -> "CLAIM!"
                        else -> "LOCKED"
                    }

                    Text(
                        text = statusText,
                        color = if (day.isToday) AccentBlue else if (day.isClaimed) AccentEmerald else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
