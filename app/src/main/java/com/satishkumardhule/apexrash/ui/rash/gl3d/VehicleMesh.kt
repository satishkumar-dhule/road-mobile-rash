package com.satishkumardhule.apexrash.ui.rash.gl3d

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Smooth multi-segment curved 3D coupe-sedan builder with lofted side profile, curved roof,
 * sculpted fender arches, thick cylindrical tires with recessed 5-spoke silver rims,
 * curved wrap-around glass, chrome bumpers, and emissive tail/brake/blinker lenses.
 * Facing direction: -Z is forward, +Z is rear facing chase camera; tires rest cleanly on y = 0.0f.
 */
object VehicleMesh {

    const val WHEEL_RADIUS = 0.415f
    const val WHEEL_WIDTH = 0.44f
    const val WHEEL_TRACK_HALF_X = 0.98f
    const val FRONT_AXLE_Z = -1.32f
    const val REAR_AXLE_Z = 1.24f

    private data class HullStation(
        val z: Float,
        val wLower: Float,
        val yLower: Float,
        val wBelt: Float,
        val yBelt: Float,
        val wCrown: Float,
        val yCrown: Float,
        val yCenter: Float
    )

    fun buildVintageSedan(): SedanMeshSet {
        val paint = MeshBuilder()
        val lowerHull = MeshBuilder()
        val cabinCanopy = MeshBuilder()
        val archesAndMirrors = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        // --- 1. SMOOTH MULTI-STATION LOFTED BODY HULL (sloped hood, rounded haunches, fastback deck) ---
        val hullStations = listOf(
            // Nose tip (-2.18) -> Sloped hood (-1.92..-0.86) -> Doors (-0.40..+0.96) -> Trunk/Ducktail (+1.38..+2.08)
            HullStation(z = -2.18f, wLower = 0.78f, yLower = 0.38f, wBelt = 0.90f, yBelt = 0.66f, wCrown = 0.74f, yCrown = 0.72f, yCenter = 0.75f),
            HullStation(z = -2.04f, wLower = 0.88f, yLower = 0.34f, wBelt = 1.00f, yBelt = 0.76f, wCrown = 0.82f, yCrown = 0.82f, yCenter = 0.85f),
            HullStation(z = -1.72f, wLower = 0.92f, yLower = 0.32f, wBelt = 1.04f, yBelt = 0.83f, wCrown = 0.85f, yCrown = 0.89f, yCenter = 0.93f),
            HullStation(z = -1.32f, wLower = 0.90f, yLower = 0.33f, wBelt = 1.06f, yBelt = 0.88f, wCrown = 0.86f, yCrown = 0.93f, yCenter = 0.98f),
            HullStation(z = -0.88f, wLower = 0.88f, yLower = 0.31f, wBelt = 1.04f, yBelt = 0.90f, wCrown = 0.86f, yCrown = 0.96f, yCenter = 1.00f),
            HullStation(z = -0.35f, wLower = 0.88f, yLower = 0.30f, wBelt = 1.03f, yBelt = 0.90f, wCrown = 0.86f, yCrown = 0.96f, yCenter = 0.99f),
            HullStation(z = 0.35f,  wLower = 0.88f, yLower = 0.30f, wBelt = 1.04f, yBelt = 0.91f, wCrown = 0.87f, yCrown = 0.97f, yCenter = 0.99f),
            HullStation(z = 0.92f,  wLower = 0.91f, yLower = 0.31f, wBelt = 1.07f, yBelt = 0.93f, wCrown = 0.88f, yCrown = 0.99f, yCenter = 1.01f),
            HullStation(z = 1.32f,  wLower = 0.91f, yLower = 0.33f, wBelt = 1.06f, yBelt = 0.94f, wCrown = 0.85f, yCrown = 1.00f, yCenter = 1.03f),
            HullStation(z = 1.68f,  wLower = 0.88f, yLower = 0.35f, wBelt = 1.02f, yBelt = 0.93f, wCrown = 0.80f, yCrown = 1.01f, yCenter = 1.05f),
            HullStation(z = 1.94f,  wLower = 0.84f, yLower = 0.38f, wBelt = 0.97f, yBelt = 0.92f, wCrown = 0.76f, yCrown = 1.04f, yCenter = 1.08f),
            HullStation(z = 2.09f,  wLower = 0.80f, yLower = 0.40f, wBelt = 0.92f, yBelt = 0.88f, wCrown = 0.72f, yCrown = 0.97f, yCenter = 1.01f)
        )
        addLoftedHull(lowerHull, hullStations, closeEnds = true, r = 0.98f, g = 0.98f, b = 0.99f)

        // --- 2. SMOOTH CURVED FASTBACK GREENHOUSE & ROOF CANOPY (recessed beneath curved glass so paint never clips through) ---
        val cabinStations = listOf(
            HullStation(z = -0.88f, wLower = 0.84f, yLower = 0.93f, wBelt = 0.81f, yBelt = 0.97f, wCrown = 0.72f, yCrown = 0.99f, yCenter = 1.00f),
            HullStation(z = -0.62f, wLower = 0.79f, yLower = 0.95f, wBelt = 0.74f, yBelt = 1.11f, wCrown = 0.65f, yCrown = 1.15f, yCenter = 1.17f),
            HullStation(z = -0.34f, wLower = 0.74f, yLower = 0.96f, wBelt = 0.70f, yBelt = 1.32f, wCrown = 0.58f, yCrown = 1.43f, yCenter = 1.46f),
            HullStation(z = 0.16f,  wLower = 0.73f, yLower = 0.96f, wBelt = 0.68f, yBelt = 1.35f, wCrown = 0.57f, yCrown = 1.46f, yCenter = 1.50f),
            HullStation(z = 0.66f,  wLower = 0.75f, yLower = 0.97f, wBelt = 0.69f, yBelt = 1.32f, wCrown = 0.57f, yCrown = 1.42f, yCenter = 1.45f),
            HullStation(z = 1.04f,  wLower = 0.78f, yLower = 0.98f, wBelt = 0.72f, yBelt = 1.12f, wCrown = 0.60f, yCrown = 1.16f, yCenter = 1.18f),
            HullStation(z = 1.42f,  wLower = 0.82f, yLower = 0.98f, wBelt = 0.76f, yBelt = 1.00f, wCrown = 0.65f, yCrown = 1.01f, yCenter = 1.02f)
        )
        addLoftedHull(cabinCanopy, cabinStations, closeEnds = true, r = 1.0f, g = 1.0f, b = 1.0f)

        // --- 3. SCULPTED SEMICIRCULAR FENDER ARCH FLARES AROUND ALL 4 WHEELS ---
        for (sz in floatArrayOf(FRONT_AXLE_Z, REAR_AXLE_Z)) {
            for (sx in floatArrayOf(-1f, 1f)) {
                addFenderArch(archesAndMirrors, sideSign = sx, centerZ = sz, centerY = 0.43f, innerR = 0.47f, outerR = 0.57f, widthX = 0.13f)
                // Deep dark wheel-well inner arch tub framing tires
                trim.addBox(sx * 0.76f, 0.46f, sz, 0.18f, 0.52f, 0.94f, 0.05f, 0.06f, 0.08f)
            }
        }

        // Left & right side mirror pods cleanly positioned at +/-1.09m
        addMirrorPod(archesAndMirrors, trim, sideSign = -1f)
        addMirrorPod(archesAndMirrors, trim, sideSign = 1f)

        // --- 4. CURVED WRAP-AROUND GLASS (smooth analytic curved normals, zero diagonal triangle crease) ---
        val gr = 0.10f; val gg = 0.17f; val gb = 0.27f
        addCurvedWindowRow(
            glass,
            zBot = 1.40f, yBot = 1.05f, wBot = 0.72f,
            zTop = 0.71f, yTop = 1.44f, wTop = 0.56f,
            bowOut = 0.075f, facingRear = true, r = gr, g = gg, b = gb
        )
        addCurvedWindowRow(
            glass,
            zBot = -0.87f, yBot = 1.03f, wBot = 0.72f,
            zTop = -0.37f, yTop = 1.44f, wTop = 0.56f,
            bowOut = -0.075f, facingRear = false, r = gr, g = gg, b = gb
        )
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 0.80f
            val tx = sx * 0.65f
            if (sx > 0f) {
                glass.quad(ox, 1.02f, 0.18f, ox, 1.02f, -0.62f, tx, 1.39f, -0.34f, tx, 1.39f, 0.18f, gr, gg, gb)
                glass.quad(ox, 1.02f, 1.08f, ox, 1.02f, 0.28f, tx, 1.39f, 0.28f, tx, 1.39f, 0.74f, gr, gg, gb)
            } else {
                glass.quad(ox, 1.02f, -0.62f, ox, 1.02f, 0.18f, tx, 1.39f, 0.18f, tx, 1.39f, -0.34f, gr, gg, gb)
                glass.quad(ox, 1.02f, 0.28f, ox, 1.02f, 1.08f, tx, 1.39f, 0.74f, tx, 1.39f, 0.28f, gr, gg, gb)
            }
        }

