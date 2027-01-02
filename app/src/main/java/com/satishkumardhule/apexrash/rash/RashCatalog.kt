package com.satishkumardhule.apexrash.rash

import androidx.compose.ui.graphics.Color
import kotlin.math.sin

object RashCatalog {
    val bikes: List<RashBikeSpec> = listOf(
        // --- STARTER & STREET SEDANS / COUPES ---
        RashBikeSpec(
            id = 0,
            name = "APEX S4 SEDAN",
            subtitle = "Dusty teal vintage sedan • balanced daily weapon",
            price = 0,
            primaryColor = Color(0xFF4B9699),
            accentColor = Color(0xFFEFECE2),
            baseTopSpeed = 135f,
            baseAccel = 58f,
            baseHandling = 1.04f,
            baseArmor = 100,
            baseNitro = 1.0f,
            vehicleClass = VehicleClass.SEDAN,
            carKind = TrafficKind.SEDAN,
            massKg = 1480f, widthScale = 1.0f, heightScale = 1.0f, maxLeanMult = 1.0f,
            offRoadMult = 1.0f, jumpMult = 0.95f, gravityMult = 1.05f, ramPower = 1.0f, brakeMult = 1.0f, baseGrip = 1.0f,
            engine = EngineSpec(EngineConfig.INLINE_4, 2000, 4, 850, 7200, exhaustTag = "CAT-BACK")
        ),
        RashBikeSpec(
            id = 1,
            name = "METRO TAXI GT",
            subtitle = "Tuned city cab • instant lane weaver",
            price = 450,
            primaryColor = Color(0xFFF5BF29),
            accentColor = Color(0xFFFDE047),
            baseTopSpeed = 139f,
            baseAccel = 63f,
            baseHandling = 1.14f,
            baseArmor = 112,
            baseNitro = 1.04f,
            vehicleClass = VehicleClass.TAXI,
            carKind = TrafficKind.TAXI,
            isTaxiLivery = true,
            massKg = 1560f, widthScale = 1.02f, heightScale = 1.02f, maxLeanMult = 0.96f,
            offRoadMult = 1.04f, jumpMult = 0.92f, gravityMult = 1.08f, ramPower = 1.12f, brakeMult = 1.08f, baseGrip = 1.04f,
            engine = EngineSpec(EngineConfig.INLINE_4, 2400, 4, 820, 6800, exhaustTag = "STREET")
        ),
        RashBikeSpec(
            id = 2,
            name = "CIVIC R COUPE",
            subtitle = "Crisp teal hatch-coupe • nimble turn-in",
            price = 800,
            primaryColor = Color(0xFF0E9F9E),
            accentColor = Color(0xFF5EEAD4),
            baseTopSpeed = 144f,
            baseAccel = 66f,
            baseHandling = 1.22f,
            baseArmor = 98,
            baseNitro = 1.08f,
            vehicleClass = VehicleClass.COUPE,
            carKind = TrafficKind.SPORTS,
            massKg = 1320f, widthScale = 0.96f, heightScale = 0.94f, maxLeanMult = 1.12f,
            offRoadMult = 0.98f, jumpMult = 1.02f, gravityMult = 1.0f, ramPower = 0.94f, brakeMult = 1.14f, baseGrip = 1.10f,
            engine = EngineSpec(EngineConfig.INLINE_4, 2000, 4, 900, 8400, exhaustTag = "VTEC TI")
        ),
        RashBikeSpec(
            id = 3,
            name = "COASTAL M3 GT",
            subtitle = "Cobalt touring coupe • razor highway poise",
            price = 1250,
            primaryColor = Color(0xFF2563EB),
            accentColor = Color(0xFF60A5FA),
            baseTopSpeed = 152f,
            baseAccel = 71f,
            baseHandling = 1.26f,
            baseArmor = 108,
            baseNitro = 1.12f,
            vehicleClass = VehicleClass.COUPE,
            carKind = TrafficKind.SPORTS,
            hasWing = true,
            massKg = 1460f, widthScale = 1.0f, heightScale = 0.94f, maxLeanMult = 1.15f,
            offRoadMult = 0.96f, jumpMult = 1.0f, gravityMult = 1.02f, ramPower = 1.06f, brakeMult = 1.18f, baseGrip = 1.15f,
            engine = EngineSpec(EngineConfig.V6_TWIN_TURBO, 3000, 6, 820, 7600, exhaustTag = "VALVED")
        ),
        // --- AMERICAN & RETRO MUSCLE ---
        RashBikeSpec(
            id = 4,
            name = "V8 STINGRAY '71",
            subtitle = "Burnt-orange classic muscle • brutal torque",
            price = 1550,
            primaryColor = Color(0xFFEA580C),
            accentColor = Color(0xFFFDBA74),
            baseTopSpeed = 155f,
            baseAccel = 76f,
            baseHandling = 1.02f,
            baseArmor = 132,
            baseNitro = 1.16f,
            vehicleClass = VehicleClass.MUSCLE,
            carKind = TrafficKind.MUSCLE,
            massKg = 1690f, widthScale = 1.06f, heightScale = 0.94f, maxLeanMult = 0.88f,
            offRoadMult = 0.95f, jumpMult = 0.94f, gravityMult = 1.12f, ramPower = 1.38f, brakeMult = 0.96f, baseGrip = 0.98f,
            engine = EngineSpec(EngineConfig.V8_CROSSPLANE, 5700, 8, 680, 6400, exhaustTag = "H-PIPE")
        ),
        RashBikeSpec(
            id = 5,
            name = "HELLCAT 6.2 S/C",
            subtitle = "Supercharged widebody • ferocious shove",
            price = 2250,
            primaryColor = Color(0xFF991B1B),
            accentColor = Color(0xFFFF6B6B),
            baseTopSpeed = 166f,
            baseAccel = 82f,
            baseHandling = 1.06f,
            baseArmor = 148,
            baseNitro = 1.24f,
            vehicleClass = VehicleClass.MUSCLE,
            carKind = TrafficKind.MUSCLE,
            hasWing = true,
            massKg = 1960f, widthScale = 1.10f, heightScale = 0.95f, maxLeanMult = 0.86f,
            offRoadMult = 0.92f, jumpMult = 0.88f, gravityMult = 1.18f, ramPower = 1.56f, brakeMult = 1.04f, baseGrip = 1.02f,
            engine = EngineSpec(EngineConfig.V8_CROSSPLANE, 6200, 8, 740, 6800, exhaustTag = "WHINE S/C")
        ),
        // --- SUV / 4X4 / VANS / HEAVY TRUCKS ---
        RashBikeSpec(
            id = 6,
            name = "DRIFT CARGO VAN",
            subtitle = "Steel utility panel van • tough bumper",
            price = 950,
            primaryColor = Color(0xFF64748B),
            accentColor = Color(0xFFCBD5E1),
            baseTopSpeed = 132f,
            baseAccel = 56f,
            baseHandling = 0.94f,
            baseArmor = 162,
            baseNitro = 1.10f,
            vehicleClass = VehicleClass.VAN,
            carKind = TrafficKind.VAN,
            massKg = 2180f, widthScale = 1.14f, heightScale = 1.16f, maxLeanMult = 0.72f,
            offRoadMult = 1.18f, jumpMult = 0.72f, gravityMult = 1.26f, ramPower = 1.62f, brakeMult = 0.92f, baseGrip = 0.96f,
            engine = EngineSpec(EngineConfig.V6_TWIN_TURBO, 3500, 6, 700, 5600, exhaustTag = "DUAL")
        ),
        RashBikeSpec(
            id = 7,
            name = "NOMAD RALLY SUV",
            subtitle = "Emerald 4x4 cruiser • owns dirt & rain",
            price = 1750,
            primaryColor = Color(0xFF15803D),
            accentColor = Color(0xFF4ADE80),
            baseTopSpeed = 148f,
            baseAccel = 66f,
            baseHandling = 1.08f,
            baseArmor = 176,
            baseNitro = 1.16f,
            vehicleClass = VehicleClass.SUV,
            carKind = TrafficKind.SUV,
            massKg = 2140f, widthScale = 1.12f, heightScale = 1.12f, maxLeanMult = 0.78f,
            offRoadMult = 1.48f, jumpMult = 0.96f, gravityMult = 1.18f, ramPower = 1.68f, brakeMult = 1.02f, baseGrip = 1.16f,
            engine = EngineSpec(EngineConfig.V8_CROSSPLANE, 4400, 8, 700, 6200, exhaustTag = "AWD V8")
        ),
        RashBikeSpec(
            id = 8,
            name = "BAJA RAPTOR 4X4",
            subtitle = "Lifted desert pickup • monster suspension",
            price = 2450,
            primaryColor = Color(0xFFD97706),
            accentColor = Color(0xFFFDE047),
            baseTopSpeed = 151f,
            baseAccel = 70f,
            baseHandling = 1.06f,
            baseArmor = 198,
            baseNitro = 1.22f,
            vehicleClass = VehicleClass.PICKUP,
            carKind = TrafficKind.PICKUP,
            massKg = 2420f, widthScale = 1.18f, heightScale = 1.16f, maxLeanMult = 0.72f,
            offRoadMult = 1.58f, jumpMult = 1.15f, gravityMult = 1.14f, ramPower = 1.88f, brakeMult = 0.98f, baseGrip = 1.18f,
            engine = EngineSpec(EngineConfig.V6_TWIN_TURBO, 3500, 6, 720, 6400, exhaustTag = "BAJA TT")
        ),
        RashBikeSpec(
            id = 9,
            name = "G-WAGON ARMORED",
            subtitle = "Matte obsidian luxury tank • immune to shoves",
            price = 3500,
            primaryColor = Color(0xFF1E293B),
            accentColor = Color(0xFF38BDF8),
            baseTopSpeed = 160f,
            baseAccel = 74f,
            baseHandling = 1.06f,
            baseArmor = 240,
            baseNitro = 1.28f,
            vehicleClass = VehicleClass.SUV,
            carKind = TrafficKind.SUV,
            massKg = 2620f, widthScale = 1.16f, heightScale = 1.18f, maxLeanMult = 0.70f,
            offRoadMult = 1.44f, jumpMult = 0.80f, gravityMult = 1.28f, ramPower = 2.05f, brakeMult = 1.08f, baseGrip = 1.16f,
            engine = EngineSpec(EngineConfig.V8_CROSSPLANE, 4000, 8, 690, 6800, exhaustTag = "SIDE-EXIT")
        ),
        RashBikeSpec(
            id = 10,
            name = "IRONHAUL 6.7 V8",
            subtitle = "Heavy diesel pickup • unstoppable ram",
            price = 3900,
            primaryColor = Color(0xFF9A3412),
            accentColor = Color(0xFFFB923C),
            baseTopSpeed = 148f,
            baseAccel = 60f,
            baseHandling = 0.90f,
            baseArmor = 285,
            baseNitro = 1.32f,
            vehicleClass = VehicleClass.TRUCK,
            carKind = TrafficKind.PICKUP,
            massKg = 3100f, widthScale = 1.24f, heightScale = 1.22f, maxLeanMult = 0.62f,
            offRoadMult = 1.54f, jumpMult = 0.64f, gravityMult = 1.42f, ramPower = 2.28f, brakeMult = 0.88f, baseGrip = 1.10f,
            engine = EngineSpec(EngineConfig.DIESEL_V8, 6700, 8, 650, 3900, exhaustTag = "STACKS", powerBadge = "6.7L")
        ),
        RashBikeSpec(
            id = 11,
            name = "TITAN-18 BOX RIG",
            subtitle = "Highway freight colossus • wrecking ball",
            price = 5200,
            primaryColor = Color(0xFF334155),
            accentColor = Color(0xFFFF4D4D),
            baseTopSpeed = 146f,
            baseAccel = 52f,
            baseHandling = 0.82f,
            baseArmor = 340,
            baseNitro = 1.40f,
            vehicleClass = VehicleClass.TRUCK,
            carKind = TrafficKind.HEAVY_TRUCK,
            massKg = 5400f, widthScale = 1.42f, heightScale = 1.38f, maxLeanMult = 0.45f,
            offRoadMult = 1.28f, jumpMult = 0.42f, gravityMult = 1.55f, ramPower = 2.65f, brakeMult = 0.80f, baseGrip = 1.04f,
            engine = EngineSpec(EngineConfig.DIESEL_RIG, 14900, 6, 580, 2400, exhaustTag = "18-SPD", powerBadge = "15L")
        ),
        // --- GT SPORTS, INTERCEPTOR & HYPERCARS ---
        RashBikeSpec(
            id = 12,
            name = "K-9 INTERCEPTOR",
            subtitle = "Official pursuit unit • push bumper & strobe",
            price = 2900,
            primaryColor = Color(0xFF0F172A),
            accentColor = Color(0xFF38BDF8),
            baseTopSpeed = 168f,
            baseAccel = 80f,
            baseHandling = 1.24f,
            baseArmor = 215,
            baseNitro = 1.34f,
            vehicleClass = VehicleClass.INTERCEPTOR,
            carKind = TrafficKind.SEDAN,
            isPoliceLivery = true,
            massKg = 1860f, widthScale = 1.04f, heightScale = 1.0f, maxLeanMult = 1.04f,
            offRoadMult = 1.16f, jumpMult = 0.92f, gravityMult = 1.10f, ramPower = 1.82f, brakeMult = 1.22f, baseGrip = 1.18f,
            engine = EngineSpec(EngineConfig.V8_CROSSPLANE, 5000, 8, 760, 7400, exhaustTag = "PIT V8")
        ),
        RashBikeSpec(
            id = 13,
            name = "TOUGE RX-7 SPEC",
            subtitle = "Pearlescent violet drift coupe • ultra-responsive",
            price = 2700,
            primaryColor = Color(0xFF7C3AED),
            accentColor = Color(0xFFC4B5FD),
            baseTopSpeed = 164f,
            baseAccel = 79f,
            baseHandling = 1.34f,
            baseArmor = 108,
            baseNitro = 1.28f,
            vehicleClass = VehicleClass.SPORTS,
            carKind = TrafficKind.SPORTS,
            hasWing = true,
            massKg = 1280f, widthScale = 0.98f, heightScale = 0.92f, maxLeanMult = 1.20f,
            offRoadMult = 0.94f, jumpMult = 1.04f, gravityMult = 1.0f, ramPower = 1.02f, brakeMult = 1.24f, baseGrip = 1.20f,
            engine = EngineSpec(EngineConfig.V6_TWIN_TURBO, 2600, 6, 980, 9000, exhaustTag = "TI TWIN")
        ),
        RashBikeSpec(
            id = 14,
            name = "STUTTGART GT3",
            subtitle = "Flat-6 circuit scalpel • immense mechanical grip",
            price = 3800,
            primaryColor = Color(0xFF10B981),
            accentColor = Color(0xFF6EE7B7),
            baseTopSpeed = 176f,
            baseAccel = 86f,
            baseHandling = 1.40f,
            baseArmor = 122,
            baseNitro = 1.36f,
            vehicleClass = VehicleClass.SPORTS,
            carKind = TrafficKind.SPORTS,
            hasWing = true,
            massKg = 1410f, widthScale = 1.02f, heightScale = 0.90f, maxLeanMult = 1.24f,
            offRoadMult = 0.96f, jumpMult = 1.02f, gravityMult = 1.02f, ramPower = 1.12f, brakeMult = 1.36f, baseGrip = 1.30f,
            engine = EngineSpec(EngineConfig.FLAT_6, 4000, 6, 920, 9000, exhaustTag = "RS-EXH")
        ),
        RashBikeSpec(
            id = 15,
            name = "VOLT-EV PLAID",
            subtitle = "Silent tri-motor rocket • instant 0-100 launch",
            price = 4400,
            primaryColor = Color(0xFF0891B2),
            accentColor = Color(0xFF38F8FF),
            baseTopSpeed = 182f,
            baseAccel = 104f,
            baseHandling = 1.28f,
            baseArmor = 154,
            baseNitro = 1.42f,
            vehicleClass = VehicleClass.HYPERCAR,
            carKind = TrafficKind.SPORTS,
            massKg = 2040f, widthScale = 1.04f, heightScale = 0.94f, maxLeanMult = 1.10f,
            offRoadMult = 1.10f, jumpMult = 0.92f, gravityMult = 1.14f, ramPower = 1.46f, brakeMult = 1.28f, baseGrip = 1.26f,
            engine = EngineSpec(EngineConfig.ELECTRIC_DUAL, 0, 2, 480, 18000, isCvt = true, exhaustTag = "TRI AWD", powerBadge = "1020HP")
        ),
        RashBikeSpec(
            id = 16,
            name = "HURACAN V10 EVO",
            subtitle = "Pearl ivory screaming V10 • razor aero",
            price = 5800,
            primaryColor = Color(0xFFF1F5F9),
            accentColor = Color(0xFFFF6B35),
            baseTopSpeed = 192f,
            baseAccel = 96f,
            baseHandling = 1.44f,
            baseArmor = 132,
            baseNitro = 1.46f,
            vehicleClass = VehicleClass.HYPERCAR,
            carKind = TrafficKind.SPORTS,
            hasWing = true,
            massKg = 1420f, widthScale = 1.06f, heightScale = 0.88f, maxLeanMult = 1.28f,
            offRoadMult = 0.92f, jumpMult = 0.98f, gravityMult = 1.05f, ramPower = 1.18f, brakeMult = 1.38f, baseGrip = 1.34f,
            engine = EngineSpec(EngineConfig.V10_NA, 5200, 10, 950, 8700, exhaustTag = "RACE V10")
        ),
        RashBikeSpec(
            id = 17,
            name = "SOLARIS V12 APEX",
            subtitle = "Carbon gold hypercar • unmatched velocity",
            price = 7500,
            primaryColor = Color(0xFF141820),
            accentColor = Color(0xFFFFD166),
            baseTopSpeed = 208f,
            baseAccel = 108f,
            baseHandling = 1.50f,
            baseArmor = 168,
            baseNitro = 1.56f,
            vehicleClass = VehicleClass.HYPERCAR,
            carKind = TrafficKind.SPORTS,
            hasWing = true,
            massKg = 1380f, widthScale = 1.08f, heightScale = 0.86f, maxLeanMult = 1.32f,
            offRoadMult = 1.02f, jumpMult = 1.0f, gravityMult = 1.06f, ramPower = 1.34f, brakeMult = 1.44f, baseGrip = 1.40f,
            engine = EngineSpec(EngineConfig.V12_EXOTIC, 6500, 12, 1020, 9500, exhaustTag = "TITANIUM")
        )
    )

