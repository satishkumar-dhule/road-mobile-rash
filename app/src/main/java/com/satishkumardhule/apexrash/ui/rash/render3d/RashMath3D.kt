package com.satishkumardhule.apexrash.ui.rash.render3d

import kotlin.math.cos
import kotlin.math.sin

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
}

fun rotateY(v: Vec3, radians: Float): Vec3 {
    val c = cos(radians)
    val s = sin(radians)
    return Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c)
}

fun rotateX(v: Vec3, radians: Float): Vec3 {
    val c = cos(radians)
    val s = sin(radians)
    return Vec3(v.x, v.y * c - v.z * s, v.y * s + v.z * c)
}

fun projectPerspective(v: Vec3, width: Float, height: Float, fovScale: Float = 520f, zOffset: Float = 4f): Pair<Float, Float> {
    val z = (v.z + zOffset).coerceAtLeast(0.1f)
    val sx = width * 0.5f + (v.x / z) * fovScale
    val sy = height * 0.5f - (v.y / z) * fovScale
    return sx to sy
}
