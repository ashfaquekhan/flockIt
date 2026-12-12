package com.example.flock

import com.example.flock.data.ConfigEntity
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.FeedDecision
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v105: tomorrow's bags count the hours empty to the second feeding as it was poured, and the bags as they were loaded. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V105Test {
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, feederLines = 4, feederLineBags = 4, pansPerFeederLine = 112,
        sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0, timeZone = "Asia/Kolkata")
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.9)
    /** the morning of day 13, after a day 12 fed as [feedings]; [entered] its bags, when they are entered */
    private fun day13(feedings: String, entered: Double = 0.0, c: FeedChoice = FeedChoice()): OutputData {
        val rows = (0..13).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            feedBagsUsed = bags.getOrElse(d) { entered }, feedUsedType = "B1", w1 = g.getOrNull(d)?.let { it * 10 }, n1 = g.getOrNull(d)?.let { 10 },
            feedLoadedAt = if (d == 12) "08:30" else "", pansEmptyAt = if (d == 12) "15:50" else "", feedings = if (d == 12) feedings else "") }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), false, false, c)
    }
    private fun gap(d: OutputData) = FeedDecision.gapH(d.checkOf(d.byDay[12]), d.checkFeedings, 12)!!

    @Test fun theHoursEmptyEndAtTheRealSecondFeeding() {
        // 12 Dec: loaded 08:30, empty 15:50, fed again 18:30 = 2 h 40 m empty: 5 % more, not the 10 % of over 4 h (12 h apart: 4 h 40 m)
        val d = day13("08:30=8;18:30=8")
        assertEquals(18.5 - (15 + 50 / 60.0), gap(d), 1e-9)
        assertEquals(0.05, d.feedPlan.raise, 0.0); assertTrue(!d.feedPlan.alarm)
        // fed again at once: no raise; not entered: the plan's 12 h, or the farm's own time
        assertEquals(0.0, day13("08:30=8;16:30=8").feedPlan.raise, 0.0)
        assertEquals(12 - 7 - 20 / 60.0, gap(day13("08:30=8")), 1e-9)
        assertEquals(17.0 - (15 + 50 / 60.0), gap(day13("08:30=8", c = FeedChoice(times = 2, at = listOf(8.5, 17.0)))), 1e-9)
    }

    @Test fun yesterdaysPourIsWhatWasLoaded() {
        // 8 + 8 loaded: the rise (15 % a day at most) counts from 16 bags, the same before and after the morning's entry
        val d = day13("08:30=8;18:30=8"); val e = day13("08:30=8;18:30=8", 16.0)
        assertEquals(16.0 * 60, d.lastPourKg!!, 1e-9); assertEquals(d.lastPourKg!!, e.lastPourKg!!, 1e-9)
        assertEquals(16 * 1.15, d.needBags, 0.01); assertEquals(d.needBags, e.needBags, 0.01)
        // only one of the two loaded: not the day's bags, the day before's count
        assertEquals(14.0 * 60, day13("08:30=8").lastPourKg!!, 1e-9)
        assertNull(day13("").feedPlan.raise.takeIf { it > 0.10 })
    }
}
