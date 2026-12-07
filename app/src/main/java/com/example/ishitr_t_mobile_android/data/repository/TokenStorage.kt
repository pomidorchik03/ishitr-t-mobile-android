package com.example.ishitr_t_mobile_android.data.repository

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.IOException
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import com.example.ishitr_t_mobile_android.data.model.AuthTokens
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException

/**
 * Хранилище сессионных токенов.
 * Интерфейс вынесен, чтобы сетевой слой и тесты не зависели от Android Context/Tink.
 */
interface TokenStorage {
    val tokensFlow: Flow<AuthTokens>
    val accessTokenFlow: Flow<String?>
    val refreshTokenFlow: Flow<String?>
    val isAuthorizedFlow: Flow<Boolean>

    suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        expiresAtMillis: Long = System.currentTimeMillis() + DEFAULT_TOKEN_TTL_MILLIS,
        refreshExpiresAtMillis: Long = System.currentTimeMillis() + DEFAULT_REFRESH_TOKEN_TTL_MILLIS
    )

    suspend fun updateAccessToken(
        accessToken: String,
        expiresAtMillis: Long = System.currentTimeMillis() + DEFAULT_TOKEN_TTL_MILLIS
    )

    suspend fun hasValidSession(currentTimeMillis: Long = System.currentTimeMillis()): Boolean

    suspend fun getAccessToken(): String?

    suspend fun getRefreshToken(): String?

    suspend fun clearTokens()

    companion object {
        const val DEFAULT_TOKEN_TTL_MILLIS: Long = 15L * 60L * 1000L
        const val DEFAULT_REFRESH_TOKEN_TTL_MILLIS: Long = 30L * 24L * 60L * 60L * 1000L
    }
}

/**
 * Токены хранятся в typed DataStore, JSON-байты шифруются Tink Aead (AES256_GCM).
 * Ключевая пара держится в Android Keystore: ключ шифрования ключсета (master key)
 * не покидает устройство, сам ключсет лежит в SharedPreferences.
 * minSdk = 26 совместим с tink-android.
 */
class TinkTokenStorage(
    context: Context
) : TokenStorage {

    private val appContext = context.applicationContext

    private val dataStore: DataStore<AuthTokens> = DataStoreFactory.create(
        serializer = EncryptedAuthTokensSerializer { aead() },
        corruptionHandler = ReplaceFileCorruptionHandler(produceNewData = { AuthTokens() }),
        produceFile = { File(appContext.filesDir, TOKENS_FILE_NAME) }
    )

    override val tokensFlow: Flow<AuthTokens> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(AuthTokens())
            } else {
                throw exception
            }
        }

    override val accessTokenFlow: Flow<String?> = tokensFlow.map { it.accessToken }

    override val refreshTokenFlow: Flow<String?> = tokensFlow.map { it.refreshToken }

    override val isAuthorizedFlow: Flow<Boolean> = tokensFlow.map { it.isAuthorized }

    override suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        expiresAtMillis: Long,
        refreshExpiresAtMillis: Long
    ) {
        dataStore.updateData {
            AuthTokens(
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAtMillis = expiresAtMillis,
                refreshExpiresAtMillis = refreshExpiresAtMillis
            )
        }
    }

    override suspend fun updateAccessToken(
        accessToken: String,
        expiresAtMillis: Long
    ) {
        dataStore.updateData { it.copy(accessToken = accessToken, expiresAtMillis = expiresAtMillis) }
    }

    override suspend fun hasValidSession(currentTimeMillis: Long): Boolean {
        val tokens = tokensFlow.first()
        if (!tokens.isAuthorized) {
            return false
        }
        if (!tokens.isRefreshValid(currentTimeMillis)) {
            clearTokens()
            return false
        }
        return true
    }

    override suspend fun getAccessToken(): String? = accessTokenFlow.first()

    override suspend fun getRefreshToken(): String? = refreshTokenFlow.first()

    override suspend fun clearTokens() {
        dataStore.updateData { AuthTokens() }
    }

    @Volatile
    private var cachedAead: Aead? = null

    private fun aead(): Aead {
        cachedAead?.let { return it }
        synchronized(this) {
            cachedAead?.let { return it }
            AeadConfig.register()
            val template = KeyTemplates.get(AES256_GCM_KEY_TEMPLATE)
            fun buildManager() = AndroidKeysetManager.Builder()
                .withSharedPref(appContext, TOKEN_KEYSET_NAME, TOKEN_KEYSET_PREF_FILE)
                .withMasterKeyUri(MASTER_KEY_URI)
                .withKeyTemplate(template)
                .build()

            val hadKeyset = appContext.getSharedPreferences(TOKEN_KEYSET_PREF_FILE, Context.MODE_PRIVATE)
                .contains(TOKEN_KEYSET_NAME)
            val keysetHandle = try {
                buildManager()
            } catch (e: GeneralSecurityException) {
                if (!hadKeyset) throw e
                // После переноса prefs старый ключсет может быть недоступен на этом устройстве.
                if (!appContext.deleteSharedPreferences(TOKEN_KEYSET_PREF_FILE)) {
                    throw IOException("Не удалось удалить настройки ключсета токенов", e)
                }
                buildManager()
            }.keysetHandle
            return keysetHandle.getPrimitive(Aead::class.java).also { cachedAead = it }
        }
    }

    /**
     * Мастер-ключ Android Keystore привязан к устройству. После восстановления из старого
     * бэкапа ключсет или токены могут оказаться нечитаемыми. [CorruptionException] передаёт
     * ошибки расшифровки и разбора JSON в [ReplaceFileCorruptionHandler] для сброса сессии.
     */
    internal class EncryptedAuthTokensSerializer(
        private val aeadProvider: () -> Aead
    ) : Serializer<AuthTokens> {

        override val defaultValue: AuthTokens = AuthTokens()

        override suspend fun readFrom(input: InputStream): AuthTokens {
            val encryptedBytes = input.readBytes()
            if (encryptedBytes.isEmpty()) {
                return defaultValue
            }
            return try {
                val plaintext = aeadProvider().decrypt(encryptedBytes, null)
                json.decodeFromString(AuthTokens.serializer(), plaintext.decodeToString())
            } catch (e: GeneralSecurityException) {
                throw CorruptionException("Не удалось расшифровать токены", e)
            } catch (e: SerializationException) {
                throw CorruptionException("Некорректный JSON токенов", e)
            } catch (e: IllegalArgumentException) {
                throw CorruptionException("Некорректные данные токенов", e)
            }
        }

        override suspend fun writeTo(t: AuthTokens, output: OutputStream) {
            val plaintext = json.encodeToString(AuthTokens.serializer(), t).encodeToByteArray()
            output.write(aeadProvider().encrypt(plaintext, null))
        }
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        private const val TOKENS_FILE_NAME = "t_mobile_auth_tokens.pb"
        private const val TOKEN_KEYSET_NAME = "t_mobile_auth_token_keyset"
        private const val TOKEN_KEYSET_PREF_FILE = "t_mobile_auth_token_keyset_prefs"
        private const val MASTER_KEY_URI = "android-keystore://t_mobile_auth_token_master_key"
        private const val AES256_GCM_KEY_TEMPLATE = "AES256_GCM"
    }
}