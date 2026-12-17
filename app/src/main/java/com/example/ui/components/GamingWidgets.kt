package com.example.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.UserProfile
import com.example.model.VictoryEffectStyle
import com.example.ui.theme.*
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun GamingHeaderBar(
    userProfile: UserProfile,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundDark)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // User Profile & Level Section
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard.copy(alpha = 0.85f))
                .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(16.dp))
                .clickable { onProfileClick() }
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("header_profile_button")
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFFFBBF24), Color(0xFFEA580C))
                        )
                    )
                    .padding(2.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(SurfaceCard)
                ) {
                    VectorCrownIcon(size = 20.dp, tint = CoinGold, animated = true)
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = userProfile.username,
                        color = TextWhite,
                        fontFamily = TitleFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(AccentBlue)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "LV.${userProfile.level}",
                            color = Color.White,
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val xpFraction = (userProfile.xp.toFloat() / userProfile.xpToNextLevel.toFloat()).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .width(76.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF0F172A))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(xpFraction)
                            .clip(RoundedCornerShape(3.dp))
                            .background(XpBarGradient)
                    )
                }
            }
        }

        // Currency balances & action buttons
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Coins Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0B1120).copy(alpha = 0.9f))
                    .border(1.dp, CoinGold.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(start = 7.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            ) {
                VectorCoinIcon(size = 15.dp, animated = true)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${userProfile.coins}",
                    color = CoinGold,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(AccentBlue)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add coins",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            // Gems Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF0B1120).copy(alpha = 0.9f))
                    .border(1.dp, GemCyan.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
                    .padding(start = 7.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            ) {
                VectorGemIcon(size = 15.dp, animated = true)
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${userProfile.gems}",
                    color = GemCyan,
                    fontFamily = MonoFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(AccentBlue)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add gems",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
            }

            // Notification Icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard.copy(alpha = 0.7f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .clickable { onNotificationsClick() }
                    .testTag("notifications_icon_button")
            ) {
                AnimatedVectorGlyph(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = "Notifications",
                    tint = TextWhite,
                    size = 18.dp,
                    animated = true
                )
            }

            // Settings Icon
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfaceCard.copy(alpha = 0.7f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                    .clickable { onSettingsClick() }
                    .testTag("settings_icon_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = TextWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun GamingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    vectorIcon: ImageVector? = null,
    gradient: Brush = GoldGradient,
    textColor: Color = Color.White,
    enabled: Boolean = true,
    testTag: String = "gaming_button"
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .springBounceClick(interactionSource)
            .shadow(8.dp, RoundedCornerShape(14.dp), spotColor = AccentBlue.copy(alpha = 0.4f))
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                enabled = enabled
            ) { onClick() }
            .testTag(testTag),
        color = Color.Transparent,
        shape = RoundedCornerShape(14.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .background(gradient)
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                .padding(horizontal = 18.dp, vertical = 13.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (vectorIcon != null) {
                    Icon(
                        imageVector = vectorIcon,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else if (icon != null) {
                    AnimatedSemanticIcon(
                        iconKey = icon,
                        tint = textColor,
                        size = 18.dp,
                        animated = true
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    color = textColor,
                    fontFamily = DisplayFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@Composable
fun QuickChatDialog(
    onDismiss: () -> Unit,
    onReactionSelected: (String, String) -> Unit
) {
    val quickMessages = listOf(
        "Good Luck!" to "STAR",
        "Nice Move!" to "FIRE",
        "Easy Play!" to "BOLT",
        "Well Played!" to "TROPHY",
        "Oops! Close!" to "SHIELD",
        "Roll a 6!" to "DICE",
        "King of Ludo!" to "CROWN",
        "Thank You!" to "GIFT"
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = SurfaceCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.15f)),
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubble,
                        contentDescription = null,
                        tint = SecondaryNeon,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "QUICK REACTIONS",
                        color = TextWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    quickMessages.forEach { (msg, iconKey) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceDark)
                                .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
                                .clickable {
                                    onReactionSelected(msg, iconKey)
                                    onDismiss()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            AnimatedSemanticIcon(
                                iconKey = iconKey,
                                tint = PrimaryGold,
                                size = 20.dp,
                                animated = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = msg,
                                color = TextWhite,
                                fontFamily = TitleFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfettiCelebration(
    effectName: String = "Classic Confetti",
    modifier: Modifier = Modifier
) {
    val effect = remember(effectName) { VictoryEffectStyle.resolve(effectName) }
    val palette = remember(effect) {
        when (effect) {
            VictoryEffectStyle.GOLD_SHOWER -> listOf(Color(0xFFFEF08A), CoinGold, PrimaryGoldDark, Color(0xFFFDE68A))
            VictoryEffectStyle.CYBER_PULSE -> listOf(SecondaryNeon, Color(0xFFEC4899), Color(0xFF22D3EE), AccentPurple)
            VictoryEffectStyle.ROYAL_FIREWORKS -> listOf(LudoRed, PrimaryGold, AccentEmerald, AccentPurple, Color.White)
            VictoryEffectStyle.CLASSIC_CONFETTI -> listOf(LudoRed, LudoGreen, LudoYellow, LudoBlue, PrimaryGold, SecondaryNeon)
        }
    }

    val particles = remember(effect) {
        List(52) {
            ConfettiParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat() * 0.45f,
                color = palette.random(),
                size = Random.nextFloat() * 13f + 6f,
                speed = Random.nextFloat() * 1.9f + 0.9f
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "confetti")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "confettiAnim"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        if (effect == VictoryEffectStyle.ROYAL_FIREWORKS) {
            listOf(
                Offset(size.width * 0.25f, size.height * 0.28f),
                Offset(size.width * 0.75f, size.height * 0.22f),
                Offset(size.width * 0.50f, size.height * 0.36f)
            ).forEachIndexed { i, center ->
                val ringPhase = (progress + i * 0.33f) % 1.0f
                drawCircle(
                    color = palette[i % palette.size].copy(alpha = (1f - ringPhase) * 0.65f),
                    radius = ringPhase * size.width * 0.28f,
                    center = center,
                    style = Stroke(width = 3f)
                )
            }
        }

        for (p in particles) {
            val currentY = ((p.y + progress * p.speed) % 1.0f) * size.height
            val sinOffset = sin((progress * 4.0 + p.x * 10.0)).toFloat() * 0.05f
            val currentX = (p.x + sinOffset) * size.width
            when (effect) {
                VictoryEffectStyle.GOLD_SHOWER -> {
                    drawCircle(
                        color = p.color,
                        radius = p.size * 0.55f,
                        center = Offset(currentX, currentY)
                    )
                }
                VictoryEffectStyle.CYBER_PULSE -> {
                    drawLine(
                        color = p.color,
                        start = Offset(currentX, currentY),
                        end = Offset(currentX + p.size * 0.6f, currentY + p.size * 1.1f),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
                else -> {
                    drawRect(
                        color = p.color,
                        topLeft = Offset(currentX, currentY),
                        size = Size(p.size, p.size * 0.6f)
                    )
                }
            }
        }
    }
}

private data class ConfettiParticle(
    val x: Float,
    val y: Float,
    val color: Color,
    val size: Float,
    val speed: Float
)
