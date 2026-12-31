package com.satishkumardhule.apexrash.rash

import kotlin.math.abs

/**
 * Single source of truth for Signal Trap 4-lane highway geometry, vehicle collision bounds,
 * and barrier-clamped lateral player movement.
 */
object GameConstants {
    const val LANE_COUNT = 4
    const val LANE_WIDTH = 3.55f // meters per lane

    // Total playable 4-lane asphalt half-width = (4 * 3.55) / 2 = 7.10m
    const val ROAD_HALF_WIDTH = (LANE_COUNT * LANE_WIDTH) * 0.5f

    // Concrete shoulder margin outside the solid white edge stripe
    const val SHOULDER_WIDTH = 0.65f

    // Inner collision faces of the left & right concrete Jersey barriers (in world meters)
    const val BARRIER_INNER_X_LEFT = -(ROAD_HALF_WIDTH + SHOULDER_WIDTH)  // -7.75m
    const val BARRIER_INNER_X_RIGHT = (ROAD_HALF_WIDTH + SHOULDER_WIDTH)  // +7.75m
    const val BARRIER_CENTER_OFFSET = ROAD_HALF_WIDTH + SHOULDER_WIDTH + 0.36f // 8.11m

    // Sculpted sedan half-width (wheel outer face = 0.98m track + 0.22m half-tire = 1.20m)
    const val PLAYER_HALF_WIDTH = 1.20f
    const val BARRIER_SAFETY_MARGIN = 0.15f

    // Solid yellow left line right edge sits at -6.333m in world X; solid white right line left edge at +6.333m.
    // Clamp player center at -4.77f so leftmost wheel (-4.77 - 1.20 = -5.97m) stays >= +0.35m clear of -6.333m!
    const val PLAYER_MIN_WORLD_X = -4.77f
    const val PLAYER_MAX_WORLD_X = 4.77f

    // Normalized [-1..1] highway coordinates used by physics & simulation
    const val PLAYER_MIN_X = PLAYER_MIN_WORLD_X / ROAD_HALF_WIDTH // -0.6718f
    const val PLAYER_MAX_X = PLAYER_MAX_WORLD_X / ROAD_HALF_WIDTH // +0.6718f

    // 5th Exit Deceleration Lane widening & approach window (opens clearly from 120m down to 0m)
    const val EXIT_LANE_WIDTH = 4.20f
    const val EXIT_RAMP_APPROACH_M = 120f
    const val EXIT_RAMP_TAIL_M = 20f
    const val EXIT_PLAYER_MAX_WORLD_X =
        BARRIER_INNER_X_RIGHT + EXIT_LANE_WIDTH - PLAYER_HALF_WIDTH - BARRIER_SAFETY_MARGIN
    const val EXIT_PLAYER_MAX_X = EXIT_PLAYER_MAX_WORLD_X / ROAD_HALF_WIDTH
    const val EXIT_PLAYER_MIN_X = -EXIT_PLAYER_MAX_X

    // Exact centerlines of the 4 one-way highway lanes strictly inside clamped tire bounds
    val LANE_CENTERS_NORM = floatArrayOf(-0.65f, -0.22f, 0.22f, 0.65f)

    // Traffic object pool & simulation timing guards
    const val TRAFFIC_POOL_CAPACITY = 7
    const val FRAME_ONE_MIN_SPAWN_M = 15f
    const val FRAME_ONE_MAX_SPAWN_M = 140f
    const val MAX_CLAMP_DT = 0.05f
    const val HUD_EMIT_INTERVAL_NS = 50_000_000L // ~20 Hz Compose HUD StateFlow throttle

    // Pass A: Closed scenic highway loop, Laps, Bypass Exits & Highway Powerup Pills
    const val LAP_LENGTH_M = 2400f
    const val DEFAULT_TOTAL_LAPS = 3
    const val SECTORS_PER_LAP = 3
    const val BYPASS_LOOP_TIME_BONUS_M = 180f
    const val REROUTE_BANNER_SEC = 1.60f
    const val NITRO_PICKUP_CAPACITY = 6
    const val NITRO_PICKUP_REFILL = 0.38f
    const val HEALTH_PICKUP_FRACTION = 0.35f
    const val STEALTH_PILL_GRACE_SEC = 6.0f
    const val NITRO_TOP_SPEED_BONUS_MPH = 35f

