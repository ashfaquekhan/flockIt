package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import com.example.flock.ui.screens.Coop3D
import com.example.flock.ui.screens.CoopCam
import com.example.flock.ui.screens.CoopInput
import com.example.flock.ui.screens.CoopProj
import com.example.flock.ui.screens.CoopSim
import com.example.flock.ui.screens.Feel
import com.example.flock.ui.screens.FeederState
import com.example.flock.ui.screens.LightProgram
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

/** v133: birds tinted by how they feel; walk lines at three feeders. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h900dp-xhdpi")
class V133Test {
    @get:Rule val rule = createComposeRule()
    private val zone = java.time.ZoneOffset.ofHours(((11 - java.time.ZonedDateTime.now(java.time.ZoneOffset.UTC).hour + 36) % 24 - 12).coerceIn(-12, 14))
    private fun input(heat: Double = 0.0, rh: Double = 60.0, thirsty: Double? = null, panting: Double? = null) = CoopInput(
        age = 25, meanG = 1200.0, cvPct = 8.0, live = 15300, entry = 15660, stage = "grower", light = LightProgram(24.0),
        feeder = FeederState(200.0, 400.0, 6.0, 0.0, 8.0, 1_000L, 0.1),
        zoneId = zone, airC = 28.0 + heat, rhPct = rh, feelsC = 28.0 + heat, chillC = 0.0, pressurePa = 22.5,
        litterC = 28.0, litterMoist = 25.0, bodyC = 41.0, waterC = 18.0 to 21.0, waterPh = 6.0 to 6.8, travelM = 2.0,
        heatLoadC = heat, thirsty = thirsty, panting = panting)

    @Test fun feelingsFollowTheAir() {
        fun feels(a: CoopInput): Map<Feel, Int> {
            val sim = CoopSim(); sim.setup(a)
            repeat(200) { sim.update(0.05, a, 1.0) }
            return sim.birds.groupingBy { it.feel }.eachCount()
        }
        val ok = feels(input())
        val hot = feels(input(heat = 5.0, panting = 0.6))
        val cold = feels(input(heat = -5.0))
        assertTrue("an easy house: few birds hot or cold", (ok[Feel.HOT] ?: 0) + (ok[Feel.COLD] ?: 0) == 0)
        assertTrue("panting birds show hot", (hot[Feel.HOT] ?: 0) > 0)
        assertTrue("a cold house shows cold", (cold[Feel.COLD] ?: 0) > 0)
        // every bird knows its nearest pan and nipple
        val sim = CoopSim(); val a = input(); sim.setup(a); repeat(20) { sim.update(0.05, a, 1.0) }
        assertTrue(sim.birds.all { it.nearNip >= 0 })
    }

    @Test fun windowOnAHotHumidDay() {
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Box(Modifier.background(Color.Black)) { Coop3D(input(heat = 3.0, rh = 84.0, thirsty = 0.12, panting = 0.3)) } } }
        rule.mainClock.advanceTimeBy(6000)
        rule.onRoot().captureRoboImage("src/test/screenshots/v133_feel.png")
        rule.onNodeWithTag("coopWidth_2").performClick(); rule.mainClock.advanceTimeBy(4000)
        rule.onRoot().captureRoboImage("src/test/screenshots/v133_feel_quarter.png")
    }
}
