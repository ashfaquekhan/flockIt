package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.flock.ui.screens.GIcon
import com.example.flock.ui.screens.TopicAlert
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v80: the alerts drawn — sign with a pulsing ring, name, number, a bar from the reference to the number. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V80Test {
    @get:Rule val rule = createComposeRule()

    @Config(qualifiers = "w360dp-h700dp-xhdpi") @Test fun theAlertsAreDrawn() {
        val alerts = listOf(
            TopicAlert(2, "Mortality 4.10% · company 2.80%", GIcon.MORTALITY, "Mortality", 4.1, 2.8, unit = "%", dec = 2),
            TopicAlert(2, "Density over the cap", GIcon.DENSITY, "Density", 38.2, 34.0, "cap", "kg/m²", act = "open the barricade"),
            TopicAlert(2, "Ammonia 26 ppm · critical", GIcon.AMMONIA, "Ammonia", 26.0, 20.0, "critical", "ppm", 0),
            TopicAlert(2, "Godown over capacity", GIcon.BAGS, "Godown", act = "over capacity"))
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.AlertList(alerts)
        } } }
        rule.mainClock.advanceTimeBy(1300)
        assertEquals(4, rule.onAllNodesWithTag("alert_tile", useUnmergedTree = true).fetchSemanticsNodes().size)
        rule.onRoot().captureRoboImage("src/test/screenshots/v80_alerts.png")
    }
}
