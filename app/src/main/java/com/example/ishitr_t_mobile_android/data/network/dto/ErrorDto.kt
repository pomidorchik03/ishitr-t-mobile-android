package com.example.ishitr_t_mobile_android.data.network.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * Стандартное тело ошибки по контракту Mobile_App_API.yaml.
 * Все поля nullable со значениями по умолчанию: сервер может прислать неполное тело,
 * а не-JSON тело в принципе не распарсится (см. parseErrorResponse).
 */
@Serializable
data class NestedErrorBody(
    val code: String? = null,
    val message: String? = null,
    val details: JsonObject? = null
)

@Serializable
data class ErrorResponse(
    @SerialName("error_code") val errorCode: String? = null,
    val message: String? = null,
    val timestamp: String? = null,
    @SerialName("trace_id") val traceId: String? = null,
    val details: JsonObject? = null,
    val error: NestedErrorBody? = null
) {
    val resolvedErrorCode: String?
        get() = errorCode ?: error?.code

    val resolvedMessage: String?
        get() = message ?: error?.message
}
object ErrorCodes {
    // Авторизация
    const val INVALID_CODE = "INVALID_CODE"
    const val CODE_EXPIRED = "CODE_EXPIRED"
    const val COOLDOWN_ACTIVE = "COOLDOWN_ACTIVE"
    const val MAX_ATTEMPTS_EXCEEDED = "MAX_ATTEMPTS_EXCEEDED"
    const val INVALID_PHONE_FORMAT = "INVALID_PHONE_FORMAT"
    const val PHONE_TOO_SHORT = "PHONE_TOO_SHORT"

    // Группы и участники
    const val GROUP_NOT_FOUND = "GROUP_NOT_FOUND"
    const val GROUP_ALREADY_EXISTS = "GROUP_ALREADY_EXISTS"
    const val GROUP_FULL = "GROUP_FULL"
    const val GROUP_DISBANDED = "GROUP_DISBANDED"
    const val INVALID_NAME = "INVALID_NAME"
    const val INVALID_MEMBER_COUNT = "INVALID_MEMBER_COUNT"
    const val DUPLICATE_MEMBERS = "DUPLICATE_MEMBERS"
    const val USER_ALREADY_IN_GROUP = "USER_ALREADY_IN_GROUP"
    const val USER_IN_ANOTHER_GROUP = "USER_IN_ANOTHER_GROUP"
    const val MEMBER_NOT_ACTIVE = "MEMBER_NOT_ACTIVE"
    const val CANNOT_EXCLUDE_SELF = "CANNOT_EXCLUDE_SELF"
    const val OWNER_CANNOT_LEAVE = "OWNER_CANNOT_LEAVE"

    // Лимиты
    const val INVALID_LIMIT_VALUE = "INVALID_LIMIT_VALUE"
    const val INVALID_RESOURCE_TYPE = "INVALID_RESOURCE_TYPE"
    const val EMPTY_UPDATES = "EMPTY_UPDATES"

    // Передача прав владельца
    const val TRANSFER_ALREADY_PENDING = "TRANSFER_ALREADY_PENDING"
    const val TARGET_IS_OWNER = "TARGET_IS_OWNER"
    const val TRANSFER_NOT_PENDING = "TRANSFER_NOT_PENDING"
    const val TRANSFER_EXPIRED = "TRANSFER_EXPIRED"

    // Общие
    const val FORBIDDEN = "FORBIDDEN"
    const val VALIDATION_ERROR = "VALIDATION_ERROR"
    const val RATE_LIMITED = "RATE_LIMITED"
    const val INTERNAL_ERROR = "INTERNAL_ERROR"
}

/**
 * Маппинг известных error_code в понятные пользователю сообщения.
 * Для неизвестного кода возвращает null — тогда используется fallback в NetworkResult.
 */
fun errorMessageFor(errorCode: String?): String? = when (errorCode) {
    ErrorCodes.INVALID_CODE ->
        "Неверный код подтверждения. Проверьте код из SMS и попробуйте снова."
    ErrorCodes.CODE_EXPIRED ->
        "Срок действия кода истёк. Запросите новый код."
    ErrorCodes.COOLDOWN_ACTIVE ->
        "Код уже отправлен. Повторный запрос будет доступен чуть позже."
    ErrorCodes.MAX_ATTEMPTS_EXCEEDED ->
        "Превышено число попыток. Номер временно заблокирован на 5 минут."
    ErrorCodes.INVALID_PHONE_FORMAT ->
        "Некорректный формат номера телефона. Введите российский номер в формате +7."
    ErrorCodes.PHONE_TOO_SHORT ->
        "Введите минимум 4 цифры номера после +7."

    ErrorCodes.GROUP_NOT_FOUND ->
        "Семейная группа не найдена."
    ErrorCodes.GROUP_ALREADY_EXISTS ->
        "У вас уже есть активная семейная группа."
    ErrorCodes.GROUP_FULL ->
        "В группе достигнут максимум участников (4)."
    ErrorCodes.GROUP_DISBANDED ->
        "Группа уже расформирована."
    ErrorCodes.INVALID_NAME ->
        "Некорректное название. Проверьте длину и символы."
    ErrorCodes.INVALID_MEMBER_COUNT ->
        "В группе должно быть от 2 до 4 участников."
    ErrorCodes.DUPLICATE_MEMBERS ->
        "Один и тот же участник указан несколько раз."
    ErrorCodes.USER_ALREADY_IN_GROUP ->
        "Этот пользователь уже состоит в вашей группе."
    ErrorCodes.USER_IN_ANOTHER_GROUP ->
        "Этот пользователь уже состоит в другой семейной группе."
    ErrorCodes.MEMBER_NOT_ACTIVE ->
        "Участник больше не активен в группе. Обновите экран."
    ErrorCodes.CANNOT_EXCLUDE_SELF ->
        "Владелец не может исключить сам себя."
    ErrorCodes.OWNER_CANNOT_LEAVE ->
        "Владелец не может покинуть группу. Передайте права или расформируйте группу."

    ErrorCodes.INVALID_LIMIT_VALUE ->
        "Лимит должен быть в пределах от 5% до 100% от объёма тарифа."
    ErrorCodes.INVALID_RESOURCE_TYPE ->
        "Указан неизвестный тип ресурса."
    ErrorCodes.EMPTY_UPDATES ->
        "Не выбраны изменения для сохранения."

    ErrorCodes.TRANSFER_ALREADY_PENDING ->
        "Передача прав владельца уже запущена и ожидает подтверждения."
    ErrorCodes.TARGET_IS_OWNER ->
        "Этот пользователь уже является владельцем группы."
    ErrorCodes.TRANSFER_NOT_PENDING ->
        "Запрос на передачу прав уже не активен."
    ErrorCodes.TRANSFER_EXPIRED ->
        "Срок действия запроса на передачу прав истёк."

    ErrorCodes.FORBIDDEN ->
        "Недостаточно прав для этого действия."
    ErrorCodes.VALIDATION_ERROR ->
        "Проверьте правильность заполнения данных и попробуйте снова."
    ErrorCodes.RATE_LIMITED ->
        "Слишком много запросов. Попробуйте позже."
    ErrorCodes.INTERNAL_ERROR ->
        "Внутренняя ошибка сервера. Попробуйте позже."
    else -> null
}