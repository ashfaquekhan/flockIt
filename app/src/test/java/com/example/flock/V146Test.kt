package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.flock.data.*
import com.example.flock.domain.*
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.graph.*
import com.example.flock.notify.*
import com.example.flock.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v146: the birds' heat decides the break (from day 21, 2+ hot hours, sized by age), the fans count as heat, the ★ allows half a bag. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V146Test {
    private val zone = java.time.ZoneId.of("Asia/Kolkata")
    private val start = java.time.LocalDate.parse("2026-11-30")
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    /** warm 11–16 as usual; [off]: today's house above that */
    private fun usualAt(h: Int, peak: Double = 5.0) = 24.0 + peak * kotlin.math.exp(-((h - 13.5) * (h - 13.5)) / 8)
    private fun house(off: Double = 0.0, rhOff: Double = 0.0, peak: Double = 5.0) = (0..23).map { h -> val u = usualAt(h, peak); HouseDay.Hour(h, u + off, 60.0 + rhOff, 22.0, true, 24.5, u, 60.0, 24.5) }
    private fun rowsTo(day: Int, loaded: String, feedings: String, empties: String) = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), (0..day).map { d -> val date = start.plusDays(d.toLong())
        DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = date.toString(), updatedAt = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + (if (d == day) -60_000L else 6 * 3_600_000L),
            mortality = if (d in 1..day) 15 else 0, feedBagsUsed = if (d in 1..day) 2.0 + d * 1.35 else 0.0, feedUsedType = "B1",
            w1 = if (d in 1..day) PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (d in 1..day) 50 else null,
            feedLoadedAt = if (d == day) loaded else if (d >= 12) "05:30" else "", feedings = if (d == day) feedings else if (d >= 12) "05:30=${d * 0.5};16:00=${d * 0.8}" else "",
            pansEmptyAt = if (d == day) empties else if (d >= 12) "11:30;16:00>03:30" else "") }, mapOf("B1" to 60.0))
    private fun at(day: Int = 22, loaded: String = "", feedings: String = "", empties: String = "", h: List<HouseDay.Hour> = house(), ev: List<FlockEventEntity> = emptyList(), times: Int? = null): OutputData {
        val r = rowsTo(day, loaded, feedings, empties); return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, feedChoice = FeedChoice(times = times), houseDay = h, events = ev) }

    private fun flat(fans: (Int) -> Double?) = (0..23).map { h -> HouseDay.Hour(h, 25.0, 60.0, 22.0, true, 25.0, 25.0, 60.0, 25.0, fanShare = fans(h), usualFanShare = fans(h)) }
    @Test fun breakFromDay21SizedByAge() {
        assertNull("too young", at(day = 19).heatBreak)
        for ((day, n) in listOf(21 to 5.0, 30 to 6.0, 36 to 8.0)) { val d = at(day = day); val b = d.heatBreak!!
            assertEquals("day $day", n, b.to - b.from, 1e-6)
            // the pans empty by the peak less max(3 h, N − 2 h), filled about 2 h after it
            assertEquals("day $day", b.top - kotlin.math.max(3.0, n - 2), b.from, 1e-6); assertTrue(d.noFeed == b) }
    }
    @Test fun fansAtFullAreHeat() {
        // the controller holds the house at its set all day: the hours its fans all run are the birds' heat
        val f = at(day = 25, h = flat { if (it in 11..15) 1.0 else 0.2 }); assertEquals((11..15).toSet(), f.hotHours); assertNotNull(f.heatBreak)
        val calm = at(day = 25, h = flat { 0.2 }); assertTrue(calm.hotHours.isEmpty()); assertNull(calm.heatBreak)
        // the tunnel's air on grown birds: 2 °C off the house when the fans run hard
        assertEquals(0.0, HouseDay.airCreditC(19, 1.0), 0.0); assertEquals(1.0, HouseDay.airCreditC(25, 0.8), 0.0); assertEquals(2.0, HouseDay.airCreditC(30, 0.8), 0.0)
        assertEquals(0.0, HouseDay.airCreditC(30, 0.2), 0.0)
    }
    @Test fun starAllowsHalfABag() {
        // 21 Dec, day 21: 32 bags, 4 lines × 112 pans at 3.5 bags a line: 16 | 16 is 0.01 short of every pan and still the ★
        val r = rowsTo(21, "", "", "")
        val d = OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, feedChoice = FeedChoice(bags = 32.0, bagsDay = 21), houseDay = flat { 0.2 })
        assertEquals(32.0, d.dayBags, 1e-6)
        assertEquals(2, d.feedOptions[d.recommendedOption].feedings)
        // a whole bag short is not enough
        val few = OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, feedChoice = FeedChoice(bags = 29.0, bagsDay = 21), houseDay = flat { 0.2 })
        assertEquals(1, few.feedOptions[few.recommendedOption].feedings)
    }
    @Test fun fanShare() {
        val r = com.example.flock.data.SensorReadingEntity("S", 1L, "ok", fans = "4 5")
        assertEquals(0.2, com.example.flock.ui.screens.fanShareOf(r, 10)!!, 1e-9)
        assertEquals(0.0, com.example.flock.ui.screens.fanShareOf(r.copy(fans = "-"), 10)!!, 1e-9)
        assertNull(com.example.flock.ui.screens.fanShareOf(r.copy(fans = ""), 10))
    }
}
