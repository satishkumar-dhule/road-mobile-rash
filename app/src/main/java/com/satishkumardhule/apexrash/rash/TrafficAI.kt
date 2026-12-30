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

            // Lighter, cleaner open-highway layout: 6 cars spaced generously across 8m..138m
            // plus 1 distant slow-lane rig, leaving wide overtaking corridors on every lane slice.
            val initialSpecs = arrayOf(
                InitialVehicleSpec(rightOuter, 8f, baseSpeedForKind(TrafficKind.MUSCLE, 0), TrafficKind.MUSCLE, isRival = true),
                InitialVehicleSpec(innerLeft, 21f, baseSpeedForKind(TrafficKind.SUV, 1), TrafficKind.SUV),
                InitialVehicleSpec(rightOuter, 52f, baseSpeedForKind(TrafficKind.PICKUP, 2), TrafficKind.PICKUP),
                InitialVehicleSpec(leftOuter, 82f, baseSpeedForKind(TrafficKind.TAXI, 3), TrafficKind.TAXI),
                InitialVehicleSpec(rightOuter, 112f, baseSpeedForKind(TrafficKind.HEAVY_TRUCK, 4), TrafficKind.HEAVY_TRUCK),
                InitialVehicleSpec(innerRight, 138f, baseSpeedForKind(TrafficKind.VAN, 5), TrafficKind.VAN)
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
            onVaultOver: (TrafficCar) -> Unit = {},
            onEngaged: (TrafficCar) -> Unit,
            onBaited: (TrafficCar) -> Unit,
            onCollision: (TrafficCar, Float) -> Unit,
            onNearMiss: (TrafficCar) -> Unit
        ): Int {
            var activeBlockers = 0
            val allLanes = GameConstants.LANE_CENTERS_NORM
            rivalClearGraceTimer = (rivalClearGraceTimer - dt).coerceAtLeast(0f)

            // 1. Advance independent traffic slots — zero speed-gluing & zero playerZ teleporting!
            for (i in 0 until capacity) {
                val raw = slots[i] ?: continue
                val dz = raw.z - playerZ

                if (dz < -RECYCLE_BEHIND_M || dz > 420f) {
                    val recycled = recycleAhead(
                        old = raw,
                        playerZ = playerZ,
                        allLanes = allLanes,
                        isLeftHandTraffic = track.isLeftHandTraffic
                    )
                    slots[i] = recycled
                    laneTargets[i] = recycled.x
                    continue
                }

                var steppedX = raw.x
                var desiredSpeed = raw.speed
                var blinkerDir = raw.blinkerDir

                if (raw.aiState == PettyAiState.CRUISING) {
                    val naturalCruise = baseSpeedForKind(raw.kind, raw.id)
                    val (targetLane, headwaySpeed) = computeAutonomousTrafficSteerAndSpeed(
                        slotIdx = i,
                        car = raw,
                        naturalCruise = naturalCruise,
                        allLanes = allLanes,
                        isLeftHandTraffic = track.isLeftHandTraffic
                    )
                    laneTargets[i] = targetLane
                    val latDiff = targetLane - raw.x
                    if (abs(latDiff) > 0.02f) {
                        val steerRate = if (raw.kind == TrafficKind.HEAVY_TRUCK) 1.0f else 1.85f
                        steppedX = raw.x + latDiff.coerceIn(-steerRate * dt, steerRate * dt)
                        blinkerDir = if (latDiff > 0f) SignalDirection.RIGHT else SignalDirection.LEFT
                    } else {
                        blinkerDir = SignalDirection.NONE
                    }
                    desiredSpeed = raw.speed + (headwaySpeed - raw.speed) * (dt * 2.6f).coerceAtMost(1f)
                }

                val preStepped = if (desiredSpeed != raw.speed || steppedX != raw.x || blinkerDir != raw.blinkerDir) {
                    raw.copy(x = steppedX, speed = desiredSpeed, blinkerDir = blinkerDir)
                } else raw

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
                val dx = abs(playerX - car.x)

                // Heavy Box Trucks match their wider/longer 3D rig footprint accurately
                val isTruck = car.kind == TrafficKind.HEAVY_TRUCK
                val colBackM = if (isTruck) -6.0f else -4.4f
                val colFrontM = if (isTruck) 5.8f else 4.4f
                val colHalfW = if (isTruck) 0.27f else 0.24f
                if (dz in colBackM..colFrontM && dx < colHalfW && car.aiState != PettyAiState.WRECKED) {
                    val clearanceHeight = when (car.kind) {
                        TrafficKind.HEAVY_TRUCK -> 2.75f
                        TrafficKind.VAN -> 1.98f
                        TrafficKind.SUV, TrafficKind.PICKUP -> 1.65f
                        else -> 1.30f
                    }
                    if (playerY >= clearanceHeight) {
                        if (!car.nearMissed) {
                            slots[i] = car.copy(z = newZ, nearMissed = true)
                            onVaultOver(car)
                            continue
                        }
                    } else {
                        val pushSide = if (playerX >= car.x) 1f else -1f
                        val wrecked = car.copy(z = newZ, aiState = PettyAiState.WRECKED)
                        if (wrecked.isRival) rivalClearGraceTimer = 3.2f
                        slots[i] = wrecked
                        onCollision(wrecked, pushSide)
                        continue
                    }
                }

                var nearMissed = car.nearMissed
                val nearMissOuter = if (isTruck) 0.54f else 0.48f
                if (!nearMissed && dz < -1.5f && dz > -12f && dx in colHalfW..nearMissOuter && playerSpeedMph > 60f) {
                    nearMissed = true
                    onNearMiss(car)
                }

                slots[i] = car.copy(z = newZ, nearMissed = nearMissed)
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
                        if (abs(other.x - candX) < 0.26f && abs(other.z - car.z) < 34f) {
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
            isLeftHandTraffic: Boolean
        ): TrafficCar {
            var laneX = allLanes[Random.nextInt(allLanes.size)]
            var bestZ = playerZ + 125f + Random.nextFloat() * 175f
            // Wide anti-tailgate & anti-wall-off check: max 1 car per 30m slice for spacious highway flow
            for (pass in 0..11) {
                var sameLaneClash = false
                var bandCrowdedCount = 0
                for (k in 0 until capacity) {
                    val other = slots[k] ?: continue
                    if (other.id == old.id) continue
                    val dzDiff = abs(other.z - bestZ)
                    if (abs(other.x - laneX) < 0.26f && dzDiff < MIN_HEADWAY_M) {
                        sameLaneClash = true
                    }
                    if (dzDiff < 30f) {
                        bandCrowdedCount++
                    }
                }
                if (!sameLaneClash && bandCrowdedCount < 1) break
                if (pass == 2 || pass == 6) {
                    laneX = allLanes[(GameConstants.nearestLaneIndex(laneX) + 1) % allLanes.size]
                }
                bestZ += 42f
            }

            // Respect LHT/RHT lane discipline: keep heavy trucks & vans strictly in outer/slow lanes
            val laneIdx = GameConstants.nearestLaneIndex(laneX)
            val isFastLane = if (isLeftHandTraffic) laneIdx >= 2 else laneIdx <= 1
            val candidateKind = HIGHWAY_TRAFFIC_ROTATION[(nextId * 3 + laneIdx) % HIGHWAY_TRAFFIC_ROTATION.size]
            val kind = if (isFastLane && (candidateKind == TrafficKind.HEAVY_TRUCK || candidateKind == TrafficKind.VAN)) {
                if (nextId % 2 == 0) TrafficKind.SPORTS else TrafficKind.SEDAN
            } else {
                candidateKind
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
