package com.example.ishitr_t_mobile_android.di

import com.example.ishitr_t_mobile_android.BuildConfig
import com.example.ishitr_t_mobile_android.data.network.AuthInterceptor
import com.example.ishitr_t_mobile_android.data.network.MockApiInterceptor
import com.example.ishitr_t_mobile_android.data.network.SessionEventBus
import com.example.ishitr_t_mobile_android.data.network.TokenAuthenticator
import com.example.ishitr_t_mobile_android.data.network.api.AuthService
import com.example.ishitr_t_mobile_android.data.network.api.GroupService
import com.example.ishitr_t_mobile_android.data.network.api.StatsService
import com.example.ishitr_t_mobile_android.data.network.api.TokenRefreshService
import com.example.ishitr_t_mobile_android.data.network.api.UserService
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import org.koin.core.qualifier.named
import org.koin.dsl.module
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

val networkModule = module {

    single {
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
    }

    single { SessionEventBus() }

    single { AuthInterceptor(tokenStorage = get()) }

    // Клиент для /refresh: без AuthInterceptor и TokenAuthenticator — иначе циклическая зависимость.
    single(named(REFRESH_CLIENT)) {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BODY
                        }
                    )
                }
            }
            .build()
    }

    single(named(REFRESH_RETROFIT)) {
        val contentType = "application/json".toMediaType()
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(get(named(REFRESH_CLIENT)))
            .addConverterFactory(get<Json>().asConverterFactory(contentType))
            .build()
    }

    single<TokenRefreshService> {
        get<Retrofit>(named(REFRESH_RETROFIT)).create(TokenRefreshService::class.java)
    }

    single {
        TokenAuthenticator(
            tokenStorage = get(),
            tokenRefreshService = get(),
            sessionEventBus = get()
        )
    }

    single {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor(get<AuthInterceptor>())
            .authenticator(get<TokenAuthenticator>())
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(
                        HttpLoggingInterceptor().apply {
                            level = HttpLoggingInterceptor.Level.BODY
                        }
                    )
                }
                if (BuildConfig.USE_MOCK_API) {
                    addInterceptor(MockApiInterceptor())
                }
            }
            .build()
    }

    single {
        val contentType = "application/json".toMediaType()
        Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(get())
            .addConverterFactory(get<Json>().asConverterFactory(contentType))
            .build()
    }

    single<AuthService> { get<Retrofit>().create(AuthService::class.java) }
    single<GroupService> { get<Retrofit>().create(GroupService::class.java) }
    single<StatsService> { get<Retrofit>().create(StatsService::class.java) }
    single<UserService> { get<Retrofit>().create(UserService::class.java) }
}

private const val REFRESH_CLIENT = "refreshOkHttpClient"
private const val REFRESH_RETROFIT = "refreshRetrofit"
