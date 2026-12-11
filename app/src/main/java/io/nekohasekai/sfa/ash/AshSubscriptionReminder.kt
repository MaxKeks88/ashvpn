package io.nekohasekai.sfa.ash

import android.content.Context
import io.nekohasekai.sfa.Application
import java.util.concurrent.TimeUnit

/**
 * Срок подписки для напоминаний на главном экране.
 *
 * Данные берутся из [AshKeyStore] (ключ и пробный период), поэтому напоминание
 * работает без сети: сервер уточняется отдельно, через [AshSubscription].
 */
object AshSubscriptionReminder {
    private const val PREFS = "ash_subscription_reminder"
    private const val FIELD_LAST_EXPIRED_DAY = "expired_dialog_day"

    /** За сколько дней до конца начинаем напоминать. */
    private const val SOON_DAYS = 3

    data class State(
        val expiresAt: Long,
        val trial: Boolean,
        val daysLeft: Int,
        val expired: Boolean,
        val expiringSoon: Boolean,
    )

    private val prefs by lazy {
        Application.application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    /** Текущее состояние или null, если подписки ещё нет. */
    fun current(now: Long = System.currentTimeMillis()): State? {
        val keyExpiry = AshKeyStore.expiresAt()
        val trialExpiry = AshKeyStore.trialExpiresAt()
        val useTrial = trialExpiry > keyExpiry
        val expiresAt = if (useTrial) trialExpiry else keyExpiry
        if (expiresAt <= 0L) return null

        val remainingMs = expiresAt * 1000 - now
        val daysLeft =
            if (remainingMs <= 0L) {
                0
            } else {
                ((remainingMs + 86_399_999L) / 86_400_000L).toInt()
            }

        return State(
            expiresAt = expiresAt,
            trial = useTrial,
            daysLeft = daysLeft,
            expired = remainingMs <= 0L,
            expiringSoon = remainingMs > 0L && daysLeft <= SOON_DAYS,
        )
    }

    /** Диалог «подписка закончилась» — не чаще одного раза в сутки. */
    fun shouldShowExpiredDialog(now: Long = System.currentTimeMillis()): Boolean {
        val today = TimeUnit.MILLISECONDS.toDays(now)
        return prefs.getLong(FIELD_LAST_EXPIRED_DAY, -1L) != today
    }

    fun markExpiredDialogShown(now: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(FIELD_LAST_EXPIRED_DAY, TimeUnit.MILLISECONDS.toDays(now)).apply()
    }
}
