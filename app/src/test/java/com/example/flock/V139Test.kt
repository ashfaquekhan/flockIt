package com.example.flock

import com.example.flock.data.*
import com.example.flock.domain.HouseDay
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.screens.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v139: the pans on the 2 x / 3 x / 4 x options and the star rest on the star split; no first feeding before 04:00 on a missing evening loading. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V139Test {
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val house = (0..23).map { h -> val c = 26.0 + 3.0 * kotlin.math.sin((h - 9) / 24.0 * 6.28); HouseDay.Hour(h, c, 55.0, 22.0, h < 10, 26.5, c, 55.0, 26.5) }
    /** yesterday's [feedings] and [empties] as the sheet keeps them; the days before it are full */
    private fun at(day: Int, feedings: String, empties: String, c: FeedChoice = FeedChoice()): OutputData {
        val rows = (0..day).map { d -> val date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()); val full = d in 12 until day - 1
            DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = date.toString(),
                updatedAt = date.plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + if (d == day - 1) 2 * 3_600_000L else -60_000L,   // yesterday saved at 02:00: an Empty after the save is not used
                mortality = if (d in 1..day) 15 else 0, feedBagsUsed = if (d in 1..day) 2.0 + d * 1.35 else 0.0, feedUsedType = "B1",
                w1 = if (d in 1..day) PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (d in 1..day) 50 else null,
                feedLoadedAt = if (d == day - 1) feedings.substringBefore("=") else if (full) "05:30" else "",
                feedings = if (d == day - 1) feedings else if (full) "05:30=${d * 0.5};16:00=${d * 0.8}" else "",
                pansEmptyAt = if (d == day - 1) empties else if (full) "11:30;16:00>03:30" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = house)
    }
    private val full = { d: Int -> "05:30=${d * 0.5};16:00=${d * 0.8}" }
    private fun key(o: OutputData.FeedOption) = listOf(o.feedings, o.manual, o.safe, o.pattern.openPerLine, o.bagsPerLine)

    @Test fun noFirstFeedingAtMidnightOnAMissingEvening() {
        // the one loading entered ran out at 15:50: nothing is known of the night
        assertEquals(4.0, at(20, "05:30=8", "15:50").firstH, 1e-6)
        // entered: 2 h after, before 04:00 too; run out before midnight, the day's own midnight at the earliest
        assertEquals(3.0, at(20, full(19), "11:30;16:00>01:00").firstH, 1e-6)
        assertTrue(at(20, full(19), "11:30;16:00>21:00").firstH < 4.0)
        // one loading, seen to last past midnight: that is the night's
        assertEquals(3.0, at(20, "16:00=20", "01:00", FeedChoice(times = 2)).firstH, 1e-6)
        // the farm's own hour is the farm's
        assertEquals(6.0, at(20, "05:30=8", "15:50", FeedChoice(times = 2, at = listOf(6.0, 16.0))).daySchedule(2).feeds.first(), 1e-6)
    }

    @Test fun theOptionsRestOnTheStarSplit() {
        var uneven = 0
        for (day in 8..24) for (empties in listOf("11:30;16:00>03:30", "11:30;16:00>01:00")) for (c in listOf(FeedChoice(), FeedChoice(times = 2, hand = false))) {
            val d = at(day, full(day - 1), empties, c); val why = "day $day $empties $c"
            assertEquals(why, d.feedOptionsFor(d.dayBags).map(::key), d.feedOptions.map(::key))
            assertEquals(why, key(d.feedOptions[d.pickedOption]), key(d.chosen)); assertEquals(why, d.chosen.pattern.openPerLine * d.feederLines, d.pansOpen)
            for (o in d.feedOptions) { val least = (0 until o.feedings).minOf { d.bagsOf(it, o.feedings) } / d.feederLines
                if (least < d.dayBags / o.feedings / d.feederLines - 0.2) uneven++
                assertTrue("$why ${o.feedings} x: ${o.bagsPerLine} a line, the smallest $least", o.bagsPerLine <= least + 0.13) } }
        assertTrue("no uneven split tried", uneven > 10)
    }

    @Test fun twoAskingAtOnceGetTheSame() {
        val want = at(17, full(16), "11:30;16:00>03:30").feedOptions.map(::key)
        val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
        try { repeat(20) { val d = at(17, full(16), "11:30;16:00>03:30"); val go = java.util.concurrent.CountDownLatch(1)
            val a = pool.submit<Any> { go.await(); d.daySchedule(2); d.suggestedShares(2); d.feedOptions.map(::key) }
            val b = pool.submit<Any> { go.await(); d.alerts; d.feedOptions.map(::key) }
            go.countDown(); val s = java.util.concurrent.TimeUnit.SECONDS
            assertEquals(want, a.get(60, s)); assertEquals(want, b.get(60, s)) } } finally { pool.shutdownNow() }
    }
}
