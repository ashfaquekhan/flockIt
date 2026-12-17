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

/** v127: turns at the pan, the heat window by age, the day's empty hours. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V127Test {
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

    @Test fun turnsAtThePan() {
        val P = com.example.flock.domain.PanSpace
        // 60 birds of 1.5 kg: 60 ÷ 14 × 8.4 = 36 min until each had a meal; 80: 48 min
        assertEquals(36.0, P.firstTurnMin(60.0, 1500.0), 1e-9); assertEquals(48.0, P.firstTurnMin(80.0, 1500.0), 1e-9)
        assertEquals(11.0, P.seats(3500.0), 1e-9); assertEquals(12.5, P.seats(2750.0), 1e-9)
        // 60 birds eating 150 g (65 min, so the least 70 min): 60 × 70 ÷ (14 × 0.6) = 500 min = 8.33 h
        assertEquals(500.0 / 60, P.feedHoursNeeded(60.0, 1500.0, 150.0), 1e-9)
        // 45 birds of 3 kg eating 230 g: 45 × 100 ÷ (12 × 0.6) = 625 min
        assertEquals(45 * (230 / 2.3) / (12.0 * 0.6) / 60, P.feedHoursNeeded(45.0, 3000.0, 230.0), 1e-9)
    }

    @Test fun heatWindowByAge() {
        val S = com.example.flock.domain.FeedSplit
        assertEquals(listOf(0.0, 2.0, 4.0, 4.0, 5.0, 6.0, 8.0), listOf(5, 9, 15, 30, 21, 28, 35).mapIndexed { i, d -> S.maxGapH(d, i >= 4) })
        assertEquals(4.0, S.maxGapH(40, false), 0.0)
        assertEquals(8.0, S.dayEmptyH(6.0), 0.0); assertEquals(12.0, S.dayEmptyH(8.0), 0.0)
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun theFarmsDayHasRoomForTurns() {
        val d = today(null); val o = d.feedOptions[d.pickedOption]; val feeds = d.daySchedule(o.feedings).feeds
        val t = d.turns(o, feeds)
        println("V127 turns " + t + " bpp " + o.pattern.birdsPerPan)
        assertEquals(feeds.size, t.short.size); assertTrue(t.short.all { it == null })
        assertTrue("feed in the pans long enough", t.feedH!! >= t.needH!!)
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedingRows(d, o, 4.0, { _, _, _ -> }, { _, _, _ -> }, { _, _, _ -> }) { _, _, _ -> } } } }
        rule.onNodeWithTag("feed_turns_day", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithTag("feed_turns_0", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun aSmallPourIsTooShortForTurns() {
        // a 1-bag first feeding at 07:00: it runs out long before every bird had a meal
        val d = today("07:00=1"); val o = d.feedOptions[d.pickedOption]; val feeds = d.daySchedule(o.feedings).feeds
        val t = d.turns(o, feeds)
        println("V127 small " + t + " outs " + d.emptyProjected(feeds))
        // 1 bag lasts 07:00 → 07:47 (47 min); the pans it opens hold about 70 birds: 70 ÷ 14 × 8.4 = 42 min — just enough
        val last = (d.emptyProjected(feeds)[0]!! - 7.0) * 60
        val need = com.example.flock.domain.PanSpace.firstTurnMin((d.panFor(1.0) ?: o.pattern).birdsPerPan, d.bw)
        assertEquals(last < need, t.short[0] != null)
        t.short[0]?.let { assertEquals(last, it.first, 1e-6); assertEquals(need, it.second, 1e-6) }
    }
}
