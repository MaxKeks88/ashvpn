package io.nekohasekai.sfa.compose.screen.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import io.nekohasekai.sfa.compose.theme.LocalAshPalette
import io.nekohasekai.sfa.compose.topbar.LocalScaffoldPadding
import io.nekohasekai.sfa.compose.topbar.OverrideTopBar

// Палитра экранов настроек берётся из выбранной темы.
internal val AshBgTop: Color
    @Composable get() = LocalAshPalette.current.bgTop
internal val AshBgMid: Color
    @Composable get() = LocalAshPalette.current.bgMid
internal val AshBgBottom: Color
    @Composable get() = LocalAshPalette.current.bgBottom
internal val AshCardColor: Color
    @Composable get() = LocalAshPalette.current.surface.copy(alpha = 0.92f)
internal val AshBorder: Color
    @Composable get() = LocalAshPalette.current.outline.copy(alpha = 0.7f)
internal val AshTitle: Color
    @Composable get() = LocalAshPalette.current.textPrimary
internal val AshAccent: Color
    @Composable get() = LocalAshPalette.current.accent
internal val AshGold: Color
    @Composable get() = LocalAshPalette.current.gold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPage(
    title: String,
    navController: NavController,
    content: @Composable ColumnScope.() -> Unit,
) {
    OverrideTopBar {
        TopAppBar(
            title = { androidx.compose.material3.Text(title) },
            navigationIcon = {
                IconButton(onClick = { navController.navigateUp() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = AshBgTop,
                titleContentColor = AshTitle,
                navigationIconContentColor = AshAccent,
            ),
        )
    }

    val scaffoldPadding = LocalScaffoldPadding.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(AshBgTop, AshBgMid, AshBgBottom)))
            .verticalScroll(rememberScrollState())
            .padding(
                top = scaffoldPadding.calculateTopPadding() + 8.dp,
                bottom = scaffoldPadding.calculateBottomPadding() + 8.dp,
            ),
        content = content,
    )
}

@Composable
fun SettingsCard(
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = AshCardColor),
        border = BorderStroke(1.dp, AshBorder),
        shape = RoundedCornerShape(18.dp),
    ) {
        Column(content = content)
    }
}

val SettingsCardShapeTop = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
val SettingsCardShapeBottom = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
