package com.example.ishitr_t_mobile_android.data.network

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody

class MockApiInterceptor : Interceptor {

    private val jsonMediaType = "application/json".toMediaType()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val path = request.url.encodedPath

        val (code, bodyJson) = when {
            path.endsWith("/auth/request-code") -> 200 to """
                {"message": "Код отправлен", "retry_after_sec": 42}
            """.trimIndent()

            path.endsWith("/auth/verify-code") -> 200 to """
                {"access_token": "mock_access_token_123", "refresh_token": "mock_refresh_token_456", "expires_in_sec": 86400}
            """.trimIndent()

            path.endsWith("/auth/logout") -> 200 to "{}"

            path.contains("/groups") -> 200 to """
                {
                  "id": "group_1",
                  "name": "Семья",
                  "max_members": 4,
                  "members": [
                    {"id": "mom", "name": "Мама", "phone": "+79991112233", "role": "OWNER", "gb_used": 11.2, "minutes_used": 198},
                    {"id": "dad", "name": "Папа", "phone": "+79994445566", "role": "MEMBER", "gb_limit": 10.0, "gb_used": 8.2, "minutes_limit": 200, "minutes_used": 74}
                  ]
                }
            """.trimIndent()

            path.endsWith("/stats/forecast") -> 200 to """
                {"title": "Прогноз исчерпания общего пакета", "subtitle": "При текущем темпе пакет закончится 25 октября", "estimated_depletion_date": "2026-10-25"}
            """.trimIndent()

            path.endsWith("/stats/history") -> 200 to """
                {"items": [{"date": "5 октября", "total": 3.9, "breakdown": "Мама 2.1 ГБ · Папа 1.8 ГБ"}]}
            """.trimIndent()

            path.endsWith("/stats") -> 200 to """
                {"metric": "GB", "period": "MONTH", "shares": [{"member_id": "mom", "name": "Мама", "percentage": 33, "used_value": 9.9, "daily_average": 0.45}]}
            """.trimIndent()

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
}