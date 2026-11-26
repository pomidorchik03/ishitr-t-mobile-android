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
        assertEquals("verification/{phone}", AppRoute.Verification.route)
        assertEquals("phone", AppRoute.Verification.ARG_PHONE)
    }

    @Test
    fun formattedPhone_isEncodedIntoSingleRouteSegment() {
        val route = AppRoute.Verification.createRoute(FORMATTED_PHONE)
        val argumentSegment = route.removePrefix("verification/")

        assertTrue(route.startsWith("verification/"))
        assertFalse(argumentSegment.contains(' '))
        assertFalse(argumentSegment.contains('/'))
        assertEquals(FORMATTED_PHONE, Uri.decode(argumentSegment))
    }

    @Test
    fun emptyPhone_producesRouteWithoutArgumentSegment() {
        assertEquals("verification/", AppRoute.Verification.createRoute(""))
    }

    @Test
    fun topLevelRoutes_areUnique() {
        val routes = listOf(AppRoute.Login, AppRoute.Main, AppRoute.Family, AppRoute.Stats)
            .map { it.route }

        assertEquals(routes.size, routes.toSet().size)
    }

    private companion object {
        const val FORMATTED_PHONE = "+7 (999) 123-45-67"
    }
}
