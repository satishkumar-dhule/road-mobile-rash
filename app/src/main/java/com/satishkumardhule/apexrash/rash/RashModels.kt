package com.satishkumardhule.apexrash.rash

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class RashScreen {
    HOME,
    TRACKS,
    GARAGE,
    PROFILE,
    RACE,
    STUDIO_3D
}

enum class RashWeapon(
    val displayName: String,
    val price: Int,
    val damage: Int,
    val reach: Float,
    val knockback: Float,
    val accent: Color
) {
    FISTS("FISTS", 0, 24, 0.72f, 0.52f, Color(0xFFFFB74D)),
    CHAIN("CHAIN", 650, 38, 0.92f, 0.66f, Color(0xFF8CE2FF)),
    PIPE("PIPE", 1450, 56, 0.84f, 0.84f, Color(0xFFFF6D3B))
}

enum class RashPropKind {
    NONE,
    PALM,
    PINE,
    CACTUS,
    BILLBOARD,
    LAMP,
    GANTRY,
    ROCK,
    BRIDGE_TOWER,
    TUNNEL_ARCH,
    CHEVRON,
    GRANDSTAND,
    BUTTE,
    SKYSCRAPER_TOWER,
    SKYSCRAPER_GLASS,
    BUILDING_COMMERCIAL,
    BUILDING_NEON
}

enum class RashCameraView(val shortLabel: String) {
    CHASE("CHASE"),
    LOW("LOW"),
    HELMET("COCKPIT"),
    AERIAL("AERIAL")
}

enum class RashDifficulty(
    val shortLabel: String,
    val aiSpeedMult: Float,
    val damageMult: Float,
    val trafficMult: Float,
    val copHeatMult: Float,
    val payoutMult: Float,
    val tier: Int,
    val accent: Color
) {
    CHILL("CHILL", 0.80f, 0.68f, 0.78f, 0.65f, 0.85f, 0, Color(0xFF28FF9E)),
    STREET("PRO", 1.00f, 1.00f, 1.00f, 1.00f, 1.00f, 1, Color(0xFF00F0FF)),
    OVERDRIVE("HARD", 1.11f, 1.24f, 1.18f, 1.28f, 1.35f, 2, Color(0xFFFFD23F)),
    CYBER("ELITE", 1.21f, 1.50f, 1.30f, 1.55f, 1.75f, 3, Color(0xFFFF2A85)),
    NIGHTMARE("APEX", 1.31f, 1.85f, 1.45f, 1.85f, 2.35f, 4, Color(0xFFFF1E42))
}

enum class RashWeather {
    CLEAR,
    DUST,
    SNOW,
    RAIN
}

enum class TrafficKind {
    SEDAN,
    PICKUP,
    MUSCLE,
    TAXI,
    POLICE
}

enum class RoadHazardKind {
    POTHOLE,
    CATTLE,
    PEDESTRIAN,
    LANDSLIDE,
    BARRICADE,
    TRAFFIC_SIGNAL,
    OIL_SLICK,
    SPEED_BREAKER,
    WATER_PUDDLE,
    ROADWORK_ZONE,
    DOG_PACK,
    STUNT_RAMP
}

enum class RouteBranch {
    MAIN,
    LEFT,
    RIGHT
}

enum class BranchArchetype(
    val shortTag: String,
    val accent: Color
) {
    EXPRESS_TUNNEL("TUNNEL", Color(0xFF4BE3FF)),
    SKY_VIADUCT("VIADUCT", Color(0xFFFFCF6E)),
    DIRT_SHORTCUT("SHORTCUT", Color(0xFFF4A261)),
    CANYON_GORGE("GORGE", Color(0xFFFF6D3B)),
    COAST_CAUSEWAY("CAUSEWAY", Color(0xFF38BDF8)),
    MAIN_ARTERY("HIGHWAY", Color(0xFF94A3B8))
}

@Immutable
data class RouteBranchSpec(
    val branch: RouteBranch,
    val name: String,
    val perkTag: String,
    val archetype: BranchArchetype,
    val lengthFactor: Float = 1.0f,       // < 1.0 = physical shortcut gaining real progress
    val elevOffset: Float = 0f,           // relative meters vs main grade
    val curveBias: Float = 0f,
    val inTunnel: Boolean = false,
    val onBridge: Boolean = false,
    val extraDirt: Float = 0f,
    val gripDelta: Float = 0f,
    val nitroGainBonus: Float = 0f,
    val shortcutBonusCash: Int = 0
)

