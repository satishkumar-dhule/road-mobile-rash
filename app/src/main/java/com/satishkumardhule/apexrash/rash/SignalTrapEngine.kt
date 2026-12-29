package com.satishkumardhule.apexrash.rash

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/**
 * Shared "Signal Trap" contract & architecture:
 * - Decoupled Event Bus matching the Signal Trap specification
 * - Tunable configuration for Petty Blocker AI and Exit Ramp tension loop
 * - Zero-allocation state evaluation for 60 FPS Android racing
 */
enum class SignalDirection(val laneSign: Int) {
    NONE(0),
    LEFT(-1),
    RIGHT(1)
}

enum class PettyAiState {
    CRUISING,
    SIGNAL_TRIGGERED,
    SPEED_MATCH_BLOCK,
    BAITED,
    WRECKED
}

enum class MergeQuality(
    val label: String,
    val bonusCash: Int,
    val accent: Color
) {
    CLEAN_MERGE("CLEAN MERGE", 250, Color(0xFF4ADE80)),
    AGGRESSIVE_CUT("AGGRESSIVE CUT", 375, Color(0xFFF59E0B)),
    BAITED_ESCAPE("BAITED ESCAPE", 175, Color(0xFF22D3EE)),
    MISSED_EXIT("MISSED EXIT", -75, Color(0xFFF43F5E))
}

@Immutable
data class SignalTrapConfig(
    val signalTriggerRangeM: Float = 32f,
    val blindSpotMinZ: Float = -14f,
    val blindSpotMaxZ: Float = 20f,
    val minReactionDelaySec: Float = 0.25f,
    val maxReactionDelaySec: Float = 0.34f,
    val exitIntervalMinM: Float = 440f,
    val exitIntervalMaxM: Float = 465f,
    val exitZoneHalfWidthM: Float = 28f,
    val pipDurationSec: Float = 1.80f,
    val baitSpeedDeltaMph: Float = 16f
)

@Immutable
data class ExitObjective(
    val exitNumber: Int,
    val exitName: String,
    val exitLaneIndex: Int, // 0 = left exit (LHT), 1 = right exit (RHT)
    val startZ: Float,
    val exitZ: Float,
    val isRightSide: Boolean,
    val lastAnnouncedMilestoneM: Int = 9999
) {
    val targetCenterX: Float
        get() = if (isRightSide) 0.56f else -0.56f
}

@Immutable
data class PettyReactionPip(
    val aiVehicleId: Int,
    val driverLine: String,
    val isBaited: Boolean,
    val remainingSec: Float,
    val maxSec: Float,
    val carColor: Color,
    val kind: TrafficKind
)

@Immutable
data class ExitResultStamp(
    val quality: MergeQuality,
    val exitName: String,
    val cashDelta: Int,
    val remainingSec: Float
)

@Immutable
data class SignalTrapTelemetry(
    val activeSignal: SignalDirection = SignalDirection.NONE,
    val signalBlinkOn: Boolean = false,
    val exitObjective: ExitObjective? = null,
    val exitDistanceM: Int = 0,
    val activeBlockerCount: Int = 0,
    val baitedCount: Int = 0,
    val exitsCleared: Int = 0,
    val exitsMissed: Int = 0,
    val reactionPip: PettyReactionPip? = null,
    val exitStamp: ExitResultStamp? = null,
    val lastSideCue: String? = null
)

/**
 * Strongly-typed Event Bus contract matching Signal Trap architecture.
 */
sealed interface SignalTrapEvent {
    data class OnTurnSignalToggled(
        val dir: SignalDirection,
        val isActive: Boolean
    ) : SignalTrapEvent

    data class OnExitApproaching(
        val distanceMeters: Float,
        val exitLaneIndex: Int,
        val exitName: String,
        val isRightSide: Boolean
    ) : SignalTrapEvent

    data class OnExitResult(
        val success: Boolean,
        val rating: MergeQuality,
        val exitName: String,
        val cashDelta: Int
    ) : SignalTrapEvent

    data class OnPettyBlockEngaged(
        val aiVehicleId: Int,
        val carColor: Color,
        val kind: TrafficKind,
        val isBaited: Boolean = false
    ) : SignalTrapEvent

    data class OnVehicleCollision(
        val x: Float,
        val z: Float,
        val impulse: Float,
        val isWreck: Boolean
    ) : SignalTrapEvent
}

fun interface SignalTrapEventListener {
    fun onEvent(event: SignalTrapEvent)
}

class SignalTrapEventBus {
    private val listeners = ArrayList<SignalTrapEventListener>(4)

    fun subscribe(listener: SignalTrapEventListener) {
        if (!listeners.contains(listener)) {
            listeners.add(listener)
        }
    }

    fun unsubscribe(listener: SignalTrapEventListener) {
        listeners.remove(listener)
    }

    fun emit(event: SignalTrapEvent) {
        for (i in 0 until listeners.size) {
            listeners[i].onEvent(event)
        }
    }

    fun clear() {
        listeners.clear()
    }
}

