package com.theo.remote

import com.theo.remote.UnifiedLogic.Origin
import com.theo.remote.UnifiedLogic.Src
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedLogicTest {
    private val srcs = listOf(
        Src(Origin.Spotify, 1, "Jefe", "Ninho"),
        Src(Origin.Spotify, 2, "God's Plan", "Drake"),
        Src(Origin.Local, 3, "jefe", "Ninho, Jul"),
        Src(Origin.Local, 4, "Démo perso", "Theo"),
        Src(Origin.Found, 5, "Gods plan", "Drake"),
        Src(Origin.Found, 6, "Jefe (Challenge Version)", "Ninho"),
    )

    @Test fun mergesSameSongAcrossOrigins() {
        val m = UnifiedLogic.merge(srcs)
        assertEquals(4, m.size)
        assertEquals(setOf(Origin.Spotify, Origin.Local), m[0].origins)
        assertEquals(setOf(Origin.Spotify, Origin.Found), m[1].origins)
    }

    @Test fun versionsStaySeparate() {
        val m = UnifiedLogic.merge(srcs)
        assertTrue(m.any { it.title == "Jefe (Challenge Version)" })
    }

    @Test fun keepsFirstOrderAndTitle() {
        val m = UnifiedLogic.merge(srcs)
        assertEquals(listOf("Jefe", "God's Plan", "Démo perso", "Jefe (Challenge Version)"), m.map { it.title })
    }

    @Test fun filterByOrigin() {
        val m = UnifiedLogic.merge(srcs)
        assertEquals(listOf("Jefe", "Démo perso"), UnifiedLogic.filter(m, "", Origin.Local).map { it.title })
    }

    @Test fun searchToleratesTypos() {
        val m = UnifiedLogic.merge(srcs)
        val got = UnifiedLogic.filter(m, "drak", null)
        assertEquals("God's Plan", got.first().title)
    }

    @Test fun blankTitlesIgnored() {
        assertEquals(0, UnifiedLogic.merge(listOf(Src(Origin.Local, 1, " ", "x"))).size)
    }
}
