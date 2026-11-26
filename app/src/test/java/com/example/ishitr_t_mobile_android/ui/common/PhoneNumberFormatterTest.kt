package com.example.ishitr_t_mobile_android.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneNumberFormatterTest {

    @Test
    fun emptyInput_returnsEmptyString() {
        assertEquals("", formatPhoneNumber(""))
    }

    @Test
    fun inputWithoutDigits_returnsEmptyString() {
        assertEquals("", formatPhoneNumber("abc"))
    }

    @Test
    fun eightPrefix_isReplacedWithCountryCode() {
        assertEquals("+7 (999) 123-45-67", formatPhoneNumber("89991234567"))
    }

    @Test
    fun plusSevenPrefix_isKeptAsCountryCode() {
        assertEquals("+7 (999) 123-45-67", formatPhoneNumber("+79991234567"))
    }

    @Test
    fun nationalNumberWithoutPrefix_isFormatted() {
        assertEquals("+7 (999) 123-45-67", formatPhoneNumber("9991234567"))
    }

    @Test
    fun alreadyFormattedNumber_staysUnchanged() {
        assertEquals("+7 (999) 123-45-67", formatPhoneNumber("+7 (999) 123-45-67"))
    }

    @Test
    fun extraDigits_areTruncatedToMaskLength() {
        assertEquals("+7 (999) 123-45-67", formatPhoneNumber("8999123456700"))
    }

    @Test
    fun typingDigitByDigit_buildsMaskStepByStep() {
        assertEquals("+7", formatPhoneNumber("8"))
        assertEquals("+7 (9", formatPhoneNumber("89"))
        assertEquals("+7 (99", formatPhoneNumber("899"))
        assertEquals("+7 (999", formatPhoneNumber("8999"))
        assertEquals("+7 (999) 1", formatPhoneNumber("89991"))
        assertEquals("+7 (999) 12", formatPhoneNumber("899912"))
        assertEquals("+7 (999) 123-4", formatPhoneNumber("89991234"))
        assertEquals("+7 (999) 123-45-6", formatPhoneNumber("8999123456"))
        assertEquals("+7 (999) 123-45-67", formatPhoneNumber("89991234567"))
    }

    @Test
    fun deletingLastDigit_stepsMaskBack() {
        assertEquals(
            "+7 (999) 123-45-6",
            formatPhoneNumberInput("+7 (999) 123-45-67", "+7 (999) 123-45-6")
        )
    }

    @Test
    fun deletingSeparator_removesExtraDigit() {
        assertEquals(
            "+7 (999",
            formatPhoneNumberInput("+7 (999) 1", "+7 (999) ")
        )
    }

    @Test
    fun deletingEverything_clearsField() {
        var value = formatPhoneNumberInput("", "8")
        assertEquals("+7", value)

        value = formatPhoneNumberInput(value, "+7")
        assertEquals("", value)
    }

    @Test
    fun pastedEightNumber_isFormatted() {
        assertEquals("+7 (999) 123-45-67", formatPhoneNumberInput("", "89991234567"))
    }
}
