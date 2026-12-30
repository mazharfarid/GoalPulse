package com.goalpulse.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.goalpulse.app.core.model.PollSummary
import com.goalpulse.app.core.model.ReactionCounts
import com.goalpulse.app.data.monetization.AdManager
import com.goalpulse.app.data.monetization.BillingManager
import com.goalpulse.app.ui.screens.LeaguesScreen
import com.goalpulse.app.ui.screens.MatchDetailScreen
import com.goalpulse.app.ui.screens.MatchesScreen
import com.goalpulse.app.ui.screens.OnboardingScreen
import com.goalpulse.app.ui.screens.OtpVerificationScreen
import com.goalpulse.app.ui.screens.ProfileScreen
import com.goalpulse.app.ui.screens.SignInScreen
import com.goalpulse.app.ui.screens.SignUpScreen
import com.goalpulse.app.ui.screens.TrendingNewsScreen
import com.goalpulse.app.ui.theme.GoalPulseTheme
import com.goalpulse.app.ui.viewmodel.GoalPulseViewModel

private data class BottomTab(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    private val app by lazy { application as GoalPulseApp }
    private val viewModel: GoalPulseViewModel by viewModels {
        GoalPulseViewModel.Factory(this, app.repository, app.preferencesStore)
    }
    private lateinit var billingManager: BillingManager
    private var pendingDeepLinkFixtureId by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AdManager.initializeWithConsent(this)
        billingManager = BillingManager(this) { isPro ->
            viewModel.setPro(isPro)
        }.also { it.startConnection() }

        pendingDeepLinkFixtureId = extractMatchId(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            var editingFavorites by remember { mutableStateOf(false) }

            GoalPulseTheme(
                themeMode = state.prefs.themeMode,
                language = state.prefs.language
            ) {
                if (!state.prefs.onboardingCompleted || editingFavorites) {
                    Box(modifier = Modifier.fillMaxSize().safeDrawingPadding()) {
                        OnboardingScreen(
                            leagues = state.leagues,
                            teams = state.teams,
                            initialLeagueIds = state.prefs.favoriteLeagueIds,
                            initialTeamIds = state.prefs.favoriteTeamIds,
                            onComplete = { leagues, teams ->
                                viewModel.completeOnboarding(leagues, teams)
                                editingFavorites = false
                            }
                        )
                    }
                } else {
                    MainScaffold(
                        state = state,
                        viewModel = viewModel,
                        billingManager = billingManager,
                        deepLinkFixtureId = pendingDeepLinkFixtureId,
                        onDeepLinkConsumed = { pendingDeepLinkFixtureId = null },
                        onEditFavorites = { editingFavorites = true }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingDeepLinkFixtureId = extractMatchId(intent)
    }

    private fun extractMatchId(intent: Intent?): Int? {
        val uri = intent?.data ?: return null
        if (uri.scheme == "goalpulse" && uri.host == "match") {
            return uri.lastPathSegment?.toIntOrNull()
        }
        return null
    }
}

@Composable
private fun MainScaffold(
    state: com.goalpulse.app.ui.viewmodel.GoalPulseUiState,
    viewModel: GoalPulseViewModel,
    billingManager: BillingManager,
    deepLinkFixtureId: Int?,
    onDeepLinkConsumed: () -> Unit,
    onEditFavorites: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val tabs = remember {
        listOf(
            BottomTab("matches", R.string.nav_matches, Icons.Rounded.SportsSoccer),
            BottomTab("leagues", R.string.nav_leagues, Icons.Rounded.Leaderboard),
            BottomTab("news", R.string.nav_news, Icons.Rounded.Newspaper),
            BottomTab("profile", R.string.nav_profile, Icons.Rounded.Person)
        )
    }

    LaunchedEffect(deepLinkFixtureId, state.fixtures) {
        if (deepLinkFixtureId != null && state.fixtures.any { it.fixtureId == deepLinkFixtureId }) {
            navController.navigate("match/$deepLinkFixtureId")
            onDeepLinkConsumed()
        }
    }

    LaunchedEffect(state.prefs.pendingVerificationEmail) {
        if (state.prefs.pendingVerificationEmail != null && currentRoute != "auth/verify-otp") {
            navController.navigate("auth/verify-otp") { launchSingleTop = true }
        }
    }

    val showBottomBar = tabs.any { it.route == currentRoute }

    Scaffold(
        modifier = Modifier.fillMaxSize().safeDrawingPadding(),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    tabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo("matches") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = {
                                Text(
                                    stringResource(tab.labelRes),
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "matches",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("matches") {
                MatchesScreen(
                    state = state,
                    onSelectDate = viewModel::selectDate,
                    onSelectLeague = viewModel::selectLeagueFilter,
                    onToggleLiveOnly = viewModel::toggleLiveOnly,
                    onToggleFollowingOnly = viewModel::toggleFollowingOnly,
                    onSearchChange = viewModel::updateSearchQuery,
                    onToggleFavoriteMatch = viewModel::toggleFavoriteMatch,
                    onRefresh = { viewModel.refreshAll(initial = false) },
                    onMatchClick = { fixtureId -> navController.navigate("match/$fixtureId") },
                    onUpgradeClick = { navController.navigate("profile") }
                )
            }
            composable("leagues") {
                LeaguesScreen(
                    state = state,
                    onSelectLeague = viewModel::selectStandingsLeague
                )
            }
            composable("news") {
                TrendingNewsScreen(
                    state = state,
                    onSelectRegion = viewModel::selectNewsRegion,
                    onRefreshNews = viewModel::refreshNews,
                    onUpgradeClick = { navController.navigate("profile") }
                )
            }
            composable("profile") {
                ProfileScreen(
                    state = state,
                    billingManager = billingManager,
                    onLanguageChange = viewModel::setLanguage,
                    onThemeChange = viewModel::setThemeMode,
                    onNotificationPrefsChange = viewModel::updateNotificationPrefs,
                    onTogglePro = viewModel::setPro,
                    onOpenSignIn = { navController.navigate("auth/signin") },
                    onOpenSignUp = { navController.navigate("auth/signup") },
                    onOpenVerifyOtp = { navController.navigate("auth/verify-otp") },
                    onSignOut = viewModel::signOut,
                    onDeleteAccount = viewModel::deleteAccount,
                    onEditFavorites = onEditFavorites,
                    onClearFeedback = viewModel::clearAuthFeedback
                )
            }
            composable("auth/signin") {
                SignInScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onNavigateToSignUp = {
                        navController.navigate("auth/signup") {
                            popUpTo("auth/signin") { inclusive = true }
                        }
                    },
                    onSubmitSignIn = { email, password ->
                        viewModel.submitSignIn(email, password) {
                            navController.navigate("profile") {
                                popUpTo("matches") { saveState = true }
                                launchSingleTop = true
                            }
                        }
                    },
                    onSubmitSso = { email, name ->
                        viewModel.submitSsoSignIn("google", email, name) {
                            navController.navigate("auth/verify-otp") {
                                launchSingleTop = true
                            }
                        }
                    },
                    onClearError = viewModel::clearAuthError
                )
            }
            composable("auth/signup") {
                SignUpScreen(
                    state = state,
                    onBack = { navController.popBackStack() },
                    onNavigateToSignIn = {
                        navController.navigate("auth/signin") {
                            popUpTo("auth/signup") { inclusive = true }
                        }
                    },
                    onSubmitSignUp = { fullName, email, password ->
                        viewModel.submitSignUp(fullName, email, password) {
                            navController.navigate("auth/verify-otp") {
                                launchSingleTop = true
                            }
                        }
                    },
                    onSubmitSso = { email, name ->
                        viewModel.submitSsoSignIn("google", email, name) {
                            navController.navigate("auth/verify-otp") {
                                launchSingleTop = true
                            }
                        }
                    },
                    onClearError = viewModel::clearAuthError
                )
            }
            composable("auth/verify-otp") {
                OtpVerificationScreen(
                    state = state,
                    onBack = {
                        navController.navigate("auth/signup") {
                            popUpTo("auth/verify-otp") { inclusive = true }
                        }
                    },
                    onVerifyCode = { code ->
                        viewModel.submitOtpCode(code) {
                            navController.navigate("matches") {
                                popUpTo("matches") { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    },
                    onResendCode = viewModel::resendOtp,
                    onClearError = viewModel::clearAuthError
                )
            }
            composable(
                route = "match/{fixtureId}",
                arguments = listOf(navArgument("fixtureId") { type = NavType.IntType })
            ) { entry ->
                val fixtureId = entry.arguments?.getInt("fixtureId") ?: return@composable
                val fixture = state.fixtures.firstOrNull { it.fixtureId == fixtureId }
                    ?: state.fixtures.firstOrNull()
                    ?: return@composable
                MatchDetailScreen(
                    fixture = fixture,
                    isFavorite = fixture.fixtureId in state.prefs.favoriteMatchIds,
                    isAlertEnabled = fixture.fixtureId in state.prefs.matchAlertIds,
                    pollSummary = state.polls[fixture.fixtureId] ?: PollSummary(fixture.fixtureId, 120, 45, 95),
                    savedVote = state.prefs.localPollVotes[fixture.fixtureId],
                    reactions = state.reactions[fixture.fixtureId] ?: ReactionCounts(18, 32, 4, 7),
                    countryCode = state.prefs.countryCode,
                    isPro = state.prefs.isPro,
                    isH2HUnlocked = fixture.fixtureId in state.prefs.h2hUnlockedFixtures,
                    onBack = { navController.popBackStack() },
                    onToggleFavorite = { viewModel.toggleFavoriteMatch(fixture.fixtureId) },
                    onToggleAlert = { enabled -> viewModel.toggleMatchAlert(fixture.fixtureId, enabled) },
                    onVote = { vote -> viewModel.voteInPoll(fixture.fixtureId, vote) },
                    onReact = { emoji -> viewModel.reactToMatch(fixture.fixtureId, emoji) },
                    onUnlockH2H = { viewModel.unlockDeepH2H(fixture.fixtureId) }
                )
            }
        }
    }
}

