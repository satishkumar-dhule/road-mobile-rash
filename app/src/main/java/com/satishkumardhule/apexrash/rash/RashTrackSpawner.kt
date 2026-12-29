package com.satishkumardhule.apexrash.rash

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure procedural entity spawner for Apex Rash races: starting grid rivals, chasing cops,
 * regional highway hazards across forks, pickups, traffic waves, and coincidence events.
 */
internal object RashTrackSpawner {

    val BLOCKING_HAZARDS = setOf(
        RoadHazardKind.LANDSLIDE,
        RoadHazardKind.BARRICADE,
        RoadHazardKind.ROADWORK_ZONE,
        RoadHazardKind.CATTLE,
        RoadHazardKind.CHICANE_GATE
    )

    private val TRAFFIC_PALETTE = listOf(
        Color(0xFFE63946), // Vintage Red
        Color(0xFF00A6A6), // Retro Teal
        Color(0xFFF4B942), // Sunburst Yellow
        Color(0xFFF2E8CF), // Classic Cream
        Color(0xFF3A86FF), // Sky Blue
        Color(0xFF52B788), // Coastal Mint
        Color(0xFFF3722C), // Burnt Orange
        Color(0xFF9B5DE5)  // Retro Lavender
    )

    private val DOG_PACK_COUNTRIES = setOf("VIETNAM", "THAILAND", "INDONESIA")

    fun buildOpeningTraffic(track: RashTrack, nextId: () -> Int): MutableList<TrafficCar> {
        val lht = track.isLeftHandTraffic
        return mutableListOf(
            // Adjacent outer lane (door-to-door Petty Blocker target right off the line!)
            TrafficCar(
                id = nextId(),
                x = if (lht) -0.70f else 0.70f,
                z = 16f,
                speed = 50f,
                oncoming = false,
                kind = TrafficKind.SEDAN,
                color = TRAFFIC_PALETTE[1],
                branch = RouteBranch.MAIN,
                reactionDelay = 0.18f
            ),
            // Adjacent inner lane (left of player)
            TrafficCar(
                id = nextId(),
                x = if (lht) 0.22f else -0.22f,
                z = 28f,
                speed = 52f,
                oncoming = false,
                kind = TrafficKind.SEDAN,
                color = TRAFFIC_PALETTE[2],
                branch = RouteBranch.MAIN,
                reactionDelay = 0.21f
            ),
            // Mid-range ahead in player's lane
            TrafficCar(
                id = nextId(),
                x = if (lht) -0.24f else 0.24f,
                z = 56f,
                speed = 54f,
                oncoming = false,
                kind = TrafficKind.SEDAN,
                color = TRAFFIC_PALETTE[4],
                branch = RouteBranch.MAIN,
                reactionDelay = 0.24f
            ),
            // Further ahead outer lane
            TrafficCar(
                id = nextId(),
                x = if (lht) -0.70f else 0.70f,
                z = 94f,
                speed = 56f,
                oncoming = false,
                kind = TrafficKind.SEDAN,
                color = TRAFFIC_PALETTE[6],
                branch = RouteBranch.MAIN,
                reactionDelay = 0.22f
            ),
            // Further ahead inner lane
            TrafficCar(
                id = nextId(),
                x = if (lht) 0.22f else -0.22f,
                z = 140f,
                speed = 55f,
                oncoming = false,
                kind = TrafficKind.SEDAN,
                color = TRAFFIC_PALETTE[5],
                branch = RouteBranch.MAIN,
                reactionDelay = 0.25f
            ),
            // Distant oncoming sedan in far lane
            TrafficCar(
                id = nextId(),
                x = if (lht) 0.70f else -0.70f,
                z = 190f,
                speed = -46f,
                oncoming = true,
                kind = TrafficKind.SEDAN,
                color = TRAFFIC_PALETTE[3],
                branch = RouteBranch.MAIN
            )
        )
    }

