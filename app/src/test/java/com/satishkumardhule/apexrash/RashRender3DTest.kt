package com.satishkumardhule.apexrash

import com.satishkumardhule.apexrash.ui.rash.render3d.Vec3
import com.satishkumardhule.apexrash.ui.rash.render3d.projectPerspective
import com.satishkumardhule.apexrash.ui.rash.render3d.rotateY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class RashRender3DTest {
    @Test
    fun projectionCentersOrigin() {
        val (x, y) = projectPerspective(Vec3(0f, 0f, 0f), 1000f, 600f, fovScale = 500f, zOffset = 5f)
        assertEquals(500f, x, 0.001f)
        assertEquals(300f, y, 0.001f)
    }

    @Test
    fun rotateYIsDeterministic() {
        val a = rotateY(Vec3(1f, 0f, 0f), 1.5707964f)
        val b = rotateY(Vec3(1f, 0f, 0f), 1.5707964f)
        assertTrue(abs(a.x - b.x) < 0.0001f)
        assertTrue(abs(a.z - b.z) < 0.0001f)
    }
}
