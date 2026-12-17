package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChatReaction
import com.example.model.Player
import com.example.model.PlayerColor
import com.example.ui.theme.*

@Composable
fun PlayerBadge(
    player: Player,
    isCurrentTurn: Boolean,
    turnTimeRemaining: Int,
    maxTurnTime: Int = 30,
    recentReaction: ChatReaction? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "badgePulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val color = player.color.primaryColor
    val timerProgress = (turnTimeRemaining.toFloat() / maxTurnTime.toFloat()).coerceIn(0f, 1f)
    val isTimerWarning = turnTimeRemaining <= 5 && isCurrentTurn

    val avatarSize = if (compact) 30.dp else 36.dp
    val ringSize = if (compact) 36.dp else 42.dp

    Box(
        modifier = modifier
            .testTag("player_badge_${player.color.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(if (compact) 16.dp else 22.dp))
                .background(
                    if (isCurrentTurn) {
                        Brush.horizontalGradient(
                            listOf(color.copy(alpha = 0.35f), SurfaceCard)
                        )
                    } else {
                        Brush.horizontalGradient(
                            listOf(SurfaceCard, SurfaceDark)
                        )
                    }
                )
                .border(
                    width = if (isCurrentTurn) 1.8.dp else 1.dp,
                    color = if (isCurrentTurn) {
                        if (isTimerWarning) RubyRed else color.copy(alpha = pulseAlpha)
                    } else {
                        SurfaceCardBorder
                    },
                    shape = RoundedCornerShape(if (compact) 16.dp else 22.dp)
                )
                .padding(horizontal = if (compact) 5.dp else 8.dp, vertical = if (compact) 4.dp else 5.dp)
        ) {
            // Avatar with circular timer ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(ringSize)
            ) {
                if (isCurrentTurn) {
                    CircularProgressIndicator(
                        progress = { timerProgress },
                        modifier = Modifier.fillMaxSize(),
                        color = if (isTimerWarning) RubyRed else PrimaryGold,
                        trackColor = Color.White.copy(alpha = 0.15f),
                        strokeWidth = 2.5.dp
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.25f))
                        .border(1.5.dp, color, CircleShape)
                ) {
                    val avatarKey = when (player.avatarId) {
                        1 -> "CROWN"
                        2 -> "STAR"
                        3 -> "BOLT"
                        4 -> "SHIELD"
                        else -> "GAME"
                    }
                    AnimatedSemanticIcon(
                        iconKey = avatarKey,
                        tint = if (isCurrentTurn) PrimaryGold else color,
                        size = if (compact) 16.dp else 19.dp,
                        animated = isCurrentTurn
                    )
                }
            }

            Spacer(modifier = Modifier.width(if (compact) 4.dp else 6.dp))

            // Player Info & Score
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = player.name,
                        color = TextWhite,
                        style = TextStyle(
                            fontFamily = TitleFontFamily,
                            fontSize = if (compact) 11.5.sp else 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            shadow = CrispUiTextShadow
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (player.teamId != null) {
                        Spacer(modifier = Modifier.width(3.dp))
                        val isAlpha = player.teamId == 1
                        Text(
                            text = if (isAlpha) "T-A" else "T-B",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontSize = 7.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isAlpha) Color(0xFF0284C7) else Color(0xFFE11D48))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    } else if (player.isAI) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "BOT",
                            color = PrimaryGold,
                            fontFamily = MonoFontFamily,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = "Finished tokens",
                        tint = if (player.finishedTokensCount == 4) PrimaryGold else color,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${player.finishedTokensCount}/4",
                        color = if (player.finishedTokensCount == 4) PrimaryGold else Color(0xFFE2E8F0),
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (isCurrentTurn) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${turnTimeRemaining}s",
                            color = if (isTimerWarning) RubyRed else PrimaryGold,
                            fontFamily = MonoFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Floating Chat Reaction Bubble
        if (recentReaction != null && recentReaction.senderId == player.id) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-26).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PrimaryGold)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                AnimatedSemanticIcon(
                    iconKey = recentReaction.emoji,
                    tint = BackgroundDark,
                    size = 12.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = recentReaction.message,
                    color = BackgroundDark,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Pairs a player seat badge with that player's own dedicated Animated3DDice!
 * Every player seated around the board (2, 3, 4, 5, or 6 players) gets their own personal dice.
 */
@Composable
fun PlayerSeatWithDice(
    player: Player,
    isCurrentTurn: Boolean,
    isDiceRolling: Boolean,
    canRoll: Boolean,
    turnTimeRemaining: Int,
    maxTurnTime: Int,
    recentReaction: ChatReaction?,
    diceSkinName: String,
    diceColorName: String,
    diceAnimName: String,
    isDoubleActive: Boolean,
    diceOnRight: Boolean = true,
    compact: Boolean = false,
    onRollClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val diceDisplaySize: Dp = if (compact) 40.dp else 50.dp
    val showThisDiceRolling = isCurrentTurn && isDiceRolling
    val showThisDiceCanRoll = isCurrentTurn && canRoll

    if (compact) {
        // 5-6 Player Hex seat: sleek stacked pill with badge + personal dice side-by-side
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = modifier
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!diceOnRight) {
                    Animated3DDice(
                        value = player.lastDiceValue,
                        isRolling = showThisDiceRolling,
                        playerColor = player.color,
                        isMyTurn = isCurrentTurn,
                        canRoll = showThisDiceCanRoll,
                        onRollClicked = onRollClicked,
                        diceSkinName = diceSkinName,
                        diceColorName = diceColorName,
                        diceAnimName = diceAnimName,
                        isDoubleActive = isDoubleActive,
                        diceSize = diceDisplaySize,
                        showRollTag = false,
                        testTagOverride = "seat_dice_${player.color.name.lowercase()}"
                    )
                }
                PlayerBadge(
                    player = player,
                    isCurrentTurn = isCurrentTurn,
                    turnTimeRemaining = turnTimeRemaining,
                    maxTurnTime = maxTurnTime,
                    recentReaction = recentReaction,
                    compact = true,
                    modifier = Modifier.weight(1f)
                )
                if (diceOnRight) {
                    Animated3DDice(
                        value = player.lastDiceValue,
                        isRolling = showThisDiceRolling,
                        playerColor = player.color,
                        isMyTurn = isCurrentTurn,
                        canRoll = showThisDiceCanRoll,
                        onRollClicked = onRollClicked,
                        diceSkinName = diceSkinName,
                        diceColorName = diceColorName,
                        diceAnimName = diceAnimName,
                        isDoubleActive = isDoubleActive,
                        diceSize = diceDisplaySize,
                        showRollTag = false,
                        testTagOverride = "seat_dice_${player.color.name.lowercase()}"
                    )
                }
            }
        }
    } else {
        // 2-4 Player Classic seat: generous badge + dedicated interactive 3D dice
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = modifier
        ) {
            if (!diceOnRight) {
                Animated3DDice(
                    value = player.lastDiceValue,
                    isRolling = showThisDiceRolling,
                    playerColor = player.color,
                    isMyTurn = isCurrentTurn,
                    canRoll = showThisDiceCanRoll,
                    onRollClicked = onRollClicked,
                    diceSkinName = diceSkinName,
                    diceColorName = diceColorName,
                    diceAnimName = diceAnimName,
                    isDoubleActive = isDoubleActive,
                    diceSize = diceDisplaySize,
                    showRollTag = true,
                    testTagOverride = "seat_dice_${player.color.name.lowercase()}"
                )
            }

            PlayerBadge(
                player = player,
                isCurrentTurn = isCurrentTurn,
                turnTimeRemaining = turnTimeRemaining,
                maxTurnTime = maxTurnTime,
                recentReaction = recentReaction,
                compact = false,
                modifier = Modifier.weight(1f)
            )

            if (diceOnRight) {
                Animated3DDice(
                    value = player.lastDiceValue,
                    isRolling = showThisDiceRolling,
                    playerColor = player.color,
                    isMyTurn = isCurrentTurn,
                    canRoll = showThisDiceCanRoll,
                    onRollClicked = onRollClicked,
                    diceSkinName = diceSkinName,
                    diceColorName = diceColorName,
                    diceAnimName = diceAnimName,
                    isDoubleActive = isDoubleActive,
                    diceSize = diceDisplaySize,
                    showRollTag = true,
                    testTagOverride = "seat_dice_${player.color.name.lowercase()}"
                )
            }
        }
    }
}

