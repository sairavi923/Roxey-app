package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val RoxyDarkColorScheme = darkColorScheme(
    primary = RoxyVioletBright,
    onPrimary = VoidBlack,
    primaryContainer = RoxyVioletContainer,
    onPrimaryContainer = RoxyOrchidGlow,
    secondary = RoxyViolet,
    onSecondary = Color.White,
    secondaryContainer = ObsidianSurfaceHighest,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = RoxyTeal,
    onTertiary = VoidBlack,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = VoidBlack,
    surfaceContainerLow = ObsidianBg,
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianSurfaceHighest,
    outline = ObsidianBorder,
    outlineVariant = ObsidianBorder,
    error = RoxyRed,
    onError = VoidBlack,
)

private val RoxyLightColorScheme = lightColorScheme(
    primary = RoxyVioletLightPrimary,
    onPrimary = Color.White,
    primaryContainer = RoxyVioletLightContainer,
    onPrimaryContainer = Color(0xFF280054),
    secondary = RoxyViolet,
    onSecondary = Color.White,
    secondaryContainer = PearlSurfaceHighest,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    background = PearlBg,
    onBackground = TextPrimaryLight,
    surface = PearlSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = PearlSurfaceHigh,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = PearlSurface,
    surfaceContainerLow = PearlBg,
    surfaceContainer = PearlSurfaceHigh,
    surfaceContainerHigh = PearlSurfaceHighest,
    surfaceContainerHighest = Color(0xFFDDD0F0),
    outline = PearlBorder,
    outlineVariant = PearlBorder,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

val RoxyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun RoxyChatTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) RoxyDarkColorScheme else RoxyLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = RoxyShapes,
        content = content,
    )
}
