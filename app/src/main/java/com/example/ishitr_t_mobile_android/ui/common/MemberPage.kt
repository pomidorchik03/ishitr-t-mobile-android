package com.example.ishitr_t_mobile_android.ui.common

internal fun displayPhone(raw: String): String = raw.replace(Regex("^\\+7(\\d{3})(\\d{3})(\\d{2})(\\d{2})$"), "+7 $1 $2-$3-$4")

internal fun memberInitials(name: String): String =
    name.trim().split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
