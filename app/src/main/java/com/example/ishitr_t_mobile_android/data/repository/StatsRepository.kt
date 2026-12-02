package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.safeApiCall
import com.example.ishitr_t_mobile_android.ui.main.MemberAvatarColor
import com.example.ishitr_t_mobile_android.ui.stats.DayHistoryUiModel
import com.example.ishitr_t_mobile_android.ui.stats.MemberConsumptionShareUiModel
import com.example.ishitr_t_mobile_android.ui.stats.MetricStatsDataset
import com.example.ishitr_t_mobile_android.ui.stats.PeriodBarUiModel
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

    private fun defaultPeriodBars(
        period: StatsPeriod,
        metric: StatsMetricType,
        baseShares: List<MemberConsumptionShareUiModel>
    ): List<PeriodBarUiModel> {
        val buckets = when (period) {
            StatsPeriod.WEEK -> listOf(
                "p1" to ("Пн" to 0.62f),
                "p2" to ("Вт" to 0.78f),
                "p3" to ("Ср" to 1.00f),
                "p4" to ("Чт" to 0.54f),
                "p5" to ("Пт" to 0.84f),
                "p6" to ("Сб" to 0.70f),
                "p7" to ("Вс" to 0.48f)
            )
            StatsPeriod.MONTH -> listOf(
                "p1" to ("1-6" to 0.85f),
                "p2" to ("7-13" to 0.74f),
                "p3" to ("14-20" to 1.00f),
                "p4" to ("21-27" to 0.65f),
                "p5" to ("28-30" to 0.46f)
            )
            StatsPeriod.YEAR -> listOf(
                "p1" to ("Янв" to 0.68f),
                "p2" to ("Фев" to 0.76f),
                "p3" to ("Мар" to 1.00f),
                "p4" to ("Апр" to 0.82f),
                "p5" to ("Май" to 0.59f)
            )
        }

        val stackOrder = listOf("mom", "child_2", "dad", "child_1")
        val orderedBase = baseShares.sortedBy { share ->
            val idx = stackOrder.indexOf(share.id)
            if (idx >= 0) idx else Int.MAX_VALUE
        }

        return buckets.mapIndexed { bucketIdx, (id, labelAndRatio) ->
            val (label, ratio) = labelAndRatio
            val multiplier = 0.75f + (bucketIdx % 3) * 0.15f
            val bucketShares = orderedBase.map { share ->
                val scaledValue = when (metric) {
                    StatsMetricType.GIGABYTES -> {
                        val raw = share.formattedValue.substringBefore(" ").toDoubleOrNull() ?: 5.0
                        String.format(java.util.Locale.US, "%.1f ГБ", raw * ratio * multiplier)
                    }
                    StatsMetricType.MINUTES -> {
                        val raw = share.formattedValue.substringBefore(" ").toIntOrNull() ?: 100
                        "${(raw * ratio * multiplier).toInt().coerceAtLeast(1)} МИН"
                    }
                }
                share.copy(formattedValue = scaledValue)
            }
            PeriodBarUiModel(
                id = id,
                label = label,
                totalRatio = ratio,
                shares = bucketShares
            )
        }
    }
}