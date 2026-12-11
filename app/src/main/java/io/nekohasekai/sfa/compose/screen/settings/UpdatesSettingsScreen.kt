package io.nekohasekai.sfa.compose.screen.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.compose.screen.home.AshUpdateChecker
import io.nekohasekai.sfa.compose.screen.home.AshUpdateState
import io.nekohasekai.sfa.compose.screen.home.AshUpdater
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun UpdatesSettingsScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var autoCheck by remember { mutableStateOf(Settings.checkUpdateEnabled) }
    var manualResult by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var pendingInstall by remember { mutableStateOf<File?>(null) }
    val update = AshUpdateState.available

    fun checkNow() {
        if (isChecking || isDownloading) return
        manualResult = null
        isChecking = true
        scope.launch {
            val result = AshUpdateChecker.check()
            isChecking = false
            result.onSuccess { info ->
                AshUpdateState.available = info
                manualResult = if (info == null) "Обновлений нет" else null
            }.onFailure {
                manualResult = "Не удалось проверить обновление"
            }
        }
    }

    fun installOrAskPermission(file: File) {
        if (AshUpdater.canInstall(context)) {
            if (!AshUpdater.launchInstaller(context, file)) {
                Toast.makeText(context, "Не удалось открыть установщик", Toast.LENGTH_LONG).show()
            }
            return
        }
        pendingInstall = file
        Toast.makeText(
            context,
            "Разрешите установку приложений для LinkPath",
            Toast.LENGTH_LONG,
        ).show()
        if (!AshUpdater.openInstallPermission(context)) {
            pendingInstall = null
            Toast.makeText(
                context,
                "Откройте настройки → Установка неизвестных приложений",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    // Вернулись с экрана разрешения — сразу открываем установщик, без второго нажатия.
    DisposableEffect(lifecycleOwner) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    val pending = pendingInstall
                    if (pending != null && AshUpdater.canInstall(context)) {
                        pendingInstall = null
                        AshUpdater.launchInstaller(context, pending)
                    }
                }
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun startUpdate() {
        val available = update
        if (available == null) {
            checkNow()
            return
        }
        if (isDownloading || isChecking) return

        if (available.downloadUrls.isEmpty()) {
            AshUpdater.openRelease(context, available.releaseUrl)
            return
        }

        manualResult = null
        isDownloading = true
        downloadProgress = null
        scope.launch {
            try {
                val file = AshUpdater.download(context, available) { progress ->
                    downloadProgress = progress
                }
                isDownloading = false
                // Даём интерфейсу скрыть прогресс и только потом открываем установщик.
                delay(250)
                installOrAskPermission(file)
            } catch (e: Exception) {
                isDownloading = false
                downloadProgress = null
                manualResult = "Не удалось скачать обновление"
                Toast.makeText(
                    context,
                    "Не удалось скачать обновление, откроем страницу загрузки",
                    Toast.LENGTH_LONG,
                ).show()
                AshUpdater.openRelease(context, available.releaseUrl)
            }
        }
    }

    val busy = isChecking || isDownloading

    val trailing: (@Composable () -> Unit)? = when {
        busy -> {
            {
                CircularProgressIndicator(
                    modifier = Modifier.padding(4.dp),
                    strokeWidth = 2.dp,
                )
            }
        }

        update != null -> {
            {
                TextButton(onClick = { startUpdate() }) {
                    Text("Обновить")
                }
            }
        }

        else -> null
    }

    SettingsPage(title = "Обновления", navController = navController) {
        SettingsCard {
            ListItem(
                headlineContent = {
                    Text(
                        "Автоматически проверять обновления",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                supportingContent = { Text("При запуске и раз в 6 часов") },
                leadingContent = {
                    Icon(Icons.Outlined.SystemUpdateAlt, null, tint = AshAccent)
                },
                trailingContent = {
                    Switch(
                        checked = autoCheck,
                        onCheckedChange = { checked ->
                            autoCheck = checked
                            scope.launch(Dispatchers.IO) { Settings.checkUpdateEnabled = checked }
                        },
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            ListItem(
                headlineContent = {
                    Text(
                        if (update != null) "Обновить" else "Проверить обновление",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                supportingContent = {
                    Text(
                        when {
                            isDownloading ->
                                "Скачивание ${((downloadProgress ?: 0f) * 100).toInt()}%"

                            isChecking -> "Проверяем…"
                            update != null -> "Доступна версия ${update.version}. Нажмите «Обновить»."
                            manualResult != null -> manualResult!!
                            else -> "Текущая версия ${BuildConfig.VERSION_NAME}"
                        },
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.SystemUpdateAlt, null, tint = AshAccent)
                },
                trailingContent = trailing,
                modifier = Modifier.clickable { if (update != null) startUpdate() else checkNow() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}
