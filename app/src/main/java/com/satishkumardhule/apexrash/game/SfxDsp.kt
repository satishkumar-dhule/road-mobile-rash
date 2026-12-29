package com.satishkumardhule.apexrash.game

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Full true-stereo SFX cue catalog for Road Slam.
 * Every cue is rendered offline into interleaved stereo PCM (L, R, L, R...)
 * with Chamberlin SVF resonant sweeps, FM metallic resonators, detuned brass stacks,
 * granular debris bursts, equal-power panning, and stereo plate early reflections.
 */
internal enum class SfxCue {
    // Home, Navigation & Closure UI
    APP_BOOT_STINGER,
    NAV_OPEN,
    NAV_BACK,
    MODAL_OPEN,
    MODAL_CLOSE,
    TAB_CLICK,
    DIFFICULTY_0, DIFFICULTY_1, DIFFICULTY_2, DIFFICULTY_3, DIFFICULTY_4,
    RACE_LAUNCH,
    GARAGE_SELECT,
    GARAGE_EQUIP,
    GARAGE_PURCHASE,
    UPGRADE,
    ERROR_SOFT,
    PAUSE_IN,
    PAUSE_OUT,
    DETENT_0, DETENT_1, DETENT_2, DETENT_3, DETENT_4,
    HOLD_SWAP,
    SFX_PREVIEW,

    // Closure / End-Race Outcomes
    BUSTED_SLAM,
    WRECKED_CLOSE,
    VICTORY_FIRST,
    VICTORY_PODIUM,
    FINISH_STANDARD,
    NEW_PB_STINGER,

    // Combat, Vehicle & World Foley
    RASH_PUNCH,
    RASH_CHAIN_CLANG,
    RASH_PIPE_SMASH,
    RASH_KICK,
    RASH_NITRO,
    RASH_TAKEDOWN,
    RASH_NEAR_MISS,
    RASH_CRASH,
    RASH_SIREN,
    COUNTDOWN_TICK,
    COUNTDOWN_GO,
    SUSPENSION_LAND,
    HORN_ALERT,
    SLIPSTREAM_PASS,
    WATER_SPLASH,
    AIR_LAUNCH,
    TIRE_SCREECH,
    RADAR_FLASH,
    THUNDER_RUMBLE,
    POLICE_ALERT,
    POLICE_EVADED,
    POLICE_RADIO_DISPATCH,
    POLICE_RADIO_URGENT,
    POLICE_RADIO_CLEAR,
    FINAL_STRETCH_CHIRP,
    NITRO_PICKUP,
    HEALTH_PICKUP,
    STEALTH_PICKUP,
    GUNSHOT,
    GUNSHOT_CRACK_ALT,
    GUNSHOT_HIT,
    BULLET_WHIZ_BY,
    BULLET_RICOCHET,
    SHELL_CASING_CLINK,
    COINCIDENCE_ROLL,
    GPS_REROUTE_CHIME,
    LAP_COMPLETE_CHORD,
    BUSTED_WARNING_BEEP
}

/**
 * Cinema-grade stereo DSP renderer.
 * Produces rich, punchy, non-beepy interleaved 16-bit stereo PCM for every [SfxCue].
 */
internal object SfxRenderer {
    private const val TWO_PI = 2.0 * PI

    private enum class Wave {
        SINE,
        WARM_TRI,
        SOFT_SAW,
        BRASS_STACK,    // 5-voice detuned stereo saw/horn stack
        HOLLOW_TUBE,    // odd-harmonic steel tube / horn resonance
        FM_METAL,       // inharmonic carrier + decaying mod index
        NOISE_LP,       // SVF low-pass noise sweep
        NOISE_BP,       // SVF resonant band-pass noise sweep (air/whoosh/steam/valve)
        NOISE_HP,       // SVF high-pass hiss/sparkle
        DEBRIS,         // granular cracking impulses through resonant BP
        SUB_DROP,       // punchy tuned sub-bass chest drop with subtle harmonic grit
        SIREN_WAIL,     // dual-tone modulated interceptor siren sweep
        TIRE_HOWL,      // gritty FM-modulated rubber scrub howl
        MDC_BURST,      // authentic Motorola MDC-1200 1200/1800 Hz FSK police radio preamble
        RADIO_CRACKLE,  // VHF/UHF compressed carrier hiss w/ choppy multipath dropouts & squelch grit
        RICOCHET_ZING   // nonlinear tumbling metallic bullet ricochet deflection whine
    }

    private enum class FilterMode { NONE, LP, BP, HP }

    private class Layer(
        val wave: Wave,
        val f0: Double,
        val f1: Double,
        val durMs: Int,
        val startMs: Int = 0,
        val amp: Double = 0.5,
        val attackMs: Int = 2,
        val decay: Double = 4.2,
        val curve: Double = 1.0,
        val filter: FilterMode = FilterMode.NONE,
        val cutoff0: Double = 2400.0,
        val cutoff1: Double = cutoff0,
        val q: Double = 0.72,           // SVF damping: lower = more resonant (0.18..1.2)
        val fmRatio: Double = 2.71,
        val fmIndex: Double = 2.6,
        val panStart: Double = 0.0,
        val panEnd: Double = panStart,
        val lfoHz: Double = 0.0,
        val lfoDepth: Double = 0.0,
        val density: Double = 0.06,     // granular impulse probability for DEBRIS
        val seedOffset: Int = 0
    )

    private class StereoBus(val frames: Int) {
        val left = DoubleArray(frames)
        val right = DoubleArray(frames)
    }

