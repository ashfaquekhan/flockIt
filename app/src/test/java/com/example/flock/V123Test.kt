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

/** v123: FCR at the hour the feed was eaten by, a feeding to come set ahead, the time strips, the flock weeks. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V123Test {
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

    private fun times(d: OutputData) = d.plannedFeedings.filter { it.at >= 0 }.map { it.at }
    private fun bags(d: OutputData) = d.plannedFeedings.filter { it.at >= 0 }.map { it.kg / 60.0 }

    private fun calc(weighH: Int?): com.example.flock.data.DailyDataEntity {
        val rows = (0..15).map { n -> com.example.flock.data.DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = n, date = d0.plusDays(n.toLong()).toString(),
            mortality = dead[n], feedBagsUsed = bags[n], feedUsedType = "B1", w1 = g[n]?.let { it * 50 }, n1 = g[n]?.let { 50 },
            weighedAt = if (n == 15 && weighH != null) d0.plusDays(15).atTime(weighH, 0).atZone(zone).toInstant().toEpochMilli() else 0L) }
        return com.example.flock.data.FlockCalc.compute(flock, farm.copy(timeZone = "Asia/Kolkata"), com.example.flock.data.ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0)).last()
    }

    @Test fun eveningWeighingCountsTheDaysFeed() {
        val none = calc(null); val am = calc(8); val pm = calc(18)
        // weighed at 08:00 (or with no time): as before; at 18:00 the same weight is 10 h of growth past the feed entered
        assertEquals(none.fcr!!, am.fcr!!, 1e-9)
        assertTrue("" + am.fcr + " " + pm.fcr, pm.fcr!! > am.fcr!! * 1.02)
        assertEquals(am.avgWeight!!, pm.avgWeight!!, 1e-9)
        assertTrue(pm.weightAge < am.weightAge)
        println("V123 fcr 08:00 " + am.fcr + " 18:00 " + pm.fcr)
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun setAFeedingAhead() {
        val d = today(null); val o = d.feedOptions[d.pickedOption]
        var plan: Triple<Int, Double, Double>? = null
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedingRows(d, o, 4.0, { _, _, _ -> }, { _, _, _ -> }, { _, _, _ -> }) { k, h, b -> plan = Triple(k, h, b) } } } }
        rule.mainClock.advanceTimeBy(800)
        val feeds = d.daySchedule(o.feedings).feeds
        rule.onNodeWithTag("feed_load_1", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithTag("feedcheck_note", useUnmergedTree = true).assertTextEquals("planned")
        // v124: the round clock: the moon (12–23), then 4 on the ring sets 16:mm, then 6 on the minutes ring 30
        println("V123 feeds " + feeds)
        rule.mainClock.autoAdvance = true
        // v125: a tap on the time opens the round clock; the moon (12–23), 4 on the ring, 6 on the minutes, Save
        rule.onNodeWithTag("feedcheck_time_open").performClick(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("feedcheck_time_pm").performClick(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("feedcheck_time_dial").performTouchInput { click(dialAt(4)) }
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("feedcheck_time_dial_h", useUnmergedTree = true).assertTextEquals("16")
        rule.onNodeWithTag("feedcheck_time_dial").performTouchInput { click(dialAt(6)) }
        rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("feedcheck_time_save").performClick(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("feedcheck_time", useUnmergedTree = true).assertTextEquals("16:30")
        rule.onRoot().captureRoboImage("src/test/screenshots/v123_plan_ahead.png")
        rule.onNodeWithTag("feedcheck_bags_n_more").performClick(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("feedcheck_save").performClick(); rule.mainClock.advanceTimeBy(300)
        assertEquals(1, plan!!.first); assertEquals(16.5, plan!!.second, 1e-9)
        assertTrue(plan!!.third > d.bagsOf(1, feeds.size))
    }

    private fun androidx.compose.ui.test.TouchInjectionScope.dialAt(i: Int): androidx.compose.ui.geometry.Offset {
        val r = width * 0.4f; val a = i * Math.PI / 6
        return androidx.compose.ui.geometry.Offset(centerX + r * kotlin.math.sin(a).toFloat(), centerY - r * kotlin.math.cos(a).toFloat())
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun weekView() {
        val d = today(null); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) { com.example.flock.ui.screens.WeekLines(d) } } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("week_row_1", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("week_table", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v123_week.png")
        rule.onNodeWithTag("week_row_1").performClick(); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("week_weight", useUnmergedTree = true).assertExists()
    }
}
