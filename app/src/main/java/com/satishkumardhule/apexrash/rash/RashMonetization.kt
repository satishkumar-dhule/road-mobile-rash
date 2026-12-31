package com.satishkumardhule.apexrash.rash

/**
 * Dual-currency monetization, LiveOps seasonal progression, cosmetic catalog,
 * ranked league ladder, daily contracts, and decoupled store/billing ports.
 *
 * Designed with clean zero-network domain ports so Google Play Billing / Rewarded
 * mediation adapters can bind in distribution flavors without adding manifest permissions
 * or third-party analytics SDKs to core gameplay or CI verification builds.
 */
enum class RankedLeague(
    val title: String,
    val minRating: Int,
    val accentHex: Long,
    val weeklyTokenBonus: Int
) {
    ROOKIE("ROOKIE", 0, 0xFF9AA4B2, 2),
    STREET("STREET", 600, 0xFF49C6FF, 4),
    PRO("PRO", 1400, 0xFF34D399, 7),
    ELITE("ELITE", 2600, 0xFFFF9E2C, 12),
    APEX_LEGEND("APEX LEGEND", 4200, 0xFFFF3D68, 20)
}

enum class PaintFinishType(val label: String, val metallicBoost: Float, val sheenBoost: Float) {
    STOCK("FACTORY", 0.15f, 0.20f),
    METALLIC("METALLIC", 0.45f, 0.42f),
    MATTE_STEALTH("MATTE", 0.05f, 0.08f),
    CHROME_PRISM("CHROME", 0.85f, 0.78f),
    IRIDESCENT("PRISM", 0.70f, 0.68f)
}

data class VehiclePaintSpec(
    val id: String,
    val name: String,
    val colorLong: Long,
    val finishType: PaintFinishType,
    val priceCash: Int = 0,
    val priceTokens: Int = 0,
    val unlockPassTier: Int = 0,
    val isVipExclusive: Boolean = false,
    val subtitle: String = ""
)

data class UnderglowSpec(
    val id: String,
    val name: String,
    val colorLong: Long,
    val intensity: Float,
    val priceCash: Int = 0,
    val priceTokens: Int = 0,
    val isVipExclusive: Boolean = false
)

data class NitroFlameSpec(
    val id: String,
    val name: String,
    val coreColorLong: Long,
    val outerColorLong: Long,
    val priceCash: Int = 0,
    val priceTokens: Int = 0
)

enum class ContractKind(
    val title: String,
    val description: String,
    val target: Int,
    val rewardCash: Int,
    val rewardTokens: Int,
    val rewardPassXp: Int
) {
    BAIT_TRAP(
        title = "SIGNAL BAITER",
        description = "Bait lane blockers out of your lane with turn signals",
        target = 6,
        rewardCash = 900,
        rewardTokens = 3,
        rewardPassXp = 120
    ),
    CLEAN_MERGE(
        title = "APEX DRIVER",
        description = "Execute clean signaled lane merges in traffic",
        target = 10,
        rewardCash = 850,
        rewardTokens = 3,
        rewardPassXp = 110
    ),
    NEAR_MISS(
        title = "RAZOR EDGE",
        description = "Thread close near-misses past highway traffic",
        target = 14,
        rewardCash = 1000,
        rewardTokens = 4,
        rewardPassXp = 130
    ),
    TAKEDOWNS(
        title = "HEAVY METAL",
        description = "Side-ram or smash rival racers & road interceptors",
        target = 4,
        rewardCash = 1250,
        rewardTokens = 5,
        rewardPassXp = 150
    ),
    RACE_WINS(
        title = "PODIUM HUNTER",
        description = "Score Top-2 finishes on any circuit",
        target = 2,
        rewardCash = 1500,
        rewardTokens = 6,
        rewardPassXp = 170
    ),
    POLICE_EVADE(
        title = "GHOST PROTOCOL",
        description = "Evade active Police Interceptor pursuits",
        target = 2,
        rewardCash = 1150,
        rewardTokens = 4,
        rewardPassXp = 140
    )
}

