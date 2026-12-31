package com.satishkumardhule.apexrash.rash

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Practical Newtonian gravity & vehicle dynamics model (SI-anchored to Earth g = 9.81 m/s²).
 * Zero per-frame allocations. Shared across longitudinal slopes, crest airtime, concave dip
 * compression, Coulomb tire friction (F = μ·N), aero downforce, mass-scaled inertia (F = m·a),
 * and landing impulse conservation.
 */
object NewtonianPhysics {
    /** Standard Earth gravitational acceleration (m/s²). */
    const val GRAVITY_M_S2 = 9.81f

    /** Unit conversions between imperial arcade HUD speed (MPH) and SI (m/s). */
    const val MPH_TO_MS = 0.44704f
    const val MS_TO_MPH = 2.23694f

    /** Reference mid-size sedan mass (kg) used to normalize catalog vehicle power/drag tuning. */
    const val REF_MASS_KG = 1480f

    /** Practical sea-level air density factor (kg/m³). */
    private const val AIR_DENSITY_HALF = 0.6125f

    /**
     * Exact gravitational acceleration component along an inclined road plane:
     *   a_parallel = -g * sin(theta),  where sin(theta) = slope / sqrt(1 + slope^2)
     * Returned in MPH/s so it plugs directly into longitudinal speed integration.
     */
    fun slopeGravityAccelMphS(roadSlope: Float): Float {
        val clampedSlope = roadSlope.coerceIn(-0.45f, 0.45f)
        val sinTheta = clampedSlope / sqrt(1f + clampedSlope * clampedSlope)
        return (-GRAVITY_M_S2 * sinTheta) * MS_TO_MPH
    }

    /** Exact cos(theta) normal-projection factor for an inclined road slope dy/dz. */
    fun slopeCosTheta(roadSlope: Float): Float {
        val clampedSlope = roadSlope.coerceIn(-0.45f, 0.45f)
        return 1f / sqrt(1f + clampedSlope * clampedSlope)
    }

    /** Exact sin(theta) projection factor for an inclined road slope dy/dz. */
    fun slopeSinTheta(roadSlope: Float): Float {
        val clampedSlope = roadSlope.coerceIn(-0.45f, 0.45f)
        return clampedSlope / sqrt(1f + clampedSlope * clampedSlope)
    }

    /**
     * Practical aerodynamic downforce acceleration (m/s²):
     *   a_down = (0.5 * rho * ClA * v^2) / m
     * Keeps fast cars planted in corners at 130–220 mph while staying lively at low speed.
     */
    fun aeroDownforceAccelM_S2(
        speedMs: Float,
        massKg: Float,
        aeroWingFactor: Float
    ): Float {
        val safeMass = massKg.coerceIn(600f, 6000f)
        // Effective Cl*A tuned around 0.65..1.65 m² for sport/GT/SUV profiles
        val clA = (0.62f * aeroWingFactor.coerceIn(0.85f, 1.85f)) * (safeMass / REF_MASS_KG).pow(0.32f)
        val forceN = AIR_DENSITY_HALF * clA * speedMs * speedMs
        return (forceN / safeMass).coerceIn(0f, 11.5f)
    }

    /**
     * Effective vertical normal load in G units (N / (m·g)):
     *   N / mg = (g·cos(theta) + a_downforce - v²·kappa_crest) / g
     *
     * - Returns 0f while airborne (zero tire load).
     * - Convex hill crest (crestRate > 0) unloads tires (approaching 0G -> ballistic lift-off!).
     * - Concave valley dip (crestRate < 0) compresses suspension above 1.0G -> boosted grip!
     */
    fun normalLoadG(
        roadSlope: Float,
        speedMs: Float,
        crestRate: Float,
        massKg: Float,
        aeroWingFactor: Float,
        airborne: Boolean
    ): Float {
        if (airborne) return 0f
        val gNormal = GRAVITY_M_S2 * slopeCosTheta(roadSlope)
        val aDown = aeroDownforceAccelM_S2(speedMs, massKg, aeroWingFactor)
        // Positive crestRate means road bends downward ahead (convex crest)
        val centripetalUnload = (crestRate * speedMs * speedMs).coerceIn(-9.5f, 13.5f)
        val netNormalAccel = gNormal + aDown - centripetalUnload
        return (netNormalAccel / GRAVITY_M_S2).coerceIn(0.10f, 1.95f)
    }

    /**
     * Coulomb friction law with realistic tire load sensitivity (μ·N^0.86):
     * - Light crests genuinely reduce steering/braking authority
     * - Valley dips & high-speed downforce bite harder into the asphalt
     * - Airborne tires provide zero road traction
     */
    fun tireLoadGripMult(normalG: Float, airborne: Boolean): Float {
        if (airborne || normalG <= 0.02f) return 0f
        return normalG.coerceIn(0.12f, 1.95f).pow(0.86f).coerceIn(0.18f, 1.62f)
    }

