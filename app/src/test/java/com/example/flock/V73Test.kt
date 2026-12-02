package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.pinch
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.ui.screens.AirPoint
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.airSums
import com.example.flock.ui.screens.timeViewOf
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v73: the day before its entries, projected against entered, the day's air, the auto feeder's bags. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V73Test {
    init { com.example.flock.ui.screens.OutputThreads.dispatcher = kotlinx.coroutines.Dispatchers.Unconfined; com.example.flock.ui.screens.OutputThreads.settleMs = 0 }
    @get:Rule val rule = createComposeRule()

    private val z = java.time.ZoneId.of(KgfFlock.farm.timeZone)

    /** The farm's flock up to its last weighing, that weighing saved at 08:00 with the day's deaths and feed. */
    private fun weighedDay(): Pair<OutputData, Long> {
        val all = KgfFlock.computed(44)
        val k = all.indexOfLast { it.avgWeight != null && it.mortality > 0 }
        val last = all[k]
        val at = java.time.LocalDate.parse(last.date).atTime(8, 0).atZone(z).toInstant().toEpochMilli()
        val rows = all.take(k) + last.copy(weighedAt = at, savedFields = "W,M,F")
        return OutputData(KgfFlock.flock, KgfFlock.farm, rows.last(), rows, KgfFlock.feedTypes, null, emptyList(), true, false) to at
    }

    @Test fun beforeItsEntriesTheDayIsProjected() {
        val (d, at) = weighedDay()
        assertEquals(at, d.entryAtMs)
        val b = d.beforeEntry!!
        assertNull(b.e.avgWeight); assertEquals(0, b.e.mortality); assertEquals(0.0, b.e.feedBagsUsed, 0.0)
        assertTrue(b.lastWeighedRow!!.dayNumber < d.day)                               // the weighing before is the last one known then
        val date = java.time.LocalDate.parse(d.e.date)
        val at7 = date.atTime(7, 0).atZone(z); val at9 = date.atTime(9, 0).atZone(z)
        val p = com.example.flock.models.ModelParams.DEFAULTS
        val t7 = timeViewOf(d, at7, emptyList(), z, emptyList(), p, "7")
        assertSame(b, t7.dv); assertNull(t7.pre)                                       // before 08:00: the day as it stood then
        val t9 = timeViewOf(d, at9, emptyList(), z, emptyList(), p, "9")
        assertSame(d, t9.dv); assertNotNull(t9.pre)                                     // after: the entries, and what was projected
        assertEquals(b.nowView(at9).weightG, t9.pre!!.weightG, 1e-9)
        assertTrue(kotlin.math.abs(t9.pre!!.weightG - d.e.avgWeight!!) > 0.1)          // the projection is not the entry
        // a day with nothing entered has no "before"
        val r = KgfFlock.computed(44)
        val plain = OutputData(KgfFlock.flock, KgfFlock.farm, r.last().copy(savedFields = "", mortality = 0, avgWeight = null, feedBagsUsed = 0.0, lameSeparated = 0), r, KgfFlock.feedTypes, null, emptyList(), true, false)
        assertNull(plain.entryAtMs); assertNull(plain.beforeEntry)
    }

    @Test fun projectedAgainstEnteredKpiByKpi() {
        val s = OutputData.ErrStats(listOf(2.0, -2.0, 4.0))
        assertEquals(4.0 / 3, s.bias!!, 1e-9); assertEquals(8.0 / 3, s.miss!!, 1e-9)
        assertEquals(Math.sqrt(28.0 / 3), s.sd!!, 1e-9)
        assertEquals(s.sd!! * s.sd!!, s.variance!!, 1e-9)
        assertNull(OutputData.ErrStats(emptyList()).bias)
        val r = KgfFlock.computed(44)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        val acc = d.kpiAccuracy.associateBy { it.key }
        assertEquals(setOf("weight", "feed", "fcr", "mort"), acc.keys)
        val w = acc.getValue("weight")
        assertTrue(w.checks.size >= 5)
        assertTrue(w.app.miss!! >= kotlin.math.abs(w.app.bias!!))
        assertTrue(w.own.n > 0)                                                        // the own curve's expectation, day by day
        w.checks.forEach { c -> assertEquals((c.projected - c.entered) / c.entered * 100, c.errPct, 1e-9) }
        assertTrue(w.checks.all { it.day <= d.day })
    }

    @Test fun theDaysAirSoFar() {
        val pts = listOf(AirPoint(0, 28.0, 30.0, 25.0, 60.0, 55.0, 80.0), AirPoint(600, 31.0, 30.0, 27.0, 70.0, 55.0, 75.0), AirPoint(1200, 29.0, 30.0, 33.0, 90.0, 55.0, 60.0))
        val s = airSums(pts, 900)
        assertEquals(29.5, s.houseAvgC!!, 1e-9); assertEquals(31.0, s.houseMaxC!!, 1e-9); assertEquals(600L, s.houseMaxAt)
        assertEquals(70.0, s.houseMaxRh!!, 1e-9); assertEquals(27.0, s.outMaxC!!, 1e-9); assertEquals(80.0, s.outMaxRh!!, 1e-9)
        assertEquals(90.0, airSums(pts, 2000).houseMaxRh!!, 1e-9)
        // without readings the outside comes from the weather's hours
        val out = com.example.flock.ui.screens.airPointsOf(emptyList(), listOf(3600L to (24.0 to 88.0)))
        assertEquals(1, out.size); assertNull(out[0].houseC); assertEquals(24.0, out[0].outC!!, 0.0)
    }

    @Test fun theAutoFeederPoursTheTubesToo() {
        val r = KgfFlock.computed(30)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        assertTrue(d.tubeBagsAll > 0)
        assertEquals(Math.ceil(d.dayBags + d.tubeBagsAll - 1e-6), d.autoPourBags, 1e-9)
        assertTrue(d.autoPourBags > d.dayBags)
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun accuracyCard() {
        val r = KgfFlock.computed(44)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Box(Modifier.fillMaxSize().background(Color.Black).padding(12.dp).verticalScroll(rememberScrollState())) {
            Column { com.example.flock.ui.screens.AccuracyCard(d) } } } }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("acc_scatter").assertExists(); rule.onNodeWithTag("acc_errors").assertExists(); rule.onNodeWithTag("acc_stats").assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/screen_accuracy.png")
        rule.onNodeWithTag("acc_pick_feed").performClick(); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("acc_errors").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * 0.5f, height * 0.5f)) }
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(300)
        rule.onRoot().captureRoboImage("src/test/screenshots/screen_accuracy_feed.png")
    }

    @Config(qualifiers = "w360dp-h900dp-xhdpi") @Test fun climateChart() {
        val r = KgfFlock.computed(44)
        val e = r.last()
        val day0 = java.time.LocalDate.parse(e.date).atStartOfDay(z).toEpochSecond()
        val readings = (0 until 360).map { i ->
            val h = i * 240 / 3600.0
            SensorReadingEntity("S", day0 + i * 240L, "ok", avgTemp = e.tempIdeal + 4 * kotlin.math.sin((h - 9) / 24 * 2 * Math.PI), targetTemp = e.tempIdeal,
                humidity = 65 + 20 * kotlin.math.cos((h - 4) / 24 * 2 * Math.PI), targetHum = 60.0,
                gpsTemp = 22 + 8 * kotlin.math.sin((h - 9) / 24 * 2 * Math.PI), gpsRh = 75 - 20 * kotlin.math.sin((h - 9) / 24 * 2 * Math.PI))
        }
        val pts = com.example.flock.ui.screens.airPointsOf(readings, emptyList())
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Box(Modifier.fillMaxSize().background(Color.Black).padding(12.dp)) {
            com.example.flock.ui.screens.ClimateChart(pts, day0 + 15 * 3600, day0, e, z) } } }
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("climate_sums").assertExists()
        rule.onNodeWithTag("climate_canvas").performTouchInput { click(androidx.compose.ui.geometry.Offset(width * 0.3f, height * 0.5f)) }
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(300)
        rule.onRoot().captureRoboImage("src/test/screenshots/screen_climate_chart.png")
        // two fingers spread: fewer hours shown, and back to the whole day
        rule.onNodeWithTag("climate_canvas").performTouchInput {
            down(0, androidx.compose.ui.geometry.Offset(width * 0.45f, height * 0.5f)); down(1, androidx.compose.ui.geometry.Offset(width * 0.55f, height * 0.5f))
            moveTo(0, androidx.compose.ui.geometry.Offset(width * 0.25f, height * 0.5f)); moveTo(1, androidx.compose.ui.geometry.Offset(width * 0.85f, height * 0.5f)); up(0); up(1)
        }
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("climate_reset").assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/screen_climate_zoomed.png")
        rule.onNodeWithTag("climate_reset").performClick(); androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("climate_reset").assertDoesNotExist()
    }
}
