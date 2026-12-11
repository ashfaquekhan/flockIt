package com.example.flock

import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockEntity
import com.example.flock.ui.screens.OutputData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pan on/off plan for the farm's layout: 4 feeder lines × 60 pans, 3 bags fill one line (so one bag
 * fills 20 pans), full house open.
 */
class FeedPlanTest {
    private val farm = FarmEntity(spreadsheetId = "t", feedBagKg = 50.0, feederLines = 4, pansPerFeederLine = 60, feederLineBags = 3,
        usableLengthFt = 299.0, usableWidthFt = 39.0, drinkerLines = 5)
    private val flock = FlockEntity(spreadsheetId = "t", flockId = "f", name = "F", startDate = "2026-09-19", birdsPlaced = 15700, receptionMort = 40)

    /** The example shed: 112 feed pans + 2 sensor pans a line, 2.5 ft apart, lines 9.75 ft apart, 3.3 bags fill a line. */
    private val shed = farm.copy(pansPerFeederLine = 112, sensorPansPerLine = 2, lineFillBags = 3.3, feederLineBags = 3, panSpacingFt = 2.5, feederLineGapFt = 9.75)

    /**
     * v93: the day's bags come from the feed decision: [bags] is yesterday's pour, and the farm's feed trim (−30 %) puts the
     * need below it, so with no feeding check to cut on the plan holds the pour — the pans are then laid out for [bags].
     */
    private fun plan(day: Int, bags: Double, bw: Double, live: Int, f: FarmEntity = farm, trim: Double = -30.0): OutputData {
        val e = DailyDataEntity(spreadsheetId = "t", flockId = "f", dayNumber = day, date = "2026-09-30", liveBirds = live,
            avgWeight = bw, sampleEntered = true, weightAge = day.toDouble(), totalFeedKg = bags * 50.0, feedPerBird = bags * 50_000.0 / live,
            feedBagsUsed = bags, occupiedFt2 = 299.0 * 39.0, lightHours = 18.0, tempIdeal = 28.0, rhIdeal = 60.0)
        return OutputData(flock, f.copy(feedTrimPct = trim), e, listOf(e), emptyList(), null, emptyList(), false)
    }

    @Test fun day11FifteenBagsFarmPlan() {
        // the farm's own day 11: 15.27 bags needed (v76: as they are, not rounded up), the feedings share them
        val d = plan(11, 15.27, 360.0, 15300)
        // v81: a pan holds its share of the line less the tube (the tube worked out from the length when not entered)
        assertEquals(d.pansPerLine / (d.bagsFullLine - d.bagsTubeLine), d.pansPerBag, 1e-9)
        assertEquals(15.27, d.planBags, 1e-9)
        assertEquals(d.planBags, d.bagsPerFeeding * d.feedings, 1e-9)
        assertEquals(d.bagsPerFeeding / d.feederLines, d.bagsPerLinePerFeeding, 1e-9)
        // v95: this shed's lines would crowd the pans on these bags (2 × fills too few): by hand, on more pans
        assertTrue(d.manualFeeding || d.pansOpenPerLine <= d.pansFilledPerLine * 1.03 + 1e-9)
        assertTrue(d.feedPattern.travelM <= d.walkMaxM)
        assertTrue(d.birdsPerPan <= d.birdsPerPanMax * 1.05)
        println("day 11: ${d.planBags} bags = ${d.feedings} x ${d.bagsPerFeeding} (${d.bagsPerLinePerFeeding}/line), ${d.feedPattern.label}, ${d.pansOpenPerLine}/line")
    }

    @Test fun day20TwentyFiveBags() {
        val d = plan(20, 25.0, 900.0, 15200)
        assertTrue(d.planBags >= 25.0 && d.planBags <= 28.0)
        assertTrue(d.feedings >= 2)
        assertTrue(d.feedPattern.travelM <= d.walkMaxM && d.birdsPerPan <= d.birdsPerPanMax)
        println("day 20: ${d.planBags} bags = ${d.feedings} x ${d.bagsPerFeeding}, ${d.feedPattern.label}, ${d.pansOpenPerLine}/line")
    }

