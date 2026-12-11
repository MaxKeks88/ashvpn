package io.nekohasekai.sfa.ash

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import io.nekohasekai.sfa.Application
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Хранит ключ доступа и идентификатор устройства.
 *
 * Сам ключ шифруется ключом Android Keystore (AES/GCM): в SharedPreferences
 * лежит только шифртекст, а ключ шифрования не покидает Keystore. При сбросе
 * Keystore (смена блокировки экрана, восстановление) шифртекст становится
 * нечитаемым — тогда ключ считается отсутствующим и его нужно ввести заново.
 */
object AshKeyStore {
    private const val TAG = "AshKeyStore"
    private const val PREFS = "ash_keys"
    private const val KEY_ALIAS = "ashvpn_key_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private const val FIELD_KEY = "key_cipher"
    private const val FIELD_DEVICE = "device_id"
    private const val FIELD_EXPIRES = "expires_at"
    private const val FIELD_ACTIVE_EXPIRES = "active_expires_at"
    private const val FIELD_STATUS = "status"
    private const val FIELD_CHECKED = "checked_at"
    private const val FIELD_TRIAL_EXPIRES = "trial_expires_at"
    private const val FIELD_TRIAL_STATUS = "trial_status"

    private val prefs by lazy {
        Application.application.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    /** Стабильный в рамках установки идентификатор устройства. */
    fun deviceId(): String {
        val existing = prefs.getString(FIELD_DEVICE, null)
        if (!existing.isNullOrBlank()) return existing
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString(FIELD_DEVICE, generated).apply()
        return generated
    }

    suspend fun loadKey(): String? = withContext(Dispatchers.IO) {
        val stored = prefs.getString(FIELD_KEY, null) ?: return@withContext null
        runCatching { decrypt(stored) }.getOrElse {
            Log.w(TAG, "Stored key is unreadable, dropping it")
            prefs.edit().remove(FIELD_KEY).apply()
            null
        }
    }

    suspend fun saveKey(key: String) = withContext(Dispatchers.IO) {
        prefs.edit().putString(FIELD_KEY, encrypt(key)).apply()
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        prefs.edit()
            .remove(FIELD_KEY)
            .remove(FIELD_EXPIRES)
            .remove(FIELD_ACTIVE_EXPIRES)
            .remove(FIELD_STATUS)
            .remove(FIELD_CHECKED)
            .remove(FIELD_TRIAL_EXPIRES)
            .remove(FIELD_TRIAL_STATUS)
            .apply()
    }

    suspend fun saveMeta(expiresAt: Long, status: String) = withContext(Dispatchers.IO) {
        prefs.edit()
            .putLong(FIELD_EXPIRES, expiresAt)
            .putLong(FIELD_ACTIVE_EXPIRES, expiresAt)
            .putString(FIELD_STATUS, status)
            .putLong(FIELD_CHECKED, System.currentTimeMillis())
            .remove(FIELD_TRIAL_EXPIRES)
            .remove(FIELD_TRIAL_STATUS)
            .apply()
    }

    /** Пробный период: срок и статус. Пробный период не привязан к короткому ключу. */
    suspend fun saveTrial(expiresAt: Long, status: String = "active") =
        withContext(Dispatchers.IO) {
            prefs.edit()
                .putLong(FIELD_TRIAL_EXPIRES, expiresAt)
                .putLong(FIELD_ACTIVE_EXPIRES, expiresAt)
                .putString(FIELD_TRIAL_STATUS, status)
                .putLong(FIELD_CHECKED, System.currentTimeMillis())
                .apply()
        }

    fun trialExpiresAt(): Long = prefs.getLong(FIELD_TRIAL_EXPIRES, 0L)

    fun trialStatus(): String = prefs.getString(FIELD_TRIAL_STATUS, "") ?: ""

    fun isTrial(): Boolean = trialExpiresAt() > 0L

    fun expiresAt(): Long = prefs.getLong(FIELD_EXPIRES, 0L)

    /**
     * Действующий срок подписки — тот, что сервер сообщил последним
     * (ключ или пробный период). Не смешивается со старым значением второго типа.
     */
    fun activeExpiresAt(): Long {
        val active = prefs.getLong(FIELD_ACTIVE_EXPIRES, 0L)
        if (active > 0L) return active
        return maxOf(expiresAt(), trialExpiresAt())
    }

    fun status(): String = prefs.getString(FIELD_STATUS, "") ?: ""

    fun lastCheckedAt(): Long = prefs.getLong(FIELD_CHECKED, 0L)

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val generator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            "AndroidKeyStore",
        )
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val payload = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) +
            ":" +
            Base64.encodeToString(payload, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val separator = stored.indexOf(':')
        require(separator > 0) { "malformed ciphertext" }
        val iv = Base64.decode(stored.substring(0, separator), Base64.NO_WRAP)
        val payload = Base64.decode(stored.substring(separator + 1), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(payload), Charsets.UTF_8)
    }
}