    fun buildRivalsAndCops(
        track: RashTrack,
        isBossRace: Boolean,
        bossName: String?,
        diff: RashDifficulty
    ): MutableList<RivalRider> {
        val list = mutableListOf<RivalRider>()
        val tier = track.difficultyTier.coerceIn(1, 5)
        val gridSide = if (track.isLeftHandTraffic) -1f else 1f
        for (i in 0 until track.rivalCount) {
            val isBoss = isBossRace && i == track.rivalCount - 1
            val lane = gridSide * (if (i % 2 == 0) 0.56f else 0.24f)
            val baseSpd = (128f + tier * 10.6f + i * 3.8f + (if (isBoss) 8f else 0f)) * diff.aiSpeedMult
            val startZ = if (i == 0) 9f else if (i == 1) 14f else 18f + (i - 1) * 24f
            val rivalHp = (((70 + tier * 13) + (if (isBoss) 55 else 0)) * (0.88f + diff.tier * 0.08f)).toInt()
            list.add(
                RivalRider(
                    id = i,
                    name = if (isBoss && bossName != null) bossName else RashCatalog.rivalNames[i % RashCatalog.rivalNames.size],
                    bikeColor = if (isBoss) Color(0xFFFFC300) else RashCatalog.rivalBikeColors[i % RashCatalog.rivalBikeColors.size],
                    jacketColor = if (isBoss) Color(0xFF7A0C1B) else RashCatalog.rivalJacketColors[i % RashCatalog.rivalJacketColors.size],
                    x = lane,
                    z = startZ,
                    speed = 0f,
                    baseSpeed = baseSpd,
                    hp = rivalHp,
                    maxHp = rivalHp,
                    isBoss = isBoss
                )
            )
        }
        // Two aggressive chasing Police Interceptors flanking both left & right
        list.add(
            RivalRider(
                id = 98,
                name = "INTERCEPTOR-1",
                bikeColor = Color(0xFF1A1E26),
                jacketColor = Color(0xFF14213D),
                x = -0.68f,
                z = 95f,
                speed = 70f,
                baseSpeed = 144f + tier * 8f,
                hp = 108 + tier * 16,
                maxHp = 108 + tier * 16,
                isCop = true
            )
        )
        list.add(
            RivalRider(
                id = 99,
                name = "INTERCEPTOR-2",
                bikeColor = Color(0xFF121826),
                jacketColor = Color(0xFF1B2B4B),
                x = 0.68f,
                z = 210f,
                speed = 82f,
                baseSpeed = 150f + tier * 8f,
                hp = 116 + tier * 16,
                maxHp = 116 + tier * 16,
                isCop = true
            )
        )
        return list
    }

