package com.example.ishitr_t_mobile_android.ui.navig

import android.app.Activity
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ishitr_t_mobile_android.ui.auth.AuthScreen
import com.example.ishitr_t_mobile_android.ui.family.FamilyGroupScreen
import com.example.ishitr_t_mobile_android.ui.login.LoginScreen
import com.example.ishitr_t_mobile_android.ui.stats.StatisticsScreen
import com.example.ishitr_t_mobile_android.ui.theme.AppTheme
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import com.example.ishitr_t_mobile_android.ui.verification.VerificationScreen

private const val TRANSITION_DURATION_MS = 300

@Composable
fun AppNavigation(
    initialMockRole: UserRole = UserRole.OWNER
) {
    val navController = rememberNavController()
    val activity = LocalContext.current as? Activity
    var currentRole by rememberSaveable { mutableStateOf(initialMockRole) }

    NavHost(
        navController = navController,
        startDestination = AppRoute.Login.route,
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colorScheme.background)
            .safeDrawingPadding(),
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
                onNavigateToVerification = { phone ->
                    navController.navigateSingleTop(AppRoute.Verification.createRoute(phone))
                }
            )
        }

        composable(
            route = AppRoute.Verification.route,
            arguments = listOf(
                navArgument(AppRoute.Verification.ARG_PHONE) {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val encodedPhone = backStackEntry.arguments
                ?.getString(AppRoute.Verification.ARG_PHONE)
                .orEmpty()
            val phone = Uri.decode(encodedPhone)

            VerificationScreen(
                phone = phone,
                onBackClick = {
                    navController.safePopBackStack()
                },
                onConfirmSuccess = {
                    navController.navigate(AppRoute.Auth.route) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onChangePhoneClick = {
                    navController.safePopBackStack()
                }
            )
        }

        composable(AppRoute.Auth.route) {
            AuthScreen(
                userRole = currentRole,
                onRoleChange = { newRole -> currentRole = newRole },
                onNavigateToFamily = {
                    navController.navigateSingleTop(AppRoute.Family.route)
                },
                onNavigateToStats = {
                    navController.navigateSingleTop(AppRoute.Stats.route)
                }
            )
        }

        composable(AppRoute.Family.route) {
            FamilyGroupScreen(
                userRole = currentRole,
                onRoleChange = { newRole -> currentRole = newRole },
                onBackClick = {
                    navController.safePopBackStack()
                }
            )
        }

        composable(AppRoute.Stats.route) {
            StatisticsScreen(
                userRole = currentRole,
                onRoleChange = { newRole -> currentRole = newRole },
                onBackClick = {
                    navController.safePopBackStack()
                }
            )
        }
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