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

/** v118: the golden feeding times stay; the bags split over the feedings by the farm's shares, even until moved. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V118Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 4.0, feederMoveMin = 19.0, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11, 5, 10, 14)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0, 16.0, 21.0, 23.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92, 467.4, 502.17, 684.08)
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
    private val fedReal = mapOf(12 to Triple("08:30", "15:50", "08:30=8"), 13 to Triple("05:50", "15:10;18:00>05:30", "05:50=10;18:00=11"),
        14 to Triple("06:10", "13:00;16:00>23:00;23:30>06:00", "06:10=8;16:00=8;23:30=7"))
    private fun today(s: String?, c: FeedChoice = FeedChoice(hand = false, times = 2)) = at(15, if (s == null) fedReal else fedReal + (15 to Triple("07:00", "", s)), c)

    private fun times(d: OutputData) = d.plannedFeedings.filter { it.at >= 0 }.map { it.at }
    private fun bags(d: OutputData) = d.plannedFeedings.filter { it.at >= 0 }.map { it.kg / 60.0 }

    @Test fun evenUntilMovedAndKeptPerDay() {
        val d = today(null)
        // v129: not moved, the day starts at the ★ split: the night first, more in the evening (the farm poured 8 | 16 that day)
        val a = d.sharesFor(2); println("PROBE auto " + a); assertEquals(1.0, a.sum(), 1e-9); assertTrue(a[1] > a[0] + 0.1)
        val b = bags(d); assertEquals(a[0] * d.dayBags, b[0], 0.01); assertEquals(d.dayBags, b.sum(), 0.01)
        val s = today(null, FeedChoice(hand = false, times = 2, split = listOf(0.4, 0.6), splitDay = 15))
        assertEquals(0.4 * s.dayBags, bags(s)[0], 0.01); assertEquals(0.6 * s.dayBags, bags(s)[1], 0.01)
        // set for another day: back to the ★ split
        val old = today(null, FeedChoice(hand = false, times = 2, split = listOf(0.4, 0.6), splitDay = 14))
        assertEquals(a, old.sharesFor(2))
        // 3 feedings, 8 loaded: the rest goes to the two to come in their shares (1 : 2)
        val t = today("07:00=8", FeedChoice(hand = false, times = 3, split = listOf(0.2, 0.25, 0.5), splitDay = 15))
        val tb = bags(t); println("PROBE3 " + tb + " day " + t.dayBags)
        assertEquals(8.0, tb[0], 0.01); assertEquals(2.0, tb[2] / tb[1], 0.01); assertEquals(t.dayBags, tb.sum(), 0.01)
    }

    @Test fun goldenTimesStay() {
        val plan = times(today(null))
        val late = times(today("07:00=8"))
        val empty = times(at(15, fedReal + (15 to Triple("07:00", "10:00", "07:00=8")), FeedChoice(hand = false, times = 2)))
        println("PROBEG $plan $late $empty")
        assertEquals(plan[1], late[1], 0.01); assertEquals(plan[1], empty[1], 0.01)
        assertEquals(7.0, late[0], 0.01)
    }

    @Test fun choiceKept() {
        val c = FeedChoice(hand = false, times = 3, bags = 24.0, bagsDay = 15, split = listOf(0.3, 0.3, 0.4), splitDay = 15)
        assertEquals(c, com.example.flock.network.ViewPrefs.decodeFeedChoice(com.example.flock.network.ViewPrefs.encodeFeedChoice(c)))
        assertNull(com.example.flock.network.ViewPrefs.decodeFeedChoice("0|2|0|-|-|-1").split)
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun theSplit() {
        val d = today(null, FeedChoice(hand = false, times = 2, bags = 24.0, bagsDay = 15, split = listOf(0.42, 0.58), splitDay = 15)); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(5.0, d.plannedFeedings), nowH = 5.0, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}, onFeedEmpty = { _, _, _ -> }, onSplit = {}) } } }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("feed_split_bar", useUnmergedTree = true).assertExists()
        // v121: the bags are drawn in the bar; under it each part's pans
        for (j in 0..1) rule.onNodeWithTag("feed_split_pans_$j", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feed_split_range", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v118_split.png")
    }
}
