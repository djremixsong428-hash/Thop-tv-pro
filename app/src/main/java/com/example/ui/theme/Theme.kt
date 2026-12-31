package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TvDarkColorScheme = darkColorScheme(
    primary = TvPurplePrimary,
    onPrimary = TvTextPrimary,
    primaryContainer = TvCrimsonDark,
    onPrimaryContainer = TvTextPrimary,
    secondary = TvNavPillActiveBg,
    onSecondary = TvNavPillActiveText,
    tertiary = TvPurpleSoft,
    background = TvObsidian,
    onBackground = TvTextPrimary,
    surface = TvSurface,
    onSurface = TvTextPrimary,
    surfaceVariant = TvSurfaceElevated,
    onSurfaceVariant = TvTextSecondary,
    outline = TvCardBorder,
    error = TvCrimson,
    onError = TvTextPrimary
)

private val TvShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MyAndroidTvTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TvDarkColorScheme,
        typography = Typography,
        shapes = TvShapes,
        content = content
    )
}
