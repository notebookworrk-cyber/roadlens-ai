package ai.roadlens.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BrandGreen = Color(0xFF4ADE80)
private val BrandAmber = Color(0xFFFBBF24)
private val DarkBackground = Color(0xFF0B1220)
private val DarkSurface = Color(0xFF111A2E)

private val DarkColors = darkColorScheme(
    primary = BrandGreen,
    secondary = BrandAmber,
    background = DarkBackground,
    surface = DarkSurface
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF15803D),
    secondary = Color(0xFFB45309)
)

/** ROADLENS AI theme. Dark by default (camera-first app); follows the system setting. */
@Composable
fun RoadLensTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
