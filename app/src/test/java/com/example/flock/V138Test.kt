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
import com.example.flock.domain.FeedSplit
import com.example.flock.domain.HouseDay
import com.example.flock.notify.CheckNotify
import com.example.flock.notify.FarmAlarms
import com.example.flock.data.SensorReadingEntity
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

/** v138: 2 h at most before the day's first feeding, 5 h empty a day without heat, and the house under its target with the pans empty. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V138Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val house = houseAt(0.0)
    private fun houseAt(under: Double, top: Double = 3.0) = (0..23).map { h -> val c = if (under > 0) 26.5 - under else 26.0 + top * kotlin.math.sin((h - 9) / 24.0 * 6.28); HouseDay.Hour(h, c, 55.0, 22.0, h < 10, 26.5, c, 55.0, 26.5) }
    /** [night]: when the pans of the last night ran empty ("" = not entered) */
    private fun at(day: Int, night: String, today: String = "", later: String = "", empty: String = "", h: List<HouseDay.Hour> = house, c: FeedChoice = FeedChoice()): OutputData {
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            updatedAt = java.time.LocalDate.parse("2026-11-30").plusDays(d + 1L).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() - 60_000,
            mortality = if (d in 1..day) 15 else 0, feedBagsUsed = if (d in 1..day) 2.0 + d * 1.35 else 0.0, feedUsedType = "B1",
            w1 = if (d in 1..day) PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (d in 1..day) 50 else null,
            feedLoadedAt = if (d == day) today else if (d >= 12) "05:30" else "", feedings = if (d == day) later else if (d >= 12) "05:30=${d * 0.5};16:00=${d * 0.8}" else "",
            pansEmptyAt = if (d == day) empty else if (d == day - 1) (if (night.isEmpty()) "11:30" else "11:30;16:00>$night") else if (d >= 12) "11:30;16:00>03:30" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = h)
    }
    private fun h(t: String) = t.split(":").let { it[0].toInt() + it[1].toInt() / 60.0 }

    @Test fun theFirstFeedingWaitsTwoHoursAtMost() {
        for (t in listOf("04:30", "03:30", "03:18", "02:00", "01:00", "00:20")) {
            val f = at(20, t).daySchedule(2).feeds.first()
            assertTrue("$t → $f", f - h(t) <= FeedSplit.NIGHT_WAIT_H + 1e-6 && f >= h(t) - 1e-6 && f <= 5.5 + 1e-6)
        }
        // run out late: the usual hour stays (it does not jump); run out early: 2 h after
        assertEquals(5.5, at(20, "04:30").firstH, 1e-6); assertEquals(5.25, at(20, "03:18").firstH, 1e-6); assertEquals(3.0, at(20, "01:00").firstH, 1e-6)
        // the same for tomorrow's, and the gap on the card ends there
        val d = at(20, "03:30", "05:30", "05:30=10;16:00=9", "11:30"); val f = d.daySchedule(2).feeds; val g = d.emptyHours(f).last()
        val (t, left) = d.tomorrowFirst(2, f, g); assertTrue("$g $left", g > 2.5 && left <= 2.0 + 1e-6); assertEquals(left, d.gapsToTomorrow(2, f).last(), 1e-6); assertTrue(t < f.first())
        // the farm's own hour is the farm's
        assertEquals(6.0, at(20, "01:00", c = FeedChoice(times = 2, at = listOf(6.0, 16.0))).daySchedule(2).feeds.first(), 1e-6)
    }

    @Test fun fiveHoursEmptyADayWithoutHeat() {
        assertEquals(listOf(5.0, 8.0, 8.0, 12.0), listOf(FeedSplit.dayEmptyH(4.0, false), FeedSplit.dayEmptyH(4.0, true), FeedSplit.dayEmptyH(6.0), FeedSplit.dayEmptyH(8.0)))
        val cool = at(20, "03:30", h = houseAt(0.0, 0.5)); assertTrue(cool.hotHours.isEmpty()); assertEquals(5.0, cool.dayEmptyMostH, 0.0)
        val hot = at(24, "03:30", h = houseAt(0.0, 8.0)); assertTrue(hot.hotHours.isNotEmpty()); assertEquals(8.0, hot.dayEmptyMostH, 0.0)
    }

    private fun card(d: OutputData, nowH: Double) {
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) { FeedingRows(d, d.feedOptions[d.pickedOption], nowH, { _, _, _ -> }, { _, _, _ -> }, { _, _, _ -> }) } } }
        rule.step(500)
    }
    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun theCardWarnsAtFiveHoursAndOfACoolHouse() {
        // the first one gone at 10:45, the second still to come: over 5 h empty in all; 14:00, the house 1.4 °C under its target
        val h = houseAt(1.4).map { it.copy(measured = true) }
        val d = at(20, "03:30", "05:30", "05:30=9", "10:45", h); val g = d.gapsToTomorrow(2, d.daySchedule(2).feeds).sum(); assertTrue("$g", g > 5.25 && g < 8.0)
        card(d, 14.0)
        rule.onNodeWithTag("feed_gap_day", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("⚠ pans empty · house 1.4 °C low", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v138_card.png")
    }
    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun aHouseAtTargetSaysNothing() {
        card(at(20, "03:30", "05:30", "05:30=9", "09:30", houseAt(0.4).map { it.copy(measured = true) }), 14.0)
        rule.onNodeWithTag("feed_cold_empty", useUnmergedTree = true).assertDoesNotExist()
    }
    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun feedInThePansSaysNothing() {
        card(at(20, "03:30", "05:30", "05:30=9", "", houseAt(1.4).map { it.copy(measured = true) }), 7.0)
        rule.onNodeWithTag("feed_cold_empty", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test fun sinceWhenThePansAreEmpty() {
        val d = at(20, "03:18"); assertNull(d.emptySince(3.0)); val (a, seen) = d.emptySince(4.5)!!; assertEquals(3.3, a, 1e-6); assertTrue(seen)
        // loaded since: not empty; seen empty again: from then
        assertNull(at(20, "03:18", "04:30", "04:30=14").emptySince(5.0))
        assertEquals(11.5 to true, at(20, "03:18", "05:30", "05:30=10", "11:30").emptySince(13.0))
        // the last night's not entered: only expected, and not for longer than 4 h
        val x = at(20, ""); val out = x.pansOutNightH!! - 24; assertFalse(x.emptySince(out + 1)!!.second); assertNull(x.emptySince(out + 5)); assertNull(x.emptySince(out - 0.1))
    }

    private val now = 1_797_700_000L
    private fun r(min: Int, t: Double, set: Double = 25.0) = SensorReadingEntity("s", now - min * 60, "ok", avgTemp = t, targetTemp = set)
    @Test fun theNoticeNeedsBothAndNotOneDip() {
        val cold = (0..20 step 2).map { r(it, 23.7) }
        val a = FarmAlarms.coolEmpty(cold, now, 3.3 to true)!!; assertEquals("House 1.3 °C under target · empty since 03:18", a.text)
        assertEquals("House 1.3 °C under target · expected empty 23:30", FarmAlarms.coolEmpty(cold, now, -0.5 to false)!!.text)
        assertNull("feed in the pans", FarmAlarms.coolEmpty(cold, now, null))
        assertNull("one dip", FarmAlarms.coolEmpty((0..20 step 2).map { r(it, if (it == 0) 22.0 else 25.2) }, now, 3.3 to true))
        assertNull("0.9 under", FarmAlarms.coolEmpty((0..20 step 2).map { r(it, 24.1) }, now, 3.3 to true))
        assertNull("old readings", FarmAlarms.coolEmpty(cold, now + 3600, 3.3 to true))
        val t = java.time.LocalDateTime.of(2026, 12, 20, 3, 30)
        assertEquals(3.5, CheckNotify.hoursInto("2026-12-20", t)!!, 1e-6); assertEquals(27.5, CheckNotify.hoursInto("2026-12-19", t)!!, 1e-6); assertNull(CheckNotify.hoursInto("2026-12-18", t))
    }
}
