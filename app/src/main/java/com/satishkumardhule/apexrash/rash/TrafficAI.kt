package com.satishkumardhule.apexrash.rash

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.random.Random

/**
 * Fixed-capacity, zero-allocation Traffic Car pool & Petty Blocker AI coordinator.
 * Guarantees 5-7 colorful stylized 3D sedans immediately on frame 1 (15m..140m ahead)
 * and seamlessly recycles distant cars ahead so the highway is never empty.
 */
object TrafficAI {

    val STYLIZED_CAR_PALETTE = listOf(
        Color(0xFF4B9699), // Dusty Coastal Teal
        Color(0xFFB8453E), // Terracotta Red
        Color(0xFFDCA043), // Mustard Ochre
        Color(0xFFE8E6DE), // Porcelain Cream
        Color(0xFF4A74A1), // Vintage Steel Blue
        Color(0xFF68A885), // Sage Mint
        Color(0xFFC4734C), // Warm Clay
        Color(0xFF687A96)  // Slate Blue-Gray
    )

    private const val RECYCLE_BEHIND_M = 22f
    private const val MIN_HEADWAY_M = 54f
    private const val OVERTAKE_TRIGGER_M = 46f

    private val HIGHWAY_TRAFFIC_ROTATION = arrayOf(
        TrafficKind.SEDAN,
        TrafficKind.SPORTS,
        TrafficKind.SUV,
        TrafficKind.HEAVY_TRUCK,
        TrafficKind.PICKUP,
        TrafficKind.MUSCLE,
        TrafficKind.TAXI,
        TrafficKind.VAN,
        TrafficKind.HEAVY_TRUCK
    )

    private fun pickVehicleColor(kind: TrafficKind, seq: Int): Color = when (kind) {
        TrafficKind.TAXI -> Color(0xFFDCA043)
        TrafficKind.VAN -> if (seq % 2 == 0) Color(0xFFE8E6DE) else Color(0xFF687A96)
        TrafficKind.HEAVY_TRUCK -> when (seq % 3) {
            0 -> Color(0xFF4A74A1)
            1 -> Color(0xFFC4734C)
            else -> Color(0xFF68A885)
        }
        TrafficKind.SPORTS -> when (seq % 3) {
            0 -> Color(0xFFB8453E)
            1 -> Color(0xFF4B9699)
            else -> Color(0xFF4A74A1)
        }
        else -> STYLIZED_CAR_PALETTE[seq % STYLIZED_CAR_PALETTE.size]
    }

    private fun baseSpeedForKind(kind: TrafficKind, seed: Int): Float = when (kind) {
        TrafficKind.HEAVY_TRUCK -> 42f + (seed % 4) * 1.8f
        TrafficKind.VAN -> 47f + (seed % 4) * 2.0f
        TrafficKind.PICKUP, TrafficKind.SUV -> 52f + (seed % 5) * 2.4f
        TrafficKind.TAXI, TrafficKind.SEDAN -> 55f + (seed % 5) * 2.8f
        TrafficKind.MUSCLE, TrafficKind.SPORTS -> 62f + (seed % 5) * 3.2f
        else -> 54f
    }

