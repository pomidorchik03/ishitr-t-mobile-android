package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.network.dto.ErrorResponse
import com.example.ishitr_t_mobile_android.data.network.dto.errorMessageFor
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

sealed interface NetworkError {
    val userMessage: String

    data object Timeout : NetworkError {
        override val userMessage: String =
            "Сервер не отвечает. Проверьте соединение и попробуйте снова."
    }

    data object NoInternet : NetworkError {
        override val userMessage: String =
            "Нет подключения к интернету. Проверьте сеть."
    }

    data object Unauthorized : NetworkError {
        override val userMessage: String =
            "Сессия истекла. Пожалуйста, войдите снова."
    }

    data class ServerError(val code: Int) : NetworkError {
        override val userMessage: String =
            "Ошибка на сервере ($code). Попробуйте повторить позже."
    }

    data class ClientError(
        val code: Int,
        val serverMessage: String?,
        val errorCode: String? = null,
        val traceId: String? = null
    ) : NetworkError {
        // Приоритет: известный error_code -> message сервера -> общий текст.
        override val userMessage: String =
            errorMessageFor(errorCode)
                ?: serverMessage?.takeIf { it.isNotBlank() }
                ?: "Ошибка запроса ($code)."
    }

    data class RateLimited(
        val retryAfterSeconds: Int?,
        val errorCode: String? = null
    ) : NetworkError {
        override val userMessage: String =
            if (retryAfterSeconds != null && retryAfterSeconds > 0) {
                "Слишком много попыток. Повторите через $retryAfterSeconds сек."
            } else {
                "Слишком много попыток. Попробуйте позже."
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
    val parsed = parseErrorResponse(
        runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    )

    return when (val code = e.code()) {
        429 -> NetworkError.RateLimited(
            retryAfterSeconds = parseRetryAfterSeconds(
                e.response()?.headers()?.get(RETRY_AFTER_HEADER)
            ),
            errorCode = parsed?.errorCode
        )
        401 -> NetworkError.Unauthorized
        in 500..599 -> NetworkError.ServerError(code)
        else -> NetworkError.ClientError(
            code = code,
            serverMessage = parsed?.message,
            errorCode = parsed?.errorCode,
            traceId = parsed?.traceId
        )
    }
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
