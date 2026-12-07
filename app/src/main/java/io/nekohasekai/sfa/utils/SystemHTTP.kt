package io.nekohasekai.sfa.utils

import java.net.HttpURLConnection
import java.net.URL

/**
 * HTTP через системный TLS-стек Android.
 *
 * libbox/Go TLS на некоторых мобильных операторах блокируется по отпечатку
 * ClientHello. Системный стек ближе к браузеру и обычно проходит, поэтому
 * подписку и update.json качаем сначала им, а libbox оставляем fallback.
 */
object SystemHTTP {
    fun getString(url: String, headers: Map<String, String> = emptyMap()): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", HTTPClient.userAgent)
            for ((key, value) in headers) {
                connection.setRequestProperty(key, value)
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }
}