    // Pass A & B: Player Integrity / Damage & Slow-Mo Wreck Sequence
    const val WRECKED_SLOWMO_SEC = 1.80f
    const val SIDE_SWIPE_SELF_DAMAGE_MAX = 4
    const val DAMAGE_SMOKE_LIGHT_PCT = 0.60f
    const val DAMAGE_SMOKE_HEAVY_PCT = 0.30f

    // Pass B: 3-Level Heat Meter, Police Interceptor Pool & Busted Mechanic
    const val POLICE_POOL_CAPACITY = 3
    const val HEAT_SPEED_THRESHOLD_MPH = 75f
    const val POLICE_BUST_RANGE_M = 7.0f
    const val POLICE_BUST_ESCAPE_M = 12.0f
    const val POLICE_BUST_SPEED_THRESHOLD_MPH = 20f
    const val POLICE_ESCAPE_SPEED_MPH = 25f
    const val POLICE_BUST_FILL_SEC = 2.50f
    const val POLICE_BUST_DRAIN_SEC = 1.15f
    const val BUSTED_SLOWMO_SEC = 1.60f
    const val POLICE_TAKEDOWN_BONUS_CASH = 500
    const val POLICE_EVADED_BONUS_CASH = 300

    /**
     * Computes the active [minX, maxX] normalized lateral bounds for the player sedan.
     * Expands cleanly into the 5th deceleration lane across the 120m..0m exit ramp opening.
     */
    fun computePlayerLateralBounds(
        exitObjective: ExitObjective?,
        playerZ: Float
    ): Pair<Float, Float> {
        if (exitObjective == null) return PLAYER_MIN_X to PLAYER_MAX_X
        val distToExit = exitObjective.exitZ - playerZ
        if (distToExit !in -EXIT_RAMP_TAIL_M..EXIT_RAMP_APPROACH_M) {
            return PLAYER_MIN_X to PLAYER_MAX_X
        }
        val taper = when {
            distToExit > EXIT_RAMP_APPROACH_M - 28f ->
                ((EXIT_RAMP_APPROACH_M - distToExit) / 28f).coerceIn(0f, 1f)
            distToExit < -EXIT_RAMP_TAIL_M + 10f ->
                ((distToExit + EXIT_RAMP_TAIL_M) / 10f).coerceIn(0f, 1f)
            else -> 1f
        }
        return if (exitObjective.isRightSide) {
            val maxRight = PLAYER_MAX_X + (EXIT_PLAYER_MAX_X - PLAYER_MAX_X) * taper
            PLAYER_MIN_X to maxRight
        } else {
            val minLeft = PLAYER_MIN_X + (EXIT_PLAYER_MIN_X - PLAYER_MIN_X) * taper
            minLeft to PLAYER_MAX_X
        }
    }

    /** Returns true if a given world X half-width extent stays strictly inside the barriers. */
    fun isStrictlyInsideBarriers(normX: Float): Boolean {
        val worldX = normX * ROAD_HALF_WIDTH
        return (worldX - PLAYER_HALF_WIDTH) >= BARRIER_INNER_X_LEFT + BARRIER_SAFETY_MARGIN - 1e-4f &&
            (worldX + PLAYER_HALF_WIDTH) <= BARRIER_INNER_X_RIGHT - BARRIER_SAFETY_MARGIN + 1e-4f
    }

    /** Maps a normalized X coordinate to nearest 4-lane index (0..3). */
    fun nearestLaneIndex(normX: Float): Int {
        var best = 0
        var bestDist = Float.MAX_VALUE
        for (i in LANE_CENTERS_NORM.indices) {
            val d = abs(normX - LANE_CENTERS_NORM[i])
            if (d < bestDist) {
                bestDist = d
                best = i
            }
        }
        return best
    }

