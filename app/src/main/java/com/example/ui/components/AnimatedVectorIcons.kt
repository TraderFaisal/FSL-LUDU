package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import kotlinx.coroutines.delay

/**
 * Reusable spring press-scale & subtle float modifier for full-app responsiveness.
 */
fun Modifier.springBounceClick(
    interactionSource: MutableInteractionSource
): Modifier = composed {
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "springPress"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun StaggeredEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(8) * 35L))
        visible = true
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)) +
            slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 5 } +
            scaleIn(initialScale = 0.96f, animationSpec = tween(260)),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Maps semantic icon keys ("COIN", "GEM", "CROWN", "DICE", "BOLT", "SHIELD", "BOARD", etc.)
 * to crisp animated SVG/Vector & Canvas graphics — zero raw Unicode emojis.
 */
@Composable
fun AnimatedSemanticIcon(
    iconKey: String,
    tint: Color = PrimaryGold,
    size: Dp = 22.dp,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val clean = iconKey.trim().uppercase()
    when {
        clean == "COIN" -> VectorCoinIcon(size = size, animated = animated, modifier = modifier)
        clean == "GEM" -> VectorGemIcon(size = size, animated = animated, modifier = modifier)
        clean == "CROWN" -> VectorCrownIcon(size = size, tint = tint, animated = animated, modifier = modifier)
        clean == "DICE" -> VectorDiceMiniIcon(size = size, tint = tint, animated = animated, modifier = modifier)
        clean == "SPIN" -> VectorSpinWheelIcon(size = size, animated = animated, modifier = modifier)
        clean == "BOARD" || clean == "HEX" -> VectorBoardMiniIcon(size = size, tint = tint, animated = animated, modifier = modifier)
        clean == "TORNADO" -> VectorShadowTornadoIcon(size = size, tint = tint, animated = animated, modifier = modifier)
        clean == "BD" || clean == "US" || clean == "GB" || clean == "JP" -> {
            Box(
                contentAlignment = Alignment.Center,
                modifier = modifier
                    .size(size)
                    .clip(RoundedCornerShape(6.dp))
                    .background(tint.copy(alpha = 0.2f))
                    .border(1.dp, tint.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            ) {
                Text(
                    text = clean,
                    color = TextWhite,
                    fontSize = (size.value * 0.42f).sp,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        else -> {
            val vec: ImageVector = when (clean) {
                "BOLT", "FX" -> Icons.Rounded.Bolt
                "SHIELD" -> Icons.Rounded.Shield
                "REROLL" -> Icons.Rounded.Autorenew
                "SWORD" -> Icons.Rounded.FlashOn
                "TROPHY", "MEDAL" -> Icons.Rounded.EmojiEvents
                "STAR" -> Icons.Rounded.AutoAwesome
                "FIRE" -> Icons.Rounded.LocalFireDepartment
                "GIFT" -> Icons.Rounded.CardGiftcard
                "GAME" -> Icons.Rounded.SportsEsports
                "BOOK" -> Icons.Rounded.MenuBook
                "HISTORY" -> Icons.Rounded.History
                "VIP" -> Icons.Rounded.WorkspacePremium
                "LOCK" -> Icons.Rounded.Lock
                "SOUND_ON" -> Icons.Rounded.VolumeUp
                "SOUND_OFF" -> Icons.Rounded.VolumeOff
                "CHAT" -> Icons.Rounded.ChatBubble
                "RULES" -> Icons.Rounded.HelpOutline
                "STATS" -> Icons.Rounded.Leaderboard
                "UNDO" -> Icons.Rounded.Undo
                else -> Icons.Rounded.Stars
            }
            AnimatedVectorGlyph(
                imageVector = vec,
                contentDescription = clean,
                tint = tint,
                size = size,
                animated = animated,
                spin = clean == "REROLL" || clean == "FX",
                modifier = modifier
            )
        }
    }
}

@Composable
fun AnimatedVectorGlyph(
    imageVector: ImageVector,
    contentDescription: String?,
    tint: Color,
    size: Dp = 20.dp,
    animated: Boolean = true,
    spin: Boolean = false,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "glyphAnim")
    val pulse by inf.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glyphPulse"
    )
    val rot by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glyphRot"
    )

    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) {
                    scaleX = pulse
                    scaleY = pulse
                    if (spin) rotationZ = rot
                }
            }
    )
}

@Composable
fun VectorCoinIcon(
    size: Dp = 18.dp,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "coinSpin")
    val sheen by inf.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "coinSheen"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) {
                    scaleX = sheen
                }
            }
    ) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFEF08A), CoinGold, PrimaryGoldDark),
                center = Offset(c.x - r * 0.25f, c.y - r * 0.25f),
                radius = r * 1.3f
            ),
            radius = r,
            center = c
        )
        drawCircle(
            color = Color(0xFFFEF9C3).copy(alpha = 0.7f),
            radius = r * 0.74f,
            center = c,
            style = Stroke(width = (r * 0.14f).coerceAtLeast(1.2f))
        )
        // Inner diamond coin stamp
        val stamp = Path().apply {
            moveTo(c.x, c.y - r * 0.38f)
            lineTo(c.x + r * 0.30f, c.y)
            lineTo(c.x, c.y + r * 0.38f)
            lineTo(c.x - r * 0.30f, c.y)
            close()
        }
        drawPath(stamp, color = Color(0xFFB45309))
    }
}