    /**
     * Pre-allocated fixed pool of independent TrafficCar slots (zero per-frame List allocations).
     * Every cruising vehicle keeps its own natural vehicle-class speed, brakes for slower cars ahead,
     * and autonomously changes lanes to overtake instead of tying itself to the player's car.
     */
    class TrafficCarPool(
        val capacity: Int = GameConstants.TRAFFIC_POOL_CAPACITY
    ) {
        private val slots = arrayOfNulls<TrafficCar>(capacity)
        private val laneTargets = FloatArray(capacity)
        private val snapshot = ArrayList<TrafficCar>(capacity)
        @Volatile
        private var immutableSnapshot: List<TrafficCar> = emptyList()
        private var nextId = 1
        private var rivalClearGraceTimer = 0f

        private data class InitialVehicleSpec(
            val x: Float,
            val z: Float,
            val speed: Float,
            val kind: TrafficKind,
            val isRival: Boolean = false
        )

        fun resetForRace(track: RashTrack, diff: RashDifficulty) {
            for (i in 0 until capacity) {
                slots[i] = null
                laneTargets[i] = 0f
            }
            snapshot.clear()
            nextId = 1
            rivalClearGraceTimer = 0f

            val lht = track.isLeftHandTraffic
            val lanes = GameConstants.LANE_CENTERS_NORM
            val rightOuter = if (lht) lanes[0] else lanes[3]
            val innerRight = if (lht) lanes[1] else lanes[2]
            val innerLeft = if (lht) lanes[2] else lanes[1]
            val leftOuter = if (lht) lanes[3] else lanes[0]

            // Clean, generously spaced opening highway traffic leaving wide starting lanes for player & rivals
            val initialSpecs = arrayOf(
                InitialVehicleSpec(rightOuter, 6f, baseSpeedForKind(TrafficKind.MUSCLE, 0), TrafficKind.MUSCLE, isRival = true),
                InitialVehicleSpec(innerLeft, 18f, baseSpeedForKind(TrafficKind.SUV, 1), TrafficKind.SUV),
                InitialVehicleSpec(rightOuter, 38f, baseSpeedForKind(TrafficKind.HEAVY_TRUCK, 2), TrafficKind.HEAVY_TRUCK),
                InitialVehicleSpec(rightOuter, 62f, baseSpeedForKind(TrafficKind.TAXI, 3), TrafficKind.TAXI),
                InitialVehicleSpec(innerRight, 88f, baseSpeedForKind(TrafficKind.HEAVY_TRUCK, 4), TrafficKind.HEAVY_TRUCK),
                InitialVehicleSpec(innerLeft, 116f, baseSpeedForKind(TrafficKind.VAN, 5), TrafficKind.VAN),
                InitialVehicleSpec(leftOuter, 140f, baseSpeedForKind(TrafficKind.PICKUP, 6), TrafficKind.PICKUP)
            )

            for (idx in initialSpecs.indices) {
                if (idx >= capacity) break
                val spec = initialSpecs[idx]
                slots[idx] = TrafficCar(
                    id = nextId++,
                    x = spec.x,
                    z = spec.z,
                    speed = spec.speed,
                    oncoming = false,
                    kind = spec.kind,
                    color = pickVehicleColor(spec.kind, idx),
                    branch = RouteBranch.MAIN,
                    reactionDelay = if (spec.isRival) 0.30f else 0f,
                    aiState = PettyAiState.CRUISING,
                    isRival = spec.isRival
                )
                laneTargets[idx] = spec.x
            }

            // Optional distant heavy rig in outer slow lane (keeps total traffic light at 6..7 vehicles max)
            val targetCount = (7f * diff.trafficMult.coerceAtMost(1.0f)).toInt().coerceIn(initialSpecs.size.coerceAtMost(capacity), capacity)
            for (idx in initialSpecs.size until targetCount) {
                val rawKind = if (idx == initialSpecs.size) {
                    TrafficKind.HEAVY_TRUCK
                } else {
                    HIGHWAY_TRAFFIC_ROTATION[(idx * 3 + 1) % HIGHWAY_TRAFFIC_ROTATION.size]
                }
                val laneX = when (rawKind) {
                    TrafficKind.HEAVY_TRUCK -> if (idx % 2 == 0) rightOuter else innerRight
                    TrafficKind.VAN -> innerRight
                    else -> lanes[(idx * 3) % lanes.size]
                }
                val zPos = 192f + (idx - initialSpecs.size) * 64f
                slots[idx] = TrafficCar(
                    id = nextId++,
                    x = laneX,
                    z = zPos,
                    speed = baseSpeedForKind(rawKind, idx),
                    oncoming = false,
                    kind = rawKind,
                    color = pickVehicleColor(rawKind, idx),
                    branch = RouteBranch.MAIN,
                    reactionDelay = 0f,
                    aiState = PettyAiState.CRUISING,
                    isRival = false
                )
                laneTargets[idx] = laneX
            }
            rebuildSnapshot()
        }

        /**
         * Locks the closest adjacent-lane vehicle into Signal Trap's brief playful blocker reaction
         * ONLY when the player actively flips a turn signal next to that car.
         */
        fun lockClosestAdjacentBlockerNow(
            playerX: Float,
            playerZ: Float,
            playerSpeedMph: Float,
            dir: SignalDirection,
            onEngaged: (TrafficCar) -> Unit
        ): Boolean {
            if (dir == SignalDirection.NONE) return false
            var bestIdx = -1
            var bestDist = Float.MAX_VALUE
            for (i in 0 until capacity) {
                val car = slots[i] ?: continue
                if (car.oncoming ||
                    car.kind == TrafficKind.HEAVY_TRUCK ||
                    car.aiState == PettyAiState.WRECKED ||
                    car.aiState == PettyAiState.BAITED
                ) continue
                val dx = car.x - playerX
                val inTargetLane = when (dir) {
                    SignalDirection.LEFT -> dx < -0.05f && dx > -0.98f
                    SignalDirection.RIGHT -> dx > 0.05f && dx < 0.98f
                    SignalDirection.NONE -> false
                }
                if (!inTargetLane) continue
                val dz = car.z - playerZ
                if (dz < -14f || dz > 36f) continue
                val rivalBias = if (car.isRival) -24f else 0f
                val score = abs(dz) + abs(dx) * 8f + rivalBias
                if (score < bestDist) {
                    bestDist = score
                    bestIdx = i
                }
            }
            if (bestIdx < 0) return false
            val target = slots[bestIdx] ?: return false
            if (target.aiState == PettyAiState.SPEED_MATCH_BLOCK) return true
            val dz = target.z - playerZ
            val dx = target.x - playerX
            val locked = target.copy(
                aiState = PettyAiState.SPEED_MATCH_BLOCK,
                pettyTimer = 4.6f,
                targetOffsetZ = dz.coerceIn(2.0f, 8.0f),
                reactionDelay = 0.30f,
                pettyEngagedOnce = true,
                speed = playerSpeedMph.coerceAtLeast(6f),
                blinkerDir = if (dx > 0f) SignalDirection.LEFT else SignalDirection.RIGHT
            )
            slots[bestIdx] = locked
            rebuildSnapshot()
            onEngaged(locked)
            return true
        }

        fun stepAll(
            dt: Float,
            playerX: Float,
            playerZ: Float,
            playerSpeedMph: Float,
            playerBraking: Boolean,
            playerSignal: SignalDirection,
            signalJustCancelled: Boolean,
            track: RashTrack,
            config: SignalTrapConfig,
            exitObjective: ExitObjective? = null,
            playerY: Float = 0f,
            playerLateralVel: Float = 0f,
            playerNitro: Boolean = false,
            onVaultOver: (TrafficCar) -> Unit = {},
            onEngaged: (TrafficCar) -> Unit,
            onBaited: (TrafficCar) -> Unit,
            onCollisionEvent: (GameConstants.TrafficCollisionEvent) -> Unit,
            onNearMiss: (TrafficCar) -> Unit,
            isSpawnClear: (x: Float, z: Float, halfW: Float, halfL: Float) -> Boolean = { _, _, _, _ -> true }
        ): Int {
            var activeBlockers = 0
            val allLanes = GameConstants.LANE_CENTERS_NORM
            rivalClearGraceTimer = (rivalClearGraceTimer - dt).coerceAtLeast(0f)
            val prevPlayerZ = playerZ - playerSpeedMph * 0.44704f * dt

            // 1. Advance independent traffic slots — zero speed-gluing & zero playerZ teleporting!
            for (i in 0 until capacity) {
                val raw = slots[i] ?: continue
                val oldDz = raw.z - prevPlayerZ

                if (oldDz < -RECYCLE_BEHIND_M || oldDz > 420f) {
                    val recycled = recycleAhead(
                        old = raw,
                        playerZ = playerZ,
                        allLanes = allLanes,
                        isLeftHandTraffic = track.isLeftHandTraffic,
                        isSpawnClear = isSpawnClear
                    )
                    slots[i] = recycled
                    laneTargets[i] = recycled.x
                    continue
                }

                // Integrate lateral recoil velocity, tire damping, hit cooldown, and spin decay
                val nextCooldown = (raw.hitCooldown - dt).coerceAtLeast(0f)
                val gripDamp = if (raw.aiState == PettyAiState.WRECKED) 1.85f else 4.6f
                var nextVx = raw.vx * (1f - gripDamp * dt).coerceAtLeast(0f)
                if (abs(nextVx) < 0.005f) nextVx = 0f
                var steppedX = raw.x + nextVx * dt
                var nextSpinVel = raw.spinVel
                var nextSpinAngle = raw.spinAngle
                if (raw.aiState == PettyAiState.WRECKED) {
                    nextSpinAngle += nextSpinVel * dt
                    nextSpinVel *= (1f - 1.15f * dt).coerceAtLeast(0.15f)
                    if (steppedX < -1.04f || steppedX > 1.04f) {
                        steppedX = steppedX.coerceIn(-1.04f, 1.04f)
                        nextVx = -nextVx * 0.42f
                        nextSpinVel *= 0.85f
                    }
                } else {
                    if (steppedX < -0.96f || steppedX > 0.96f) {
                        steppedX = steppedX.coerceIn(-0.96f, 0.96f)
                        nextVx = -nextVx * 0.35f
                    }
                    // Elastic yaw recovery when bumped non-lethally
                    if (abs(nextSpinAngle) > 0.002f || abs(nextSpinVel) > 0.01f) {
                        nextSpinVel += (-nextSpinAngle * 14f - nextSpinVel * 5.2f) * dt
                        nextSpinAngle = (nextSpinAngle + nextSpinVel * dt).coerceIn(-0.55f, 0.55f)
                    } else {
                        nextSpinAngle = 0f
                        nextSpinVel = 0f
                    }
                }

                var desiredSpeed = raw.speed
                var blinkerDir = raw.blinkerDir
                val nextStability = raw.stability.coerceIn(0f, 1f)

                if (raw.aiState == PettyAiState.CRUISING && abs(nextVx) < 0.08f) {
                    val naturalCruise = baseSpeedForKind(raw.kind, raw.id)
                    val (targetLane, headwaySpeed) = computeAutonomousTrafficSteerAndSpeed(
                        slotIdx = i,
                        car = raw,
                        naturalCruise = naturalCruise,
                        allLanes = allLanes,
                        isLeftHandTraffic = track.isLeftHandTraffic
                    )
                    laneTargets[i] = targetLane
                    val latDiff = targetLane - steppedX
                    if (abs(latDiff) > 0.02f) {
                        val steerRate = if (raw.kind == TrafficKind.HEAVY_TRUCK) 1.0f else 1.85f
                        steppedX += latDiff.coerceIn(-steerRate * dt, steerRate * dt)
                        blinkerDir = if (latDiff > 0f) SignalDirection.RIGHT else SignalDirection.LEFT
                    } else {
                        blinkerDir = SignalDirection.NONE
                    }
                    desiredSpeed = raw.speed + (headwaySpeed - raw.speed) * (dt * 2.6f).coerceAtMost(1f)
                }

                val preStepped = raw.copy(
                    x = steppedX,
                    speed = desiredSpeed,
                    blinkerDir = blinkerDir,
                    vx = nextVx,
                    hitCooldown = nextCooldown,
                    stability = nextStability,
                    spinAngle = nextSpinAngle,
                    spinVel = nextSpinVel
                )

                val car = SignalTrapAiEngine.stepTrafficCar(
                    car = preStepped,
                    dt = dt,
                    playerX = playerX,
                    playerZ = playerZ,
                    playerSpeedMph = playerSpeedMph,
                    playerBraking = playerBraking,
                    playerSignal = playerSignal,
                    signalJustCancelled = signalJustCancelled,
                    config = config,
                    onEngaged = onEngaged,
                    onBaited = { baited ->
                        if (baited.isRival) rivalClearGraceTimer = 2.6f
                        onBaited(baited)
                    }
                )

                if (car.aiState == PettyAiState.SPEED_MATCH_BLOCK) {
                    activeBlockers++
                }

                val newZ = car.z + car.speed * 0.44704f * dt
                val newDz = newZ - playerZ
                val minDz = if (oldDz < newDz) oldDz else newDz
                val maxDz = if (oldDz > newDz) oldDz else newDz
                val spec = GameConstants.vehicleCollisionSpec(car.kind)
                val combinedHalfLen = GameConstants.PLAYER_COL_HALF_LEN_M + spec.halfLengthM
                val combinedHalfW = GameConstants.PLAYER_COL_HALF_W_NORM + spec.halfWidthNorm
                val dxSigned = playerX - car.x
                val dx = abs(dxSigned)
                val dzOverlaps = maxDz >= -combinedHalfLen && minDz <= combinedHalfLen

                if (dzOverlaps && dx < combinedHalfW && car.aiState != PettyAiState.WRECKED && car.hitCooldown <= 0f) {
                    if (playerY >= spec.clearanceHeightM) {
                        if (!car.nearMissed) {
                            slots[i] = car.copy(z = newZ, nearMissed = true)
                            onVaultOver(car)
                            continue
                        }
                    } else {
                        val pushSide = if (dxSigned >= 0f) 1f else -1f
                        val relSpeedMph = playerSpeedMph - car.speed
                        val absRelSpeed = abs(relSpeedMph)
                        val relLatSpeed = abs(playerLateralVel - car.vx)
                        val massSum = GameConstants.PLAYER_MASS + spec.mass
                        val otherMassRatio = spec.mass / massSum
                        val playerMassRatio = GameConstants.PLAYER_MASS / massSum

                        val isPit = oldDz > 1.2f && dx >= combinedHalfW * 0.42f && relLatSpeed >= 0.22f
                        val isRearEnd = !playerNitro && !isPit && oldDz >= combinedHalfLen * 0.45f && dx < combinedHalfW * 0.62f && relSpeedMph > 6f
                        val hitKind = when {
                            playerNitro -> GameConstants.CollisionKind.NITRO_RAM
                            isPit -> GameConstants.CollisionKind.PIT_MANEUVER
                            isRearEnd -> GameConstants.CollisionKind.REAR_END
                            else -> GameConstants.CollisionKind.SIDESWIPE
                        }

                        // Exact lateral depenetration so cars never clip inside each other
                        val overlapX = (combinedHalfW - dx).coerceAtLeast(0f)
                        val playerPushOutX = pushSide * overlapX * otherMassRatio * 1.15f
                        val carPushOutX = -pushSide * overlapX * playerMassRatio * 1.15f

                        val contactSeverity = ((absRelSpeed / 70f) * 0.65f + (relLatSpeed / 1.8f) * 0.55f + if (playerNitro) 0.5f else 0f)
                            .coerceIn(0.28f, 1.35f)

                        val stabilityLoss = when (hitKind) {
                            GameConstants.CollisionKind.NITRO_RAM -> 2.0f
                            GameConstants.CollisionKind.PIT_MANEUVER -> 1.25f
                            GameConstants.CollisionKind.REAR_END -> (0.35f + (absRelSpeed / 65f) * 0.85f) * (1.25f / spec.mass.coerceAtLeast(0.75f))
                            GameConstants.CollisionKind.SIDESWIPE -> (0.42f + relLatSpeed * 0.36f) * (1.15f / spec.mass.coerceAtLeast(0.8f))
                        }
                        val remStability = (car.stability - stabilityLoss).coerceAtLeast(0f)
                        val becomesWrecked = hitKind == GameConstants.CollisionKind.NITRO_RAM ||
                            hitKind == GameConstants.CollisionKind.PIT_MANEUVER ||
                            remStability <= 0f ||
                            (hitKind == GameConstants.CollisionKind.REAR_END && relSpeedMph > 56f && car.kind != TrafficKind.HEAVY_TRUCK)

                        val impulseStrength = when (hitKind) {
                            GameConstants.CollisionKind.NITRO_RAM -> 2.2f
                            GameConstants.CollisionKind.PIT_MANEUVER -> 1.65f
                            GameConstants.CollisionKind.REAR_END -> 0.55f + contactSeverity * 0.45f
                            GameConstants.CollisionKind.SIDESWIPE -> 0.82f + relLatSpeed * 0.55f
                        }

                        val carSpeedDelta = when (hitKind) {
                            GameConstants.CollisionKind.REAR_END -> (1f + spec.restitution) * playerMassRatio * relSpeedMph.coerceAtLeast(8f)
                            GameConstants.CollisionKind.NITRO_RAM -> 18f * playerMassRatio
                            else -> -6f * contactSeverity
                        }
                        val playerSpeedDelta = when (hitKind) {
                            GameConstants.CollisionKind.REAR_END -> -(1f + spec.restitution) * otherMassRatio * relSpeedMph.coerceAtLeast(8f)
                            GameConstants.CollisionKind.NITRO_RAM -> -3f * otherMassRatio
                            GameConstants.CollisionKind.PIT_MANEUVER -> -4.5f * otherMassRatio
                            GameConstants.CollisionKind.SIDESWIPE -> -(2.5f + absRelSpeed * 0.08f) * otherMassRatio
                        }

                        val selfDmg = when (hitKind) {
                            GameConstants.CollisionKind.NITRO_RAM -> (1f * otherMassRatio * 2f).toInt().coerceIn(0, 3)
                            GameConstants.CollisionKind.PIT_MANEUVER -> (2f + contactSeverity * 2f * otherMassRatio).toInt().coerceIn(1, 7)
                            GameConstants.CollisionKind.SIDESWIPE -> ((2f + contactSeverity * 3.5f) * otherMassRatio * 1.8f).toInt().coerceIn(1, 10)
                            GameConstants.CollisionKind.REAR_END -> ((5f + relSpeedMph * 0.24f) * (0.65f + otherMassRatio * 1.4f)).toInt().coerceIn(5, 28)
                        }

                        val updatedCar = car.copy(
                            x = (car.x + carPushOutX).coerceIn(-1.08f, 1.08f),
                            z = if (hitKind == GameConstants.CollisionKind.REAR_END) newZ + 1.15f else newZ,
                            speed = (car.speed + carSpeedDelta).coerceIn(12f, 130f),
                            vx = (car.vx - pushSide * impulseStrength * playerMassRatio * 1.55f).coerceIn(-2.1f, 2.1f),
                            hitCooldown = if (becomesWrecked) 1.5f else 0.36f,
                            stability = remStability,
                            aiState = if (becomesWrecked) PettyAiState.WRECKED else car.aiState,
                            spinAngle = if (!becomesWrecked) (-pushSide * 0.22f * contactSeverity).coerceIn(-0.45f, 0.45f) else car.spinAngle + (-pushSide * 0.14f),
                            spinVel = if (becomesWrecked) -pushSide * (4.8f + contactSeverity * 2.2f) else -pushSide * 2.4f,
                            lastHitKind = hitKind.name
                        )
                        if (becomesWrecked && updatedCar.isRival) rivalClearGraceTimer = 3.2f
                        slots[i] = updatedCar
                        onCollisionEvent(
                            GameConstants.TrafficCollisionEvent(
                                car = updatedCar,
                                kind = hitKind,
                                pushSide = pushSide,
                                playerPushOutX = playerPushOutX,
                                playerSpeedDeltaMph = playerSpeedDelta,
                                selfDamage = selfDmg,
                                isTakedown = becomesWrecked,
                                contactXNorm = (playerX + updatedCar.x) * 0.5f,
                                contactDz = newDz,
                                impactSeverity = contactSeverity
                            )
                        )
                        continue
                    }
                }

                var nearMissed = car.nearMissed
                val nearMissOuter = combinedHalfW + 0.24f
                if (!nearMissed && newDz < -1.2f && newDz > -12f && dx in combinedHalfW..nearMissOuter && playerSpeedMph > 60f) {
                    nearMissed = true
                    onNearMiss(car)
                }

                slots[i] = car.copy(z = newZ, nearMissed = nearMissed)
            }

            // 2. Zero-allocation traffic-to-traffic lateral & longitudinal separation pass (always re-reads latest slot!)
            for (i in 0 until capacity) {
                if (slots[i] == null) continue
                for (j in i + 1 until capacity) {
                    val a = slots[i] ?: break
                    val b = slots[j] ?: continue
                    val specA = GameConstants.vehicleCollisionSpec(a.kind)
                    val specB = GameConstants.vehicleCollisionSpec(b.kind)
                    val dzSigned = b.z - a.z
                    val dzAB = abs(dzSigned)
                    val minLen = specA.halfLengthM + specB.halfLengthM + GameConstants.MIN_BUMPER_GAP_M
                    if (dzAB >= minLen) continue
                    val dxSigned = a.x - b.x
                    val minW = specA.halfWidthNorm + specB.halfWidthNorm + GameConstants.MIN_SIDE_GAP_NORM
                    if (abs(dxSigned) >= minW) continue

                    val overlapX = minW - abs(dxSigned)
                    val overlapZ = minLen - dzAB
                    val totalM = specA.mass + specB.mass
                    val wA = specB.mass / totalM
                    val wB = specA.mass / totalM

                    if (overlapX / minW <= overlapZ / minLen) {
                        val push = if (dxSigned >= 0f) 1f else -1f
                        val newAX = (a.x + push * overlapX * wA).coerceIn(-0.98f, 0.98f)
                        val newBX = (b.x - push * overlapX * wB).coerceIn(-0.98f, 0.98f)
                        if (abs(newAX - newBX) >= minW - 0.01f) {
                            val relVx = a.vx - b.vx
                            val bounceImpulse = if (relVx * push < 0f) (-relVx * push) * 0.55f else 0.14f
                            slots[i] = a.copy(
                                x = newAX,
                                vx = (a.vx + push * bounceImpulse * wA).coerceIn(-1.8f, 1.8f)
                            )
                            slots[j] = b.copy(
                                x = newBX,
                                vx = (b.vx - push * bounceImpulse * wB).coerceIn(-1.8f, 1.8f)
                            )
                            continue
                        }
                    }

                    // Longitudinal bumper-to-bumper fallback + trailing speed match
                    val pushZ = if (dzSigned >= 0f) 1f else -1f
                    val newAZ = a.z - pushZ * overlapZ * wA
                    val newBZ = b.z + pushZ * overlapZ * wB
                    val speedA = if (pushZ > 0f && a.speed > b.speed) b.speed else a.speed
                    val speedB = if (pushZ < 0f && b.speed > a.speed) a.speed else b.speed
                    slots[i] = a.copy(z = newAZ, speed = speedA)
                    slots[j] = b.copy(z = newBZ, speed = speedB)
                }
            }

            rebuildSnapshot()
            return activeBlockers
        }

        /**
         * Independent cruising AI: maintains its own vehicle-class cruise speed, slows gracefully
         * if boxed behind another vehicle, and autonomously merges into an open adjacent lane to pass.
         */
        private fun computeAutonomousTrafficSteerAndSpeed(
            slotIdx: Int,
            car: TrafficCar,
            naturalCruise: Float,
            allLanes: FloatArray,
            isLeftHandTraffic: Boolean
        ): Pair<Float, Float> {
            val currentLaneIdx = GameConstants.nearestLaneIndex(car.x)
            var desiredLaneX = laneTargets[slotIdx].takeIf { it != 0f } ?: allLanes[currentLaneIdx]
            var blockedGap = Float.MAX_VALUE
            var blockingSpeed = naturalCruise

            for (j in 0 until capacity) {
                if (j == slotIdx) continue
                val other = slots[j] ?: continue
                if (other.aiState == PettyAiState.WRECKED) continue
                if (abs(other.x - desiredLaneX) > 0.24f) continue
                val gap = other.z - car.z
                if (gap in 2f..MIN_HEADWAY_M && other.speed < naturalCruise && gap < blockedGap) {
                    blockedGap = gap
                    blockingSpeed = other.speed
                }
            }

            // Count distinct other lanes already occupied near this car's longitudinal band (anti-wall fairness)
            var bandOccupiedMask = 1 shl currentLaneIdx
            var bandOtherLanes = 0
            var otherAvgZ = 0f
            for (j in 0 until capacity) {
                if (j == slotIdx) continue
                val other = slots[j] ?: continue
                if (other.aiState == PettyAiState.WRECKED) continue
                if (abs(other.z - car.z) < 30f) {
                    val oLane = GameConstants.nearestLaneIndex(other.x)
                    val bit = 1 shl oLane
                    if ((bandOccupiedMask and bit) == 0) {
                        bandOccupiedMask = bandOccupiedMask or bit
                        bandOtherLanes++
                        otherAvgZ += other.z
                    }
                }
            }

            // Try autonomous lane-change overtake if closing in on a slower car and band won't wall off
            if (blockedGap < OVERTAKE_TRIGGER_M && car.kind != TrafficKind.HEAVY_TRUCK && bandOtherLanes < 2) {
                val candOffsets = if ((car.id % 2) == 0) intArrayOf(-1, 1) else intArrayOf(1, -1)
                for (off in candOffsets) {
                    val adjIdx = currentLaneIdx + off
                    if (adjIdx !in allLanes.indices) continue
                    // Keep vans out of the fastest inner lane
                    val isFastLane = if (isLeftHandTraffic) adjIdx >= 2 else adjIdx <= 1
                    if (car.kind == TrafficKind.VAN && isFastLane) continue
                    val candX = allLanes[adjIdx]
                    var laneClear = true
                    for (j in 0 until capacity) {
                        if (j == slotIdx) continue
                        val other = slots[j] ?: continue
                        if (abs(other.x - candX) < 0.38f && abs(other.z - car.z) < 42f) {
                            laneClear = false
                            break
                        }
                    }
                    if (laneClear) {
                        desiredLaneX = candX
                        return desiredLaneX to naturalCruise
                    }
                }
            }

            // Anti-rolling-wall speed stagger: if 2+ other lanes are already occupied within ±30m,
            // ease back (or pull gently ahead if leading) so 4 cars can never form an impassable wall.
            val targetSpeed = when {
                blockedGap < MIN_HEADWAY_M -> (blockingSpeed - 1.5f).coerceAtLeast(24f)
                bandOtherLanes >= 2 -> {
                    val meanZ = otherAvgZ / bandOtherLanes
                    if (car.z <= meanZ) (naturalCruise - 14f).coerceAtLeast(24f)
                    else naturalCruise + 12f
                }
                else -> naturalCruise
            }
            return desiredLaneX to targetSpeed
        }

        private fun recycleAhead(
            old: TrafficCar,
            playerZ: Float,
            allLanes: FloatArray,
            isLeftHandTraffic: Boolean,
            isSpawnClear: (x: Float, z: Float, halfW: Float, halfL: Float) -> Boolean
        ): TrafficCar {
            var laneX = allLanes[Random.nextInt(allLanes.size)]
            var bestZ = playerZ + 125f + Random.nextFloat() * 175f
            var laneIdx = GameConstants.nearestLaneIndex(laneX)
            var isFastLane = if (isLeftHandTraffic) laneIdx >= 2 else laneIdx <= 1
            var candidateKind = HIGHWAY_TRAFFIC_ROTATION[(nextId * 3 + laneIdx) % HIGHWAY_TRAFFIC_ROTATION.size]
            var kind = if (isFastLane && (candidateKind == TrafficKind.HEAVY_TRUCK || candidateKind == TrafficKind.VAN)) {
                if (nextId % 2 == 0) TrafficKind.SPORTS else TrafficKind.SEDAN
            } else {
                candidateKind
            }
            // Wide anti-tailgate, anti-wall-off & cross-pool clearance check
            for (pass in 0..15) {
                val spec = GameConstants.vehicleCollisionSpec(kind)
                var sameLaneClash = false
                var bandCrowdedCount = 0
                for (k in 0 until capacity) {
                    val other = slots[k] ?: continue
                    if (other.id == old.id) continue
                    val dzDiff = abs(other.z - bestZ)
                    if (abs(other.x - laneX) < 0.36f && dzDiff < MIN_HEADWAY_M) {
                        sameLaneClash = true
                    }
                    if (dzDiff < 30f) {
                        bandCrowdedCount++
                    }
                }
                val crossPoolClear = isSpawnClear(laneX, bestZ, spec.halfWidthNorm, spec.halfLengthM)
                if (!sameLaneClash && bandCrowdedCount < 1 && crossPoolClear) break
                if (pass % 2 == 1) {
                    laneIdx = (laneIdx + 1) % allLanes.size
                    laneX = allLanes[laneIdx]
                    isFastLane = if (isLeftHandTraffic) laneIdx >= 2 else laneIdx <= 1
                    candidateKind = HIGHWAY_TRAFFIC_ROTATION[(nextId * 3 + laneIdx) % HIGHWAY_TRAFFIC_ROTATION.size]
                    kind = if (isFastLane && (candidateKind == TrafficKind.HEAVY_TRUCK || candidateKind == TrafficKind.VAN)) {
                        if (nextId % 2 == 0) TrafficKind.SPORTS else TrafficKind.SEDAN
                    } else {
                        candidateKind
                    }
                }
                bestZ += 42f
            }

            // Completely independent natural cruising speed (never tied to player's speed!)
            val baseSpeed = baseSpeedForKind(kind, nextId)
            return TrafficCar(
                id = nextId++,
                x = laneX,
                z = bestZ,
                speed = baseSpeed,
                oncoming = false,
                kind = kind,
                color = pickVehicleColor(kind, nextId),
                branch = RouteBranch.MAIN,
                reactionDelay = 0f,
                aiState = PettyAiState.CRUISING,
                blinkerDir = SignalDirection.NONE,
                nearMissed = false,
                isRival = old.isRival
            )
        }

        fun getSlot(idx: Int): TrafficCar? = if (idx in 0 until capacity) slots[idx] else null

        fun setSlot(idx: Int, car: TrafficCar) {
            if (idx in 0 until capacity) {
                slots[idx] = car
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

        fun currentList(): List<TrafficCar> = immutableSnapshot

        fun activeCount(): Int = snapshot.size
    }
}
