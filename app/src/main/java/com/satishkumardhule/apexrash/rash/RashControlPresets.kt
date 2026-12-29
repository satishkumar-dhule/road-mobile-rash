package com.satishkumardhule.apexrash.rash

import kotlin.math.abs

/**
 * Stateless steering curve and control preset builders shared by the race loop and Controls Studio.
 */
internal object RashControlPresets {

    fun applySteerResponseCurve(raw: Float, deadzone: Float, sensitivity: Float): Float {
        val sign = if (raw < 0f) -1f else 1f
        val mag = abs(raw).coerceIn(0f, 1f)
        val dz = deadzone.coerceIn(0f, 0.25f)
        if (mag <= dz) return 0f
        val remapped = ((mag - dz) / (1f - dz).coerceAtLeast(0.05f)).coerceIn(0f, 1f)
        // Smooth linear+quadratic expo curve: surgical center precision + sharp outer lock
        val shaped = 0.55f * remapped + 0.45f * remapped * remapped
        return (sign * shaped * sensitivity.coerceIn(0.60f, 1.65f)).coerceIn(-1f, 1f)
    }

    fun forPreset(
        preset: RashControlPreset,
        current: RashControlConfig,
        tiltRawDeg: Float
    ): RashControlConfig = when (preset) {
        RashControlPreset.PRO_STICK -> RashControlConfig(
            steerMode = RashSteerMode.JOYSTICK,
            joystickStyle = RashJoystickStyle.FLOATING,
            handedness = RashHandedness.STANDARD,
            steerSensitivity = 1.08f,
            steerDeadzone = 0.06f,
            controlScale = 1.0f,
            hudOpacity = 0.88f,
            roadDragEnabled = true,
            joystickBrakePull = true,
            tiltZeroOffsetDeg = current.tiltZeroOffsetDeg
        )
        RashControlPreset.ARCADE_PADS -> RashControlConfig(
            steerMode = RashSteerMode.BUTTONS,
            handedness = RashHandedness.STANDARD,
            steerSensitivity = 1.0f,
            steerDeadzone = 0.05f,
            controlScale = 1.05f,
            hudOpacity = 0.92f,
            roadDragEnabled = true,
            tiltZeroOffsetDeg = current.tiltZeroOffsetDeg
        )
        RashControlPreset.GYRO_TILT -> RashControlConfig(
            steerMode = RashSteerMode.TILT,
            handedness = RashHandedness.STANDARD,
            steerSensitivity = 1.15f,
            steerDeadzone = 0.09f,
            controlScale = 1.0f,
            hudOpacity = 0.85f,
            roadDragEnabled = true,
            tiltZeroOffsetDeg = tiltRawDeg.coerceIn(-35f, 35f)
        )
        RashControlPreset.LEFTY_PRO -> RashControlConfig(
            steerMode = RashSteerMode.JOYSTICK,
            joystickStyle = RashJoystickStyle.FLOATING,
            handedness = RashHandedness.LEFT_HANDED,
            steerSensitivity = 1.08f,
            steerDeadzone = 0.06f,
            controlScale = 1.0f,
            hudOpacity = 0.88f,
            roadDragEnabled = true,
            joystickBrakePull = true,
            tiltZeroOffsetDeg = current.tiltZeroOffsetDeg
        )
    }
}
