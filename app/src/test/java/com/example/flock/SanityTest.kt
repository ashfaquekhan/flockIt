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
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipe
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import kotlin.math.roundToInt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * v125 maths sanity: the main numbers worked out again here, by hand, against what the app shows; and a weighing at any hour (or
 * twice a day) giving the same FCR, gain, feed need and weight age as the same birds weighed at the feed's hour.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SanityTest {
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

    private val tz = farm.copy(timeZone = "Asia/Kolkata")
    private val placed = 16016 - 16
    private fun rows(n: Int, weighH: Double? = null, wG: Double? = null, loaded: String = "") = (0..n).map { d ->
        val last = d == n
        val gw = if (last && wG != null) wG else g.getOrNull(d)
        DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = gw?.let { it * 50 }, n1 = gw?.let { 50 }, feedLoadedAt = if (last) loaded else "",
            weighedAt = if (last && weighH != null) d0.plusDays(d.toLong()).atStartOfDay(zone).plusMinutes((weighH * 60).roundToInt().toLong()).toInstant().toEpochMilli() else 0L,
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli())
    }
    private fun calc(r: List<DailyDataEntity>) = FlockCalc.compute(flock, tz, ConfigEntity(spreadsheetId = "S"), r, mapOf("B1" to 60.0))
    private fun data(r: List<DailyDataEntity>, c: FeedChoice = FeedChoice()): OutputData { val x = calc(r)
        return OutputData(flock, tz, x.last(), x, emptyList(), null, emptyList(), true, false, c, houseDay = house) }

    @Test fun birdsAndFeedByHand() {
        val r = calc(rows(15)).last()
        val dead15 = dead.sum()
        assertEquals(placed - dead15, r.liveBirds)
        assertEquals(dead15 * 100.0 / placed, r.cumMortPct!!, 1e-6)
        // FCR: all the feed entered to day 15 (row N = day N−1's) over the meat in the house, weighed at 08:00 (no time)
        val feedKg = bags.drop(1).sum() * 60.0
        assertEquals(feedKg / (r.liveBirds * g[15]!! / 1000.0), r.fcr!!, 1e-6)
        val d = data(rows(15))
        // feed a bird yesterday: day 14's feed (entered on row 15) over the birds that ate it
        assertEquals(bags[15] * 60 * 1000.0 / d.rows.first { it.dayNumber == 14 }.liveBirds, d.usedPerBirdY!!, 1.0)
        println("SANITY live ${r.liveBirds} mort% ${r.cumMortPct} fcr ${r.fcr} cfcr ${r.cFcr} feed/bird y ${d.usedPerBirdY}")
    }

    @Test fun aWeighingAtAnyHourIsTheSame() {
        val w8 = g[15]!!
        val base = data(rows(15, 8.0, w8)); val b = base.e
        for (h in listOf(5.0, 12.0, 18.0, 22.5)) {
            // the same birds weighed h − 8 hours from 08:00 weigh what the curve grows them to
            val wh = FlockCalc.grow(w8, (h - 8.0) / 24.0, flock.breed)
            val d = data(rows(15, h, wh)); val e = d.e
            assertEquals("fcr at $h", b.fcr!!, e.fcr!!, 2e-3)
            assertEquals("age at $h", b.weightAge, e.weightAge, 2e-3)
            assertEquals("gain at $h", base.gainMeasured!!, d.gainMeasured!!, 0.6)
            assertEquals("need at $h", base.feedPlan.weight.g, d.feedPlan.weight.g, 1.0)
            assertEquals("shown at $h", wh, e.avgWeight!!, 1e-6)   // the weight shown is the one weighed
            println("SANITY weighed $h: ${"%.1f".format(wh)} g fcr ${e.fcr} gain ${d.gainMeasured} need-weight ${d.feedPlan.weight.g}")
        }
        // the hour is the day's first feeding when it is entered: weighed at 05:00 before a 07:00 feeding
        val at7 = data(rows(15, 7.0, w8, "07:00")).e
        val at5 = data(rows(15, 5.0, FlockCalc.grow(w8, -2.0 / 24, flock.breed), "07:00")).e
        assertEquals(at7.fcr!!, at5.fcr!!, 2e-3)
    }

    @Test fun everyWeighingIsKept() {
        val r0 = rows(15, 8.0, 650.0).last()
        val t = { h: Int -> d0.plusDays(15).atTime(h, 0).atZone(zone).toInstant().toEpochMilli() }
        val first = r0.copy(w1 = 650.0 * 50, n1 = 50, weighedAt = t(8))
        // weighed again at 18:00: only the weight changed, the 50 birds did not — the log still holds the whole weighing
        val second = first.copy(w1 = 700.0 * 50, weighedAt = t(18))
        val blank = r0.copy(w1 = null, n1 = null, weighedAt = 0L)
        val ev = com.example.flock.graph.FlockEvents.fromSave(blank, first, com.example.flock.sync.SheetSchema.changedColumns(blank, first), "a", t(8)) +
            com.example.flock.graph.FlockEvents.fromSave(first, second, com.example.flock.sync.SheetSchema.changedColumns(first, second), "a", t(18))
        val w = com.example.flock.graph.FlockEvents.weighings(ev, 15)
        assertEquals(2, w.size)
        assertEquals(650.0, w[0].avgG, 1e-9); assertEquals(50, w[0].birds); assertEquals(t(8), w[0].at)
        assertEquals(700.0, w[1].avgG, 1e-9); assertEquals(50, w[1].birds); assertEquals(t(18), w[1].at)
    }

    @Test fun splitLadderAndWeeksAddUp() {
        val d = data(rows(15), FeedChoice(hand = false, times = 2))
        val o = d.feedOptions[d.pickedOption]; val n = o.feedings
        assertEquals(1.0, d.sharesFor(n).sum(), 1e-9)
        assertEquals(d.dayBags, (0 until n).sumOf { d.bagsOf(it, n) }, 1e-6)
        d.ladder?.forEach { h -> assertEquals(d.dayBags / 24 * h.factor, h.bags, 1e-9) }
        val wk = d.weekSum(2)
        // week 2 = age 7 → 14 days (the breed tables' ages: a bird weighed on day 14 has eaten days 0–13): the weights of rows 7 and 14
        // and the feed between them, entered on rows 8–14 (row N = day N−1's feed)
        assertEquals((8..14).sumOf { bags[it] }, wk.bags!!, 1e-6)
        assertEquals((8..14).sumOf { dead[it] }, wk.deaths)
        // units on screen
        assertEquals(3.28084, com.example.flock.ui.U.ft(1.0), 1e-9)
        assertEquals(0.588578, com.example.flock.ui.U.CFM_PER_M3H, 1e-6)   // 1 m³/h in cfm
        assertEquals(196.85, com.example.flock.ui.U.FPM_PER_MS, 0.01)      // 1 m/s in ft/min
    }
}
