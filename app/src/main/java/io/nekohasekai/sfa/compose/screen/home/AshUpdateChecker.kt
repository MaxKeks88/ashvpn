package io.nekohasekai.sfa.compose.screen.home

import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ktx.unwrap
import io.nekohasekai.sfa.utils.HTTPClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class AshUpdate(
    val version: String,
    val releaseUrl: String,
    val releaseNotes: String?,
)

/**
 * Проверяет последний релиз в нашем GitHub-репозитории.
 * Если репозитория или релиза ещё нет — просто возвращает null.
 */
object AshUpdateChecker {
    private const val REPOSITORY = "MaxKeks88/ashvpn"
    private const val LATEST_RELEASE_URL = "https://api.github.com/repos/$REPOSITORY/releases/latest"

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun check(): Result<AshUpdate?> = withContext(Dispatchers.IO) {
        withTimeoutOrNull(12_000) {
            runCatching { fetchLatest() }
        } ?: Result.failure(UpdateTimeoutException())
    }

    private fun fetchLatest(): AshUpdate? {
        val client = Libbox.newHTTPClient().apply { modernTLS() }
        val content =
            try {
                val request = client.newRequest()
                request.setURL(LATEST_RELEASE_URL)
                request.setHeader("Accept", "application/vnd.github+json")
                request.setUserAgent(HTTPClient.userAgent)
                if (BuildConfig.GITHUB_TOKEN.isNotBlank()) {
                    request.setHeader("Authorization", "Bearer ${BuildConfig.GITHUB_TOKEN}")
                }
                request.execute().content.unwrap
            } finally {
                client.close()
            }
        val release = json.decodeFromString<GitHubRelease>(content)
        val version = release.tagName.removePrefix("v").trim()
        if (version.isEmpty()) return null
        if (!Libbox.compareSemver(version, BuildConfig.VERSION_NAME)) return null
        return AshUpdate(
            version = version,
            releaseUrl = release.htmlUrl,
            releaseNotes = release.body,
        )
    }

    private class UpdateTimeoutException : Exception("update check timed out")

    @Serializable
    private data class GitHubRelease(
        @SerialName("tag_name") val tagName: String = "",
        @SerialName("html_url") val htmlUrl: String = "",
        val body: String? = null,
        val draft: Boolean = false,
        val prerelease: Boolean = false,
    )
}
