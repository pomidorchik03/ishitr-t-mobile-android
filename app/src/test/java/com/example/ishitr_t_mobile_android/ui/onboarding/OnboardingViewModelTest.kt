package com.example.ishitr_t_mobile_android.ui.onboarding

import com.example.ishitr_t_mobile_android.data.network.api.UserService
import com.example.ishitr_t_mobile_android.data.network.dto.UpdateUserRequest
import com.example.ishitr_t_mobile_android.data.repository.UserRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    // Тестам кнопки возврата и валидации имени сеть не нужна: репозиторий не вызывается.
    private val viewModel = OnboardingViewModel(
        userRepository = UserRepository(UnusedUserService)
    )

    private val state: OnboardingUiState
        get() = viewModel.uiState.value

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_hasEmptyNameAndDisabledSubmit() {
        assertEquals("Как к вам обращаться?", state.title)
        assertEquals("", state.name)
        assertFalse(state.isSubmitEnabled)
    }

    @Test
    fun shortName_keepsSubmitDisabled() {
        viewModel.onEvent(OnboardingUiEvent.OnNameChanged("И"))

        assertEquals("И", state.name)
        assertFalse(state.isSubmitEnabled)
    }

    @Test
    fun validName_enablesSubmit() {
        viewModel.onEvent(OnboardingUiEvent.OnNameChanged("Иван"))

        assertEquals("Иван", state.name)
        assertTrue(state.isSubmitEnabled)
    }

    @Test
    fun nameLongerThanLimit_isTruncated() {
        viewModel.onEvent(OnboardingUiEvent.OnNameChanged("А".repeat(100)))

        assertEquals(OnboardingUiState.MAX_NAME_LENGTH, state.name.length)
    }

    @Test
    fun backClick_doesNotChangeNameOrStartLoading() {
        viewModel.onEvent(OnboardingUiEvent.OnNameChanged("Иван"))

        viewModel.onEvent(OnboardingUiEvent.OnBackClick)

        assertEquals("Иван", state.name)
        assertFalse(state.isLoading)
        assertTrue(state.isSubmitEnabled)
    }

    private object UnusedUserService : UserService {
        override suspend fun getMe(): Nothing = error("Unexpected UserService.getMe")
        override suspend fun updateMe(request: UpdateUserRequest): Nothing = error("Unexpected updateMe")
    }
}
