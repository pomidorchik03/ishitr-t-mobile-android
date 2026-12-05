package com.example.ishitr_t_mobile_android.data.network

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SafeHttpLoggerTest {
    @Test fun logsOnlyMetadataOnSuccessAndFailure() {
        val lines = mutableListOf<String>()
        val client = OkHttpClient.Builder()
            .addInterceptor(SafeHttpLogger { lines.add(it) })
            .addInterceptor { chain ->
                if (chain.request().method == "GET") throw IOException("private error detail")
                Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1)
                    .code(200).message("private response").body("private body".toResponseBody()).build()
            }.build()
        val request = Request.Builder().url("https://example.invalid/private?phone=private")
            .header("Authorization", "private header").post("private input".toRequestBody()).build()
        client.newCall(request).execute().close()
        val failure = runCatching { client.newCall(request.newBuilder().get().build()).execute() }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertTrue(lines.first().matches(Regex("POST HTTP 200 [0-9]+ms")))
        assertTrue(lines.last().matches(Regex("GET HTTP IOException [0-9]+ms")))
        assertTrue(lines.size == 2)
    }
}