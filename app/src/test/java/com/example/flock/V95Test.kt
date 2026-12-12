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
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.PanSpace
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v95: the farm's running batch (days 0–11 as entered): the pour, the ideal curves, birds a pan, the by-hand sign. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V95Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30",
        birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75)
    /** the batch to day [n]; past day 11: not entered yet (or [entered] bags, for the last day) */
    private fun at(n: Int, entered: Double? = null): OutputData {
        val rows = (0..n).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d,
            date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(), mortality = dead.getOrElse(d) { 0 },
            feedBagsUsed = bags.getOrElse(d) { entered ?: 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 10 }, n1 = g.getOrNull(d)?.let { 10 }) }
        val r = FlockCalc.compute(flock, farm, com.example.flock.data.ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), false, false)
    }

    @Test fun pastSurplusDoesNotHoldThePour() {
        // day 11: 14 bags the day before, the birds need about 15.4: it showed 14
        val d = at(11)
        assertTrue("feed for weight ${d.feedForWeight}", d.feedForWeight!! > 1.05)
        assertTrue("day 11 ${d.dayBags}", d.dayBags in 15.0..16.2)
        assertNull(d.feedPlan.limit.takeIf { it == "hold" })
        // before and after yesterday's feed is entered the number stays put
        val before = at(12); val after = at(12, 14.0)
        assertEquals(before.dayBags, after.dayBags, 0.5)
        assertTrue("a day not entered is not a day without feed: ${before.feedForWeight}", before.feedForWeight!! > 1.0)
        // never more than 5 % over the need unless a check asks for more (or yesterday's pour is held)
        for (n in 1..11) at(n).feedPlan.let { p -> if (p.limit == null && p.raise == 0.0) assertTrue("day $n", p.pourKg <= p.needKg * 1.05 + 1e-6) }
    }

    @Test fun idealCurvesAreTheBreedersTables() {
        fun c(d: Int) = PhysiologicalEngine.STANDARDS[d]
        // Cobb500 2022, as-hatched
        assertEquals(listOf(202.0, 570.0, 1116.0, 1783.0, 2521.0, 3278.0, 4001.0, 4641.0), listOf(7, 14, 21, 28, 35, 42, 49, 56).map { c(it).bwCobb })
        assertEquals(listOf(80.0, 125.0, 165.0, 194.0, 220.0, 247.0, 262.0), listOf(14, 21, 28, 35, 42, 49, 56).map { c(it).dFeedCobb })
        // Ross 308 AP 2022, as-hatched
        assertEquals(listOf(214.0, 540.0, 1033.0, 1657.0, 2360.0, 3086.0, 3791.0, 4446.0), listOf(7, 14, 21, 28, 35, 42, 49, 56).map { c(it).bwRoss })
        // every day: the sum of the days' feed is the cumulative column, and FCR is it over the weight (rounding apart)
        for (d in 8..49) { assertEquals(c(d).cumFeedCobb, c(d - 1).cumFeedCobb + c(d).dFeedCobb, 1.5); assertEquals(c(d).cumFeedRoss, c(d - 1).cumFeedRoss + c(d).dFeedRoss, 1.5)
            assertEquals(c(d).fcrCobb, c(d).cumFeedCobb / c(d).bwCobb, 0.005); assertEquals(c(d).fcrRoss, c(d).cumFeedRoss / c(d).bwRoss, 0.005) }
        assertEquals(4641.0, PhysiologicalEngine.STANDARDS[56].bwCobb, 0.0); assertEquals(8549.0, c(56).cumFeedCobb, 3.0)
        for (d in 57..70) assertTrue(c(d).bwCobb > c(d - 1).bwCobb && c(d).dFeedCobb > 200)
        // house temperature at 50 % RH (Aviagen's table), at the weight of the age
        for ((d, t) in listOf(0 to 33.2, 3 to 31.2, 6 to 29.9, 9 to 28.6, 12 to 27.8, 15 to 26.8, 18 to 25.5, 21 to 24.7, 24 to 23.5, 27 to 22.7))
            assertEquals("day $d", t, PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_TEMP_BY_BW, c(d).bwRoss), 0.051)
        assertEquals(listOf(24.0, 23.0, 23.0, 18.0, 18.0), listOf(0, 1, 5, 6, 20).map { PhysiologicalEngine.lightHours(it, 42) })
    }

    @Test fun noPanIsCrowded() {
        assertEquals(65.0, PanSpace.maxBirds(300.0), 0.0); assertEquals(45.0, PanSpace.maxBirds(3600.0), 0.0); assertEquals(55.0, PanSpace.maxBirds(2750.0), 1e-9)
        // the ideal floor grows to the whole house by day 11 and stays there (nothing lifted)
        for (n in 1..28) assertTrue("floor day $n", if (n >= 11) at(n).idealFloorFt == 299.0 else at(n).idealFloorFt <= at(n + 1).idealFloorFt + 1e-6)
        val out = StringBuilder("day bw live bags floorFt pansInFloor | auto2 auto3 auto4 (open/line birds/pan ok why) | pick\n")
        for (n in 1..28) { val d = at(n)
            out.append("$n ${d.bw.toInt()} ${d.live} ${"%.1f".format(d.dayBags)} ${d.barricadeFtNow.toInt()} ${d.pansInArea} | " +
                d.feedOptions.joinToString(" ; ") { "${if (it.manual) "H" else "A"}${it.feedings} ${it.pattern.openPerLine} ${"%.0f".format(it.pattern.birdsPerPan)} ${if (it.safe) "ok" else d.autoWhyNot(it) ?: "-"}" } +
                " | ${if (d.chosen.manual) "HAND" else "AUTO"} ${d.chosen.feedings} ${d.chosen.pattern.label} sign=${d.handBetter} trays=${d.traysOnFloor} kgpan=${"%.2f".format(d.chosen.kgPerLine / d.chosen.pattern.openPerLine)}\n")
            // an auto feeding the plan calls fine never puts more than the limit + 5 % on a pan, and its feed reaches the last one
            d.feedOptions.filter { it.safe && !it.manual }.forEach {
                assertTrue("day $n ${it.feedings}x", it.pattern.birdsPerPan <= PanSpace.maxBirds(d.bw) * 1.05 + 1e-9)
                assertTrue("day $n ${it.feedings}x fill", it.fillPct >= 95.0) }
            // the sign: exactly when no auto feeding is fine
            if (d.floorPlan == null) assertEquals("day $n", d.feedOptions.none { it.safe && !it.manual }, d.handBetter)
            // the plan's own pick never crowds a feeder, whoever pours it; by hand every pan and tray gets its bottom covered
            assertFalse("day $n pick", PanSpace.crowded(d.chosen.pattern.birdsPerPan, d.bw))
            if (n <= 7) assertTrue("day $n by hand", d.handBetter && d.chosen.manual && d.chosen.feedings >= 3)
            if (d.chosen.manual) assertTrue("day $n kg", d.chosen.bagsPerFeeding * 60 / (4 * d.chosen.pattern.openPerLine + d.traysOnFloor) >= PanSpace.LEAST_KG - 1e-9)
            // by hand puts no more birds on a pan than the auto feeder does for as many feedings
            for (f in 2..4) { val a = d.feedOptions.firstOrNull { !it.manual && it.feedings == f }; val h = d.feedOptions.firstOrNull { it.manual && it.feedings == f }
                if (a != null && h != null) assertTrue("day $n ${f}x hand", h.pattern.birdsPerPan <= a.pattern.birdsPerPan + 1e-9) }
        }
        java.io.File("build/v95_pans.txt").writeText(out.toString())
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun theSignShowsOnEarlyDays() = shot(4, true)
    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun noSignOnceTheLinesDo() = shot(12, false)
    private fun shot(n: Int, sign: Boolean) {
        val d = at(n)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBarricades = { _, _, _, _ -> }, onFeedCheck = { _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(1800)
        rule.onNodeWithTag("feed_sign_manual", useUnmergedTree = true).let { if (sign) it.assertExists() else it.assertDoesNotExist() }
        rule.onNodeWithTag("feedcheck_loaded", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v95_feed_day$n.png")
    }
}
