package io.nekohasekai.sfa.compose.screen.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AppInfoScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    fun clearCache() {
        scope.launch {
            val freed = withContext(Dispatchers.IO) {
                var total = 0L
                listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
                    dir.listFiles()?.forEach { child ->
                        total += child.sizeRecursive()
                        child.deleteRecursively()
                    }
                }
                total
            }
            Toast.makeText(
                context,
                if (freed > 0) "Кэш очищен: ${formatSize(freed)}" else "Кэш уже пуст",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    SettingsPage(title = "Приложение", navController = navController) {
        SettingsCard {
            ListItem(
                headlineContent = {
                    Text("LinkPath", style = MaterialTheme.typography.titleMedium)
                },
                supportingContent = {
                    Text("Версия ${BuildConfig.VERSION_NAME}")
                },
                leadingContent = {
                    Icon(
                        painter = painterResource(R.mipmap.ic_launcher_foreground),
                        contentDescription = null,
                        tint = Color.Unspecified,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )

            ListItem(
                headlineContent = {
                    Text("Очистить кэш", style = MaterialTheme.typography.bodyLarge)
                },
                supportingContent = {
                    Text("Удалить временные файлы и скачанные обновления")
                },
                leadingContent = {
                    Icon(Icons.Outlined.DeleteSweep, null, tint = AshAccent)
                },
                modifier = Modifier.clickable { clearCache() },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

private fun File.sizeRecursive(): Long =
    if (isDirectory) {
        listFiles()?.sumOf { it.sizeRecursive() } ?: 0L
    } else {
        length()
    }

private fun formatSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f МБ", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> String.format("%.0f КБ", bytes / 1024.0)
    else -> "$bytes Б"
}
