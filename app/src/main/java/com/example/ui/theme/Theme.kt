package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColors = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyLightContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = SkyBluePrimary,
    onSecondary = Color.White,
    secondaryContainer = SkyBlueSoft,
    onSecondaryContainer = NavyPrimary,
    tertiary = TealSuccess,
    onTertiary = Color.White,
    tertiaryContainer = TealSoftContainer,
    onTertiaryContainer = TealDarkContainer,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerRedSoft,
    onErrorContainer = DangerRed,
    background = SurfaceCanvasLight,
    onBackground = OnSurfaceDark,
    surface = SurfaceCardLight,
    onSurface = OnSurfaceDark,
    surfaceVariant = NeutralSlateLight,
    onSurfaceVariant = NeutralSlate,
    outline = BorderSubtleLight,
    outlineVariant = Color(0xFFCBD5E1)
)

private val DarkColors = darkColorScheme(
    primary = SkyBlueBright,
    onPrimary = NavyDeep,
    primaryContainer = NavyContainer,
    onPrimaryContainer = Color.White,
    secondary = TealBright,
    onSecondary = NavyDeep,
    secondaryContainer = TealDarkContainer,
    onSecondaryContainer = TealSoftContainer,
    tertiary = SkyBlueBright,
    onTertiary = NavyDeep,
    tertiaryContainer = Color(0xFF0C3559),
    onTertiaryContainer = SkyBlueSoft,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = DangerRedDarkContainer,
    onErrorContainer = DangerRedSoft,
    background = SurfaceCanvasDark,
    onBackground = OnSurfaceLight,
    surface = SurfaceCardDark,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceElevatedDark,
    onSurfaceVariant = OnSurfaceMutedDark,
    outline = BorderSubtleDark,
    outlineVariant = Color(0xFF334155)
)

val GstShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun GstManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GstTypography,
        shapes = GstShapes,
        content = content
    )
}
