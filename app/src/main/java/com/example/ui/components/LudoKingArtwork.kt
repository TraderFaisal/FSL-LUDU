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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.UserProfile
import com.example.ui.theme.*
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val CrispUiTextShadow = Shadow(
    color = Color.Black.copy(alpha = 0.85f),
    offset = Offset(0f, 2f),
    blurRadius = 4f
)

fun DrawScope.drawLudoMosaicBackdrop() {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFF0C2E5D),
                Color(0xFF164D92),
                Color(0xFF12417D),
                Color(0xFF0A244B)
            )
        ),
        size = size
    )
    val tile = 132f
    val cols = (size.width / tile).toInt() + 4
    val rows = (size.height / tile).toInt() + 4
    withTransform({
        rotate(degrees = -28f, pivot = Offset(size.width / 2f, size.height / 2f))
    }) {
        for (r in -2..rows) {
            for (c in -2..cols) {
                val x = c * tile
                val y = r * tile
                val checker = ((r + c) and 1) == 0
                val cardColor = if (checker) Color(0xFF38BDF8).copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.14f)
                drawRoundRect(
                    color = cardColor,
                    topLeft = Offset(x + 8f, y + 8f),
                    size = Size(tile - 16f, tile - 16f),
                    cornerRadius = CornerRadius(14f, 14f)
                )
                if (checker) {
                    val pipCol = Color(0xFF061630).copy(alpha = 0.22f)
                    val p1 = tile * 0.34f
                    val p2 = tile * 0.66f
                    val pr = tile * 0.08f
                    drawCircle(pipCol, radius = pr, center = Offset(x + p1, y + p1))
                    drawCircle(pipCol, radius = pr, center = Offset(x + p2, y + p1))
                    drawCircle(pipCol, radius = pr, center = Offset(x + p1, y + p2))
                    drawCircle(pipCol, radius = pr, center = Offset(x + p2, y + p2))
                } else {
                    drawOutlinedFivePointStar(
                        center = Offset(x + tile / 2f, y + tile / 2f),
                        radius = tile * 0.16f,
                        strokeColor = Color.White.copy(alpha = 0.08f),
                        strokeWidth = 2f
                    )
                }
            }
        }
    }
}

fun DrawScope.drawSnakeLudoMosaicBackdrop() {
    drawRect(
        brush = Brush.verticalGradient(
            listOf(
                Color(0xFFB3281E),
                Color(0xFF961D15),
                Color(0xFF7D160F),
                Color(0xFF5D0E09)
            )
        ),
        size = size
    )
    val cell = 92f
    val cols = (size.width / cell).toInt() + 5
    val rows = (size.height / cell).toInt() + 5
    withTransform({
        rotate(degrees = -26f, pivot = Offset(size.width / 2f, size.height / 2f))
    }) {
        for (r in -2..rows) {
            for (c in -2..cols) {
                val x = c * cell
                val y = r * cell
                val alt = ((r + c) and 1) == 0
                drawRect(
                    color = if (alt) Color(0xFFDC2626).copy(alpha = 0.14f) else Color(0xFF450A0A).copy(alpha = 0.16f),
                    topLeft = Offset(x, y),
                    size = Size(cell, cell)
                )
                drawRect(
                    color = Color.Black.copy(alpha = 0.09f),
                    topLeft = Offset(x, y),
                    size = Size(cell, cell),
                    style = Stroke(width = 1.4f)
                )
            }
        }
        // Subtle watermark ladders & curvy snakes across the diagonal backdrop
        for (k in 0..3) {
            val lx = size.width * (0.15f + k * 0.28f)
            val ly = size.height * (0.12f + (k % 2) * 0.35f)
            drawLine(Color(0xFFFDE047).copy(alpha = 0.09f), Offset(lx, ly), Offset(lx + 40f, ly + 220f), strokeWidth = 6f)
            drawLine(Color(0xFFFDE047).copy(alpha = 0.09f), Offset(lx + 32f, ly - 5f), Offset(lx + 72f, ly + 215f), strokeWidth = 6f)
            for (rung in 1..6) {
                val t = rung / 7f
                val rx1 = lx + 40f * t
                val ry1 = ly + 220f * t
                drawLine(Color(0xFFFDE047).copy(alpha = 0.09f), Offset(rx1, ry1), Offset(rx1 + 32f, ry1 - 5f), strokeWidth = 4f)
            }
        }
        val snakePath = Path().apply {
            moveTo(size.width * 0.1f, size.height * 0.65f)
            cubicTo(
                size.width * 0.35f, size.height * 0.45f,
                size.width * 0.55f, size.height * 0.85f,
                size.width * 0.88f, size.height * 0.55f
            )
        }
        drawPath(snakePath, color = Color(0xFF22C55E).copy(alpha = 0.11f), style = Stroke(width = 24f, cap = StrokeCap.Round))
    }
}

