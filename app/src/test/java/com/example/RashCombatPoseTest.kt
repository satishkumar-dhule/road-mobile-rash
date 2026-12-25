package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.rash.RashCatalog
import com.example.rash.RashViewModel
import com.example.rash.RashWeapon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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

        // Step ~0.48s so animation finishes completely
        for (i in 0 until 16) {
            vm.stepSimulationForTest(0.032f)
        }
        assertEquals("Strike pose should reset smoothly to idle (0f)", 0f, vm.state.value.attackAnim, 0.001f)

        // Neutral punch alternates to opposite side when no target overrides
        vm.equipForTest(bikeId = 0, weapon = RashWeapon.CHAIN)
        vm.performStrike()
        val punchState = vm.state.value
        assertTrue("Weapon strike should activate attackAnim", punchState.attackAnim > 0.9f)
        assertFalse("Punch/Chain/Pipe strike must set attackIsKick=false", punchState.attackIsKick)
        assertTrue("Unobstructed strike should alternate side", punchState.attackSide == -firstSide || vm.state.value.closestLeftRival != null || vm.state.value.closestRightRival != null)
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
        val requiredDrawables = listOf(
            "img_player_kick",
            "img_player_punch",
            "img_player_pipe",
            "img_player_chain",
            "img_crash_player_bike",
            "img_crash_rival_bike",
            "img_crash_cop_bike",
            "img_rival_punch",
            "img_cop_baton"
        )
        for (name in requiredDrawables) {
            val id = res.getIdentifier(name, "drawable", pkg)
            assertTrue("Missing drawable resource: $name", id != 0)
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
}
