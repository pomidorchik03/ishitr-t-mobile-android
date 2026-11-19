package com.example.ishitr_t_mobile_android.ui.navig

import android.net.Uri

private const val PHONE_ARG_KEY = "phone"

sealed class AppRoute(val route: String) {
    data object Verification : AppRoute("verification/{$PHONE_ARG_KEY}") {
        const val ARG_PHONE = PHONE_ARG_KEY
        fun createRoute(phone: String): String {
            val encodedPhone = Uri.encode(phone)
            return "verification/$encodedPhone"
        }

    }

    data object Login : AppRoute("login")
    data object Main : AppRoute("main")
    data object Family : AppRoute("family")
    data object Stats : AppRoute("stats")
}