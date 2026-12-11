package com.example.ishitr_t_mobile_android.ui.navig

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.example.ishitr_t_mobile_android.data.model.AuthTokens
import com.example.ishitr_t_mobile_android.data.model.GroupContext
import com.example.ishitr_t_mobile_android.data.model.UserProfile
import com.example.ishitr_t_mobile_android.data.model.UserSession
import com.example.ishitr_t_mobile_android.data.network.NetworkError
import com.example.ishitr_t_mobile_android.data.network.NetworkResult
import com.example.ishitr_t_mobile_android.data.network.SessionEventBus
import com.example.ishitr_t_mobile_android.data.network.api.AuthService
import com.example.ishitr_t_mobile_android.data.network.api.UserService
import com.example.ishitr_t_mobile_android.data.network.dto.LogoutRequest
import com.example.ishitr_t_mobile_android.data.network.dto.GroupDetailResponse
import com.example.ishitr_t_mobile_android.data.network.dto.RequestCodeRequest
import com.example.ishitr_t_mobile_android.data.network.dto.UpdateUserRequest
import com.example.ishitr_t_mobile_android.data.network.dto.VerifyCodeRequest
import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.FakeGroupService
import com.example.ishitr_t_mobile_android.data.repository.GroupTestFixtures.sampleGroupResponse
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import com.example.ishitr_t_mobile_android.data.repository.UserRepository
import com.example.ishitr_t_mobile_android.ui.theme.UserRole
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppStartupViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private lateinit var viewModel: AppStartupViewModel
    private var groupCalls = 0
    private var hasGroup = true
    private val events = SessionEventBus()
    private val groupRepository = GroupRepository(object : FakeGroupService(sampleGroupResponse()) {
        override suspend fun getMyGroup(): GroupDetailResponse {
            groupCalls++
            if (!hasGroup) throw HttpException(Response.error<Unit>(404, "".toResponseBody()))
            return super.getMyGroup()
        }
    }, dispatcher)
    private val session = UserSession(
        user = UserProfile(userId = 1, phoneNumber = "+79991234567", name = "Анна", createdAt = "2026-01-01"),
        group = GroupContext(groupId = 7, role = UserRole.OWNER, memberCount = 1)
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        groupRepository.clearSession()
        dispatcher.scheduler.runCurrent()
        Dispatchers.resetMain()
    }

    @Test
    fun offlineStartup_showsErrorAndKeepsTokens() = runTest {
        val tokens = FakeTokenStorage()
        start(tokens) { NetworkResult.Error(NetworkError.NoInternet) }
        runCurrent()

        assertEquals(StartupAuthState.Error(NetworkError.NoInternet.userMessage), viewModel.authState.value)
        assertNull(viewModel.userSession.value)
        assertNull(groupRepository.group.value)
        assertEquals(0, tokens.clearCount)
        assertEquals("refresh", tokens.getRefreshToken())
    }

    @Test
    fun retryAfterError_showsLoadingThenAuthorizesWithProfile() = runTest {
        var result: NetworkResult<UserSession> = NetworkResult.Error(NetworkError.NoInternet)
        start { result }

        viewModel.authState.test {
            assertEquals(StartupAuthState.Loading, awaitItem())
            runCurrent()
            assertEquals(StartupAuthState.Error(NetworkError.NoInternet.userMessage), awaitItem())

            result = NetworkResult.Success(session)
            viewModel.checkSession()
            assertEquals(StartupAuthState.Loading, awaitItem())
            runCurrent()
            assertEquals(StartupAuthState.Authorized, awaitItem())
            assertEquals(session, viewModel.userSession.value)
        }
    }

    @Test
    fun incompleteProfile_needsOnboardingWithSession() = runTest {
        val newUser = session.copy(user = session.user.copy(name = null), isNewUser = true)
        start { NetworkResult.Success(newUser) }
        runCurrent()

        assertEquals(StartupAuthState.NeedsOnboarding, viewModel.authState.value)
        assertEquals(newUser, viewModel.userSession.value)
    }

    @Test
    fun unauthorizedGetMe_clearsSessionAndShowsUnauthorized() = runTest {
        var result: NetworkResult<UserSession> = NetworkResult.Success(session)
        start { result }
        runCurrent()
        assertEquals(session, viewModel.userSession.value)

        result = NetworkResult.Error(NetworkError.Unauthorized(traceId = "startup-401"))
        viewModel.checkSession()
        runCurrent()

        assertEquals(StartupAuthState.Unauthorized, viewModel.authState.value)
        assertNull(viewModel.userSession.value)
    }

    @Test
    fun invalidTokens_skipGetMe() = runTest {
        start(FakeTokenStorage(validSession = false)) { error("Unexpected getMe with invalid tokens") }
        runCurrent()

        assertEquals(StartupAuthState.Unauthorized, viewModel.authState.value)
        assertNull(viewModel.userSession.value)
    }

    @Test
    fun duplicateCheckWhileLoading_callsGetMeOnlyOnce() = runTest {
        val response = CompletableDeferred<NetworkResult<UserSession>>()
        var calls = 0
        start {
            calls++
            response.await()
        }
        runCurrent()
        assertEquals(1, calls)
        assertEquals(StartupAuthState.Loading, viewModel.authState.value)

        viewModel.checkSession()
        runCurrent()
        assertEquals(1, calls)
        response.complete(NetworkResult.Success(session))
        runCurrent()
        assertEquals(1, calls)
        assertEquals(StartupAuthState.Authorized, viewModel.authState.value)
    }

    @Test
    fun repeatedAuthorizationAndProfileCheck_doNotReloadMissingGroup() = runTest {
        hasGroup = false
        start { NetworkResult.Success(session) }
        runCurrent()
        assertEquals(1, groupCalls)
        assertNull(groupRepository.group.value)
        assertNull(groupRepository.state.value.error)

        viewModel.onAuthorized(session)
        viewModel.checkSession()
        runCurrent()
        assertEquals(1, groupCalls)
    }

    @Test
    fun unauthorizedEvent_discardsGroupAndIgnoresLateProfileCheck() = runTest {
        val pendingProfile = CompletableDeferred<NetworkResult<UserSession>>()
        var initial = true
        start {
            if (initial) NetworkResult.Success(session) else pendingProfile.await()
        }
        runCurrent()
        assertEquals(7, groupRepository.group.value?.groupId)
        initial = false
        viewModel.checkSession()
        runCurrent()

        events.emitUnauthorized("Сессия истекла")
        runCurrent()
        pendingProfile.complete(NetworkResult.Success(session))
        runCurrent()

        assertNull(groupRepository.group.value)
        assertNull(viewModel.userSession.value)
        assertEquals(StartupAuthState.Unauthorized, viewModel.authState.value)
        assertEquals(1, groupCalls)
    }

    @Test
    fun logout_clearsGroupImmediately_andSameUserCanStartNewSession() = runTest {
        val tokens = FakeTokenStorage()
        start(tokens) { NetworkResult.Success(session) }
        runCurrent()
        assertEquals(7, groupRepository.group.value?.groupId)

        viewModel.logout()
        assertNull(groupRepository.group.value)
        runCurrent()
        assertEquals(StartupAuthState.Unauthorized, viewModel.authState.value)
        assertEquals(1, tokens.clearCount)

        viewModel.onAuthorized(session)
        runCurrent()
        assertEquals(2, groupCalls)
        assertEquals(7, groupRepository.group.value?.groupId)
    }

    private fun start(
        tokenStorage: TokenStorage = FakeTokenStorage(),
        loadProfile: suspend () -> NetworkResult<UserSession>
    ) {
        viewModel = AppStartupViewModel(
            tokenStorage = tokenStorage,
            authRepository = AuthRepository(UnusedAuthService, tokenStorage),
            userRepository = object : UserRepository(UnusedUserService) {
                override suspend fun getMe() = loadProfile()
            },
            sessionEventBus = events,
            groupRepository = groupRepository
        )
    }

    private class FakeTokenStorage(validSession: Boolean = true) : TokenStorage {
        private val tokens = MutableStateFlow(
            if (validSession) AuthTokens("access", "refresh", Long.MAX_VALUE, Long.MAX_VALUE) else AuthTokens()
        )
        var clearCount = 0
            private set

        override val tokensFlow = tokens.asStateFlow()
        override val accessTokenFlow = tokens.map { it.accessToken }
        override val refreshTokenFlow = tokens.map { it.refreshToken }
        override val isAuthorizedFlow = tokens.map { it.isAuthorized }

        override suspend fun hasValidSession(currentTimeMillis: Long) = tokens.value.isRefreshValid(currentTimeMillis)
        override suspend fun getAccessToken() = tokens.value.accessToken
        override suspend fun getRefreshToken() = tokens.value.refreshToken

        override suspend fun clearTokens() {
            clearCount++
            tokens.value = AuthTokens()
        }

        override suspend fun saveTokens(
            accessToken: String,
            refreshToken: String,
            expiresAtMillis: Long,
            refreshExpiresAtMillis: Long
        ) {
            tokens.value = AuthTokens(accessToken, refreshToken, expiresAtMillis, refreshExpiresAtMillis)
        }

        override suspend fun updateAccessToken(accessToken: String, expiresAtMillis: Long) {
            tokens.value = tokens.value.copy(accessToken = accessToken, expiresAtMillis = expiresAtMillis)
        }
    }

    private object UnusedUserService : UserService {
        override suspend fun getMe(): Nothing = error("Unexpected UserService.getMe")
        override suspend fun updateMe(request: UpdateUserRequest): Nothing = error("Unexpected updateMe")
    }

    private object UnusedAuthService : AuthService {
        override suspend fun requestCode(request: RequestCodeRequest): Nothing = error("Unexpected requestCode")
        override suspend fun verifyCode(request: VerifyCodeRequest): Nothing = error("Unexpected verifyCode")
        override suspend fun logout(authorization: String, request: LogoutRequest): Nothing = error("Unexpected logout")
    }
}
