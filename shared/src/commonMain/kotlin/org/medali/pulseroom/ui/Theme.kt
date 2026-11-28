package org.medali.pulseroom.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import engine.Status
import org.jetbrains.compose.resources.Font
import pulse_room.shared.generated.resources.Res
import pulse_room.shared.generated.resources.inter_bold
import pulse_room.shared.generated.resources.inter_medium
import pulse_room.shared.generated.resources.inter_regular
import pulse_room.shared.generated.resources.inter_semibold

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
        primaryContainer = lerp(accent, Color.White, 0.90f),
        onPrimaryContainer = lerp(accent, Color(0xFF37352F), 0.55f),
        secondary = Color(0xFF37352F),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFF7F6F3),
        onSecondaryContainer = Color(0xFF37352F),
        background = Color(0xFFFFFFFF),
        onBackground = Color(0xFF37352F),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF37352F),
        surfaceVariant = Color(0xFFF1F1EF),
        onSurfaceVariant = Color(0xFF787774),
        outline = Color(0xFFE9E9E7),
        error = Color(0xFFEB5757),
        errorContainer = Color(0xFFFDF2F2),
        onErrorContainer = Color(0xFF9B1C1C),
    ) else darkColorScheme(
        primary = lerp(accent, Color.White, 0.25f),
        onPrimary = Color(0xFF191919),
        primaryContainer = lerp(accent, Color(0xFF191919), 0.72f),
        onPrimaryContainer = Color(0xFFEBEBEA),
        secondary = Color(0xFFD4D4D3),
        onSecondary = Color(0xFF191919),
        secondaryContainer = Color(0xFF252525),
        onSecondaryContainer = Color(0xFFEBEBEA),
        background = Color(0xFF191919),
        onBackground = Color(0xFFEBEBEA),
        surface = Color(0xFF202020),
        onSurface = Color(0xFFEBEBEA),
        surfaceVariant = Color(0xFF2C2C2C),
        onSurfaceVariant = Color(0xFF9B9A97),
        outline = Color(0xFF2F2F2F),
        error = Color(0xFFF87171),
        errorContainer = Color(0xFF362020),
        onErrorContainer = Color(0xFFFECACA),
    )

@Composable
private fun pulseTypography(): Typography {
    val inter = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold),
    )
    return Typography(
        displaySmall = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.75).sp,
        ),
        headlineLarge = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.6).sp,
        ),
        headlineMedium = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Bold,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.5).sp,
        ),
        headlineSmall = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            letterSpacing = (-0.35).sp,
        ),
        titleLarge = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 24.sp,
            letterSpacing = (-0.25).sp,
        ),
        titleMedium = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            letterSpacing = (-0.15).sp,
        ),
        titleSmall = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.sp,
        ),
        labelLarge = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            letterSpacing = 0.sp,
        ),
        labelMedium = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.1.sp,
        ),
        labelSmall = TextStyle(
            fontFamily = inter,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            letterSpacing = 0.1.sp,
        ),
    )
}

private val pulseShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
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
        MaterialTheme(
            colorScheme = scheme(settings.accent.color, dark),
            typography = pulseTypography(),
            shapes = pulseShapes,
            content = content,
        )
    }
}
