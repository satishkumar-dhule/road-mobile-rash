package com.satishkumardhule.apexrash.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.satishkumardhule.apexrash.rash.EngineConfig
import com.satishkumardhule.apexrash.rash.EngineSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Unified true-stereo real-time DSP audio engine for Road Slam.
 *
 * Single THREAD_PRIORITY_AUDIO stereo stream (24 kHz, 512 frames ≈ 21 ms latency) mixing:
 * - Up to 12 concurrent voices supporting BOTH true-stereo interleaved Foley/stingers
 *   (from [SfxRenderer]) and mono crank-angle engine blips with equal-power panning.
 * - Real-time crank-angle combustion synthesizer for 10 distinct motorcycle architectures
 *   (1-cyl CVT, 450 single thumper, 270°/360° parallel twins, 2-stroke twin, 120° inline-3,
 *   45° V-twin big-bang lope, flat-6 boxer, 90° V4 crossplane, and 16.5K inline-4 screamer).
 * - Continuous environmental & surface Foley beds: asphalt roar, gravel/dirt rattle, wet spray,
 *   monsoon rainfall, tire scrub/drift howl, airborne wind whistle, chopper rotor wash,
 *   and visceral low-HP heartbeat.
 * - Master bus processing: slow-mo low-pass time-warp sweep, impact sidechain ducking,
 *   stereo ping-pong tunnel slapback delay, and soft-knee tanh limiting.
 */
