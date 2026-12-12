package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.FarmChecks
import com.example.flock.domain.Goals
import com.example.flock.domain.Probes
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v86: checks after the entry, at midday and by age; the temperature probes and the heat map; trims and goals. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V86Test {
    @get:Rule val rule = createComposeRule()
    private fun at(n: Int, farm: com.example.flock.data.FarmEntity = KgfFlock.farm): OutputData { val r = KgfFlock.computed(n)
        return OutputData(KgfFlock.flock, farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false) }
    private fun day(n: Int, nip: Double = 3.0, nipY: Double = 3.0, pr: Double = 5.0, prY: Double = 5.0, br: Double = 5.0, brY: Double = 5.0,
                    floor: Double = 150.0, ideal: Double = 150.0, moist: Double? = 25.0) =
        FarmChecks.Day(n, nip, nipY, pr, prY, br, brY, 6.0, floor, ideal, 299.0, moist, 30.0)

    @Test fun checksByAge() {
        fun ids(d: FarmChecks.Day) = FarmChecks.byAge(d).map { it.id }.toSet()
        // the nipple line passes a whole inch: raise it
        assertTrue("nipple_height" in ids(day(9, nip = 6.1, nipY = 5.8)))
        assertFalse("nipple_height" in ids(day(9, nip = 5.8, nipY = 5.5)))
        assertTrue("nipple_pressure" in ids(day(9, pr = 7.1, prY = 6.9)))
        // the pans: once the breast is past the lip, every inch (v89)
        assertTrue("feeder_height" in ids(day(12, br = 8.0, brY = 7.4)))
        assertFalse("feeder_height" in ids(day(2, br = 5.5, brY = 5.0)))
        // the floor: 5 ft or more short
        assertTrue("brooding_length" in ids(day(6, floor = 150.0, ideal = 160.0)))
        assertFalse("brooding_length" in ids(day(6, floor = 150.0, ideal = 153.0)))
        // flush every day the first week, then every third day; rake every third day from day 8, every day when wet
        assertTrue("nipple_flush" in ids(day(4)) && "nipple_flush" in ids(day(9)) && "nipple_flush" !in ids(day(10)))
        assertTrue("raking" in ids(day(11)) && "raking" !in ids(day(12)) && "raking" in ids(day(12, moist = 38.0)))
        assertEquals(3, FarmChecks.byAge(day(12, moist = 38.0)).first { it.id == "raking" }.level)
    }

    @Test fun theFlocksChecks() {
        val d = at(9)
        // day 9 is in "every third day": the lines are flushed
        assertTrue(d.checksByAge.any { it.id == "nipple_flush" })
        assertTrue(d.checksAll.containsAll(d.checksByAge))
        assertTrue(FarmChecks.due(d.checksAll, FarmChecks.When.AFTER_ENTRY).all { it.level >= 2 })
    }

    @Test fun probes() {
        val set = Probes.encode(listOf(Probes.Probe(3, true, 120.0, 0.4), Probes.Probe(5, false, 200.0, 1.2)))
        assertEquals(set, Probes.encode(Probes.parse(set).values))
        val ps = Probes.resolve(set, 299.0, setOf(1, 3))
        assertEquals(8, ps.size)
        assertTrue(ps[0].on && ps[2].on && !ps[4].on && !ps[6].on)      // reading → on; set off → off; no data → off
        assertEquals(120.0, ps[2].lengthFt, 0.0)
        assertEquals(299.0 * 0.5 / 8, ps[0].lengthFt, 1e-9)
        assertEquals(mapOf(3 to 29.1, 4 to 28.0), Probes.values(";;29.1;28.0;;;;"))
        val pts = listOf(Triple(0.0, 0.5, 30.0), Triple(100.0, 0.5, 26.0))
        assertEquals(30.0, Probes.idw(pts, 0.0, 0.5)!!, 1e-9)
        assertEquals(28.0, Probes.idw(pts, 50.0, 0.5)!!, 1e-9)
        assertEquals(null, Probes.idw(emptyList(), 1.0, 1.0))
    }

    @Test fun goalsAndTrims() {
        val g = Goals.parse("7,200,;14,500,1.1;0,45,")
        assertEquals(listOf(0, 7, 14), g.map { it.day })
        assertEquals(350.0, Goals.weightAt(g, 10)!!.let { Math.round(it * 7) / 7.0 }.let { Goals.weightAt(g, 10)!! }, 50.0)
        assertEquals(200.0 + 300.0 * 3 / 7, Goals.weightAt(g, 10)!!, 1e-9)
        assertEquals(1.1, Goals.cfcrAt(g, 30)!!, 1e-9)
        assertEquals(g, Goals.parse(Goals.encode(g)))
        // the growth trim makes the weight goal; an old feed trim no longer moves the feed (v96)
        val base = at(20); val trimmed = at(20, KgfFlock.farm.copy(feedTrimPct = 10.0, growthTrimPct = -5.0))
        assertEquals(base.giveKg, trimmed.giveKg, 1e-6)
        assertEquals(base.bwCom!! * 0.95, trimmed.goalWeight!!, 1e-6)
        assertEquals(null, base.goalWeight)
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun checksAndHeatMap() {
        val d = at(9)
        val t0 = 1_765_000_000L
        val rs = (0 until 48).map { i -> SensorReadingEntity("S", t0 + i * 600L, "ok", avgTemp = 28.0,
            temps = listOf(27.0 + i * 0.05, null, 29.0 + i * 0.03, 31.0, null, null, null, null).joinToString(";") { it?.toString() ?: "" }) }
        val farm = d.farm.copy(sensorSetup = "1,1,30,0.3;3,1,150,0.5;4,1,270,1.5")
        val d2 = OutputData(d.flock, farm, d.e, d.rows, d.feedTypes, null, emptyList(), false, false)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.ChecksCard(d2.checksByAge, "F", d2.day)
            com.example.flock.ui.screens.HouseHeatMap(d2, rs, t0 + 47 * 600L)
        } } }
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithTag("checks_card", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("heat_map", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("probe_table", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v86_checks_heatmap.png")
    }
}
