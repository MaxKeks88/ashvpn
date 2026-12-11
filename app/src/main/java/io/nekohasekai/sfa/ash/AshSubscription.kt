package io.nekohasekai.sfa.ash

import android.content.Context

/**
 * Обновляет срок подписки устройства с сервера и сохраняет его локально.
 * Используется при открытии «Мой ключ» и при успешном старте VPN.
 */
object AshSubscription {
    suspend fun refresh(context: Context): Boolean {
        val device = AshDevice.id(context)
        val key = AshKeyStore.loadKey()
        val result = if (key != null) {
            AshKeyApi.status(key, AshKeyStore.deviceId(), device)
        } else {
            AshKeyApi.deviceInfo(device)
        }
        return when (result) {
            is AshKeyApi.Result.Ok -> {
                if (result.info.trial) {
                    AshKeyStore.saveTrial(result.info.expiresAt, result.info.status)
                } else {
                    AshKeyStore.saveMeta(result.info.expiresAt, result.info.status)
                }
                true
            }

            is AshKeyApi.Result.Failure -> false
        }
    }
}
