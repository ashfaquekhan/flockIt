package com.example.flock

import com.example.flock.data.DailyDataEntity
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedDecision.Check
import com.example.flock.domain.FeedDecision.Kind
import com.example.flock.domain.FeedReference
import com.example.flock.sync.SheetSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v93: the feeding check (loaded / empty), water, and the feed decision from the research. */
class V93Test {
    @Test fun referenceFollowsWeight() {
        // Ross 308 at 533 g (day 14) eats 67 g; Cobb at the same weight a little more (it is a day younger there)
        val r = FeedReference.at(533.0)
        assertEquals(67.0, r.rossG, 0.5)
        assertTrue(r.cobbG in 60.0..80.0)
        assertTrue(r.spread < 0.10)
        // heavier birds eat more
        assertTrue(FeedReference.at(1500.0).midG > FeedReference.at(800.0).midG)
        // cumulative at 2998 g (Ross day 42) is near the table's 4586 g
        assertTrue(FeedReference.cumMid(2998.0) in 4300.0..4800.0)
        assertEquals(214.0, FeedReference.rossWeight(7.0), 0.01)   // v95: Ross 308 AP, the engine's table
    }

    @Test fun checkTimes() {
        assertEquals(7 * 60 + 30, Check.minutes("07:30"))
        assertNull(Check.minutes("25:00"))
        assertNull(Check.of("", ""))
        assertEquals(4.5, Check.of("07:00", "11:30")!!.tookH!!, 1e-9)
        // empty after midnight
        assertEquals(3.0, Check.of("22:00", "01:00")!!.tookH!!, 1e-9)
        assertTrue(Check.of("07:00", "none")!!.stillFull)
        // v102: 3 feedings in 24 h → 8 h apart: eaten in 5.5 h leaves 2.5 h empty (lower bound); in 7 h, 1 h (exact)
        assertEquals(Kind.LOWER, FeedDecision.kindOf(Check.of("07:00", "12:30"), 3, 9))
        assertEquals(Kind.EXACT, FeedDecision.kindOf(Check.of("07:00", "14:00"), 3, 9))
        assertEquals(Kind.UPPER, FeedDecision.kindOf(Check.of("07:00", "none"), 3, 9))
    }

    @Test fun sheetClock() {
        assertEquals("07:30", SheetSchema.clock("7:30"))
        assertEquals("07:30", SheetSchema.clock("0.3125"))
        assertEquals("none", SheetSchema.clock("None"))
        assertEquals("", SheetSchema.clock(""))
        assertEquals("", SheetSchema.clock("abc"))
        // the three columns go to the sheet and come back
        val d = DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = 9, date = "2026-12-10",
            feedLoadedAt = "06:15", pansEmptyAt = "none", waterMeterL = 4200.0)
        val v = SheetSchema.dayValues(d)
        assertEquals("06:15", v["feedloadedat"]); assertEquals("none", v["pansemptyat"])
        val header = SheetSchema.DAILY_HEADERS
        val back = SheetSchema.day("S", SheetSchema.Row(SheetSchema.dayCells(d, header), SheetSchema.Header(header)))
        assertNotNull(back)
        assertEquals("06:15", back!!.feedLoadedAt); assertEquals("none", back.pansEmptyAt); assertEquals(4200.0, back.waterMeterL!!, 0.0)
    }

    @Test fun heatOnlyFromDay21() {
        val r = listOf(Triple(0L, 30.0, 60.0), Triple(1800L, 30.0, 60.0), Triple(3600L, 30.0, 60.0), Triple(5400L, 30.0, 60.0))
        val ex = FeedDecision.heatExcessC(r) { 26.0 }!!
        assertEquals(4.0, ex, 1e-9)
        assertEquals(1 - 0.014 * 4, FeedDecision.heatFactor(25, ex), 1e-9); assertEquals(1.0, FeedDecision.heatFactor(20, ex), 0.0)
        // v97: not confirmed on the farm: the bags stay on the weight and the curves, however hot (v106: the feed model does not take it at all)
        assertFalse(FeedDecision.HEAT_CONFIRMED)
    }

    @Test fun feedForWeightAndWater() {
        val r = FeedDecision.forWeight(FeedReference.cumMid(1000.0) * 1.12, 1000.0)!!
        assertEquals(1.12, r, 1e-9)
        assertEquals(2.0, FeedDecision.waterRatio(1200.0, 600.0)!!, 0.0)
        assertNull(FeedDecision.waterRatio(null, 600.0))
        assertTrue(FeedDecision.waterLow(1.5, listOf(2.0, 2.0, 2.1)))
        assertFalse(FeedDecision.waterLow(1.9, listOf(2.0, 2.0, 2.1)))
        assertFalse(FeedDecision.waterLow(1.0, listOf(2.0)))
    }
}