data class MissionContract(
    val kind: ContractKind,
    val progress: Int = 0,
    val claimed: Boolean = false
) {
    val isComplete: Boolean get() = progress >= kind.target
    val isClaimable: Boolean get() = isComplete && !claimed
}

enum class RoadPassRewardKind {
    CASH,
    TOKENS,
    PAINT,
    UNDERGLOW,
    NITRO_FLAME
}

data class RoadPassTier(
    val tier: Int,
    val xpRequired: Int,
    val freeKind: RoadPassRewardKind,
    val freeAmount: Int,
    val freeItemId: String = "",
    val freeLabel: String,
    val vipKind: RoadPassRewardKind,
    val vipAmount: Int,
    val vipItemId: String = "",
    val vipLabel: String
)

data class DailyCalendarReward(
    val dayIndex: Int, // 0..6 for Day 1..Day 7
    val label: String,
    val rewardCash: Int,
    val rewardTokens: Int,
    val rewardPassXp: Int,
    val highlight: Boolean = false
)

enum class StoreProductKind {
    STARTER_BUNDLE,
    VIP_PRO_PASS,
    ROAD_PASS_ELITE,
    TOKEN_PACK
}

data class StoreProduct(
    val id: String,
    val skuId: String,
    val kind: StoreProductKind,
    val title: String,
    val badge: String,
    val priceDisplay: String,
    val description: String,
    val tokensGrant: Int = 0,
    val cashGrant: Int = 0,
    val grantsVip: Boolean = false,
    val grantsRoadPassVip: Boolean = false,
    val bonusPaintId: String? = null,
    val bonusUnderglowId: String? = null,
    val isOneTime: Boolean = false,
    val isBestValue: Boolean = false
)

enum class RewardedPlacement {
    DAILY_SUPPLY_DROP,
    POST_RACE_DOUBLE_CASH,
    SECOND_CHANCE_REPAIR
}

data class PurchaseReceipt(
    val success: Boolean,
    val productId: String,
    val transactionId: String,
    val message: String
)

interface BillingPort {
    fun purchase(product: StoreProduct): PurchaseReceipt
}

interface RewardedOfferPort {
    fun canClaim(placement: RewardedPlacement): Boolean
    fun grantOffer(placement: RewardedPlacement): Boolean
}

/**
 * Local in-app fulfillment adapter preserving clean commercial boundaries
 * without embedding network SDKs or external permissions.
 */
object LocalStorefrontBillingPort : BillingPort {
    private var seq = 1000
    override fun purchase(product: StoreProduct): PurchaseReceipt {
        seq += 1
        return PurchaseReceipt(
            success = true,
            productId = product.id,
            transactionId = "LOCAL-APEX-${seq}",
            message = "${product.title} ACTIVATED"
        )
    }
}

object LocalRewardedOfferPort : RewardedOfferPort {
    override fun canClaim(placement: RewardedPlacement): Boolean = true
    override fun grantOffer(placement: RewardedPlacement): Boolean = true
}

data class DailyFeaturedSpec(
    val trackIndex: Int,
    val eventTitle: String,
    val modifierTag: String,
    val bonusTokens: Int,
    val bonusCash: Int,
    val parTimeSec: Float
)

object RashMonetizationCatalog {

    const val SEASON_TITLE = "SEASON 1 // SIGNAL FURY"
    const val REPAIR_CONTINUE_TOKENS = 4
    const val TOTAL_TRACKS_MAX_STARS = 56 * 3

