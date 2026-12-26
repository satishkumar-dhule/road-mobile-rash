package com.satishkumardhule.apexrash.ui.theme

import androidx.compose.ui.graphics.Color

// Apex Rash — Carbon Midnight-Slate & Electric Motorsport Palette
// Surface hierarchy: Void -> Surface -> Elevated -> Highlight -> Border
val RashVoid = Color(0xFF080B12)
val RashSurface = Color(0xFF0F1521)
val RashSurfaceElevated = Color(0xFF161F30)
val RashSurfaceHighlight = Color(0xFF202C42)
val RashSurfaceHighest = Color(0xFF283750)
val RashSurfaceGlass = Color(0xE00C121E)
val RashBorder = Color(0xFF2C3B55)
val RashBorderSubtle = Color(0x2894A3B8)
val RashBorderBright = Color(0x52E2E8F0)

// Primary Ember / Ignite — adrenaline, launch, RACE CTA
val RashHotOrange = Color(0xFFFF5722)
val RashAmber = Color(0xFFFF6B35)
val RashAmberBright = Color(0xFFFF8A5B)
val RashEmber = RashHotOrange
val RashEmberSoft = RashAmberBright
val RashEmberSurface = Color(0xFF2A1612)
val RashInk = Color(0xFF140B06) // >= 6.1:1 on Ember, >= 12.6:1 on Gold

// Nitro Cyan — speed, boost, electric contrast (> 7:1 with RashNitroInk)
val RashCyan = Color(0xFF00E5FF)
val RashCyanSoft = Color(0xFF38BDF8)
val RashCyanSurface = Color(0xFF0A2232)
val RashNitroInk = Color(0xFF031926) // 11.66:1 on #00E5FF, 8.37:1 on #38BDF8

// Podium Gold — victory, cash milestones, unlocks, boss duels
val RashGold = Color(0xFFFFC93C)
val RashGoldBright = Color(0xFFFACC15)
val RashGoldSurface = Color(0xFF2A210D)

// Emerald / Safe — ready, owned, clean landing, GO!
val RashGreen = Color(0xFF10E89F)
val RashGreenBorder = Color(0xFF22C55E)
val RashGreenSurface = Color(0xFF0B261E)

// Danger / Heat Crimson — oncoming danger, busted, low HP, heat stars
val RashCrimson = Color(0xFFFF3B5C)
val RashCrimsonSoft = Color(0xFFFF708A) // >= 6.2:1 on Elevated/DangerSurface
val RashRed = Color(0xFFFF4D4F)
val RashDangerSurface = Color(0xFF2B121D)

// Disabled states
val RashDisabledSurface = Color(0xFF1B2434)
val RashDisabledInk = Color(0xFF94A3B8)

// High-Contrast Typography Ink (>= 5.4:1 on all core dark surfaces)
val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFFCBD5E1)
val TextMuted = Color(0xFF94A3B8)
val TextDisabled = Color(0xFF64748B)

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
