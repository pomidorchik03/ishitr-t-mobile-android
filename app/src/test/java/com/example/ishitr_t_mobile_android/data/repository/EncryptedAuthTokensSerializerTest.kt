package com.example.ishitr_t_mobile_android.data.repository

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.core.okio.OkioSerializer
import androidx.datastore.core.okio.OkioStorage
import com.example.ishitr_t_mobile_android.data.model.AuthTokens
import com.example.ishitr_t_mobile_android.data.repository.TinkTokenStorage.EncryptedAuthTokensSerializer
import com.google.crypto.tink.Aead
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import okio.BufferedSink
import okio.BufferedSource
import okio.FileSystem
import okio.Path.Companion.toPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException

class EncryptedAuthTokensSerializerTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val badTag = AEADBadTagException("Unknown test ciphertext")
    private val aead = object : Aead {
        private val marker: Byte = 1

        override fun encrypt(plaintext: ByteArray, associatedData: ByteArray?): ByteArray =
            byteArrayOf(marker) + plaintext

        override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray?): ByteArray {
            if (ciphertext.firstOrNull() != marker) throw badTag
            return ciphertext.copyOfRange(1, ciphertext.size)
        }
    }
    private val serializer = EncryptedAuthTokensSerializer { aead }

    @Test
    fun decryptFailureIsCorruptionWithOriginalCause() {
        val error = assertThrows(CorruptionException::class.java) {
            runTest { serializer.readFrom(byteArrayOf(0).inputStream()) }
        }
        assertSame(badTag, error.cause)
    }

    @Test
    fun providerFailureIsCorruptionWithOriginalCause() {
        val failure = GeneralSecurityException("Cannot load keyset")
        val serializer = EncryptedAuthTokensSerializer { throw failure }
        val error = assertThrows(CorruptionException::class.java) {
            runTest { serializer.readFrom(byteArrayOf(1).inputStream()) }
        }
        assertSame(failure, error.cause)
    }

    @Test
    fun emptyInputReturnsDefaultWithoutRequestingAead() = runTest {
        val serializer = EncryptedAuthTokensSerializer { error("Unexpected Aead request") }
        assertEquals(AuthTokens(), serializer.readFrom(byteArrayOf().inputStream()))
    }

    @Test
    fun tokensRoundTrip() = runTest {
        val tokens = AuthTokens("access", "refresh", 123L, 456L)
        val output = ByteArrayOutputStream()
        serializer.writeTo(tokens, output)
        assertEquals(tokens, serializer.readFrom(output.toByteArray().inputStream()))
    }

    @Test
    fun invalidJsonIsCorruption() {
        val bytes = aead.encrypt("{".encodeToByteArray(), null)
        val error = assertThrows(CorruptionException::class.java) {
            runTest { serializer.readFrom(bytes.inputStream()) }
        }
        assertTrue(error.cause is SerializationException)
    }

    @Test
    fun inputIOExceptionIsPropagatedUnchanged() {
        val failure = IOException("Read failed")
        val input = object : InputStream() {
            override fun read(): Int = throw failure
        }
        val error = assertThrows(IOException::class.java) {
            runTest { serializer.readFrom(input) }
        }
        assertSame(failure, error)
    }

    @Test
    fun dataStoreReplacesUnreadableTokensOnDisk() = runTest {
        val file = temp.newFile("t_mobile_auth_tokens.pb")
        file.writeBytes(byteArrayOf(0))
        // Okio использует файловые операции JVM для замены существующего файла и на Windows.
        val streamAdapter = object : OkioSerializer<AuthTokens> {
            override val defaultValue = serializer.defaultValue
            override suspend fun readFrom(source: BufferedSource) = serializer.readFrom(source.inputStream())
            override suspend fun writeTo(t: AuthTokens, sink: BufferedSink) = serializer.writeTo(t, sink.outputStream())
        }
        val store = DataStoreFactory.create(
            storage = OkioStorage(FileSystem.SYSTEM, streamAdapter) { file.absolutePath.toPath() },
            corruptionHandler = ReplaceFileCorruptionHandler { AuthTokens() },
            scope = backgroundScope
        )

        assertEquals(AuthTokens(), store.data.first())
        assertTrue(file.length() > 0L)
        assertEquals(AuthTokens(), file.inputStream().use { serializer.readFrom(it) })
    }
}
