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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.flock.data.*
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedSplit
import com.example.flock.domain.HouseDay
import com.example.flock.sync.SheetSchema
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v112, v113: the feed gets to the sensor: the line's own bags, what the birds eat while it runs, 90 % in when the sensor stops it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V113Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 4.0, feederMoveMin = 19.0, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11, 5)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0, 16.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92, 467.4)
    private val zone = java.time.ZoneId.of("Asia/Kolkata"); private val d0 = java.time.LocalDate.parse("2026-11-30")
    private val house = HouseDay.of(javaClass.getResource("/house_hours_dec.csv")!!.readText().trim().lines().drop(1).map { l -> val p = l.split(",")
        HouseDay.Reading(java.time.LocalDate.parse(p[0]).atTime(p[1].toInt(), 30).atZone(zone).toEpochSecond(), p[2].toDouble(), p[3].toDouble(), null, p[4].toDouble()) }, d0.plusDays(13), zone)!!

    /** day [n]: loaded, empty, feedings by day */
    private fun at(n: Int, fed: Map<Int, Triple<String, String, String>> = emptyMap(), c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = house): OutputData {
        val rows = (0..n).map { d -> val f = fed[d]; DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 50 }, n1 = g.getOrNull(d)?.let { 50 }, feedLoadedAt = f?.first ?: "", pansEmptyAt = f?.second ?: "", feedings = f?.third ?: "",
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = h)
    }
    private val d12 = 12 to Triple("08:30", "15:50", "08:30=8;18:30=8")
    private val d13 = 13 to Triple("05:50", "15:10", "05:50=10;17:00=8")
    private fun h(t: String) = t.split(":").let { it[0].toInt() + it[1].toInt() / 60.0 }

    private fun day13(bags: Double) = at(13, mapOf(d12), FeedChoice(hand = false, times = 2, bags = bags, bagsDay = 13))

    @Test fun theFarmsTenBags() {
        val d = day13(20.0)
        // 4 bags fill a line: 3 on, 1 off takes 3 of them, 12 for the house, so 10 could not get to the sensor
        val p = d.patterns.first { it.on == 3 && it.off == 1 }
        println("PROBE 3:1 " + p.openPerLine + " fill %.2f reach %.2f share %.3f eaten %.3f".format(d.bagsToFill(p.openPerLine), d.bagsToReach(p.openPerLine), d.reachShare, com.example.flock.domain.LineReach.eatenShare(d.needBags, 4, 4.0, 19.0)))
        assertEquals(12.0, d.bagsToFill(p.openPerLine), 1e-9); assertTrue(d.bagsToReach(p.openPerLine) > 13.0)
        assertEquals("1 on · 1 off", day13(21.0).chosen.pattern.label); assertTrue(day13(21.0).chosen.safe)
        // what is in when the sensor stops it: the pans' fill and what the birds ate, 90 % of the least pour for it
        val b = d.bagsToReach(56); assertEquals(0.9 * b, d.bagsToFill(56) + b * com.example.flock.domain.LineReach.eatenShare(d.needBags, 4, 4.0, 19.0), 1e-9)
        for (b in listOf(14.0, 16.0, 17.0, 18.0, 19.0, 20.0, 21.0, 22.0, 24.0, 28.0)) { val x = day13(b)
            println("PROBE $b " + x.feedOptions.map { o -> "${o.feedings}x${if (o.manual) "h" else "a"} %.1f ${o.pattern.label} ${o.pattern.openPerLine} %.0f a pan need %.1f ${if (o.safe) "ok" else "no"}".format(o.bagsPerLine * 4, o.pattern.birdsPerPan, x.bagsToReach(o.pattern.openPerLine)) }.take(3) + " ★" + x.feedOptions[x.recommendedOption].let { "${it.feedings}${it.manual}" })
            x.feedOptions.filter { !it.manual && it.safe }.forEach { assertTrue("$b ${it.feedings}", x.bagsToReach(it.pattern.openPerLine, com.example.flock.domain.LineReach.IN_MOST) <= it.bagsPerLine * 4 + 1e-6) }
            assertTrue(x.feedOptions.filter { !it.manual && it.safe }.all { com.example.flock.domain.PanSeries.isEven(it.pattern.on, it.pattern.off) })
            assertEquals("the bags stay", b, x.dayBags, 1e-9) }
    }

    @Test fun hungrierBirdsAndSlowerLinesNeedMore() {
        val r = com.example.flock.domain.LineReach
        assertTrue(r.share(40.0, 4, 4.0, 19.0) < r.share(19.0, 4, 4.0, 19.0)); assertTrue(r.share(19.0, 4, 4.0, 40.0) < r.share(19.0, 4, 4.0, 19.0))
        assertEquals(r.IN, r.share(0.0, 4, 4.0, 19.0), 1e-9)
        for (n in 7..16) { val x = at(n); x.feedOptions.filter { !it.manual && it.safe }.forEach { assertTrue("day $n", x.bagsToReach(it.pattern.openPerLine, com.example.flock.domain.LineReach.IN_MOST) <= it.bagsPerLine * 4 + 1e-6) } }
        println("PROBE days " + (7..16).map { n -> at(n, mapOf(d12, d13)).let { x -> "$n %.1f ".format(x.dayBags) + x.chosen.let { "${it.feedings}${if (it.manual) "h" else "a"} ${it.pattern.label} ${it.pattern.openPerLine} ${it.safe}" } } })
    }

    @Config(qualifiers = "w360dp-h4000dp-xhdpi") @Test fun theCard() {
        val d = at(14, mapOf(d12, 13 to Triple("05:50", "15:10", "05:50=10;17:00=10"))); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(4.0, d.plannedFeedings), nowH = 4.0, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}, onFeedEmpty = { _, _, _ -> }) } } }
        rule.mainClock.advanceTimeBy(1500); rule.onNodeWithTag("feed_more", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(500); rule.onNodeWithTag("feed_to_sensor", useUnmergedTree = true).assertExists(); rule.onRoot().captureRoboImage("src/test/screenshots/v113_to_sensor.png")
    }
}
