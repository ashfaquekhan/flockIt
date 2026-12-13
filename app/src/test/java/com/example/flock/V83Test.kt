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
import com.example.flock.domain.PanSeries
import com.example.flock.network.ViewPrefs
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.withBarricades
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

/** v83: the farm picks the feedings (auto or by hand, 2, 3 or 4 a day) and spread or even pans; the plan follows. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V83Test {
    @get:Rule val rule = createComposeRule()
    private fun at(n: Int, c: FeedChoice = FeedChoice()): OutputData { val r = KgfFlock.computed(n)
        return OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false, c) }

    @Test fun thePlanOpensTheMostPans() {
        // v112: the first day whose bags still get to the sensor past enough pans (day 5 before: its feed had nothing to spare)
        val n = (5..20).first { k -> withBarricades(at(k), 0.0, 200.0).feedOptions.any { it.safe && !it.manual } }; assertTrue("day $n", n <= 12)
        val d = withBarricades(at(n), 0.0, 200.0)
        val auto = d.feedOptions.filter { !it.manual }
        val hand = d.feedOptions.filter { it.manual }
        assertEquals(listOf(2, 3, 4), auto.map { it.feedings })
        assertEquals(listOf(2, 3, 4), hand.map { it.feedings })
        // fewer feedings, more pans: 2 × keeps the most pans on, and it is the plan's own pick
        assertTrue(!d.chosen.manual && d.chosen.feedings == 2)
        assertTrue(auto[0].pattern.openPerLine > auto[2].pattern.openPerLine)
        println("PROBE d5 0-200 " + d.feedOptions.joinToString { "${if (it.manual) "hand" else "auto"} ${it.feedings}x ${it.pattern.label} ${it.pattern.openPerLine} safe=${it.safe}" })
    }

    @Test fun theFarmsPickIsFollowed() {
        val d4 = at(5, FeedChoice(hand = false, times = 4))
        assertEquals(4, d4.chosen.feedings); assertTrue(!d4.chosen.manual)
        assertEquals(d4.chosen.pattern, d4.feedPattern)
        val h3 = at(5, FeedChoice(hand = true, times = 3))
        assertEquals(3, h3.chosen.feedings); assertTrue(h3.chosen.manual && h3.manualFeeding)
        // the pick goes back to a choice as it was made
        assertEquals(FeedChoice(true, 3, false), h3.choiceOf(h3.pickedOption))
        // grown birds have no by-hand option: the times are kept, by the auto feeder
        val g = at(30, FeedChoice(hand = true, times = 3))
        assertTrue(g.feedOptions.none { it.manual })
        assertEquals(3, g.chosen.feedings)
    }

    @Test fun evenPansOnly() {
        assertTrue(PanSeries.isEven(1, 0) && PanSeries.isEven(7, 1) && PanSeries.isEven(1, 3))
        assertTrue(!PanSeries.isEven(3, 4) && !PanSeries.isEven(2, 3))
        listOf(0.0 to 150.0, 0.0 to 200.0, 100.0 to 299.0).forEach { (a, b) ->
            val d = withBarricades(at(5, FeedChoice(even = true)), a, b)
            assertTrue(d.patterns.all { PanSeries.isEven(it.on, it.off) })
            assertTrue(d.feedOptions.all { PanSeries.isEven(it.pattern.on, it.pattern.off) })
            println("PROBE even $a-$b " + d.feedOptions.joinToString { "${if (it.manual) "hand" else "auto"} ${it.feedings}x ${it.pattern.label} ${it.pattern.openPerLine}" })
        }
        val g = at(30, FeedChoice(even = true))
        assertTrue(PanSeries.isEven(g.feedPattern.on, g.feedPattern.off))
    }

    @Test fun theChoiceIsKeptAsText() {
        listOf(FeedChoice(), FeedChoice(true, 2, true), FeedChoice(false, 4, false), FeedChoice(null, 3, true)).forEach {
            assertEquals(it, ViewPrefs.decodeFeedChoice(ViewPrefs.encodeFeedChoice(it)))
        }
        assertEquals(FeedChoice(), ViewPrefs.decodeFeedChoice(null))
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun day5Even() = shot(FeedChoice(hand = false, times = 2, even = true), "v83_feed_day5_even")
    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun day5Spread4() = shot(FeedChoice(hand = false, times = 4), "v83_feed_day5_spread_4x")

    private fun shot(c: FeedChoice, name: String) {
        val d = withBarricades(at(5, c), 0.0, 200.0)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, needs, onBarricades = { _, _, _, _ -> }, onEven = {})
        } } }
        rule.mainClock.advanceTimeBy(1800)
        rule.onNodeWithTag("feed_auto", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feed_manual", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("pans_style_even", useUnmergedTree = true).assertExists()
        rule.onNodeWithTag("feedings_pick_${d.pickedOption}", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/$name.png")
    }
}
