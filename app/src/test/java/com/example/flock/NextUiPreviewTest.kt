package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FeedTypeEntity
import com.example.flock.data.FlockEntity
import com.example.flock.engine.CompanyStandard
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.network.HourPoint
import com.example.flock.network.WeatherResult
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.PI
import kotlin.math.sin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import com.example.flock.data.SensorReadingEntity
import com.example.flock.ui.LockStatus
import androidx.compose.ui.graphics.Color

/** next-ui branch: the regrouped page as the app draws it — the whole page, the first screen, and the entry form. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NextUiPreviewTest {
    init { com.example.flock.ui.screens.OutputThreads.dispatcher = kotlinx.coroutines.Dispatchers.Unconfined; com.example.flock.ui.screens.OutputThreads.settleMs = 0 }
    @get:Rule val rule = createComposeRule()

    private val farm = FarmEntity(spreadsheetId = "t", feedBagKg = 50.0, feederLines = 4, feederLineBags = 3, pansPerFeederLine = 60,
        manualFeeders = 150, manualDrinkers = 180, nipplesPerLine = 290, godownBags = 600.0, heightFt = 7.5, fanCount = 10, padAreaFt2 = 720.0, padLayout = "side",
        sensorSetup = "1,1,65.0,1.20;2,0,56.1,0.50;3,1,220.0,1.10;4,0,130.8,0.50", timeZone = "Asia/Kolkata")
    private val flock = FlockEntity(spreadsheetId = "t", flockId = "F", name = "F", startDate = "2026-11-18", birdsPlaced = 15700, receptionMort = 40)
    private val feedTypes = listOf(
        FeedTypeEntity(spreadsheetId = "t", code = "B1", name = "Starter", bagKg = 50.0, sortOrder = 1),
        FeedTypeEntity(spreadsheetId = "t", code = "B2", name = "Grower", bagKg = 50.0, sortOrder = 2),
        FeedTypeEntity(spreadsheetId = "t", code = "B3", name = "Finisher", bagKg = 50.0, sortOrder = 3)
    )
    private fun date(d: Int) = java.time.LocalDate.parse("2026-11-18").plusDays(d.toLong()).toString()

    private fun open(d: Int) = if (d >= 11) 1.0 else 0.3 + 0.7 * d / 11.0

    private fun rows(upTo: Int): List<DailyDataEntity> {
        val placed = 15700
        var live = placed - 40
        return (0..upTo).map { d ->
            val mort = if (d == 0) 0 else (live * CompanyStandard.dailyMortPct(d) * 1.2 / 100).toInt()
            live -= mort
            val sampled = (d % 3 == 0 || d == 7) && d > 0
            val bw = (CompanyStandard.bw(d) ?: 42.0) * 0.97
            val fcr = CompanyStandard.fcr(d)?.let { it * 1.03 }
            val bags = if (d >= 1) (CompanyStandard.feedPerDay(d - 1) ?: 13.0) * 1.04 * live / 1000.0 / 50.0 else 0.0
            val code = CompanyStandard.feedPhase(maxOf(1, d - 1))
            val feed = CompanyStandard.feedForWeight(bw) * live / 1000.0
            DailyDataEntity(
                spreadsheetId = "t", flockId = "F", dayNumber = d, date = date(d),
                mortality = mort, liveBirds = live,
                w1 = if (sampled) bw * 20 * 0.95 else null, n1 = if (sampled) 20 else null,
                w2 = if (sampled) bw * 20 * 1.04 else null, n2 = if (sampled) 20 else null,
                w3 = if (sampled) bw * 20 else null, n3 = if (sampled) 20 else null,
                avgWeight = if (sampled) bw else null, sampleEntered = sampled, projected = !sampled, cv = if (sampled) 8.4 else null,
                weightAge = PhysiologicalEngine.weightAgeFromBW(bw, "Ross308"),
                idealWeight = PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308"),
                fcr = if (d >= 3) fcr else null,
                cFcr = if (d >= 3 && fcr != null) PhysiologicalEngine.computeCorrectedFcr(bw / 1000, fcr) else null,
                cumMortPct = (placed - live) * 100.0 / placed, livability = live * 100.0 / placed,
                maxMortPct = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_MAXMORT_BY_AGE, d.toDouble()),
                feedBagsUsed = bags, feedUsedType = code, feedUsedBreakdown = if (bags > 0) "$code=$bags" else "",
                feedRecB1 = when (d) { 0 -> 200.0; 10 -> 450.0; 21 -> 420.0; else -> 0.0 },
                feedTypeB1 = when (d) { 10 -> "B2"; 21 -> "B3"; else -> "B1" },
                totalFeedKg = feed, feedPerBird = feed * 1000 / live,
                totalWaterL = feed * 1.8, waterPerBird = feed * 1.8 * 1000 / live, waterHighL = feed * 1.8 * 1.18, waterLowL = feed * 1.8 * 0.85,
                drinkerFlowLHrLine = feed * 1.8 / 5 / 16, drinkerPressureIn = 8.0,
                densityKgM2 = live * bw / 1000 / (299 * 39 * 0.0929 * open(d)), ftPerBird = 299.0 * 39 * open(d) / live, minFtPerBird = 0.8, occupiedFt2 = 299.0 * 39 * open(d),
                barricadeFt = if (open(d) < 1.0) (299 * open(d)).toInt() else 0,
                setTemp = 24.0, tempIdeal = 24.0, tempMin = 22.5, tempMax = 25.5, rhIdeal = 60.0, lightHours = 18.0,
                measuredNh3 = if (d == 24) 12.0 else null, dieselCansUsed = if (d % 2 == 0) 1.5 else 0.0
            )
        }
    }

    private val weather = WeatherResult(tempC = 30.5, rhPercent = 74.0, windKmh = 9.0, locationName = "Test", isLive = true)
    private val hourly = (0 until 48).map { h ->
        val day = if (h < 24) date(24) else date(25)
        val t = 28.0 + 4.0 * sin(PI * ((h % 24) - 9) / 12)
        HourPoint("${day}T${String.format("%02d", h % 24)}:00", t, 95.0 - (t - 24) * 3.5)
    }

    // the controller's own readings of 12 Dec 2026 (day 24 here)
    private val readings: List<SensorReadingEntity> = javaClass.getResource("/house_air_day.csv")!!.readText().trim().lines().drop(1).map { l ->
        val c = l.split(","); fun n(i: Int) = c[i].toDoubleOrNull()
        SensorReadingEntity("S", c[0].toLong(), "ok", flockId = "F", avgTemp = n(1), targetTemp = n(2), feltTemp = n(3), chill = n(4), humidity = n(5), ventLevel = n(6)?.toInt(), onSec = n(7)?.toInt(),
            cycleSec = n(8)?.toInt(), airM3h = n(9), heaterOn = n(10)?.toInt(), fans = c[11], pads = c[12], temps = "${c[13]};;${c[14]};;;;;", gpsTemp = n(15), gpsRh = n(16)) }

    private fun page(name: String, chip: Int? = null, advanced: Boolean = false) {
        val r = rows(24)
        com.example.flock.ui.components.ViewMode.set(androidx.test.core.app.ApplicationProvider.getApplicationContext(), advanced)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black)) {
            Box(Modifier.weight(1f)) {
                com.example.flock.ui.screens.OutputScreen(flock = flock, farm = farm, entry = r.last(), dailyRows = r,
                    feedStockSummary = com.example.flock.data.FeedStockSummary(0.0, 0.0, 0.0, emptyMap()), feedTypes = feedTypes, weather = weather, hourly = hourly,
                    isToday = false, onCloseBatch = {}, sensors = readings, latestSensor = readings.last())
                Box(Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 18.dp)) { com.example.flock.ui.components.EntryFab(com.example.flock.ui.components.EntryState.DONE) {} }
            }
            com.example.flock.ui.components.DayDots(42, 24, 25, (0..23).toSet() - 20, {})
        } } }
        rule.mainClock.advanceTimeBy(1500)
        if (chip != null) { rule.onNodeWithTag("coop_layer_$chip").performScrollTo().performClick(); rule.mainClock.advanceTimeBy(800) }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/nextui_$name.png")
    }

    @Config(qualifiers = "w390dp-h860dp-xhdpi") @Test fun firstScreen() = page("first_screen")
    @Config(qualifiers = "w390dp-h860dp-xhdpi") @Test fun airTemp() = page("air_temp", 100)
    @Config(qualifiers = "w390dp-h1300dp-xhdpi") @Test fun walkFeed() = page("walk_feed", 101)
    @Config(qualifiers = "w390dp-h15000dp-mdpi") @Test fun wholePage() = page("whole_page")
    @Config(qualifiers = "w390dp-h15000dp-mdpi") @Test fun wholePageAdvanced() = page("whole_page_advanced", advanced = true)

    /** v132: one Basic / Advanced for the page: Basic hides the own curve, the feed ladder, the pour table and the accuracy card */
    @Config(qualifiers = "w390dp-h15000dp-mdpi") @Test fun bothModes() {
        page("modes_basic")
        rule.onAllNodesWithTag("feed_ladder").assertCountEquals(0)
        rule.onAllNodesWithTag("accuracy").assertCountEquals(0)
        rule.onAllNodesWithText("own curve").assertCountEquals(0)
        org.junit.Assert.assertTrue(rule.onAllNodesWithText("ideal", substring = true).fetchSemanticsNodes().isNotEmpty())
        org.junit.Assert.assertTrue(rule.onAllNodesWithText("com ", substring = true).fetchSemanticsNodes().isNotEmpty())
        // the one switch turns the whole page to Advanced, kept on the phone
        rule.onNodeWithTag("mode_advanced").performClick(); rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("feed_ladder").assertExists()
        rule.onNodeWithTag("accuracy").assertExists()
        rule.onAllNodesWithText("own curve").assertCountEquals(1)
        org.junit.Assert.assertTrue(com.example.flock.ui.components.ViewMode.advanced(androidx.test.core.app.ApplicationProvider.getApplicationContext()))
    }

    /** v132: the Entry button: to enter, entered, changed again */
    @Config(qualifiers = "w390dp-h200dp-xhdpi") @Test fun entryButtonStates() {
        rule.setContent { MyApplicationTheme { androidx.compose.foundation.layout.Row(Modifier.fillMaxSize().background(Color.Black).padding(20.dp),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(24.dp)) {
            com.example.flock.ui.components.EntryState.values().forEach { com.example.flock.ui.components.EntryFab(it) {} } } } }
        rule.onNodeWithTag("entry_pending").assertExists(); rule.onNodeWithTag("entry_fab_done").assertExists(); rule.onNodeWithTag("entry_fab_edited").assertExists()
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/nextui_entry_states.png")
    }

    @Config(qualifiers = "w390dp-h2400dp-xhdpi") @Test fun entryForm() {
        val r = rows(24)
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black)) {
            com.example.flock.ui.components.EntryTopRow {}
            com.example.flock.ui.screens.EntriesScreen(r.last().copy(penStartFt = 20.0), 24, "12 Dec", "11 Dec", feedTypes, LockStatus(isPastDay = false, isToday = true, isFuture = false, isHardLocked = false, cutoffTime = "11:00", isCutoffApproaching = false), "k", listOf(50, 50, 50, 50, 50), emptyList(), {}, {},
                farm = farm.copy(usableLengthFt = 299.0, usableWidthFt = 39.0), loadedYesterday = 2 to 26.0)
        } } }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/nextui_entry.png")
    }
}
