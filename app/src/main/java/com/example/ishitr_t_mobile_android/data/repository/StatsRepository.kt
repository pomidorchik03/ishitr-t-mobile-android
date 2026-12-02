package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.stats.DayHistoryUiModel
import com.example.ishitr_t_mobile_android.ui.stats.MemberConsumptionShareUiModel
import com.example.ishitr_t_mobile_android.ui.stats.MetricStatsDataset
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.stats.StatsPeriod
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import java.util.Locale

class StatsRepository(
    private val statsService: StatsService
) {
    suspend fun loadDataset(
        userRole: UserRole,
        metric: StatsMetricType,
        period: StatsPeriod,
        month: String?
    ): NetworkResult<MetricStatsDataset> {
        val metricParam = when (metric) {
            StatsMetricType.GIGABYTES -> "GB"
            StatsMetricType.MINUTES -> "MINUTES"
        }
        val periodParam = period.name

        val statsResult = safeApiCall {
            statsService.getStats(
                metric = metricParam,
                period = periodParam,
                month = month
            )
        }
        if (statsResult is NetworkResult.Error) return statsResult

        val forecastResult = safeApiCall {
            statsService.getForecast(metric = metricParam)
        }
        if (forecastResult is NetworkResult.Error) return forecastResult

        val historyResult = safeApiCall {
            statsService.getHistory(metric = metricParam, period = periodParam)
        }
        if (historyResult is NetworkResult.Error) return historyResult

        val statsData = (statsResult as NetworkResult.Success).data
        val forecastData = (forecastResult as NetworkResult.Success).data
        val historyData = (historyResult as NetworkResult.Success).data

        val rawShares = if (userRole.isOwner) {
            statsData.shares
        } else {
            statsData.shares.filterIndexed { index, share ->
                index == 0 || share.memberId.contains("self", ignoreCase = true)
            }.ifEmpty { statsData.shares.take(1) }
        }

        val shares = rawShares.mapIndexed { index, shareDto ->
            val color = colorForMember(shareDto.memberId, index, userRole)
            val fraction = (shareDto.percentage / 100f).coerceIn(0f, 1f)
            val formattedValue = when (metric) {
                StatsMetricType.GIGABYTES -> String.format(Locale.US, "%.1f ГБ", shareDto.usedValue)
                StatsMetricType.MINUTES -> "${shareDto.usedValue.toInt()} мин"
            }
            val averageText = when (metric) {
                StatsMetricType.GIGABYTES -> String.format(Locale.US, "ср. %.2f ГБ/день", shareDto.dailyAverage)
                StatsMetricType.MINUTES -> String.format(Locale.US, "ср. %.1f мин/день", shareDto.dailyAverage)
            }
            MemberConsumptionShareUiModel(
                id = shareDto.memberId,
                name = shareDto.name,
                percentage = shareDto.percentage,
                fraction = fraction,
                formattedValue = formattedValue,
                averageDailyText = averageText,
                memberColor = color
            )
        }

        val recentDays = historyData.items.map { item ->
            val totalText = when (metric) {
                StatsMetricType.GIGABYTES -> String.format(Locale.US, "%.1f ГБ", item.total)
                StatsMetricType.MINUTES -> "${item.total.toInt()} МИН"
            }
            DayHistoryUiModel(
                dateText = item.date,
                totalText = totalText,
                breakdownText = item.breakdown
            )
        }

        return NetworkResult.Success(
            MetricStatsDataset(
                shares = shares,
                forecastTitle = forecastData.title,
                forecastSubtitle = forecastData.subtitle,
                recentDays = recentDays
            )
        )
    }

    private fun colorForMember(
        memberId: String,
        index: Int,
        userRole: UserRole
    ): MemberAvatarColor {
        if (!userRole.isOwner) {
            return if (index == 0) MemberAvatarColor.GREEN else MemberAvatarColor.GREY
        }
        return when (memberId.lowercase(Locale.ROOT)) {
            "mom" -> MemberAvatarColor.RED
            "dad" -> MemberAvatarColor.GREEN
            "child_1" -> MemberAvatarColor.BLUE
            "child_2" -> MemberAvatarColor.ORANGE
            else -> listOf(
                MemberAvatarColor.RED,
                MemberAvatarColor.GREEN,
                MemberAvatarColor.BLUE,
                MemberAvatarColor.ORANGE
            )[index % 4]
        }
    }
}