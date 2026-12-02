package com.example.ishitr_t_mobile_android.data.network

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

class MockApiInterceptor : Interceptor {

    enum class ErrorMode {
        NONE,
        TIMEOUT,
        UNAUTHORIZED_401,
        SERVER_ERROR_500
    }

    @Volatile
    var errorMode: ErrorMode = ErrorMode.NONE

    private val jsonMediaType = "application/json".toMediaType()
    private var hasExtraMember = false
    private var customGbLimit: Double = 10.0
    private var customMinutesLimit: Int = 200
    private var groupDeleted = false

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()

        when (errorMode) {
            ErrorMode.TIMEOUT -> throw java.net.SocketTimeoutException("Simulated mock timeout")
            ErrorMode.UNAUTHORIZED_401 -> {
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_2)
                    .code(401)
                    .message("Unauthorized")
                    .body("""{"message": "Unauthorized"}""".toResponseBody(jsonMediaType))
                    .build()
            }
            ErrorMode.SERVER_ERROR_500 -> {
                return Response.Builder()
                    .request(request)
                    .protocol(Protocol.HTTP_1_1)
                    .code(500)
                    .message("Internal Server Error")
                    .body("""{"message": "Internal Server Error"}""".toResponseBody(jsonMediaType))
                    .build()
            }
            ErrorMode.NONE -> Unit
        }

        val path = request.url.encodedPath
        val method = request.method
        val metric = request.url.queryParameter("metric") ?: "GB"

        val (code, bodyJson) = when {
            path.endsWith("/auth/request-code") -> 200 to """
                {"message": "Код отправлен", "retry_after_sec": 42}
            """.trimIndent()

            path.endsWith("/auth/verify-code") -> 200 to """
                {"access_token": "mock_access_token_123", "refresh_token": "mock_refresh_token_456", "expires_in_sec": 86400}
            """.trimIndent()

            path.endsWith("/auth/logout") -> 200 to "{}"

            path.endsWith("/groups/current") && method == "GET" -> {
                if (groupDeleted) {
                    404 to """{"message": "Группа не найдена"}"""
                } else {
                    200 to currentGroupJson()
                }
            }

            path.endsWith("/groups") && method == "POST" -> {
                groupDeleted = false
                200 to currentGroupJson()
            }

            path.contains("/groups/") && path.endsWith("/members") && method == "POST" -> {
                hasExtraMember = true
                200 to currentGroupJson()
            }

            path.contains("/members/") && path.endsWith("/limit") && method == "PUT" -> {
                customGbLimit = 12.0
                customMinutesLimit = 250
                200 to currentGroupJson()
            }

            path.contains("/groups/") && path.contains("/members/") && method == "DELETE" -> {
                hasExtraMember = false
                200 to currentGroupJson()
            }

            path.contains("/groups/") && method == "DELETE" -> {
                groupDeleted = true
                200 to "{}"
            }

            path.contains("/groups") -> 200 to currentGroupJson()

            path.endsWith("/stats/forecast") -> {
                if (metric == "MINUTES") {
                    200 to """
                        {"title": "Прогноз исчерпания общего пакета", "subtitle": "При текущем темпе общего пакета минут хватит на 18 дней", "estimated_depletion_date": "2026-11-17"}
                    """.trimIndent()
                } else {
                    200 to """
                        {"title": "Прогноз исчерпания общего пакета", "subtitle": "При текущем темпе общий пакет группы закончится 25 октября", "estimated_depletion_date": "2026-10-25"}
                    """.trimIndent()
                }
            }

            path.endsWith("/stats/history") -> {
                if (metric == "MINUTES") {
                    200 to """
                        {"items": [{"date": "5 октября", "total": 97.0, "breakdown": "Мама 52 мин · Папа 45 мин"}]}
                    """.trimIndent()
                } else {
                    200 to """
                        {"items": [{"date": "5 октября", "total": 3.9, "breakdown": "Мама 2.1 ГБ · Папа 1.8 ГБ"}]}
                    """.trimIndent()
                }
            }

            path.endsWith("/stats") -> {
                if (metric == "MINUTES") {
                    200 to """
                        {"metric": "MINUTES", "period": "MONTH", "shares": [{"member_id": "mom", "name": "Мама", "percentage": 100, "used_value": 98.0, "daily_average": 8.0}]}
                    """.trimIndent()
                } else {
                    200 to """
                        {"metric": "GB", "period": "MONTH", "shares": [{"member_id": "mom", "name": "Мама", "percentage": 100, "used_value": 9.9, "daily_average": 0.45}]}
                    """.trimIndent()
                }
            }

            else -> 404 to """{"message": "Endpoint not mocked: $path"}"""
        }

        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .body(bodyJson.toResponseBody(jsonMediaType))
            .build()
    }

    private fun currentGroupJson(): String {
        val extraMemberJson = if (hasExtraMember) {
            """,{"id": "child_2", "name": "Ребёнок 2", "phone": "+79997778899", "role": "MEMBER", "gb_limit": 5.0, "gb_used": 0.9, "minutes_limit": 100, "minutes_used": 29}"""
        } else {
            ""
        }

        return """
            {
              "id": "group_1",
              "name": "Семья",
              "max_members": 4,
              "members": [
                {"id": "mom", "name": "Мама", "phone": "+79991112233", "role": "OWNER", "gb_used": 11.2, "minutes_used": 198},
                {"id": "dad", "name": "Папа", "phone": "+79994445566", "role": "MEMBER", "gb_limit": $customGbLimit, "gb_used": 8.2, "minutes_limit": $customMinutesLimit, "minutes_used": 74},
                {"id": "child_1", "name": "Ребёнок 1", "phone": "+79995556677", "role": "MEMBER", "gb_limit": 5.0, "gb_used": 2.1, "minutes_limit": 100, "minutes_used": 44}$extraMemberJson
              ]
            }
        """.trimIndent()
    }
}