@Immutable
data class RouteForkZone(
    val index: Int,
    val junctionName: String,
    val startZ: Float,
    val commitZ: Float,
    val endZ: Float,
    val left: RouteBranchSpec,
    val right: RouteBranchSpec
)

@Immutable
data class RoadHazard(
    val id: Int,
    val kind: RoadHazardKind,
    val x: Float,             // -1..1 normalized road width
    val z: Float,             // meters along track
    val vx: Float = 0f,       // horizontal drift speed (cattle/pedestrians)
    val signalPhase: Float = 0f,
    val triggered: Boolean = false,
    val branch: RouteBranch = RouteBranch.MAIN
)

enum class CoincidenceKind(
    val shortLabel: String,
    val oddsPct: Int,
    val cashMult: Float,
    val durationSec: Float,
    val accent: Color
) {
    TRAFFIC_SURGE("TRAFFIC SURGE", 20, 1.25f, 8.0f, Color(0xFFFF9F1C)),
    NITRO_CACHE("NITRO CACHE", 18, 1.15f, 7.5f, Color(0xFF00F0FF)),
    COP_AMBUSH("COP AMBUSH", 15, 1.50f, 10.5f, Color(0xFFFF1E42)),
    SLIP_WAVE("SLIP WAVE", 14, 1.35f, 7.5f, Color(0xFF28FF9E)),
    GUNFIRE_RAID("GUNFIRE RAID", 12, 1.65f, 9.0f, Color(0xFFFF2A85)),
    CASH_CONVOY("CASH SPILL", 11, 1.40f, 7.0f, Color(0xFFFFD23F)),
    JACKPOT_ODDS("JACKPOT ODDS", 10, 2.00f, 11.0f, Color(0xFF9D4EDD))
}

@Immutable
data class CoincidenceEvent(
    val id: Long,
    val kind: CoincidenceKind,
    val label: String,
    val oddsPct: Int,
    val timeLeft: Float,
    val maxTime: Float,
    val cashMult: Float,
    val accent: Color
)

@Immutable
data class NitroPickup(
    val id: Int,
    val x: Float,              // -1..1 normalized road width
    val z: Float,              // meters along track
    val branch: RouteBranch = RouteBranch.MAIN,
    val fuelValue: Float = 0.36f,
    val collected: Boolean = false
)

@Immutable
data class BulletTracer(
    val id: Long,
    val fromX: Float,          // screen-normalized 0..1
    val fromY: Float,          // screen-normalized 0..1
    val toX: Float,
    val toY: Float,
    val life: Float,
    val maxLife: Float,
    val color: Color,
    val isHit: Boolean
)

enum class VehicleClass(
    val shortLabel: String,
    val badgeColor: Color
) {
    SPORTBIKE("SPORT", Color(0xFFFFB74D)),
    CRUISER("CRUISER", Color(0xFFE63946)),
    DIRT_BIKE("DIRT", Color(0xFF72E06A)),
    CAFE_RACER("CAFE", Color(0xFFD9B07C)),
    INTERCEPTOR("HEAVY", Color(0xFF4CC9F0)),
    TRIKE("TRIKE", Color(0xFFC77DFF)),
    QUAD_ATV("QUAD", Color(0xFFF4A261)),
    SUPER_SCOOTER("SCOOT", Color(0xFF62F5A8))
}

