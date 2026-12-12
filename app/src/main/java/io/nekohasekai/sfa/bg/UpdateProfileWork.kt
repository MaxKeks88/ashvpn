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
import io.nekohasekai.sfa.ash.LinkPathHttp
import io.nekohasekai.sfa.ash.ProfileEndpoint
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

        /**
         * Путь для надёжного клиента LinkPathHttp, если URL ведёт на наш
         * /mode/… На мобильных сетях linkpath.ru через Cloudflare часто
         * не открывается, а РФ-мост работает.
         */
        private fun ashPath(url: String): String? {
            val uri = android.net.Uri.parse(url)
            val path = uri.encodedPath ?: return null
            if (!path.startsWith("/mode/")) return null
            val query = uri.encodedQuery
            return if (query.isNullOrEmpty()) path else "$path?$query"
        }

        private suspend fun fetchProfile(url: String): String {
            val ash = ashPath(url)
            if (ash != null) {
                return runCatching {
                    withTimeoutOrNull(20_000) {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            LinkPathHttp.get(ash)
                        }
                    } ?: throw java.io.IOException("timeout")
                }.getOrElse {
                    Log.w(TAG, "ash fetch failed: ${it.javaClass.simpleName}")
                    SystemHTTP.getString(url)
                }
            }
            return runCatching { SystemHTTP.getString(url) }.getOrElse {
                HTTPClient().use { client -> client.getString(url) }
            }
        }

        /**
         * Перед запуском службы: миграция адресов и загрузка профиля только через
         * SystemHTTP. libbox-клиент не используем — на мобильной сети он может
         * зависнуть на неограниченный таймаут, и служба не стартует.
         */
        suspend fun prepareSelectedProfile() {
            runCatching { migrateRemoteUrls() }
            val profile = ProfileManager.get(Settings.selectedProfile) ?: return
            if (profile.typed.type != TypedProfile.Type.Remote) return
            val url = profile.typed.remoteURL
            if (url.isBlank()) return
            val content = runCatching {
                withTimeoutOrNull(22_000) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        fetchProfile(url)
                    }
                }
            }.onFailure {
                Log.w(TAG, "prepare fetch failed: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrNull()
            if (content.isNullOrBlank()) {
                Log.w(TAG, "prepare: no profile from ${android.net.Uri.parse(url).host}, use cached")
                return
            }
            val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
            val aligned = ProfileEndpoint.realignHost(content, host)
            val pinned = ProfileEndpoint.pinServerAddress(aligned)
            runCatching { Libbox.checkConfig(pinned) }.onFailure {
                Log.w(TAG, "prepared profile invalid: ${it.javaClass.simpleName}: ${it.message}")
            }.getOrNull() ?: return
            runCatching {
                File(profile.typed.path).writeText(pinned)
                profile.typed.lastUpdated = Date()
                ProfileManager.update(profile)
            }
        }

        private suspend fun migrateRemoteUrls(): Boolean {
            var changed = false
            val base = BuildConfig.SUB_BASE.trimEnd('/')
            val profiles =
                ProfileManager.list().filter { it.typed.type == TypedProfile.Type.Remote }
            for (profile in profiles) {
                val oldUrl = profile.typed.remoteURL
                val path = oldUrl.substringAfter("/mode/", "")
                if (path.isEmpty()) continue
                var newUrl = "$base/mode/$path"
                // 1.18.64: блок-лист рекламы появился в новых APK. Старые
                // профили получают параметр при обновлении приложения,
                // иначе конфиг ссылается на отсутствующий rules/adblock.srs.
                if (!newUrl.contains("adblock=")) {
                    newUrl += if (newUrl.contains('?')) "&adblock=1" else "?adblock=1"
                }
                if (newUrl != oldUrl) {
                    profile.typed.remoteURL = newUrl
                    ProfileManager.update(profile)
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
                    val url = profile.typed.remoteURL
                    val content = fetchProfile(url)
                    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
                    val prepared = ProfileEndpoint.pinServerAddress(
                        ProfileEndpoint.realignHost(content, host),
                    )
                    Libbox.checkConfig(prepared)
                    val file = File(profile.typed.path)
                    if (file.readText() != prepared) {
                        file.writeText(prepared)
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
