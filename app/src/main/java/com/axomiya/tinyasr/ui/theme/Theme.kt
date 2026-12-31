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

// Assam heritage-inspired palette: Tea-Leaf Forest Green, Gamusa Crimson, warm ivory/charcoal surfaces.
val TeaGreen = Color(0xFF1F5A45)
val TeaGreenDark = Color(0xFF6AB89A)
val TeaGreenContainerLight = Color(0xFFDCEEE6)
val TeaGreenContainerDark = Color(0xFF1C3B2F)

val GamusaCrimson = Color(0xFFB3263A)
val GamusaCrimsonDark = Color(0xFFFF8A98)
val GamusaContainerLight = Color(0xFFFCE7EA)
val GamusaContainerDark = Color(0xFF471A21)

val MugaGold = Color(0xFFC89B3C)

val IvoryBackground = Color(0xFFFAF8F5)
val IvoryCard = Color(0xFFFFFFFF)
val IvorySurfaceVariant = Color(0xFFF1ECE4)
val IvoryOutline = Color(0xFFE2DAD0)
val InkPrimary = Color(0xFF1C1B19)
val InkSecondary = Color(0xFF5D5952)

val CharcoalBackground = Color(0xFF141614)
val CharcoalCard = Color(0xFF1D201D)
val CharcoalSurfaceVariant = Color(0xFF262A26)
val CharcoalOutline = Color(0xFF343A34)
val LightInkPrimary = Color(0xFFF3F0EB)
val LightInkSecondary = Color(0xFFB2ACA3)

private val LightColors = lightColorScheme(
    primary = TeaGreen,
    onPrimary = Color.White,
    primaryContainer = TeaGreenContainerLight,
    onPrimaryContainer = Color(0xFF0E3326),
    secondary = GamusaCrimson,
    onSecondary = Color.White,
    secondaryContainer = GamusaContainerLight,
    onSecondaryContainer = Color(0xFF691220),
    tertiary = MugaGold,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = IvoryCard,
    onSurface = InkPrimary,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = IvoryOutline,
    outlineVariant = IvoryOutline,
    error = GamusaCrimson,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = TeaGreenDark,
    onPrimary = Color(0xFF0B2A1F),
    primaryContainer = TeaGreenContainerDark,
    onPrimaryContainer = Color(0xFFC5E8D9),
    secondary = GamusaCrimsonDark,
    onSecondary = Color(0xFF580D19),
    secondaryContainer = GamusaContainerDark,
    onSecondaryContainer = Color(0xFFFFD6DB),
    tertiary = MugaGold,
    background = CharcoalBackground,
    onBackground = LightInkPrimary,
    surface = CharcoalCard,
    onSurface = LightInkPrimary,
    surfaceVariant = CharcoalSurfaceVariant,
    onSurfaceVariant = LightInkSecondary,
    outline = CharcoalOutline,
    outlineVariant = CharcoalOutline,
    error = GamusaCrimsonDark,
    onError = Color(0xFF4C0E18),
)

// Generous line heights so Assamese matras (ি ী ু ূ ৃ ৈ ৌ) and conjuncts never clip.
private val AxomiyaTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 26.sp,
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
        lineHeight = 22.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
    ),
)

@Composable
fun AxomiyaVoiceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AxomiyaTypography,
        content = content,
    )
}
