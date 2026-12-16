package com.toonmaker.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Colours from the ToonMaker visual blueprint: deep navy with violet and blue accents. */
object ToonColors {
    val Night = Color(0xFF0B0A24)
    val Surface = Color(0xFF16143A)
    val SurfaceHigh = Color(0xFF221F52)
    val Outline = Color(0xFF3A3577)
    val Violet = Color(0xFF7C4DFF)
    val VioletLight = Color(0xFFB39DFF)
    val Blue = Color(0xFF3D7BFF)
    val Pink = Color(0xFFE040FB)
    val Gold = Color(0xFFFFC542)
    val Green = Color(0xFF3DDC84)
    val TextPrimary = Color(0xFFF4F2FF)
    val TextSecondary = Color(0xFFB7B3E0)
    val Error = Color(0xFFFF6B81)

    /** Per-track colours on the timeline. */
    val VideoTrack = Color(0xFF4CAF50)
    val CharacterTrack = Color(0xFF3D7BFF)
    val VoiceTrack = Color(0xFFFFB300)
    val MusicTrack = Color(0xFF9C6BFF)
    val TextTrack = Color(0xFF2E9BFF)
    val OtherTrack = Color(0xFF5C6BC0)

    val PrimaryGradient = Brush.horizontalGradient(listOf(Violet, Pink))
    val CardGradient = Brush.linearGradient(listOf(SurfaceHigh, Surface))
    val BackgroundGradient = Brush.verticalGradient(listOf(Color(0xFF1A1050), Night))
}

private val colorScheme = darkColorScheme(
    primary = ToonColors.Violet,
    onPrimary = Color.White,
    primaryContainer = ToonColors.SurfaceHigh,
    onPrimaryContainer = ToonColors.TextPrimary,
    secondary = ToonColors.Blue,
    onSecondary = Color.White,
    tertiary = ToonColors.Pink,
    background = ToonColors.Night,
    onBackground = ToonColors.TextPrimary,
    surface = ToonColors.Surface,
    onSurface = ToonColors.TextPrimary,
    surfaceVariant = ToonColors.SurfaceHigh,
    onSurfaceVariant = ToonColors.TextSecondary,
    surfaceContainer = ToonColors.Surface,
    surfaceContainerHigh = ToonColors.SurfaceHigh,
    outline = ToonColors.Outline,
    error = ToonColors.Error,
)

private val typography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun ToonMakerTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, typography = typography, content = content)
}
