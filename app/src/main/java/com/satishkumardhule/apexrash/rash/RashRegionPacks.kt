package com.satishkumardhule.apexrash.rash

import androidx.compose.ui.graphics.Color

enum class RegionPackId {
    INDIA, USA_METRO, USA_WILD, EUROPE_FAST, EUROPE_ALPINE_COAST,
    EAST_ASIA, S_AMERICA, AFRICA, MID_EAST, SE_ASIA, OCEANIA
}

enum class GantrySignStyle { INTERSTATE, US_ROUTE, NHAI, AUTOBAHN, UK_A, SHUTO, SALIK, AU_SHIELD, MERCOSUR, SE_ASIA_TOLL, GENERIC }
enum class BarrierStyle { JERSEY, GUARDRAIL, STONE_WALL, DESERT_BERM, TROPICAL_RAIL, SNOW_POLE }
enum class ChevronStyle { US, EU, INDIA, ASIA, AU }
enum class FloraStyle { PALM, PINE, CACTUS, ACACIA, EUCALYPTUS, BAMBOO, OLIVE_CYPRESS, SALTBUSH, KARST, BASALT, NONE }

/** Keeps pack flora identities intact from regional data through roadside prop rendering. */
fun FloraStyle.toPropKind(): RashPropKind = when (this) {
    FloraStyle.PALM -> RashPropKind.PALM
    FloraStyle.PINE -> RashPropKind.PINE
    FloraStyle.CACTUS -> RashPropKind.CACTUS
    FloraStyle.ACACIA -> RashPropKind.ACACIA
    FloraStyle.EUCALYPTUS -> RashPropKind.EUCALYPTUS
    FloraStyle.BAMBOO -> RashPropKind.BAMBOO
    FloraStyle.OLIVE_CYPRESS -> RashPropKind.OLIVE_CYPRESS
    FloraStyle.SALTBUSH -> RashPropKind.SALTBUSH
    FloraStyle.KARST -> RashPropKind.KARST
    FloraStyle.BASALT -> RashPropKind.BASALT
    FloraStyle.NONE -> RashPropKind.NONE
}

data class RegionVisualPack(
    val id: RegionPackId,
    val gantryStyle: GantrySignStyle,
    val barrierStyle: BarrierStyle,
    val chevronStyle: ChevronStyle,
    val floraLeft: FloraStyle,
    val floraRight: FloraStyle,
    val allowRedTrafficSignals: Boolean,
    val allowIndianAssets: Boolean,
    val allowFrostDendrites: Boolean,
    val wildlifeKinds: List<RoadHazardKind>,
    val policeVehicleStyle: TrafficKind = TrafficKind.POLICE,
    val routeCodePrefix: String,
    val enforcementAgency: String,
    val bustedThemeId: String
)

object RashRegionPacks {
    private val INDIA_PACK = RegionVisualPack(
        id = RegionPackId.INDIA,
        gantryStyle = GantrySignStyle.NHAI,
        barrierStyle = BarrierStyle.STONE_WALL,
        chevronStyle = ChevronStyle.INDIA,
        floraLeft = FloraStyle.PALM,
        floraRight = FloraStyle.ACACIA,
        allowRedTrafficSignals = true,
        allowIndianAssets = true,
        allowFrostDendrites = false,
        wildlifeKinds = listOf(RoadHazardKind.CATTLE, RoadHazardKind.DOG_PACK, RoadHazardKind.PEDESTRIAN),
        routeCodePrefix = "NH",
        enforcementAgency = "Traffic Police",
        bustedThemeId = "india_police"
    )

