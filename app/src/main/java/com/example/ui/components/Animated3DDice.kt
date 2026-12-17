package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.DiceAnimStyle
import com.example.model.DiceColorStyle
import com.example.model.PlayerColor
import com.example.ui.theme.*
import kotlin.math.sin

@Composable
fun Animated3DDice(
    value: Int,
    isRolling: Boolean,
    playerColor: PlayerColor,
    isMyTurn: Boolean,
    canRoll: Boolean,
    onRollClicked: () -> Unit,
    diceSkinName: String = "Golden Ruby",
    diceColorName: String = "Classic Ivory",
    diceAnimName: String = "3D Spin",
    isDoubleActive: Boolean = false,
    diceSize: Dp = 54.dp,
    showRollTag: Boolean = true,
    inactiveAlpha: Float = 0.72f,
    testTagOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "diceRoll")

    val animStyle = remember(diceAnimName) { DiceAnimStyle.resolve(diceAnimName) }
    val colorStyle = remember(diceColorName) { DiceColorStyle.resolve(diceColorName) }

    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (animStyle) {
                    DiceAnimStyle.HYPER_WARP -> 180
                    DiceAnimStyle.PULSE_SLAM -> 260
                    DiceAnimStyle.ELASTIC_BOUNCE -> 240
                    else -> 220
                },
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "rollProgress"
    )

    val readyPulse by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(560, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "readyPulse"
    )

    val arrowBounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(460, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrowBounce"
    )

    val activeColor = playerColor.primaryColor

    // Resolve body gradient, pip dot color & rim color from DiceColorStyle (or legacy DiceSkin fallback)
    val (diceGradient, dotBaseColor, borderTint) = remember(diceColorName, diceSkinName, activeColor) {
        if (colorStyle != DiceColorStyle.CLASSIC_IVORY || diceSkinName.contains("Golden", ignoreCase = true)) {
            Triple(
                listOf(Color(colorStyle.topHex), Color(colorStyle.midHex), Color(colorStyle.bottomHex)),
                Color(colorStyle.pipHex),
                Color(colorStyle.borderHex)
            )
        } else {
            when {
                diceSkinName.contains("Neon", ignoreCase = true) -> Triple(
                    listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0B1120)),
                    Color(0xFF38BDF8),
                    Color(0xFF38BDF8)
                )
                diceSkinName.contains("Dragon", ignoreCase = true) -> Triple(
                    listOf(Color(0xFF450A0A), Color(0xFF7F1D1D), Color(0xFF2B0606)),
                    Color(0xFFFBBF24),
                    Color(0xFFF97316)
                )
                diceSkinName.contains("Diamond", ignoreCase = true) -> Triple(
                    listOf(Color(0xFFF0F9FF), Color(0xFFBAE6FD), Color(0xFF7DD3FC)),
                    Color(0xFF0C4A6E),
                    Color(0xFF38BDF8)
                )
                else -> Triple(
                    listOf(Color(colorStyle.topHex), Color(colorStyle.midHex), Color(colorStyle.bottomHex)),
                    Color(colorStyle.pipHex),
                    Color(colorStyle.borderHex)
                )
            }
        }
    }

    val cornerDp = (diceSize.value * 0.25f).dp
    val isTurnActive = isMyTurn || canRoll

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.testTag(testTagOverride ?: "animated_dice_container_${playerColor.name.lowercase()}")
    ) {
        if (showRollTag) {
            if (isDoubleActive && isTurnActive) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 1.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Double active",
                        tint = SecondaryNeon,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "2X",
                        color = SecondaryNeon,
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            } else if (canRoll && isMyTurn && !isRolling) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .offset(y = (-arrowBounce).dp)
                        .padding(bottom = 1.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tap to roll",
                        tint = PrimaryGold,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "ROLL",
                        color = PrimaryGold,
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                }
            }
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(diceSize)
                .graphicsLayer {
                    cameraDistance = 12f * density
                    if (isRolling) {
                        val phase = (animProgress * Math.PI * 2.0).toFloat()
                        when (animStyle) {
                            DiceAnimStyle.SPIN_3D -> {
                                rotationZ = animProgress * 360f
                                val s = 0.92f + 0.14f * kotlin.math.abs(sin(phase))
                                scaleX = s
                                scaleY = s
                            }
                            DiceAnimStyle.ELASTIC_BOUNCE -> {
                                val bounce = kotlin.math.abs(sin(phase))
                                translationY = -bounce * 14f
                                scaleX = 1.14f - bounce * 0.22f
                                scaleY = 0.86f + bounce * 0.28f
                                rotationZ = sin(phase) * 22f
                            }
                            DiceAnimStyle.HYPER_WARP -> {
                                rotationY = animProgress * 360f
                                rotationZ = sin(phase) * 18f
                                val s = 0.88f + 0.18f * kotlin.math.abs(sin(phase))
                                scaleX = s
                                scaleY = s
                            }
                            DiceAnimStyle.VORTEX_TWIST -> {
                                rotationX = animProgress * 360f
                                rotationZ = -animProgress * 360f
                                val s = 0.90f + 0.16f * sin(phase)
                                scaleX = s
                                scaleY = s
                            }
                            DiceAnimStyle.PULSE_SLAM -> {
                                val impact = sin(phase)
                                val s = 1.0f + 0.24f * impact
                                scaleX = s
                                scaleY = s
                                rotationZ = sin(phase * 2f) * 14f
                            }
                        }
                    } else if (canRoll && isMyTurn) {
                        scaleX = readyPulse
                        scaleY = readyPulse
                    } else if (!isTurnActive) {
                        alpha = inactiveAlpha
                    }
                }
                .shadow(
                    elevation = if (canRoll && isMyTurn) 14.dp else 4.dp,
                    shape = RoundedCornerShape(cornerDp),
                    ambientColor = activeColor,
                    spotColor = activeColor
                )
                .clip(RoundedCornerShape(cornerDp))
                .background(brush = Brush.verticalGradient(colors = diceGradient))
                .border(
                    width = if (canRoll && isMyTurn) 2.dp else 1.2.dp,
                    color = if (canRoll && isMyTurn) activeColor else borderTint.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(cornerDp)
                )
                .clickable(enabled = canRoll) { onRollClicked() }
                .padding((diceSize.value * 0.10f).dp)
                .testTag(
                    if (isMyTurn && canRoll) "dice_roll_button"
                    else "player_dice_${playerColor.name.lowercase()}"
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotRadius = size.width * 0.105f
                val cx = size.width / 2f
                val cy = size.height / 2f
                val left = size.width * 0.25f
                val right = size.width * 0.75f
                val top = size.height * 0.25f
                val bottom = size.height * 0.75f

                // Deterministic fast cycling pips while rolling
                val displayVal = if (isRolling) ((animProgress * 6f).toInt() % 6) + 1 else value.coerceIn(1, 6)

                fun drawDot(x: Float, y: Float, isCenter: Boolean = false) {
                    val col = if (isCenter && displayVal == 1 && colorStyle != DiceColorStyle.CLASSIC_IVORY) activeColor else dotBaseColor
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col, col.copy(alpha = 0.85f)),
                            center = Offset(x - dotRadius * 0.2f, y - dotRadius * 0.2f),
                            radius = dotRadius * 1.25f
                        ),
                        radius = if (isCenter && displayVal == 1) dotRadius * 1.52f else dotRadius,
                        center = Offset(x, y)
                    )
                }

                when (displayVal) {
                    1 -> drawDot(cx, cy, true)
                    2 -> {
                        drawDot(left, top)
                        drawDot(right, bottom)
                    }
                    3 -> {
                        drawDot(left, top)
                        drawDot(cx, cy)
                        drawDot(right, bottom)
                    }
                    4 -> {
                        drawDot(left, top)
                        drawDot(right, top)
                        drawDot(left, bottom)
                        drawDot(right, bottom)
                    }
                    5 -> {
                        drawDot(left, top)
                        drawDot(right, top)
                        drawDot(cx, cy)
                        drawDot(left, bottom)
                        drawDot(right, bottom)
                    }
                    6 -> {
                        drawDot(left, top)
                        drawDot(right, top)
                        drawDot(left, cy)
                        drawDot(right, cy)
                        drawDot(left, bottom)
                        drawDot(right, bottom)
                    }
                }
            }
        }
    }
}