    val paints: List<VehiclePaintSpec> = listOf(
        VehiclePaintSpec(
            id = "stock",
            name = "FACTORY SPEC",
            colorLong = 0xFFFFFFFF,
            finishType = PaintFinishType.STOCK,
            subtitle = "OEM signature vehicle finish"
        ),
        VehiclePaintSpec(
            id = "obsidian",
            name = "OBSIDIAN MATTE",
            colorLong = 0xFF1F242D,
            finishType = PaintFinishType.MATTE_STEALTH,
            priceCash = 1400,
            subtitle = "Stealth radar-absorbing satin"
        ),
        VehiclePaintSpec(
            id = "crimson_velvet",
            name = "CRIMSON METALLIC",
            colorLong = 0xFFD92638,
            finishType = PaintFinishType.METALLIC,
            priceCash = 2200,
            subtitle = "Deep ruby flake lacquer"
        ),
        VehiclePaintSpec(
            id = "cobalt_strike",
            name = "COBALT STRIKE",
            colorLong = 0xFF1E75F0,
            finishType = PaintFinishType.METALLIC,
            priceCash = 2500,
            subtitle = "Electric sapphire clearcoat"
        ),
        VehiclePaintSpec(
            id = "emerald_venom",
            name = "VIPER EMERALD",
            colorLong = 0xFF12A872,
            finishType = PaintFinishType.METALLIC,
            priceTokens = 10,
            subtitle = "Track-day emerald metallic"
        ),
        VehiclePaintSpec(
            id = "solar_gold",
            name = "SOLAR CHROME",
            colorLong = 0xFFF5B727,
            finishType = PaintFinishType.CHROME_PRISM,
            priceTokens = 22,
            subtitle = "Mirror-plated 24K championship foil"
        ),
        VehiclePaintSpec(
            id = "vapor_violet",
            name = "CYBER PRISM",
            colorLong = 0xFF9C4DFF,
            finishType = PaintFinishType.IRIDESCENT,
            priceTokens = 28,
            subtitle = "Midnight ultraviolet shift coat"
        ),
        VehiclePaintSpec(
            id = "titanium_ice",
            name = "TITANIUM FROST",
            colorLong = 0xFFDCE6F2,
            finishType = PaintFinishType.CHROME_PRISM,
            priceTokens = 32,
            subtitle = "Liquid mercury aerospace alloy"
        ),
        VehiclePaintSpec(
            id = "apex_bloodline",
            name = "APEX VIP CARBON",
            colorLong = 0xFFFF2F55,
            finishType = PaintFinishType.IRIDESCENT,
            priceTokens = 45,
            unlockPassTier = 10,
            isVipExclusive = true,
            subtitle = "Forged carbon crimson VIP edition"
        )
    )

    val underglows: List<UnderglowSpec> = listOf(
        UnderglowSpec("none", "STOCK / OFF", 0x00000000, 0f),
        UnderglowSpec("cyan_pulse", "CYAN GRID", 0xFF00E5FF, 0.85f, priceCash = 1800),
        UnderglowSpec("amber_burn", "SOLAR AMBER", 0xFFFF9800, 0.88f, priceCash = 2200),
        UnderglowSpec("neon_magenta", "SYNTH MAGENTA", 0xFFFF2E93, 0.95f, priceTokens = 12),
        UnderglowSpec("toxic_lime", "ACID VOLT", 0xFF76FF03, 0.95f, priceTokens = 16),
        UnderglowSpec("royal_gold", "CROWN GOLD", 0xFFFFD54F, 1.05f, priceTokens = 25, isVipExclusive = true)
    )

    val nitroFlames: List<NitroFlameSpec> = listOf(
        NitroFlameSpec("cyan_plasma", "CRYSTAL N2O", 0xFFB8F6FF, 0xFF1F9EFF),
        NitroFlameSpec("solar_inferno", "SOLAR INFERNO", 0xFFFFF1A8, 0xFFFF5722, priceCash = 1600),
        NitroFlameSpec("hyper_violet", "PLASMA VIOLET", 0xFFE8BAFF, 0xFFA229FF, priceTokens = 12),
        NitroFlameSpec("emerald_ion", "ION EMERALD", 0xFFC4FFD9, 0xFF00E676, priceTokens = 15),
        NitroFlameSpec("gold_afterburner", "CHAMPION FLARE", 0xFFFFFFFF, 0xFFFFC107, priceTokens = 22)
    )