    @Test fun bigBirdsAllPansOn() {
        val d = plan(32, 44.0, 2100.0, 15000)
        assertEquals(d.needBags, d.planBags, 1e-9)
        assertTrue(d.planBags in 44.0..45.0)
        assertEquals(2, d.feedings)
        assertEquals("All on", d.feedPattern.label)
        assertTrue(d.hopperBagsPerFeeding > 0)   // 22 bags a feeding, lines hold 12: the rest waits in the hopper
    }

    @Test fun exampleShedSixteenBags() {
        // 16 bags, 4 lines; v82: 3 feedings (what day 11 wants) of 5.33 → 1.33 bags a line, the most safe pans that reaches
        val d = plan(11, 16.0, 360.0, 15300, shed, trim = -20.0)   // the trim moves the age's limits too: −30 % would cap 16 bags
        assertEquals(16.0, d.dayBags, 1e-9)
        assertEquals(285.0, d.lineLenFt, 1e-9)               // (112 + 2) × 2.5 ft
        assertEquals(2, d.feedings)   // v83: the plan's pick opens the most pans
        assertEquals(16.0 / 2, d.bagsPerFeeding, 1e-9)
        // v81: the tubes stay full, so the bags a line go to the pans (each holds its share of the line less the tube)
        assertEquals(2.0 * d.pansPerBag, d.pansFilledPerLine, 1e-9)
        assertTrue(d.pansOpenPerLine <= d.pansFilledPerLine * 1.03 + 1e-9)
        assertTrue(d.chosen.fillPct >= 97.0)
        assertTrue(d.feedPattern.travelM <= d.walkMaxM)
        assertEquals(15300.0 / (4 * d.pansOpenPerLine), d.birdsPerPan, 1e-9)
        if (d.feedPattern.off > 0) assertEquals(9.75 * (d.feedPattern.on + d.feedPattern.off) * 2.5 / d.feedPattern.on, d.feedPattern.cellFt2, 1e-9)
        assertEquals(d.feedPattern.cellFt2 * 15300 / (299.0 * 39.0), d.feedPattern.cellBirds, 1e-9)
        val three = d.feedOptions.first { it.feedings == 3 }
        assertTrue(three.safe)
        assertTrue(three.pattern.openPerLine <= three.canFill * 1.03 + 1e-9)
        println("shed: ${d.dayBags} bags = ${d.feedings} x ${d.bagsPerFeeding}, ${d.feedPattern.label}, ${d.pansOpenPerLine}/112, " +
            "${"%.1f".format(d.birdsPerPan)} birds, ${"%.1f".format(d.feedPattern.cellFt2)} ft2 ${"%.1f".format(d.feedPattern.cellBirds)} cell birds, ${"%.2f".format(d.feedPattern.travelM)} m; 3x: ${three.pattern.label} ${three.pattern.openPerLine}")
    }

    /** v76: one number for the day's bags — the bags needed, inside what birds of the age eat — and the feedings share it. */
    @Test fun theDaysBagsAreTheBagsNeeded() {
        for (need in listOf(9.2, 12.0, 15.01, 18.28, 23.7, 31.5, 44.0)) {
            val d = plan(15, need, 600.0, 15200, shed)
            assertEquals(d.needBags, d.dayBags, 1e-9)
            assertTrue(d.dayBags >= d.ageFeedMinBags - 1e-9 && d.dayBags <= d.ageFeedMaxBags + 1e-9)
            d.feedOptions.forEach { o ->
                assertEquals(d.dayBags, o.bagsPerFeeding * o.feedings, 1e-9)
                if (o.safe) assertTrue("series filled to the end of the line", o.pattern.openPerLine <= o.canFill * 1.03 + 1e-9)
            }
        }
    }
}
