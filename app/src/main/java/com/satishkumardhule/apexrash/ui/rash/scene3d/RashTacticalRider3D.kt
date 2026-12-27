package com.satishkumardhule.apexrash.ui.rash.scene3d

import android.content.Context
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashOperatorSpec
import com.satishkumardhule.apexrash.rash.RashWeapon

enum class Scene3DMode {
    BUSTED,
    WRECKED,
    VICTORY
}

/**
 * Real CC0-1.0 GLB 3D scene composer (Quaternius Cyberpunk Character + Patrol Interceptor)
 * paired with our customizable 3D player superbike.
 *
 * Uses single-frame skeletal animation poses (`HitRecieve`, `Death`, `Idle_Sword`)
 * baked via [RashGlbLoader], with automatic fallback to procedural geometry if
 * assets cannot be loaded (e.g. preview / headless unit test).
 */
internal object RashTacticalRider3D {

    private const val ASSET_CYBER_RIDER = "models/cyber_rider.glb"
    private const val ASSET_PATROL_COP = "models/patrol_cop.glb"

    fun buildSceneMesh(
        mode: Scene3DMode,
        operator: RashOperatorSpec,
        bike: RashBikeSpec,
        weapon: RashWeapon,
        context: Context? = null
    ): RashMeshBuilder {
        val mb = RashMeshBuilder(65536)
        buildCyberFloor(mb, mode)

        val bladeAccent = weapon.accent
        val darkAccent = operator.accentColor.copy(
            red = operator.accentColor.red * 0.45f,
            green = operator.accentColor.green * 0.45f,
            blue = operator.accentColor.blue * 0.45f
        )
        val visorGlow = when (mode) {
            Scene3DMode.BUSTED -> Color(0xFFD9303E)
            Scene3DMode.WRECKED -> Color(0xFFD97724)
            Scene3DMode.VICTORY -> Color(0xFF6BA6CC)
        }
        val riderOverrides = mapOf(
            "Main" to operator.suitColor,
            "Accent" to operator.accentColor,
            "Accent_Dark" to darkAccent,
            "Material" to visorGlow,
            "Black" to Color(0xFF151923),
            "Blade" to bladeAccent,
            "Blade_Edge" to Color(
                red = (bladeAccent.red * 0.65f + 0.35f).coerceIn(0f, 1f),
                green = (bladeAccent.green * 0.65f + 0.35f).coerceIn(0f, 1f),
                blue = (bladeAccent.blue * 0.65f + 0.35f).coerceIn(0f, 1f),
                alpha = 1f
            )
        )
        val copOverrides = mapOf(
            "White" to Color(0xFFDCE6F2),
            "Windows" to Color(0xFF0A1D33),
            "Grey" to Color(0xFF5D6B7E),
            "Headlights" to Color(0xFFE8F7FF),
            "TailLights" to Color(0xFFFF1E42),
            "BlueLights" to Color(0xFF00A8FF),
            "WhiteLights" to Color(0xFFFFFFFF),
            "Black" to Color(0xFF101521)
        )

        when (mode) {
            Scene3DMode.BUSTED -> {
                // Upright parked player superbike
                val bikeM = FloatArray(16)
                Matrix.setIdentityM(bikeM, 0)
                Matrix.translateM(bikeM, 0, 0.72f, 0f, 0.20f)
                Matrix.rotateM(bikeM, 0, -28f, 0f, 1f, 0f)
                Matrix.rotateM(bikeM, 0, 8f, 0f, 0f, 1f)
                buildSuperbike3D(mb, bike, bikeM, damaged = false)

                // Real CC0 cyber tactical rider recoiling under police strobe lights
                val riderM = FloatArray(16)
                Matrix.setIdentityM(riderM, 0)
                Matrix.translateM(riderM, 0, -0.56f, 0f, 0.42f)
                Matrix.rotateM(riderM, 0, 22f, 0f, 1f, 0f)
                val riderLoaded = context != null && RashGlbLoader.appendGlb(
                    context = context,
                    assetPath = ASSET_CYBER_RIDER,
                    target = mb,
                    options = RashGlbLoader.LoadOptions(
                        animationName = "HitRecieve",
                        animationTimeNorm = 0.35f,
                        uniformScale = 1.24f,
                        groundToZeroY = true,
                        materialOverrides = riderOverrides,
                        excludeMeshNames = setOf("Cube.027"),
                        excludeNodeNames = setOf("Sword"),
                        rootTransform = riderM,
                        brightnessBoost = 1.1f
                    )
                )
                if (!riderLoaded) {
                    buildTacticalRider(mb, operator, weapon, riderM, pose = RiderPose.KNEEL_BUSTED)
                }

                // Real CC0 Highway Patrol Interceptors framing the arrest
                val copL = FloatArray(16)
                Matrix.setIdentityM(copL, 0)
                Matrix.translateM(copL, 0, -1.95f, 0f, -2.15f)
                Matrix.rotateM(copL, 0, 32f, 0f, 1f, 0f)
                val copLLoaded = context != null && RashGlbLoader.appendGlb(
                    context = context,
                    assetPath = ASSET_PATROL_COP,
                    target = mb,
                    options = RashGlbLoader.LoadOptions(
                        uniformScale = 0.96f,
                        groundToZeroY = true,
                        materialOverrides = copOverrides,
                        rootTransform = copL,
                        brightnessBoost = 1.12f
                    )
                )
                if (!copLLoaded) buildPatrolInterceptor(mb, copL)

                val copR = FloatArray(16)
                Matrix.setIdentityM(copR, 0)
                Matrix.translateM(copR, 0, 2.05f, 0f, -2.45f)
                Matrix.rotateM(copR, 0, -34f, 0f, 1f, 0f)
                val copRLoaded = context != null && RashGlbLoader.appendGlb(
                    context = context,
                    assetPath = ASSET_PATROL_COP,
                    target = mb,
                    options = RashGlbLoader.LoadOptions(
                        uniformScale = 0.96f,
                        groundToZeroY = true,
                        materialOverrides = copOverrides,
                        rootTransform = copR,
                        brightnessBoost = 1.12f
                    )
                )
                if (!copRLoaded) buildPatrolInterceptor(mb, copR)
            }

            Scene3DMode.WRECKED -> {
                // Superbike tipped hard onto asphalt on its side + rider sprawled beside it + debris
                val bikeM = FloatArray(16)
                Matrix.setIdentityM(bikeM, 0)
                Matrix.translateM(bikeM, 0, 0.56f, 0.36f, -0.15f)
                Matrix.rotateM(bikeM, 0, -38f, 0f, 1f, 0f)
                Matrix.rotateM(bikeM, 0, 76f, 0f, 0f, 1f)
                buildSuperbike3D(mb, bike, bikeM, damaged = true)

                val riderM = FloatArray(16)
                Matrix.setIdentityM(riderM, 0)
                Matrix.translateM(riderM, 0, -0.78f, 0f, 0.72f)
                Matrix.rotateM(riderM, 0, 46f, 0f, 1f, 0f)
                val riderLoaded = context != null && RashGlbLoader.appendGlb(
                    context = context,
                    assetPath = ASSET_CYBER_RIDER,
                    target = mb,
                    options = RashGlbLoader.LoadOptions(
                        animationName = "Death",
                        animationTimeNorm = 0.95f,
                        uniformScale = 1.24f,
                        groundToZeroY = true,
                        materialOverrides = riderOverrides,
                        excludeMeshNames = setOf("Cube.027"),
                        excludeNodeNames = setOf("Sword"),
                        rootTransform = riderM,
                        brightnessBoost = 1.12f
                    )
                )
                if (!riderLoaded) {
                    buildTacticalRider(mb, operator, weapon, riderM, pose = RiderPose.WRECK_DOWN)
                }

                // Scattered fairing shards
                val shardCols = arrayOf(bike.primaryColor, bike.accentColor, Color(0xFF1E293B), Color(0xFFFF6B35))
                val shardPos = arrayOf(
                    floatArrayOf(-0.15f, 0.04f, 1.05f, 0.28f, 0.04f, 0.16f, 22f),
                    floatArrayOf(1.25f, 0.03f, 0.72f, 0.22f, 0.03f, 0.18f, -41f),
                    floatArrayOf(-0.55f, 0.03f, -0.82f, 0.32f, 0.04f, 0.12f, 65f),
                    floatArrayOf(0.82f, 0.03f, -1.15f, 0.20f, 0.05f, 0.20f, 14f)
                )
                for (i in shardPos.indices) {
                    val p = shardPos[i]
                    mb.addBox(p[0], p[1], p[2], p[3], p[4], p[5], shardCols[i], rx = 4f, ry = p[6], rz = 3f)
                }
            }

            Scene3DMode.VICTORY -> {
                // Hero bike parked angled on center-right, real CC0 cyber rider standing tall with glowing blade
                val bikeM = FloatArray(16)
                Matrix.setIdentityM(bikeM, 0)
                Matrix.translateM(bikeM, 0, 0.62f, 0f, -0.10f)
                Matrix.rotateM(bikeM, 0, -32f, 0f, 1f, 0f)
                Matrix.rotateM(bikeM, 0, 6f, 0f, 0f, 1f)
                buildSuperbike3D(mb, bike, bikeM, damaged = false)

                val riderM = FloatArray(16)
                Matrix.setIdentityM(riderM, 0)
                Matrix.translateM(riderM, 0, -0.62f, 0f, 0.22f)
                Matrix.rotateM(riderM, 0, 20f, 0f, 1f, 0f)
                val riderLoaded = context != null && RashGlbLoader.appendGlb(
                    context = context,
                    assetPath = ASSET_CYBER_RIDER,
                    target = mb,
                    options = RashGlbLoader.LoadOptions(
                        animationName = "Idle_Sword",
                        animationTimeNorm = 0.25f,
                        uniformScale = 1.24f,
                        groundToZeroY = true,
                        materialOverrides = riderOverrides,
                        rootTransform = riderM,
                        brightnessBoost = 1.15f
                    )
                )
                if (!riderLoaded) {
                    buildTacticalRider(mb, operator, weapon, riderM, pose = RiderPose.HERO_STAND)
                }
            }
        }

        return mb
    }

