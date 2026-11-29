package com.theo.remote

import com.theo.remote.EngineLogic.Copy
import com.theo.remote.EngineLogic.Play
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineLogicTest {
    @Test fun newestSaneCopyWins() {
        assertEquals("[2]", EngineLogic.choose(Copy("[1]", 10), Copy("[2]", 20)))
        assertEquals("[1]", EngineLogic.choose(Copy("[1]", 30), Copy("[2]", 20)))
    }

    @Test fun brokenCopyIsIgnored() {
        assertEquals("[2]", EngineLogic.choose(Copy("[1, 2", 99), Copy("[2]", 1)))
        assertEquals("{\"a\":1}", EngineLogic.choose(Copy("{\"a\":1}", 1), Copy("{\"a\":", 99)))
    }

    @Test fun nothingSane() {
        assertNull(EngineLogic.choose(null, Copy("", 5)))
        assertNull(EngineLogic.choose(Copy(null, 5), null))
    }

    @Test fun tieGoesToDatabase() = assertEquals("[1]", EngineLogic.choose(Copy("[1]", 10), Copy("[2]", 10)))

    @Test fun neverEmptiesSilently() {
        assertFalse(EngineLogic.safeToWrite(old = 120, new = 0))
        assertTrue(EngineLogic.safeToWrite(old = 120, new = 0, explicitClear = true))
        assertTrue(EngineLogic.safeToWrite(old = 0, new = 0))
        assertTrue(EngineLogic.safeToWrite(old = 3, new = 4))
    }

    @Test fun topKeysInPeriod() {
        val plays = listOf(Play("a", 1), Play("b", 2), Play("a", 3), Play("c", 50), Play("b", 4), Play("a", 5))
        assertEquals(listOf("a" to 3, "b" to 2), EngineLogic.topKeys(plays, 0, 10, 5))
        assertEquals(listOf("c" to 1), EngineLogic.topKeys(plays, 10, 100, 5))
    }

    @Test fun dedupeQuickRelaunch() {
        val plays = listOf(Play("a", 0), Play("a", 10_000), Play("a", 60_000), Play("b", 61_000))
        assertEquals(3, EngineLogic.dedupe(plays).size)
    }
}