/**
 * Reference-style corner dock card (Ludo King style):
 * Royal blue metallic card with gold border, 3D Star Token medallion on the outer side,
 * and pinkish-cream rounded Dice Well on the inner side holding that player's personal Animated3DDice
 * with an animated golden arrow pointing to the dice when it's their turn.
 */
@Composable
fun ReferenceCornerDockCard(
    seatColor: PlayerColor,
    player: Player?,
    isCurrentTurn: Boolean,
    isDiceRolling: Boolean,
    canRoll: Boolean,
    turnTimeRemaining: Int,
    maxTurnTime: Int,
    recentReaction: ChatReaction?,
    boardThemeName: String,
    tokenSkinName: String = "Royal Crown",
    diceSkinName: String,
    diceColorName: String,
    diceAnimName: String,
    isDoubleActive: Boolean,
    isLeftDock: Boolean,
    onRollClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = remember(boardThemeName) { BoardThemeCatalog.resolve(boardThemeName) }
    val tokenColor = theme.colorFor(seatColor)

    val infiniteTransition = rememberInfiniteTransition(label = "refDockAnim")
    val arrowSlide by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrowSlide"
    )
    val activeGlowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "activeGlowAlpha"
    )

    val timerProgress = (turnTimeRemaining.toFloat() / maxTurnTime.toFloat()).coerceIn(0f, 1f)
    val isTimerWarning = turnTimeRemaining <= 5 && isCurrentTurn

    val dockGradient = if (isCurrentTurn) {
        Brush.verticalGradient(listOf(Color(0xFF1A5BB8), Color(0xFF0E3473)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF12428B), Color(0xFF0A2859)))
    }
    val goldBorder = if (isCurrentTurn) {
        Color(0xFFFDE047).copy(alpha = activeGlowAlpha)
    } else {
        Color(0xFFEAB308).copy(alpha = if (player != null) 0.9f else 0.45f)
    }

    Box(
        modifier = modifier
            .then(
                if (player != null) Modifier.testTag("player_badge_${player.color.name.lowercase()}")
                else Modifier
            )
    ) {
        Column(
            horizontalAlignment = if (isLeftDock) Alignment.Start else Alignment.End,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isLeftDock) Arrangement.Start else Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!isLeftDock && isCurrentTurn && player != null) {
                    // Arrow pointing right toward the Right Dock's Dice Well
                    TurnPointerArrow(
                        pointsLeft = false,
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .offset(x = arrowSlide.dp)
                    )
                }

                // Main Blue + Gold Border Dock Card
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .shadow(
                            elevation = if (isCurrentTurn) 10.dp else 4.dp,
                            shape = RoundedCornerShape(8.dp),
                            spotColor = if (isCurrentTurn) Color(0xFFFACC15) else Color.Black
                        )
                        .clip(RoundedCornerShape(8.dp))
                        .background(dockGradient)
                        .border(
                            width = if (isCurrentTurn) 2.2.dp else 1.5.dp,
                            color = goldBorder,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 5.dp)
                ) {
                    if (isLeftDock) {
                        // Outer Left: 3D Star Token or Shadow Tornado Medallion
                        DockTokenMedallion(
                            color = tokenColor,
                            tokenSkinName = tokenSkinName,
                            isOccupied = player != null,
                            isCurrentTurn = isCurrentTurn,
                            timerProgress = timerProgress,
                            isTimerWarning = isTimerWarning,
                            isAI = player?.isAI == true
                        )
                        // Inner Right: Pinkish-Cream Dice Box / Well
                        DockDiceWell(
                            player = player,
                            seatColor = seatColor,
                            isCurrentTurn = isCurrentTurn,
                            isDiceRolling = isDiceRolling,
                            canRoll = canRoll,
                            diceSkinName = diceSkinName,
                            diceColorName = diceColorName,
                            diceAnimName = diceAnimName,
                            isDoubleActive = isDoubleActive,
                            onRollClicked = onRollClicked
                        )
                    } else {
                        // Inner Left: Pinkish-Cream Dice Box / Well
                        DockDiceWell(
                            player = player,
                            seatColor = seatColor,
                            isCurrentTurn = isCurrentTurn,
                            isDiceRolling = isDiceRolling,
                            canRoll = canRoll,
                            diceSkinName = diceSkinName,
                            diceColorName = diceColorName,
                            diceAnimName = diceAnimName,
                            isDoubleActive = isDoubleActive,
                            onRollClicked = onRollClicked
                        )
                        // Outer Right: 3D Star Token or Shadow Tornado Medallion
                        DockTokenMedallion(
                            color = tokenColor,
                            tokenSkinName = tokenSkinName,
                            isOccupied = player != null,
                            isCurrentTurn = isCurrentTurn,
                            timerProgress = timerProgress,
                            isTimerWarning = isTimerWarning,
                            isAI = player?.isAI == true
                        )
                    }
                }

                if (isLeftDock && isCurrentTurn && player != null) {
                    // Arrow pointing left toward the Left Dock's Dice Well (exact reference style!)
                    TurnPointerArrow(
                        pointsLeft = true,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .offset(x = (-arrowSlide).dp)
                    )
                }
            }

            if (player != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF061630).copy(alpha = 0.85f))
                        .border(0.8.dp, tokenColor.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 6.dp, vertical = 1.5.dp)
                ) {
                    Text(
                        text = player.name.take(10),
                        color = Color.White,
                        style = TextStyle(
                            fontFamily = TitleFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            shadow = CrispUiTextShadow
                        ),
                        maxLines = 1
                    )
                    if (player.teamId != null) {
                        val isAlpha = player.teamId == 1
                        Text(
                            text = if (isAlpha) "TEAM A" else "TEAM B",
                            color = Color.White,
                            fontFamily = DisplayFontFamily,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (isAlpha) Color(0xFF0284C7) else Color(0xFFE11D48))
                                .padding(horizontal = 4.dp, vertical = 0.5.dp)
                        )
                    } else {
                        Text(
                            text = "${player.finishedTokensCount}/4",
                            color = Color(0xFFFDE047),
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }

        // Floating Chat Reaction Bubble
        if (recentReaction != null && player != null && recentReaction.senderId == player.id) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(if (isLeftDock) Alignment.TopStart else Alignment.TopEnd)
                    .offset(y = (-24).dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(PrimaryGold)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                AnimatedSemanticIcon(
                    iconKey = recentReaction.emoji,
                    tint = BackgroundDark,
                    size = 12.dp
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = recentReaction.message,
                    color = BackgroundDark,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun DockTokenMedallion(
    color: Color,
    tokenSkinName: String,
    isOccupied: Boolean,
    isCurrentTurn: Boolean,
    timerProgress: Float,
    isTimerWarning: Boolean,
    isAI: Boolean
) {
    val isTornado = tokenSkinName.contains("Shadow", ignoreCase = true) ||
        tokenSkinName.contains("Tornado", ignoreCase = true)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(44.dp)
    ) {
        if (isCurrentTurn && isOccupied) {
            CircularProgressIndicator(
                progress = { timerProgress },
                modifier = Modifier.fillMaxSize(),
                color = if (isTimerWarning) RubyRed else Color(0xFFFACC15),
                trackColor = Color.White.copy(alpha = 0.18f),
                strokeWidth = 2.8.dp
            )
        }

        if (isOccupied) {
            Canvas(modifier = Modifier.size(36.dp)) {
                if (isTornado) {
                    drawShadowTornadoToken(
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.45f,
                        baseColor = color,
                        withShadow = false
                    )
                } else {
                    drawGlossyStarTokenPuck(
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.48f,
                        baseColor = color,
                        outerRimColor = Color(0xFFF8FAFC),
                        withShadow = true
                    )
                }
            }
            if (isAI) {
                Text(
                    text = "AI",
                    color = Color.White,
                    fontFamily = MonoFontFamily,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 3.dp, vertical = 0.5.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A1D3B).copy(alpha = 0.7f))
                    .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
            )
        }
    }
}

@Composable
private fun DockDiceWell(
    player: Player?,
    seatColor: PlayerColor,
    isCurrentTurn: Boolean,
    isDiceRolling: Boolean,
    canRoll: Boolean,
    diceSkinName: String,
    diceColorName: String,
    diceAnimName: String,
    isDoubleActive: Boolean,
    onRollClicked: () -> Unit
) {
    val wellBrush = Brush.verticalGradient(
        listOf(
            Color(0xFFFBEAEA),
            Color(0xFFF2D3D3),
            Color(0xFFE0B4B4)
        )
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(wellBrush)
            .border(
                width = if (isCurrentTurn && player != null) 2.dp else 1.4.dp,
                color = if (isCurrentTurn && player != null) Color(0xFFFACC15) else Color(0xFF475569),
                shape = RoundedCornerShape(8.dp)
            )
            .padding(3.dp)
    ) {
        if (player != null) {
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
                isDoubleActive = isDoubleActive,
                diceSize = 42.dp,
                showRollTag = false,
                inactiveAlpha = 0.45f,
                testTagOverride = "seat_dice_${seatColor.name.lowercase()}"
            )
        }
    }
}

