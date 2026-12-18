package com.example.ishitr_t_mobile_android.di

import com.example.ishitr_t_mobile_android.data.repository.AuthRepository
import com.example.ishitr_t_mobile_android.data.repository.GroupRepository
import com.example.ishitr_t_mobile_android.data.repository.StatsRepository
import com.example.ishitr_t_mobile_android.data.repository.TinkTokenStorage
import com.example.ishitr_t_mobile_android.data.repository.TokenStorage
import com.example.ishitr_t_mobile_android.data.repository.UserRepository
import com.example.ishitr_t_mobile_android.data.repository.devicePhones
import com.example.ishitr_t_mobile_android.ui.family.FamilyGroupViewModel
import com.example.ishitr_t_mobile_android.ui.addmember.AddMemberViewModel
import com.example.ishitr_t_mobile_android.ui.memberdetails.MemberDetailsViewModel
import com.example.ishitr_t_mobile_android.ui.history.HistoryViewModel
import com.example.ishitr_t_mobile_android.ui.login.LoginViewModel
import com.example.ishitr_t_mobile_android.ui.main.MainViewModel
import com.example.ishitr_t_mobile_android.ui.navig.AppStartupViewModel
import com.example.ishitr_t_mobile_android.ui.onboarding.OnboardingViewModel
import com.example.ishitr_t_mobile_android.ui.stats.StatisticsViewModel
import com.example.ishitr_t_mobile_android.ui.stats.StatsMetricType
import com.example.ishitr_t_mobile_android.ui.verification.VerificationViewModel
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule = module {
    single<TokenStorage> { TinkTokenStorage(androidContext()) }
    single { AuthRepository(authService = get(), tokenStorage = get()) }
    single {
        val context = androidContext()
        GroupRepository(groupService = get(), readPhones = { devicePhones(context) })
    }
    single { StatsRepository(statsService = get()) }
    single { UserRepository(userService = get()) }

    viewModel {
        AppStartupViewModel(
            tokenStorage = get(),
            authRepository = get(),
            userRepository = get(),
            sessionEventBus = get(),
            groupRepository = get()
        )
    }
    viewModel { LoginViewModel(authRepository = get()) }
    viewModel { (phone: String, sessionId: String, cooldownSeconds: Int) ->
        VerificationViewModel(
            initialPhone = phone,
            initialSessionId = sessionId,
            initialCooldownSeconds = cooldownSeconds,
            authRepository = get()
        )
    }
    viewModel { OnboardingViewModel(userRepository = get()) }
    viewModel {
        MainViewModel(groupRepository = get(), nowMillis = android.os.SystemClock::elapsedRealtime)
    }
    viewModel { FamilyGroupViewModel(groupRepository = get()) }
    viewModel { (groupId: Int) -> AddMemberViewModel(groupId, get()) }
    viewModel { (groupId: Int, memberId: Int) -> MemberDetailsViewModel(groupId, memberId, get(), get()) }
    viewModel { (initialMetric: StatsMetricType) ->
        StatisticsViewModel(statsRepository = get(), groupRepository = get(), initialMetric = initialMetric)
    }
    viewModel { HistoryViewModel(statsRepository = get(), groupRepository = get()) }
}