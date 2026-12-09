package com.example.ishitr_t_mobile_android.data.repository

import android.content.Context
import android.provider.ContactsContract.CommonDataKinds.Phone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** В запрос поиска допускается префикс, для контактов и добавления нужен полный номер. */
internal fun invitationPhone(raw: String, partial: Boolean = false): String? {
    val text = raw.trim()
    if (text.removePrefix("+").any { it !in "0123456789 ()-." }) return null
    val digits = text.filter(Char::isDigit)
    val national = when {
        text.startsWith("+") -> if (digits.startsWith('7')) digits.drop(1) else return null
        digits.length == 10 && !partial -> digits
        digits.startsWith('7') || digits.startsWith('8') -> digits.drop(1)
        else -> digits
    }
    val minDigits = if (partial) 4 else 10
    return if (national.length in minDigits..10) "+7$national" else null
}

internal suspend fun devicePhones(context: Context): Set<String> = withContext(Dispatchers.IO) {
    val numbers = mutableSetOf<String>()
    try {
        context.contentResolver.query(Phone.CONTENT_URI, arrayOf(Phone.NUMBER), null, null, null)?.use { cursor ->
            while (cursor.moveToNext()) {
                invitationPhone(cursor.getString(0).orEmpty())?.let(numbers::add)
            }
        }
    } catch (_: SecurityException) {
        // Разрешение могло быть отозвано во время чтения.
        return@withContext emptySet()
    }
    numbers
}
