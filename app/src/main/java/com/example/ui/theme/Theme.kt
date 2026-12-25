package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ApexRashColorScheme = darkColorScheme(
    primary = RashAmber,
    onPrimary = RashInk,
    primaryContainer = RashHotOrange,
    onPrimaryContainer = TextPrimary,
    secondary = RashCyan,
    onSecondary = RashVoid,
    secondaryContainer = RashSurfaceElevated,
    onSecondaryContainer = RashCyanSoft,
    tertiary = RashGreen,
    onTertiary = RashVoid,
    background = RashVoid,
    onBackground = TextPrimary,
    surface = RashSurface,
    onSurface = TextPrimary,
    surfaceVariant = RashSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = RashBorder,
    outlineVariant = RashBorderBright,
    error = RashCrimson,
    onError = TextPrimary
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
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

@Composable
fun CrownRollTheme(
    content: @Composable () -> Unit
) = ApexRashTheme(content = content)
