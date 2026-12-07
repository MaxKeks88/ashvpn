package io.nekohasekai.sfa.compose.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AshPalette(
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val accent: Color,
    val onAccent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val gold: Color,
    val onGold: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val cyan: Color,
    val onCyan: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainerLowest: Color,
    val outline: Color,
    val outlineVariant: Color,
    val glowRed: Color,
    val glowAmber: Color,
    val glowGreen: Color,
    val error: Color,
)

enum class AshTheme(
    val id: String,
    val title: String,
    val subtitle: String,
) {
    EMERALD(
        id = "emerald",
        title = "Изумруд",
        subtitle = "Зелёный, бирюза, золото",
    ),
    INDIGO(
        id = "indigo",
        title = "Индиго",
        subtitle = "Тёмно-синий, циан, серебро",
    ),
    GRAPHITE(
        id = "graphite",
        title = "Графит",
        subtitle = "Графит, золото, белый",
    ),
    ;

    val palette: AshPalette
        get() = when (this) {
            EMERALD -> EmeraldPalette
            INDIGO -> IndigoPalette
            GRAPHITE -> GraphitePalette
        }

    companion object {
        fun fromId(id: String?): AshTheme = entries.firstOrNull { it.id == id } ?: EMERALD
    }
}

object AshThemeState {
    var current by mutableStateOf(AshTheme.EMERALD)
}

val LocalAshPalette = staticCompositionLocalOf { AshTheme.EMERALD.palette }

private val EmeraldPalette =
    AshPalette(
        bgTop = Color(0xFF031C18),
        bgMid = Color(0xFF07362B),
        bgBottom = Color(0xFF020D0B),
        accent = Color(0xFF35E0C0),
        onAccent = Color(0xFF04120F),
        accentContainer = Color(0xFF0E3B32),
        onAccentContainer = Color(0xFFD8FFF6),
        gold = Color(0xFFE9C46A),
        onGold = Color(0xFF1A1405),
        goldContainer = Color(0xFF2A2410),
        onGoldContainer = Color(0xFFF5E3B5),
        cyan = Color(0xFF5CD9FF),
        onCyan = Color(0xFF00202A),
        textPrimary = Color(0xFFE8FFF8),
        textMuted = Color(0xFF9FC4B8),
        surface = Color(0xFF051F1A),
        surfaceVariant = Color(0xFF0A2E26),
        surfaceContainerHigh = Color(0xFF0D332B),
        surfaceContainerHighest = Color(0xFF103B32),
        surfaceContainerLow = Color(0xFF08251F),
        surfaceContainerLowest = Color(0xFF041713),
        outline = Color(0xFF2E6B5B),
        outlineVariant = Color(0xFF1D4A3F),
        glowRed = Color(0xFFFF5466),
        glowAmber = Color(0xFFFFC24B),
        glowGreen = Color(0xFF3BF0A0),
        error = Color(0xFFFF7A86),
    )

private val IndigoPalette =
    AshPalette(
        bgTop = Color(0xFF060A18),
        bgMid = Color(0xFF0D1630),
        bgBottom = Color(0xFF03050D),
        accent = Color(0xFF5CD9FF),
        onAccent = Color(0xFF001820),
        accentContainer = Color(0xFF0B2D44),
        onAccentContainer = Color(0xFFD8F6FF),
        gold = Color(0xFFC9D6E8),
        onGold = Color(0xFF0A1420),
        goldContainer = Color(0xFF1B2A3D),
        onGoldContainer = Color(0xFFE6F0FF),
        cyan = Color(0xFF8AB4FF),
        onCyan = Color(0xFF06152E),
        textPrimary = Color(0xFFEAF2FF),
        textMuted = Color(0xFF9AAECB),
        surface = Color(0xFF0A1122),
        surfaceVariant = Color(0xFF121D33),
        surfaceContainerHigh = Color(0xFF182741),
        surfaceContainerHighest = Color(0xFF1D2E4B),
        surfaceContainerLow = Color(0xFF0D162B),
        surfaceContainerLowest = Color(0xFF070D1B),
        outline = Color(0xFF2A4166),
        outlineVariant = Color(0xFF1B2C49),
        glowRed = Color(0xFFFF5C7A),
        glowAmber = Color(0xFFFFC24B),
        glowGreen = Color(0xFF4BE3A0),
        error = Color(0xFFFF7A86),
    )

private val GraphitePalette =
    AshPalette(
        bgTop = Color(0xFF141414),
        bgMid = Color(0xFF242424),
        bgBottom = Color(0xFF0A0A0A),
        accent = Color(0xFFF2F2F2),
        onAccent = Color(0xFF111111),
        accentContainer = Color(0xFF2E2E2E),
        onAccentContainer = Color(0xFFFFFFFF),
        gold = Color(0xFFE9C46A),
        onGold = Color(0xFF1A1405),
        goldContainer = Color(0xFF2A2410),
        onGoldContainer = Color(0xFFF5E3B5),
        cyan = Color(0xFFBFC6CF),
        onCyan = Color(0xFF101418),
        textPrimary = Color(0xFFF5F5F5),
        textMuted = Color(0xFFA8A8A8),
        surface = Color(0xFF1A1A1A),
        surfaceVariant = Color(0xFF262626),
        surfaceContainerHigh = Color(0xFF303030),
        surfaceContainerHighest = Color(0xFF3A3A3A),
        surfaceContainerLow = Color(0xFF1E1E1E),
        surfaceContainerLowest = Color(0xFF121212),
        outline = Color(0xFF4A4A4A),
        outlineVariant = Color(0xFF333333),
        glowRed = Color(0xFFFF5C6E),
        glowAmber = Color(0xFFE9C46A),
        glowGreen = Color(0xFF7BD8A8),
        error = Color(0xFFFF8A94),
    )

fun AshPalette.toColorScheme(): ColorScheme =
    darkColorScheme(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        secondary = gold,
        onSecondary = onGold,
        secondaryContainer = goldContainer,
        onSecondaryContainer = onGoldContainer,
        tertiary = cyan,
        onTertiary = onCyan,
        background = bgBottom,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textMuted,
        surfaceContainer = surfaceVariant,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainerLowest = surfaceContainerLowest,
        outline = outline,
        outlineVariant = outlineVariant,
        error = error,
        onError = Color(0xFF2A0006),
        errorContainer = Color(0xFF4A121A),
        onErrorContainer = Color(0xFFFFD9DD),
        inverseSurface = textPrimary,
        inverseOnSurface = bgBottom,
        inversePrimary = accent,
    )
