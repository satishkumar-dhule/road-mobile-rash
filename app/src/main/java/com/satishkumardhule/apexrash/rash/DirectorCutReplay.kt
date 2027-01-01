package com.satishkumardhule.apexrash.rash

import androidx.compose.runtime.Immutable

/**
 * Multi-angle 3D cinema camera cuts played during the post-race Director's Cut replay.
 */
enum class DirectorCutAngle(val label: String) {
    LOW_HERO("LOW CHASE"),
    DRONE_ORBIT("DRONE SWEEP"),
    IMPACT_QUARTER("ACTION CAM"),
    CLIMAX_ORBIT("FINAL ORBIT")
}

/**
 * High-drama highlight metadata burned into 9:16 viral replay exports.
 */
@Immutable
data class ReplayHighlight(
    val eventType: String,
    val badgeTitle: String,
    val payoutText: String,
    val rivalQuote: String,
    val accentArgb: Long,
    val priority: Int,
    val frameCountAtTrigger: Int = 0
)

@Immutable
data class DirectorCutHudSnapshot(
    val active: Boolean = false,
    val progress: Float = 0f,
    val angle: DirectorCutAngle = DirectorCutAngle.LOW_HERO,
    val paused: Boolean = false,
    val manualAngle: Boolean = false,
    val durationSec: Float = 0f,
    val highlight: ReplayHighlight? = null
)

data class ReplayClipExportData(
    val frames: List<RashUiState>,
    val highlight: ReplayHighlight?,
    val trackName: String,
    val durationSec: Float
)

/**
 * Rolling ring buffer capturing the last ~10 seconds of immutable [RashUiState] snapshots
 * during active racing, automatically tagging high-drama Signal Trap / pursuit moments
 * for post-race Director's Cut slow-motion playback and 9:16 MP4 viral sharing.
 */
class DirectorCutReplay {
    private val lock = Any()
    private val ring = arrayOfNulls<RashUiState>(MAX_FRAMES)
    private var writeIdx = 0
    private var filledCount = 0
    private var recordDivider = 0

    // Immutable snapshot array frozen when playback starts
    private var clip: Array<RashUiState?> = emptyArray()
    private var clipLen = 0
    private var clipDurationSec = 0f
    private var bestRingHighlight: ReplayHighlight? = null
    private var frozenHighlight: ReplayHighlight? = null

    @Volatile var isActive: Boolean = false
        private set
    @Volatile var isPaused: Boolean = false
        private set
    @Volatile var currentProgress: Float = 0f
        private set
    @Volatile var currentAngle: DirectorCutAngle = DirectorCutAngle.LOW_HERO
        private set
    @Volatile var isManualAngle: Boolean = false
        private set

    private var lastWallNs: Long = 0L
    private var holdTimerSec: Float = 0f
    private var manualAngleOverride: DirectorCutAngle? = null

    fun clear() {
        synchronized(lock) {
            for (i in ring.indices) ring[i] = null
            writeIdx = 0
            filledCount = 0
            recordDivider = 0
            clip = emptyArray()
            clipLen = 0
            clipDurationSec = 0f
            bestRingHighlight = null
            frozenHighlight = null
            isActive = false
            isPaused = false
            currentProgress = 0f
            currentAngle = DirectorCutAngle.LOW_HERO
            isManualAngle = false
            manualAngleOverride = null
            holdTimerSec = 0f
            lastWallNs = 0L
        }
    }

    /**
     * Records every 2nd race frame (~30 Hz), plus always records dramatic slow-mo climax frames.
     */
    fun record(state: RashUiState, force: Boolean = false) {
        if (state.screen != RashScreen.RACE || state.overlay != RashOverlay.None) return
        if (state.countdownTimer > 0.05f) return
        synchronized(lock) {
            if (isActive) return
            recordDivider++
            if (!force && (recordDivider and 1) != 0) return
            ring[writeIdx] = state
            writeIdx = (writeIdx + 1) % MAX_FRAMES
            if (filledCount < MAX_FRAMES) filledCount++
        }
    }

    /**
     * Tags a high-drama event (AGGRESSIVE_CUT, BAITED_ESCAPE, POLICE_TAKEDOWN, CREST_WRECK)
     * so the 9:16 replay exporter burns in the peak quote bubble and payout badge.
     */
    fun markHighlight(
        eventType: String,
        badgeTitle: String,
        payoutText: String,
        rivalQuote: String,
        accentArgb: Long,
        priority: Int
    ) {
        synchronized(lock) {
            val cur = bestRingHighlight
            if (cur == null || priority >= cur.priority) {
                bestRingHighlight = ReplayHighlight(
                    eventType = eventType,
                    badgeTitle = badgeTitle,
                    payoutText = payoutText,
                    rivalQuote = rivalQuote,
                    accentArgb = accentArgb,
                    priority = priority,
                    frameCountAtTrigger = filledCount
                )
            }
        }
    }

