package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.localization.LocalAppStrings
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.GamingButton
import com.example.ui.theme.*

@Composable
fun OnboardingScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var currentStep by remember { mutableIntStateOf(0) }

    val steps = listOf(
        Triple(
            "Modern Multiplayer Ludo",
            "Compete with real players worldwide or challenge your friends in private 2-6P rooms!",
            "CROWN"
        ),
        Triple(
            "Smart Strategic AI & Custom Dice",
            "Train with intelligent bot opponents and customize animated 3D dice colors and victory FX.",
            "DICE"
        ),
        Triple(
            "Tournaments & Real Rewards",
            "Climb global leaderboards, unlock 10 themed boards, and claim daily loot!",
            "TROPHY"
        )
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .testTag("onboarding_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxSize()
        ) {
            // Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text(
                    text = strings.appName,
                    color = PrimaryGold,
                    fontSize = 28.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = strings.tagline,
                    color = SecondaryNeon,
                    fontSize = 12.sp,
                    fontFamily = TitleFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
            }

            // Hero Banner & Current Step Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(2.dp, PrimaryGold.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ludo_hero_banner),
                        contentDescription = "Game banner",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 3 } + fadeOut())
                    },
                    label = "onboardingStep"
                ) { stepIdx ->
                    val current = steps[stepIdx]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(SurfaceCard)
                                .border(1.5.dp, PrimaryGold.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        ) {
                            AnimatedSemanticIcon(
                                iconKey = current.third,
                                tint = PrimaryGold,
                                size = 36.dp
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = current.first,
                            color = TextWhite,
                            fontSize = 20.sp,
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = current.second,
                            color = TextMuted,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Indicators
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    steps.indices.forEach { index ->
                        Box(
                            modifier = Modifier
                                .size(if (index == currentStep) 24.dp else 8.dp, 8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(if (index == currentStep) PrimaryGold else SurfaceCard)
                        )
                    }
                }
            }

            // Action Button
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                GamingButton(
                    text = if (currentStep < steps.size - 1) "NEXT" else "GET STARTED",
                    icon = "BOLT",
                    onClick = {
                        if (currentStep < steps.size - 1) {
                            currentStep++
                        } else {
                            onContinue()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "onboarding_next_button"
                )
            }
        }
    }
}
