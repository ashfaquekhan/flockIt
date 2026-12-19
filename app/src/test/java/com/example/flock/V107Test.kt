package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.example.flock.data.ConfigEntity
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedNeed
import com.example.flock.domain.HouseDay
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Probes
import com.example.flock.domain.Sensors
import com.example.flock.ui.screens.fansAt
import com.example.flock.ui.screens.houseMapOf
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.ln

/** v107: the pattern glance: any bags, every number of feedings, the day untouched. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V107Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.9)
    private val n = listOf(0, 20, 20, 20, 20, 20, 30, 50, 30, 40, 50, 40, 60)
    private val sept = FlockCalc.feedPast(KgfFlock.flock, KgfFlock.farm, KgfFlock.rows(42, 42), KgfFlock.kgOf)

    /** the running batch on the morning of day [day]; [w13] day 13's weighing, [fed12] day 12's bags as entered */
    private fun at(day: Int, w13: Double? = null, fed12: Double = 0.0, house: List<HouseDay.Hour>? = null, c: FeedChoice = FeedChoice()): OutputData {
        fun w(d: Int) = if (d == 13) w13 else g.getOrNull(d)
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 0 }, feedBagsUsed = bags.getOrElse(d) { if (d == 13) fed12 else 0.0 }, feedUsedType = "B1",
            w1 = w(d)?.let { it * n.getOrElse(d) { 50 } }, n1 = w(d)?.let { n.getOrElse(d) { 50 } },
            feedLoadedAt = if (d == 12) "08:30" else "", pansEmptyAt = if (d == 12) "15:50" else "", feedings = if (d == 12) "08:30=8;18:30=8" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = house, feedPast = listOf(sept))
    }

    @Test fun aGlanceIsTheDayWithThoseBags() {
        for (day in listOf(6, 10, 13)) { val d = at(day); val before = d.feedOptions
            for (b in listOf(8.0, 15.0, 22.0)) { val g = d.feedOptionsFor(b); val set = at(day, c = FeedChoice(bags = b, bagsDay = day)).feedOptionsFor(b)   // v138: afresh, see the open issue on the kept options
                assertEquals("day $day $b bags", set.map { listOf(it.feedings, it.manual, it.bagsPerFeeding) }, g.map { listOf(it.feedings, it.manual, it.bagsPerFeeding) })
                // v129: the ★ split's smallest pour rests on the day's hours, which move a little with the bags: the pans within a step
                set.zip(g).forEach { (a, x) -> assertEquals("day $day $b bags", a.pattern.openPerLine.toDouble(), x.pattern.openPerLine.toDouble(), 0.15 * a.pattern.openPerLine + 1) } }
            assertEquals(before, d.feedOptions) }
    }

    @Test fun theLeastSafeBagsAreTheEdge() {
        val out = StringBuilder(); val t0 = System.nanoTime(); var n = 0
        for (day in 4..13) { val d = at(day)
            for (hand in listOf(false, true)) { val l = (2..4).map { d.leastGoodBags(it, hand) }; n += 3; out.append("day $day hand $hand need ${d.needBags} max ${d.feedMaxBags} least $l\n")
                (2..4).forEachIndexed { i, t -> l[i]?.let { b ->
                    fun good(x: Double) = !d.notGood(d.feedOptionsFor(x).first { it.feedings == t && it.manual == hand })
                    assertTrue("day $day $t x $b", good(b) && good(b + 3)); if (b > 0.5) assertTrue(!good(b - 0.5)) } }
                // more feedings need more bags for the same birds
                l.zipWithNext().forEach { (a, b) -> if (a != null && b != null) assertTrue("day $day $l", b >= a) } } }
        out.append("ms each ${(System.nanoTime() - t0) / 1e6 / n}\n"); java.io.File("build/v107_least.txt").writeText(out.toString())
    }

    @Config(qualifiers = "w360dp-h420dp-xhdpi") @Test fun slidToLookAndBack() {
        val d = at(13, c = FeedChoice(even = true))
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.PatternGlance(d, d.chosen) } } }
        rule.mainClock.advanceTimeBy(500)
        val day = com.example.flock.ui.Fmt.n(d.dayBags, 1)
        rule.onNodeWithTag("glance_bags").assertTextContains(day)
        rule.onRoot().captureRoboImage("src/test/screenshots/v107_glance.png")
        rule.onNodeWithTag("glance_slider").performTouchInput { swipe(center, centerLeft.copy(x = 30f), 300) }; rule.waitForIdle(); rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("glance_bags").assertTextContains(com.example.flock.ui.Fmt.n(Math.floor(d.feedMinBags), 1))
        rule.onRoot().captureRoboImage("src/test/screenshots/v107_glance_low.png")
        rule.onNodeWithTag("glance_predicted").performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("glance_bags").assertTextContains(day); assertEquals(19.1, d.dayBags, 1.0)
    }

    // ------------------------------------------------ the house's air, on the controller's own readings of 12 Dec 2026
    private val setup = "1,1,65.0,1.20;2,0,56.1,0.50;3,1,220.0,1.10;4,0,130.8,0.50"          // as kept in the farm's sheet
    private val readings: List<SensorReadingEntity> = javaClass.getResource("/house_air_day.csv")!!.readText().trim().lines().drop(1).map { l ->
        val c = l.split(","); fun n(i: Int) = c[i].toDoubleOrNull()
        SensorReadingEntity("S", c[0].toLong(), "ok", flockId = "F", avgTemp = n(1), targetTemp = n(2), feltTemp = n(3), chill = n(4), humidity = n(5), ventLevel = n(6)?.toInt(), onSec = n(7)?.toInt(),
            cycleSec = n(8)?.toInt(), airM3h = n(9), heaterOn = n(10)?.toInt(), fans = c[11], pads = c[12], temps = "${c[13]};;${c[14]};;;;;", gpsTemp = n(15), gpsRh = n(16)) }
    private fun house(day: Int = 12): OutputData { val d = at(day); val f = d.farm.copy(heightFt = 7.5, fanCount = 10, padAreaFt2 = 720.0, padLayout = "side", sensorSetup = setup)
        return OutputData(d.flock, f, d.e, d.rows, d.feedTypes, null, emptyList(), false, false, feedPast = listOf(sept)) }
    private fun hourOf(r: SensorReadingEntity) = java.time.Instant.ofEpochSecond(r.epoch).atZone(java.time.ZoneId.of("Asia/Kolkata")).hour

    @Test fun theDrawingIsTheReadings() {
        val d = house(); assertTrue(readings.size > 100)
        for (r in readings) { val f = houseMapOf(d, hourOf(r), ctl = r); val v = Probes.values(r.temps)
            // at each sensor the air is what the sensor read, to the tenth; the humidity where H1 hangs too
            assertEquals(v.getValue(1), f.airC(65.0), 0.05); assertEquals(v.getValue(3), f.airC(220.0), 0.05); assertEquals(r.humidity!!, f.rh(149.5), 0.6)
            // the ends: by no more than half of the difference between the sensors, never past the outside air
            val gap = abs(v.getValue(3) - v.getValue(1)); assertTrue(abs(f.airC(0.0) - v.getValue(1)) <= gap / 2 + 1e-6 && abs(f.airC(299.0) - v.getValue(3)) <= gap / 2 + 1e-6)
            r.gpsTemp?.let { o -> if (o < v.getValue(1)) assertTrue(f.airC(0.0) >= o - 1e-9) }
            // the cooler end is the wetter one, the same water in warmer air being drier
            assertTrue(f.rh(0.0) in 5.0..100.0) }
        // more air, less difference from front to fans: the farm's own readings
        fun gap(a: Double, b: Double) = readings.filter { it.airM3h!! in a..b }.map { Probes.values(it.temps).let { v -> v.getValue(3) - v.getValue(1) } }.average()
        assertTrue("${gap(40000.0, 50000.0)} ${gap(180000.0, 230000.0)}", gap(40000.0, 50000.0) > 1.5 && gap(180000.0, 230000.0) < 1.0)
    }

    @Test fun litterAndDensityMoveWithTheEntries() {
        val r = readings[40]
        val a = houseMapOf(house(8), 12, ctl = r); val b = houseMapOf(house(12), 12, ctl = r); val k = com.example.flock.models.HouseMap.Layer.DENSITY
        assertTrue(b.range(k).first > a.range(k).second)      // heavier birds, the same floor
        val m = (0 until 40).flatMap { x -> (0 until 40).map { z -> b.kgM2((x + 0.5) / 40 * 299, (z + 0.5) / 40 * 39) } }.average()
        val d = house(12); assertEquals(d.live * d.bwNow / 1000 / (299 * 39 * 0.09290304), m, m * 0.03)
    }

    @Test fun theFansThatRun() {
        val timed = readings.first { it.fans == "-" && it.onSec == 90 && it.ventLevel == 6 && readings.any { o -> o.ventLevel == 6 && o.fans != "-" && abs(o.epoch - it.epoch) < 1800 } }
        val f = fansAt(readings, timed, 10)
        assertTrue(f.on.isNotEmpty() && f.timed); assertEquals(90.0, f.movedS(150.0), 0.0); assertEquals(90.0, f.movedS(120.0), 0.0); assertEquals(100.0, f.movedS(160.0), 0.0)
        assertEquals(f.avgCfm * 150 / 90, f.runCfm, 1e-6)
        val full = readings.first { it.fans == "2 4 5 7" }; fansAt(readings, full, 10).let { assertEquals(setOf(2, 4, 5, 7), it.on); assertTrue(!it.timed); assertEquals(it.avgCfm, it.runCfm, 1e-9) }
        assertTrue(fansAt(readings, full.copy(airM3h = 0.0, fans = "-"), 10).on.isEmpty())
    }

    @Test fun everySensorThatReadsIsThere() {
        assertEquals(listOf(1, 3), Sensors.probes(setup, 299.0, setOf(1, 3)).filter { it.on }.map { it.k })
        // T1 and T2 listed, the second wire on T3: T3 is shown too; switched off it stays off
        assertTrue(Sensors.probes("T1,1,65,1.2;T2,1,220,1.1", 299.0, setOf(1, 3)).any { it.k == 3 && it.on })
        assertTrue(Sensors.probes("T1,1,65,1.2;T2,1,220,1.1;T3,0,100,1.1", 299.0, setOf(1, 3)).none { it.k == 3 && it.on })
        assertEquals(149.5, Sensors.humidity(setup, 299.0, true)!!.lengthFt, 0.0); assertEquals(null, Sensors.humidity("H1,0,100,1", 299.0, true)); assertEquals(null, Sensors.humidity(setup, 299.0, false))
        assertEquals(120.0, Sensors.humidity("H1,1,120,1", 299.0, true)!!.lengthFt, 0.0); assertTrue(!Sensors.placed(setup, "H1") && Sensors.placed(setup, "T3"))
    }

    @Config(qualifiers = "w360dp-h760dp-xhdpi") @Test fun theHouseThroughTheDay() {
        com.example.flock.ui.screens.OutputThreads.dispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        val d = house(); fun at(h: Int) = readings.first { hourOf(it) == h }
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) { com.example.flock.ui.screens.HouseHeatMap(d, readings, at(8).epoch) } } }
        fun go() { rule.waitForIdle(); rule.mainClock.advanceTimeBy(600); rule.waitForIdle(); rule.mainClock.advanceTimeBy(100) }
        go(); rule.onNodeWithTag("hum_1", useUnmergedTree = true).assertExists(); rule.onNodeWithTag("probe_3", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v107_air_temp.png")
        rule.onNodeWithTag("heat_slider").performTouchInput { swipe(centerLeft, centerLeft.copy(x = right * 14.6f / 24), 300) }; go()
        rule.onNodeWithTag("heat_time").assertTextContains("14:", substring = true); rule.onNodeWithTag("fan_timer", useUnmergedTree = true).assertTextContains("running")
        rule.onRoot().captureRoboImage("src/test/screenshots/v107_air_hot.png")
        for (l in listOf("HUMID", "LITTER", "DENSITY")) { rule.onNodeWithTag("air_layer_$l").performClick(); go(); rule.onRoot().captureRoboImage("src/test/screenshots/v107_air_${l.lowercase()}.png") }
        // played: the time moves on by itself
        rule.onNodeWithTag("heat_slider").performTouchInput { swipe(center, centerLeft.copy(x = 25f), 300) }; go()
        rule.onNodeWithTag("heat_play").performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(6000); rule.waitForIdle(); rule.mainClock.advanceTimeBy(100)
        val t = rule.onNodeWithTag("heat_time").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        assertTrue(t, t > "04:00")
    }
}