    val roadPassTiers: List<RoadPassTier> by lazy {
        val list = ArrayList<RoadPassTier>(20)
        for (t in 1..20) {
            val xpReq = t * 140
            val freeTriple = when (t) {
                3 -> Triple(RoadPassRewardKind.TOKENS, 4, "")
                5 -> Triple(RoadPassRewardKind.PAINT, 0, "obsidian")
                7 -> Triple(RoadPassRewardKind.TOKENS, 6, "")
                10 -> Triple(RoadPassRewardKind.UNDERGLOW, 0, "cyan_pulse")
                14 -> Triple(RoadPassRewardKind.TOKENS, 10, "")
                16 -> Triple(RoadPassRewardKind.NITRO_FLAME, 0, "solar_inferno")
                20 -> Triple(RoadPassRewardKind.TOKENS, 18, "")
                else -> Triple(RoadPassRewardKind.CASH, 450 + t * 110, "")
            }
            val freeLabel = when (freeTriple.first) {
                RoadPassRewardKind.CASH -> "\$${freeTriple.second}"
                RoadPassRewardKind.TOKENS -> "${freeTriple.second} CROWNS"
                RoadPassRewardKind.PAINT -> "OBSIDIAN PAINT"
                RoadPassRewardKind.UNDERGLOW -> "CYAN UNDERGLOW"
                RoadPassRewardKind.NITRO_FLAME -> "SOLAR FLAME"
            }

            val vipTriple = when (t) {
                1 -> Triple(RoadPassRewardKind.TOKENS, 8, "")
                2 -> Triple(RoadPassRewardKind.UNDERGLOW, 0, "amber_burn")
                4 -> Triple(RoadPassRewardKind.NITRO_FLAME, 0, "hyper_violet")
                6 -> Triple(RoadPassRewardKind.TOKENS, 12, "")
                8 -> Triple(RoadPassRewardKind.PAINT, 0, "emerald_venom")
                10 -> Triple(RoadPassRewardKind.PAINT, 0, "apex_bloodline")
                12 -> Triple(RoadPassRewardKind.TOKENS, 16, "")
                15 -> Triple(RoadPassRewardKind.UNDERGLOW, 0, "royal_gold")
                18 -> Triple(RoadPassRewardKind.NITRO_FLAME, 0, "gold_afterburner")
                20 -> Triple(RoadPassRewardKind.TOKENS, 40, "")
                else -> Triple(RoadPassRewardKind.CASH, 900 + t * 220, "")
            }
            val vipLabel = when (vipTriple.first) {
                RoadPassRewardKind.CASH -> "\$${vipTriple.second}"
                RoadPassRewardKind.TOKENS -> "${vipTriple.second} CROWNS"
                RoadPassRewardKind.PAINT -> if (vipTriple.third == "apex_bloodline") "APEX VIP CARBON" else "VIPER EMERALD"
                RoadPassRewardKind.UNDERGLOW -> if (vipTriple.third == "royal_gold") "CROWN GOLD GLOW" else "AMBER GLOW"
                RoadPassRewardKind.NITRO_FLAME -> if (vipTriple.third == "gold_afterburner") "CHAMPION FLARE" else "PLASMA VIOLET"
            }

            list.add(
                RoadPassTier(
                    tier = t,
                    xpRequired = xpReq,
                    freeKind = freeTriple.first,
                    freeAmount = freeTriple.second,
                    freeItemId = freeTriple.third,
                    freeLabel = freeLabel,
                    vipKind = vipTriple.first,
                    vipAmount = vipTriple.second,
                    vipItemId = vipTriple.third,
                    vipLabel = vipLabel
                )
            )
        }
        list
    }

