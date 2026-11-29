package com.theo.remote

import com.theo.remote.FlowOrder.Item
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowOrderTest {
    @Test fun camelotWheel() {
        assertEquals(8 to true, FlowOrder.camelot("C", "MAJOR"))
        assertEquals(8 to false, FlowOrder.camelot("A", "MINOR"))
        assertEquals(9 to true, FlowOrder.camelot("G", "MAJOR"))
        assertEquals(7 to true, FlowOrder.camelot("F", "MAJOR"))
        assertEquals(11 to false, FlowOrder.camelot("FSharp", "MINOR"))
        assertEquals(3 to true, FlowOrder.camelot("Db", "MAJOR"))
        assertNull(FlowOrder.camelot(null, "MAJOR"))
    }

    @Test fun compatibility() {
        assertTrue(FlowOrder.compatible(8 to true, 9 to true))
        assertTrue(FlowOrder.compatible(12 to true, 1 to true))
        assertTrue(FlowOrder.compatible(8 to true, 8 to false))
        assertFalse(FlowOrder.compatible(8 to true, 2 to true))
        assertFalse(FlowOrder.compatible(8 to true, 9 to false))
    }

    @Test fun energyFoldsHalfTime() {
        assertEquals(140f, FlowOrder.energy(70f))
        assertEquals(100f, FlowOrder.energy(200f))
        assertNull(FlowOrder.energy(null))
    }

    private fun sample(): List<Item> {
        val keys = listOf("C", "G", "D", "A", "E", "F", "Bb", "Eb")
        return (0 until 24).map { i -> Item("$i", "Artiste ${i % 6}", 88f + (i * 37 % 80), keys[i % keys.size], if (i % 2 == 0) "MAJOR" else "MINOR") }
    }

    @Test fun keepsEverySong() {
        val s = sample()
        val o = FlowOrder.order(s)
        assertEquals(s.map { it.id }.toSet(), o.map { it.id }.toSet())
        assertEquals(s.size, o.size)
    }

    @Test fun peaksAroundTwoThirds() {
        val o = FlowOrder.order(sample())
        val e = FlowOrder.energies(o)
        val peak = e.indices.maxByOrNull { e[it] }!!
        assertTrue("peak=$peak", peak in (o.size / 2)..(o.size * 5 / 6))
        // ça commence et ça finit plus calme que le sommet
        assertTrue(e.first() < e[peak] && e.last() < e[peak])
    }

    @Test fun smootherThanShuffle() {
        val s = sample()
        val o = FlowOrder.order(s)
        assertTrue(FlowOrder.totalCost(o) < FlowOrder.totalCost(s.shuffled(java.util.Random(3))))
    }

    @Test fun tinyListsUntouched() {
        val s = sample().take(2)
        assertEquals(s, FlowOrder.order(s))
    }
}