@Composable
fun LudoKingTopHeader(
    userProfile: UserProfile,
    unreadCount: Int = 1,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onNotificationsClick: () -> Unit,
    onShopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF0A3987), Color(0xFF062559)))
            )
    ) {
        // Gold bottom divider line matching Ludo King chrome
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFFFACC15), Color(0xFFF59E0B), Color(0xFFFACC15))
                    )
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Avatar + Level Star + Settings + Mail
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { onProfileClick() }
                        .padding(2.dp)
                        .testTag("header_profile_button")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFD97706))))
                            .padding(2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF0F2D63))
                        ) {
                            VectorCrownIcon(size = 24.dp, tint = CoinGold, animated = true)
                        }
                    }
                    // Green online dot top-right
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                            .border(1.dp, Color.White, CircleShape)
                    )
                    // Level star badge bottom-left
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset(x = (-3).dp, y = 3.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFACC15))
                            .border(1.dp, Color(0xFF78350F), CircleShape)
                    ) {
                        Text(
                            text = "${userProfile.level}",
                            color = Color(0xFF451A03),
                            fontFamily = MonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }

                // Settings gear icon (48dp touch target)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSettingsClick() }
                        .testTag("settings_icon_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = Color(0xFFE2E8F0),
                        modifier = Modifier.size(23.dp)
                    )
                }

                // Mail / Notifications icon (48dp touch target)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onNotificationsClick() }
                        .testTag("notifications_icon_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Email,
                        contentDescription = "Notifications",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(23.dp)
                    )
                    if (unreadCount > 0) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 8.dp, end = 6.dp)
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                                .border(1.dp, Color.White, CircleShape)
                        ) {
                            Text(
                                text = "!",
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            // Right: Gems Pill + Coins Pill + Cart Icon
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CurrencyPillLudoKing(
                    valueText = "${userProfile.gems}",
                    isGem = true,
                    onClick = onShopClick,
                    testTag = "header_gems_pill"
                )
                CurrencyPillLudoKing(
                    valueText = formatCompactNumber(userProfile.coins),
                    isGem = false,
                    onClick = onShopClick,
                    testTag = "header_coins_pill"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onShopClick() }
                        .testTag("header_cart_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCart,
                        contentDescription = "Shop",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SnakeLudoTopHeader(
    userProfile: UserProfile,
    onProfileClick: () -> Unit,
    onShopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF00796B), Color(0xFF004D40)))
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(listOf(Color(0xFFFDE047), Color(0xFFF59E0B), Color(0xFFFDE047)))
                )
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable { onProfileClick() }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFD97706))))
                        .padding(2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF064E3B))
                    ) {
                        VectorCrownIcon(size = 22.dp, tint = CoinGold, animated = true)
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = userProfile.username.take(11),
                        color = Color.White,
                        fontFamily = TitleFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = "LV.${userProfile.level}",
                        color = Color(0xFFFDE047),
                        fontFamily = MonoFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                CurrencyPillLudoKing(
                    valueText = formatCompactNumber(userProfile.coins),
                    isGem = false,
                    onClick = onShopClick,
                    testTag = "snake_header_coins"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF065F46))
                        .border(1.5.dp, Color(0xFFFACC15), CircleShape)
                        .clickable { onShopClick() }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Buy Coins & Gems",
                        tint = Color(0xFFFDE047),
                        modifier = Modifier.size(18.dp)
                    )
                }
                CurrencyPillLudoKing(
                    valueText = "${userProfile.gems}",
                    isGem = true,
                    onClick = onShopClick,
                    testTag = "snake_header_gems"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onShopClick() }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShoppingCart,
                        contentDescription = "Store",
                        tint = Color(0xFFFACC15),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CurrencyPillLudoKing(
    valueText: String,
    isGem: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF041A3B).copy(alpha = 0.85f))
            .border(1.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag(testTag)
    ) {
        if (isGem) VectorGemIcon(size = 15.dp, animated = true) else VectorCoinIcon(size = 15.dp, animated = true)
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = valueText,
            color = Color.White,
            style = TextStyle(
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                shadow = CrispUiTextShadow
            )
        )
        Spacer(modifier = Modifier.width(4.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF22C55E))
                .border(0.8.dp, Color(0xFFBBF7D0), RoundedCornerShape(4.dp))
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (isGem) "Add gems" else "Add coins",
                tint = Color.White,
                modifier = Modifier.size(12.dp)
            )
        }
    }
}

