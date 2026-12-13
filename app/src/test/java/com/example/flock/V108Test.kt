package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs
import kotlin.math.ln

/** v108: green is only what was entered on the day shown (or the controller reads); a day before's value is white. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V108Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.9)
    private val n = listOf(0, 20, 20, 20, 20, 20, 30, 50, 30, 40, 50, 40, 60)
    private val sept = FlockCalc.feedPast(KgfFlock.flock, KgfFlock.farm, KgfFlock.rows(42, 42), KgfFlock.kgOf)

    /** the running batch on the morning of day [day]; [w13] day 13's weighing, [fed12] day 12's bags as entered */
    private fun at(day: Int, w13: Double? = null, fed12: Double = 0.0, house: List<HouseDay.Hour>? = null, c: FeedChoice = FeedChoice()): OutputData {
        fun w(d: Int) = if (d == 13) w13 else g.getOrNull(d)
        val rows = (0..day).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 0 }, feedBagsUsed = bags.getOrElse(d) { if (d == 13) fed12 else 0.0 }, feedUsedType = "B1",
            w1 = w(d)?.let { it * n.getOrElse(d) { 50 } }, n1 = w(d)?.let { n.getOrElse(d) { 50 } },
            feedLoadedAt = if (d == 12) "08:30" else "", pansEmptyAt = if (d == 12) "15:50" else "", feedings = if (d == 12) "08:30=8;18:30=8" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = house, feedPast = listOf(sept))
    }

    /** every text drawn in the entered green */
    private fun greens(): List<String> = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult), useUnmergedTree = true).fetchSemanticsNodes().mapNotNull { n ->
        val out = mutableListOf<TextLayoutResult>(); n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(out)
        val g = com.example.ui.theme.ValuePresent
        n.config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }?.takeIf { out.any { r -> r.layoutInput.style.color == g || r.layoutInput.text.spanStyles.any { s -> s.item.color == g } } } }

    private fun page(d: OutputData) {
        val z = java.time.LocalDate.parse("2026-12-13").atTime(8, 0).atZone(java.time.ZoneId.of("Asia/Kolkata")); val view = d.nowView(z)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).verticalScroll(rememberScrollState()).padding(14.dp)) {
            com.example.flock.ui.screens.BirdsSection(d, view, null, true, {}, 8)
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(8.0, d.plannedFeedings), onBarricades = { _, _, _, _ -> }, onFeedCheck = { _, _, _ -> }, onBags = {}, onEven = {}, onTimes = {})
            com.example.flock.ui.screens.LiftSection(d, view, null)
            com.example.flock.ui.screens.TrendsSection(d)
            com.example.flock.ui.screens.StockBlock(d)
        } } }
        rule.mainClock.advanceTimeBy(1500)
        if (rule.onAllNodes(androidx.compose.ui.test.hasText("More numbers", substring = true)).fetchSemanticsNodes().isNotEmpty()) {
            rule.onNode(androidx.compose.ui.test.hasText("More numbers", substring = true)).performClick(); rule.waitForIdle(); rule.mainClock.advanceTimeBy(800) }
    }

    @Config(qualifiers = "w360dp-h1500dp-xhdpi") @Test fun nothingEnteredNothingGreen() {
        val d = at(13); assertTrue(!d.mortEntered && d.vk != com.example.flock.ui.screens.ValueKind.PRESENT)
        page(d); rule.onRoot().captureRoboImage("src/test/screenshots/v108_before_entry.png")
        assertEquals(emptyList<String>(), greens())
    }

    @Config(qualifiers = "w360dp-h1500dp-xhdpi") @Test fun enteredTurnsGreen() {
        page(at(13, 452.0, 16.0)); val g = greens()
        assertTrue(g.toString(), g.any { "452" in it })
        // the deaths are not in: the birds are still the day before's
        assertTrue(g.toString(), g.none { "15,812" in it })
    }
}
