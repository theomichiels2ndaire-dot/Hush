package com.theo.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EqGymTest {
    @Test fun interpIsFlatOutsideAndSmoothInside() {
        val pts = listOf(100f to 0f, 1000f to 10f)
        assertEquals(0f, Eq.interp(pts, 50f), 0.001f)
        assertEquals(10f, Eq.interp(pts, 5000f), 0.001f)
        assertEquals(5f, Eq.interp(pts, kotlin.math.sqrt(100f * 1000f)), 0.01f)
    }

    @Test fun graphicEqIsRecenteredAt1k() {
        val freqs = listOf(20, 50, 100, 200, 500, 1000, 2000, 4000, 8000, 12000, 16000, 20000)
        val text = "GraphicEQ: " + freqs.joinToString("; ") { "$it ${if (it < 1000) -2.0 else if (it == 1000) -5.0 else -8.0}" }
        val c = Eq.parseGraphicEq(text)
        assertNotNull(c)
        assertEquals(0f, Eq.interp(c!!, 1000f), 0.01f)
        assertEquals(3f, Eq.interp(c, 20f), 0.01f)
        assertEquals(-3f, Eq.interp(c, 20000f), 0.01f)
    }

    @Test fun userCurvePassesThroughBands() {
        val g = listOf(6f, 5f, 4f, 2f, 0f, -1f, 0f, 1f, 2f, 3f)
        Eq.FREQS.forEachIndexed { i, f -> assertEquals(g[i], Eq.userAt(g, f), 0.001f) }
    }

    @Test fun bandsCoverTheSpectrum() {
        val e = Eq.bandEdges(32)
        assertEquals(20000f, e.last(), 1f)
        assertTrue(e.toList().zipWithNext().all { (a, b) -> b > a })
    }

    @Test fun deviceNameMatchesModel() {
        assertEquals(14, Eq.longestCommon("galaxybuds2pro", "samsunggalaxybuds2pro"))
    }

    @Test fun bassCurve() {
        assertEquals(10f, AudioFx.bassAt(10f, 30f), 0.001f)
        assertEquals(0f, AudioFx.bassAt(10f, 5000f), 0.001f)
    }

    @Test fun calmTags() {
        assertTrue(GymMode.isCalm(listOf("chill", "rnb", "french")))
        assertTrue(GymMode.isCalm(listOf("french rap", "sad", "piano")))
        assertFalse(GymMode.isCalm(listOf("french rap", "hip-hop", "rap francais")))
        assertFalse(GymMode.isCalm(listOf("sad", "trap")))
        assertFalse(GymMode.isCalm(emptyList()))
    }

    @Test fun restLine() {
        assertEquals("C'est reparti. Série 3.", GymMode.line(3, 0))
    }
}
