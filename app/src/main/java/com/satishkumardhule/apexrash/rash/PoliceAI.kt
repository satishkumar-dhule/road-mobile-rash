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
            onPlayerImpact: (PoliceUnit, Int, Float) -> Unit,
            onEvadedAll: () -> Unit
        ): Pair<Boolean, Float> {
            val targetCount = heatLevel.coerceIn(0, capacity)
            respawnCooldown = (respawnCooldown - dt).coerceAtLeast(0f)

            var activePursuers = 0
            for (i in 0 until capacity) {
                val u = slots[i]
                if (u != null && u.state != PolicePursuitState.EVADED) {
                    activePursuers++
                }
            }

            // Spawn backup cruisers far enough out so GPS telegraphs them fairly before engagement
            if (targetCount > 0 && activePursuers < targetCount && respawnCooldown <= 0f) {
                for (i in 0 until capacity) {
                    val cur = slots[i]
                    if (cur == null || cur.state == PolicePursuitState.EVADED) {
                        val lanes = GameConstants.LANE_CENTERS_NORM
                        val spawnLane = when (i % 3) {
                            0 -> lanes[0]
                            1 -> lanes[3]
                            else -> lanes[2]
                        }
                        val spawnFromBehind = (i % 2 == 0)
                        val spawnDz = if (spawnFromBehind) -(48f + i * 12f) else (105f + i * 20f)
                        slots[i] = PoliceUnit(
                            id = nextId++,
                            x = spawnLane,
                            z = playerZ + spawnDz,
                            speed = if (spawnFromBehind) (playerSpeedMph + 24f).coerceAtLeast(64f) else (playerSpeedMph * 0.80f).coerceAtLeast(42f),
                            hp = 100f,
                            maxHp = 100f,
                            state = PolicePursuitState.INTERCEPT,
                            boxSide = if (i % 2 == 0) -1 else 1,
                            flankTimer = 0.5f
                        )
                        respawnCooldown = 2.1f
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
                        val nextX = (u.x + u.vx * dt).coerceIn(-1.22f, 1.22f)
                        slots[i] = u.copy(
                            x = nextX,
                            z = nextZ,
                            speed = nextSpeed,
                            wreckTimer = rem,
                            spinAngle = u.spinAngle + 420f * dt
                        )
                    }

                    PolicePursuitState.EVADED -> {
                        slots[i] = null
                    }

                    PolicePursuitState.INTERCEPT, PolicePursuitState.FLANK_AND_BOX -> {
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

                        val isLeadBoxer = (i == 0 && targetCount >= 2)
                        val nextState = if (abs(dz) <= 18f) {
                            PolicePursuitState.FLANK_AND_BOX
                        } else {
                            PolicePursuitState.INTERCEPT
                        }

                        val desiredDz = when {
                            nextState == PolicePursuitState.INTERCEPT -> 4.5f
                            isLeadBoxer -> 5.8f // pulls ahead to brake/box player
                            else -> if (u.boxSide > 0) 2.2f else -2.2f
                        }

                        val desiredX = when (nextState) {
                            PolicePursuitState.INTERCEPT -> {
                                (playerX + u.boxSide * 0.46f).coerceIn(
                                    GameConstants.PLAYER_MIN_X,
                                    GameConstants.PLAYER_MAX_X
                                )
                            }
                            PolicePursuitState.FLANK_AND_BOX -> {
                                if (isLeadBoxer && dz > 3.5f) {
                                    // Weave in front to slow player down
                                    playerX.coerceIn(GameConstants.PLAYER_MIN_X, GameConstants.PLAYER_MAX_X)
                                } else {
                                    // Hold flanking lane with fair counter-steering room
                                    (playerX + u.boxSide * 0.36f).coerceIn(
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

                        val steerRate = if (nextState == PolicePursuitState.FLANK_AND_BOX) 2.1f else 1.7f
                        val nextX = (u.x + (desiredX - u.x) * (dt * steerRate).coerceAtMost(1f))
                            .coerceIn(GameConstants.PLAYER_MIN_X, GameConstants.PLAYER_MAX_X)
                        val nextSpeed = u.speed + (targetSpeed - u.speed) * (dt * 4.2f).coerceAtMost(1f)
                        val nextZ = u.z + nextSpeed * 0.44704f * dt

                        // Capture distance check (< 7m)
                        if (distM < GameConstants.POLICE_BUST_RANGE_M) {
                            anyWithinCapture = true
                        }

                        // Collision / Takedown physics (gated by flankTimer except on Nitro ram so no cheap multi-frame hits!)
                        val newDz = nextZ - playerZ
                        val newDx = abs(nextX - playerX)
                        val canCollide = u.flankTimer <= 0f || playerNitro
                        if (canCollide && newDz in -4.3f..4.3f && newDx < 0.24f) {
                            val sidePush = if (playerX >= nextX) -1f else 1f
                            val highSpeedRam = playerNitro || playerSpeedMph >= 76f || abs(playerLateralVel) > 0.65f
                            val relSpd = abs(playerSpeedMph - nextSpeed)
                            val ramDamage = when {
                                playerNitro -> 110f
                                highSpeedRam -> 70f + relSpd * 0.9f
                                else -> 36f + relSpd * 0.6f
                            }
                            val nextHp = u.hp - ramDamage
                            if (nextHp <= 0f) {
                                val wrecked = u.copy(
                                    x = nextX,
                                    z = nextZ,
                                    vx = sidePush * 0.92f,
                                    speed = (nextSpeed * 0.65f).coerceAtLeast(18f),
                                    hp = 0f,
                                    state = PolicePursuitState.WRECKED,
                                    wreckTimer = 2.0f,
                                    spinAngle = 8f
                                )
                                slots[i] = wrecked
                                respawnCooldown = 5.2f
                                onTakedown(wrecked)
                                continue
                            } else {
                                // Bump police unit sideways & apply fair impact cooldown so one graze never double-hits
                                val bumpedX = (nextX + sidePush * 0.30f).coerceIn(
                                    GameConstants.PLAYER_MIN_X,
                                    GameConstants.PLAYER_MAX_X
                                )
                                val selfDmg = if (playerNitro) 0 else (5 + (relSpd * 0.18f).toInt()).coerceIn(4, 13)
                                val knocked = u.copy(
                                    x = bumpedX,
                                    z = nextZ + if (newDz >= 0f) 1.6f else -1.6f,
                                    speed = (nextSpeed * 0.84f).coerceAtLeast(16f),
                                    hp = nextHp,
                                    state = nextState,
                                    flankTimer = 0.95f
                                )
                                slots[i] = knocked
                                onPlayerImpact(knocked, selfDmg, -sidePush)
                                continue
                            }
                        }

                        slots[i] = u.copy(
                            x = nextX,
                            z = nextZ,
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
