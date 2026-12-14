package com.example.ishitr_t_mobile_android.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class TrafficAmountFormatterTest {
    @Test
    fun truncatesTowardZeroAndUsesDot() {
        assertEquals("12.3", formatTrafficAmount(12.39))
        assertEquals("-12.3", formatTrafficAmount(-12.39))
        assertEquals("0.3", formatTrafficAmount(0.3))
    }

    @Test
    fun omitsFractionForWholeAndSubTenthValues() {
        assertEquals("12", formatTrafficAmount(12.0))
        assertEquals("12", formatTrafficAmount(12.09))
        assertEquals("0", formatTrafficAmount(0.099))
        assertEquals("0", formatTrafficAmount(-0.099))
    }
}