    private enum class RiderPose {
        KNEEL_BUSTED,
        WRECK_DOWN,
        HERO_STAND
    }

    private fun buildCyberFloor(mb: RashMeshBuilder, mode: Scene3DMode) {
        val asphalt = Color(0xFF1A1E24)
        val jointCol = Color(0xFF111419)
        val paintWhite = Color(0xFFD8DFE8).copy(alpha = 0.58f)
        val paintAmber = when (mode) {
            Scene3DMode.BUSTED -> Color(0xFFD9303E).copy(alpha = 0.55f)
            Scene3DMode.WRECKED -> Color(0xFFD9822B).copy(alpha = 0.62f)
            Scene3DMode.VICTORY -> Color(0xFFE5B23A).copy(alpha = 0.68f)
        }
        // Weathered damp asphalt deck
        mb.addBox(0f, -0.04f, 0f, 16f, 0.08f, 16f, asphalt)

        // Concrete expansion joints
        for (i in -5..5) {
            val pos = i * 1.45f
            mb.addBox(pos, 0.002f, 0f, 0.025f, 0.004f, 15.5f, jointCol)
            mb.addBox(0f, 0.002f, pos, 15.5f, 0.004f, 0.025f, jointCol)
        }
        // Painted road bay markings & shoulder lane lines
        for (side in -1..1 step 2) {
            mb.addBox(side * 2.85f, 0.005f, 0f, 0.11f, 0.006f, 14f, paintWhite)
        }
        for (d in -3..3) {
            mb.addBox(0f, 0.005f, d * 1.95f, 0.09f, 0.006f, 0.92f, paintAmber)
        }
        // Subtle painted inspection pad corners
        mb.addBox(0f, 0.004f, -2.4f, 4.6f, 0.005f, 0.08f, paintAmber)
        mb.addBox(0f, 0.004f, 2.4f, 4.6f, 0.005f, 0.08f, paintAmber)
    }

