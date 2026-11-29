package com.theo.remote

import com.theo.remote.DjLogic.Cand
import com.theo.remote.DjLogic.Src
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DjLogicTest {
    private fun pool(): List<Cand> {
        val out = ArrayList<Cand>()
        val artists = listOf("Ninho", "Jul", "Drake", "SDM", "Tiakola", "Gazo", "Damso", "PNL")
        var i = 0
        for (src in Src.entries) for (a in artists) repeat(3) { out += Cand("${i++}", "$a ${src.name} $it", a, src, bpm = if (i % 2 == 0) 80f else 130f) }
        return out
    }

    @Test fun neverRepeatsAndRespectsCount() {
        val got = DjLogic.pick(pool(), DjLogic.Taste(), emptySet(), emptyList(), 20, rnd = java.util.Random(1))
        assertEquals(20, got.size)
        assertEquals(20, got.map { it.key }.toSet().size)
    }

    @Test fun skipsAlreadyPlayed() {
        val p = pool()
        val played = p.take(30).map { it.key }.toSet()
        val got = DjLogic.pick(p, DjLogic.Taste(), played, emptyList(), 30, rnd = java.util.Random(2))
        assertTrue(got.none { it.key in played })
    }

    @Test fun mixFollowsPattern() {
        val got = DjLogic.pick(pool(), DjLogic.Taste(), emptySet(), emptyList(), 16, rnd = java.util.Random(3))
        val c = got.groupingBy { it.src }.eachCount()
        assertEquals(8, c[Src.Fav])
        assertEquals(4, c[Src.Forgotten])
        assertEquals(4, c[Src.Discovery])
    }

    @Test fun noSameArtistBackToBack() {
        val got = DjLogic.pick(pool(), DjLogic.Taste(), emptySet(), emptyList(), 40, rnd = java.util.Random(4))
        for (i in 1 until got.size) assertFalse(got[i].artistKey == got[i - 1].artistKey)
    }

    @Test fun bannedNeverPlays() {
        var t = DjLogic.Taste()
        val drake = pool().first { it.artist == "Drake" }
        repeat(3) { n -> t = DjLogic.never(t, drake, n + 1) }
        val got = DjLogic.pick(pool(), t, emptySet(), emptyList(), 60, rnd = java.util.Random(5))
        assertTrue(got.none { it.artist == "Drake" })
    }

    @Test fun oneNeverOnlyBansTheSong() {
        val p = pool()
        val t = DjLogic.never(DjLogic.Taste(), p[0], 1)
        assertTrue(p[0].key in t.bannedKeys)
        assertTrue(t.bannedArtists.isEmpty())
    }

    @Test fun moreOfBoostsArtist() {
        var t = DjLogic.Taste()
        repeat(4) { t = DjLogic.moreOf(t, "Jul") }
        var jul = 0
        repeat(30) { seed ->
            jul += DjLogic.pick(pool(), t, emptySet(), emptyList(), 8, rnd = java.util.Random(seed.toLong())).count { it.artist == "Jul" }
        }
        // sans préférence : ~1 son sur 8 ; avec : nettement plus
        assertTrue("jul=$jul", jul > 45)
    }

    @Test fun calmPrefersSlow() {
        var slow = 0
        repeat(30) { seed ->
            slow += DjLogic.pick(pool(), DjLogic.Taste(), emptySet(), emptyList(), 8, DjLogic.Energy.Calm, rnd = java.util.Random(seed.toLong())).count { (it.bpm ?: 0f) <= 100f }
        }
        assertTrue("slow=$slow", slow > 30 * 8 * 0.7)
    }

    @Test fun forgotten() {
        val now = 100L * 86_400_000L
        assertTrue(DjLogic.isForgotten(0L, now))
        assertTrue(DjLogic.isForgotten(now - 31L * 86_400_000L, now))
        assertFalse(DjLogic.isForgotten(now - 2L * 86_400_000L, now))
    }
}