    private fun mix(
        sr: Int,
        drive: Double,
        reverbMix: Double = 0.0,
        reverbTailMs: Int = 0,
        normPeak: Double = 0.90,
        reverbFeedback: Double = 0.44,
        reverbDamp: Double = 0.36,
        vararg layers: Layer
    ): ShortArray {
        val invSr = 1.0 / sr
        var maxEndMs = 20
        for (l in layers) {
            val end = l.startMs + l.durMs
            if (end > maxEndMs) maxEndMs = end
        }
        val totalFrames = ((maxEndMs + reverbTailMs) * sr / 1000).coerceAtLeast(16)
        val bus = StereoBus(totalFrames)
        val lArr = bus.left
        val rArr = bus.right

        for (layerIdx in layers.indices) {
            val l = layers[layerIdx]
            val start = (l.startMs * sr / 1000).coerceIn(0, totalFrames - 1)
            val len = ((l.durMs * sr) / 1000).coerceAtLeast(1).coerceAtMost(totalFrames - start)
            val attFrames = (l.attackMs * sr / 1000).coerceAtLeast(1)
            val fRatio = if (l.f0 > 1.0 && l.f1 > 1.0) (l.f1 / l.f0) else 0.0
            val cRatio = if (l.cutoff0 > 20.0 && l.cutoff1 > 20.0) (l.cutoff1 / l.cutoff0) else 0.0
            val damp = l.q.coerceIn(0.14, 1.5)

            var phase = 0.0
            var phase2 = 0.21
            var phase3 = 0.47
            var phase4 = 0.73
            var phase5 = 0.11
            var modPhase = 0.0
            var lfoPhase = 0.0

            // Independent per-layer SVF filter states for clean stereo imaging
            var svfLowL = 0.0
            var svfBandL = 0.0
            var svfLowR = 0.0
            var svfBandR = 0.0
            var debrisEnv = 0.0
            var debrisFreq = l.cutoff0

            var seedL = (0x51A7F3C9 xor (layerIdx * 0x9E3779B9.toInt()) xor l.seedOffset) or 1
            var seedR = (0x2C8B51D3 xor (layerIdx * 0x85EBCA6B.toInt()) xor (l.seedOffset * 31)) or 1

            for (i in 0 until len) {
                val u = i.toDouble() / len
                val curvedU = if (l.curve == 1.0) u else u.pow(l.curve)
                val attack = if (i < attFrames) {
                    val a = i.toDouble() / attFrames
                    a * a * (3.0 - 2.0 * a) // smooth S-curve attack (click-free!)
                } else 1.0
                val tailFade = if (u > 0.88) ((1.0 - u) / 0.12).coerceIn(0.0, 1.0) else 1.0
                val env = attack * exp(-u * l.decay) * tailFade

                val baseFreq = if (fRatio > 0.0) {
                    l.f0 * fRatio.pow(curvedU)
                } else {
                    l.f0 + (l.f1 - l.f0) * curvedU
                }
                val lfoVal = if (l.lfoHz > 0.0) {
                    lfoPhase += TWO_PI * l.lfoHz * invSr
                    sin(lfoPhase)
                } else 0.0
                val freq = (baseFreq * (1.0 + lfoVal * l.lfoDepth)).coerceIn(18.0, sr * 0.44)
                val dPhase = TWO_PI * freq * invSr
                phase += dPhase

                // Generate true-stereo source pair (sL, sR)
                var sL: Double
                var sR: Double
                when (l.wave) {
                    Wave.SINE -> {
                        val s = sin(phase)
                        sL = s
                        sR = s
                    }
                    Wave.WARM_TRI -> {
                        val s = sin(phase) * 0.82 + sin(phase * 3.0) * (-0.11) + sin(phase * 5.0) * 0.04
                        sL = s
                        sR = sin(phase + 0.04) * 0.82 + sin(phase * 3.0) * (-0.11) + sin(phase * 5.0) * 0.04
                    }
                    Wave.SOFT_SAW -> {
                        val s = (sin(phase) + 0.50 * sin(phase * 2.0) + 0.30 * sin(phase * 3.0) +
                            0.20 * sin(phase * 4.0) + 0.12 * sin(phase * 5.0)) * 0.54
                        sL = s
                        sR = s
                    }
                    Wave.BRASS_STACK -> {
                        // 5-voice detuned stereo brass/supersaw unison for massive chords & triumph
                        phase2 += dPhase * 1.0065
                        phase3 += dPhase * 0.9936
                        phase4 += dPhase * 1.0132
                        phase5 += dPhase * 0.9869
                        val v0 = sin(phase) + 0.46 * sin(phase * 2.0) + 0.25 * sin(phase * 3.0) + 0.14 * sin(phase * 4.0)
                        val v1 = sin(phase2) + 0.44 * sin(phase2 * 2.0) + 0.22 * sin(phase2 * 3.0)
                        val v2 = sin(phase3) + 0.44 * sin(phase3 * 2.0) + 0.22 * sin(phase3 * 3.0)
                        val v3 = sin(phase4) + 0.36 * sin(phase4 * 2.0) + 0.18 * sin(phase4 * 3.0)
                        val v4 = sin(phase5) + 0.36 * sin(phase5 * 2.0) + 0.18 * sin(phase5 * 3.0)
                        sL = (v0 * 0.38 + v1 * 0.34 + v3 * 0.28) * 0.56
                        sR = (v0 * 0.38 + v2 * 0.34 + v4 * 0.28) * 0.56
                    }
                    Wave.HOLLOW_TUBE -> {
                        val s = (sin(phase) * 0.72 + sin(phase * 3.01) * 0.34 +
                            sin(phase * 5.03) * 0.18 + sin(phase * 1.48) * 0.22) * 0.72
                        sL = s
                        sR = s
                    }
                    Wave.FM_METAL -> {
                        modPhase += TWO_PI * (freq * l.fmRatio) * invSr
                        val modDecay = exp(-u * (l.decay * 1.45 + 1.4))
                        val mIdx = l.fmIndex * modDecay
                        val m1 = sin(modPhase)
                        val m2 = sin(modPhase * 1.618) * 0.35
                        sL = sin(phase + mIdx * (m1 + m2))
                        sR = sin(phase + 0.12 + mIdx * (m1 * 0.96 - m2 * 0.85))
                    }
                    Wave.NOISE_LP, Wave.NOISE_BP, Wave.NOISE_HP -> {
                        seedL = nextXor(seedL)
                        seedR = nextXor(seedR)
                        sL = seedL.toDouble() / Int.MAX_VALUE.toDouble()
                        sR = seedR.toDouble() / Int.MAX_VALUE.toDouble()
                    }
                    Wave.DEBRIS -> {
                        seedL = nextXor(seedL)
                        seedR = nextXor(seedR)
                        val nL = seedL.toDouble() / Int.MAX_VALUE.toDouble()
                        val nR = seedR.toDouble() / Int.MAX_VALUE.toDouble()
                        val trigger = abs(nL) > (1.0 - l.density * (1.0 - u * 0.55))
                        if (trigger) {
                            debrisEnv = 0.7 + 0.65 * abs(nR)
                            debrisFreq = (l.cutoff0 * (0.55 + abs(nR) * 1.85)).coerceIn(220.0, sr * 0.42)
                        }
                        debrisEnv *= 0.945
                        sL = nL * (0.14 + debrisEnv * 1.15)
                        sR = nR * (0.14 + debrisEnv * 1.15)
                    }
                    Wave.SUB_DROP -> {
                        val sub = sin(phase)
                        val punch2 = sin(phase * 2.0) * 0.24 * exp(-u * 6.5)
                        val s = tanh((sub + punch2) * (1.35 + 0.8 * exp(-u * 8.0)))
                        sL = s
                        sR = s
                    }
                    Wave.SIREN_WAIL -> {
                        // Authentic dual-tone interceptor wail with gritty brassy upper harmonics
                        val p = sin(phase) + 0.52 * sin(phase * 2.0) + 0.34 * sin(phase * 3.0) + 0.20 * sin(phase * 4.0)
                        val q2 = sin(phase * 1.005 + 0.5) + 0.40 * sin(phase * 2.01)
                        sL = tanh((p * 0.48 + q2 * 0.22) * 1.35)
                        sR = tanh((p * 0.42 + q2 * 0.28) * 1.35)
                    }
                    Wave.TIRE_HOWL -> {
                        seedL = nextXor(seedL)
                        val grit = (seedL.toDouble() / Int.MAX_VALUE.toDouble()) * 0.28
                        val carrier = sin(phase + 1.1 * sin(phase * 1.18))
                        sL = carrier * 0.76 + grit
                        sR = sin(phase + 0.14 + 1.08 * sin(phase * 1.17)) * 0.76 - grit * 0.7
                    }
                    Wave.MDC_BURST -> {
                        // Authentic Motorola MDC-1200 FSK data burst (rapid alternating 1200/1800 Hz bits)
                        val bitIdx = (u * 26.0).toInt()
                        val pattern = ((bitIdx * 1103515245 + 12345 + l.seedOffset) ushr 12) and 1
                        val mdcHz = if (pattern == 0) 1200.0 else 1800.0
                        modPhase += TWO_PI * mdcHz * invSr
                        // Hard speaker clipping characteristic of dash-mounted cruiser radios
                        val clipped = tanh(sin(modPhase) * 2.8) * 0.85
                        seedL = nextXor(seedL)
                        val carrierHiss = (seedL.toDouble() / Int.MAX_VALUE.toDouble()) * 0.16
                        sL = clipped + carrierHiss
                        sR = clipped * 0.96 - carrierHiss * 0.85
                    }
                    Wave.RADIO_CRACKLE -> {
                        // Compressed VHF/UHF radio carrier with choppy voice-band flutter & multipath dropouts
                        seedL = nextXor(seedL)
                        seedR = nextXor(seedR)
                        val nL = seedL.toDouble() / Int.MAX_VALUE.toDouble()
                        val nR = seedR.toDouble() / Int.MAX_VALUE.toDouble()
                        lfoPhase += TWO_PI * (if (l.lfoHz > 0.0) l.lfoHz else 14.0) * invSr
                        // Irregular gate envelope simulating open mic modulation / choppy signal
                        val modA = 0.55 + 0.45 * sin(lfoPhase)
                        val modB = 0.62 + 0.38 * sin(lfoPhase * 1.73 + 1.1)
                        val dropTrig = abs(nR) > (1.0 - l.density * 0.45)
                        if (dropTrig) {
                            debrisEnv = 1.15
                        }
                        debrisEnv *= 0.88
                        val hum = sin(TWO_PI * 120.0 * (i * invSr)) * 0.08
                        val sig = (nL * (0.48 + modA * modB * 0.62 + debrisEnv * 0.72) + hum)
                        val clipped = tanh(sig * 1.9)
                        sL = clipped
                        sR = tanh((nR * 0.25 + sig * 0.85) * 1.9)
                    }
                    Wave.RICOCHET_ZING -> {
                        // Nonlinear spinning/tumbling metallic bullet deflection whine with micro-FM wobble
                        lfoPhase += TWO_PI * (if (l.lfoHz > 0.0) l.lfoHz else 26.0) * invSr
                        val tumble = sin(lfoPhase) * (l.lfoDepth.coerceAtLeast(0.08)) * (1.0 + u * 1.4)
                        modPhase += TWO_PI * (freq * (l.fmRatio + tumble * 0.45)) * invSr
                        val mIdx = (l.fmIndex * (0.45 + 0.85 * (1.0 - u)))
                        val raw = sin(phase + tumble * 2.4 + mIdx * sin(modPhase))
                        val gr = tanh(raw * 1.75)
                        sL = gr
                        sR = tanh(sin(phase + 0.16 + tumble * 2.1 + mIdx * sin(modPhase * 1.01)) * 1.75)
                    }
                }

                // Chamberlin State-Variable Filter (resonant LP/BP/HP sweeps!)
                val effFilter = when (l.wave) {
                    Wave.NOISE_LP -> if (l.filter == FilterMode.NONE) FilterMode.LP else l.filter
                    Wave.NOISE_BP, Wave.DEBRIS -> if (l.filter == FilterMode.NONE) FilterMode.BP else l.filter
                    Wave.NOISE_HP -> if (l.filter == FilterMode.NONE) FilterMode.HP else l.filter
                    else -> l.filter
                }
                if (effFilter != FilterMode.NONE) {
                    val baseCut = if (l.wave == Wave.DEBRIS) {
                        debrisFreq
                    } else if (cRatio > 0.0) {
                        l.cutoff0 * cRatio.pow(curvedU)
                    } else {
                        l.cutoff0 + (l.cutoff1 - l.cutoff0) * curvedU
                    }
                    val cutHz = baseCut.coerceIn(60.0, sr * 0.40)
                    val fCoeff = (2.0 * sin(PI * cutHz * invSr)).coerceIn(0.015, 0.78)

                    val highL = sL - svfLowL - damp * svfBandL
                    svfBandL += fCoeff * highL
                    svfLowL += fCoeff * svfBandL
                    sL = when (effFilter) {
                        FilterMode.LP -> svfLowL
                        FilterMode.BP -> svfBandL
                        FilterMode.HP -> highL
                        FilterMode.NONE -> sL
                    }

                    val highR = sR - svfLowR - damp * svfBandR
                    svfBandR += fCoeff * highR
                    svfLowR += fCoeff * svfBandR
                    sR = when (effFilter) {
                        FilterMode.LP -> svfLowR
                        FilterMode.BP -> svfBandR
                        FilterMode.HP -> highR
                        FilterMode.NONE -> sR
                    }
                }

                val ampEnv = env * l.amp
                val curPan = (l.panStart + (l.panEnd - l.panStart) * u).coerceIn(-0.98, 0.98)
                val theta = (curPan + 1.0) * (PI * 0.25)
                val gainL = cos(theta) * 1.41421356 // center = 1.0
                val gainR = sin(theta) * 1.41421356

                val dst = start + i
                lArr[dst] += sL * ampEnv * gainL
                rArr[dst] += sR * ampEnv * gainR
            }
        }

        // Cross-fed stereo early-reflection plate reverb for cinematic depth & closure!
        if (reverbMix > 0.01) {
            applyStereoPlateReverb(bus, sr, reverbMix.coerceIn(0.0, 0.85), reverbDamp, reverbFeedback)
        }

        // Warm soft-knee mastering & peak normalization
        val out = ShortArray(totalFrames * 2)
        var peak = 0.0001
        for (i in 0 until totalFrames) {
            val tl = tanh(lArr[i] * drive)
            val tr = tanh(rArr[i] * drive)
            lArr[i] = tl
            rArr[i] = tr
            val aL = abs(tl)
            val aR = abs(tr)
            if (aL > peak) peak = aL
            if (aR > peak) peak = aR
        }
        val normScale = (normPeak / peak.coerceAtLeast(normPeak)) * Short.MAX_VALUE
        for (i in 0 until totalFrames) {
            val outIdx = i * 2
            out[outIdx] = (lArr[i] * normScale).toInt().coerceIn(-32767, 32767).toShort()
            out[outIdx + 1] = (rArr[i] * normScale).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /** 4-comb cross-fed stereo plate reverb with damping for lush tails without metallic ringing. */
    private fun applyStereoPlateReverb(
        bus: StereoBus,
        sr: Int,
        mixAmt: Double,
        damp: Double,
        feedback: Double
    ) {
        val len = bus.frames
        val d0 = (sr * 0.0233).toInt().coerceAtLeast(32)
        val d1 = (sr * 0.0317).toInt().coerceAtLeast(48)
        val d2 = (sr * 0.0431).toInt().coerceAtLeast(64)
        val d3 = (sr * 0.0593).toInt().coerceAtLeast(80)
        val buf0 = DoubleArray(d0)
        val buf1 = DoubleArray(d1)
        val buf2 = DoubleArray(d2)
        val buf3 = DoubleArray(d3)
        var i0 = 0
        var i1 = 0
        var i2 = 0
        var i3 = 0
        var lp0 = 0.0
        var lp1 = 0.0
        var lp2 = 0.0
        var lp3 = 0.0
        val fb = feedback.coerceIn(0.18, 0.72)
        val wet = mixAmt.coerceIn(0.0, 0.85)
        val lArr = bus.left
        val rArr = bus.right

        for (i in 0 until len) {
            val inL = lArr[i]
            val inR = rArr[i]
            val mid = (inL + inR) * 0.5
            val side = (inL - inR) * 0.35

            val y0 = buf0[i0]
            val y1 = buf1[i1]
            val y2 = buf2[i2]
            val y3 = buf3[i3]

            lp0 += (y0 - lp0) * damp
            lp1 += (y1 - lp1) * damp
            lp2 += (y2 - lp2) * damp
            lp3 += (y3 - lp3) * damp

            buf0[i0] = (mid + side) * 0.55 + lp2 * fb
            buf1[i1] = (mid - side) * 0.55 + lp3 * fb
            buf2[i2] = inR * 0.52 + lp0 * fb
            buf3[i3] = inL * 0.52 + lp1 * fb

            if (++i0 >= d0) i0 = 0
            if (++i1 >= d1) i1 = 0
            if (++i2 >= d2) i2 = 0
            if (++i3 >= d3) i3 = 0

            val revL = (y0 + y3 - y1 * 0.45) * 0.52
            val revR = (y1 + y2 - y0 * 0.45) * 0.52
            lArr[i] = inL + revL * wet
            rArr[i] = inR + revR * wet
        }
    }

    private fun nextXor(state: Int): Int {
        var x = state
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        return x
    }

    /** Renders the requested [cue] into interleaved true-stereo 16-bit PCM at [sr] Hz. */
    fun render(cue: SfxCue, sr: Int): ShortArray = when (cue) {
        // ==================== HOME, NAVIGATION & CLOSURE UI ====================

        SfxCue.APP_BOOT_STINGER -> mix(
            sr, 1.28, 0.42, 520, 0.80, 0.54, 0.36,
            // Warm deep garage ignition thump
            Layer(Wave.SUB_DROP, 130.0, 42.0, 340, 0, amp = 0.56, attackMs = 6, decay = 3.2),
            // Dark noir minor-add9 brass swell (D3 - A3 - F3 - E4)
            Layer(Wave.BRASS_STACK, 146.8, 146.8, 760, 30, amp = 0.36, attackMs = 85, decay = 2.5,
                filter = FilterMode.LP, cutoff0 = 320.0, cutoff1 = 1650.0, q = 0.62, panStart = -0.30, panEnd = -0.15),
            Layer(Wave.BRASS_STACK, 220.0, 220.0, 740, 55, amp = 0.30, attackMs = 90, decay = 2.6,
                filter = FilterMode.LP, cutoff0 = 420.0, cutoff1 = 2100.0, q = 0.65, panStart = 0.30, panEnd = 0.15),
            Layer(Wave.BRASS_STACK, 329.6, 329.6, 680, 110, amp = 0.24, attackMs = 110, decay = 2.9,
                filter = FilterMode.LP, cutoff0 = 560.0, cutoff1 = 2800.0, q = 0.58, panStart = -0.15, panEnd = 0.25),
            // Crisp anodized key-turn lock spark
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 260, 160, amp = 0.20, attackMs = 2, decay = 5.2, fmRatio = 2.0, fmIndex = 1.6, panStart = 0.2),
            Layer(Wave.NOISE_BP, 900.0, 3400.0, 240, 0, amp = 0.20, attackMs = 20, decay = 3.8, q = 0.50, panStart = -0.5, panEnd = 0.5)
        )

        SfxCue.NAV_OPEN -> mix(
            sr, 1.22, 0.18, 140, 0.72, 0.44, 0.36,
            Layer(Wave.NOISE_BP, 480.0, 2900.0, 130, 0, amp = 0.42, attackMs = 8, decay = 4.6, q = 0.48, panStart = -0.45, panEnd = 0.45),
            Layer(Wave.FM_METAL, 740.0, 990.0, 85, 8, amp = 0.28, attackMs = 1, decay = 8.2, fmRatio = 2.42, fmIndex = 1.5, panStart = 0.05),
            Layer(Wave.SUB_DROP, 210.0, 95.0, 75, 0, amp = 0.24, attackMs = 2, decay = 7.5)
        )

        SfxCue.NAV_BACK -> mix(
            sr, 1.20, 0.16, 130, 0.70, 0.44, 0.36,
            Layer(Wave.NOISE_BP, 2400.0, 420.0, 125, 0, amp = 0.38, attackMs = 4, decay = 4.8, q = 0.52, panStart = 0.42, panEnd = -0.42),
            Layer(Wave.FM_METAL, 620.0, 430.0, 80, 12, amp = 0.26, attackMs = 1, decay = 8.5, fmRatio = 1.98, fmIndex = 1.3, panStart = -0.08),
            Layer(Wave.SUB_DROP, 165.0, 72.0, 80, 0, amp = 0.32, attackMs = 2, decay = 7.0)
        )

        SfxCue.MODAL_OPEN -> mix(
            sr, 1.24, 0.24, 190, 0.74, 0.44, 0.36,
            Layer(Wave.NOISE_BP, 320.0, 2100.0, 145, 0, amp = 0.34, attackMs = 6, decay = 4.5, q = 0.50, panStart = -0.35, panEnd = 0.35),
            Layer(Wave.SUB_DROP, 190.0, 88.0, 95, 0, amp = 0.30, attackMs = 2, decay = 6.2),
            Layer(Wave.FM_METAL, 587.3, 587.3, 130, 18, amp = 0.26, attackMs = 1, decay = 6.4, fmRatio = 2.0, fmIndex = 1.2, panStart = -0.15),
            Layer(Wave.FM_METAL, 880.0, 880.0, 150, 42, amp = 0.24, attackMs = 1, decay = 5.8, fmRatio = 2.0, fmIndex = 1.0, panStart = 0.18)
        )

        // Tactile pneumatic shutter latch closure — unmistakable & deeply satisfying!
        SfxCue.MODAL_CLOSE -> mix(
            sr, 1.32, 0.22, 175, 0.78, 0.44, 0.36,
            Layer(Wave.SUB_DROP, 185.0, 56.0, 115, 0, amp = 0.58, attackMs = 2, decay = 5.8),
            Layer(Wave.NOISE_BP, 1900.0, 380.0, 135, 0, amp = 0.44, attackMs = 3, decay = 5.2, q = 0.46, panStart = 0.25, panEnd = -0.25),
            Layer(Wave.FM_METAL, 490.0, 265.0, 68, 4, amp = 0.34, attackMs = 1, decay = 9.5, fmRatio = 2.71, fmIndex = 2.2),
            Layer(Wave.FM_METAL, 1480.0, 980.0, 36, 26, amp = 0.22, attackMs = 1, decay = 13.0, fmRatio = 3.12, fmIndex = 1.8)
        )

        SfxCue.TAB_CLICK -> mix(
            sr, 1.22, 0.0, 0, 0.68, 0.44, 0.36,
            Layer(Wave.FM_METAL, 1120.0, 720.0, 38, 0, amp = 0.48, attackMs = 1, decay = 13.5, fmRatio = 2.41, fmIndex = 1.7),
            Layer(Wave.SUB_DROP, 260.0, 115.0, 32, 0, amp = 0.28, attackMs = 1, decay = 12.0),
            Layer(Wave.NOISE_HP, 3200.0, 5400.0, 18, 0, amp = 0.28, attackMs = 1, decay = 18.0, q = 0.7)
        )

        // Pitch-escalating difficulty lock-in ticks (CHILL warm -> APEX fierce!)
        SfxCue.DIFFICULTY_0 -> renderDifficultyCue(sr, 261.6, 0.0, 1.18)
        SfxCue.DIFFICULTY_1 -> renderDifficultyCue(sr, 311.1, 0.15, 1.26)
        SfxCue.DIFFICULTY_2 -> renderDifficultyCue(sr, 370.0, 0.30, 1.38)
        SfxCue.DIFFICULTY_3 -> renderDifficultyCue(sr, 440.0, 0.45, 1.50)
        SfxCue.DIFFICULTY_4 -> renderDifficultyCue(sr, 523.3, 0.65, 1.66)

        // Explosive RACE launch slam: starter snap + rising power chord + sub punch!
        SfxCue.RACE_LAUNCH -> mix(
            sr, 1.48, 0.34, 360, 0.92, 0.48, 0.36,
            Layer(Wave.SUB_DROP, 180.0, 38.0, 320, 0, amp = 0.72, attackMs = 2, decay = 3.8),
            Layer(Wave.FM_METAL, 880.0, 440.0, 90, 0, amp = 0.42, attackMs = 1, decay = 8.0, fmRatio = 3.17, fmIndex = 2.9),
            Layer(Wave.BRASS_STACK, 146.8, 293.7, 460, 20, amp = 0.48, attackMs = 18, decay = 2.8,
                filter = FilterMode.LP, cutoff0 = 420.0, cutoff1 = 3600.0, q = 0.48, panStart = -0.35, panEnd = 0.0),
            Layer(Wave.BRASS_STACK, 220.0, 440.0, 440, 35, amp = 0.42, attackMs = 18, decay = 2.9,
                filter = FilterMode.LP, cutoff0 = 520.0, cutoff1 = 4200.0, q = 0.48, panStart = 0.35, panEnd = 0.0),
            Layer(Wave.NOISE_BP, 420.0, 4200.0, 390, 0, amp = 0.48, attackMs = 14, decay = 3.1, q = 0.42, panStart = -0.5, panEnd = 0.5)
        )

        SfxCue.GARAGE_SELECT -> mix(
            sr, 1.25, 0.14, 110, 0.72, 0.44, 0.36,
            Layer(Wave.FM_METAL, 820.0, 520.0, 54, 0, amp = 0.44, attackMs = 1, decay = 10.5, fmRatio = 2.93, fmIndex = 2.2),
            Layer(Wave.FM_METAL, 1720.0, 1480.0, 28, 12, amp = 0.24, attackMs = 1, decay = 15.0, fmRatio = 1.62, fmIndex = 1.5),
            Layer(Wave.SUB_DROP, 240.0, 96.0, 48, 0, amp = 0.30, attackMs = 1, decay = 9.8)
        )

        SfxCue.GARAGE_EQUIP -> mix(
            sr, 1.38, 0.22, 180, 0.84, 0.44, 0.36,
            // Heavy hydraulic clamp + steel bolt lock-in
            Layer(Wave.SUB_DROP, 195.0, 54.0, 140, 0, amp = 0.62, attackMs = 2, decay = 5.4),
            Layer(Wave.NOISE_BP, 1400.0, 620.0, 110, 0, amp = 0.40, attackMs = 2, decay = 6.2, q = 0.48),
            Layer(Wave.FM_METAL, 640.0, 380.0, 95, 6, amp = 0.42, attackMs = 1, decay = 7.8, fmRatio = 2.71, fmIndex = 2.8),
            Layer(Wave.FM_METAL, 1280.0, 1280.0, 120, 42, amp = 0.32, attackMs = 1, decay = 6.6, fmRatio = 2.0, fmIndex = 1.4, panStart = 0.12)
        )

        SfxCue.GARAGE_PURCHASE -> mix(
            sr, 1.34, 0.34, 340, 0.88, 0.48, 0.36,
            // Crisp ratchet latch + celebratory metallic coin/unlock triad (D5 - F#5 - A5 - D6)
            Layer(Wave.SUB_DROP, 220.0, 72.0, 120, 0, amp = 0.46, attackMs = 2, decay = 6.0),
            Layer(Wave.FM_METAL, 587.3, 587.3, 210, 0, amp = 0.44, attackMs = 2, decay = 4.6, fmRatio = 2.0, fmIndex = 1.6, panStart = -0.25),
            Layer(Wave.FM_METAL, 740.0, 740.0, 220, 65, amp = 0.44, attackMs = 2, decay = 4.5, fmRatio = 2.0, fmIndex = 1.5, panStart = 0.18),
            Layer(Wave.FM_METAL, 880.0, 880.0, 250, 130, amp = 0.46, attackMs = 2, decay = 4.2, fmRatio = 2.0, fmIndex = 1.4, panStart = -0.10),
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 360, 195, amp = 0.52, attackMs = 2, decay = 3.4, fmRatio = 2.0, fmIndex = 1.2, panStart = 0.0),
            Layer(Wave.BRASS_STACK, 293.7, 293.7, 420, 190, amp = 0.28, attackMs = 20, decay = 3.4,
                filter = FilterMode.LP, cutoff0 = 1400.0, cutoff1 = 3800.0, q = 0.65),
            Layer(Wave.NOISE_HP, 5200.0, 8000.0, 160, 195, amp = 0.22, attackMs = 6, decay = 5.5, q = 0.62)
        )

        SfxCue.UPGRADE -> mix(
            sr, 1.40, 0.28, 280, 0.88, 0.44, 0.36,
            // Pneumatic impact-wrench double burp -> bright power lock chord
            Layer(Wave.FM_METAL, 340.0, 480.0, 62, 0, amp = 0.44, attackMs = 1, decay = 8.5, fmRatio = 3.4, fmIndex = 3.0, lfoHz = 42.0, lfoDepth = 0.18),
            Layer(Wave.FM_METAL, 420.0, 640.0, 74, 72, amp = 0.48, attackMs = 1, decay = 7.8, fmRatio = 3.4, fmIndex = 3.0, lfoHz = 46.0, lfoDepth = 0.18),
            Layer(Wave.NOISE_BP, 1800.0, 4200.0, 95, 0, amp = 0.28, attackMs = 2, decay = 6.5, q = 0.48),
            Layer(Wave.FM_METAL, 587.3, 587.3, 280, 138, amp = 0.48, attackMs = 2, decay = 3.8, fmRatio = 2.0, fmIndex = 1.5, panStart = -0.2),
            Layer(Wave.FM_METAL, 880.0, 880.0, 320, 168, amp = 0.50, attackMs = 2, decay = 3.4, fmRatio = 2.0, fmIndex = 1.3, panStart = 0.2),
            Layer(Wave.SUB_DROP, 180.0, 62.0, 180, 138, amp = 0.42, attackMs = 3, decay = 4.6)
        )

        SfxCue.ERROR_SOFT -> mix(
            sr, 1.38, 0.14, 110, 0.72, 0.44, 0.36,
            // Authoritative muted low-mechanical reject double-clunk
            Layer(Wave.HOLLOW_TUBE, 195.0, 155.0, 88, 0, amp = 0.50, attackMs = 2, decay = 6.2,
                filter = FilterMode.LP, cutoff0 = 680.0, cutoff1 = 360.0, q = 0.75),
            Layer(Wave.HOLLOW_TUBE, 148.0, 108.0, 130, 85, amp = 0.54, attackMs = 2, decay = 5.4,
                filter = FilterMode.LP, cutoff0 = 560.0, cutoff1 = 260.0, q = 0.78),
            Layer(Wave.SUB_DROP, 120.0, 52.0, 120, 82, amp = 0.42, attackMs = 2, decay = 6.5)
        )

        SfxCue.PAUSE_IN -> mix(
            sr, 1.28, 0.26, 220, 0.76, 0.44, 0.36,
            Layer(Wave.BRASS_STACK, 293.7, 138.6, 210, 0, amp = 0.34, attackMs = 4, decay = 4.2,
                filter = FilterMode.LP, cutoff0 = 1800.0, cutoff1 = 260.0, q = 0.60),
            Layer(Wave.NOISE_BP, 2100.0, 340.0, 180, 0, amp = 0.34, attackMs = 4, decay = 4.6, q = 0.52),
            Layer(Wave.SUB_DROP, 180.0, 48.0, 190, 0, amp = 0.48, attackMs = 3, decay = 4.4)
        )

        SfxCue.PAUSE_OUT -> mix(
            sr, 1.28, 0.22, 175, 0.78, 0.44, 0.36,
            Layer(Wave.BRASS_STACK, 164.8, 329.6, 170, 0, amp = 0.32, attackMs = 4, decay = 4.6,
                filter = FilterMode.LP, cutoff0 = 380.0, cutoff1 = 2600.0, q = 0.55),
            Layer(Wave.NOISE_BP, 480.0, 3000.0, 145, 0, amp = 0.34, attackMs = 5, decay = 4.8, q = 0.50),
            Layer(Wave.FM_METAL, 880.0, 1174.7, 110, 28, amp = 0.28, attackMs = 1, decay = 6.8, fmRatio = 2.0, fmIndex = 1.2)
        )

        SfxCue.DETENT_0 -> renderDetent(sr, 940.0, 2.38, 1.8)
        SfxCue.DETENT_1 -> renderDetent(sr, 1020.0, 2.52, 1.6)
        SfxCue.DETENT_2 -> renderDetent(sr, 890.0, 2.68, 2.0)
        SfxCue.DETENT_3 -> renderDetent(sr, 1110.0, 2.29, 1.5)
        SfxCue.DETENT_4 -> renderDetent(sr, 975.0, 2.61, 1.7)

        SfxCue.HOLD_SWAP -> mix(
            sr, 1.26, 0.0, 0, 0.72, 0.44, 0.36,
            Layer(Wave.NOISE_BP, 900.0, 2400.0, 68, 0, amp = 0.38, attackMs = 2, decay = 7.2, q = 0.50, panStart = -0.35, panEnd = 0.35),
            Layer(Wave.FM_METAL, 620.0, 930.0, 74, 6, amp = 0.36, attackMs = 1, decay = 8.4, fmRatio = 2.5, fmIndex = 1.6)
        )

        SfxCue.SFX_PREVIEW -> mix(
            sr, 1.32, 0.24, 210, 0.84, 0.44, 0.36,
            Layer(Wave.SUB_DROP, 190.0, 68.0, 120, 0, amp = 0.44, attackMs = 2, decay = 6.0),
            Layer(Wave.FM_METAL, 660.0, 880.0, 160, 0, amp = 0.42, attackMs = 1, decay = 5.4, fmRatio = 2.0, fmIndex = 1.6),
            Layer(Wave.NOISE_BP, 1200.0, 3600.0, 105, 0, amp = 0.28, attackMs = 4, decay = 5.6, q = 0.55)
        )

        // ==================== CLOSURE / END-RACE OUTCOMES ====================

        // BUSTED: Interceptor siren wail-down + colossal jail cell-door steel slam +
        // crisp handcuff double-clink + dark menacing brass horn drop + radio squelch-off!
        SfxCue.BUSTED_SLAM -> mix(
            sr, 1.56, 0.52, 920, 0.96, 0.62, 0.30,
            // Siren dying down (left -> center)
            Layer(Wave.SIREN_WAIL, 1180.0, 340.0, 680, 0, amp = 0.52, attackMs = 18, decay = 2.1, curve = 1.35,
                lfoHz = 5.8, lfoDepth = 0.14, panStart = -0.65, panEnd = 0.0,
                filter = FilterMode.BP, cutoff0 = 1400.0, cutoff1 = 620.0, q = 0.62),
            // Colossal steel cell-door slam at 190ms
            Layer(Wave.SUB_DROP, 175.0, 32.0, 560, 190, amp = 0.88, attackMs = 2, decay = 2.4),
            Layer(Wave.FM_METAL, 210.0, 84.0, 420, 190, amp = 0.68, attackMs = 1, decay = 3.2, fmRatio = 3.17, fmIndex = 4.6),
            Layer(Wave.FM_METAL, 435.0, 190.0, 360, 192, amp = 0.52, attackMs = 1, decay = 3.8, fmRatio = 2.41, fmIndex = 4.2, panStart = 0.15),
            Layer(Wave.DEBRIS, 600.0, 260.0, 320, 190, amp = 0.55, attackMs = 1, decay = 4.2, cutoff0 = 900.0, q = 0.52, density = 0.14),
            // Steel deadbolt rebound bounce after cell door slams
            Layer(Wave.FM_METAL, 310.0, 220.0, 95, 255, amp = 0.36, attackMs = 1, decay = 9.0, fmRatio = 2.91, fmIndex = 2.8, panStart = -0.10),
            // Handcuff double metallic clink
            Layer(Wave.FM_METAL, 2860.0, 2680.0, 95, 430, amp = 0.34, attackMs = 1, decay = 9.0, fmRatio = 1.71, fmIndex = 2.6, panStart = 0.32),
            Layer(Wave.FM_METAL, 3340.0, 3190.0, 105, 495, amp = 0.30, attackMs = 1, decay = 8.4, fmRatio = 1.54, fmIndex = 2.2, panStart = 0.36),
            // Menacing dark low-brass doom chord (D2 + Eb2 dissonant dread -> D2)
            Layer(Wave.BRASS_STACK, 73.4, 69.3, 1180, 220, amp = 0.58, attackMs = 45, decay = 1.9,
                filter = FilterMode.LP, cutoff0 = 1100.0, cutoff1 = 220.0, q = 0.56, panStart = -0.25, panEnd = 0.0),
            Layer(Wave.BRASS_STACK, 110.0, 103.8, 1080, 245, amp = 0.44, attackMs = 55, decay = 2.1,
                filter = FilterMode.LP, cutoff0 = 1280.0, cutoff1 = 260.0, q = 0.58, panStart = 0.25, panEnd = 0.0),
            // Authentic P25/MDC-1200 cruiser radio sign-off & hard squelch cut
            Layer(Wave.MDC_BURST, 1200.0, 1800.0, 72, 920, amp = 0.28, attackMs = 1, decay = 3.2,
                filter = FilterMode.BP, cutoff0 = 1550.0, cutoff1 = 1550.0, q = 0.45, panStart = -0.22, seedOffset = 41),
            Layer(Wave.RADIO_CRACKLE, 1500.0, 1200.0, 145, 975, amp = 0.32, attackMs = 1, decay = 5.4,
                filter = FilterMode.BP, cutoff0 = 1580.0, cutoff1 = 1320.0, q = 0.40, panStart = -0.22, lfoHz = 22.0, density = 0.14),
            Layer(Wave.FM_METAL, 1920.0, 1420.0, 24, 1095, amp = 0.24, attackMs = 1, decay = 18.0, fmRatio = 2.6, fmIndex = 2.1, panStart = -0.22)
        )

        // WRECKED: Catastrophic metallic crumple + shattering glass field + hissing steam + grim sub boom!
        SfxCue.WRECKED_CLOSE -> mix(
            sr, 1.62, 0.48, 820, 0.96, 0.56, 0.32,
            Layer(Wave.SUB_DROP, 165.0, 28.0, 620, 0, amp = 0.92, attackMs = 2, decay = 2.3),
            Layer(Wave.NOISE_LP, 1400.0, 160.0, 580, 0, amp = 0.72, attackMs = 2, decay = 2.7, cutoff0 = 1900.0, cutoff1 = 180.0, q = 0.65),
            // Twisting steel chassis crumple
            Layer(Wave.FM_METAL, 260.0, 76.0, 390, 8, amp = 0.64, attackMs = 2, decay = 3.2, fmRatio = 2.83, fmIndex = 5.4, panStart = -0.35, panEnd = 0.25),
            Layer(Wave.FM_METAL, 410.0, 130.0, 320, 55, amp = 0.48, attackMs = 3, decay = 3.9, fmRatio = 3.57, fmIndex = 4.6, panStart = 0.40, panEnd = -0.20),
            // Wide stereo shattering glass & flying debris scatter
            Layer(Wave.DEBRIS, 1800.0, 420.0, 680, 25, amp = 0.60, attackMs = 1, decay = 3.0, cutoff0 = 2600.0, q = 0.36, density = 0.12, panStart = -0.7, panEnd = 0.7, seedOffset = 9),
            Layer(Wave.DEBRIS, 2200.0, 620.0, 540, 140, amp = 0.44, attackMs = 1, decay = 3.6, cutoff0 = 3400.0, q = 0.32, density = 0.08, panStart = 0.7, panEnd = -0.5, seedOffset = 23),
            // Dying engine groan & radiator steam hiss
            Layer(Wave.NOISE_BP, 3400.0, 1800.0, 920, 210, amp = 0.38, attackMs = 45, decay = 2.2, q = 0.42, panStart = 0.15, panEnd = -0.15),
            Layer(Wave.BRASS_STACK, 110.0, 55.0, 860, 260, amp = 0.36, attackMs = 60, decay = 2.2,
                filter = FilterMode.LP, cutoff0 = 620.0, cutoff1 = 150.0, q = 0.65)
        )

        // 1ST PLACE / BOSS KO: Massive stadium detuned-brass triumph + air-horn + crowd wash + sparkle!
        SfxCue.VICTORY_FIRST -> mix(
            sr, 1.38, 0.46, 820, 0.94, 0.56, 0.34,
            // Stadium bass kick
            Layer(Wave.SUB_DROP, 145.0, 44.0, 280, 0, amp = 0.68, attackMs = 3, decay = 3.6),
            Layer(Wave.SUB_DROP, 155.0, 46.0, 360, 280, amp = 0.74, attackMs = 3, decay = 2.9),
            // Rising brass fanfare: D4 -> F#4 -> A4 -> grand D5+F#5+A5 chord!
            Layer(Wave.BRASS_STACK, 293.7, 293.7, 220, 0, amp = 0.44, attackMs = 12, decay = 3.4,
                filter = FilterMode.LP, cutoff0 = 850.0, cutoff1 = 3600.0, q = 0.56, panStart = -0.25),
            Layer(Wave.BRASS_STACK, 370.0, 370.0, 220, 100, amp = 0.44, attackMs = 12, decay = 3.4,
                filter = FilterMode.LP, cutoff0 = 950.0, cutoff1 = 3800.0, q = 0.56, panStart = 0.25),
            Layer(Wave.BRASS_STACK, 440.0, 440.0, 220, 195, amp = 0.46, attackMs = 12, decay = 3.2,
                filter = FilterMode.LP, cutoff0 = 1100.0, cutoff1 = 4200.0, q = 0.54, panStart = -0.15),
            // Final heroic D major chord held wide across stereo field
            Layer(Wave.BRASS_STACK, 293.7, 293.7, 940, 285, amp = 0.48, attackMs = 18, decay = 1.9,
                filter = FilterMode.LP, cutoff0 = 1800.0, cutoff1 = 4600.0, q = 0.58, panStart = -0.42),
            Layer(Wave.BRASS_STACK, 370.0, 370.0, 920, 295, amp = 0.40, attackMs = 18, decay = 2.0,
                filter = FilterMode.LP, cutoff0 = 1800.0, cutoff1 = 4600.0, q = 0.58, panStart = 0.42),
            Layer(Wave.BRASS_STACK, 440.0, 440.0, 920, 305, amp = 0.42, attackMs = 20, decay = 2.0,
                filter = FilterMode.LP, cutoff0 = 1900.0, cutoff1 = 4900.0, q = 0.58, panStart = -0.18),
            Layer(Wave.BRASS_STACK, 587.3, 587.3, 980, 315, amp = 0.46, attackMs = 22, decay = 1.8,
                filter = FilterMode.LP, cutoff0 = 2100.0, cutoff1 = 5400.0, q = 0.56, panStart = 0.18),
            // Crowd cheering swell wash
            Layer(Wave.NOISE_BP, 680.0, 1450.0, 1100, 180, amp = 0.34, attackMs = 140, decay = 1.9, q = 0.48, panStart = -0.4, panEnd = 0.4),
            // Golden championship FM sparkle chime
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 460, 320, amp = 0.30, attackMs = 2, decay = 3.2, fmRatio = 2.0, fmIndex = 1.1, panStart = -0.35),
            Layer(Wave.FM_METAL, 1760.0, 1760.0, 520, 410, amp = 0.28, attackMs = 2, decay = 3.0, fmRatio = 2.0, fmIndex = 1.0, panStart = 0.35)
        )

