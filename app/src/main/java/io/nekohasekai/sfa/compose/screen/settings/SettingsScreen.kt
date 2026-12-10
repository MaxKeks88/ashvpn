package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.compose.screen.home.AshUpdateState

@Composable
fun SettingsScreen(navController: NavController) {
    val update = AshUpdateState.available

    SettingsPage(title = "Настройки", navController = navController) {
        SettingsCard {
            SettingRow(
                title = "Мой ключ",
                icon = { Icon(Icons.Outlined.VpnKey, null, tint = AshAccent) },
                shape = SettingsCardShapeTop,
            ) { navController.navigate("settings/key") }

            SettingRow(
                title = "Приложение",
                icon = { Icon(Icons.Outlined.Info, null, tint = AshAccent) },
                shape = SettingsCardShapeTop,
            ) { navController.navigate("settings/app") }

            SettingRow(
                title = "Уведомления",
                icon = { Icon(Icons.Outlined.Notifications, null, tint = AshAccent) },
            ) { navController.navigate("settings/notifications") }

            SettingRow(
                title = "Обновления",
                icon = { Icon(Icons.Outlined.SystemUpdateAlt, null, tint = AshAccent) },
                badge = if (update != null) {
                    { Badge(containerColor = AshGold) }
                } else {
                    null
                },
            ) { navController.navigate("settings/updates") }

            SettingRow(
                title = "Темы",
                icon = { Icon(Icons.Outlined.Palette, null, tint = AshAccent) },
                shape = SettingsCardShapeBottom,
            ) { navController.navigate("settings/themes") }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SettingRow(
    title: String,
    icon: @Composable () -> Unit,
    shape: RoundedCornerShape = RoundedCornerShape(0.dp),
    badge: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        leadingContent = icon,
        trailingContent = badge,
        modifier = Modifier
            .clip(shape)
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}
