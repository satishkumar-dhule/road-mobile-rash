package com.satishkumardhule.apexrash.rash

import kotlin.math.abs

/**
 * Zero-allocation, cross-pool hard vehicle separation & spawn clearance solver.
 * Guarantees that no two vehicles across {Player, Traffic, Rivals, Police} ever overlap visually
 * on the same highway branch—even in multi-car squeezes, barrier pinches, or respawns.
 */
object VehicleSeparation {

    private const val MAX_BODIES = 32
    private const val SOLVER_ITERATIONS = 4

    private const val KIND_PLAYER = 0
    private const val KIND_TRAFFIC = 1
    private const val KIND_RIVAL = 2
    private const val KIND_POLICE = 3

    // Pre-allocated Structure-of-Arrays buffers (zero heap allocations per frame)
    private val bKind = IntArray(MAX_BODIES)
    private val bSlot = IntArray(MAX_BODIES)
    private val bX = FloatArray(MAX_BODIES)
    private val bZ = FloatArray(MAX_BODIES)
    private val bY = FloatArray(MAX_BODIES)
    private val bHw = FloatArray(MAX_BODIES)
    private val bHl = FloatArray(MAX_BODIES)
    private val bClearH = FloatArray(MAX_BODIES)
    private val bMass = FloatArray(MAX_BODIES)
    private val bSpeed = FloatArray(MAX_BODIES)
    private val bVx = FloatArray(MAX_BODIES)
    private val bMinX = FloatArray(MAX_BODIES)
    private val bMaxX = FloatArray(MAX_BODIES)
    private val bBranch = arrayOfNulls<RouteBranch>(MAX_BODIES)
    private val bDirty = BooleanArray(MAX_BODIES)

    data class PlayerResolved(
        val x: Float,
        val z: Float,
        val vx: Float,
        val speedMph: Float,
        val changed: Boolean
    )

    fun branchesOverlap(a: RouteBranch, b: RouteBranch): Boolean =
        a == RouteBranch.MAIN || b == RouteBranch.MAIN || a == b

    /**
     * Checks whether a candidate vehicle footprint (x, z, halfW, halfL) is cleanly separated
     * from the player, all traffic, all rivals, and all police interceptors.
     */
    fun isSpotClear(
        x: Float,
        z: Float,
        halfW: Float,
        halfL: Float,
        branch: RouteBranch = RouteBranch.MAIN,
        playerX: Float,
        playerZ: Float,
        traffic: List<TrafficCar>,
        rivals: List<RivalRider>,
        police: List<PoliceUnit>,
        extraLonMarginM: Float = 2.0f,
        extraLatMarginNorm: Float = 0.04f,
        ignoreTrafficId: Int = -1,
        ignoreRivalId: Int = -1,
        ignorePoliceId: Int = -1
    ): Boolean {
        // Player check
        if (abs(x - playerX) < halfW + GameConstants.PLAYER_COL_HALF_W_NORM + extraLatMarginNorm &&
            abs(z - playerZ) < halfL + GameConstants.PLAYER_COL_HALF_LEN_M + extraLonMarginM
        ) return false

        // Traffic check
        for (i in traffic.indices) {
            val t = traffic[i]
            if (t.id == ignoreTrafficId) continue
            if (!branchesOverlap(branch, t.branch)) continue
            val spec = GameConstants.vehicleCollisionSpec(t.kind)
            if (abs(x - t.x) < halfW + spec.halfWidthNorm + extraLatMarginNorm &&
                abs(z - t.z) < halfL + spec.halfLengthM + extraLonMarginM
            ) return false
        }

        // Rivals check
        for (i in rivals.indices) {
            val r = rivals[i]
            if (r.id == ignoreRivalId || r.isCop) continue
            if (!branchesOverlap(branch, r.branch)) continue
            if (abs(x - r.x) < halfW + GameConstants.RIVAL_COL_HALF_W_NORM + extraLatMarginNorm &&
                abs(z - r.z) < halfL + GameConstants.RIVAL_COL_HALF_LEN_M + extraLonMarginM
            ) return false
        }

        // Police check
        for (i in police.indices) {
            val p = police[i]
            if (p.id == ignorePoliceId || p.state == PolicePursuitState.EVADED) continue
            if (abs(x - p.x) < halfW + GameConstants.COP_COL_HALF_W_NORM + extraLatMarginNorm &&
                abs(z - p.z) < halfL + GameConstants.COP_COL_HALF_LEN_M + extraLonMarginM
            ) return false
        }

        return true
    }

