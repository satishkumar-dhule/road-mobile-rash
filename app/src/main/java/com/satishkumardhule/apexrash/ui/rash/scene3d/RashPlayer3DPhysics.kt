package com.satishkumardhule.apexrash.ui.rash.scene3d

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal enum class Player3DAction(
    val label: String,
    val clipName: String,
    val durationSec: Float,
    val loop: Boolean
) {
    IDLE("IDLE", "Idle_Sword", 1.667f, true),
    RUN("RUN", "Run", 0.767f, true),
    JUMP("JUMP", "Roll", 0.62f, false),
    ROLL("ROLL", "Roll", 0.52f, false),
    PUNCH_L("PUNCH L", "Punch_Left", 0.44f, false),
    PUNCH_R("PUNCH R", "Punch_Right", 0.44f, false),
    KICK_L("KICK L", "Kick_Left", 0.50f, false),
    KICK_R("KICK R", "Kick_Right", 0.50f, false),
    SLASH("SLASH", "Sword_Slash", 0.58f, false),
    SHOOT("SHOOT", "Gun_Shoot", 0.42f, false),
    HIT("HIT!", "HitRecieve", 0.48f, false),
    KNOCKDOWN("DOWN!", "Death", 1.35f, false),
    WAVE("WAVE", "Wave", 1.25f, false)
}

internal enum class Prop3DKind {
    CRATE,
    NITRO_DRUM,
    BARRICADE
}

internal class Prop3D(
    val id: Int,
    val kind: Prop3DKind,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var rx: Float = 0f,
    var ry: Float = 0f,
    var rz: Float = 0f,
    var avx: Float = 0f,
    var avy: Float = 0f,
    var avz: Float = 0f,
    val radius: Float,
    val halfH: Float,
    val mass: Float,
    var hp: Float = 100f,
    var destroyed: Boolean = false,
    var hitFlash: Float = 0f
)

internal class Drone3D(
    var x: Float = 0f,
    var y: Float = 1.05f,
    var z: Float = -3.4f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var spinDeg: Float = 0f,
    var orbitPhase: Float = 0f,
    var stunTimer: Float = 0f,
    var chargeCooldown: Float = 3.2f,
    var charging: Boolean = false,
    var hitFlash: Float = 0f
)

internal class CopCarCollider(
    val x: Float,
    val z: Float,
    val yawDeg: Float,
    val halfW: Float = 0.90f,
    val halfL: Float = 1.85f,
    val height: Float = 1.18f
)

internal class Spark3D(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.4f,
    var size: Float = 0.06f,
    var r: Float = 1f,
    var g: Float = 0.8f,
    var b: Float = 0.2f
)

internal class Tracer3D(
    var active: Boolean = false,
    var x0: Float = 0f, var y0: Float = 0f, var z0: Float = 0f,
    var x1: Float = 0f, var y1: Float = 0f, var z1: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.14f,
    var r: Float = 0f, var g: Float = 0.94f, var b: Float = 1f
)

data class Arena3DTelemetry(
    val speedMs: Float = 0f,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val posZ: Float = 0f,
    val actionLabel: String = "IDLE",
    val airborne: Boolean = false,
    val collisions: Int = 0,
    val hitsLanded: Int = 0,
    val drumsLeft: Int = 3,
    val yawDeg: Int = 0,
    val pitchDeg: Int = 18
)

/**
 * Real-world 3D rigid-body physics, collision response, and action simulation engine
 * driving the interactive 360-degree player arena.
 */
internal class RashPlayer3DWorld {

    val arenaHalf = 6.0f
    private val gravity = -15.5f
    private val playerRadius = 0.36f
    private val playerMass = 82f

    // Player rigid-body state
    var px = 0f
    var py = 0f
    var pz = 0.8f
    var pvx = 0f
    var pvy = 0f
    var pvz = 0f
    var playerYawRad = 0f // 0 = facing +Z toward default front camera
    var playerGrounded = true
    var playerLeanRoll = 0f
    var playerLeanPitch = 0f
    var playerHitFlash = 0f
    var squashY = 1f

    // Skeletal animation crossfade state
    var action: Player3DAction = Player3DAction.IDLE
        private set
    var actionTimer = 0f
    var clipTimeSec = 0f
    var prevClipName: String? = null
    var prevClipTimeSec = 0f
    var prevClipLoop = true
    var blendAlpha = 1f
    private var comboFlip = false
    private var strikeApplied = false
    private var hitCountSinceReset = 0
    private var collisionCount = 0

    // Dynamic FX light feedback for GLSL shader
    var flashX = 0f
    var flashY = 1.4f
    var flashZ = 0f
    var flashR = 0f
    var flashG = 0f
    var flashB = 0f
    var flashIntensity = 0f
    var cameraShake = 0f
    var hitStopTimer = 0f

    // Input state (written from UI thread, consumed on GL thread)
    @Volatile var moveInputX = 0f
    @Volatile var moveInputY = 0f
    @Volatile var cameraYawDeg = 0f

    // Scene colliders & dynamic rigid bodies
    val copCars = arrayOf(
        CopCarCollider(x = -3.15f, z = -2.45f, yawDeg = 32f),
        CopCarCollider(x = 3.25f, z = -2.60f, yawDeg = -34f)
    )
    val props = ArrayList<Prop3D>(12)
    val drone = Drone3D()
    val sparks = Array(96) { Spark3D() }
    val tracers = Array(8) { Tracer3D() }
    private var sparkCursor = 0
    private var tracerCursor = 0
    private val rng = Random(42)

    init {
        resetArena()
    }