@Immutable
data class RashBikeSpec(
    val id: Int,
    val name: String,
    val subtitle: String,
    val price: Int,
    val primaryColor: Color,
    val accentColor: Color,
    val baseTopSpeed: Float,       // mph before upgrades
    val baseAccel: Float,          // mph/s
    val baseHandling: Float,
    val baseArmor: Int,
    val baseNitro: Float,
    val vehicleClass: VehicleClass = VehicleClass.SPORTBIKE,
    val massKg: Float = 225f,      // real chassis mass affecting aero/drag/ramming
    val widthScale: Float = 1.0f,  // distinct rendered & presence width multiplier
    val heightScale: Float = 1.0f, // distinct rendered height/stance multiplier
    val maxLeanMult: Float = 1.0f, // 0.28 for Trike/Quad flat cornering .. 1.15 Sportbike
    val offRoadMult: Float = 1.0f, // dirt/mud/pothole grip bonus (up to 1.55 on Dirt/ATV!)
    val jumpMult: Float = 1.0f,    // crest/ramp launch height multiplier
    val gravityMult: Float = 1.0f, // landing drop speed factor
    val ramPower: Float = 1.0f,    // melee knockback multiplier
    val brakeMult: Float = 1.0f    // braking power factor
)

@Immutable
data class RashOperatorSpec(
    val id: Int,
    val callsign: String,
    val codename: String,
    val perkSummary: String,
    val price: Int,
    val suitColor: Color,
    val accentColor: Color,
    val armorBonus: Int = 0,
    val meleeMult: Float = 1.0f,
    val speedBonusMph: Float = 0f,
    val evasionMult: Float = 1.0f,
    val cashMult: Float = 1.0f
)

@Immutable
data class RashBiome(
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val sunColor: Color,
    val mountainFar: Color,
    val mountainNear: Color,
    val groundA: Color,
    val groundB: Color,
    val roadA: Color,
    val roadB: Color,
    val rumbleA: Color,
    val rumbleB: Color,
    val stripeColor: Color,
    val fogTint: Color,
    val hasOceanLeft: Boolean = false,
    val isNight: Boolean = false,
    val wetAsphalt: Boolean = false,
    val weather: RashWeather = RashWeather.CLEAR
)

@Immutable
data class TrackTrait(
    val label: String,
    val accent: Color
)

