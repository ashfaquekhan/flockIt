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
import com.example.flock.data.feedingsWith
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

/** v109: a feeding due in the heat waits for the hours the house is at its target, inside the empty-pans limit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V109Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30",
        birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92)
    /** the batch to day [n]; past day 11: not entered yet (or [entered] bags, for the last day) */
    private fun at(n: Int, entered: Double? = null, c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = null): OutputData {
        val rows = (0..n).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d,
            date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(), mortality = dead.getOrElse(d) { 0 },
            feedBagsUsed = bags.getOrElse(d) { entered ?: 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 10 }, n1 = g.getOrNull(d)?.let { 10 }) }
        val r = FlockCalc.compute(flock, farm, com.example.flock.data.ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), false, false, c, houseDay = h)
    }

    private val zone = java.time.ZoneId.of("Asia/Kolkata"); private val day13 = java.time.LocalDate.parse("2026-12-13")
    /** the controller's hours of 10-13 December, as read on the 13th at 15:45 */
    private val house = HouseDay.of(javaClass.getResource("/house_hours_dec.csv")!!.readText().trim().lines().drop(1).map { l -> val p = l.split(",")
        HouseDay.Reading(java.time.LocalDate.parse(p[0]).atTime(p[1].toInt(), 30).atZone(zone).toEpochSecond(), p[2].toDouble(), p[3].toDouble(), null, p[4].toDouble()) }, day13, zone)!!

    private fun day(l: String = "", e: String = "", f: String = ""): OutputData { val d = at(13, 0.0)
        val r = d.e.copy(feedLoadedAt = l, pansEmptyAt = e, feedings = f, updatedAt = day13.atTime(23, 0).atZone(zone).toInstant().toEpochMilli())
        val rows = d.rows.map { when (it.dayNumber) { 13 -> r; 12 -> it.copy(feedLoadedAt = "08:30", pansEmptyAt = "15:50", feedings = "08:30=8;18:30=8", feedBagsUsed = 16.0); else -> it } }
        return OutputData(d.flock, d.farm, r, rows, emptyList(), null, emptyList(), true, false, FeedChoice(), houseDay = house) }

    /** the farm, 13 December: loaded 05:50, pans empty 15:10 with the house at 28.9 and its target 25.9: it said "Now" */
    @Test fun pansEmptyInTheHeatWaitForTheCool() {
        val d = day("05:50", "15:10", "05:50=10")
        assertEquals(listOf("05:50", "17:00"), d.modelFeedTimes(2)); assertFalse(15 in d.sweetHours); assertTrue(17 in d.sweetHours)
        assertEquals("the bags do not move", day("05:50", "", "05:50=10").dayBags, d.dayBags, 0.0)
        val gaps = d.emptyHours(d.daySchedule(2).feeds); println("PROBE " + gaps + d.tomorrowFirst(2, d.daySchedule(2).feeds, gaps.last()) + (2..4).map { n -> day().modelFeedTimes(n) } + day("05:50", "", "05:50=10").modelFeedTimes(2) +
            listOf("10:00", "11:30", "12:30", "13:30", "14:00", "14:40", "16:20", "17:30", "20:00").map { it to day("05:50", it, "05:50=10").modelFeedTimes(2)[1] })
        assertTrue(gaps[1] <= 2.0)
    }

    @Test fun neverPastTheLimitAndNeverIntoMoreHeat() {
        fun min(t: String) = t.split(":").let { it[0].toInt() * 60 + it[1].toInt() }
        // v118: the golden time stays whenever the pans run out; past the limit the pans' empty hours say so (red on the card)
        val golden = day("05:50", "", "05:50=10").modelFeedTimes(2)[1]
        for (m in 9 * 60..22 * 60 step 5) { val t = "%02d:%02d".format(m / 60, m % 60); val x = day("05:50", t, "05:50=10")
            assertEquals(t, golden, x.modelFeedTimes(2)[1])
            if (min(golden) - m > (x.maxGapH + 0.5) * 60) assertTrue(t, x.emptyHours(x.daySchedule(2).feeds)[1] > x.maxGapH) }
    }

    @Config(qualifiers = "w360dp-h800dp-xhdpi") @Test fun theCardSaysWhen() {
        val d = day("05:50", "15:10", "05:50=10"); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(15.75, d.plannedFeedings), nowH = 15.75, onBarricades = { _, _, _, _ -> }, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}) } } }
        rule.mainClock.advanceTimeBy(1500); rule.onRoot().captureRoboImage("src/test/screenshots/v109_wait_for_cool.png")
    }
}
