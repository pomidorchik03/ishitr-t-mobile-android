package com.example.ishitr_t_mobile_android.ui.main

import com.example.ishitr_t_mobile_android.data.model.GroupDetail
import com.example.ishitr_t_mobile_android.data.model.ResourceType
import com.example.ishitr_t_mobile_android.ui.common.formatTrafficAmount
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import java.math.RoundingMode

internal fun GroupDetail.sharedBalanceMetric(type: ResourceType, role: UserRole): MetricUiModel? {
    val tariff = tariffPackage ?: return null
    val traffic = type == ResourceType.TRAFFIC
    val total = if (traffic) tariff.totalTrafficGb else tariff.totalMinutes.toDouble()
    val used = if (traffic) totalTrafficUsedGb else totalMinutesUsed
    val remaining = (total - used).coerceAtLeast(0.0)
    val remainingFraction = if (total > 0) (remaining / total).toFloat().coerceIn(0f, 1f) else null
    val unit = if (traffic) "ГБ" else "мин"
    val name = if (traffic) "Интернет" else "Минуты"
    val packageName = if (traffic && role.isOwner) tariff.name else "общий пакет"

    fun displayAmount(value: Double) = if (traffic) formatTrafficAmount(value) else formatBalanceAmount(value)

    return MetricUiModel(
        label = "$name · $packageName",
        mainValue = displayAmount(remaining),
        suffix = "осталось из ${displayAmount(total)} $unit",
        progress = remainingFraction,
        accentType = when {
            remainingFraction != null && remainingFraction <= 0.15f -> MetricAccentType.TERTIARY_CORAL
            traffic -> MetricAccentType.PRIMARY_YELLOW
            else -> MetricAccentType.SECONDARY_MINT
        },
        statusText = "Использовано ${displayAmount(used)} $unit",
        statusEmoji = if (traffic) "⚡" else null
    )
}

private fun formatBalanceAmount(value: Double): String {
    val rounded = value.toBigDecimal().setScale(3, RoundingMode.HALF_UP)
    return if (value > 0 && rounded.signum() == 0) "<0.001" else rounded.stripTrailingZeros().toPlainString()
}
