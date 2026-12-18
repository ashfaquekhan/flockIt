package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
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
import com.example.flock.ui.screens.EntriesScreen
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performTextInput
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v130: the Feed card's loadings (with their hours) and the Entry page's bags (a day's total) don't move each other's times. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V130Test {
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

    private val fed = mapOf(13 to Triple("05:50", "15:10;18:00>05:30", "05:50=10;18:00=11"),
        14 to Triple("06:10", "13:00;16:00>23:00;23:30>06:00", "06:10=8;16:00=8;23:30=7"), 15 to Triple("07:00", "13:30;16:25>06:30", "07:00=8;16:25=16"),
        16 to Triple("06:45", "13:25;16:50>05:40", "06:45=10;16:50=15.5"), 17 to Triple("06:10", "14:00;16:45>01:50", "06:10=13;16:45=13"),
        18 to Triple("02:40", "", "02:40=14"))
    /** the sheet's days to [n]; [entered]: the Entry page's bags by row (row N = day N−1's feed) */
    private fun at(n: Int, entered: Map<Int, Double> = emptyMap()): OutputData {
        val rows = (0..n).map { d -> val f = fed[d]; DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = entered[d] ?: bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 50 }, n1 = g.getOrNull(d)?.let { 50 }, feedLoadedAt = f?.first ?: "", pansEmptyAt = f?.second ?: "", feedings = f?.third ?: "",
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), true, false, FeedChoice(hand = false, times = 2), houseDay = house)
    }

    @Test fun theEntryMovesNoTime() {
        // day 18 opened before yesterday's bags are entered, then with 26 (as loaded), then with 25 (a bag off): the times and the bags stay
        val before = at(18, mapOf(18 to 0.0)); val same = at(18, mapOf(18 to 26.0)); val off = at(18, mapOf(18 to 25.0))
        println("PROBE need " + before.needBags + " " + same.needBags + " " + off.needBags + " times " + before.daySchedule(2).feeds + " " + off.daySchedule(2).feeds)
        assertEquals(before.needBags, same.needBags, 1e-9); assertEquals(before.needBags, off.needBags, 1e-9)
        assertEquals(before.daySchedule(2).feeds, off.daySchedule(2).feeds)
        // v131: the loadings lead even when the entry is far off; with no loadings the entry is taken
        assertEquals(before.needBags, at(18, mapOf(18 to 34.0)).needBags, 1e-9)
    }

    @Test fun everyEmptyStretchCounts() {
        val d = at(18); val r = d.rows.first { it.dayNumber == 17 }
        val gaps = d.gapsOf(r)!!; println("PROBE gaps 17 " + gaps)
        // 14:00 → 16:45 and 01:50 → 02:40 (the night after)
        assertEquals(2.75, gaps[0], 0.02); assertEquals(50 / 60.0, gaps[1], 0.02)
        assertNull(d.gapsOf(d.rows.first { it.dayNumber == 18 }))
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun theEntryShowsTheLoadings() {
        val r = at(18).rows
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(8.dp)) {
            EntriesScreen(r.last().copy(feedBagsUsed = 0.0, feedUsedBreakdown = "", savedFields = ""), 18, "18 Dec", "17 Dec",
                listOf(FeedTypeEntity(spreadsheetId = "S", code = "B1", name = "B1", bagKg = 60.0)), com.example.flock.ui.LockStatus(isPastDay = false, isToday = true, isFuture = false, isHardLocked = false, cutoffTime = "11:00", isCutoffApproaching = false), "k130", listOf(50), emptyList(), {}, {},
                farm = farm, lastFeedType = "B1", loadedYesterday = 2 to 26.0) } } }
        rule.onNodeWithTag("feed_loaded_yesterday").assertExists()
        // v131: the loadings' bags are already in the box, nothing to tap
        rule.waitForIdle(); rule.onNodeWithText("26.0", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feed_use_loaded").assertDoesNotExist()
        rule.onRoot().captureRoboImage("src/test/screenshots/v130_entry_loaded.png")
    }
}
