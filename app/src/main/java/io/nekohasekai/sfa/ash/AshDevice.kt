package io.nekohasekai.sfa.ash

import android.content.Context
import android.provider.Settings
import java.security.MessageDigest

/**
 * Стабильный идентификатор устройства (для подписки и пробного периода).
 *
 * ANDROID_ID не меняется при переустановке приложения и очистке его данных
 * (на Android 8+ он привязан к ключу подписи и пользователю), поэтому
 * повторная установка не даёт новый пробный период и не теряет подписку.
 * Сброс к заводским настройкам или другое устройство дают новый ID.
 */
object AshDevice {
    // Соль оставлена прежней, чтобы уже выданные пробные периоды не сбросились.
    private const val SALT = "linkpath-trial-v1"

    fun id(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull().orEmpty()
        // Крайне редкий случай: ANDROID_ID недоступен — откатываемся на
        // локальный идентификатор (тогда защита от переустановки слабее).
        val source = if (androidId.isNotBlank()) androidId else AshKeyStore.deviceId()
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$SALT|${context.packageName}|$source".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
