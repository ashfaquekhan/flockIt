package com.example.flock

import com.example.flock.data.SensorReadingEntity
import com.example.flock.notify.FarmAlarms
import com.example.flock.ui.screens.OutputData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v75: the outside rising, the watch card's working parts, the feed held inside what birds of the age eat. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V75Test {
    private fun r(min: Int, out: Double?, rh: Double?) = SensorReadingEntity("s", 1_764_650_000L + min * 60L, "ok", avgTemp = 30.0, humidity = 60.0, gpsTemp = out, gpsRh = rh)
    private val now = 1_764_650_000L + 90 * 60L

    @Test fun theOutsideWarmingIsToldOnceItRisesTwoDegreesInAnHour() {
        val calm = (0..90 step 3).map { r(it, 27.0 + it * 0.01, 70.0) }
        assertTrue(FarmAlarms.outsideRise(calm, now).isEmpty())
        val warming = (0..90 step 3).map { r(it, if (it < 40) 27.0 else 27.0 + (it - 40) * 0.06, 70.0) }   // 27.0 → 30.0
        val a = FarmAlarms.outsideRise(warming, now)
        assertEquals(listOf("out_warm"), a.map { it.key })
        assertTrue(a[0].text, a[0].text.startsWith("27.0 → 30.0 °C"))
        // humidity up 12 points
        val humid = (0..90 step 3).map { r(it, 27.0, if (it < 60) 68.0 else 80.0) }
        assertEquals(listOf("out_humid"), FarmAlarms.outsideRise(humid, now).map { it.key })
        // an old reading says nothing
        assertTrue(FarmAlarms.outsideRise(warming, now + 3600).isEmpty())
    }

    @Test fun theWatchCardSaysVentHeaterAndPads() {
        val x = SensorReadingEntity("s", 1L, "ok", ventLevel = 3, heaters = "-", pads = "1 2", gpsTemp = 31.24, gpsRh = 74.0)
        assertEquals("vent 3 · heater off · pads on 1 2 · out 31.2 °C 74 %", FarmAlarms.equipLine(x))
        assertEquals("vent 2", FarmAlarms.equipLine(SensorReadingEntity("s", 1L, "ok", ventLevel = 2)))
    }

    @Test fun theBagsStayInsideWhatBirdsOfTheAgeEat() {
        for (n in listOf(3, 10, 30)) {
            val rows = KgfFlock.computed(n)
            val d = OutputData(KgfFlock.flock, KgfFlock.farm, rows.last(), rows, KgfFlock.feedTypes, null, emptyList(), false, false)
            assertTrue("day $n: ${d.needBags} in ${d.ageFeedMinBags}–${d.ageFeedMaxBags}", d.needBags >= d.ageFeedMinBags - 1e-9 && d.needBags <= d.ageFeedMaxBags + 1e-9)
            if (n <= 7) assertEquals(1.0, d.ageFeedSpan.first, 0.0)     // week 1 is never cut below the breed
        }
    }
}
