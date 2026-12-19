package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.flock.data.*
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.LockStatus
import com.example.flock.ui.components.TopFlockBar
import com.example.flock.ui.components.dayPeriods
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.OutputScreen
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v136: the days to come open with their projections on a batch with no harvest day set, one calm colour on the bar, the time rail on the left */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V136Test {
    @get:Rule val rule = createComposeRule()
    private val TODAY = 19
    private val start = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).minusDays(TODAY.toLong())
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0, feederLines = 4, feederLineBags = 4,
        densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0, drinkerLines = 5, timeZone = "Asia/Kolkata")
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = start.toString(), birdsPlaced = 16016, receptionMort = 16, harvestAge = 0)
    private val g = mapOf(1 to 53.75, 5 to 131.5, 10 to 319.0, 14 to 502.2, 17 to 761.0, 19 to 899.9)
    private val entered = (0..TODAY).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = start.plusDays(d.toLong()).toString(), mortality = 10,
        feedBagsUsed = d * 1.4, feedUsedType = "B2", feedRecB2 = if (d == 2) 300.0 else 0.0, feedTypeB2 = "B2", w1 = g[d]?.let { it * 50 }, n1 = g[d]?.let { 50 }, savedFields = "W,M,F") }

    /** as the app does it: the rows made and worked out by the repository */
    private fun rows(): List<DailyDataEntity> = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<android.content.Context>(), FlockDatabase::class.java).allowMainThreadQueries().build()
        db.farmDao().insertOrUpdateFarm(farm); db.flockDao().insertFlock(flock); db.dailyDataDao().insertDailyData(entered)
        val repo = FlockRepository(db); repo.recomputeFlock("S", "F")
        assertEquals(50, repo.lastDayFor(flock, "Asia/Kolkata", entered))
        repo.dayRows("S", "F").sortedBy { it.dayNumber }.also { db.close() }
    }

    @Test fun oneRuleForTheLastDay() {
        assertEquals(50, PhysiologicalEngine.lastOpenDay(0, 0)); assertEquals(50, PhysiologicalEngine.lastOpenDay(19, 0))
        assertEquals(60, PhysiologicalEngine.lastOpenDay(30, 42)); assertEquals(70, PhysiologicalEngine.lastOpenDay(45, 42))
    }

    @Test fun everyDayTo50HasItsProjection() {
        val r = rows(); assertEquals((0..50).toList(), r.map { it.dayNumber })
        var last = 0.0
        for (day in listOf(19, 26, 30, 42, 50)) {
            val d = OutputData(flock, farm, r[day], r, emptyList(), null, emptyList(), day == TODAY)
            println("V136 day $day bw ${d.bw} live ${d.live} bags ${d.needBags}")
            assertTrue("weight on day $day", d.bw > last && d.bw < 5000); last = d.bw
            assertEquals(15800, d.live); assertTrue("bags on day $day: ${d.needBags}", d.needBags in 20.0..80.0)
        }
        // the Stock tab looks ahead without a harvest day
        val d = OutputData(flock, farm, r[TODAY], r, emptyList(), null, emptyList(), true)
        assertEquals(42, d.stockTo); assertTrue(d.needToHarvest.values.sum() > 100); assertTrue(d.stockAhead.size > 20)
    }

    /** FCR and deaths on a day to come count the feed and the deaths of every day in between (before: day 42's weight on day 19's feed) */
    @Test fun theDaysBetweenAreCounted() {
        val r = rows(); var fcr = 0.0; var live = 1e9; var lost = 0.0
        for (day in listOf(19, 20, 21, 26, 34, 42, 50)) {
            val d = OutputData(flock, farm, r[day], r, emptyList(), null, emptyList(), day == TODAY)
            val v = d.nowView(start.plusDays(day.toLong()).atTime(12, 0).atZone(java.time.ZoneId.of("Asia/Kolkata")))
            println("V136 fcr day $day ${v.fcr} live ${v.live} lost ${d.lostBefore} held ${v.held}")
            assertTrue("fcr day $day ${v.fcr}", v.fcr!! > fcr && v.fcr!! < 2.2); fcr = v.fcr!!
            assertTrue(v.live < live); live = v.live; assertTrue(d.lostBefore > lost); lost = d.lostBefore
            assertTrue("$day", "fcr" !in v.held)
            assertEquals(16000.0, live + lost, 40.0)          // the dead and the living add up to the birds started with
        }
    }

    @Test fun periodsAreShadesOfOneColour() {
        val p = dayPeriods(50, 42); assertEquals(4, p.size)
        p.forEach { assertTrue(it.name, it.color.blue > it.color.green && it.color.green > it.color.red) }
        p.zipWithNext().forEach { (a, b) -> assertTrue(a.color.red > b.color.red && a.color.red - b.color.red < 0.16f) }
    }

    private fun lock(future: Boolean) = LockStatus(isPastDay = false, isToday = !future, isFuture = future, isHardLocked = future, cutoffTime = "", isCutoffApproaching = false, lockReason = "")

    @Config(qualifiers = "w360dp-h260dp-xhdpi") @Test fun theBarReachesDay50() {
        var picked = -1
        rule.setContent { MyApplicationTheme { Box(Modifier.background(Color.Black)) { TopFlockBar("KGF", flock, 25, TODAY, "day", lock(true), null, "synced", {}, {}, { picked = it }, {}, {}, lastDay = 50) } } }
        rule.onNodeWithTag("day_slider").performTouchInput { down(Offset(width * 0.5f, height / 2f)); up() }
        assertTrue("$picked", picked in 24..26)
        rule.onNodeWithTag("day_slider").performTouchInput { down(Offset(width - 2f, height / 2f)); up() }
        assertEquals(50, picked)
        rule.onRoot().captureRoboImage("src/test/screenshots/v136_bar.png")
    }

    private fun page(day: Int) {
        val r = rows()
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black)) {
            OutputScreen(flock, farm, r[day], r, FeedStockSummary(0.0, 0.0, 0.0, emptyMap()), emptyList(), null, emptyList(), day == TODAY, {}, weatherOn = false) } } }
        // the page is worked out off the screen's thread: until it stands
        val end = System.currentTimeMillis() + 60_000
        while (rule.onAllNodes(androidx.compose.ui.test.hasTestTag("time_rail")).fetchSemanticsNodes().isEmpty() && System.currentTimeMillis() < end) { Thread.sleep(50); rule.mainClock.advanceTimeBy(100) }
        rule.mainClock.advanceTimeBy(1000)
    }

    @Config(qualifiers = "w360dp-h5000dp-xhdpi") @Test fun day42Opens() { page(42); rule.onNodeWithTag("glance").assertExists(); rule.onRoot().captureRoboImage("src/test/screenshots/v136_day42.png") }

    @Config(qualifiers = "w360dp-h780dp-xhdpi") @Test fun theRailIsOnTheLeftAndItsTimeAtTheTop() {
        page(TODAY)
        rule.onNodeWithTag("rail_time").assertDoesNotExist()
        assertEquals(0f, rule.onNodeWithTag("time_rail").getUnclippedBoundsInRoot().left.value, 0.5f)
        rule.onNodeWithTag("time_rail").performTouchInput { down(Offset(width / 2f, height * 0.75f)) }
        rule.mainClock.advanceTimeBy(400)
        rule.onNodeWithTag("rail_time").assertExists()
        assertTrue(rule.onNodeWithTag("rail_time").getUnclippedBoundsInRoot().bottom.value < 160f)
        rule.onRoot().captureRoboImage("src/test/screenshots/v136_rail.png")
        rule.onNodeWithTag("time_rail").performTouchInput { up() }
        rule.mainClock.advanceTimeBy(2500)
        rule.onNodeWithTag("rail_time").assertDoesNotExist()
    }
}