    val operators: List<RashOperatorSpec> = listOf(
        RashOperatorSpec(
            id = 0,
            callsign = "GHOST-03",
            codename = "AEGIS LVL-3",
            perkSummary = "STANDARD ISSUE • BALANCED RIG",
            price = 0,
            suitColor = Color(0xFF3E4A3D),
            accentColor = Color(0xFFFFB74D),
            armorBonus = 0
        ),
        RashOperatorSpec(
            id = 1,
            callsign = "VIPER-X",
            codename = "NIGHT OPS NVG",
            perkSummary = "+10 MPH TOP SPEED",
            price = 950,
            suitColor = Color(0xFF1F3B47),
            accentColor = Color(0xFF4BE3FF),
            speedBonusMph = 10f
        ),
        RashOperatorSpec(
            id = 2,
            callsign = "BLAZE",
            codename = "LONE WOLF",
            perkSummary = "+25% RAM POWER",
            price = 1500,
            suitColor = Color(0xFF7D4E32),
            accentColor = Color(0xFFFF6D3B),
            meleeMult = 1.25f
        ),
        RashOperatorSpec(
            id = 3,
            callsign = "PHANTOM",
            codename = "GHILLIE SCOUT",
            perkSummary = "+35% COP EVASION",
            price = 2100,
            suitColor = Color(0xFF2D4B2B),
            accentColor = Color(0xFF62F5A8),
            evasionMult = 1.35f
        ),
        RashOperatorSpec(
            id = 4,
            callsign = "VALKYRIE",
            codename = "APEX MARSHAL",
            perkSummary = "+20% CASH • +12 ARMOR • +5 MPH",
            price = 3200,
            suitColor = Color(0xFF881D2B),
            accentColor = Color(0xFFFFCF6E),
            armorBonus = 12,
            speedBonusMph = 5f,
            cashMult = 1.20f
        )
    )

