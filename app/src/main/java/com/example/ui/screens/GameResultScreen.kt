package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.GameMode
import com.example.model.MonetagPlacement
import com.example.ui.components.*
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
    val adSettings by viewModel.repository.adSettings.collectAsState()
    val postMatchAd = remember(adSettings) {
        viewModel.getMonetagPlacementConfig(MonetagPlacement.MATCH_RESULT)
    }

    val winner = gameState.winnersList.firstOrNull()
    val isPassAndPlay = gameState.mode == GameMode.PASS_AND_PLAY || gameState.mode == GameMode.TEAM_UP
    val isTeamVictory = gameState.isTeamMode && gameState.winningTeamId != null
    val winningTeamLabel = if (gameState.winningTeamId == 1) "TEAM ALPHA" else "TEAM BRAVO"
    val winningTeamColor = if (gameState.winningTeamId == 1) Color(0xFF38BDF8) else Color(0xFFFB7185)
    val userOnWinningTeam = isTeamVictory && gameState.players.any { it.id == profile.id && it.teamId == gameState.winningTeamId }
    val isUserWinner = winner?.id == profile.id || userOnWinningTeam || (isPassAndPlay && winner != null)
    val stakePool = if (gameState.stakeCoins > 0) gameState.stakeCoins * gameState.players.size else 0

    val rankedPlayers = remember(gameState.players, gameState.winnersList, gameState.isTeamMode, gameState.winningTeamId) {
        val winnerIds = gameState.winnersList.map { it.id }.toSet()
        val remaining = gameState.players
            .filter { !winnerIds.contains(it.id) }
            .sortedWith(
                compareByDescending<com.example.model.Player> {
                    if (gameState.isTeamMode && it.teamId == gameState.winningTeamId) 1 else 0
                }
                    .thenByDescending { it.finishedTokensCount }
                    .thenByDescending { p -> p.tokens.sumOf { it.stepCount } }
            )
        gameState.winnersList + remaining
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
            .testTag("game_result_screen"),
        contentAlignment = Alignment.Center
    ) {
        if (isUserWinner) {
            ConfettiCelebration(effectName = profile.equippedVictoryEffect)
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isUserWinner) {
                            AnimatedVectorGlyph(
                                imageVector = if (isTeamVictory) Icons.Rounded.Shield else Icons.Rounded.EmojiEvents,
                                contentDescription = "Victory Trophy",
                                tint = if (isTeamVictory) winningTeamColor else PrimaryGold,
                                size = 30.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = when {
                                isTeamVictory -> "$winningTeamLabel VICTORY!"
                                isPassAndPlay && winner != null -> "${winner.name.uppercase()} WINS!"
                                isUserWinner -> "VICTORY!"
                                else -> "GAME OVER"
                            },
                            color = when {
                                isTeamVictory -> winningTeamColor
                                isUserWinner -> PrimaryGold
                                else -> LudoRed
                            },
                            fontFamily = DisplayFontFamily,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp,
                            style = TextStyle(shadow = CrispUiTextShadow)
                        )
                    }
                    Text(
                        text = buildString {
                            append("${gameState.players.size}P ")
                            if (gameState.isTeamMode) append("Team ")
                            if (gameState.isSixPlayerBoard) append("Hex ")
                            append(gameState.variant.title)
                        },
                        color = Color(0xFFCBD5E1),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Champion Spotlight Card
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceCard)
                        .border(
                            2.dp,
                            when {
                                isTeamVictory -> winningTeamColor
                                isUserWinner -> PrimaryGold
                                else -> SurfaceCardBorder
                            },
                            RoundedCornerShape(22.dp)
                        )
                        .padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(winner?.color?.primaryColor?.copy(alpha = 0.25f) ?: PrimaryGoldDark)
                            .border(2.dp, winner?.color?.primaryColor ?: PrimaryGold, CircleShape)
                    ) {
                        if (isUserWinner) {
                            VectorCrownIcon(size = 34.dp, tint = CoinGold, animated = true)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.MilitaryTech,
                                contentDescription = "Rank Badge",
                                tint = SecondaryNeon,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = if (isTeamVictory) {
                            val teamNames = gameState.players
                                .filter { it.teamId == gameState.winningTeamId }
                                .joinToString(" & ") { it.name }
                            teamNames.ifBlank { winningTeamLabel }
                        } else {
                            winner?.name ?: "Champion"
                        },
                        color = TextWhite,
                        fontFamily = TitleFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val earnedReward = winner?.id == profile.id || userOnWinningTeam
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VectorCoinIcon(size = 13.dp, animated = false)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "REWARD", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = "+${if (earnedReward) 1000 + stakePool else 250}",
                                color = CoinGold,
                                fontFamily = MonoFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = AccentPurple,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "XP EARNED", color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = if (earnedReward) "+350 XP" else "+80 XP",
                                color = AccentPurple,
                                fontFamily = MonoFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SurfaceDark)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        ResultMetric("Turns", "${gameState.turnCount}")
                        ResultMetric("Rolls", "${gameState.totalRolls}")
                        ResultMetric("Sixes", "${gameState.totalSixesInMatch}")
                        ResultMetric("Captures", "${gameState.totalCapturesInMatch}")
                    }
                }

                // Full 1st - 6th Place Podium Standings
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (gameState.isTeamMode) "TEAM PODIUM STANDINGS" else "MATCH PODIUM STANDINGS",
                        color = Color(0xFFCBD5E1),
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    rankedPlayers.forEachIndexed { idx, p ->
                        val isWinnerRow = if (isTeamVictory) p.teamId == gameState.winningTeamId else idx == 0
                        val rankColor = when (idx) {
                            0 -> PrimaryGold
                            1 -> Color(0xFFE2E8F0)
                            2 -> Color(0xFFF59E0B)
                            else -> Color(0xFFCBD5E1)
                        }
                        val stepsSum = p.tokens.sumOf { it.stepCount }
                        val teamBadgeColor = if (p.teamId == 1) Color(0xFF38BDF8) else Color(0xFFFB7185)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isWinnerRow) PrimaryGold.copy(alpha = 0.14f) else SurfaceDark)
                                .border(
                                    1.2.dp,
                                    if (isWinnerRow) PrimaryGold.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.08f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "#${idx + 1}",
                                color = rankColor,
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.width(34.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(p.color.primaryColor)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${p.name}${if (p.isAI) " (Bot)" else ""}",
                                color = TextWhite,
                                fontFamily = TitleFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (p.teamId != null) {
                                Text(
                                    text = if (p.teamId == 1) "T-A" else "T-B",
                                    color = teamBadgeColor,
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(teamBadgeColor.copy(alpha = 0.2f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = "${p.finishedTokensCount}/4 Home • ${stepsSum}st",
                                color = Color(0xFFCBD5E1),
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp)
            ) {
                if (postMatchAd != null) {
                    MonetagAdSlotBanner(
                        config = postMatchAd,
                        onTriggered = { pl, clicked, err -> viewModel.recordMonetagTrigger(pl, clicked, err) }
                    )
                }
                GamingButton(
                    text = "PLAY AGAIN",
                    icon = "DICE",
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

@Composable
private fun ResultMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, color = TextWhite, fontFamily = MonoFontFamily, fontSize = 15.sp, fontWeight = FontWeight.Black)
        Text(text = label, color = Color(0xFFCBD5E1), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}
