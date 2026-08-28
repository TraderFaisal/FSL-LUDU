package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.LudoViewModel

@Composable
fun LudoGameScreen(
    viewModel: LudoViewModel,
    onGameOver: () -> Unit,
    onExitGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gameState by viewModel.gameState.collectAsState()
    var showPauseDialog by remember { mutableStateOf(false) }
    var showChatDialog by remember { mutableStateOf(false) }

    val activePlayer = gameState.currentPlayer
    val isMyTurn = activePlayer?.let { !it.isAI } ?: false
    val canRoll = isMyTurn && gameState.gamePhase == GamePhase.WAITING_FOR_DICE_ROLL

    LaunchedEffect(gameState.isGameOver) {
        if (gameState.isGameOver) {
            onGameOver()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ludo_game_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Top Bar: Match Info & Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pause / Exit Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .clickable { showPauseDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("game_pause_button")
                ) {
                    Text(text = "⏸ MENU", color = CoinGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Match Mode & Room
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = gameState.mode.displayName.uppercase(),
                        color = AccentBlue,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "ROOM: ${gameState.roomCode}",
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }

                // Chat Emoji Trigger
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .clickable { showChatDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("game_chat_button")
                ) {
                    Text(text = "💬 CHAT", color = TextWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // 2. Top Player Badges (Green / Yellow)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val greenPlayer = gameState.players.find { it.color == PlayerColor.GREEN }
                val yellowPlayer = gameState.players.find { it.color == PlayerColor.YELLOW }

                if (greenPlayer != null) {
                    PlayerBadge(
                        player = greenPlayer,
                        isCurrentTurn = activePlayer?.color == PlayerColor.GREEN,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        recentReaction = gameState.recentReaction
                    )
                } else {
                    Spacer(modifier = Modifier.width(100.dp))
                }

                if (yellowPlayer != null) {
                    PlayerBadge(
                        player = yellowPlayer,
                        isCurrentTurn = activePlayer?.color == PlayerColor.YELLOW,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        recentReaction = gameState.recentReaction
                    )
                } else {
                    Spacer(modifier = Modifier.width(100.dp))
                }
            }

            // 3. Action / Event Banner
            if (gameState.lastActionBanner != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                        .border(1.dp, CoinGold.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = gameState.lastActionBanner ?: "",
                        color = CoinGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 4. Center Ludo Board Canvas
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                LudoBoardCanvas(
                    players = gameState.players,
                    selectableTokenIds = gameState.selectableTokenIds,
                    activePlayerColor = activePlayer?.color ?: PlayerColor.RED,
                    onTokenClicked = { tokenId ->
                        viewModel.selectTokenToMove(tokenId)
                    }
                )
            }

            // 5. Bottom Player Badges (Red / Blue)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val redPlayer = gameState.players.find { it.color == PlayerColor.RED }
                val bluePlayer = gameState.players.find { it.color == PlayerColor.BLUE }

                if (redPlayer != null) {
                    PlayerBadge(
                        player = redPlayer,
                        isCurrentTurn = activePlayer?.color == PlayerColor.RED,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        recentReaction = gameState.recentReaction
                    )
                } else {
                    Spacer(modifier = Modifier.width(100.dp))
                }

                if (bluePlayer != null) {
                    PlayerBadge(
                        player = bluePlayer,
                        isCurrentTurn = activePlayer?.color == PlayerColor.BLUE,
                        turnTimeRemaining = gameState.turnTimerSeconds,
                        recentReaction = gameState.recentReaction
                    )
                } else {
                    Spacer(modifier = Modifier.width(100.dp))
                }
            }

            // 6. Active Turn & Dice Controls Area
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceCard)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Turn prompt text
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isMyTurn) "YOUR TURN" else "${activePlayer?.name?.uppercase()}'S TURN",
                        color = if (isMyTurn) CoinGold else AccentBlue,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = when (gameState.gamePhase) {
                            GamePhase.WAITING_FOR_DICE_ROLL -> if (isMyTurn) "Tap dice to roll" else "Rolling dice..."
                            GamePhase.WAITING_FOR_TOKEN_SELECTION -> if (isMyTurn) "Tap glowing piece to move" else "Selecting piece..."
                            GamePhase.ANIMATING_MOVE -> "Moving piece..."
                            GamePhase.TURN_END -> "Passing turn..."
                            GamePhase.GAME_OVER -> "Game Completed!"
                        },
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }

                // 3D Rolling Dice
                Animated3DDice(
                    value = gameState.diceValue,
                    isRolling = gameState.isDiceRolling,
                    playerColor = activePlayer?.color ?: PlayerColor.RED,
                    isMyTurn = isMyTurn,
                    canRoll = canRoll,
                    onRollClicked = {
                        viewModel.rollDice()
                    }
                )
            }
        }

        // Quick Chat Dialog
        if (showChatDialog) {
            QuickChatDialog(
                onDismiss = { showChatDialog = false },
                onReactionSelected = { msg, emoji ->
                    viewModel.sendQuickReaction(msg, emoji)
                }
            )
        }

        // In-game Menu / Pause Dialog
        if (showPauseDialog) {
            Dialog(onDismissRequest = { showPauseDialog = false }) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CoinGold.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = "🎮 GAME MENU", color = CoinGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)

                        GamingButton(
                            text = "RESUME GAME",
                            onClick = { showPauseDialog = false },
                            modifier = Modifier.fillMaxWidth()
                        )

                        GamingButton(
                            text = "LEAVE MATCH",
                            onClick = {
                                showPauseDialog = false
                                onExitGame()
                            },
                            gradient = Brush.horizontalGradient(listOf(Color(0xFFEF4444), Color(0xFFDC2626))),
                            textColor = Color.White,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