@Immutable
data class RashTrack(
    val index: Int,
    val name: String,
    val subtitle: String,
    val lengthMeters: Float,
    val rivalCount: Int,
    val rewardFirst: Int,
    val trafficDensity: Float,
    val copAggressive: Float,
    val biome: RashBiome,
    val accent: Color,
    val country: String = "USA",
    val regionLabel: String = "",
    val surfaceLabel: String = "ASPHALT",
    val mapX: Float = 0.25f,          // normalized 0..1 Equirectangular-ish world map X
    val mapY: Float = 0.36f,          // normalized 0..1 world map Y
    val pinOffsetX: Float = 0f,       // optional visual callout nudge (dp-scaled factor)
    val pinOffsetY: Float = 0f,
    val roadRageLevel: Float = 0.65f, // 0.4..1.4 rival ramming & attack aggression
    val gripMult: Float = 1.0f,       // base road grip factor (lower = slippery ice/mud/wet)
    val dirtAmount: Float = 0.0f,     // 0..1 unpaved dirt patches & shoulder dust
    val traits: List<TrackTrait> = emptyList(),
    val worldRegion: String = if (country == "INDIA") "INDIA" else "USA",
    val difficultyTier: Int = (index / 2 + 1).coerceIn(1, 5) // 1..5 difficulty ramp
) {
    /** Real-world Left-Hand Traffic (drive LEFT, oncoming approaches on RIGHT). Note: Hong Kong is LHT while Mainland China is RHT. */
    val isLeftHandTraffic: Boolean
        get() = country in LHT_COUNTRIES || (country == "CHINA" && regionLabel == "HONG KONG")

    val drivingSideLabel: String
        get() = if (isLeftHandTraffic) "LHT" else "RHT"

    val drivingSideInstruction: String
        get() = if (isLeftHandTraffic) "KEEP LEFT • LHT" else "KEEP RIGHT • RHT"

    /** Real-world speedometer unit: MPH in USA & UK, KM/H everywhere else. */
    val usesMph: Boolean
        get() = country == "USA" || country == "UK"

    val speedUnitLabel: String
        get() = if (usesMph) "MPH" else "KM/H"

    fun displaySpeed(mph: Float): Int =
        if (usesMph) mph.toInt() else (mph * 1.60934f).toInt()

    fun displayDistanceLabel(meters: Float = lengthMeters): String =
        if (usesMph) String.format(java.util.Locale.US, "%.1f MI", meters / 1609.34f)
        else String.format(java.util.Locale.US, "%.1f KM", meters / 1000f)

    /** Europe, Oceania, Japan, South Korea & Hong Kong paint white centerlines; Americas/India paint yellow/amber. */
    val usesWhiteCenterline: Boolean
        get() = worldRegion == "EUROPE" ||
            country == "AUSTRALIA" ||
            country == "NEW ZEALAND" ||
            country == "JAPAN" ||
            country == "S. KOREA" ||
            regionLabel == "HONG KONG"

    /** Major urban/metro expressways & skyline bridges across all 56 tracks. */
    val isUrban: Boolean
        get() = index == 0 || index == 3 ||
            URBAN_KEYWORDS.any { name.contains(it, ignoreCase = true) }

    /** Arid desert, canyon, dune, salt-flat & red-dirt tracks. */
    val isDesert: Boolean
        get() = biome.weather == RashWeather.DUST ||
            DESERT_KEYWORDS.any {
                surfaceLabel.contains(it, ignoreCase = true) || name.contains(it, ignoreCase = true)
            }

    /** Coastal tropical, jungle, swamp & monsoon foliage tracks. */
    val isTropical: Boolean
        get() = !isDesert && !isUrban && biome.weather != RashWeather.SNOW &&
            TROPICAL_KEYWORDS.any {
                name.contains(it, ignoreCase = true) || country in TROPICAL_COUNTRIES
            }

    /** Number of multi-path branching junctions converging back to the destination. */
    val forkCount: Int
        get() = when {
            difficultyTier >= 4 -> 4
            difficultyTier >= 2 -> 3
            else -> 2
        }

    /** Total distinct route combinations from start to destination (2^forkCount). */
    val routeComboCount: Int
        get() = 1 shl forkCount

    companion object {
        private val LHT_COUNTRIES = setOf(
            "INDIA",
            "UK",
            "JAPAN",
            "AUSTRALIA",
            "NEW ZEALAND",
            "THAILAND",
            "INDONESIA",
            "S. AFRICA",
            "TANZANIA",
            "NAMIBIA"
        )
        private val URBAN_KEYWORDS = listOf(
            "MANHATTAN", "MUMBAI", "KOLKATA", "BENGALURU", "PARIS",
            "TOKYO SHUTO", "SEOUL", "HONG KONG", "DUBAI", "CAIRO",
            "MIAMI CAUSEWAY", "TRANS-JAVA", "GOLDEN GATE"
        )
        private val DESERT_KEYWORDS = listOf(
            "SAND", "DESERT", "SALT", "OUTBACK", "GOBI", "MOJAVE", "CANYON", "WADI", "MESA", "SAVANNA"
        )
        private val TROPICAL_KEYWORDS = listOf(
            "GOA", "RIO", "MIAMI", "EVERGLADES", "BALI", "MAE HONG SON",
            "HA GIANG", "PACIFIC COAST", "AMAZON", "BOGOTA", "GHATS", "AMALFI", "KODAIKANAL"
        )
        private val TROPICAL_COUNTRIES = setOf(
            "BRAZIL", "COLOMBIA", "VIETNAM", "THAILAND", "INDONESIA"
        )
    }
}

@Immutable
data class TrackSegment(
    val curve: Float = 0f,
    val elevation: Float = 0f,
    val leftProp: RashPropKind = RashPropKind.NONE,
    val rightProp: RashPropKind = RashPropKind.NONE,
    val propScale: Float = 1f,
    val billboardColor: Color = Color(0xFFFF6D28),
    val inTunnel: Boolean = false,
    val onBridge: Boolean = false,
    val chevronSide: Int = 0 // -1 left outside edge, 1 right outside edge
)

@Immutable
data class RivalRider(
    val id: Int,
    val name: String,
    val bikeColor: Color,
    val jacketColor: Color,
    val x: Float,              // -1..1 normalized road width
    val z: Float,              // meters along track
    val vx: Float = 0f,
    val speed: Float,          // mph
    val baseSpeed: Float,
    val hp: Int,
    val maxHp: Int,
    val lean: Float = 0f,
    val isCop: Boolean = false,
    val sirenPhase: Float = 0f,
    val hitFlash: Float = 0f,
    val telegraphTimer: Float = 0f,
    val attackCooldown: Float = 2.5f,
    val swingAnim: Float = 0f,
    val swingSide: Int = 0,    // -1 left, 1 right
    val wrecked: Boolean = false,
    val wreckTimer: Float = 0f,
    val wreckSpin: Float = 0f,
    val operatorIndex: Int = id % 5,
    val isBoss: Boolean = false,
    val branch: RouteBranch = RouteBranch.MAIN
)