    val tracks: List<RashTrack> = listOf(
        RashTrack(
            index = 0,
            name = "METRO MANHATTAN EXPWY",
            subtitle = "Yellow cabs, red lights & rush-hour grid",
            lengthMeters = 3800f,
            rivalCount = 7,
            rewardFirst = 1000,
            trafficDensity = 0.92f,
            copAggressive = 0.48f,
            accent = Color(0xFFFFB703),
            country = "USA",
            regionLabel = "NEW YORK CITY",
            surfaceLabel = "CITY TARMAC",
            mapX = 0.245f,
            mapY = 0.355f,
            pinOffsetX = -0.025f,
            pinOffsetY = -0.055f,
            roadRageLevel = 0.55f,
            gripMult = 1.0f,
            dirtAmount = 0.05f,
            traits = listOf(
                TrackTrait("RUSH TRAFFIC", Color(0xFFFFD166)),
                TrackTrait("RED SIGNALS", Color(0xFFFF595E)),
                TrackTrait("CHECKPOINTS", Color(0xFF90E0EF))
            ),
            biome = RashBiome(
                skyTop = Color(0xFF142A4F),
                skyMid = Color(0xFF3E5F8A),
                skyHorizon = Color(0xFFD99562),
                sunColor = Color(0xFFFFD49E),
                mountainFar = Color(0xFF283448),
                mountainNear = Color(0xFF1C2636),
                groundA = Color(0xFF23272F),
                groundB = Color(0xFF1B1F26),
                roadA = Color(0xFF1B1F26),
                roadB = Color(0xFF15181E),
                rumbleA = Color(0xFF8C929C),
                rumbleB = Color(0xFFCBD0D8),
                stripeColor = Color(0xFFFFFFFF),
                fogTint = Color(0xFF5D6A80),
                hasOceanLeft = false,
                wetAsphalt = false
            )
        ),
        RashTrack(
            index = 1,
            name = "REDLINE CANYON",
            subtitle = "Dusty red rock, stunt ramps & rockfalls",
            lengthMeters = 4200f,
            rivalCount = 7,
            rewardFirst = 1250,
            trafficDensity = 0.78f,
            copAggressive = 0.48f,
            accent = Color(0xFFE6532E),
            country = "USA",
            regionLabel = "UTAH • MOJAVE",
            surfaceLabel = "DUSTY HIGHWAY",
            mapX = 0.145f,
            mapY = 0.375f,
            roadRageLevel = 0.78f,
            gripMult = 0.92f,
            dirtAmount = 0.48f,
            traits = listOf(
                TrackTrait("DESERT DIRT", Color(0xFFF4A261)),
                TrackTrait("STUNT RAMPS", Color(0xFF4BE3FF)),
                TrackTrait("ROCKSLIDES", Color(0xFFFF8F2B))
            ),
            biome = RashBiome(
                skyTop = Color(0xFF2A1829),
                skyMid = Color(0xFF8C3B31),
                skyHorizon = Color(0xFFFFA24C),
                sunColor = Color(0xFFFFDC80),
                mountainFar = Color(0xFF6B2F2B),
                mountainNear = Color(0xFF4F221E),
                groundA = Color(0xFF9C5430),
                groundB = Color(0xFF864424),
                roadA = Color(0xFF2D2726),
                roadB = Color(0xFF25201F),
                rumbleA = Color(0xFFD93B26),
                rumbleB = Color(0xFFF4DFC8),
                stripeColor = Color(0xFFFFC44D),
                fogTint = Color(0xFF7D4E34),
                weather = RashWeather.DUST
            )
        ),
        RashTrack(
            index = 2,
            name = "LEH-MANALI PASS",
            subtitle = "High-altitude ice, gravel & landslides",
            lengthMeters = 4600f,
            rivalCount = 7,
            rewardFirst = 1650,
            trafficDensity = 0.88f,
            copAggressive = 0.58f,
            accent = Color(0xFF56C2E8),
            country = "INDIA",
            regionLabel = "LADAKH • HIMALAYA",
            surfaceLabel = "SNOW & GRAVEL",
            mapX = 0.692f,
            mapY = 0.398f,
            pinOffsetX = 0.015f,
            pinOffsetY = -0.052f,
            roadRageLevel = 0.88f,
            gripMult = 0.82f,
            dirtAmount = 0.56f,
            traits = listOf(
                TrackTrait("SNOW & ICE", Color(0xFF9BE7FF)),
                TrackTrait("LANDSLIDES", Color(0xFFFFB74D)),
                TrackTrait("POTHOLES", Color(0xFFF4A261))
            ),
            biome = RashBiome(
                skyTop = Color(0xFF0E1D33),
                skyMid = Color(0xFF234569),
                skyHorizon = Color(0xFF8EC2DE),
                sunColor = Color(0xFFE8F6FF),
                mountainFar = Color(0xFF334C66),
                mountainNear = Color(0xFF223647),
                groundA = Color(0xFF2B4237),
                groundB = Color(0xFF22362C),
                roadA = Color(0xFF252B33),
                roadB = Color(0xFF1F242B),
                rumbleA = Color(0xFF3DA5D9),
                rumbleB = Color(0xFFECF3F8),
                stripeColor = Color(0xFFF5F7FA),
                fogTint = Color(0xFF4F6B85),
                weather = RashWeather.SNOW
            )
        ),
        RashTrack(
            index = 3,
            name = "NEO-MANHATTAN BY NIGHT",
            subtitle = "Slick neon tarmac, oil & interceptors",
            lengthMeters = 5000f,
            rivalCount = 7,
            rewardFirst = 2100,
            trafficDensity = 1.05f,
            copAggressive = 0.78f,
            accent = Color(0xFF32E6C5),
            country = "USA",
            regionLabel = "MIDTOWN NIGHT",
            surfaceLabel = "WET NEON ASPHALT",
            mapX = 0.258f,
            mapY = 0.372f,
            pinOffsetX = 0.048f,
            pinOffsetY = 0.042f,
            roadRageLevel = 0.96f,
            gripMult = 0.87f,
            dirtAmount = 0.0f,
            traits = listOf(
                TrackTrait("OIL SLICKS", Color(0xFFB39DDB)),
                TrackTrait("SPEED TRAPS", Color(0xFF32E6C5)),
                TrackTrait("HIGH HEAT", Color(0xFFFF4D6D))
            ),
            biome = RashBiome(
                skyTop = Color(0xFF070B18),
                skyMid = Color(0xFF141D38),
                skyHorizon = Color(0xFF3A2959),
                sunColor = Color(0xFFFF6D8A),
                mountainFar = Color(0xFF161E36),
                mountainNear = Color(0xFF0F1629),
                groundA = Color(0xFF161A26),
                groundB = Color(0xFF111520),
                roadA = Color(0xFF1C2029),
                roadB = Color(0xFF161A21),
                rumbleA = Color(0xFFFF4D6D),
                rumbleB = Color(0xFF32E6C5),
                stripeColor = Color(0xFF5CF2E0),
                fogTint = Color(0xFF221E3D),
                isNight = true,
                wetAsphalt = true
            )
        ),
        RashTrack(
            index = 4,
            name = "CHAMBAL MESA",
            subtitle = "Potholes, dirt, crossing herds & high heat",
            lengthMeters = 5400f,
            rivalCount = 7,
            rewardFirst = 2650,
            trafficDensity = 1.12f,
            copAggressive = 0.84f,
            accent = Color(0xFFFF595E),
            country = "INDIA",
            regionLabel = "MADHYA PRADESH",
            surfaceLabel = "DIRT & POTHOLES",
            mapX = 0.706f,
            mapY = 0.455f,
            pinOffsetX = 0.055f,
            pinOffsetY = 0.0f,
            roadRageLevel = 1.38f,
            gripMult = 0.84f,
            dirtAmount = 0.82f,
            traits = listOf(
                TrackTrait("HIGH HEAT", Color(0xFFFF595E)),
                TrackTrait("POTHOLES", Color(0xFFFFB74D)),
                TrackTrait("CROSSING HERD", Color(0xFFE9C46A))
            ),
            biome = RashBiome(
                skyTop = Color(0xFF1D0D1A),
                skyMid = Color(0xFF6B1D2F),
                skyHorizon = Color(0xFFFF7A3B),
                sunColor = Color(0xFFFFD166),
                mountainFar = Color(0xFF471B26),
                mountainNear = Color(0xFF33141C),
                groundA = Color(0xFF593122),
                groundB = Color(0xFF4A271B),
                roadA = Color(0xFF2A2422),
                roadB = Color(0xFF211C1A),
                rumbleA = Color(0xFFFF595E),
                rumbleB = Color(0xFFFFE5B4),
                stripeColor = Color(0xFFFFB703),
                fogTint = Color(0xFF6B392E),
                weather = RashWeather.DUST
            )
        ),
        RashTrack(
            index = 5,
            name = "GHATS FINALS",
            subtitle = "Monsoon floods, mud, stray packs & pursuit",
            lengthMeters = 6000f,
            rivalCount = 7,
            rewardFirst = 3500,
            trafficDensity = 1.22f,
            copAggressive = 0.96f,
            accent = Color(0xFFFFCE47),
            country = "INDIA",
            regionLabel = "WESTERN GHATS",
            surfaceLabel = "MONSOON MUD",
            mapX = 0.688f,
            mapY = 0.505f,
            pinOffsetX = -0.042f,
            pinOffsetY = 0.052f,
            roadRageLevel = 1.28f,
            gripMult = 0.78f,
            dirtAmount = 0.44f,
            traits = listOf(
                TrackTrait("MONSOON", Color(0xFF62E6FF)),
                TrackTrait("STRAY PACK", Color(0xFFFF8F2B)),
                TrackTrait("HIGH HEAT", Color(0xFFFF595E))
            ),
            biome = RashBiome(
                skyTop = Color(0xFF0A0D12),
                skyMid = Color(0xFF1C2633),
                skyHorizon = Color(0xFF8C5328),
                sunColor = Color(0xFFFFD166),
                mountainFar = Color(0xFF171E26),
                mountainNear = Color(0xFF11161C),
                groundA = Color(0xFF1E2429),
                groundB = Color(0xFF181D21),
                roadA = Color(0xFF1A1D21),
                roadB = Color(0xFF14171A),
                rumbleA = Color(0xFFFFB703),
                rumbleB = Color(0xFF1A1D21),
                stripeColor = Color(0xFFFFD166),
                fogTint = Color(0xFF28201E),
                isNight = true,
                wetAsphalt = true,
                weather = RashWeather.RAIN
            )
        )
    ) + RashWorldTracks.extraTracks

