package io.nekohasekai.sfa.ash

import android.content.Context
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.constant.Profiles
import io.nekohasekai.sfa.database.Profile
import io.nekohasekai.sfa.database.ProfileManager
import io.nekohasekai.sfa.database.TypedProfile
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Создаёт два профиля LinkPath — «В России» и «За границей» — из токена подписки.
 * Токен берётся из ссылки вида `/sub/<token>` или `/mode/ru|world/<token>`.
 *
 * Сначала скачиваются и проверяются оба конфига, и только потом трогаются
 * старые профили: если сеть отвалилась, рабочие профили остаются на месте.
 */
object AshProfiles {
    private const val UPDATE_INTERVAL_MINUTES = 720

    private data class PreparedProfile(
        val name: String,
        val url: String,
        val content: String,
    )

    /** Достаёт токен из ссылки вида /sub/<token>, /mode/ru/<token> или голого токена. */
    fun parseToken(input: String): String? {
        val cleaned = input.trim().trim('"').trim()
        if (cleaned.isEmpty()) return null
        if (!cleaned.contains('/')) return cleaned.takeIf { it.length >= 8 }

        val path = cleaned.substringBefore('?').substringBefore('#').trimEnd('/')
        val segments = path.split('/').filter { it.isNotBlank() }
        val index = segments.indexOfLast { it == "sub" || it == "mode" }
        if (index >= 0) {
            val next = segments.getOrNull(index + 1)
            if (next != null && next != "ru" && next != "world") return next
            return segments.getOrNull(index + 2)
        }
        return segments.lastOrNull()?.takeIf { it != "sing-box" }
    }

    /** Создаёт оба профиля. Выбранным остаётся «В России». */
    suspend fun install(context: Context, token: String) = withContext(Dispatchers.IO) {
        ensureRuleSets(context)
        writeProfiles(context, downloadProfiles(token))
    }

    /** Заменяет профили LinkPath, чтобы смена ключа не плодила дубликаты. */
    suspend fun replace(context: Context, token: String) = withContext(Dispatchers.IO) {
        ensureRuleSets(context)
        val prepared = downloadProfiles(token)

        val existing = ProfileManager.list().filter {
            it.name == Profiles.RU || it.name == Profiles.WORLD
        }
        if (existing.isNotEmpty()) {
            ProfileManager.delete(existing)
        }
        writeProfiles(context, prepared)
    }

    private val RULE_FILES = listOf(
        "whitelist-ru.srs",
        "geosite-ru.srs",
        "geoip-ru.srs",
        "geosite-private.srs",
        "adblock.srs",
    )

    /**
     * Правила маршрутизации нужны профилю локально: внутри туннеля DNS ещё
     * не работает, поэтому скачивание «на старте» зависает. Забираем файлы
     * заранее, при активации ключа.
     */
    fun ensureRuleSets(context: Context) {
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(root, "rules").apply { mkdirs() }
        val base = BuildConfig.SUB_BASE.trimEnd('/')
        for (name in RULE_FILES) {
            val target = File(dir, name)
            if (target.exists() && target.length() > 0) continue
            // Правила лежат в APK: первый старт не зависит от сети.
            if (copyAsset(context, name, target)) continue
            val bytes = fetchBytes("$base/rules/$name") ?: continue
            runCatching { target.writeBytes(bytes) }
        }
    }

    private fun copyAsset(context: Context, name: String, target: File): Boolean =
        runCatching {
            context.assets.open("rules/$name").use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }.isSuccess

    private fun fetchBytes(url: String): ByteArray? = runCatching {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.requestMethod = "GET"
            if (connection.responseCode !in 200..299) {
                null
            } else {
                connection.inputStream.use { it.readBytes() }
            }
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    private suspend fun downloadProfiles(token: String): List<PreparedProfile> {
        val base = BuildConfig.SUB_BASE.trimEnd('/')
        val modes = listOf("world" to Profiles.WORLD, "ru" to Profiles.RU)

        return modes.map { (mode, name) ->
            // adblock=1 просим только новые клиенты: старые APK не знают
            // про rules/adblock.srs и с ним не запустятся.
            val query = "?adblock=1"
            val url = "$base/mode/$mode/$token$query"
            val content = LinkPathHttp.get("/mode/$mode/$token$query")
            val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()
            val aligned = ProfileEndpoint.realignHost(content, host)
            Libbox.checkConfig(aligned)
            PreparedProfile(
                name = name,
                url = url,
                content = ProfileEndpoint.pinServerAddress(aligned),
            )
        }
    }

    private suspend fun writeProfiles(
        context: Context,
        prepared: List<PreparedProfile>,
    ) {
        for (item in prepared) {
            val typed = TypedProfile().apply {
                type = TypedProfile.Type.Remote
                remoteURL = item.url
                autoUpdate = true
                autoUpdateInterval = UPDATE_INTERVAL_MINUTES
                lastUpdated = Date()
            }
            val profile = Profile(name = item.name, typed = typed).apply {
                userOrder = ProfileManager.nextOrder()
            }
            val fileId = ProfileManager.nextFileID()
            val dir = File(context.filesDir, "configs").also { it.mkdirs() }
            val file = File(dir, "$fileId.json")
            typed.path = file.path
            file.writeText(item.content)
            ProfileManager.create(profile, andSelect = true)
        }
    }
}
