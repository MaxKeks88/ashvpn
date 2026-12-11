package io.nekohasekai.sfa.compose.screen.settings

import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import io.nekohasekai.sfa.compose.screen.dashboard.DashboardViewModel
import io.nekohasekai.sfa.compose.screen.home.AshUpdateState
import io.nekohasekai.sfa.constant.Profiles

@Composable
fun SettingsScreen(navController: NavController) {
    val update = AshUpdateState.available
    val activity = LocalContext.current as? ComponentActivity

    SettingsPage(title = "Настройки", navController = navController) {
        if (activity != null) {
            val dashboard: DashboardViewModel = viewModel(activity)
            ModeSettingsCard(dashboard)
        }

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

/** Режим «В России / За границей», перенесённый с главного экрана. */
@Composable
private fun ModeSettingsCard(dashboard: DashboardViewModel) {
    val uiState by dashboard.uiState.collectAsState()
    val selectedIsRu = uiState.selectedProfileName == Profiles.RU
    val ruProfile = uiState.profiles.find { it.name == Profiles.RU }
    val worldProfile = uiState.profiles.find { it.name == Profiles.WORLD }
    val targetProfile = if (selectedIsRu) worldProfile else ruProfile
    val ready = targetProfile != null && !uiState.isLoading

    SettingsCard {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Public,
                    contentDescription = null,
                    tint = AshAccent,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Режим работы",
                        color = AshTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            !ready && !uiState.isLoading -> "Режим не выбран"
                            selectedIsRu -> "В России"
                            else -> "За границей"
                        },
                        color = AshAccent,
                        fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { targetProfile?.let { dashboard.selectProfile(it.id) } },
                enabled = ready,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (selectedIsRu) {
                        "Переключить на «За границей»"
                    } else {
                        "Переключить на «В России»"
                    },
                )
            }
        }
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