        // --- 5. CHROME TRIM, CONTOURED WRAP BUMPERS, RECESSED TAILLIGHT HOUSINGS & EXHAUST ---
        trim.addBox(0f, 0.30f, 0f, 1.56f, 0.08f, 3.86f, 0.08f, 0.09f, 0.11f)
        // Contoured curved chrome rear & front bumpers
        addCurvedBumper(trim, zBase = 2.13f, facingRear = true)
        addCurvedBumper(trim, zBase = -2.18f, facingRear = false)
        // Recessed license plate cove + vintage plate
        trim.addBox(0f, 0.72f, 2.07f, 0.50f, 0.20f, 0.05f, 0.09f, 0.10f, 0.13f)
        trim.addBox(0f, 0.72f, 2.10f, 0.40f, 0.15f, 0.03f, 0.96f, 0.91f, 0.66f)
        // Chrome side belt spears & flush door handles
        for (sx in floatArrayOf(-1f, 1f)) {
            trim.addBox(sx * 1.03f, 0.84f, 0.02f, 0.03f, 0.04f, 3.30f, 0.86f, 0.89f, 0.94f)
            trim.addBox(sx * 0.99f, 0.89f, 0.14f, 0.05f, 0.035f, 0.14f, 0.88f, 0.90f, 0.94f)
        }
        // Dual chrome exhaust tips tucked cleanly under rear bumper
        trim.addBox(-0.56f, 0.28f, 2.15f, 0.11f, 0.09f, 0.20f, 0.72f, 0.75f, 0.79f)
        trim.addBox(0.56f, 0.28f, 2.15f, 0.11f, 0.09f, 0.20f, 0.72f, 0.75f, 0.79f)
        // Front chrome grille
        trim.addBox(0f, 0.64f, -2.16f, 1.08f, 0.22f, 0.05f, 0.14f, 0.15f, 0.18f)
        trim.addBox(0f, 0.64f, -2.19f, 1.12f, 0.04f, 0.03f, 0.88f, 0.90f, 0.94f)
        trim.addBox(0f, 0.72f, -2.19f, 1.12f, 0.04f, 0.03f, 0.88f, 0.90f, 0.94f)
        // Deep dark recessed taillight housings
        for (sx in floatArrayOf(-1f, 1f)) {
            trim.addBox(sx * 0.65f, 0.78f, 2.06f, 0.52f, 0.20f, 0.07f, 0.07f, 0.07f, 0.09f)
            trim.addBox(sx * 0.65f, 0.89f, 2.09f, 0.52f, 0.025f, 0.06f, 0.86f, 0.88f, 0.92f)
            trim.addBox(sx * 0.65f, 0.67f, 2.09f, 0.52f, 0.025f, 0.06f, 0.86f, 0.88f, 0.92f)
        }

        // --- 6. THICK CYLINDRICAL TIRES WITH ROUNDED SHOULDERS & RECESSED 5-SPOKE SILVER RIMS ---
        wheel.addWheelX(
            radius = WHEEL_RADIUS,
            width = WHEEL_WIDTH,
            segs = 24,
            tireCol = floatArrayOf(0.08f, 0.09f, 0.11f),
            rimCol = floatArrayOf(0.92f, 0.95f, 0.98f)
        )

        // --- 7. RECESSED EMISSIVE LIGHT LENSES ---
        tailL.addBox(-0.54f, 0.78f, 2.10f, 0.26f, 0.14f, 0.04f, 0.84f, 0.08f, 0.10f)
        tailR.addBox(0.54f, 0.78f, 2.10f, 0.26f, 0.14f, 0.04f, 0.84f, 0.08f, 0.10f)
        sigL.addBox(-0.79f, 0.78f, 2.10f, 0.18f, 0.14f, 0.04f, 0.95f, 0.62f, 0.08f)
        sigL.addBox(-0.82f, 0.65f, -2.18f, 0.16f, 0.12f, 0.03f, 0.95f, 0.62f, 0.08f)
        sigR.addBox(0.79f, 0.78f, 2.10f, 0.18f, 0.14f, 0.04f, 0.95f, 0.62f, 0.08f)
        sigR.addBox(0.82f, 0.65f, -2.18f, 0.16f, 0.12f, 0.03f, 0.95f, 0.62f, 0.08f)
        heads.addBox(-0.67f, 0.66f, -2.18f, 0.26f, 0.16f, 0.03f, 1.0f, 0.96f, 0.85f)
        heads.addBox(0.67f, 0.66f, -2.18f, 0.26f, 0.16f, 0.03f, 1.0f, 0.96f, 0.85f)