private fun formatCompactNumber(v: Int): String {
    return if (v >= 1000) {
        val k = v / 1000
        val rem = (v % 1000).toString().padStart(3, '0')
        "$k,$rem"
    } else v.toString()
}

/**
 * Centerpiece LUDO KING ARENA illustration matching Reference Photo 1:
 * Red Crown + 4 Colored Letter Circles (L U D O) + 3D tilted Ludo board + 4 colored pawns + 3D dice!
 */
@Composable
fun LudoKingHeroEmblem(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "ludoLogoHero")
    val floatY by inf.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "logoFloat"
    )
    val diceAngle by inf.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "diceTilt"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .springBounceClick(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .testTag("hero_banner_play_now")
    ) {
        // Custom Canvas: tilted 3D board + 4 glossy 3D pawns + center 3D die + top crown
        Canvas(
            modifier = Modifier
                .width(240.dp)
                .height(142.dp)
                .graphicsLayer { translationY = floatY }
        ) {
            val w = size.width
            val h = size.height

            // Tilted mini Ludo board perspective
            val boardPath = Path().apply {
                moveTo(w * 0.24f, h * 0.56f)
                lineTo(w * 0.76f, h * 0.56f)
                lineTo(w * 0.90f, h * 0.88f)
                lineTo(w * 0.10f, h * 0.88f)
                close()
            }
            drawPath(
                boardPath,
                brush = Brush.verticalGradient(listOf(Color(0xFFF8FAFC), Color(0xFFCBD5E1)))
            )
            drawPath(boardPath, color = Color(0xFF0F172A), style = Stroke(width = 3f))

            // 4 Mini Yards on the tilted board
            val redYard = Path().apply {
                moveTo(w * 0.25f, h * 0.57f); lineTo(w * 0.43f, h * 0.57f)
                lineTo(w * 0.41f, h * 0.69f); lineTo(w * 0.19f, h * 0.69f); close()
            }
            drawPath(redYard, LudoRed)
            val greenYard = Path().apply {
                moveTo(w * 0.57f, h * 0.57f); lineTo(w * 0.75f, h * 0.57f)
                lineTo(w * 0.81f, h * 0.69f); lineTo(w * 0.59f, h * 0.69f); close()
            }
            drawPath(greenYard, LudoGreen)
            val blueYard = Path().apply {
                moveTo(w * 0.17f, h * 0.74f); lineTo(w * 0.41f, h * 0.74f)
                lineTo(w * 0.39f, h * 0.86f); lineTo(w * 0.12f, h * 0.86f); close()
            }
            drawPath(blueYard, LudoBlue)
            val yellowYard = Path().apply {
                moveTo(w * 0.59f, h * 0.74f); lineTo(w * 0.83f, h * 0.74f)
                lineTo(w * 0.88f, h * 0.86f); lineTo(w * 0.61f, h * 0.86f); close()
            }
            drawPath(yellowYard, LudoYellow)

            // Helper to draw glossy 3D Ludo pawn
            fun drawMiniPawn(cx: Float, baseY: Float, radius: Float, lightCol: Color, darkCol: Color) {
                drawOval(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(cx - radius * 1.05f, baseY - radius * 0.25f),
                    size = Size(radius * 2.1f, radius * 0.6f)
                )
                val body = Path().apply {
                    moveTo(cx - radius, baseY)
                    quadraticTo(cx - radius * 0.42f, baseY - radius * 1.45f, cx, baseY - radius * 1.65f)
                    quadraticTo(cx + radius * 0.42f, baseY - radius * 1.45f, cx + radius, baseY)
                    close()
                }
                drawPath(body, brush = Brush.linearGradient(listOf(lightCol, darkCol)))
                drawPath(body, color = Color.White.copy(alpha = 0.5f), style = Stroke(width = 1.6f))
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color.White, lightCol, darkCol)),
                    radius = radius * 0.52f,
                    center = Offset(cx, baseY - radius * 1.85f)
                )
            }

            // Back pawns (Red & Green), Front large pawns (Blue & Yellow)
            drawMiniPawn(w * 0.23f, h * 0.62f, w * 0.042f, LudoRedLight, LudoRedDark)
            drawMiniPawn(w * 0.77f, h * 0.62f, w * 0.042f, LudoGreenLight, LudoGreenDark)
            drawMiniPawn(w * 0.13f, h * 0.86f, w * 0.068f, LudoBlueLight, LudoBlueDark)
            drawMiniPawn(w * 0.87f, h * 0.86f, w * 0.068f, LudoYellowLight, LudoYellowDark)

            // Center 3D white die tilted slightly
            withTransform({
                rotate(diceAngle, pivot = Offset(w * 0.5f, h * 0.62f))
            }) {
                val ds = w * 0.15f
                val dx = w * 0.5f - ds / 2f
                val dy = h * 0.52f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE2E8F0))),
                    topLeft = Offset(dx, dy),
                    size = Size(ds, ds),
                    cornerRadius = CornerRadius(ds * 0.22f)
                )
                drawRoundRect(
                    color = Color(0xFF475569),
                    topLeft = Offset(dx, dy),
                    size = Size(ds, ds),
                    cornerRadius = CornerRadius(ds * 0.22f),
                    style = Stroke(2f)
                )
                val pr = ds * 0.09f
                listOf(
                    Offset(dx + ds * 0.28f, dy + ds * 0.28f),
                    Offset(dx + ds * 0.72f, dy + ds * 0.28f),
                    Offset(dx + ds * 0.50f, dy + ds * 0.50f),
                    Offset(dx + ds * 0.28f, dy + ds * 0.72f),
                    Offset(dx + ds * 0.72f, dy + ds * 0.72f)
                ).forEach { drawCircle(Color(0xFF0F172A), pr, it) }
            }
        }

        // L U D O colored badges + Royal Crown
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = floatY.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VectorCrownIcon(size = 24.dp, tint = LudoRed, animated = true)
                Text(
                    text = "KING ARENA",
                    color = Color(0xFFFDE047),
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    Triple("L", LudoBlue, Color.White),
                    Triple("U", LudoRed, Color.White),
                    Triple("D", LudoGreen, Color.White),
                    Triple("O", LudoYellow, Color(0xFF1E293B))
                ).forEach { (letter, bg, fg) ->
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .shadow(6.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(2.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(bg)
                        ) {
                            Text(
                                text = letter,
                                color = fg,
                                fontFamily = DisplayFontFamily,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Centerpiece SNAKES AND LADDERS logo plaque matching Reference Photo 2:
 * Crossed ladders + twin friendly snakes + teal-gold metallic plaque.
 */
@Composable
fun SnakesAndLaddersHeroEmblem(
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "snakeHero")
    val sway by inf.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "snakeSway"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(142.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f

            // Crossed White Ladders behind plaque
            fun drawBackdropLadder(xStart: Float, yStart: Float, xEnd: Float, yEnd: Float) {
                val dx = 18f
                drawLine(Color.White, Offset(xStart, yStart), Offset(xEnd, yEnd), strokeWidth = 6f, cap = StrokeCap.Round)
                drawLine(Color.White, Offset(xStart + dx, yStart), Offset(xEnd + dx, yEnd), strokeWidth = 6f, cap = StrokeCap.Round)
                for (i in 1..6) {
                    val t = i / 7f
                    val rx = xStart + (xEnd - xStart) * t
                    val ry = yStart + (yEnd - yStart) * t
                    drawLine(Color.White, Offset(rx, ry), Offset(rx + dx, ry), strokeWidth = 4.5f, cap = StrokeCap.Round)
                }
            }
            drawBackdropLadder(cx - 88f, cy - 58f, cx + 65f, cy + 58f)
            drawBackdropLadder(cx + 68f, cy - 58f, cx - 85f, cy + 58f)

            // Left & Right stylized green snakes
            fun drawSideSnake(sideSign: Float) {
                val sx = cx + sideSign * (112f + sway * sideSign)
                val snakeBody = Path().apply {
                    moveTo(sx, cy + 44f)
                    quadraticTo(sx + sideSign * 26f, cy + 16f, sx - sideSign * 8f, cy - 10f)
                    quadraticTo(sx + sideSign * 14f, cy - 32f, sx - sideSign * 4f, cy - 36f)
                }
                drawPath(snakeBody, color = Color(0xFF15803D), style = Stroke(width = 22f, cap = StrokeCap.Round))
                drawPath(snakeBody, color = Color(0xFF4ADE80), style = Stroke(width = 14f, cap = StrokeCap.Round))
                // Snake Head
                drawCircle(Color(0xFF22C55E), radius = 19f, center = Offset(sx - sideSign * 4f, cy - 34f))
                drawCircle(Color(0xFF14532D), radius = 19f, center = Offset(sx - sideSign * 4f, cy - 34f), style = Stroke(2.2f))
                // Eyes
                drawCircle(Color.White, radius = 5f, center = Offset(sx - sideSign * 9f, cy - 39f))
                drawCircle(Color.Black, radius = 2.4f, center = Offset(sx - sideSign * 9f, cy - 39f))
                // Forked pink tongue
                drawLine(
                    color = Color(0xFFEC4899),
                    start = Offset(sx + sideSign * 8f, cy - 28f),
                    end = Offset(sx + sideSign * 24f, cy - 22f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
            drawSideSnake(-1f)
            drawSideSnake(1f)
        }

        // Teal & Gold Metallic Plaque
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .width(210.dp)
                .shadow(10.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF0F766E), Color(0xFF064E3B))))
                .border(3.dp, Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFD97706))), RoundedCornerShape(18.dp))
                .padding(vertical = 10.dp, horizontal = 14.dp)
        ) {
            Text(
                text = "SNAKES",
                color = Color(0xFFFDE047),
                fontFamily = DisplayFontFamily,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Text(
                text = "AND",
                color = Color.White,
                fontFamily = DisplayFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "LADDERS",
                color = Color(0xFFFACC15),
                fontFamily = DisplayFontFamily,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
        }
    }
}

