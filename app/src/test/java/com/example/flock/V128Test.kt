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
import androidx.compose.ui.test.assertTextEquals
import kotlin.math.roundToInt
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v128: the heat strip under the feed bar: house, outside, target, and the line the birds pant at by weight. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V128Test {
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
    private val fedReal = mapOf(12 to Triple("08:30", "15:50", "08:30=8"), 13 to Triple("05:50", "15:10;18:00>05:30", "05:50=10;18:00=11"),
        14 to Triple("06:10", "13:00;16:00>23:00;23:30>06:00", "06:10=8;16:00=8;23:30=7"))
    private fun today(s: String?, c: FeedChoice = FeedChoice(hand = false, times = 2)) = at(15, if (s == null) fedReal else fedReal + (15 to Triple("07:00", "", s)), c)

    @Test fun hotFallsAsTheyGrow() {
        val H = com.example.flock.domain.HouseDay
        // the temperature turned back gives the pant index; heavier birds and wetter air pant sooner
        assertEquals(H.pantIndexC(2000.0), H.indexC(H.hotC(2000.0, 60.0), 60.0), 1e-6)
        assertTrue(H.hotC(3000.0, 60.0) < H.hotC(1500.0, 60.0))
        assertTrue(H.hotC(2000.0, 85.0) < H.hotC(2000.0, 50.0))
        println("V128 hot 1.0kg " + H.hotC(1000.0, 60.0) + " 2.0kg " + H.hotC(2000.0, 60.0) + " 3.0kg " + H.hotC(3000.0, 60.0))
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun stripUnderTheBar() {
        val d = today(null); val o = d.feedOptions[d.pickedOption]
        assertEquals(24, d.heatHours.size); assertTrue(d.heatHours.all { it.houseC != null && it.hotC != null && it.lo < it.hi })
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedTimeline(d, o, 9.0) { } } } }
        rule.onNodeWithTag("heat_strip").assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v128_heat_strip.png")
        // v128: the split the plan suggests: each feeding what is eaten until the next, in half bags, the day's bags in all
        val sug = d.suggestedShares(o.feedings)!!
        assertEquals(1.0, sug.sum(), 1e-9)
        val bags = sug.map { it * d.dayBags }
        println("V128 split " + bags + " even " + d.dayBags / o.feedings)
        bags.dropLast(1).forEach { assertEquals(0.0, (it * 2) % 1.0, 0.01) }; assertEquals(d.dayBags, bags.sum(), 1e-6)
        // before day 14 no pant line
        assertTrue(at(10).heatHours.all { it.hotC == null })
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun theSplitIsSuggested() {
        val d = today(null); val o = d.feedOptions[d.pickedOption]; var set: List<Double>? = null
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.SplitSlider(d, o.feedings) { set = it } } } }
        rule.onNodeWithTag("feed_split_suggest", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v128_split_suggest.png")
        // v129: the day starts at the ★ split; Even is a split saved like any other
        val sug = d.suggestedShares(o.feedings)!!
        d.sharesFor(o.feedings).zip(sug).forEach { (a, b) -> assertEquals(b, a, 0.05) }
        if (sug.any { kotlin.math.abs(it - 1.0 / o.feedings) > 0.02 }) {
            rule.onNodeWithTag("feed_split_even").performClick(); rule.waitForIdle()
            assertEquals(sug.size, set!!.size); set!!.forEach { assertEquals(1.0 / o.feedings, it, 1e-9) }
        }
    }
}