@Immutable
data class TrafficCar(
    val id: Int,
    val x: Float,
    val z: Float,
    val speed: Float,          // mph (negative if oncoming)
    val oncoming: Boolean,
    val kind: TrafficKind,
    val color: Color,
    val nearMissed: Boolean = false,
    val branch: RouteBranch = RouteBranch.MAIN
)

@Immutable
data class RashSpark(
    val id: Long,
    val x: Float,              // screen-normalized 0..1
    val y: Float,              // screen-normalized 0..1
    val vx: Float,
    val vy: Float,
    val life: Float,
    val color: Color,
    val size: Float
)

@Immutable
data class RashPopup(
    val id: Long,
    val text: String,
    val subText: String = "",
    val color: Color,
    val age: Float = 0f
)

@Immutable
data class TrackRecord(
    val bestPlace: Int = 0,    // 0 = unfinished, 1..8
    val bestTimeSec: Float = 0f,
    val unlocked: Boolean = false
)

enum class RashSteerMode(
    val label: String,
    val subtitle: String
) {
    JOYSTICK("JOYSTICK", "Analog thumbstick"),
    BUTTONS("BUTTONS", "Left / Right pads"),
    TILT("TILT", "Phone gyro tilt")
}

enum class RashJoystickStyle(
    val label: String,
    val subtitle: String
) {
    FLOATING("FLOATING", "Anchors where thumb lands"),
    FIXED("ANCHORED", "Fixed base center")
}

enum class RashHandedness(
    val label: String,
    val subtitle: String
) {
    STANDARD("STANDARD", "Steer Left • Combat Right"),
    LEFT_HANDED("LEFTY", "Combat Left • Steer Right")
}

enum class RashControlPreset(
    val label: String,
    val subtitle: String
) {
    PRO_STICK("PRO STICK", "Floating analog + pull brake"),
    ARCADE_PADS("ARCADE PADS", "Dual pads + road drag"),
    GYRO_TILT("GYRO TILT", "Tilt handlebars + wide road"),
    LEFTY_PRO("LEFTY PRO", "Mirrored left-hand thumbstick")
}

@Immutable
data class RashControlConfig(
    val steerMode: RashSteerMode = RashSteerMode.JOYSTICK,
    val joystickStyle: RashJoystickStyle = RashJoystickStyle.FLOATING,
    val handedness: RashHandedness = RashHandedness.STANDARD,
    val steerSensitivity: Float = 1.0f,     // 0.60..1.65
    val steerDeadzone: Float = 0.08f,       // 0.00..0.22
    val controlScale: Float = 1.0f,         // 0.80..1.25
    val hudOpacity: Float = 0.90f,          // 0.45..1.00
    val roadDragEnabled: Boolean = true,
    val joystickBrakePull: Boolean = true,
    val invertTilt: Boolean = false,
    val tiltZeroOffsetDeg: Float = 0f,
    val steerYOffsetDp: Float = 0f,         // -24..20
    val actionYOffsetDp: Float = 0f         // -24..20
)

@Immutable
sealed interface RashOverlay {
    data object None : RashOverlay
    data object Paused : RashOverlay
    data object Settings : RashOverlay
    data object Controls : RashOverlay
    @Immutable
    data class RaceFinish(
        val trackIndex: Int,
        val trackName: String,
        val place: Int,
        val totalRacers: Int,
        val raceTimeSec: Float,
        val takedowns: Int,
        val nearMisses: Int,
        val prizeCash: Int,
        val combatCash: Int,
        val totalCashEarned: Int,
        val hasNextTrack: Boolean,
        val newBestTime: Boolean = false,
        val bossDefeated: Boolean = false,
        val dailyBountyBonus: Int = 0,
        val stats: RaceStatsBreakdown = RaceStatsBreakdown()
    ) : RashOverlay
    @Immutable
    data class RaceFail(
        val trackName: String,
        val reason: String,     // "WRECKED" or "BUSTED"
        val progressPct: Int,
        val takedowns: Int,
        val cashKept: Int,
        val stats: RaceStatsBreakdown = RaceStatsBreakdown()
    ) : RashOverlay
}

