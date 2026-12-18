package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.auth.GoogleAuthManager
import com.example.auth.authStateFlow
import com.example.core.localization.LocalAppStrings
import com.example.firebase.FirebaseConfigState
import com.example.firebase.FirebaseConfigStatus
import com.example.firebase.configureAppCheck
import com.example.model.AccountStatus
import com.example.model.AdminActionResult
import com.example.model.GameMode
import com.example.model.GuestRestrictedFeature
import com.example.model.PremiumCategory
import com.example.model.SeatConfig
import com.example.ui.components.AccountStatusGateScreen
import com.example.ui.components.GuestUpgradeDialog
import com.example.ui.components.MaintenanceModeOverlay
import com.example.ui.components.PlayerAiAssistantDialog
import com.example.ui.components.SupportCenterDialog
import com.example.ui.screens.*
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.LudoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST be initialized before any Firebase Storage/Firestore/AI calls
        val initialFirebaseState = configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            val ludoViewModel: LudoViewModel = viewModel()
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val strings by ludoViewModel.strings.collectAsState()
            val currentLanguage by ludoViewModel.currentLanguage.collectAsState()
            val isGuestMode by ludoViewModel.repository.isGuestMode.collectAsState()
            val guestModeConfig by ludoViewModel.repository.guestModeConfig.collectAsState()
            val firebaseConfigState by ludoViewModel.repository.firebaseConfigState.collectAsState()

            val effectiveFirebaseState: FirebaseConfigState = remember(firebaseConfigState, initialFirebaseState) {
                if (firebaseConfigState.isAvailable) firebaseConfigState else initialFirebaseState
            }

            val firebaseUser by produceState<FirebaseUser?>(
                initialValue = runCatching {
                    if (effectiveFirebaseState.isAvailable && FirebaseConfigStatus.isInitialized(context)) {
                        Firebase.auth.currentUser
                    } else null
                }.getOrNull(),
                key1 = effectiveFirebaseState.isAvailable
            ) {
                if (!effectiveFirebaseState.isAvailable || !FirebaseConfigStatus.isInitialized(context)) {
                    value = null
                    return@produceState
                }
                val auth = runCatching { Firebase.auth }.getOrNull() ?: return@produceState
                auth.authStateFlow().collect { value = it }
            }

            LaunchedEffect(firebaseUser?.uid) {
                if (firebaseUser != null) {
                    ludoViewModel.onAuthenticatedUser(firebaseUser!!)
                }
            }

            CompositionLocalProvider(LocalAppStrings provides strings) {
                MyApplicationTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = BackgroundDark
                    ) {
                        val activeUser = firebaseUser
                        val canEnterMainApp = activeUser != null || isGuestMode
                        if (!canEnterMainApp) {
                            val unauthNav = rememberNavController()
                            NavHost(
                                navController = unauthNav,
                                startDestination = "splash",
                                enterTransition = {
                                    fadeIn(tween(240)) + slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 8 }
                                },
                                exitTransition = {
                                    fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { -it / 12 }
                                }
                            ) {
                                composable("splash") {
                                    SplashScreen(
                                        onSplashFinished = {
                                            unauthNav.navigate("onboarding") {
                                                popUpTo("splash") { inclusive = true }
                                            }
                                        }
                                    )
                                }
                                composable("onboarding") {
                                    OnboardingScreen(
                                        onContinue = {
                                            unauthNav.navigate("auth") {
                                                popUpTo("onboarding") { inclusive = true }
                                            }
                                        }
                                    )
                                }
                                composable("auth") {
                                    AuthScreen(
                                        credentialManager = credentialManager,
                                        firebaseConfigState = effectiveFirebaseState,
                                        onSignedIn = { user ->
                                            ludoViewModel.onAuthenticatedUser(user)
                                        },
                                        onContinueAsGuest = {
                                            ludoViewModel.enterGuestMode()
                                        }
                                    )
                                }
                            }
                        } else {
                            val sessionKey = activeUser?.uid ?: "guest_session"
                            key(sessionKey) {
                                val userProfile by ludoViewModel.repository.userProfile.collectAsState()
                                val friends by ludoViewModel.repository.friends.collectAsState()
                                val shopItems by ludoViewModel.repository.shopItems.collectAsState()
                                val premiumPackages by ludoViewModel.repository.premiumPackages.collectAsState()
                                val paymentOrders by ludoViewModel.repository.paymentOrders.collectAsState()
                                val adminConfig by ludoViewModel.repository.adminConfig.collectAsState()
                                val achievements by ludoViewModel.repository.achievements.collectAsState()
                                val dailyRewards by ludoViewModel.repository.dailyRewards.collectAsState()
                                val tournaments by ludoViewModel.repository.tournaments.collectAsState()
                                val notifications by ludoViewModel.repository.notifications.collectAsState()
                                val leaderboard by ludoViewModel.repository.leaderboard.collectAsState()
                                val unlockedBoards by ludoViewModel.repository.unlockedBoards.collectAsState()
                                val unlockedDiceFx by ludoViewModel.repository.unlockedDiceFx.collectAsState()
                                val powerUps by ludoViewModel.repository.powerUps.collectAsState()
                                val missions by ludoViewModel.repository.missions.collectAsState()
                                val recentMatches by ludoViewModel.repository.recentMatches.collectAsState()
                                val passPlayControl by ludoViewModel.repository.passPlayControl.collectAsState()
                                val adminAuthStatus by ludoViewModel.repository.adminAuthStatus.collectAsState()
                                val adminAuditLogs by ludoViewModel.repository.adminAuditLogs.collectAsState()
                                val liveRoomSnapshots by ludoViewModel.repository.matchAuthorityService.liveRoomSnapshots.collectAsState()
                                val suspiciousEvents by ludoViewModel.repository.suspiciousEvents.collectAsState()
                                val playerRiskProfiles by ludoViewModel.repository.playerRiskProfiles.collectAsState()

                                // Cloud Firestore & AI State
                                val cloudUserProfile by ludoViewModel.repository.cloudUserProfile.collectAsState()
                                val myAdminRoleRecord by ludoViewModel.repository.myAdminRoleRecord.collectAsState()
                                val appSettings by ludoViewModel.repository.appSettings.collectAsState()
                                val analyticsSummary by ludoViewModel.repository.realAnalyticsSummary.collectAsState()
                                val allUsersCloud by ludoViewModel.repository.allUsersCloud.collectAsState()
                                val allAdminRoles by ludoViewModel.repository.allAdminRoles.collectAsState()
                                val allRoomsCloud by ludoViewModel.repository.allRoomsCloud.collectAsState()
                                val allMatchesCloud by ludoViewModel.repository.allMatchesCloud.collectAsState()
                                val allTicketsCloud by ludoViewModel.repository.allTicketsCloud.collectAsState()
                                val myTicketsCloud by ludoViewModel.repository.myTicketsCloud.collectAsState()
                                val allReportsCloud by ludoViewModel.repository.allReportsCloud.collectAsState()
                                val allAiUsageCloud by ludoViewModel.repository.allAiUsageCloud.collectAsState()
                                val cloudAuditLogs by ludoViewModel.repository.cloudAuditLogs.collectAsState()
                                val loginActivitiesCloud by ludoViewModel.repository.loginActivitiesCloud.collectAsState()
                                val cloudPaymentOrders by ludoViewModel.repository.cloudPaymentOrders.collectAsState()
                                val cloudSyncError by ludoViewModel.repository.cloudSyncError.collectAsState()
                                val storeProducts by ludoViewModel.repository.storeProducts.collectAsState()
                                val priceHistory by ludoViewModel.repository.priceHistory.collectAsState()
                                val adSettings by ludoViewModel.repository.adSettings.collectAsState()
                                val ownerActions by ludoViewModel.repository.ownerActions.collectAsState()

                                val playerChatMessages by ludoViewModel.playerChatMessages.collectAsState()
                                val playerAiState by ludoViewModel.playerAiState.collectAsState()
                                val adminAiState by ludoViewModel.adminAiState.collectAsState()
                                val adminAiDraft by ludoViewModel.adminAiDraft.collectAsState()
                                val supportFeedback by ludoViewModel.supportActionFeedback.collectAsState()
                                val mfaVerifiedThisSession by ludoViewModel.mfaVerifiedThisSession.collectAsState()

                                val isGuestSession = activeUser == null && isGuestMode

                                val adminSessionToken = remember(adminAuthStatus, isGuestSession) {
                                    if (isGuestSession) null else ludoViewModel.repository.adminAuthService.getActiveSessionTokenOrNull()
                                }
                                val effectiveRole = remember(
                                    activeUser?.uid,
                                    activeUser?.email,
                                    activeUser?.isEmailVerified,
                                    isGuestSession,
                                    cloudUserProfile,
                                    myAdminRoleRecord
                                ) {
                                    if (isGuestSession) {
                                        com.example.model.UserRole.USER
                                    } else {
                                        ludoViewModel.repository.effectiveUserRole(activeUser)
                                    }
                                }
                                val isStaffUser = !isGuestSession && activeUser?.isEmailVerified == true && effectiveRole.isStaff()

                                var showPlayerAiDialog by remember { mutableStateOf(false) }
                                var showSupportDialog by remember { mutableStateOf(false) }
                                var pendingUpgradeFeature by remember { mutableStateOf<GuestRestrictedFeature?>(null) }
                                var showGuestUpgradeAuthScreen by remember { mutableStateOf(false) }

                                val signOutAction: () -> Unit = {
                                    if (isGuestSession) {
                                        ludoViewModel.exitGuestMode()
                                    } else {
                                        GoogleAuthManager.signOut(
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onBeforeAuthSignOut = {
                                                ludoViewModel.prepareForSignOut()
                                            }
                                        )
                                    }
                                }

                                val deleteAccountAction: () -> Unit = {
                                    if (!isGuestSession) {
                                        scope.launch {
                                            val res = GoogleAuthManager.deleteAccountWithCleanup(credentialManager) { uid ->
                                                ludoViewModel.prepareForSignOut()
                                                ludoViewModel.repository.firestoreRepo?.deleteUserAccountData(uid)
                                            }
                                            if (res.isFailure) {
                                                Toast.makeText(
                                                    context,
                                                    res.exceptionOrNull()?.localizedMessage
                                                        ?: "Please sign out and sign back in with Google before deleting your account.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        }
                                    }
                                }

                                val accountStatus = if (isGuestSession) {
                                    AccountStatus.ACTIVE
                                } else {
                                    cloudUserProfile?.statusEnum() ?: AccountStatus.ACTIVE
                                }
                                when {
                                    showGuestUpgradeAuthScreen && isGuestSession -> {
                                        AuthScreen(
                                            credentialManager = credentialManager,
                                            firebaseConfigState = effectiveFirebaseState,
                                            isUpgradeFlow = true,
                                            onSignedIn = { user ->
                                                showGuestUpgradeAuthScreen = false
                                                ludoViewModel.onAuthenticatedUser(user)
                                            },
                                            onDismissUpgrade = {
                                                showGuestUpgradeAuthScreen = false
                                            }
                                        )
                                    }

                                    accountStatus != AccountStatus.ACTIVE -> {
                                        AccountStatusGateScreen(
                                            status = accountStatus,
                                            reason = cloudUserProfile?.suspensionReason.orEmpty(),
                                            onOpenSupport = { showSupportDialog = true },
                                            onSignOut = signOutAction
                                        )
                                    }

                                    !isGuestSession && appSettings.maintenanceMode && !isStaffUser -> {
                                        MaintenanceModeOverlay(
                                            message = appSettings.maintenanceMessage,
                                            onOpenSupport = { showSupportDialog = true },
                                            onSignOut = signOutAction
                                        )
                                    }

                                    else -> {
                                        val navController = rememberNavController()
                                        NavHost(
                                            navController = navController,
                                            startDestination = "home",
                                            enterTransition = {
                                                fadeIn(tween(240)) + slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 8 }
                                            },
                                            exitTransition = {
                                                fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { -it / 12 }
                                            },
                                            popEnterTransition = {
                                                fadeIn(tween(240)) + slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 8 }
                                            },
                                            popExitTransition = {
                                                fadeOut(tween(200)) + slideOutHorizontally(tween(220)) { it / 8 }
                                            }
                                        ) {
                                            composable("home") {
                                                val readyMissions = missions.count { it.isCompleted && !it.isClaimed }
                                                val homeMonetag = remember(adSettings, appSettings.adsEnabled) {
                                                    ludoViewModel.getMonetagPlacementConfig(com.example.model.MonetagPlacement.HOME)
                                                }
                                                HomeScreen(
                                                    userProfile = userProfile,
                                                    appSettings = appSettings,
                                                    isGuestMode = isGuestSession,
                                                    onUpgradeToGoogle = {
                                                        showGuestUpgradeAuthScreen = true
                                                    },
                                                    canFreeSpinToday = ludoViewModel.repository.canFreeSpinToday,
                                                    readyMissionsCount = readyMissions,
                                                    monetagConfig = homeMonetag,
                                                    onMonetagTriggered = { pl, clicked, err ->
                                                        ludoViewModel.recordMonetagTrigger(pl, clicked, err)
                                                    },
                                                    onNavigate = { route ->
                                                        when (route) {
                                                            "game_mode_ai" -> navController.navigate("game_mode/ai")
                                                            "game_mode_friends" -> navController.navigate("game_mode/friends")
                                                            "game_mode_pass_play" -> navController.navigate("game_mode/pass_play")
                                                            "game_mode_team" -> navController.navigate("game_mode/team")
                                                            "online_multiplayer", "lobby", "tournament" -> {
                                                                if (isGuestSession) {
                                                                    pendingUpgradeFeature = GuestRestrictedFeature.ONLINE_MULTIPLAYER
                                                                } else {
                                                                    navController.navigate(route)
                                                                }
                                                            }
                                                            "leaderboard" -> {
                                                                if (isGuestSession) {
                                                                    pendingUpgradeFeature = GuestRestrictedFeature.GLOBAL_LEADERBOARD
                                                                } else {
                                                                    navController.navigate(route)
                                                                }
                                                            }
                                                            "shop_paid_plans" -> {
                                                                if (isGuestSession) {
                                                                    pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                                } else {
                                                                    navController.navigate(route)
                                                                }
                                                            }
                                                            "admin_panel" -> {
                                                                if (isStaffUser) {
                                                                    navController.navigate(route)
                                                                }
                                                            }
                                                            "home" -> { /* already home */ }
                                                            else -> navController.navigate(route)
                                                        }
                                                    },
                                                    onPlayNow = {
                                                        ludoViewModel.startNewGame(GameMode.PLAY_WITH_AI, 4)
                                                        navController.navigate("game")
                                                    },
                                                    onOpenAiCoach = { showPlayerAiDialog = true },
                                                    onOpenSupport = {
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.SUPPORT_TICKETS
                                                        } else {
                                                            showSupportDialog = true
                                                        }
                                                    }
                                                )
                                            }

                                            composable("board_studio") {
                                                val effectiveUnlockedBoards = remember(unlockedBoards, isGuestSession) {
                                                    if (isGuestSession) {
                                                        com.example.model.GuestModeConfig.BASIC_FREE_BOARDS
                                                    } else {
                                                        unlockedBoards
                                                    }
                                                }
                                                BoardStudioScreen(
                                                    userProfile = userProfile,
                                                    unlockedBoards = effectiveUnlockedBoards,
                                                    adminConfig = adminConfig,
                                                    onEquipBoard = { theme ->
                                                        if (isGuestSession && !com.example.model.GuestModeConfig.isBasicFreeBoard(theme.name, theme.shopMatchName, theme.priceCoins)) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PREMIUM_BOARDS
                                                        } else {
                                                            ludoViewModel.repository.equipBoardByName(theme.name)
                                                        }
                                                    },
                                                    onUnlockBoard = { theme ->
                                                        if (isGuestSession && !com.example.model.GuestModeConfig.isBasicFreeBoard(theme.name, theme.shopMatchName, theme.priceCoins)) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PREMIUM_BOARDS
                                                            false
                                                        } else {
                                                            ludoViewModel.repository.unlockAndEquipBoard(
                                                                boardName = theme.name,
                                                                shopMatchName = theme.shopMatchName,
                                                                coinCost = theme.priceCoins,
                                                                gemCost = theme.priceGems
                                                            )
                                                        }
                                                    },
                                                    onSubmitBdtPurchase = { pkg, method, num, trx ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                        } else {
                                                            ludoViewModel.repository.submitManualBdtPaymentOrder(pkg, method, num, trx)
                                                        }
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("dice_studio") {
                                                DiceStudioScreen(
                                                    userProfile = userProfile,
                                                    unlockedDiceFx = unlockedDiceFx,
                                                    adminConfig = adminConfig,
                                                    onEquipColor = { ludoViewModel.repository.equipDiceColor(it) },
                                                    onUnlockColor = { style, useGems ->
                                                        ludoViewModel.repository.unlockAndEquipDiceColor(style, useGems)
                                                    },
                                                    onEquipAnim = { ludoViewModel.repository.equipDiceAnim(it) },
                                                    onUnlockAnim = { style, useGems ->
                                                        ludoViewModel.repository.unlockAndEquipDiceAnim(style, useGems)
                                                    },
                                                    onEquipVictory = { ludoViewModel.repository.equipVictoryEffect(it) },
                                                    onUnlockVictory = { style, useGems ->
                                                        ludoViewModel.repository.unlockAndEquipVictoryEffect(style, useGems)
                                                    },
                                                    onSubmitBdtPurchase = { pkg, method, num, trx ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                        } else {
                                                            ludoViewModel.repository.submitManualBdtPaymentOrder(pkg, method, num, trx)
                                                        }
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("spin_wheel") {
                                                SpinWheelScreen(
                                                    userProfile = userProfile,
                                                    powerUps = powerUps,
                                                    slices = ludoViewModel.repository.spinSlices,
                                                    canFreeSpinToday = ludoViewModel.repository.canFreeSpinToday,
                                                    onSpinAwarded = { slice, isFree ->
                                                        ludoViewModel.repository.awardSpinResult(slice, isFree)
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("missions") {
                                                MissionsScreen(
                                                    userProfile = userProfile,
                                                    missions = missions,
                                                    powerUps = powerUps,
                                                    onClaimMission = { id ->
                                                        ludoViewModel.repository.claimMission(id)
                                                    },
                                                    onClaimAll = {
                                                        ludoViewModel.repository.claimAllCompletedMissions()
                                                    },
                                                    onBuyPowerUp = { type ->
                                                        ludoViewModel.repository.buyPowerUpPack(type)
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("match_history") {
                                                val visibleMatches = remember(recentMatches, isGuestSession, guestModeConfig.localHistoryLimit) {
                                                    ludoViewModel.repository.getVisibleMatchHistory(recentMatches)
                                                }
                                                MatchHistoryScreen(
                                                    userProfile = userProfile,
                                                    matches = visibleMatches,
                                                    isGuestMode = isGuestSession,
                                                    guestHistoryLimit = guestModeConfig.localHistoryLimit,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("game_mode/{type}") { backStackEntry ->
                                                val type = backStackEntry.arguments?.getString("type") ?: "ai"
                                                GameModeScreen(
                                                    initialMode = type,
                                                    userCoins = userProfile.coins,
                                                    defaultPlayerName = userProfile.username,
                                                    passPlayControl = passPlayControl,
                                                    maxPlayersAllowed = appSettings.maxPlayersAllowed,
                                                    teamModeEnabled = appSettings.teamModeEnabled,
                                                    onStartGame = { mode, count, diff, variant, preferredColor, seatConfigs, stakeCoins, isTeamMode ->
                                                        ludoViewModel.startNewGame(
                                                            mode = mode,
                                                            playerCount = count,
                                                            aiDifficulty = diff,
                                                            variant = variant,
                                                            humanPreferredColor = preferredColor,
                                                            customSeats = seatConfigs,
                                                            stakeCoins = stakeCoins,
                                                            isTeamMode = isTeamMode
                                                        )
                                                        navController.navigate("game")
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("online_multiplayer") {
                                                OnlineMultiplayerScreen(
                                                    userProfile = userProfile,
                                                    multiplayerManager = ludoViewModel.multiplayerManager,
                                                    onRoomCreatedOrJoined = {
                                                        navController.navigate("lobby")
                                                    },
                                                    onQuickMatchFound = { matchedPlayers ->
                                                        ludoViewModel.startNewGame(
                                                            mode = GameMode.ONLINE_MULTIPLAYER,
                                                            playerCount = 4,
                                                            customPlayers = matchedPlayers
                                                        )
                                                        navController.navigate("game")
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("lobby") {
                                                val lobbyMonetag = remember(adSettings, appSettings.adsEnabled) {
                                                    ludoViewModel.getMonetagPlacementConfig(com.example.model.MonetagPlacement.LOBBY)
                                                }
                                                LobbyScreen(
                                                    multiplayerManager = ludoViewModel.multiplayerManager,
                                                    monetagConfig = lobbyMonetag,
                                                    onMonetagTriggered = { pl, clicked, err ->
                                                        ludoViewModel.recordMonetagTrigger(pl, clicked, err)
                                                    },
                                                    onStartGame = { players ->
                                                        ludoViewModel.startNewGame(
                                                            mode = GameMode.ONLINE_MULTIPLAYER,
                                                            playerCount = players.size,
                                                            customPlayers = players
                                                        )
                                                        navController.navigate("game")
                                                    },
                                                    onLeaveLobby = { navController.popBackStack() }
                                                )
                                            }

                                            composable("game") {
                                                LudoGameScreen(
                                                    viewModel = ludoViewModel,
                                                    onGameOver = {
                                                        navController.navigate("result")
                                                    },
                                                    onOpenBoardStudio = {
                                                        navController.navigate("board_studio")
                                                    },
                                                    onOpenDiceStudio = {
                                                        navController.navigate("dice_studio")
                                                    },
                                                    onOpenAiCoach = {
                                                        if (appSettings.aiEnabled) {
                                                            showPlayerAiDialog = true
                                                        } else {
                                                            Toast.makeText(context, "AI Coach is disabled by Admin", Toast.LENGTH_SHORT).show()
                                                        }
                                                    },
                                                    onExitGame = {
                                                        navController.popBackStack("home", inclusive = false)
                                                    }
                                                )
                                            }

                                            composable("snake_ludo_lobby") {
                                                SnakeLudoLobbyScreen(
                                                    userProfile = userProfile,
                                                    canFreeSpinToday = ludoViewModel.repository.canFreeSpinToday,
                                                    passPlayControl = passPlayControl,
                                                    onStartSnakeGame = { mode, count, variant, seats, stake ->
                                                        ludoViewModel.snakeLudoController.startNewGame(
                                                            mode = mode,
                                                            playerCount = count,
                                                            ruleVariant = variant,
                                                            customSeats = seats,
                                                            stakeCoins = stake
                                                        )
                                                        navController.navigate("snake_ludo_game")
                                                    },
                                                    onNavigate = { route ->
                                                        navController.navigate(route)
                                                    },
                                                    onBackToLudoHome = {
                                                        navController.popBackStack("home", inclusive = false)
                                                    }
                                                )
                                            }

                                            composable("snake_ludo_game") {
                                                SnakeLudoGameScreen(
                                                    viewModel = ludoViewModel,
                                                    onOpenDiceStudio = { navController.navigate("dice_studio") },
                                                    onPlayAgain = {
                                                        val last = ludoViewModel.snakeLudoController.state.value
                                                        val seats = if (last.mode == GameMode.PASS_AND_PLAY) {
                                                            last.players.map {
                                                                SeatConfig(
                                                                    color = it.color,
                                                                    name = it.name,
                                                                    isAI = it.isAI,
                                                                    avatarId = it.avatarId
                                                                )
                                                            }
                                                        } else null
                                                        ludoViewModel.snakeLudoController.startNewGame(
                                                            mode = last.mode,
                                                            playerCount = last.players.size.coerceIn(2, 4),
                                                            ruleVariant = last.ruleVariant,
                                                            customSeats = seats,
                                                            stakeCoins = last.stakeCoins
                                                        )
                                                    },
                                                    onExitToLobby = {
                                                        navController.popBackStack("snake_ludo_lobby", inclusive = false)
                                                    }
                                                )
                                            }

                                            composable("result") {
                                                GameResultScreen(
                                                    viewModel = ludoViewModel,
                                                    onPlayAgain = {
                                                        val lastState = ludoViewModel.gameState.value
                                                        val seats = if (lastState.mode == GameMode.PASS_AND_PLAY || lastState.mode == GameMode.TEAM_UP || lastState.isTeamMode) {
                                                            lastState.players.map {
                                                                SeatConfig(
                                                                    color = it.color,
                                                                    name = it.name,
                                                                    isAI = it.isAI,
                                                                    avatarId = it.avatarId,
                                                                    teamId = it.teamId
                                                                )
                                                            }
                                                        } else null
                                                        ludoViewModel.startNewGame(
                                                            mode = lastState.mode,
                                                            playerCount = lastState.players.size.coerceIn(2, 6),
                                                            variant = lastState.variant,
                                                            customSeats = seats,
                                                            stakeCoins = lastState.stakeCoins,
                                                            isTeamMode = lastState.isTeamMode
                                                        )
                                                        navController.navigate("game") {
                                                            popUpTo("result") { inclusive = true }
                                                        }
                                                    },
                                                    onHome = {
                                                        navController.navigate("home") {
                                                            popUpTo("home") { inclusive = true }
                                                        }
                                                    }
                                                )
                                            }

                                            composable("profile") {
                                                ProfileScreen(
                                                    userProfile = userProfile,
                                                    userRole = effectiveRole,
                                                    userEmail = activeUser?.email.orEmpty(),
                                                    isGuestMode = isGuestSession,
                                                    onUpgradeToGoogle = {
                                                        showGuestUpgradeAuthScreen = true
                                                    },
                                                    onUpdateProfile = { newName, newAvatar ->
                                                        ludoViewModel.repository.updateUsernameAndAvatar(newName, newAvatar)
                                                    },
                                                    onOpenHistory = { navController.navigate("match_history") },
                                                    onOpenBoardStudio = { navController.navigate("board_studio") },
                                                    onOpenSupport = {
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.SUPPORT_TICKETS
                                                        } else {
                                                            showSupportDialog = true
                                                        }
                                                    },
                                                    onDeleteAccount = deleteAccountAction,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("leaderboard") {
                                                if (isGuestSession) {
                                                    LaunchedEffect(Unit) {
                                                        pendingUpgradeFeature = GuestRestrictedFeature.GLOBAL_LEADERBOARD
                                                        navController.popBackStack()
                                                    }
                                                } else {
                                                    LeaderboardScreen(
                                                        leaderboard = leaderboard,
                                                        onBack = { navController.popBackStack() }
                                                    )
                                                }
                                            }

                                            composable("friends") {
                                                FriendsScreen(
                                                    friends = friends,
                                                    onChallengeFriend = {
                                                        ludoViewModel.startNewGame(GameMode.PLAY_WITH_AI, 2)
                                                        navController.navigate("game")
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("shop") {
                                                val storeMonetag = remember(adSettings, appSettings.adsEnabled) {
                                                    ludoViewModel.getMonetagPlacementConfig(com.example.model.MonetagPlacement.STORE)
                                                }
                                                ShopScreen(
                                                    shopItems = shopItems,
                                                    premiumPackages = premiumPackages,
                                                    paymentOrders = paymentOrders,
                                                    adminConfig = adminConfig,
                                                    userProfile = userProfile,
                                                    isStaffUser = isStaffUser,
                                                    adminAuthStatus = adminAuthStatus,
                                                    onClaimAdminPasscode = { pass ->
                                                        ludoViewModel.repository.claimInitialAdminPasscode(pass)
                                                    },
                                                    onAuthenticateAdmin = { pass ->
                                                        ludoViewModel.repository.authenticateAdmin(pass)
                                                    },
                                                    monetagConfig = storeMonetag,
                                                    onMonetagTriggered = { pl, clicked, err ->
                                                        ludoViewModel.recordMonetagTrigger(pl, clicked, err)
                                                    },
                                                    onBuyOrEquip = { item ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PREMIUM_BOARDS
                                                        } else if (item.isUnlocked) {
                                                            ludoViewModel.repository.equipShopItem(item)
                                                        } else {
                                                            ludoViewModel.repository.buyShopItem(item)
                                                        }
                                                    },
                                                    onCreatePackageForItem = { item ->
                                                        ludoViewModel.repository.createPackageForShopItem(item)
                                                    },
                                                    onSubmitBkashOrder = { pkg, senderNum, trxId ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                        } else {
                                                            ludoViewModel.repository.submitBkashPaymentOrder(pkg, senderNum, trxId)
                                                        }
                                                    },
                                                    onSubmitManualBdtOrder = { pkg, method, senderNum, trxId ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                        } else {
                                                            ludoViewModel.repository.submitManualBdtPaymentOrder(pkg, method, senderNum, trxId)
                                                        }
                                                    },
                                                    onSubmitManualBdtOrderValidated = { pkg, method, senderNum, trxId ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                            AdminActionResult.Unauthorized(GuestRestrictedFeature.PAYMENTS_BKASH.message)
                                                        } else {
                                                            ludoViewModel.repository.submitManualBdtPaymentOrderValidated(pkg, method, senderNum, trxId)
                                                        }
                                                    },
                                                    onNavigateToAdmin = {
                                                        if (isStaffUser) navController.navigate("admin_panel")
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("shop_paid_plans") {
                                                val storeMonetag = remember(adSettings, appSettings.adsEnabled) {
                                                    ludoViewModel.getMonetagPlacementConfig(com.example.model.MonetagPlacement.STORE)
                                                }
                                                ShopScreen(
                                                    shopItems = shopItems,
                                                    premiumPackages = premiumPackages,
                                                    paymentOrders = paymentOrders,
                                                    adminConfig = adminConfig,
                                                    userProfile = userProfile,
                                                    isStaffUser = isStaffUser,
                                                    adminAuthStatus = adminAuthStatus,
                                                    onClaimAdminPasscode = { pass ->
                                                        ludoViewModel.repository.claimInitialAdminPasscode(pass)
                                                    },
                                                    onAuthenticateAdmin = { pass ->
                                                        ludoViewModel.repository.authenticateAdmin(pass)
                                                    },
                                                    initialMainTab = ShopMainTab.BKASH_STORE,
                                                    initialPremiumCategory = PremiumCategory.PAID_PLANS,
                                                    monetagConfig = storeMonetag,
                                                    onMonetagTriggered = { pl, clicked, err ->
                                                        ludoViewModel.recordMonetagTrigger(pl, clicked, err)
                                                    },
                                                    onBuyOrEquip = { item ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PREMIUM_BOARDS
                                                        } else if (item.isUnlocked) {
                                                            ludoViewModel.repository.equipShopItem(item)
                                                        } else {
                                                            ludoViewModel.repository.buyShopItem(item)
                                                        }
                                                    },
                                                    onCreatePackageForItem = { item ->
                                                        ludoViewModel.repository.createPackageForShopItem(item)
                                                    },
                                                    onSubmitBkashOrder = { pkg, senderNum, trxId ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                        } else {
                                                            ludoViewModel.repository.submitBkashPaymentOrder(pkg, senderNum, trxId)
                                                        }
                                                    },
                                                    onSubmitManualBdtOrder = { pkg, method, senderNum, trxId ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                        } else {
                                                            ludoViewModel.repository.submitManualBdtPaymentOrder(pkg, method, senderNum, trxId)
                                                        }
                                                    },
                                                    onSubmitManualBdtOrderValidated = { pkg, method, senderNum, trxId ->
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.PAYMENTS_BKASH
                                                            AdminActionResult.Unauthorized(GuestRestrictedFeature.PAYMENTS_BKASH.message)
                                                        } else {
                                                            ludoViewModel.repository.submitManualBdtPaymentOrderValidated(pkg, method, senderNum, trxId)
                                                        }
                                                    },
                                                    onNavigateToAdmin = {
                                                        if (isStaffUser) navController.navigate("admin_panel")
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("admin_panel") {
                                                val staffUser = activeUser
                                                if (isGuestSession || staffUser == null || !isStaffUser) {
                                                    LaunchedEffect(Unit) {
                                                        navController.popBackStack()
                                                    }
                                                } else {
                                                AdminPanelScreen(
                                                    currentUserRole = effectiveRole,
                                                    currentUserEmail = staffUser.email.orEmpty(),
                                                    currentUserUid = staffUser.uid,
                                                    isEmailVerified = staffUser.isEmailVerified,
                                                    mfaVerifiedThisSession = mfaVerifiedThisSession,
                                                    onMfaVerified = { verified ->
                                                        ludoViewModel.markMfaVerified(verified)
                                                    },
                                                    adminConfig = adminConfig,
                                                    appSettings = appSettings,
                                                    analyticsSummary = analyticsSummary,
                                                    cloudUsers = allUsersCloud,
                                                    adminRoles = allAdminRoles,
                                                    cloudRooms = allRoomsCloud,
                                                    cloudMatches = allMatchesCloud,
                                                    cloudTickets = allTicketsCloud,
                                                    cloudReports = allReportsCloud,
                                                    cloudAiUsage = allAiUsageCloud,
                                                    cloudAuditLogs = cloudAuditLogs,
                                                    loginActivities = loginActivitiesCloud,
                                                    cloudPaymentOrders = cloudPaymentOrders,
                                                    cloudSyncError = cloudSyncError,
                                                    adminAiState = adminAiState,
                                                    adminAiDraft = adminAiDraft,
                                                    feedbackMessage = supportFeedback,
                                                    onConsumeFeedback = { ludoViewModel.consumeActionFeedback() },
                                                    paymentOrders = paymentOrders,
                                                    userProfile = userProfile,
                                                    adminAuthStatus = adminAuthStatus,
                                                    sessionToken = adminSessionToken,
                                                    liveRooms = liveRoomSnapshots,
                                                    auditLogs = adminAuditLogs,
                                                    matchAuthorityService = ludoViewModel.repository.matchAuthorityService,
                                                    suspiciousEvents = suspiciousEvents,
                                                    playerRiskProfiles = playerRiskProfiles,
                                                    storeProducts = storeProducts,
                                                    priceHistory = priceHistory,
                                                    adSettings = adSettings,
                                                    ownerActions = ownerActions,
                                                    onToggleRoomOwnerControl = { rid, enabled ->
                                                        ludoViewModel.toggleRoomOwnerControl(rid, enabled)
                                                    },
                                                    onOwnerAssignColorAndUid = { rid, seat, color, uid, name ->
                                                        ludoViewModel.ownerAssignPlayerColorAndUid(rid, seat, color, uid, name)
                                                    },
                                                    onOwnerApplyDiceControl = { rid, forced, queue, rep, repCount, prob ->
                                                        ludoViewModel.ownerApplyDiceControl(rid, forced, queue, rep, repCount, prob)
                                                    },
                                                    onOwnerSetNextTurn = { rid, seat ->
                                                        ludoViewModel.ownerSetNextTurn(rid, seat)
                                                    },
                                                    onOwnerControlToken = { rid, seat, tokId, act, steps ->
                                                        ludoViewModel.ownerControlToken(rid, seat, tokId, act, steps)
                                                    },
                                                    onOwnerDeclareModifiedWinner = { rid, seat, reason ->
                                                        ludoViewModel.ownerDeclareModifiedWinner(rid, seat, reason)
                                                    },
                                                    onOwnerUpsertStoreProduct = { prod ->
                                                        ludoViewModel.ownerUpsertStoreProduct(prod)
                                                    },
                                                    onOwnerUpdateProductPrice = { pid, np, ns, ds, de, act, av, reason ->
                                                        ludoViewModel.ownerUpdateProductPrice(pid, np, ns, ds, de, act, av, reason)
                                                    },
                                                    onOwnerRestoreProductPrice = { hist ->
                                                        ludoViewModel.ownerRestoreProductPrice(hist)
                                                    },
                                                    onOwnerDeleteStoreProduct = { pid ->
                                                        ludoViewModel.ownerDeleteStoreProduct(pid)
                                                    },
                                                    onOwnerSaveMonetagSetting = { setting ->
                                                        ludoViewModel.ownerSaveMonetagSetting(setting)
                                                    },
                                                    onReviewSuspiciousActivity = { eventId, decision, note ->
                                                        ludoViewModel.repository.reviewSuspiciousActivity(
                                                            eventId = eventId,
                                                            decision = decision,
                                                            note = note,
                                                            sessionToken = adminSessionToken
                                                        )
                                                    },
                                                    onClaimPasscode = { pass ->
                                                        ludoViewModel.repository.claimInitialAdminPasscode(pass)
                                                    },
                                                    onAuthenticate = { pass ->
                                                        ludoViewModel.repository.authenticateAdmin(pass)
                                                    },
                                                    onRotatePasscode = { cur, next ->
                                                        ludoViewModel.repository.rotateAdminPasscode(cur, next, adminSessionToken)
                                                    },
                                                    onLogoutAdmin = {
                                                        ludoViewModel.markMfaVerified(false)
                                                        ludoViewModel.repository.adminAuthService.revokeSession()
                                                    },
                                                    onLaunchPrivateTestGame = { count, variant, isTeam ->
                                                        ludoViewModel.startPrivateTestMatch(
                                                            playerCount = count,
                                                            variant = variant,
                                                            isTeamMode = isTeam,
                                                            adminSessionToken = adminSessionToken
                                                        )
                                                        navController.navigate("game")
                                                    },
                                                    onUpdateAdminConfig = { cfg ->
                                                        ludoViewModel.repository.updateAdminConfig(cfg, adminSessionToken)
                                                    },
                                                    onSaveCloudAppSettings = { cfg ->
                                                        ludoViewModel.saveCloudAppSettings(cfg)
                                                    },
                                                    onUpdateUserStatus = { uid, st, reason, flags, limitMs ->
                                                        ludoViewModel.updateUserStatusByAdmin(uid, st, reason, flags, limitMs)
                                                    },
                                                    onAssignRbacRole = { uid, email, name, role ->
                                                        ludoViewModel.assignRbacRole(uid, email, name, role)
                                                    },
                                                    onUpdateTicket = { id, status, reply, hint ->
                                                        ludoViewModel.updateSupportTicketByAdmin(id, status, reply, hint)
                                                    },
                                                    onReviewReport = { id, status, note ->
                                                        ludoViewModel.reviewUserReportByAdmin(id, status, note)
                                                    },
                                                    onPublishMaintenance = { enabled, msg ->
                                                        ludoViewModel.publishMaintenanceMode(enabled, msg)
                                                    },
                                                    onGenerateAiDraft = { kind, extra ->
                                                        ludoViewModel.requestAdminAiDraft(kind, extra)
                                                    },
                                                    onTriageTicketWithAi = { ticket, cb ->
                                                        ludoViewModel.triageSupportTicketWithAi(ticket, cb)
                                                    },
                                                    onConfirmPublishAiAnnouncement = { title, body ->
                                                        ludoViewModel.applyConfirmedAnnouncementDraft(title, body)
                                                    },
                                                    onClearAiDraft = { ludoViewModel.clearAdminAiDraft() },
                                                    onClearCloudError = { ludoViewModel.repository.clearCloudError() },
                                                    onApproveOrder = { orderId, note ->
                                                        ludoViewModel.repository.approvePaymentOrder(orderId, note, adminSessionToken)
                                                    },
                                                    onRejectOrder = { orderId, reason ->
                                                        ludoViewModel.repository.rejectPaymentOrder(orderId, reason, adminSessionToken)
                                                    },
                                                    onDeleteOrder = { orderId ->
                                                        ludoViewModel.repository.deletePaymentOrder(orderId, adminSessionToken)
                                                    },
                                                    onAddCoins = { amt ->
                                                        ludoViewModel.repository.adminAddCoins(amt, adminSessionToken)
                                                    },
                                                    onAddGems = { amt ->
                                                        ludoViewModel.repository.adminAddGems(amt, adminSessionToken)
                                                    },
                                                    onSetLevel = { lvl ->
                                                        ludoViewModel.repository.adminSetLevel(lvl, adminSessionToken)
                                                    },
                                                    onSetVip = { isVip, days ->
                                                        ludoViewModel.repository.adminSetVip(isVip, days, adminSessionToken)
                                                    },
                                                    onUnlockAllShopItems = {
                                                        ludoViewModel.repository.adminUnlockAllShopItems(adminSessionToken)
                                                    },
                                                    onResetProfile = {
                                                        ludoViewModel.repository.adminResetProfile(adminSessionToken)
                                                    },
                                                    onBroadcastNotification = { title, msg, type ->
                                                        ludoViewModel.repository.adminBroadcastNotification(title, msg, type, adminSessionToken)
                                                    },
                                                    onSimulateTestOrder = {
                                                        ludoViewModel.repository.adminSimulateDemoOrder(adminSessionToken)
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                                }
                                            }

                                            composable("achievements") {
                                                AchievementsScreen(
                                                    achievements = achievements,
                                                    onClaimReward = { id ->
                                                        ludoViewModel.repository.claimAchievement(id)
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("daily_rewards") {
                                                DailyRewardsScreen(
                                                    dailyRewards = dailyRewards,
                                                    onClaimDay = { dayNum ->
                                                        ludoViewModel.repository.claimDailyReward(dayNum)
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("tournament") {
                                                TournamentScreen(
                                                    tournaments = tournaments,
                                                    onJoinTournament = {
                                                        ludoViewModel.startNewGame(GameMode.TOURNAMENT, 4)
                                                        navController.navigate("game")
                                                    },
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("notifications") {
                                                NotificationsScreen(
                                                    notifications = notifications,
                                                    onBack = { navController.popBackStack() }
                                                )
                                            }

                                            composable("settings") {
                                                SettingsScreen(
                                                    soundManager = ludoViewModel.soundManager,
                                                    currentLanguage = currentLanguage,
                                                    currentUserRole = effectiveRole,
                                                    isEmailVerified = activeUser?.isEmailVerified == true,
                                                    isGuestMode = isGuestSession,
                                                    isGoogleSignInReady = effectiveFirebaseState.isGoogleSignInReady,
                                                    requireMfa = appSettings.requireAdminMfa,
                                                    adminAuthStatus = adminAuthStatus,
                                                    onClaimAdminPasscode = { pass ->
                                                        ludoViewModel.repository.claimInitialAdminPasscode(pass)
                                                    },
                                                    onAuthenticateAdmin = { pass ->
                                                        ludoViewModel.repository.authenticateAdmin(pass)
                                                    },
                                                    onLanguageChange = { lang ->
                                                        ludoViewModel.setLanguage(lang)
                                                    },
                                                    onOpenSupport = {
                                                        if (isGuestSession) {
                                                            pendingUpgradeFeature = GuestRestrictedFeature.SUPPORT_TICKETS
                                                        } else {
                                                            showSupportDialog = true
                                                        }
                                                    },
                                                    onUpgradeToGoogle = {
                                                        showGuestUpgradeAuthScreen = true
                                                    },
                                                    onBack = { navController.popBackStack() },
                                                    onLogout = signOutAction,
                                                    onNavigateToAdmin = {
                                                        if (isStaffUser) navController.navigate("admin_panel")
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                pendingUpgradeFeature?.let { restricted ->
                                    GuestUpgradeDialog(
                                        feature = restricted,
                                        firebaseConfigState = effectiveFirebaseState,
                                        onUpgradeWithGoogle = {
                                            pendingUpgradeFeature = null
                                            showGuestUpgradeAuthScreen = true
                                        },
                                        onDismiss = { pendingUpgradeFeature = null }
                                    )
                                }

                                if (showPlayerAiDialog) {
                                    PlayerAiAssistantDialog(
                                        messages = playerChatMessages,
                                        aiState = playerAiState,
                                        remainingQuota = ludoViewModel.remainingAiQuota(activeUser?.uid ?: "guest_local"),
                                        aiEnabled = appSettings.aiEnabled,
                                        onSendPrompt = { prompt ->
                                            ludoViewModel.sendPlayerAiMessage(prompt)
                                        },
                                        onClearChat = {
                                            ludoViewModel.clearPlayerAiChat()
                                        },
                                        onDismiss = { showPlayerAiDialog = false }
                                    )
                                }

                                if (showSupportDialog && !isGuestSession) {
                                    SupportCenterDialog(
                                        myTickets = myTicketsCloud,
                                        feedbackMessage = supportFeedback,
                                        onConsumeFeedback = { ludoViewModel.consumeActionFeedback() },
                                        onSubmitTicket = { subj, msg, cat ->
                                            ludoViewModel.submitPlayerSupportTicket(subj, msg, cat)
                                        },
                                        onSubmitReport = { target, room, reason, details ->
                                            ludoViewModel.submitPlayerReport(target, room, reason, details)
                                        },
                                        onDismiss = { showSupportDialog = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
