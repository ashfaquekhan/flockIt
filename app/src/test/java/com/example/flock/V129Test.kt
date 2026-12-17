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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v129: the day starts at the ★ split, the night first; the ★ day drawn over the farm's; least open area of the side holes and the pads. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V129Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 4.0, feederMoveMin = 19.0, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11, 5, 10, 14, 13, 26)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0, 16.0, 21.0, 23.0, 24.0, 25.0)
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
    // the farm's own days (sheet, 17 Dec 2026)
    private val fed = mapOf(12 to Triple("08:30", "15:50", "08:30=8"), 13 to Triple("05:50", "15:10;18:00>05:30", "05:50=10;18:00=11"),
        14 to Triple("06:10", "13:00;16:00>23:00;23:30>06:00", "06:10=8;16:00=8;23:30=7"), 15 to Triple("07:00", "13:30;16:25>06:30", "07:00=8;16:25=16"),
        16 to Triple("06:45", "13:25;16:50>05:40", "06:45=10;16:50=15.5"))

    @Test fun theNightFirst() {
        // 26 bags, 06:00 and 17:00, heat 11–17, 1.08 bags an hour: the evening pour lasts to the morning, the morning one runs out in the heat
        val r = { _: Double -> 1.08 }; val w = FeedSplit.Warm(11.0, 17.0, 14.0)
        val b = FeedSplit.pours(listOf(6.0, 17.0), 30.0, 22.0, r, w, 4.0)
        assertEquals(13 * 1.08, b[1], 1e-6); assertEquals(22 - 13 * 1.08, b[0], 1e-6)
        val g = FeedSplit.emptyHours(listOf(6.0, 17.0), 30.0, b, r); assertEquals(0.0, g[2], 0.01); assertTrue(g[1] > 0)
        // more than the day eats: no gap at all, shared by the hours
        val m = FeedSplit.pours(listOf(6.0, 17.0), 30.0, 30.0, r, w, 4.0); assertEquals(30.0, m.sum(), 1e-6); assertEquals(11.0 / 13, m[0] / m[1], 0.01)
        // the warm pour still reaches the sensor pans
        val l = FeedSplit.pours(listOf(6.0, 17.0), 30.0, 16.0, r, w, 4.0, 6.0); assertTrue("$l", l[0] >= 6.0 - 1e-6); assertEquals(16.0, l.sum(), 1e-6)
        // so few bags the heat's gap goes past 4 h: the night gives up to its last 2 h, never more
        val lg = FeedSplit.emptyHours(listOf(6.0, 17.0), 30.0, l, r); println("PROBE few $l $lg"); assertTrue("$lg", lg[2] > 0)
        val l2 = FeedSplit.pours(listOf(6.0, 17.0), 30.0, 21.0, r, w, 4.0); val g2 = FeedSplit.emptyHours(listOf(6.0, 17.0), 30.0, l2, r)
        println("PROBE 21 $l2 $g2"); assertEquals(4.0, g2[1], 0.01); assertTrue("$g2", g2[2] > 0 && g2[2] <= FeedSplit.NIGHT_BREAK_H + 1e-6)
        // three feedings, heat in the middle stretch: the first and the last full, the middle takes the rest
        val t = FeedSplit.pours(listOf(6.0, 10.0, 17.0), 30.0, 20.0, r, w, 4.0)
        assertEquals(4 * 1.08, t[0], 1e-6); assertEquals(20.0, t.sum(), 1e-6)
        // the middle one short past its limit: the night gives up to its last 2 h
        assertTrue("$t", t[2] >= 11 * 1.08 - 1e-6 && t[2] < 13 * 1.08)
    }

    @Test fun day17StartsAtTheStar() {
        val d = at(17, fed, FeedChoice(hand = false, times = 2))
        val a = d.sharesFor(2); val bags = a.map { it * d.dayBags }
        println("PROBE day 17 bags " + d.dayBags + " auto " + bags + " speed " + d.eatSpeed)
        assertTrue("$bags", bags[1] > bags[0] + 3)
        assertEquals(0.0, (bags[0] * 2) % 1.0, 0.01)
        val i = d.idealDay(d.daySchedule(2).feeds)!!; println("PROBE ideal " + i)
        assertEquals(d.dayBags, i.first.sum(), 1e-6)
        // 25.5 bags: the morning pour still has to reach the sensor pans, so an hour of the night goes empty; the long gap is in the heat
        assertTrue("night empty " + i.second.last(), i.second.last() <= 1.5 && i.second[1] > i.second.last())
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun idealOverYours() {
        // the farm poured 13 | 13 on day 17: the ★ row over it and each stretch's ★ times where they are off
        val d = at(17, fed + (17 to Triple("06:10", "", "06:10=13;16:45=13")), FeedChoice(hand = false, times = 2))
        val o = d.feedOptions[d.pickedOption]
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedTimeline(d, o, 9.0) { } } } }
        rule.onNodeWithTag("split_ideal_yours").assertExists()
        rule.onNodeWithTag("feed_stretch_0_ideal").assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v129_ideal_over_yours.png")
    }

    @Test fun holesAndPads() {
        val VN = com.example.flock.domain.Ventilation
        assertEquals(0.10, VN.sidePressureIn(40.0), 1e-9); assertEquals(0.05, VN.sidePressureIn(10.0), 1e-9); assertEquals(0.15, VN.sidePressureIn(80.0), 1e-9)
        // a chick house 20 °C over the outside wants ~1,040 ft/min: 0.067 in; a 20 ft house still gets it
        assertEquals(Math.pow(1040.0 / 4005, 2.0), VN.sidePressureIn(20.0, 20.0), 1e-9)
        assertEquals(1266.5, VN.holeFpm(0.10), 0.5)
        assertEquals(1.32, VN.sideAreaFt2(1000.0, 0.10), 0.01)       // UGA: about 750 cfm a ft² at 0.10 in
        assertEquals(350.0, VN.padMaxFpm(6.0), 0.0); assertEquals(225.0, VN.padMaxFpm(4.0), 0.0); assertEquals(287.5, VN.padMaxFpm(5.0), 1e-9)
        assertEquals(720.0, VN.padLeastFt2(252000.0, 6.0), 1e-9)
        // the pads' thickness goes to the sheet and back
        val f = FarmEntity(spreadsheetId = "S", padThickIn = 4.0)
        val back = SheetSchema.kvToFarm("S", SheetSchema.farmToKV(f).map { row -> row.map { it as Any? } }, FarmEntity(spreadsheetId = "S"))
        assertEquals(4.0, back.padThickIn, 0.0)
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun loadInTheNight() {
        // 18 Dec: 13 | 13 the day before ran out at 01:50; the farm loads again at 02:33 and wants the bags that last to the heat
        val f = fed + (17 to Triple("06:10", "15:00;16:45>01:50", "06:10=13;16:45=13"))
        val d = at(18, f, FeedChoice(hand = false, times = 2)); val o = d.feedOptions[d.pickedOption]
        val heat = d.bagsUntilHeat(2.55)!!; println("PROBE to heat " + heat)
        assertTrue(heat.second > 8 && heat.second < 25)
        var saved: Triple<String?, String?, Double?>? = null
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedingRows(d, o, 2.55, { a, b, c -> saved = Triple(a, b, c) }, { _, _, _ -> }, { _, _, _ -> }) { _, _, _ -> }
            com.example.flock.ui.screens.FeedingPans(d, o.feedings) } } }
        rule.onNodeWithTag("feedcheck_loaded", useUnmergedTree = true).performClick(); rule.waitForIdle()
        rule.onNodeWithTag("feedcheck_to_heat").assertExists().performClick(); rule.waitForIdle()
        rule.onRoot().captureRoboImage("src/test/screenshots/v129_load_in_the_night.png")
        rule.onNodeWithTag("feedcheck_save").performClick(); rule.waitForIdle()
        assertEquals("02:33", saved!!.first); assertEquals(Math.ceil(heat.second * 2 - 1e-6) / 2, saved!!.third!!, 1e-9)
        rule.onNodeWithTag("feeding_pans_0").assertExists(); rule.onNodeWithTag("feeding_pans_1").assertExists()
    }
}
