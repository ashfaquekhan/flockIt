package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import com.example.flock.data.ConfigEntity
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedNeed
import com.example.flock.domain.HouseDay
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.bagMarksOf
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlin.math.abs
import kotlin.math.ln
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v133: the Feed card's words, listed on a narrow phone (to keep each to a few words on one line). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class FeedWordsTest {
    private val MAX_WORDS = 40
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.9)
    private val n = listOf(0, 20, 20, 20, 20, 20, 30, 50, 30, 40, 50, 40, 60)

    private fun at(day: Int, loaded: String = "", feedings: String = ""): OutputData {
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 0 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * n.getOrElse(d) { 50 } }, n1 = g.getOrNull(d)?.let { n.getOrElse(d) { 50 } },
            feedLoadedAt = if (d == day) loaded else "", feedings = if (d == day) feedings else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, FeedChoice())
    }

    private fun shoot(day: Int, loaded: String, name: String, feedings: String = "") {
        val d = at(day, loaded, feedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(12.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(11.0, d.plannedFeedings), onBarricades = { _, _, _, _ -> }, onFeedCheck = { _, _, _ -> },
                onBags = {}, onTimes = {}, nowH = 11.0, onSplit = {}, onLaterFeeding = { _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(1500)
        val words = rule.onAllNodes(androidx.compose.ui.test.hasText("", substring = true), useUnmergedTree = true).fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.map { t -> t.text } ?: emptyList() }
        println("FEEDWORDS $name " + words.filter { it.length > 18 }.distinct().joinToString(" || "))
        rule.onRoot().captureRoboImage("src/test/screenshots/feedwords_$name.png")
        // v133: short words only: no text on the Feed card longer than this
        val long = words.filter { it.length > MAX_WORDS }
        org.junit.Assert.assertTrue(long.toString(), long.isEmpty())
    }

    @Config(qualifiers = "w360dp-h3200dp-xhdpi") @Test fun day12Loaded() = shoot(12, "06:10", "d12")
    @Config(qualifiers = "w360dp-h3200dp-xhdpi") @Test fun day5() = shoot(5, "", "d5")

    /** v134: both feedings loaded: the split stays (as loaded, ★ marked) and the loaded total is its own white mark on the bags slider */
    @Config(qualifiers = "w360dp-h3200dp-xhdpi") @Test fun allLoaded() {
        shoot(12, "02:40", "loaded", "02:40=13;17:00=14")
        rule.onNodeWithTag("feed_split_loaded", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("bags_loaded", useUnmergedTree = true).assertExists()
    }

    /** v135: one feeding loaded, one to come: the split bar is still drawn (before: no bar with one feeding left) */
    @Config(qualifiers = "w360dp-h3200dp-xhdpi") @Test fun oneLeftStillHasTheBar() {
        shoot(12, "02:40", "one_left", "02:40=13")
        rule.onNodeWithTag("feed_split_bar", useUnmergedTree = true).assertExists()
    }

    /** v135: the day bar reaches a week ahead and its periods use the calm colours */
    @Test fun dayBarReachAndCalmPeriods() {
        assertEquals(7, com.example.flock.ui.DAYS_AHEAD)
        val p = com.example.flock.ui.components.dayPeriods(42, 42)
        p.forEach { val c = it.color; assertTrue("${it.name} too dark", (c.red + c.green + c.blue) / 3 > 0.6f) }
    }
}
