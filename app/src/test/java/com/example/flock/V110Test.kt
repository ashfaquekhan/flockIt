package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertTextContains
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v110: the feedings' times and bags from how fast the flock clears its pans, its gaps placed in the heat and within the age's limit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V110Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11, 5)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0, 16.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92, 467.4)
    private val zone = java.time.ZoneId.of("Asia/Kolkata"); private val d0 = java.time.LocalDate.parse("2026-11-30")
    private val house = HouseDay.of(javaClass.getResource("/house_hours_dec.csv")!!.readText().trim().lines().drop(1).map { l -> val p = l.split(",")
        HouseDay.Reading(java.time.LocalDate.parse(p[0]).atTime(p[1].toInt(), 30).atZone(zone).toEpochSecond(), p[2].toDouble(), p[3].toDouble(), null, p[4].toDouble()) }, d0.plusDays(13), zone)!!

    /** day [n]: loaded, empty, feedings by day */
    private fun at(n: Int, fed: Map<Int, Triple<String, String, String>> = emptyMap(), c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = house): OutputData {
        val rows = (0..n).map { d -> val f = fed[d]; DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 50 }, n1 = g.getOrNull(d)?.let { 50 }, feedLoadedAt = f?.first ?: "", pansEmptyAt = f?.second ?: "", feedings = f?.third ?: "",
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = h)
    }
    private val d12 = 12 to Triple("08:30", "15:50", "08:30=8;18:30=8")
    private val d13 = 13 to Triple("05:50", "15:10", "05:50=10;17:00=8")
    private fun h(t: String) = t.split(":").let { it[0].toInt() + it[1].toInt() / 60.0 }

    @Test fun gapsByAge() {
        assertEquals(listOf(0.0, 0.0, 2.0, 4.0, 4.0, 4.0, 4.0), listOf(1, 7, 9, 10, 13, 20, 25).map { FeedSplit.maxGapH(it, false) }); assertEquals(5.0, FeedSplit.maxGapH(21, true), 0.0); assertEquals(6.0, FeedSplit.maxGapH(28, true), 0.0); assertEquals(8.0, FeedSplit.maxGapH(35, true), 0.0)
        assertEquals(4.0, FeedSplit.maxGapH(20, true), 0.0)
        for (d in 14..40) assertTrue("a planned gap is not hunger", FeedDecision.lowerGapH(d) >= FeedSplit.maxGapH(d, true))
    }

    @Test fun theSplitAddsUpAndFillsTheHours() {
        val r = { _: Double -> 1.08 }; val w = FeedSplit.Warm(11.0, 17.0)
        val t = FeedSplit.times(2, 6.0, 19.0, r, w, 4.0); assertEquals(listOf(6.0, 17.0), t)
        val b = FeedSplit.pours(t, 30.0, 19.0, r, w, 4.0); println("PROBE " + b); assertEquals(19.0, b.sum(), 1e-9); assertEquals(11 * 1.08, b[1], 0.1)
        // v129: the night first: the evening pour lasts to the morning, the morning one takes what is left and runs out in the heat;
        // so few bags the heat's gap goes past 4 h: the night gives its last 2 h
        val g = FeedSplit.emptyHours(t, 30.0, b, r); assertEquals(2.0, g[2], 0.1); assertEquals(24 - 19 / 1.08 - 2, g[1], 0.1)
        for (n in 1..5) for (bags in listOf(0.5, 4.0, 12.0, 19.0, 24.0, 26.0, 40.0)) for (first in listOf(4.0, 6.0, 8.5, 12.0, 16.0, 20.0)) for (x in listOf(w, null)) for (max in listOf(0.0, 2.0, 4.0, 6.0)) for (least in listOf(0.0, 3.0, 99.0)) {
            val at = FeedSplit.times(n, first, bags, r, x, max); assertTrue("$at", at.zipWithNext().all { (a, b) -> b - a >= 0.99 } && at[0] == first)
            val p = FeedSplit.pours(at, first + 24, bags, r, x, max, least); assertEquals("$n $bags $first", bags, p.sum(), 1e-6); assertTrue("$p", p.all { it >= -1e-9 })
        }
    }

    @Test fun theSpeedComesFromTheEmptyTimes() {
        assertNull(at(13).eatSpeed); val d = at(13, mapOf(d12, 13 to Triple("05:50", "15:10", "05:50=10")))
        println("PROBE seen " + d.pansSeen + " " + d.eatSpeed + " need " + d.needBags + " warm " + d.warmHours)
        assertEquals(listOf(8 / (7 + 1 / 3.0), 10 / (9 + 1 / 3.0)), d.pansSeen.map { it.bagsPerH }.let { l -> l.mapIndexed { i, x -> if (Math.abs(x - listOf(8 / (7 + 1 / 3.0), 10 / (9 + 1 / 3.0))[i]) < 1e-9) listOf(8 / (7 + 1 / 3.0), 10 / (9 + 1 / 3.0))[i] else x } })
        assertTrue(d.eatSpeed!!.day in 1.1..1.7); assertFalse(d.eatSpeed!!.nightSeen)
        val n = at(13, mapOf(12 to Triple("08:30", "15:50;18:30>03:30", "08:30=8;18:30=8"))); assertTrue(n.eatSpeed!!.nightSeen); assertEquals(8.0 / 9, n.pansSeen.last().bagsPerH, 1e-9)
        assertTrue(n.eatSpeed!!.night < n.eatSpeed!!.day)
        // a pour seen empty only after the next one came says nothing of its own speed
        assertEquals(0, at(13, mapOf(12 to Triple("08:30", "19:50", "08:30=8;18:30=8"))).pansSeen.size)
    }

    @Test fun theBagsDoNotMove() {
        val a = at(13, mapOf(12 to Triple("08:30", "15:50", "08:30=8;18:30=8"))); val b = at(13, mapOf(12 to Triple("08:30", "15:50;18:30>01:40", "08:30=8;18:30=8")))
        assertEquals(a.dayBags, b.dayBags, 0.0); assertEquals(a.dayBags, at(13, mapOf(d12), h = null).dayBags, 0.0)
        assertEquals("the day's own checks do not either", a.dayBags, at(13, mapOf(d12, d13)).dayBags, 0.0)
    }

    @Test fun theDayOfTheFarm() {
        for (x in listOf(at(13, mapOf(d12)), at(13, mapOf(d12, 13 to Triple("05:50", "", "05:50=10"))), at(13, mapOf(d12, 13 to Triple("05:50", "15:10", "05:50=10"))), at(13, mapOf(d12, d13)), at(14, mapOf(d12, d13)), at(14, mapOf(d12, 13 to Triple("05:50", "15:10;17:00>00:30", "05:50=10;17:00=8"))), at(14)))
            println("PROBE day ${x.day} bags %.1f first %.2f out ${x.pansOutH} least/min safe ${x.feedingLeastBags * 4} ".format(x.dayBags, x.firstH) + (2..4).map { n -> val t = x.daySchedule(n).feeds; x.modelFeedTimes(n).mapIndexed { k, s -> s + " %.1f".format(x.bagsOf(k, n)) } + x.emptyHours(t).let { g -> g.map { "%.1f".format(it) } + x.tomorrowFirst(n, t, g.last()) } } +
                " opts " + x.feedOptions.map { "${it.feedings}${if (it.manual) "h" else "a"} ${it.pattern.label} ${it.pattern.birdsPerPan.toInt()} ${it.safe}" } + " pick " + x.pickedOption)
        val d = at(13, mapOf(d12, 13 to Triple("05:50", "15:10", "05:50=10"))); assertEquals(listOf("05:50", "17:00"), d.modelFeedTimes(2)); assertEquals(d.dayBags - 10, d.bagsOf(1, 2), 1e-6)
        val f = at(14, mapOf(d12, d13)); val t = f.daySchedule(2).feeds; assertEquals(17.0, t[1], 0.0); assertEquals(f.dayBags, f.bagsOf(0, 2) + f.bagsOf(1, 2), 1e-6); assertEquals(t.size + 1, f.emptyHours(t).size)
        assertEquals("all poured but a bag: no third feeding", 2, at(13, mapOf(d12, d13)).modelFeedTimes(2).size)
        for (n in 2..4) { val m = at(14, mapOf(d12, d13)).modelFeedTimes(n).map { h(it) }; assertTrue("$m", m.zipWithNext().all { (a, b) -> b > a } && m.last() <= 23.0) }
        // no check entered: as before v110, the day's feed in equal pours
        assertEquals(at(14).dayBags / 2, at(14).bagsOf(0, 2), 1e-9)
    }

    @Test fun emptyTimesOfEveryFeedingAreKept() {
        val r = DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = 13, date = "2026-12-13", feedLoadedAt = "05:50", feedings = "05:50=10;17:00=8")
        val a = r.copy(pansEmptyAt = r.emptiesWith(null, "15:10")); assertEquals("15:10", a.pansEmptyAt)
        val b = a.copy(pansEmptyAt = a.emptiesWith("17:00", "00:40")); assertEquals("15:10;17:00>00:40", b.pansEmptyAt); assertEquals("15:10", b.firstEmpty()); assertEquals("00:40", b.laterEmpties()["17:00"])
        assertEquals("the first corrected, the later kept", "15:20;17:00>00:40", b.emptiesWith(null, "15:20")); assertEquals(";17:00>00:40", b.emptiesWith(null, "")); assertEquals("15:10", b.emptiesWith("17:00", ""))
        assertEquals("15:10;17:15>00:40", b.emptiesMoved("17:00", "17:15")); assertEquals("15:10", b.emptiesMoved("17:00", null)); assertEquals(b.pansEmptyAt, b.emptiesMoved(null, "21:00"))
        for (s in listOf("15:10", "none", "", "15:10;17:00>00:40", ";17:00>00:40", "none;17:00>none")) assertEquals(s, SheetSchema.empties(s))
        assertEquals("15:10", SheetSchema.empties("15:10:00")); assertEquals(FeedDecision.Check.of("05:50", "15:10"), FeedDecision.Check.of("05:50", b.pansEmptyAt)); assertNull(FeedDecision.Check.of("05:50", ";17:00>00:40")!!.emptyMin)
    }

    @Config(qualifiers = "w360dp-h2000dp-xhdpi") @Test fun emptyOnEveryFeeding() {
        var got: Triple<Int, String?, String>? = null; val d = at(13, mapOf(d12, d13)); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(19.0, d.plannedFeedings), nowH = 19.0, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}, onFeedEmpty = { a, b, c -> got = Triple(a, b, c) }) } } }
        rule.mainClock.advanceTimeBy(1500); rule.onRoot().captureRoboImage("src/test/screenshots/v110_empty_each.png")
        rule.onNodeWithTag("feed_empty_1", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feed_empty_1", useUnmergedTree = true).assertTextContains("≈", substring = true)
        rule.onNodeWithTag("feed_night_empty", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("feedcheck_save", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(600)
        println("PROBE got $got"); assertEquals(12, got!!.first); assertEquals("18:30", got!!.second)
    }

    @Config(qualifiers = "w360dp-h1000dp-xhdpi") @Test fun tomorrowsCard() {
        val d = at(14, mapOf(d12, d13)); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(3.0, d.plannedFeedings), nowH = 3.0, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}, onFeedEmpty = { _, _, _ -> }) } } }
        rule.mainClock.advanceTimeBy(1500); rule.onRoot().captureRoboImage("src/test/screenshots/v110_tomorrow.png")
    }
}
