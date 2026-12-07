package io.nekohasekai.sfa.compose.screen.settings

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.compose.screen.home.AshUpdateChecker
import io.nekohasekai.sfa.compose.screen.home.AshUpdateState
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun UpdatesSettingsScreen(navController: NavController) {
    val scope = rememberCoroutineScope()

    var autoCheck by remember { mutableStateOf(Settings.checkUpdateEnabled) }
    var manualResult by remember { mutableStateOf<String?>(null) }
    var isChecking by remember { mutableStateOf(false) }
    val update = AshUpdateState.available

    fun checkNow() {
        if (isChecking) return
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

    val checkTrailing: (@Composable () -> Unit)? = if (isChecking) {
        {
            CircularProgressIndicator(
                modifier = Modifier.padding(4.dp),
                strokeWidth = 2.dp,
            )
        }
    } else {
        null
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
                    Text("Проверить обновление", style = MaterialTheme.typography.bodyLarge)
                },
                supportingContent = {
                    Text(
                        when {
                            isChecking -> "Проверяем…"
                            update != null -> "Доступно ${update.version} — откройте главный экран"
                            manualResult != null -> manualResult!!
                            else -> "Текущая версия ${BuildConfig.VERSION_NAME}"
                        },
                    )
                },
                leadingContent = {
                    Icon(Icons.Outlined.SystemUpdateAlt, null, tint = AshAccent)
                },
                trailingContent = checkTrailing,
                modifier = Modifier.clickable { checkNow() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}
