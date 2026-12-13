package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.flock.domain.PanSeries
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v82: shut pans spread, the walk by age, auto and by hand both offered, the plan chart. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V82Test {
    @get:Rule val rule = createComposeRule()
    private fun at(n: Int): OutputData { val r = KgfFlock.computed(n)
        return OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false) }

    @Test fun shutPansAreSpread() {
        // 3 of 5: on off on off on — never two shut together
        assertEquals(listOf(true, false, true, false, true), (0 until 5).map { PanSeries.isOn(it, 3, 2) })
        assertEquals(1, PanSeries.maxShut(3, 2))
        assertEquals(2, PanSeries.maxShut(2, 3))
        assertEquals(0, PanSeries.maxShut(1, 0))
        assertEquals("3 of 5 on", PanSeries.label(3, 2))
        assertEquals("1 on · 2 off", PanSeries.label(1, 2))
        // every share once, in lowest terms
        assertEquals(PanSeries.ALL.size, PanSeries.ALL.map { it.first.toDouble() / (it.first + it.second) }.distinct().size)
    }

    @Test fun theWalkIsTheAgesAndTheLinesCannotReachChicks() {
        val d2 = at(2)
        assertEquals(1.5, d2.walkMaxM, 0.0)
        assertFalse(d2.linesReachAll)          // half the 9.75 ft line gap is 1.49 m already
        assertTrue(d2.manualFeeding)
        assertTrue(d2.feedOptions.filter { !it.manual }.all { d2.autoWhyNot(it) == "too far" })
        assertEquals(2.5, at(4).walkMaxM, 0.0)
        assertTrue(at(4).manualFeeding)          // v95: the lines' few full pans would be crowded
        val d4 = at((5..20).first { !at(it).manualFeeding })
        assertFalse(d4.manualFeeding)
        // v83: the plan's own pick is the safe auto option with the most pans (no longer as many feedings as the age wants)
        assertEquals(d4.feedOptions.filter { it.safe && !it.manual }.maxOf { it.pattern.openPerLine }, d4.chosen.pattern.openPerLine)
        assertTrue(d4.chosen.safe && d4.chosen.pattern.travelM <= d4.walkMaxM)
        assertTrue(d4.feedOptions.any { it.manual } && d4.feedOptions.any { !it.manual })
    }

    @Test fun pansTimesFeedingsIsTheDaysBags() {
        val d = at(5)
        d.feedOptions.filter { it.safe }.forEach { o ->
            assertTrue(o.pattern.openPerLine <= d.planBudget / o.feedings * 1.03 + 1e-9)
            assertTrue(o.pattern.openPerLine >= d.minPansSafe)
        }
        assertEquals(d.planBudget / d.minPansSafe, d.bestFeedings, 1e-9)
        assertEquals((d.bagsTubeLine + d.minPansSafe / d.pansPerBag) / d.reachShare, d.lineFillLeastBags, 1e-9)
        // the bags are what the birds need, never cut to fit the pans
        assertEquals(d.needBags, d.dayBags, 1e-9)
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun day4Feed() = shot(4, "v82_feed_day4")
    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun day2Feed() = shot(2, "v82_feed_day2")

    private fun shot(n: Int, name: String) {
        val d = at(n)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(1800)
        rule.onNodeWithTag("feed_plan_chart", useUnmergedTree = true).assertDoesNotExist()   // v94: taken off
        rule.onNodeWithTag("feed_sign_manual", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}
