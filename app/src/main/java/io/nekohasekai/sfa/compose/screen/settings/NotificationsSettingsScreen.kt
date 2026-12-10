package io.nekohasekai.sfa.compose.screen.settings

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.bg.ServiceNotification
import io.nekohasekai.sfa.bg.TileService
import io.nekohasekai.sfa.constant.Action
import io.nekohasekai.sfa.constant.Status
import io.nekohasekai.sfa.database.Settings
import io.nekohasekai.sfa.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun NotificationsSettingsScreen(
    navController: NavController,
    serviceStatus: Status,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var notificationsEnabled by remember { mutableStateOf(Settings.notificationsEnabled) }
    var systemAllowed by remember {
        mutableStateOf(
            ServiceNotification.checkPermission() && ServiceNotification.checkChannelEnabled(),
        )
    }
    var dynamicNotification by remember { mutableStateOf(Settings.dynamicNotification) }
    var batteryIgnored by remember { mutableStateOf(true) }
    var showHideDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var showTileHelp by remember { mutableStateOf(false) }

    fun refreshBattery() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = context.getSystemService(PowerManager::class.java)
            batteryIgnored = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        } else {
            batteryIgnored = true
        }
    }

    fun notificationsAllowed() =
        ServiceNotification.checkPermission() && ServiceNotification.checkChannelEnabled()

    fun updateSystemAllowed(): Boolean {
        systemAllowed = notificationsAllowed()
        return systemAllowed
    }

    fun refreshServiceNotification() {
        context.sendBroadcast(
            Intent(Action.SERVICE_REFRESH).setPackage(context.packageName),
        )
    }

    fun channelSettingsIntent(): Intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(AndroidSettings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
            .putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
            .putExtra(
                AndroidSettings.EXTRA_CHANNEL_ID,
                ServiceNotification.NOTIFICATION_CHANNEL_ID,
            )
    } else {
        Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.parse("package:${context.packageName}"))
    }

    fun syncWithSystem() {
        if (!updateSystemAllowed() && Settings.notificationsEnabled) {
            notificationsEnabled = false
            scope.launch(Dispatchers.IO) { Settings.notificationsEnabled = false }
        }
    }

    val notificationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        syncWithSystem()
        refreshServiceNotification()
    }

    val channelSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        syncWithSystem()
        refreshServiceNotification()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            notificationsEnabled = false
            scope.launch(Dispatchers.IO) { Settings.notificationsEnabled = false }
            showBlockedDialog = true
        } else {
            val allowed = updateSystemAllowed()
            notificationsEnabled = true
            scope.launch {
                withContext(Dispatchers.IO) { Settings.notificationsEnabled = true }
                if (allowed) {
                    refreshServiceNotification()
                } else {
                    showBlockedDialog = true
                }
            }
        }
    }

    val batteryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        refreshBattery()
    }

    fun setNotifications(checked: Boolean) {
        if (!checked) {
            notificationsEnabled = false
            scope.launch {
                withContext(Dispatchers.IO) { Settings.notificationsEnabled = false }
                refreshServiceNotification()
                if (serviceStatus == Status.Started && notificationsAllowed()) {
                    showHideDialog = true
                }
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ServiceNotification.checkPermission()
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (!ServiceNotification.checkChannelEnabled()) {
            showBlockedDialog = true
            return
        }
        notificationsEnabled = true
        systemAllowed = true
        scope.launch {
            withContext(Dispatchers.IO) { Settings.notificationsEnabled = true }
            refreshServiceNotification()
        }
    }

    fun setDynamic(checked: Boolean) {
        dynamicNotification = checked
        scope.launch {
            withContext(Dispatchers.IO) { Settings.dynamicNotification = checked }
            refreshServiceNotification()
        }
    }

    fun onBatteryClick() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return
        }
        val intent = if (batteryIgnored) {
            // Приложение не может само снять своё исключение — открываем системный
            // список, где пользователь отключает оптимизацию для LinkPath.
            Intent(AndroidSettings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(
                AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:${context.packageName}"),
            )
        }
        batteryLauncher.launch(intent)
    }

    fun requestTile() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            showTileHelp = true
            return
        }
        val manager = context.getSystemService(StatusBarManager::class.java)
        if (manager == null) {
            showTileHelp = true
            return
        }
        val component = ComponentName(context, TileService::class.java)
        val icon = Icon.createWithResource(context, R.mipmap.ic_launcher)
        manager.requestAddTileService(
            component,
            "LinkPath",
            icon,
            context.mainExecutor,
        ) { result ->
            val message = when (result) {
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "Плитка добавлена в шторку"
                StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "Плитка уже есть в шторке"
                else -> "Не удалось добавить плитку"
            }
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        refreshBattery()
        syncWithSystem()
    }

    SettingsPage(title = "Уведомления", navController = navController) {
        SettingsCard {
            ListItem(
                headlineContent = {
                    Text("Уведомления", style = MaterialTheme.typography.bodyLarge)
                },
                supportingContent = {
                    Text(
                        when {
                            !systemAllowed && notificationsEnabled ->
                                "Запрещено в системе — нажмите, чтобы открыть настройки"
                            notificationsEnabled && serviceStatus != Status.Started ->
                                "Появится при подключении VPN"
                            notificationsEnabled ->
                                "Показывать состояние VPN в шторке"
                            !systemAllowed ->
                                "Выключено — уведомлений не будет"
                            serviceStatus == Status.Started ->
                                "Выключено — в шторке остаётся только служебное уведомление"
                            else ->
                                "Выключено — уведомление появится при подключении VPN"
                        },
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.Notifications, null, tint = AshAccent)
                },
                trailingContent = {
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { setNotifications(it) },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            ListItem(
                headlineContent = {
                    Text("Динамическое уведомление", style = MaterialTheme.typography.bodyLarge)
                },
                supportingContent = {
                    Text(
                        if (notificationsEnabled) {
                            "Показывать скорость в реальном времени"
                        } else {
                            "Сначала включите уведомления"
                        },
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.Speed, null, tint = AshAccent)
                },
                trailingContent = {
                    Switch(
                        checked = dynamicNotification && notificationsEnabled,
                        enabled = notificationsEnabled,
                        onCheckedChange = { setDynamic(it) },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            ListItem(
                headlineContent = {
                    Text(
                        "Игнорирование оптимизации батареи",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                supportingContent = {
                    Text(
                        if (batteryIgnored) {
                            "Включено — нажмите, чтобы отключить в настройках системы"
                        } else {
                            "Может прерывать VPN в фоне"
                        },
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.BatteryChargingFull, null, tint = AshAccent)
                },
                trailingContent = {
                    Switch(
                        checked = batteryIgnored,
                        onCheckedChange = { onBatteryClick() },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            ListItem(
                headlineContent = {
                    Text("Добавить VPN в шторку", style = MaterialTheme.typography.bodyLarge)
                },
                supportingContent = {
                    Text("Быстрое включение и выключение из панели уведомлений")
                },
                leadingContent = {
                    Icon(Icons.Outlined.AddToHomeScreen, null, tint = AshAccent)
                },
                modifier = Modifier.clickable { requestTile() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }

        if (!notificationsEnabled && systemAllowed && serviceStatus == Status.Started) {
            Text(
                "Android всегда показывает служебное уведомление, пока VPN подключён. " +
                    "Полностью скрыть его можно в настройках системы.",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = AshTitle.copy(alpha = 0.65f),
            )
            TextButton(
                onClick = { channelSettingsLauncher.launch(channelSettingsIntent()) },
                modifier = Modifier.padding(horizontal = 12.dp),
            ) {
                Text("Открыть настройки уведомлений")
            }
        }
    }

    if (showTileHelp) {
        AlertDialog(
            onDismissRequest = { showTileHelp = false },
            title = { Text("Как добавить в шторку") },
            text = {
                Text(
                    "Опустите шторку уведомлений, нажмите «Изменить» (карандаш) " +
                        "и перетащите «LinkPath» в быстрые настройки.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showTileHelp = false }) {
                    Text("Понятно")
                }
            },
        )
    }

    if (showHideDialog) {
        AlertDialog(
            onDismissRequest = { showHideDialog = false },
            title = { Text("Скрыть уведомление") },
            text = {
                Text(
                    "Android требует показывать служебное уведомление, пока VPN подключён, " +
                        "и приложение не может убрать его само. Полностью скрыть можно " +
                        "в настройках системы: отключите уведомления LinkPath.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showHideDialog = false
                        channelSettingsLauncher.launch(channelSettingsIntent())
                    },
                ) {
                    Text("Открыть настройки")
                }
            },
            dismissButton = {
                TextButton(onClick = { showHideDialog = false }) {
                    Text("Оставить")
                }
            },
        )
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            title = { Text("Уведомления запрещены") },
            text = {
                Text(
                    "Уведомления LinkPath отключены в системе. Включите их в настройках " +
                        "системы, чтобы видеть состояние VPN в шторке.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showBlockedDialog = false
                        notificationSettingsLauncher.launch(
                            Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(
                                    AndroidSettings.EXTRA_APP_PACKAGE,
                                    context.packageName,
                                ),
                        )
                    },
                ) {
                    Text("Открыть настройки")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBlockedDialog = false }) {
                    Text("Отмена")
                }
            },
        )
    }
}
