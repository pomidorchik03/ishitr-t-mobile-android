package com.example.ishitr_t_mobile_android.data.repository

import com.example.ishitr_t_mobile_android.data.model.AuthTokens
import com.example.ishitr_t_mobile_android.data.network.AuthInterceptor
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.SessionEventBus
import com.example.ishitr_t_mobile_android.data.network.TokenAuthenticator
import com.example.ishitr_t_mobile_android.data.network.api.AuthService
import com.example.ishitr_t_mobile_android.data.network.api.TokenRefreshService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okio.buffer
import okio.source
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.net.InetAddress
import java.net.Proxy
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.concurrent.thread

class AuthRepositoryLogoutTest {
    @Test(timeout = 10_000)
    fun logoutRetriesWithTheRotatedPairAndSucceedsOn204() = runBlocking {
        withServer(unauthorized, refreshed, Reply(204)) { server, repository, storage ->
            assertEquals(NetworkResult.Success(Unit), repository.logout())
            assertEquals(refreshSequence, server.requests.toList())
            assertEquals(AuthTokens(), storage.tokensFlow.value)
        }
    }

    @Test(timeout = 10_000)
    fun secondLogout401ReturnsUnauthorizedWithoutRefreshingAgain() = runBlocking {
        withServer(unauthorized, refreshed, unauthorized) { server, repository, storage ->
            assertEquals(NetworkResult.Error(NetworkError.Unauthorized()), repository.logout())
            assertEquals(refreshSequence, server.requests.toList())
            assertEquals(AuthTokens(), storage.tokensFlow.value)
        }
    }

    @Test(timeout = 10_000)
    fun connectionDroppedDuringLogoutReturnsNetworkErrorAndClearsTokens() = runBlocking {
        // Record the request, then close the connection without sending an HTTP response.
        withServer(null) { server, repository, storage ->
            assertEquals(NetworkResult.Error(NetworkError.NoInternet), repository.logout())
            assertEquals(refreshSequence.take(1), server.requests.toList())
            assertEquals(AuthTokens(), storage.tokensFlow.value)
        }
    }

    private suspend fun withServer(
        vararg replies: Reply?,
        test: suspend (FakeHttpServer, AuthRepository, FakeTokenStorage) -> Unit
    ) {
        FakeHttpServer(replies.toList()).use { server ->
            val storage = FakeTokenStorage()
            val refreshClient = clientBuilder().build()
            val refreshService = retrofit(server.baseUrl, refreshClient)
                .create(TokenRefreshService::class.java)
            val authClient = clientBuilder()
                .addInterceptor(AuthInterceptor(storage))
                .authenticator(TokenAuthenticator(storage, refreshService, SessionEventBus()))
                .build()
            val authService = retrofit(server.baseUrl, authClient).create(AuthService::class.java)
            try {
                test(server, AuthRepository(authService, storage), storage)
            } finally {
                listOf(authClient, refreshClient).forEach { client ->
                    client.dispatcher.cancelAll()
                    client.connectionPool.evictAll()
                    client.dispatcher.executorService.shutdownNow()
                }
            }
        }
    }

    private fun clientBuilder() = OkHttpClient.Builder()
        .proxy(Proxy.NO_PROXY)
        .callTimeout(5, SECONDS)
        .connectTimeout(3, SECONDS)
        .readTimeout(3, SECONDS)
        .writeTimeout(3, SECONDS)
        .retryOnConnectionFailure(false)

    private fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(Json.asConverterFactory("application/json".toMediaType()))
        .build()

    private class FakeTokenStorage : TokenStorage {
        override val tokensFlow = MutableStateFlow(
            AuthTokens("old-access", "old-refresh", Long.MAX_VALUE, Long.MAX_VALUE)
        )
        override val accessTokenFlow = tokensFlow.map { it.accessToken }
        override val refreshTokenFlow = tokensFlow.map { it.refreshToken }
        override val isAuthorizedFlow = tokensFlow.map { it.isAuthorized }

        override suspend fun saveTokens(
            accessToken: String,
            refreshToken: String,
            expiresAtMillis: Long,
            refreshExpiresAtMillis: Long
        ) {
            tokensFlow.value = AuthTokens(accessToken, refreshToken, expiresAtMillis, refreshExpiresAtMillis)
        }

        override suspend fun updateAccessToken(accessToken: String, expiresAtMillis: Long) {
            tokensFlow.value = tokensFlow.value.copy(accessToken = accessToken, expiresAtMillis = expiresAtMillis)
        }

        override suspend fun hasValidSession(currentTimeMillis: Long) =
            tokensFlow.value.isRefreshValid(currentTimeMillis)

        override suspend fun getAccessToken() = tokensFlow.value.accessToken
        override suspend fun getRefreshToken() = tokensFlow.value.refreshToken

        override suspend fun clearTokens() {
            tokensFlow.value = AuthTokens()
        }
    }

    // Only handles the fixed-length POSTs used here, with one request per connection.
    private class FakeHttpServer(private val replies: List<Reply?>) : AutoCloseable {
        private val listener = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val baseUrl = "http://127.0.0.1:${listener.localPort}/"
        val requests = CopyOnWriteArrayList<ReceivedRequest>()
        private val serve = FutureTask<Unit> {
            while (!listener.isClosed) {
                val connection = try {
                    listener.accept()
                } catch (e: SocketException) {
                    if (listener.isClosed) break else throw e
                }
                connection.use(::handle)
            }
        }

        init {
            thread(isDaemon = true, name = "logout-test-http", block = serve::run)
        }

        private fun handle(socket: Socket) {
            socket.soTimeout = 3_000
            val input = socket.getInputStream().source().buffer()
            val (method, path) = input.readUtf8LineStrict().split(' ')
            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = input.readUtf8LineStrict()
                if (line.isEmpty()) break
                headers[line.substringBefore(':').lowercase()] = line.substringAfter(':').trim()
            }
            val body = input.readUtf8(headers.getValue("content-length").toLong())
            val index = requests.size
            requests += ReceivedRequest(method, path, headers["authorization"], Json.parseToJsonElement(body))

            val reply = (if (index < replies.size) replies[index] else Reply(500)) ?: return
            val bytes = reply.body.toByteArray()
            socket.getOutputStream().apply {
                write(("HTTP/1.1 ${reply.status} ${reply.reason}\r\n" +
                    "Content-Type: application/json\r\nContent-Length: ${bytes.size}\r\n" +
                    "Connection: close\r\n\r\n").toByteArray())
                write(bytes)
                flush()
            }
        }

        override fun close() {
            listener.close()
            serve.get(4, SECONDS)
        }
    }

    private data class ReceivedRequest(
        val method: String,
        val path: String,
        val authorization: String?,
        val body: kotlinx.serialization.json.JsonElement
    )

    private data class Reply(val status: Int, val body: String = "") {
        val reason: String get() = when (status) {
            200 -> "OK"
            204 -> "No Content"
            401 -> "Unauthorized"
            else -> "Internal Server Error"
        }
    }

    private companion object {
        val unauthorized = Reply(401)
        val refreshed = Reply(200, """{"tokens":{"access_token":"new-access","refresh_token":"new-refresh"}}""")
        val refreshSequence = listOf(
            request("logout", "Bearer old-access", "old-refresh"),
            request("refresh", null, "old-refresh"),
            request("logout", "Bearer new-access", "new-refresh")
        )

        fun request(endpoint: String, authorization: String?, refreshToken: String) = ReceivedRequest(
            "POST", "/api/v1/auth/$endpoint", authorization,
            Json.parseToJsonElement("""{"refresh_token":"$refreshToken"}""")
        )
    }
}
