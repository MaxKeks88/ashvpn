package io.nekohasekai.sfa.bg

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.Application
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.database.TypedProfile
import io.nekohasekai.sfa.utils.HTTPClient
import io.nekohasekai.sfa.utils.SystemHTTP
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Date
import java.util.concurrent.TimeUnit

class UpdateProfileWork {
    private data class RefreshResult(
        val selectedUpdated: Boolean,
        val success: Boolean,
    )

    companion object {
        private const val WORK_NAME = "UpdateProfile"
        private const val TAG = "UpdateProfileWork"

        suspend fun reconfigureUpdater() {
            runCatching {
                reconfigureUpdater0()
            }.onFailure {
                Log.e(TAG, "reconfigureUpdater", it)
            }
        }

        private suspend fun reconfigureUpdater0() {
            val remoteProfiles =
                ProfileManager.list()
                    .filter { it.typed.type == TypedProfile.Type.Remote && it.typed.autoUpdate }
            if (remoteProfiles.isEmpty()) {
                WorkManager.getInstance(Application.application).cancelUniqueWork(WORK_NAME)
                return
            }

            val updateInterval = remoteProfiles.minOf { it.typed.autoUpdateInterval }.toLong()
            val nextUpdateTime =
                remoteProfiles.minOf { it.typed.lastUpdated.time + TimeUnit.MINUTES.toMillis(it.typed.autoUpdateInterval.toLong()) }
            WorkManager.getInstance(Application.application).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequest.Builder(UpdateTask::class.java, updateInterval, TimeUnit.MINUTES)
                    .setNextScheduleTimeOverride(nextUpdateTime)
                    .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.MINUTES)
                    .build(),
            )
        }

        /**
         * После обновления APK сразу подтягивает актуальные Remote-профили,
         * не дожидаясь 12-часового интервала. Нужно, чтобы изменения формата
         * подписки (DNS, IPv6, группы) применялись вместе с обновлением.
         */
        suspend fun refreshProfilesIfVersionChanged() {
            val version = BuildConfig.VERSION_CODE
            // 1.17.9: оператор может блокировать 8443, переводим старые
            // профили на стандартный 443 (на сервере он ведёт в Caddy 8443).
            val migrated = migrateRemoteUrls()
            if (Settings.lastProfileVersionCode == version && !migrated) return
            // Обновляем только выбранный профиль и не дольше 15 секунд:
            // раньше синхронный refresh всех профилей задерживал старт VPN
            // на 2-3 минуты, пока истекали сетевые таймауты.
            val result = runCatching {
                withTimeoutOrNull(15_000) {
                    refreshProfiles(force = true, onlySelected = true)
                } ?: RefreshResult(false, false)
            }.onFailure {
                Log.e(TAG, "refresh after update", it)
            }.getOrNull()
            if (result?.success == true) {
                Settings.lastProfileVersionCode = version
            }
        }

        private suspend fun migrateRemoteUrls(): Boolean {
            var changed = false
            val profiles =
                ProfileManager.list().filter { it.typed.type == TypedProfile.Type.Remote }
            for (profile in profiles) {
                val oldUrl = profile.typed.remoteURL
                val newUrl =
                    oldUrl.replace(
                        "://2-56-125-91.sslip.io:8443",
                        "://2-56-125-91.sslip.io",
                    )
                val urlChanged = newUrl != oldUrl
                if (urlChanged) {
                    profile.typed.remoteURL = newUrl
                    ProfileManager.update(profile)
                }
                val fileHasOldPort = runCatching {
                    File(profile.typed.path).readText().contains("\"server_port\": 8443")
                }.getOrDefault(false)
                if (urlChanged || fileHasOldPort) {
                    changed = true
                }
            }
            return changed
        }

        private suspend fun refreshProfiles(
            force: Boolean,
            onlySelected: Boolean = false,
        ): RefreshResult {
            val selectedProfile = Settings.selectedProfile
            val remoteProfiles =
                ProfileManager.list()
                    .filter { it.typed.type == TypedProfile.Type.Remote && it.typed.autoUpdate }
                    .filter { !onlySelected || it.id == selectedProfile }
            if (remoteProfiles.isEmpty()) return RefreshResult(false, true)

            var selectedProfileUpdated = false
            var success = true
            for (profile in remoteProfiles) {
                if (!force) {
                    val lastSeconds =
                        (System.currentTimeMillis() - profile.typed.lastUpdated.time) / 1000L
                    if (lastSeconds < profile.typed.autoUpdateInterval * 60) {
                        continue
                    }
                }
                try {
                    val content = runCatching {
                        SystemHTTP.getString(profile.typed.remoteURL)
                    }.getOrElse {
                        HTTPClient().use { client -> client.getString(profile.typed.remoteURL) }
                    }
                    Libbox.checkConfig(content)
                    val file = File(profile.typed.path)
                    if (file.readText() != content) {
                        file.writeText(content)
                        if (profile.id == selectedProfile) {
                            selectedProfileUpdated = true
                        }
                    }
                    profile.typed.lastUpdated = Date()
                    ProfileManager.update(profile)
                } catch (e: Exception) {
                    Log.e(TAG, "update profile ${profile.name}", e)
                    success = false
                }
            }
            return RefreshResult(selectedProfileUpdated, success)
        }
    }

    class UpdateTask(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result {
            val result = runCatching {
                refreshProfiles(force = false)
            }.getOrElse {
                Log.e(TAG, "update profiles", it)
                return Result.retry()
            }
            if (result.selectedUpdated) {
                runCatching {
                    Libbox.newStandaloneCommandClient().serviceReload()
                }
            }
            return if (result.success) {
                Result.success()
            } else {
                Result.retry()
            }
        }
    }
}
