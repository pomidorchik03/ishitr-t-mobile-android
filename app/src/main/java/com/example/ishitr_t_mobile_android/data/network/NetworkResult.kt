package com.example.ishitr_t_mobile_android.data.network

import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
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

    data class ClientError(val code: Int, val serverMessage: String?) : NetworkError {
        override val userMessage: String =
            serverMessage?.takeIf { it.isNotBlank() } ?: "Ошибка запроса ($code)."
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
        val error = when (val code = e.code()) {
            401 -> NetworkError.Unauthorized
            in 500..599 -> NetworkError.ServerError(code)
            else -> NetworkError.ClientError(code, e.message())
        }
        NetworkResult.Error(error)
    } catch (e: Exception) {
        NetworkResult.Error(NetworkError.Unknown(e.message))
    }
}