    val dailyCalendar: List<DailyCalendarReward> = listOf(
        DailyCalendarReward(0, "\$750 CASH", rewardCash = 750, rewardTokens = 0, rewardPassXp = 60),
        DailyCalendarReward(1, "5 CROWNS", rewardCash = 300, rewardTokens = 5, rewardPassXp = 80),
        DailyCalendarReward(2, "\$1,600 CASH", rewardCash = 1600, rewardTokens = 2, rewardPassXp = 100),
        DailyCalendarReward(3, "8 CROWNS", rewardCash = 500, rewardTokens = 8, rewardPassXp = 120),
        DailyCalendarReward(4, "\$2,800 CASH", rewardCash = 2800, rewardTokens = 4, rewardPassXp = 140),
        DailyCalendarReward(5, "12 CROWNS", rewardCash = 800, rewardTokens = 12, rewardPassXp = 160),
        DailyCalendarReward(6, "APEX SUPPLY CRATE", rewardCash = 5000, rewardTokens = 25, rewardPassXp = 300, highlight = true)
    )

    val storeProducts: List<StoreProduct> = listOf(
        StoreProduct(
            id = "starter_ace",
            skuId = "apex.bundle.starter_ace",
            kind = StoreProductKind.STARTER_BUNDLE,
            title = "STARTER ACE BUNDLE",
            badge = "400% VALUE",
            priceDisplay = "\$2.99",
            description = "65 Crowns + \$4,500 Cash + Solar Chrome Paint",
            tokensGrant = 65,
            cashGrant = 4500,
            bonusPaintId = "solar_gold",
            isOneTime = true,
            isBestValue = true
        ),
        StoreProduct(
            id = "road_pass_elite",
            skuId = "apex.pass.season1_elite",
            kind = StoreProductKind.ROAD_PASS_ELITE,
            title = "ROAD PASS ELITE",
            badge = "POPULAR",
            priceDisplay = "\$4.99",
            description = "Unlocks all 20 VIP Tiers + +25% Pass XP + 15 Crowns",
            tokensGrant = 15,
            cashGrant = 1500,
            grantsRoadPassVip = true
        ),
        StoreProduct(
            id = "vip_pro",
            skuId = "apex.sub.vip_pro",
            kind = StoreProductKind.VIP_PRO_PASS,
            title = "VIP PRO CLUB",
            badge = "ALL ACCESS",
            priceDisplay = "\$7.99",
            description = "+35% Race Cash, Free Daily Emergency Repair, 2x Crates & Apex VIP Carbon",
            tokensGrant = 35,
            cashGrant = 3500,
            grantsVip = true,
            grantsRoadPassVip = true,
            bonusPaintId = "apex_bloodline",
            bonusUnderglowId = "royal_gold"
        ),
        StoreProduct(
            id = "tokens_handful",
            skuId = "apex.crowns.30",
            kind = StoreProductKind.TOKEN_PACK,
            title = "HANDFUL OF CROWNS",
            badge = "PACK",
            priceDisplay = "\$1.99",
            description = "30 Apex Crowns for paints, revives & upgrades",
            tokensGrant = 30
        ),
        StoreProduct(
            id = "tokens_stash",
            skuId = "apex.crowns.95",
            kind = StoreProductKind.TOKEN_PACK,
            title = "RACER'S STASH",
            badge = "+25% BONUS",
            priceDisplay = "\$4.99",
            description = "95 Apex Crowns + \$1,000 Garage Cash",
            tokensGrant = 95,
            cashGrant = 1000
        ),
        StoreProduct(
            id = "tokens_vault",
            skuId = "apex.crowns.360",
            kind = StoreProductKind.TOKEN_PACK,
            title = "APEX TITAN VAULT",
            badge = "BEST VALUE",
            priceDisplay = "\$14.99",
            description = "360 Crowns + \$15,000 Cash + Cyber Prism Paint",
            tokensGrant = 360,
            cashGrant = 15000,
            bonusPaintId = "vapor_violet",
            isBestValue = true
        )
    )