    fun resetArena() {
        px = 0f; py = 0f; pz = 0.85f
        pvx = 0f; pvy = 0f; pvz = 0f
        playerYawRad = 0f
        playerGrounded = true
        playerLeanRoll = 0f; playerLeanPitch = 0f
        playerHitFlash = 0f
        squashY = 1f
        transitionTo(Player3DAction.IDLE)
        hitCountSinceReset = 0
        collisionCount = 0
        flashIntensity = 0f
        cameraShake = 0f
        hitStopTimer = 0f

        props.clear()
        var id = 0
        // 4 armored steel crates
        props.add(Prop3D(id++, Prop3DKind.CRATE, -1.65f, 0.34f, 1.85f, radius = 0.36f, halfH = 0.34f, mass = 22f))
        props.add(Prop3D(id++, Prop3DKind.CRATE, 1.75f, 0.34f, 1.65f, radius = 0.36f, halfH = 0.34f, mass = 22f))
        props.add(Prop3D(id++, Prop3DKind.CRATE, 1.75f, 1.04f, 1.65f, radius = 0.34f, halfH = 0.32f, mass = 18f))
        props.add(Prop3D(id++, Prop3DKind.CRATE, -0.35f, 0.34f, 3.15f, radius = 0.36f, halfH = 0.34f, mass = 24f))
        // 3 explosive nitro barrels
        props.add(Prop3D(id++, Prop3DKind.NITRO_DRUM, -1.25f, 0.34f, -0.55f, radius = 0.25f, halfH = 0.34f, mass = 15f))
        props.add(Prop3D(id++, Prop3DKind.NITRO_DRUM, 1.45f, 0.34f, -0.45f, radius = 0.25f, halfH = 0.34f, mass = 15f))
        props.add(Prop3D(id++, Prop3DKind.NITRO_DRUM, 0.20f, 0.34f, 3.55f, radius = 0.25f, halfH = 0.34f, mass = 15f))
        // 2 steel road barricades
        props.add(Prop3D(id++, Prop3DKind.BARRICADE, -3.55f, 0.32f, 2.55f, ry = 28f, radius = 0.44f, halfH = 0.32f, mass = 28f))
        props.add(Prop3D(id++, Prop3DKind.BARRICADE, 3.65f, 0.32f, 2.25f, ry = -25f, radius = 0.44f, halfH = 0.32f, mass = 28f))

        drone.x = 0f; drone.y = 1.15f; drone.z = -3.35f
        drone.vx = 0f; drone.vy = 0f; drone.vz = 0f
        drone.stunTimer = 0f; drone.chargeCooldown = 3.5f; drone.charging = false; drone.hitFlash = 0f

        for (s in sparks) s.active = false
        for (tr in tracers) tr.active = false
    }

    fun triggerAction(kind: String) {
        when (kind) {
            "JUMP" -> {
                if (playerGrounded && action != Player3DAction.KNOCKDOWN) {
                    pvy = 7.1f
                    playerGrounded = false
                    squashY = 1.16f
                    transitionTo(Player3DAction.JUMP)
                    spawnSparks(px, 0.05f, pz, 10, Color(0xFF00F0FF), speed = 3.2f)
                }
            }
            "ROLL" -> {
                if (action != Player3DAction.KNOCKDOWN) {
                    val fx = sin(playerYawRad); val fz = cos(playerYawRad)
                    pvx = fx * 8.2f; pvz = fz * 8.2f
                    if (playerGrounded) pvy = 1.6f
                    playerGrounded = false
                    transitionTo(Player3DAction.ROLL)
                    spawnSparks(px, 0.12f, pz, 8, Color(0xFFFF2A85), speed = 2.8f)
                }
            }
            "PUNCH" -> {
                if (action != Player3DAction.KNOCKDOWN) {
                    comboFlip = !comboFlip
                    val next = if (comboFlip) Player3DAction.PUNCH_L else Player3DAction.PUNCH_R
                    val fx = sin(playerYawRad); val fz = cos(playerYawRad)
                    pvx += fx * 3.1f; pvz += fz * 3.1f
                    strikeApplied = false
                    transitionTo(next)
                }
            }
            "KICK" -> {
                if (action != Player3DAction.KNOCKDOWN) {
                    comboFlip = !comboFlip
                    val next = if (comboFlip) Player3DAction.KICK_L else Player3DAction.KICK_R
                    val fx = sin(playerYawRad); val fz = cos(playerYawRad)
                    pvx += fx * 4.2f; pvz += fz * 4.2f
                    strikeApplied = false
                    transitionTo(next)
                }
            }
            "SLASH" -> {
                if (action != Player3DAction.KNOCKDOWN) {
                    val fx = sin(playerYawRad); val fz = cos(playerYawRad)
                    pvx += fx * 4.6f; pvz += fz * 4.6f
                    strikeApplied = false
                    transitionTo(Player3DAction.SLASH)
                }
            }
            "SHOOT" -> {
                if (action != Player3DAction.KNOCKDOWN) {
                    transitionTo(Player3DAction.SHOOT)
                    performRaycastShot()
                }
            }
            "WAVE" -> {
                if (action == Player3DAction.IDLE || action == Player3DAction.RUN) {
                    transitionTo(Player3DAction.WAVE)
                }
            }
            "HIT_TEST" -> {
                // Launch a dramatic incoming collision impulse toward the player to demonstrate real knockback
                val dirX = if (rng.nextBoolean()) 1f else -1f
                val angle = playerYawRad + dirX * 0.35f + PI.toFloat()
                applyPlayerImpact(
                    ix = sin(angle) * 7.8f,
                    iy = 4.6f,
                    iz = cos(angle) * 7.8f,
                    knockdown = rng.nextFloat() < 0.45f
                )
            }
        }
    }

