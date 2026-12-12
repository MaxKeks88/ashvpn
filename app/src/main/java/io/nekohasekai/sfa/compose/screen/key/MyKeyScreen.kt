package io.nekohasekai.sfa.compose.screen.key

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.navigation.NavController
import io.nekohasekai.sfa.ash.AshKeyApi
import io.nekohasekai.sfa.ash.AshKeyStore
import io.nekohasekai.sfa.ash.AshSubscription
import io.nekohasekai.sfa.compose.screen.settings.SettingsCard
import io.nekohasekai.sfa.compose.screen.settings.SettingsPage
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

private const val SUPPORT_BOT_URL = "https://t.me/LinkPath_Support_bot"

@Composable
fun MyKeyScreen(navController: NavController) {
    val palette = LocalAshPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var key by remember { mutableStateOf<String?>(null) }
    var expiresAt by remember { mutableLongStateOf(AshKeyStore.expiresAt()) }
    var daysLeft by remember { mutableIntStateOf(-1) }
    var status by remember { mutableStateOf(AshKeyStore.status()) }
    var trialExpiresAt by remember { mutableLongStateOf(AshKeyStore.trialExpiresAt()) }
    var trialDaysLeft by remember { mutableIntStateOf(daysUntil(AshKeyStore.trialExpiresAt())) }
    var busy by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirmUnbind by remember { mutableStateOf(false) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var bonusUrl by remember { mutableStateOf("") }
    var bonusDays by remember { mutableIntStateOf(0) }

    fun refreshBonus() {
        scope.launch {
            val device = io.nekohasekai.sfa.ash.AshDevice.id(context)
            when (val result = AshKeyApi.deviceInfo(device)) {
                is AshKeyApi.Result.Ok -> {
                    bonusUrl = result.info.bonusUrl
                    bonusDays = result.info.bonusDays
                }

                is AshKeyApi.Result.Failure -> {
                    bonusUrl = ""
                    bonusDays = 0
                }
            }
        }
    }

    fun refreshStatus(silent: Boolean = false) {
        if (refreshing) return
        refreshing = true
        if (!silent) {
            busy = true
            message = null
        }
        scope.launch {
            val ok = AshSubscription.refresh(context)
            key = AshKeyStore.loadKey()
            expiresAt = AshKeyStore.expiresAt()
            status = AshKeyStore.status()
            trialExpiresAt = AshKeyStore.trialExpiresAt()
            trialDaysLeft = daysUntil(trialExpiresAt)
            daysLeft = if (expiresAt > 0L) daysUntil(expiresAt) else -1
            refreshBonus()
            if (!silent) {
                message = if (ok) "Статус обновлён" else "Не удалось обновить статус"
                busy = false
            }
            refreshing = false
        }
    }

    LaunchedEffect(Unit) {
        key = AshKeyStore.loadKey()
        expiresAt = AshKeyStore.expiresAt()
        status = AshKeyStore.status()
        trialExpiresAt = AshKeyStore.trialExpiresAt()
        trialDaysLeft = daysUntil(trialExpiresAt)
        daysLeft = if (expiresAt > 0L) daysUntil(expiresAt) else -1
        refreshBonus()
        // Автообновление при каждом входе в «Мой ключ».
        refreshStatus(silent = true)
    }

    fun unbind() {
        val current = key ?: return
        if (busy) return
        busy = true
        message = null
        scope.launch {
            when (val result = AshKeyApi.unbind(current, AshKeyStore.deviceId())) {
                is AshKeyApi.Result.Ok -> message = "Привязка сброшена. Активируйте ключ снова."
                is AshKeyApi.Result.Failure -> message = result.message
            }
            busy = false
        }
    }

    SettingsPage(title = "Мой ключ", navController = navController) {
        SettingsCard {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.VpnKey,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = key?.let(::maskKey)
                            ?: if (trialExpiresAt > 0L) "Пробный период" else "Ключ не активирован",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (key == null && trialExpiresAt > 0L) {
                    Text(
                        text = "Действует до " + formatDate(trialExpiresAt),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = if (trialDaysLeft > 0) {
                            "Осталось дней: $trialDaysLeft"
                        } else {
                            "Пробный период закончился"
                        },
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Статус: Пробный период",
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                } else if (expiresAt > 0L) {
                    Text(
                        text = "Действует до " + formatDate(expiresAt),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                    Text(
                        text = when {
                            daysLeft > 0 -> "Осталось дней: $daysLeft"
                            daysLeft == 0 -> "Срок истекает сегодня"
                            else -> "Нажмите «Обновить статус», чтобы узнать остаток"
                        },
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                } else {
                    Text(
                        text = "Ключ активирован, срок уточняется у сервера.",
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                }

                if (status.isNotBlank() && !(key == null && trialExpiresAt > 0L)) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Статус: " + statusLabel(status),
                        color = palette.textMuted,
                        fontSize = 14.sp,
                    )
                }

                message?.let {
                    Spacer(Modifier.height(10.dp))
                    Text(text = it, color = palette.gold, fontSize = 13.sp)
                }
            }
        }

        if (bonusUrl.isNotBlank()) {
            SettingsCard {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "🎁 +$bonusDays дней бесплатно",
                        color = palette.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Подпишитесь на наш канал в Telegram и получите ещё " +
                            "$bonusDays дней. Бонус — один раз на устройство.",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(bonusUrl))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accentContainer,
                            contentColor = palette.onAccentContainer,
                        ),
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                    ) {
                        Text("Получить $bonusDays дней")
                    }
                }
            }
        }

        SettingsCard {
            Column(Modifier.padding(12.dp)) {
                Button(
                    onClick = { refreshStatus() },
                    enabled = (key != null || trialExpiresAt > 0L) && !busy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accentContainer,
                        contentColor = palette.onAccentContainer,
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.onAccentContainer,
                        )
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = null)
                        Spacer(Modifier.size(8.dp))
                        Text("Обновить статус")
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_BOT_URL))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    },
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = palette.gold)
                    Spacer(Modifier.size(8.dp))
                    Text("Продлить в боте", color = palette.gold)
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { showKeyDialog = true },
                    enabled = !busy,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Ввести другой ключ", color = palette.textMuted)
                }

                Spacer(Modifier.height(10.dp))

                OutlinedButton(
                    onClick = { confirmUnbind = true },
                    enabled = key != null && !busy,
                    border = BorderStroke(1.dp, palette.outline),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text("Сбросить привязку устройства", color = palette.textMuted)
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = "Привязка нужна, чтобы ключом не пользовались с нескольких устройств " +
                "одновременно. После переустановки приложения сбросьте привязку и " +
                "активируйте ключ заново.",
            color = palette.textMuted,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 22.dp),
        )
    }

    if (confirmUnbind) {
        AlertDialog(
            onDismissRequest = { confirmUnbind = false },
            title = { Text("Сбросить привязку?") },
            text = {
                Text(
                    "Ключ перестанет быть привязан к этому устройству. " +
                        "Чтобы снова подключиться, введите ключ заново.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmUnbind = false
                        unbind()
                    },
                ) {
                    Text("Сбросить")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmUnbind = false }) { Text("Отмена") }
            },
        )
    }

    if (showKeyDialog) {
        Dialog(
            onDismissRequest = { showKeyDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().background(palette.bgBottom)) {
                KeyOnboardingScreen(
                    onActivated = {
                        showKeyDialog = false
                        message = "Ключ активирован"
                        scope.launch {
                            key = AshKeyStore.loadKey()
                            expiresAt = AshKeyStore.expiresAt()
                            status = AshKeyStore.status()
                            trialExpiresAt = AshKeyStore.trialExpiresAt()
                            trialDaysLeft = daysUntil(trialExpiresAt)
                            daysLeft = if (expiresAt > 0L) daysUntil(expiresAt) else -1
                            // Сразу показываем новый срок и тихо уточняем на сервере.
                            refreshStatus(silent = true)
                        }
                    },
                    onLinked = {
                        showKeyDialog = false
                        message = "Подписка подключена. Срок не изменился — " +
                            "для продления отсканируйте QR с ключом (бот присылает его с ключом)."
                        scope.launch {
                            status = AshKeyStore.status()
                            daysLeft = if (expiresAt > 0L) daysUntil(expiresAt) else -1
                            refreshStatus(silent = true)
                        }
                    },
                )
            }
        }
    }
}

private fun maskKey(key: String): String {
    val parts = key.split("-")
    if (parts.size < 4) return "ASH-••••"
    return "${parts[0]}-${parts[1]}-••••-••••"
}

private fun formatDate(timestampSeconds: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(timestampSeconds * 1000))

private fun statusLabel(status: String): String = when (status.lowercase()) {
    "active" -> "активен"
    "expired" -> "истёк"
    "disabled" -> "отключён"
    "limited" -> "лимит исчерпан"
    else -> status
}

/** Остаток пробного периода в днях (округление вверх, как на сервере). */
private fun daysUntil(expiresAtSeconds: Long): Int {
    val remaining = expiresAtSeconds * 1000 - System.currentTimeMillis()
    if (remaining <= 0) return 0
    return ((remaining + 86_399_999L) / 86_400_000L).toInt()
}
