package com.example.ishitr_t_mobile_android.ui.navig

import android.net.Uri
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.ishitr_t_mobile_android.ui.login.LoginScreen
import com.example.ishitr_t_mobile_android.ui.login.LoginViewModel
import com.example.ishitr_t_mobile_android.ui.theme.IshitrtmobileandroidTheme
import com.example.ishitr_t_mobile_android.ui.verification.VerificationScreen
import com.example.ishitr_t_mobile_android.ui.verification.VerificationViewModel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LoginToVerificationNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var receivedPhone: String? = null

    private fun setNavigationGraph() {
        composeRule.setContent {
            IshitrtmobileandroidTheme(darkTheme = true, dynamicColor = false) {
                val navController = rememberNavController()
                NavHost(
                    navController = navController,
                    startDestination = AppRoute.Login.route
                ) {
                    composable(AppRoute.Login.route) {
                        LoginScreen(
                            viewModel = remember { LoginViewModel(authRepository = null) },
                            onNavigateToVerification = { phone, sessionId, cooldownSeconds ->
                                navController.navigate(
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

                        receivedPhone = phone

                        VerificationScreen(
                            phone = phone,
                            sessionId = sessionId,
                            cooldownSeconds = cooldownSeconds,
                            onBackClick = {},
                            onConfirmSuccess = {},
                            onChangePhoneClick = {},
                            viewModel = remember(phone, sessionId, cooldownSeconds) {
                                VerificationViewModel(
                                    initialPhone = phone,
                                    initialSessionId = sessionId,
                                    initialCooldownSeconds = cooldownSeconds,
                                    authRepository = null
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    @Test
    fun formattedPhone_isDeliveredToVerificationScreen() {
        setNavigationGraph()

        composeRule.onNode(hasSetTextAction())
            .performScrollTo()
            .performTextInput("89991234567")
        composeRule.onNodeWithText("Получить код")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        assertEquals("+7 (999) 123-45-67", receivedPhone)
        composeRule.onNodeWithText("Введите код из СМС").assertIsDisplayed()
        composeRule.onNodeWithText("+7 (999) 123-45-67").assertIsDisplayed()
    }
}