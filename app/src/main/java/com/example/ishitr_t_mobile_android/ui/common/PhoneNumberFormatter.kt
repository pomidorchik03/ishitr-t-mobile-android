package com.example.ishitr_t_mobile_android.ui.common

private const val COUNTRY_CODE = "+7"
private const val NATIONAL_NUMBER_LENGTH = 10
private const val AREA_CODE_LENGTH = 3
private const val PREFIX_LENGTH = 3
private const val FIRST_SUBSCRIBER_GROUP_LENGTH = 2
private const val SECOND_SUBSCRIBER_GROUP_LENGTH = 2
private const val MOBILE_PREFIX = '8'
private const val COUNTRY_CODE_DIGIT = '7'


fun formatPhoneNumber(value: String): String {
    val digits = value.filter(Char::isDigit)
    if (digits.isEmpty()) return ""

    val nationalDigits = digits.removeLeadingCountryCode().take(NATIONAL_NUMBER_LENGTH)

    if (nationalDigits.isEmpty()) {
        return if (digits == MOBILE_PREFIX.toString()) COUNTRY_CODE else ""
    }

    return buildString {
        append(COUNTRY_CODE)
        append(" (")
        append(nationalDigits.take(AREA_CODE_LENGTH))

        val afterAreaCode = nationalDigits.drop(AREA_CODE_LENGTH)
        if (afterAreaCode.isNotEmpty()) {
            append(") ")
            append(afterAreaCode.take(PREFIX_LENGTH))

            val subscriberDigits = afterAreaCode.drop(PREFIX_LENGTH)
            if (subscriberDigits.isNotEmpty()) {
                append('-')
                append(
                    subscriberDigits
                        .take(FIRST_SUBSCRIBER_GROUP_LENGTH)
                )

                val lastGroup = subscriberDigits.drop(FIRST_SUBSCRIBER_GROUP_LENGTH)
                if (lastGroup.isNotEmpty()) {
                    append('-')
                    append(lastGroup.take(SECOND_SUBSCRIBER_GROUP_LENGTH))
                }
            }
        }
    }
}

fun formatPhoneNumberInput(previousValue: String, newValue: String): String {
    val previousDigits = previousValue.filter(Char::isDigit)
    val newDigits = newValue.filter(Char::isDigit)
    val isSeparatorDeleted = newValue.length < previousValue.length && newDigits == previousDigits

    return formatPhoneNumber(if (isSeparatorDeleted) newDigits.dropLast(1) else newValue)
}

private fun String.removeLeadingCountryCode(): String {
    if (isEmpty()) return this
    val first = first()
    return if (first == MOBILE_PREFIX || first == COUNTRY_CODE_DIGIT) drop(1) else this
}
