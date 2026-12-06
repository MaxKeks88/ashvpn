package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.navigation.NavController
import io.nekohasekai.sfa.BuildConfig
import io.nekohasekai.sfa.R

@Composable
fun AppInfoScreen(navController: NavController) {
    SettingsPage(title = "Приложение", navController = navController) {
        SettingsCard {
            ListItem(
                headlineContent = {
                    Text("AshVPN", style = MaterialTheme.typography.titleMedium)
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
        }
    }
}