@Composable
private fun TurnPointerArrow(
    pointsLeft: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 24.dp, height = 26.dp)) {
        val w = size.width
        val h = size.height
        val path = if (pointsLeft) {
            Path().apply {
                moveTo(0f, h * 0.50f)
                lineTo(w * 0.56f, h * 0.06f)
                lineTo(w * 0.56f, h * 0.30f)
                lineTo(w * 0.96f, h * 0.30f)
                lineTo(w * 0.84f, h * 0.50f)
                lineTo(w * 0.96f, h * 0.70f)
                lineTo(w * 0.56f, h * 0.70f)
                lineTo(w * 0.56f, h * 0.94f)
                close()
            }
        } else {
            Path().apply {
                moveTo(w, h * 0.50f)
                lineTo(w * 0.44f, h * 0.06f)
                lineTo(w * 0.44f, h * 0.30f)
                lineTo(w * 0.04f, h * 0.30f)
                lineTo(w * 0.16f, h * 0.50f)
                lineTo(w * 0.04f, h * 0.70f)
                lineTo(w * 0.44f, h * 0.70f)
                lineTo(w * 0.44f, h * 0.94f)
                close()
            }
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFD97706)))
        )
        drawPath(
            path = path,
            color = Color(0xFF78350F),
            style = Stroke(width = 2f)
        )
    }
}

