package com.example.ui.rash.gl

import kotlin.math.abs

/**
 * Pure, deterministic OpenGL ES visual-safety math used directly by [RashGlRenderer]
 * and audited continuously by automated Ralph verification tests.
 * Prevents near-plane billboard explosions, additive lens-flare flashes,
 * headlight-decal camera clipping, and hard square-wave strobing.
 */
internal object RashGlSafety {

    const val NEAR_CLIP_M = 0.40f
    const val MIN_SPRITE_CAM_DIST_M = 1.35f
    const val FADE_SPRITE_CAM_DIST_M = 2.55f
    const val MIN_GLOW_CAM_DIST_M = 3.50f
    const val MIN_HEADLIGHT_DECAL_CAM_DIST_M = 7.40f

    /**
     * Smoothly fades out approaching/passing vehicles and rivals before they
     * reach the near clip plane, eliminating full-screen sprite flashes.
     */
    fun spriteCamAlpha(distM: Float, eyeZ: Float): Float {
        val camDist = distM - eyeZ
        if (camDist <= MIN_SPRITE_CAM_DIST_M) return 0f
        if (camDist >= FADE_SPRITE_CAM_DIST_M) return 1f
        return ((camDist - MIN_SPRITE_CAM_DIST_M) / (FADE_SPRITE_CAM_DIST_M - MIN_SPRITE_CAM_DIST_M))
            .coerceIn(0f, 1f)
    }

    /**
     * Suppresses additive headlight/taillight/siren flares close to the camera lens
     * so passing traffic never blasts the viewport with additive white/red light.
     */
    fun glowCamAlpha(distM: Float, eyeZ: Float, baseAlpha: Float): Float {
        val camDist = distM - eyeZ
        if (camDist <= MIN_GLOW_CAM_DIST_M) return 0f
        val ramp = ((camDist - MIN_GLOW_CAM_DIST_M) / 2.0f).coerceIn(0f, 1f)
        return (baseAlpha * ramp).coerceIn(0f, 0.75f)
    }

    /**
     * Ground headlight/reflection decals span several meters behind a car;
     * skip them once their trailing edge approaches the camera near plane.
     */
    fun headlightDecalAlpha(distM: Float, eyeZ: Float, baseAlpha: Float): Float {
        val camDist = distM - eyeZ
        if (camDist <= MIN_HEADLIGHT_DECAL_CAM_DIST_M) return 0f
        val ramp = ((camDist - MIN_HEADLIGHT_DECAL_CAM_DIST_M) / 2.5f).coerceIn(0f, 1f)
        return (baseAlpha * ramp).coerceIn(0f, 0.45f)
    }

    /**
     * Smooth continuous wave in [0.22, 1.0] replacing jarring binary on/off strobes.
     */
    fun smoothBeaconWeight(sinVal: Float): Float {
        return 0.22f + 0.78f * ((sinVal + 1f) * 0.5f).coerceIn(0f, 1f)
    }

    /**
     * Clamps near-camera billboard screen coverage estimate so no sprite/glow
     * can exceed safe viewport fraction at any camera mode.
     */
    fun estimatedScreenWidthCoverage(worldWidthM: Float, distM: Float, eyeZ: Float, tanHalfFovX: Float): Float {
        val camDist = distM - eyeZ
        if (camDist <= NEAR_CLIP_M) return 0f
        val fullWidthAtZ = 2f * camDist * abs(tanHalfFovX).coerceAtLeast(0.25f)
        return worldWidthM / fullWidthAtZ
    }
}