object SignalTrapAiEngine {
    private val BLOCK_LINES = arrayOf(
        "NOPE! MY LANE!",
        "OH NO YOU DON'T!",
        "NICE BLINKER!",
        "NOT TODAY!",
        "WAIT YOUR TURN!"
    )

    private val BAIT_LINES = arrayOf(
        "WAIT—WHAT?!",
        "HEY, FAKEOUT!",
        "OH, COME ON!",
        "WHOA, TOO FAST!"
    )

    private val EXIT_NAMES = arrayOf(
        "MIDTOWN RAMP",
        "BAYSIDE BLVD",
        "OAKRIDGE AVE",
        "HARBOR LOOP",
        "SUNSET PKWY",
        "PINEHURST RD",
        "APEX JUNCTION",
        "PACIFIC EXIT"
    )

    private val EXIT_NUMBERS = intArrayOf(47, 18, 24, 31, 42, 12, 55, 68, 77, 84)

    fun pickBlockLine(vehicleId: Int, isRival: Boolean = false): String =
        if (isRival) BLOCK_LINES[0] else BLOCK_LINES[abs(vehicleId) % BLOCK_LINES.size]
    fun pickBaitLine(vehicleId: Int): String = BAIT_LINES[abs(vehicleId) % BAIT_LINES.size]

    /**
     * Pure deterministic speed-match calculation clamped safely inside highway bounds.
     * Matches: v_ai = clamp(v_player + offset, minSpeed, maxSpeed)
     */
    fun computeMatchedSpeed(
        playerSpeedMph: Float,
        offsetMph: Float,
        minSpeedMph: Float = 12f,
        maxSpeedMph: Float = 175f
    ): Float = (playerSpeedMph + offsetMph).coerceIn(minSpeedMph, maxSpeedMph)

