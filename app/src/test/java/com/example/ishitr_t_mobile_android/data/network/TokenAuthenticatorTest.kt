package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.data.model.AuthTokens
import com.example.ishitr_t_mobile_android.data.network.api.TokenRefreshService
import com.example.ishitr_t_mobile_android.data.network.dto.RefreshRequest
import com.example.ishitr_t_mobile_android.data.network.dto.RefreshResponse
import com.example.ishitr_t_mobile_android.data.network.dto.TokenPair
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException

class TokenAuthenticatorTest {

    private val jsonMediaType = "application/json".toMediaType()

    private fun unauthorizedResponse(
        authorization: String? = "Bearer stale_access",
        prior: okhttp3.Response? = null
    ): okhttp3.Response {
        val requestBuilder = Request.Builder().url("http://test.local/api/v1/stats")
        if (authorization != null) {
            requestBuilder.header("Authorization", authorization)
        }
        val builder = okhttp3.Response.Builder()
            .request(requestBuilder.build())
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .body("".toResponseBody(jsonMediaType))
        if (prior != null) {
            builder.priorResponse(prior)
        }
        return builder.build()
    }

    /** Предыдущий ответ в цепочке ретрая — без body, как это делает OkHttp. */
    private fun priorUnauthorizedResponse(): okhttp3.Response =
        okhttp3.Response.Builder()
            .request(
                Request.Builder()
                    .url("http://test.local/api/v1/stats")
                    .header("Authorization", "Bearer stale_access")
                    .build()
            )
            .protocol(Protocol.HTTP_1_1)
            .code(401)
            .message("Unauthorized")
            .build()

    private fun httpException(code: Int): HttpException {
        val raw = okhttp3.Response.Builder()
            .request(Request.Builder().url("http://test.local/api/v1/auth/refresh").build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Error")
            .body("".toResponseBody(jsonMediaType))
            .build()
        return HttpException(
            retrofit2.Response.error<Any>("".toResponseBody(jsonMediaType), raw)
        )
    }

    @Test
    fun authenticate_refreshesTokensAndRetriesRequestWithNewBearer() = runBlocking {
        val bus = SessionEventBus()
        val collector = UnauthorizedCollector(bus)
        assertTrue(collector.awaitSubscription())
        val storage = FakeTokenStorage(accessToken = "stale_access", refreshToken = "stale_refresh")
        val refreshService = FakeTokenRefreshService {
            RefreshResponse(
                tokens = TokenPair(
                    accessToken = "fresh_access",
                    refreshToken = "fresh_refresh",
                    accessTokenTtlSeconds = 900L
                )
            )
        }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)

        val retryRequest = authenticator.authenticate(null, unauthorizedResponse())

        assertNotNull(retryRequest)
        assertEquals("Bearer fresh_access", retryRequest?.header("Authorization"))
        assertEquals(1, refreshService.callCount)
        assertEquals("stale_refresh", refreshService.lastRequest?.refreshToken)
        assertEquals(1, storage.saveCount)
        assertEquals("fresh_access", storage.accessToken)
        assertEquals("fresh_refresh", storage.refreshToken)
        assertEquals(0, storage.clearCount)
        val expiresAt = storage.expiresAtMillis ?: 0L
        assertTrue(expiresAt in (System.currentTimeMillis() + 899_000L)..(System.currentTimeMillis() + 901_000L))
        collector.cancel()
    }

    @Test
    fun authenticate_refresh401_clearsTokensAndEmitsUnauthorized() = runBlocking {
        val bus = SessionEventBus()
        val collector = UnauthorizedCollector(bus)
        assertTrue(collector.awaitSubscription())
        val storage = FakeTokenStorage(accessToken = "stale_access", refreshToken = "stale_refresh")
        val refreshService = FakeTokenRefreshService { throw httpException(401) }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)

        val retryRequest = authenticator.authenticate(null, unauthorizedResponse())

