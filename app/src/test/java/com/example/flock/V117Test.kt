package com.example.flock

import com.example.flock.data.SensorReadingEntity
import com.example.flock.notify.FarmAlarms
import com.example.flock.ui.screens.LightProgram
import com.example.flock.ui.screens.gapWords
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v117: the readings' gap said as the sheet shows it; lights 24 h have no dark hours to name. */
class V117Test {
    private val now = 1796000000L

    @Test fun gapSaysWhatTheSheetShows() {
        val reading = SensorReadingEntity("S", now - 16 * 60, "ok", avgTemp = 30.0)
        assertEquals("No readings", gapWords(reading))
        assertEquals("Board not reached", gapWords(SensorReadingEntity("S", now, "offline")))
        assertEquals("Controller silent", gapWords(SensorReadingEntity("S", now, "silent")))
        val a = FarmAlarms.evaluate("KGF", reading, listOf(reading), now, FarmAlarms.Rules(offlineMin = 10)).single()
        assertEquals("offline", a.key)
        assertEquals("KGF: no readings", a.title)
        assertTrue(a.text, a.text.startsWith("Last reading ") && a.text.endsWith("· 16 min"))
        val marked = FarmAlarms.evaluate("KGF", SensorReadingEntity("S", now - 60, "offline"), listOf(reading), now, FarmAlarms.Rules(offlineMin = 10)).single()
        assertEquals("KGF: board not reached", marked.title)
        assertTrue(FarmAlarms.evaluate("KGF", reading.copy(epoch = now - 60), listOf(reading.copy(epoch = now - 60)), now, FarmAlarms.Rules()).none { it.key == "offline" })
    }

    @Test fun lights24hHaveNoDark() {
        assertEquals(0.0, LightProgram(24.0).darkHours, 1e-9)
        assertEquals(1.0, LightProgram(24.0).level(3.0), 1e-9)
    }
}
