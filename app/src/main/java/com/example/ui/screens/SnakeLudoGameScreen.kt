package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.LudoViewModel

@Composable
fun SnakeLudoGameScreen(
    viewModel: LudoViewModel,
    onOpenDiceStudio: () -> Unit,
    onPlayAgain: () -> Unit,
    onExitToLobby: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.snakeLudoController.state.collectAsState()
    val userProfile by viewModel.repository.userProfile.collectAsState()

    var showExitConfirm by remember { mutableStateOf(false) }
    var showLogDialog by remember { mutableStateOf(false) }
    var showRulesDialog by remember { mutableStateOf(false) }
    var isSoundOn by remember { mutableStateOf(viewModel.soundManager.isSoundEnabled) }

    val currentPlayer = state.currentPlayer
    val isHumanTurn = currentPlayer != null && !currentPlayer.isAI && !state.isAutoPilot
    val canHumanRoll = isHumanTurn &&
        !state.isDiceRolling &&
        !state.isAnimatingMove &&
        !state.isGameOver &&
        state.matchStatus == MatchStatus.ACTIVE

    val players = state.players
    val topLeftPlayer = players.getOrNull(0)
    val topRightPlayer = players.getOrNull(1)
    val bottomLeftPlayer = players.getOrNull(2)
    val bottomRightPlayer = players.getOrNull(3)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind { drawSnakeLudoMosaicBackdrop() }
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("snake_ludo_game_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // 1. Top Control Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF004D40))
                            .border(1.dp, Color(0xFFFACC15).copy(0.6f), RoundedCornerShape(10.dp))
                            .clickable { showExitConfirm = true }
                            .testTag("snake_game_exit_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Exit", tint = Color.White, modifier = Modifier.size(18.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF004D40))
                            .border(1.dp, Color(0xFFFACC15).copy(0.65f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        SnakeAndLadderIconBadge(size = 18.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Column {
                            Text(
                                text = "SNAK LUDU • ${players.size}P",
                                color = Color(0xFFFACC15),
                                fontFamily = DisplayFontFamily,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = buildString {
                                    append("T${state.turnCount} • ")
                                    if (state.roomId.isNotBlank()) append("${state.roomId.take(12)} • ")
                                    append(state.ruleVariant.title)
                                },
                                color = Color(0xFFA7F3D0),
                                fontFamily = MonoFontFamily,
                                fontSize = 8.sp
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    SnakeToolButton(
                        vector = if (state.isFastMode) Icons.Rounded.Bolt else Icons.Rounded.Speed,
                        label = "Fast",
                        isActive = state.isFastMode,
                        testTag = "snake_fast_toggle"
                    ) { viewModel.snakeLudoController.toggleFastMode() }

                    SnakeToolButton(
                        vector = Icons.Rounded.Casino,
                        label = "Dice FX",
                        isActive = false,
                        testTag = "snake_dice_studio"
                    ) { onOpenDiceStudio() }

                    SnakeToolButton(
                        vector = if (state.isAutoPilot) Icons.Rounded.SmartToy else Icons.Rounded.SportsEsports,
                        label = "Auto",
                        isActive = state.isAutoPilot,
                        testTag = "snake_autopilot_toggle"
                    ) { viewModel.snakeLudoController.toggleAutoPilot() }

                    SnakeToolButton(
                        vector = Icons.Rounded.History,
                        label = "Log",
                        isActive = false,
                        testTag = "snake_log_btn"
                    ) { showLogDialog = true }

                    SnakeToolButton(
                        vector = if (isSoundOn) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        label = "Sound",
                        isActive = !isSoundOn,
                        testTag = "snake_sound_toggle"
                    ) {
                        isSoundOn = !isSoundOn
                        viewModel.soundManager.isSoundEnabled = isSoundOn
                    }

                    SnakeToolButton(
                        vector = Icons.Rounded.HelpOutline,
                        label = "Rules",
                        isActive = false,
                        testTag = "snake_rules_btn"
                    ) { showRulesDialog = true }
                }
            }

            // 2. Live Action Event Banner
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 26.dp)
            ) {
                val bannerColor = when (state.lastEventType) {
                    SnakeEventType.LADDER -> AccentEmerald
                    SnakeEventType.SNAKE -> LudoRed
                    SnakeEventType.WIN -> CoinGold
                    SnakeEventType.SIX_BONUS -> SecondaryNeon
                    else -> Color(0xFFFACC15)
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.lastEventBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Text(
                        text = state.lastEventBanner ?: "",
                        color = bannerColor,
                        fontFamily = TitleFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF041F1C).copy(alpha = 0.88f))
                            .border(1.dp, bannerColor.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // 3. Top Docks + 10x10 Board + Bottom Docks (Per-Player Dedicated Animated3DDice!)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                // Top Player Docks (P1 Left & P2 Right)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SnakePlayerDockCard(
                        player = topLeftPlayer,
                        isCurrentTurn = topLeftPlayer != null && currentPlayer?.id == topLeftPlayer.id,
                        isDiceRolling = state.isDiceRolling,
                        canRoll = canHumanRoll && topLeftPlayer?.id == currentPlayer?.id,
                        diceSkinName = userProfile.equippedDiceSkin,
                        diceColorName = userProfile.equippedDiceColor,
                        diceAnimName = userProfile.equippedDiceAnim,
                        isLeft = true,
                        onRollClicked = { viewModel.snakeLudoController.rollDice() },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    SnakePlayerDockCard(
                        player = topRightPlayer,
                        isCurrentTurn = topRightPlayer != null && currentPlayer?.id == topRightPlayer.id,
                        isDiceRolling = state.isDiceRolling,
                        canRoll = canHumanRoll && topRightPlayer?.id == currentPlayer?.id,
                        diceSkinName = userProfile.equippedDiceSkin,
                        diceColorName = userProfile.equippedDiceColor,
                        diceAnimName = userProfile.equippedDiceAnim,
                        isLeft = false,
                        onRollClicked = { viewModel.snakeLudoController.rollDice() },
                        modifier = Modifier.weight(1f)
                    )
                }

                // 10x10 Snakes & Ladders Board Canvas
                SnakeLudoBoardCanvas(
                    players = players,
                    currentTurnPlayerId = currentPlayer?.id,
                    ladders = state.ladders,
                    snakes = state.snakes,
                    activeHighlightLadder = state.activeHighlightLadder,
                    activeHighlightSnake = state.activeHighlightSnake,
                    tokenSkinName = userProfile.equippedTokenSkin
                )

                // Bottom Player Docks (P3 Left & P4 Right — shown when 3-4 players)
                if (players.size > 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SnakePlayerDockCard(
                            player = bottomLeftPlayer,
                            isCurrentTurn = bottomLeftPlayer != null && currentPlayer?.id == bottomLeftPlayer.id,
                            isDiceRolling = state.isDiceRolling,
                            canRoll = canHumanRoll && bottomLeftPlayer?.id == currentPlayer?.id,
                            diceSkinName = userProfile.equippedDiceSkin,
                            diceColorName = userProfile.equippedDiceColor,
                            diceAnimName = userProfile.equippedDiceAnim,
                            isLeft = true,
                            onRollClicked = { viewModel.snakeLudoController.rollDice() },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        SnakePlayerDockCard(
                            player = bottomRightPlayer,
                            isCurrentTurn = bottomRightPlayer != null && currentPlayer?.id == bottomRightPlayer.id,
                            isDiceRolling = state.isDiceRolling,
                            canRoll = canHumanRoll && bottomRightPlayer?.id == currentPlayer?.id,
                            diceSkinName = userProfile.equippedDiceSkin,
                            diceColorName = userProfile.equippedDiceColor,
                            diceAnimName = userProfile.equippedDiceAnim,
                            isLeft = false,
                            onRollClicked = { viewModel.snakeLudoController.rollDice() },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 4. Bottom Turn Progress Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF042622))
                    .border(
                        1.dp,
                        (currentPlayer?.color?.primaryColor ?: Color(0xFFFACC15)).copy(alpha = 0.55f),
                        RoundedCornerShape(14.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (state.isAutoPilot) "AUTO-PILOT ACTIVE"
                        else "${currentPlayer?.name?.uppercase() ?: "PLAYER"}'S TURN",
                        color = currentPlayer?.color?.primaryColor ?: Color(0xFFFACC15),
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 1
                    )
                    Text(
                        text = when {
                            state.isGameOver -> "Match complete!"
                            state.isDiceRolling -> "Rolling dice..."
                            state.isAnimatingMove -> "Moving token..."
                            canHumanRoll -> "Tap ${currentPlayer?.name}'s dice to roll!"
                            else -> "Waiting for ${currentPlayer?.name ?: "AI"}..."
                        },
                        color = TextMuted,
                        fontSize = 10.sp
                    )
                }

                // Mini tile progress counters for all players
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    players.forEach { p ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(p.color.primaryColor.copy(alpha = 0.18f))
                                .border(1.dp, p.color.primaryColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(p.color.primaryColor)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${p.position}",
                                color = Color.White,
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }

        // Victory Celebration Overlay
        if (state.isGameOver) {
            val winner = state.winners.firstOrNull()
            val userWon = winner?.id == userProfile.id || (state.mode == GameMode.PASS_AND_PLAY && winner != null)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.78f))
                    .padding(24.dp)
                    .testTag("snake_victory_overlay")
            ) {
                if (userWon) {
                    ConfettiCelebration(effectName = userProfile.equippedVictoryEffect)
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 400.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFF062C26))
                        .border(2.dp, Color(0xFFFACC15), RoundedCornerShape(22.dp))
                        .padding(22.dp)
                ) {
                    VectorCrownIcon(size = 44.dp, tint = CoinGold, animated = true)
                    Text(
                        text = "${winner?.name?.uppercase() ?: "WINNER"} WINS!",
                        color = CoinGold,
                        fontFamily = DisplayFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "Reached Square 100 in ${state.turnCount} turns!",
                        color = TextWhite,
                        fontSize = 13.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF041D19))
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${winner?.laddersClimbed ?: 0}", color = AccentEmerald, fontFamily = MonoFontFamily, fontWeight = FontWeight.Black)
                            Text("Ladders", color = TextMuted, fontSize = 10.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${winner?.snakesBitten ?: 0}", color = LudoRedLight, fontFamily = MonoFontFamily, fontWeight = FontWeight.Black)
                            Text("Snakes", color = TextMuted, fontSize = 10.sp)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${winner?.sixesRolled ?: 0}", color = CoinGold, fontFamily = MonoFontFamily, fontWeight = FontWeight.Black)
                            Text("Sixes", color = TextMuted, fontSize = 10.sp)
                        }
                    }

                    GamingButton(
                        text = "PLAY AGAIN",
                        icon = "DICE",
                        onClick = onPlayAgain,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "snake_play_again_btn"
                    )
                    TextButton(onClick = onExitToLobby) {
                        Text("Back to Snakes Lobby", color = Color(0xFFFACC15), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (state.matchStatus == MatchStatus.PAUSED && !state.isGameOver) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.76f))
                    .clickable(enabled = false) {}
                    .testTag("snake_match_paused_overlay")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .clip(RoundedCornerShape(18.dp))
                        .background(SurfaceCard)
                        .border(1.5.dp, Color(0xFFF59E0B), RoundedCornerShape(18.dp))
                        .padding(22.dp)
                ) {
                    Icon(Icons.Rounded.PauseCircle, contentDescription = "Match Paused", tint = Color(0xFFF59E0B), modifier = Modifier.size(44.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("MATCH PAUSED BY ADMIN", color = Color(0xFFF59E0B), fontFamily = DisplayFontFamily, fontSize = 16.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Dice and board state are locked until resumed.", color = TextMuted, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(onClick = { showExitConfirm = true }) {
                        Text("Leave Match", color = TextWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (state.matchStatus == MatchStatus.CANCELLED && !state.isGameOver) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = SurfaceCard,
            title = { Text("MATCH CANCELLED", color = LudoRed, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Black) },
            text = { Text(state.lastEventBanner ?: "This match was cancelled by an administrator.", color = TextWhite, fontSize = 13.sp) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.snakeLudoController.cancelJobs()
                        onExitToLobby()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed)
                ) {
                    Text("Back to Lobby", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showLogDialog) {
        AlertDialog(
            onDismissRequest = { showLogDialog = false },
            containerColor = SurfaceCard,
            title = { Text("SNAK LUDU MOVE LOG", color = CoinGold, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.moveLog.forEach { entry ->
                        Text(entry, color = TextWhite, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLogDialog = false }) { Text("Close", color = CoinGold) }
            }
        )
    }

    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            containerColor = SurfaceCard,
            title = { Text("HOW TO PLAY SNAK LUDU", color = CoinGold, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• Roll dice to climb from 1 to 100.", color = TextWhite, fontSize = 12.sp)
                    Text("• Land on Ladder bottom to jump UP!", color = AccentEmerald, fontSize = 12.sp)
                    Text("• Land on Snake head to slide DOWN!", color = LudoRedLight, fontSize = 12.sp)
                    Text("• Rolling 6 grants a bonus roll.", color = TextMuted, fontSize = 12.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { showRulesDialog = false }) { Text("OK", color = CoinGold) }
            }
        )
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            containerColor = SurfaceCard,
            title = { Text("Leave Match?", color = TextWhite, fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold) },
            text = { Text("Quit current Snakes & Ladders game?", color = TextMuted) },
            confirmButton = {
                Button(
                    onClick = {
                        showExitConfirm = false
                        viewModel.snakeLudoController.cancelJobs()
                        onExitToLobby()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LudoRed)
                ) { Text("Leave", color = Color.White, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) { Text("Stay", color = PrimaryGold) }
            }
        )
    }
}

@Composable
private fun SnakePlayerDockCard(
    player: SnakeLudoPlayer?,
    isCurrentTurn: Boolean,
    isDiceRolling: Boolean,
    canRoll: Boolean,
    diceSkinName: String,
    diceColorName: String,
    diceAnimName: String,
    isLeft: Boolean,
    onRollClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (player == null) {
        Spacer(modifier = modifier)
        return
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (isLeft) Arrangement.Start else Arrangement.End,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isCurrentTurn) Color(0xFF00796B) else Color(0xFF004D40).copy(alpha = 0.88f))
            .border(
                width = if (isCurrentTurn) 2.dp else 1.2.dp,
                color = if (isCurrentTurn) Color(0xFFFACC15) else Color(0xFFFACC15).copy(alpha = 0.45f),
                shape = RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag("snake_dock_${player.color.name.lowercase()}")
    ) {
        if (!isLeft) {
            Animated3DDice(
                value = player.lastDiceValue,
                isRolling = isCurrentTurn && isDiceRolling,
                playerColor = player.color,
                isMyTurn = isCurrentTurn,
                canRoll = isCurrentTurn && canRoll,
                onRollClicked = onRollClicked,
                diceSkinName = diceSkinName,
                diceColorName = diceColorName,
                diceAnimName = diceAnimName,
                diceSize = 42.dp,
                showRollTag = false,
                inactiveAlpha = 0.5f,
                testTagOverride = "snake_dice_${player.color.name.lowercase()}"
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        Column(
            horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End,
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = player.name,
                color = Color.White,
                fontFamily = TitleFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(player.color.primaryColor)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Tile #${player.position}",
                    color = Color(0xFFFDE047),
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    style = androidx.compose.ui.text.TextStyle(shadow = CrispUiTextShadow)
                )
            }
        }

        if (isLeft) {
            Spacer(modifier = Modifier.width(6.dp))
            Animated3DDice(
                value = player.lastDiceValue,
                isRolling = isCurrentTurn && isDiceRolling,
                playerColor = player.color,
                isMyTurn = isCurrentTurn,
                canRoll = isCurrentTurn && canRoll,
                onRollClicked = onRollClicked,
                diceSkinName = diceSkinName,
                diceColorName = diceColorName,
                diceAnimName = diceAnimName,
                diceSize = 42.dp,
                showRollTag = false,
                inactiveAlpha = 0.5f,
                testTagOverride = "snake_dice_${player.color.name.lowercase()}"
            )
        }
    }
}

@Composable
private fun SnakeToolButton(
    vector: ImageVector,
    label: String,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(34.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (isActive) Color(0xFF00897B) else Color(0xFF004D40))
            .border(1.dp, if (isActive) Color(0xFFFACC15) else Color.White.copy(0.18f), RoundedCornerShape(9.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Icon(vector, label, tint = if (isActive) Color(0xFFFACC15) else Color.White, modifier = Modifier.size(16.dp))
    }
}
