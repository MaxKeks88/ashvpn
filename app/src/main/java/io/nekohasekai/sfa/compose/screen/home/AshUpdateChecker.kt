package io.nekohasekai.sfa.compose.screen.home

import android.os.Build
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ktx.unwrap
import io.nekohasekai.sfa.utils.HTTPClient
import io.nekohasekai.sfa.utils.SystemHTTP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class AshUpdate(
    val version: String,
    val releaseUrl: String,
    val releaseNotes: String?,
    val downloadUrls: List<String>,
    val assetName: String?,
    val sha256: String? = null,
)

/**
 * Проверяет обновления сразу в двух местах:
 * 1) наш сервер (update.json) — доступен там, где работает VPN;
 * 2) GitHub Releases — резервный источник.
 *
 * Если один источник недоступен, используется второй. Если оба ответили,
 * выбирается версия новее.
 */
object AshUpdateChecker {
    private const val REPOSITORY = "MaxKeks88/linkpath"
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPOSITORY/releases/latest"
    private val SERVER_UPDATE_URL = "${BuildConfig.SUB_BASE}/update.json"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(): Result<AshUpdate?> = withContext(Dispatchers.IO) {
        withTimeoutOrNull(15_000) {
            val outcomes =
                coroutineScope {
                    listOf(
                        async { runCatching { fetchFromServer() } },
                        async { runCatching { fetchFromGitHub() } },
                    ).awaitAll()
                }
            val updates = outcomes.mapNotNull { it.getOrNull() }
            when {
                updates.isNotEmpty() -> Result.success(pickNewest(updates))
                // Источник ответил, но новой версии нет — значит, обновлений нет.
                outcomes.any { it.isSuccess } -> Result.success(null)
                else ->
                    Result.failure(
                        outcomes.firstNotNullOfOrNull { it.exceptionOrNull() }
                            ?: UpdateUnavailableException(),
                    )
            }
        } ?: Result.failure(UpdateTimeoutException())
    }

    private fun pickNewest(updates: List<AshUpdate>): AshUpdate {
        var best = updates.first()
        for (candidate in updates.drop(1)) {
            if (Libbox.compareSemver(candidate.version, best.version)) {
                best = candidate
            }
        }
        return best
    }

    private fun fetchFromServer(): AshUpdate? {
        val content = httpGet(SERVER_UPDATE_URL)
        val info = json.decodeFromString<ServerUpdate>(content)
        val version = info.version.removePrefix("v").trim()
        if (version.isEmpty()) return null
        if (!Libbox.compareSemver(version, BuildConfig.VERSION_NAME)) return null
        return AshUpdate(
            version = version,
            releaseUrl = info.releaseUrl.ifBlank { BuildConfig.SUB_BASE },
            releaseNotes = info.notes,
            downloadUrls =
            listOfNotNull(
                info.apkUrl.takeIf { it.isNotBlank() },
                // Если зеркало не ответит, пробуем тот же файл в GitHub Releases.
                "https://github.com/$REPOSITORY/releases/download/v$version/LinkPath-$version-universal.apk",
            ),
            assetName = "server",
            sha256 = info.sha256?.takeIf { it.isNotBlank() },
        )
    }

    private fun fetchFromGitHub(): AshUpdate? {
        val content = httpGet(LATEST_RELEASE_URL, github = true)
        val release = json.decodeFromString<GitHubRelease>(content)
        val version = release.tagName.removePrefix("v").trim()
        if (version.isEmpty()) return null
        if (!Libbox.compareSemver(version, BuildConfig.VERSION_NAME)) return null
        val asset = selectApk(release.assets)
        return AshUpdate(
            version = version,
            releaseUrl = release.htmlUrl,
            releaseNotes = release.body,
            downloadUrls =
            listOfNotNull(
                asset?.apiUrl?.takeIf { it.isNotBlank() } ?: asset?.browserDownloadUrl,
                // Если GitHub-ассет не скачается, пробуем зеркало на нашем сервере.
                "${BuildConfig.SUB_BASE}/apk/LinkPath-$version-universal.apk",
            ),
            assetName = asset?.name,
            sha256 = null,
        )
    }

    private fun httpGet(url: String, github: Boolean = false): String {
        val headers = buildMap {
            put("Accept", if (github) "application/vnd.github+json" else "application/json")
            if (github && BuildConfig.GITHUB_TOKEN.isNotBlank()) {
                put("Authorization", "Bearer ${BuildConfig.GITHUB_TOKEN}")
            }
        }
        runCatching {
            return SystemHTTP.getString(url, headers)
        }

        val client = Libbox.newHTTPClient().apply { modernTLS() }
        return try {
            val request = client.newRequest()
            request.setURL(url)
            request.setHeader("Accept", if (github) "application/vnd.github+json" else "application/json")
            request.setUserAgent(HTTPClient.userAgent)
            if (github && BuildConfig.GITHUB_TOKEN.isNotBlank()) {
                request.setHeader("Authorization", "Bearer ${BuildConfig.GITHUB_TOKEN}")
            }
            request.execute().content.unwrap
        } finally {
            client.close()
        }
    }

    private fun selectApk(assets: List<GitHubAsset>): GitHubAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null
        val abis = Build.SUPPORTED_ABIS
        return apks.firstOrNull { it.name.contains("universal", ignoreCase = true) }
            ?: apks.firstOrNull { asset -> abis.any { asset.name.contains(it, ignoreCase = true) } }
            ?: apks.firstOrNull()
    }

    private class UpdateTimeoutException : Exception("update check timed out")

    private class UpdateUnavailableException : Exception("update check unavailable")

    @Serializable
    private data class ServerUpdate(
        val version: String = "",
        @SerialName("release_url") val releaseUrl: String = "",
        val notes: String? = null,
        @SerialName("apk_url") val apkUrl: String = "",
        val sha256: String? = null,
    )

    @Serializable
    private data class GitHubRelease(
        @SerialName("tag_name") val tagName: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<GitHubAsset> = emptyList(),
    )

    @Serializable
    private data class GitHubAsset(
        val name: String = "",
        @SerialName("url") val apiUrl: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = "",
        val size: Long = 0,
    )
}
