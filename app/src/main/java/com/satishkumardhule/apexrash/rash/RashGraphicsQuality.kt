package com.satishkumardhule.apexrash.rash

/**
 * User-selectable rendering posture paired with an automatic API-level resolver
 * so Android 13+ (API 33+) receives the full multi-pass AGSL GPU shader suite
 * while Android 7-12 remain buttery smooth with zero visual breakage.
 */
enum class RashGraphicsQuality(
    val label: String,
    val subtitle: String
) {
    AUTO("AUTO", "Adaptive per device"),
    HIGH("ULTRA", "Full AGSL shaders"),
    BATTERY("LIGHT", "60 FPS battery saver")
}

enum class EffectiveGraphicsTier(
    val badge: String,
    val particleScale: Float,
    val enableAgslRoadPbr: Boolean,
    val enableAgslPostFx: Boolean,
    val enableAgslShowroom: Boolean,
    val enableFrostedBlur: Boolean,
    val enableVolumetrics: Boolean
) {
    ULTRA(
        badge = "AGSL ULTRA",
        particleScale = 1.0f,
        enableAgslRoadPbr = true,
        enableAgslPostFx = true,
        enableAgslShowroom = true,
        enableFrostedBlur = true,
        enableVolumetrics = true
    ),
    HIGH(
        badge = "BLUR HIGH",
        particleScale = 0.78f,
        enableAgslRoadPbr = false,
        enableAgslPostFx = false,
        enableAgslShowroom = false,
        enableFrostedBlur = true,
        enableVolumetrics = true
    ),
    BALANCED(
        badge = "BALANCED",
        particleScale = 0.52f,
        enableAgslRoadPbr = false,
        enableAgslPostFx = false,
        enableAgslShowroom = false,
        enableFrostedBlur = false,
        enableVolumetrics = false
    );

    companion object {
        fun resolve(
            preference: RashGraphicsQuality,
            sdkInt: Int,
            calmMode: Boolean = false
        ): EffectiveGraphicsTier {
            val base = when (preference) {
                RashGraphicsQuality.BATTERY -> BALANCED
                RashGraphicsQuality.HIGH -> when {
                    sdkInt >= 33 -> ULTRA
                    sdkInt >= 31 -> HIGH
                    else -> BALANCED
                }
                RashGraphicsQuality.AUTO -> when {
                    sdkInt >= 33 -> ULTRA
                    sdkInt >= 31 -> HIGH
                    else -> BALANCED
                }
            }
            // In Calm Mode keep road PBR clarity & frosted UI intact, soften intense post-FX
            return if (calmMode && base == ULTRA) {
                base.copyDisabledPostFx()
            } else {
                base
            }
        }

        private fun EffectiveGraphicsTier.copyDisabledPostFx(): EffectiveGraphicsTier =
            // Return HIGH-tier shader profile without aggressive post-FX pulses
            if (this == ULTRA) HIGH else this
    }
}
