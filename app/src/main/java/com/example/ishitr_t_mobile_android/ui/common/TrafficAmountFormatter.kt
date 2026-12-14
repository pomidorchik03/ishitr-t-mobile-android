package com.example.ishitr_t_mobile_android.ui.common

import java.math.RoundingMode

internal fun formatTrafficAmount(value: Double): String {
    if (!value.isFinite()) return value.toString()
    return value.toBigDecimal().setScale(1, RoundingMode.DOWN).stripTrailingZeros()
        .toPlainString()
}
