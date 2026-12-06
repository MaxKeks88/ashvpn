package io.nekohasekai.sfa.compose.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val AshDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF35E0C0),
        onPrimary = Color(0xFF04120F),
        primaryContainer = Color(0xFF0E3B32),
        onPrimaryContainer = Color(0xFFD8FFF6),
        secondary = Color(0xFFE9C46A),
        onSecondary = Color(0xFF1A1405),
        secondaryContainer = Color(0xFF2A2410),
        onSecondaryContainer = Color(0xFFF5E3B5),
        tertiary = Color(0xFF5CD9FF),
        onTertiary = Color(0xFF00202A),
        background = Color(0xFF031C18),
        onBackground = Color(0xFFE8FFF8),
        surface = Color(0xFF051F1A),
        onSurface = Color(0xFFE8FFF8),
        surfaceVariant = Color(0xFF0A2E26),
        onSurfaceVariant = Color(0xFF9FC4B8),
        surfaceContainer = Color(0xFF0A2A23),
        surfaceContainerHigh = Color(0xFF0D332B),
        surfaceContainerHighest = Color(0xFF103B32),
        surfaceContainerLow = Color(0xFF08251F),
        surfaceContainerLowest = Color(0xFF041713),
        outline = Color(0xFF2E6B5B),
        outlineVariant = Color(0xFF1D4A3F),
        error = Color(0xFFFF7A86),
        onError = Color(0xFF2A0006),
        errorContainer = Color(0xFF4A121A),
        onErrorContainer = Color(0xFFFFD9DD),
        inverseSurface = Color(0xFFD8FFF6),
        inverseOnSurface = Color(0xFF031C18),
        inversePrimary = Color(0xFF006B58),
    )

private val DarkColorScheme = AshDarkColorScheme

private val LightColorScheme = AshDarkColorScheme

@Immutable
data class StatusColors(
    val good: Color,
    val medium: Color,
    val bad: Color,
    val info: Color,
)

private val DarkStatusColors =
    StatusColors(
        good = Color(0xFF7CB89E),
        medium = Color(0xFFD3A45E),
        bad = Color(0xFFDB8A62),
        info = Color(0xFF8FB4D6),
    )

private val LightStatusColors =
    StatusColors(
        good = Color(0xFF3D8168),
        medium = Color(0xFFA8742F),
        bad = Color(0xFFC25E32),
        info = Color(0xFF4A7BA6),
    )

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

@Composable
fun Theme(
    darkTheme: Boolean = true,
    // Оставлено для совместимости; брендовая тема всегда тёмная.
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = AshDarkColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalStatusColors provides if (darkTheme) DarkStatusColors else LightStatusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content,
        )
    }
}
