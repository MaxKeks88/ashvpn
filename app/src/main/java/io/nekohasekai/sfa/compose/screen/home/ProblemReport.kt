package io.nekohasekai.sfa.compose.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.telephony.TelephonyManager
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.nekohasekai.libbox.LogEntry
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.bg.ServiceNotification
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.utils.CommandClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

private const val BOT_USERNAME = "ashvpn_support_bot"
private const val MAX_REPORT_CHARS = 3600
private const val MAX_LOG_LINES = 250

@Composable
fun ProblemReportDialog(
    status: Status,
    profileName: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var report by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        report = collectProblemReport(context, status, profileName)
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Сообщить о проблеме") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Проверьте лог. По кнопке откроется бот @$BOT_USERNAME " +
                        "с готовым сообщением — останется нажать «Отправить».",
                    fontSize = 13.sp,
                )
                if (loading) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Text("Собираю логи…", fontSize = 13.sp)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .background(
                                MaterialTheme.colorScheme.surfaceVariant,
                                RoundedCornerShape(8.dp),
                            )
                            .padding(8.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        SelectionContainer {
                            Text(
                                report.orEmpty(),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 13.sp,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !loading && !report.isNullOrBlank(),
                onClick = {
                    if (openReportInTelegram(context, report.orEmpty())) {
                        onDismiss()
                    } else {
                        copyReport(context, report.orEmpty())
                        Toast.makeText(
                            context,
                            "Не удалось открыть Telegram. Лог скопирован.",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                },
            ) {
                Text("Отправить в Telegram")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    enabled = !loading && !report.isNullOrEmpty(),
                    onClick = {
                        copyReport(context, report.orEmpty())
                        Toast.makeText(context, "Лог скопирован", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text("Копировать")
                }
                TextButton(onClick = onDismiss) {
                    Text("Закрыть")
                }
            }
        },
    )
}

fun openReportInTelegram(context: Context, report: String): Boolean {
    val uri = Uri.parse("https://t.me/$BOT_USERNAME?text=${Uri.encode(report)}")
    val intent = Intent(Intent.ACTION_VIEW, uri)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

private fun copyReport(context: Context, report: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("AshVPN report", report))
}

private suspend fun collectProblemReport(
    context: Context,
    status: Status,
    profileName: String?,
): String = withContext(Dispatchers.IO) {
    val entries = CopyOnWriteArrayList<LogEntry>()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val client = CommandClient(
        scope = scope,
        connectionType = CommandClient.ConnectionType.Log,
        handler = object : CommandClient.Handler {
            override fun appendLogs(message: List<LogEntry>) {
                entries.addAll(message)
            }
        },
    )
    try {
        client.connect()
        delay(1600)
    } catch (_: Exception) {
        // Логи могут быть недоступны, если сервис ещё не запущен.
    } finally {
        runCatching { client.disconnect() }
        delay(250)
        scope.cancel()
    }
    buildReport(context, status, profileName, entries.toList())
}

private fun buildReport(
    context: Context,
    status: Status,
    profileName: String?,
    logs: List<LogEntry>,
): String {
    val time = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date())
    val mode = profileName ?: "не выбран"
    val vpn = when (status) {
        Status.Started -> "подключено"
        Status.Starting -> "подключается"
        Status.Stopping -> "отключается"
        else -> "отключено"
    }
    val batteryIgnored = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        val pm = context.getSystemService(PowerManager::class.java)
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    } else {
        true
    }
    val notifications = ServiceNotification.checkPermission()
    val network = networkLabel(context)
    val perApp = if (Settings.perAppProxyEnabled) "да" else "нет"

    val header = buildString {
        appendLine("/report")
        appendLine("ASHVPN-REPORT")
        appendLine("AshVPN ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("Время: $time")
        appendLine("Устройство: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
        appendLine("Сеть: $network")
        appendLine("Режим: $mode")
        appendLine("VPN: $vpn")
        appendLine("Батарея без оптимизации: ${if (batteryIgnored) "да" else "нет"}")
        appendLine("Уведомления: ${if (notifications) "разрешены" else "запрещены"}")
        appendLine("Раздельный VPN: $perApp")
    }

    val logText = logs.takeLast(MAX_LOG_LINES).joinToString("\n") { entry ->
        val level = when (entry.level) {
            0 -> "PANIC"
            2 -> "ERROR"
            3 -> "WARN"
            4 -> "INFO"
            5 -> "DEBUG"
            6 -> "TRACE"
            else -> "LOG"
        }
        val message = entry.message
            .replace(Regex("\u001B\\[[;\\d]*m"), "")
            .trimEnd()
        "  $level $message"
    }.ifBlank {
        "Логи sing-box недоступны (сервис не запущен или ещё поднимается)."
    }

    val available = (MAX_REPORT_CHARS - header.length - 32).coerceAtLeast(500)
    val trimmedLogs = if (logText.length > available) {
        logText.takeLast(available)
    } else {
        logText
    }

    return buildString {
        append(header)
        appendLine("ЛОГ:")
        append(trimmedLogs)
    }
}

private fun networkLabel(context: Context): String {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return@runCatching "нет сети"
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching "нет данных"
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                val operator = runCatching { tm?.networkOperatorName }.getOrNull()
                if (operator.isNullOrBlank()) "мобильная" else "мобильная ($operator)"
            }
            else -> "другая"
        }
    }.getOrDefault("неизвестно")
}
