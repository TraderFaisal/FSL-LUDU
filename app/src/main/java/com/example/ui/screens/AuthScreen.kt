package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.auth.GoogleAuthManager
import com.example.core.localization.LocalAppStrings
import com.example.firebase.FirebaseConfigState
import com.example.firebase.FirebaseConfigStatus
import com.example.ui.components.AnimatedSemanticIcon
import com.example.ui.components.StaggeredEntrance
import com.example.ui.components.VectorDiceMiniIcon
import com.example.ui.theme.*
import com.google.firebase.auth.FirebaseUser

@Composable
fun AuthScreen(
    credentialManager: CredentialManager,
    firebaseConfigState: FirebaseConfigState = FirebaseConfigStatus.current(LocalContext.current),
    isUpgradeFlow: Boolean = false,
    onSignedIn: (FirebaseUser) -> Unit = {},
    onContinueAsGuest: () -> Unit = {},
    onDismissUpgrade: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var refreshNonce by remember { mutableIntStateOf(0) }
    val resolvedConfigState = remember(context, firebaseConfigState, refreshNonce) {
        if (firebaseConfigState.isGoogleSignInReady) {
            firebaseConfigState
        } else {
            FirebaseConfigStatus.current(context)
        }
    }
    val isGoogleReady = resolvedConfigState.isGoogleSignInReady &&
        remember(context, resolvedConfigState) { GoogleAuthManager.isGoogleSignInAvailable(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var interactiveSignInStarted by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    LaunchedEffect(isGoogleReady, isUpgradeFlow) {
        if (isGoogleReady && !isUpgradeFlow && !interactiveSignInStarted) {
            GoogleAuthManager.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = { user ->
                    isSigningIn = false
                    onSignedIn(user)
                },
                onUnauthenticated = {
                    if (!interactiveSignInStarted) {
                        isSigningIn = false
                    }
                }
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1429), BackgroundDark, Color(0xFF060B18))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp, vertical = 18.dp)
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        StaggeredEntrance(index = 0) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Brand Logo Badge
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(86.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0xFF1E3A6D), SurfaceCard)
                            )
                        )
                        .border(2.dp, PrimaryGold, CircleShape)
                ) {
                    VectorDiceMiniIcon(size = 44.dp, tint = PrimaryGold, animated = true)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = strings.appName,
                    color = PrimaryGold,
                    fontSize = 32.sp,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.4.sp
                )

                Text(
                    text = "CLOUD SYNC • FAIR DICE • AI COACH",
                    color = SecondaryNeon,
                    fontSize = 11.5.sp,
                    fontFamily = TitleFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 22.dp)
                )

                // Modern Glassmorphism Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xFF172643).copy(alpha = 0.88f),
                                    SurfaceCard.copy(alpha = 0.92f)
                                )
                            )
                        )
                        .border(
                            1.2.dp,
                            Brush.linearGradient(
                                listOf(
                                    PrimaryGold.copy(alpha = 0.45f),
                                    Color.White.copy(alpha = 0.14f),
                                    SecondaryNeon.copy(alpha = 0.28f)
                                )
                            ),
                            RoundedCornerShape(26.dp)
                        )
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = if (isUpgradeFlow) "Upgrade Your Account" else "Welcome to FSL LUDO",
                        color = TextWhite,
                        fontFamily = DisplayFontFamily,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = "Guest users can play immediately with limited features. Sign in with Google to unlock cloud services and premium features.",
                        color = TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        textAlign = TextAlign.Center
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0A1426).copy(alpha = 0.72f))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                            .padding(12.dp)
                    ) {
                        AuthFeatureRow("SHIELD", "Instant Guest Play: AI, Pass & Play, Snake Ludo", AccentEmerald)
                        AuthFeatureRow("TROPHY", "Google Sign-In: Cloud Sync, Rooms & Leaderboard", PrimaryGold)
                        AuthFeatureRow("FIRE", "Extended AI Coach, bKash Store & Premium Boards", SecondaryNeon)
                    }

                    // Non-blocking notice when Firebase is unavailable in this APK build
                    if (!isGoogleReady) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(PrimaryGold.copy(alpha = 0.12f))
                                .border(1.dp, PrimaryGold.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
                                .padding(11.dp)
                                .testTag("firebase_unavailable_banner")
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = "Firebase Status",
                                    tint = PrimaryGold,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = resolvedConfigState.userMessage,
                                    color = TextWhite,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            TextButton(
                                onClick = {
                                    statusMessage = null
                                    isError = false
                                    refreshNonce++
                                },
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .heightIn(min = 48.dp)
                                    .testTag("firebase_retry_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = PrimaryGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Retry Connection",
                                    color = PrimaryGold,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isError) LudoRed.copy(alpha = 0.16f) else PrimaryGold.copy(alpha = 0.14f)
                                )
                                .border(
                                    1.dp,
                                    if (isError) LudoRed.copy(alpha = 0.5f) else PrimaryGold.copy(alpha = 0.45f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(10.dp)
                                .testTag("auth_status_banner")
                        ) {
                            Icon(
                                imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = if (isError) LudoRed else PrimaryGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = statusMessage!!,
                                color = TextWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    // Primary: Continue with Google
                    Button(
                        onClick = {
                            interactiveSignInStarted = true
                            isSigningIn = true
                            statusMessage = null
                            isError = false
                            GoogleAuthManager.onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                scope = scope,
                                onAuthSuccess = { user ->
                                    isSigningIn = false
                                    interactiveSignInStarted = false
                                    onSignedIn(user)
                                },
                                onAuthError = { err ->
                                    isSigningIn = false
                                    interactiveSignInStarted = false
                                    isError = true
                                    statusMessage = err
                                },
                                onAuthCancelled = {
                                    isSigningIn = false
                                    interactiveSignInStarted = false
                                    isError = false
                                    statusMessage = "Google Sign-In cancelled. Ensure a Google account is signed in on this device, then retry or continue as Guest."
                                }
                            )
                        },
                        enabled = !isSigningIn && isGoogleReady,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0F172A),
                            disabledContainerColor = Color.White.copy(alpha = 0.28f),
                            disabledContentColor = Color(0xFFE2E8F0).copy(alpha = 0.72f)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                color = Color(0xFF0F172A),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Connecting to Google...",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Google Sign-In",
                                tint = if (isGoogleReady) Color(0xFF2563EB) else Color(0xFFCBD5E1),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                fontFamily = DisplayFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                        }
                    }

                    // Divider
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = Color.White.copy(alpha = 0.12f)
                        )
                        Text(
                            text = "  OR  ",
                            color = TextMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = Color.White.copy(alpha = 0.12f)
                        )
                    }

                    // Secondary: Continue as Guest (Always available & non-blocking!)
                    OutlinedButton(
                        onClick = {
                            if (isUpgradeFlow && onDismissUpgrade != null) {
                                onDismissUpgrade()
                            } else {
                                onContinueAsGuest()
                            }
                        },
                        border = BorderStroke(
                            1.4.dp,
                            Brush.horizontalGradient(listOf(PrimaryGold, SecondaryNeon))
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF0E1D36).copy(alpha = 0.65f),
                            contentColor = PrimaryGold
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("continue_as_guest_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SportsEsports,
                            contentDescription = "Guest Mode",
                            tint = PrimaryGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (isUpgradeFlow) "Back to Guest Game" else "Continue as Guest",
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp,
                            color = TextWhite
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isGoogleReady) Icons.Rounded.Lock else Icons.Rounded.OfflinePin,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isGoogleReady) {
                                "Protected by Firebase Auth & App Check"
                            } else {
                                "Guest Mode runs locally on your device"
                            },
                            color = TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(iconKey: String, label: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        AnimatedSemanticIcon(iconKey = iconKey, tint = tint, size = 16.dp, animated = false)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            color = TextWhite,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}
