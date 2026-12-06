package com.lumicam.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * LUMICAM professional camera palette.
 *
 * Black / graphite surfaces, white technical text, amber selection.
 * No glass, no translucent cyan cards.
 */
object LumicamColors {
    val Black = Color(0xFF050506)
    val Background = Color(0xFF0A0A0C)
    val Surface = Color(0xFF121215)
    val SurfaceRaised = Color(0xFF1A1A1E)
    val SurfaceHigh = Color(0xFF232328)
    val Line = Color(0xFF2C2C33)
    val LineStrong = Color(0xFF3A3A42)

    val Text = Color(0xFFF4F4F5)
    val TextSecondary = Color(0xFFB0B0B8)
    val TextDim = Color(0xFF707078)

    val Amber = Color(0xFFFFB020)
    val AmberDeep = Color(0xFFB87400)
    val AmberOn = Color(0xFF1A1200)

    val Green = Color(0xFF36C46A)
    val Yellow = Color(0xFFF5C542)
    val Red = Color(0xFFE53935)
    val Cyan = Color(0xFF4CC9F0)
}

private val ProColorScheme = darkColorScheme(
    primary = LumicamColors.Amber,
    onPrimary = LumicamColors.AmberOn,
    primaryContainer = LumicamColors.AmberDeep,
    onPrimaryContainer = LumicamColors.Text,
    secondary = LumicamColors.SurfaceHigh,
    onSecondary = LumicamColors.Text,
    tertiary = LumicamColors.Cyan,
    onTertiary = LumicamColors.Black,
    background = LumicamColors.Background,
    onBackground = LumicamColors.Text,
    surface = LumicamColors.Surface,
    onSurface = LumicamColors.Text,
    surfaceVariant = LumicamColors.SurfaceRaised,
    onSurfaceVariant = LumicamColors.TextSecondary,
    outline = LumicamColors.LineStrong,
    error = LumicamColors.Red,
    onError = Color.White
)

private val ProTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 42.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Light,
        fontSize = 32.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        letterSpacing = 0.2.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        letterSpacing = 0.4.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        letterSpacing = 0.4.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 9.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun LumicamTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ProColorScheme,
        typography = ProTypography,
        content = content
    )
}
