package com.satishkumardhule.apexrash.ui.rash.gl3d

import com.satishkumardhule.apexrash.rash.ExitObjective
import com.satishkumardhule.apexrash.rash.GameConstants
import com.satishkumardhule.apexrash.rash.RouteForkZone
import com.satishkumardhule.apexrash.rash.TrackSegment
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modular highway ribbon & 5th right-hand exit deceleration lane geometry builder.
 * Computes gentle readable curves, rolling hillsides, and barrier-opening gaps for exits.
 */
object RoadGeometry {

    /**
     * Returns the extra outer lane width (meters) at a distance [distAheadM] from the player
     * for the active exit objective (smoothly opening into a 5th deceleration lane before the exit).
     */
    fun exitExtraWidthAt(
        exitObjective: ExitObjective?,
        playerZ: Float,
        distAheadM: Float
    ): Float {
        if (exitObjective == null) return 0f
        val worldZ = playerZ + distAheadM
        val distToExit = exitObjective.exitZ - worldZ
        if (distToExit !in -GameConstants.EXIT_RAMP_TAIL_M..GameConstants.EXIT_RAMP_APPROACH_M) {
            return 0f
        }
        val taper = when {
            distToExit > GameConstants.EXIT_RAMP_APPROACH_M - 28f ->
                ((GameConstants.EXIT_RAMP_APPROACH_M - distToExit) / 28f).coerceIn(0f, 1f)
            distToExit < -GameConstants.EXIT_RAMP_TAIL_M + 10f ->
                ((distToExit + GameConstants.EXIT_RAMP_TAIL_M) / 10f).coerceIn(0f, 1f)
            else -> 1f
        }
        return GameConstants.EXIT_LANE_WIDTH * taper
    }

    private val EXIT_ARROW_STATIONS = floatArrayOf(82f, 50f, 18f)

    /**
     * Returns the 3 longitudinal offsets (in meters from exitZ: -82m, -50m, -18m)
     * inside the 100m-to-0m approach where bright green `>>>` directional arrows are painted.
     */
    fun exitArrowStationsFromExit(): FloatArray = EXIT_ARROW_STATIONS

    /**
     * Returns the lateral split offset (meters) outward from centerline for each branch of a
     * Y-junction at distance [distAheadM] ahead of the player. Smoothly opens from 0 -> 5.6m -> 0.
     */
    fun forkSplitOffsetAt(
        fork: RouteForkZone?,
        playerZ: Float,
        distAheadM: Float
    ): Float {
        if (fork == null) return 0f
        val wz = playerZ + distAheadM
        if (wz < fork.startZ || wz > fork.endZ) return 0f
        val openSpan = (fork.commitZ + 28f - fork.startZ).coerceAtLeast(35f)
        val closeSpan = 72f
        val maxSplit = 5.6f
        return when {
            wz < fork.startZ + openSpan -> {
                val t = ((wz - fork.startZ) / openSpan).coerceIn(0f, 1f)
                maxSplit * (t * t * (3f - 2f * t))
            }
            wz > fork.endZ - closeSpan -> {
                val t = ((fork.endZ - wz) / closeSpan).coerceIn(0f, 1f)
                maxSplit * (t * t * (3f - 2f * t))
            }
            else -> maxSplit
        }
    }

