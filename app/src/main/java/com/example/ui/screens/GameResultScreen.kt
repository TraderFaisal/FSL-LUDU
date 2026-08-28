package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.ui.components.ConfettiCelebration
import com.example.ui.components.GamingButton
import com.example.ui.theme.*
import com.example.ui.viewmodel.LudoViewModel

@Composable
fun GameResultScreen(
    viewModel: LudoViewModel,
    onPlayAgain: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gameState by viewModel.gameState.collectAsState()
    val profile by viewModel.repository.userProfile.collectAsState()

    val winner = gameState.winnersList.firstOrNull()
    val isUserWinner = winner?.id == profile.id

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .padding(24.dp)
            .testTag("game_result_screen"),
        contentAlignment = Alignment.Center
    ) {
        if (isUserWinner) {
            ConfettiCelebration()
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize()
        ) {
            // Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 20.dp)
            ) {
                Text(
                    text = if (isUserWinner) "🏆 VICTORY!" else "GAME OVER",
                    color = if (isUserWinner) PrimaryGold else LudoRed,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp
                )
                Text(
                    text = if (isUserWinner) "You dominated the board!" else "${winner?.name ?: "Opponent"} won the match",
                    color = TextMuted,
                    fontSize = 14.sp
                )
            }

            // Winner Podium Box
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(2.dp, if (isUserWinner) PrimaryGold else SurfaceCardBorder, RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(if (isUserWinner) PrimaryGoldDark else SurfaceDark)
                        .border(2.dp, PrimaryGold, CircleShape)
                ) {
                    Text(text = if (isUserWinner) "👑" else "🎖️", fontSize = 36.sp)
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = winner?.name ?: "Champion",
                    color = TextWhite,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Rewards Earned
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    // Coins
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "🪙 REWARD", color = TextMuted, fontSize = 11.sp)
                        Text(
                            text = if (isUserWinner) "+1,000" else "+250",
                            color = CoinGold,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // XP
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = "⭐ XP EARNED", color = TextMuted, fontSize = 11.sp)
                        Text(
                            text = if (isUserWinner) "+300 XP" else "+75 XP",
                            color = AccentPurple,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Action Buttons
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                GamingButton(
                    text = "PLAY AGAIN",
                    onClick = onPlayAgain,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "result_play_again_btn"
                )

                GamingButton(
                    text = "MAIN MENU",
                    onClick = onHome,
                    gradient = Brush.horizontalGradient(listOf(SurfaceCard, SurfaceDark)),
                    textColor = TextWhite,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "result_home_btn"
                )
            }
        }
    }
}