        SfxCue.VICTORY_PODIUM -> mix(
            sr, 1.32, 0.38, 580, 0.90, 0.50, 0.36,
            Layer(Wave.SUB_DROP, 140.0, 48.0, 220, 0, amp = 0.54, attackMs = 3, decay = 4.2),
            Layer(Wave.BRASS_STACK, 293.7, 293.7, 240, 0, amp = 0.42, attackMs = 12, decay = 3.5,
                filter = FilterMode.LP, cutoff0 = 900.0, cutoff1 = 3400.0, q = 0.60, panStart = -0.25),
            Layer(Wave.BRASS_STACK, 370.0, 370.0, 260, 110, amp = 0.42, attackMs = 12, decay = 3.4,
                filter = FilterMode.LP, cutoff0 = 1000.0, cutoff1 = 3600.0, q = 0.60, panStart = 0.25),
            Layer(Wave.BRASS_STACK, 440.0, 440.0, 620, 220, amp = 0.46, attackMs = 16, decay = 2.4,
                filter = FilterMode.LP, cutoff0 = 1500.0, cutoff1 = 4200.0, q = 0.58),
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 420, 230, amp = 0.28, attackMs = 2, decay = 3.6, fmRatio = 2.0, fmIndex = 1.2, panStart = 0.22),
            Layer(Wave.NOISE_BP, 760.0, 1300.0, 720, 120, amp = 0.24, attackMs = 110, decay = 2.2, q = 0.52)
        )

        SfxCue.FINISH_STANDARD -> mix(
            sr, 1.28, 0.30, 420, 0.84, 0.44, 0.36,
            Layer(Wave.SUB_DROP, 145.0, 56.0, 180, 0, amp = 0.46, attackMs = 3, decay = 4.6),
            Layer(Wave.FM_METAL, 440.0, 440.0, 240, 0, amp = 0.40, attackMs = 2, decay = 3.8, fmRatio = 2.0, fmIndex = 1.3, panStart = -0.2),
            Layer(Wave.FM_METAL, 554.4, 554.4, 260, 85, amp = 0.40, attackMs = 2, decay = 3.6, fmRatio = 2.0, fmIndex = 1.2, panStart = 0.2),
            Layer(Wave.BRASS_STACK, 329.6, 329.6, 480, 165, amp = 0.38, attackMs = 14, decay = 2.8,
                filter = FilterMode.LP, cutoff0 = 1100.0, cutoff1 = 3000.0, q = 0.62)
        )

        SfxCue.NEW_PB_STINGER -> mix(
            sr, 1.24, 0.40, 520, 0.82, 0.44, 0.36,
            Layer(Wave.FM_METAL, 880.0, 880.0, 260, 0, amp = 0.38, attackMs = 2, decay = 4.4, fmRatio = 2.0, fmIndex = 1.1, panStart = -0.35),
            Layer(Wave.FM_METAL, 1108.7, 1108.7, 280, 75, amp = 0.38, attackMs = 2, decay = 4.2, fmRatio = 2.0, fmIndex = 1.0, panStart = 0.0),
            Layer(Wave.FM_METAL, 1318.5, 1318.5, 320, 150, amp = 0.42, attackMs = 2, decay = 3.8, fmRatio = 2.0, fmIndex = 0.9, panStart = 0.35),
            Layer(Wave.FM_METAL, 1760.0, 1760.0, 480, 225, amp = 0.48, attackMs = 2, decay = 3.0, fmRatio = 2.0, fmIndex = 0.8)
        )

        // ==================== COMBAT, VEHICLE & WORLD FOLEY ====================

        SfxCue.RASH_PUNCH -> mix(
            sr, 1.56, 0.16, 120, 0.92, 0.44, 0.36,
            // Heavy chest thump + knuckle crack + leather snap
            Layer(Wave.SUB_DROP, 200.0, 44.0, 155, 0, amp = 0.82, attackMs = 1, decay = 5.4),
            Layer(Wave.NOISE_BP, 1400.0, 380.0, 85, 0, amp = 0.62, attackMs = 1, decay = 8.2, q = 0.50),
            Layer(Wave.NOISE_HP, 2600.0, 6200.0, 28, 0, amp = 0.44, attackMs = 1, decay = 15.0, q = 0.65),
            Layer(Wave.HOLLOW_TUBE, 310.0, 120.0, 95, 2, amp = 0.34, attackMs = 1, decay = 7.6)
        )

        SfxCue.RASH_KICK -> mix(
            sr, 1.60, 0.22, 175, 0.94, 0.44, 0.36,
            // Massive boot impact + steel frame dent
            Layer(Wave.SUB_DROP, 170.0, 36.0, 210, 0, amp = 0.90, attackMs = 1, decay = 4.6),
            Layer(Wave.NOISE_BP, 980.0, 260.0, 130, 0, amp = 0.66, attackMs = 1, decay = 6.2, q = 0.48),
            Layer(Wave.FM_METAL, 280.0, 135.0, 140, 4, amp = 0.42, attackMs = 1, decay = 6.4, fmRatio = 2.65, fmIndex = 3.2),
            Layer(Wave.DEBRIS, 1200.0, 520.0, 110, 6, amp = 0.32, attackMs = 1, decay = 7.0, cutoff0 = 1400.0, q = 0.45, density = 0.09)
        )

        SfxCue.RASH_CHAIN_CLANG -> mix(
            sr, 1.48, 0.28, 260, 0.92, 0.44, 0.36,
            // Air whip crack -> staggered steel chain link rattles + bright metallic ring
            Layer(Wave.NOISE_BP, 1200.0, 5200.0, 64, 0, amp = 0.42, attackMs = 2, decay = 7.8, q = 0.42, panStart = -0.35, panEnd = 0.35),
            Layer(Wave.FM_METAL, 1420.0, 1180.0, 165, 18, amp = 0.56, attackMs = 1, decay = 5.4, fmRatio = 2.71, fmIndex = 4.8, panStart = -0.18),
            Layer(Wave.FM_METAL, 2120.0, 1840.0, 145, 36, amp = 0.46, attackMs = 1, decay = 6.2, fmRatio = 3.19, fmIndex = 4.2, panStart = 0.24),
            Layer(Wave.FM_METAL, 1680.0, 1410.0, 120, 62, amp = 0.34, attackMs = 1, decay = 7.5, fmRatio = 2.27, fmIndex = 3.6, panStart = -0.12),
            Layer(Wave.SUB_DROP, 220.0, 82.0, 105, 18, amp = 0.44, attackMs = 1, decay = 6.6)
        )

        SfxCue.RASH_PIPE_SMASH -> mix(
            sr, 1.56, 0.34, 340, 0.94, 0.52, 0.36,
            // Iconic hollow resonant steel pipe clang + chest crunch!
            Layer(Wave.SUB_DROP, 185.0, 40.0, 220, 0, amp = 0.80, attackMs = 1, decay = 4.4),
            Layer(Wave.FM_METAL, 486.0, 452.0, 340, 0, amp = 0.68, attackMs = 1, decay = 3.2, fmRatio = 2.76, fmIndex = 4.9, panStart = -0.10),
            Layer(Wave.FM_METAL, 1082.0, 1020.0, 270, 2, amp = 0.44, attackMs = 1, decay = 4.0, fmRatio = 1.92, fmIndex = 3.2, panStart = 0.14),
            Layer(Wave.HOLLOW_TUBE, 610.0, 560.0, 290, 0, amp = 0.38, attackMs = 1, decay = 3.8,
                filter = FilterMode.BP, cutoff0 = 760.0, cutoff1 = 620.0, q = 0.24),
            Layer(Wave.DEBRIS, 1500.0, 700.0, 150, 0, amp = 0.38, attackMs = 1, decay = 6.4, cutoff0 = 1800.0, q = 0.42, density = 0.10)
        )

        SfxCue.RASH_NITRO -> mix(
            sr, 1.46, 0.28, 280, 0.92, 0.44, 0.36,
            // Bottle-valve hiss + jet turbine spool + deep roaring afterburner ignite
            Layer(Wave.NOISE_HP, 4500.0, 7800.0, 110, 0, amp = 0.44, attackMs = 2, decay = 6.0, q = 0.46),
            Layer(Wave.SUB_DROP, 160.0, 48.0, 280, 18, amp = 0.72, attackMs = 8, decay = 3.2),
            Layer(Wave.NOISE_BP, 320.0, 3800.0, 420, 10, amp = 0.66, attackMs = 20, decay = 2.6, q = 0.38, panStart = -0.45, panEnd = 0.45),
            Layer(Wave.BRASS_STACK, 110.0, 280.0, 380, 20, amp = 0.36, attackMs = 25, decay = 2.8,
                filter = FilterMode.LP, cutoff0 = 360.0, cutoff1 = 2900.0, q = 0.50),
            Layer(Wave.SINE, 520.0, 1480.0, 320, 0, amp = 0.24, attackMs = 24, decay = 3.1)
        )

        SfxCue.RASH_TAKEDOWN -> mix(
            sr, 1.62, 0.44, 640, 0.96, 0.56, 0.36,
            // Cinema-grade slow-mo takedown blast + twisting steel + triumphant spark ping!
            Layer(Wave.SUB_DROP, 190.0, 30.0, 480, 0, amp = 0.92, attackMs = 2, decay = 2.6),
            Layer(Wave.NOISE_LP, 1600.0, 220.0, 420, 0, amp = 0.66, attackMs = 2, decay = 3.0, cutoff0 = 2200.0, cutoff1 = 260.0, q = 0.62),
            Layer(Wave.FM_METAL, 340.0, 112.0, 310, 6, amp = 0.58, attackMs = 1, decay = 3.8, fmRatio = 3.04, fmIndex = 4.9, panStart = -0.3, panEnd = 0.3),
            Layer(Wave.DEBRIS, 1600.0, 500.0, 380, 10, amp = 0.52, attackMs = 1, decay = 3.6, cutoff0 = 2200.0, q = 0.38, density = 0.13),
            // Satisfying KO confirmation harmonic ping
            Layer(Wave.FM_METAL, 880.0, 880.0, 340, 120, amp = 0.36, attackMs = 2, decay = 3.4, fmRatio = 2.0, fmIndex = 1.2, panStart = -0.18),
            Layer(Wave.FM_METAL, 1318.5, 1318.5, 380, 165, amp = 0.34, attackMs = 2, decay = 3.2, fmRatio = 2.0, fmIndex = 1.0, panStart = 0.18)
        )

        SfxCue.RASH_NEAR_MISS -> mix(
            sr, 1.38, 0.24, 220, 0.88, 0.44, 0.36,
            // Intense stereo Doppler air-rip swoosh
            Layer(Wave.NOISE_BP, 320.0, 4600.0, 175, 0, amp = 0.62, attackMs = 22, decay = 3.2, q = 0.36, panStart = -0.85, panEnd = 0.0),
            Layer(Wave.NOISE_BP, 4600.0, 240.0, 220, 145, amp = 0.58, attackMs = 8, decay = 3.4, q = 0.38, panStart = 0.0, panEnd = 0.85),
            Layer(Wave.SUB_DROP, 180.0, 62.0, 180, 105, amp = 0.38, attackMs = 14, decay = 4.5, panStart = -0.4, panEnd = 0.4),
            Layer(Wave.WARM_TRI, 460.0, 195.0, 260, 85, amp = 0.22, attackMs = 28, decay = 3.8, panStart = -0.6, panEnd = 0.6)
        )

        SfxCue.RASH_CRASH -> mix(
            sr, 1.64, 0.40, 520, 0.96, 0.50, 0.36,
            Layer(Wave.SUB_DROP, 160.0, 30.0, 420, 0, amp = 0.90, attackMs = 1, decay = 2.9),
            Layer(Wave.NOISE_LP, 1800.0, 200.0, 440, 0, amp = 0.72, attackMs = 1, decay = 3.0, cutoff0 = 2400.0, cutoff1 = 220.0, q = 0.68),
            Layer(Wave.FM_METAL, 290.0, 96.0, 290, 4, amp = 0.60, attackMs = 1, decay = 3.8, fmRatio = 2.93, fmIndex = 5.1, panStart = -0.35, panEnd = 0.25),
            Layer(Wave.DEBRIS, 2000.0, 560.0, 420, 12, amp = 0.56, attackMs = 1, decay = 3.4, cutoff0 = 2800.0, q = 0.35, density = 0.14, panStart = -0.6, panEnd = 0.6, seedOffset = 7)
        )

        SfxCue.RASH_SIREN -> mix(
            sr, 1.44, 0.38, 440, 0.90, 0.48, 0.34,
            // Authentic Federal Signal / Whelen SmartSiren yelp sweep w/ subtle horn body & street Doppler
            Layer(Wave.SIREN_WAIL, 690.0, 1520.0, 460, 0, amp = 0.64, attackMs = 18, decay = 1.75, curve = 1.15,
                lfoHz = 3.8, lfoDepth = 0.06, panStart = -0.62, panEnd = 0.28,
                filter = FilterMode.BP, cutoff0 = 1250.0, cutoff1 = 2150.0, q = 0.46),
            Layer(Wave.SIREN_WAIL, 1520.0, 650.0, 460, 410, amp = 0.58, attackMs = 14, decay = 2.0, curve = 0.92,
                lfoHz = 4.2, lfoDepth = 0.06, panStart = 0.28, panEnd = -0.58,
                filter = FilterMode.BP, cutoff0 = 2050.0, cutoff1 = 1180.0, q = 0.48),
            // Low horn-speaker throat body (gives realistic street cruiser megaphone weight)
            Layer(Wave.HOLLOW_TUBE, 345.0, 740.0, 460, 0, amp = 0.20, attackMs = 24, decay = 2.2,
                filter = FilterMode.BP, cutoff0 = 620.0, cutoff1 = 1050.0, q = 0.55, panStart = -0.50, panEnd = 0.20),
            Layer(Wave.NOISE_BP, 900.0, 2200.0, 320, 120, amp = 0.14, attackMs = 40, decay = 3.4, q = 0.62, panStart = -0.60, panEnd = 0.55)
        )

        SfxCue.COUNTDOWN_TICK -> mix(
            sr, 1.28, 0.22, 190, 0.86, 0.44, 0.36,
            // Crisp F1 starting gantry light tone
            Layer(Wave.FM_METAL, 440.0, 440.0, 145, 0, amp = 0.56, attackMs = 2, decay = 6.2, fmRatio = 2.0, fmIndex = 1.4),
            Layer(Wave.BRASS_STACK, 220.0, 220.0, 120, 0, amp = 0.30, attackMs = 2, decay = 7.0,
                filter = FilterMode.LP, cutoff0 = 1400.0, cutoff1 = 720.0, q = 0.62),
            Layer(Wave.SUB_DROP, 200.0, 96.0, 90, 0, amp = 0.36, attackMs = 2, decay = 7.8)
        )

        SfxCue.COUNTDOWN_GO -> mix(
            sr, 1.48, 0.38, 460, 0.96, 0.52, 0.36,
            // Explosive green-light dual-horn blast + ignition punch!
            Layer(Wave.SUB_DROP, 210.0, 46.0, 320, 0, amp = 0.78, attackMs = 2, decay = 3.2),
            Layer(Wave.BRASS_STACK, 587.3, 587.3, 460, 0, amp = 0.56, attackMs = 6, decay = 2.6,
                filter = FilterMode.LP, cutoff0 = 2200.0, cutoff1 = 5200.0, q = 0.50, panStart = -0.35),
            Layer(Wave.BRASS_STACK, 880.0, 880.0, 490, 10, amp = 0.52, attackMs = 6, decay = 2.5,
                filter = FilterMode.LP, cutoff0 = 2400.0, cutoff1 = 5600.0, q = 0.50, panStart = 0.35),
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 360, 0, amp = 0.36, attackMs = 1, decay = 3.8, fmRatio = 2.0, fmIndex = 1.2),
            Layer(Wave.NOISE_BP, 900.0, 4800.0, 260, 0, amp = 0.38, attackMs = 6, decay = 3.8, q = 0.45)
        )

        SfxCue.SUSPENSION_LAND -> mix(
            sr, 1.46, 0.16, 120, 0.90, 0.44, 0.36,
            // Realistic hydraulic fork thud + rubber tire slap + spring groan
            Layer(Wave.SUB_DROP, 145.0, 38.0, 185, 0, amp = 0.86, attackMs = 2, decay = 5.0),
            Layer(Wave.NOISE_LP, 680.0, 140.0, 140, 0, amp = 0.52, attackMs = 2, decay = 6.2, cutoff0 = 820.0, cutoff1 = 160.0, q = 0.72),
            Layer(Wave.FM_METAL, 240.0, 165.0, 95, 16, amp = 0.24, attackMs = 4, decay = 7.8, fmRatio = 2.35, fmIndex = 2.1)
        )

        SfxCue.HORN_ALERT -> mix(
            sr, 1.40, 0.26, 240, 0.88, 0.44, 0.36,
            // Authentic dual-tone European car horn (410 Hz + 512 Hz)
            Layer(Wave.BRASS_STACK, 410.0, 404.0, 240, 0, amp = 0.50, attackMs = 8, decay = 2.8,
                filter = FilterMode.BP, cutoff0 = 1100.0, cutoff1 = 980.0, q = 0.48, panStart = -0.18),
            Layer(Wave.BRASS_STACK, 512.0, 505.0, 240, 0, amp = 0.46, attackMs = 8, decay = 2.8,
                filter = FilterMode.BP, cutoff0 = 1320.0, cutoff1 = 1180.0, q = 0.48, panStart = 0.18)
        )

        SfxCue.SLIPSTREAM_PASS -> mix(
            sr, 1.30, 0.24, 220, 0.82, 0.44, 0.36,
            Layer(Wave.NOISE_BP, 420.0, 3200.0, 210, 0, amp = 0.56, attackMs = 35, decay = 3.0, q = 0.40, panStart = -0.7, panEnd = 0.7),
            Layer(Wave.NOISE_BP, 2800.0, 360.0, 190, 140, amp = 0.46, attackMs = 12, decay = 3.4, q = 0.42, panStart = 0.6, panEnd = -0.6),
            Layer(Wave.WARM_TRI, 340.0, 620.0, 180, 30, amp = 0.18, attackMs = 30, decay = 3.8, panStart = -0.4, panEnd = 0.4)
        )

        SfxCue.WATER_SPLASH -> mix(
            sr, 1.34, 0.30, 320, 0.88, 0.44, 0.36,
            Layer(Wave.SUB_DROP, 180.0, 64.0, 130, 0, amp = 0.48, attackMs = 3, decay = 6.2),
            Layer(Wave.NOISE_BP, 700.0, 3600.0, 320, 0, amp = 0.64, attackMs = 10, decay = 3.0, q = 0.42, panStart = -0.6, panEnd = 0.6),
            Layer(Wave.DEBRIS, 2200.0, 4800.0, 340, 15, amp = 0.44, attackMs = 4, decay = 3.4, cutoff0 = 3200.0, q = 0.35, density = 0.14, panStart = 0.55, panEnd = -0.55)
        )

        SfxCue.AIR_LAUNCH -> mix(
            sr, 1.32, 0.28, 280, 0.86, 0.44, 0.36,
            Layer(Wave.SUB_DROP, 110.0, 220.0, 200, 0, amp = 0.42, attackMs = 8, decay = 3.6),
            Layer(Wave.NOISE_BP, 480.0, 3400.0, 290, 0, amp = 0.56, attackMs = 18, decay = 2.8, q = 0.40, panStart = -0.45, panEnd = 0.45),
            Layer(Wave.WARM_TRI, 240.0, 720.0, 240, 0, amp = 0.28, attackMs = 12, decay = 3.4)
        )

        SfxCue.TIRE_SCREECH -> mix(
            sr, 1.46, 0.24, 220, 0.86, 0.44, 0.36,
            Layer(Wave.TIRE_HOWL, 1080.0, 790.0, 340, 0, amp = 0.56, attackMs = 14, decay = 2.5,
                lfoHz = 11.5, lfoDepth = 0.06,
                filter = FilterMode.BP, cutoff0 = 1520.0, cutoff1 = 1080.0, q = 0.36, panStart = -0.35, panEnd = 0.35),
            Layer(Wave.NOISE_BP, 2200.0, 1400.0, 320, 0, amp = 0.34, attackMs = 10, decay = 2.8, q = 0.52)
        )

        SfxCue.RADAR_FLASH -> mix(
            sr, 1.36, 0.20, 180, 0.84, 0.44, 0.36,
            // Authentic DSLR camera shutter snap + electronic strobe capacitor whine
            Layer(Wave.FM_METAL, 2400.0, 1100.0, 36, 0, amp = 0.56, attackMs = 1, decay = 13.5, fmRatio = 3.1, fmIndex = 2.8),
            Layer(Wave.FM_METAL, 1900.0, 860.0, 34, 42, amp = 0.44, attackMs = 1, decay = 14.0, fmRatio = 2.8, fmIndex = 2.4),
            Layer(Wave.NOISE_HP, 3800.0, 7200.0, 26, 0, amp = 0.48, attackMs = 1, decay = 16.0, q = 0.6),
            Layer(Wave.SINE, 1650.0, 4800.0, 290, 28, amp = 0.26, attackMs = 24, decay = 3.6)
        )

        SfxCue.THUNDER_RUMBLE -> mix(
            sr, 1.48, 0.56, 1100, 0.94, 0.64, 0.28,
            // Sharp sky-crack followed by colossal rolling stereo thunder decay
            Layer(Wave.NOISE_HP, 3200.0, 800.0, 160, 0, amp = 0.58, attackMs = 2, decay = 5.0, q = 0.48, panStart = -0.3, panEnd = 0.3),
            Layer(Wave.SUB_DROP, 130.0, 28.0, 1050, 25, amp = 0.82, attackMs = 35, decay = 1.8),
            Layer(Wave.NOISE_LP, 540.0, 95.0, 1250, 20, amp = 0.72, attackMs = 55, decay = 1.7, cutoff0 = 620.0, cutoff1 = 110.0, q = 0.65, panStart = -0.65, panEnd = 0.65),
            Layer(Wave.NOISE_LP, 360.0, 75.0, 1080, 240, amp = 0.46, attackMs = 80, decay = 2.0, cutoff0 = 420.0, cutoff1 = 90.0, q = 0.72, panStart = 0.6, panEnd = -0.45)
        )

        // Standard Heat-1 / Cruiser Dispatch Radio Alert (NO speech — authentic Motorola/P25 hardware!)
        SfxCue.POLICE_ALERT, SfxCue.POLICE_RADIO_DISPATCH -> mix(
            sr, 1.52, 0.16, 150, 0.88, 0.34, 0.42,
            // 1. Hard PTT mic key-up click
            Layer(Wave.FM_METAL, 2100.0, 920.0, 18, 0, amp = 0.44, attackMs = 1, decay = 20.0, fmRatio = 2.7, fmIndex = 2.4, panStart = -0.22),
            // 2. Real MDC-1200 1200/1800 Hz FSK data burst preamble
            Layer(Wave.MDC_BURST, 1200.0, 1800.0, 108, 16, amp = 0.54, attackMs = 1, decay = 0.6,
                filter = FilterMode.BP, cutoff0 = 1520.0, cutoff1 = 1520.0, q = 0.42, panStart = -0.20, seedOffset = 17),
            // 3. Motorola trunked talk-permit triple chirp (1800 -> 910 -> 1800 Hz)
            Layer(Wave.SINE, 1800.0, 1800.0, 32, 134, amp = 0.46, attackMs = 1, decay = 2.8,
                filter = FilterMode.BP, cutoff0 = 1750.0, cutoff1 = 1750.0, q = 0.48, panStart = -0.20),
            Layer(Wave.SINE, 910.0, 910.0, 32, 170, amp = 0.40, attackMs = 1, decay = 2.8,
                filter = FilterMode.BP, cutoff0 = 1050.0, cutoff1 = 1050.0, q = 0.52, panStart = -0.20),
            Layer(Wave.SINE, 1800.0, 1800.0, 42, 206, amp = 0.48, attackMs = 1, decay = 2.5,
                filter = FilterMode.BP, cutoff0 = 1750.0, cutoff1 = 1750.0, q = 0.48, panStart = -0.20),
            // 4. Open-mic VHF band-limited carrier crackle (350–2900 Hz compressed cruiser radio bed!)
            Layer(Wave.RADIO_CRACKLE, 1500.0, 1400.0, 420, 250, amp = 0.42, attackMs = 6, decay = 1.1,
                filter = FilterMode.BP, cutoff0 = 1480.0, cutoff1 = 1620.0, q = 0.42, panStart = -0.18, panEnd = -0.06, lfoHz = 13.5, density = 0.14, seedOffset = 5),
            // Faint muffled siren bleed inside the distant cruiser radio speaker
            Layer(Wave.SIREN_WAIL, 860.0, 1280.0, 320, 280, amp = 0.14, attackMs = 35, decay = 2.2,
                filter = FilterMode.BP, cutoff0 = 1450.0, cutoff1 = 1650.0, q = 0.32, panStart = -0.16),
            // 5. Crisp Roger-beep + dead-key squelch tail crash ("bip-kshht-chk!")
            Layer(Wave.SINE, 1420.0, 1420.0, 38, 670, amp = 0.38, attackMs = 1, decay = 3.2,
                filter = FilterMode.BP, cutoff0 = 1500.0, cutoff1 = 1500.0, q = 0.50, panStart = -0.10),
            Layer(Wave.RADIO_CRACKLE, 2100.0, 1100.0, 78, 706, amp = 0.52, attackMs = 1, decay = 6.8,
                filter = FilterMode.BP, cutoff0 = 2200.0, cutoff1 = 1280.0, q = 0.36, panStart = -0.10, lfoHz = 28.0, density = 0.22, seedOffset = 9),
            Layer(Wave.FM_METAL, 1980.0, 1120.0, 22, 768, amp = 0.32, attackMs = 1, decay = 18.0, fmRatio = 2.9, fmIndex = 2.2, panStart = -0.10)
        )

        // Heat-2/3 Urgent Priority Emergency Radio Transmission
        SfxCue.POLICE_RADIO_URGENT -> mix(
            sr, 1.60, 0.18, 175, 0.92, 0.36, 0.40,
            // Priority paging double-alert tone (sharp Motorola Quick-Call urgency!)
            Layer(Wave.SINE, 1050.0, 1050.0, 72, 0, amp = 0.48, attackMs = 1, decay = 1.6,
                filter = FilterMode.BP, cutoff0 = 1200.0, cutoff1 = 1200.0, q = 0.44, panStart = -0.25),
            Layer(Wave.SINE, 1568.0, 1568.0, 72, 74, amp = 0.52, attackMs = 1, decay = 1.6,
                filter = FilterMode.BP, cutoff0 = 1600.0, cutoff1 = 1600.0, q = 0.44, panStart = -0.22),
            Layer(Wave.SINE, 1050.0, 1050.0, 62, 148, amp = 0.46, attackMs = 1, decay = 1.8,
                filter = FilterMode.BP, cutoff0 = 1200.0, cutoff1 = 1200.0, q = 0.44, panStart = -0.20),
            // Fast encrypted MDC-1200 burst
            Layer(Wave.MDC_BURST, 1200.0, 1800.0, 96, 214, amp = 0.56, attackMs = 1, decay = 0.7,
                filter = FilterMode.BP, cutoff0 = 1580.0, cutoff1 = 1580.0, q = 0.40, panStart = -0.16, seedOffset = 53),
            // Choppy urgent VHF carrier with multipath dropout crackles
            Layer(Wave.RADIO_CRACKLE, 1650.0, 1450.0, 500, 310, amp = 0.48, attackMs = 4, decay = 0.9,
                filter = FilterMode.BP, cutoff0 = 1550.0, cutoff1 = 1850.0, q = 0.38, panStart = -0.15, panEnd = 0.12, lfoHz = 18.5, density = 0.24, seedOffset = 29),
            // Audible interceptor siren bleeding into open dispatch mic
            Layer(Wave.SIREN_WAIL, 780.0, 1580.0, 260, 320, amp = 0.24, attackMs = 20, decay = 1.8,
                filter = FilterMode.BP, cutoff0 = 1480.0, cutoff1 = 1750.0, q = 0.30, panStart = -0.12),
            Layer(Wave.SIREN_WAIL, 1540.0, 740.0, 240, 560, amp = 0.22, attackMs = 14, decay = 2.0,
                filter = FilterMode.BP, cutoff0 = 1720.0, cutoff1 = 1380.0, q = 0.30, panStart = 0.08),
            // Hard mic-cut squelch tail
            Layer(Wave.RADIO_CRACKLE, 2400.0, 1100.0, 92, 810, amp = 0.56, attackMs = 1, decay = 6.2,
                filter = FilterMode.BP, cutoff0 = 2300.0, cutoff1 = 1250.0, q = 0.34, panStart = 0.10, lfoHz = 32.0, density = 0.28, seedOffset = 71),
            Layer(Wave.FM_METAL, 2240.0, 980.0, 24, 888, amp = 0.36, attackMs = 1, decay = 18.0, fmRatio = 3.1, fmIndex = 2.5, panStart = 0.10)
        )

        // Pursuit Evaded / Code 4 Sign-Off (cool Roger-beep + fading radio carrier + relieved shimmer)
        SfxCue.POLICE_EVADED, SfxCue.POLICE_RADIO_CLEAR -> mix(
            sr, 1.38, 0.28, 340, 0.84, 0.44, 0.38,
            // Brief MDC-1200 close-out burst
            Layer(Wave.MDC_BURST, 1200.0, 1800.0, 76, 0, amp = 0.34, attackMs = 1, decay = 1.4,
                filter = FilterMode.BP, cutoff0 = 1480.0, cutoff1 = 1480.0, q = 0.46, panStart = 0.14, seedOffset = 83),
            // Fading VHF carrier hush
            Layer(Wave.RADIO_CRACKLE, 1450.0, 1100.0, 260, 74, amp = 0.30, attackMs = 4, decay = 2.4,
                filter = FilterMode.BP, cutoff0 = 1460.0, cutoff1 = 1120.0, q = 0.44, panStart = 0.14, panEnd = 0.04, lfoHz = 9.5, density = 0.08, seedOffset = 12),
            // Clean double Roger-beep (Code 4 clear: 1180 -> 1580 Hz)
            Layer(Wave.SINE, 1180.0, 1180.0, 48, 325, amp = 0.40, attackMs = 1, decay = 3.6,
                filter = FilterMode.BP, cutoff0 = 1280.0, cutoff1 = 1280.0, q = 0.52, panStart = 0.06),
            Layer(Wave.SINE, 1580.0, 1580.0, 64, 382, amp = 0.44, attackMs = 1, decay = 3.2,
                filter = FilterMode.BP, cutoff0 = 1600.0, cutoff1 = 1600.0, q = 0.52, panStart = 0.06),
            // Soft squelch click-off + subtle triumphant major wash
            Layer(Wave.RADIO_CRACKLE, 1950.0, 1020.0, 58, 448, amp = 0.36, attackMs = 1, decay = 8.4,
                filter = FilterMode.BP, cutoff0 = 1900.0, cutoff1 = 1080.0, q = 0.40, panStart = 0.06),
            Layer(Wave.BRASS_STACK, 392.0, 392.0, 380, 340, amp = 0.24, attackMs = 28, decay = 3.0,
                filter = FilterMode.LP, cutoff0 = 860.0, cutoff1 = 2200.0, q = 0.65)
        )

        // Clean motorsport pit-wall telemetry beep for 75% final stretch
        SfxCue.FINAL_STRETCH_CHIRP -> mix(
            sr, 1.32, 0.22, 220, 0.84, 0.42, 0.38,
            Layer(Wave.FM_METAL, 1046.5, 1046.5, 58, 0, amp = 0.42, attackMs = 1, decay = 7.2, fmRatio = 2.0, fmIndex = 1.1, panStart = -0.18),
            Layer(Wave.FM_METAL, 1318.5, 1318.5, 58, 72, amp = 0.44, attackMs = 1, decay = 7.0, fmRatio = 2.0, fmIndex = 1.0, panStart = 0.0),
            Layer(Wave.FM_METAL, 1568.0, 1568.0, 140, 144, amp = 0.50, attackMs = 1, decay = 4.6, fmRatio = 2.0, fmIndex = 0.9, panStart = 0.18),
            Layer(Wave.SUB_DROP, 260.0, 110.0, 90, 144, amp = 0.26, attackMs = 2, decay = 7.2)
        )

        SfxCue.NITRO_PICKUP -> mix(
            sr, 1.36, 0.30, 310, 0.88, 0.44, 0.36,
            Layer(Wave.NOISE_BP, 1200.0, 5800.0, 160, 0, amp = 0.42, attackMs = 4, decay = 4.6, q = 0.40),
            Layer(Wave.BRASS_STACK, 392.0, 784.0, 220, 12, amp = 0.38, attackMs = 10, decay = 3.6,
                filter = FilterMode.LP, cutoff0 = 1100.0, cutoff1 = 4400.0, q = 0.52),
            Layer(Wave.FM_METAL, 1174.7, 1568.0, 240, 55, amp = 0.42, attackMs = 2, decay = 4.2, fmRatio = 2.0, fmIndex = 1.2)
        )

        SfxCue.HEALTH_PICKUP -> mix(
            sr, 1.26, 0.36, 420, 0.86, 0.44, 0.36,
            Layer(Wave.FM_METAL, 523.3, 523.3, 280, 0, amp = 0.38, attackMs = 8, decay = 3.6, fmRatio = 2.0, fmIndex = 0.9, panStart = -0.25),
            Layer(Wave.FM_METAL, 659.3, 659.3, 300, 65, amp = 0.38, attackMs = 8, decay = 3.5, fmRatio = 2.0, fmIndex = 0.8, panStart = 0.25),
            Layer(Wave.FM_METAL, 784.0, 784.0, 360, 130, amp = 0.42, attackMs = 8, decay = 3.1, fmRatio = 2.0, fmIndex = 0.8),
            Layer(Wave.SUB_DROP, 196.0, 98.0, 210, 0, amp = 0.28, attackMs = 12, decay = 4.4)
        )

        // Lose-Police / Heat-Drop stealth EMP sweep + crisp golden chime
        SfxCue.STEALTH_PICKUP -> mix(
            sr, 1.32, 0.36, 440, 0.88, 0.46, 0.38,
            Layer(Wave.NOISE_BP, 4400.0, 420.0, 260, 0, amp = 0.44, attackMs = 6, decay = 3.6, q = 0.34, panStart = -0.35, panEnd = 0.35),
            Layer(Wave.SUB_DROP, 240.0, 62.0, 220, 0, amp = 0.42, attackMs = 4, decay = 4.2),
            Layer(Wave.FM_METAL, 880.0, 1174.7, 220, 30, amp = 0.36, attackMs = 4, decay = 4.0, fmRatio = 1.5, fmIndex = 1.1, panStart = -0.20),
            Layer(Wave.FM_METAL, 1318.5, 1760.0, 290, 95, amp = 0.44, attackMs = 4, decay = 3.2, fmRatio = 2.0, fmIndex = 0.85, panStart = 0.20)
        )

        // Realistic double-transient ballistic gunshot w/ canyon barrier slapback reflections!
        SfxCue.GUNSHOT -> mix(
            sr, 1.72, 0.46, 560, 0.96, 0.56, 0.34,
            // 1. Sharp supersonic muzzle whip crack (< 22ms)
            Layer(Wave.NOISE_HP, 4800.0, 1800.0, 24, 0, amp = 0.88, attackMs = 1, decay = 13.5, q = 0.42),
            // 2. Chamber pressure transient pop (mid-band body punch)
            Layer(Wave.NOISE_BP, 2200.0, 680.0, 46, 1, amp = 0.78, attackMs = 1, decay = 10.5, q = 0.48),
            // 3. Heavy gunpowder sub boom
            Layer(Wave.SUB_DROP, 275.0, 38.0, 175, 0, amp = 0.90, attackMs = 1, decay = 5.6),
            Layer(Wave.NOISE_LP, 2600.0, 220.0, 210, 2, amp = 0.68, attackMs = 1, decay = 4.9, cutoff0 = 3100.0, cutoff1 = 260.0, q = 0.64),
            // 4. Discrete urban highway barrier slapback echoes (108ms & 218ms!)
            Layer(Wave.NOISE_LP, 1400.0, 280.0, 150, 108, amp = 0.34, attackMs = 4, decay = 5.2, cutoff0 = 1500.0, cutoff1 = 300.0, q = 0.66, panStart = -0.55, seedOffset = 31),
            Layer(Wave.NOISE_LP, 980.0, 210.0, 185, 218, amp = 0.24, attackMs = 6, decay = 4.6, cutoff0 = 1100.0, cutoff1 = 220.0, q = 0.70, panStart = 0.58, seedOffset = 67)
        )

        // Alternate caliber/distance gunfire blast so repeated shots feel organic & real!
        SfxCue.GUNSHOT_CRACK_ALT -> mix(
            sr, 1.70, 0.42, 500, 0.95, 0.52, 0.36,
            Layer(Wave.NOISE_HP, 5600.0, 2100.0, 20, 0, amp = 0.86, attackMs = 1, decay = 15.0, q = 0.40, seedOffset = 19),
            Layer(Wave.NOISE_BP, 2650.0, 740.0, 42, 1, amp = 0.76, attackMs = 1, decay = 11.2, q = 0.45, seedOffset = 23),
            Layer(Wave.SUB_DROP, 245.0, 44.0, 155, 0, amp = 0.86, attackMs = 1, decay = 6.2),
            Layer(Wave.NOISE_LP, 2900.0, 260.0, 185, 2, amp = 0.64, attackMs = 1, decay = 5.3, cutoff0 = 3400.0, cutoff1 = 290.0, q = 0.62, seedOffset = 37),
            // Slightly tighter opposite canyon reflections
            Layer(Wave.NOISE_LP, 1600.0, 320.0, 130, 92, amp = 0.32, attackMs = 3, decay = 5.6, cutoff0 = 1650.0, cutoff1 = 340.0, q = 0.64, panStart = 0.52, seedOffset = 43),
            Layer(Wave.NOISE_LP, 1080.0, 220.0, 165, 195, amp = 0.22, attackMs = 5, decay = 4.9, cutoff0 = 1180.0, cutoff1 = 240.0, q = 0.68, panStart = -0.54, seedOffset = 59)
        )

        // Visceral bullet hit: ballistic armor punch + steel plate deflection + spark debris!
        SfxCue.GUNSHOT_HIT -> mix(
            sr, 1.72, 0.38, 420, 0.96, 0.46, 0.36,
            Layer(Wave.SUB_DROP, 235.0, 34.0, 240, 0, amp = 0.94, attackMs = 1, decay = 4.2),
            Layer(Wave.NOISE_BP, 2400.0, 360.0, 145, 0, amp = 0.74, attackMs = 1, decay = 5.8, q = 0.48),
            // Punchy steel fairing crunch
            Layer(Wave.FM_METAL, 520.0, 180.0, 95, 2, amp = 0.48, attackMs = 1, decay = 7.4, fmRatio = 3.17, fmIndex = 4.2),
            // Tumbling deflected bullet whine
            Layer(Wave.RICOCHET_ZING, 2950.0, 680.0, 260, 14, amp = 0.56, attackMs = 1, decay = 4.2, curve = 0.68,
                fmRatio = 1.92, fmIndex = 2.8, lfoHz = 28.0, lfoDepth = 0.14, panStart = -0.32, panEnd = 0.68),
            Layer(Wave.DEBRIS, 2800.0, 1200.0, 160, 10, amp = 0.38, attackMs = 1, decay = 6.2, cutoff0 = 3200.0, q = 0.35, density = 0.12)
        )

        // Razor-sharp supersonic bullet flyby Doppler whiz (sweeps violently across stereo field!)
        SfxCue.BULLET_WHIZ_BY -> mix(
            sr, 1.54, 0.18, 160, 0.90, 0.38, 0.42,
            // Doppler N-wave shock zip
            Layer(Wave.NOISE_BP, 5200.0, 420.0, 185, 0, amp = 0.84, attackMs = 18, decay = 3.6, curve = 0.58,
                q = 0.24, panStart = -0.92, panEnd = 0.92, seedOffset = 11),
            // High supersonic whistling tail sweeping past ear
            Layer(Wave.RICOCHET_ZING, 3400.0, 560.0, 165, 10, amp = 0.46, attackMs = 12, decay = 4.4, curve = 0.62,
                fmRatio = 1.5, fmIndex = 1.1, lfoHz = 19.0, lfoDepth = 0.05, panStart = -0.88, panEnd = 0.88),
            // Microscopic air-rip sub thump right as shockwave crosses helmet
            Layer(Wave.SUB_DROP, 240.0, 68.0, 68, 52, amp = 0.32, attackMs = 4, decay = 9.0, panStart = -0.25, panEnd = 0.25)
        )

        // Iconic metallic bullet ricochet off guardrail/asphalt with tumbling zing & spark ticks
        SfxCue.BULLET_RICOCHET -> mix(
            sr, 1.48, 0.32, 340, 0.86, 0.48, 0.36,
            // Razor steel strike tick
            Layer(Wave.FM_METAL, 4200.0, 1900.0, 26, 0, amp = 0.52, attackMs = 1, decay = 15.0, fmRatio = 2.71, fmIndex = 3.6, panStart = -0.22),
            // Spinning lead bullet flying away
            Layer(Wave.RICOCHET_ZING, 3250.0, 540.0, 310, 6, amp = 0.68, attackMs = 2, decay = 3.6, curve = 0.72,
                fmRatio = 1.84, fmIndex = 2.6, lfoHz = 31.0, lfoDepth = 0.16, panStart = -0.20, panEnd = 0.78),
            Layer(Wave.DEBRIS, 3400.0, 1400.0, 110, 4, amp = 0.30, attackMs = 1, decay = 7.4, cutoff0 = 3800.0, q = 0.32, density = 0.10, panStart = -0.18, panEnd = 0.35)
        )

        // Tiny hyper-realistic spent brass shell casing bouncing on asphalt (gravity decay intervals!)
        SfxCue.SHELL_CASING_CLINK -> mix(
            sr, 1.24, 0.22, 180, 0.68, 0.42, 0.38,
            Layer(Wave.FM_METAL, 4820.0, 4640.0, 34, 0, amp = 0.52, attackMs = 1, decay = 14.5, fmRatio = 2.13, fmIndex = 1.4, panStart = -0.35),
            Layer(Wave.FM_METAL, 5140.0, 4980.0, 28, 138, amp = 0.36, attackMs = 1, decay = 16.0, fmRatio = 2.27, fmIndex = 1.3, panStart = -0.26),
            Layer(Wave.FM_METAL, 4980.0, 4860.0, 24, 228, amp = 0.24, attackMs = 1, decay = 17.5, fmRatio = 2.19, fmIndex = 1.2, panStart = -0.18),
            Layer(Wave.FM_METAL, 5360.0, 5220.0, 18, 286, amp = 0.15, attackMs = 1, decay = 20.0, fmRatio = 2.31, fmIndex = 1.1, panStart = -0.12)
        )

        SfxCue.COINCIDENCE_ROLL -> mix(
            sr, 1.28, 0.22, 180, 0.78, 0.44, 0.36,
            Layer(Wave.FM_METAL, 660.0, 660.0, 42, 0, amp = 0.38, attackMs = 1, decay = 12.0, fmRatio = 2.4, fmIndex = 1.8, panStart = -0.3),
            Layer(Wave.FM_METAL, 740.0, 740.0, 42, 46, amp = 0.40, attackMs = 1, decay = 12.0, fmRatio = 2.4, fmIndex = 1.8, panStart = -0.1),
            Layer(Wave.FM_METAL, 880.0, 880.0, 42, 90, amp = 0.42, attackMs = 1, decay = 12.0, fmRatio = 2.4, fmIndex = 1.8, panStart = 0.1),
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 130, 132, amp = 0.48, attackMs = 1, decay = 6.2, fmRatio = 2.0, fmIndex = 1.3, panStart = 0.28)
        )

        // Subtle dual-tone automotive GPS recalculating chime
        SfxCue.GPS_REROUTE_CHIME -> mix(
            sr, 1.24, 0.24, 210, 0.76, 0.42, 0.38,
            Layer(Wave.WARM_TRI, 784.0, 784.0, 72, 0, amp = 0.44, attackMs = 4, decay = 7.2, panStart = 0.18),
            Layer(Wave.WARM_TRI, 587.3, 587.3, 145, 76, amp = 0.48, attackMs = 4, decay = 4.8, panStart = 0.24),
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 120, 76, amp = 0.22, attackMs = 2, decay = 6.0, fmRatio = 2.0, fmIndex = 0.8, panStart = 0.24)
        )

        // Crisp high-energy motorsport lap/sector completion triad
        SfxCue.LAP_COMPLETE_CHORD -> mix(
            sr, 1.34, 0.36, 440, 0.88, 0.48, 0.36,
            Layer(Wave.SUB_DROP, 165.0, 56.0, 180, 0, amp = 0.48, attackMs = 2, decay = 4.4),
            Layer(Wave.FM_METAL, 587.3, 587.3, 210, 0, amp = 0.42, attackMs = 2, decay = 4.0, fmRatio = 2.0, fmIndex = 1.2, panStart = -0.25),
            Layer(Wave.FM_METAL, 880.0, 880.0, 240, 55, amp = 0.44, attackMs = 2, decay = 3.8, fmRatio = 2.0, fmIndex = 1.1, panStart = 0.20),
            Layer(Wave.FM_METAL, 1174.7, 1174.7, 360, 110, amp = 0.50, attackMs = 2, decay = 3.1, fmRatio = 2.0, fmIndex = 1.0, panStart = 0.0),
            Layer(Wave.BRASS_STACK, 293.7, 293.7, 380, 105, amp = 0.28, attackMs = 14, decay = 3.0,
                filter = FilterMode.LP, cutoff0 = 1200.0, cutoff1 = 3600.0, q = 0.60)
        )

        // Tense high-urgency radar/busted warning pulse
        SfxCue.BUSTED_WARNING_BEEP -> mix(
            sr, 1.42, 0.16, 140, 0.84, 0.40, 0.38,
            Layer(Wave.SINE, 1640.0, 1580.0, 62, 0, amp = 0.52, attackMs = 1, decay = 6.2),
            Layer(Wave.FM_METAL, 820.0, 790.0, 68, 0, amp = 0.36, attackMs = 1, decay = 7.4, fmRatio = 2.4, fmIndex = 1.8),
            Layer(Wave.SUB_DROP, 145.0, 74.0, 58, 0, amp = 0.34, attackMs = 1, decay = 8.5)
        )
    }

    private fun renderDifficultyCue(sr: Int, baseHz: Double, grit: Double, drive: Double): ShortArray = mix(
        sr, drive, 0.18 + grit * 0.16, 140 + (grit * 140).toInt(), 0.78, 0.44, 0.36,
        Layer(Wave.SUB_DROP, baseHz * 0.55, baseHz * 0.24, 90, 0, amp = 0.40 + grit * 0.24, attackMs = 2, decay = 6.8),
        Layer(Wave.FM_METAL, baseHz, baseHz * (1.0 + grit * 0.08), 110, 0, amp = 0.44, attackMs = 1, decay = 6.8,
            fmRatio = 2.0 + grit * 0.85, fmIndex = 1.3 + grit * 2.2),
        Layer(Wave.BRASS_STACK, baseHz * 0.5, baseHz * 0.5, 130, 6, amp = 0.18 + grit * 0.26, attackMs = 6, decay = 5.4,
            filter = FilterMode.LP, cutoff0 = 900.0 + grit * 1200.0, cutoff1 = 420.0 + grit * 600.0, q = 0.55)
    )

    private fun renderDetent(sr: Int, hz: Double, fmRatio: Double, fmIdx: Double): ShortArray = mix(
        sr, 1.22, 0.0, 0, 0.64, 0.44, 0.36,
        Layer(Wave.FM_METAL, hz, hz * 0.62, 26, 0, amp = 0.48, attackMs = 1, decay = 15.0, fmRatio = fmRatio, fmIndex = fmIdx),
        Layer(Wave.NOISE_HP, 2800.0, 5200.0, 14, 0, amp = 0.24, attackMs = 1, decay = 20.0, q = 0.7)
    )
}