    // Visual-matched outer bounds (wheel outer faces / trailer walls divided by ROAD_HALF_WIDTH = 7.10m)
    const val PLAYER_COL_HALF_W_NORM = 0.172f
    const val PLAYER_COL_HALF_LEN_M = 2.35f
    const val PLAYER_MASS = 1.0f

    const val RIVAL_COL_HALF_W_NORM = 0.172f
    const val RIVAL_COL_HALF_LEN_M = 2.38f
    const val RIVAL_MASS = 1.05f

    const val COP_COL_HALF_W_NORM = 0.172f
    const val COP_COL_HALF_LEN_M = 2.40f
    const val COP_MASS = 1.25f

    // Minimum longitudinal bumper buffer added during hard separation and spawn clearance
    const val MIN_BUMPER_GAP_M = 0.45f
    const val MIN_SIDE_GAP_NORM = 0.015f

    enum class CollisionKind {
        SIDESWIPE,
        REAR_END,
        PIT_MANEUVER,
        NITRO_RAM
    }

    data class VehicleCollisionSpec(
        val halfWidthNorm: Float,
        val halfLengthM: Float,
        val mass: Float,
        val clearanceHeightM: Float,
        val restitution: Float
    )

    fun vehicleCollisionSpec(kind: TrafficKind): VehicleCollisionSpec = when (kind) {
        TrafficKind.HEAVY_TRUCK -> VehicleCollisionSpec(
            halfWidthNorm = 0.192f,
            halfLengthM = 3.60f,
            mass = 3.20f,
            clearanceHeightM = 2.75f,
            restitution = 0.24f
        )
        TrafficKind.VAN -> VehicleCollisionSpec(
            halfWidthNorm = 0.178f,
            halfLengthM = 2.75f,
            mass = 1.55f,
            clearanceHeightM = 1.98f,
            restitution = 0.30f
        )
        TrafficKind.SUV -> VehicleCollisionSpec(
            halfWidthNorm = 0.176f,
            halfLengthM = 2.55f,
            mass = 1.42f,
            clearanceHeightM = 1.65f,
            restitution = 0.34f
        )
        TrafficKind.PICKUP -> VehicleCollisionSpec(
            halfWidthNorm = 0.176f,
            halfLengthM = 2.65f,
            mass = 1.38f,
            clearanceHeightM = 1.65f,
            restitution = 0.32f
        )
        TrafficKind.MUSCLE -> VehicleCollisionSpec(
            halfWidthNorm = 0.172f,
            halfLengthM = 2.38f,
            mass = 1.12f,
            clearanceHeightM = 1.30f,
            restitution = 0.38f
        )
        TrafficKind.SPORTS -> VehicleCollisionSpec(
            halfWidthNorm = 0.170f,
            halfLengthM = 2.32f,
            mass = 0.96f,
            clearanceHeightM = 1.24f,
            restitution = 0.42f
        )
        TrafficKind.TAXI, TrafficKind.SEDAN -> VehicleCollisionSpec(
            halfWidthNorm = 0.172f,
            halfLengthM = 2.38f,
            mass = 1.05f,
            clearanceHeightM = 1.30f,
            restitution = 0.36f
        )
        TrafficKind.BICYCLE, TrafficKind.E_BIKE -> VehicleCollisionSpec(
            halfWidthNorm = 0.088f,
            halfLengthM = 1.15f,
            mass = 0.25f,
            clearanceHeightM = 1.10f,
            restitution = 0.45f
        )
        else -> VehicleCollisionSpec(
            halfWidthNorm = 0.172f,
            halfLengthM = 2.38f,
            mass = 1.05f,
            clearanceHeightM = 1.30f,
            restitution = 0.36f
        )
    }

    data class TrafficCollisionEvent(
        val car: TrafficCar,
        val kind: CollisionKind,
        val pushSide: Float,
        val playerPushOutX: Float,
        val playerSpeedDeltaMph: Float,
        val selfDamage: Int,
        val isTakedown: Boolean,
        val contactXNorm: Float,
        val contactDz: Float,
        val impactSeverity: Float
    )
}