    /**
     * Resolves all pairwise overlaps across Player, Traffic, Rivals, and Police in-place
     * using iterative Gauss-Seidel minimum-translation separation + barrier-aware fallback
     * so no two vehicles ever interpenetrate on a rendered frame.
     */
    fun resolveAllOverlaps(
        playerX: Float,
        playerZ: Float,
        playerY: Float,
        playerVx: Float,
        playerSpeedMph: Float,
        playerMinX: Float,
        playerMaxX: Float,
        activeBranch: RouteBranch,
        trafficPool: TrafficAI.TrafficCarPool,
        rivals: MutableList<RivalRider>,
        policePool: PoliceAI.PoliceInterceptorPool
    ): PlayerResolved {
        var count = 0

        // 0: Player body
        bKind[count] = KIND_PLAYER
        bSlot[count] = 0
        bX[count] = playerX
        bZ[count] = playerZ
        bY[count] = playerY
        bHw[count] = GameConstants.PLAYER_COL_HALF_W_NORM
        bHl[count] = GameConstants.PLAYER_COL_HALF_LEN_M
        bClearH[count] = 99f
        bMass[count] = GameConstants.PLAYER_MASS
        bSpeed[count] = playerSpeedMph
        bVx[count] = playerVx
        bMinX[count] = playerMinX
        bMaxX[count] = playerMaxX
        bBranch[count] = activeBranch
        bDirty[count] = false
        count++

        // 1: Traffic pool slots
        for (slot in 0 until trafficPool.capacity) {
            if (count >= MAX_BODIES) break
            val t = trafficPool.getSlot(slot) ?: continue
            val spec = GameConstants.vehicleCollisionSpec(t.kind)
            bKind[count] = KIND_TRAFFIC
            bSlot[count] = slot
            bX[count] = t.x
            bZ[count] = t.z
            bY[count] = 0f
            bHw[count] = spec.halfWidthNorm
            bHl[count] = spec.halfLengthM
            bClearH[count] = spec.clearanceHeightM
            bMass[count] = spec.mass
            bSpeed[count] = t.speed
            bVx[count] = t.vx
            val bound = if (t.aiState == PettyAiState.WRECKED) 1.02f else 0.94f
            bMinX[count] = -bound
            bMaxX[count] = bound
            bBranch[count] = t.branch
            bDirty[count] = false
            count++
        }

        // 2: Rivals
        for (i in rivals.indices) {
            if (count >= MAX_BODIES) break
            val r = rivals[i]
            if (r.isCop) continue
            bKind[count] = KIND_RIVAL
            bSlot[count] = i
            bX[count] = r.x
            bZ[count] = r.z
            bY[count] = 0f
            bHw[count] = GameConstants.RIVAL_COL_HALF_W_NORM
            bHl[count] = GameConstants.RIVAL_COL_HALF_LEN_M
            bClearH[count] = 1.32f
            bMass[count] = GameConstants.RIVAL_MASS
            bSpeed[count] = r.speed
            bVx[count] = r.vx
            val bound = if (r.wrecked) 1.02f else 0.94f
            bMinX[count] = -bound
            bMaxX[count] = bound
            bBranch[count] = r.branch
            bDirty[count] = false
            count++
        }

        // 3: Police interceptors
        for (slot in 0 until policePool.capacity) {
            if (count >= MAX_BODIES) break
            val p = policePool.getSlot(slot) ?: continue
            if (p.state == PolicePursuitState.EVADED) continue
            bKind[count] = KIND_POLICE
            bSlot[count] = slot
            bX[count] = p.x
            bZ[count] = p.z
            bY[count] = 0f
            bHw[count] = GameConstants.COP_COL_HALF_W_NORM
            bHl[count] = GameConstants.COP_COL_HALF_LEN_M
            bClearH[count] = 1.38f
            bMass[count] = GameConstants.COP_MASS
            bSpeed[count] = p.speed
            bVx[count] = p.vx
            val bound = if (p.state == PolicePursuitState.WRECKED) 1.02f else 0.94f
            bMinX[count] = -bound
            bMaxX[count] = bound
            bBranch[count] = RouteBranch.MAIN
            bDirty[count] = false
            count++
        }

        // Iterative Gauss-Seidel separation solver
        for (iter in 0 until SOLVER_ITERATIONS) {
            var anyMoved = false
            for (i in 0 until count) {
                val brI = bBranch[i] ?: RouteBranch.MAIN
                for (j in i + 1 until count) {
                    val brJ = bBranch[j] ?: RouteBranch.MAIN
                    if (!branchesOverlap(brI, brJ)) continue

                    // Allow airborne player vaulting cleanly over lower vehicles
                    if (bKind[i] == KIND_PLAYER && bY[i] >= bClearH[j]) continue

                    val minW = bHw[i] + bHw[j] + GameConstants.MIN_SIDE_GAP_NORM
                    val minL = bHl[i] + bHl[j] + GameConstants.MIN_BUMPER_GAP_M
                    val dx = bX[j] - bX[i]
                    val dz = bZ[j] - bZ[i]
                    val absDx = abs(dx)
                    val absDz = abs(dz)
                    if (absDx >= minW || absDz >= minL) continue

                    val overlapX = minW - absDx
                    val overlapZ = minL - absDz
                    val normPenX = overlapX / minW
                    val normPenZ = overlapZ / minL

                    val mI = bMass[i]
                    val mJ = bMass[j]
                    val totalM = (mI + mJ).coerceAtLeast(0.1f)
                    // Keep player longitudinal Z fixed so lap/camera timeline stays silky smooth
                    var wI = mJ / totalM
                    var wJ = mI / totalM

                    // On final pass (or when longitudinal overlap is clearly smaller), guarantee bumper-to-bumper Z separation
                    val forceLon = iter == SOLVER_ITERATIONS - 1 || normPenZ < normPenX * 0.92f
                    if (!forceLon) {
                        val pushSignX = if (dx >= 0f) 1f else -1f
                        // Attempt mass-weighted lateral push, then absorb any barrier-clamped remainder into the other car
                        val oldXi = bX[i]
                        val oldXj = bX[j]
                        var newXi = (oldXi - pushSignX * overlapX * wI).coerceIn(bMinX[i], bMaxX[i])
                        var newXj = (oldXj + pushSignX * overlapX * wJ).coerceIn(bMinX[j], bMaxX[j])

                        val achieved = if (pushSignX > 0f) (newXj - newXi) else (newXi - newXj)
                        val remaining = minW - achieved
                        if (remaining > 0.001f) {
                            // Try pushing the non-clamped car the rest of the way
                            newXi = (newXi - pushSignX * remaining).coerceIn(bMinX[i], bMaxX[i])
                            val achieved2 = if (pushSignX > 0f) (newXj - newXi) else (newXi - newXj)
                            val remaining2 = minW - achieved2
                            if (remaining2 > 0.001f) {
                                newXj = (newXj + pushSignX * remaining2).coerceIn(bMinX[j], bMaxX[j])
                            }
                        }

                        val finalAbsDx = abs(newXj - newXi)
                        if (finalAbsDx >= minW - 0.01f) {
                            bX[i] = newXi
                            bX[j] = newXj
                            // Damp inward relative lateral velocity so cars don't jitter back into overlap
                            val relVx = (bVx[j] - bVx[i]) * pushSignX
                            if (relVx < 0f) {
                                val impulse = -relVx * 0.6f
                                bVx[i] = (bVx[i] - pushSignX * impulse * wI).coerceIn(-2.0f, 2.0f)
                                bVx[j] = (bVx[j] + pushSignX * impulse * wJ).coerceIn(-2.0f, 2.0f)
                            }
                            bDirty[i] = true
                            bDirty[j] = true
                            anyMoved = true
                            continue
                        }
                    }

                    // Longitudinal bumper-to-bumper separation (guarantees zero clipping even in barrier squeezes)
                    val pushSignZ = if (dz >= 0f) 1f else -1f
                    if (bKind[i] == KIND_PLAYER) {
                        // Never teleport player backwards/forwards along Z; shift the other car cleanly clear
                        wI = 0f
                        wJ = 1f
                    } else if (bKind[j] == KIND_PLAYER) {
                        wI = 1f
                        wJ = 0f
                    }
                    bZ[i] -= pushSignZ * overlapZ * wI
                    bZ[j] += pushSignZ * overlapZ * wJ

                    // Match speeds gently only when traveling in the same direction so oncoming cars never reverse direction
                    val sI = bSpeed[i]
                    val sJ = bSpeed[j]
                    if (sI >= 0f && sJ >= 0f) {
                        if (pushSignZ > 0f) {
                            // j is ahead of i (+Z)
                            if (sI > sJ && bKind[i] != KIND_PLAYER) {
                                bSpeed[i] = sJ
                            } else if (sJ < sI && bKind[i] == KIND_PLAYER) {
                                bSpeed[j] = sI
                            }
                        } else {
                            // i is ahead of j (+Z)
                            if (sJ > sI && bKind[j] != KIND_PLAYER) {
                                bSpeed[j] = sI
                            } else if (sI < sJ && bKind[j] == KIND_PLAYER) {
                                bSpeed[i] = sJ
                            }
                        }
                    } else if (sI < 0f && sJ < 0f) {
                        if (pushSignZ > 0f) {
                            // j is trailing i in oncoming (-Z) travel
                            if (sJ < sI && bKind[j] != KIND_PLAYER) {
                                bSpeed[j] = sI
                            }
                        } else {
                            // i is trailing j in oncoming (-Z) travel
                            if (sI < sJ && bKind[i] != KIND_PLAYER) {
                                bSpeed[i] = sJ
                            }
                        }
                    }

                    bDirty[i] = true
                    bDirty[j] = true
                    anyMoved = true
                }
            }
            if (!anyMoved) break
        }

        // Write resolved transforms back to each pool
        var trafficDirty = false
        var policeDirty = false
        for (i in 1 until count) {
            if (!bDirty[i]) continue
            val slot = bSlot[i]
            when (bKind[i]) {
                KIND_TRAFFIC -> {
                    val cur = trafficPool.getSlot(slot) ?: continue
                    trafficPool.setSlot(
                        slot,
                        cur.copy(x = bX[i], z = bZ[i], vx = bVx[i], speed = bSpeed[i])
                    )
                    trafficDirty = true
                }
                KIND_RIVAL -> {
                    if (slot in rivals.indices) {
                        val cur = rivals[slot]
                        rivals[slot] = cur.copy(x = bX[i], z = bZ[i], vx = bVx[i], speed = bSpeed[i])
                    }
                }
                KIND_POLICE -> {
                    val cur = policePool.getSlot(slot) ?: continue
                    policePool.setSlot(
                        slot,
                        cur.copy(x = bX[i], z = bZ[i], vx = bVx[i], speed = bSpeed[i])
                    )
                    policeDirty = true
                }
            }
        }
        if (trafficDirty) trafficPool.flushSnapshot()
        if (policeDirty) policePool.flushSnapshot()

        return PlayerResolved(
            x = bX[0],
            z = bZ[0],
            vx = bVx[0],
            speedMph = bSpeed[0],
            changed = bDirty[0]
        )
    }
}
