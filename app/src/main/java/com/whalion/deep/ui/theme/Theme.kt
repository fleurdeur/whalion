package com.whalion.deep.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.whalion.deep.R
import com.whalion.deep.data.Settings

val Abyss = Color(0xFF06121F)
val Trench = Color(0xFF03101A)
val SurfaceWater = Color(0xFF0B2033)
val DeepWater = Color(0xFF0F2B3D)
val KelpLine = Color(0xFF1F4A5A)
val Cyan = Color(0xFF4FE3D0)
val Gold = Color(0xFFE8C46A)
val Cream = Color(0xFFF2E8D5)
val WhaleBlue = Color(0xFF3D9BE9)
val Coral = Color(0xFFE86B5B)
val Mist = Color(0xFF9FC6CE)
val Violet = Color(0xFF8C6BE8)
val SeaGreen = Color(0xFF45C08A)
val Sky = Color(0xFF7FE4E8)
val SkyDeep = Color(0xFF45C9D4)
val Horizon = Color(0xFFD9F7F4)
val WaterTop = Color(0xFF0E3A4D)
val Foam = Color(0xFFF4FFFB)

private val scheme = darkColorScheme(
    primary = Cyan,
    onPrimary = Abyss,
    primaryContainer = DeepWater,
    onPrimaryContainer = Cyan,
    secondary = Gold,
    onSecondary = Abyss,
    secondaryContainer = Color(0xFF2A2A1F),
    onSecondaryContainer = Gold,
    tertiary = Coral,
    onTertiary = Abyss,
    background = Abyss,
    onBackground = Cream,
    surface = SurfaceWater,
    onSurface = Cream,
    surfaceVariant = DeepWater,
    onSurfaceVariant = Mist,
    outline = KelpLine,
    outlineVariant = Color(0xFF143142),
    error = Coral,
    onError = Abyss,
)

val PixelFamily = FontFamily(Font(R.font.press_start_2p, FontWeight.Normal))
val DyslexicFamily = FontFamily(Font(R.font.opendyslexic, FontWeight.Normal))
val PlainFamily = FontFamily.SansSerif

@Composable
fun whaleTypography(settings: Settings): Typography {
    val display = when {
        settings.pixelFont -> PixelFamily
        else -> PlainFamily
    }
    val body = if (settings.dyslexicFont) DyslexicFamily else PlainFamily
    val bodyScale = if (settings.dyslexicFont) 1.08f else 1f
    val lineBoost = if (settings.dyslexicFont) 6 else 0
    return Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = 34.sp,
            lineHeight = 42.sp,
            letterSpacing = 0.06.em,
        ),
        displayMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Normal,
            fontSize = 22.sp,
            lineHeight = 30.sp,
            letterSpacing = 0.04.em,
        ),
        displaySmall = TextStyle(
            fontFamily = display,
            fontSize = 16.sp,
            lineHeight = 24.sp,
            letterSpacing = 0.02.em,
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontSize = 13.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.02.em,
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontSize = 14.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.02.em,
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Bold,
            fontSize = (18 * bodyScale).sp,
            lineHeight = ((24 * bodyScale) + lineBoost).sp,
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Bold,
            fontSize = (15 * bodyScale).sp,
            lineHeight = ((20 * bodyScale) + lineBoost).sp,
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontSize = (17 * bodyScale).sp,
            lineHeight = ((25 * bodyScale) + lineBoost).sp,
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontSize = (15 * bodyScale).sp,
            lineHeight = ((22 * bodyScale) + lineBoost).sp,
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontSize = (13 * bodyScale).sp,
            lineHeight = ((19 * bodyScale) + lineBoost).sp,
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Bold,
            fontSize = (14 * bodyScale).sp,
            lineHeight = ((18 * bodyScale) + lineBoost).sp,
            letterSpacing = 0.06.em,
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (12 * bodyScale).sp,
            lineHeight = ((16 * bodyScale) + lineBoost).sp,
            letterSpacing = 0.08.em,
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = (11 * bodyScale).sp,
            lineHeight = ((15 * bodyScale) + lineBoost).sp,
            letterSpacing = 0.08.em,
        ),
    )
}

@Composable
fun WhalionTheme(settings: Settings, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = scheme,
        typography = whaleTypography(settings),
        content = content,
    )
}