package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "badgePulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    val color = when (player.color) {
        PlayerColor.RED -> LudoRed
        PlayerColor.GREEN -> LudoGreen
        PlayerColor.YELLOW -> LudoYellow
        PlayerColor.BLUE -> LudoBlue
    }

    val timerProgress = (turnTimeRemaining.toFloat() / maxTurnTime.toFloat()).coerceIn(0f, 1f)
    val isTimerWarning = turnTimeRemaining <= 5 && isCurrentTurn

    Box(
        modifier = modifier
            .testTag("player_badge_${player.color.name.lowercase()}")
    ) {
        // Main Badge Container
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(24.dp))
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
                    width = if (isCurrentTurn) 2.dp else 1.dp,
                    color = if (isCurrentTurn) {
                        if (isTimerWarning) RubyRed else color.copy(alpha = pulseAlpha)
                    } else {
                        SurfaceCardBorder
                    },
                    shape = RoundedCornerShape(24.dp)
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            // Avatar with circular timer ring
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(42.dp)
            ) {
                if (isCurrentTurn) {
                    CircularProgressIndicator(
                        progress = { timerProgress },
                        modifier = Modifier.fillMaxSize(),
                        color = if (isTimerWarning) RubyRed else PrimaryGold,
                        trackColor = Color.White.copy(alpha = 0.15f),
                        strokeWidth = 3.dp
                    )
                }

                // Avatar Icon
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.25f))
                        .border(1.5.dp, color, CircleShape)
                ) {
                    val avatarEmoji = when (player.avatarId) {
                        1 -> "👑"
                        2 -> "🦁"
                        3 -> "⚡"
                        4 -> "🐉"
                        else -> "🎮"
                    }
                    Text(text = avatarEmoji, fontSize = 18.sp)
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Player Info & Score
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = player.name,
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontWeight = if (isCurrentTurn) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (player.isAI) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "BOT",
                            color = PrimaryGold,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.5f))
                                .padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                }

                // Finished tokens count & timer
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "🏁 ${player.finishedTokensCount}/4",
                        color = if (player.finishedTokensCount == 4) PrimaryGold else TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isCurrentTurn) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "${turnTimeRemaining}s",
                            color = if (isTimerWarning) RubyRed else PrimaryGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Floating Chat Reaction Bubble
        if (recentReaction != null && recentReaction.senderId == player.id) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-30).dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PrimaryGold)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${recentReaction.emoji} ${recentReaction.message}",
                    color = BackgroundDark,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
