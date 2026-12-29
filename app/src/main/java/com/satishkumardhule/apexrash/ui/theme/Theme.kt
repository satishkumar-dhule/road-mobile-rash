package com.satishkumardhule.apexrash.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexRashColorScheme = darkColorScheme(
    primary = RashMagenta,
    onPrimary = RashInk,
    primaryContainer = RashMagentaSurface,
    onPrimaryContainer = RashMagentaSoft,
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
    small = CutCornerShape(4.dp),
    medium = CutCornerShape(8.dp),
    large = CutCornerShape(12.dp),
    extraLarge = CutCornerShape(16.dp)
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