    /**
     * True Newton ballistic crest launch vertical velocity (m/s) when centripetal demand
     * over a convex hill exceeds normal gravity + downforce (N <= 0).
     */
    fun computeCrestTakeoffVy(
        speedMs: Float,
        roadSlope: Float,
        crestRate: Float,
        massKg: Float,
        aeroWingFactor: Float,
        jumpMult: Float
    ): Float {
        val gNormal = GRAVITY_M_S2 * slopeCosTheta(roadSlope)
        val aDown = aeroDownforceAccelM_S2(speedMs, massKg, aeroWingFactor)
        val crestExcess = (crestRate * speedMs * speedMs) - (gNormal + aDown)
        if (crestExcess <= 0.35f) return 0f
        // Launch along upward road tangent + excess vertical lift impulse
        val tangentVy = (speedMs * slopeSinTheta(roadSlope)).coerceAtLeast(0f)
        val liftVy = sqrt(crestExcess * 2.1f)
        return ((tangentVy * 0.48f + liftVy) * jumpMult.coerceIn(0.55f, 1.35f)).coerceIn(2.0f, 7.6f)
    }

    /**
     * Practical ballistic launch velocity (m/s) for an inclined stunt ramp under g = 9.81 m/s².
     * Produces clean 1.0–1.65s hangtime and ~1.2–3.2m peak height (clearing vehicles/barricades).
     */
    fun computeRampLaunchVy(speedMs: Float, jumpMult: Float): Float {
        val sinRampAngle = 0.128f // ~7.35° practical highway launch ramp
        val rawVy = speedMs * sinRampAngle + 1.85f
        return (rawVy * jumpMult.coerceIn(0.60f, 1.30f)).coerceIn(4.6f, 8.2f)
    }

    /**
     * Rolling resistance deceleration from normal load:
     *   F_rr = C_rr * N  ->  a_rr = C_rr * g * normalG
     */
    fun rollingResistanceMphS(
        normalG: Float,
        offRoad: Boolean,
        dirtAmount: Float
    ): Float {
        if (normalG <= 0.01f) return 0f
        val cRr = when {
            offRoad -> 0.075f
            dirtAmount > 0.35f -> 0.032f + dirtAmount * 0.025f
            else -> 0.016f
        }
        return cRr * GRAVITY_M_S2 * normalG * MS_TO_MPH
    }

    /**
     * Newton's 2nd Law mass inertia factors (relative to REF_MASS_KG = 1480 kg):
     * - Heavier vehicles resist aero drag & crosswinds more strongly
     * - Lighter vehicles change velocity & bounce more responsively
     */
    fun massAeroResistanceScale(massKg: Float): Float =
        (REF_MASS_KG / massKg.coerceIn(800f, 5600f)).pow(0.28f).coerceIn(0.68f, 1.24f)

    fun massCrosswindScale(massKg: Float): Float =
        (REF_MASS_KG / massKg.coerceIn(800f, 5600f)).pow(0.55f).coerceIn(0.45f, 1.22f)

    fun massLandingImpulseScale(massKg: Float): Float =
        (massKg.coerceIn(800f, 5600f) / REF_MASS_KG).pow(0.32f).coerceIn(0.82f, 1.48f)

    /**
     * Result of one ballistic vertical step under real Earth gravity (g = 9.81 m/s²).
     * Landing closing speed accounts for the slope of the road beneath the tires so
     * landing smoothly onto a downhill grade preserves momentum ("CLEAN LANDING").
     */
    data class VerticalStepResult(
        val y: Float,
        val vy: Float,
        val landed: Boolean,
        val impactSpeedMs: Float,
        val cleanDownhillLanding: Boolean
    )

    fun stepBallisticVertical(
        y: Float,
        vy: Float,
        dt: Float,
        speedMs: Float,
        roadSlope: Float,
        massKg: Float,
        aeroWingFactor: Float
    ): VerticalStepResult {
        // Galileo's equivalence principle: gravitational pull is strictly 9.81 m/s² for ALL masses!
        // Only aerodynamic wing downforce pushes higher-speed GT/hypercars slightly harder back to earth.
        val airDownforce = aeroDownforceAccelM_S2(speedMs, massKg, aeroWingFactor) * 0.22f
        val nextVy = vy - (GRAVITY_M_S2 + airDownforce) * dt
        val nextY = y + nextVy * dt
        return if (nextY <= 0f) {
            // Vertical velocity component of road surface moving beneath the car: v_road = v * sin(theta)
            val roadVerticalVel = speedMs * slopeSinTheta(roadSlope)
            val closingSpeed = abs(nextVy - roadVerticalVel).coerceAtLeast(0f)
            val cleanLand = closingSpeed < 3.4f && (roadSlope <= 0.02f || abs(nextVy) < 4.2f)
            VerticalStepResult(
                y = 0f,
                vy = 0f,
                landed = true,
                impactSpeedMs = closingSpeed,
                cleanDownhillLanding = cleanLand
            )
        } else {
            VerticalStepResult(
                y = nextY,
                vy = nextVy,
                landed = false,
                impactSpeedMs = 0f,
                cleanDownhillLanding = false
            )
        }
    }
}