    /**
     * Populates highway centerline slices, 4-lane ribbon, widened 5th exit deceleration lane,
     * true 3D Y-junction diverging split lanes + median gore island, sharp-bend apex curbs,
     * crisp white diagonal gore chevrons, glowing green guide chevrons (>>>), and rolling hills.
     */
    fun buildHighwayMeshes(
        playerZ: Float,
        segments: List<TrackSegment>,
        exitObjective: ExitObjective?,
        forks: List<RouteForkZone> = emptyList(),
        roadSlices: Int,
        sliceStepM: Float,
        sliceCenterX: FloatArray,
        sliceY: FloatArray,
        sliceYaw: FloatArray,
        roadBuf: FloatArray,
        hillsBuf: FloatArray,
        goreBuf: FloatArray,
        chevronBuf: FloatArray,
        roadMesh: DynamicGlMesh,
        hillsMesh: DynamicGlMesh,
        goreMesh: DynamicGlMesh,
        chevronMesh: DynamicGlMesh,
        hillHeightScale: Float = 1.0f
    ) {
        val baseIdx = (playerZ / 14f).toInt().coerceAtLeast(0)
        val segFrac = ((playerZ / 14f) - baseIdx).coerceIn(0f, 1f)

        var cx = 0f
        var dx = 0f
        sliceCenterX[0] = 0f
        sliceY[0] = 0f
        sliceYaw[0] = 0f

        for (i in 1..roadSlices) {
            val worldM = i * sliceStepM
            val idx = if (segments.isNotEmpty()) {
                ((baseIdx + ((worldM + segFrac * 14f) / 14f).toInt()) % segments.size).coerceAtLeast(0)
            } else 0
            val curve = if (segments.isNotEmpty()) segments[idx].curve else 0f
            val elev = if (segments.isNotEmpty()) {
                sin((playerZ + worldM) * 0.012f) * 0.58f + segments[idx].elevation * 0.06f
            } else {
                sin((playerZ + worldM) * 0.012f) * 0.55f
            }
            // Pronounced arcade curvature so hairpins, Z-bends & S-chicanes sweep dramatically!
            dx = (dx + curve * 0.0020f * sliceStepM).coerceIn(-0.62f, 0.62f)
            cx += dx * sliceStepM
            val cy = (elev - sin(playerZ * 0.012f) * 0.58f) * (i / 18f).coerceAtMost(1f)
            sliceCenterX[i] = cx
            sliceY[i] = cy
            sliceYaw[i] = atan(-dx * 0.78f)
        }

        val activeFork = forks.firstOrNull { (it.endZ >= playerZ - 12f) && (it.startZ <= playerZ + roadSlices * sliceStepM) }
        val baseHalfRoad = GameConstants.ROAD_HALF_WIDTH + GameConstants.SHOULDER_WIDTH // 7.75m
        val laneEdgeX = GameConstants.ROAD_HALF_WIDTH - 0.16f // right edge of Lane 4 (~6.94m)
        val uvScaleZ = 0.052f
        val vOffset = (playerZ * uvScaleZ) % 1000f
        val isRightExit = exitObjective?.isRightSide != false

        var rPtr = 0
        var hPtr = 0
        var gPtr = 0
        var cPtr = 0
        for (i in 0 until roadSlices) {
            val z0 = -i * sliceStepM + 10f
            val z1 = -(i + 1) * sliceStepM + 10f
            val dist0 = -z0
            val dist1 = -z1

            val extra0 = exitExtraWidthAt(exitObjective, playerZ, dist0)
            val extra1 = exitExtraWidthAt(exitObjective, playerZ, dist1)
            val fork0 = forkSplitOffsetAt(activeFork, playerZ, dist0)
            val fork1 = forkSplitOffsetAt(activeFork, playerZ, dist1)
            val leftW0 = baseHalfRoad + (if (!isRightExit) extra0 else 0f) + fork0
            val rightW0 = baseHalfRoad + (if (isRightExit) extra0 else 0f) + fork0
            val leftW1 = baseHalfRoad + (if (!isRightExit) extra1 else 0f) + fork1
            val rightW1 = baseHalfRoad + (if (isRightExit) extra1 else 0f) + fork1

            val x0 = sliceCenterX[i]
            val x1 = sliceCenterX[i + 1]
            val y0 = sliceY[i]
            val y1 = sliceY[i + 1]
            val v0 = vOffset + i * sliceStepM * uvScaleZ
            val v1 = vOffset + (i + 1) * sliceStepM * uvScaleZ

            // Main 4-lane highway ribbon (exact UV 0..1 across base road width so lane markings stay locked!)
            rPtr = writeQuad(
                roadBuf, rPtr,
                x0 - baseHalfRoad, y0, z0, 0f, v0,
                x0 + baseHalfRoad, y0, z0, 1f, v0,
                x1 + baseHalfRoad, y1, z1, 1f, v1,
                x1 - baseHalfRoad, y1, z1, 0f, v1,
                0f, 1f, 0f, 1f, 1f, 1f
            )

            // Y-Junction diverging left/right outer branch asphalt ribbons + colored lane guide edges
            if (activeFork != null && (fork0 > 0.15f || fork1 > 0.15f)) {
                val lCol = activeFork.left.archetype.accent
                val rCol = activeFork.right.archetype.accent
                // Left branch extra deck
                rPtr = writeQuad(
                    roadBuf, rPtr,
                    x0 - baseHalfRoad - fork0, y0 + 0.008f, z0, 0.22f, v0,
                    x0 - baseHalfRoad + 0.25f, y0 + 0.008f, z0, 0.44f, v0,
                    x1 - baseHalfRoad + 0.25f, y1 + 0.008f, z1, 0.44f, v1,
                    x1 - baseHalfRoad - fork1, y1 + 0.008f, z1, 0.22f, v1,
                    0f, 1f, 0f, 0.90f, 0.94f, 0.98f
                )
                // Right branch extra deck
                rPtr = writeQuad(
                    roadBuf, rPtr,
                    x0 + baseHalfRoad - 0.25f, y0 + 0.008f, z0, 0.56f, v0,
                    x0 + baseHalfRoad + fork0, y0 + 0.008f, z0, 0.78f, v0,
                    x1 + baseHalfRoad + fork1, y1 + 0.008f, z1, 0.78f, v1,
                    x1 + baseHalfRoad - 0.25f, y1 + 0.008f, z1, 0.56f, v1,
                    0f, 1f, 0f, 0.90f, 0.94f, 0.98f
                )
                // Colored outer guide strips matching Left / Right branch archetypes!
                gPtr = writeUpQuad(
                    goreBuf, gPtr,
                    x0 - baseHalfRoad - fork0 + 0.15f, y0 + 0.022f, z0,
                    x0 - baseHalfRoad - fork0 + 0.65f, y0 + 0.022f, z0,
                    x1 - baseHalfRoad - fork1 + 0.65f, y1 + 0.022f, z1,
                    x1 - baseHalfRoad - fork1 + 0.15f, y1 + 0.022f, z1,
                    lCol.red, lCol.green, lCol.blue
                )
                gPtr = writeUpQuad(
                    goreBuf, gPtr,
                    x0 + baseHalfRoad + fork0 - 0.65f, y0 + 0.022f, z0,
                    x0 + baseHalfRoad + fork0 - 0.15f, y0 + 0.022f, z0,
                    x1 + baseHalfRoad + fork1 - 0.15f, y1 + 0.022f, z1,
                    x1 + baseHalfRoad + fork1 - 0.65f, y1 + 0.022f, z1,
                    rCol.red, rCol.green, rCol.blue
                )
                // Center median gore divider stripes separating Left & Right Y-junction branches
                val medianHalf0 = ((fork0 - 1.2f) * 0.42f).coerceIn(0f, 2.0f)
                val medianHalf1 = ((fork1 - 1.2f) * 0.42f).coerceIn(0f, 2.0f)
                if (medianHalf0 > 0.22f || medianHalf1 > 0.22f) {
                    val isYellow = (i % 2) == 0
                    val mr = if (isYellow) 0.99f else 0.98f
                    val mg = if (isYellow) 0.80f else 0.98f
                    val mb = if (isYellow) 0.12f else 0.99f
                    gPtr = writeUpQuad(
                        goreBuf, gPtr,
                        x0 - medianHalf0, y0 + 0.026f, z0,
                        x0 + medianHalf0, y0 + 0.026f, z0,
                        x1 + medianHalf1, y1 + 0.026f, z1,
                        x1 - medianHalf1, y1 + 0.026f, z1,
                        mr, mg, mb
                    )
                }
            }

            // Sharp-turn alternating Red/White & Amber/Black racing apex rumble curbs on hairpins & Z-bends!
            val segIdx = if (segments.isNotEmpty()) {
                ((baseIdx + (((i * sliceStepM) + segFrac * 14f) / 14f).toInt()) % segments.size).coerceAtLeast(0)
            } else 0
            val segCurve = if (segments.isNotEmpty()) segments[segIdx].curve else 0f
            if (kotlin.math.abs(segCurve) > 2.65f) {
                val outerSign = if (segCurve > 0f) -1f else 1f
                val isRed = (i % 2) == 0
                val cr = if (isRed) 0.98f else 0.98f
                val cg = if (isRed) 0.22f else 0.95f
                val cb = if (isRed) 0.18f else 0.92f
                val curbIn = baseHalfRoad - 0.88f
                val curbOut = baseHalfRoad - 0.14f
                val c0L = x0 + outerSign * (if (outerSign > 0f) curbIn else curbOut)
                val c0R = x0 + outerSign * (if (outerSign > 0f) curbOut else curbIn)
                val c1L = x1 + outerSign * (if (outerSign > 0f) curbIn else curbOut)
                val c1R = x1 + outerSign * (if (outerSign > 0f) curbOut else curbIn)
                gPtr = writeUpQuad(
                    goreBuf, gPtr,
                    c0L, y0 + 0.024f, z0,
                    c0R, y0 + 0.024f, z0,
                    c1R, y1 + 0.024f, z1,
                    c1L, y1 + 0.024f, z1,
                    cr, cg, cb
                )
            }

            // 5th Exit Deceleration Lane asphalt (clean dark asphalt UV without shoulder seam) + white outer edge line
            if (extra0 > 0.10f || extra1 > 0.10f) {
                if (isRightExit) {
                    rPtr = writeQuad(
                        roadBuf, rPtr,
                        x0 + laneEdgeX, y0 + 0.008f, z0, 0.22f, v0,
                        x0 + rightW0, y0 + 0.008f, z0, 0.44f, v0,
                        x1 + rightW1, y1 + 0.008f, z1, 0.44f, v1,
                        x1 + laneEdgeX, y1 + 0.008f, z1, 0.22f, v1,
                        0f, 1f, 0f, 0.94f, 0.97f, 0.96f
                    )
                    gPtr = writeUpQuad(
                        goreBuf, gPtr,
                        x0 + rightW0 - 0.56f, y0 + 0.018f, z0,
                        x0 + rightW0 - 0.34f, y0 + 0.018f, z0,
                        x1 + rightW1 - 0.34f, y1 + 0.018f, z1,
                        x1 + rightW1 - 0.56f, y1 + 0.018f, z1,
                        0.96f, 0.98f, 0.97f
                    )
                } else {
                    rPtr = writeQuad(
                        roadBuf, rPtr,
                        x0 - leftW0, y0 + 0.008f, z0, 0.56f, v0,
                        x0 - laneEdgeX, y0 + 0.008f, z0, 0.78f, v0,
                        x1 - laneEdgeX, y1 + 0.008f, z1, 0.78f, v1,
                        x1 - leftW1, y1 + 0.008f, z1, 0.56f, v1,
                        0f, 1f, 0f, 0.94f, 0.97f, 0.96f
                    )
                    gPtr = writeUpQuad(
                        goreBuf, gPtr,
                        x0 - leftW0 + 0.34f, y0 + 0.018f, z0,
                        x0 - leftW0 + 0.56f, y0 + 0.018f, z0,
                        x1 - leftW1 + 0.56f, y1 + 0.018f, z1,
                        x1 - leftW1 + 0.34f, y1 + 0.018f, z1,
                        0.96f, 0.98f, 0.97f
                    )
                }
            }

            // Terrain-scaled valley walls (flat crystal salt pan vs dramatic desert canyon & alpine gorge)
            val hillPhase0 = (playerZ + i * sliceStepM) * 0.036f
            val hillPhase1 = (playerZ + (i + 1) * sliceStepM) * 0.036f
            val hL0 = (1.6f + sin(hillPhase0) * 1.25f + cos(hillPhase0 * 0.43f) * 0.9f) * hillHeightScale
            val hL1 = (1.6f + sin(hillPhase1) * 1.25f + cos(hillPhase1 * 0.43f) * 0.9f) * hillHeightScale
            val hR0 = (1.8f + cos(hillPhase0 * 0.85f) * 1.35f + sin(hillPhase0 * 0.37f) * 0.8f) * hillHeightScale
            val hR1 = (1.8f + cos(hillPhase1 * 0.85f) * 1.35f + sin(hillPhase1 * 0.37f) * 0.8f) * hillHeightScale
            val edgeLift = 3.6f * hillHeightScale
            val sunWarmL = (0.94f + (hL0 / 16f).coerceIn(-0.04f, 0.12f))
            val sunWarmR = (0.96f + (hR0 / 16f).coerceIn(-0.04f, 0.12f))

            hPtr = writeQuad(
                hillsBuf, hPtr,
                x0 - 82f, y0 + hL0 + edgeLift, z0, 0f, 0f,
                x0 - leftW0, y0 - 0.04f, z0, 1f, 0f,
                x1 - leftW1, y1 - 0.04f, z1, 1f, 1f,
                x1 - 82f, y1 + hL1 + edgeLift, z1, 0f, 1f,
                0.10f, 0.99f, 0.02f,
                sunWarmL, sunWarmL, sunWarmL
            )
            hPtr = writeQuad(
                hillsBuf, hPtr,
                x0 + rightW0, y0 - 0.04f, z0, 0f, 0f,
                x0 + 82f, y0 + hR0 + edgeLift, z0, 1f, 0f,
                x1 + 82f, y1 + hR1 + edgeLift, z1, 1f, 1f,
                x1 + rightW1, y1 - 0.04f, z1, 0f, 1f,
                -0.10f, 0.99f, 0.02f,
                sunWarmR, sunWarmR, sunWarmR
            )
        }

        // Glowing diverging Y-junction lane split arrows (<< | >>) leading up to fork commitZ
        if (activeFork != null) {
            val forkApproach = activeFork.startZ - playerZ
            if (forkApproach in -60f..220f) {
                for (k in 0..3) {
                    val d = forkApproach + 10f + k * 14f
                    if (d !in 2f..225f) continue
                    val rx = sampleSlice(sliceCenterX, roadSlices, sliceStepM, d)
                    val ry = sampleSlice(sliceY, roadSlices, sliceStepM, d) + 0.030f
                    val spread = 1.6f + k * 0.95f
                    // Left arrow pointing diagonally left
                    val lx = rx - spread
                    val lz = -d
                    cPtr = writeUpQuad(chevronBuf, cPtr, lx - 0.9f, ry, lz - 0.8f, lx, ry, lz - 1.5f, lx + 0.35f, ry, lz - 1.1f, lx - 0.55f, ry, lz - 0.4f, 0.20f, 0.92f, 1.0f)
                    cPtr = writeUpQuad(chevronBuf, cPtr, lx - 0.9f, ry, lz - 0.8f, lx - 0.55f, ry, lz - 0.4f, lx + 0.25f, ry, lz + 0.5f, lx - 0.25f, ry, lz + 0.7f, 0.20f, 0.92f, 1.0f)
                    // Right arrow pointing diagonally right
                    val rxA = rx + spread
                    cPtr = writeUpQuad(chevronBuf, cPtr, rxA + 0.9f, ry, lz - 0.8f, rxA + 0.55f, ry, lz - 0.4f, rxA - 0.35f, ry, lz - 1.1f, rxA, ry, lz - 1.5f, 0.20f, 0.92f, 1.0f)
                    cPtr = writeUpQuad(chevronBuf, cPtr, rxA + 0.9f, ry, lz - 0.8f, rxA + 0.25f, ry, lz + 0.7f, rxA - 0.25f, ry, lz + 0.5f, rxA + 0.55f, ry, lz - 0.4f, 0.20f, 0.92f, 1.0f)
                }
            }
        }

        // High-contrast white diagonal chevron gore stripes + 3 bright green painted directional arrows (>>>) from 100m to 0m
        if (exitObjective != null) {
            val sideSign = if (isRightExit) 1f else -1f
            val exitDist = exitObjective.exitZ - playerZ
            if (exitDist in -GameConstants.EXIT_RAMP_TAIL_M..235f) {
                val goreApproachStart = (exitDist - 102f).coerceAtLeast(-4f)
                val goreApproachEnd = (exitDist + GameConstants.EXIT_RAMP_TAIL_M - 4f).coerceAtMost(220f)
                if (goreApproachEnd > goreApproachStart) {
                    val markStep = 4.5f
                    val firstWorldZ = ((playerZ + goreApproachStart) / markStep).toInt() * markStep
                    var wz = firstWorldZ
                    while (wz <= playerZ + goreApproachEnd) {
                        val d = wz - playerZ
                        val distBeforeExit = exitObjective.exitZ - wz
                        val extra = exitExtraWidthAt(exitObjective, playerZ, d)
                        if (d in -6f..220f && distBeforeExit in -12f..100f && extra > 0.45f) {
                            val rx = sampleSlice(sliceCenterX, roadSlices, sliceStepM, d)
                            val ry = sampleSlice(sliceY, roadSlices, sliceStepM, d) + 0.024f
                            val goreInnerX = rx + sideSign * (GameConstants.ROAD_HALF_WIDTH - 0.16f)
                            val goreOuterX = rx + sideSign * (GameConstants.ROAD_HALF_WIDTH + 1.55f)
                            gPtr = writeUpQuad(
                                goreBuf, gPtr,
                                goreInnerX - sideSign * 0.14f, ry, -d + 2.3f,
                                goreInnerX + sideSign * 0.14f, ry, -d + 2.3f,
                                goreInnerX + sideSign * 0.14f, ry, -d - 2.3f,
                                goreInnerX - sideSign * 0.14f, ry, -d - 2.3f,
                                0.99f, 0.99f, 0.99f
                            )
                            gPtr = writeUpQuad(
                                goreBuf, gPtr,
                                goreInnerX, ry, -d + 0.65f,
                                goreOuterX, ry, -d - 1.15f,
                                goreOuterX, ry, -d - 2.00f,
                                goreInnerX, ry, -d - 0.20f,
                                0.99f, 0.99f, 0.99f
                            )
                        }
                        wz += markStep
                    }
                }

                val arrowStations = exitArrowStationsFromExit()
                for (sIdx in arrowStations.indices) {
                    val distFromExit = arrowStations[sIdx]
                    val wz = exitObjective.exitZ - distFromExit
                    val d = wz - playerZ
                    if (d !in -8f..220f) continue
                    val extra = exitExtraWidthAt(exitObjective, playerZ, d).coerceAtLeast(1.8f)
                    val rx = sampleSlice(sliceCenterX, roadSlices, sliceStepM, d)
                    val ry = sampleSlice(sliceY, roadSlices, sliceStepM, d) + 0.028f
                    val startX = rx + sideSign * (GameConstants.ROAD_HALF_WIDTH - 1.65f)
                    val endX = rx + sideSign * (GameConstants.ROAD_HALF_WIDTH + extra * 0.66f)
                    for (arrowIdx in 0..2) {
                        val t = arrowIdx / 2f
                        val cxArrow = startX + (endX - startX) * t
                        val czArrow = -d - arrowIdx * 1.15f
                        val tipX = cxArrow + sideSign * 0.96f
                        val tipZ = czArrow - 0.65f
                        val wingBackX = cxArrow - sideSign * 0.56f
                        val wingTopZ = czArrow - 1.65f
                        val wingBotZ = czArrow + 0.85f
                        val thick = 0.48f
                        cPtr = writeUpQuad(
                            chevronBuf, cPtr,
                            wingBackX, ry, wingTopZ,
                            tipX, ry, tipZ,
                            tipX - sideSign * thick, ry, tipZ,
                            wingBackX - sideSign * thick, ry, wingTopZ,
                            0.18f, 1.0f, 0.46f
                        )
                        cPtr = writeUpQuad(
                            chevronBuf, cPtr,
                            wingBackX - sideSign * thick, ry, wingBotZ,
                            tipX - sideSign * thick, ry, tipZ + 0.25f,
                            tipX, ry, tipZ + 0.25f,
                            wingBackX, ry, wingBotZ,
                            0.18f, 1.0f, 0.46f
                        )
                    }
                }
            }

            if (exitDist in 105f..250f) {
                val guideStart = (exitDist - 240f).coerceAtLeast(8f)
                val guideEnd = (exitDist - 108f).coerceAtMost(215f)
                var gd = ((guideStart / 22f).toInt() + 1) * 22f
                while (gd <= guideEnd) {
                    val rx = sampleSlice(sliceCenterX, roadSlices, sliceStepM, gd)
                    val ry = sampleSlice(sliceY, roadSlices, sliceStepM, gd) + 0.026f
                    val gx = rx + sideSign * (GameConstants.LANE_CENTERS_NORM[3] * GameConstants.ROAD_HALF_WIDTH)
                    val gz = -gd
                    cPtr = writeUpQuad(
                        chevronBuf, cPtr,
                        gx - 0.85f, ry, gz + 0.6f,
                        gx, ry, gz - 0.9f,
                        gx, ry, gz - 0.35f,
                        gx - 0.85f, ry, gz + 1.15f,
                        0.12f, 0.86f, 0.98f
                    )
                    cPtr = writeUpQuad(
                        chevronBuf, cPtr,
                        gx, ry, gz - 0.9f,
                        gx + 0.85f, ry, gz + 0.6f,
                        gx + 0.85f, ry, gz + 1.15f,
                        gx, ry, gz - 0.35f,
                        0.12f, 0.86f, 0.98f
                    )
                    gd += 22f
                }
            }
        }

        // Crisp Checkered Start/Finish Asphalt Line across all 4 lanes at each k * LAP_LENGTH_M gate
        val lapLen = GameConstants.LAP_LENGTH_M
        val firstGate = ((playerZ + 12f) / lapLen).toInt().coerceAtLeast(1)
        val gateDist = firstGate * lapLen - playerZ
        if (gateDist in -6f..220f) {
            val rx = sampleSlice(sliceCenterX, roadSlices, sliceStepM, gateDist)
            val ry = sampleSlice(sliceY, roadSlices, sliceStepM, gateDist) + 0.025f
            val cols = 12
            val roadSpan = GameConstants.ROAD_HALF_WIDTH * 1.92f
            val colW = roadSpan / cols
            val startLeft = rx - roadSpan * 0.5f
            for (row in 0..1) {
                val zFront = -gateDist - row * 1.05f
                val zBack = zFront + 1.05f
                for (col in 0 until cols) {
                    val isWhite = (row + col) % 2 == 0
                    val xL = startLeft + col * colW
                    val xR = xL + colW
                    val shade = if (isWhite) 0.98f else 0.11f
                    gPtr = writeUpQuad(
                        goreBuf, gPtr,
                        xL, ry, zBack,
                        xR, ry, zBack,
                        xR, ry, zFront,
                        xL, ry, zFront,
                        shade, shade, if (isWhite) 0.99f else 0.13f
                    )
                }
            }
        }

        roadMesh.upload(roadBuf, rPtr)
        hillsMesh.upload(hillsBuf, hPtr)
        goreMesh.upload(goreBuf, gPtr)
        chevronMesh.upload(chevronBuf, cPtr)
    }

