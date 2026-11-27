package com.pulseroom.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PulseColors {
    val Paper = Color(0xFFFFFFFF)
    val PaperAlt = Color(0xFFF7F6F3)
    val Hover = Color(0xFFEFEFED)
    val Border = Color(0xFFE9E9E7)
    val Ink = Color(0xFF191919)
    val Text = Color(0xFF37352F)
    val TextMuted = Color(0xFF787774)
    val TextFaint = Color(0xFF9B9A97)

    val DarkPaper = Color(0xFF191919)
    val DarkPaperAlt = Color(0xFF202020)
    val DarkHover = Color(0xFF2C2C2C)
    val DarkBorder = Color(0xFF373737)
    val DarkText = Color(0xFFE6E6E5)
    val DarkTextMuted = Color(0xFF9B9B9B)

    val Blue = Color(0xFF2383E2);   val BlueBg = Color(0xFFDDEBF1)
    val Green = Color(0xFF0F7B6C);  val GreenBg = Color(0xFFDDEDEA)
    val Orange = Color(0xFFD9730D); val OrangeBg = Color(0xFFFAEBDD)
    val Red = Color(0xFFE03E3E);    val RedBg = Color(0xFFFBE4E4)
    val Purple = Color(0xFF6940A5); val PurpleBg = Color(0xFFEAE4F2)
    val Pink = Color(0xFFAD1A72);   val PinkBg = Color(0xFFF5E0E9)
    val Yellow = Color(0xFFDFAB01); val YellowBg = Color(0xFFFBF3DB)

    val Following = Green      
    val Drifting = Orange     
    val Lost = Red             
}

private val Light = lightColorScheme(
    primary = PulseColors.Ink, onPrimary = Color.White,
    secondary = PulseColors.Blue, onSecondary = Color.White,
    background = PulseColors.Paper, onBackground = PulseColors.Text,
    surface = PulseColors.Paper, onSurface = PulseColors.Text,
    surfaceVariant = PulseColors.PaperAlt, onSurfaceVariant = PulseColors.TextMuted,
    outline = PulseColors.Border, error = PulseColors.Red,
)

private val Dark = darkColorScheme(
    primary = Color.White, onPrimary = PulseColors.DarkPaper,
    secondary = Color(0xFF529CCA), onSecondary = PulseColors.DarkPaper,
    background = PulseColors.DarkPaper, onBackground = PulseColors.DarkText,
    surface = PulseColors.DarkPaper, onSurface = PulseColors.DarkText,
    surfaceVariant = PulseColors.DarkPaperAlt, onSurfaceVariant = PulseColors.DarkTextMuted,
    outline = PulseColors.DarkBorder, error = Color(0xFFFF7369),
)

val PulseFont = FontFamily.SansSerif

private val PulseTypography = Typography(
    displayLarge = TextStyle(fontFamily = PulseFont, fontWeight = FontWeight.Bold, fontSize = 40.sp, letterSpacing = (-1).sp),
    headlineMedium = TextStyle(fontFamily = PulseFont, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, letterSpacing = (-0.5).sp),
    titleMedium = TextStyle(fontFamily = PulseFont, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyLarge = TextStyle(fontFamily = PulseFont, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = PulseFont, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = PulseFont, fontWeight = FontWeight.Medium, fontSize = 12.sp),
)

private val PulseShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
)

@Composable
fun PulseRoomTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = PulseTypography,
        shapes = PulseShapes,
        content = content,
    )
}
