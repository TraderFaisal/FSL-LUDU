package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.model.AIDifficulty
import com.example.model.GameMode
import com.example.ui.components.GamingButton
import com.example.ui.theme.*

@Composable
fun GameModeScreen(
    initialMode: String, // "ai" or "friends"
    onStartGame: (mode: GameMode, playerCount: Int, difficulty: AIDifficulty) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var selectedPlayers by remember { mutableIntStateOf(4) }
    var selectedDifficulty by remember { mutableStateOf(AIDifficulty.MEDIUM) }
    val isAI = initialMode == "ai"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(16.dp)
            .testTag("game_mode_screen"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Header
        Column {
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
                    text = if (isAI) strings.playWithAI else strings.classicLudo,
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // 1. Select Number of Players
            Text(
                text = "SELECT PLAYERS",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(2, 3, 4).forEach { count ->
                    val isSelected = selectedPlayers == count
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) AccentBlue else SurfaceCard)
                            .border(
                                1.dp,
                                if (isSelected) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedPlayers = count }
                            .padding(vertical = 14.dp)
                            .testTag("player_count_btn_$count")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$count",
                                color = if (isSelected) Color.White else TextWhite,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "Players",
                                color = if (isSelected) Color.White.copy(alpha = 0.8f) else TextMuted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 2. Select AI Difficulty (if AI mode)
            if (isAI) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "AI BOT STRATEGY",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    listOf(
                        Triple(AIDifficulty.EASY, strings.easy, "🟢"),
                        Triple(AIDifficulty.MEDIUM, strings.medium, "🟡"),
                        Triple(AIDifficulty.HARD, strings.hard, "🔴")
                    ).forEach { (diff, label, emoji) ->
                        val isSelected = selectedDifficulty == diff
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) AccentEmerald.copy(alpha = 0.2f) else SurfaceCard)
                                .border(
                                    1.dp,
                                    if (isSelected) AccentEmerald else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedDifficulty = diff }
                                .padding(vertical = 12.dp)
                                .testTag("ai_diff_btn_${diff.name.lowercase()}")
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = emoji, fontSize = 18.sp)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = label,
                                    color = if (isSelected) AccentEmerald else TextWhite,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            // Board Rules Preview
            Spacer(modifier = Modifier.height(18.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                    .padding(14.dp)
            ) {
                Text(text = "📜 OFFICIAL MATCH RULES", color = CoinGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = "• Roll 6 to bring token onto the track", color = TextMuted, fontSize = 11.sp)
                Text(text = "• Rolling 6 grants an extra turn (3 consecutive 6s skip)", color = TextMuted, fontSize = 11.sp)
                Text(text = "• Capture opponent pieces on non-safe cells", color = TextMuted, fontSize = 11.sp)
                Text(text = "• 8 Star Safe Zones protect your tokens", color = TextMuted, fontSize = 11.sp)
            }
        }

        // Start Button
        GamingButton(
            text = "START MATCH",
            onClick = {
                val mode = if (isAI) GameMode.PLAY_WITH_AI else when (selectedPlayers) {
                    2 -> GameMode.CLASSIC_2P
                    3 -> GameMode.CLASSIC_3P
                    else -> GameMode.CLASSIC_4P
                }
                onStartGame(mode, selectedPlayers, selectedDifficulty)
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            testTag = "start_game_button"
        )
    }
}