    fun buildTrackHazards(track: RashTrack, forks: List<RouteForkZone>): MutableList<RoadHazard> {
        val hazards = mutableListOf<RoadHazard>()
        val tier = track.difficultyTier.coerceIn(1, 5)
        val hasWildlife = track.traits.any {
            it.label.contains("WILDLIFE", true) ||
                it.label.contains("SHEEP", true) ||
                it.label.contains("CATTLE", true) ||
                it.label.contains("HERD", true)
        }
        val hasSpeedTrap = track.traits.any {
            it.label.contains("SPEED TRAP", true) ||
                it.label.contains("NO LIMIT", true) ||
                it.label.contains("SIGNALS", true)
        }

        var hzId = 1
        var hzZ = 190f
        val endZ = (GameConstants.LAP_LENGTH_M * GameConstants.DEFAULT_TOTAL_LAPS).coerceAtLeast(track.lengthMeters) - 180f
        var setPieceCount = 0
        while (hzZ < endZ) {
            val roll = Random.nextFloat()
            val kind = pickRegionalHazard(track, hzId, roll, hasWildlife, hasSpeedTrap)

            fun addBranchHazard(branch: RouteBranch, hKind: RoadHazardKind, customX: Float? = null, customZ: Float = hzZ) {
                val hLaneX = customX ?: when (hKind) {
                    RoadHazardKind.TRAFFIC_SIGNAL, RoadHazardKind.SPEED_BREAKER -> 0f
                    RoadHazardKind.STUNT_RAMP -> if (Random.nextBoolean()) -0.34f else 0.34f
                    RoadHazardKind.BARRICADE -> if (Random.nextBoolean()) -0.46f else 0.46f
                    RoadHazardKind.CHICANE_GATE -> if (Random.nextBoolean()) -0.48f else 0.48f
                    RoadHazardKind.SPIKE_STRIP -> if (Random.nextBoolean()) -0.22f else 0.22f
                    RoadHazardKind.ROADWORK_ZONE -> if (Random.nextBoolean()) -0.52f else 0.52f
                    RoadHazardKind.LANDSLIDE -> if (Random.nextBoolean()) -0.66f else 0.66f
                    RoadHazardKind.OIL_SLICK -> Random.nextFloat() * 1.1f - 0.55f
                    RoadHazardKind.WATER_PUDDLE -> Random.nextFloat() * 1.2f - 0.6f
                    RoadHazardKind.CATTLE -> Random.nextFloat() * 1.2f - 0.6f
                    RoadHazardKind.DOG_PACK -> if (Random.nextBoolean()) -0.76f else 0.76f
                    RoadHazardKind.PEDESTRIAN -> if (Random.nextBoolean()) -0.80f else 0.80f
                    RoadHazardKind.POTHOLE -> Random.nextFloat() * 1.3f - 0.65f
                }
                val hVx = when (hKind) {
                    RoadHazardKind.CATTLE -> if (hLaneX < 0f) 0.14f else -0.14f
                    RoadHazardKind.PEDESTRIAN -> if (hLaneX < 0f) 0.28f else -0.28f
                    RoadHazardKind.DOG_PACK -> if (hLaneX < 0f) 0.52f else -0.52f
                    else -> 0f
                }
                hazards.add(
                    RoadHazard(
                        id = hzId++,
                        kind = hKind,
                        x = hLaneX,
                        z = customZ,
                        vx = hVx,
                        signalPhase = if (hKind == RoadHazardKind.TRAFFIC_SIGNAL) 1.0f else Random.nextFloat() * 9.5f,
                        branch = branch
                    )
                )
            }

            fun archHazard(arch: BranchArchetype): RoadHazardKind = when (arch) {
                BranchArchetype.DIRT_SHORTCUT -> when (hzId % 4) {
                    0 -> RoadHazardKind.STUNT_RAMP
                    1 -> RoadHazardKind.POTHOLE
                    2 -> RoadHazardKind.CHICANE_GATE
                    else -> RoadHazardKind.LANDSLIDE
                }
                BranchArchetype.EXPRESS_TUNNEL -> when (hzId % 3) {
                    0 -> RoadHazardKind.OIL_SLICK
                    1 -> RoadHazardKind.BARRICADE
                    else -> RoadHazardKind.SPIKE_STRIP
                }
                BranchArchetype.COAST_CAUSEWAY -> when (hzId % 3) {
                    0 -> RoadHazardKind.WATER_PUDDLE
                    1 -> RoadHazardKind.OIL_SLICK
                    else -> RoadHazardKind.CHICANE_GATE
                }
                BranchArchetype.CANYON_GORGE -> when (hzId % 3) {
                    0 -> RoadHazardKind.LANDSLIDE
                    1 -> RoadHazardKind.STUNT_RAMP
                    else -> RoadHazardKind.CHICANE_GATE
                }
                BranchArchetype.SKY_VIADUCT -> when (hzId % 3) {
                    0 -> RoadHazardKind.ROADWORK_ZONE
                    1 -> RoadHazardKind.OIL_SLICK
                    else -> RoadHazardKind.STUNT_RAMP
                }
                BranchArchetype.MAIN_ARTERY -> kind
            }

            val splitMouth = forks.any { hzZ in (it.startZ - 24f)..(it.commitZ + 22f) }
            val insideFork = forks.firstOrNull { hzZ in (it.commitZ + 22f)..(it.endZ - 32f) }
            if (insideFork != null) {
                addBranchHazard(RouteBranch.LEFT, archHazard(insideFork.left.archetype))
                addBranchHazard(RouteBranch.RIGHT, archHazard(insideFork.right.archetype))
            } else if (!splitMouth) {
                setPieceCount++
                when (setPieceCount % 5) {
                    1 -> {
                        // Creative set-piece: Stunt Launch Ramp lined up directly before a Barricade!
                        val side = if ((setPieceCount + track.index) % 2 == 0) -0.32f else 0.32f
                        addBranchHazard(RouteBranch.MAIN, RoadHazardKind.STUNT_RAMP, customX = side, customZ = hzZ)
                        addBranchHazard(RouteBranch.MAIN, RoadHazardKind.BARRICADE, customX = side, customZ = hzZ + 26f)
                    }
                    3 -> {
                        // Creative set-piece: Staggered Concrete Jersey Z-Slalom Chicane Gate!
                        val s = if ((setPieceCount + track.index) % 2 == 0) -1f else 1f
                        addBranchHazard(RouteBranch.MAIN, RoadHazardKind.CHICANE_GATE, customX = s * 0.56f, customZ = hzZ)
                        addBranchHazard(RouteBranch.MAIN, RoadHazardKind.CHICANE_GATE, customX = -s * 0.56f, customZ = hzZ + 38f)
                    }
                    4 -> {
                        // Creative set-piece: Oil slick + spike trap split!
                        val s = if ((setPieceCount + track.index) % 2 == 0) 0.42f else -0.42f
                        addBranchHazard(RouteBranch.MAIN, RoadHazardKind.OIL_SLICK, customX = s, customZ = hzZ)
                        addBranchHazard(RouteBranch.MAIN, RoadHazardKind.SPIKE_STRIP, customX = -s * 0.72f, customZ = hzZ + 22f)
                    }
                    else -> addBranchHazard(RouteBranch.MAIN, kind)
                }
            }

            val gap = (132f - tier * 5.5f + Random.nextFloat() * 68f).coerceAtLeast(92f)
            hzZ += gap
        }
        return hazards
    }

