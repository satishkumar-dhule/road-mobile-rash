package com.satishkumardhule.apexrash.rash

import kotlin.math.abs
import kotlin.random.Random

/**
 * Fixed-pool Police Interceptor Pursuit AI (capacity = 3, zero per-frame allocations).
 * Scales active cruisers with Heat Level (1 -> 1 cruiser, 2 -> 2 cruisers, 3 -> 3 cruisers),
 * supports INTERCEPT -> FLANK_AND_BOX -> WRECKED (takedown) / EVADED, and evaluates < 7m bust capture range.
 */
object PoliceAI {

    class PoliceInterceptorPool(
        val capacity: Int = GameConstants.POLICE_POOL_CAPACITY
    ) {
        private val slots = arrayOfNulls<PoliceUnit>(capacity)
        private val snapshot = ArrayList<PoliceUnit>(capacity)
        @Volatile
        private var immutableSnapshot: List<PoliceUnit> = emptyList()
        private var nextId = 1001
        private var respawnCooldown = 0f

        fun resetForRace() {
            for (i in 0 until capacity) slots[i] = null
            snapshot.clear()
            immutableSnapshot = emptyList()
            nextId = 1001
            respawnCooldown = 0f
        }

        fun stepAll(
            dt: Float,
            heatLevel: Int,
            playerX: Float,
            playerZ: Float,
            playerSpeedMph: Float,
            playerNitro: Boolean,
            playerLateralVel: Float,
            onTakedown: (PoliceUnit) -> Unit,
            onPlayerImpact: (PoliceUnit, Int, Float, Float) -> Unit,
            onEvadedAll: () -> Unit,
            isSpawnClear: (x: Float, z: Float, halfW: Float, halfL: Float) -> Boolean = { _, _, _, _ -> true }
        ): Pair<Boolean, Float> {
            val targetCount = heatLevel.coerceIn(0, capacity)
            respawnCooldown = (respawnCooldown - dt).coerceAtLeast(0f)
            val prevPlayerZ = playerZ - playerSpeedMph * 0.44704f * dt

            var activePursuers = 0
            for (i in 0 until capacity) {
                val u = slots[i]
                if (u != null && u.state != PolicePursuitState.EVADED) {
                    activePursuers++
                }
            }

            // Spawn backup cruisers strictly in clear open lanes so they never materialize inside other cars
            if (targetCount > 0 && activePursuers < targetCount && respawnCooldown <= 0f) {
                for (i in 0 until capacity) {
                    val cur = slots[i]
                    if (cur == null || cur.state == PolicePursuitState.EVADED) {
                        val lanes = GameConstants.LANE_CENTERS_NORM
                        var spawnLaneIdx = when (i % 3) {
                            0 -> 0
                            1 -> 3
                            else -> 2
                        }
                        val spawnFromBehind = (i % 2 == 0)
                        var spawnDz = if (spawnFromBehind) -(48f + i * 16f) else (108f + i * 24f)
                        var spawnLane = lanes[spawnLaneIdx]
                        var foundClear = false
                        for (attempt in 0..7) {
                            val candZ = playerZ + spawnDz
                            if (isSpawnClear(spawnLane, candZ, GameConstants.COP_COL_HALF_W_NORM, GameConstants.COP_COL_HALF_LEN_M)) {
                                foundClear = true
                                break
                            }
                            spawnLaneIdx = (spawnLaneIdx + 1) % lanes.size
                            spawnLane = lanes[spawnLaneIdx]
                            spawnDz += if (spawnFromBehind) -14f else 18f
                        }
                        if (foundClear) {
                            slots[i] = PoliceUnit(
                                id = nextId++,
                                x = spawnLane,
                                z = playerZ + spawnDz,
                                speed = if (spawnFromBehind) (playerSpeedMph + 24f).coerceAtLeast(64f) else (playerSpeedMph * 0.80f).coerceAtLeast(42f),
                                hp = 100f,
                                maxHp = 100f,
                                state = PolicePursuitState.INTERCEPT,
                                boxSide = when (i % 3) {
                                    0 -> -1
                                    1 -> 1
                                    else -> 0
                                },
                                flankTimer = 0.5f
                            )
                            respawnCooldown = 2.1f
                        }
                        break
                    }
                }
            }

            // If Heat dropped to 0 while units were cruising, mark active units EVADED cleanly
            if (targetCount == 0 && activePursuers > 0) {
                var clearedAny = false
                for (i in 0 until capacity) {
                    val u = slots[i] ?: continue
                    if (u.state != PolicePursuitState.WRECKED && u.state != PolicePursuitState.EVADED) {
                        slots[i] = null
                        clearedAny = true
                    }
                }
                if (clearedAny) {
                    onEvadedAll()
                }
            }

            var anyWithinCapture = false
            var closestDistM = 999f

            for (i in 0 until capacity) {
                val u = slots[i] ?: continue
                when (u.state) {
                    PolicePursuitState.WRECKED -> {
                        val rem = u.wreckTimer - dt
                        if (rem <= 0f || (u.z - playerZ) < -36f) {
                            slots[i] = null
                            continue
                        }
                        val nextSpeed = (u.speed - 52f * dt).coerceAtLeast(0f)
                        val nextZ = u.z + nextSpeed * 0.44704f * dt
                        val nextVx = u.vx * (1f - 1.8f * dt).coerceAtLeast(0f)
                        val nextX = (u.x + nextVx * dt).coerceIn(-1.12f, 1.12f)
                        slots[i] = u.copy(
                            x = nextX,
                            z = nextZ,
                            vx = nextVx,
                            speed = nextSpeed,
                            wreckTimer = rem,
                            spinAngle = u.spinAngle + 380f * dt
                        )
                    }

                    PolicePursuitState.EVADED -> {
                        slots[i] = null
                    }

                    PolicePursuitState.INTERCEPT, PolicePursuitState.FLANK_AND_BOX -> {
                        val oldDz = u.z - prevPlayerZ
                        val dz = u.z - playerZ
                        val dx = u.x - playerX
                        val distM = kotlin.math.sqrt(dz * dz + (dx * GameConstants.ROAD_HALF_WIDTH).let { it * it })
                        if (distM < closestDistM) closestDistM = distM

                        // Check if unit dropped far behind while player is surging -> evaded that interceptor slot
                        if (dz < -98f || dz > 230f) {
                            slots[i] = null
                            respawnCooldown = respawnCooldown.coerceAtLeast(2.6f)
                            continue
                        }

                        val isLeadBoxer = (u.boxSide == 0) || (i == 0 && targetCount == 2)
                        val nextState = if (abs(dz) <= 18f) {
                            PolicePursuitState.FLANK_AND_BOX
                        } else {
                            PolicePursuitState.INTERCEPT
                        }

                        // Unique staggered pursuit slot per cruiser so units never stack onto the same flank spot
                        val desiredDz = when {
                            nextState == PolicePursuitState.INTERCEPT -> 6.5f + i * 7.5f
                            u.boxSide == 0 -> 8.2f // lead blocker directly ahead
                            u.boxSide > 0 -> 1.8f  // right wing
                            else -> -2.2f          // left wing staggered behind right
                        }

                        val desiredX = when (nextState) {
                            PolicePursuitState.INTERCEPT -> {
                                val off = if (u.boxSide == 0) 0f else u.boxSide * 0.44f
                                (playerX + off).coerceIn(
                                    GameConstants.PLAYER_MIN_X,
                                    GameConstants.PLAYER_MAX_X
                                )
                            }
                            PolicePursuitState.FLANK_AND_BOX -> {
                                if (u.boxSide == 0) {
                                    playerX.coerceIn(GameConstants.PLAYER_MIN_X, GameConstants.PLAYER_MAX_X)
                                } else {
                                    (playerX + u.boxSide * 0.42f).coerceIn(
                                        GameConstants.PLAYER_MIN_X,
                                        GameConstants.PLAYER_MAX_X
                                    )
                                }
                            }
                            else -> u.x
                        }

                        val dzErr = (desiredDz - dz).coerceIn(-35f, 35f)
                        val rubberBandMph = (dzErr * 2.15f).coerceIn(-24f, 38f)
                        val maxCopSpeed = (118f + heatLevel * 15f).coerceAtMost(163f)
                        val targetSpeed = when {
                            isLeadBoxer && nextState == PolicePursuitState.FLANK_AND_BOX && dz in 3.5f..8.5f && abs(dx) < 0.28f ->
                                (playerSpeedMph - 9f).coerceIn(12f, maxCopSpeed)
                            else ->
                                (playerSpeedMph + rubberBandMph).coerceIn(14f, maxCopSpeed)
                        }

                        val dampedVx = u.vx * (1f - 3.9f * dt).coerceAtLeast(0f)
                        val steerRate = if (nextState == PolicePursuitState.FLANK_AND_BOX) 2.1f else 1.7f
                        val steerDelta = (desiredX - u.x) * (dt * steerRate).coerceAtMost(1f)
                        val rawNextX = u.x + steerDelta * (1f - (abs(dampedVx) * 0.7f).coerceAtMost(0.85f)) + dampedVx * dt
                        val nextX = rawNextX.coerceIn(GameConstants.PLAYER_MIN_X, GameConstants.PLAYER_MAX_X)
                        val nextVx = if (rawNextX != nextX) -dampedVx * 0.38f else dampedVx
                        val nextSpeed = u.speed + (targetSpeed - u.speed) * (dt * 4.2f).coerceAtMost(1f)
                        val nextZ = u.z + nextSpeed * 0.44704f * dt

                        // Capture distance check (< 7m)
                        if (distM < GameConstants.POLICE_BUST_RANGE_M) {
                            anyWithinCapture = true
                        }

                        // Swept Z-interval collision & momentum takedown physics
                        val newDz = nextZ - playerZ
                        val minDz = if (oldDz < newDz) oldDz else newDz
                        val maxDz = if (oldDz > newDz) oldDz else newDz
                        val combinedHalfLen = GameConstants.PLAYER_COL_HALF_LEN_M + GameConstants.COP_COL_HALF_LEN_M
                        val combinedHalfW = GameConstants.PLAYER_COL_HALF_W_NORM + GameConstants.COP_COL_HALF_W_NORM
                        val newDx = abs(nextX - playerX)
                        val canCollide = u.flankTimer <= 0f || playerNitro
                        if (canCollide && maxDz >= -combinedHalfLen && minDz <= combinedHalfLen && newDx < combinedHalfW) {
                            val sidePush = if (playerX >= nextX) -1f else 1f
                            val highSpeedRam = playerNitro || playerSpeedMph >= 76f || abs(playerLateralVel) > 0.55f
                            val relSpd = abs(playerSpeedMph - nextSpeed)
                            val ramDamage = when {
                                playerNitro -> 115f
                                highSpeedRam -> 68f + relSpd * 0.95f
                                else -> 34f + relSpd * 0.65f
                            }
                            val nextHp = u.hp - ramDamage
                            val overlap = (combinedHalfW - newDx).coerceAtLeast(0f)
                            val playerPushOutX = -sidePush * overlap * 0.62f
                            if (nextHp <= 0f) {
                                val wrecked = u.copy(
                                    x = (nextX + sidePush * overlap * 0.5f).coerceIn(-1.08f, 1.08f),
                                    z = nextZ,
                                    vx = sidePush * 1.45f,
                                    speed = (nextSpeed * 0.65f).coerceAtLeast(18f),
                                    hp = 0f,
                                    state = PolicePursuitState.WRECKED,
                                    wreckTimer = 2.0f,
                                    spinAngle = 10f
                                )
                                slots[i] = wrecked
                                respawnCooldown = 5.2f
                                onTakedown(wrecked)
                                continue
                            } else {
                                // Smooth physics impulse instead of lateral teleport
                                val impulseVx = sidePush * (0.92f + abs(playerLateralVel) * 0.45f).coerceAtMost(1.85f)
                                val selfDmg = if (playerNitro) 0 else (4 + (relSpd * 0.18f).toInt()).coerceIn(3, 12)
                                val knocked = u.copy(
                                    x = (nextX + sidePush * overlap * 0.55f).coerceIn(
                                        GameConstants.PLAYER_MIN_X,
                                        GameConstants.PLAYER_MAX_X
                                    ),
                                    z = nextZ + if (newDz >= 0f) 0.95f else -0.95f,
                                    vx = impulseVx,
                                    speed = (nextSpeed * 0.86f).coerceAtLeast(16f),
                                    hp = nextHp,
                                    state = nextState,
                                    flankTimer = 0.72f
                                )
                                slots[i] = knocked
                                onPlayerImpact(knocked, selfDmg, -sidePush, playerPushOutX)
                                continue
                            }
                        }

                        slots[i] = u.copy(
                            x = nextX,
                            z = nextZ,
                            vx = nextVx,
                            speed = nextSpeed,
                            state = nextState,
                            flankTimer = (u.flankTimer - dt).coerceAtLeast(0f)
                        )
                    }
                }
            }

            rebuildSnapshot()
            return anyWithinCapture to closestDistM
        }

        fun getSlot(idx: Int): PoliceUnit? = if (idx in 0 until capacity) slots[idx] else null

        fun setSlot(idx: Int, unit: PoliceUnit) {
            if (idx in 0 until capacity) {
                slots[idx] = unit
            }
        }

        fun flushSnapshot() = rebuildSnapshot()

        private fun rebuildSnapshot() {
            snapshot.clear()
            for (i in 0 until capacity) {
                slots[i]?.let { snapshot.add(it) }
            }
            immutableSnapshot = if (snapshot.isEmpty()) emptyList() else snapshot.toList()
        }

        fun currentList(): List<PoliceUnit> = immutableSnapshot

        fun evadeActiveUnits(): Int {
            var cleared = 0
            for (i in 0 until capacity) {
                val u = slots[i] ?: continue
                if (u.state != PolicePursuitState.WRECKED && u.state != PolicePursuitState.EVADED) {
                    slots[i] = null
                    cleared++
                }
            }
            respawnCooldown = 4.5f
            rebuildSnapshot()
            return cleared
        }

        fun forceClearNonWrecked() {
            for (i in 0 until capacity) {
                val u = slots[i] ?: continue
                if (u.state != PolicePursuitState.WRECKED) {
                    slots[i] = null
                }
            }
            rebuildSnapshot()
        }
    }
}
