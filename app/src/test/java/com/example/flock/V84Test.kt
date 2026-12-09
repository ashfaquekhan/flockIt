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
import androidx.compose.ui.unit.dp
import com.example.flock.domain.Ventilation
import com.example.flock.sync.FarmCheck
import com.example.flock.sync.FarmVerdict
import com.example.flock.ui.screens.AirPoint
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.PLine
import com.example.flock.ui.screens.Unconfirmed
import com.example.flock.ui.screens.airSums
import com.example.flock.ui.screens.vt
import com.example.flock.ui.screens.ValueKind
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v84: only farm sheets are farms; the lows; the inlet; the feed for the heat; ⚠ on numbers not confirmed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V84Test {
    @get:Rule val rule = createComposeRule()
    private val farmTabs = listOf("_Meta", "_Farm", "DailyData", "Flocks")

    @Test fun onlyFarmSheetsAreFarms() {
        val sheet = FarmCheck.SHEET_MIME
        assertEquals(FarmVerdict.FARM, FarmCheck.verdict(sheet, null, "FlockIt - KGF", mapOf("app" to "FlockIt"), farmTabs))
        // a folder, a file, another spreadsheet
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict("application/vnd.google-apps.folder", null, "Photos", emptyMap(), null))
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict("application/pdf", null, "settlement.pdf", emptyMap(), null))
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict(sheet, null, "Budget 2026", emptyMap(), listOf("Sheet1")))
        // backups and snapshots, by tag, by name, by _Meta
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict(sheet, mapOf("flockitKind" to "snapshot"), "KGF old", mapOf("app" to "FlockIt"), farmTabs))
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict(sheet, null, "FlockIt backup — KGF — 2026-12-05 09:04", mapOf("app" to "FlockIt"), farmTabs))
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict(sheet, null, "Copy of FlockIt - KGF", mapOf("app" to "FlockIt", "role" to "backup"), farmTabs))
        // an older farm without the marker but with the tabs; a sheet that could not be read changes nothing
        assertEquals(FarmVerdict.FARM, FarmCheck.verdict(null, null, null, emptyMap(), listOf("_Meta", "DailyData", "Flocks")))
        assertEquals(FarmVerdict.UNKNOWN, FarmCheck.verdict(null, null, null, emptyMap(), null))
        assertTrue(FarmCheck.notASheet(404) && FarmCheck.notASheet(400) && !FarmCheck.notASheet(403) && !FarmCheck.notASheet(500))
    }

    @Test fun lowsBesideTheHighs() {
        val pts = listOf(AirPoint(0, 28.0, 30.0, 22.0, 70.0, 60.0, 80.0), AirPoint(600, 31.0, 30.0, 25.0, 55.0, 60.0, 60.0),
            AirPoint(1200, 29.5, 30.0, 19.5, 62.0, 60.0, 90.0))
        val s = airSums(pts, 1200)
        assertEquals(28.0, s.houseMinC!!, 1e-9); assertEquals(55.0, s.houseMinRh!!, 1e-9)
        assertEquals(19.5, s.outMinC!!, 1e-9); assertEquals(60.0, s.outMinRh!!, 1e-9)
        assertEquals(31.0, s.houseMaxC!!, 1e-9)
    }

    @Test fun inletSpeedFromThePressure() {
        // v = 0.6 · √(2 · 22.5 / 1.2) = 3.67 m/s
        assertEquals(3.674, Ventilation.inletSpeedMs(22.5), 1e-3)
        assertEquals(0.0, Ventilation.inletSpeedMs(-3.0), 0.0)
    }

    @Test fun feedForTheHeatAndTheMark() {
        assertTrue(Unconfirmed.of(PLine("Walk to feed", vt("1", ValueKind.PREDICTED))))
        assertTrue(Unconfirmed.of(PLine("Bags to use", vt("1", ValueKind.PREDICTED), unconfirmed = true)))
        assertTrue(!Unconfirmed.of(PLine("Bags to use", vt("1", ValueKind.PREDICTED))))
        val r = KgfFlock.computed(20)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        // the plan's grams × the day's feed effect (the season's typical day without a forecast)
        assertEquals(d.e.feedPerBird * d.env!!.feedFactor, d.heatFeedPerBird!!, 1e-9)
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun feedCardWithTheMark() {
        val r = KgfFlock.computed(5)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, needs, onBarricades = { _, _, _, _ -> }, onEven = {})
        } } }
        rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("line_walk_feed", useUnmergedTree = true).assertExists()
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasText("⚠ Walk to feed", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        rule.onRoot().captureRoboImage("src/test/screenshots/v84_feed_marks.png")
    }
}