    private fun pickRegionalHazard(
        track: RashTrack,
        hzId: Int,
        roll: Float,
        hasWildlife: Boolean,
        hasSpeedTrap: Boolean
    ): RoadHazardKind = when {
        track.worldRegion == "INDIA" -> when {
            hzId % 7 == 0 -> RoadHazardKind.SPEED_BREAKER
            track.biome.wetAsphalt && roll < 0.28f -> RoadHazardKind.WATER_PUDDLE
            track.dirtAmount > 0.65f && roll < 0.34f -> RoadHazardKind.POTHOLE
            roll < 0.30f -> RoadHazardKind.POTHOLE
            roll < 0.52f -> RoadHazardKind.CATTLE
            roll < 0.68f -> RoadHazardKind.DOG_PACK
            roll < 0.80f -> RoadHazardKind.ROADWORK_ZONE
            roll < 0.90f -> RoadHazardKind.PEDESTRIAN
            else -> RoadHazardKind.BARRICADE
        }
        hasSpeedTrap && hzId % 5 == 0 -> RoadHazardKind.TRAFFIC_SIGNAL
        hasWildlife && roll < 0.34f -> if (Random.nextBoolean()) RoadHazardKind.CATTLE else RoadHazardKind.DOG_PACK
        track.worldRegion == "AFRICA" -> when {
            track.isUrban && roll < 0.30f -> RoadHazardKind.TRAFFIC_SIGNAL
            track.isUrban && roll < 0.56f -> RoadHazardKind.BARRICADE
            track.isDesert && roll < 0.34f -> RoadHazardKind.LANDSLIDE
            roll < 0.30f -> RoadHazardKind.POTHOLE
            roll < 0.56f -> RoadHazardKind.CATTLE
            roll < 0.74f -> RoadHazardKind.DOG_PACK
            roll < 0.88f -> RoadHazardKind.BARRICADE
            else -> RoadHazardKind.STUNT_RAMP
        }
        track.worldRegion == "S.AMER" -> when {
            hzId % 7 == 0 -> RoadHazardKind.STUNT_RAMP
            track.biome.weather == RashWeather.SNOW && roll < 0.38f -> RoadHazardKind.LANDSLIDE
            track.biome.wetAsphalt && roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
            roll < 0.32f -> RoadHazardKind.LANDSLIDE
            roll < 0.58f -> RoadHazardKind.POTHOLE
            roll < 0.76f -> RoadHazardKind.CATTLE
            roll < 0.90f -> RoadHazardKind.SPEED_BREAKER
            else -> RoadHazardKind.ROADWORK_ZONE
        }
        track.worldRegion == "OCEANIA" -> when {
            hzId % 7 == 0 -> RoadHazardKind.STUNT_RAMP
            track.country in DOG_PACK_COUNTRIES && roll < 0.28f -> RoadHazardKind.DOG_PACK
            track.biome.wetAsphalt && roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
            roll < 0.30f -> RoadHazardKind.POTHOLE
            roll < 0.56f -> RoadHazardKind.LANDSLIDE
            roll < 0.76f -> RoadHazardKind.ROADWORK_ZONE
            roll < 0.90f -> RoadHazardKind.PEDESTRIAN
            else -> RoadHazardKind.BARRICADE
        }
        track.biome.weather == RashWeather.SNOW -> when {
            hzId % 8 == 0 -> RoadHazardKind.STUNT_RAMP
            roll < 0.32f -> RoadHazardKind.LANDSLIDE
            roll < 0.56f -> RoadHazardKind.POTHOLE
            roll < 0.74f -> RoadHazardKind.OIL_SLICK
            roll < 0.88f -> RoadHazardKind.BARRICADE
            else -> RoadHazardKind.CATTLE
        }
        track.biome.isNight -> when {
            hzId % 5 == 0 -> RoadHazardKind.TRAFFIC_SIGNAL
            hzId % 8 == 0 -> RoadHazardKind.BARRICADE
            roll < 0.32f -> RoadHazardKind.OIL_SLICK
            roll < 0.58f -> RoadHazardKind.WATER_PUDDLE
            roll < 0.78f -> RoadHazardKind.ROADWORK_ZONE
            else -> RoadHazardKind.STUNT_RAMP
        }
        track.dirtAmount > 0.50f -> when {
            hzId % 7 == 0 -> RoadHazardKind.STUNT_RAMP
            roll < 0.32f -> RoadHazardKind.POTHOLE
            roll < 0.56f -> RoadHazardKind.LANDSLIDE
            roll < 0.74f -> RoadHazardKind.CATTLE
            roll < 0.88f -> RoadHazardKind.BARRICADE
            else -> RoadHazardKind.SPEED_BREAKER
        }
        track.biome.wetAsphalt -> when {
            hzId % 6 == 0 -> RoadHazardKind.BARRICADE
            roll < 0.32f -> RoadHazardKind.WATER_PUDDLE
            roll < 0.56f -> RoadHazardKind.OIL_SLICK
            roll < 0.76f -> RoadHazardKind.POTHOLE
            roll < 0.90f -> RoadHazardKind.ROADWORK_ZONE
            else -> RoadHazardKind.DOG_PACK
        }
        else -> when {
            hzId % 6 == 0 -> RoadHazardKind.TRAFFIC_SIGNAL
            hzId % 9 == 0 -> RoadHazardKind.STUNT_RAMP
            roll < 0.28f -> RoadHazardKind.ROADWORK_ZONE
            roll < 0.52f -> RoadHazardKind.POTHOLE
            roll < 0.70f -> RoadHazardKind.BARRICADE
            roll < 0.85f -> RoadHazardKind.OIL_SLICK
            else -> RoadHazardKind.PEDESTRIAN
        }
    }