    /**
     * Freezes the rolling ring buffer into a playable Director's Cut clip and starts looping playback.
     */
    fun start(finalState: RashUiState) {
        synchronized(lock) {
            val count = filledCount.coerceAtLeast(1)
            val arr = arrayOfNulls<RashUiState>(count)
            if (filledCount == 0) {
                arr[0] = finalState
            } else {
                val startIdx = (writeIdx - filledCount + MAX_FRAMES) % MAX_FRAMES
                for (i in 0 until filledCount) {
                    arr[i] = ring[(startIdx + i) % MAX_FRAMES]
                }
                arr[count - 1] = finalState
            }
            clip = arr
            clipLen = count
            frozenHighlight = bestRingHighlight ?: finalState.signalTrap.reactionPip?.let { pip ->
                ReplayHighlight(
                    eventType = if (pip.isBaited) "BAITED_ESCAPE" else "SIGNAL_TRAP",
                    badgeTitle = if (pip.isBaited) "BAITED!" else "BLOCKER BAITED",
                    payoutText = if (pip.isBaited) "+$175" else "+$375",
                    rivalQuote = pip.driverLine,
                    accentArgb = 0xFF22D3EE,
                    priority = 2,
                    frameCountAtTrigger = count
                )
            }
            // Approximate nominal duration at ~30 Hz capture (up to ~10 seconds)
            clipDurationSec = (count / 30f).coerceIn(1.2f, 10.0f)
            currentProgress = 0f
            holdTimerSec = 0f
            isPaused = false
            manualAngleOverride = null
            isManualAngle = false
            currentAngle = DirectorCutAngle.LOW_HERO
            lastWallNs = System.nanoTime()
            isActive = true
        }
    }

    fun stop() {
        synchronized(lock) {
            isActive = false
            isPaused = false
            holdTimerSec = 0f
            lastWallNs = 0L
        }
    }

    fun restart() {
        synchronized(lock) {
            if (!isActive || clipLen == 0) return
            currentProgress = 0f
            holdTimerSec = 0f
            isPaused = false
            manualAngleOverride = null
            isManualAngle = false
            currentAngle = DirectorCutAngle.LOW_HERO
            lastWallNs = System.nanoTime()
        }
    }

    fun togglePause(): Boolean {
        synchronized(lock) {
            isPaused = !isPaused
            lastWallNs = System.nanoTime()
            return isPaused
        }
    }

    /**
     * Cycles manually through Director's Cut camera angles, locking on user choice.
     */
    fun cycleAngle(): DirectorCutAngle {
        synchronized(lock) {
            val vals = DirectorCutAngle.entries
            val next = vals[(currentAngle.ordinal + 1) % vals.size]
            manualAngleOverride = next
            isManualAngle = true
            currentAngle = next
            return next
        }
    }

    fun hudSnapshot(): DirectorCutHudSnapshot {
        synchronized(lock) {
            return DirectorCutHudSnapshot(
                active = isActive,
                progress = currentProgress,
                angle = currentAngle,
                paused = isPaused,
                manualAngle = isManualAngle,
                durationSec = clipDurationSec,
                highlight = frozenHighlight ?: bestRingHighlight
            )
        }
    }

    /**
     * Returns an immutable export bundle of the frozen clip (or current ring buffer if queried live).
     */
    fun snapshotClipForExport(fallbackTrackName: String = "HIGHWAY CIRCUIT"): ReplayClipExportData {
        synchronized(lock) {
            val source = if (clipLen > 0) {
                clip.take(clipLen).filterNotNull()
            } else {
                val startIdx = (writeIdx - filledCount + MAX_FRAMES) % MAX_FRAMES
                List(filledCount) { i -> ring[(startIdx + i) % MAX_FRAMES] }.filterNotNull()
            }
            val trackIdx = source.lastOrNull()?.selectedTrackIndex ?: 0
            val trackName = RashCatalog.tracks.getOrNull(trackIdx)?.name ?: fallbackTrackName
            return ReplayClipExportData(
                frames = source,
                highlight = frozenHighlight ?: bestRingHighlight,
                trackName = trackName,
                durationSec = clipDurationSec.coerceAtLeast((source.size / 30f).coerceIn(1.2f, 10.0f))
            )
        }
    }

    /**
     * Returns the current replay frame for the OpenGL renderer with dramatic speed ramping:
     * - 0%..55%: 0.78x build-up
     * - 55%..86%: 0.42x dramatic slow-mo
     * - 86%..100%: 0.26x ultra slow-mo climax + brief heroic hold before looping
     */
    fun sampleFrame(fallback: RashUiState, overlay: RashOverlay): RashUiState {
        synchronized(lock) {
            if (!isActive || clipLen == 0) return fallback
            val nowNs = System.nanoTime()
            val dt = if (lastWallNs == 0L) 0f else ((nowNs - lastWallNs) / 1_000_000_000f).coerceIn(0f, 0.06f)
            lastWallNs = nowNs

            if (!isPaused && clipLen > 1) {
                if (currentProgress >= 1f) {
                    holdTimerSec += dt
                    if (holdTimerSec >= LOOP_HOLD_SEC) {
                        currentProgress = 0f
                        holdTimerSec = 0f
                    }
                } else {
                    val speedRamp = when {
                        currentProgress < 0.55f -> 0.78f
                        currentProgress < 0.86f -> 0.42f
                        else -> 0.26f
                    }
                    val step = (dt * speedRamp) / clipDurationSec.coerceAtLeast(1.2f)
                    currentProgress = (currentProgress + step).coerceAtMost(1f)
                }
            }

            currentAngle = manualAngleOverride ?: when {
                currentProgress < 0.30f -> DirectorCutAngle.LOW_HERO
                currentProgress < 0.62f -> DirectorCutAngle.DRONE_ORBIT
                currentProgress < 0.86f -> DirectorCutAngle.IMPACT_QUARTER
                else -> DirectorCutAngle.CLIMAX_ORBIT
            }

            val idx = ((currentProgress * (clipLen - 1)).toInt()).coerceIn(0, clipLen - 1)
            val sampled = clip[idx] ?: fallback
            return sampled.copy(
                screen = RashScreen.RACE,
                overlay = overlay,
                countdownTimer = 0f,
                eventBanner = null,
                eventBannerSub = null
            )
        }
    }

    companion object {
        const val MAX_FRAMES = 300 // ~10 seconds @ 30 Hz capture
        private const val LOOP_HOLD_SEC = 0.80f
    }
}
