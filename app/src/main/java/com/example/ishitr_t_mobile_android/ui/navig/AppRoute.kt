package com.example.ishitr_t_mobile_android.ui.navig

import android.net.Uri
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType

private const val PHONE_ARG_KEY = "phone"
private const val SESSION_ID_ARG_KEY = "sessionId"
private const val COOLDOWN_ARG_KEY = "cooldown"

sealed class AppRoute(val route: String) {
    data object Verification :
        AppRoute("verification/{$PHONE_ARG_KEY}?$SESSION_ID_ARG_KEY={$SESSION_ID_ARG_KEY}&$COOLDOWN_ARG_KEY={$COOLDOWN_ARG_KEY}") {

        const val ARG_PHONE = PHONE_ARG_KEY
        const val ARG_SESSION_ID = SESSION_ID_ARG_KEY
        const val ARG_COOLDOWN = COOLDOWN_ARG_KEY

        fun createRoute(
            phone: String,
            sessionId: String,
            cooldownSeconds: Int = 60
        ): String {
            val encodedPhone = Uri.encode(phone)
            val encodedSession = Uri.encode(sessionId)
            return "verification/$encodedPhone?$ARG_SESSION_ID=$encodedSession&$ARG_COOLDOWN=$cooldownSeconds"
        }
    }

    data object Login : AppRoute("login")
    data object Onboarding : AppRoute("onboarding")
    data object Main : AppRoute("main")
    data object Family : AppRoute("family")
    data object AddMember : AppRoute("family/{groupId}/add") {
        fun createRoute(groupId: Int) = "family/$groupId/add"
    }
    data object MemberDetails : AppRoute("family/{groupId}/member/{memberId}") {
        fun createRoute(groupId: Int, memberId: Int) = "family/$groupId/member/$memberId"
    }
    data object Stats : AppRoute("stats?metric={metric}") {
        const val ARG_METRIC = "metric"
        fun createRoute(metric: StatsMetricType = StatsMetricType.GIGABYTES): String {
            return "stats?$ARG_METRIC=${metric.name}"
        }
    }
    data object History : AppRoute("history")
}