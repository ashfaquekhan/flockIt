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

/** v111: the hours no feed is given in, from the sensors of the last 3 days, today's readings and the forecast; the feedings keep out of them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V111Test {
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

    private val three = mapOf(d12, 13 to Triple("05:50", "", "05:50=10"))
    /** the house of the farm, today [by] °C off its last days from hour [from] on */
    private fun today(by: Double, from: Int = 0, to: Int = 23) = house.map { if (it.hour in from..to) it.copy(houseC = (it.usualC ?: it.houseC) + by) else it.copy(houseC = it.usualC ?: it.houseC) }

    @Test fun theHoursByAge() {
        val w = FeedSplit.Warm(11.0, 17.0, 14.0)
        assertNull(FeedSplit.noFeed(w, FeedSplit.maxGapH(6, false))); assertEquals(FeedSplit.Warm(14.0, 16.0, 14.0), FeedSplit.noFeed(w, FeedSplit.maxGapH(9, false)))
        assertEquals(FeedSplit.Warm(13.0, 17.0, 14.0), FeedSplit.noFeed(w, FeedSplit.maxGapH(13, false))); assertEquals(w, FeedSplit.noFeed(w, FeedSplit.maxGapH(28, true))); assertEquals(FeedSplit.Warm(12.0, 17.0, 14.0), FeedSplit.noFeed(w, FeedSplit.maxGapH(25, true))); assertNull(FeedSplit.noFeed(null, 4.0))
        for (e in listOf(6.0, 11.5, 12.75, 13.0, 14.0, 16.75, 17.0, 20.0)) for (p in listOf(9.0, 14.0, 17.0, 23.0)) { val z = FeedSplit.Warm(13.0, 17.0); val t = FeedSplit.next(e, p, z, 4.0)
            assertTrue("$e $p $t", t >= e && t - e <= 8.0 && !(t >= 13.0 && t < 17.0)); if (e >= 13) assertTrue(t - e <= 4.0 + 1e-9 || t == e) }
    }

    @Test fun todayMovesItOnlyWhenItIsClear() {
        fun z(h: List<HouseDay.Hour>?) = at(13, three, h = h).noFeed
        println("PROBE farm " + z(house) + " same " + z(today(0.0)) + " +0.3 " + z(today(0.3)) + " +1.5 " + z(today(1.5)) + " -1 " + z(today(-1.0)) + " -4 " + z(today(-4.0)) + " late +2 " + z(today(2.0, 15)))
        assertEquals(FeedSplit.Warm(13.0, 17.0, 13.0), z(today(0.0))); assertEquals("a little warmer: as it was", z(today(0.0)), z(today(0.3)))
        assertTrue("a hot evening: later", z(today(1.8, 15, 19)).let { it != null && it.to > 17.0 && it.to - it.from <= 4.0 }); assertNull("a cool day: none", z(today(-5.0)))
        for (by in listOf(1.0, 1.5, 3.0)) assertEquals("a day warm all through: its peak", FeedSplit.Warm(13.0, 17.0, 13.0), z(today(by)))
        assertNull("the same all day", z(house.map { it.copy(houseC = 30.0, rh = 60.0, usualC = 30.0, usualRh = 60.0) }))
        assertNull("no sensors, no weather", z(null))
    }

    @Test fun noFeedingIsPlannedInIt() {
        for (by in listOf(0.0, 1.0, -1.0)) for (f in listOf(emptyMap(), mapOf(d12), three, mapOf(d12, 13 to Triple("05:50", "15:10", "05:50=10")), mapOf(d12, 13 to Triple("05:50", "12:30", "05:50=10")), mapOf(13 to Triple("05:50", "", "05:50=10")))) {
            val d = at(13, f, h = today(by)); val z = d.noFeed ?: continue
            for (n in 2..4) { val t = d.daySchedule(n).feeds; println("PROBE $by ${f.keys} $n $z " + d.modelFeedTimes(n)); t.drop(d.poured.size).forEach { assertFalse("$by $n $z $t", it >= z.from && it < z.to - 1e-6) } } }
        assertEquals("the bags stay", at(13, three, h = today(0.0)).dayBags, at(13, three, h = today(2.0)).dayBags, 0.0)
        assertEquals(listOf("05:50", "17:00"), at(13, mapOf(d12, 13 to Triple("05:50", "15:10", "05:50=10"))).modelFeedTimes(2))
        // pans empty in the warm hours before it: it starts then; while the heat still rises they are filled
        fun e(t: String) = at(13, mapOf(d12, 13 to Triple("05:50", t, "05:50=10")), h = today(0.0)).let { it.noFeed!!.from to it.modelFeedTimes(2)[1] }
        println("PROBE empty " + listOf("10:30", "11:30", "12:00", "12:30", "13:30", "16:20", "17:30").map { it to e(it) })
        // v118: the golden time stays wherever the pans ran out
        assertEquals(12.5 to "17:00", e("12:30")); assertEquals(13.0 to "17:00", e("11:30")); assertEquals("17:00", e("13:30").second); assertEquals("17:00", e("17:30").second)
    }

    @Config(qualifiers = "w360dp-h700dp-xhdpi") @Test fun itIsMarkedOnTheBar() {
        val d = at(13, three); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(10.0, d.plannedFeedings), nowH = 10.0, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}, onFeedEmpty = { _, _, _ -> }) } } }
        rule.mainClock.advanceTimeBy(1500); rule.onNodeWithTag("no_feed", useUnmergedTree = true).assertExists(); rule.onRoot().captureRoboImage("src/test/screenshots/v111_no_feed.png")
    }
}
