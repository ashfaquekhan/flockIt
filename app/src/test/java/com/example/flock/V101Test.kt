package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.DaySchedule
import com.example.flock.domain.HouseDay
import com.example.flock.data.feedingsWithLoaded
import com.example.flock.data.loadedBags
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedDecision.Check
import com.example.flock.domain.FeedDecision.Kind
import com.example.flock.network.ViewPrefs
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.withBags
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

/** v101: the bags of the first feeding with its loaded and empty times, and their pins on the day plan. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V101Test {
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
    private fun at(n: Int, entered: Double? = null, c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = null): OutputData {
        val rows = (0..n).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d,
            date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(), mortality = dead.getOrElse(d) { 0 },
            feedBagsUsed = bags.getOrElse(d) { entered ?: 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 10 }, n1 = g.getOrNull(d)?.let { 10 }) }
        val r = FlockCalc.compute(flock, farm, com.example.flock.data.ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), false, false, c, houseDay = h)
    }

    private fun row(l: String = "", e: String = "", f: String = "") = DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = 11, date = "2026-12-11",
        feedLoadedAt = l, pansEmptyAt = e, feedings = f)

    @Test fun theBagsAreKeptWithTheLoadingTime() {
        with(row()) { assertEquals("05:20=8.5", feedingsWithLoaded("05:20", 8.5)); assertEquals("", feedingsWithLoaded("05:20", null)); assertNull(loadedBags()) }
        val r = row("05:20", f = "05:20=8.5;14:00=7"); assertEquals(8.5, r.loadedBags()!!, 0.0)
        assertEquals("the time corrected", "05:45=8.5;14:00=7", r.feedingsWithLoaded("05:45", null))
        assertEquals("the bags corrected", "05:20=9;14:00=7", r.feedingsWithLoaded("05:20", 9.0))
        assertEquals("cleared: the other feeding stays", "14:00=7", r.feedingsWithLoaded("", null))
        assertEquals("bags taken out", "14:00=7", r.feedingsWithLoaded("05:20", 0.0))
        assertNull(row("05:20", f = "14:00=7").loadedBags())
    }

    @Test fun theRestOfTheDayIsStillFed() {
        assertEquals(listOf(14.25 to 8.0), com.example.flock.ui.screens.restOfDay(listOf(5.5 to 8.0), listOf(5.25, 14.25), 16.0))
        assertEquals(listOf(10.0 to 5.0, 17.0 to 5.0), com.example.flock.ui.screens.restOfDay(listOf(5.5 to 6.0), listOf(5.25, 10.0, 17.0), 16.0))
        assertTrue(com.example.flock.ui.screens.restOfDay(listOf(5.5 to 16.0), listOf(5.25, 14.25), 16.0).isEmpty())
        assertTrue(com.example.flock.ui.screens.restOfDay(listOf(5.5 to 8.0, 14.0 to 8.0), listOf(5.25, 14.25), 18.0).isEmpty())
    }

    @Test fun theEmptyTimeSeenCounts() {
        fun s(e: Double?, full: Boolean = false, second: Double = 14.25) = DaySchedule.emptyHours(listOf(5.25, second), 5.0, 18.0, 1.05, null, e, full)
        assertEquals(4.25, s(10.0)[1], 0.0); assertEquals(0.0, s(20.0)[1], 0.0); assertEquals(3.0, s(20.0)[2], 0.0)
        // not empty at a late second feeding, where the plan expects hours empty
        assertTrue(s(null, second = 19.0)[1] > 3); assertEquals(0.0, s(null, true, 19.0)[1], 0.0)
        assertEquals("after midnight, in the dark", listOf(0.0, 0.0, 0.0), s(1.0))
        // fed the moment they were empty: the rest runs out before the dark
        assertTrue("${s(10.0, second = 10.25)}", s(10.0, second = 10.25)[2] >= 1.5)
    }

    private fun loaded(l: String, e: String = "", f: String = "", c: FeedChoice = FeedChoice()): OutputData { val d = at(11)
        val r = d.e.copy(feedLoadedAt = l, pansEmptyAt = e, feedings = f)
        return OutputData(d.flock, d.farm, r, d.rows.map { if (it.dayNumber == 11) r else it }, emptyList(), null, emptyList(), false, false, c) }

    @Test fun theDayFollowsTheLoading() {
        assertEquals(listOf("05:15", "14:15"), at(11).modelFeedTimes(2))
        // loaded two hours late: the next one moves later, never into the dark
        val late = loaded("07:15"); println("PROBE late " + late.modelFeedTimes(2) + late.modelFeedTimes(3) + late.modelFeedTimes(4))
        assertEquals("07:15", late.modelFeedTimes(2)[0]); assertTrue(late.daySchedule(2).feeds[1] in 14.5..16.5)
        for (l in listOf("04:30", "05:15", "07:15", "12:00", "18:00", "21:30")) for (n in 2..4) { val f = loaded(l).daySchedule(n).feeds
            assertEquals(n, f.size); val s = f.map { DaySchedule.sinceOn(it, 5.0, 18.0) }
            assertTrue("$l $n $s", s.zipWithNext().all { (a, b) -> b >= a + 0.75 }) }
        // loaded before the lights: still the first, no gap at lights on
        val early = loaded("04:30"); assertEquals("04:30", early.modelFeedTimes(2)[0]); assertEquals(0.0, early.emptyHours(early.daySchedule(2).feeds)[0], 0.0)
        // more poured first: less is left, and it lasts longer
        val ten = loaded("05:15", f = "05:15=10"); val six = loaded("05:15", f = "05:15=6")
        assertEquals(ten.dayBags - 10, ten.bagsOf(1, 2), 1e-9); assertEquals(10.0, ten.bagsOf(0, 2), 0.0)
        assertEquals((six.dayBags - 6) / 2, six.bagsOf(2, 3), 1e-9)
        assertTrue(ten.daySchedule(2).feeds[1] > six.daySchedule(2).feeds[1] + 2)
        assertEquals("the day's bags do not move", at(11).dayBags, ten.dayBags, 1e-9)
        // the hunger follows the real pours
        assertEquals(listOf(10 * 60.0, (ten.dayBags - 10) * 60), ten.plannedFeedings.takeLast(2).map { it.kg })
        // seen empty: due then
        assertEquals("10:15", loaded("05:15", "10:10").modelFeedTimes(2)[1])
        // the farm's own second time stays
        assertEquals(listOf("07:15", "16:00"), loaded("07:15", c = FeedChoice(times = 2, at = listOf(5.5, 16.0))).modelFeedTimes(2))
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun bagsAskedAndPinsDrawn() {
        var d by androidx.compose.runtime.mutableStateOf(at(11)); var saved: Triple<String?, String?, Double?>? = null
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBags = {}, onTimes = {}, onFeedCheck = { l, e, b -> saved = Triple(l, e, b) })
        } } }
        fun tap(tag: String) { rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(600) }
        rule.mainClock.advanceTimeBy(500)
        // saved untouched: no bags are made up
        tap("feedcheck_loaded"); tap("feedcheck_save"); assertNull(saved!!.third); assertTrue(saved!!.first!!.contains(":"))
        // + starts at the plan's number (8.0), then half bags
        tap("feedcheck_loaded"); tap("feedcheck_bags_more"); tap("feedcheck_bags_more")
        rule.onAllNodes(androidx.compose.ui.test.isRoot()).let { it[it.fetchSemanticsNodes().size - 1] }.captureRoboImage("src/test/screenshots/v101_loaded_dialog.png")
        tap("feedcheck_save"); assertEquals(8.5, saved!!.third!!, 0.0)
        // Empty before Loaded: no loading to put bags on
        tap("feedcheck_empty"); rule.onNodeWithTag("feedcheck_bags_field", useUnmergedTree = true).assertDoesNotExist(); tap("feedcheck_not_empty"); assertEquals("none", saved!!.second)
        // entered: on the buttons and on the day plan
        d = OutputData(d.flock, d.farm, d.e.copy(feedLoadedAt = "05:40", pansEmptyAt = "10:10", feedings = "05:40=8.5"), d.rows.map { if (it.dayNumber == 11) it.copy(feedLoadedAt = "05:40", pansEmptyAt = "10:10", feedings = "05:40=8.5") else it }, emptyList(), null, emptyList(), false, false, FeedChoice())
        rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("feedcheck_bags", useUnmergedTree = true).assertTextEquals("8.5 bags")
        rule.onNodeWithTag("feedcheck_took", useUnmergedTree = true).assertTextEquals("4:30 h")
        // the next feeding follows: due when the pans were seen empty, with the bags that are left
        assertEquals(listOf("05:40", "10:15"), d.modelFeedTimes(2))
        rule.onNodeWithTag("feed_gap_1", useUnmergedTree = true).assertExists()   // eaten again before the dark
        tap("feedcheck_empty"); rule.onNodeWithTag("feedcheck_bags_field", useUnmergedTree = true).assertExists(); tap("feedcheck_save"); assertEquals(8.5, saved!!.third!!, 0.0)
        rule.onRoot().captureRoboImage("src/test/screenshots/v101_pins.png")
    }
}