class SoundEffects(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 24000
    private val chunkFrames = 512 // ~21.3ms ultra-responsive stereo mixing buffer
    private val maxVoices = 12
    private val cueCooldownMs = 26L
    private val idleShutdownChunks = 180 // ~3.8s warm keep-alive before parking thread

    @Volatile var soundEnabled: Boolean = true
    @Volatile var engineEnabled: Boolean = true
    @Volatile var hapticsEnabled: Boolean = true
    @Volatile var sfxVolume: Float = 0.85f
    @Volatile var engineVolume: Float = 0.80f
    @Volatile var hapticIntensity: Float = 0.85f

    // Shared AudioFocus & Lifecycle pause state
    @Volatile var audioFocusPaused: Boolean = false
    @Volatile var lifecyclePaused: Boolean = false
    @Volatile var audioFocusDuckFactor: Float = 1.0f
    @Volatile var onImpactDuck: ((Float) -> Unit)? = null
    @Volatile private var released: Boolean = false

    private val isPlaybackPaused: Boolean
        get() = audioFocusPaused || lifecyclePaused

    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    private val audioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }

    private val stereoFormat: AudioFormat by lazy {
        AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
            .build()
    }

    private val minBufferBytes: Int by lazy {
        val chunkBytes = chunkFrames * 4
        val hwMin = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).let { if (it > 0) it else chunkBytes * 4 }
        val target = hwMin.coerceAtLeast(chunkBytes * 6)
        ((target + chunkBytes - 1) / chunkBytes) * chunkBytes
    }

    // Lock-free / array-indexed PCM caches (zero HashMap/List churn!)
    private val cueCount = SfxCue.entries.size
    private val archCount = EngineConfig.entries.size
    private val pcmCacheLock = Any()
    private val pcmCache = arrayOfNulls<ShortArray>(cueCount)
    private val previewPcmCache = arrayOfNulls<ShortArray>(archCount)
    private val upshiftPcmCache = arrayOfNulls<ShortArray>(archCount)
    private val lastCueMs = LongArray(cueCount)
    private val lastArchPopMs = LongArray(archCount)

    // Fixed stereo voice pool for zero-allocation mixing
    private class SfxVoice {
        @Volatile var active = false
        var pcm: ShortArray = EMPTY_PCM
        var isStereo = false
        var pos = 0.0
        var rate = 1.0
        var gain = 1.0f
        var panStart = 0.0f
        var panEnd = 0.0f
        var priority = 0
        var startTimeMs = 0L
    }

    private val voiceLock = Any()
    private val voices = Array(maxVoices) { SfxVoice() }
    private val jitterCounter = AtomicInteger(0)

    // Dedicated mixer thread lifecycle
    private val threadLock = Object()
    private var mixerThread: Thread? = null

    @Volatile private var hapticLockUntilMs: Long = 0L
    @Volatile private var hapticLockPriority: Int = 0
    @Volatile private var lastSfxPreviewMs: Long = 0L
    @Volatile private var lastEnginePreviewMs: Long = 0L
    @Volatile private var lastHapticPreviewMs: Long = 0L

    // Real-time vehicle + environment + surface Foley telemetry state
    @Volatile private var engineActive = false
    @Volatile private var engineRpm = 0.2f
    @Volatile private var engineNitro = false
    @Volatile private var engineTunnel = false
    @Volatile private var engineGear = 1
    @Volatile private var engineChopper = false
    @Volatile private var engineLowHp = false
    @Volatile private var engineSpeedFrac = 0.0f
    @Volatile private var engineLean = 0.0f
    @Volatile private var engineTireSlip = 0.0f
    @Volatile private var engineBraking = false
    @Volatile private var engineOffRoad = false
    @Volatile private var engineRain = 0.0f
    @Volatile private var engineWet = false
    @Volatile private var engineAirborne = false
    @Volatile private var engineSlowMo = false
    @Volatile private var engineSpec: EngineSpec = EngineSpec()

    // Pending sidechain duck pulse injected from impact triggers
    @Volatile private var pendingImpactDuck = 0.0f

    init {
        // Prewarm critical Home, UI, Modal Closure, Launch, Busted, Wrecked & Victory cues off-thread
        // so the very first tap, close, bust, or victory fires with zero render latency.
        scope.launch {
            val priorityCues = arrayOf(
                SfxCue.APP_BOOT_STINGER,
                SfxCue.NAV_OPEN,
                SfxCue.NAV_BACK,
                SfxCue.MODAL_OPEN,
                SfxCue.MODAL_CLOSE,
                SfxCue.TAB_CLICK,
                SfxCue.RACE_LAUNCH,
                SfxCue.PAUSE_IN,
                SfxCue.PAUSE_OUT,
                SfxCue.GARAGE_SELECT,
                SfxCue.GARAGE_EQUIP,
                SfxCue.GARAGE_PURCHASE,
                SfxCue.COUNTDOWN_TICK,
                SfxCue.COUNTDOWN_GO,
                SfxCue.BUSTED_SLAM,
                SfxCue.WRECKED_CLOSE,
                SfxCue.VICTORY_FIRST,
                SfxCue.VICTORY_PODIUM,
                SfxCue.FINISH_STANDARD,
                SfxCue.POLICE_RADIO_DISPATCH,
                SfxCue.POLICE_RADIO_URGENT,
                SfxCue.POLICE_RADIO_CLEAR,
                SfxCue.FINAL_STRETCH_CHIRP,
                SfxCue.GUNSHOT,
                SfxCue.GUNSHOT_CRACK_ALT,
                SfxCue.GUNSHOT_HIT,
                SfxCue.BULLET_WHIZ_BY,
                SfxCue.BULLET_RICOCHET,
                SfxCue.SHELL_CASING_CLINK,
                SfxCue.RASH_SIREN,
                SfxCue.RASH_NITRO,
                SfxCue.RASH_TAKEDOWN,
                SfxCue.NITRO_PICKUP,
                SfxCue.HEALTH_PICKUP,
                SfxCue.STEALTH_PICKUP,
                SfxCue.GPS_REROUTE_CHIME,
                SfxCue.LAP_COMPLETE_CHORD,
                SfxCue.BUSTED_WARNING_BEEP
            )
            for (cue in priorityCues) {
                if (released) return@launch
                val ord = cue.ordinal
                val exists = synchronized(pcmCacheLock) { pcmCache[ord] != null }
                if (!exists) {
                    val rendered = SfxRenderer.render(cue, sampleRate)
                    synchronized(pcmCacheLock) {
                        if (!released && pcmCache[ord] == null) pcmCache[ord] = rendered
                    }
                }
            }
        }
    }

    // --- Home, Navigation, Modal Closure & UI Sound Design ---

    /** Warm garage-ignition arrival stinger when entering the app home screen. */
    fun playAppBoot() {
        playCue(SfxCue.APP_BOOT_STINGER, pan = 0f, pitchJitter = 0f, gainScale = 0.88f, priority = 2)
    }

    /** Sleek rising air-swoosh + precision detent when opening Garage/Tracks/Profile. */
    fun playNavOpen() {
        playCue(SfxCue.NAV_OPEN, pan = 0f, pitchJitter = 0.02f, gainScale = 0.84f, priority = 1)
        vibrate(10, priority = 0)
    }

    /** Falling damped air-swoosh + low mechanical return click when going back home. */
    fun playNavBack() {
        playCue(SfxCue.NAV_BACK, pan = 0f, pitchJitter = 0.02f, gainScale = 0.86f, priority = 1)
        vibrate(10, priority = 0)
    }

    /** Crisp shutter reveal + subtle chime when opening Settings or Controls modal. */
    fun playModalOpen() {
        playCue(SfxCue.MODAL_OPEN, pan = 0f, pitchJitter = 0.015f, gainScale = 0.86f, priority = 1)
        vibrate(12, priority = 0)
    }

    /** Tactile pneumatic latch closure thud when dismissing/closing any modal or sheet. */
    fun playModalClose() {
        playCue(SfxCue.MODAL_CLOSE, pan = 0f, pitchJitter = 0.015f, gainScale = 0.92f, priority = 2)
        vibrate(16, priority = 1)
    }

    /** Sharp anodized toggle click for tabs and switches. */
    fun playTabClick() {
        playCue(SfxCue.TAB_CLICK, pan = 0f, pitchJitter = 0.03f, gainScale = 0.78f, priority = 1)
        vibrate(8, priority = 0)
    }

    /** Pitch-escalating difficulty lock-in click (0 = CHILL warm -> 4 = APEX fierce). */
    fun playDifficultyStep(tier: Int) {
        val cue = DIFFICULTY_CUES[tier.coerceIn(0, DIFFICULTY_CUES.lastIndex)]
        playCue(cue, pan = 0f, pitchJitter = 0.01f, gainScale = 0.90f, priority = 2)
        vibrate((12 + tier * 3).toLong(), priority = 1)
    }

    /** Explosive ignition starter + rising power chord + sub drop when hitting RACE! */
    fun playRaceLaunch() {
        playCue(SfxCue.RACE_LAUNCH, pan = 0f, pitchJitter = 0f, gainScale = 1.0f, priority = 3)
        triggerImpactDuck(0.42f)
        vibrate(46, priority = 2)
    }

    fun playGarageSelect() {
        playCue(SfxCue.GARAGE_SELECT, pan = 0f, pitchJitter = 0.025f, gainScale = 0.85f, priority = 1)
        vibrate(11, priority = 0)
    }

    fun playGarageEquip() {
        playCue(SfxCue.GARAGE_EQUIP, pan = 0f, pitchJitter = 0.02f, gainScale = 0.92f, priority = 2)
        vibrate(22, priority = 1)
    }

    fun playGaragePurchase() {
        playCue(SfxCue.GARAGE_PURCHASE, pan = 0f, pitchJitter = 0f, gainScale = 0.98f, priority = 3)
        triggerImpactDuck(0.28f)
        vibrate(42, priority = 2)
    }

    /** Distinct mechanical shutter-drop (pause) and bright pneumatic release (resume). */
    fun playPauseToggle(paused: Boolean) {
        playCue(
            if (paused) SfxCue.PAUSE_IN else SfxCue.PAUSE_OUT,
            pan = 0f,
            pitchJitter = 0f,
            gainScale = 0.92f,
            priority = 2
        )
        vibrate(if (paused) 22 else 14, priority = 1)
    }

    fun setEngineSpec(spec: EngineSpec) {
        engineSpec = spec
    }

    fun playUpgrade() {
        playCue(SfxCue.UPGRADE, pan = 0f, pitchJitter = 0f, priority = 2)
        vibrate(34, priority = 1)
    }

    fun playErrorSoft() {
        playCue(SfxCue.ERROR_SOFT, pan = 0f, pitchJitter = 0f, priority = 1)
        vibrate(22, priority = 0)
    }

    fun playDetentTick() {
        val cue = DETENT_CUES[(jitterCounter.getAndIncrement() and 0x7FFFFFFF) % DETENT_CUES.size]
        playCue(cue, pan = 0f, pitchJitter = 0.03f, gainScale = 0.72f, priority = 0)
        vibrate(8, priority = 0)
    }

    fun playHoldSwap() {
        playCue(SfxCue.HOLD_SWAP, pan = 0f, pitchJitter = 0.02f, priority = 1)
        vibrate(12, priority = 0)
    }

    fun playSfxPreview() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSfxPreviewMs < 110L) return
        lastSfxPreviewMs = now
        playCue(SfxCue.SFX_PREVIEW, pan = 0f, pitchJitter = 0.02f, priority = 1)
    }

    fun playEnginePreview() {
        playBikeEnginePreview(engineSpec)
    }

    /** Plays a stereo-centered crank-angle throttle-blip rev synthesized for [spec]. */
    fun playBikeEnginePreview(spec: EngineSpec) {
        val now = SystemClock.elapsedRealtime()
        if (!engineEnabled || released || audioFocusPaused || now - lastEnginePreviewMs < 170L) return
        lastEnginePreviewMs = now
        val vol = engineVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        val ord = spec.config.ordinal
        val cached = synchronized(pcmCacheLock) { previewPcmCache[ord] }
        if (cached != null) {
            enqueueVoice(cached, isStereo = false, gain = vol, panStart = 0f, panEnd = 0f, rate = 1.0, priority = 2)
        } else {
            scope.launch {
                val rendered = CombustionSynth.renderRevBlip(spec, sampleRate)
                synchronized(pcmCacheLock) { if (!released) previewPcmCache[ord] = rendered }
                if (!released) {
                    enqueueVoice(rendered, isStereo = false, gain = vol, panStart = 0f, panEnd = 0f, rate = 1.0, priority = 2)
                }
            }
        }
    }

    /** Quick combat/impact preview for the Settings soundboard. */
    fun playPreviewImpact() {
        playCue(SfxCue.RASH_PIPE_SMASH, pan = -0.25f, panEnd = 0.2f, pitchJitter = 0.04f, priority = 2)
        triggerImpactDuck(0.55f)
        vibrate(42, priority = 2)
    }

    /** Quick sweeping interceptor siren preview for the Settings soundboard. */
    fun playPreviewSiren() {
        playCue(SfxCue.RASH_SIREN, pan = -0.45f, panEnd = 0.45f, pitchJitter = 0.0f, priority = 2)
        vibrate(18, priority = 1)
    }

    /** Dramatic BUSTED cell-door slam preview for the Settings soundboard. */
    fun playPreviewBusted() {
        playBustedClosure()
    }

    /** Grand victory brass fanfare preview for the Settings soundboard. */
    fun playPreviewVictory() {
        playVictoryClosure(place = 1, isBossDefeated = false, isNewBest = false)
    }

    /** Realistic Motorola/P25 police dispatch radio preview (MDC-1200 + VHF crackle + siren bleed). */
    fun playPreviewRadio() {
        playPoliceRadio(level = 2)
    }

    /** Hyper-realistic ballistic preview: muzzle crack + supersonic whiz + ricochet + brass casing clink. */
    fun playPreviewBullet() {
        if (!soundEnabled || released || audioFocusPaused) return
        val side = if ((jitterCounter.getAndIncrement() and 1) == 0) -0.72f else 0.72f
        playGunshot(isHit = false, pan = side, forceRicochet = true)
    }

    fun playHapticPreview() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastHapticPreviewMs < 120L) return
        lastHapticPreviewMs = now
        vibrate(24, priority = 1)
    }

    // --- End-Race Closure Outcomes ---

    /** Brutal siren wail-down + colossal jail cell-door slam + handcuffs + doom brass + radio shutoff. */
    fun playBustedClosure() {
        playCue(SfxCue.BUSTED_SLAM, pan = 0f, pitchJitter = 0f, gainScale = 1.08f, priority = 4)
        triggerImpactDuck(0.95f)
        vibrate(110, priority = 3)
    }

    /** Catastrophic metallic crumple + wide-stereo shattering glass + radiator steam + grim sub boom. */
    fun playWreckedClosure() {
        playCue(SfxCue.WRECKED_CLOSE, pan = 0f, pitchJitter = 0f, gainScale = 1.08f, priority = 4)
        triggerImpactDuck(0.95f)
        vibrate(120, priority = 3)
    }

    /** Tiered checkered-flag victory celebration with optional new personal-best crystal shimmer. */
    fun playVictoryClosure(place: Int, isBossDefeated: Boolean = false, isNewBest: Boolean = false) {
        val cue = when {
            place == 1 || isBossDefeated -> SfxCue.VICTORY_FIRST
            place in 2..3 -> SfxCue.VICTORY_PODIUM
            else -> SfxCue.FINISH_STANDARD
        }
        playCue(cue, pan = 0f, pitchJitter = 0f, gainScale = 1.05f, priority = 4)
        triggerImpactDuck(0.50f)
        vibrate(if (place == 1 || isBossDefeated) 88 else 56, priority = 3)
        if (isNewBest) {
            scope.launch {
                delay(420L)
                if (!released) {
                    playCue(SfxCue.NEW_PB_STINGER, pan = 0f, pitchJitter = 0f, gainScale = 0.88f, priority = 3)
                }
            }
        }
    }

    fun playRashFinish() {
        playVictoryClosure(place = 1, isBossDefeated = false, isNewBest = false)
    }

    // --- Road Slam Combat, Spatial Foley & Environmental Impacts ---

    fun playRashPunch(pan: Float = 0f) {
        playCue(SfxCue.RASH_PUNCH, pan = pan, pitchJitter = 0.07f, priority = 2)
        triggerImpactDuck(0.30f)
        vibrate(30, priority = 2)
    }

    fun playRashChainClang(pan: Float = 0f) {
        playCue(SfxCue.RASH_CHAIN_CLANG, pan = pan, pitchJitter = 0.06f, priority = 2)
        triggerImpactDuck(0.34f)
        vibrate(36, priority = 2)
    }

    fun playRashPipeSmash(pan: Float = 0f) {
        playCue(SfxCue.RASH_PIPE_SMASH, pan = pan, pitchJitter = 0.05f, priority = 2)
        triggerImpactDuck(0.46f)
        vibrate(48, priority = 2)
    }

    fun playRashKick(pan: Float = 0f) {
        playCue(SfxCue.RASH_KICK, pan = pan, pitchJitter = 0.06f, priority = 2)
        triggerImpactDuck(0.38f)
        vibrate(34, priority = 2)
    }

    fun playRashNitro() {
        playCue(SfxCue.RASH_NITRO, pan = 0f, pitchJitter = 0.03f, priority = 2)
        triggerImpactDuck(0.24f)
        vibrate(38, priority = 1)
    }

    fun playRashTakedown(pan: Float = 0f) {
        playCue(SfxCue.RASH_TAKEDOWN, pan = pan * 0.65f, panEnd = pan * 0.15f, pitchJitter = 0.04f, priority = 3)
        triggerImpactDuck(0.76f)
        vibrate(72, priority = 3)
    }

    /** Doppler-sweeping near-miss wind whoosh across the stereo field. */
    fun playRashNearMiss(pan: Float = 0f) {
        val side = if (abs(pan) < 0.08f) {
            if ((jitterCounter.getAndIncrement() and 1) == 0) -0.5f else 0.5f
        } else {
            (pan * 0.55f).coerceIn(-0.65f, 0.65f)
        }
        playCue(
            SfxCue.RASH_NEAR_MISS,
            pan = side,
            panEnd = (-side * 0.5f).coerceIn(-0.65f, 0.65f),
            pitchJitter = 0.08f,
            priority = 1
        )
        vibrate(14, priority = 1)
    }

    fun playRashCrash(pan: Float = 0f) {
        playCue(SfxCue.RASH_CRASH, pan = pan * 0.45f, panEnd = 0f, pitchJitter = 0.05f, priority = 3)
        triggerImpactDuck(0.92f)
        vibrate(90, priority = 3)
    }

    fun playRashSiren(pan: Float = 0f, gainScale: Float = 1.0f) {
        val p = (pan * 0.6f).coerceIn(-0.65f, 0.65f)
        playCue(
            SfxCue.RASH_SIREN,
            pan = p,
            panEnd = (-p * 0.4f),
            pitchJitter = 0.02f,
            gainScale = gainScale.coerceIn(0.22f, 1.15f),
            priority = 2
        )
        if (gainScale >= 0.65f) {
            vibrate(14, priority = 1)
        }
    }

    /** Proximity-scaled two-tone modulated Police Interceptor siren wail/yelp. */
    fun playSirenDistanceScaled(closestDistM: Float, heatLevel: Int, pan: Float = 0f) {
        val distFactor = (1f - (closestDistM / 150f)).coerceIn(0.25f, 1.0f)
        val heatGain = 0.72f + heatLevel.coerceIn(1, 3) * 0.12f
        playRashSiren(pan = pan, gainScale = (distFactor * heatGain).coerceIn(0.25f, 1.10f))
    }

    /** Severity-scaled vehicle impact crunch or dramatic Takedown boom. */
    fun playCollisionImpact(severity: Float, isTakedown: Boolean, pan: Float = 0f) {
        if (isTakedown) {
            playRashTakedown(pan)
            return
        }
        val clamped = severity.coerceIn(0.35f, 1.15f)
        playCue(
            SfxCue.RASH_CRASH,
            pan = (pan * 0.55f).coerceIn(-0.75f, 0.75f),
            panEnd = 0f,
            pitchJitter = 0.06f,
            gainScale = clamped,
            priority = 3
        )
        triggerImpactDuck((0.45f * clamped).coerceIn(0.20f, 0.85f))
        vibrate((52f * clamped).toLong().coerceIn(22L, 95L), priority = 2)
    }

    /** Automotive GPS reroute chime when missing a Bypass Exit loop. */
    fun playGpsReroute() {
        playCue(SfxCue.GPS_REROUTE_CHIME, pan = 0.2f, pitchJitter = 0.01f, gainScale = 0.88f, priority = 2)
        vibrate(14, priority = 1)
    }

    /** Uplifting motorsport chord on crossing a closed-circuit Lap gate. */
    fun playLapComplete(lapNum: Int) {
        playCue(
            SfxCue.LAP_COMPLETE_CHORD,
            pan = 0f,
            pitchJitter = 0f,
            gainScale = (0.94f + lapNum * 0.03f).coerceAtMost(1.06f),
            priority = 3
        )
        triggerImpactDuck(0.32f)
        vibrate(40, priority = 2)
    }

    /** High-tension cockpit warning beep as the BUSTED capture meter fills. */
    fun playBustedWarningBeep(urgency: Float) {
        val g = (0.65f + urgency.coerceIn(0f, 1f) * 0.42f)
        playCue(
            SfxCue.BUSTED_WARNING_BEEP,
            pan = 0f,
            pitchJitter = 0.02f,
            gainScale = g,
            priority = 3
        )
        vibrate((14 + (urgency * 14).toInt()).toLong(), priority = 2)
    }

    fun playCountdownBeep(isGo: Boolean) {
        if (isGo) {
            playCue(SfxCue.COUNTDOWN_GO, pan = 0f, pitchJitter = 0f, gainScale = 1.02f, priority = 3)
            triggerImpactDuck(0.36f)
            vibrate(52, priority = 2)
        } else {
            playCue(SfxCue.COUNTDOWN_TICK, pan = 0f, pitchJitter = 0f, priority = 2)
            vibrate(18, priority = 1)
        }
    }

    /** Architecture-matched upshift exhaust backfire pop/crack (suppressed on CVT, EV & bicycles). */
    fun playUpshiftPop(spec: EngineSpec? = null) {
        val eff = spec ?: engineSpec
        if (eff.isCvt || eff.config.isElectric || eff.config.isHuman || !soundEnabled || released || audioFocusPaused) return
        val vol = sfxVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        val ord = eff.config.ordinal
        val now = SystemClock.elapsedRealtime()
        synchronized(pcmCacheLock) {
            val prev = lastArchPopMs[ord]
            if (prev != 0L && now - prev < 85L) return
            lastArchPopMs[ord] = now
        }
        val cached = synchronized(pcmCacheLock) { upshiftPcmCache[ord] }
        val pitch = 1.0 + nextJitter() * 0.06
        if (cached != null) {
            enqueueVoice(cached, isStereo = false, gain = vol * 0.94f, panStart = 0f, panEnd = 0f, rate = pitch, priority = 1)
        } else {
            scope.launch {
                val rendered = CombustionSynth.renderUpshiftPop(eff.config, sampleRate)
                synchronized(pcmCacheLock) { if (!released) upshiftPcmCache[ord] = rendered }
                if (!released) {
                    enqueueVoice(rendered, isStereo = false, gain = vol * 0.94f, panStart = 0f, panEnd = 0f, rate = pitch, priority = 1)
                }
            }
        }
        vibrate(if (eff.cylinders == 1 || eff.config == EngineConfig.V_TWIN_45) 16 else 12, priority = 0)
    }

    /** Realistic damped fork-compression suspension thud on jump/crest touchdown. */
    fun playSuspensionLand(intensity: Float = 0.7f) {
        val clamped = intensity.coerceIn(0.35f, 1.15f)
        playCue(
            SfxCue.SUSPENSION_LAND,
            pan = 0f,
            pitchJitter = 0.05f,
            gainScale = clamped,
            priority = 2
        )
        triggerImpactDuck(0.38f * clamped)
        vibrate((28 * clamped).toLong().coerceAtLeast(18L), priority = 2)
    }

    fun playHornAlert(pan: Float = 0f) {
        playCue(SfxCue.HORN_ALERT, pan = pan * 0.7f, panEnd = pan * 0.3f, pitchJitter = 0.04f, priority = 1)
        vibrate(16, priority = 1)
    }

    /** Crisp automotive dashboard turn-signal relay click (tick / tock). */
    fun playSignalTick(isOn: Boolean) {
        playCue(
            cue = SfxCue.TAB_CLICK,
            pan = 0f,
            pitchJitter = 0.01f,
            gainScale = if (isOn) 0.56f else 0.42f,
            priority = 0
        )
        vibrate(if (isOn) 7L else 5L, priority = 0)
    }

    /** Petty commuter double-chirp horn when locking into the player's blind spot. */
    fun playPettyHonk(pan: Float = 0.35f) {
        playCue(SfxCue.HORN_ALERT, pan = pan.coerceIn(-0.85f, 0.85f), pitchJitter = 0.06f, gainScale = 0.90f, priority = 2)
        vibrate(24, priority = 1)
    }

    /** Satisfying whoosh/chime when a petty blocker gets baited into overshooting. */
    fun playBaitedWhoosh(pan: Float = 0f) {
        playCue(SfxCue.SLIPSTREAM_PASS, pan = pan, panEnd = -pan * 0.6f, pitchJitter = 0.04f, gainScale = 0.82f, priority = 2)
        vibrate(18, priority = 1)
    }

    /** Audio feedback for taking or missing a highway exit ramp. */
    fun playExitResult(success: Boolean) {
        playCue(
            cue = if (success) SfxCue.GARAGE_EQUIP else SfxCue.NAV_BACK,
            pan = 0f,
            pitchJitter = 0.0f,
            gainScale = if (success) 0.94f else 0.84f,
            priority = 2
        )
        vibrate(if (success) 32L else 22L, priority = 2)
    }

    fun playSlipstreamPass(pan: Float = 0f) {
        val side = (pan * 0.6f).coerceIn(-0.6f, 0.6f)
        playCue(SfxCue.SLIPSTREAM_PASS, pan = side, panEnd = -side * 0.3f, pitchJitter = 0.05f, priority = 1)
        vibrate(12, priority = 0)
    }

    fun playWaterSplash(pan: Float = 0f) {
        playCue(SfxCue.WATER_SPLASH, pan = pan * 0.6f, pitchJitter = 0.07f, priority = 1)
        vibrate(16, priority = 1)
    }

    fun playAirLaunch() {
        playCue(SfxCue.AIR_LAUNCH, pan = 0f, pitchJitter = 0.04f, priority = 2)
        vibrate(24, priority = 1)
    }

    fun playTireScreech(pan: Float = 0f) {
        playCue(SfxCue.TIRE_SCREECH, pan = pan * 0.6f, pitchJitter = 0.06f, priority = 1)
        vibrate(18, priority = 1)
    }

    fun playRadarFlash() {
        playCue(SfxCue.RADAR_FLASH, pan = 0f, pitchJitter = 0f, priority = 1)
        vibrate(15, priority = 1)
    }

    fun playThunderRumble() {
        val pan = nextJitter().toFloat() * 0.35f
        playCue(SfxCue.THUNDER_RUMBLE, pan = pan, panEnd = -pan * 0.5f, pitchJitter = 0.08f, priority = 1)
    }

    /**
     * Authentic Motorola/P25 police radio transmission (no TTS speech):
     * - level 0: Code 4 Pursuit Evaded / clear Roger-beep + fading VHF carrier
     * - level 1: Standard dispatch (MDC-1200 preamble + talk-permit chirp + VHF static + squelch)
     * - level 2/3: Urgent priority alert (Quick-Call paging tone + MDC + choppy carrier + siren bleed)
     */
    fun playPoliceRadio(level: Int) {
        when {
            level <= 0 -> {
                playCue(SfxCue.POLICE_RADIO_CLEAR, pan = 0.14f, panEnd = 0.0f, pitchJitter = 0.015f, gainScale = 0.96f, priority = 2)
                vibrate(20, priority = 1)
            }
            level == 1 -> {
                playCue(SfxCue.POLICE_RADIO_DISPATCH, pan = -0.18f, panEnd = -0.05f, pitchJitter = 0.015f, gainScale = 1.0f, priority = 3)
                triggerImpactDuck(0.24f)
                vibrate(22, priority = 1)
            }
            else -> {
                playCue(SfxCue.POLICE_RADIO_URGENT, pan = -0.16f, panEnd = 0.12f, pitchJitter = 0.015f, gainScale = 1.04f, priority = 3)
                triggerImpactDuck(0.32f)
                vibrate(34, priority = 2)
            }
        }
    }

    fun playPoliceRadioBeep(isEvaded: Boolean = false) {
        playPoliceRadio(if (isEvaded) 0 else 1)
    }

    /** Crisp motorsport pit-wall telemetry beep for the 75% final stretch mark. */
    fun playFinalStretchCue() {
        playCue(SfxCue.FINAL_STRETCH_CHIRP, pan = 0f, pitchJitter = 0f, gainScale = 0.92f, priority = 2)
        vibrate(18, priority = 1)
    }

    fun playNitroPickup() {
        playCue(SfxCue.NITRO_PICKUP, pan = 0f, pitchJitter = 0.02f, priority = 2)
        vibrate(22, priority = 1)
    }

    fun playHealthPickup() {
        playCue(SfxCue.HEALTH_PICKUP, pan = 0f, pitchJitter = 0.01f, priority = 2)
        vibrate(24, priority = 1)
    }

    fun playStealthPickup() {
        playCue(SfxCue.STEALTH_PICKUP, pan = 0f, pitchJitter = 0.015f, gainScale = 0.98f, priority = 3)
        triggerImpactDuck(0.24f)
        vibrate(32, priority = 2)
    }

    /**
     * Multi-part realistic ballistic gunfire suite:
     * 1. Alternating double-transient muzzle blast w/ urban canyon barrier slapback.
     * 2. On hit: armor/fairing crunch + tumbling deflection zing.
     * 3. On miss: delayed supersonic Doppler bullet flyby whiz sweeping across stereo + optional ricochet.
     * 4. Gentle delayed spent brass shell casing bouncing on asphalt.
     */
    fun playGunshot(isHit: Boolean, pan: Float = 0f, forceRicochet: Boolean = false) {
        val shotPan = (pan * 0.68f).coerceIn(-0.82f, 0.82f)
        val shotIndex = jitterCounter.getAndIncrement()
        val crackCue = if ((shotIndex and 1) == 0) SfxCue.GUNSHOT else SfxCue.GUNSHOT_CRACK_ALT
        playCue(
            crackCue,
            pan = shotPan,
            panEnd = shotPan * 0.45f,
            pitchJitter = 0.055f,
            gainScale = if (isHit) 0.88f else 1.0f,
            priority = if (isHit) 3 else 2
        )
        if (isHit) {
            playCue(
                SfxCue.GUNSHOT_HIT,
                pan = shotPan * 0.35f,
                panEnd = 0f,
                pitchJitter = 0.045f,
                gainScale = 1.02f,
                priority = 4
            )
            triggerImpactDuck(0.70f)
            vibrate(58, priority = 3)
        } else {
            triggerImpactDuck(0.28f)
            vibrate(22, priority = 1)
            val crossEnd = if (abs(shotPan) < 0.1f) 0.72f else (-shotPan * 1.05f).coerceIn(-0.88f, 0.88f)
            scope.launch {
                delay(36L)
                if (!released) {
                    playCue(
                        SfxCue.BULLET_WHIZ_BY,
                        pan = shotPan,
                        panEnd = crossEnd,
                        pitchJitter = 0.07f,
                        gainScale = 0.96f,
                        priority = 3
                    )
                }
            }
            if (forceRicochet || (shotIndex % 3 == 0)) {
                scope.launch {
                    delay(128L)
                    if (!released) {
                        playCue(
                            SfxCue.BULLET_RICOCHET,
                            pan = crossEnd * 0.65f,
                            panEnd = (crossEnd * 0.95f).coerceIn(-0.90f, 0.90f),
                            pitchJitter = 0.09f,
                            gainScale = 0.78f,
                            priority = 2
                        )
                    }
                }
            }
        }
        // Subtle gravity-bouncing spent brass shell casing clink on asphalt
        scope.launch {
            delay(195L)
            if (!released) {
                playCue(
                    SfxCue.SHELL_CASING_CLINK,
                    pan = shotPan * 0.55f,
                    panEnd = shotPan * 0.25f,
                    pitchJitter = 0.06f,
                    gainScale = 0.56f,
                    priority = 1
                )
            }
        }
    }

    fun playCoincidenceRoll() {
        playCue(SfxCue.COINCIDENCE_ROLL, pan = 0f, pitchJitter = 0f, priority = 1)
        vibrate(14, priority = 1)
    }

    fun updateEngine(
        active: Boolean,
        rpm: Float,
        gear: Int,
        nitro: Boolean,
        inTunnel: Boolean,
        chopper: Boolean = false,
        lowHp: Boolean = false,
        engine: EngineSpec? = null,
        speedFrac: Float = rpm,
        lean: Float = 0f,
        tireSlip: Float = 0f,
        braking: Boolean = false,
        offRoad: Boolean = false,
        rainAmount: Float = 0f,
        wetAsphalt: Boolean = false,
        airborne: Boolean = false,
        slowMo: Boolean = false
    ) {
        val shouldRun = active && engineEnabled && !isPlaybackPaused && !released
        engineActive = shouldRun
        engineRpm = rpm.coerceIn(0.12f, 1.05f)
        engineGear = gear.coerceIn(1, 6)
        engineNitro = nitro
        engineTunnel = inTunnel
        engineChopper = chopper && !inTunnel
        engineLowHp = lowHp && active
        engineSpeedFrac = speedFrac.coerceIn(0f, 1.35f)
        engineLean = lean.coerceIn(-1f, 1f)
        engineTireSlip = tireSlip.coerceIn(0f, 1f)
        engineBraking = braking
        engineOffRoad = offRoad
        engineRain = rainAmount.coerceIn(0f, 1f)
        engineWet = wetAsphalt
        engineAirborne = airborne
        engineSlowMo = slowMo
        if (engine != null) engineSpec = engine
        if (shouldRun) ensureMixerThreadStarted()
    }

    /** Immediately silences active SFX/engine mixer playback when the Android Activity pauses/stops. */
    fun setPaused(paused: Boolean) {
        lifecyclePaused = paused
        if (paused) {
            engineActive = false
            synchronized(voiceLock) {
                for (v in voices) v.active = false
            }
            synchronized(threadLock) {
                threadLock.notifyAll()
            }
        } else {
            synchronized(threadLock) {
                threadLock.notifyAll()
            }
        }
    }

    fun release() {
        released = true
        engineActive = false
        val t: Thread?
        synchronized(threadLock) {
            t = mixerThread
            mixerThread = null
            threadLock.notifyAll()
        }
        t?.interrupt()
        scope.cancel()
        synchronized(pcmCacheLock) {
            for (i in 0 until cueCount) {
                pcmCache[i] = null
                lastCueMs[i] = 0L
            }
            for (i in 0 until archCount) {
                previewPcmCache[i] = null
                upshiftPcmCache[i] = null
                lastArchPopMs[i] = 0L
            }
        }
        synchronized(voiceLock) {
            for (v in voices) v.active = false
        }
    }

    // --- Mixer Thread Management ---

    private fun triggerImpactDuck(amount: Float) {
        val clamped = amount.coerceIn(0f, 0.95f)
        if (clamped > pendingImpactDuck) pendingImpactDuck = clamped
        onImpactDuck?.invoke((1f - clamped * 0.45f).coerceIn(0.50f, 1f))
    }

    private fun nextJitter(): Double {
        var x = jitterCounter.incrementAndGet() * 0x45D9F3B
        x = (x ushr 16) xor x
        return ((x and 0x7FFF) / 16383.5) - 1.0
    }

    private fun playCue(
        cue: SfxCue,
        pan: Float = 0f,
        panEnd: Float = pan,
        pitchJitter: Float = 0f,
        gainScale: Float = 1.0f,
        priority: Int = 1
    ) {
        if (!soundEnabled || released || isPlaybackPaused) return
        val vol = (sfxVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f) * gainScale).coerceIn(0f, 1.25f)
        if (vol <= 0.01f) return
        val now = SystemClock.elapsedRealtime()
        val ord = cue.ordinal
        synchronized(pcmCacheLock) {
            val prev = lastCueMs[ord]
            if (prev != 0L && now - prev < cueCooldownMs) return
            lastCueMs[ord] = now
        }
        val rate = if (pitchJitter > 0f) (1.0 + nextJitter() * pitchJitter).coerceIn(0.84, 1.18) else 1.0
        val cached = synchronized(pcmCacheLock) { pcmCache[ord] }
        if (cached != null) {
            enqueueVoice(cached, isStereo = true, gain = vol, panStart = pan.coerceIn(-0.95f, 0.95f), panEnd = panEnd.coerceIn(-0.95f, 0.95f), rate = rate, priority = priority)
        } else {
            scope.launch {
                val rendered = SfxRenderer.render(cue, sampleRate)
                synchronized(pcmCacheLock) { if (!released) pcmCache[ord] = rendered }
                if (!released) {
                    enqueueVoice(rendered, isStereo = true, gain = vol, panStart = pan.coerceIn(-0.95f, 0.95f), panEnd = panEnd.coerceIn(-0.95f, 0.95f), rate = rate, priority = priority)
                }
            }
        }
    }

    private fun enqueueVoice(
        pcm: ShortArray,
        isStereo: Boolean,
        gain: Float,
        panStart: Float,
        panEnd: Float,
        rate: Double,
        priority: Int
    ) {
        if (released || pcm.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        synchronized(voiceLock) {
            var chosen: SfxVoice? = null
            for (v in voices) {
                if (!v.active) {
                    chosen = v
                    break
                }
            }
            if (chosen == null) {
                var victim = voices[0]
                for (i in 1 until voices.size) {
                    val c = voices[i]
                    if (c.priority < victim.priority || (c.priority == victim.priority && c.startTimeMs < victim.startTimeMs)) {
                        victim = c
                    }
                }
                if (priority < victim.priority) return
                chosen = victim
            }
            chosen.pcm = pcm
            chosen.isStereo = isStereo
            chosen.pos = 0.0
            chosen.rate = rate
            chosen.gain = gain
            chosen.panStart = panStart
            chosen.panEnd = panEnd
            chosen.priority = priority
            chosen.startTimeMs = now
            chosen.active = true
        }
        ensureMixerThreadStarted()
    }

    private fun ensureMixerThreadStarted() {
        if (released || isPlaybackPaused) return
        synchronized(threadLock) {
            if (released || isPlaybackPaused) return
            if (mixerThread != null) {
                threadLock.notifyAll()
                return
            }
            val t = Thread(::runMixerLoop, "RoadSlamStereoAudio").apply { isDaemon = true }
            mixerThread = t
            t.start()
        }
    }

    private fun hasActiveVoices(): Boolean {
        for (v in voices) if (v.active) return true
        return false
    }

    private fun runMixerLoop() {
        try {
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        } catch (_: Throwable) {
        }

        val sr = sampleRate
        val invSr = 1.0 / sr
        val twoPi = 2.0 * PI
        val twoPiOverSr = twoPi * invSr
        val rotorInc = twoPiOverSr * 11.4
        val pcmStereo = ShortArray(chunkFrames * 2)

        // Stereo ping-pong tunnel slapback delay buffers (L: 19ms, R: 26ms)
        val delayLenL = (sr * 0.019).toInt().coerceAtLeast(128)
        val delayLenR = (sr * 0.026).toInt().coerceAtLeast(160)
        val delayBufL = DoubleArray(delayLenL)
        val delayBufR = DoubleArray(delayLenR)
        var delayIdxL = 0
        var delayIdxR = 0

        // Short stereo pipe spread delay (~1.8ms) for lush dual-exhaust headphone image
        val pipeLen = (sr * 0.0018).toInt().coerceAtLeast(16)
        val pipeBuf = DoubleArray(pipeLen)
        var pipeIdx = 0

        // Real-time engine DSP state
        var activeConfig = engineSpec.config
        var model = CombustionSynth.modelFor(activeConfig)
        var curRpmVal = engineSpec.idleRpm.toDouble()
        var crankDeg = 0.0
        var bodyPhase = 0.0
        var whinePhase = 0.0
        var jetPhase = 0.0
        var rotorPhase = 0.0
        var limiterPhase = 0.0
        var lopePhase = 0.0
        var screechPhase = 0.0
        var screechModPhase = 0.0
        var heartClock = 0.0
        var pulseEnv = 0.0
        var barkEnv = 0.0
        var svfLow = 0.0
        var svfBand = 0.0

        // Environmental & master filter state
        var windLpL = 0.0
        var windLpR = 0.0
        var gravelLp = 0.0
        var gravelHp = 0.0
        var rainLpL = 0.0
        var rainLpR = 0.0
        var rainHpL = 0.0
        var rainHpR = 0.0
        var rotorLp = 0.0
        var heartLp = 0.0
        var masterLpL = 0.0
        var masterLpR = 0.0
        var duckEnv = 0.0
        var slowMoMix = 0.0
        var airborneMix = 0.0
        var noiseStateL = 0x13579BDF
        var noiseStateR = 0x6D2B79F5
        var idleChunks = 0

        var track: AudioTrack? = null
        fun openTrack(): AudioTrack? {
            if (released) return null
            return try {
                val created = AudioTrack.Builder()
                    .setAudioAttributes(audioAttributes)
                    .setAudioFormat(stereoFormat)
                    .setBufferSizeInBytes(minBufferBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (created.state != AudioTrack.STATE_INITIALIZED) {
                    try {
                        created.release()
                    } catch (_: Throwable) {
                    }
                    null
                } else {
                    created.play()
                    created
                }
            } catch (_: Throwable) {
                null
            }
        }
        fun closeTrack() {
            val t = track ?: return
            track = null
            try {
                if (t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    t.pause()
                }
            } catch (_: Throwable) {
            }
            try {
                t.stop()
            } catch (_: Throwable) {
            }
            try {
                t.release()
            } catch (_: Throwable) {
            }
        }

        try {
            track = openTrack()

            while (!released) {
                val pausedNow = isPlaybackPaused
                val effEngineVol = engineVolume.coerceIn(0f, 1f) * audioFocusDuckFactor.coerceIn(0f, 1f)
                val runEngine = engineActive && engineEnabled && !pausedNow && effEngineVol > 0.01f
                val anyVoices = !pausedNow && hasActiveVoices()

                if (pausedNow) {
                    closeTrack()
                    synchronized(threadLock) {
                        if (!released && isPlaybackPaused) {
                            try {
                                threadLock.wait(2500L)
                            } catch (_: InterruptedException) {
                            }
                            if (isPlaybackPaused) {
                                mixerThread = null
                                break
                            }
                        }
                    }
                    idleChunks = 0
                    continue
                }

                if (!runEngine && !anyVoices) {
                    if (++idleChunks >= idleShutdownChunks) {
                        closeTrack()
                        synchronized(threadLock) {
                            if (!released && (isPlaybackPaused || (!engineActive && !hasActiveVoices()))) {
                                try {
                                    threadLock.wait(2500L)
                                } catch (_: InterruptedException) {
                                }
                                if (isPlaybackPaused || (!engineActive && !hasActiveVoices())) {
                                    mixerThread = null
                                    break
                                }
                            }
                        }
                        idleChunks = 0
                        continue
                    }
                    val activeTrack = track ?: openTrack().also { track = it } ?: break
                    java.util.Arrays.fill(pcmStereo, 0.toShort())
                    if (activeTrack.write(pcmStereo, 0, pcmStereo.size, AudioTrack.WRITE_BLOCKING) < 0) {
                        closeTrack()
                        break
                    }
                    continue
                }
                idleChunks = 0
                val activeTrack = track ?: openTrack().also { track = it } ?: break
                if (activeTrack.playState != AudioTrack.PLAYSTATE_PLAYING) {
                    try {
                        activeTrack.play()
                    } catch (_: Throwable) {
                    }
                }

                // Consume sidechain impact duck pulse
                val incDuck = pendingImpactDuck
                if (incDuck > 0f) {
                    pendingImpactDuck = 0f
                    if (incDuck > duckEnv) duckEnv = incDuck.toDouble()
                }

                // Snapshot volatile telemetry once per 21ms chunk
                val spec = engineSpec
                if (spec.config != activeConfig) {
                    activeConfig = spec.config
                    model = CombustionSynth.modelFor(activeConfig)
                    crankDeg = 0.0
                    pulseEnv = 0.0
                    barkEnv = 0.0
                    svfLow = 0.0
                    svfBand = 0.0
                    curRpmVal = spec.idleRpm.toDouble()
                }
                val normRpm = engineRpm
                val nitro = engineNitro
                val tunnelOn = engineTunnel
                val chopperOn = engineChopper
                val lowHpOn = engineLowHp
                val gear = engineGear
                val speedFrac = engineSpeedFrac
                val leanAbs = abs(engineLean)
                val tireSlip = engineTireSlip
                val braking = engineBraking
                val offRoad = engineOffRoad
                val rainAmt = engineRain
                val wetOn = engineWet
                val airTarget = if (engineAirborne) 1.0 else 0.0
                val slowTarget = if (engineSlowMo) 1.0 else 0.0

                val gearBias = if (spec.isCvt) 0.0 else (gear - 1) * 0.025
                val targetRpmRaw = spec.idleRpm + (spec.redlineRpm - spec.idleRpm) *
                    (normRpm * 0.96 + gearBias).coerceIn(0.0, 1.06)
                val targetRpm = targetRpmRaw * (if (nitro) 1.09 else 1.0) * (1.0 - slowMoMix * 0.28)

                val pulseDecayCoeff = exp(-1000.0 / (sr * model.pulseDecayMs))
                val barkDecayCoeff = exp(-1000.0 / (sr * (model.pulseDecayMs * 0.34).coerceAtLeast(1.8)))
                val baseAmp = (0.205 + normRpm * 0.12 + (if (nitro) 0.08 else 0.0)) *
                    model.outputGain * (if (tunnelOn) 1.20 else 1.0) * effEngineVol
                val cyls = spec.cylinders.toDouble().coerceAtLeast(1.0)
                val fireScale = if (activeConfig.isTwoStroke) cyls else cyls * 0.5
                val angles = model.firingAnglesDeg
                val angleCount = angles.size
                val cycleDeg = model.crankCycleDeg
                val drive = model.drive + normRpm * 0.88 + (if (nitro) 0.58 else 0.0)
                val windBase = ((speedFrac - 0.18).coerceAtLeast(0.0) * 0.095 + (if (nitro) 0.14 else 0.0)) * effEngineVol
                val scrubDrive = (tireSlip * 0.95 + (if (braking && speedFrac > 0.22f) 0.55 else 0.0) + (leanAbs - 0.58).coerceAtLeast(0.0) * 0.70)
                    .coerceIn(0.0, 1.25)

                for (i in 0 until chunkFrames) {
                    duckEnv *= 0.99945
                    val bedDuck = 1.0 - duckEnv * 0.58
                    slowMoMix += (slowTarget - slowMoMix) * 0.0020
                    airborneMix += (airTarget - airborneMix) * 0.0045
                    val groundMix = 1.0 - airborneMix

                    noiseStateL = noiseStateL xor (noiseStateL shl 13)
                    noiseStateL = noiseStateL xor (noiseStateL ushr 17)
                    noiseStateL = noiseStateL xor (noiseStateL shl 5)
                    val whiteL = noiseStateL.toDouble() / Int.MAX_VALUE.toDouble()

                    noiseStateR = noiseStateR xor (noiseStateR shl 13)
                    noiseStateR = noiseStateR xor (noiseStateR ushr 17)
                    noiseStateR = noiseStateR xor (noiseStateR shl 5)
                    val whiteR = noiseStateR.toDouble() / Int.MAX_VALUE.toDouble()

                    var outL = 0.0
                    var outR = 0.0

                    // === 1. LIVE STEREO ENGINE + SURFACE + WEATHER + CHOPPER + HEARTBEAT ===
                    if (runEngine) {
                        curRpmVal += (targetRpm - curRpmVal) * model.inertiaAlpha
                        lopePhase += twoPiOverSr * (if (activeConfig == EngineConfig.V_TWIN_45) 4.2 else 6.1)
                        val lopeAmt = (1.0 - normRpm).coerceIn(0.0, 1.0) * model.idleLopeAmp
                        val minRpm = if (activeConfig.isHuman) 55.0 else 360.0
                        val effRpm = (curRpmVal * (1.0 + sin(lopePhase) * lopeAmt)).coerceAtLeast(minRpm)
                        val rps = effRpm / 60.0

                        val prevDeg = crankDeg
                        var nextDeg = prevDeg + rps * 360.0 * invSr
                        val wrapped = nextDeg >= cycleDeg
                        if (wrapped) nextDeg -= cycleDeg

                        for (c in 0 until angleCount) {
                            val fa = angles[c]
                            val hit = if (!wrapped) (fa >= prevDeg && fa < nextDeg) else (fa >= prevDeg || fa < nextDeg)
                            if (hit) {
                                val cylJitter = 0.86 + ((noiseStateL and 0xFF) / 255.0) * 0.28
                                pulseEnv = (pulseEnv * 0.35 + cylJitter).coerceAtMost(1.35)
                                barkEnv = (barkEnv * 0.25 + cylJitter).coerceAtMost(1.40)
                            }
                        }
                        crankDeg = nextDeg
                        pulseEnv *= pulseDecayCoeff
                        barkEnv *= barkDecayCoeff

                        val fireHz = (rps * fireScale).coerceIn(18.0, 2600.0)
                        bodyPhase += twoPiOverSr * fireHz
                        val hWave = model.h1 * sin(bodyPhase) +
                            model.h2 * sin(bodyPhase * 2.0 + 0.32) +
                            model.h3 * sin(bodyPhase * 3.01) +
                            model.h4 * sin(bodyPhase * 4.02) +
                            model.subCrank * sin(crankDeg * (PI / 180.0))

                        val impulseWave = if (activeConfig.isHuman) {
                            // Crisp high-frequency bicycle freehub pawl ticks + chain sheen
                            barkEnv * (0.45 + 0.55 * abs(whiteL)) * 0.92
                        } else {
                            (pulseEnv * 1.15 - 0.28) + barkEnv * whiteL * model.exhaustRasp
                        }
                        var eng = hWave * (1.0 - model.pulseWeight) + impulseWave * model.pulseWeight

                        if (normRpm > 0.945f && !nitro && !spec.isCvt && !activeConfig.isElectric && !activeConfig.isHuman) {
                            limiterPhase += twoPiOverSr * model.limiterHz
                            if (sin(limiterPhase) > 0.30) eng *= 0.22
                        }

                        eng = tanh(eng * drive)

                        val resHz = (model.exhaustResFreq * (0.78 + normRpm * 0.85) * (if (nitro) 1.18 else 1.0))
                            .coerceIn(120.0, sr * 0.32)
                        val f = (2.0 * sin(PI * resHz * invSr)).coerceIn(0.02, 0.62)
                        val high = eng - svfLow - model.exhaustDamp * svfBand
                        svfBand += f * high
                        svfLow += f * svfBand
                        val pipeOut = svfLow * 0.72 + svfBand * model.pipePeakMix

                        val pipeDelayed = pipeBuf[pipeIdx]
                        pipeBuf[pipeIdx] = pipeOut
                        if (++pipeIdx >= pipeLen) pipeIdx = 0

                        val whineHz = (rps * model.whineOrder).coerceIn(120.0, 4200.0)
                        whinePhase += twoPiOverSr * whineHz
                        val whine = sin(whinePhase) * model.whineAmp * (0.25 + normRpm * 0.95)

                        val leanPanShift = engineLean * 0.14
                        val engL = (pipeOut * (0.86 - leanPanShift) + pipeDelayed * 0.24 + whine * 0.92) * baseAmp
                        val engR = (pipeOut * (0.86 + leanPanShift) + pipeDelayed * 0.24 + whine * 1.08) * baseAmp

                        val windCut = (if (nitro) 0.28 else 0.08 + speedFrac * 0.12) + airborneMix * 0.14
                        windLpL += (whiteL - windLpL) * windCut
                        windLpR += (whiteR - windLpR) * windCut
                        val windGain = windBase * (1.0 + airborneMix * 0.85)
                        var bedL = engL + windLpL * windGain
                        var bedR = engR + windLpR * windGain

                        if (speedFrac > 0.08f && groundMix > 0.01) {
                            if (offRoad) {
                                gravelLp += (whiteL - gravelLp) * 0.26
                                val gOut = gravelLp - gravelHp
                                gravelHp += gOut * 0.08
                                val gGain = speedFrac * 0.11 * effEngineVol * groundMix
                                bedL += gOut * gGain * (0.8 + 0.4 * abs(whiteR))
                                bedR += gOut * gGain * (0.8 + 0.4 * abs(whiteL))
                            } else if (wetOn || rainAmt > 0.2f) {
                                val sprayGain = speedFrac * (0.065 + rainAmt * 0.045) * effEngineVol * groundMix
                                bedL += (whiteL - windLpL) * sprayGain * 0.55
                                bedR += (whiteR - windLpR) * sprayGain * 0.55
                            }

                            if (scrubDrive > 0.12 && !offRoad) {
                                screechModPhase += twoPiOverSr * (7.5 + speedFrac * 4.0)
                                val baseSq = 820.0 + speedFrac * 360.0 + sin(screechModPhase) * 75.0
                                screechPhase += twoPiOverSr * baseSq
                                val sq = sin(screechPhase + 0.9 * sin(screechPhase * 1.17))
                                val sqGain = ((scrubDrive - 0.12) * 0.055 * effEngineVol * groundMix).coerceAtMost(0.085)
                                bedL += sq * sqGain * (1.0 - engineLean * 0.25)
                                bedR += sq * sqGain * (1.0 + engineLean * 0.25)
                            }
                        }

                        if (rainAmt > 0.05f) {
                            rainLpL += (whiteL - rainLpL) * 0.34
                            rainLpR += (whiteR - rainLpR) * 0.34
                            rainHpL += (rainLpL - rainHpL) * 0.16
                            rainHpR += (rainLpR - rainHpR) * 0.16
                            val tunnelMuffle = if (tunnelOn) 0.25 else 1.0
                            val rGain = rainAmt * 0.055 * effEngineVol * tunnelMuffle
                            bedL += (rainLpL - rainHpL) * rGain
                            bedR += (rainLpR - rainHpR) * rGain
                        }

                        if (nitro) {
                            jetPhase += twoPiOverSr * (540.0 + normRpm * 460.0)
                            val jet = (0.066 * sin(jetPhase) + 0.034 * sin(jetPhase * 1.98)) * effEngineVol
                            bedL += jet * 1.04
                            bedR += jet * 0.96
                        }

                        if (chopperOn) {
                            rotorPhase += rotorInc
                            val gate = 0.5 + 0.5 * sin(rotorPhase)
                            val bladeEnv = gate * gate * gate * gate
                            rotorLp += (whiteL - rotorLp) * 0.045
                            val chop = (sin(rotorPhase * 5.4) * 0.6 + rotorLp * 1.3) * bladeEnv * 0.11 * effEngineVol
                            val chopPan = sin(rotorPhase * 0.09) * 0.55
                            bedL += chop * (1.0 - chopPan)
                            bedR += chop * (1.0 + chopPan)
                        }

                        outL += bedL * bedDuck
                        outR += bedR * bedDuck

                        if (lowHpOn) {
                            heartClock += invSr
                            if (heartClock >= 0.62) heartClock -= 0.62
                            val beat1 = if (heartClock < 0.09) sin(heartClock / 0.09 * PI) else 0.0
                            val beat2 = if (heartClock in 0.14..0.22) sin((heartClock - 0.14) / 0.08 * PI) * 0.68 else 0.0
                            val rawHeart = (beat1 + beat2) * sin(twoPi * 52.0 * heartClock)
                            heartLp += (rawHeart - heartLp) * 0.18
                            val hOut = heartLp * 0.17 * effEngineVol
                            outL += hOut
                            outR += hOut
                        }
                    }

                    // === 2. MIX UP TO 12 CONCURRENT TRUE-STEREO & MONO SFX VOICES ===
                    for (vIdx in 0 until maxVoices) {
                        val v = voices[vIdx]
                        if (!v.active) continue
                        val data = v.pcm
                        val p = v.pos
                        if (v.isStereo) {
                            val totalFrames = data.size / 2
                            val f0 = p.toInt()
                            if (f0 >= totalFrames - 1) {
                                v.active = false
                                continue
                            }
                            val frac = p - f0
                            val base0 = f0 * 2
                            val base1 = base0 + 2
                            val l0 = data[base0].toDouble()
                            val r0 = data[base0 + 1].toDouble()
                            val l1 = data[base1].toDouble()
                            val r1 = data[base1 + 1].toDouble()
                            val sL = ((l0 + (l1 - l0) * frac) / 32768.0) * v.gain
                            val sR = ((r0 + (r1 - r0) * frac) / 32768.0) * v.gain
                            val progress = f0.toFloat() / totalFrames.coerceAtLeast(1)
                            val curPan = (v.panStart + (v.panEnd - v.panStart) * progress).coerceIn(-0.95f, 0.95f)
                            if (abs(curPan) < 0.02f) {
                                outL += sL
                                outR += sR
                            } else {
                                val theta = (curPan + 1.0) * (PI * 0.25)
                                outL += sL * cos(theta) * 1.38
                                outR += sR * sin(theta) * 1.38
                            }
                            v.pos = p + v.rate
                        } else {
                            val idx0 = p.toInt()
                            if (idx0 >= data.size - 1) {
                                v.active = false
                                continue
                            }
                            val frac = p - idx0
                            val s0 = data[idx0].toDouble()
                            val s1 = data[idx0 + 1].toDouble()
                            val sample = ((s0 + (s1 - s0) * frac) / 32768.0) * v.gain
                            val progress = idx0.toFloat() / data.size.coerceAtLeast(1)
                            val curPan = (v.panStart + (v.panEnd - v.panStart) * progress).coerceIn(-1f, 1f)
                            val theta = (curPan + 1.0) * (PI * 0.25)
                            outL += sample * cos(theta) * 1.15
                            outR += sample * sin(theta) * 1.15
                            v.pos = p + v.rate
                        }
                    }

                    // === 3. STEREO PING-PONG TUNNEL SLAPBACK DELAY ===
                    if (tunnelOn) {
                        val dL = delayBufL[delayIdxL]
                        val dR = delayBufR[delayIdxR]
                        delayBufL[delayIdxL] = outL * 0.85 + dR * 0.38
                        delayBufR[delayIdxR] = outR * 0.85 + dL * 0.38
                        if (++delayIdxL >= delayLenL) delayIdxL = 0
                        if (++delayIdxR >= delayLenR) delayIdxR = 0
                        outL += dL * 0.44
                        outR += dR * 0.44
                    }

                    // === 4. SLOW-MO TIME-WARP MASTER LOW-PASS SWEEP ===
                    if (slowMoMix > 0.01) {
                        val cut = 0.88 - slowMoMix * 0.72
                        masterLpL += (outL - masterLpL) * cut
                        masterLpR += (outR - masterLpR) * cut
                        outL = outL * (1.0 - slowMoMix) + masterLpL * slowMoMix
                        outR = outR * (1.0 - slowMoMix) + masterLpR * slowMoMix
                    } else {
                        masterLpL = outL
                        masterLpR = outR
                    }

                    // === 5. MASTER SOFT-KNEE LIMITER ===
                    val outIdx = i * 2
                    pcmStereo[outIdx] = (tanh(outL * 1.16) * 32000.0)
                        .toInt().coerceIn(-32767, 32767).toShort()
                    pcmStereo[outIdx + 1] = (tanh(outR * 1.16) * 32000.0)
                        .toInt().coerceIn(-32767, 32767).toShort()
                }

                if (bodyPhase > 1e6) bodyPhase %= twoPi
                if (whinePhase > 1e6) whinePhase %= twoPi
                if (jetPhase > 1e6) jetPhase %= twoPi
                if (rotorPhase > 1e6) rotorPhase %= twoPi
                if (limiterPhase > 1e6) limiterPhase %= twoPi
                if (lopePhase > 1e6) lopePhase %= twoPi
                if (screechPhase > 1e6) screechPhase %= twoPi
                if (screechModPhase > 1e6) screechModPhase %= twoPi

                if (activeTrack.write(pcmStereo, 0, pcmStereo.size, AudioTrack.WRITE_BLOCKING) < 0) {
                    closeTrack()
                    break
                }
            }
        } catch (_: Throwable) {
        } finally {
            closeTrack()
            synchronized(threadLock) {
                if (mixerThread === Thread.currentThread()) {
                    mixerThread = null
                }
            }
        }
    }

    private fun vibrate(ms: Long, priority: Int = 0) {
        val intensity = hapticIntensity.coerceIn(0f, 1f)
        if (!hapticsEnabled || intensity <= 0.05f || released) return
        val now = SystemClock.elapsedRealtime()
        if (now < hapticLockUntilMs && priority < hapticLockPriority) return
        try {
            val vib = vibrator ?: return
            if (!vib.hasVibrator()) return
            val scaledMs = (ms * (0.55f + intensity * 0.45f)).toLong().coerceAtLeast(6L)
            hapticLockUntilMs = now + scaledMs
            hapticLockPriority = priority
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (vib.hasAmplitudeControl()) {
                    val scaledAmp = (intensity * 255f).toInt().coerceIn(1, 255)
                    vib.vibrate(VibrationEffect.createOneShot(scaledMs, scaledAmp))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val effectId = when {
                        priority >= 3 -> VibrationEffect.EFFECT_HEAVY_CLICK
                        priority >= 1 -> VibrationEffect.EFFECT_CLICK
                        else -> VibrationEffect.EFFECT_TICK
                    }
                    vib.vibrate(VibrationEffect.createPredefined(effectId))
                } else {
                    vib.vibrate(VibrationEffect.createOneShot(scaledMs, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(scaledMs)
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Real-world crank-angle firing-order physics synthesizer used both in live race
     * streaming and for per-bike Garage rev-blip previews & upshift backfire pops.
     */
    private object CombustionSynth {
        private const val TWO_PI = 2.0 * PI

        class Model(
            val crankCycleDeg: Double,
            val firingAnglesDeg: DoubleArray,
            val pulseDecayMs: Double,
            val pulseWeight: Double,
            val subCrank: Double,
            val h1: Double,
            val h2: Double,
            val h3: Double,
            val h4: Double,
            val exhaustResFreq: Double,
            val exhaustDamp: Double,
            val pipePeakMix: Double,
            val drive: Double,
            val exhaustRasp: Double,
            val whineOrder: Double,
            val whineAmp: Double,
            val inertiaAlpha: Double,
            val idleLopeAmp: Double,
            val limiterHz: Double,
            val outputGain: Double,
            val popPitch: Double,
            val popDecay: Double
        )

        private val SINGLE_CVT_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0),
            pulseDecayMs = 13.5, pulseWeight = 0.42, subCrank = 0.10,
            h1 = 0.62, h2 = 0.28, h3 = 0.16, h4 = 0.06,
            exhaustResFreq = 460.0, exhaustDamp = 0.92, pipePeakMix = 0.28,
            drive = 1.28, exhaustRasp = 0.22, whineOrder = 4.2, whineAmp = 0.12,
            inertiaAlpha = 0.0052, idleLopeAmp = 0.015, limiterHz = 18.0,
            outputGain = 0.90, popPitch = 150.0, popDecay = 12.0
        )

        private val SINGLE_4S_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0),
            pulseDecayMs = 9.5, pulseWeight = 0.72, subCrank = 0.16,
            h1 = 0.56, h2 = 0.42, h3 = 0.28, h4 = 0.16,
            exhaustResFreq = 690.0, exhaustDamp = 0.66, pipePeakMix = 0.52,
            drive = 2.05, exhaustRasp = 0.66, whineOrder = 2.5, whineAmp = 0.02,
            inertiaAlpha = 0.0105, idleLopeAmp = 0.055, limiterHz = 21.0,
            outputGain = 1.05, popPitch = 185.0, popDecay = 10.5
        )

        private val PARALLEL_TWIN_270_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 270.0),
            pulseDecayMs = 11.0, pulseWeight = 0.56, subCrank = 0.28,
            h1 = 0.54, h2 = 0.36, h3 = 0.26, h4 = 0.14,
            exhaustResFreq = 620.0, exhaustDamp = 0.72, pipePeakMix = 0.42,
            drive = 1.75, exhaustRasp = 0.42, whineOrder = 3.0, whineAmp = 0.03,
            inertiaAlpha = 0.0072, idleLopeAmp = 0.032, limiterHz = 23.0,
            outputGain = 1.0, popPitch = 170.0, popDecay = 11.5
        )

        private val PARALLEL_TWIN_360_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 360.0),
            pulseDecayMs = 12.8, pulseWeight = 0.50, subCrank = 0.18,
            h1 = 0.58, h2 = 0.44, h3 = 0.20, h4 = 0.10,
            exhaustResFreq = 510.0, exhaustDamp = 0.68, pipePeakMix = 0.46,
            drive = 1.62, exhaustRasp = 0.36, whineOrder = 2.0, whineAmp = 0.025,
            inertiaAlpha = 0.0058, idleLopeAmp = 0.028, limiterHz = 20.0,
            outputGain = 0.98, popPitch = 148.0, popDecay = 9.5
        )

        private val TWO_STROKE_TWIN_MODEL = Model(
            crankCycleDeg = 360.0,
            firingAnglesDeg = doubleArrayOf(0.0, 180.0),
            pulseDecayMs = 5.4, pulseWeight = 0.78, subCrank = 0.08,
            h1 = 0.44, h2 = 0.52, h3 = 0.40, h4 = 0.28,
            exhaustResFreq = 1280.0, exhaustDamp = 0.44, pipePeakMix = 0.76,
            drive = 2.30, exhaustRasp = 0.82, whineOrder = 4.0, whineAmp = 0.045,
            inertiaAlpha = 0.0115, idleLopeAmp = 0.048, limiterHz = 26.0,
            outputGain = 0.96, popPitch = 340.0, popDecay = 14.0
        )

        private val INLINE_3_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 240.0, 480.0),
            pulseDecayMs = 8.4, pulseWeight = 0.44, subCrank = 0.22,
            h1 = 0.50, h2 = 0.34, h3 = 0.46, h4 = 0.20,
            exhaustResFreq = 860.0, exhaustDamp = 0.62, pipePeakMix = 0.52,
            drive = 1.88, exhaustRasp = 0.38, whineOrder = 4.5, whineAmp = 0.085,
            inertiaAlpha = 0.0085, idleLopeAmp = 0.016, limiterHz = 25.0,
            outputGain = 1.02, popPitch = 215.0, popDecay = 12.5
        )

        private val V_TWIN_45_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 315.0),
            pulseDecayMs = 19.5, pulseWeight = 0.76, subCrank = 0.44,
            h1 = 0.68, h2 = 0.38, h3 = 0.22, h4 = 0.08,
            exhaustResFreq = 310.0, exhaustDamp = 0.72, pipePeakMix = 0.40,
            drive = 2.02, exhaustRasp = 0.44, whineOrder = 1.5, whineAmp = 0.015,
            inertiaAlpha = 0.0034, idleLopeAmp = 0.068, limiterHz = 16.5,
            outputGain = 1.12, popPitch = 108.0, popDecay = 7.8
        )

        private val FLAT_6_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 120.0, 240.0, 360.0, 480.0, 600.0),
            pulseDecayMs = 9.0, pulseWeight = 0.22, subCrank = 0.14,
            h1 = 0.62, h2 = 0.26, h3 = 0.36, h4 = 0.16,
            exhaustResFreq = 490.0, exhaustDamp = 0.90, pipePeakMix = 0.28,
            drive = 1.38, exhaustRasp = 0.16, whineOrder = 6.0, whineAmp = 0.045,
            inertiaAlpha = 0.0038, idleLopeAmp = 0.004, limiterHz = 20.0,
            outputGain = 1.0, popPitch = 135.0, popDecay = 9.0
        )

        private val V4_CROSSPLANE_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 90.0, 270.0, 450.0),
            pulseDecayMs = 8.0, pulseWeight = 0.56, subCrank = 0.32,
            h1 = 0.48, h2 = 0.44, h3 = 0.34, h4 = 0.24,
            exhaustResFreq = 920.0, exhaustDamp = 0.58, pipePeakMix = 0.58,
            drive = 2.15, exhaustRasp = 0.52, whineOrder = 5.2, whineAmp = 0.135,
            inertiaAlpha = 0.0092, idleLopeAmp = 0.026, limiterHz = 24.5,
            outputGain = 1.06, popPitch = 230.0, popDecay = 12.0
        )

        private val INLINE_4_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 180.0, 360.0, 540.0),
            pulseDecayMs = 6.0, pulseWeight = 0.34, subCrank = 0.12,
            h1 = 0.48, h2 = 0.46, h3 = 0.38, h4 = 0.32,
            exhaustResFreq = 1140.0, exhaustDamp = 0.54, pipePeakMix = 0.64,
            drive = 2.08, exhaustRasp = 0.44, whineOrder = 5.5, whineAmp = 0.095,
            inertiaAlpha = 0.0125, idleLopeAmp = 0.008, limiterHz = 27.5,
            outputGain = 1.04, popPitch = 265.0, popDecay = 13.5
        )

        private val PEDAL_DRIVE_MODEL = Model(
            crankCycleDeg = 360.0,
            firingAnglesDeg = doubleArrayOf(0.0, 30.0, 60.0, 90.0, 120.0, 150.0, 180.0, 210.0, 240.0, 270.0, 300.0, 330.0),
            pulseDecayMs = 2.6, pulseWeight = 0.88, subCrank = 0.0,
            h1 = 0.08, h2 = 0.04, h3 = 0.02, h4 = 0.0,
            exhaustResFreq = 2650.0, exhaustDamp = 0.42, pipePeakMix = 0.85,
            drive = 1.15, exhaustRasp = 0.90, whineOrder = 1.8, whineAmp = 0.02,
            inertiaAlpha = 0.0085, idleLopeAmp = 0.0, limiterHz = 12.0,
            outputGain = 0.44, popPitch = 1600.0, popDecay = 22.0
        )

        private val ELECTRIC_HUB_MODEL = Model(
            crankCycleDeg = 360.0,
            firingAnglesDeg = doubleArrayOf(0.0),
            pulseDecayMs = 6.0, pulseWeight = 0.04, subCrank = 0.02,
            h1 = 0.22, h2 = 0.14, h3 = 0.08, h4 = 0.05,
            exhaustResFreq = 1650.0, exhaustDamp = 0.88, pipePeakMix = 0.22,
            drive = 1.10, exhaustRasp = 0.02, whineOrder = 9.8, whineAmp = 0.48,
            inertiaAlpha = 0.0155, idleLopeAmp = 0.0, limiterHz = 20.0,
            outputGain = 0.78, popPitch = 900.0, popDecay = 18.0
        )

        private val ELECTRIC_DUAL_MODEL = Model(
            crankCycleDeg = 360.0,
            firingAnglesDeg = doubleArrayOf(0.0, 180.0),
            pulseDecayMs = 5.0, pulseWeight = 0.05, subCrank = 0.04,
            h1 = 0.26, h2 = 0.18, h3 = 0.12, h4 = 0.08,
            exhaustResFreq = 1980.0, exhaustDamp = 0.82, pipePeakMix = 0.28,
            drive = 1.18, exhaustRasp = 0.04, whineOrder = 12.4, whineAmp = 0.56,
            inertiaAlpha = 0.0180, idleLopeAmp = 0.0, limiterHz = 24.0,
            outputGain = 0.84, popPitch = 1100.0, popDecay = 18.0
        )

        private val DIESEL_V8_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 90.0, 180.0, 270.0, 360.0, 450.0, 540.0, 630.0),
            pulseDecayMs = 22.0, pulseWeight = 0.78, subCrank = 0.56,
            h1 = 0.74, h2 = 0.46, h3 = 0.28, h4 = 0.14,
            exhaustResFreq = 215.0, exhaustDamp = 0.70, pipePeakMix = 0.44,
            drive = 2.38, exhaustRasp = 0.58, whineOrder = 16.5, whineAmp = 0.11,
            inertiaAlpha = 0.0026, idleLopeAmp = 0.052, limiterHz = 14.0,
            outputGain = 1.24, popPitch = 78.0, popDecay = 6.2
        )

        private val DIESEL_RIG_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 120.0, 240.0, 360.0, 480.0, 600.0),
            pulseDecayMs = 26.5, pulseWeight = 0.82, subCrank = 0.64,
            h1 = 0.80, h2 = 0.50, h3 = 0.30, h4 = 0.16,
            exhaustResFreq = 165.0, exhaustDamp = 0.74, pipePeakMix = 0.48,
            drive = 2.52, exhaustRasp = 0.62, whineOrder = 22.0, whineAmp = 0.14,
            inertiaAlpha = 0.0019, idleLopeAmp = 0.044, limiterHz = 11.5,
            outputGain = 1.32, popPitch = 62.0, popDecay = 5.4
        )

        private val V6_TWIN_TURBO_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 120.0, 240.0, 360.0, 480.0, 600.0),
            pulseDecayMs = 11.5, pulseWeight = 0.56, subCrank = 0.34,
            h1 = 0.62, h2 = 0.44, h3 = 0.32, h4 = 0.18,
            exhaustResFreq = 460.0, exhaustDamp = 0.62, pipePeakMix = 0.42,
            drive = 1.92, exhaustRasp = 0.34, whineOrder = 14.5, whineAmp = 0.14,
            inertiaAlpha = 0.0082, idleLopeAmp = 0.022, limiterHz = 21.0,
            outputGain = 1.08, popPitch = 195.0, popDecay = 9.2
        )

        private val V8_CROSSPLANE_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 90.0, 180.0, 270.0, 360.0, 450.0, 540.0, 630.0),
            pulseDecayMs = 17.0, pulseWeight = 0.72, subCrank = 0.52,
            h1 = 0.76, h2 = 0.48, h3 = 0.30, h4 = 0.16,
            exhaustResFreq = 285.0, exhaustDamp = 0.64, pipePeakMix = 0.46,
            drive = 2.28, exhaustRasp = 0.54, whineOrder = 9.5, whineAmp = 0.08,
            inertiaAlpha = 0.0056, idleLopeAmp = 0.056, limiterHz = 18.5,
            outputGain = 1.22, popPitch = 128.0, popDecay = 7.4
        )

        private val V10_NA_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 72.0, 144.0, 216.0, 288.0, 360.0, 432.0, 504.0, 576.0, 648.0),
            pulseDecayMs = 7.8, pulseWeight = 0.48, subCrank = 0.24,
            h1 = 0.58, h2 = 0.52, h3 = 0.40, h4 = 0.26,
            exhaustResFreq = 780.0, exhaustDamp = 0.46, pipePeakMix = 0.56,
            drive = 2.08, exhaustRasp = 0.48, whineOrder = 10.0, whineAmp = 0.12,
            inertiaAlpha = 0.0145, idleLopeAmp = 0.016, limiterHz = 26.0,
            outputGain = 1.12, popPitch = 280.0, popDecay = 12.5
        )

        private val V12_EXOTIC_MODEL = Model(
            crankCycleDeg = 720.0,
            firingAnglesDeg = doubleArrayOf(0.0, 60.0, 120.0, 180.0, 240.0, 300.0, 360.0, 420.0, 480.0, 540.0, 600.0, 660.0),
            pulseDecayMs = 6.4, pulseWeight = 0.44, subCrank = 0.18,
            h1 = 0.52, h2 = 0.56, h3 = 0.46, h4 = 0.34,
            exhaustResFreq = 980.0, exhaustDamp = 0.42, pipePeakMix = 0.62,
            drive = 1.98, exhaustRasp = 0.42, whineOrder = 12.0, whineAmp = 0.16,
            inertiaAlpha = 0.0172, idleLopeAmp = 0.012, limiterHz = 28.0,
            outputGain = 1.14, popPitch = 340.0, popDecay = 14.0
        )

        fun modelFor(config: EngineConfig): Model = when (config) {
            EngineConfig.SINGLE_CVT -> SINGLE_CVT_MODEL
            EngineConfig.SINGLE_4S -> SINGLE_4S_MODEL
            EngineConfig.PARALLEL_TWIN_270 -> PARALLEL_TWIN_270_MODEL
            EngineConfig.PARALLEL_TWIN_360 -> PARALLEL_TWIN_360_MODEL
            EngineConfig.TWO_STROKE_TWIN -> TWO_STROKE_TWIN_MODEL
            EngineConfig.INLINE_3 -> INLINE_3_MODEL
            EngineConfig.V_TWIN_45 -> V_TWIN_45_MODEL
            EngineConfig.FLAT_6 -> FLAT_6_MODEL
            EngineConfig.V4_CROSSPLANE -> V4_CROSSPLANE_MODEL
            EngineConfig.INLINE_4 -> INLINE_4_MODEL
            EngineConfig.V6_TWIN_TURBO -> V6_TWIN_TURBO_MODEL
            EngineConfig.V8_CROSSPLANE -> V8_CROSSPLANE_MODEL
            EngineConfig.V10_NA -> V10_NA_MODEL
            EngineConfig.V12_EXOTIC -> V12_EXOTIC_MODEL
            EngineConfig.PEDAL_DRIVE -> PEDAL_DRIVE_MODEL
            EngineConfig.ELECTRIC_HUB -> ELECTRIC_HUB_MODEL
            EngineConfig.ELECTRIC_DUAL -> ELECTRIC_DUAL_MODEL
            EngineConfig.DIESEL_V8 -> DIESEL_V8_MODEL
            EngineConfig.DIESEL_RIG -> DIESEL_RIG_MODEL
        }

        fun renderRevBlip(spec: EngineSpec, sr: Int): ShortArray {
            if (spec.config.isHuman) {
                return renderBicycleBellAndFreehub(sr)
            }
            if (spec.config.isElectric) {
                return renderElectricSpool(spec, sr)
            }
            val model = modelFor(spec.config)
            val durMs = 620
            val total = (sr * durMs) / 1000
            val accum = DoubleArray(total)
            val twoPiOverSr = TWO_PI / sr
            val invSr = 1.0 / sr
            val cyls = spec.cylinders.toDouble().coerceAtLeast(1.0)
            val fireScale = if (spec.config.isTwoStroke) cyls else cyls * 0.5
            val angles = model.firingAnglesDeg
            val cycleDeg = model.crankCycleDeg
            val pulseDecayCoeff = exp(-1000.0 / (sr * model.pulseDecayMs))
            val barkDecayCoeff = exp(-1000.0 / (sr * (model.pulseDecayMs * 0.34).coerceAtLeast(1.8)))

            var crankDeg = 0.0
            var bodyPhase = 0.0
            var whinePhase = 0.0
            var pulseEnv = 0.0
            var barkEnv = 0.0
            var svfLow = 0.0
            var svfBand = 0.0
            var noiseState = 0x2468ACE1

            for (i in 0 until total) {
                val t = i.toDouble() / total
                val normRpm = when {
                    t < 0.06 -> 0.08 + (t / 0.06) * 0.05
                    t < 0.42 -> {
                        val u = (t - 0.06) / 0.36
                        0.13 + (1.0 - exp(-u * 3.8)) * 0.87
                    }
                    else -> {
                        val u = (t - 0.42) / 0.58
                        0.95 * exp(-u * 2.3) + 0.05
                    }
                }.coerceIn(0.0, 1.0)

                val rpm = spec.idleRpm + (spec.redlineRpm - spec.idleRpm) * normRpm
                val rps = rpm / 60.0
                val prevDeg = crankDeg
                var nextDeg = prevDeg + rps * 360.0 * invSr
                val wrapped = nextDeg >= cycleDeg
                if (wrapped) nextDeg -= cycleDeg

                for (c in angles.indices) {
                    val fa = angles[c]
                    val hit = if (!wrapped) fa in prevDeg..<nextDeg else (fa >= prevDeg || fa < nextDeg)
                    if (hit) {
                        pulseEnv = (pulseEnv * 0.32 + 1.0).coerceAtMost(1.3)
                        barkEnv = (barkEnv * 0.25 + 1.0).coerceAtMost(1.35)
                    }
                }
                crankDeg = nextDeg
                pulseEnv *= pulseDecayCoeff
                barkEnv *= barkDecayCoeff

                noiseState = noiseState xor (noiseState shl 13)
                noiseState = noiseState xor (noiseState ushr 17)
                noiseState = noiseState xor (noiseState shl 5)
                val white = noiseState.toDouble() / Int.MAX_VALUE.toDouble()

                val fireHz = (rps * fireScale).coerceIn(18.0, 2600.0)
                bodyPhase += twoPiOverSr * fireHz
                val hWave = model.h1 * sin(bodyPhase) +
                    model.h2 * sin(bodyPhase * 2.0 + 0.32) +
                    model.h3 * sin(bodyPhase * 3.01) +
                    model.h4 * sin(bodyPhase * 4.02) +
                    model.subCrank * sin(crankDeg * (PI / 180.0))

                val impulseWave = (pulseEnv * 1.15 - 0.28) + barkEnv * white * model.exhaustRasp
                val eng = tanh((hWave * (1.0 - model.pulseWeight) + impulseWave * model.pulseWeight) * (model.drive + normRpm * 0.78))

                val resHz = (model.exhaustResFreq * (0.78 + normRpm * 0.85)).coerceIn(120.0, sr * 0.32)
                val f = (2.0 * sin(PI * resHz * invSr)).coerceIn(0.02, 0.62)
                val high = eng - svfLow - model.exhaustDamp * svfBand
                svfBand += f * high
                svfLow += f * svfBand
                var sample = svfLow * 0.72 + svfBand * model.pipePeakMix

                val whineHz = (rps * model.whineOrder).coerceIn(120.0, 4200.0)
                whinePhase += twoPiOverSr * whineHz
                sample += sin(whinePhase) * model.whineAmp * (0.2 + normRpm * 0.9)

                if (t > 0.48 && t < 0.82 && model.exhaustRasp > 0.30 && ((i % 780) < 42)) {
                    sample += white * 0.34 * model.exhaustRasp
                }

                val fadeIn = (t / 0.035).coerceIn(0.0, 1.0)
                val fadeOut = ((1.0 - t) / 0.18).coerceIn(0.0, 1.0)
                accum[i] = sample * fadeIn * fadeOut * (0.74 + normRpm * 0.26)
            }

            val out = ShortArray(total)
            var peak = 0.0001
            for (i in 0 until total) {
                val s = tanh(accum[i] * 1.52)
                accum[i] = s
                val a = abs(s)
                if (a > peak) peak = a
            }
            val norm = (0.90 / peak.coerceAtLeast(0.90)) * Short.MAX_VALUE
            for (i in 0 until total) {
                out[i] = (accum[i] * norm).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            return out
        }

        fun renderUpshiftPop(config: EngineConfig, sr: Int): ShortArray {
            val model = modelFor(config)
            val durMs = if (config == EngineConfig.V_TWIN_45) 95 else 68
            val total = (sr * durMs) / 1000
            val out = ShortArray(total)
            val twoPiOverSr = TWO_PI / sr
            var phase = 0.0
            var lp = 0.0
            var seed = 0x7F3A9C1D xor config.ordinal
            for (i in 0 until total) {
                val t = i.toDouble() / total
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                val white = seed.toDouble() / Int.MAX_VALUE.toDouble()
                lp += (white - lp) * (0.28 + model.exhaustRasp * 0.36)
                val f = model.popPitch * (1.0 - t * 0.65)
                phase += twoPiOverSr * f
                val att = (i / (sr * 0.0015).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
                val env = att * exp(-t * model.popDecay)
                val sig = tanh((sin(phase) * 0.68 + lp * (0.55 + model.exhaustRasp * 0.55)) * 2.02 * env)
                out[i] = (sig * 0.90 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            return out
        }

        /** Authentic crisp double-ding brass bicycle bell + fast coasting freehub ratchet ticks. */
        private fun renderBicycleBellAndFreehub(sr: Int): ShortArray {
            val durMs = 680
            val total = (sr * durMs) / 1000
            val out = ShortArray(total)
            val invSr = 1.0 / sr
            var nextTick = (sr * 0.04).toInt()
            var seed = 0x35C91A7B
            for (i in 0 until total) {
                val t = i * invSr
                var s = 0.0
                // Ding 1 at 0ms (2420 Hz bright dome + 2.74x overtone)
                val e1 = exp(-t * 9.5)
                s += (sin(TWO_PI * 2420.0 * t) * 0.65 + sin(TWO_PI * 6630.0 * t) * 0.25) * e1
                // Ding 2 at 145ms (slightly brighter striker rebound)
                if (t >= 0.145) {
                    val t2 = t - 0.145
                    val e2 = exp(-t2 * 8.2)
                    s += (sin(TWO_PI * 2460.0 * t2) * 0.72 + sin(TWO_PI * 6740.0 * t2) * 0.28) * e2
                }
                // High-speed freehub ratchet clicks
                if (i >= nextTick) {
                    val progress = i.toDouble() / total
                    nextTick += ((sr * (0.014 + progress * 0.018)).toInt()).coerceAtLeast(180)
                    seed = seed xor (seed shl 13)
                    seed = seed xor (seed ushr 17)
                    seed = seed xor (seed shl 5)
                    s += (seed.toDouble() / Int.MAX_VALUE.toDouble()) * 0.34
                }
                val fadeOut = ((total - i) / (sr * 0.08).coerceAtLeast(1.0)).coerceIn(0.0, 1.0)
                val sig = tanh(s * 0.95 * fadeOut)
                out[i] = (sig * 0.85 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            return out
        }

        /** Futuristic brushless DC e-bike torque spool-up zip with harmonic PWM inverter shimmer. */
        private fun renderElectricSpool(spec: EngineSpec, sr: Int): ShortArray {
            val durMs = 600
            val total = (sr * durMs) / 1000
            val out = ShortArray(total)
            val invSr = 1.0 / sr
            val dual = spec.config == EngineConfig.ELECTRIC_DUAL
            var p1 = 0.0
            var p2 = 0.0
            var lp = 0.0
            var seed = 0x5A1E3D71
            for (i in 0 until total) {
                val u = i.toDouble() / total
                val pitchEnv = if (u < 0.56) {
                    val a = u / 0.56
                    a * a * (3.0 - 2.0 * a)
                } else {
                    exp(-(u - 0.56) * 3.8)
                }
                val baseHz = (if (dual) 340.0 else 280.0) + pitchEnv * (if (dual) 2150.0 else 1450.0)
                val pwmHz = baseHz * (if (dual) 2.5 else 2.0)
                p1 += TWO_PI * baseHz * invSr
                p2 += TWO_PI * pwmHz * invSr
                seed = seed xor (seed shl 13)
                seed = seed xor (seed ushr 17)
                seed = seed xor (seed shl 5)
                val white = seed.toDouble() / Int.MAX_VALUE.toDouble()
                lp += (white - lp) * (0.14 + pitchEnv * 0.24)
                val env = (u / 0.04).coerceIn(0.0, 1.0) * ((1.0 - u) / 0.22).coerceIn(0.0, 1.0)
                val s = (sin(p1) * 0.52 + sin(p2) * (if (dual) 0.34 else 0.24) + sin(p1 * 3.0) * 0.14 + lp * 0.22) * env
                val sig = tanh(s * 1.45)
                out[i] = (sig * 0.86 * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            return out
        }
    }

    companion object {
        private val EMPTY_PCM = ShortArray(0)
        private val DETENT_CUES = arrayOf(
            SfxCue.DETENT_0, SfxCue.DETENT_1, SfxCue.DETENT_2, SfxCue.DETENT_3, SfxCue.DETENT_4
        )
        private val DIFFICULTY_CUES = arrayOf(
            SfxCue.DIFFICULTY_0, SfxCue.DIFFICULTY_1, SfxCue.DIFFICULTY_2,
            SfxCue.DIFFICULTY_3, SfxCue.DIFFICULTY_4
        )
    }
}
