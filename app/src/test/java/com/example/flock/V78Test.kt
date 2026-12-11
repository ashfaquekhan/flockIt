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
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v78: no pans shut for the trays; too few bags for 2–4 feedings → by hand, the most pans the pour fills; one bags line. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V78Test {
    @get:Rule val rule = createComposeRule()
    private fun at(n: Int): OutputData { val r = KgfFlock.computed(n)
        return OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false) }

    @Test fun tooFewBagsIsByHandWithTheMostPansOn() {
        val d2 = at(2)
        assertTrue(d2.manualFeeding)
        assertTrue(d2.chosen.manual)
        // v83: the auto feeder and by hand, each 2, 3, 4 ×; by hand is the plan's pick
        assertEquals(listOf(false, false, false, true, true, true), d2.feedOptions.map { it.manual })
        assertTrue(d2.feedOptions.filter { !it.manual }.none { it.safe })
        d2.feedOptions.forEach {
            assertTrue(it.pattern.openPerLine >= 1)
            if (!it.manual) assertNotEquals("All on", it.pattern.label)   // v95: by hand the trays share the pour, every pan may be on
            assertTrue(it.pattern.openPerLine <= Math.max(1.0, it.canFill * 1.03))
        }
        assertEquals(d2.feedingsWanted.coerceIn(2, 4), d2.chosen.feedings)
        assertEquals(d2.chosen.feedings, d2.feedings)
    }

    @Test fun enoughBagsRunTheLines() {
        val safeDay = (1..30).firstOrNull { !at(it).manualFeeding }
        assertTrue("some day runs the lines", safeDay != null)
        val d = at(safeDay!!)
        assertTrue(d.chosen.safe); assertFalse(d.chosen.manual)
    }

    @Test fun theBagsSitInsideTheAgesRange() {
        for (n in listOf(2, 8, 15, 25)) { val d = at(n)
            assertTrue("day $n", d.dayBags >= d.ageFeedMinBags - 1e-9 && d.dayBags <= d.ageFeedMaxBags + 1e-9)
            assertTrue(d.comBags == null || d.comBags!! > 0)
        }
    }

    @Test fun aShortPourNeverOpensEveryPan() {
        for (n in 1..20) at(n).let { d -> d.feedOptions.filter { !it.safe && it.canFill < d.pansInArea } }.forEach {
            assertNotEquals("day $n", "All on", it.pattern.label)
            assertTrue("day $n: ${it.pattern.openPerLine} open, fills ${it.canFill}", it.pattern.openPerLine <= Math.max(1.0, it.canFill * 1.03))
        }
    }

    @Config(qualifiers = "w360dp-h1300dp-xhdpi") @Test fun day2ByHand() {
        val d = at(2)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(1800)
        rule.onNodeWithTag("feed_sign_manual", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feed_conclusion", useUnmergedTree = true).assertExists()
        // v83: auto and by hand are both chips; by hand is the one picked
        assertTrue(d.chosen.manual)
        rule.onRoot().captureRoboImage("src/test/screenshots/v78_feed_day2.png")
    }

    /** v79: the recommended choice is marked on its button, by hand too */
    @Config(qualifiers = "w360dp-h1900dp-xhdpi") @Test fun theBestIsMarkedAndThePansDrawn() {
        val d = at(3)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(1500)
        assertTrue(rule.onAllNodes(androidx.compose.ui.test.hasText("★", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        rule.onNodeWithTag("feed_pans", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v79_feed_day3.png")
    }

    @Config(qualifiers = "w360dp-h1300dp-xhdpi") @Test fun theFeedingOnDay15() {
        val d = at(15)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(5200)
        rule.onNodeWithTag("feeder_anim", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v78_feed_day15.png")
    }
}
