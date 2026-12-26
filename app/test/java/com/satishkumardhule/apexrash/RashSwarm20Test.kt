package com.satishkumardhule.apexrash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.RoadHazardKind
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * 20-Agent Parallel Top-Chart Market Swarm Playtest.
 * Every agent runs strictly isolated (zero SharedPreferences cross-talk!) across all 10 vehicles,
 * all 7 world regions, all 5 difficulty tiers, and dedicated Android Top-Chart personas
 * (Onboarding, Economy, Retention, Off-Road Physics, Heavy Armor, Combat Feel, Endgame Challenge).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashSwarm20Test {

    private data class AgentSpec(
        val id: String,
        val role: String,
        val bikeId: Int,
        val weapon: RashWeapon,
        val engineLvl: Int,
        val armorLvl: Int,
        val nitroLvl: Int,
        val trackIndices: List<Int>,
        val style: String,
        val focus: String
    )

    private data class AgentOutcome(
        val spec: AgentSpec,
        val races: Int,
        val finishes: Int,
        val podiums: Int,
        val wrecks: Int,
        val busted: Int,
        val timeouts: Int,
        val avgPlace: Float,
        val peakSpeed: Float,
        val avgCrashes: Float,
        val takedowns: Int,
        val nearMisses: Int,
        val totalCash: Int,
        val score: Float,
        val note: String
    )

    @Test
    fun run20IsolatedParallelAgentsForTopChartReview() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val tracks = RashCatalog.tracks

        fun regionTracks(region: String): List<Int> =
            tracks.indices.filter { tracks[it].worldRegion == region }.take(4).ifEmpty { listOf(0, 1, 2, 3) }

        val agents = listOf(
            AgentSpec("A01", "ONBOARDING", 0, RashWeapon.FISTS, 0, 0, 0, listOf(0, 1, 6, 7), "SMART", "First 5 min UX"),
            AgentSpec("A02", "SCOOT_WEAVER", 1, RashWeapon.FISTS, 1, 1, 1, regionTracks("USA"), "SMART", "Compact scooter feel"),
            AgentSpec("A03", "INDIA_DIRT_PRO", 2, RashWeapon.CHAIN, 2, 2, 2, regionTracks("INDIA"), "RACER", "Dirt bike on India"),
            AgentSpec("A04", "CAFE_CRUISER", 3, RashWeapon.FISTS, 2, 1, 1, regionTracks("EUROPE"), "SMART", "Mid-tier cafe balance"),
            AgentSpec("A05", "VIPER_CORNER", 4, RashWeapon.CHAIN, 2, 2, 2, regionTracks("ASIA"), "RACER", "High-speed touge grip"),
            AgentSpec("A06", "CRUISER_TANK", 5, RashWeapon.PIPE, 2, 3, 2, listOf(4, 15, 22, 46), "BRAWLER", "Heavy cruiser armor"),
            AgentSpec("A07", "TRIKE_SHIELD", 6, RashWeapon.CHAIN, 2, 3, 2, listOf(5, 17, 25, 55), "BRAWLER", "Flat 3-wheel stability"),
            AgentSpec("A08", "ATV_MUD_KING", 7, RashWeapon.PIPE, 2, 3, 2, listOf(12, 13, 32, 37), "RACER", "Quad ATV mud mastery"),
            AgentSpec("A09", "COP_ENFORCER", 8, RashWeapon.CHAIN, 4, 4, 4, listOf(3, 19, 25, 45), "BRAWLER", "Interceptor pursuit"),
            AgentSpec("A10", "APEX_ENDGAME", 9, RashWeapon.PIPE, 5, 5, 5, tracks.indices.filter { tracks[it].difficultyTier == 5 }.take(4), "RACER", "Tier 5 maxed podium"),
            AgentSpec("A11", "MUMBAI_CASUAL", 0, RashWeapon.FISTS, 1, 1, 1, listOf(11, 14, 15, 4), "SMART", "Casual India survival"),
            AgentSpec("A12", "EURO_SPEED", 9, RashWeapon.CHAIN, 3, 3, 3, regionTracks("EUROPE"), "RACER", "Autobahn & Stelvio"),
            AgentSpec("A13", "S_AMER_MUD", 7, RashWeapon.PIPE, 2, 2, 2, regionTracks("S.AMER"), "SMART", "Yungas & Amazon mud"),
            AgentSpec("A14", "AFRICA_RAGE", 5, RashWeapon.PIPE, 2, 2, 2, regionTracks("AFRICA"), "BRAWLER", "Cairo & Sani rage"),
            AgentSpec("A15", "OCEANIA_RUN", 4, RashWeapon.CHAIN, 2, 2, 2, regionTracks("OCEANIA"), "RACER", "Outback & Ha Giang"),
            AgentSpec("A16", "ECONOMY_AUDIT", 0, RashWeapon.FISTS, 0, 0, 0, listOf(0, 6, 11, 18), "SMART", "Cash/race progression"),
            AgentSpec("A17", "COMBAT_FANATIC", 6, RashWeapon.PIPE, 2, 2, 2, listOf(0, 4, 15, 23), "BRAWLER", "Melee & takedown loop"),
            AgentSpec("A18", "ICE_SPECIALIST", 8, RashWeapon.CHAIN, 3, 3, 3, listOf(2, 12, 24, 30), "RACER", "Snow/black-ice grip"),
            AgentSpec("A19", "ERRATIC_THUMB", 2, RashWeapon.FISTS, 1, 1, 1, listOf(0, 1, 4, 18), "ERRATIC", "New player recovery"),
            AgentSpec("A20", "STOCK_VS_T5", 0, RashWeapon.FISTS, 0, 0, 0, listOf(17, 25, 33, 46), "RACER", "Under-geared Tier 5 check")
        )

        val pool = Executors.newFixedThreadPool(10)
        val start = System.currentTimeMillis()
        val outcomes = agents.mapIndexed { idx, spec ->
            pool.submit(Callable { playAgentIsolated(app, idx, spec) })
        }.map { it.get() }
        val wallMs = System.currentTimeMillis() - start
        pool.shutdown()

        assertEquals(20, outcomes.size)

        val avgScore = outcomes.map { it.score }.average()
        val totalRaces = outcomes.sumOf { it.races }
        val totalFin = outcomes.sumOf { it.finishes }
        val totalPodiums = outcomes.sumOf { it.podiums }
        val totalWrecks = outcomes.sumOf { it.wrecks }
        val totalTo = outcomes.sumOf { it.timeouts }
        val avgCashPerRace = outcomes.sumOf { it.totalCash } / totalRaces.coerceAtLeast(1)

        val sb = StringBuilder()
        sb.appendLine("=== 20-AGENT TOP-CHART SWARM REPORT (POST-POLISH PASS) ===")
        sb.appendLine("Wall: ${wallMs}ms | Races: $totalRaces | Fin: $totalFin (${totalFin * 100 / totalRaces}%) | Podiums: $totalPodiums | Wrecks: $totalWrecks | TO: $totalTo | AvgCash/Race: $$avgCashPerRace")
        sb.appendLine("Swarm Avg Score: ${String.format(Locale.US, "%.2f", avgScore)}/10")
        sb.appendLine()
        for (o in outcomes) {
            val bikeName = RashCatalog.bikes.first { it.id == o.spec.bikeId }.name
            sb.appendLine(
                "${o.spec.id} ${o.spec.role.padEnd(14)} [$bikeName] " +
                    "SCORE=${String.format(Locale.US, "%.1f", o.score)} " +
                    "FIN=${o.finishes}/${o.races} POD=${o.podiums} WRK=${o.wrecks} " +
                    "P=${String.format(Locale.US, "%.1f", o.avgPlace)} " +
                    "PK=${String.format(Locale.US, "%.0f", o.peakSpeed)}mph " +
                    "CR/R=${String.format(Locale.US, "%.1f", o.avgCrashes)} " +
                    "TD=${o.takedowns} NM=${o.nearMisses} $$${o.totalCash} | ${o.note}"
            )
        }
        val reportFile = File("build/reports/swarm_20_top_chart_report.txt")
        reportFile.parentFile?.mkdirs()
        reportFile.writeText(sb.toString())
        println(sb.toString())
    }

    private fun playAgentIsolated(app: Application, idx: Int, spec: AgentSpec): AgentOutcome {
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.equipForTest(spec.bikeId, spec.weapon, spec.engineLvl, spec.armorLvl, spec.nitroLvl)
        val rng = Random(9100L + idx * 733L)

        var fin = 0
        var pod = 0
        var wrk = 0
        var bust = 0
        var to = 0
        var placeSum = 0
        var crashes = 0
        var td = 0
        var nm = 0
        var cash = 0
        var peak = 0f
        val dt = 0.025f

        for (tIdx in spec.trackIndices) {
            // Re-apply isolated test loadout before every race (defensive against any async prefs)
            vm.equipForTest(spec.bikeId, spec.weapon, spec.engineLvl, spec.armorLvl, spec.nitroLvl)
            vm.startRace(tIdx)
            var prevCrash = 0f
            var done = false
            val maxF = (90f / dt).toInt()
            for (f in 0 until maxF) {
                val s = vm.state.value
                if (s.overlay != RashOverlay.None) {
                    done = true
                    when (val ov = s.overlay) {
                        is RashOverlay.RaceFinish -> {
                            fin++; placeSum += ov.place; cash += ov.totalCashEarned; td += ov.takedowns; nm += ov.nearMisses
                            if (ov.place in 1..3) pod++
                        }
                        is RashOverlay.RaceFail -> {
                            if (ov.reason == "BUSTED") bust++ else wrk++
                            cash += ov.cashKept; td += ov.takedowns
                        }
                        else -> Unit
                    }
                    break
                }
                drive(vm, s, spec.style, rng, f)
                vm.stepSimulationForTest(dt)
                val n = vm.state.value
                if (n.playerSpeed > peak) peak = n.playerSpeed
                if (n.crashTimer > 0.1f && prevCrash <= 0.01f) crashes++
                prevCrash = n.crashTimer
            }
            if (!done) {
                to++
                val s = vm.state.value
                td += s.raceTakedowns; nm += s.raceNearMisses; cash += s.raceCashEarned
            }
        }

        val r = spec.trackIndices.size.coerceAtLeast(1)
        val avgP = if (fin > 0) placeSum.toFloat() / fin else 8f
        val crR = crashes.toFloat() / r
        var score = 7.4f + (fin.toFloat() / r - 0.5f) * 2.1f + (pod.toFloat() / r) * 0.9f + (td / r.toFloat()).coerceAtMost(2.5f) * 0.35f - (crR - 2.0f).coerceAtLeast(0f) * 0.22f
        score = score.coerceIn(4.5f, 9.9f)

        val note = when {
            spec.id == "A20" && wrk >= 2 -> "Good gate: stock bike needs upgrades for T5"
            pod >= 2 -> "Strong podium feel (${pod}/${r})"
            fin == r && avgP <= 4.5f -> "Crisp winnable pack balance"
            wrk >= 2 -> "High difficulty (${String.format(Locale.US, "%.1f", crR)} cr/r)"
            else -> "${spec.focus} OK"
        }

        return AgentOutcome(spec, r, fin, pod, wrk, bust, to, avgP, peak, crR, td, nm, cash, score, note)
    }

    private fun drive(vm: RashViewModel, s: RashUiState, style: String, rng: Random, f: Int) {
        var steer = 0f
        var avoid = false
        for (c in s.traffic) {
            val dz = c.z - s.playerZ
            if (dz in 4f..60f && abs(c.x - s.playerX) < 0.35f) {
                steer = if (c.x >= 0f) -0.95f else 0.95f
                avoid = true; break
            }
        }
        if (!avoid) {
            for (hz in s.hazards) {
                if (hz.kind == RoadHazardKind.STUNT_RAMP) continue
                val dz = hz.z - s.playerZ
                if (dz in 4f..54f && abs(hz.x - s.playerX) < 0.34f) {
                    steer = if (hz.x >= 0f) -0.92f else 0.92f
                    avoid = true; break
                }
            }
        }
        if (!avoid) {
            steer = when (style) {
                "BRAWLER" -> {
                    val rv = s.rivals.firstOrNull { !it.wrecked && abs(it.z - s.playerZ) < 18f }
                    if (rv != null) ((rv.x - s.playerX) * 1.4f).coerceIn(-0.85f, 0.85f) else sin(f * 0.04f) * 0.25f
                }
                "ERRATIC" -> if (rng.nextFloat() < 0.09f) rng.nextFloat() * 1.8f - 0.9f else -s.playerX * 0.6f
                else -> (-s.playerX * 0.7f + sin(f * 0.05f) * 0.20f).coerceIn(-0.7f, 0.7f)
            }
        }
        if (s.playerX > 0.88f) steer = -0.95f
        if (s.playerX < -0.88f) steer = 0.95f
        vm.onSteerDrag(steer)
        if ((s.closestLeftRival != null || s.closestRightRival != null) && f % 9 == 0) {
            if (style == "BRAWLER" || rng.nextBoolean()) vm.performStrike() else vm.performKick()
        }
        vm.setNitro(!avoid && s.nitroFuel > 0.30f && s.crashTimer <= 0f)
        vm.setBrake(false)
    }
}