    fun tryCreatePickup(
        zPos: Float,
        trackLength: Float,
        forks: List<RouteForkZone>,
        activeBranch: RouteBranch,
        existingPickups: List<NitroPickup>,
        diff: RashDifficulty,
        kind: PickupKind,
        id: Int
    ): NitroPickup? {
        val safeZ = zPos.coerceAtMost((trackLength - 65f).coerceAtLeast(100f))
        val minSpacing = if (kind == PickupKind.HEALTH) 30f else 28f
        if (existingPickups.any { abs(it.z - safeZ) < minSpacing }) return null
        val fork = forks.firstOrNull { safeZ >= (it.commitZ + 12f) && safeZ <= (it.endZ - 24f) }
        val branch = if (fork != null) {
            if (activeBranch != RouteBranch.MAIN) activeBranch
            else if (Random.nextBoolean()) RouteBranch.LEFT else RouteBranch.RIGHT
        } else {
            RouteBranch.MAIN
        }
        val lanes = if (kind == PickupKind.HEALTH) {
            floatArrayOf(-0.56f, -0.18f, 0.18f, 0.56f)
        } else {
            floatArrayOf(-0.62f, -0.22f, 0.22f, 0.62f)
        }
        val laneX = lanes[Random.nextInt(lanes.size)]
        return if (kind == PickupKind.HEALTH) {
            val healFrac = when (diff) {
                RashDifficulty.CHILL -> 0.40f
                RashDifficulty.STREET -> 0.34f
                RashDifficulty.OVERDRIVE -> 0.30f
                RashDifficulty.CYBER -> 0.27f
                RashDifficulty.NIGHTMARE -> 0.24f
            }
            NitroPickup(
                id = id,
                x = laneX,
                z = safeZ,
                branch = branch,
                fuelValue = 0f,
                kind = PickupKind.HEALTH,
                healFraction = healFrac
            )
        } else {
            val fuelVal = when (diff) {
                RashDifficulty.CHILL -> 0.42f
                RashDifficulty.STREET -> 0.36f
                RashDifficulty.OVERDRIVE -> 0.32f
                RashDifficulty.CYBER -> 0.28f
                RashDifficulty.NIGHTMARE -> 0.25f
            }
            NitroPickup(
                id = id,
                x = laneX,
                z = safeZ,
                branch = branch,
                fuelValue = fuelVal,
                kind = PickupKind.NITRO
            )
        }
    }

