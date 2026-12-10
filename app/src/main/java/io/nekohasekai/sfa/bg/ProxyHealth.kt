package io.nekohasekai.sfa.bg

import android.util.Base64
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL

data class HealthProxy(
    val port: Int,
    val username: String,
    val password: String,
)

/**
 * Проверка реального трафика через локальный mixed-inbound sing-box.
 *
 * urlTest из libbox может вернуть OK, когда данные через мёртвое
 * TLS/WS-соединение уже не идут. Обычный HTTP-запрос через health-in
 * идёт тем же маршрутом, что и трафик приложений, и ограничен сетевыми
 * таймаутами.
 */
object ProxyHealth {
    fun parse(profileContent: String): HealthProxy? = runCatching {
        val inbounds = JSONObject(profileContent).optJSONArray("inbounds") ?: return null
        for (i in 0 until inbounds.length()) {
            val inbound = inbounds.getJSONObject(i)
            if (inbound.optString("tag") == "health-in") {
                // Новый формат sing-box: users[0], старый — поля верхнего уровня.
                val user = inbound.optJSONArray("users")?.optJSONObject(0)
                return HealthProxy(
                    port = inbound.optInt("listen_port", 2080),
                    username = user?.optString("username")
                        ?: inbound.optString("username"),
                    password = user?.optString("password")
                        ?: inbound.optString("password"),
                )
            }
        }
        null
    }.getOrNull()

    fun isHealthy(proxy: HealthProxy): Boolean = runCatching {
        val url = URL("https://www.gstatic.com/generate_204")
        val connection =
            url.openConnection(
                Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", proxy.port)),
            ) as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.instanceFollowRedirects = false
            if (proxy.username.isNotEmpty()) {
                val credentials = "${proxy.username}:${proxy.password}"
                val encoded =
                    Base64.encodeToString(
                        credentials.toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP,
                    )
                connection.setRequestProperty("Proxy-Authorization", "Basic $encoded")
            }
            connection.requestMethod = "GET"
            val code = connection.responseCode
            android.util.Log.d(
                "AshKeyUi",
                "health check port=${proxy.port} user=${proxy.username.length} code=$code",
            )
            code == 204
        } finally {
            connection.disconnect()
        }
    }.getOrElse { error ->
        android.util.Log.e("AshKeyUi", "health check failed: ${error.javaClass.simpleName}: ${error.message}")
        false
    }
}
