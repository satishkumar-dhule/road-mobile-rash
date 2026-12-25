package com.example.ui.rash.gl

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Generates high-resolution 512x512 UV-mapped Character Skin Atlases and PBR Metallic/Roughness
 * maps for every Apex Rash operator, Highway Patrol Officer, and Civilian pedestrian.
 *
 * Atlases are consumed both as:
 *  - OpenGL ES textures (`uSkinTex`) on all live 60 FPS race & rival rigs
 *  - Embedded PNG `baseColorTexture` & `metallicRoughnessTexture` inside `.glb` glTF 2.0 assets
 *    rendered by Google Filament `ModelViewer` in the 3D Showroom.
 */
internal object RashSkinTextures {

    const val ATLAS_SIZE = 512

    data class SkinMaps(
        val styleId: Int,
        val albedoBitmap: Bitmap,
        val roughnessBitmap: Bitmap
    ) {
        fun encodeAlbedoPng(): ByteArray = encodePng(albedoBitmap)
        fun encodeRoughnessPng(): ByteArray = encodePng(roughnessBitmap)

        private fun encodePng(bmp: Bitmap): ByteArray {
            val out = ByteArrayOutputStream(32 * 1024)
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
            return out.toByteArray()
        }
    }

    /**
     * Builds the albedo and PBR metallic-roughness atlases for [styleId]:
     *  0 = GHOST-03 (Spetsnaz Digital EMR Camo + Olive Plate Rig)
     *  1 = VIPER-X (Night-Ops Hex Stealth Kevlar + Cyan Tactical Piping)
     *  2 = BLAZE (Lone Wolf Distressed Moto Leather + Sunlit Human Skin + Racing Stripes)
     *  3 = PHANTOM (Woodland Multicam + Ghillie Fiber Foliage)
     *  4 = VALKYRIE (Apex Marshal Crimson/Carbon MotoGP + Gold Trim)
     *  5 = HIGHWAY PATROL (Navy Ballistic Patrol Suit + Reflective Hi-Vis Chevrons)
     *  6 = CIVILIAN / PEDESTRIAN (Woven Indigo Denim & Cotton Tee)
     */
    fun generateAlbedoBitmap(styleId: Int, size: Int = 128): Bitmap {
        val w = size.coerceIn(64, 512)
        val h = size.coerceIn(64, 512)
        val albedo = IntArray(w * h)
        for (py in 0 until h) {
            val v = py.toFloat() / h.toFloat()
            for (px in 0 until w) {
                val u = px.toFloat() / w.toFloat()
                albedo[py * w + px] = sampleTexel(styleId, u, v).argb
            }
        }
        return Bitmap.createBitmap(albedo, w, h, Bitmap.Config.ARGB_8888)
    }

    fun generateSkinMaps(styleId: Int, size: Int = ATLAS_SIZE): SkinMaps {
        val w = size.coerceIn(64, 512)
        val h = size.coerceIn(64, 512)
        val albedo = IntArray(w * h)
        val pbr = IntArray(w * h)

        for (py in 0 until h) {
            val v = py.toFloat() / h.toFloat()
            for (px in 0 until w) {
                val u = px.toFloat() / w.toFloat()
                val (rgb, metallic, roughness) = sampleTexel(styleId, u, v)
                albedo[py * w + px] = rgb
                // glTF 2.0 metallicRoughnessTexture stores Roughness in G and Metallic in B
                val rByte = (roughness.coerceIn(0.08f, 0.96f) * 255f).toInt()
                val mByte = (metallic.coerceIn(0f, 1f) * 255f).toInt()
                pbr[py * w + px] = Color.rgb(255, rByte, mByte)
            }
        }

        val albedoBmp = Bitmap.createBitmap(albedo, w, h, Bitmap.Config.ARGB_8888)
        val roughBmp = Bitmap.createBitmap(pbr, w, h, Bitmap.Config.ARGB_8888)
        return SkinMaps(styleId, albedoBmp, roughBmp)
    }

    private data class Texel(val argb: Int, val metallic: Float, val roughness: Float)