    fun paintById(id: String): VehiclePaintSpec =
        paints.firstOrNull { it.id == id } ?: paints.first()

    fun underglowById(id: String): UnderglowSpec =
        underglows.firstOrNull { it.id == id } ?: underglows.first()

    fun nitroFlameById(id: String): NitroFlameSpec =
        nitroFlames.firstOrNull { it.id == id } ?: nitroFlames.first()

    fun leagueForRating(rp: Int): RankedLeague =
        RankedLeague.entries.lastOrNull { rp >= it.minRating } ?: RankedLeague.ROOKIE

    fun nextLeagueProgress(rp: Int): Float {
        val current = leagueForRating(rp)
        val entries = RankedLeague.entries
        val idx = entries.indexOf(current)
        if (idx >= entries.lastIndex) return 1f
        val next = entries[idx + 1]
        val span = (next.minRating - current.minRating).coerceAtLeast(1)
        return ((rp - current.minRating).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    fun currentPassTier(xp: Int): Int =
        roadPassTiers.count { xp >= it.xpRequired }

    fun passProgressInCurrentTier(xp: Int): Float {
        val tier = currentPassTier(xp)
        if (tier >= roadPassTiers.size) return 1f
        val prevXp = if (tier <= 0) 0 else roadPassTiers[tier - 1].xpRequired
        val nextXp = roadPassTiers[tier].xpRequired
        return ((xp - prevXp).toFloat() / (nextXp - prevXp).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    fun computeTrackStars(place: Int, crashCount: Int, cleanMerges: Int): Int = when {
        place <= 0 || place > 3 -> 0
        place == 1 && (crashCount <= 1 || cleanMerges >= 4) -> 3
        place == 1 -> 2
        else -> 1
    }

    fun dailyContractsForDay(epochDay: Long): List<MissionContract> {
        val all = ContractKind.entries
        val start = ((epochDay % all.size) + all.size).toInt() % all.size
        return List(3) { offset ->
            MissionContract(kind = all[(start + offset * 2) % all.size], progress = 0, claimed = false)
        }
    }

    fun dailyFeaturedForDay(epochDay: Long, tracks: List<RashTrack>): DailyFeaturedSpec {
        if (tracks.isEmpty()) {
            return DailyFeaturedSpec(0, "DAILY BOUNTY SPRINT", "APEX HEAT", 8, 1200, 92f)
        }
        val idx = (((epochDay * 7L + 3L) % tracks.size) + tracks.size).toInt() % tracks.size
        val track = tracks[idx]
        val modifiers = listOf(
            "SIGNAL SURGE // +35% N2O GAIN",
            "HIGH-STAKES HEAT // 2x POLICE BOUNTY",
            "APEX SHOWDOWN // DOUBLE PASS XP",
            "MONSOON RUSH // PRECISION MERGES"
        )
        val mod = modifiers[(epochDay % modifiers.size).toInt().let { if (it < 0) -it else it }]
        val bonusTokens = 8 + track.difficultyTier * 2
        val bonusCash = 1200 + track.difficultyTier * 400
        return DailyFeaturedSpec(
            trackIndex = idx,
            eventTitle = "DAILY BOUNTY: ${track.name}",
            modifierTag = mod,
            bonusTokens = bonusTokens,
            bonusCash = bonusCash,
            parTimeSec = 78f + track.difficultyTier * 8f
        )
    }

    /** Utility converting ARGB Long color to normalized RGB float triplet for OpenGL ES. */
    fun argbToRgbFloats(colorLong: Long): FloatArray {
        val r = ((colorLong ushr 16) and 0xFF) / 255f
        val g = ((colorLong ushr 8) and 0xFF) / 255f
        val b = (colorLong and 0xFF) / 255f
        return floatArrayOf(r, g, b)
    }
}