    val rivalNames = listOf("VIPER", "TORQUE", "RAZOR", "KESTREL", "GRUDGE", "ASH", "NITRO")
    val rivalBikeColors = listOf(
        Color(0xFF1FBF7A),
        Color(0xFF3A86FF),
        Color(0xFFE63946),
        Color(0xFF9B5DE5),
        Color(0xFFFFBE0B),
        Color(0xFF00BBF9),
        Color(0xFFFF006E)
    )
    val rivalJacketColors = listOf(
        Color(0xFF173B2D),
        Color(0xFF1B2B45),
        Color(0xFF3D1920),
        Color(0xFF2D1E3E),
        Color(0xFF3B2F14),
        Color(0xFF143542),
        Color(0xFF3B152A)
    )

    val segmentLengthMeters = 10f

    private val billboardPalette = listOf(
        Color(0xFFFF6D28),
        Color(0xFF26C6DA),
        Color(0xFFFFC107),
        Color(0xFFE53935),
        Color(0xFF66BB6A)
    )

    fun buildSegments(track: RashTrack): List<TrackSegment> {
        val count = (track.lengthMeters / segmentLengthMeters).toInt() + 180
        val out = ArrayList<TrackSegment>(count)

        for (i in 0 until count) {
            val f = i.toFloat()
            val seed = track.index * 1.7f
            val curve = when {
                i < 24 -> 0f
                else -> {
                    // Flowing highway base curves blended with dramatic track-seeded set pieces:
                    // Hairpins, Z-junction staggered switchbacks, and sweeping S-chicanes.
                    val baseFlow = sin(f * 0.022f + seed) * 2.2f +
                        sin(f * 0.009f + seed * 2.1f) * 1.4f +
                        sin(f * 0.055f + seed * 0.7f) * 0.55f
                    val patternCycle = 76
                    val localIdx = (i - 24) % patternCycle
                    val blockIdx = (i - 24) / patternCycle
                    val sign = if ((blockIdx + track.index) % 2 == 0) 1f else -1f
                    val setPiece = when ((blockIdx + track.index) % 3) {
                        0 -> {
                            // Hairpin bend (hard sweeping apex with smooth lead-in & exit)
                            if (localIdx in 12..34) {
                                val u = (localIdx - 12) / 22f
                                sign * 5.6f * sin(u * kotlin.math.PI.toFloat())
                            } else 0f
                        }
                        1 -> {
                            // Z-junction switchback (sharp snap left -> brief straight diagonal -> sharp snap right)
                            when (localIdx) {
                                in 10..21 -> {
                                    val u = (localIdx - 10) / 11f
                                    sign * 5.1f * sin(u * kotlin.math.PI.toFloat())
                                }
                                in 29..40 -> {
                                    val u = (localIdx - 29) / 11f
                                    -sign * 5.1f * sin(u * kotlin.math.PI.toFloat())
                                }
                                else -> 0f
                            }
                        }
                        else -> {
                            // High-speed S-chicane
                            if (localIdx in 12..44) {
                                val u = (localIdx - 12) / 32f
                                sign * 4.2f * sin(u * 2f * kotlin.math.PI.toFloat())
                            } else 0f
                        }
                    }
                    val combined = if (setPiece != 0f) setPiece + baseFlow * 0.25f else baseFlow
                    val tierScale = when {
                        track.difficultyTier >= 4 -> 1.16f
                        track.difficultyTier >= 3 -> 1.08f
                        else -> 1.0f
                    }
                    (combined * tierScale).coerceIn(-6.6f, 6.6f)
                }
            }
            val isMountainPass = track.biome.weather == RashWeather.SNOW ||
                track.name.contains("PASS", ignoreCase = true) ||
                track.name.contains("HAIRPIN", ignoreCase = true) ||
                track.name.contains("TOUGE", ignoreCase = true) ||
                track.name.contains("GORGE", ignoreCase = true) ||
                track.name.contains("CLIFF", ignoreCase = true)
            val elev = (
                sin(f * 0.017f + seed * 1.3f) * 19f +
                    sin(f * 0.036f + seed * 0.5f) * 9f
                ) * (if (isMountainPass) 1.35f else 1.0f)

            val trackLenSegs = (track.lengthMeters / segmentLengthMeters).toInt()
            val hasTunnels = isMountainPass || track.isDesert || track.name.contains("TUNNEL", ignoreCase = true) ||
                track.name.contains("SEOUL", ignoreCase = true) || track.index == 5 ||
                track.traits.any { it.label.contains("TUNNEL", ignoreCase = true) }
            val hasBridges = track.isUrban || track.biome.hasOceanLeft ||
                track.name.contains("BRIDGE", ignoreCase = true) ||
                track.name.contains("SEA LINK", ignoreCase = true) ||
                track.name.contains("CAUSEWAY", ignoreCase = true) ||
                track.name.contains("RIVER", ignoreCase = true) ||
                track.name.contains("GOLDEN GATE", ignoreCase = true) ||
                track.index == 5

            val tunAStart = ((trackLenSegs * 0.28f).toInt() + (track.index % 5) * 3).coerceIn(80, trackLenSegs - 120)
            val tunAEnd = tunAStart + 22
            val tunBStart = ((trackLenSegs * 0.66f).toInt() + (track.index % 4) * 4).coerceIn(tunAEnd + 40, trackLenSegs - 80)
            val tunBEnd = tunBStart + 22
            val inTunnel = when (track.index) {
                1, 4 -> (i in 125..148) || (i in 295..318)
                2 -> (i in 105..130) || (i in 260..286)
                5 -> (i in 170..192)
                else -> hasTunnels && ((i in tunAStart..tunAEnd) || (track.difficultyTier >= 4 && i in tunBStart..tunBEnd))
            }
            val brAStart = ((trackLenSegs * 0.34f).toInt() + (track.index % 3) * 5).coerceIn(90, trackLenSegs - 120)
            val brAEnd = brAStart + 38
            val brBStart = ((trackLenSegs * 0.72f).toInt()).coerceIn(brAEnd + 40, trackLenSegs - 70)
            val brBEnd = brBStart + 36
            val onBridge = !inTunnel && when (track.index) {
                0 -> (i in 140..176)
                3 -> (i in 110..150) || (i in 280..318)
                5 -> (i in 250..294)
                else -> hasBridges && ((i in brAStart..brAEnd) || (track.isUrban && i in brBStart..brBEnd))
            }
            val isTunnelPortal = inTunnel && when (track.index) {
                1, 4 -> i == 125 || i == 148 || i == 295 || i == 318
                2 -> i == 105 || i == 130 || i == 260 || i == 286
                5 -> i == 170 || i == 192
                else -> i == tunAStart || i == tunAEnd || i == tunBStart || i == tunBEnd
            }
            val isBridgeTower = onBridge && (i % 18 == 0)
            val isGrandstand = (i == 8 || i == 16 || i == trackLenSegs - 6)
            val isNeonUrban = track.isUrban && track.biome.isNight
            val isDayUrban = track.isUrban && !track.biome.isNight

            val rightProp = when {
                isTunnelPortal -> RashPropKind.TUNNEL_ARCH
                inTunnel -> RashPropKind.NONE
                isBridgeTower -> RashPropKind.BRIDGE_TOWER
                onBridge -> if (i % 4 == 0) RashPropKind.LAMP else RashPropKind.NONE
                isGrandstand -> RashPropKind.GRANDSTAND
                i > 0 && i % 48 == 0 -> RashPropKind.GANTRY
                isDayUrban -> {
                    when (i % 6) {
                        0 -> RashPropKind.SKYSCRAPER_GLASS
                        1 -> RashPropKind.LAMP
                        2 -> RashPropKind.BUILDING_COMMERCIAL
                        3 -> RashPropKind.SKYSCRAPER_TOWER
                        4 -> RashPropKind.LAMP
                        else -> if (i % 18 == 5) RashPropKind.BILLBOARD else RashPropKind.SKYSCRAPER_GLASS
                    }
                }
                isNeonUrban -> {
                    when (i % 6) {
                        0 -> RashPropKind.BUILDING_NEON
                        1 -> RashPropKind.LAMP
                        2 -> RashPropKind.SKYSCRAPER_GLASS
                        3 -> RashPropKind.BUILDING_NEON
                        4 -> RashPropKind.LAMP
                        else -> if (i % 18 == 5) RashPropKind.BILLBOARD else RashPropKind.SKYSCRAPER_TOWER
                    }
                }
                track.isDesert -> if (i % 19 == 3) RashPropKind.BUTTE else if (i % 6 == 0) RashPropKind.CACTUS else if (i % 13 == 4) RashPropKind.ROCK else if (i % 29 == 9) RashPropKind.BILLBOARD else RashPropKind.NONE
                track.isTropical -> if (i % 4 == 0) RashPropKind.PALM else if (i % 18 == 5) RashPropKind.ROCK else if (i % 27 == 9) RashPropKind.BILLBOARD else RashPropKind.NONE
                track.biome.isNight -> if (i % 6 == 0) RashPropKind.LAMP else if (i % 23 == 5) RashPropKind.BILLBOARD else RashPropKind.NONE
                else -> if (i % 5 == 0) RashPropKind.PINE else if (i % 24 == 6) RashPropKind.BILLBOARD else RashPropKind.NONE
            }

            val leftProp = when {
                isTunnelPortal || inTunnel -> RashPropKind.NONE
                isBridgeTower -> RashPropKind.NONE
                onBridge -> if (i % 4 == 0) RashPropKind.LAMP else RashPropKind.NONE
                isGrandstand -> RashPropKind.GRANDSTAND
                rightProp == RashPropKind.GANTRY -> RashPropKind.NONE
                isDayUrban -> {
                    when (i % 6) {
                        0 -> RashPropKind.BUILDING_COMMERCIAL
                        1 -> RashPropKind.SKYSCRAPER_TOWER
                        2 -> RashPropKind.LAMP
                        3 -> RashPropKind.SKYSCRAPER_GLASS
                        4 -> RashPropKind.BUILDING_COMMERCIAL
                        else -> RashPropKind.LAMP
                    }
                }
                isNeonUrban -> {
                    when (i % 6) {
                        0 -> RashPropKind.SKYSCRAPER_GLASS
                        1 -> RashPropKind.BUILDING_NEON
                        2 -> RashPropKind.LAMP
                        3 -> RashPropKind.SKYSCRAPER_TOWER
                        4 -> RashPropKind.BUILDING_NEON
                        else -> RashPropKind.LAMP
                    }
                }
                track.biome.hasOceanLeft -> if (i % 11 == 2) RashPropKind.LAMP else RashPropKind.NONE
                track.isDesert -> if (i % 23 == 8) RashPropKind.BUTTE else if (i % 7 == 1) RashPropKind.ROCK else if (i % 15 == 6) RashPropKind.CACTUS else RashPropKind.NONE
                track.isTropical -> if (i % 5 == 2) RashPropKind.PALM else if (i % 19 == 7) RashPropKind.ROCK else RashPropKind.NONE
                track.biome.isNight -> if (i % 6 == 0) RashPropKind.LAMP else if (i % 27 == 11) RashPropKind.BILLBOARD else RashPropKind.NONE
                else -> if (i % 5 == 2) RashPropKind.PINE else if (i % 28 == 12) RashPropKind.BILLBOARD else RashPropKind.NONE
            }

            val absCurve = kotlin.math.abs(curve)
            val chevronStep = if (absCurve > 3.5f) 2 else 3
            val chevronSide = if (!inTunnel && !onBridge && i > 24 && absCurve > 2.05f && i % chevronStep == 0) {
                if (curve > 0f) -1 else 1
            } else 0

            val scale = 0.88f + ((i * 37) % 10) * 0.032f
            val bbColor = billboardPalette[(i / 7 + track.index) % billboardPalette.size]
            out.add(TrackSegment(curve, elev, leftProp, rightProp, scale, bbColor, inTunnel, onBridge, chevronSide))
        }
        return out
    }

