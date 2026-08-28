package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PlayerColor
import com.example.ui.theme.*

@Composable
fun Animated3DDice(
    value: Int,
    isRolling: Boolean,
    playerColor: PlayerColor,
    isMyTurn: Boolean,
    canRoll: Boolean,
    onRollClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "diceRoll")

    // Rotation while rolling
    val rollAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(220, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rollAngle"
    )

    // Wobble bounce
    val rollScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(150, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "rollScale"
    )

    // Waiting pulse arrow
    val arrowBounce by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "arrowBounce"
    )

    val activeColor = when (playerColor) {
        PlayerColor.RED -> LudoRed
        PlayerColor.GREEN -> LudoGreen
        PlayerColor.YELLOW -> LudoYellow
        PlayerColor.BLUE -> LudoBlue
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.testTag("animated_dice_container")
    ) {
        if (canRoll && isMyTurn && !isRolling) {
            Text(
                text = "▼ ROLL ▼",
                color = PrimaryGold,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .offset(y = (-arrowBounce).dp)
                    .padding(bottom = 2.dp)
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(68.dp)
                .scale(if (isRolling) rollScale else if (canRoll && isMyTurn) 1.05f else 1f)
                .rotate(if (isRolling) rollAngle else 0f)
                .shadow(
                    elevation = if (canRoll && isMyTurn) 16.dp else 6.dp,
                    shape = RoundedCornerShape(16.dp),
                    ambientColor = activeColor,
                    spotColor = activeColor
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFFF9E6), Color(0xFFE8D5B5), Color(0xFFD4B886))
                    )
                )
                .clickable(enabled = canRoll) { onRollClicked() }
                .padding(6.dp)
                .testTag("dice_roll_button")
        ) {
            // Dice Face Dots
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotRadius = size.width * 0.10f
                val dotColor = Color(0xFF1E0E35)
                val dotAccent = activeColor

                val cx = size.width / 2f
                val cy = size.height / 2f
                val left = size.width * 0.25f
                val right = size.width * 0.75f
                val top = size.height * 0.25f
                val bottom = size.height * 0.75f

                val displayVal = if (isRolling) (1..6).random() else value

                fun drawDot(x: Float, y: Float, isCenter: Boolean = false) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(if (isCenter && displayVal == 1) dotAccent else dotColor, Color.Black),
                            center = Offset(x - dotRadius * 0.2f, y - dotRadius * 0.2f),
                            radius = dotRadius * 1.2f
                        ),
                        radius = if (isCenter && displayVal == 1) dotRadius * 1.35f else dotRadius,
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
