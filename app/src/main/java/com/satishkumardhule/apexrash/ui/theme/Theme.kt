package com.satishkumardhule.apexrash.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexRashColorScheme = darkColorScheme(
    primary = RashAmber,
    onPrimary = RashInk,
    primaryContainer = RashEmberSurface,
    onPrimaryContainer = RashAmberBright,
    secondary = RashCyan,
    onSecondary = RashNitroInk,
    secondaryContainer = RashCyanSurface,
    onSecondaryContainer = RashCyan,
    tertiary = RashGreen,
    onTertiary = RashNitroInk,
    tertiaryContainer = RashGreenSurface,
    onTertiaryContainer = RashGreen,
    background = RashVoid,
    onBackground = TextPrimary,
    surface = RashSurface,
    onSurface = TextPrimary,
    surfaceVariant = RashSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = RashVoid,
    surfaceContainerLow = RashSurface,
    surfaceContainer = RashSurfaceElevated,
    surfaceContainerHigh = RashSurfaceHighlight,
    surfaceContainerHighest = RashSurfaceHighest,
    outline = RashBorder,
    outlineVariant = RashBorderBright,
    error = RashCrimson,
    onError = RashVoid,
    errorContainer = RashDangerSurface,
    onErrorContainer = RashCrimsonSoft
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun ApexRashTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ApexRashColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