    const val MAX_UPGRADE_LEVEL = 5

    fun upgradeCost(level: Int): Int = when (level) {
        0 -> 350
        1 -> 700
        2 -> 1250
        3 -> 2100
        4 -> 3200
        else -> 0
    }

    /** Rebalanced economy payout so progression spans multiple races before unlocking top bikes. */
    fun effectivePrize(track: RashTrack): Int =
        (((track.rewardFirst * 0.52f).toInt() / 50) * 50).coerceAtLeast(400)

    private val bikesById: Map<Int, RashBikeSpec> by lazy { bikes.associateBy { it.id } }
    private val operatorsById: Map<Int, RashOperatorSpec> by lazy { operators.associateBy { it.id } }

    fun bikeById(id: Int): RashBikeSpec = bikesById[id] ?: bikes.first()
    fun bikeByIdOrNull(id: Int): RashBikeSpec? = bikesById[id]
    fun operatorById(id: Int): RashOperatorSpec = operatorsById[id] ?: operators.first()
    fun operatorByIdOrNull(id: Int): RashOperatorSpec? = operatorsById[id]
    fun trackByIndex(index: Int): RashTrack = tracks.getOrElse(index) { tracks.first() }

    val bossTrackIndices: Set<Int> by lazy {
        tracks.groupBy { it.worldRegion }
            .values
            .mapNotNull { list -> list.maxWithOrNull(compareBy<RashTrack> { it.difficultyTier }.thenBy { it.index })?.index }
            .toSet()
    }