    /**
     * Pure step for a single same-way TrafficCar under Signal Trap rules.
     * Returns a Pair-free updated TrafficCar and invokes callbacks only on state transitions.
     */
    fun stepTrafficCar(
        car: TrafficCar,
        dt: Float,
        playerX: Float,
        playerZ: Float,
        playerSpeedMph: Float,
        playerBraking: Boolean,
        playerSignal: SignalDirection,
        signalJustCancelled: Boolean,
        config: SignalTrapConfig,
        onEngaged: (TrafficCar) -> Unit,
        onBaited: (TrafficCar) -> Unit
    ): TrafficCar {
        if (car.oncoming ||
            car.kind == TrafficKind.BICYCLE ||
            car.kind == TrafficKind.E_BIKE ||
            car.kind == TrafficKind.HEAVY_TRUCK
        ) {
            return car
        }
        if (car.aiState == PettyAiState.WRECKED) {
            return car.copy(
                speed = (car.speed - 65f * dt).coerceAtLeast(0f),
                x = (car.x + (if (car.x >= 0f) 0.55f else -0.55f) * dt).coerceIn(-1.18f, 1.18f)
            )
        }

        val dz = car.z - playerZ
        val dx = car.x - playerX
        val inTargetLane = when (playerSignal) {
            SignalDirection.LEFT -> dx < -0.06f && dx > -0.92f
            SignalDirection.RIGHT -> dx > 0.06f && dx < 0.92f
            SignalDirection.NONE -> false
        }
        val withinTrigger = abs(dz) <= config.signalTriggerRangeM

        return when (car.aiState) {
            PettyAiState.CRUISING -> {
                if (playerSignal != SignalDirection.NONE && inTargetLane && withinTrigger && playerSpeedMph > 14f) {
                    val bDir = if (dx > 0f) SignalDirection.LEFT else SignalDirection.RIGHT
                    if (car.reactionDelay <= 0.01f) {
                        val locked = car.copy(
                            aiState = PettyAiState.SPEED_MATCH_BLOCK,
                            pettyTimer = 4.6f,
                            targetOffsetZ = dz.coerceIn(-2.5f, 4.5f),
                            pettyEngagedOnce = true,
                            blinkerDir = bDir
                        )
                        onEngaged(locked)
                        locked
                    } else {
                        car.copy(
                            aiState = PettyAiState.SIGNAL_TRIGGERED,
                            pettyTimer = car.reactionDelay.coerceIn(config.minReactionDelaySec, config.maxReactionDelaySec),
                            targetOffsetZ = dz.coerceIn(-2.5f, 4.5f),
                            blinkerDir = bDir
                        )
                    }
                } else {
                    car.copy(blinkerDir = SignalDirection.NONE)
                }
            }

            PettyAiState.SIGNAL_TRIGGERED -> {
                if (playerSignal == SignalDirection.NONE || !inTargetLane) {
                    // Player bluffed before AI even locked in!
                    car.copy(aiState = PettyAiState.CRUISING, pettyTimer = 0f, blinkerDir = SignalDirection.NONE)
                } else {
                    val leftDelay = car.pettyTimer - dt
                    if (leftDelay <= 0f) {
                        val locked = car.copy(
                            aiState = PettyAiState.SPEED_MATCH_BLOCK,
                            pettyTimer = 4.6f,
                            pettyEngagedOnce = true,
                            blinkerDir = if (dx > 0f) SignalDirection.LEFT else SignalDirection.RIGHT
                        )
                        onEngaged(locked)
                        locked
                    } else {
                        car.copy(pettyTimer = leftDelay)
                    }
                }
            }

            PettyAiState.SPEED_MATCH_BLOCK -> {
                val speedGap = abs(playerSpeedMph - car.speed)
                val reactionLagLeft = if (playerBraking && car.reactionDelay > 0f) {
                    (car.reactionDelay - dt).coerceAtLeast(0f)
                } else if (!playerBraking) {
                    0.30f
                } else {
                    0f
                }
                val playerBaited = signalJustCancelled ||
                    playerSignal == SignalDirection.NONE ||
                    !inTargetLane ||
                    (playerBraking && speedGap >= config.baitSpeedDeltaMph) ||
                    (playerSpeedMph >= 20f && speedGap >= config.baitSpeedDeltaMph + 12f)

                if (playerBaited) {
                    val overshootDir = if (playerBraking || playerSpeedMph < car.speed) 1f else -1f
                    val baitedSpeed = (car.speed + overshootDir * 24f).coerceIn(22f, 182f)
                    val baited = car.copy(
                        aiState = PettyAiState.BAITED,
                        speed = baitedSpeed,
                        pettyTimer = 2.0f,
                        blinkerDir = SignalDirection.NONE
                    )
                    onBaited(baited)
                    baited
                } else {
                    // Mirror player velocity + tight longitudinal lock (2m..4.1m true door-to-door overlap),
                    // holding pre-brake speed during the 0.30s reaction lag so brake-checks bait cleanly!
                    val holdOffset = car.targetOffsetZ.coerceIn(2.0f, 4.1f)
                    val dzError = (holdOffset - dz).coerceIn(-12f, 12f)
                    val matched = computeMatchedSpeed(
                        playerSpeedMph = playerSpeedMph,
                        offsetMph = dzError * 2.4f
                    )
                    val nextSpeed = if (playerBraking && reactionLagLeft > 0f) {
                        car.speed
                    } else {
                        car.speed + (matched - car.speed) * (dt * 11.5f).coerceAtMost(1f)
                    }
                    val idealBlockX = (playerX + playerSignal.laneSign * 0.43f).coerceIn(-0.67f, 0.67f)
                    val nextX = car.x + (idealBlockX - car.x) * (dt * 3.2f).coerceAtMost(1f)
                    val rem = car.pettyTimer - dt
                    if (rem <= 0f || abs(dz) > config.signalTriggerRangeM + 16f) {
                        car.copy(aiState = PettyAiState.CRUISING, pettyTimer = 0f, blinkerDir = SignalDirection.NONE)
                    } else {
                        car.copy(x = nextX, speed = nextSpeed, pettyTimer = rem, reactionDelay = reactionLagLeft)
                    }
                }
            }

            PettyAiState.BAITED -> {
                val rem = car.pettyTimer - dt
                val settleTarget = if (car.kind == TrafficKind.HEAVY_TRUCK) 46f else 58f
                val nextSpeed = car.speed + (settleTarget - car.speed) * (dt * 1.8f).coerceAtMost(1f)
                if (rem <= 0f) {
                    car.copy(aiState = PettyAiState.CRUISING, speed = nextSpeed, pettyTimer = 0f, blinkerDir = SignalDirection.NONE)
                } else {
                    car.copy(speed = nextSpeed, pettyTimer = rem)
                }
            }

            PettyAiState.WRECKED -> car
        }
    }

    fun buildNextExit(
        currentZ: Float,
        trackLength: Float,
        isLeftHandTraffic: Boolean,
        sequenceIdx: Int,
        config: SignalTrapConfig = SignalTrapConfig()
    ): ExitObjective? {
        val spacing = config.exitIntervalMinM +
            Random.nextFloat() * (config.exitIntervalMaxM - config.exitIntervalMinM)
        var exitZ = currentZ + spacing
        // Avoid placing a Bypass Exit directly over a Start/Finish Lap Archway (multiple of LAP_LENGTH_M)
        val lapLen = GameConstants.LAP_LENGTH_M
        if (lapLen > 300f) {
            val modLap = exitZ % lapLen
            if (modLap < 140f) {
                exitZ += (140f - modLap)
            } else if (modLap > lapLen - 150f) {
                exitZ += (lapLen - modLap) + 145f
            }
        }
        val isRight = !isLeftHandTraffic
        val nameIdx = if (sequenceIdx == 0) 0 else abs(sequenceIdx * 3 + 1) % EXIT_NAMES.size
        val numIdx = if (sequenceIdx == 0) 0 else abs(sequenceIdx * 2 + 3) % EXIT_NUMBERS.size
        return ExitObjective(
            exitNumber = EXIT_NUMBERS[numIdx],
            exitName = EXIT_NAMES[nameIdx],
            exitLaneIndex = if (isRight) 1 else 0,
            startZ = max(currentZ, exitZ - 520f),
            exitZ = exitZ,
            isRightSide = isRight
        )
    }
}
