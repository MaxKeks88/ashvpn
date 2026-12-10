package io.nekohasekai.sfa.ash

import android.util.Log
import java.net.Inet4Address
import java.net.InetAddress
import org.json.JSONObject

/**
 * Подставляет в профиль IPv4-адрес сервера, чтобы клиент не зависел от
 * системного DNS до поднятия туннеля.
 *
 * Cloudflare отдаёт и IPv6-адреса. На мобильных сетях IPv6-маршрут до
 * Cloudflare часто недоступен, и закреплённый IPv6-литерал приводит к
 * «Connection reset»/таймауту. Поэтому пинним только IPv4.
 */
object ProfileEndpoint {
    private const val TAG = "AshKeyUi"

    fun pinServerAddress(content: String): String = runCatching {
        val root = JSONObject(content)
        val outbounds = root.optJSONArray("outbounds") ?: return content
        var changed = false
        for (index in 0 until outbounds.length()) {
            val outbound = outbounds.optJSONObject(index) ?: continue
            if (outbound.optString("type") != "vless") continue
            val server = outbound.optString("server")
            if (server.isBlank() || isIpLiteral(server) || isIpv6Literal(server)) continue

            val address = firstIpv4(server)
            if (address == null) {
                Log.w(TAG, "pin: no IPv4 address for $server, keep domain")
                continue
            }
            outbound.put("server", address)
            Log.i(TAG, "pin: $server -> $address")
            changed = true
        }
        if (changed) root.toString() else content
    }.onFailure {
        Log.w(TAG, "pin failed: ${it.javaClass.simpleName}: ${it.message}")
    }.getOrDefault(content)

    private fun firstIpv4(host: String): String? = runCatching {
        InetAddress.getAllByName(host)
            .filterIsInstance<Inet4Address>()
            .firstOrNull()
            ?.hostAddress
    }.getOrNull()

    private val PROJECT_HOSTS = listOf(
        "linkpath.online",
        "linkpath.ru",
        "ashvpn.ru",
        "ashvpn.online",
        "2-56-125-183.sslip.io",
        "2-56-125-91.sslip.io",
    )

    /**
     * Туннель всегда должен идти на тот же хост, с которого приложение
     * скачало подписку. Если сервер отдал устаревший домен (или его
     * заблокировали), клиент выравнивает профиль под текущий `SUB_BASE`.
     * Заодно переписывается правило «свой домен → direct».
     */
    fun realignHost(content: String, host: String?): String = runCatching {
        if (host.isNullOrBlank()) return content
        val root = JSONObject(content)
        var changed = false

        val outbounds = root.optJSONArray("outbounds")
        if (outbounds != null) {
            for (index in 0 until outbounds.length()) {
                val outbound = outbounds.optJSONObject(index) ?: continue
                if (outbound.optString("type") != "vless") continue
                // Явный IP — это вход через мост (например, РФ-IP:7443).
                // Его нельзя заменять доменом подписки, иначе мост ломается;
                // SNI/Host при этом всё равно выравниваются ниже.
                val current = outbound.optString("server")
                val explicitAddress = isIpLiteral(current) || isIpv6Literal(current)
                if (!explicitAddress && current != host) {
                    outbound.put("server", host)
                    changed = true
                }
                val tls = outbound.optJSONObject("tls")
                if (tls != null && tls.optString("server_name") != host) {
                    tls.put("server_name", host)
                    changed = true
                }
                val headers = outbound.optJSONObject("transport")?.optJSONObject("headers")
                if (headers != null && headers.has("Host")) {
                    headers.put("Host", host)
                    changed = true
                }
            }
        }

        val rules = root.optJSONObject("route")?.optJSONArray("rules")
        if (rules != null) {
            for (index in 0 until rules.length()) {
                val rule = rules.optJSONObject(index) ?: continue
                val domains = rule.optJSONArray("domain") ?: continue
                var ruleChanged = false
                for (j in 0 until domains.length()) {
                    val value = domains.optString(j)
                    if (PROJECT_HOSTS.any { it.equals(value, ignoreCase = true) }) {
                        domains.put(j, host)
                        ruleChanged = true
                    }
                }
                if (ruleChanged) changed = true
            }
        }

        if (changed) {
            Log.i(TAG, "realign: tunnel host -> $host")
            root.toString()
        } else {
            content
        }
    }.onFailure {
        Log.w(TAG, "realign failed: ${it.javaClass.simpleName}: ${it.message}")
    }.getOrDefault(content)

    private fun isIpLiteral(value: String): Boolean =
        value.count { it == '.' } == 3 && value.all { it.isDigit() || it == '.' }

    private fun isIpv6Literal(value: String): Boolean = value.contains(':')
}
