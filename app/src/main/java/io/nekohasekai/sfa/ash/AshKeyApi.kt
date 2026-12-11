package io.nekohasekai.sfa.ash

import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Клиент серверного API активации ключей (Caddy → 127.0.0.1:9010). */
object AshKeyApi {
    // 10.12.2026: linkpath.online блокируется на мобильных по SNI, рабочий
    // домен — linkpath.ru (тот же сервер и Cloudflare), порт 443.
    private const val BASE_URL = "https://linkpath.ru/key"
    private const val TIMEOUT_MS = 15_000

    data class KeyInfo(
        val status: String,
        val expiresAt: Long,
        val daysLeft: Int,
        val subscriptionUrl: String,
        val usedTraffic: Long,
        val trial: Boolean = false,
    )

    /** Настройки пробного периода с сервера. */
    data class TrialConfig(val enabled: Boolean, val days: Int)

    sealed interface Result {
        data class Ok(val info: KeyInfo) : Result

        data class Failure(val code: String, val message: String) : Result
    }

    suspend fun activate(key: String, deviceId: String): Result =
        call("/activate", key, deviceId)

    suspend fun status(key: String, deviceId: String): Result =
        call("/status", key, deviceId)

    suspend fun unbind(key: String, deviceId: String): Result =
        call("/unbind", key, deviceId)

    suspend fun trial(deviceId: String): Result =
        call("/trial", null, deviceId)

    suspend fun trialConfig(): TrialConfig? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = URL("$BASE_URL/health").openConnection() as HttpURLConnection
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(text)
            TrialConfig(
                enabled = json.optBoolean("trial_enabled", false),
                days = json.optInt("trial_days", 0),
            )
        } catch (e: Exception) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private suspend fun call(
        path: String,
        key: String?,
        deviceId: String,
    ): Result = withContext(Dispatchers.IO) {
        val payloadObject = JSONObject().put("device_id", deviceId)
        if (key != null) payloadObject.put("key", key)
        val payload = payloadObject.toString()
        var connection: HttpURLConnection? = null
        try {
            connection = URL(BASE_URL + path).openConnection() as HttpURLConnection
            connection.requestMethod = "POST"
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("Accept", "application/json")
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull()

            if (code in 200..299 && json?.optBoolean("ok") == true) {
                Result.Ok(
                    KeyInfo(
                        status = json.optString("status", "active"),
                        expiresAt = json.optLong("expires_at", 0L),
                        daysLeft = json.optInt("days_left", 0),
                        subscriptionUrl = json.optString("subscription_url", ""),
                        usedTraffic = json.optLong("used_traffic", 0L),
                        trial = json.optBoolean("trial", false),
                    ),
                )
            } else {
                val errorCode = json?.optString("error").orEmpty().ifEmpty { "http_$code" }
                val message = json?.optString("message").orEmpty()
                    .ifEmpty { "Сервер ключей вернул ошибку (HTTP $code)." }
                Result.Failure(errorCode, message)
            }
        } catch (e: Exception) {
            Result.Failure(
                "network",
                "Нет связи с сервером ключей. Проверьте интернет и попробуйте ещё раз.",
            )
        } finally {
            connection?.disconnect()
        }
    }
}
