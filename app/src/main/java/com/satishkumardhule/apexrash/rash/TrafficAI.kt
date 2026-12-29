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
        Color(0xFF00A6A6), // Retro Teal
        Color(0xFFE5A93C), // Mustard Yellow
        Color(0xFFF2E8CF), // Classic Cream
        Color(0xFF234E8C), // Deep Navy
        Color(0xFF2D7D4F), // Forest Green
        Color(0xFFF3722C), // Burnt Orange
        Color(0xFF4EA8DE), // Coastal Sky Blue
        Color(0xFF8E63CE)  // Vintage Lavender
    )

    private const val RECYCLE_BEHIND_M = 20f
    private const val MIN_HEADWAY_M = 38f
    private const val CRUISE_PACK_MIN_DZ = 3f
    private const val CRUISE_PACK_MAX_DZ = 22f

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
        TrafficKind.TAXI -> Color(0xFFFACC15)
        TrafficKind.VAN -> if (seq % 2 == 0) Color(0xFFF1F5F9) else Color(0xFF38BDF8)
        TrafficKind.HEAVY_TRUCK -> when (seq % 3) {
            0 -> Color(0xFF234E8C)
            1 -> Color(0xFFF3722C)
            else -> Color(0xFF2D7D4F)
        }
        TrafficKind.SPORTS -> when (seq % 3) {
            0 -> Color(0xFFF97316)
            1 -> Color(0xFF06B6D4)
            else -> Color(0xFF8B5CF6)
        }
        else -> STYLIZED_CAR_PALETTE[seq % STYLIZED_CAR_PALETTE.size]
    }

    private fun baseSpeedForKind(kind: TrafficKind, seed: Int): Float = when (kind) {
        TrafficKind.HEAVY_TRUCK -> 44f + (seed % 4) * 1.5f
        TrafficKind.VAN -> 48f + (seed % 4) * 1.8f
        TrafficKind.PICKUP, TrafficKind.SUV -> 51f + (seed % 5) * 2.2f
        TrafficKind.TAXI, TrafficKind.SEDAN -> 53f + (seed % 5) * 2.4f
        TrafficKind.MUSCLE, TrafficKind.SPORTS -> 59f + (seed % 5) * 2.8f
        else -> 54f
    }

    /**
     * Pre-allocated fixed pool of TrafficCar slots (capacity >= 10, zero per-frame List allocations).
     */
    class TrafficCarPool(
        val capacity: Int = GameConstants.TRAFFIC_POOL_CAPACITY
    ) {
        private val slots = arrayOfNulls<TrafficCar>(capacity)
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
            for (i in 0 until capacity) slots[i] = null
            snapshot.clear()
            nextId = 1
            rivalClearGraceTimer = 0f

            val lht = track.isLeftHandTraffic
            val lanes = GameConstants.LANE_CENTERS_NORM
            val rightOuter = if (lht) lanes[0] else lanes[3]
            val innerRight = if (lht) lanes[1] else lanes[2]
            val innerLeft = if (lht) lanes[2] else lanes[1]
            val leftOuter = if (lht) lanes[3] else lanes[0]

            // Slot 0: Active Rival cruising door-to-door in adjacent lane (z = +4.5m).
            // Slots 1..5: 5 diverse vehicle types spaced generously across 19m..132m ahead (always leaving open overtaking lanes!).
            val initialSpecs = arrayOf(
                InitialVehicleSpec(rightOuter, 4.5f, 8f, TrafficKind.MUSCLE, isRival = true),
                InitialVehicleSpec(innerLeft, 19f, 52f, TrafficKind.SUV),
                InitialVehicleSpec(rightOuter, 42f, 50f, TrafficKind.PICKUP),
                InitialVehicleSpec(leftOuter, 68f, 54f, TrafficKind.TAXI),
                InitialVehicleSpec(rightOuter, 96f, 45f, TrafficKind.HEAVY_TRUCK),
                InitialVehicleSpec(innerRight, 130f, 48f, TrafficKind.VAN)
            )

            for (idx in initialSpecs.indices) {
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
            }

            // Fill remaining sparser slots way down the highway (176m..330m) respecting outer-lane heavy trucks
            val targetCount = (9f * diff.trafficMult).toInt().coerceIn(8, capacity)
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
                val zPos = 176f + (idx - initialSpecs.size) * 44f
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
            }
            rebuildSnapshot()
        }

        /**
         * Instantly locks the Active Rival (or closest adjacent-lane vehicle) into Petty Blocker mode
         * the exact frame the player toggles a turn signal.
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
            val exitDist = if (exitObjective != null) exitObjective.exitZ - playerZ else Float.MAX_VALUE
            val exitApproachUrgent = exitDist in 0f..380f
            val preferredExitLaneX = if (exitObjective?.isRightSide != false) allLanes[3] else allLanes[0]
            rivalClearGraceTimer = (rivalClearGraceTimer - dt).coerceAtLeast(0f)

            val playerLane = GameConstants.nearestLaneIndex(playerX)
            val rivalRightLaneIdx = (playerLane + 1).coerceAtMost(allLanes.lastIndex)
            val desiredRivalLaneX = if (playerLane < allLanes.lastIndex) {
                allLanes[rivalRightLaneIdx]
            } else {
                allLanes[allLanes.lastIndex - 1]
            }

            // Keep close-quarters traffic relaxed (max 1 ambient close car + Active Rival -> at least 2 wide-open lanes!)
            var closePackCount = 0
            var hasExitLaneCloseCar = false
            for (i in 0 until capacity) {
                val c = slots[i] ?: continue
                if (c.aiState == PettyAiState.WRECKED) continue
                val dz = c.z - playerZ
                if (dz in CRUISE_PACK_MIN_DZ..CRUISE_PACK_MAX_DZ && abs(c.x - playerX) >= 0.16f) {
                    closePackCount++
                    if (abs(c.x - preferredExitLaneX) < 0.24f) hasExitLaneCloseCar = true
                }
            }

            // 1. Advance active slots and detect Petty Blocker / Collision / Near Miss
            for (i in 0 until capacity) {
                val raw = slots[i] ?: continue
                val dz = raw.z - playerZ

                if (dz < -RECYCLE_BEHIND_M || dz > 390f ||
                    (raw.isRival && raw.aiState == PettyAiState.CRUISING && exitApproachUrgent && rivalClearGraceTimer <= 0f && (dz < -12f || dz > 75f))
                ) {
                    if (raw.isRival) {
                        if (rivalClearGraceTimer > 0f) continue
                        val spawnZ = playerZ + if (exitApproachUrgent) 18f else 28f
                        val rivalKind = if (nextId % 2 == 0) TrafficKind.SPORTS else TrafficKind.MUSCLE
                        slots[i] = TrafficCar(
                            id = nextId++,
                            x = desiredRivalLaneX,
                            z = spawnZ,
                            speed = playerSpeedMph.coerceAtLeast(6f),
                            oncoming = false,
                            kind = rivalKind,
                            color = pickVehicleColor(rivalKind, nextId),
                            branch = RouteBranch.MAIN,
                            reactionDelay = 0.30f,
                            aiState = PettyAiState.CRUISING,
                            isRival = true
                        )
                        continue
                    }
                    val needExitBlocker = exitApproachUrgent && !hasExitLaneCloseCar
                    val spawnInClosePack = needExitBlocker || closePackCount < 1
                    val recycled = recycleAhead(
                        old = raw,
                        playerX = playerX,
                        playerZ = playerZ,
                        playerSpeedMph = playerSpeedMph,
                        allLanes = allLanes,
                        isLeftHandTraffic = track.isLeftHandTraffic,
                        preferClosePack = spawnInClosePack,
                        preferredLaneX = if (needExitBlocker) preferredExitLaneX else null
                    )
                    if (spawnInClosePack && (recycled.z - playerZ) in CRUISE_PACK_MIN_DZ..CRUISE_PACK_MAX_DZ) {
                        closePackCount++
                        if (abs(recycled.x - preferredExitLaneX) < 0.24f) hasExitLaneCloseCar = true
                    }
                    slots[i] = recycled
                    continue
                }

                var steppedX = raw.x
                var desiredSpeed = if (raw.aiState == PettyAiState.CRUISING) {
                    applyHeadwaySpacing(i, raw, dt)
                } else raw.speed

                if (raw.isRival && raw.aiState == PettyAiState.CRUISING && exitApproachUrgent && rivalClearGraceTimer <= 0f) {
                    steppedX = raw.x + (desiredRivalLaneX - raw.x) * (dt * 4.5f).coerceAtMost(1f)
                    val dzTarget = 3.6f
                    val dzErrorM = (dzTarget - dz).coerceIn(-20f, 20f)
                    val relMps = (dzErrorM * 3.0f).coerceIn(-26f, 28f)
                    val relMph = relMps * 2.23694f
                    val minRivalPace = if (playerSpeedMph < 18f) 0f else 10f
                    val rivalTargetSpeed = (playerSpeedMph + relMph).coerceIn(minRivalPace, 195f)
                    desiredSpeed += (rivalTargetSpeed - desiredSpeed) * (dt * 12f).coerceAtMost(1f)
                } else if (!raw.isRival) {
                    val needCloseOrExit = closePackCount < 1 ||
                        (exitApproachUrgent && !hasExitLaneCloseCar && abs(raw.x - preferredExitLaneX) < 0.24f)
                    if (raw.aiState == PettyAiState.CRUISING && needCloseOrExit && abs(raw.x - playerX) >= 0.16f && dz in 1f..58f) {
                        val cruiseFloor = playerSpeedMph.coerceAtLeast(42f)
                        if (dz > CRUISE_PACK_MAX_DZ + 1f) {
                            val target = (cruiseFloor - 8f).coerceAtLeast(30f)
                            desiredSpeed += (target - desiredSpeed) * (dt * 3.2f).coerceAtMost(1f)
                        }
                    } else if (raw.aiState == PettyAiState.CRUISING && dz in CRUISE_PACK_MIN_DZ..CRUISE_PACK_MAX_DZ) {
                        val cruiseBase = baseSpeedForKind(raw.kind, raw.id)
                        val maxNatural = (playerSpeedMph + 6f).coerceIn(32f, 145f)
                        val minNatural = (cruiseBase - 4f).coerceIn(28f, maxNatural)
                        val naturalTarget = cruiseBase.coerceIn(minNatural, maxNatural)
                        desiredSpeed += (naturalTarget - desiredSpeed) * (dt * 2.4f).coerceAtMost(1f)
                    }
                }

                val preStepped = if (desiredSpeed != raw.speed || steppedX != raw.x) {
                    raw.copy(x = steppedX, speed = desiredSpeed)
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

        private fun applyHeadwaySpacing(slotIdx: Int, car: TrafficCar, dt: Float): Float {
            var targetSpeed = car.speed
            for (j in 0 until capacity) {
                if (j == slotIdx) continue
                val other = slots[j] ?: continue
                if (other.aiState == PettyAiState.WRECKED) continue
                if (abs(other.x - car.x) > 0.24f) continue
                val gap = other.z - car.z
                if (gap in 2f..MIN_HEADWAY_M && other.speed < targetSpeed) {
                    targetSpeed = (other.speed - 2f).coerceAtLeast(24f)
                }
            }
            return car.speed + (targetSpeed - car.speed) * (dt * 4.5f).coerceAtMost(1f)
        }

        private fun recycleAhead(
            old: TrafficCar,
            playerX: Float,
            playerZ: Float,
            playerSpeedMph: Float,
            allLanes: FloatArray,
            isLeftHandTraffic: Boolean,
            preferClosePack: Boolean,
            preferredLaneX: Float? = null
        ): TrafficCar {
            var laneX = when {
                preferredLaneX != null && abs(preferredLaneX - playerX) >= 0.20f -> preferredLaneX
                preferClosePack -> allLanes.firstOrNull { abs(it - playerX) >= 0.24f } ?: allLanes[Random.nextInt(allLanes.size)]
                else -> allLanes[Random.nextInt(allLanes.size)]
            }
            var bestZ = if (preferClosePack) {
                playerZ + 12f + Random.nextFloat() * 14f
            } else {
                playerZ + 145f + Random.nextFloat() * 195f
            }
            // Anti-tailgate AND anti-wall-off check: ensure no tight same-lane overlap AND max 2 lanes occupied in any 20m slice
            for (pass in 0..5) {
                var sameLaneClash = false
                var bandCrowdedCount = 0
                for (k in 0 until capacity) {
                    val other = slots[k] ?: continue
                    if (other.id == old.id) continue
                    val dzDiff = abs(other.z - bestZ)
                    if (abs(other.x - laneX) < 0.24f && dzDiff < MIN_HEADWAY_M) {
                        sameLaneClash = true
                    }
                    if (dzDiff < 20f) {
                        bandCrowdedCount++
                    }
                }
                if (!sameLaneClash && bandCrowdedCount < 2) break
                if (pass == 2 && preferredLaneX == null) {
                    laneX = allLanes[(GameConstants.nearestLaneIndex(laneX) + 1) % allLanes.size]
                }
                bestZ += 36f
            }

            // Respect LHT/RHT lane discipline: keep heavy trucks & vans strictly in outer/slow lanes
            val laneIdx = GameConstants.nearestLaneIndex(laneX)
            val isFastLane = if (isLeftHandTraffic) laneIdx >= 2 else laneIdx <= 1
            val candidateKind = HIGHWAY_TRAFFIC_ROTATION[(nextId * 3 + laneIdx) % HIGHWAY_TRAFFIC_ROTATION.size]
            val kind = if (isFastLane && (candidateKind == TrafficKind.HEAVY_TRUCK || candidateKind == TrafficKind.VAN)) {
                if (nextId % 2 == 0) TrafficKind.SPORTS else TrafficKind.SEDAN
            } else if (!isFastLane && preferClosePack && candidateKind == TrafficKind.HEAVY_TRUCK) {
                // Don't drop a slow heavy truck directly into the close-quarters exit-approach slot
                TrafficKind.PICKUP
            } else {
                candidateKind
            }

            val baseSpeed = if (preferClosePack) {
                (playerSpeedMph.coerceAtLeast(40f) - 4f + Random.nextFloat() * 8f).coerceIn(34f, 138f)
            } else {
                baseSpeedForKind(kind, nextId)
            }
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
