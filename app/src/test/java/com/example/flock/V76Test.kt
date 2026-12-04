package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v76: one number for the day's bags, the pour table and the feeder drawn filling, the air chart's slider, the book's main columns. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V76Test {
    @get:Rule val rule = createComposeRule()
    private val z = java.time.ZoneId.of("Asia/Kolkata")
    private fun text(tag: String) = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text].joinToString("") { it.text }
    /** v81: read a moment by a tap on the plot (no slider): [s] seconds into the day */
    private fun tapAt(s: Float) {
        rule.onNodeWithTag("climate_canvas").performTouchInput {
            val l = 34f * density; val r = 30f * density
            click(androidx.compose.ui.geometry.Offset(l + s / 86400f * (width - l - r), height / 2f))
        }
        settle()
    }
    private fun settle(ms: Long = 400) { androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications(); rule.mainClock.advanceTimeBy(ms) }

    @Test fun oneNumberForTheDaysBags() {
        for (n in listOf(5, 15, 30)) {
            val r = KgfFlock.computed(n)
            val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
            assertEquals(d.needBags, d.dayBags, 1e-9)
            assertEquals(d.dayBags, d.planBags, 1e-9)
            d.feedOptions.forEach { o ->
                assertEquals(d.dayBags, o.bagsPerFeeding * o.feedings, 1e-9)
                assertEquals(d.dayBags / o.feedings / d.feederLines, o.bagsPerLine, 1e-9)
            }
        }
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun thePourTableAndTheFeederFilling() {
        val r = KgfFlock.computed(11)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        settle(1500)
        listOf("feed_pour", "feed_conclusion", "feed_each", "feed_line", "feed_pans", "feed_times", "feeder_anim")
            .forEach { rule.onNodeWithTag(it, useUnmergedTree = true).assertExists() }
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasText(d.modelFeedTimes(d.chosen.feedings).first()), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        assertTrue(rule.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.TestTag, "tile_hungry")).fetchSemanticsNodes().isEmpty())
        rule.onRoot().captureRoboImage("src/test/screenshots/v76_feed.png")
    }

    @Config(qualifiers = "w360dp-h900dp-xhdpi") @Test fun theChartsSliderMovesAndKeepsItsTimeWhileTheClockTicks() {
        val r = KgfFlock.computed(30)
        val e = r.last()
        val day0 = java.time.LocalDate.parse(e.date).atStartOfDay(z).toEpochSecond()
        val readings = (0 until 360).map { i ->
            val h = i * 240 / 3600.0
            SensorReadingEntity("S", day0 + i * 240L, "ok", avgTemp = e.tempIdeal + 4 * kotlin.math.sin((h - 9) / 24 * 2 * Math.PI), targetTemp = e.tempIdeal,
                humidity = 65 + 20 * kotlin.math.cos((h - 4) / 24 * 2 * Math.PI), targetHum = 60.0,
                gpsTemp = 22 + 8 * kotlin.math.sin((h - 9) / 24 * 2 * Math.PI), gpsRh = 75 - 20 * kotlin.math.sin((h - 9) / 24 * 2 * Math.PI))
        }
        val pts = com.example.flock.ui.screens.airPointsOf(readings, emptyList())
        var at by mutableLongStateOf(day0 + 15 * 3600)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Box(Modifier.fillMaxSize().background(Color.Black).padding(12.dp)) {
            com.example.flock.ui.screens.ClimateChart(pts, at, day0, e, z) } } }
        settle()
        assertEquals("15:00", text("climate_time"))
        tapAt(6 * 3600f + 30f)
        settle()
        assertEquals("06:00", text("climate_time"))
        // the live clock ticks a minute: the time read stays
        at += 60; settle()
        assertEquals("06:00", text("climate_time"))
        // the rail moved by hand (more than 10 minutes): the chart follows it
        at = day0 + 20 * 3600; settle()
        assertEquals("20:00", text("climate_time"))
        tapAt(5.5f * 3600f + 30f)
        settle()
        rule.onRoot().captureRoboImage("src/test/screenshots/screen_climate_chart.png")
        rule.onNodeWithTag("climate_pick_rh").performClick(); settle()
        rule.onNodeWithTag("climate_row_ideal").assertIsDisplayed()
        // v81: both on, one plot; GPS off leaves the house
        rule.onNodeWithTag("climate_src_gps").performClick(); settle()
        rule.onNodeWithTag("climate_row_outside").assertDoesNotExist()
        rule.onNodeWithTag("climate_src_gps").performClick(); settle()
        rule.onRoot().captureRoboImage("src/test/screenshots/v76_climate_humidity.png")
    }

    @Config(qualifiers = "w360dp-h700dp-xhdpi") @Test fun theBooksMainColumnsComeFirst() {
        val r = KgfFlock.computed(30).let { rows -> rows.map { if (it.dayNumber == 28) it.copy(lameSeparated = 6) else it } }
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        rule.setContent { MyApplicationTheme { Box(Modifier.fillMaxSize().background(Color.Black).padding(8.dp)) {
            com.example.flock.ui.screens.FlockBookCard(d) } } }
        rule.waitForIdle()
        rule.onNodeWithTag("flock_book").assertExists()
        assertEquals("6", text("book_cell_28_9"))          // Lame
        assertEquals("6", text("book_cell_30_10"))         // Lame in pen
        rule.onRoot().captureRoboImage("src/test/screenshots/v76_flock_book.png")
    }
}
