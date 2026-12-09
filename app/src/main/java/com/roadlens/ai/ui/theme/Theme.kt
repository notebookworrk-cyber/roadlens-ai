package com.roadlens.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val RoadLensBackground = Color(0xFF0B0F14)
val RoadLensSurface = Color(0xFF111820)
val RoadLensSurfaceVariant = Color(0xFF1B2530)
val RoadLensAccent = Color(0xFF4CC9F0)
val RoadLensGreen = Color(0xFF80ED99)
val RoadLensAmber = Color(0xFFFFC857)
val RoadLensDanger = Color(0xFFFF6B6B)
val RoadLensMuted = Color(0xFF8B9AAB)

private val RoadLensColors = darkColorScheme(
    primary = RoadLensAccent,
    onPrimary = Color(0xFF00343F),
    secondary = RoadLensGreen,
    onSecondary = Color(0xFF00391A),
    tertiary = RoadLensAmber,
    background = RoadLensBackground,
    onBackground = Color(0xFFE6EDF3),
    surface = RoadLensSurface,
    onSurface = Color(0xFFE6EDF3),
    surfaceVariant = RoadLensSurfaceVariant,
    onSurfaceVariant = Color(0xFFB8C6D4),
    outline = Color(0xFF2C3A47),
    error = RoadLensDanger,
)

private val RoadLensTypography = Typography(
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 30.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.8.sp),
)

@Composable
fun RoadLensTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RoadLensColors,
        typography = RoadLensTypography,
        content = content,
    )
}
