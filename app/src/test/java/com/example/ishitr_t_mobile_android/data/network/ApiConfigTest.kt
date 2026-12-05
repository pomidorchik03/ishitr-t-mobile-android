package com.example.ishitr_t_mobile_android.data.network

import com.example.ishitr_t_mobile_android.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.net.URI

/**
 * Проверяет конфигурацию сетевого стенда из app/build.gradle.kts:
 * - API_BASE_URL обязан быть абсолютным http/https-URL с завершающим "/" (требование Retrofit);
 * - USE_MOCK_API должен быть выключен, чтобы запросы уходили на реальный стенд.
 */
class ApiConfigTest {

    @Test
    fun apiBaseUrl_isAbsoluteHttpsWithTrailingSlash() {
        val raw = BuildConfig.API_BASE_URL
        val uri = URI(raw)

        assertTrue(
            "API_BASE_URL должен содержать схему http/https, сейчас: '$raw'",
            uri.scheme == "http" || uri.scheme == "https"
        )
        assertTrue(
            "API_BASE_URL должен содержать хост/IP стенда, сейчас: '$raw'",
            !uri.host.isNullOrBlank()
        )
        assertTrue(
            "API_BASE_URL должен заканчиваться на '/', иначе Retrofit не соберёт относительные пути: '$raw'",
            raw.endsWith("/")
        )
    }

    @Test
    fun retrofit_acceptsBaseUrlAndResolvesRelativeEndpoints() {
        val json = Json { ignoreUnknownKeys = true }
        val retrofit = Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

        // Относительный путь как в AuthService (api/v1/auth/request-code)
        val endpoint = requireNotNull(retrofit.baseUrl().resolve("api/v1/auth/request-code"))
        assertTrue(
            "Склеенный URL должен остаться http/https: $endpoint",
            endpoint.scheme == "http" || endpoint.scheme == "https"
        )
        assertTrue(
            "Склеенный URL должен содержать путь эндпоинта: $endpoint",
            endpoint.encodedPath.endsWith("/api/v1/auth/request-code")
        )
    }

    @Test
    fun useMockApi_isDisabledForRealStand() {
        assertFalse(
            "USE_MOCK_API должен быть false: иначе MockApiInterceptor перехватит запросы и стенд не будет задействован",
            BuildConfig.USE_MOCK_API
        )
    }
}
