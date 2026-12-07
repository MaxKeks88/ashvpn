package io.nekohasekai.sfa.compose.screen.home

import io.nekohasekai.sfa.utils.HTTPClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Скачивает APK обновления. Поддерживает несколько адресов (основной и резервный)
 * и проверку SHA-256, если сервер её сообщил.
 */
object AshApkDownloader {
    suspend fun download(
        urls: List<String>,
        token: String,
        destination: File,
        sha256: String? = null,
        onProgress: (Float?) -> Unit,
    ): File = withContext(Dispatchers.IO) {
        require(urls.isNotEmpty()) { "No download URLs" }
        val expected = sha256?.trim()?.removePrefix("sha256:")?.takeIf { it.isNotBlank() }
        var lastError: Exception? = null
        for (url in urls) {
            try {
                val file = downloadFrom(url, token, destination, onProgress)
                if (expected == null || expected.equals(sha256Of(file), ignoreCase = true)) {
                    onProgress(1f)
                    return@withContext file
                }
                lastError = IllegalStateException("APK checksum mismatch")
                file.delete()
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Download failed")
    }

    private fun downloadFrom(
        url: String,
        token: String,
        destination: File,
        onProgress: (Float?) -> Unit,
    ): File {
        destination.parentFile?.mkdirs()
        if (destination.exists()) destination.delete()

        val connection = openFollowingRedirects(url, token)
        val total = connection.contentLengthLong
        var read = 0L
        try {
            connection.inputStream.use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        read += count
                        onProgress(
                            if (total > 0) {
                                (read.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                            } else {
                                null
                            },
                        )
                    }
                }
            }
        } finally {
            connection.disconnect()
        }

        if (!destination.exists() || destination.length() == 0L) {
            throw IllegalStateException("Downloaded file is empty")
        }
        return destination
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") {
            (it.toInt() and 0xff).toString(16).padStart(2, '0')
        }
    }

    private fun openFollowingRedirects(url: String, token: String): HttpURLConnection {
        var current = URL(url)
        var redirects = 0
        while (true) {
            val connection = current.openConnection() as HttpURLConnection
            connection.connectTimeout = 30_000
            connection.readTimeout = 60_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", HTTPClient.userAgent)
            connection.setRequestProperty("Accept", "application/octet-stream")
            if (token.isNotBlank() && current.host.endsWith("github.com", ignoreCase = true)) {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || redirects++ >= 5) {
                    throw IllegalStateException("Download redirect failed: HTTP $code")
                }
                current = URL(current, location)
                continue
            }
            if (code !in 200..299) {
                connection.disconnect()
                throw IllegalStateException("Download failed: HTTP $code")
            }
            return connection
        }
    }
}