    fun forTrack(track: RashTrack): RegionVisualPack {
        val w = track.worldRegion.uppercase()
        val n = track.name.uppercase()
        return when {
            w == "INDIA" -> INDIA_PACK.copy(
                allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                floraLeft = if (track.biome.weather == RashWeather.SNOW) FloraStyle.PINE else FloraStyle.PALM,
                floraRight = if (track.biome.weather == RashWeather.SNOW) FloraStyle.PINE else FloraStyle.ACACIA
            )
            w == "USA" && (track.isUrban || n.contains("MIAMI") || n.contains("MANHATTAN") || n.contains("GOLDEN")) -> RegionVisualPack(
                RegionPackId.USA_METRO, GantrySignStyle.INTERSTATE, BarrierStyle.JERSEY, ChevronStyle.US, FloraStyle.PALM, FloraStyle.NONE,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "I", enforcementAgency = "State Patrol", bustedThemeId = "us_patrol"
            )
            w == "USA" -> RegionVisualPack(
                RegionPackId.USA_WILD, GantrySignStyle.US_ROUTE, BarrierStyle.GUARDRAIL, ChevronStyle.US, FloraStyle.CACTUS, FloraStyle.PINE,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "US", enforcementAgency = "Highway Patrol", bustedThemeId = "us_patrol"
            )
            w == "EUROPE" && (n.contains("AUTOBAHN") || n.contains("PARIS") || n.contains("AMALFI")) -> RegionVisualPack(
                RegionPackId.EUROPE_FAST, GantrySignStyle.AUTOBAHN, BarrierStyle.GUARDRAIL, ChevronStyle.EU, FloraStyle.OLIVE_CYPRESS, FloraStyle.PINE,
                allowRedTrafficSignals = !n.contains("AUTOBAHN"), allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "A", enforcementAgency = "Polizei", bustedThemeId = "eu_police"
            )
            w == "EUROPE" -> RegionVisualPack(
                RegionPackId.EUROPE_ALPINE_COAST, GantrySignStyle.UK_A, BarrierStyle.GUARDRAIL, ChevronStyle.EU, FloraStyle.PINE, FloraStyle.OLIVE_CYPRESS,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "E", enforcementAgency = "Polizia", bustedThemeId = "eu_police"
            )
            w == "ASIA" && track.country in setOf("JAPAN","S. KOREA","CHINA","TAIWAN") -> RegionVisualPack(
                RegionPackId.EAST_ASIA, GantrySignStyle.SHUTO, BarrierStyle.GUARDRAIL, ChevronStyle.ASIA, FloraStyle.BAMBOO, FloraStyle.PINE,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "C", enforcementAgency = "Highway Police", bustedThemeId = "asia_police"
            )
            w == "ASIA" -> RegionVisualPack(
                RegionPackId.SE_ASIA, GantrySignStyle.SE_ASIA_TOLL, BarrierStyle.TROPICAL_RAIL, ChevronStyle.ASIA, FloraStyle.PALM, FloraStyle.BAMBOO,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = false,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "AH", enforcementAgency = "Traffic Police", bustedThemeId = "asia_police"
            )
            w == "S.AMER" -> RegionVisualPack(
                RegionPackId.S_AMERICA, GantrySignStyle.MERCOSUR, BarrierStyle.GUARDRAIL, ChevronStyle.US, FloraStyle.PALM, FloraStyle.KARST,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "BR", enforcementAgency = "Policia", bustedThemeId = "latam_police"
            )
            w == "AFRICA" && track.country in setOf("UAE","MOROCCO") -> RegionVisualPack(
                RegionPackId.MID_EAST, GantrySignStyle.SALIK, BarrierStyle.DESERT_BERM, ChevronStyle.EU, FloraStyle.PALM, FloraStyle.NONE,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = false,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "E", enforcementAgency = "Traffic Police", bustedThemeId = "mideast_police"
            )
            w == "AFRICA" -> RegionVisualPack(
                RegionPackId.AFRICA, GantrySignStyle.GENERIC, BarrierStyle.DESERT_BERM, ChevronStyle.EU, FloraStyle.ACACIA, FloraStyle.BASALT,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = false,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "N", enforcementAgency = "Traffic Police", bustedThemeId = "africa_police"
            )
            w == "OCEANIA" -> RegionVisualPack(
                RegionPackId.OCEANIA, GantrySignStyle.AU_SHIELD, BarrierStyle.GUARDRAIL, ChevronStyle.AU, FloraStyle.EUCALYPTUS, FloraStyle.SALTBUSH,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "M", enforcementAgency = "Highway Patrol", bustedThemeId = "au_police"
            )
            else -> RegionVisualPack(
                RegionPackId.USA_METRO, GantrySignStyle.GENERIC, BarrierStyle.GUARDRAIL, ChevronStyle.US, FloraStyle.PINE, FloraStyle.NONE,
                allowRedTrafficSignals = true, allowIndianAssets = false, allowFrostDendrites = track.biome.weather == RashWeather.SNOW,
                wildlifeKinds = listOf(RoadHazardKind.PEDESTRIAN), routeCodePrefix = "R", enforcementAgency = "Police", bustedThemeId = "generic_police"
            )
        }
    }
}
