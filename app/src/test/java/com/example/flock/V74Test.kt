package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.example.flock.data.FlockCalc
import com.example.flock.data.LiftLap
import com.example.flock.data.formatLiftLaps
import com.example.flock.data.lameLifted
import com.example.flock.data.parseLiftLaps
import com.example.flock.domain.Congestion
import com.example.flock.notify.FarmAlarms
import com.example.flock.ui.screens.LiftSection
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.StaleVeil
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v74: lame birds, crowding, raw feed bags, the watch card's flock line, old data veiled. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V74Test {
    @get:Rule val rule = createComposeRule()

    @Test fun aLameLiftingIsMarkedAndOldPhonesReadItsBirds() {
        val laps = listOf(LiftLap("20:00", 2000, 6000.0), LiftLap("21:00", 40, 60.5, lame = true))
        val s = formatLiftLaps(laps)
        assertEquals("20:00=2000:6000;21:00=40:60.5:L", s)
        val back = parseLiftLaps(s)
        assertEquals(laps, back)
        // a lap without the mark is a plain one
        assertFalse(parseLiftLaps("08:00=10:20").single().lame)
    }

    @Test fun lameBirdsStayInTheHouseUntilLifted() {
        val plain = KgfFlock.rows(lastDay = 20, upTo = 19)
        val lame = plain.map { if (it.dayNumber == 10) it.copy(lameSeparated = 40) else it }
        fun calc(r: List<com.example.flock.data.DailyDataEntity>) = FlockCalc.compute(KgfFlock.flock, KgfFlock.farm, KgfFlock.config, r, KgfFlock.kgOf)
        val a = calc(plain).first { it.dayNumber == 15 }; val b = calc(lame).first { it.dayNumber == 15 }
        assertEquals(a.liveBirds, b.liveBirds)
        assertEquals(a.cumMortPct!!, b.cumMortPct!!, 1e-9)
        // lifted as lame: out of the house, and counted as lame lifted
        val lifted = lame.map { if (it.dayNumber == 12) it.copy(birdsLifted = 30, weightLifted = 15.0, liftLaps = "20:00=30:15:L") else it }
        val c = calc(lifted).first { it.dayNumber == 15 }
        assertEquals(a.liveBirds - 30, c.liveBirds)
        assertEquals(30, lifted.sumOf { it.lameLifted })
        val r = calc(lifted)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.first { it.dayNumber == 15 }, r, KgfFlock.feedTypes, null, emptyList(), false, false)
        assertEquals(40, d.lameTD); assertEquals(30, d.lameLiftedTD); assertEquals(10, d.lameInPen)
        assertEquals(40 * 100.0 / d.entryBirds, d.lamePct, 1e-9)
    }

    @Test fun theCapIsTheSeasonLessTheDaysHeatAndTheFarmsOwn() {
        assertEquals(36.0, Congestion.cap("Winter", 28.0, 60.0, null, null), 1e-9)
        assertEquals(31.0, Congestion.cap("Monsoon", 32.0, 90.0, null, null), 1e-9)   // 33 − 1 (heat) − 1 (humid)
        assertEquals(34.4, Congestion.cap("Winter", 28.0, 60.0, 34.4, 38.97), 1e-9)
        assertEquals(25.0, Congestion.cap("Summer", 45.0, 50.0, null, null), 1e-9)      // heat takes at most 5
    }

    /** Batch 2 as the farm had it: deaths doubled at 34–37 kg/m² on days 38–40 and fell back after the day-40 lifting. */
    @Test fun theFarmsOwnCapIsLearnedFromWhereDeathsDoubled() {
        val usual = (14..37).map { Congestion.PastDay(it, 15200, 5, 0, 15.0 + (it - 14) * 0.75) }
        val up = listOf(Congestion.PastDay(38, 14150, 11, 0, 34.4), Congestion.PastDay(39, 14139, 12, 0, 35.6), Congestion.PastDay(40, 14127, 12, 1901, 36.9))
        assertEquals(34.4, Congestion.learn(usual + up)!!, 1e-9)
        // one bad day is not enough
        assertNull(Congestion.learn(usual + up.take(1)))
    }

    @Test fun daysBeforeCrowdingAndBirdsToLift() {
        // 14,000 birds of 2.6 kg on 1,083 m² (33.6 kg/m²), growing 90 g a day, cap 36
        val o = Congestion.outlook(14000, 2600.0, 1083.0, 36.0, 0.04, { w, n -> w + 90.0 * n }, null, null)!!
        assertEquals(14000 * 2.6 / 1083, o.nowKgM2, 1e-9)
        assertEquals(3, o.daysLeft)                       // 33.6, 34.7, 35.9, then 37.0 on day 3
        // stay 1 kg/m² under the cap for 3 days: the floor holds 35 × 1083 / 2.87 birds then
        val birds3 = 14000 * Math.pow(1 - 0.0004, 3.0)
        assertEquals(Math.ceil(birds3 - 35.0 * 1083 * 1000 / 2870.0).toInt(), o.lift3)
        assertTrue(o.lift7 > o.lift3)
        assertFalse(o.deathsUp)
        // deaths doubled near the cap: thin to under today's density
        val up = Congestion.outlook(14000, 2600.0, 1083.0, 36.0, 0.04, { w, n -> w + 90.0 * n }, 0.085, 0.035)!!
        assertTrue(up.deathsUp)
        assertTrue(up.lift3 > o.lift3)
        // an empty house has no outlook
        assertNull(Congestion.outlook(0, 2600.0, 1083.0, 36.0, 0.04, { w, _ -> w }, null, null))
    }

    @Test fun bagsToUseAreTheRawNeedAndTheAutoFeederPoursTheSame() {
        val r = KgfFlock.computed(30)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        assertTrue(d.needBags > 0)
        assertTrue("never more than a quarter from the plan", d.needBags in d.giveBags * 0.75..d.giveBags * 1.25 + 1e-9)
        assertTrue("not rounded up to whole bags", d.needBags <= d.dayBags + 1e-9 || d.needBags % 1.0 != 0.0)
    }

    @Test fun theWatchCardSaysTheSettingsAndTheFlock() {
        val r = com.example.flock.data.SensorReadingEntity("s", 1_764_658_920L, "ok", avgTemp = 29.84, targetTemp = 31.0, humidity = 64.0, targetHum = 60.0)
        assertTrue(FarmAlarms.watchLine(r).startsWith("29.8 °C set 31.0 · 64 % set 60 · "))
        assertEquals("d12 · 0.418 kg · 15,890 birds · 0.94 % dead", FarmAlarms.flockLine(12, 418.0, 15890, 0.94))
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun crowdingAndAnOldSheetVeiled() {
        val r = KgfFlock.computed(38)
        val d = OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false)
        val c = d.crowd(34.4)
        assertNotNull(c)
        rule.setContent {
            MyApplicationTheme(darkTheme = true) {
                Column(Modifier.background(Color(0xFF14181B)).verticalScroll(rememberScrollState()).padding(8.dp)) {
                    LiftSection(d, null, 34.4)
                    StaleVeil("Sheet 08:10 · 2 h 5 min") { Text("old numbers", color = Color.White) }
                }
            }
        }
        rule.onNodeWithTag("crowd_density").assertIsDisplayed()
        rule.onNodeWithTag("crowd_strip").assertIsDisplayed()
        rule.onNodeWithTag("stale_veil").assertIsDisplayed()
        rule.onRoot().captureRoboImage("src/test/screenshots/v74_crowding.png")
    }
}
