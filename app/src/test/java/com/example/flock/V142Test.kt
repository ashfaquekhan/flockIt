package com.example.flock

import com.example.flock.domain.FeedSplit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v142: the night first also on a day with no warm hours (asked 21 Dec, day 21: 16.5 | 15.5 split) */
@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class) @org.robolectric.annotation.Config(sdk = [34])
class V142Test {
    private val r: (Double) -> Double = { 1.65 }
    @Test fun nightFirstWithoutHeat() {
        val t = listOf(5.0, 17.5)
        val b = FeedSplit.pours(t, 29.0, 32.0, r, null, 4.0)
        assertEquals(32.0, b.sum(), 1e-6)
        val g = FeedSplit.emptyHours(t, 29.0, b, r)
        // the day's gap held at its limit, the night gives up only what that needs
        assertTrue("$b $g", g[1] <= 4.0 + 1e-6 && b[1] > b[0])
        assertTrue("$b $g", g[2] < 1.0)
    }
    @Test fun widgetTopLine() {
        val z = java.time.ZoneId.of("Asia/Kolkata"); val now = java.time.ZonedDateTime.of(2026, 12, 21, 4, 20, 0, 0, z).toEpochSecond()
        val w = com.example.flock.widget.FarmWidget
        assertEquals("Reading…", w.statusOf(null, now - 60, now - 120, now, z, true, null).text)
        val ok = w.statusOf(null, now - 60, now - 8 * 60, now, z, false, null); assertEquals("⟳ Updated 04:12", ok.text); assertTrue(!ok.warn)
        val old = w.statusOf(com.example.flock.widget.WidgetFacts.None("No readings\nsince 03:40", "", false), now - 40 * 60, now - 8 * 60, now, z, false, null)
        assertTrue(old.warn); assertEquals("⚠ Updated 04:12", old.text)
        assertEquals("⚠ Not read · 04:12", w.statusOf(null, now - 60, now - 8 * 60, now, z, false, "No internet").text)
    }
    private fun rd(min: Int, avg: Double, t3: Double) = com.example.flock.data.SensorReadingEntity("S", 1_000_000L + min * 60L, "ok", avgTemp = avg, targetTemp = 25.0, temps = "25;25;$t3;;;;;")
    @Test fun eachSensorWaitsItsTime() {
        val A = com.example.flock.notify.FarmAlarms; val S = com.example.flock.domain.Sensors
        val setup = "T1,1,12.0,2.000;T3,1,288.0,2.000,1,,3.0,;H1,1,150.0,2.000;wait,10"
        assertEquals(10, S.waitOf(setup)); assertEquals(listOf("T1", "T3"), S.alarmed(setup).map { it.name })
        assertEquals(setup, S.encode(S.parse(setup), 10))
        val r = com.example.flock.notify.FarmAlarms.Rules(sensors = S.alarmed(setup), waitMin = 10)
        // T3 hot (+4 over its own +3) for 6 minutes: not yet; for 12: rings; the house (25.5) stays quiet
        val six = (0..6 step 2).map { rd(it, 25.5, 29.0) } + (8..20 step 2).map { rd(it - 20, 25.5, 25.0) }
        val short = six.filter { it.epoch <= 1_000_000L + 6 * 60 }.sortedByDescending { it.epoch } + six.filter { it.epoch < 1_000_000L }.sortedByDescending { it.epoch }
        assertTrue(A.evaluate("F", short.first(), short, short.first().epoch + 30, r).isEmpty())
        val long = (0..12 step 2).map { rd(it, 25.5, 29.0) }.sortedByDescending { it.epoch }
        val a = A.evaluate("F", long.first(), long, long.first().epoch + 30, r); assertEquals(listOf("T3_hot"), a.map { it.key })
        // without a wait it rings at the first reading
        assertEquals(listOf("T3_hot"), A.evaluate("F", long.first(), long.take(1), long.first().epoch + 30, r.copy(waitMin = 0)).map { it.key })
    }
    @Test fun widgetMarks() {
        val D = com.example.flock.widget.FarmWidgetDraw
        // v144: the app's own marks and rule (trendOf, 3 %): = on par, ▲ ▼ the way it is off, green good, rose bad
        assertEquals("=", D.mark(1010.0, 1000.0, true)!!.sign); assertEquals("▲", D.mark(1100.0, 1000.0, true)!!.sign)
        assertEquals(D.GOOD, D.mark(1100.0, 1000.0, true)!!.color); assertEquals(D.BAD, D.mark(1.30, 1.20, false)!!.color)
        assertEquals("▼", D.mark(1.10, 1.20, false)!!.sign); assertEquals(D.GOOD, D.mark(1.10, 1.20, false)!!.color)
    }
    @Test fun enoughBagsStillShared() {
        val b = FeedSplit.pours(listOf(5.0, 17.5), 29.0, 45.0, r, null, 4.0)
        assertEquals(45.0, b.sum(), 1e-6)
    }
}