    fun isBossTrack(trackIndex: Int): Boolean = trackIndex in bossTrackIndices

    /** Builds 2..4 complex multi-path junctions per circuit that split and re-converge back to the finish line. */
    fun buildForks(track: RashTrack): List<RouteForkZone> {
        val len = track.lengthMeters
        val count = track.forkCount.coerceIn(2, 4)
        val fracs = when (count) {
            2 -> floatArrayOf(0.24f, 0.62f)
            3 -> floatArrayOf(0.18f, 0.47f, 0.74f)
            else -> floatArrayOf(0.14f, 0.35f, 0.57f, 0.77f)
        }
        val spanLen = when (count) {
            2 -> 640f
            3 -> 600f
            else -> 560f
        }.coerceAtMost(len * 0.145f)

        val out = ArrayList<RouteForkZone>(count)
        for (j in 0 until count) {
            val startZ = if (j == 0) {
                (340f + (track.index % 3) * 35f).coerceAtMost(len - spanLen - 340f)
            } else {
                (len * fracs[j]).coerceIn(680f, len - spanLen - 260f)
            }
            val commitZ = startZ + 62f
            val endZ = startZ + spanLen
            val shortcutOnLeft = ((track.index + j) % 2 == 0)

            val pair = makeRegionBranchPair(track, j, shortcutOnLeft)
            val jName = "J${j + 1}: ${pair.first}"
            out.add(
                RouteForkZone(
                    index = j,
                    junctionName = jName,
                    startZ = startZ,
                    commitZ = commitZ,
                    endZ = endZ,
                    left = pair.second,
                    right = pair.third
                )
            )
        }
        return out
    }

