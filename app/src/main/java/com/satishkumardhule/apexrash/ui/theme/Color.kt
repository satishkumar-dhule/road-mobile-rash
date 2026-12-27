package com.satishkumardhule.apexrash.ui.theme

import androidx.compose.ui.graphics.Color

// Apex Rash — Gritty Realistic Motorsport Palette
// Surface hierarchy: Obsidian Asphalt -> Gunmetal Slate -> Steel -> Border
val RashVoid = Color(0xFF0B0D10)
val RashSurface = Color(0xFF12161C)
val RashSurfaceElevated = Color(0xFF191F28)
val RashSurfaceHighlight = Color(0xFF232B36)
val RashSurfaceHighest = Color(0xFF2C3644)
val RashSurfaceGlass = Color(0xE010141A)
val RashBorder = Color(0xFF364252)
val RashBorderSubtle = Color(0x3894A3B8)
val RashBorderBright = Color(0x70E5B23A)

// Primary Motorsport Racing Amber / Burnt Orange — launch, adrenaline, RACE CTA (>= 5.6:1 with RashInk)
val RashMagenta = Color(0xFFE8741E)
val RashMagentaSoft = Color(0xFFFF9A4A)
val RashMagentaSurface = Color(0xFF2B180A)
val RashHotOrange = RashMagenta
val RashAmber = RashMagenta
val RashAmberBright = RashMagentaSoft
val RashEmber = Color(0xFFD96418)
val RashEmberSoft = Color(0xFFFFA15A)
val RashEmberSurface = RashMagentaSurface
val RashInk = Color(0xFF120802)

// Brushed Gunmetal / Twilight Slate — steel secondary chrome
val RashViolet = Color(0xFF6E7F94)
val RashVioletSoft = Color(0xFF9FB0C4)
val RashVioletSurface = Color(0xFF1B232E)

// Tactical Steel Blue / Xenon — telemetry, speed, N2O boost (> 7:1 with RashNitroInk)
val RashCyan = Color(0xFF53A9DB)
val RashCyanSoft = Color(0xFF8AC6EB)
val RashCyanSurface = Color(0xFF0E2130)
val RashNitroInk = Color(0xFF06131C)

// Road-Line Amber / Championship Brass — podium, cash, difficulty overdrive, boss duels
val RashGold = Color(0xFFE5B23A)
val RashGoldBright = Color(0xFFF5CE68)
val RashGoldSurface = Color(0xFF2A210B)

// Signal Emerald — ready, owned, clean drift, GO!
val RashGreen = Color(0xFF2FB377)
val RashGreenBorder = Color(0xFF259A65)
val RashGreenSurface = Color(0xFF0C261B)

// Brake-Light / Siren Red — oncoming danger, busted, nightmare tier, heat stars
val RashCrimson = Color(0xFFD9303E)
val RashCrimsonSoft = Color(0xFFF06470)
val RashRed = Color(0xFFE03A48)
val RashDangerSurface = Color(0xFF2A0E12)

// Disabled states
val RashDisabledSurface = Color(0xFF1A2029)
val RashDisabledInk = Color(0xFF8A97A8)

// High-Contrast Typography Ink (>= 5.4:1 on all core dark surfaces)
val TextPrimary = Color(0xFFF2F5F9)
val TextSecondary = Color(0xFFC5CFD9)
val TextMuted = Color(0xFF8E9CAD)
val TextDisabled = Color(0xFF586575)

// Legacy aliases kept for backwards compatibility
val TableVoid = RashVoid
val TableIndigo = RashSurface
val TableSlate = RashSurfaceElevated
val TableBorder = RashBorder
val GoldPrimary = RashGold
val GoldBright = RashGoldBright
val EmeraldPrimary = RashGreenBorder
val ShieldCyan = RashCyanSoft
val CrimsonPrimary = RashCrimson
