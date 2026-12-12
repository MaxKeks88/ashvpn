package io.nekohasekai.sfa.ash

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Клиент серверного API ключей (`/key/...`) через [LinkPathHttp]. */
object AshKeyApi {
    private const val BASE_PATH = "/key"

    data class KeyInfo(
        val status: String,
        val expiresAt: Long,
        val daysLeft: Int,
        val subscriptionUrl: String,
        val usedTraffic: Long,
        val trial: Boolean = false,
        val addedDays: Int = 0,
        val bonusAvailable: Boolean = false,
        val bonusDays: Int = 0,
        val bonusUrl: String = "",
    )

    /** Настройки пробного периода с сервера. */
    data class TrialConfig(val enabled: Boolean, val days: Int)

    sealed interface Result {
        data class Ok(val info: KeyInfo) : Result

        data class Failure(val code: String, val message: String) : Result
    }

    suspend fun activate(
        key: String,
        deviceId: String,
        device: String? = null,
    ): Result = call("/activate", key, deviceId, device)

    suspend fun status(
        key: String,
        deviceId: String,
        device: String? = null,
    ): Result = call("/status", key, deviceId, device)

    suspend fun unbind(key: String, deviceId: String): Result =
        call("/unbind", key, deviceId, null)

    suspend fun trial(deviceId: String): Result =
        call("/trial", null, deviceId, null)

    /** Подписка, привязанная к устройству (восстановление после переустановки). */
    suspend fun deviceInfo(device: String): Result =
        call("/device", null, null, device)

    suspend fun trialConfig(): TrialConfig? = withContext(Dispatchers.IO) {
        val text = runCatching { LinkPathHttp.get("$BASE_PATH/health") }.getOrNull()
            ?: return@withContext null
        val json = runCatching { JSONObject(text) }.getOrNull()
            ?: return@withContext null
        TrialConfig(
            enabled = json.optBoolean("trial_enabled", false),
            days = json.optInt("trial_days", 0),
        )
    }

    private suspend fun call(
        path: String,
        key: String?,
        deviceId: String?,
        device: String?,
    ): Result = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            if (deviceId != null) put("device_id", deviceId)
            if (device != null) put("device", device)
            if (key != null) put("key", key)
        }.toString()
        val text = try {
            LinkPathHttp.post("$BASE_PATH$path", payload)
        } catch (e: Exception) {
            return@withContext Result.Failure(
                "network",
                "Нет связи с сервером ключей. Проверьте интернет и попробуйте ещё раз.",
            )
        }
        parse(text)
    }

    private fun parse(text: String): Result {
        val json = runCatching { JSONObject(text) }.getOrNull()
        if (json?.optBoolean("ok") == true) {
            return Result.Ok(
                KeyInfo(
                    status = json.optString("status", "active"),
                    expiresAt = json.optLong("expires_at", 0L),
                    daysLeft = json.optInt("days_left", 0),
                    subscriptionUrl = json.optString("subscription_url", ""),
                    usedTraffic = json.optLong("used_traffic", 0L),
                    trial = json.optBoolean("trial", false),
                    addedDays = json.optInt("added_days", 0),
                    bonusAvailable = json.optBoolean("bonus_available", false),
                    bonusDays = json.optInt("bonus_days", 0),
                    bonusUrl = json.optString("bonus_url", ""),
                ),
            )
        }
        val errorCode = json?.optString("error").orEmpty().ifEmpty { "http_error" }
        val message = json?.optString("message").orEmpty()
            .ifEmpty { "Сервер ключей вернул ошибку. Попробуйте ещё раз." }
        return Result.Failure(errorCode, message)
    }
}