/**
 * Glossy Gold-rimmed Ludo King / Snake Ludo Mode Card with bold high-contrast typography.
 */
@Composable
fun LudoKingModeTile(
    title: String,
    playerStat: String? = null,
    badgePill: String? = null,
    topColors: List<Color> = listOf(Color(0xFF1D62CC), Color(0xFF0A3275)),
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .springBounceClick(interactionSource)
                .shadow(10.dp, RoundedCornerShape(16.dp), spotColor = Color.Black.copy(alpha = 0.55f))
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B), Color(0xFFB45309))))
                .padding(3.dp)
                .clip(RoundedCornerShape(13.dp))
                .clickable(interactionSource = interactionSource, indication = null) { onClick() }
                .testTag(testTag)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(Brush.verticalGradient(topColors))
                        .padding(6.dp)
                ) {
                    // Subtle glossy top rim highlight
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(14.dp)
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                    iconContent()
                    if (badgePill != null) {
                        Text(
                            text = badgePill,
                            color = Color.White,
                            style = TextStyle(
                                fontFamily = DisplayFontFamily,
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Black,
                                shadow = CrispUiTextShadow
                            ),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFEF4444))
                                .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFFEAB308))))
                        .border(0.8.dp, Color(0xFF92400E).copy(alpha = 0.4f), RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp))
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = title,
                        color = Color(0xFF1E1B4B),
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        if (playerStat != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF041430).copy(alpha = 0.72f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF22C55E))
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = playerStat,
                    color = Color(0xFFECFCCB),
                    style = TextStyle(
                        fontFamily = MonoFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        shadow = CrispUiTextShadow
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun CircularGoldEmblemButton(
    label: String,
    ringGradient: List<Color> = listOf(Color(0xFF1755B5), Color(0xFF0A2E6C)),
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    iconContent: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(66.dp)
                .springBounceClick(interactionSource)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFFEF08A), Color(0xFFF59E0B))))
                .padding(3.dp)
                .clip(CircleShape)
                .background(Brush.verticalGradient(ringGradient))
                .clickable(interactionSource = interactionSource, indication = null) { onClick() }
                .testTag(testTag)
        ) {
            iconContent()
        }
        if (label.isNotEmpty()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                color = Color(0xFFFEF08A),
                style = TextStyle(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    shadow = CrispUiTextShadow
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.50f))
                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                maxLines = 1
            )
        }
    }
}