@Composable
fun VectorGemIcon(
    size: Dp = 18.dp,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "gemGlow")
    val pulse by inf.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gemPulse"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) {
                    scaleX = pulse
                    scaleY = pulse
                }
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        val gemPath = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.94f, h * 0.42f)
            lineTo(w * 0.50f, h * 0.92f)
            lineTo(w * 0.06f, h * 0.42f)
            close()
        }
        drawPath(
            path = gemPath,
            brush = Brush.linearGradient(
                listOf(Color(0xFFA5F3FC), GemCyan, AccentBlueDark)
            )
        )
        // Top facet sheen
        val topFacet = Path().apply {
            moveTo(w * 0.24f, h * 0.14f)
            lineTo(w * 0.76f, h * 0.14f)
            lineTo(w * 0.65f, h * 0.42f)
            lineTo(w * 0.35f, h * 0.42f)
            close()
        }
        drawPath(topFacet, color = Color.White.copy(alpha = 0.45f))
        drawLine(
            color = Color.White.copy(alpha = 0.7f),
            start = Offset(w * 0.06f, h * 0.42f),
            end = Offset(w * 0.94f, h * 0.42f),
            strokeWidth = (w * 0.06f).coerceAtLeast(1f)
        )
    }
}

@Composable
fun VectorCrownIcon(
    size: Dp = 20.dp,
    tint: Color = CoinGold,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "crownFloat")
    val dy by inf.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crownDy"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) translationY = dy
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.12f, h * 0.78f)
            lineTo(w * 0.10f, h * 0.28f)
            lineTo(w * 0.34f, h * 0.52f)
            lineTo(w * 0.50f, h * 0.18f)
            lineTo(w * 0.66f, h * 0.52f)
            lineTo(w * 0.90f, h * 0.28f)
            lineTo(w * 0.88f, h * 0.78f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.verticalGradient(listOf(Color(0xFFFEF08A), tint))
        )
        drawRoundRect(
            color = tint.copy(alpha = 0.85f),
            topLeft = Offset(w * 0.12f, h * 0.81f),
            size = Size(w * 0.76f, h * 0.10f),
            cornerRadius = CornerRadius(h * 0.05f)
        )
        drawCircle(color = AccentRose, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.18f))
    }
}

@Composable
fun VectorDiceMiniIcon(
    size: Dp = 20.dp,
    tint: Color = Color.White,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "miniDice")
    val tilt by inf.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "miniDiceTilt"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) rotationZ = tilt
            }
    ) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(
            brush = Brush.linearGradient(listOf(tint, tint.copy(alpha = 0.75f))),
            topLeft = Offset(w * 0.1f, h * 0.1f),
            size = Size(w * 0.8f, h * 0.8f),
            cornerRadius = CornerRadius(w * 0.2f)
        )
        val dotColor = if (tint == Color.White || tint == CoinGold) BackgroundDark else Color.White
        val r = w * 0.08f
        listOf(
            Offset(w * 0.32f, h * 0.32f),
            Offset(w * 0.68f, h * 0.32f),
            Offset(w * 0.50f, h * 0.50f),
            Offset(w * 0.32f, h * 0.68f),
            Offset(w * 0.68f, h * 0.68f)
        ).forEach { pt ->
            drawCircle(color = dotColor, radius = r, center = pt)
        }
    }
}

@Composable
fun VectorSpinWheelIcon(
    size: Dp = 22.dp,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "wheelSpin")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wheelAngle"
    )
    Canvas(modifier = modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension / 2f
        val sliceColors = listOf(LudoRed, CoinGold, LudoGreen, SecondaryNeon, AccentPurple, LudoOrange)
        rotate(degrees = if (animated) angle else 0f, pivot = c) {
            sliceColors.forEachIndexed { i, col ->
                drawArc(
                    color = col,
                    startAngle = i * 60f,
                    sweepAngle = 60f,
                    useCenter = true,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f)
                )
            }
        }
        drawCircle(color = Color.White, radius = r * 0.24f, center = c)
        drawCircle(color = BackgroundDark, radius = r, center = c, style = Stroke(width = (r * 0.14f).coerceAtLeast(1.2f)))
    }
}

@Composable
fun VectorBoardMiniIcon(
    size: Dp = 20.dp,
    tint: Color = SecondaryNeon,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "boardPulse")
    val alpha by inf.animateFloat(
        initialValue = 0.78f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "boardAlpha"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer { if (animated) this.alpha = alpha }
    ) {
        val w = this.size.width
        val h = this.size.height
        val quad = w * 0.36f
        val pad = w * 0.10f
        val gap = w * 0.08f
        drawRoundRect(LudoRed, Offset(pad, pad), Size(quad, quad), CornerRadius(w * 0.08f))
        drawRoundRect(LudoGreen, Offset(pad + quad + gap, pad), Size(quad, quad), CornerRadius(w * 0.08f))
        drawRoundRect(LudoBlue, Offset(pad, pad + quad + gap), Size(quad, quad), CornerRadius(w * 0.08f))
        drawRoundRect(LudoYellow, Offset(pad + quad + gap, pad + quad + gap), Size(quad, quad), CornerRadius(w * 0.08f))
        drawRoundRect(
            color = tint,
            topLeft = Offset(pad * 0.6f, pad * 0.6f),
            size = Size(w - pad * 1.2f, h - pad * 1.2f),
            cornerRadius = CornerRadius(w * 0.14f),
            style = Stroke(width = (w * 0.06f).coerceAtLeast(1f))
        )
    }
}

@Composable
fun VectorShadowTornadoIcon(
    size: Dp = 24.dp,
    tint: Color = LudoRed,
    animated: Boolean = true,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "tornadoBob")
    val dy by inf.animateFloat(
        initialValue = -1.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tornadoDy"
    )
    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                if (animated) translationY = dy
            }
    ) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension * 0.43f
        drawShadowTornadoToken(
            center = c,
            radius = r,
            baseColor = tint,
            withShadow = false
        )
    }
}

