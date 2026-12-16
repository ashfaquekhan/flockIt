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

/** v124: the split moves past a full line (the rest waits in the hopper); the round clock. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V124Test {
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

    /** day [n]: loaded, empty, feedings by day */
    private fun at(n: Int, fed: Map<Int, Triple<String, String, String>> = emptyMap(), c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = house): OutputData {
        val rows = (0..n).map { d -> val f = fed[d]; DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 50 }, n1 = g.getOrNull(d)?.let { 50 }, feedLoadedAt = f?.first ?: "", pansEmptyAt = f?.second ?: "", feedings = f?.third ?: "",
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = h)
    }
    @Config(qualifiers = "w360dp-h900dp-xhdpi") @Test fun splitMovesPastAFullLine() {
        // 30 bags in 2 feedings, 4 lines of 4 bags: before, each part was held at 14–16 (a full line × 4)
        val d = at(15, c = FeedChoice(hand = false, times = 2, bags = 30.0, bagsDay = 15))
        val o = d.feedOptions.first { !it.manual && it.feedings == 2 }
        val least = d.leastFeedingBags!!
        var got: List<Double>? = null
        rule.mainClock.autoAdvance = true
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.SplitSlider(d, o.feedings) { got = it } } } }
        val first = d.bagsOf(0, 2); val left = first + d.bagsOf(1, 2)
        rule.onNodeWithTag("feed_split_bar").performTouchInput {
            val pad = 12.dp.toPx(); val x = pad + (first / left).toFloat() * (width - 2 * pad)
            swipe(androidx.compose.ui.geometry.Offset(x, centerY), androidx.compose.ui.geometry.Offset(pad, centerY), 600)
        }
        rule.waitForIdle()
        val sh = got!!
        assertEquals(1.0, sh.sum(), 1e-6)
        // the first part went down to the least a feeding takes, far under the old 14
        assertEquals(least, sh[0] * 30.0, 0.51)
        assertTrue(sh[0] * 30.0 < 13.0)
        rule.onNodeWithTag("feed_split_hopper_1", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v124_split.png")
    }

    @Config(qualifiers = "w360dp-h700dp-xhdpi") @Test fun roundClock() {
        var t = "06:45"
        rule.mainClock.autoAdvance = true
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            var v by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(t) }
            com.example.flock.ui.components.TimeStepper(v, "time", "tt") { v = it; t = it } } } }
        rule.onNodeWithTag("tt_open").performClick()
        rule.onNodeWithTag("tt_dial").performTouchInput { val r = width * 0.4f; click(androidx.compose.ui.geometry.Offset(centerX + r, centerY)) }
        rule.onNodeWithTag("tt_pm").performClick()
        rule.onNodeWithTag("tt_dial").performTouchInput { val r = width * 0.4f; click(androidx.compose.ui.geometry.Offset(centerX, centerY - r)) }
        rule.waitForIdle(); assertEquals("06:45", t)          // nothing set until Save
        rule.onNodeWithTag("tt_save").performClick(); rule.waitForIdle(); assertEquals("15:00", t)
        rule.onNodeWithTag("tt_open").performClick()
        rule.onNodeWithTag("tt_am").performClick(); rule.onNodeWithTag("tt_cancel").performClick(); rule.waitForIdle(); assertEquals("15:00", t)
        rule.onNodeWithTag("tt_open").performClick(); rule.waitForIdle()
        rule.onAllNodes(androidx.compose.ui.test.isRoot())[1].captureRoboImage("src/test/screenshots/v125_clock.png")
    }
}