    private fun transitionTo(next: Player3DAction) {
        if (next == action && next.loop) return
        prevClipName = action.clipName
        prevClipTimeSec = clipTimeSec
        prevClipLoop = action.loop
        action = next
        actionTimer = 0f
        clipTimeSec = 0f
        blendAlpha = 0f
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.045f)
        if (hitStopTimer > 0f) {
            hitStopTimer = max(0f, hitStopTimer - dt)
            updateParticles(dt * 0.25f)
            return
        }

        // Decay shader flash & trauma shake
        flashIntensity = max(0f, flashIntensity - dt * 4.8f)
        cameraShake = max(0f, cameraShake - dt * 3.2f)
        playerHitFlash = max(0f, playerHitFlash - dt * 4.2f)
        squashY += (1f - squashY) * min(1f, dt * 11f)

        // Advance blend crossfade
        if (blendAlpha < 1f) {
            blendAlpha = min(1f, blendAlpha + dt * 9.5f)
        }
        actionTimer += dt
        clipTimeSec += dt
        prevClipTimeSec += dt

        // 1. Player horizontal locomotion relative to camera yaw
        val inX = moveInputX
        val inY = moveInputY // +1 = up/forward away from camera
        val inputMag = sqrt(inX * inX + inY * inY).coerceAtMost(1f)
        val canSteer = action != Player3DAction.KNOCKDOWN && action != Player3DAction.HIT && action != Player3DAction.ROLL
        if (canSteer && inputMag > 0.08f) {
            val camRad = Math.toRadians(cameraYawDeg.toDouble()).toFloat()
            // Camera sits at eye = (+sin(yaw)*d, +cos(yaw)*d), so forward on screen = (-sin(yaw), -cos(yaw))
            val fwdX = -sin(camRad); val fwdZ = -cos(camRad)
            val rightX = cos(camRad); val rightZ = -sin(camRad)
            val wishX = rightX * inX + fwdX * inY
            val wishZ = rightZ * inX + fwdZ * inY
            val wLen = sqrt(wishX * wishX + wishZ * wishZ).coerceAtLeast(1e-4f)
            val nx = wishX / wLen; val nz = wishZ / wLen
            val targetSpeed = 5.4f * inputMag
            val accel = if (playerGrounded) 24f else 10f
            pvx += (nx * targetSpeed - pvx) * min(1f, accel * dt)
            pvz += (nz * targetSpeed - pvz) * min(1f, accel * dt)
            val targetYaw = atan2(nx, nz)
            playerYawRad = lerpAngleRad(playerYawRad, targetYaw, min(1f, 12f * dt))
            if (action == Player3DAction.IDLE && playerGrounded) {
                transitionTo(Player3DAction.RUN)
            }
        } else if (playerGrounded && action != Player3DAction.ROLL) {
            val friction = if (action == Player3DAction.KNOCKDOWN) 6.5f else 10.5f
            pvx -= pvx * min(1f, friction * dt)
            pvz -= pvz * min(1f, friction * dt)
            if (action == Player3DAction.RUN && hypot2(pvx, pvz) < 0.4f) {
                transitionTo(Player3DAction.IDLE)
            }
        }

        // Apply melee hit spheres right at the punch/kick/slash impact window!
        if (!strikeApplied) {
            when (action) {
                Player3DAction.PUNCH_L, Player3DAction.PUNCH_R -> if (actionTimer >= 0.14f) {
                    strikeApplied = true
                    applyMeleeHit(range = 1.25f, arcRadius = 0.85f, impulse = 10.5f, lift = 2.6f, color = Color(0xFFFFD23F))
                }
                Player3DAction.KICK_L, Player3DAction.KICK_R -> if (actionTimer >= 0.16f) {
                    strikeApplied = true
                    applyMeleeHit(range = 1.45f, arcRadius = 0.95f, impulse = 16.5f, lift = 4.4f, color = Color(0xFFFF6B35))
                }
                Player3DAction.SLASH -> if (actionTimer >= 0.18f) {
                    strikeApplied = true
                    applyMeleeHit(range = 1.95f, arcRadius = 1.35f, impulse = 18.5f, lift = 3.8f, color = Color(0xFF00F0FF), wideArc = true)
                }
                else -> Unit
            }
        }

        // Return from one-shot actions smoothly
        if (!action.loop && actionTimer >= action.durationSec) {
            if (action == Player3DAction.KNOCKDOWN && !playerGrounded) {
                // Wait until landed before recovering
            } else {
                transitionTo(if (inputMag > 0.1f) Player3DAction.RUN else Player3DAction.IDLE)
            }
        }

        // 2. Integrate player gravity, velocity, lean & ground/hood support
        pvy += gravity * dt
        px += pvx * dt
        py += pvy * dt
        pz += pvz * dt

        val horizSpeed = hypot2(pvx, pvz)
        val targetPitch = ((horizSpeed * 1.8f) + (if (action == Player3DAction.ROLL) 14f else 0f)).coerceIn(-12f, 18f)
        playerLeanPitch += (targetPitch - playerLeanPitch) * min(1f, dt * 8f)
        playerLeanRoll += (0f - playerLeanRoll) * min(1f, dt * 8f)

        // Check elevated cop-car hood/roof support
        var floorY = 0f
        for (car in copCars) {
            val topY = copHoodHeightAt(car, px, pz)
            if (topY > 0f && py >= topY - 0.25f && pvy <= 0.5f) {
                floorY = max(floorY, topY)
            }
        }
        if (py <= floorY) {
            if (!playerGrounded && pvy < -3.2f) {
                squashY = 0.80f
                val impact = abs(pvy)
                collisionCount++
                spawnSparks(px, floorY + 0.04f, pz, 9, Color(0xFF00F0FF), speed = impact * 0.45f)
                if (action == Player3DAction.KNOCKDOWN && impact > 2.2f) {
                    // Bounce ragdoll slightly!
                    pvy = impact * 0.30f
                    cameraShake = max(cameraShake, 0.35f)
                } else {
                    pvy = 0f
                    playerGrounded = true
                    if (action == Player3DAction.JUMP) {
                        transitionTo(if (inputMag > 0.1f) Player3DAction.RUN else Player3DAction.IDLE)
                    }
                }
            } else {
                py = floorY
                pvy = 0f
                playerGrounded = true
            }
        } else {
            playerGrounded = false
        }