@Composable
fun SnakeAndLadderIconBadge(size: Dp = 40.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        // White ladder
        drawLine(Color.White, Offset(w * 0.56f, h * 0.14f), Offset(w * 0.78f, h * 0.78f), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(w * 0.72f, h * 0.10f), Offset(w * 0.94f, h * 0.74f), strokeWidth = 3f, cap = StrokeCap.Round)
        for (i in 1..4) {
            val t = i / 5f
            drawLine(
                Color.White,
                Offset(w * (0.56f + 0.22f * t), h * (0.14f + 0.64f * t)),
                Offset(w * (0.72f + 0.22f * t), h * (0.10f + 0.64f * t)),
                strokeWidth = 2.4f
            )
        }
        // Green coiled snake
        val sPath = Path().apply {
            moveTo(w * 0.20f, h * 0.80f)
            cubicTo(w * 0.05f, h * 0.58f, w * 0.50f, h * 0.45f, w * 0.24f, h * 0.22f)
        }
        drawPath(sPath, color = Color(0xFF16A34A), style = Stroke(width = w * 0.16f, cap = StrokeCap.Round))
        drawPath(sPath, color = Color(0xFF4ADE80), style = Stroke(width = w * 0.08f, cap = StrokeCap.Round))
        drawCircle(Color(0xFF22C55E), radius = w * 0.12f, center = Offset(w * 0.26f, h * 0.22f))
        drawCircle(Color.White, radius = w * 0.035f, center = Offset(w * 0.23f, h * 0.20f))
        // Red mini die
        drawRoundRect(
            color = LudoRed,
            topLeft = Offset(w * 0.48f, h * 0.50f),
            size = Size(w * 0.36f, h * 0.36f),
            cornerRadius = CornerRadius(w * 0.08f)
        )
        drawCircle(Color.White, radius = w * 0.03f, center = Offset(w * 0.60f, h * 0.62f))
        drawCircle(Color.White, radius = w * 0.03f, center = Offset(w * 0.72f, h * 0.74f))
    }
}

