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

/** v99: the feeding pins and the pans-empty warning; the company chart read by its own day. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V99Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.0, feedBagKg = 60.0,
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

    @Test fun theCompanyChartStartsOnTheArrivalDay() {
        // the running batch, day 12: 75 g a bird, 19.8 bags (v104; v99 to v103 showed 66 g, 17.4)
        val d = at(12)
        assertEquals(75.0, d.comPerBird!!, 0.0); assertEquals(19.8, d.comBags!!, 0.05)
        assertEquals(66.0, d.comPerBirdY!!, 0.0)
        // a day's company feed is the same number seen from the next day
        for (n in 1..11) assertEquals("day $n", at(n).comPerBird!!, at(n + 1).comPerBirdY!!, 0.0)
        // the predicted bags do not rest on the chart
        assertTrue(d.needBags > 0)
    }

    @Test fun emptyHoursBeforeEachFeeding() {
        fun e(vararg t: Double, pour: Double = 1.05) = DaySchedule.emptyHours(t.toList(), 5.0, 18.0, pour)
        assertTrue("the plan's own times ${e(5.25, 14.25)}", e(5.25, 14.25).all { it <= 0.5 })
        assertTrue("three ${e(5.25, 10.5, 17.75)}", e(5.25, 10.5, 17.75).all { it <= 0.5 })
        // the times shown before v98: empty for hours before the second, then plenty left at night
        val old = e(5.25, 20.5); assertTrue("$old", old[1] > 3.0); assertEquals(0.0, old[2], 0.0)
        // later is never less empty
        var last = 0.0; for (q in 0..24) { val g = e(5.25, 14.25 + q / 4.0)[1]; assertTrue(g >= last); last = g }
        // half the feed: empty after both
        assertTrue(e(5.25, 14.25, pour = 0.5).sum() > 7)
    }

    @Test fun ownTimesAreKept() {
        val own = FeedChoice(times = 2, at = listOf(6.0, 13.5))
        val d = at(11, c = own)
        assertEquals(listOf("06:00", "13:30"), d.modelFeedTimes(2)); assertEquals(listOf("06:00", "18:00"), d.daySchedule(2, own = false).feeds.map { String.format("%02d:%02d", it.toInt(), (it % 1 * 60).toInt()) })
        // another number of feedings: the plan's times, and the pins go when it is picked
        assertEquals(3, d.modelFeedTimes(3).size); assertNull(d.choiceOf(1).at); assertEquals(own.at, d.choiceOf(0).at)
        assertEquals(own, ViewPrefs.decodeFeedChoice(ViewPrefs.encodeFeedChoice(own)))
        assertNull(ViewPrefs.decodeFeedChoice("1|3|1|-").at)   // kept before v99
        // the feeding check counts to the farm's own second feeding
        assertEquals(1.0, FeedDecision.gapH(Check.of("06:00", "12:30")!!.copy(nextMin = 13 * 60 + 30), 2, 12)!!, 1e-9)
    }

    @Config(qualifiers = "w360dp-h1100dp-xhdpi") @Test fun thePinSlides() {
        val d = at(11); var set: List<Double>? = null; var shown by androidx.compose.runtime.mutableStateOf(d)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(shown, shown.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBags = {}, onTimes = { set = it; shown = at(11, c = FeedChoice(at = it)) })
        } } }
        rule.mainClock.advanceTimeBy(500)
        // v100: the recommended plan's pans, the whole house, on its chip and under the drawing
        val pans = d.pickedOption.let { d.feedOptions[it].pattern.openPerLine } * d.feederLines
        assertTrue(pans > 0); rule.onNodeWithTag("pans_on", useUnmergedTree = true).assertTextEquals("$pans pans on")
        rule.onNodeWithText("★ $pans pans", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feed_gap_1", useUnmergedTree = true).assertDoesNotExist()
        // the second pin from 18:00 to 22:00 (the bar starts at 5)
        rule.onNodeWithTag("feed_pins", useUnmergedTree = true).performTouchInput { val x0 = 14f * density; val w = width - 2 * x0
            swipe(androidx.compose.ui.geometry.Offset(x0 + w * 13f / 24, 40f), androidx.compose.ui.geometry.Offset(x0 + w * 17f / 24, 40f), 600) }
        rule.mainClock.advanceTimeBy(500)
        assertEquals(6.0, set!![0], 0.0); assertEquals(22.0, set!![1], 0.26)
        // v115: said in words only past the age's limit
        assertTrue(shown.emptyHours(shown.daySchedule(2).feeds)[1] > d.emptyHours(d.daySchedule(2).feeds)[1] + 1)
        rule.onRoot().captureRoboImage("src/test/screenshots/v99_pin_late.png")
        rule.onNodeWithTag("feed_times_plan", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(500)
        assertNull(set)
        rule.onNodeWithTag("feed_gap_1", useUnmergedTree = true).assertDoesNotExist()
    }
}