    fun tryCreateTrafficCar(
        playerZ: Float,
        track: RashTrack,
        forks: List<RouteForkZone>,
        activeBranch: RouteBranch,
        existingTraffic: List<TrafficCar>,
        existingHazards: List<RoadHazard>,
        diff: RashDifficulty,
        oncomingStreak: Int,
        sameWayStreak: Int,
        id: Int
    ): TrafficCar? {
        val maxCars = (12f * diff.trafficMult).toInt().coerceIn(9, 16)
        if (existingTraffic.size > maxCars) return null
        val visibleAheadSameWay = existingTraffic.count { !it.oncoming && (it.z - playerZ) in -4f..210f }
        val spawnZ = if (visibleAheadSameWay < 4) {
            playerZ + 135f + Random.nextFloat() * 70f
        } else {
            playerZ + 185f + Random.nextFloat() * 85f
        }
        val spawnFork = forks.firstOrNull { spawnZ >= (it.commitZ + 14f) && spawnZ <= (it.endZ - 24f) }
        val spawnBranch = if (spawnFork != null) {
            if (activeBranch != RouteBranch.MAIN && Random.nextFloat() < 0.72f) activeBranch
            else if (Random.nextBoolean()) RouteBranch.LEFT else RouteBranch.RIGHT
        } else {
            RouteBranch.MAIN
        }
        if (existingHazards.any { hz ->
                (hz.branch == RouteBranch.MAIN || spawnBranch == RouteBranch.MAIN || hz.branch == spawnBranch) &&
                    abs(hz.z - spawnZ) < 34f &&
                    hz.kind in BLOCKING_HAZARDS
            }
        ) {
            return null
        }
        if (existingTraffic.any { t ->
                (t.branch == RouteBranch.MAIN || spawnBranch == RouteBranch.MAIN || t.branch == spawnBranch) &&
                    abs(t.z - spawnZ) < 22f
            }
        ) {
            return null
        }
        val oncoming = when {
            visibleAheadSameWay < 4 -> false
            sameWayStreak >= 5 -> true
            oncomingStreak >= 1 -> false
            else -> Random.nextFloat() < 0.16f
        }
        val isLht = track.isLeftHandTraffic
        val laneX = if (oncoming) {
            if (isLht) 0.70f else -0.70f
        } else {
            val sameLanes = floatArrayOf(-0.22f, 0.24f, 0.70f)
            val lhtLanes = floatArrayOf(-0.70f, -0.24f, 0.22f)
            if (isLht) lhtLanes[Random.nextInt(lhtLanes.size)]
            else sameLanes[Random.nextInt(sameLanes.size)]
        }
        val kind = TrafficKind.SEDAN
        val trafficSpeed = if (oncoming) -(40f + Random.nextFloat() * 14f) else (46f + Random.nextFloat() * 18f)
        val carColor = TRAFFIC_PALETTE[Random.nextInt(TRAFFIC_PALETTE.size)]
        return TrafficCar(
            id = id,
            x = laneX,
            z = spawnZ,
            speed = trafficSpeed,
            oncoming = oncoming,
            kind = kind,
            color = carColor,
            branch = spawnBranch,
            reactionDelay = 0.18f + Random.nextFloat() * 0.12f
        )
    }

    fun rollCoincidenceEvent(id: Long, diff: RashDifficulty): CoincidenceEvent {
        val pool = CoincidenceKind.entries
        val totalW = pool.sumOf { it.oddsPct }
        var roll = Random.nextInt(totalW)
        var picked = pool.first()
        for (k in pool) {
            roll -= k.oddsPct
            if (roll < 0) {
                picked = k
                break
            }
        }
        val dur = picked.durationSec + if (diff.tier >= 3 && picked == CoincidenceKind.COP_AMBUSH) 2.0f else 0f
        return CoincidenceEvent(
            id = id,
            kind = picked,
            label = picked.shortLabel,
            oddsPct = picked.oddsPct,
            timeLeft = dur,
            maxTime = dur,
            cashMult = picked.cashMult,
            accent = picked.accent
        )
    }
}