    private fun buildTacticalRider(
        mb: RashMeshBuilder,
        operator: RashOperatorSpec,
        weapon: RashWeapon,
        root: FloatArray,
        pose: RiderPose
    ) {
        val suit = operator.suitColor
        val armorDark = Color(0xFF141821)
        val armorPlate = Color(0xFF232A38)
        val accent = operator.accentColor
        val visorGlow = when (pose) {
            RiderPose.KNEEL_BUSTED -> Color(0xFFD9303E)
            RiderPose.WRECK_DOWN -> Color(0xFFD97724)
            RiderPose.HERO_STAND -> Color(0xFF6BA6CC)
        }
        val skinGlove = Color(0xFF1B2028)
        val bootColor = Color(0xFF11141C)

        val hipY = when (pose) {
            RiderPose.HERO_STAND -> 0.94f
            RiderPose.KNEEL_BUSTED -> 0.56f
            RiderPose.WRECK_DOWN -> 0.28f
        }
        val torsoTiltX = when (pose) {
            RiderPose.HERO_STAND -> 4f
            RiderPose.KNEEL_BUSTED -> 10f
            RiderPose.WRECK_DOWN -> -28f
        }
        val torsoTiltZ = if (pose == RiderPose.WRECK_DOWN) 16f else 0f

        // Pelvis / tactical duty belt
        mb.addBox(0f, hipY, 0f, 0.34f, 0.16f, 0.22f, armorDark, rx = torsoTiltX * 0.4f, parent = root)
        mb.addBox(0f, hipY + 0.04f, 0.115f, 0.10f, 0.06f, 0.03f, accent, parent = root) // belt buckle
        mb.addBox(-0.18f, hipY, 0.02f, 0.06f, 0.11f, 0.08f, armorPlate, parent = root) // hip pouch
        mb.addBox(0.18f, hipY, 0.02f, 0.06f, 0.11f, 0.08f, armorPlate, parent = root)

        // Torso & Ballistic Plate Carrier (Level-3 inspired tactical silhouette)
        val torsoM = FloatArray(16)
        Matrix.setIdentityM(torsoM, 0)
        Matrix.translateM(torsoM, 0, 0f, hipY + 0.30f, 0f)
        Matrix.rotateM(torsoM, 0, torsoTiltX, 1f, 0f, 0f)
        Matrix.rotateM(torsoM, 0, torsoTiltZ, 0f, 0f, 1f)
        val torsoWorld = FloatArray(16)
        Matrix.multiplyMM(torsoWorld, 0, root, 0, torsoM, 0)

        mb.addBox(0f, 0f, 0f, 0.38f, 0.50f, 0.24f, suit, parent = torsoWorld)
        // Front ballistic plate & pouches
        mb.addBox(0f, 0.03f, 0.135f, 0.30f, 0.36f, 0.06f, armorPlate, parent = torsoWorld)
        mb.addBox(-0.08f, -0.09f, 0.175f, 0.07f, 0.12f, 0.04f, armorDark, parent = torsoWorld)
        mb.addBox(0f, -0.09f, 0.175f, 0.07f, 0.12f, 0.04f, armorDark, parent = torsoWorld)
        mb.addBox(0.08f, -0.09f, 0.175f, 0.07f, 0.12f, 0.04f, armorDark, parent = torsoWorld)
        // Chest diagonal tactical accent strip
        mb.addBox(0f, 0.13f, 0.17f, 0.24f, 0.03f, 0.02f, accent, parent = torsoWorld)
        // Rear ballistic pack / mini nitro cylinder
        mb.addBox(0f, 0.02f, -0.17f, 0.28f, 0.34f, 0.12f, armorDark, parent = torsoWorld)
        mb.addCylinder(0.09f, 0.02f, -0.24f, 0.042f, 0.042f, 0.28f, segs = 10, color = Color(0xFF3E6A8F), parent = torsoWorld)

        // Armored Shoulder Pauldrons
        mb.addEllipsoid(-0.24f, 0.18f, 0f, 0.11f, 0.09f, 0.11f, rings = 7, segs = 10, color = armorPlate, parent = torsoWorld)
        mb.addEllipsoid(0.24f, 0.18f, 0f, 0.11f, 0.09f, 0.11f, rings = 7, segs = 10, color = armorPlate, parent = torsoWorld)

        // Tactical Armored Combat Helmet (original dome + chin guard + glowing visor!)
        val headY = 0.42f
        val headYaw = when (pose) {
            RiderPose.KNEEL_BUSTED -> -14f
            RiderPose.WRECK_DOWN -> 26f
            RiderPose.HERO_STAND -> -6f
        }
        val headPitch = if (pose == RiderPose.KNEEL_BUSTED) 18f else if (pose == RiderPose.WRECK_DOWN) -12f else -4f
        val headM = FloatArray(16)
        Matrix.setIdentityM(headM, 0)
        Matrix.translateM(headM, 0, 0f, headY, 0.02f)
        Matrix.rotateM(headM, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(headM, 0, headPitch, 1f, 0f, 0f)
        val headWorld = FloatArray(16)
        Matrix.multiplyMM(headWorld, 0, torsoWorld, 0, headM, 0)

        // Neck collar
        mb.addCylinder(0f, -0.14f, 0f, 0.08f, 0.095f, 0.12f, segs = 10, color = armorDark, parent = headWorld)
        // Outer ballistic helmet dome
        mb.addEllipsoid(0f, 0.04f, -0.01f, 0.155f, 0.165f, 0.175f, rings = 9, segs = 14, color = Color(0xFF1A1F2A), parent = headWorld)
        // Armored side ear pods + accent rails
        mb.addBox(-0.155f, 0.02f, 0f, 0.035f, 0.10f, 0.12f, armorPlate, parent = headWorld)
        mb.addBox(0.155f, 0.02f, 0f, 0.035f, 0.10f, 0.12f, armorPlate, parent = headWorld)
        mb.addBox(0f, 0.185f, -0.02f, 0.04f, 0.035f, 0.24f, accent, parent = headWorld) // crest fin
        // Welded front armored faceplate / jaw guard
        mb.addBox(0f, -0.055f, 0.125f, 0.20f, 0.11f, 0.09f, armorPlate, parent = headWorld)
        mb.addBox(0f, -0.08f, 0.17f, 0.13f, 0.035f, 0.02f, armorDark, parent = headWorld) // chin vent
        // Recessed glowing tactical visor slit
        mb.addBox(0f, 0.042f, 0.145f, 0.23f, 0.068f, 0.05f, Color(0xFF06131E), parent = headWorld)
        mb.addBox(0f, 0.042f, 0.172f, 0.19f, 0.024f, 0.014f, visorGlow, parent = headWorld)
        // NVG mount bracket on forehead
        mb.addBox(0f, 0.12f, 0.15f, 0.06f, 0.045f, 0.045f, accent, parent = headWorld)

        // Arms & Gloves
        when (pose) {
            RiderPose.KNEEL_BUSTED -> {
                // Arms raised with armored gloves locked behind helmet!
                mb.addCylinder(-0.28f, 0.26f, -0.02f, 0.062f, 0.056f, 0.30f, 10, suit, rz = -48f, rx = -15f, parent = torsoWorld)
                mb.addCylinder(0.28f, 0.26f, -0.02f, 0.062f, 0.056f, 0.30f, 10, suit, rz = 48f, rx = -15f, parent = torsoWorld)
                mb.addCylinder(-0.22f, 0.42f, -0.08f, 0.052f, 0.056f, 0.26f, 10, armorPlate, rz = -128f, rx = 25f, parent = torsoWorld)
                mb.addCylinder(0.22f, 0.42f, -0.08f, 0.052f, 0.056f, 0.26f, 10, armorPlate, rz = 128f, rx = 25f, parent = torsoWorld)
                mb.addEllipsoid(-0.10f, 0.47f, -0.15f, 0.05f, 0.045f, 0.055f, 6, 8, skinGlove, parent = torsoWorld)
                mb.addEllipsoid(0.10f, 0.47f, -0.15f, 0.05f, 0.045f, 0.055f, 6, 8, skinGlove, parent = torsoWorld)
            }
            RiderPose.WRECK_DOWN -> {
                // One arm braced on asphalt, one cradling helmet/chest
                mb.addCylinder(-0.32f, 0.02f, 0.10f, 0.058f, 0.052f, 0.34f, 10, suit, rz = 36f, rx = 24f, parent = torsoWorld)
                mb.addEllipsoid(-0.42f, -0.14f, 0.20f, 0.055f, 0.04f, 0.06f, 6, 8, skinGlove, parent = torsoWorld)
                mb.addCylinder(0.25f, 0.06f, 0.14f, 0.058f, 0.052f, 0.30f, 10, armorPlate, rz = -55f, rx = 50f, parent = torsoWorld)
                mb.addEllipsoid(0.12f, 0.05f, 0.22f, 0.052f, 0.045f, 0.055f, 6, 8, skinGlove, parent = torsoWorld)
            }
            RiderPose.HERO_STAND -> {
                // Confident stance, right hand holding equipped melee weapon!
                mb.addCylinder(-0.26f, 0.02f, 0.02f, 0.062f, 0.055f, 0.34f, 10, suit, rz = -12f, parent = torsoWorld)
                mb.addCylinder(-0.30f, -0.22f, 0.08f, 0.052f, 0.056f, 0.28f, 10, armorPlate, rx = 25f, rz = -6f, parent = torsoWorld)
                mb.addEllipsoid(-0.32f, -0.34f, 0.16f, 0.052f, 0.048f, 0.058f, 6, 8, skinGlove, parent = torsoWorld)

                mb.addCylinder(0.27f, 0.04f, 0.06f, 0.062f, 0.055f, 0.34f, 10, suit, rz = 16f, rx = 18f, parent = torsoWorld)
                mb.addCylinder(0.32f, -0.18f, 0.16f, 0.052f, 0.056f, 0.28f, 10, armorPlate, rx = 42f, rz = 8f, parent = torsoWorld)
                mb.addEllipsoid(0.34f, -0.28f, 0.26f, 0.052f, 0.048f, 0.058f, 6, 8, skinGlove, parent = torsoWorld)
                // Render equipped weapon in right hand!
                if (weapon == RashWeapon.PIPE) {
                    mb.addCylinder(0.36f, -0.05f, 0.30f, 0.022f, 0.022f, 0.62f, 8, weapon.accent, rx = 18f, rz = -12f, parent = torsoWorld)
                } else if (weapon == RashWeapon.CHAIN) {
                    mb.addBox(0.35f, -0.38f, 0.28f, 0.032f, 0.36f, 0.032f, weapon.accent, rz = 8f, parent = torsoWorld)
                }
            }
        }

        // Legs, Knee Pads & Combat Boots
        when (pose) {
            RiderPose.KNEEL_BUSTED -> {
                mb.addCylinder(-0.14f, 0.32f, 0.05f, 0.088f, 0.075f, 0.48f, 10, suit, rx = -14f, parent = root)
                mb.addCylinder(0.14f, 0.32f, 0.05f, 0.088f, 0.075f, 0.48f, 10, suit, rx = -14f, parent = root)
                mb.addBox(-0.14f, 0.11f, 0.12f, 0.13f, 0.12f, 0.10f, armorPlate, parent = root) // knee pad
                mb.addBox(0.14f, 0.11f, 0.12f, 0.13f, 0.12f, 0.10f, armorPlate, parent = root)
                mb.addBox(-0.14f, 0.08f, -0.18f, 0.11f, 0.12f, 0.32f, bootColor, parent = root)
                mb.addBox(0.14f, 0.08f, -0.18f, 0.11f, 0.12f, 0.32f, bootColor, parent = root)
            }
            RiderPose.WRECK_DOWN -> {
                mb.addCylinder(-0.14f, 0.16f, 0.30f, 0.086f, 0.072f, 0.56f, 10, suit, rx = 74f, rz = 12f, parent = root)
                mb.addCylinder(0.18f, 0.18f, 0.26f, 0.086f, 0.072f, 0.52f, 10, suit, rx = 62f, rz = -22f, parent = root)
                mb.addBox(-0.22f, 0.12f, 0.58f, 0.12f, 0.13f, 0.22f, bootColor, parent = root)
                mb.addBox(0.32f, 0.11f, 0.52f, 0.12f, 0.13f, 0.22f, bootColor, parent = root)
            }
            RiderPose.HERO_STAND -> {
                mb.addCylinder(-0.13f, 0.68f, 0f, 0.088f, 0.074f, 0.48f, 10, suit, rz = -5f, parent = root)
                mb.addCylinder(0.13f, 0.68f, 0f, 0.088f, 0.074f, 0.48f, 10, suit, rz = 5f, parent = root)
                mb.addBox(-0.15f, 0.46f, 0.06f, 0.12f, 0.11f, 0.08f, armorPlate, parent = root)
                mb.addBox(0.15f, 0.46f, 0.06f, 0.12f, 0.11f, 0.08f, armorPlate, parent = root)
                mb.addCylinder(-0.15f, 0.26f, -0.01f, 0.070f, 0.062f, 0.42f, 10, armorDark, rz = -3f, parent = root)
                mb.addCylinder(0.15f, 0.26f, -0.01f, 0.070f, 0.062f, 0.42f, 10, armorDark, rz = 3f, parent = root)
                mb.addBox(-0.16f, 0.07f, 0.06f, 0.12f, 0.12f, 0.26f, bootColor, parent = root)
                mb.addBox(0.16f, 0.07f, 0.06f, 0.12f, 0.12f, 0.26f, bootColor, parent = root)
            }
        }
    }

    private fun buildSuperbike3D(
        mb: RashMeshBuilder,
        bike: RashBikeSpec,
        root: FloatArray,
        damaged: Boolean
    ) {
        val primary = bike.primaryColor
        val accent = bike.accentColor
        val tire = Color(0xFF0E1117)
        val metal = Color(0xFF64748B)
        val w = bike.widthScale.coerceIn(0.85f, 1.38f)

        // Front & Rear 3D Torus Tires + Metallic Hubs
        mb.addTorus(0f, 0.34f, 0.78f, 0.25f, 0.09f, segs = 20, sides = 8, color = tire, ry = 90f, parent = root)
        mb.addCylinder(0f, 0.34f, 0.78f, 0.14f, 0.14f, 0.08f, 12, accent, rz = 90f, parent = root)

        mb.addTorus(0f, 0.34f, -0.78f, 0.25f, 0.11f * w, segs = 20, sides = 8, color = tire, ry = 90f, parent = root)
        mb.addCylinder(0f, 0.34f, -0.78f, 0.14f, 0.14f, 0.12f * w, 12, metal, rz = 90f, parent = root)

        // Chassis engine block & swingarm
        mb.addBox(0f, 0.48f, -0.10f, 0.34f * w, 0.36f, 0.92f, Color(0xFF1A202C), parent = root)
        // Main aerodynamic fairing & fuel tank in player's exact bike colors!
        mb.addBox(0f, 0.72f, 0.18f, 0.40f * w, 0.28f, 0.72f, primary, rx = -10f, parent = root)
        mb.addBox(0f, 0.78f, 0.62f, 0.38f * w, 0.26f, 0.42f, primary, rx = 24f, parent = root)
        mb.addBox(0f, 0.88f, 0.64f, 0.30f, 0.18f, 0.22f, Color(0xBB1E293B), rx = 42f, parent = root) // smoked acrylic windscreen
        // Tail cowl & twin exhausts
        mb.addBox(0f, 0.80f, -0.62f, 0.28f, 0.18f, 0.64f, primary, rx = -16f, parent = root)
        mb.addBox(0f, 0.86f, -0.92f, 0.24f, 0.05f, 0.04f, Color(0xFFD9303E), parent = root) // tail LED
        mb.addCylinder(0.18f * w, 0.42f, -0.68f, 0.04f, 0.045f, 0.56f, 10, metal, rx = 82f, parent = root)
        mb.addCylinder(-0.18f * w, 0.42f, -0.68f, 0.04f, 0.045f, 0.56f, 10, metal, rx = 82f, parent = root)

        // Subtle fairing pinstripe & halogen headlight
        mb.addBox(0.21f * w, 0.60f, 0.22f, 0.025f, 0.045f, 0.68f, accent, parent = root)
        mb.addBox(-0.21f * w, 0.60f, 0.22f, 0.025f, 0.045f, 0.68f, accent, parent = root)
        mb.addBox(0f, 0.72f, 0.85f, 0.22f, 0.08f, 0.04f, if (damaged) Color(0xFFD97724) else Color(0xFFFFF1D6), parent = root)

        // Front forks & handlebars
        mb.addCylinder(-0.12f, 0.58f, 0.68f, 0.028f, 0.028f, 0.62f, 8, metal, rx = -22f, parent = root)
        mb.addCylinder(0.12f, 0.58f, 0.68f, 0.028f, 0.028f, 0.62f, 8, metal, rx = -22f, parent = root)
        mb.addCylinder(0f, 0.90f, 0.52f, 0.022f, 0.022f, 0.68f, 8, Color(0xFF334155), rz = 90f, parent = root)
    }

    private fun buildPatrolInterceptor(mb: RashMeshBuilder, root: FloatArray) {
        val body = Color(0xFF0E1420)
        val white = Color(0xFFE2E8F0)
        val tire = Color(0xFF0A0D12)
        // Wide pursuit car silhouette framing the BUSTED scene
        mb.addBox(0f, 0.42f, 0f, 1.72f, 0.52f, 3.60f, body, parent = root)
        mb.addBox(0f, 0.50f, 0.1f, 1.76f, 0.22f, 1.45f, white, parent = root) // patrol doors
        mb.addBox(0f, 0.90f, -0.18f, 1.46f, 0.50f, 1.72f, body, parent = root)
        mb.addBox(0f, 0.88f, 0.70f, 1.38f, 0.36f, 0.06f, Color(0xFF0A2438), rx = -22f, parent = root) // windshield
        // Headlights
        mb.addBox(-0.56f, 0.44f, 1.82f, 0.34f, 0.14f, 0.05f, Color(0xFFE0F7FF), parent = root)
        mb.addBox(0.56f, 0.44f, 1.82f, 0.34f, 0.14f, 0.05f, Color(0xFFE0F7FF), parent = root)
        // Iconic Red & Blue Roof Light Bar
        mb.addBox(0f, 1.19f, -0.05f, 1.08f, 0.09f, 0.22f, Color(0xFF1F2937), parent = root)
        mb.addBox(-0.32f, 1.22f, -0.05f, 0.38f, 0.11f, 0.18f, Color(0xFFFF1E42), parent = root)
        mb.addBox(0.32f, 1.22f, -0.05f, 0.38f, 0.11f, 0.18f, Color(0xFF00B4FF), parent = root)
        // 4 Wheels
        val wx = floatArrayOf(-0.84f, 0.84f, -0.84f, 0.84f)
        val wz = floatArrayOf(1.12f, 1.12f, -1.12f, -1.12f)
        for (i in 0..3) {
            mb.addCylinder(wx[i], 0.30f, wz[i], 0.30f, 0.30f, 0.22f, 12, tire, rz = 90f, parent = root)
        }
    }
}