    private fun sampleTexel(styleId: Int, u: Float, v: Float): Texel {
        // Subtle seamless 2D cloth weave / grain frequency
        val weave = (sin(u * 380f) * sin(v * 380f)) * 0.5f + 0.5f
        val macro = sin(u * 26f + sin(v * 18f) * 1.4f) * cos(v * 24f - cos(u * 15f) * 1.1f)
        val stitchX = abs((u * 8f) - floor(u * 8f) - 0.5f)
        val stitchY = abs((v * 8f) - floor(v * 8f) - 0.5f)
        val isSeam = (stitchX < 0.015f || stitchY < 0.015f) && ((u * 64f).toInt() % 2 == 0)

        var r: Float
        var g: Float
        var b: Float
        var rough = 0.72f
        var metal = 0.04f

        when (styleId) {
            0 -> {
                // 0. GHOST-03: Spetsnaz Digital EMR Micro-Pixel Camo + Ballistic Nylon Straps
                val gx = floor(u * 44f)
                val gy = floor(v * 44f)
                val hash = fractSin(gx * 12.9898f + gy * 78.233f)
                when {
                    hash > 0.78f -> { r = 0.24f; g = 0.28f; b = 0.20f } // Light moss pixel
                    hash > 0.48f -> { r = 0.14f; g = 0.18f; b = 0.13f } // Olive pixel
                    hash > 0.18f -> { r = 0.09f; g = 0.12f; b = 0.09f } // Deep spruce
                    else -> { r = 0.06f; g = 0.07f; b = 0.06f }         // Charcoal ink
                }
                // Horizontal MOLLE webbing bands
                if (abs(fract(v * 10f) - 0.5f) < 0.10f) {
                    r *= 0.80f; g *= 0.82f; b *= 0.78f
                    rough = 0.58f
                } else {
                    rough = 0.78f
                }
                r *= (0.90f + weave * 0.16f)
                g *= (0.90f + weave * 0.16f)
                b *= (0.90f + weave * 0.16f)
            }
            1 -> {
                // 1. VIPER-X: Night-Ops Hexagonal Kevlar Weave + Cyan Edge Piping
                val hy = floor(v * 46f)
                val hx = floor(u * 46f + (hy % 2f) * 0.5f)
                val fx = abs(u * 46f + (hy % 2f) * 0.5f - hx - 0.5f)
                val fy = abs(v * 46f - hy - 0.5f)
                val hexBorder = max(fx, fy)
                val isCellEdge = hexBorder > 0.38f
                r = if (isCellEdge) 0.16f else 0.08f
                g = if (isCellEdge) 0.20f else 0.10f
                b = if (isCellEdge) 0.25f else 0.14f
                rough = if (isCellEdge) 0.34f else 0.62f
                metal = if (isCellEdge) 0.30f else 0.10f

                // Tactical neon cyan piping along seam lines
                val cyanBand = abs(u - 0.24f) < 0.014f || abs(u - 0.76f) < 0.014f
                if (cyanBand) {
                    r = 0.14f; g = 0.76f; b = 0.92f
                    rough = 0.24f; metal = 0.15f
                }
            }
            2 -> {
                // 2. BLAZE: Distressed Espresso Moto Leather + Patina Edges + Twin White/Amber Stripes
                val pebble = (sin(u * 140f) * cos(v * 140f) * 0.5f + 0.5f) * 0.45f + (macro * 0.25f + 0.25f)
                r = 0.24f + pebble * 0.09f
                g = 0.14f + pebble * 0.06f
                b = 0.09f + pebble * 0.04f
                rough = 0.42f + pebble * 0.18f
                metal = 0.05f

                // Classic café-racer twin shoulder stripe
                if (abs(u - 0.46f) < 0.018f || abs(u - 0.54f) < 0.018f) {
                    r = 0.88f; g = 0.54f; b = 0.18f
                    rough = 0.34f
                }
            }
            3 -> {
                // 3. PHANTOM: Woodland Multicam + Ghillie Burlap Fiber Strands
                val s = sin(u * 18f + cos(v * 16f) * 1.4f) + cos(v * 20f - sin(u * 14f) * 1.2f)
                val fiber = sin(u * 95f + sin(v * 24f) * 3.5f) * 0.5f + 0.5f
                when {
                    s > 0.75f -> { r = 0.28f; g = 0.32f; b = 0.17f } // Sage olive
                    s > 0.0f -> { r = 0.16f; g = 0.24f; b = 0.13f }  // Forest moss
                    s > -0.75f -> { r = 0.24f; g = 0.18f; b = 0.11f } // Bark brown
                    else -> { r = 0.11f; g = 0.14f; b = 0.09f }       // Shadow pine
                }
                r *= (0.86f + fiber * 0.22f)
                g *= (0.86f + fiber * 0.22f)
                b *= (0.84f + fiber * 0.20f)
                rough = 0.86f
            }
            4 -> {
                // 4. VALKYRIE: Crimson/Carbon MotoGP 2x2 Twill Weave + Championship Gold Piping
                val twillPhase = (((u + v) * 90f).toInt() + ((u - v) * 90f).toInt()) and 3
                val carbonHi = twillPhase < 2
                val isRacingPanel = abs(u - 0.5f) < 0.22f
                if (isRacingPanel) {
                    r = if (carbonHi) 0.56f else 0.44f
                    g = if (carbonHi) 0.08f else 0.05f
                    b = if (carbonHi) 0.12f else 0.08f
                    rough = 0.26f; metal = 0.18f
                } else {
                    r = if (carbonHi) 0.11f else 0.07f
                    g = if (carbonHi) 0.12f else 0.07f
                    b = if (carbonHi) 0.14f else 0.09f
                    rough = 0.30f; metal = 0.26f
                }
                if (abs(abs(u - 0.5f) - 0.22f) < 0.014f) {
                    r = 0.88f; g = 0.72f; b = 0.24f
                    rough = 0.20f; metal = 0.75f
                }
            }
            5 -> {
                // 5. HIGHWAY PATROL: Deep Navy Ballistic Suit + Reflective Hi-Vis Chevrons
                val chevronPos = fract((v * 5.0f) + abs(u - 0.5f) * 3.0f)
                val isHiVis = v in 0.28f..0.72f && chevronPos < 0.34f
                if (isHiVis) {
                    r = 0.78f; g = 0.92f; b = 0.14f
                    rough = 0.22f; metal = 0.32f
                } else {
                    r = 0.08f * (0.90f + weave * 0.18f)
                    g = 0.12f * (0.90f + weave * 0.18f)
                    b = 0.24f * (0.90f + weave * 0.18f)
                    rough = 0.66f
                }
            }
            else -> {
                // 6. CIVILIAN / PEDESTRIAN: Indigo Denim Twill & Woven Knit
                val twill = ((u * 200f + v * 200f).toInt() and 1)
                val fade = 0.86f + 0.14f * macro
                r = (0.16f + twill * 0.03f) * fade
                g = (0.24f + twill * 0.04f) * fade
                b = (0.40f + twill * 0.05f) * fade
                rough = 0.84f
            }
        }

        if (isSeam) {
            r = min(1f, r * 1.18f + 0.04f)
            g = min(1f, g * 1.18f + 0.04f)
            b = min(1f, b * 1.18f + 0.04f)
        }

        // Convert to neutral warm white-balanced canvas modulation so multiplying by vertex armor/skin colors
        // never double-darkens the suit (normalize around ~0.82 brightness while keeping full pattern contrast)
        val luma = max(0.08f, (r * 0.299f + g * 0.587f + b * 0.114f))
        val lift = (0.85f / sqrt(luma)).coerceIn(0.85f, 2.2f)
        val cr = (r * lift).coerceIn(0f, 1f)
        val cg = (g * lift).coerceIn(0f, 1f)
        val cb = (b * lift).coerceIn(0f, 1f)

        val argb = Color.rgb(
            (cr * 255f).toInt().coerceIn(0, 255),
            (cg * 255f).toInt().coerceIn(0, 255),
            (cb * 255f).toInt().coerceIn(0, 255)
        )
        return Texel(argb, metal, rough)
    }

    private fun fract(v: Float): Float = v - floor(v)

    private fun fractSin(x: Float): Float {
        val s = sin(x) * 43758.5453f
        return s - floor(s)
    }
}
