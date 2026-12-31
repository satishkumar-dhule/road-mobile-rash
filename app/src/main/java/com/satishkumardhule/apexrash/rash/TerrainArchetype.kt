package com.satishkumardhule.apexrash.rash

/**
 * Shared single-source-of-truth terrain archetype defining RADICALLY distinct
 * 3D landmarks, road geometry, handling physics, weather particles, camera FOV,
 * and tire spray color across all 56 world circuits.
 */
enum class TerrainArchetype(
    val shortBadge: String,
    val handlingTip: String,
    // Handling & Physics multipliers
    val gripScale: Float,
    val brakeScale: Float,
    val turnInScale: Float,
    val driftSlipScale: Float,
    val driftEngageRate: Float,
    val driftRecoveryScale: Float,
    val driftChargeScale: Float,
    val speedBonusMult: Float,
    val dragScale: Float,
    val offRoadDragRate: Float,
    val washboardAmp: Float,
    val crosswindAmp: Float,
    // 3D Terrain silhouette & camera feel
    val hillHeightScale: Float,
    val fovOffsetDeg: Float,
    // Tire smoke / spray RGB
    val sprayR: Float,
    val sprayG: Float,
    val sprayB: Float,
    // Whether to suppress left jersey barriers (e.g. wide-open salt flats)
    val openShoulders: Boolean
) {
    CITY_NEON(
        shortBadge = "RAZOR GRIP",
        handlingTip = "SHARP TURN-IN • SNAP DRIFTS",
        gripScale = 1.04f,
        brakeScale = 1.12f,
        turnInScale = 1.24f,
        driftSlipScale = 0.96f,
        driftEngageRate = 7.8f,
        driftRecoveryScale = 1.28f,
        driftChargeScale = 1.15f,
        speedBonusMult = 1.04f,
        dragScale = 0.95f,
        offRoadDragRate = 0.22f,
        washboardAmp = 0.004f,
        crosswindAmp = 0.0f,
        hillHeightScale = 0.26f,
        fovOffsetDeg = 4.5f,
        sprayR = 0.72f, sprayG = 0.86f, sprayB = 0.98f,
        openShoulders = false
    ),
    DESERT_CANYON(
        shortBadge = "SAND GUSTS",
        handlingTip = "WIDE DRIFTS • CROSSWIND",
        gripScale = 0.82f,
        brakeScale = 0.84f,
        turnInScale = 0.92f,
        driftSlipScale = 1.28f,
        driftEngageRate = 5.4f,
        driftRecoveryScale = 0.78f,
        driftChargeScale = 1.30f,
        speedBonusMult = 1.00f,
        dragScale = 1.06f,
        offRoadDragRate = 0.34f,
        washboardAmp = 0.016f,
        crosswindAmp = 0.22f,
        hillHeightScale = 1.95f,
        fovOffsetDeg = 2.0f,
        sprayR = 0.92f, sprayG = 0.72f, sprayB = 0.44f,
        openShoulders = false
    ),
    ALPINE_SNOW(
        shortBadge = "LOW-GRIP ICE",
        handlingTip = "LONG SLIDES • EARLY BRAKE",
        gripScale = 0.66f,
        brakeScale = 0.66f,
        turnInScale = 0.76f,
        driftSlipScale = 1.48f,
        driftEngageRate = 4.2f,
        driftRecoveryScale = 0.52f,
        driftChargeScale = 1.35f,
        speedBonusMult = 0.98f,
        dragScale = 0.98f,
        offRoadDragRate = 0.38f,
        washboardAmp = 0.010f,
        crosswindAmp = 0.26f,
        hillHeightScale = 2.25f,
        fovOffsetDeg = 0.5f,
        sprayR = 0.94f, sprayG = 0.97f, sprayB = 1.00f,
        openShoulders = false
    ),
    TROPICAL_JUNGLE(
        shortBadge = "SLICK WET",
        handlingTip = "HYDROPLANE • SWEEP CURVES",
        gripScale = 0.78f,
        brakeScale = 0.78f,
        turnInScale = 0.96f,
        driftSlipScale = 1.22f,
        driftEngageRate = 5.8f,
        driftRecoveryScale = 0.76f,
        driftChargeScale = 1.22f,
        speedBonusMult = 0.99f,
        dragScale = 1.04f,
        offRoadDragRate = 0.36f,
        washboardAmp = 0.014f,
        crosswindAmp = 0.10f,
        hillHeightScale = 1.42f,
        fovOffsetDeg = 1.5f,
        sprayR = 0.76f, sprayG = 0.90f, sprayB = 0.96f,
        openShoulders = false
    ),
    RALLY_DIRT(
        shortBadge = "LOOSE RALLY",
        handlingTip = "FAST DRIFT CHARGE • BUMPY",
        gripScale = 0.74f,
        brakeScale = 0.76f,
        turnInScale = 1.12f,
        driftSlipScale = 1.42f,
        driftEngageRate = 7.2f,
        driftRecoveryScale = 0.68f,
        driftChargeScale = 1.58f,
        speedBonusMult = 0.96f,
        dragScale = 1.14f,
        offRoadDragRate = 0.24f,
        washboardAmp = 0.032f,
        crosswindAmp = 0.08f,
        hillHeightScale = 1.62f,
        fovOffsetDeg = -1.5f,
        sprayR = 0.84f, sprayG = 0.56f, sprayB = 0.36f,
        openShoulders = false
    ),
    SALT_SPEEDWAY(
        shortBadge = "HYPER SPEED",
        handlingTip = "+15% TOP SPEED • OPEN PAN",
        gripScale = 1.06f,
        brakeScale = 0.92f,
        turnInScale = 1.04f,
        driftSlipScale = 1.16f,
        driftEngageRate = 4.8f,
        driftRecoveryScale = 0.88f,
        driftChargeScale = 1.20f,
        speedBonusMult = 1.15f,
        dragScale = 0.72f,
        offRoadDragRate = 0.08f,
        washboardAmp = 0.0f,
        crosswindAmp = 0.16f,
        hillHeightScale = 0.12f,
        fovOffsetDeg = 7.5f,
        sprayR = 0.92f, sprayG = 0.96f, sprayB = 1.00f,
        openShoulders = true
    );

    companion object {
        fun forTrack(track: RashTrack): TerrainArchetype {
            val label = track.surfaceLabel.uppercase()
            val name = track.name.uppercase()
            val b = track.biome
            return when {
                label.contains("SALT") && name.contains("FLAT") -> SALT_SPEEDWAY
                b.weather == RashWeather.SNOW || label.contains("SNOW") || label.contains("ICE") || label.contains("GLACIER") || label.contains("FROST") -> ALPINE_SNOW
                b.isNight && (track.isUrban || b.wetAsphalt || label.contains("NEON") || label.contains("NIGHT") || label.contains("GOLD") || label.contains("EXPRESS") || label.contains("HYPER")) -> CITY_NEON
                track.isUrban && !b.isNight && track.dirtAmount < 0.35f && b.weather != RashWeather.DUST -> CITY_NEON
                track.dirtAmount >= 0.68f && !b.wetAsphalt && !track.isDesert -> RALLY_DIRT
                label.contains("CLAY") || label.contains("COBBLE") || label.contains("POTHOLE") || label.contains("ASH") -> RALLY_DIRT
                b.weather == RashWeather.DUST || track.isDesert || label.contains("SAND") || label.contains("DESERT") || label.contains("DUST") -> DESERT_CANYON
                track.isTropical || b.hasOceanLeft || b.weather == RashWeather.RAIN || b.wetAsphalt -> TROPICAL_JUNGLE
                else -> CITY_NEON
            }
        }
    }
}
