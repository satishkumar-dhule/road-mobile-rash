package com.satishkumardhule.apexrash.ui.theme

import androidx.compose.ui.graphics.Color

// Apex Rash — Obsidian Cyberpunk Neon Palette
// Surface hierarchy: Void -> Surface -> Elevated -> Highlight -> Border
val RashVoid = Color(0xFF04050B)
val RashSurface = Color(0xFF090C18)
val RashSurfaceElevated = Color(0xFF0F1426)
val RashSurfaceHighlight = Color(0xFF161E38)
val RashSurfaceHighest = Color(0xFF1E284A)
val RashSurfaceGlass = Color(0xE6070A14)
val RashBorder = Color(0xFF243252)
val RashBorderSubtle = Color(0x3600F0FF)
val RashBorderBright = Color(0x7000F0FF)

// Primary Cyber Magenta / Ignite — adrenaline, launch, RACE CTA (>= 5.6:1 with RashInk)
val RashMagenta = Color(0xFFFF2A85)
val RashMagentaSoft = Color(0xFFFF6FB0)
val RashMagentaSurface = Color(0xFF2B0B1E)
val RashHotOrange = RashMagenta
val RashAmber = RashMagenta
val RashAmberBright = RashMagentaSoft
val RashEmber = Color(0xFFFF3D8E)
val RashEmberSoft = Color(0xFFFF78B5)
val RashEmberSurface = RashMagentaSurface
val RashInk = Color(0xFF0D0208)

// Electric Violet — holo secondary glow, synthwave atmosphere
val RashViolet = Color(0xFF9D4EDD)
val RashVioletSoft = Color(0xFFC77DFF)
val RashVioletSurface = Color(0xFF1C0E32)

// Hyper Cyan — speed, boost, telemetry, primary HUD rim (> 12:1 with RashNitroInk)
val RashCyan = Color(0xFF00F0FF)
val RashCyanSoft = Color(0xFF56F6FF)
val RashCyanSurface = Color(0xFF06202E)
val RashNitroInk = Color(0xFF021620)

// Cyber Gold — podium, cash, difficulty overdrive, boss duels
val RashGold = Color(0xFFFFD23F)
val RashGoldBright = Color(0xFFFFE57F)
val RashGoldSurface = Color(0xFF291E05)

// Acid Mint — ready, owned, clean drift, GO!
val RashGreen = Color(0xFF28FF9E)
val RashGreenBorder = Color(0xFF1BE088)
val RashGreenSurface = Color(0xFF072419)

// Laser Crimson — oncoming danger, busted, nightmare tier, heat stars
val RashCrimson = Color(0xFFFF1E42)
val RashCrimsonSoft = Color(0xFFFF6B85)
val RashRed = Color(0xFFFF3355)
val RashDangerSurface = Color(0xFF2B0B14)

// Disabled states
val RashDisabledSurface = Color(0xFF151C30)
val RashDisabledInk = Color(0xFF8396B5)

// High-Contrast Typography Ink (>= 5.4:1 on all core dark surfaces)
val TextPrimary = Color(0xFFF5FAFF)
val TextSecondary = Color(0xFFC4D6EE)
val TextMuted = Color(0xFF8EA3C2)
val TextDisabled = Color(0xFF556782)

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