    private fun writeUpQuad(
        buf: FloatArray, start: Int,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float
    ): Int {
        // Cross product (v1 - v0) x (v2 - v0) Y-component to guarantee +Y upward CCW winding
        val ax = x1 - x0; val az = z1 - z0
        val bx = x2 - x0; val bz = z2 - z0
        val ny = az * bx - ax * bz
        return if (ny >= 0f) {
            writeQuad(buf, start, x0, y0, z0, 0f, 0f, x1, y1, z1, 1f, 0f, x2, y2, z2, 1f, 1f, x3, y3, z3, 0f, 1f, 0f, 1f, 0f, r, g, b)
        } else {
            writeQuad(buf, start, x0, y0, z0, 0f, 0f, x3, y3, z3, 0f, 1f, x2, y2, z2, 1f, 1f, x1, y1, z1, 1f, 0f, 0f, 1f, 0f, r, g, b)
        }
    }

    private fun sampleSlice(arr: FloatArray, roadSlices: Int, sliceStepM: Float, distAheadM: Float): Float {
        val f = ((distAheadM + 10f) / sliceStepM).coerceIn(0f, (roadSlices - 1).toFloat())
        val idx = f.toInt()
        val t = f - idx
        return arr[idx] + (arr[idx + 1] - arr[idx]) * t
    }

    private fun writeQuad(
        buf: FloatArray, start: Int,
        x0: Float, y0: Float, z0: Float, u0: Float, v0: Float,
        x1: Float, y1: Float, z1: Float, u1: Float, v1: Float,
        x2: Float, y2: Float, z2: Float, u2: Float, v2: Float,
        x3: Float, y3: Float, z3: Float, u3: Float, v3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float
    ): Int {
        var i = start
        fun v(x: Float, y: Float, z: Float, u: Float, vv: Float) {
            if (i + 10 >= buf.size) return
            buf[i++] = x; buf[i++] = y; buf[i++] = z
            buf[i++] = nx; buf[i++] = ny; buf[i++] = nz
            buf[i++] = u; buf[i++] = vv
            buf[i++] = r; buf[i++] = g; buf[i++] = b
        }
        v(x0, y0, z0, u0, v0); v(x1, y1, z1, u1, v1); v(x2, y2, z2, u2, v2)
        v(x0, y0, z0, u0, v0); v(x2, y2, z2, u2, v2); v(x3, y3, z3, u3, v3)
        return i
    }
}
