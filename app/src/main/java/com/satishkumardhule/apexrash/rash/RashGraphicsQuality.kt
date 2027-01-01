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

    fun stepDown(): EffectiveGraphicsTier = when (this) {
        ULTRA -> HIGH
        HIGH -> BALANCED
        BALANCED -> BALANCED
    }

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
            return if (calmMode && base == ULTRA) {
                base.copyDisabledPostFx()
            } else {
                base
            }
        }

        private fun EffectiveGraphicsTier.copyDisabledPostFx(): EffectiveGraphicsTier =
            if (this == ULTRA) HIGH else this
    }
}

/**
 * Zero-allocation rolling 60-frame P95 frame-time watchdog for 4 GB RAM mid-range phones.
 * Automatically steps down [EffectiveGraphicsTier] if P95 exceeds 22 ms (~45 fps)
 * for 3 consecutive 60-frame windows so gameplay stays silky responsive at 60 fps.
 */
class AdaptiveFrameMonitor(
    initialTier: EffectiveGraphicsTier = EffectiveGraphicsTier.ULTRA,
    private val thresholdMs: Float = DEFAULT_P95_THRESHOLD_MS,
    private val requiredSlowWindows: Int = REQUIRED_SLOW_WINDOWS
) {
    private val window = FloatArray(WINDOW_SIZE)
    private val scratch = FloatArray(WINDOW_SIZE)
    private var cursor = 0
    private var consecutiveSlowWindows = 0

    @Volatile
    var currentTier: EffectiveGraphicsTier = initialTier
        private set

    data class DowngradeEvent(
        val fromTier: EffectiveGraphicsTier,
        val toTier: EffectiveGraphicsTier,
        val p95Ms: Float
    )

    fun reset(tier: EffectiveGraphicsTier) {
        currentTier = tier
        cursor = 0
        consecutiveSlowWindows = 0
    }

    /**
     * Records a single frame duration in milliseconds with zero heap allocations.
     * Returns a [DowngradeEvent] only when an automatic tier downgrade occurs.
     */
    fun recordFrameMs(frameMs: Float): DowngradeEvent? {
        if (frameMs <= 0f || frameMs > 250f) return null
        window[cursor] = frameMs
        cursor++
        if (cursor < WINDOW_SIZE) return null
        cursor = 0

        System.arraycopy(window, 0, scratch, 0, WINDOW_SIZE)
        scratch.sort()
        val p95 = scratch[P95_INDEX]

        if (p95 > thresholdMs) {
            consecutiveSlowWindows++
            if (consecutiveSlowWindows >= requiredSlowWindows) {
                consecutiveSlowWindows = 0
                val next = currentTier.stepDown()
                if (next != currentTier) {
                    val from = currentTier
                    currentTier = next
                    return DowngradeEvent(fromTier = from, toTier = next, p95Ms = p95)
                }
            }
        } else {
            consecutiveSlowWindows = 0
        }
        return null
    }

    companion object {
        const val WINDOW_SIZE = 60
        private const val P95_INDEX = 56 // 95th percentile in sorted 60-sample array
        const val DEFAULT_P95_THRESHOLD_MS = 22.0f
        const val REQUIRED_SLOW_WINDOWS = 3
    }
}
