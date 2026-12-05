package com.example.ishitr_t_mobile_android.data.network

import android.util.Log
import okhttp3.Interceptor
import okhttp3.Response
import retrofit2.Invocation
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Только статическое имя операции, без URL, аргументов Retrofit и текста исключений. */
internal class SafeHttpLogger(
    private val write: (String) -> Unit = { Log.d("MobileApi", it) }
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val operation = request.tag(Invocation::class.java)?.method()?.name ?: "HTTP"
        val started = System.nanoTime()
        var status = "failed"
        try {
            return chain.proceed(request).also { status = it.code.toString() }
        } catch (error: IOException) {
            status = error.javaClass.simpleName
            throw error
        } finally {
            val elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
            write("${request.method} $operation $status ${elapsed}ms")
        }
    }
}