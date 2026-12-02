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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v77: the first week's trays take their chicks and feed; the pans serve the rest; a short pour never opens every pan. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V77Test {
    @get:Rule val rule = createComposeRule()
    private fun at(n: Int): OutputData { val r = KgfFlock.computed(n)
        return OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false) }

    @Test fun traysFeedTheChicksAndThePansTakeOverAsTheyGo() {
        val d2 = at(2)
        assertEquals(d2.live, d2.trayBirds)                          // 150 trays, ~15,500 chicks
        d2.feedOptions.forEach { assertEquals("All shut", it.pattern.label); assertEquals(0, it.pattern.openPerLine) }
        assertEquals(d2.dayBags, d2.trayBags, 1e-9)
        val d5 = at(5)
        assertTrue(d5.trayBirds in 1 until d5.live)
        assertEquals(d5.dayBags * d5.panBirds / d5.live, d5.panBags, 1e-9)
        assertTrue(d5.chosen.pattern.openPerLine in 1 until d5.pansInArea)
        val d12 = at(12)
        assertEquals(0, d12.trayBirds); assertEquals(d12.dayBags, d12.panBags, 1e-9)
    }

    @Test fun aShortPourNeverOpensEveryPan() {
        for (n in 1..20) at(n).feedOptions.filter { !it.safe }.forEach {
            assertNotEquals("day $n", "All on", it.pattern.label)
            assertTrue("day $n: ${it.pattern.openPerLine} open, fills ${it.canFill}", it.pattern.openPerLine <= Math.max(1.0, it.canFill * 1.03))
        }
    }

    @Config(qualifiers = "w360dp-h1300dp-xhdpi") @Test fun day2TheTraysFeed() {
        val d = at(2)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithTag("feed_trays", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v77_feed_day2.png")
    }

    @Config(qualifiers = "w360dp-h1300dp-xhdpi") @Test fun theFeedingOnDay11() {
        val d = at(11)
        val needs = d.needsAt(12.0, d.plannedFeedings)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.recommendedOption, {}, needs, onBarricades = { _, _, _, _ -> })
        } } }
        rule.mainClock.advanceTimeBy(5200)
        rule.onNodeWithTag("feeder_anim", useUnmergedTree = true).assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v77_feed_day11.png")
    }
}