@Composable
fun SideFloatingBadge(
    label: String,
    iconKey: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF041634).copy(alpha = 0.88f))
            .border(1.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag(testTag)
    ) {
        AnimatedSemanticIcon(iconKey = iconKey, tint = accent, size = 21.dp, animated = true)
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = Color.White,
            style = TextStyle(
                fontFamily = DisplayFontFamily,
                fontSize = 8.sp,
                fontWeight = FontWeight.Black,
                shadow = CrispUiTextShadow
            ),
            maxLines = 1
        )
    }
}

data class KingNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badge: String? = null
)

@Composable
fun LudoKingBottomNavBar(
    tabs: List<KingNavTab>,
    selectedRoute: String = "home",
    barColor: Color = Color(0xFF0A3987),
    activeTabColor: Color = Color(0xFF2563EB),
    onTabClicked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(barColor)
            .border(1.5.dp, Color(0xFFFACC15).copy(alpha = 0.6f), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp))
            .navigationBarsPadding()
            .padding(horizontal = 4.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEach { tab ->
            val selected = tab.route == selectedRoute
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .springBounceClick(interactionSource)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) activeTabColor else Color.Transparent)
                    .clickable(interactionSource = interactionSource, indication = null) { onTabClicked(tab.route) }
                    .padding(vertical = 6.dp)
                    .testTag("nav_item_${tab.route}")
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) Color(0xFFFDE047) else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        color = if (selected) Color(0xFFFDE047) else Color.White,
                        style = TextStyle(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            shadow = CrispUiTextShadow
                        ),
                        maxLines = 1
                    )
                }
                if (tab.badge != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color(0xFFEF4444))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = tab.badge,
                            color = Color.White,
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}
