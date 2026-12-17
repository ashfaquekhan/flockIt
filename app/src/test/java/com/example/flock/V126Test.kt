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

/** v126: the empty time of every feeding (those to come too), the alarm switches saved for all phones. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V126Test {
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

    private fun hm(h: Double): String { val m = ((h * 60).roundToInt() % 1440 + 1440) % 1440; return String.format("%02d:%02d", m / 60, m % 60) }

    @Test fun everyFeedingHasAnEmptyTime() {
        // nothing loaded yet today: every planned feeding gets its expected empty time
        val d = today(null); val o = d.feedOptions[d.pickedOption]; val feeds = d.daySchedule(o.feedings).feeds
        val outs = d.emptyProjected(feeds)
        println("V126 feeds " + feeds + " outs " + outs)
        assertEquals(feeds.size, outs.size)
        assertNotNull(outs.last())
        outs.forEachIndexed { k, h -> if (h != null) assertTrue("feeding $k empties after it is loaded", h > feeds[k]) }
        // one loaded: it keeps its own expected empty, the ones after it get theirs too
        val one = today("07:00=10"); val f1 = one.daySchedule(one.feedOptions[one.pickedOption].feedings).feeds
        val o1 = one.emptyProjected(f1)
        println("V126 one " + f1 + " " + o1 + " pansOut " + one.pansOutH)
        assertEquals(one.pansOutH!!, o1[0] ?: one.pansOutH!!, 0.01)
        assertNotNull(o1.last())
    }

    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun upcomingRowsShowTheirEmpty() {
        val d = today(null); val o = d.feedOptions[d.pickedOption]
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedingRows(d, o, 4.0, { _, _, _ -> }, { _, _, _ -> }, { _, _, _ -> }) { _, _, _ -> } } } }
        val feeds = d.daySchedule(o.feedings).feeds; val outs = d.emptyProjected(feeds)
        val last = feeds.size - 1
        rule.onNodeWithTag("feed_out_$last", useUnmergedTree = true).assertTextEquals("≈ " + hm(outs[last]!!))
        rule.onRoot().captureRoboImage("src/test/screenshots/v126_empty_ahead.png")
    }

    @Test fun alarmsSavedForAllPhones() {
        val H = com.example.flock.notify.HerePrefs
        val ctx = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val s1 = H.withShared("", "F", alarms = false, alerts = true, at = 1000L)
        val s2 = H.withShared(s1, "G", alarms = true, alerts = false, at = 2000L)
        val s3 = H.withShared(s2, "F", alarms = true, alerts = false, at = 3000L)
        assertEquals(listOf("G", "F"), H.parseAll(s3).map { it.flockId })
        // another phone takes it once
        assertTrue(H.applyShared(ctx, s1)); assertFalse(H.alarms(ctx, "F")); assertTrue(H.alerts(ctx, "F"))
        assertFalse(H.applyShared(ctx, s1))
        // its own change after that stays until a newer one is saved for all
        H.setAlarms(ctx, "F", true); H.applyShared(ctx, s1); assertTrue(H.alarms(ctx, "F"))
        assertTrue(H.applyShared(ctx, s3)); assertTrue(H.alarms(ctx, "F")); assertFalse(H.alerts(ctx, "F")); assertFalse(H.alerts(ctx, "G"))
        // the farm sheet keeps it
        val f = FarmEntity(spreadsheetId = "S", alarmsAll = s3)
        assertEquals(s3, SheetSchema.kvToFarm("S", SheetSchema.farmToKV(f).map { r -> r.map { it as Any? } }, FarmEntity(spreadsheetId = "S")).alarmsAll)
    }
}