        assertNull(retryRequest)
        assertEquals(1, refreshService.callCount)
        assertEquals(1, storage.clearCount)
        assertNull(storage.accessToken)
        assertNull(storage.refreshToken)
        assertEquals(
            SessionEvent.Unauthorized(NetworkError.Unauthorized().userMessage),
            collector.event.await()
        )
        collector.cancel()
    }

    @Test
    fun authenticate_refreshIOException_keepsSession() =
        assertRefreshFailureKeepsSession(IOException("offline"))

    @Test
    fun authenticate_refresh500_keepsSession() =
        assertRefreshFailureKeepsSession(httpException(500))

    private fun assertRefreshFailureKeepsSession(failure: Exception) = runBlocking {
        val bus = SessionEventBus()
        val storage = FakeTokenStorage(accessToken = "stale_access", refreshToken = "stale_refresh")
        val refreshService = FakeTokenRefreshService { throw failure }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)
        val collector = UnauthorizedCollector(bus)
        try {
            assertTrue(collector.awaitSubscription())

            val retryRequest = authenticator.authenticate(null, unauthorizedResponse())

            assertNull(retryRequest)
            assertEquals(1, refreshService.callCount)
            assertEquals(0, storage.clearCount)
            assertEquals("stale_access", storage.accessToken)
            assertEquals("stale_refresh", storage.refreshToken)
            assertNull(withTimeoutOrNull(300) { collector.event.await() })
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun authenticate_refresh400_clearsTokensAndEmitsUnauthorized() = runBlocking {
        val bus = SessionEventBus()
        val storage = FakeTokenStorage(accessToken = "stale_access", refreshToken = "stale_refresh")
        val refreshService = FakeTokenRefreshService { throw httpException(400) }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)
        val collector = UnauthorizedCollector(bus)
        try {
            assertTrue(collector.awaitSubscription())

            val retryRequest = authenticator.authenticate(null, unauthorizedResponse())

            assertNull(retryRequest)
            assertEquals(1, refreshService.callCount)
            assertEquals(1, storage.clearCount)
            assertNull(storage.accessToken)
            assertNull(storage.refreshToken)
            assertEquals(
                SessionEvent.Unauthorized(NetworkError.Unauthorized().userMessage),
                withTimeoutOrNull(2_000) { collector.event.await() }
            )
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun authenticate_doesNotRetryForeverOnRepeated401() = runBlocking {
        val bus = SessionEventBus()
        val collector = UnauthorizedCollector(bus)
        assertTrue(collector.awaitSubscription())
        val storage = FakeTokenStorage(accessToken = "stale_access", refreshToken = "stale_refresh")
        val refreshService = FakeTokenRefreshService {
            RefreshResponse(tokens = TokenPair(accessToken = "fresh_access", refreshToken = "fresh_refresh"))
        }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)

        // Ответ уже является результатом одного ретрая (priorResponse = предыдущий 401).
        val retryRequest = authenticator.authenticate(null, unauthorizedResponse(prior = priorUnauthorizedResponse()))

        assertNull(retryRequest)
        assertEquals(0, refreshService.callCount)
        assertEquals(1, storage.clearCount)
        assertEquals(
            SessionEvent.Unauthorized(NetworkError.Unauthorized().userMessage),
            collector.event.await()
        )
        collector.cancel()
    }

    @Test
    fun authenticate_usesTokenRefreshedByAnotherThreadWithoutCallingRefresh() = runBlocking {
        val bus = SessionEventBus()
        val storage = FakeTokenStorage(accessToken = "fresh_access", refreshToken = "fresh_refresh")
        val refreshService = FakeTokenRefreshService {
            RefreshResponse(tokens = TokenPair(accessToken = "unused", refreshToken = "unused"))
        }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)

        val retryRequest = authenticator.authenticate(
            null,
            unauthorizedResponse(authorization = "Bearer stale_access")
        )

        assertNotNull(retryRequest)
        assertEquals("Bearer fresh_access", retryRequest?.header("Authorization"))
        assertEquals(0, refreshService.callCount)
        assertEquals(0, storage.clearCount)
        assertEquals(0, storage.saveCount)
    }

    @Test
    fun authenticate_ignoresRequestsWithoutAuthorization() = runBlocking {
        val bus = SessionEventBus()
        val storage = FakeTokenStorage(accessToken = "access", refreshToken = "refresh")
        val refreshService = FakeTokenRefreshService {
            RefreshResponse(tokens = TokenPair(accessToken = "fresh", refreshToken = "fresh"))
        }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)

        val retryRequest = authenticator.authenticate(null, unauthorizedResponse(authorization = null))

        assertNull(retryRequest)
        assertEquals(0, refreshService.callCount)
        assertEquals(0, storage.clearCount)
    }

    @Test
    fun authenticate_successfulRefreshDoesNotEmitUnauthorized() = runBlocking {
        val bus = SessionEventBus()
        val collector = UnauthorizedCollector(bus)
        assertTrue(collector.awaitSubscription())
        val storage = FakeTokenStorage(accessToken = "stale_access", refreshToken = "stale_refresh")
        val refreshService = FakeTokenRefreshService {
            RefreshResponse(tokens = TokenPair(accessToken = "fresh_access", refreshToken = "fresh_refresh"))
        }
        val authenticator = TokenAuthenticator(storage, refreshService, bus)

        authenticator.authenticate(null, unauthorizedResponse())

        assertNull(withTimeoutOrNull(300) { collector.event.await() })
        collector.cancel()
    }

    /**
     * Коллектор Unauthorized живёт в отдельном scope: иначе runBlocking ждёт завершения
     * первого же события и тест без события зависает.
     */
    private class UnauthorizedCollector(bus: SessionEventBus) {

        private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        private val subscribed = Channel<Unit>(Channel.CONFLATED)

        val event: Deferred<SessionEvent> = scope.async {
            bus.events.onSubscription { subscribed.send(Unit) }.first()
        }

        suspend fun awaitSubscription(): Boolean =
            withTimeoutOrNull(2_000) {
                subscribed.receive()
                true
            } ?: false

        fun cancel() = scope.cancel()
    }

    private class FakeTokenStorage(
        accessToken: String? = null,
        refreshToken: String? = null
    ) : TokenStorage {

        private val state = MutableStateFlow(
            AuthTokens(accessToken = accessToken, refreshToken = refreshToken)
        )

        var saveCount = 0
        var clearCount = 0
        var expiresAtMillis: Long? = null

        val accessToken: String? get() = state.value.accessToken
        val refreshToken: String? get() = state.value.refreshToken

        override val tokensFlow: Flow<AuthTokens> = state
        override val accessTokenFlow: Flow<String?> = state.map { it.accessToken }
        override val refreshTokenFlow: Flow<String?> = state.map { it.refreshToken }
        override val isAuthorizedFlow: Flow<Boolean> = state.map { it.isAuthorized }

        override suspend fun saveTokens(
            accessToken: String,
            refreshToken: String,
            expiresAtMillis: Long,
            refreshExpiresAtMillis: Long
        ) {
            saveCount++
            this.expiresAtMillis = expiresAtMillis
            state.value = AuthTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMillis = expiresAtMillis,
                refreshExpiresAtMillis = refreshExpiresAtMillis
            )
        }

        override suspend fun updateAccessToken(accessToken: String, expiresAtMillis: Long) {
            this.expiresAtMillis = expiresAtMillis
            state.value = state.value.copy(accessToken = accessToken, expiresAtMillis = expiresAtMillis)
        }

        override suspend fun hasValidSession(currentTimeMillis: Long): Boolean =
            state.value.isRefreshValid(currentTimeMillis)

        override suspend fun getAccessToken(): String? = state.value.accessToken

        override suspend fun getRefreshToken(): String? = state.value.refreshToken

        override suspend fun clearTokens() {
            clearCount++
            state.value = AuthTokens()
        }
    }

    private class FakeTokenRefreshService(
        private val response: () -> RefreshResponse
    ) : TokenRefreshService {

        var callCount = 0
        var lastRequest: RefreshRequest? = null

        override suspend fun refresh(request: RefreshRequest): RefreshResponse {
            callCount++
            lastRequest = request
            return response()
        }
    }
}
