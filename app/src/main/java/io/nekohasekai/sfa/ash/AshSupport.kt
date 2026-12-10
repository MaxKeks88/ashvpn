package io.nekohasekai.sfa.ash

import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Отправка отчётов о проблеме на Cloudflare Worker, который пересылает их
 * в Telegram. Не зависит от VPN-сервера: работает, даже когда он недоступен.
 */
object AshSupport {
    private const val ENDPOINT = "https://ashvpn-support.maxkeks88.workers.dev/report"
    private const val REPORT_KEY = "hGfQpa5GnB1-SRQDI4Fh1bVQlymO9Vp7"
    private const val TIMEOUT_MS = 20_000

    suspend fun send(payload: String): Boolean = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = URL(ENDPOINT).openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("X-Report-Key", REPORT_KEY)
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use {
                it.write(payload)
            }
            connection.responseCode in 200..299
        } catch (e: Exception) {
            false
        } finally {
            connection?.disconnect()
        }
    }
}
