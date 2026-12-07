package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.network.dto.ErrorCodes
import com.example.ishitr_t_mobile_android.data.network.dto.errorMessageFor
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class NetworkResultTest {

    private val jsonMediaType = "application/json".toMediaType()

    private fun unitResponse(
        code: Int,
        body: String?,
        headers: Map<String, String> = emptyMap()
    ): Response<Unit> {
        val raw = okhttp3.Response.Builder()
            .request(Request.Builder().url("http://test.local/api/v1/test").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .apply { headers.forEach { (name, value) -> header(name, value) } }
            .body(body?.toResponseBody(jsonMediaType))
            .build()

        return if (raw.isSuccessful) {
            Response.success(null, raw)
        } else {
            Response.error(body?.toResponseBody(jsonMediaType) ?: "".toResponseBody(jsonMediaType), raw)
        }
    }

    private fun httpError(
        code: Int,
        body: String?,
        headers: Map<String, String> = emptyMap()
    ): HttpException = HttpException(unitResponse(code, body, headers))

    @Test
    fun safeApiCall_parsesErrorResponseAndMapsKnownErrorCode() = runBlocking {
        val body = """
            {"error_code":"INVALID_CODE","message":"Неверный код","timestamp":"2026-12-04T10:15:00Z","trace_id":"trace-1","details":{"attempts_left":2}}
        """.trimIndent()

        val result = safeApiCall<Unit> { throw httpError(400, body) }

        val error = (result as NetworkResult.Error).error
        assertTrue(error is NetworkError.ClientError)
        val clientError = error as NetworkError.ClientError
        assertEquals(400, clientError.code)
        assertEquals("INVALID_CODE", clientError.errorCode)
        assertEquals("trace-1", clientError.traceId)
        assertEquals(errorMessageFor(ErrorCodes.INVALID_CODE), clientError.userMessage)
    }

    @Test
    fun safeApiCall_maps429ToRateLimitedWithRetryAfterHeader() = runBlocking {
        val body = """{"error_code":"COOLDOWN_ACTIVE","message":"Слишком часто","trace_id":"trace-429"}"""

        val result = safeApiCall<Unit> {
            throw httpError(429, body, headers = mapOf("Retry-After" to "30"))
        }

        val error = (result as NetworkResult.Error).error
        assertTrue(error is NetworkError.RateLimited)
        val rateLimited = error as NetworkError.RateLimited
        assertEquals(30, rateLimited.retryAfterSeconds)
        assertEquals("COOLDOWN_ACTIVE", rateLimited.errorCode)
        assertEquals("trace-429", rateLimited.traceId)
        assertEquals(
            "${errorMessageFor(ErrorCodes.COOLDOWN_ACTIVE)} Повторите через 30 сек.",
            rateLimited.userMessage
        )
    }

    @Test
    fun safeApiCall_rateLimitedWithoutOrNonNumericRetryAfter() = runBlocking {
        val withoutHeader = safeApiCall<Unit> {
            throw httpError(429, """{"error_code":"RATE_LIMITED"}""")
        }
        val without = (withoutHeader as NetworkResult.Error).error as NetworkError.RateLimited
        assertNull(without.retryAfterSeconds)
        assertEquals(errorMessageFor(ErrorCodes.RATE_LIMITED), without.userMessage)

        val httpDate = safeApiCall<Unit> {
            throw httpError(429, null, headers = mapOf("Retry-After" to "Wed, 21 Oct 2026 07:28:00 GMT"))
        }
        val dateBased = (httpDate as NetworkResult.Error).error as NetworkError.RateLimited
        assertNull(dateBased.retryAfterSeconds)
        assertEquals("Слишком много попыток. Попробуйте позже.", dateBased.userMessage)
    }

    @Test
    fun safeApiCallNoContent_succeedsOn204NoContent() = runBlocking {
        val result = safeApiCallNoContent { unitResponse(204, body = null) }

        assertTrue(result is NetworkResult.Success)
        assertEquals(Unit, (result as NetworkResult.Success).data)
    }

    @Test
    fun safeApiCallNoContent_succeedsOn200WithBody() = runBlocking {
        val result = safeApiCallNoContent { unitResponse(200, "{}") }

        assertTrue(result is NetworkResult.Success)
    }

    @Test
    fun safeApiCallNoContent_mapsKnownErrorCodeOnFailure() = runBlocking {
        val body = """{"error_code":"GROUP_NOT_FOUND","message":"Группа не найдена","trace_id":"t-9"}"""

        val result = safeApiCallNoContent { unitResponse(404, body) }

        val error = (result as NetworkResult.Error).error
        assertTrue(error is NetworkError.ClientError)
        val clientError = error as NetworkError.ClientError
        assertEquals(404, clientError.code)
        assertEquals("GROUP_NOT_FOUND", clientError.errorCode)
        assertEquals("t-9", clientError.traceId)
        assertEquals(errorMessageFor(ErrorCodes.GROUP_NOT_FOUND), clientError.userMessage)
    }

    @Test
    fun safeApiCall_fallsBackWhenErrorBodyIsEmptyOrMalformed() = runBlocking {
        for (body in listOf(null, "", "<html>Bad Request</html>", "{\"error_code\":")) {
            val result = safeApiCall<Unit> { throw httpError(400, body) }

            val error = (result as NetworkResult.Error).error as NetworkError.ClientError
            assertEquals(400, error.code)
            assertNull(error.errorCode)
            assertNull(error.traceId)
            assertEquals("Не удалось выполнить запрос (400). Попробуйте снова.", error.userMessage)
        }
    }

    @Test
    fun safeApiCall_unknownErrorCodeUsesLocalFallback() = runBlocking {
        val body = """{"error_code":"SOMETHING_ELSE","message":"Особая ошибка сервера"}"""

        val result = safeApiCall<Unit> { throw httpError(409, body) }

        val error = (result as NetworkResult.Error).error as NetworkError.ClientError
        assertEquals("SOMETHING_ELSE", error.errorCode)
        assertEquals("Не удалось выполнить запрос (409). Попробуйте снова.", error.userMessage)
    }

    @Test
    fun safeApiCall_missingErrorCodeUsesLocalFallbackAndKeepsTrace() = runBlocking {
        val body = """{"message":"Server-only text","trace_id":"trace-422"}"""

        val result = safeApiCall<Unit> { throw httpError(422, body) }

        val error = (result as NetworkResult.Error).error as NetworkError.ClientError
        assertNull(error.errorCode)
        assertEquals("trace-422", error.traceId)
        assertEquals("Не удалось выполнить запрос (422). Попробуйте снова.", error.userMessage)
    }

    @Test
    fun safeApiCall_maps401ToUnauthorizedWithTraceAndErrorCode() = runBlocking {
        val body = """{"error_code":"TOKEN_EXPIRED","message":"Server-only text","trace_id":"trace-401"}"""

        val result = safeApiCall<Unit> { throw httpError(401, body) }

        val error = (result as NetworkResult.Error).error as NetworkError.Unauthorized
        assertEquals("TOKEN_EXPIRED", error.errorCode)
        assertEquals("trace-401", error.traceId)
        assertEquals("Сессия истекла. Пожалуйста, войдите снова.", error.userMessage)
    }

    @Test
    fun safeApiCall_keeps401TraceWhenBodyDoesNotMatchSchema() = runBlocking {
        val body = """{"trace_id":"trace-401","details":["invalid shape"]}"""

        val result = safeApiCall<Unit> { throw httpError(401, body) }

        val error = (result as NetworkResult.Error).error as NetworkError.Unauthorized
        assertNull(error.errorCode)
        assertEquals("trace-401", error.traceId)
        assertEquals("Сессия истекла. Пожалуйста, войдите снова.", error.userMessage)
    }

    @Test
    fun safeApiCall_maps5xxToServerErrorWithTraceAndKnownCode() = runBlocking {
        val body = """{"error":{"code":"INTERNAL_ERROR","message":"Server-only text"},"trace_id":"trace-500"}"""

        val result = safeApiCall<Unit> { throw httpError(500, body) }

        val error = (result as NetworkResult.Error).error as NetworkError.ServerError
        assertEquals(500, error.code)
        assertEquals(ErrorCodes.INTERNAL_ERROR, error.errorCode)
        assertEquals("trace-500", error.traceId)
        assertEquals(errorMessageFor(ErrorCodes.INTERNAL_ERROR), error.userMessage)
    }

    @Test
    fun safeApiCall_maps5xxWithUnknownCodeToLocalFallback() = runBlocking {
        val body = """{"error_code":"UPSTREAM_FAILURE","message":"Server-only text","trace_id":"trace-503"}"""

        val result = safeApiCall<Unit> { throw httpError(503, body) }

        val error = (result as NetworkResult.Error).error as NetworkError.ServerError
        assertEquals(503, error.code)
        assertEquals("UPSTREAM_FAILURE", error.errorCode)
        assertEquals("trace-503", error.traceId)
        assertEquals("Ошибка на сервере (503). Попробуйте повторить позже.", error.userMessage)
    }

    @Test
    fun parseErrorResponse_ignoresUnknownFields() {
        val parsed = parseErrorResponse("""{"error_code":"FORBIDDEN","message":"Нет прав","extra":"ignored"}""")

        assertEquals("FORBIDDEN", parsed?.errorCode)
        assertEquals("Нет прав", parsed?.message)
        assertNull(parseErrorResponse(""))
        assertNull(parseErrorResponse("not a json"))
    }
}