@Immutable
data class RashUiState(
    val screen: RashScreen = RashScreen.HOME,
    val selectedTrackIndex: Int = 0,
    val trackName: String = "Pacific Coast",
    val trackLength: Float = 4200f,
    val segments: List<TrackSegment> = emptyList(),
    val playerBikeId: Int = 0,
    val ownedBikeIds: Set<Int> = setOf(0),
    val selectedOperatorId: Int = 0,
    val ownedOperatorIds: Set<Int> = setOf(0),
    val equippedWeapon: RashWeapon = RashWeapon.FISTS,
    val ownedWeapons: Set<RashWeapon> = setOf(RashWeapon.FISTS),
    val engineLevel: Int = 0,  // 0..5
    val armorLevel: Int = 0,   // 0..5
    val nitroLevel: Int = 0,   // 0..5
    val cash: Int = 350,
    val totalTakedowns: Int = 0,
    val topSpeedEver: Int = 0,
    val trackRecords: Map<Int, TrackRecord> = emptyMap(),

    // Live Race Telemetry
    val playerX: Float = 0f,       // -1.45..1.45 (beyond +-1 is shoulder!)
    val playerZ: Float = 0f,       // meters
    val playerSpeed: Float = 0f,   // mph
    val playerLean: Float = 0f,    // -1..1
    val leanDeg: Float = 0f,       // real lean angle in degrees (-46..46)
    val playerY: Float = 0f,       // real vertical height above road in meters (jumps!)
    val playerVy: Float = 0f,      // m/s vertical velocity
    val pitch: Float = 0f,         // -1 brake dive .. +1 accel squat/wheelie
    val gear: Int = 1,             // 1..6 speed transmission
    val rpm: Float = 0.25f,        // 0..1 normalized engine RPM
    val shiftFlash: Float = 0f,    // brief redline upshift pulse
    val tireSlip: Float = 0f,      // 0..1 rear traction break / drift
    val drafting: Boolean = false, // in slipstream wake of car/rival
    val isScrapingRail: Boolean = false,
    val roadSlope: Float = 0f,     // real dy/dz hill grade
    val suspOffset: Float = 0f,    // spring-damper vertical suspension travel (m)
    val gripLoad: Float = 0f,      // combined traction circle load (0..1.3)
    val surfaceGrip: Float = 1f,   // asphalt/wet/bridge/gravel grip coefficient
    val dragForceG: Float = 0f,    // aerodynamic v^2 drag in Gs
    val inTunnel: Boolean = false,
    val onBridge: Boolean = false,
    val wobbleAmp: Float = 0f,     // tank-slapper / high-side wobble intensity
    val cameraView: RashCameraView = RashCameraView.CHASE,
    val showMap: Boolean = true,
    val playerHp: Int = 100,
    val playerMaxHp: Int = 100,
    val nitroFuel: Float = 1f,     // 0..1
    val isNitroActive: Boolean = false,
    val isBraking: Boolean = false,
    val offRoad: Boolean = false,
    val crashTimer: Float = 0f,
    val crashSpin: Float = 0f,
    val attackAnim: Float = 0f,    // 1..0
    val attackSide: Int = 1,       // -1 left, 1 right
    val attackIsKick: Boolean = false,
    val raceTimeSec: Float = 0f,
    val position: Int = 8,
    val totalRacers: Int = 8,
    val raceTakedowns: Int = 0,
    val raceNearMisses: Int = 0,
    val raceCashEarned: Int = 0,
    val copHeat: Float = 0f,       // 0..1
    val bustMeter: Float = 0f,     // 0..1
    val sirenActive: Boolean = false,
    val shakeAmp: Float = 0f,
    val flashAlpha: Float = 0f,
    val flashColor: Color = Color(0xFFFF8826),
    val hitSideFlash: Int = 0, // -1 left, 1 right
    val skyOffset: Float = 0f,
    val comboCount: Int = 0,
    val comboTimer: Float = 0f,
    val eventBanner: String? = null,
    val eventBannerSub: String? = null,
    val eventBannerColor: Color = Color(0xFFFFA726),

    val rivals: List<RivalRider> = emptyList(),
    val traffic: List<TrafficCar> = emptyList(),
    val hazards: List<RoadHazard> = emptyList(),
    val nitroPickups: List<NitroPickup> = emptyList(),
    val bulletTracers: List<BulletTracer> = emptyList(),
    val sparks: List<RashSpark> = emptyList(),
    val popups: List<RashPopup> = emptyList(),
    val closestLeftRival: RivalRider? = null,
    val closestRightRival: RivalRider? = null,
    val demoMode: Boolean = false,
    val activeCoincidence: CoincidenceEvent? = null,
    val oddsMultiplier: Float = 1.0f,
    val gunfireAlertTimer: Float = 0f,
    val muzzleFlashAlpha: Float = 0f,
    val muzzleFlashX: Float = 0.5f,
    val muzzleFlashY: Float = 0.5f,

    val overlay: RashOverlay = RashOverlay.None,
    val soundEnabled: Boolean = true,
    val engineEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val sfxVolume: Float = 0.85f,
    val engineVolume: Float = 0.80f,
    val musicVolume: Float = 0.72f,
    val nowPlayingTrack: String = "Apex Garage Groove",
    val nowPlayingGenre: String = "GARAGE GROOVE",
    val hapticIntensity: Float = 0.85f,
    val calmMode: Boolean = false,
    val graphicsQuality: RashGraphicsQuality = RashGraphicsQuality.AUTO,
    val difficulty: RashDifficulty = RashDifficulty.STREET,
    val driftCharge: Float = 0f,
    val winStreak: Int = 0,
    val dailyBountyTitle: String = "3 TAKEDOWNS",
    val dailyBountyProgress: Int = 0,
    val dailyBountyTarget: Int = 3,
    val dailyBountyReward: Int = 450,
    val dailyBountyDone: Boolean = false,
    val pbTimeSec: Float = 0f,
    val pbDeltaSec: Float? = null,
    val isBossRace: Boolean = false,
    val bossName: String? = null,
    val countdownTimer: Float = 0f,
    val threatLeft: Float = 0f,
    val threatRight: Float = 0f,
    val upcomingHazardLabel: String? = null,
    val upcomingHazardDistM: Int = 0,
    val upcomingHazardColor: Color = Color(0xFFFFB74D),
    val lightningFlash: Float = 0f,
    val waterSplashTimer: Float = 0f,
    val heatStars: Int = 0,
    val speedTrapsHit: Int = 0,
    val slowMoTimer: Float = 0f,
    val invulnTimer: Float = 0f,
    val steerButtonDir: Float = 0f,
    val sharpCurveAhead: Float = 0f,
    val chopperSearchX: Float = 0f,
    val radioCallout: String? = null,
    val gapToNextM: Int = 0,
    val killFeed: List<String> = emptyList(),
    // Multi-path branching route state
    val forks: List<RouteForkZone> = emptyList(),
    val activeBranch: RouteBranch = RouteBranch.MAIN,
    val activeForkIndex: Int = -1,
    val upcomingFork: RouteForkZone? = null,
    val aimedBranch: RouteBranch = RouteBranch.RIGHT,
    val shortcutsTaken: Int = 0,
    // Mobile Control Customization & Analog Joystick / Tilt Telemetry
    val controlConfig: RashControlConfig = RashControlConfig(),
    val joystickDeflectionX: Float = 0f,
    val joystickDeflectionY: Float = 0f,
    val liveTiltDeg: Float = 0f,
    // Storyline, Rider Profile & License / Illegal Race Economy
    val riderProfile: RashRiderProfile = RashRiderProfile(),
    val isIllegalRace: Boolean = false,
    val entryFeePaid: Int = 0,
    val entryErrorMessage: String? = null
) {
    val progress: Float
        get() = (playerZ / trackLength.coerceAtLeast(1f)).coerceIn(0f, 1f)

    val canStrikeLeft: Boolean
        get() = closestLeftRival != null

    val canStrikeRight: Boolean
        get() = closestRightRival != null
}
