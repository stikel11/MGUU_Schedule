package com.mguuschedule.util

import android.content.Context
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import okhttp3.Cache
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLHandshakeException
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import kotlin.coroutines.coroutineContext

object NetworkClient {
    const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 9 Pro) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

    private const val CACHE_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB

    @Volatile
    private var standardClient: OkHttpClient = buildBaseClient(cache = null)

    @Volatile
    private var initialized = false

    private val mguuTlsFallbackClient: OkHttpClient by lazy {
        val trustAllCerts = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            }
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAllCerts, SecureRandom())
        }
        val trustManager = trustAllCerts[0] as X509TrustManager
        standardClient.newBuilder()
            .sslSocketFactory(sslContext.socketFactory, trustManager)
            .hostnameVerifier(HttpsURLConnection.getDefaultHostnameVerifier())
            .addNetworkInterceptor { chain ->
                val reqHost = chain.request().url.host
                if (!isMguuHost(reqHost)) {
                    throw SSLHandshakeException("TLS fallback запрещён для хоста: $reqHost")
                }
                chain.proceed(chain.request())
            }
            .build()
    }

    private fun buildBaseClient(cache: Cache?): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .apply {
                if (cache != null) {
                    cache(cache)
                }
            }
            .build()
    }

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            val cacheDir = File(context.applicationContext.cacheDir, "http_cache")
            val cache = runCatching { Cache(cacheDir, CACHE_SIZE_BYTES) }.getOrNull()
            standardClient = buildBaseClient(cache)
            initialized = true
        }
    }

    private fun isMguuHost(host: String?): Boolean {
        if (host.isNullOrBlank()) return false
        val lower = host.lowercase()
        return lower == "mguu.ru" || lower.endsWith(".mguu.ru") || lower == "lk-upm.ru" || lower.endsWith(".lk-upm.ru")
    }

    private fun clientForTimeout(base: OkHttpClient, timeoutMs: Int): OkHttpClient {
        val ms = timeoutMs.coerceAtLeast(1_000).toLong()
        return base.newBuilder()
            .connectTimeout(ms, TimeUnit.MILLISECONDS)
            .readTimeout(ms, TimeUnit.MILLISECONDS)
            .writeTimeout(ms, TimeUnit.MILLISECONDS)
            .callTimeout(ms + 5_000L, TimeUnit.MILLISECONDS)
            .build()
    }

    private fun buildRequest(
        url: String,
        headers: Map<String, String>,
        formParams: Map<String, String>? = null
    ): Request {
        val builder = Request.Builder().url(url)
        if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
            builder.header("User-Agent", DEFAULT_USER_AGENT)
        }
        headers.forEach { (k, v) -> builder.header(k, v) }
        if (formParams != null) {
            val formBody = FormBody.Builder().apply {
                formParams.forEach { (k, v) -> add(k, v) }
            }.build()
            builder.post(formBody)
        }
        return builder.build()
    }

    private fun executeWithMguuTlsFallback(
        url: String,
        request: Request,
        timeoutMs: Int,
        allowErrorBody: Boolean
    ): String {
        val start = System.currentTimeMillis()
        val host = runCatching { URI(url).host }.getOrNull()
        val primaryClient = clientForTimeout(standardClient, timeoutMs)

        val response: Response = try {
            primaryClient.newCall(request).execute()
        } catch (e: SSLHandshakeException) {
            if (!isMguuHost(host)) throw e
            AppLogger.w("NET", "TLS handshake fallback для доверенного хоста $host")
            val fallbackClient = clientForTimeout(mguuTlsFallbackClient, timeoutMs)
            fallbackClient.newCall(request).execute()
        }

        response.use { res ->
            val body = res.body?.string().orEmpty()
            val duration = System.currentTimeMillis() - start
            AppLogger.d("API_RES", "${request.method} ${res.code} $url -> ${duration}мс (${body.length} симв.)")
            if (!res.isSuccessful && !allowErrorBody) {
                throw IOException("HTTP ${res.code}: ${res.message}")
            }
            return body
        }
    }

    fun getString(
        url: String,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 12_000,
        allowErrorBody: Boolean = false
    ): String {
        val request = buildRequest(url = url, headers = headers)
        return executeWithMguuTlsFallback(
            url = url,
            request = request,
            timeoutMs = timeoutMs,
            allowErrorBody = allowErrorBody
        )
    }

    fun postForm(
        url: String,
        formParams: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
        timeoutMs: Int = 15_000,
        allowErrorBody: Boolean = true
    ): String {
        val request = buildRequest(url = url, headers = headers, formParams = formParams)
        return executeWithMguuTlsFallback(
            url = url,
            request = request,
            timeoutMs = timeoutMs,
            allowErrorBody = allowErrorBody
        )
    }

    suspend fun downloadToFile(
        url: String,
        targetFile: File,
        onProgress: suspend (Int) -> Unit
    ) {
        val downloadClient = standardClient.newBuilder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(5, TimeUnit.MINUTES)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", DEFAULT_USER_AGENT)
            .build()

        if (targetFile.exists()) targetFile.delete()
        targetFile.parentFile?.mkdirs()

        downloadClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message}")
            }
            val body = response.body ?: throw IOException("Пустой ответ сервера")
            val contentLength = body.contentLength()
            var lastProgress = 0

            body.byteStream().use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var total = 0L
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        coroutineContext.ensureActive()
                        output.write(buffer, 0, read)
                        total += read
                        if (contentLength > 0L) {
                            val progress = ((total * 100L) / contentLength).toInt().coerceIn(0, 100)
                            if (progress > lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                    output.flush()
                }
            }
        }
    }
}
