package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.network.dto.ErrorResponse
import com.example.ishitr_t_mobile_android.data.network.dto.errorMessageFor
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface NetworkError {
    val userMessage: String
    val traceId: String? get() = null

    data object Timeout : NetworkError {
        override val userMessage: String =
            "Сервер не отвечает. Проверьте соединение и попробуйте снова."
    }

    data object NoInternet : NetworkError {
        override val userMessage: String =
            "Нет подключения к интернету. Проверьте сеть."
    }

    data class Unauthorized(
        override val traceId: String? = null,
        val errorCode: String? = null
    ) : NetworkError {
        override val userMessage: String =
            errorMessageFor(errorCode) ?: "Сессия истекла. Пожалуйста, войдите снова."
    }

    data class ServerError(
        val code: Int,
        override val traceId: String? = null,
        val errorCode: String? = null
    ) : NetworkError {
        override val userMessage: String =
            errorMessageFor(errorCode) ?: "Ошибка на сервере ($code). Попробуйте повторить позже."
    }

    data class ClientError(
        val code: Int,
        val errorCode: String? = null,
        override val traceId: String? = null
    ) : NetworkError {
        override val userMessage: String =
            errorMessageFor(errorCode) ?: "Не удалось выполнить запрос ($code). Попробуйте снова."
    }

    data class RateLimited(
        val retryAfterSeconds: Int?,
        val errorCode: String? = null,
        override val traceId: String? = null
    ) : NetworkError {
        override val userMessage: String = run {
            val localized = errorMessageFor(errorCode)
            if (retryAfterSeconds != null && retryAfterSeconds > 0) {
                "${localized ?: "Слишком много попыток."} Повторите через $retryAfterSeconds сек."
            } else {
                localized ?: "Слишком много попыток. Попробуйте позже."
            }
        }
    }

    data class Unknown(val causeMessage: String?) : NetworkError {
        override val userMessage: String =
            "Произошла непредвиденная ошибка. Попробуйте позже."
    }
}

sealed interface NetworkResult<out T> {
    data class Success<T>(val data: T) : NetworkResult<T>
    data class Error(val error: NetworkError) : NetworkResult<Nothing>
}

// Тело ошибки может содержать поля вне контракта — парсим лояльно.
private val errorBodyJson = Json { ignoreUnknownKeys = true }

private const val RETRY_AFTER_HEADER = "Retry-After"

/** Парсинг тела ошибки в ErrorResponse; null, если тело пустое или не JSON по контракту. */
internal fun parseErrorResponse(rawBody: String?): ErrorResponse? {
    if (rawBody.isNullOrBlank()) return null
    return runCatching {
        errorBodyJson.decodeFromString(ErrorResponse.serializer(), rawBody)
    }.getOrNull()
}

/** Retry-After в секундах; отсутствие заголовка или нечисловое значение (HTTP-date) -> null. */
internal fun parseRetryAfterSeconds(headerValue: String?): Int? =
    headerValue?.trim()?.toIntOrNull()

/** Единый маппинг HttpException в NetworkError с разбором тела ошибки и Retry-After. */
@PublishedApi
internal fun mapHttpException(e: HttpException): NetworkError {
    val rawBody = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    val parsed = parseErrorResponse(rawBody)
    val errorCode = parsed?.resolvedErrorCode
    // Даже если другие поля не соответствуют схеме, сохраняем строковый trace_id.
    val traceId = if (parsed != null) parsed.traceId else readTraceId(rawBody)

    return when (val code = e.code()) {
        429 -> NetworkError.RateLimited(
            retryAfterSeconds = parseRetryAfterSeconds(
                e.response()?.headers()?.get(RETRY_AFTER_HEADER)
            ),
            errorCode = errorCode,
            traceId = traceId
        )
        401 -> NetworkError.Unauthorized(traceId = traceId, errorCode = errorCode)
        in 500..599 -> NetworkError.ServerError(code = code, traceId = traceId, errorCode = errorCode)
        else -> NetworkError.ClientError(code = code, errorCode = errorCode, traceId = traceId)
    }
}

private fun readTraceId(rawBody: String?): String? {
    if (rawBody.isNullOrBlank()) return null
    return runCatching {
        val body = errorBodyJson.parseToJsonElement(rawBody) as? JsonObject
        (body?.get("trace_id") as? JsonPrimitive)?.takeIf { it.isString }?.content
    }.getOrNull()
}

suspend inline fun <T> safeApiCall(
    crossinline block: suspend () -> T
): NetworkResult<T> {
    return try {
        NetworkResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: SocketTimeoutException) {
        NetworkResult.Error(NetworkError.Timeout)
    } catch (e: UnknownHostException) {
        NetworkResult.Error(NetworkError.NoInternet)
    } catch (e: ConnectException) {
        NetworkResult.Error(NetworkError.NoInternet)
    } catch (e: IOException) {
        NetworkResult.Error(NetworkError.NoInternet)
    } catch (e: HttpException) {
        NetworkResult.Error(mapHttpException(e))
    } catch (e: Exception) {
        NetworkResult.Error(NetworkError.Unknown(e.message))
    }
}

/**
 * Для эндпоинтов, отвечающих 204 No Content и объявленных как Response<Unit>:
 * любой 2xx (в том числе без тела) считается успехом,
 * ошибка маппится через общий механизм (включая тело ErrorResponse).
 */
suspend fun safeApiCallNoContent(
    block: suspend () -> Response<Unit>
): NetworkResult<Unit> {
    return safeApiCall {
        val response = block()
        if (response.isSuccessful) Unit else throw HttpException(response)
    }
}
