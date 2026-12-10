package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Probes
import com.example.flock.ui.screens.OutputData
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

/** v88: the feed trim is − / + / Save on the Feed card; the probes are set in their own section, not by touching the map. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V88Test {
    @get:Rule val rule = createComposeRule()

    @Config(qualifiers = "w360dp-h900dp-xhdpi") @Test fun feedTrimStepsAndSaves() {
        var saved: Double? = null
        rule.setContent { MyApplicationTheme { Column(Modifier.background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedTrimRow(0.0) { saved = it } } } }
        rule.onNodeWithTag("feed_trim_save", useUnmergedTree = true).performClick()
        assertEquals(null, saved)                               // nothing changed: Save does nothing
        repeat(3) { rule.onNodeWithTag("feed_trim_minus", useUnmergedTree = true).performClick() }
        rule.onNodeWithTag("feed_trim_value", useUnmergedTree = true).assertTextEquals("-3 %")
        rule.onNodeWithTag("feed_trim_save", useUnmergedTree = true).performClick()
        assertEquals(-3.0, saved!!, 0.0)
    }

    @Test fun sensorsList() {
        // the v86 form reads as temperature; humidity has its own letter
        val ss = com.example.flock.domain.Sensors.parse("1,1,65.0,1.20;2,0,56.1,0.50;H1,1,150,1.0;T3,1,220,1.1")
        assertEquals(listOf("T1", "T2", "T3", "H1"), ss.map { it.name })
        assertEquals(ss, com.example.flock.domain.Sensors.parse(com.example.flock.domain.Sensors.encode(ss)))
        // two humidity sensors: H1 kept, H2 added on the house
        val two = com.example.flock.domain.Sensors.resize(ss, 'H', 2, 299.0)
        assertEquals(listOf("T1", "T2", "T3", "H1", "H2"), two.map { it.name })
        assertEquals(150.0, two.first { it.name == "H1" }.lengthFt, 0.0)
        // the switched-off T2 goes first; adding one back takes the lowest free number
        assertEquals(listOf("T1", "T3", "H1"), com.example.flock.domain.Sensors.resize(ss, 'T', 2, 299.0).map { it.name })
        assertEquals(listOf("T1", "T2", "T3", "H1"), com.example.flock.domain.Sensors.resize(com.example.flock.domain.Sensors.resize(ss, 'T', 2, 299.0), 'T', 3, 299.0).map { it.name })
        // one temperature sensor: T2 and T3 go
        assertEquals(listOf("T1", "H1"), com.example.flock.domain.Sensors.resize(ss, 'T', 1, 299.0).map { it.name })
        // the heat map takes the temperature sensors listed (off ones stay off)
        val ps = com.example.flock.domain.Sensors.probes("T1,1,65,1.2;T3,0,220,1.1;H1,1,150,1", 299.0, setOf(1, 3))
        assertEquals(listOf(1 to true, 3 to false), ps.map { it.k to it.on })
        // nothing listed: every probe that reads
        assertEquals(listOf(3), com.example.flock.domain.Sensors.probes("", 299.0, setOf(3)).map { it.k })
    }

    @Config(qualifiers = "w360dp-h1000dp-xhdpi") @Test fun batchSettingsSensors() {
        var saved: String? = null
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { com.example.flock.ui.components.BatchSettingsDialog("November2026", "T1,1,65,1.2;T3,1,220,1.1", 299.0,
            onSave = { saved = it }, onDismiss = {}) } }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("sensors_plus_H", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("sensor_on_T3", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithTag("sensor_len_H1").performTextReplacement("140"); rule.mainClock.advanceTimeBy(300)
        rule.onNodeWithTag("sensor_ht_H1").performTextReplacement("5"); rule.mainClock.advanceTimeBy(300)
        rule.onRoot().captureRoboImage("src/test/screenshots/v88_batch_settings.png")
        rule.onNodeWithTag("batch_settings_save", useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(300)
        val ss = com.example.flock.domain.Sensors.parse(saved!!)
        assertEquals(listOf("T1", "T3", "H1"), ss.map { it.name })
        assertTrue(!ss.first { it.name == "T3" }.on)
        assertEquals(140.0, ss.first { it.name == "H1" }.lengthFt, 0.0)
        assertEquals(5 / 3.28084, ss.first { it.name == "H1" }.heightM, 1e-3)   // typed in ft (v89), kept in m
    }
}
