package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.flock.data.ConfigEntity
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedNeed
import com.example.flock.domain.HouseDay
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.bagMarksOf
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.ln

/** v106: the feed from the ground up, replayed on the farm's two batches as entered. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V106Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.9)
    private val n = listOf(0, 20, 20, 20, 20, 20, 30, 50, 30, 40, 50, 40, 60)
    private val sept = FlockCalc.feedPast(KgfFlock.flock, KgfFlock.farm, KgfFlock.rows(42, 42), KgfFlock.kgOf)

    /** the running batch on the morning of day [day]; [w13] day 13's weighing, [fed12] day 12's bags as entered */
    private fun at(day: Int, w13: Double? = null, fed12: Double = 0.0, house: List<HouseDay.Hour>? = null, c: FeedChoice = FeedChoice()): OutputData {
        fun w(d: Int) = if (d == 13) w13 else g.getOrNull(d)
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 0 }, feedBagsUsed = bags.getOrElse(d) { if (d == 13) fed12 else 0.0 }, feedUsedType = "B1",
            w1 = w(d)?.let { it * n.getOrElse(d) { 50 } }, n1 = w(d)?.let { n.getOrElse(d) { 50 } },
            feedLoadedAt = if (d == 12) "08:30" else "", pansEmptyAt = if (d == 12) "15:50" else "", feedings = if (d == 12) "08:30=8;18:30=8" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = house, feedPast = listOf(sept))
    }

    @Test fun theBagsAreTheProductAndNothingElse() {
        val d = at(13); val p = d.feedPlan
        assertEquals(d.live * p.ref.midG * p.factor.k / 60000, d.needBags, 1e-9)
        // 13 December: about 450 g birds, 18 to 19.5 bags (it said 16.1, then 21, then 18.4)
        assertTrue("${p.weight}", p.weight.g in 440.0..465.0); assertTrue("${d.needBags} ${p.factor}", d.needBags in 17.8..19.6)
    }

    @Test fun anEntryMovesTheBagsByLittle() {
        val before = at(13).needBags
        // the morning's feed entry; a weighing 5 % under or over what was expected
        assertEquals(before, at(13, fed12 = 16.0).needBags, 0.05)
        for (w in listOf(430.0, 455.0, 480.0)) assertEquals("weighed $w", before, at(13, w, 16.0).needBags, 0.9)
        // a slip of the pen (ten times too heavy, half the weight) is not followed
        assertEquals(before, at(13, 4550.0, 16.0).needBags, 1.6); assertEquals(before, at(13, 227.0, 16.0).needBags, 1.6)
        // twice the bags typed for one day move the next by under 8 %
        assertEquals(1.0, at(13, fed12 = 32.0).needBags / at(13, fed12 = 16.0).needBags, 0.08)
    }

    @Test fun theBagsOnlyGrowWithTheBirds() {
        val out = StringBuilder("batch day weight factor need poured next\n"); var last: Double? = null
        for (d in 6..13) { val o = at(d); val b = o.needBags; last?.let { assertTrue("day $d $it → $b", ln(b / it) in 0.0..0.16) }; last = b
            out.append("Nov $d ${"%.0f".format(o.feedPlan.weight.g)} ${"%.3f".format(o.feedPlan.factor.k)} ${"%.1f".format(b)} ${bags.getOrNull(d + 1)}\n") }
        // September, days 6 to 33: no day's bags fall, none rise by more than the birds' growth and a little
        val r = FlockCalc.compute(KgfFlock.flock, KgfFlock.farm, KgfFlock.config, KgfFlock.rows(42, 42), KgfFlock.kgOf); last = null; val err = mutableListOf<Double>(); val steps = mutableListOf<Pair<String, Double>>()
        for (d in 6..33) { val o = OutputData(KgfFlock.flock, KgfFlock.farm, r.first { it.dayNumber == d }, r.filter { it.dayNumber <= d }, KgfFlock.feedTypes, null, emptyList(), false, false)
            val b = o.needBags; last?.let { steps += "Sept day $d $it → $b" to ln(b / it) }; last = b
            val fed = (1..3).mapNotNull { k -> r.firstOrNull { it.dayNumber == d + k }?.let { o.usedKg(it) / 60 } }.takeIf { it.size == 3 && it.all { x -> x > 0 } }?.average()
            fed?.let { err += abs(ln(b * 1.06 / it)) }
            out.append("Sep $d ${"%.0f".format(o.feedPlan.weight.g)} ${"%.3f".format(o.feedPlan.factor.k)} ${"%.1f".format(b)} ${"%.1f".format(fed ?: 0.0)}\n") }
        out.append("mean error, three days: ${err.average()}\n"); java.io.File("build/v106_feed.txt").writeText(out.toString())
        steps.forEach { (t, x) -> assertTrue(t, x in -0.02..0.17) }
        assertTrue("${err.average()}", err.average() < 0.13)
    }

    @Test fun pouringMoreDoesNotAskForMore() {
        // the farm pours what it is told plus 10 % every day: the plan does not climb after it
        val days = mutableListOf<FeedNeed.Day>(); var w = 43.0
        for (d in 0..35) { val p = FeedNeed.plan(d, 10000.0, days + FeedNeed.Day(d, w, 100, 10000.0, 0.0)); days += FeedNeed.Day(d, w, 100, 10000.0, p.needKg * 1.10); w = FeedNeed.grow(w)
            assertTrue("day $d ${p.factor.k}", p.factor.k <= 1.08) }
        // a check: pans empty for hours raise the factor, pans never empty lower it, by little and only that way
        fun k(c: FeedDecision.Check?, share: Double): Double { val l = (7..13).map { FeedNeed.Day(it, null, 0, 10000.0, 0.0) }.toMutableList(); val ws = FeedNeed.weights(l, 14)
            return FeedNeed.factor(14, ws, l.map { it.copy(pouredKg = FeedNeed.curveKg(ws.getValue(it.day).g, 10000.0) * share, check = c) }, emptyList()).k }
        assertTrue(k(FeedDecision.Check.of("06:00", "11:00"), 1.0) > 1.02); assertTrue(k(FeedDecision.Check.of("06:00", "11:00"), 0.9) >= 1.0)
        assertTrue(k(FeedDecision.Check.of("06:00", "none"), 1.1) <= 1.0); assertTrue(k(null, 0.9) < 1.0)
    }

    @Test fun marksStandInTheirOrder() {
        for (d in 5..13) { val o = at(d); val m = bagMarksOf(o)
            assertEquals(m.map { it.bags }.sorted(), m.map { it.bags })
            assertTrue("day $d ${m.map { it.name + it.bags }}", o.feedMinBags < o.needBags && o.needBags < o.feedMaxBags) }
    }

    @Test fun morePansWithFewerFeedings() {
        for (d in 1..13) for (even in listOf(false, true)) { val o = at(d, c = FeedChoice(even = even))
            for (hand in listOf(false, true)) o.feedOptions.filter { it.manual == hand }.sortedBy { it.feedings }.map { it.pansOn(4) }
                .zipWithNext().forEach { (a, b) -> assertTrue("day $d even $even hand $hand: $a then $b", a >= b) } }
    }

    @Test fun timesStayPutThroughTheDay() {
        val z = java.time.ZoneId.of("Asia/Kolkata"); val date = java.time.LocalDate.parse("2026-12-13"); val t0 = date.minusDays(3).atStartOfDay(z).toEpochSecond()
        // three days of readings, then today's: far hotter than usual, another forecast, another target
        fun house(h: Int) = 27.0 + 3 * kotlin.math.sin((h - 9) * Math.PI / 12)
        val past = (0 until 72).map { HouseDay.Reading(t0 + it * 3600L, house(it % 24), 60.0, 22.0, 26.5) }
        fun of(hours: Int, hot: Double, fc: Double) = HouseDay.of(past + (0 until hours).map { HouseDay.Reading(t0 + (72 + it) * 3600L, house(it) + hot, 60.0, 22.0, 26.1) }, date, z, (0..23).associateWith { fc })
        val all = listOf(of(0, 0.0, 22.0), of(5, 0.0, 22.0), of(6, 3.0, 30.0), of(14, -2.0, 18.0)).map { at(13, house = it!!).modelFeedTimes(2) }
        assertEquals(1, all.distinct().size); assertEquals(all.toString(), 2, all[0].size)
        // nor with the morning's entries
        assertEquals(all[0], at(13, 440.0, 16.0, of(6, 3.0, 30.0)).modelFeedTimes(2))
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun theCard() {
        val d = at(13, c = FeedChoice(even = true))
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBarricades = { _, _, _, _ -> }, onFeedCheck = { _, _, _ -> }, onBags = {}, onEven = {}, onTimes = {})
        } } }
        rule.mainClock.advanceTimeBy(1800)
        d.feedOptions.withIndex().filter { !it.value.manual }.forEach { (i, o) -> rule.onNodeWithTag("feedings_pick_$i").assertTextContains("${o.pansOn(4)} pans", substring = true) }
        rule.onRoot().captureRoboImage("src/test/screenshots/v106_feed.png")
    }
}
