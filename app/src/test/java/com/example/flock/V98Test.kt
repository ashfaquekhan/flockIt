package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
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

/** v98: the day plan: when to feed, from the farm's own house (its readings of 8–11 Dec 2026, hourly means) and how the birds eat. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V98Test {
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

    private val zone = java.time.ZoneId.of("Asia/Kolkata")
    private val day0 = java.time.LocalDate.parse("2026-12-08")
    /** house °C, house % RH, outside °C, for 8, 9, 10 and 11 December */
    private val real = listOf(
        listOf(listOf(28.4, 28.5, 28.4, 28.4, 28.3, 28.3, 28.4, 28.2, 28.1, 28.0, 28.4, 27.3, 28.1, 28.7, 28.7, 28.6, 28.0, 26.9, 26.5, 26.6, 26.8, 27.2, 27.1, 26.8),
            listOf(64.4, 64.1, 63.8, 63.1, 63.8, 62.7, 62.7, 62.7, 69.8, 71.3, 67.7, 61.8, 58.1, 55.4, 51.9, 55.0, 62.5, 65.4, 65.7, 65.6, 62.9, 59.4, 59.2, 58.8),
            listOf(18.3, 17.7, 17.3, 16.9, 16.5, 16.5, 16.9, 18.6, 20.9, 23.0, 24.9, 26.4, 27.4, 27.9, 28.0, 27.4, 25.6, 22.6, 21.2, 20.7, 20.3, 19.5, 18.7, 17.9)),
        listOf(listOf(26.5, 26.4, 26.3, 26.0, 25.9, 25.4, 25.3, 25.8, 26.5, 26.4, 27.1, 27.4, 27.8, 28.2, 28.3, 28.0, 27.6, 27.1, 26.7, 26.8, 26.2, 26.1, 26.9, 26.9),
            listOf(59.6, 58.7, 58.4, 58.2, 57.4, 56.6, 55.6, 56.8, 60.7, 65.0, 65.0, 63.3, 60.0, 59.8, 60.4, 62.5, 67.8, 68.7, 67.6, 67.2, 67.0, 66.0, 64.8, 63.4),
            listOf(17.2, 16.4, 15.8, 15.1, 15.2, 15.5, 16.2, 18.8, 21.6, 23.5, 25.3, 26.9, 27.9, 28.3, 28.2, 27.4, 25.6, 23.4, 21.9, 21.0, 20.6, 20.1, 19.4, 18.8)),
        listOf(listOf(25.4, 27.2, 26.8, 27.0, 27.0, 26.9, 26.8, 26.5, 27.0, 26.9, 27.4, 27.7, 28.8, 29.3, 29.1, 28.7, 27.9, 27.3, 27.3, 27.2, 26.9, 26.0, 26.8, 27.0),
            listOf(64.0, 62.8, 61.4, 60.3, 59.7, 58.5, 57.9, 59.6, 64.0, 68.5, 67.5, 67.1, 64.0, 60.9, 60.4, 63.6, 71.4, 69.9, 68.0, 67.0, 65.5, 65.4, 64.5, 63.0),
            listOf(18.1, 17.5, 17.0, 16.6, 16.3, 16.3, 16.6, 19.0, 21.8, 24.4, 26.2, 27.5, 28.3, 28.6, 28.5, 27.7, 26.1, 24.0, 22.5, 21.3, 20.8, 20.4, 19.7, 19.0)),
        listOf(listOf(27.0, 26.8, 26.4, 27.0, 27.1, 26.8, 26.7, 27.1, 27.1, 27.2, 27.4, 28.1, 29.0, 29.5, 29.5, 29.0, 27.9, 27.2, 27.1, 27.0, 26.9, 26.5, 26.3, 26.8),
            listOf(62.0, 61.2, 62.3, 60.2, 59.7, 58.9, 60.0, 61.5, 64.7, 68.5, 69.6, 68.8, 67.2, 64.5, 64.8, 66.4, 70.3, 70.3, 68.5, 67.0, 65.7, 65.4, 65.6, 64.4),
            listOf(18.3, 17.7, 17.2, 16.8, 16.5, 16.5, 17.2, 19.3, 22.2, 24.5, 26.1, 27.3, 28.1, 28.6, 28.5, 28.1, 26.4, 24.4, 23.0, 22.1, 21.5, 20.8, 20.1, 19.5))
    )
    private fun readings(days: IntRange, lastHour: Int = 23) = days.flatMap { k -> (0..(if (k == days.last) lastHour else 23)).map { h ->
        HouseDay.Reading(day0.plusDays(k.toLong()).atStartOfDay(zone).toEpochSecond() + h * 3600 + 600, real[k][0][h], real[k][1][h], real[k][2][h]) } }

    @Test fun theHouseIsForeseenFromItsOwnDays() {
        val d11 = day0.plusDays(3); val fc = (0..23).associateWith { real[3][2][it] }
        // at midnight, from the 3 days before and the outside to come: the day's peak within 1 °C
        val night = HouseDay.of(readings(0..2), d11, zone, fc)!!
        assertTrue(night.none { it.measured })
        assertEquals(real[3][0].max(), night.maxOf { it.houseC }, 1.0)
        // at 09:59 the morning is measured and the rest expected
        val morning = HouseDay.of(readings(0..3, 9), d11, zone, fc)!!
        assertEquals((0..9).toList(), morning.filter { it.measured }.map { it.hour })
        assertEquals(real[3][0].max(), morning.maxOf { it.houseC }, 1.0)
        assertNull(HouseDay.of(emptyList(), d11, zone, fc))
        // older than 3 days is left out
        assertNull(HouseDay.of(readings(0..0), d11.plusDays(2), zone, fc))
    }

    @Test fun feedingsFollowTheBirdsNotTheClock() {
        // 2 feedings: half the day's feed is eaten by mid-light; they were at 05:15 and 20:30
        assertEquals(listOf("05:15", "14:15"), at(11).modelFeedTimes(2))
        val three = at(11).modelFeedTimes(3); assertEquals(3, three.size)
        println("3x $three 4x ${at(11).modelFeedTimes(4)}")
        // day 12 at 29.5 °C: no hour is closed to feeding; a 2 kg bird would pant in it
        val h = HouseDay.of(readings(0..3), day0.plusDays(3), zone)!!
        assertTrue(at(11, h = h).hotHours.isEmpty())
        val air = h.map { Triple(it.hour, it.houseC, it.rh) }
        assertTrue(HouseDay.hotHours(20, 2000.0, air).isEmpty())
        assertTrue(HouseDay.hotHours(30, 2000.0, air).contains(14))
        println("2 kg hot: " + HouseDay.hotHours(30, 2000.0, air) + " 1.2 kg: " + HouseDay.hotHours(24, 1200.0, air))
        // pans eaten on time (9 h for 2 feedings in 18 h of light) are not "empty early"
        assertEquals(0.5, FeedDecision.gapH(Check.of("05:15", "13:45"), 2, 12)!!, 1e-9)
        assertEquals(Kind.EXACT, FeedDecision.kindOf(Check.of("05:15", "13:45"), 2, 12))
    }

    @Config(qualifiers = "w360dp-h1100dp-xhdpi") @Test fun theDayPlanDrawn() {
        val h = HouseDay.of(readings(0..3, 9), day0.plusDays(3), zone)!!
        val d = at(11, h = h)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBags = {})
        } } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("day_plan", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v98_day_plan.png")
    }
}
