package com.example.ishitr_t_mobile_android.ui.navig

import android.app.Activity
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ishitr_t_mobile_android.ui.family.FamilyGroupScreen
import com.example.ishitr_t_mobile_android.ui.addmember.AddMemberScreen
import com.example.ishitr_t_mobile_android.ui.memberdetails.MemberDetailsScreen
import com.example.ishitr_t_mobile_android.ui.history.HistoryScreen
import com.example.ishitr_t_mobile_android.ui.login.LoginScreen
import com.example.ishitr_t_mobile_android.ui.main.MainScreen
import com.example.ishitr_t_mobile_android.ui.onboarding.OnboardingScreen
import com.example.ishitr_t_mobile_android.ui.stats.StatisticsScreen
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.TMobileBrandLogo
import com.example.ishitr_t_mobile_android.ui.theme.TMobilePrimaryButton
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import com.example.ishitr_t_mobile_android.ui.verification.VerificationScreen
import org.koin.androidx.compose.koinViewModel

private const val TRANSITION_DURATION_MS = 300

@Composable
fun AppNavigation() {
    val context = LocalContext.current
    val activity = context as? Activity
    val startupViewModel: AppStartupViewModel = koinViewModel()
    val startupAuthState by startupViewModel.authState.collectAsStateWithLifecycle()
    val userSession by startupViewModel.userSession.collectAsStateWithLifecycle()
    val currentRole = userSession?.activeRole ?: UserRole.OWNER

    when (val state = startupAuthState) {
        StartupAuthState.Loading -> {
            StartupLoadingScreen()
        }

        is StartupAuthState.Error -> {
            StartupErrorScreen(message = state.message, onRetry = startupViewModel::checkSession)
        }

        StartupAuthState.Authorized,
        StartupAuthState.NeedsOnboarding,
        StartupAuthState.Unauthorized -> {
            val navController = rememberNavController()
            val startDestination = remember {
                when (state) {
                    StartupAuthState.Authorized -> AppRoute.Main.route
                    StartupAuthState.NeedsOnboarding -> AppRoute.Onboarding.route
                    else -> AppRoute.Login.route
                }
            }

            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(navController) {
                startupViewModel.globalMessage.collect { message ->
                    navController.navigate(AppRoute.Login.route) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                    snackbarHostState.showSnackbar(message)
                }
            }

            Scaffold(
                modifier = Modifier
                    .fillMaxSize()
                    .background(AppTheme.colorScheme.background)
                    .safeDrawingPadding(),
                containerColor = AppTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .background(AppTheme.colorScheme.background),
                    enterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(TRANSITION_DURATION_MS)
                        ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
                    },
                    exitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Start,
                            animationSpec = tween(TRANSITION_DURATION_MS)
                        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS))
                    },
                    popEnterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(TRANSITION_DURATION_MS)
                        ) + fadeIn(animationSpec = tween(TRANSITION_DURATION_MS))
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.End,
                            animationSpec = tween(TRANSITION_DURATION_MS)
                        ) + fadeOut(animationSpec = tween(TRANSITION_DURATION_MS))
                    }
                ) {
                    composable(AppRoute.Login.route) {
                        LoginScreen(
                            onBackClick = {
                                activity?.finish()
                            },
                            onNavigateToVerification = { phone, sessionId, cooldownSeconds ->
                                navController.navigateSingleTop(
                                    AppRoute.Verification.createRoute(
                                        phone = phone,
                                        sessionId = sessionId,
                                        cooldownSeconds = cooldownSeconds
                                    )
                                )
                            }
                        )
                    }

                    composable(
                        route = AppRoute.Verification.route,
                        arguments = listOf(
                            navArgument(AppRoute.Verification.ARG_PHONE) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument(AppRoute.Verification.ARG_SESSION_ID) {
                                type = NavType.StringType
                                defaultValue = ""
                            },
                            navArgument(AppRoute.Verification.ARG_COOLDOWN) {
                                type = NavType.IntType
                                defaultValue = 60
                            }
                        )
                    ) { backStackEntry ->
                        val encodedPhone = backStackEntry.arguments
                            ?.getString(AppRoute.Verification.ARG_PHONE)
                            .orEmpty()
                        val phone = Uri.decode(encodedPhone)
                        val sessionId = Uri.decode(
                            backStackEntry.arguments
                                ?.getString(AppRoute.Verification.ARG_SESSION_ID)
                                .orEmpty()
                        )
                        val cooldownSeconds = backStackEntry.arguments
                            ?.getInt(AppRoute.Verification.ARG_COOLDOWN)
                            ?: 60

                        VerificationScreen(
                            phone = phone,
                            sessionId = sessionId,
                            cooldownSeconds = cooldownSeconds,
                            onBackClick = {
                                navController.safePopBackStack()
                            },
                            onConfirmSuccess = { session ->
                                startupViewModel.onAuthorized(session)
                                val targetRoute = if (session.needsOnboarding) {
                                    AppRoute.Onboarding.route
                                } else {
                                    AppRoute.Main.route
                                }
                                navController.navigate(targetRoute) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onChangePhoneClick = {
                                navController.safePopBackStack()
                            }
                        )
                    }

                    composable(AppRoute.Onboarding.route) {
                        OnboardingScreen(
                            onOnboardingSuccess = { session ->
                                startupViewModel.onOnboardingCompleted(session)
                                navController.navigate(AppRoute.Main.route) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                    launchSingleTop = true
                                }
                            },
                            onBackClick = {
                                navController.safePopBackStack()
                            }
                        )
                    }

                    composable(AppRoute.Main.route) {
                        MainScreen(
                            userSession = userSession,
                            onAddMember = { navController.navigateSingleTop(AppRoute.AddMember.createRoute(it)) },
                            onNavigateToFamily = {
                                navController.navigateSingleTop(AppRoute.Family.route)
                            },
                            onNavigateToStats = { metric ->
                                navController.navigateSingleTop(AppRoute.Stats.createRoute(metric))
                            },
                            onLogoutClick = {
                                startupViewModel.logout {
                                    navController.navigate(AppRoute.Login.route) {
                                        popUpTo(navController.graph.id) { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }

                    composable(AppRoute.Family.route) {
                        FamilyGroupScreen(
                            onAddMember = { navController.navigateSingleTop(AppRoute.AddMember.createRoute(it)) },
                            onEditMember = { group, member ->
                                navController.navigateSingleTop(AppRoute.MemberDetails.createRoute(group, member))
                            },
                            onBackClick = {
                                navController.safePopBackStack()
                            },
                            onNavigateToStats = {
                                navController.navigateSingleTop(AppRoute.Stats.createRoute())
                            },
                            onNavigateToHistory = {
                                navController.navigateSingleTop(AppRoute.History.route)
                            }
                        )
                    }

                    composable(
                        route = AppRoute.Stats.route,
                        arguments = listOf(
                            navArgument(AppRoute.Stats.ARG_METRIC) {
                                type = NavType.StringType
                                defaultValue = StatsMetricType.GIGABYTES.name
                            }
                        )
                    ) { backStackEntry ->
                        val metricArg = backStackEntry.arguments?.getString(AppRoute.Stats.ARG_METRIC)
                        val initialMetric = StatsMetricType.entries.find { it.name == metricArg }
                            ?: StatsMetricType.GIGABYTES

                        StatisticsScreen(
                            userRole = currentRole,
                            initialMetric = initialMetric,
                            onBackClick = {
                                navController.safePopBackStack()
                            },
                            onNavigateToHistory = {
                                navController.navigateSingleTop(AppRoute.History.route)
                            }
                        )
                    }

                    composable(AppRoute.AddMember.route, arguments = listOf(navArgument("groupId") { type = NavType.IntType })) { entry ->
                        AddMemberScreen(requireNotNull(entry.arguments).getInt("groupId"), onBack = { navController.popBackStack() })
                    }
                    composable(AppRoute.MemberDetails.route, arguments = listOf(
                        navArgument("groupId") { type = NavType.IntType }, navArgument("memberId") { type = NavType.IntType }
                    )) { entry ->
                        val args = requireNotNull(entry.arguments)
                        MemberDetailsScreen(args.getInt("groupId"), args.getInt("memberId"), onBack = { navController.popBackStack() })
                    }
                    composable(AppRoute.History.route) {
                        HistoryScreen(
                            onBackClick = {
                                navController.safePopBackStack()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StartupLoadingScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colorScheme.background)
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        TMobileBrandLogo()
        Spacer(modifier = Modifier.height(24.dp))
        CircularProgressIndicator(
            modifier = Modifier.size(28.dp),
            color = AppTheme.colorScheme.primary,
            strokeWidth = 2.5.dp
        )
    }
}

@Composable
private fun StartupErrorScreen(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppTheme.colorScheme.background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AppTheme.dimensions.authContentHorizontalPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppTheme.dimensions.spacingLarge, Alignment.CenterVertically)
    ) {
        TMobileBrandLogo()
        Text(
            text = message,
            style = AppTheme.typography.authSubtitle,
            color = AppTheme.colorScheme.error,
            textAlign = TextAlign.Center
        )
        TMobilePrimaryButton(text = "Повторить", onClick = onRetry)
    }
}

private fun NavHostController.navigateSingleTop(route: String) {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
        navigate(route) {
            launchSingleTop = true
        }
    }
}

private fun NavHostController.safePopBackStack() {
    if (
        currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED &&
        previousBackStackEntry != null
    ) {
        popBackStack()
    }
}
