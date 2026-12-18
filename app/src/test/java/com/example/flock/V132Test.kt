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
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.FarmChecks
import com.example.flock.domain.Goals
import com.example.flock.domain.Probes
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
import com.example.flock.engine.CompanyStandard
import androidx.compose.ui.test.onAllNodesWithText

/** v132: the feed store's run-down to the harvest age, no checks by age, the day bar to tomorrow, no loading ahead of now. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V132Test {
    @get:Rule val rule = createComposeRule()
    private fun at(n: Int): OutputData { val r = KgfFlock.computed(n)
        return OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false) }

    @Test fun storeRunsDownByTheCompanysFeed() {
        val d = at(20)
        // the store at the end of each day adds up to what is in store now
        assertEquals(d.stockBagsTotal, d.stockByDay.last().second, 1e-6)
        // the run-down starts from the store and falls by the company's feed for the birds in the house
        assertEquals(d.stockBagsTotal, d.stockAhead.first().second, 1e-6)
        val first = (CompanyStandard.feedPerDay(CompanyStandard.duringDay(d.day)) ?: 0.0) * d.live / 1000.0 / d.bagKg
        assertEquals(d.stockBagsTotal - first, d.stockAhead[1].second, 1e-6)
        assertEquals(d.harvestAge, d.stockAhead.last().first)
        // the need by type adds up to the whole run-down
        assertEquals(d.stockAhead.first().second - d.stockAhead.last().second, d.needToHarvest.values.sum(), 0.5)
        // runs out on the first day the run-down reaches nothing
        d.stockOutDay?.let { o -> assertTrue(d.stockAhead.first { it.first == o }.second <= 0) }
    }

    @Test fun noChecksByAge() {
        val d = at(9)
        assertTrue(d.checksByAge.isNotEmpty())
        assertTrue(d.checksAll.none { c -> d.checksByAge.any { it.id == c.id } })
    }

    @Test fun dayBarAndTabs() {
        assertEquals(1, com.example.flock.ui.DAYS_AHEAD)
        assertTrue(com.example.flock.ui.FlockNavTab.values().none { it.name == "TASKS" })
        assertTrue(com.example.flock.ui.LOAD_GRACE_MS in 1..15 * 60_000L)
    }

    @Config(qualifiers = "w390dp-h1700dp-xhdpi") @Test fun stockCard() {
        val d = at(20)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) { com.example.flock.ui.screens.StockBlock(d) } } }
        rule.mainClock.advanceTimeBy(800)
        rule.onNodeWithTag("stock_chart").assertExists()
        rule.onAllNodesWithText("To harvest")[0].assertExists()
        rule.onRoot().captureRoboImage("src/test/screenshots/v132_stock.png")
    }
}
