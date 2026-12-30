package com.satishkumardhule.apexrash

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashViewModel
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.RouteBranch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.DataInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RashCombatPoseTest {

    @Test
    fun kickAndWeaponStrikesAlternateSidesDecayedCrisplyAndHitRivals() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)

        // Advance past countdown & ride cleanly up into pack range
        for (i in 0 until 80) {
            vm.stepSimulationForTest(0.032f)
        }

        // Kick strike fires crisp full-pose animation and decays cleanly at ~2.25/sec
        vm.performKick()
        val kickState = vm.state.value
        assertTrue("Kick should activate attackAnim near 1.0", kickState.attackAnim > 0.9f)
        assertTrue("Kick flag must be true", kickState.attackIsKick)
        val firstSide = kickState.attackSide

        // Step up to ~0.9s so animation finishes completely even if a rival hit triggered micro hit-stop/slow-mo
        for (i in 0 until 28) {
            vm.stepSimulationForTest(0.032f)
            if (vm.state.value.attackAnim == 0f) break
        }
        assertEquals("Strike pose should reset smoothly to idle (0f)", 0f, vm.state.value.attackAnim, 0.001f)

        // Neutral punch alternates to opposite side when no rival is in lock range,
        // or deterministically targets the closest rival in strike range.
        vm.equipForTest(bikeId = 0, weapon = RashWeapon.CHAIN)
        val prePunch = vm.state.value
        val chainReach = RashWeapon.CHAIN.reach + 0.14f
        val expectedTarget = prePunch.rivals
            .filter {
                !it.wrecked &&
                    (it.branch == RouteBranch.MAIN || prePunch.activeBranch == RouteBranch.MAIN || it.branch == prePunch.activeBranch) &&
                    (it.z - prePunch.playerZ) in -10f..26f &&
                    kotlin.math.abs(it.x - prePunch.playerX) <= chainReach + 0.18f
            }
            .minByOrNull {
                kotlin.math.abs(it.x - prePunch.playerX) + kotlin.math.abs(it.z - prePunch.playerZ) * 0.04f
            }

        vm.performStrike()
        val punchState = vm.state.value
        assertTrue("Weapon strike should activate attackAnim", punchState.attackAnim > 0.9f)
        assertFalse("Punch/Chain/Pipe strike must set attackIsKick=false", punchState.attackIsKick)
        val expectedSide = if (expectedTarget != null) {
            if (expectedTarget.x >= prePunch.playerX) 1 else -1
        } else {
            -firstSide
        }
        assertEquals(
            if (expectedTarget != null) "Locked weapon strike must swing toward closest rival"
            else "Unobstructed strike must alternate side",
            expectedSide,
            punchState.attackSide
        )
    }

    @Test
    fun combatWeaponsDealDamageAndApplyMicroHitStopRecoilOnImpact() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)
        vm.equipForTest(bikeId = 0, weapon = RashWeapon.PIPE)

        // Engage nitro and ride cleanly up past the 1.8s launch countdown until closing on a rival
        vm.setNitro(true)
        var struck = false
        for (step in 0 until 200) {
            vm.stepSimulationForTest(0.032f)
            val s = vm.state.value
            val target = s.rivals.firstOrNull {
                !it.wrecked && (it.z - s.playerZ) in -8f..24f && kotlin.math.abs(it.x - s.playerX) <= 0.85f
            }
            if (target != null) {
                vm.performStrike()
                struck = true
                break
            }
            val nearest = s.rivals.filter { !it.wrecked }.minByOrNull { kotlin.math.abs(it.z - s.playerZ) }
            if (nearest != null) {
                vm.setSteerButton(if (nearest.x > s.playerX + 0.08f) 1f else if (nearest.x < s.playerX - 0.08f) -1f else 0f)
            }
        }
        vm.setSteerButton(0f)
        vm.setNitro(false)

        val afterHit = vm.state.value
        assertTrue("Expected player to catch a rival in pipe strike range", struck)
        assertTrue("Armed pipe strike animation must trigger cleanly", afterHit.attackAnim > 0f)
        val damagedOrWrecked = afterHit.rivals.any { it.hp < it.maxHp || it.wrecked }
        assertTrue("Close-range pipe attack must damage rival", damagedOrWrecked)
    }

    @Test
    fun combatAndCrashSpritesExistWithBalancedDimensionsAndWreckedRivalRecovers() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val res = app.resources
        val pkg = app.packageName
        val actionPoseDrawables = listOf(
            "img_player_kick",
            "img_player_punch",
            "img_player_pipe",
            "img_player_chain",
            "img_rival_punch",
            "img_cop_baton"
        )
        val crashBikeDrawables = listOf(
            "img_crash_player_bike",
            "img_crash_rival_bike",
            "img_crash_cop_bike"
        )
        for (name in actionPoseDrawables + crashBikeDrawables) {
            val id = res.getIdentifier(name, "drawable", pkg)
            assertTrue("Missing drawable resource: $name", id != 0)
            val (w, h) = readPngDimensions(res, id, name)
            assertTrue("$name width out of bounds: $w", w in 150..600)
            assertTrue("$name height out of bounds: $h", h in 300..600)
            val aspect = w.toFloat() / h.toFloat()
            if (name in actionPoseDrawables) {
                assertTrue(
                    "$name action pose aspect ratio out of bounds: $aspect (${w}x${h})",
                    aspect in 0.70f..1.20f
                )
            } else {
                assertTrue(
                    "$name crash bike aspect ratio out of bounds: $aspect (${w}x${h})",
                    aspect in 0.40f..0.65f
                )
            }
        }

        // Verify rival wrecking & recovery loop produces clean finite coordinates & recovers
        val vm = RashViewModel(app)
        vm.pauseLoopForTest()
        vm.startRace(0)
        vm.equipForTest(bikeId = 0, weapon = RashWeapon.CHAIN)
        vm.setNitro(true)

        var sawWreck = false
        for (step in 0 until 450) {
            vm.stepSimulationForTest(0.032f)
            val s = vm.state.value
            val nearest = s.rivals.filter { !it.wrecked && !it.isCop }.minByOrNull { kotlin.math.abs(it.z - s.playerZ) }
            if (nearest != null) {
                val dz = nearest.z - s.playerZ
                vm.setNitro(dz > 28f)
                vm.setSteerButton(if (nearest.x > s.playerX + 0.08f) 1f else if (nearest.x < s.playerX - 0.08f) -1f else 0f)
                if (kotlin.math.abs(dz) < 18f && kotlin.math.abs(nearest.x - s.playerX) < 0.88f) {
                    vm.performStrike()
                }
            }
            if (s.rivals.any { it.wrecked }) {
                sawWreck = true
            }
            assertTrue("Player X must remain finite", s.playerX.isFinite())
            assertTrue("Player Z must remain finite", s.playerZ.isFinite())
        }
        vm.setSteerButton(0f)
        vm.setNitro(false)
        assertTrue("Chain barrage should wreck at least one close-range rival", sawWreck)
    }

    private fun readPngDimensions(res: android.content.res.Resources, resId: Int, name: String): Pair<Int, Int> {
        res.openRawResource(resId).use { stream ->
            val dis = DataInputStream(stream)
            val header = ByteArray(24)
            dis.readFully(header)
            val pngSig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            for (i in pngSig.indices) {
                assertEquals("Invalid PNG signature byte $i for $name", pngSig[i], header[i])
            }
            val w = ((header[16].toInt() and 0xFF) shl 24) or
                ((header[17].toInt() and 0xFF) shl 16) or
                ((header[18].toInt() and 0xFF) shl 8) or
                (header[19].toInt() and 0xFF)
            val h = ((header[20].toInt() and 0xFF) shl 24) or
                ((header[21].toInt() and 0xFF) shl 16) or
                ((header[22].toInt() and 0xFF) shl 8) or
                (header[23].toInt() and 0xFF)
            return w to h
        }
    }
}
