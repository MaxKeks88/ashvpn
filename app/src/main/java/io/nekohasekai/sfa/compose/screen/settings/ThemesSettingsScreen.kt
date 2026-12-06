package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

private data class ThemeOption(
    val title: String,
    val subtitle: String,
    val available: Boolean,
)

@Composable
fun ThemesSettingsScreen(navController: NavController) {
    val options = listOf(
        ThemeOption("Изумруд", "Зелёный, бирюза, золото", available = true),
        ThemeOption("Индиго", "Тёмно-синий, циан, серебро", available = false),
        ThemeOption("Графит", "Графит, золото, белый", available = false),
    )

    SettingsPage(title = "Темы", navController = navController) {
        SettingsCard {
            options.forEach { option ->
                ListItem(
                    headlineContent = {
                        Text(
                            option.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (option.available) Color.Unspecified else Color(0xFF6E8A82),
                        )
                    },
                    supportingContent = {
                        Text(if (option.available) option.subtitle else "${option.subtitle} — скоро")
                    },
                    leadingContent = {
                        Icon(
                            if (option.available) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (option.available) AshAccent else Color(0xFF3E5A52),
                        )
                    },
                    modifier = if (option.available) {
                        Modifier.clickable { }
                    } else {
                        Modifier
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        Text(
            text = "Дополнительные темы появятся в следующем обновлении.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF9FC4B8),
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
        )
    }
}
