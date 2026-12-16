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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.ln

import androidx.compose.ui.test.getBoundsInRoot

/** v121: the Birds numbers for the last 7 days; the Feed card in the order bags → feedings → times → split. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V121Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.9)
    private val n = listOf(0, 20, 20, 20, 20, 20, 30, 50, 30, 40, 50, 40, 60)

    private fun at(day: Int): OutputData {
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 0 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * n.getOrElse(d) { 50 } }, n1 = g.getOrNull(d)?.let { n.getOrElse(d) { 50 } }) }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, FeedChoice())
    }

    @Test fun weekTotals() {
        // v123: flock weeks: day 12 is in week 2 (days 8–14, so far to 12); feed, deaths and bags of the rows after the start to the end
        val d = at(12); val w = d.week
        assertEquals(2, w.k); assertEquals(8, w.from); assertEquals(12, w.to); assertFalse(w.full)
        assertEquals((8..12).sumOf { d.byDay[it]!!.mortality }, w.deaths)
        assertEquals((8..12).sumOf { d.byDay[it]!!.feedBagsUsed }, w.bags!!, 1e-9)
        assertTrue("" + w.gainG, w.gainG!! > 0)
        assertTrue(w.gainCom != null && w.feedCom != null && w.fcrCom != null)
        assertTrue("" + w.feedG, w.feedG!! > 100 && w.feedG!! < 400)
        val w1 = d.weeks.first(); assertEquals(1, w1.from); assertEquals(7, w1.to); assertTrue(w1.full)
        assertTrue("" + w1.fcr, w1.fcr!! > 0.5 && w1.fcr!! < 2.5)
        println("V123 weeks " + d.weeks.map { "W${it.k} ${it.endG?.toInt()} +${it.gainG?.toInt()} fcr ${it.fcr} com ${it.fcrCom}" })
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun weekSwitchAndFeedOrder() {
        val d = at(12)
        val z = java.time.LocalDate.parse("2026-12-12").atTime(8, 0).atZone(java.time.ZoneId.of("Asia/Kolkata")); val view = d.nowView(z)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(14.dp)) {
            com.example.flock.ui.screens.BirdsSection(d, view, null, true, {}, 8)
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(8.0, d.plannedFeedings), onBarricades = { _, _, _, _ -> }, onFeedCheck = { _, _, _ -> },
                onBags = {}, onTimes = {}, nowH = 8.0, onSplit = {})
        } } }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("birds_span_week").performClick(); rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("week_gain", useUnmergedTree = true).assertExists()
        fun top(t: String) = rule.onNodeWithTag(t, useUnmergedTree = true).getBoundsInRoot().top.value
        val order = listOf("next_feeding", "feed_conclusion", "feedings_pick_" + d.pickedOption, "feed_times")
        val ys = order.map { top(it) }
        assertEquals(ys.toString(), ys.sorted(), ys)
        if (rule.onAllNodes(androidx.compose.ui.test.hasTestTag("feed_split")).fetchSemanticsNodes().isNotEmpty()) { assertTrue(top("feed_split") < top("feed_times")); assertTrue(top("feed_split") > top("feedings_pick_" + d.pickedOption)) }
        rule.onRoot().captureRoboImage("src/test/screenshots/v121_week_feed.png")
    }
}