        // Separate crisp normal groups for trunk/hull, roof canopy, and arches/mirrors (prevents normal bleed)
        lowerHull.computeSmoothNormals(creaseDeg = 44f)
        cabinCanopy.computeSmoothNormals(creaseDeg = 40f)
        archesAndMirrors.computeSmoothNormals(creaseDeg = 48f)
        paint.append(lowerHull)
        paint.append(cabinCanopy)
        paint.append(archesAndMirrors)
        trim.computeSmoothNormals(creaseDeg = 50f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build()
        )
    }

    private fun stationRing(st: HullStation): List<Pair<Float, Float>> = listOf(
        -st.wLower * 0.88f to st.yLower,
        -st.wLower to st.yLower + 0.15f,
        -st.wBelt to st.yBelt,
        -st.wCrown to st.yCrown,
        -st.wCrown * 0.45f to st.yCenter - 0.015f,
        0f to st.yCenter,
        st.wCrown * 0.45f to st.yCenter - 0.015f,
        st.wCrown to st.yCrown,
        st.wBelt to st.yBelt,
        st.wLower to st.yLower + 0.15f,
        st.wLower * 0.88f to st.yLower
    )

    private fun addLoftedHull(
        mb: MeshBuilder,
        stations: List<HullStation>,
        closeEnds: Boolean,
        r: Float, g: Float, b: Float
    ) {
        if (stations.size < 2) return
        val rings = stations.map { stationRing(it) }
        val ptsPerRing = rings[0].size

        for (i in 0 until stations.lastIndex) {
            val z0 = stations[i].z
            val z1 = stations[i + 1].z
            val r0 = rings[i]
            val r1 = rings[i + 1]
            for (j in 0 until ptsPerRing - 1) {
                val (x00, y00) = r0[j]
                val (x01, y01) = r0[j + 1]
                val (x10, y10) = r1[j]
                val (x11, y11) = r1[j + 1]
                // CCW winding from outside (top & both side flanks)
                mb.quad(
                    x10, y10, z1,
                    x11, y11, z1,
                    x01, y01, z0,
                    x00, y00, z0,
                    r, g, b
                )
            }
            if (closeEnds) {
                // Underbody floor connecting right bottom to left bottom (-Y outward)
                val (lx0, ly0) = r0.first()
                val (rx0, ry0) = r0.last()
                val (lx1, ly1) = r1.first()
                val (rx1, ry1) = r1.last()
                mb.quad(
                    lx0, ly0, z0,
                    rx0, ry0, z0,
                    rx1, ry1, z1,
                    lx1, ly1, z1,
                    r * 0.65f, g * 0.65f, b * 0.68f
                )
            }
        }

        if (closeEnds) {
            // Front nose cap (-Z outward)
            val fSt = stations.first()
            val fRing = rings.first()
            val fCenterY = (fSt.yLower + fSt.yBelt) * 0.52f
            for (j in 0 until ptsPerRing - 1) {
                val (x0, y0) = fRing[j]
                val (x1, y1) = fRing[j + 1]
                mb.tri(x0, y0, fSt.z, x1, y1, fSt.z, 0f, fCenterY, fSt.z - 0.05f, r * 0.96f, g * 0.96f, b * 0.96f)
            }
            mb.tri(fRing.last().first, fRing.last().second, fSt.z, fRing.first().first, fRing.first().second, fSt.z, 0f, fCenterY, fSt.z - 0.05f, r * 0.85f, g * 0.85f, b * 0.85f)

            // Rear fascia cap (+Z outward)
            val rSt = stations.last()
            val rRing = rings.last()
            val rCenterY = (rSt.yLower + rSt.yBelt) * 0.52f
            for (j in 0 until ptsPerRing - 1) {
                val (x0, y0) = rRing[j]
                val (x1, y1) = rRing[j + 1]
                mb.tri(x1, y1, rSt.z, x0, y0, rSt.z, 0f, rCenterY, rSt.z + 0.04f, r * 0.98f, g * 0.98f, b * 0.98f)
            }
            mb.tri(rRing.first().first, rRing.first().second, rSt.z, rRing.last().first, rRing.last().second, rSt.z, 0f, rCenterY, rSt.z + 0.04f, r * 0.85f, g * 0.85f, b * 0.85f)
        }
    }

    private fun addFenderArch(
        mb: MeshBuilder,
        sideSign: Float,
        centerZ: Float,
        centerY: Float,
        innerR: Float,
        outerR: Float,
        widthX: Float
    ) {
        val segs = 8
        val xIn = sideSign * 0.96f
        val xOut = sideSign * (0.96f + widthX)
        for (i in 0 until segs) {
            val a0 = (PI * i / segs).toFloat()
            val a1 = (PI * (i + 1) / segs).toFloat()
            val z0i = centerZ - cos(a0) * innerR
            val y0i = centerY + sin(a0) * innerR
            val z1i = centerZ - cos(a1) * innerR
            val y1i = centerY + sin(a1) * innerR
            val z0o = centerZ - cos(a0) * outerR
            val y0o = centerY + sin(a0) * outerR
            val z1o = centerZ - cos(a1) * outerR
            val y1o = centerY + sin(a1) * outerR
            if (sideSign > 0f) {
                // +X outward face & radial outer flare lip
                mb.quad(xOut, y0i, z0i, xOut, y0o, z0o, xOut, y1o, z1o, xOut, y1i, z1i, 0.98f, 0.98f, 0.99f)
                mb.quad(xIn, y0o, z0o, xIn, y1o, z1o, xOut, y1o, z1o, xOut, y0o, z0o, 0.99f, 0.99f, 1.0f)
                // Inner arch return face so no gap is visible from behind the wheel
                mb.quad(xIn, y0i, z0i, xIn, y1i, z1i, xOut, y1i, z1i, xOut, y0i, z0i, 0.72f, 0.72f, 0.75f)
            } else {
                // -X outward face & radial outer flare lip
                mb.quad(xOut, y1i, z1i, xOut, y1o, z1o, xOut, y0o, z0o, xOut, y0i, z0i, 0.98f, 0.98f, 0.99f)
                mb.quad(xOut, y0o, z0o, xOut, y1o, z1o, xIn, y1o, z1o, xIn, y0o, z0o, 0.99f, 0.99f, 1.0f)
                mb.quad(xOut, y0i, z0i, xOut, y1i, z1i, xIn, y1i, z1i, xIn, y0i, z0i, 0.72f, 0.72f, 0.75f)
            }
        }
    }

    private fun addMirrorPod(paint: MeshBuilder, trim: MeshBuilder, sideSign: Float) {
        paint.addBox(sideSign * 1.09f, 1.05f, -0.54f, 0.19f, 0.11f, 0.13f, 0.98f, 0.98f, 0.98f)
        trim.addBox(sideSign * 0.96f, 1.01f, -0.54f, 0.11f, 0.045f, 0.06f, 0.18f, 0.20f, 0.24f)
    }

    private fun addCurvedWindowRow(
        mb: MeshBuilder,
        zBot: Float, yBot: Float, wBot: Float,
        zTop: Float, yTop: Float, wTop: Float,
        bowOut: Float,
        facingRear: Boolean,
        r: Float, g: Float, b: Float
    ) {
        val cols = 8
        val dy = yTop - yBot
        val dzSpan = zTop - zBot
        val invLenYZ = 1f / kotlin.math.sqrt(dy * dy + dzSpan * dzSpan).coerceAtLeast(1e-5f)
        val baseNy = kotlin.math.abs(dzSpan) * invLenYZ
        val baseNz = (if (facingRear) 1f else -1f) * kotlin.math.abs(dy) * invLenYZ
        for (c in 0 until cols) {
            val t0 = -1f + 2f * (c.toFloat() / cols)
            val t1 = -1f + 2f * ((c + 1).toFloat() / cols)
            val arch0 = (1f - t0 * t0) * bowOut
            val arch1 = (1f - t1 * t1) * bowOut
            val xb0 = t0 * wBot; val xb1 = t1 * wBot
            val xt0 = t0 * wTop; val xt1 = t1 * wTop
            val zb0 = zBot + arch0; val zb1 = zBot + arch1
            val zt0 = zTop + arch0 * 0.7f; val zt1 = zTop + arch1 * 0.7f

            // Analytic horizontal tangent dz/dx -> clean wrap-around lateral normal across all 8 columns
            val nxb0 = t0 * (if (facingRear) 0.34f else -0.34f)
            val nxb1 = t1 * (if (facingRear) 0.34f else -0.34f)
            val nxt0 = t0 * (if (facingRear) 0.24f else -0.24f)
            val nxt1 = t1 * (if (facingRear) 0.24f else -0.24f)
            val lenB0 = kotlin.math.sqrt(nxb0 * nxb0 + baseNy * baseNy + baseNz * baseNz)
            val lenB1 = kotlin.math.sqrt(nxb1 * nxb1 + baseNy * baseNy + baseNz * baseNz)
            val lenT0 = kotlin.math.sqrt(nxt0 * nxt0 + baseNy * baseNy + baseNz * baseNz)
            val lenT1 = kotlin.math.sqrt(nxt1 * nxt1 + baseNy * baseNy + baseNz * baseNz)

            if (facingRear) {
                mb.smoothQuad(
                    xb0, yBot, zb0, nxb0 / lenB0, baseNy / lenB0, baseNz / lenB0,
                    xb1, yBot, zb1, nxb1 / lenB1, baseNy / lenB1, baseNz / lenB1,
                    xt1, yTop, zt1, nxt1 / lenT1, baseNy / lenT1, baseNz / lenT1,
                    xt0, yTop, zt0, nxt0 / lenT0, baseNy / lenT0, baseNz / lenT0,
                    r, g, b
                )
            } else {
                mb.smoothQuad(
                    xb1, yBot, zb1, -nxb1 / lenB1, baseNy / lenB1, baseNz / lenB1,
                    xb0, yBot, zb0, -nxb0 / lenB0, baseNy / lenB0, baseNz / lenB0,
                    xt0, yTop, zt0, -nxt0 / lenT0, baseNy / lenT0, baseNz / lenT0,
                    xt1, yTop, zt1, -nxt1 / lenT1, baseNy / lenT1, baseNz / lenT1,
                    r, g, b
                )
            }
        }
    }

    private fun addCurvedBumper(mb: MeshBuilder, zBase: Float, facingRear: Boolean) {
        val segs = 4
        val halfW = 0.93f
        val curveDepth = if (facingRear) -0.10f else 0.10f
        for (i in 0 until segs) {
            val t0 = -1f + 2f * (i.toFloat() / segs)
            val t1 = -1f + 2f * ((i + 1).toFloat() / segs)
            val x0 = t0 * halfW; val x1 = t1 * halfW
            val z0 = zBase + (t0 * t0) * curveDepth
            val z1 = zBase + (t1 * t1) * curveDepth
            val y0 = 0.36f; val y1 = 0.51f
            if (facingRear) {
                mb.quad(x0, y0, z0, x1, y0, z1, x1 * 0.96f, y1, z1 - 0.02f, x0 * 0.96f, y1, z0 - 0.02f, 0.88f, 0.91f, 0.95f)
                mb.quad(x0 * 0.96f, y1, z0 - 0.02f, x1 * 0.96f, y1, z1 - 0.02f, x1 * 0.92f, y1, z1 - 0.12f, x0 * 0.92f, y1, z0 - 0.12f, 0.94f, 0.96f, 0.98f)
            } else {
                mb.quad(x1, y0, z1, x0, y0, z0, x0 * 0.96f, y1, z0 + 0.02f, x1 * 0.96f, y1, z1 + 0.02f, 0.88f, 0.91f, 0.95f)
                mb.quad(x1 * 0.96f, y1, z1 + 0.02f, x0 * 0.96f, y1, z0 + 0.02f, x0 * 0.92f, y1, z0 + 0.12f, x1 * 0.92f, y1, z1 + 0.12f, 0.94f, 0.96f, 0.98f)
            }
        }
    }

    /** Low-slung aero GT Sports Coupe with rear wing spoiler, splitter & quad exhausts. */
    fun buildSportsCoupe(): SedanMeshSet {
        val paint = MeshBuilder()
        val lowerHull = MeshBuilder()
        val cabinCanopy = MeshBuilder()
        val archesAndWing = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        val wR = 0.39f
        val wW = 0.46f
        val trackX = 1.02f
        val fAz = -1.36f
        val rAz = 1.28f

        val hullStations = listOf(
            HullStation(z = -2.28f, wLower = 0.82f, yLower = 0.24f, wBelt = 0.96f, yBelt = 0.50f, wCrown = 0.78f, yCrown = 0.56f, yCenter = 0.60f),
            HullStation(z = -1.96f, wLower = 0.94f, yLower = 0.24f, wBelt = 1.08f, yBelt = 0.64f, wCrown = 0.86f, yCrown = 0.71f, yCenter = 0.74f),
            HullStation(z = -1.36f, wLower = 0.96f, yLower = 0.24f, wBelt = 1.11f, yBelt = 0.74f, wCrown = 0.88f, yCrown = 0.79f, yCenter = 0.83f),
            HullStation(z = -0.78f, wLower = 0.94f, yLower = 0.23f, wBelt = 1.09f, yBelt = 0.76f, wCrown = 0.88f, yCrown = 0.82f, yCenter = 0.85f),
            HullStation(z = 0.10f,  wLower = 0.94f, yLower = 0.23f, wBelt = 1.09f, yBelt = 0.77f, wCrown = 0.89f, yCrown = 0.83f, yCenter = 0.85f),
            HullStation(z = 0.95f,  wLower = 0.98f, yLower = 0.24f, wBelt = 1.14f, yBelt = 0.82f, wCrown = 0.90f, yCrown = 0.89f, yCenter = 0.92f),
            HullStation(z = 1.62f,  wLower = 0.96f, yLower = 0.26f, wBelt = 1.10f, yBelt = 0.84f, wCrown = 0.84f, yCrown = 0.92f, yCenter = 0.95f),
            HullStation(z = 2.10f,  wLower = 0.88f, yLower = 0.28f, wBelt = 1.02f, yBelt = 0.82f, wCrown = 0.78f, yCrown = 0.90f, yCenter = 0.93f)
        )
        addLoftedHull(lowerHull, hullStations, closeEnds = true, r = 0.98f, g = 0.98f, b = 1.0f)

        val cabinStations = listOf(
            HullStation(z = -0.82f, wLower = 0.85f, yLower = 0.80f, wBelt = 0.81f, yBelt = 0.84f, wCrown = 0.72f, yCrown = 0.86f, yCenter = 0.88f),
            HullStation(z = -0.35f, wLower = 0.75f, yLower = 0.84f, wBelt = 0.69f, yBelt = 1.15f, wCrown = 0.56f, yCrown = 1.24f, yCenter = 1.27f),
            HullStation(z = 0.30f,  wLower = 0.75f, yLower = 0.84f, wBelt = 0.68f, yBelt = 1.17f, wCrown = 0.55f, yCrown = 1.25f, yCenter = 1.28f),
            HullStation(z = 1.05f,  wLower = 0.79f, yLower = 0.86f, wBelt = 0.72f, yBelt = 1.02f, wCrown = 0.60f, yCrown = 1.08f, yCenter = 1.10f),
            HullStation(z = 1.68f,  wLower = 0.83f, yLower = 0.88f, wBelt = 0.76f, yBelt = 0.92f, wCrown = 0.66f, yCrown = 0.93f, yCenter = 0.95f)
        )
        addLoftedHull(cabinCanopy, cabinStations, closeEnds = true, r = 1.0f, g = 1.0f, b = 1.0f)

        for (sz in floatArrayOf(fAz, rAz)) {
            for (sx in floatArrayOf(-1f, 1f)) {
                addFenderArch(archesAndWing, sideSign = sx, centerZ = sz, centerY = 0.40f, innerR = 0.45f, outerR = 0.55f, widthX = 0.14f)
                trim.addBox(sx * 0.80f, 0.42f, sz, 0.18f, 0.48f, 0.90f, 0.05f, 0.06f, 0.08f)
            }
        }
        addMirrorPod(archesAndWing, trim, -1f)
        addMirrorPod(archesAndWing, trim, 1f)

        // Painted GT rear wing blade + carbon-black uprights & front aero splitter
        archesAndWing.addBox(0f, 1.18f, 1.88f, 1.82f, 0.07f, 0.30f, 0.96f, 0.96f, 0.98f)
        trim.addBox(-0.62f, 1.04f, 1.88f, 0.07f, 0.24f, 0.22f, 0.10f, 0.11f, 0.14f)
        trim.addBox(0.62f, 1.04f, 1.88f, 0.07f, 0.24f, 0.22f, 0.10f, 0.11f, 0.14f)
        trim.addBox(-0.91f, 1.18f, 1.88f, 0.04f, 0.16f, 0.32f, 0.10f, 0.11f, 0.14f)
        trim.addBox(0.91f, 1.18f, 1.88f, 0.04f, 0.16f, 0.32f, 0.10f, 0.11f, 0.14f)
        trim.addBox(0f, 0.22f, -2.30f, 1.84f, 0.07f, 0.26f, 0.10f, 0.11f, 0.14f)

        // Rear diffuser & quad exhaust tips
        trim.addBox(0f, 0.32f, 2.13f, 1.56f, 0.16f, 0.08f, 0.08f, 0.09f, 0.12f)
        for (ex in floatArrayOf(-0.62f, -0.46f, 0.46f, 0.62f)) {
            trim.addBox(ex, 0.27f, 2.16f, 0.10f, 0.08f, 0.16f, 0.78f, 0.82f, 0.86f)
        }
        // Front aero intake grille
        trim.addBox(0f, 0.42f, -2.26f, 1.32f, 0.22f, 0.08f, 0.09f, 0.10f, 0.13f)

        // Sleek raked glass
        val gr = 0.08f; val gg = 0.14f; val gb = 0.23f
        addCurvedWindowRow(glass, zBot = 1.62f, yBot = 0.93f, wBot = 0.72f, zTop = 0.35f, yTop = 1.24f, wTop = 0.54f, bowOut = 0.07f, facingRear = true, r = gr, g = gg, b = gb)
        addCurvedWindowRow(glass, zBot = -0.82f, yBot = 0.88f, wBot = 0.72f, zTop = -0.35f, yTop = 1.24f, wTop = 0.54f, bowOut = -0.07f, facingRear = false, r = gr, g = gg, b = gb)
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 0.81f
            val tx = sx * 0.63f
            if (sx > 0f) {
                glass.quad(ox, 0.88f, 0.95f, ox, 0.88f, -0.58f, tx, 1.20f, -0.30f, tx, 1.20f, 0.46f, gr, gg, gb)
            } else {
                glass.quad(ox, 0.88f, -0.58f, ox, 0.88f, 0.95f, tx, 1.20f, 0.46f, tx, 1.20f, -0.30f, gr, gg, gb)
            }
        }

        wheel.addWheelX(radius = wR, width = wW, segs = 24, tireCol = floatArrayOf(0.07f, 0.08f, 0.10f), rimCol = floatArrayOf(0.90f, 0.94f, 0.98f))
        tailL.addBox(-0.62f, 0.72f, 2.11f, 0.42f, 0.11f, 0.05f, 0.94f, 0.08f, 0.12f)
        tailR.addBox(0.62f, 0.72f, 2.11f, 0.42f, 0.11f, 0.05f, 0.94f, 0.08f, 0.12f)
        sigL.addBox(-0.88f, 0.72f, 2.11f, 0.15f, 0.11f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigL.addBox(-0.88f, 0.56f, -2.22f, 0.16f, 0.09f, 0.04f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.72f, 2.11f, 0.15f, 0.11f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.56f, -2.22f, 0.16f, 0.09f, 0.04f, 0.96f, 0.62f, 0.08f)
        heads.addBox(-0.72f, 0.58f, -2.22f, 0.30f, 0.10f, 0.04f, 0.92f, 0.97f, 1.0f)
        heads.addBox(0.72f, 0.58f, -2.22f, 0.30f, 0.10f, 0.04f, 0.92f, 0.97f, 1.0f)

        lowerHull.computeSmoothNormals(creaseDeg = 46f)
        cabinCanopy.computeSmoothNormals(creaseDeg = 44f)
        archesAndWing.computeSmoothNormals(creaseDeg = 48f)
        paint.append(lowerHull); paint.append(cabinCanopy); paint.append(archesAndWing)
        trim.computeSmoothNormals(creaseDeg = 50f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build(),
            wheelRadius = wR,
            wheelTrackX = trackX,
            frontAxleZ = fAz,
            rearAxleZ = rAz,
            rearLightZ = 2.14f,
            rearLightY = 0.72f,
            rearLightX = 0.62f,
            signalLightX = 0.88f,
            shadowW = 2.86f,
            shadowL = 5.20f
        )
    }

    /** Bold American Muscle Fastback with raised hood power-bulge, twin rally stripes & ducktail spoiler. */
    fun buildMuscleCar(): SedanMeshSet {
        val paint = MeshBuilder()
        val lowerHull = MeshBuilder()
        val cabinCanopy = MeshBuilder()
        val archesAndScoop = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        val wR = 0.425f
        val wW = 0.46f
        val trackX = 1.01f
        val fAz = -1.36f
        val rAz = 1.24f

        val hullStations = listOf(
            HullStation(z = -2.26f, wLower = 0.84f, yLower = 0.34f, wBelt = 0.98f, yBelt = 0.72f, wCrown = 0.86f, yCrown = 0.80f, yCenter = 0.83f),
            HullStation(z = -1.80f, wLower = 0.94f, yLower = 0.32f, wBelt = 1.07f, yBelt = 0.84f, wCrown = 0.92f, yCrown = 0.92f, yCenter = 0.95f),
            HullStation(z = -1.00f, wLower = 0.92f, yLower = 0.31f, wBelt = 1.07f, yBelt = 0.88f, wCrown = 0.92f, yCrown = 0.96f, yCenter = 0.99f),
            HullStation(z = 0.15f,  wLower = 0.92f, yLower = 0.30f, wBelt = 1.08f, yBelt = 0.90f, wCrown = 0.92f, yCrown = 0.98f, yCenter = 1.00f),
            HullStation(z = 1.15f,  wLower = 0.96f, yLower = 0.32f, wBelt = 1.12f, yBelt = 0.95f, wCrown = 0.92f, yCrown = 1.02f, yCenter = 1.05f),
            HullStation(z = 2.08f,  wLower = 0.88f, yLower = 0.36f, wBelt = 1.04f, yBelt = 0.92f, wCrown = 0.84f, yCrown = 1.00f, yCenter = 1.03f)
        )
        addLoftedHull(lowerHull, hullStations, closeEnds = true, r = 0.98f, g = 0.98f, b = 0.99f)

        val cabinStations = listOf(
            HullStation(z = -0.80f, wLower = 0.84f, yLower = 0.94f, wBelt = 0.81f, yBelt = 0.98f, wCrown = 0.72f, yCrown = 1.00f, yCenter = 1.01f),
            HullStation(z = -0.32f, wLower = 0.76f, yLower = 0.97f, wBelt = 0.71f, yBelt = 1.29f, wCrown = 0.59f, yCrown = 1.38f, yCenter = 1.40f),
            HullStation(z = 0.34f,  wLower = 0.76f, yLower = 0.97f, wBelt = 0.70f, yBelt = 1.29f, wCrown = 0.58f, yCrown = 1.38f, yCenter = 1.40f),
            HullStation(z = 1.20f,  wLower = 0.82f, yLower = 0.98f, wBelt = 0.76f, yBelt = 1.06f, wCrown = 0.66f, yCrown = 1.08f, yCenter = 1.10f)
        )
        addLoftedHull(cabinCanopy, cabinStations, closeEnds = true, r = 1.0f, g = 1.0f, b = 1.0f)

        for (sz in floatArrayOf(fAz, rAz)) {
            for (sx in floatArrayOf(-1f, 1f)) {
                addFenderArch(archesAndScoop, sideSign = sx, centerZ = sz, centerY = 0.44f, innerR = 0.47f, outerR = 0.58f, widthX = 0.14f)
                trim.addBox(sx * 0.78f, 0.46f, sz, 0.18f, 0.52f, 0.94f, 0.05f, 0.06f, 0.08f)
            }
        }
        addMirrorPod(archesAndScoop, trim, -1f)
        addMirrorPod(archesAndScoop, trim, 1f)

        // Hood power bulge & bold dark twin racing stripes + ducktail lip spoiler
        trim.addBox(0f, 1.00f, -1.45f, 0.58f, 0.09f, 0.92f, 0.12f, 0.13f, 0.15f)
        trim.addBox(-0.22f, 1.01f, -1.48f, 0.16f, 0.04f, 1.12f, 0.95f, 0.96f, 0.98f)
        trim.addBox(0.22f, 1.01f, -1.48f, 0.16f, 0.04f, 1.12f, 0.95f, 0.96f, 0.98f)
        trim.addBox(0f, 1.08f, 2.02f, 1.66f, 0.12f, 0.20f, 0.11f, 0.12f, 0.15f)

        val gr = 0.09f; val gg = 0.15f; val gb = 0.24f
        addCurvedWindowRow(glass, zBot = 1.44f, yBot = 1.04f, wBot = 0.74f, zTop = 0.40f, yTop = 1.37f, wTop = 0.57f, bowOut = 0.07f, facingRear = true, r = gr, g = gg, b = gb)
        addCurvedWindowRow(glass, zBot = -0.82f, yBot = 1.02f, wBot = 0.74f, zTop = -0.34f, yTop = 1.37f, wTop = 0.57f, bowOut = -0.07f, facingRear = false, r = gr, g = gg, b = gb)
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 0.81f
            val tx = sx * 0.65f
            if (sx > 0f) {
                glass.quad(ox, 1.00f, 0.86f, ox, 1.00f, -0.58f, tx, 1.33f, -0.30f, tx, 1.33f, 0.42f, gr, gg, gb)
            } else {
                glass.quad(ox, 1.00f, -0.58f, ox, 1.00f, 0.86f, tx, 1.33f, 0.42f, tx, 1.33f, -0.30f, gr, gg, gb)
            }
        }

        addCurvedBumper(trim, zBase = 2.13f, facingRear = true)
        addCurvedBumper(trim, zBase = -2.28f, facingRear = false)
        trim.addBox(0f, 0.68f, -2.26f, 1.24f, 0.24f, 0.06f, 0.11f, 0.12f, 0.14f)
        trim.addBox(0f, 0.78f, 2.08f, 1.66f, 0.22f, 0.06f, 0.08f, 0.09f, 0.12f)
        trim.addBox(-0.62f, 0.28f, 2.16f, 0.14f, 0.10f, 0.18f, 0.76f, 0.80f, 0.84f)
        trim.addBox(0.62f, 0.28f, 2.16f, 0.14f, 0.10f, 0.18f, 0.76f, 0.80f, 0.84f)

        wheel.addWheelX(radius = wR, width = wW, segs = 24, tireCol = floatArrayOf(0.08f, 0.09f, 0.11f), rimCol = floatArrayOf(0.92f, 0.94f, 0.97f))
        tailL.addBox(-0.56f, 0.78f, 2.11f, 0.34f, 0.15f, 0.05f, 0.92f, 0.08f, 0.10f)
        tailR.addBox(0.56f, 0.78f, 2.11f, 0.34f, 0.15f, 0.05f, 0.92f, 0.08f, 0.10f)
        sigL.addBox(-0.82f, 0.78f, 2.11f, 0.16f, 0.15f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigL.addBox(-0.86f, 0.68f, -2.26f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.82f, 0.78f, 2.11f, 0.16f, 0.15f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.86f, 0.68f, -2.26f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        heads.addBox(-0.68f, 0.68f, -2.26f, 0.28f, 0.16f, 0.04f, 1.0f, 0.96f, 0.85f)
        heads.addBox(0.68f, 0.68f, -2.26f, 0.28f, 0.16f, 0.04f, 1.0f, 0.96f, 0.85f)

        lowerHull.computeSmoothNormals(creaseDeg = 44f)
        cabinCanopy.computeSmoothNormals(creaseDeg = 40f)
        archesAndScoop.computeSmoothNormals(creaseDeg = 48f)
        paint.append(lowerHull); paint.append(cabinCanopy); paint.append(archesAndScoop)
        trim.computeSmoothNormals(creaseDeg = 50f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build(),
            wheelRadius = wR,
            wheelTrackX = trackX,
            frontAxleZ = fAz,
            rearAxleZ = rAz,
            rearLightZ = 2.14f,
            rearLightY = 0.78f,
            rearLightX = 0.56f,
            signalLightX = 0.82f,
            shadowW = 2.84f,
            shadowL = 5.20f
        )
    }

    /** Tall modern Highway SUV with lifted ride height, squared cargo tailgate & roof rack rails. */
    fun buildSuv(): SedanMeshSet {
        val paint = MeshBuilder()
        val lowerHull = MeshBuilder()
        val cabinCanopy = MeshBuilder()
        val arches = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        val wR = 0.47f
        val wW = 0.46f
        val trackX = 1.03f
        val fAz = -1.36f
        val rAz = 1.32f

        val hullStations = listOf(
            HullStation(z = -2.22f, wLower = 0.88f, yLower = 0.42f, wBelt = 0.98f, yBelt = 0.84f, wCrown = 0.84f, yCrown = 0.90f, yCenter = 0.93f),
            HullStation(z = -1.70f, wLower = 0.96f, yLower = 0.42f, wBelt = 1.08f, yBelt = 1.04f, wCrown = 0.92f, yCrown = 1.12f, yCenter = 1.14f),
            HullStation(z = -0.82f, wLower = 0.96f, yLower = 0.40f, wBelt = 1.08f, yBelt = 1.08f, wCrown = 0.94f, yCrown = 1.14f, yCenter = 1.16f),
            HullStation(z = 0.60f,  wLower = 0.96f, yLower = 0.40f, wBelt = 1.09f, yBelt = 1.10f, wCrown = 0.94f, yCrown = 1.15f, yCenter = 1.17f),
            HullStation(z = 1.85f,  wLower = 0.94f, yLower = 0.42f, wBelt = 1.06f, yBelt = 1.08f, wCrown = 0.90f, yCrown = 1.14f, yCenter = 1.16f),
            HullStation(z = 2.18f,  wLower = 0.90f, yLower = 0.45f, wBelt = 1.02f, yBelt = 1.04f, wCrown = 0.86f, yCrown = 1.10f, yCenter = 1.12f)
        )
        addLoftedHull(lowerHull, hullStations, closeEnds = true, r = 0.98f, g = 0.98f, b = 0.99f)

        val cabinStations = listOf(
            HullStation(z = -0.88f, wLower = 0.90f, yLower = 1.12f, wBelt = 0.88f, yBelt = 1.15f, wCrown = 0.80f, yCrown = 1.17f, yCenter = 1.18f),
            HullStation(z = -0.34f, wLower = 0.86f, yLower = 1.14f, wBelt = 0.82f, yBelt = 1.66f, wCrown = 0.72f, yCrown = 1.78f, yCenter = 1.81f),
            HullStation(z = 1.48f,  wLower = 0.86f, yLower = 1.14f, wBelt = 0.82f, yBelt = 1.67f, wCrown = 0.72f, yCrown = 1.78f, yCenter = 1.81f),
            HullStation(z = 2.04f,  wLower = 0.88f, yLower = 1.10f, wBelt = 0.84f, yBelt = 1.62f, wCrown = 0.72f, yCrown = 1.72f, yCenter = 1.74f)
        )
        addLoftedHull(cabinCanopy, cabinStations, closeEnds = true, r = 1.0f, g = 1.0f, b = 1.0f)

        for (sz in floatArrayOf(fAz, rAz)) {
            for (sx in floatArrayOf(-1f, 1f)) {
                addFenderArch(arches, sideSign = sx, centerZ = sz, centerY = 0.49f, innerR = 0.51f, outerR = 0.62f, widthX = 0.14f)
                trim.addBox(sx * 0.82f, 0.52f, sz, 0.18f, 0.58f, 1.04f, 0.06f, 0.07f, 0.09f)
            }
        }
        addMirrorPod(arches, trim, -1f)
        addMirrorPod(arches, trim, 1f)

        // Roof rack rails & dark SUV bumper/skid trim
        trim.addBox(-0.60f, 1.84f, 0.60f, 0.07f, 0.07f, 2.15f, 0.14f, 0.16f, 0.19f)
        trim.addBox(0.60f, 1.84f, 0.60f, 0.07f, 0.07f, 2.15f, 0.14f, 0.16f, 0.19f)
        trim.addBox(0f, 0.50f, 2.18f, 1.86f, 0.22f, 0.14f, 0.14f, 0.16f, 0.19f)
        trim.addBox(0f, 0.50f, -2.22f, 1.86f, 0.22f, 0.14f, 0.14f, 0.16f, 0.19f)
        trim.addBox(0f, 0.84f, -2.22f, 1.18f, 0.30f, 0.06f, 0.18f, 0.20f, 0.24f)

        // Steep SUV glass
        val gr = 0.09f; val gg = 0.16f; val gb = 0.25f
        addCurvedWindowRow(glass, zBot = 2.06f, yBot = 1.18f, wBot = 0.78f, zTop = 1.98f, yTop = 1.66f, wTop = 0.69f, bowOut = 0.05f, facingRear = true, r = gr, g = gg, b = gb)
        addCurvedWindowRow(glass, zBot = -0.88f, yBot = 1.16f, wBot = 0.80f, zTop = -0.36f, yTop = 1.72f, wTop = 0.70f, bowOut = -0.06f, facingRear = false, r = gr, g = gg, b = gb)
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 0.88f
            val tx = sx * 0.76f
            if (sx > 0f) {
                glass.quad(ox, 1.15f, 1.82f, ox, 1.15f, -0.56f, tx, 1.68f, -0.30f, tx, 1.68f, 1.80f, gr, gg, gb)
            } else {
                glass.quad(ox, 1.15f, -0.56f, ox, 1.15f, 1.82f, tx, 1.68f, 1.80f, tx, 1.68f, -0.30f, gr, gg, gb)
            }
        }

        wheel.addWheelX(radius = wR, width = wW, segs = 24, tireCol = floatArrayOf(0.08f, 0.09f, 0.11f), rimCol = floatArrayOf(0.86f, 0.90f, 0.94f))
        tailL.addBox(-0.74f, 1.02f, 2.18f, 0.24f, 0.34f, 0.05f, 0.88f, 0.08f, 0.10f)
        tailR.addBox(0.74f, 1.02f, 2.18f, 0.24f, 0.34f, 0.05f, 0.88f, 0.08f, 0.10f)
        sigL.addBox(-0.88f, 0.90f, 2.18f, 0.14f, 0.14f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigL.addBox(-0.88f, 0.82f, -2.23f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.90f, 2.18f, 0.14f, 0.14f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.82f, -2.23f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        heads.addBox(-0.74f, 0.84f, -2.23f, 0.28f, 0.18f, 0.04f, 1.0f, 0.96f, 0.88f)
        heads.addBox(0.74f, 0.84f, -2.23f, 0.28f, 0.18f, 0.04f, 1.0f, 0.96f, 0.88f)

        lowerHull.computeSmoothNormals(creaseDeg = 46f)
        cabinCanopy.computeSmoothNormals(creaseDeg = 42f)
        arches.computeSmoothNormals(creaseDeg = 48f)
        paint.append(lowerHull); paint.append(cabinCanopy); paint.append(arches)
        trim.computeSmoothNormals(creaseDeg = 50f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build(),
            wheelRadius = wR,
            wheelTrackX = trackX,
            frontAxleZ = fAz,
            rearAxleZ = rAz,
            rearLightZ = 2.20f,
            rearLightY = 1.02f,
            rearLightX = 0.74f,
            signalLightX = 0.88f,
            shadowW = 2.95f,
            shadowL = 5.25f
        )
    }

    /** Utility Pickup Truck with tall forward cab + open recessed rear cargo bed. */
    fun buildPickupTruck(): SedanMeshSet {
        val paint = MeshBuilder()
        val lowerHull = MeshBuilder()
        val cabMesh = MeshBuilder()
        val arches = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        val wR = 0.47f
        val wW = 0.46f
        val trackX = 1.03f
        val fAz = -1.42f
        val rAz = 1.38f

        // Lower body + bed sidewalls + front hood
        val hullStations = listOf(
            HullStation(z = -2.28f, wLower = 0.88f, yLower = 0.44f, wBelt = 0.98f, yBelt = 0.88f, wCrown = 0.86f, yCrown = 0.96f, yCenter = 0.99f),
            HullStation(z = -1.68f, wLower = 0.96f, yLower = 0.42f, wBelt = 1.08f, yBelt = 1.04f, wCrown = 0.92f, yCrown = 1.12f, yCenter = 1.15f),
            HullStation(z = -0.88f, wLower = 0.96f, yLower = 0.40f, wBelt = 1.08f, yBelt = 1.08f, wCrown = 0.94f, yCrown = 1.14f, yCenter = 1.16f),
            HullStation(z = 0.36f,  wLower = 0.96f, yLower = 0.40f, wBelt = 1.08f, yBelt = 1.08f, wCrown = 0.94f, yCrown = 1.12f, yCenter = 1.14f),
            // Bed drop behind cab: cargo deck lowers cleanly while bed rails remain crisp
            HullStation(z = 0.44f,  wLower = 0.96f, yLower = 0.42f, wBelt = 1.06f, yBelt = 1.04f, wCrown = 0.86f, yCrown = 0.74f, yCenter = 0.72f),
            HullStation(z = 2.18f,  wLower = 0.94f, yLower = 0.44f, wBelt = 1.04f, yBelt = 1.04f, wCrown = 0.86f, yCrown = 0.74f, yCenter = 0.72f)
        )
        addLoftedHull(lowerHull, hullStations, closeEnds = true, r = 0.98f, g = 0.98f, b = 0.99f)

        // Painted bed side walls & rear tailgate above bed floor
        lowerHull.addBox(-0.95f, 0.96f, 1.32f, 0.16f, 0.30f, 1.78f, 0.98f, 0.98f, 0.99f)
        lowerHull.addBox(0.95f, 0.96f, 1.32f, 0.16f, 0.30f, 1.78f, 0.98f, 0.98f, 0.99f)
        lowerHull.addBox(0f, 0.95f, 2.16f, 1.98f, 0.32f, 0.14f, 0.98f, 0.98f, 0.99f)

        // Dark ribbed bed liner floor
        trim.addBox(0f, 0.74f, 1.30f, 1.66f, 0.06f, 1.64f, 0.12f, 0.13f, 0.15f)

        // Pickup forward crew cab
        val cabinStations = listOf(
            HullStation(z = -0.90f, wLower = 0.90f, yLower = 1.12f, wBelt = 0.88f, yBelt = 1.16f, wCrown = 0.80f, yCrown = 1.18f, yCenter = 1.19f),
            HullStation(z = -0.44f, wLower = 0.86f, yLower = 1.14f, wBelt = 0.82f, yBelt = 1.66f, wCrown = 0.72f, yCrown = 1.76f, yCenter = 1.78f),
            HullStation(z = 0.28f,  wLower = 0.86f, yLower = 1.14f, wBelt = 0.82f, yBelt = 1.66f, wCrown = 0.72f, yCrown = 1.76f, yCenter = 1.78f),
            HullStation(z = 0.38f,  wLower = 0.88f, yLower = 1.12f, wBelt = 0.84f, yBelt = 1.62f, wCrown = 0.72f, yCrown = 1.72f, yCenter = 1.74f)
        )
        addLoftedHull(cabMesh, cabinStations, closeEnds = true, r = 1.0f, g = 1.0f, b = 1.0f)

        for (sz in floatArrayOf(fAz, rAz)) {
            for (sx in floatArrayOf(-1f, 1f)) {
                addFenderArch(arches, sideSign = sx, centerZ = sz, centerY = 0.50f, innerR = 0.51f, outerR = 0.62f, widthX = 0.14f)
                trim.addBox(sx * 0.82f, 0.52f, sz, 0.18f, 0.58f, 1.04f, 0.06f, 0.07f, 0.09f)
            }
        }
        addMirrorPod(arches, trim, -1f)
        addMirrorPod(arches, trim, 1f)

        // Heavy steel chrome bumpers & front chrome grille
        trim.addBox(0f, 0.50f, 2.24f, 1.98f, 0.22f, 0.14f, 0.80f, 0.83f, 0.88f)
        trim.addBox(0f, 0.52f, -2.30f, 1.96f, 0.24f, 0.14f, 0.80f, 0.83f, 0.88f)
        trim.addBox(0f, 0.86f, -2.29f, 1.24f, 0.34f, 0.06f, 0.76f, 0.79f, 0.84f)

        val gr = 0.09f; val gg = 0.16f; val gb = 0.25f
        addCurvedWindowRow(glass, zBot = 0.39f, yBot = 1.18f, wBot = 0.76f, zTop = 0.38f, yTop = 1.66f, wTop = 0.69f, bowOut = 0.02f, facingRear = true, r = gr, g = gg, b = gb)
        addCurvedWindowRow(glass, zBot = -0.90f, yBot = 1.16f, wBot = 0.80f, zTop = -0.44f, yTop = 1.70f, wTop = 0.70f, bowOut = -0.05f, facingRear = false, r = gr, g = gg, b = gb)
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 0.88f
            val tx = sx * 0.76f
            if (sx > 0f) {
                glass.quad(ox, 1.16f, 0.26f, ox, 1.16f, -0.60f, tx, 1.66f, -0.36f, tx, 1.66f, 0.24f, gr, gg, gb)
            } else {
                glass.quad(ox, 1.16f, -0.60f, ox, 1.16f, 0.26f, tx, 1.66f, 0.24f, tx, 1.66f, -0.36f, gr, gg, gb)
            }
        }

        wheel.addWheelX(radius = wR, width = wW, segs = 24, tireCol = floatArrayOf(0.08f, 0.09f, 0.11f), rimCol = floatArrayOf(0.88f, 0.91f, 0.95f))
        tailL.addBox(-0.88f, 0.90f, 2.24f, 0.18f, 0.34f, 0.05f, 0.90f, 0.08f, 0.10f)
        tailR.addBox(0.88f, 0.90f, 2.24f, 0.18f, 0.34f, 0.05f, 0.90f, 0.08f, 0.10f)
        sigL.addBox(-0.88f, 0.68f, 2.24f, 0.16f, 0.14f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigL.addBox(-0.90f, 0.84f, -2.30f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.68f, 2.24f, 0.16f, 0.14f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.90f, 0.84f, -2.30f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        heads.addBox(-0.76f, 0.86f, -2.30f, 0.28f, 0.20f, 0.04f, 1.0f, 0.96f, 0.88f)
        heads.addBox(0.76f, 0.86f, -2.30f, 0.28f, 0.20f, 0.04f, 1.0f, 0.96f, 0.88f)

        lowerHull.computeSmoothNormals(creaseDeg = 42f)
        cabMesh.computeSmoothNormals(creaseDeg = 42f)
        arches.computeSmoothNormals(creaseDeg = 48f)
        paint.append(lowerHull); paint.append(cabMesh); paint.append(arches)
        trim.computeSmoothNormals(creaseDeg = 50f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build(),
            wheelRadius = wR,
            wheelTrackX = trackX,
            frontAxleZ = fAz,
            rearAxleZ = rAz,
            rearLightZ = 2.26f,
            rearLightY = 0.90f,
            rearLightX = 0.88f,
            signalLightX = 0.88f,
            shadowW = 2.95f,
            shadowL = 5.45f
        )
    }

    /** Tall Delivery / Sprinter Cargo Van with steep short nose and full-height cargo bay. */
    fun buildCargoVan(): SedanMeshSet {
        val paint = MeshBuilder()
        val body = MeshBuilder()
        val arches = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        val wR = 0.44f
        val wW = 0.44f
        val trackX = 1.02f
        val fAz = -1.42f
        val rAz = 1.38f

        val stations = listOf(
            HullStation(z = -2.28f, wLower = 0.88f, yLower = 0.36f, wBelt = 0.98f, yBelt = 0.92f, wCrown = 0.84f, yCrown = 1.02f, yCenter = 1.04f),
            HullStation(z = -1.78f, wLower = 0.98f, yLower = 0.36f, wBelt = 1.05f, yBelt = 1.18f, wCrown = 0.92f, yCrown = 1.30f, yCenter = 1.33f),
            HullStation(z = -1.04f, wLower = 0.98f, yLower = 0.36f, wBelt = 1.06f, yBelt = 1.88f, wCrown = 0.88f, yCrown = 2.10f, yCenter = 2.14f),
            HullStation(z = 1.80f,  wLower = 0.98f, yLower = 0.36f, wBelt = 1.06f, yBelt = 1.90f, wCrown = 0.88f, yCrown = 2.12f, yCenter = 2.16f),
            HullStation(z = 2.34f,  wLower = 0.94f, yLower = 0.38f, wBelt = 1.02f, yBelt = 1.84f, wCrown = 0.86f, yCrown = 2.04f, yCenter = 2.08f)
        )
        addLoftedHull(body, stations, closeEnds = true, r = 0.98f, g = 0.98f, b = 0.99f)

        for (sz in floatArrayOf(fAz, rAz)) {
            for (sx in floatArrayOf(-1f, 1f)) {
                addFenderArch(arches, sideSign = sx, centerZ = sz, centerY = 0.46f, innerR = 0.49f, outerR = 0.59f, widthX = 0.12f)
                trim.addBox(sx * 0.82f, 0.48f, sz, 0.18f, 0.54f, 0.98f, 0.06f, 0.07f, 0.09f)
            }
        }
        addMirrorPod(arches, trim, -1f)
        addMirrorPod(arches, trim, 1f)

        // Wrap-around dark composite bumpers & side rubbing strip
        trim.addBox(0f, 0.44f, 2.34f, 1.94f, 0.22f, 0.14f, 0.14f, 0.15f, 0.18f)
        trim.addBox(0f, 0.46f, -2.28f, 1.92f, 0.22f, 0.14f, 0.14f, 0.15f, 0.18f)
        trim.addBox(0f, 0.74f, -2.29f, 1.18f, 0.24f, 0.06f, 0.16f, 0.18f, 0.21f)
        for (sx in floatArrayOf(-1f, 1f)) {
            trim.addBox(sx * 1.05f, 0.78f, 0.25f, 0.04f, 0.10f, 3.60f, 0.16f, 0.17f, 0.20f)
        }
        // Rear cargo door center seam & handles
        trim.addBox(0f, 1.32f, 2.35f, 0.03f, 1.48f, 0.03f, 0.22f, 0.24f, 0.28f)

        val gr = 0.09f; val gg = 0.16f; val gb = 0.24f
        addCurvedWindowRow(glass, zBot = -1.78f, yBot = 1.24f, wBot = 0.88f, zTop = -1.10f, yTop = 1.92f, wTop = 0.82f, bowOut = -0.05f, facingRear = false, r = gr, g = gg, b = gb)
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 1.01f
            val tx = sx * 0.96f
            if (sx > 0f) {
                glass.quad(ox, 1.24f, -0.78f, ox, 1.24f, -1.60f, tx, 1.84f, -1.14f, tx, 1.84f, -0.78f, gr, gg, gb)
            } else {
                glass.quad(ox, 1.24f, -1.60f, ox, 1.24f, -0.78f, tx, 1.84f, -0.78f, tx, 1.84f, -1.14f, gr, gg, gb)
            }
        }

        wheel.addWheelX(radius = wR, width = wW, segs = 22, tireCol = floatArrayOf(0.08f, 0.09f, 0.11f), rimCol = floatArrayOf(0.84f, 0.87f, 0.91f))
        tailL.addBox(-0.88f, 0.96f, 2.35f, 0.16f, 0.56f, 0.05f, 0.90f, 0.08f, 0.10f)
        tailR.addBox(0.88f, 0.96f, 2.35f, 0.16f, 0.56f, 0.05f, 0.90f, 0.08f, 0.10f)
        sigL.addBox(-0.88f, 0.64f, 2.35f, 0.16f, 0.15f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigL.addBox(-0.88f, 0.72f, -2.29f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.64f, 2.35f, 0.16f, 0.15f, 0.05f, 0.96f, 0.62f, 0.08f)
        sigR.addBox(0.88f, 0.72f, -2.29f, 0.16f, 0.12f, 0.04f, 0.96f, 0.62f, 0.08f)
        heads.addBox(-0.74f, 0.74f, -2.29f, 0.28f, 0.18f, 0.04f, 1.0f, 0.96f, 0.88f)
        heads.addBox(0.74f, 0.74f, -2.29f, 0.28f, 0.18f, 0.04f, 1.0f, 0.96f, 0.88f)

        body.computeSmoothNormals(creaseDeg = 46f)
        arches.computeSmoothNormals(creaseDeg = 48f)
        paint.append(body); paint.append(arches)
        trim.computeSmoothNormals(creaseDeg = 50f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build(),
            wheelRadius = wR,
            wheelTrackX = trackX,
            frontAxleZ = fAz,
            rearAxleZ = rAz,
            rearLightZ = 2.38f,
            rearLightY = 0.96f,
            rearLightX = 0.88f,
            signalLightX = 0.88f,
            shadowW = 2.95f,
            shadowL = 5.65f
        )
    }

    /** Heavy Commercial Box Truck / Freight Hauler with bold tractor cab, chrome exhaust stacks & tall cargo box. */
    fun buildBoxTruck(): SedanMeshSet {
        val paint = MeshBuilder()
        val glass = MeshBuilder()
        val trim = MeshBuilder()
        val wheel = MeshBuilder()
        val tailL = MeshBuilder()
        val tailR = MeshBuilder()
        val sigL = MeshBuilder()
        val sigR = MeshBuilder()
        val heads = MeshBuilder()

        val wR = 0.50f
        val wW = 0.52f
        val trackX = 1.08f
        val fAz = -1.68f
        val rAz = 1.88f

        // Heavy tractor cab (uses car tint so trucks come in bold fleet colors!)
        paint.addTaperedBox(1.06f, -2.56f, -1.80f, 0.48f, 1.00f, -2.48f, -1.80f, 1.40f, 0.98f, 0.98f, 0.99f)
        paint.addTaperedBox(1.05f, -1.80f, -0.76f, 0.48f, 0.96f, -1.72f, -0.76f, 2.28f, 0.98f, 0.98f, 0.99f)
        // Aerodynamic roof wind fairing bridging tractor cab into tall freight trailer
        paint.addTaperedBox(0.98f, -1.62f, -0.76f, 2.24f, 0.72f, -0.96f, -0.76f, 2.86f, 0.98f, 0.98f, 0.99f)

        // Bright clean corrugated cargo trailer box behind cab
        trim.addBox(0f, 1.94f, 1.24f, 2.34f, 2.12f, 4.10f, 0.87f, 0.89f, 0.92f)
        // Structural trailer horizontal side rails & crisp vertical reinforcement ribs
        for (sx in floatArrayOf(-1f, 1f)) {
            trim.addBox(sx * 1.18f, 2.94f, 1.24f, 0.04f, 0.12f, 4.14f, 0.72f, 0.75f, 0.80f)
            trim.addBox(sx * 1.18f, 0.92f, 1.24f, 0.04f, 0.14f, 4.14f, 0.70f, 0.74f, 0.79f)
            for (rz in floatArrayOf(-0.30f, 0.46f, 1.22f, 1.98f, 2.74f)) {
                trim.addBox(sx * 1.185f, 1.94f, rz, 0.03f, 1.92f, 0.08f, 0.78f, 0.81f, 0.85f)
            }
            // Side aero fuel skirt & heavy rubber mudflap behind rear tandem wheels
            trim.addBox(sx * 1.00f, 0.62f, -0.18f, 0.14f, 0.34f, 1.48f, 0.14f, 0.16f, 0.19f)
            trim.addBox(sx * 1.06f, 0.40f, 2.74f, 0.56f, 0.44f, 0.06f, 0.09f, 0.10f, 0.12f)
        }
        // Heavy steel chassis frame, roll-up rear door seam & chrome bumpers
        trim.addBox(0f, 0.68f, 0.34f, 1.92f, 0.36f, 4.78f, 0.12f, 0.13f, 0.16f)
        trim.addBox(0f, 1.92f, 3.30f, 0.04f, 1.88f, 0.03f, 0.24f, 0.26f, 0.30f)
        trim.addBox(0f, 0.60f, 3.24f, 2.28f, 0.24f, 0.18f, 0.72f, 0.76f, 0.80f)
        // High-visibility DOT red/white reflective safety tape along rear bumper & lower door sill
        for (seg in -2..2) {
            val col = if (seg % 2 == 0) floatArrayOf(0.92f, 0.16f, 0.16f) else floatArrayOf(0.96f, 0.97f, 0.99f)
            trim.addBox(seg * 0.42f, 0.92f, 3.30f, 0.40f, 0.09f, 0.04f, col[0], col[1], col[2])
        }
        trim.addBox(0f, 0.62f, -2.58f, 2.16f, 0.28f, 0.18f, 0.76f, 0.80f, 0.84f)
        trim.addBox(0f, 0.96f, -2.57f, 1.38f, 0.48f, 0.06f, 0.78f, 0.81f, 0.85f)
        // Dual chrome vertical exhaust stacks behind cab
        trim.addBox(-1.04f, 1.96f, -0.72f, 0.12f, 1.82f, 0.12f, 0.84f, 0.87f, 0.91f)
        trim.addBox(1.04f, 1.96f, -0.72f, 0.12f, 1.82f, 0.12f, 0.84f, 0.87f, 0.91f)

        val gr = 0.09f; val gg = 0.16f; val gb = 0.24f
        addCurvedWindowRow(glass, zBot = -1.80f, yBot = 1.44f, wBot = 0.89f, zTop = -1.68f, yTop = 2.10f, wTop = 0.84f, bowOut = -0.04f, facingRear = false, r = gr, g = gg, b = gb)
        for (sx in floatArrayOf(-1f, 1f)) {
            val ox = sx * 1.02f
            val tx = sx * 0.97f
            if (sx > 0f) {
                glass.quad(ox, 1.44f, -0.92f, ox, 1.44f, -1.64f, tx, 2.04f, -1.52f, tx, 2.04f, -0.92f, gr, gg, gb)
            } else {
                glass.quad(ox, 1.44f, -1.64f, ox, 1.44f, -0.92f, tx, 2.04f, -0.92f, tx, 2.04f, -1.52f, gr, gg, gb)
            }
        }

        wheel.addWheelX(radius = wR, width = wW, segs = 22, tireCol = floatArrayOf(0.08f, 0.09f, 0.11f), rimCol = floatArrayOf(0.86f, 0.89f, 0.93f))
        tailL.addBox(-0.88f, 0.72f, 3.31f, 0.34f, 0.18f, 0.05f, 0.96f, 0.08f, 0.10f)
        tailR.addBox(0.88f, 0.72f, 3.31f, 0.34f, 0.18f, 0.05f, 0.96f, 0.08f, 0.10f)
        // High-mounted red center brake marker bar on top rear frame
        tailL.addBox(-0.18f, 2.94f, 3.30f, 0.32f, 0.09f, 0.05f, 0.96f, 0.10f, 0.10f)
        tailR.addBox(0.18f, 2.94f, 3.30f, 0.32f, 0.09f, 0.05f, 0.96f, 0.10f, 0.10f)
        // Upper roof amber clearance marker lights + lower rear blinkers
        sigL.addBox(-1.02f, 2.94f, 3.30f, 0.18f, 0.11f, 0.05f, 1.0f, 0.65f, 0.08f)
        sigL.addBox(-1.02f, 0.54f, 3.31f, 0.18f, 0.14f, 0.05f, 0.98f, 0.62f, 0.08f)
        sigR.addBox(1.02f, 2.94f, 3.30f, 0.18f, 0.11f, 0.05f, 1.0f, 0.65f, 0.08f)
        sigR.addBox(1.02f, 0.54f, 3.31f, 0.18f, 0.14f, 0.05f, 0.98f, 0.62f, 0.08f)
        heads.addBox(-0.86f, 0.82f, -2.58f, 0.32f, 0.22f, 0.04f, 1.0f, 0.96f, 0.88f)
        heads.addBox(0.86f, 0.82f, -2.58f, 0.32f, 0.22f, 0.04f, 1.0f, 0.96f, 0.88f)

        paint.computeSmoothNormals(creaseDeg = 42f)
        trim.computeSmoothNormals(creaseDeg = 46f)
        wheel.computeSmoothNormals(creaseDeg = 65f)

        return SedanMeshSet(
            bodyPaint = paint.build(),
            glass = glass.build(),
            trim = trim.build(),
            wheel = wheel.build(),
            tailLeft = tailL.build(),
            tailRight = tailR.build(),
            signalLeft = sigL.build(),
            signalRight = sigR.build(),
            headlights = heads.build(),
            wheelRadius = wR,
            wheelTrackX = trackX,
            frontAxleZ = fAz,
            rearAxleZ = 2.18f,
            rearLightZ = 3.34f,
            rearLightY = 0.72f,
            rearLightX = 0.88f,
            signalLightX = 1.02f,
            shadowW = 3.28f,
            shadowL = 7.20f
        )
    }
}
