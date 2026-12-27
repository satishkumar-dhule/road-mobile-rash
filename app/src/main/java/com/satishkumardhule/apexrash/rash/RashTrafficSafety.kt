package com.satishkumardhule.apexrash.rash

import kotlin.math.abs

internal enum class LaneObstacleSource {
    TRAFFIC,
    HAZARD
}

internal data class LaneObstacle(
    val id: Int,
    val source: LaneObstacleSource,
    val x: Float,
    val z: Float,
    val branch: RouteBranch,
    /** Maximum lateral distance at which this actor/hazard blocks a lane. */
    val clearance: Float
)

internal val RASH_LANE_CENTERS = floatArrayOf(-0.75f, -0.25f, 0.25f, 0.75f)
private const val LANE_CLEARANCE_MARGIN = 0.04f

/**
 * Returns the route alternatives that remain available in this forward corridor.
 * Before fork commitment either branch can be chosen; after commitment only that
 * branch is relevant. Outside a fork, only the main route is considered.
 */
internal fun laneRoutesForWindow(
    startZ: Float,
    endZ: Float,
    forks: List<RouteForkZone>,
    activeBranch: RouteBranch
): List<RouteBranch> {
    if (activeBranch != RouteBranch.MAIN) return listOf(activeBranch)
    val forkAhead = forks.any { it.startZ <= endZ && it.endZ >= startZ }
    return if (forkAhead) listOf(RouteBranch.LEFT, RouteBranch.RIGHT) else listOf(RouteBranch.MAIN)
}

/**
 * True when at least one lane is clear on at least one reachable route throughout
 * the sampled longitudinal corridor. Main-route obstacles affect both fork routes;
 * branch-specific obstacles only affect their matching route.
 */
internal fun hasNavigableLane(
    obstacles: List<LaneObstacle>,
    startZ: Float,
    endZ: Float,
    routes: List<RouteBranch>
): Boolean = routes.any { route ->
    RASH_LANE_CENTERS.any { lane ->
        obstacles.none { obstacle ->
            obstacle.z in startZ..endZ &&
                (obstacle.branch == RouteBranch.MAIN || obstacle.branch == route) &&
                abs(obstacle.x - lane) <= obstacle.clearance + LANE_CLEARANCE_MARGIN
        }
    }
}

internal fun laneObstacleForHazard(hazard: RoadHazard): LaneObstacle? {
    val clearance = when (hazard.kind) {
        RoadHazardKind.POTHOLE -> 0.15f
        RoadHazardKind.CATTLE -> 0.20f
        RoadHazardKind.PEDESTRIAN -> 0.17f
        RoadHazardKind.LANDSLIDE -> 0.24f
        RoadHazardKind.BARRICADE -> 0.28f
        // Signals impose a penalty, but do not physically block a lane.
        RoadHazardKind.TRAFFIC_SIGNAL -> return null
        RoadHazardKind.OIL_SLICK -> 0.22f
        RoadHazardKind.SPEED_BREAKER -> 0.36f
        RoadHazardKind.WATER_PUDDLE -> 0.28f
        RoadHazardKind.ROADWORK_ZONE -> 0.26f
        RoadHazardKind.DOG_PACK -> 0.20f
        RoadHazardKind.STUNT_RAMP -> 0.30f
    }
    return LaneObstacle(
        id = hazard.id,
        source = LaneObstacleSource.HAZARD,
        x = hazard.x,
        z = hazard.z,
        branch = hazard.branch,
        clearance = clearance
    )
}

internal fun laneObstacleForTraffic(car: TrafficCar): LaneObstacle = LaneObstacle(
    id = car.id,
    source = LaneObstacleSource.TRAFFIC,
    x = car.x,
    z = car.z,
    branch = car.branch,
    clearance = 0.21f
)
