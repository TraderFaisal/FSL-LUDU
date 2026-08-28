package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.localization.LocalAppStrings
import com.example.model.GameMode
import com.example.ui.screens.*
import com.example.ui.theme.BackgroundDark
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.LudoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val ludoViewModel: LudoViewModel = viewModel()
            val strings by ludoViewModel.strings.collectAsState()
            val currentLanguage by ludoViewModel.currentLanguage.collectAsState()
            val userProfile by ludoViewModel.repository.userProfile.collectAsState()
            val friends by ludoViewModel.repository.friends.collectAsState()
            val shopItems by ludoViewModel.repository.shopItems.collectAsState()
            val achievements by ludoViewModel.repository.achievements.collectAsState()
            val dailyRewards by ludoViewModel.repository.dailyRewards.collectAsState()
            val tournaments by ludoViewModel.repository.tournaments.collectAsState()
            val notifications by ludoViewModel.repository.notifications.collectAsState()
            val leaderboard by ludoViewModel.repository.leaderboard.collectAsState()

            CompositionLocalProvider(LocalAppStrings provides strings) {
                MyApplicationTheme {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = BackgroundDark
                    ) {
                        val navController = rememberNavController()

                        NavHost(
                            navController = navController,
                            startDestination = "splash"
                        ) {
                            composable("splash") {
                                SplashScreen(
                                    onSplashFinished = {
                                        navController.navigate("onboarding") {
                                            popUpTo("splash") { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable("onboarding") {
                                OnboardingScreen(
                                    onContinue = {
                                        navController.navigate("auth") {
                                            popUpTo("onboarding") { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable("auth") {
                                AuthScreen(
                                    onAuthSuccess = { username, isGuest ->
                                        ludoViewModel.repository.updateProfile { p ->
                                            p.copy(username = username, isGuest = isGuest)
                                        }
                                        navController.navigate("home") {
                                            popUpTo("auth") { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable("home") {
                                HomeScreen(
                                    userProfile = userProfile,
                                    onNavigate = { route ->
                                        when (route) {
                                            "game_mode_ai" -> navController.navigate("game_mode/ai")
                                            "game_mode_friends" -> navController.navigate("game_mode/friends")
                                            else -> navController.navigate(route)
                                        }
                                    },
                                    onPlayNow = {
                                        ludoViewModel.startNewGame(GameMode.PLAY_WITH_AI, 4)
                                        navController.navigate("game")
                                    }
                                )
                            }

                            composable("game_mode/{type}") { backStackEntry ->
                                val type = backStackEntry.arguments?.getString("type") ?: "ai"
                                GameModeScreen(
                                    initialMode = type,
                                    onStartGame = { mode, count, diff ->
                                        ludoViewModel.startNewGame(mode, count, diff)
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
                                LobbyScreen(
                                    multiplayerManager = ludoViewModel.multiplayerManager,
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
                                    onExitGame = {
                                        navController.popBackStack("home", inclusive = false)
                                    }
                                )
                            }

                            composable("result") {
                                GameResultScreen(
                                    viewModel = ludoViewModel,
                                    onPlayAgain = {
                                        ludoViewModel.startNewGame(GameMode.PLAY_WITH_AI, 4)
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
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("leaderboard") {
                                LeaderboardScreen(
                                    leaderboard = leaderboard,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("friends") {
                                FriendsScreen(
                                    friends = friends,
                                    onChallengeFriend = { friend ->
                                        ludoViewModel.startNewGame(GameMode.PLAY_WITH_AI, 2)
                                        navController.navigate("game")
                                    },
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable("shop") {
                                ShopScreen(
                                    shopItems = shopItems,
                                    userProfile = userProfile,
                                    onBuyOrEquip = { item ->
                                        if (item.isUnlocked) {
                                            ludoViewModel.repository.equipShopItem(item)
                                        } else {
                                            ludoViewModel.repository.buyShopItem(item)
                                        }
                                    },
                                    onBack = { navController.popBackStack() }
                                )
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
                                    onJoinTournament = { tourney ->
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
                                    onLanguageChange = { lang ->
                                        ludoViewModel.setLanguage(lang)
                                    },
                                    onBack = { navController.popBackStack() },
                                    onLogout = {
                                        navController.navigate("auth") {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