        // Player vs Arena Barrier Walls
        resolveWallBouncePlayer()

        // Player vs Cop Cars (solid OBB collision + slide)
        for (car in copCars) {
            resolveObbVsCirclePlayer(car)
        }

        // 3. Step Dynamic Rigid-Body Props
        stepProps(dt)

        // 4. Step Autonomous Patrol Drone
        stepDrone(dt)

        // 5. Update Sparks & Bullet Tracers
        updateParticles(dt)
    }

    private fun performRaycastShot() {
        val fx = sin(playerYawRad); val fz = cos(playerYawRad)
        val ox = px + fx * 0.38f
        val oy = py + 1.18f
        val oz = pz + fz * 0.38f
        val maxDist = 11.5f

        var bestT = maxDist
        var hitProp: Prop3D? = null
        var hitDrone = false
        var hitCop = false

        // Ray-sphere against props
        for (p in props) {
            if (p.destroyed) continue
            val dx = p.x - ox; val dz = p.z - oz
            val proj = dx * fx + dz * fz
            if (proj < 0.1f || proj > bestT) continue
            val perpSq = (dx * dx + dz * dz) - proj * proj
            val r = p.radius + 0.18f
            val dy = abs((p.y) - oy)
            if (perpSq <= r * r && dy <= p.halfH + 0.72f) {
                bestT = proj
                hitProp = p
                hitDrone = false
                hitCop = false
            }
        }
        // Ray-sphere against drone
        run {
            val dx = drone.x - ox; val dz = drone.z - oz
            val proj = dx * fx + dz * fz
            if (proj in 0.1f..bestT) {
                val perpSq = (dx * dx + dz * dz) - proj * proj
                if (perpSq <= 0.56f * 0.56f && abs(drone.y - oy) < 0.9f) {
                    bestT = proj
                    hitProp = null
                    hitDrone = true
                    hitCop = false
                }
            }
        }
        // Ray-circle approx against cop cars
        for (car in copCars) {
            val dx = car.x - ox; val dz = car.z - oz
            val proj = dx * fx + dz * fz
            if (proj in 0.1f..bestT) {
                val perpSq = (dx * dx + dz * dz) - proj * proj
                if (perpSq <= 1.25f * 1.25f) {
                    bestT = proj
                    hitProp = null
                    hitDrone = false
                    hitCop = true
                }
            }
        }

        val hx = ox + fx * bestT
        val hz = oz + fz * bestT
        // Muzzle flash light & kickback
        pvx -= fx * 2.2f; pvz -= fz * 2.2f
        setFlash(ox, oy, oz, 1f, 0.85f, 0.25f, 2.2f)
        cameraShake = max(cameraShake, 0.22f)
        spawnTracer(ox, oy, oz, hx, oy - 0.06f, hz, 0f, 0.94f, 1f)

        when {
            hitProp != null -> {
                hitCountSinceReset++
                collisionCount++
                val p = hitProp
                p.vx += fx * (150f / p.mass)
                p.vz += fz * (150f / p.mass)
                p.vy += 2.8f
                p.avx += (rng.nextFloat() - 0.5f) * 14f
                p.avz += (rng.nextFloat() - 0.5f) * 14f
                p.hitFlash = 1f
                p.hp -= 55f
                spawnSparks(hx, p.y + 0.1f, hz, 14, Color(0xFFFFD23F), speed = 5.6f)
                if (p.kind == Prop3DKind.NITRO_DRUM && p.hp <= 0f) {
                    detonateNitroDrum(p)
                }
            }
            hitDrone -> {
                hitCountSinceReset++
                collisionCount++
                drone.vx += fx * 11.5f
                drone.vz += fz * 11.5f
                drone.vy = 2.8f
                drone.stunTimer = 1.6f
                drone.charging = false
                drone.hitFlash = 1f
                spawnSparks(hx, drone.y, hz, 16, Color(0xFFFF2A85), speed = 6.2f)
            }
            hitCop -> {
                collisionCount++
                spawnSparks(hx, oy - 0.1f, hz, 12, Color(0xFF00F0FF), speed = 5.0f)
            }
            else -> spawnSparks(hx, oy - 0.05f, hz, 6, Color(0xFF00F0FF), speed = 3.2f)
        }
    }

    private fun applyMeleeHit(
        range: Float,
        arcRadius: Float,
        impulse: Float,
        lift: Float,
        color: Color,
        wideArc: Boolean = false
    ) {
        val fx = sin(playerYawRad); val fz = cos(playerYawRad)
        val cx = px + fx * (range * 0.62f)
        val cz = pz + fz * (range * 0.62f)
        var connected = false

        for (p in props) {
            if (p.destroyed) continue
            val dx = p.x - cx; val dz = p.z - cz
            val dist = hypot2(dx, dz)
            if (dist <= arcRadius + p.radius + (if (wideArc) 0.45f else 0f) && abs(p.y - (py + 0.6f)) < 1.25f) {
                connected = true
                hitCountSinceReset++
                collisionCount++
                val dirX = if (dist > 0.05f) (p.x - px) / hypot2(p.x - px, p.z - pz).coerceAtLeast(0.05f) else fx
                val dirZ = if (dist > 0.05f) (p.z - pz) / hypot2(p.x - px, p.z - pz).coerceAtLeast(0.05f) else fz
                val invM = 20f / p.mass
                p.vx += dirX * impulse * invM
                p.vz += dirZ * impulse * invM
                p.vy += lift
                p.avx += (rng.nextFloat() - 0.5f) * 18f
                p.avy += (rng.nextFloat() - 0.5f) * 16f
                p.avz += (rng.nextFloat() - 0.5f) * 18f
                p.hitFlash = 1f
                p.hp -= if (wideArc) 65f else 42f
                spawnSparks(p.x, p.y + 0.2f, p.z, 16, color, speed = 5.8f)
                if (p.kind == Prop3DKind.NITRO_DRUM && p.hp <= 0f) {
                    detonateNitroDrum(p)
                }
            }
        }

        // Check Patrol Drone
        run {
            val dx = drone.x - cx; val dz = drone.z - cz
            val dist = hypot2(dx, dz)
            if (dist <= arcRadius + 0.60f) {
                connected = true
                hitCountSinceReset++
                collisionCount++
                drone.vx += fx * (impulse * 0.9f)
                drone.vz += fz * (impulse * 0.9f)
                drone.vy += lift * 0.7f
                drone.stunTimer = 1.9f
                drone.charging = false
                drone.hitFlash = 1f
                spawnSparks(drone.x, drone.y, drone.z, 18, Color(0xFFFF2A85), speed = 6.5f)
            }
        }

        if (connected) {
            hitStopTimer = 0.042f
            cameraShake = max(cameraShake, 0.42f)
            setFlash(cx, py + 1.1f, cz, color.red, color.green, color.blue, 2.0f)
        }
    }

    private fun detonateNitroDrum(drum: Prop3D) {
        if (drum.destroyed) return
        drum.destroyed = true
        setFlash(drum.x, drum.y + 0.4f, drum.z, 1f, 0.42f, 0.08f, 4.2f)
        cameraShake = 0.85f
        hitStopTimer = 0.055f
        spawnSparks(drum.x, drum.y + 0.35f, drum.z, 34, Color(0xFFFF6B35), speed = 9.5f)

        val blastR = 3.8f
        // Blast player if inside radius
        run {
            val dx = px - drum.x; val dz = pz - drum.z
            val d = hypot2(dx, dz).coerceAtLeast(0.15f)
            if (d < blastR) {
                val falloff = 1f - d / blastR
                applyPlayerImpact((dx / d) * 10.5f * falloff, 6.2f * falloff + 1.5f, (dz / d) * 10.5f * falloff, knockdown = falloff > 0.48f)
            }
        }
        // Blast nearby props & chain-react other nitro drums!
        for (other in props) {
            if (other.id == drum.id || other.destroyed) continue
            val dx = other.x - drum.x; val dz = other.z - drum.z
            val d = hypot2(dx, dz).coerceAtLeast(0.15f)
            if (d < blastR) {
                val falloff = 1f - d / blastR
                other.vx += (dx / d) * 14f * falloff
                other.vz += (dz / d) * 14f * falloff
                other.vy += 6.5f * falloff + 1.5f
                other.avx += (rng.nextFloat() - 0.5f) * 20f
                other.avz += (rng.nextFloat() - 0.5f) * 20f
                other.hitFlash = 1f
                if (other.kind == Prop3DKind.NITRO_DRUM && falloff > 0.35f) {
                    other.hp -= 120f
                }
            }
        }
        // Blast drone
        run {
            val dx = drone.x - drum.x; val dz = drone.z - drum.z
            val d = hypot2(dx, dz).coerceAtLeast(0.15f)
            if (d < blastR) {
                val falloff = 1f - d / blastR
                drone.vx += (dx / d) * 15f * falloff
                drone.vz += (dz / d) * 15f * falloff
                drone.vy += 5.0f * falloff
                drone.stunTimer = 2.4f
                drone.hitFlash = 1f
            }
        }
    }

    private fun applyPlayerImpact(ix: Float, iy: Float, iz: Float, knockdown: Boolean) {
        pvx = ix
        pvy = max(pvy, iy)
        pvz = iz
        playerGrounded = false
        playerHitFlash = 1f
        cameraShake = max(cameraShake, if (knockdown) 0.72f else 0.42f)
        hitStopTimer = if (knockdown) 0.055f else 0.032f
        collisionCount++
        setFlash(px, py + 1.1f, pz, 1f, 0.14f, 0.28f, 2.2f)
        spawnSparks(px, py + 0.9f, pz, if (knockdown) 22 else 12, Color(0xFFFF1E42), speed = 5.4f)
        transitionTo(if (knockdown) Player3DAction.KNOCKDOWN else Player3DAction.HIT)
    }

    private fun stepProps(dt: Float) {
        for (i in props.indices) {
            val p = props[i]
            if (p.destroyed) continue
            if (p.hitFlash > 0f) p.hitFlash = max(0f, p.hitFlash - dt * 4.5f)
            if (p.kind == Prop3DKind.NITRO_DRUM && p.hp <= 0f) {
                detonateNitroDrum(p)
                continue
            }

            p.vy += gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.rx += p.avx * dt * 57.29578f
            p.ry += p.avy * dt * 57.29578f
            p.rz += p.avz * dt * 57.29578f

            // Floor & cop-car hood support
            var supportY = p.halfH
            for (car in copCars) {
                val hood = copHoodHeightAt(car, p.x, p.z)
                if (hood > 0f && p.y - p.halfH >= hood - 0.30f) {
                    supportY = max(supportY, hood + p.halfH)
                }
            }
            if (p.y <= supportY) {
                p.y = supportY
                if (p.vy < -1.8f) {
                    p.vy = -p.vy * 0.34f
                    p.vx *= 0.84f
                    p.vz *= 0.84f
                    p.avx *= 0.68f
                    p.avz *= 0.68f
                    spawnSparks(p.x, supportY - p.halfH + 0.04f, p.z, 4, Color(0xFFFFD23F), speed = 2.6f)
                } else {
                    p.vy = 0f
                    val damp = min(1f, dt * 6.5f)
                    p.vx -= p.vx * damp
                    p.vz -= p.vz * damp
                    p.avx -= p.avx * min(1f, dt * 9f)
                    p.avy -= p.avy * min(1f, dt * 7f)
                    p.avz -= p.avz * min(1f, dt * 9f)
                    // Gently settle upright when almost stopped
                    if (hypot2(p.vx, p.vz) < 0.35f) {
                        p.rx += (0f - p.rx) * min(1f, dt * 5f)
                        p.rz += (0f - p.rz) * min(1f, dt * 5f)
                    }
                }
            }

            // Arena walls bounce
            val lim = arenaHalf - p.radius
            if (p.x < -lim) { p.x = -lim; p.vx = abs(p.vx) * 0.55f; spawnSparks(p.x - p.radius, p.y, p.z, 5, Color(0xFF00F0FF), 3f) }
            if (p.x > lim) { p.x = lim; p.vx = -abs(p.vx) * 0.55f; spawnSparks(p.x + p.radius, p.y, p.z, 5, Color(0xFFFF2A85), 3f) }
            if (p.z < -lim) { p.z = -lim; p.vz = abs(p.vz) * 0.55f; spawnSparks(p.x, p.y, p.z - p.radius, 5, Color(0xFF00F0FF), 3f) }
            if (p.z > lim) { p.z = lim; p.vz = -abs(p.vz) * 0.55f; spawnSparks(p.x, p.y, p.z + p.radius, 5, Color(0xFFFF2A85), 3f) }

            // Prop vs Cop cars (OBB bounce)
            for (car in copCars) {
                if (p.y - p.halfH < car.height - 0.14f) {
                    resolveObbVsProp(car, p)
                }
            }

            // Player vs Prop (solid push / collide!)
            val dx = p.x - px; val dz = p.z - pz
            val d = hypot2(dx, dz)
            val minD = p.radius + playerRadius
            if (d < minD && abs(p.y - (py + 0.55f)) < p.halfH + 0.65f) {
                val nx = if (d > 1e-4f) dx / d else 1f
                val nz = if (d > 1e-4f) dz / d else 0f
                val pen = minD - d
                val invP = 1f / playerMass
                val invB = 1f / p.mass
                val totalInv = invP + invB
                px -= nx * pen * (invP / totalInv)
                pz -= nz * pen * (invP / totalInv)
                p.x += nx * pen * (invB / totalInv)
                p.z += nz * pen * (invB / totalInv)
                val rvx = p.vx - pvx; val rvz = p.vz - pvz
                val vn = rvx * nx + rvz * nz
                if (vn < 0f) {
                    val e = 0.42f
                    val j = -(1f + e) * vn / totalInv
                    pvx -= j * nx * invP; pvz -= j * nz * invP
                    p.vx += j * nx * invB; p.vz += j * nz * invB
                    if (abs(vn) > 2.2f) {
                        collisionCount++
                        spawnSparks((px + p.x) * 0.5f, p.y, (pz + p.z) * 0.5f, 6, Color(0xFFFFD23F), 3.4f)
                    }
                }
            }

            // Prop vs Prop elastic collisions
            for (j in i + 1 until props.size) {
                val q = props[j]
                if (q.destroyed) continue
                val ddx = q.x - p.x; val ddz = q.z - p.z; val ddy = q.y - p.y
                val distXZ = hypot2(ddx, ddz)
                val md = p.radius + q.radius
                if (distXZ < md && abs(ddy) < (p.halfH + q.halfH)) {
                    val nx = if (distXZ > 1e-4f) ddx / distXZ else 1f
                    val nz = if (distXZ > 1e-4f) ddz / distXZ else 0f
                    val pen = md - distXZ
                    val invA = 1f / p.mass; val invB = 1f / q.mass
                    val sumInv = invA + invB
                    p.x -= nx * pen * (invA / sumInv); p.z -= nz * pen * (invA / sumInv)
                    q.x += nx * pen * (invB / sumInv); q.z += nz * pen * (invB / sumInv)
                    val vn = (q.vx - p.vx) * nx + (q.vz - p.vz) * nz
                    if (vn < 0f) {
                        val imp = -1.42f * vn / sumInv
                        p.vx -= imp * nx * invA; p.vz -= imp * nz * invA
                        q.vx += imp * nx * invB; q.vz += imp * nz * invB
                        if (abs(vn) > 2.8f) {
                            collisionCount++
                            spawnSparks((p.x + q.x) * 0.5f, (p.y + q.y) * 0.5f, (p.z + q.z) * 0.5f, 5, Color(0xFFFFD23F), 3f)
                        }
                    }
                }
            }
        }
    }

    private fun stepDrone(dt: Float) {
        drone.spinDeg = (drone.spinDeg + dt * (if (drone.stunTimer > 0f) 420f else 135f)) % 360f
        if (drone.hitFlash > 0f) drone.hitFlash = max(0f, drone.hitFlash - dt * 4.5f)
        if (drone.stunTimer > 0f) {
            drone.stunTimer = max(0f, drone.stunTimer - dt)
            drone.vy += gravity * 0.65f * dt
            drone.x += drone.vx * dt; drone.y += drone.vy * dt; drone.z += drone.vz * dt
            if (drone.y < 0.45f) {
                drone.y = 0.45f
                drone.vy = abs(drone.vy) * 0.55f
                drone.vx *= 0.8f; drone.vz *= 0.8f
                spawnSparks(drone.x, 0.25f, drone.z, 6, Color(0xFFFF2A85), 3.6f)
            }
        } else {
            drone.orbitPhase += dt * 0.9f
            drone.chargeCooldown -= dt
            val targetY = 1.15f + sin(drone.orbitPhase * 2.4f) * 0.16f
            if (!drone.charging && drone.chargeCooldown <= 0f) {
                drone.charging = true
                drone.chargeCooldown = 4.6f
                val dx = px - drone.x; val dz = pz - drone.z
                val d = hypot2(dx, dz).coerceAtLeast(0.1f)
                drone.vx = (dx / d) * 6.2f
                drone.vz = (dz / d) * 6.2f
            } else if (drone.charging) {
                drone.vx *= (1f - min(1f, dt * 1.1f))
                drone.vz *= (1f - min(1f, dt * 1.1f))
                if (hypot2(drone.vx, drone.vz) < 1.2f) drone.charging = false
            } else {
                val tx = sin(drone.orbitPhase) * 2.6f
                val tz = -2.8f + cos(drone.orbitPhase * 0.7f) * 1.4f
                drone.vx += (tx - drone.x) * 2.2f * dt
                drone.vz += (tz - drone.z) * 2.2f * dt
                drone.vx *= (1f - min(1f, dt * 1.6f))
                drone.vz *= (1f - min(1f, dt * 1.6f))
            }
            drone.vy += (targetY - drone.y) * 6f * dt
            drone.vy *= (1f - min(1f, dt * 4f))
            drone.x += drone.vx * dt; drone.y += drone.vy * dt; drone.z += drone.vz * dt
        }

        val lim = arenaHalf - 0.55f
        if (drone.x < -lim) { drone.x = -lim; drone.vx = abs(drone.vx) * 0.7f }
        if (drone.x > lim) { drone.x = lim; drone.vx = -abs(drone.vx) * 0.7f }
        if (drone.z < -lim) { drone.z = -lim; drone.vz = abs(drone.vz) * 0.7f }
        if (drone.z > lim) { drone.z = lim; drone.vz = -abs(drone.vz) * 0.7f }

        // Drone vs Player collision!
        val dx = px - drone.x; val dz = pz - drone.z
        val d = hypot2(dx, dz)
        if (d < 0.76f && abs((py + 0.9f) - drone.y) < 1.05f && drone.stunTimer <= 0f) {
            val nx = if (d > 1e-4f) dx / d else 0f
            val nz = if (d > 1e-4f) dz / d else 1f
            px += nx * (0.78f - d)
            pz += nz * (0.78f - d)
            drone.vx = -nx * 4.5f; drone.vz = -nz * 4.5f
            drone.charging = false
            drone.stunTimer = 0.85f
            applyPlayerImpact(nx * 6.8f, 3.2f, nz * 6.8f, knockdown = hypot2(drone.vx, drone.vz) > 4.2f)
        }
    }

    private fun resolveWallBouncePlayer() {
        val lim = arenaHalf - playerRadius
        if (px < -lim) { px = -lim; if (pvx < -1.5f) { pvx = -pvx * 0.45f; collisionCount++; spawnSparks(px - playerRadius, py + 0.8f, pz, 6, Color(0xFF00F0FF), 3.4f) } else pvx = max(0f, pvx) }
        if (px > lim) { px = lim; if (pvx > 1.5f) { pvx = -pvx * 0.45f; collisionCount++; spawnSparks(px + playerRadius, py + 0.8f, pz, 6, Color(0xFFFF2A85), 3.4f) } else pvx = min(0f, pvx) }
        if (pz < -lim) { pz = -lim; if (pvz < -1.5f) { pvz = -pvz * 0.45f; collisionCount++; spawnSparks(px, py + 0.8f, pz - playerRadius, 6, Color(0xFF00F0FF), 3.4f) } else pvz = max(0f, pvz) }
        if (pz > lim) { pz = lim; if (pvz > 1.5f) { pvz = -pvz * 0.45f; collisionCount++; spawnSparks(px, py + 0.8f, pz + playerRadius, 6, Color(0xFFFF2A85), 3.4f) } else pvz = min(0f, pvz) }
    }

    private fun copHoodHeightAt(car: CopCarCollider, wx: Float, wz: Float): Float {
        val rad = Math.toRadians((-car.yawDeg).toDouble()).toFloat()
        val dx = wx - car.x; val dz = wz - car.z
        val lx = dx * cos(rad) - dz * sin(rad)
        val lz = dx * sin(rad) + dz * cos(rad)
        return if (abs(lx) <= car.halfW && abs(lz) <= car.halfL) {
            if (abs(lz) < 0.72f) car.height else 0.78f // cabin roof vs hood/trunk
        } else 0f
    }

    private fun resolveObbVsCirclePlayer(car: CopCarCollider) {
        if (py >= 0.76f) return
        val rad = Math.toRadians((-car.yawDeg).toDouble()).toFloat()
        val c = cos(rad); val s = sin(rad)
        val dx = px - car.x; val dz = pz - car.z
        val lx = dx * c - dz * s
        val lz = dx * s + dz * c
        val clx = lx.coerceIn(-car.halfW, car.halfW)
        val clz = lz.coerceIn(-car.halfL, car.halfL)
        val ex = lx - clx; val ez = lz - clz
        val dist = hypot2(ex, ez)
        if (dist < playerRadius) {
            val lnx: Float; val lnz: Float; val pen: Float
            if (dist > 1e-4f) {
                lnx = ex / dist; lnz = ez / dist; pen = playerRadius - dist
            } else {
                val ox = car.halfW - abs(lx); val oz = car.halfL - abs(lz)
                if (ox < oz) { lnx = if (lx >= 0f) 1f else -1f; lnz = 0f; pen = ox + playerRadius }
                else { lnx = 0f; lnz = if (lz >= 0f) 1f else -1f; pen = oz + playerRadius }
            }
            val wnx = lnx * c + lnz * s
            val wnz = -lnx * s + lnz * c
            px += wnx * pen; pz += wnz * pen
            val vn = pvx * wnx + pvz * wnz
            if (vn < 0f) {
                pvx -= 1.32f * vn * wnx
                pvz -= 1.32f * vn * wnz
                if (abs(vn) > 2.4f) {
                    collisionCount++
                    spawnSparks(px - wnx * playerRadius, py + 0.65f, pz - wnz * playerRadius, 8, Color(0xFF00F0FF), 4f)
                }
            }
        }
    }

    private fun resolveObbVsProp(car: CopCarCollider, p: Prop3D) {
        val rad = Math.toRadians((-car.yawDeg).toDouble()).toFloat()
        val c = cos(rad); val s = sin(rad)
        val dx = p.x - car.x; val dz = p.z - car.z
        val lx = dx * c - dz * s
        val lz = dx * s + dz * c
        val clx = lx.coerceIn(-car.halfW, car.halfW)
        val clz = lz.coerceIn(-car.halfL, car.halfL)
        val ex = lx - clx; val ez = lz - clz
        val dist = hypot2(ex, ez)
        if (dist < p.radius) {
            val lnx = if (dist > 1e-4f) ex / dist else 1f
            val lnz = if (dist > 1e-4f) ez / dist else 0f
            val pen = p.radius - dist
            val wnx = lnx * c + lnz * s
            val wnz = -lnx * s + lnz * c
            p.x += wnx * pen; p.z += wnz * pen
            val vn = p.vx * wnx + p.vz * wnz
            if (vn < 0f) {
                p.vx -= 1.55f * vn * wnx
                p.vz -= 1.55f * vn * wnz
                if (abs(vn) > 2.5f) {
                    collisionCount++
                    spawnSparks(p.x - wnx * p.radius, p.y, p.z - wnz * p.radius, 7, Color(0xFFFFD23F), 3.8f)
                }
            }
        }
    }

    private fun setFlash(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, intensity: Float) {
        flashX = x; flashY = y; flashZ = z
        flashR = r; flashG = g; flashB = b
        flashIntensity = intensity
    }

    private fun spawnSparks(x: Float, y: Float, z: Float, count: Int, color: Color, speed: Float) {
        repeat(count) {
            val sp = sparks[sparkCursor]
            sparkCursor = (sparkCursor + 1) % sparks.size
            val ang = rng.nextFloat() * 6.28318f
            val spd = speed * (0.4f + rng.nextFloat() * 0.9f)
            sp.active = true
            sp.x = x; sp.y = y; sp.z = z
            sp.vx = cos(ang) * spd
            sp.vy = (0.35f + rng.nextFloat() * 0.9f) * speed
            sp.vz = sin(ang) * spd
            sp.maxLife = 0.28f + rng.nextFloat() * 0.34f
            sp.life = sp.maxLife
            sp.size = 0.045f + rng.nextFloat() * 0.05f
            sp.r = color.red; sp.g = color.green; sp.b = color.blue
        }
    }

    private fun spawnTracer(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float, g: Float, b: Float) {
        val tr = tracers[tracerCursor]
        tracerCursor = (tracerCursor + 1) % tracers.size
        tr.active = true
        tr.x0 = x0; tr.y0 = y0; tr.z0 = z0
        tr.x1 = x1; tr.y1 = y1; tr.z1 = z1
        tr.maxLife = 0.14f
        tr.life = tr.maxLife
        tr.r = r; tr.g = g; tr.b = b
    }

    private fun updateParticles(dt: Float) {
        for (sp in sparks) {
            if (!sp.active) continue
            sp.life -= dt
            if (sp.life <= 0f) { sp.active = false; continue }
            sp.vy += gravity * 0.85f * dt
            sp.x += sp.vx * dt; sp.y += sp.vy * dt; sp.z += sp.vz * dt
            if (sp.y < 0.03f) {
                sp.y = 0.03f
                sp.vy = abs(sp.vy) * 0.4f
                sp.vx *= 0.72f; sp.vz *= 0.72f
            }
        }
        for (tr in tracers) {
            if (!tr.active) continue
            tr.life -= dt
            if (tr.life <= 0f) tr.active = false
        }
    }

    fun snapshotTelemetry(yawDeg: Float, pitchDeg: Float): Arena3DTelemetry {
        var drums = 0
        for (p in props) if (!p.destroyed && p.kind == Prop3DKind.NITRO_DRUM) drums++
        val normYaw = (((yawDeg % 360f) + 360f) % 360f).toInt()
        return Arena3DTelemetry(
            speedMs = hypot2(pvx, pvz),
            posX = px,
            posY = py,
            posZ = pz,
            actionLabel = if (!playerGrounded && action == Player3DAction.JUMP) "AIR" else action.label,
            airborne = !playerGrounded,
            collisions = collisionCount,
            hitsLanded = hitCountSinceReset,
            drumsLeft = drums,
            yawDeg = normYaw,
            pitchDeg = pitchDeg.toInt()
        )
    }

    private fun hypot2(a: Float, b: Float): Float = sqrt(a * a + b * b)

    private fun lerpAngleRad(a: Float, b: Float, t: Float): Float {
        var diff = (b - a) % (2f * PI.toFloat())
        if (diff > PI) diff -= 2f * PI.toFloat()
        if (diff < -PI) diff += 2f * PI.toFloat()
        return a + diff * t
    }
}