    private fun makeRegionBranchPair(
        track: RashTrack,
        forkIdx: Int,
        shortcutOnLeft: Boolean
    ): Triple<String, RouteBranchSpec, RouteBranchSpec> {
        val shortcutArch: BranchArchetype
        val safeArch: BranchArchetype
        val jTitle: String
        val cutName: String
        val cutPerk: String
        val safeName: String
        val safePerk: String

        when {
            track.isUrban -> {
                if (forkIdx % 2 == 0) {
                    jTitle = "METRO BORE SPLIT"
                    shortcutArch = BranchArchetype.EXPRESS_TUNNEL
                    cutName = "SUB-TUNNEL"
                    cutPerk = "-14% DIST • +N2O"
                    safeArch = BranchArchetype.SKY_VIADUCT
                    safeName = "SKY VIADUCT"
                    safePerk = "WIDE • +SLIPSTREAM"
                } else {
                    jTitle = "DOCKYARD BYPASS"
                    shortcutArch = BranchArchetype.DIRT_SHORTCUT
                    cutName = "ALLEY CUT"
                    cutPerk = "-18% DIST • +$85"
                    safeArch = BranchArchetype.MAIN_ARTERY
                    safeName = "RING EXPWY"
                    safePerk = "HIGH GRIP • SAFE"
                }
            }
            track.worldRegion == "INDIA" -> {
                if (forkIdx % 2 == 0) {
                    jTitle = "BYPASS CUT"
                    shortcutArch = BranchArchetype.DIRT_SHORTCUT
                    cutName = "BUND TRAIL"
                    cutPerk = "-19% DIST • +$95"
                    safeArch = BranchArchetype.MAIN_ARTERY
                    safeName = "TRUNK HWY"
                    safePerk = "PAVED • STEADY"
                } else {
                    jTitle = "MONSOON CROSSING"
                    shortcutArch = BranchArchetype.COAST_CAUSEWAY
                    cutName = "LOW CULVERT"
                    cutPerk = "-15% DIST • SPLASH"
                    safeArch = BranchArchetype.SKY_VIADUCT
                    safeName = "FLYOVER"
                    safePerk = "DRY • HIGH SPEED"
                }
            }
            track.biome.weather == RashWeather.SNOW -> {
                if (forkIdx % 2 == 0) {
                    jTitle = "GLACIER SPLIT"
                    shortcutArch = BranchArchetype.EXPRESS_TUNNEL
                    cutName = "ROCK BORE"
                    cutPerk = "-15% DIST • NO ICE"
                    safeArch = BranchArchetype.SKY_VIADUCT
                    safeName = "CLIFF DECK"
                    safePerk = "SCENIC • +AIRTIME"
                } else {
                    jTitle = "SUMMIT CHUTE"
                    shortcutArch = BranchArchetype.CANYON_GORGE
                    cutName = "ICE GORGE"
                    cutPerk = "-17% DIST • +$90"
                    safeArch = BranchArchetype.MAIN_ARTERY
                    safeName = "SWITCHBACK"
                    safePerk = "CLEARED ROAD"
                }
            }
            track.isDesert -> {
                if (forkIdx % 2 == 0) {
                    jTitle = "MESA DIVIDE"
                    shortcutArch = BranchArchetype.CANYON_GORGE
                    cutName = "RED GORGE"
                    cutPerk = "-17% DIST • +$90"
                    safeArch = BranchArchetype.MAIN_ARTERY
                    safeName = "MESA HWY"
                    safePerk = "CLEAN TARMAC"
                } else {
                    jTitle = "ARROYO SPLIT"
                    shortcutArch = BranchArchetype.DIRT_SHORTCUT
                    cutName = "WASH CUT"
                    cutPerk = "-19% DIST • RAMPS"
                    safeArch = BranchArchetype.SKY_VIADUCT
                    safeName = "OVERPASS"
                    safePerk = "FAST SWEEP"
                }
            }
            track.isTropical || track.biome.hasOceanLeft -> {
                if (forkIdx % 2 == 0) {
                    jTitle = "TIDAL JUNCTION"
                    shortcutArch = BranchArchetype.COAST_CAUSEWAY
                    cutName = "SEA CAUSEWAY"
                    cutPerk = "-15% DIST • +N2O"
                    safeArch = BranchArchetype.SKY_VIADUCT
                    safeName = "COAST BRIDGE"
                    safePerk = "SMOOTH DECK"
                } else {
                    jTitle = "RIDGE DETOUR"
                    shortcutArch = BranchArchetype.DIRT_SHORTCUT
                    cutName = "JUNGLE CUT"
                    cutPerk = "-19% DIST • +$95"
                    safeArch = BranchArchetype.MAIN_ARTERY
                    safeName = "PALM BLVD"
                    safePerk = "WIDE LANES"
                }
            }
            else -> {
                if (forkIdx % 2 == 0) {
                    jTitle = "VALLEY FORK"
                    shortcutArch = BranchArchetype.CANYON_GORGE
                    cutName = "GORGE CUT"
                    cutPerk = "-16% DIST • +$80"
                    safeArch = BranchArchetype.SKY_VIADUCT
                    safeName = "HIGH BRIDGE"
                    safePerk = "CLEAN APEX"
                } else {
                    jTitle = "ALPINE BYPASS"
                    shortcutArch = BranchArchetype.EXPRESS_TUNNEL
                    cutName = "VALLEY BORE"
                    cutPerk = "-14% DIST • +N2O"
                    safeArch = BranchArchetype.MAIN_ARTERY
                    safeName = "RIDGE HWY"
                    safePerk = "STANDARD GRIP"
                }
            }
        }

        fun buildSpec(branch: RouteBranch, isShortcut: Boolean): RouteBranchSpec {
            val arch = if (isShortcut) shortcutArch else safeArch
            val name = if (isShortcut) cutName else safeName
            val perk = if (isShortcut) cutPerk else safePerk
            val dir = if (branch == RouteBranch.LEFT) -1f else 1f
            return when (arch) {
                BranchArchetype.EXPRESS_TUNNEL -> RouteBranchSpec(
                    branch = branch, name = name, perkTag = perk, archetype = arch,
                    lengthFactor = 0.86f, elevOffset = -3.8f, curveBias = dir * 0.25f,
                    inTunnel = true, extraDirt = 0f, gripDelta = 0.04f,
                    nitroGainBonus = 0.06f, shortcutBonusCash = 60
                )
                BranchArchetype.DIRT_SHORTCUT -> RouteBranchSpec(
                    branch = branch, name = name, perkTag = perk, archetype = arch,
                    lengthFactor = 0.81f, elevOffset = 2.2f, curveBias = dir * 0.45f,
                    extraDirt = 0.42f, gripDelta = -0.10f,
                    nitroGainBonus = 0.02f, shortcutBonusCash = 95
                )
                BranchArchetype.CANYON_GORGE -> RouteBranchSpec(
                    branch = branch, name = name, perkTag = perk, archetype = arch,
                    lengthFactor = 0.83f, elevOffset = -4.6f, curveBias = dir * 0.4f,
                    extraDirt = 0.26f, gripDelta = -0.05f,
                    nitroGainBonus = 0.03f, shortcutBonusCash = 90
                )
                BranchArchetype.COAST_CAUSEWAY -> RouteBranchSpec(
                    branch = branch, name = name, perkTag = perk, archetype = arch,
                    lengthFactor = 0.85f, elevOffset = -2.4f, curveBias = dir * 0.2f,
                    onBridge = true, extraDirt = 0.08f, gripDelta = -0.07f,
                    nitroGainBonus = 0.07f, shortcutBonusCash = 75
                )
                BranchArchetype.SKY_VIADUCT -> RouteBranchSpec(
                    branch = branch, name = name, perkTag = perk, archetype = arch,
                    lengthFactor = 0.96f, elevOffset = 6.2f, curveBias = dir * 0.15f,
                    onBridge = true, extraDirt = 0f, gripDelta = 0.02f,
                    nitroGainBonus = 0.02f, shortcutBonusCash = 0
                )
                BranchArchetype.MAIN_ARTERY -> RouteBranchSpec(
                    branch = branch, name = name, perkTag = perk, archetype = arch,
                    lengthFactor = 1.00f, elevOffset = 0f, curveBias = 0f,
                    extraDirt = 0f, gripDelta = 0.03f,
                    nitroGainBonus = 0f, shortcutBonusCash = 0
                )
            }
        }

        val leftSpec = buildSpec(RouteBranch.LEFT, isShortcut = shortcutOnLeft)
        val rightSpec = buildSpec(RouteBranch.RIGHT, isShortcut = !shortcutOnLeft)
        return Triple(jTitle, leftSpec, rightSpec)
    }

    fun bossNameFor(region: String): String = when (region) {
        "USA" -> "APEX REAPER"
        "INDIA" -> "MONSOON KING"
        "EUROPE" -> "AUTOBAHN REX"
        "ASIA" -> "TOUGE RONIN"
        "S.AMER" -> "YUNGAS EL JEFE"
        "AFRICA" -> "DUNE WARLORD"
        "OCEANIA" -> "OUTBACK FURY"
        else -> "IRON BOSS"
    }
}
