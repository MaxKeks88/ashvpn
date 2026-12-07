package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.compose.theme.AshTheme
import io.nekohasekai.sfa.compose.theme.AshThemeState
import io.nekohasekai.sfa.database.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun ThemesSettingsScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val selected = AshThemeState.current

    SettingsPage(title = "Темы", navController = navController) {
        SettingsCard {
            AshTheme.entries.forEach { theme ->
                val palette = theme.palette
                ListItem(
                    headlineContent = {
                        Text(theme.title, style = MaterialTheme.typography.bodyLarge)
                    },
                    supportingContent = {
                        Text(theme.subtitle)
                    },
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.sweepGradient(
                                        listOf(palette.accent, palette.gold, palette.bgMid, palette.accent),
                                    ),
                                ),
                        )
                    },
                    trailingContent = if (theme == selected) {
                        {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = AshAccent,
                            )
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.clickable {
                        if (theme != selected) {
                            AshThemeState.current = theme
                            scope.launch(Dispatchers.IO) {
                                Settings.ashTheme = theme.id
                            }
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }
        }

        Text(
            text = "Тема применяется сразу. Настройки выглядят так же, как главный экран.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 32.dp, vertical = 12.dp),
        )
    }
}
