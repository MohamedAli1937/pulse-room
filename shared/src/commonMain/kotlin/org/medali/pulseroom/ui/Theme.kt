package org.medali.pulseroom.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import engine.Status

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class TextScale(val factor: Float, val label: String) {
    SMALL(0.9f, "Small"), NORMAL(1f, "Normal"), LARGE(1.2f, "Large")
}

enum class Accent(val label: String, val color: Color) {
    OCEAN("Ocean", Color(0xFF2563EB)),
    TEAL("Teal", Color(0xFF0D9488)),
    VIOLET("Violet", Color(0xFF7C3AED)),
    ORANGE("Orange", Color(0xFFEA580C)),
    ROSE("Rose", Color(0xFFE11D48)),
    FOREST("Forest", Color(0xFF15803D)),
}

data class UiSettings(
    val accent: Accent = Accent.OCEAN,
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val textScale: TextScale = TextScale.NORMAL,
    val colorBlindSafe: Boolean = false,
)

val LocalUiSettings = staticCompositionLocalOf { UiSettings() }

/** Platforms provide a real implementation so settings survive restarts. */
interface SettingsStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

class MemorySettingsStore : SettingsStore {
    private val map = mutableMapOf<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) { map[key] = value }
}

private inline fun <reified E : Enum<E>> parse(value: String?, default: E): E =
    enumValues<E>().firstOrNull { it.name == value } ?: default

fun loadSettings(store: SettingsStore) = UiSettings(
    accent = parse(store.get("accent"), Accent.OCEAN),
    mode = parse(store.get("mode"), ThemeMode.SYSTEM),
    textScale = parse(store.get("textScale"), TextScale.NORMAL),
    colorBlindSafe = store.get("colorBlind") == "true",
)

fun saveSettings(store: SettingsStore, s: UiSettings) {
    store.put("accent", s.accent.name)
    store.put("mode", s.mode.name)
    store.put("textScale", s.textScale.name)
    store.put("colorBlind", s.colorBlindSafe.toString())
}

@Immutable
class StatusPalette(val gotIt: Color, val unsure: Color, val lost: Color, val none: Color) {
    fun of(status: Status): Color = when (status) {
        Status.GOT_IT -> gotIt
        Status.UNSURE -> unsure
        Status.LOST -> lost
        Status.NEUTRAL -> none
    }
}

fun statusPalette(dark: Boolean, colorBlindSafe: Boolean): StatusPalette = when {
    colorBlindSafe && dark -> StatusPalette(Color(0xFF56B4E9), Color(0xFFF0E442), Color(0xFFE8783A), Color(0xFF6B7280))
    colorBlindSafe -> StatusPalette(Color(0xFF0072B2), Color(0xFFF0E442), Color(0xFFD55E00), Color(0xFF9CA3AF))
    dark -> StatusPalette(Color(0xFF22C55E), Color(0xFFFBBF24), Color(0xFFF87171), Color(0xFF6B7280))
    else -> StatusPalette(Color(0xFF16A34A), Color(0xFFF59E0B), Color(0xFFDC2626), Color(0xFF9CA3AF))
}

val LocalStatusPalette = staticCompositionLocalOf { statusPalette(dark = false, colorBlindSafe = false) }

private fun scheme(accent: Color, dark: Boolean): ColorScheme =
    if (!dark) lightColorScheme(
        primary = accent,
        onPrimary = Color.White,
        primaryContainer = lerp(accent, Color.White, 0.86f),
        onPrimaryContainer = lerp(accent, Color.Black, 0.55f),
        secondary = lerp(accent, Color(0xFF475569), 0.5f),
        onSecondary = Color.White,
        secondaryContainer = lerp(accent, Color.White, 0.92f),
        onSecondaryContainer = lerp(accent, Color.Black, 0.6f),
        background = Color(0xFFF6F7FB),
        onBackground = Color(0xFF111827),
        surface = Color.White,
        onSurface = Color(0xFF111827),
        surfaceVariant = Color(0xFFE8EBF2),
        onSurfaceVariant = Color(0xFF4B5563),
        outline = Color(0xFFCBD2DE),
        error = Color(0xFFDC2626),
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF7F1D1D),
    ) else darkColorScheme(
        primary = lerp(accent, Color.White, 0.3f),
        onPrimary = Color(0xFF0B0F1A),
        primaryContainer = lerp(accent, Color.Black, 0.6f),
        onPrimaryContainer = lerp(accent, Color.White, 0.8f),
        secondary = lerp(accent, Color(0xFFA7B0C0), 0.5f),
        onSecondary = Color(0xFF0B0F1A),
        secondaryContainer = lerp(accent, Color.Black, 0.72f),
        onSecondaryContainer = lerp(accent, Color.White, 0.85f),
        background = Color(0xFF0E1118),
        onBackground = Color(0xFFE5E7EB),
        surface = Color(0xFF171B24),
        onSurface = Color(0xFFE5E7EB),
        surfaceVariant = Color(0xFF252B38),
        onSurfaceVariant = Color(0xFFA7B0C0),
        outline = Color(0xFF3A4254),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF5B1A1A),
        onErrorContainer = Color(0xFFFEE2E2),
    )

private val pulseShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

@Composable
fun PulseTheme(settings: UiSettings, content: @Composable () -> Unit) {
    val dark = when (settings.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * settings.textScale.factor),
        LocalStatusPalette provides statusPalette(dark, settings.colorBlindSafe),
        LocalUiSettings provides settings,
    ) {
        MaterialTheme(colorScheme = scheme(settings.accent.color, dark), shapes = pulseShapes, content = content)
    }
}
