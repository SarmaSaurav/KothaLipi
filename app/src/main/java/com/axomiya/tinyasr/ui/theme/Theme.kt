package com.axomiya.tinyasr.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Warm graphite/paper neutral ramp (low saturation so Assamese text carries the screen).
// Single quiet brand accent: Assam Tea-Leaf Forest. Semantic active-record/error: muted Gamusa Crimson.
private val ForestLight = Color(0xFF1E5B45)
private val ForestDark = Color(0xFF74BFA2)
private val ForestWashLight = Color(0xFFE7F0EC)
private val ForestWashDark = Color(0xFF1E2B25)

private val CrimsonLight = Color(0xFFB43242)
private val CrimsonDark = Color(0xFFE06E7C)
private val CrimsonWashLight = Color(0xFFF6E7E9)
private val CrimsonWashDark = Color(0xFF311D20)

private val AmberWarm = Color(0xFFB08435)

// Light ramp (warm paper)
private val LightBg = Color(0xFFF7F4EE)
private val LightSurface = Color(0xFFFDFBF7)
private val LightRaised = Color(0xFFEEE9DF)
private val LightInk = Color(0xFF1F1B16)
private val LightInkSecondary = Color(0xFF5E554A)
private val LightHairline = Color(0x171F1B16) // ~9% primary ink

// Dark ramp (warm graphite)
private val DarkBg = Color(0xFF151412)
private val DarkSurface = Color(0xFF1C1B19)
private val DarkRaised = Color(0xFF252421)
private val DarkInk = Color(0xFFEDE8DF)
private val DarkInkSecondary = Color(0xFFA7A095)
private val DarkHairline = Color(0x1AEDE8DF) // ~10% primary ink

private val LightColors = lightColorScheme(
    primary = ForestLight,
    onPrimary = Color(0xFFFDFBF7),
    primaryContainer = ForestWashLight,
    onPrimaryContainer = Color(0xFF133A2C),
    secondary = CrimsonLight,
    onSecondary = Color(0xFFFDFBF7),
    secondaryContainer = CrimsonWashLight,
    onSecondaryContainer = Color(0xFF6B1A24),
    tertiary = AmberWarm,
    background = LightBg,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightRaised,
    onSurfaceVariant = LightInkSecondary,
    outline = LightHairline,
    outlineVariant = LightHairline,
    error = CrimsonLight,
    onError = Color(0xFFFDFBF7),
)

private val DarkColors = darkColorScheme(
    primary = ForestDark,
    onPrimary = Color(0xFF0E261D),
    primaryContainer = ForestWashDark,
    onPrimaryContainer = Color(0xFFCDE7DC),
    secondary = CrimsonDark,
    onSecondary = Color(0xFF331015),
    secondaryContainer = CrimsonWashDark,
    onSecondaryContainer = Color(0xFFF5CBD0),
    tertiary = AmberWarm,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkRaised,
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkHairline,
    outlineVariant = DarkHairline,
    error = CrimsonDark,
    onError = Color(0xFF331015),
)

// Calm weights (400 / 500, 600 only for wordmark), generous line height for Assamese matras & conjuncts.
private val KothaLipiTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 19.sp,
        lineHeight = 32.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
        fontFeatureSettings = "tnum",
    ),
)

@Composable
fun AxomiyaVoiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = KothaLipiTypography,
        content = content,
    )
}
