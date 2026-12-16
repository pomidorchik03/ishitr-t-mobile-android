package com.example.ishitr_t_mobile_android.ui.navig

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppRouteTest {

    @Test
    fun verificationRoute_templateContainsPhoneArgument() {
        assertEquals(
            "verification/{phone}?sessionId={sessionId}&cooldown={cooldown}",
            AppRoute.Verification.route
        )
        assertEquals("phone", AppRoute.Verification.ARG_PHONE)
        assertEquals("sessionId", AppRoute.Verification.ARG_SESSION_ID)
        assertEquals("cooldown", AppRoute.Verification.ARG_COOLDOWN)
    }

    @Test
    fun formattedPhone_isEncodedIntoSingleRouteSegment() {
        val route = AppRoute.Verification.createRoute(
            phone = FORMATTED_PHONE,
            sessionId = "test-session",
            cooldownSeconds = 60
        )
        val argumentSegment = route
            .removePrefix("verification/")
            .substringBefore("?")

        assertTrue(route.startsWith("verification/"))
        assertFalse(argumentSegment.contains(' '))
        assertFalse(argumentSegment.contains('/'))
        assertEquals(FORMATTED_PHONE, Uri.decode(argumentSegment))
    }

    @Test
    fun emptyPhone_producesRouteWithoutArgumentSegment() {
        assertEquals(
            "verification/?sessionId=test-session&cooldown=60",
            AppRoute.Verification.createRoute(
                phone = "",
                sessionId = "test-session",
                cooldownSeconds = 60
            )
        )
    }

    @Test
    fun topLevelRoutes_areUnique() {
        val routes = listOf(
            AppRoute.Login,
            AppRoute.Onboarding,
            AppRoute.Main,
            AppRoute.Family,
            AppRoute.Stats,
            AppRoute.History
        ).map { it.route }

        assertEquals(routes.size, routes.toSet().size)
    }

    @Test
    fun historyRoute_hasStablePath() {
        assertEquals("history", AppRoute.History.route)
    }

    private companion object {
        const val FORMATTED_PHONE = "+7 (999) 123-45-67"
    }
}