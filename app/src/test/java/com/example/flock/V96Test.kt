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

/** v96: the farm's own bags on the slider, humidity by the broiler index, 18 h of light to 3 days before lifting, pans empty up to 3 h. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V96Test {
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
    private fun at(n: Int, entered: Double? = null, c: FeedChoice = FeedChoice()): OutputData {
        val rows = (0..n).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d,
            date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(), mortality = dead.getOrElse(d) { 0 },
            feedBagsUsed = bags.getOrElse(d) { entered ?: 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 10 }, n1 = g.getOrNull(d)?.let { 10 }) }
        val r = FlockCalc.compute(flock, farm, com.example.flock.data.ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), false, false, c)
    }

    @Test fun theFarmsBagsMoveThePansForThatDayOnly() {
        val plan = at(11); val more = at(11, c = FeedChoice(bags = 18.0, bagsDay = 11))
        assertEquals(18.0, more.dayBags, 0.0); assertEquals(plan.needBags, more.needBags, 1e-9)
        assertEquals(18.0, more.chosen.bagsPerFeeding * more.chosen.feedings, 1e-9)
        assertEquals(18.0, withBags(plan, 18.0).dayBags, 0.0)
        assertNull(withBags(plan, plan.needBags).bagsPicked)
        // set for day 10: day 11 is the plan's
        assertEquals(plan.dayBags, at(11, c = FeedChoice(bags = 18.0, bagsDay = 10)).dayBags, 1e-9)
        // more bags never open fewer pans, at the same feedings, by the lines or by hand
        for (i in plan.feedOptions.indices) { var last = 0
            for (b in 12..20) { val n = withBags(plan, b.toDouble()).feedOptions[i].pattern.openPerLine; assertTrue("option $i, $b bags: $n after $last", n >= last); last = n } }
        // picking how to feed keeps the bags
        assertEquals(18.0, more.choiceOf(0).bags!!, 0.0)
        for (c in listOf(FeedChoice(), FeedChoice(true, 3, true, 15.5, 11))) assertEquals(c, ViewPrefs.decodeFeedChoice(ViewPrefs.encodeFeedChoice(c)))
        assertEquals(FeedChoice(true, 3, true), ViewPrefs.decodeFeedChoice("1|3|1"))   // kept before v96
    }

    @Test fun humidityLightAndTheGap() {
        // 28 °C: 80 % humidity is about half a degree, not 3; dry air a little cooler; no reading: the air alone
        assertEquals(28.0, FeedDecision.feltC(28.0, 60.0), 1e-9); assertEquals(28.0, FeedDecision.feltC(28.0, null), 0.0)
        assertTrue(FeedDecision.feltC(28.0, 80.0) - 28.0 in 0.3..0.6)
        assertTrue(FeedDecision.feltC(28.0, 40.0) - 28.0 in -0.7..-0.3)
        for (h in listOf(35, 42)) for (d in 6 until h - 3) assertEquals("day $d of $h", 18.0, PhysiologicalEngine.lightHours(d, h), 0.0)
        assertEquals(listOf(18.0, 23.0, 23.0), listOf(38, 39, 42).map { PhysiologicalEngine.lightHours(it, 42) })
        // 3 feedings 8 h apart (v102), eaten in 5.5 h: 2.5 h empty — early on day 13, on time on day 14; 3.5 h empty: early on day 13 only (v110: a gap the plan makes is not hunger, 4 h from day 14)
        val a = Check.of("07:00", "12:30"); val b = Check.of("07:00", "11:30")
        assertEquals(listOf(Kind.LOWER, Kind.EXACT), listOf(13, 14).map { FeedDecision.kindOf(a, 3, it) })
        assertEquals(listOf(Kind.LOWER, Kind.EXACT), listOf(13, 14).map { FeedDecision.kindOf(b, 3, it) })
        assertEquals(Kind.LOWER, FeedDecision.kindOf(Check.of("07:00", "10:30"), 3, 14))
    }

    @Config(qualifiers = "w360dp-h1500dp-xhdpi") @Test fun theSliderMovesTheBagsAndThePans() {
        val d = at(11); val set = mutableListOf<Double?>()
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBags = { set += it })
        } } }
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureRoboImage("src/test/screenshots/v96_bags_plan.png")
        rule.onNodeWithTag("bags_com", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(500)
        assertEquals(d.comBags!!, set.last()!!, 1e-9)
        // dragged to the far end: the most
        rule.onNodeWithTag("bags_slider", useUnmergedTree = true).performTouchInput {
            // v114: from the knob, at the company's bags now
            val m = com.example.flock.ui.screens.bagMarksOf(d); val lo = m.minOf { it.bags }; val hi = m.maxOf { it.bags }; val pad = 14.dp.toPx()
            swipe(center.copy(x = pad + ((d.comBags!! - lo) / (hi - lo)).toFloat() * (width - 2 * pad)), centerLeft.copy(x = width * 0.85f), 400) }
        rule.mainClock.advanceTimeBy(500)
        assertTrue("${set.last()}", set.last()!! > d.needBags)
        val far = withBags(d, set.last()!!)
        rule.onNodeWithTag("birds_a_pan", useUnmergedTree = true).assertTextEquals(Math.round(far.chosen.pattern.birdsPerPan).toString() + " a pan")
        rule.onRoot().captureRoboImage("src/test/screenshots/v96_bags_most.png")
        rule.onNodeWithTag("bags_predicted", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(500)
        assertNull(set.last())
        rule.onNodeWithTag("birds_a_pan", useUnmergedTree = true).assertTextEquals(Math.round(d.chosen.pattern.birdsPerPan).toString() + " a pan")
    }
}
