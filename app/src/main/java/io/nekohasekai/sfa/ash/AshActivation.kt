package io.nekohasekai.sfa.ash

import android.content.Context

/**
 * Связывает ключ доступа с профилями: активирует ключ на сервере и
 * устанавливает профили «В России» / «За границей».
 */
object AshActivation {
    sealed interface Outcome {
        /**
         * @param activatedKey true, если ключ реально активирован (дни добавлены).
         *   Для ссылки-подписки false: она только ставит профили.
         */
        data class Success(
            val expiresAt: Long,
            val daysLeft: Int,
            val activatedKey: Boolean = false,
        ) : Outcome

        data class Failed(val message: String, val code: String = "") : Outcome
    }

    suspend fun activateWithKey(context: Context, key: String): Outcome {
        val deviceId = AshKeyStore.deviceId()
        val device = AshDevice.id(context)
        return when (val result = AshKeyApi.activate(key, deviceId, device)) {
            is AshKeyApi.Result.Failure -> Outcome.Failed(result.message, result.code)
            is AshKeyApi.Result.Ok -> {
                val info = result.info
                val token = AshProfiles.parseToken(info.subscriptionUrl)
                if (token.isNullOrBlank()) {
                    return Outcome.Failed("Сервер не выдал ссылку подписки. Напишите в поддержку.")
                }
                when (val installed = installProfiles(context, token)) {
                    is Outcome.Failed -> installed
                    is Outcome.Success -> {
                        AshKeyStore.saveKey(key)
                        AshKeyStore.saveMeta(info.expiresAt, info.status)
                        Outcome.Success(info.expiresAt, info.daysLeft, activatedKey = true)
                    }
                }
            }
        }
    }

    /** Ссылка-подписка или голый токен: ключ не нужен. */
    suspend fun connectWithLink(context: Context, input: String): Outcome {
        val token = AshProfiles.parseToken(input)
            ?: return Outcome.Failed("Ссылка выглядит неверно. Проверьте её целиком.")
        return installProfiles(context, token)
    }

    /** Пробный период: сервер выдаёт подписку на устройство (один раз). */
    suspend fun startTrial(context: Context): Outcome {
        val trialId = AshDevice.id(context)
        return when (val result = AshKeyApi.trial(trialId)) {
            is AshKeyApi.Result.Failure -> Outcome.Failed(result.message, result.code)
            is AshKeyApi.Result.Ok -> {
                val info = result.info
                val token = AshProfiles.parseToken(info.subscriptionUrl)
                if (token.isNullOrBlank()) {
                    return Outcome.Failed("Сервер не выдал ссылку подписки. Напишите в поддержку.")
                }
                when (val installed = installProfiles(context, token)) {
                    is Outcome.Failed -> installed
                    is Outcome.Success -> {
                        AshKeyStore.saveTrial(info.expiresAt, info.status)
                        Outcome.Success(info.expiresAt, info.daysLeft)
                    }
                }
            }
        }
    }

    /** Восстановить подписку устройства после переустановки приложения. */
    suspend fun restoreDevice(context: Context): Outcome {
        val device = AshDevice.id(context)
        return when (val result = AshKeyApi.deviceInfo(device)) {
            is AshKeyApi.Result.Failure -> Outcome.Failed(result.message, result.code)
            is AshKeyApi.Result.Ok -> {
                val info = result.info
                if (info.status != "active") {
                    return Outcome.Failed("Подписка неактивна.", "expired")
                }
                val token = AshProfiles.parseToken(info.subscriptionUrl)
                if (token.isNullOrBlank()) {
                    return Outcome.Failed("Сервер не выдал ссылку подписки.", "empty")
                }
                when (val installed = installProfiles(context, token)) {
                    is Outcome.Failed -> installed
                    is Outcome.Success -> {
                        if (info.trial) {
                            AshKeyStore.saveTrial(info.expiresAt, info.status)
                        } else {
                            AshKeyStore.saveMeta(info.expiresAt, info.status)
                        }
                        Outcome.Success(info.expiresAt, info.daysLeft)
                    }
                }
            }
        }
    }

    private suspend fun installProfiles(context: Context, token: String): Outcome = try {
        AshProfiles.replace(context, token)
        Outcome.Success(0L, 0)
    } catch (e: Exception) {
        android.util.Log.e("AshKeyUi", "install profiles failed", e)
        Outcome.Failed("Не удалось загрузить профиль. Проверьте интернет и повторите.")
    }
}
