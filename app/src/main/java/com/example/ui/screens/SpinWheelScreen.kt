package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Celebration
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PowerUpInventory
import com.example.model.SpinSlice
import com.example.model.UserProfile
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.GamingButton
import com.example.ui.components.VectorCoinIcon
import com.example.ui.components.VectorGemIcon
import com.example.ui.components.VectorSpinWheelIcon
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SpinWheelScreen(
    userProfile: UserProfile,
    powerUps: PowerUpInventory,
    slices: List<SpinSlice>,
    canFreeSpinToday: Boolean,
    onSpinAwarded: (slice: SpinSlice, isFreeSpin: Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val rotation = remember { androidx.compose.animation.core.Animatable(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    var lastWonSlice by remember { mutableStateOf<SpinSlice?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val sliceCount = slices.size.coerceAtLeast(1)
    val sweepAngle = 360f / sliceCount

    fun triggerSpin(isFree: Boolean) {
        if (isSpinning) return
        if (!isFree && userProfile.coins < 500) {
            errorMsg = "Need 500 Coins for an extra spin!"
            return
        }
        errorMsg = null
        lastWonSlice = null
        isSpinning = true

        val winningIndex = Random.nextInt(sliceCount)
        val sliceCenterOffset = winningIndex * sweepAngle + sweepAngle / 2f
        val targetModulo = (270f - sliceCenterOffset + 360f) % 360f
        val currentMod = rotation.value % 360f
        val deltaToTarget = (targetModulo - currentMod + 360f) % 360f
        val finalAngle = rotation.value + (360f * 5) + deltaToTarget

        scope.launch {
            rotation.animateTo(
                targetValue = finalAngle,
                animationSpec = androidx.compose.animation.core.tween(
                    durationMillis = 3600,
                    easing = androidx.compose.animation.core.CubicBezierEasing(0.12f, 0.85f, 0.22f, 1f)
                )
            )
            val won = slices[winningIndex]
            lastWonSlice = won
            onSpinAwarded(won, isFree)
            isSpinning = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .testTag("spin_wheel_screen"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceCard)
                        .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                        .clickable(enabled = !isSpinning) { onBack() }
                        .testTag("spin_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VectorSpinWheelIcon(size = 22.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Lucky Spin Wheel",
                            color = TextWhite,
                            fontSize = 18.sp,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Text(
                        text = "Win Coins, Gems & Power-Ups",
                        color = CoinGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(SurfaceCard)
                    .border(1.dp, CoinGold.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                VectorCoinIcon(size = 13.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "${userProfile.coins}", color = CoinGold, fontSize = 12.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                VectorGemIcon(size = 13.dp)
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "${userProfile.gems}", color = GemCyan, fontSize = 12.sp, fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Top Pointer + Wheel Canvas
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.size(300.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .padding(top = 14.dp)
                    .size(282.dp)
                    .shadow(24.dp, CircleShape, spotColor = PrimaryGold.copy(alpha = 0.45f))
            ) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                rotate(degrees = rotation.value, pivot = center) {
                    slices.forEachIndexed { idx, slice ->
                        val startAngle = idx * sweepAngle
                        drawArc(
                            color = Color(slice.colorHex),
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = true,
                            topLeft = Offset.Zero,
                            size = size
                        )
                        drawArc(
                            color = Color.White.copy(alpha = 0.25f),
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = true,
                            topLeft = Offset.Zero,
                            size = size,
                            style = Stroke(width = 2.5f)
                        )

                        val midRad = ((startAngle + sweepAngle / 2f) * PI / 180.0)
                        val dotPos = Offset(
                            center.x + (radius * 0.86f * cos(midRad)).toFloat(),
                            center.y + (radius * 0.86f * sin(midRad)).toFloat()
                        )
                        drawCircle(Color.White.copy(alpha = 0.85f), radius = 5f, center = dotPos)
                    }
                }

                drawCircle(
                    brush = Brush.linearGradient(listOf(CoinGold, PrimaryGoldDark, CoinGold)),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 10f)
                )

                drawCircle(color = BackgroundDark, radius = radius * 0.22f, center = center)
                drawCircle(color = PrimaryGold, radius = radius * 0.22f, center = center, style = Stroke(4f))
                drawCircle(color = PrimaryGold, radius = radius * 0.08f, center = center)
            }

            // Top Pointer Triangle
            Canvas(modifier = Modifier.size(32.dp)) {
                val path = Path().apply {
                    moveTo(size.width / 2f, size.height)
                    lineTo(0f, 0f)
                    lineTo(size.width, 0f)
                    close()
                }
                drawPath(path, PrimaryGold)
                drawPath(path, Color.White, style = Stroke(2.5f))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Prize Legend Grid
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceCard)
                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Text(
                text = "WHEEL PRIZES",
                color = TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            slices.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { s ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceDark)
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(Color(s.colorHex))
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AnimatedSemanticIcon(
                                iconKey = s.icon,
                                tint = Color(s.colorHex),
                                size = 15.dp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = s.label,
                                color = TextWhite,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedVisibility(
            visible = lastWonSlice != null,
            enter = fadeIn() + scaleIn()
        ) {
            if (lastWonSlice != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AccentEmerald.copy(alpha = 0.18f))
                        .border(1.dp, AccentEmerald, RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Celebration,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CONGRATULATIONS! YOU WON:",
                            color = AccentEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AnimatedSemanticIcon(
                            iconKey = lastWonSlice!!.icon,
                            tint = CoinGold,
                            size = 24.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = lastWonSlice!!.label,
                            color = TextWhite,
                            fontSize = 20.sp,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (errorMsg != null) {
            Text(
                text = errorMsg!!,
                color = LudoRed,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        // Spin Actions
        if (canFreeSpinToday) {
            GamingButton(
                text = if (isSpinning) "SPINNING..." else "FREE DAILY SPIN",
                icon = "GIFT",
                onClick = { triggerSpin(isFree = true) },
                enabled = !isSpinning,
                gradient = MultiplayerGradient,
                modifier = Modifier.fillMaxWidth(),
                testTag = "free_spin_button"
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        GamingButton(
            text = if (isSpinning) "GOOD LUCK..." else "SPIN FOR 500 COINS",
            icon = "SPIN",
            onClick = { triggerSpin(isFree = false) },
            enabled = !isSpinning,
            gradient = GoldGradient,
            textColor = TextDark,
            modifier = Modifier.fillMaxWidth(),
            testTag = "paid_spin_button"
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Power-Ups:",
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedSemanticIcon(iconKey = "REROLL", tint = SecondaryNeon, size = 14.dp)
                Spacer(modifier = Modifier.width(3.dp))
                Text(text = "${powerUps.rerolls}", color = TextWhite, fontSize = 11.sp, fontFamily = MonoFontFamily)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedSemanticIcon(iconKey = "SHIELD", tint = AccentEmerald, size = 14.dp)
                Spacer(modifier = Modifier.width(3.dp))
                Text(text = "${powerUps.shields}", color = TextWhite, fontSize = 11.sp, fontFamily = MonoFontFamily)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedSemanticIcon(iconKey = "BOLT", tint = PrimaryGold, size = 14.dp)
                Spacer(modifier = Modifier.width(3.dp))
                Text(text = "${powerUps.doubleSteps}", color = TextWhite, fontSize = 11.sp, fontFamily = MonoFontFamily)
            }
        }
    }
}
