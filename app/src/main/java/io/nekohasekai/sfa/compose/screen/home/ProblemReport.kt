package io.nekohasekai.sfa.compose.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import io.nekohasekai.libbox.LogEntry
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.ash.AshSupport
import io.nekohasekai.sfa.bg.ServiceNotification
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.utils.CommandClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList

// Адрес поддержки для запасного канала «по почте». Заполняется после
// создания ящика; пока пусто — кнопка сообщает, что почта недоступна.
private const val SUPPORT_EMAIL = ""
private const val MAX_REPORT_CHARS = 3600
private const val MAX_LOG_LINES = 250

private data class ReportData(
    val version: String,
    val device: String,
    val android: String,
    val network: String,
    val mode: String,
    val vpn: String,
    val log: String,
    val text: String,
)

@Composable
fun ProblemReportDialog(
    status: Status,
    profileName: String?,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<ReportData?>(null) }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        data = collectProblemReport(context, status, profileName)
        loading = false
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Сообщить о проблеме") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Отчёт уйдёт в поддержку по интернету — VPN при этом не нужен. " +
                        "Если сеть недоступна, можно отправить его по почте.",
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
                                data?.text.orEmpty(),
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
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    enabled = !loading && data != null && !sending,
                    onClick = { copyReport(context, data?.text.orEmpty()) },
                ) {
                    Text("Копировать")
                }
                TextButton(
                    enabled = !loading && data != null && !sending,
                    onClick = {
                        if (sendReportByEmail(context, data?.text.orEmpty())) {
                            onDismiss()
                        } else {
                            copyReport(context, data?.text.orEmpty())
                            Toast.makeText(
                                context,
                                "Почта не настроена. Отчёт скопирован.",
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                ) {
                    Text("По почте")
                }
                TextButton(
                    enabled = !loading && data != null && !sending,
                    onClick = {
                        val snapshot = data ?: return@TextButton
                        sending = true
                        scope.launch {
                            val ok = AshSupport.send(buildWorkerPayload(snapshot))
                            sending = false
                            if (ok) {
                                Toast.makeText(
                                    context,
                                    "Отчёт отправлен. Спасибо!",
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onDismiss()
                            } else {
                                Toast.makeText(
                                    context,
                                    "Не удалось отправить. Попробуйте почту или повторите.",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                ) {
                    if (sending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Отправить", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть")
            }
        },
    )
}

private fun buildWorkerPayload(data: ReportData): String = JSONObject().apply {
    put("version", data.version)
    put("device", data.device)
    put("android", data.android)
    put("network", data.network)
    put("mode", data.mode)
    put("vpn", data.vpn)
    put("log", data.log)
}.toString()

/**
 * Отправляет отчёт письмом: шапка в теле, полный лог — вложением .txt.
 * Работает без VPN: письмо уйдёт, как только появится сеть.
 */
fun sendReportByEmail(context: Context, report: String): Boolean {
    if (SUPPORT_EMAIL.isBlank()) return false

    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val file = File(File(context.cacheDir, "reports").apply { mkdirs() }, "linkpath-report-$stamp.txt")
    runCatching { file.writeText(report) }

    val attachment = runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.cache", file)
    }.getOrNull()

    val header = report.substringBefore("ЛОГ:").trimEnd()
    val subject = "LinkPath ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) — " +
        "${Build.MANUFACTURER} ${Build.MODEL}"

    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "message/rfc822"
        putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, "$header\n\nЛог во вложении: ${file.name}")
        if (attachment != null) {
            putExtra(Intent.EXTRA_STREAM, attachment)
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (attachment != null) {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    return runCatching {
        context.startActivity(
            Intent.createChooser(intent, "Отправить отчёт по почте")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    }.getOrDefault(false)
}

private fun copyReport(context: Context, report: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    manager.setPrimaryClip(ClipData.newPlainText("LinkPath report", report))
}

private suspend fun collectProblemReport(
    context: Context,
    status: Status,
    profileName: String?,
): ReportData = withContext(Dispatchers.IO) {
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
): ReportData {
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

    val version = "LinkPath ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    val device = "${Build.MANUFACTURER} ${Build.MODEL}"
    val android = "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"

    val header = buildString {
        appendLine("/report")
        appendLine("LINKPATH-REPORT")
        appendLine(version)
        appendLine("Время: $time")
        appendLine("Устройство: $device")
        appendLine("Android: $android")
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

    val text = buildString {
        append(header)
        appendLine("ЛОГ:")
        append(trimmedLogs)
    }

    return ReportData(
        version = version,
        device = device,
        android = android,
        network = network,
        mode = mode,
        vpn = vpn,
        log = trimmedLogs,
        text = text,
    )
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
