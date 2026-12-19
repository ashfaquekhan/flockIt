package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.flock.data.ConfigEntity
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.HouseDay
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.Fmt
import com.example.flock.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v137: the sliders lead, the card follows the finger; a pick works out only what it changes; drawings out of sight stand still. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V137Test {
    @get:Rule val rule = createComposeRule()
    private val was = OutputThreads.dispatcher
    @Before fun here() { OutputThreads.dispatcher = kotlinx.coroutines.Dispatchers.Unconfined }
    @After fun back() { OutputThreads.dispatcher = was }

    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val house = (0..23).map { h -> val c = 26.0 + 3 * kotlin.math.sin((h - 9) / 24.0 * 6.28); HouseDay.Hour(h, c, 55.0, 22.0, h < 10, 26.5, c, 55.0, 26.5) }
    private fun at(day: Int, c: FeedChoice, today: String = "", later: String = ""): OutputData {
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = if (d in 1..day) 15 else 0, feedBagsUsed = if (d in 1..day) 2.0 + d * 1.35 else 0.0, feedUsedType = "B1",
            w1 = if (d in 1..day) PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (d in 1..day) 50 else null,
            feedLoadedAt = if (d == day) today else if (d >= 12) "05:30" else "", feedings = if (d == day) later else if (d >= 12) "05:30=${d * 0.5};16:00=${d * 0.8}" else "",
            pansEmptyAt = if (d in 12 until day) "11:30;16:00>03:30" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = house)
    }
    /** all the feed card, the birds and the store read, in words */
    private fun says(d: OutputData): String { val n = d.feedings; val f = d.daySchedule(n).feeds
        return listOf(d.dayBags, d.needBags, d.feedOptions, d.pickedOption, d.recommendedOption, f, f.indices.map { d.bagsOf(it, n) }, d.sharesFor(n), d.suggestedShares(n), d.idealDay(f), d.emptyHours(f), d.emptyProjected(f),
            d.noFeed, d.maxGapH, d.hotHours, d.sweetHours, d.eatSpeed, d.pansOutH, d.firstH, d.leastFeedingBags, d.ladder?.map { it.bags to it.factor }, d.feedForWeight, d.stockAhead, d.needToHarvest, d.heatHours,
            d.proj[d.day], d.mass, d.waterL, d.expectedDeaths, d.plannedFeedings, d.beforeEntry?.dayBags, d.allAlerts.map { it.text }).joinToString("\n") }

    @Test fun aPickGivesTheSameDayAsWorkingItAllOut() {
        for ((today, later) in listOf("" to "", "05:30" to "05:30=11")) {
            val d0 = at(19, FeedChoice(), today, later).warm()
            val picks = listOf(FeedChoice(), FeedChoice(bags = 30.0, bagsDay = 19), FeedChoice(split = listOf(0.35, 0.65), splitDay = 19), FeedChoice(bags = 24.5, bagsDay = 19, split = listOf(0.6, 0.4), splitDay = 19),
                FeedChoice(times = 3, hand = false), FeedChoice(hand = true, times = 4), FeedChoice(times = 2, at = listOf(6.0, 18.0), atDay = 19))
            for (c in picks) { assertEquals("$c", says(at(19, c, today, later)), says(d0.withChoice(c).warm())) }
            // one pick after another, not only from the first
            var d = d0; for (c in picks) d = d.withChoice(c); assertEquals(says(at(19, picks.last(), today, later)), says(d))
        }
    }

    private fun card(d: OutputData, onSplit: (List<Double>?) -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(12.dp)) {
            FeedSection(d, d.pickedOption, {}, d.needsAt(11.0, d.plannedFeedings), onBags = {}, onTimes = {}, onSplit = onSplit, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, nowH = 11.0)
        } } }
        rule.mainClock.advanceTimeBy(1000)
    }

    @Config(qualifiers = "w360dp-h3200dp-xhdpi") @Test fun theCardFollowsTheSplitWhileTheFingerMoves() {
        val d = at(19, FeedChoice(bags = 30.0, bagsDay = 19)); var set: List<Double>? = null
        card(d) { set = it }
        val a = d.bagsOf(0, 2); val bar = rule.onNodeWithTag("feed_split_bar", useUnmergedTree = true)
        bar.performTouchInput { val pad = 12.dp.toPx(); val x = pad + (a / 30.0).toFloat() * (width - 2 * pad); down(Offset(x, centerY)) }
        // step by step, the finger still down; the card works itself out between the steps and must not end the drag
        var said = ""
        for (k in 1..8) { bar.performTouchInput { moveBy(Offset(8.dp.toPx(), 0f)) }; rule.mainClock.advanceTimeBy(64)
            val now = rule.onAllNodes(androidx.compose.ui.test.hasText("yours", substring = true), useUnmergedTree = true).fetchSemanticsNodes().first().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
            if (k > 3) assertNotEquals("step $k", said, now); said = now }
        assertNull(set)
        rule.onRoot().captureRoboImage("src/test/screenshots/v137_split_held.png")
        bar.performTouchInput { up() }; rule.mainClock.advanceTimeBy(1000)
        val first = set!![0] * 30.0
        assertTrue("$a → $first", first > a + 3)
        assertEquals(0.0, (first * 2) % 1.0, 1e-6)
        assertTrue(said, said.contains(Fmt.n(first, 1) + " | " + Fmt.n(30 - first, 1)))
    }

    @Config(qualifiers = "w360dp-h3200dp-xhdpi") @Test fun theKeyIsNeverSqueezed() {
        card(at(19, FeedChoice(bags = 30.0, bagsDay = 19))) {}
        val b = rule.onNodeWithText("empty too long", useUnmergedTree = true).getBoundsInRoot()
        assertTrue("$b", b.bottom - b.top < 24.dp && b.right <= 360.dp && b.right - b.left > 60.dp)
    }

    @Config(qualifiers = "w360dp-h640dp-xhdpi") @Test fun aDrawingOutOfSightStandsStill() {
        lateinit var c: SceneClock; val st = androidx.compose.foundation.ScrollState(0)
        rule.mainClock.autoAdvance = false
        rule.setContent { Column(Modifier.fillMaxSize().verticalScroll(st)) {
            c = rememberSceneClock(); Spacer(c.mod.fillMaxWidth().height(100.dp)); Spacer(Modifier.fillMaxWidth().height(3000.dp)); Spacer(Modifier.height(10.dp).fillMaxWidth().testTag("end")) } }
        rule.mainClock.advanceTimeBy(200); val a = c.t; rule.mainClock.advanceTimeBy(200); assertTrue(c.t > a)
        rule.runOnUiThread { st.dispatchRawDelta(4000f) }; rule.mainClock.advanceTimeBy(200)
        assertFalse(c.seen); val b = c.t; rule.mainClock.advanceTimeBy(500); assertEquals(b, c.t, 0f)
    }
}
