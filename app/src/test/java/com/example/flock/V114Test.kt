package com.example.flock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.example.flock.ui.screens.*
import androidx.compose.foundation.layout.*
import androidx.compose.ui.test.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.flock.data.*
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedSplit
import com.example.flock.domain.HouseDay
import com.example.flock.sync.SheetSchema
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v114: the day's total is what was loaded; the slider moves only by its knob. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V114Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 4.0, feederMoveMin = 19.0, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11, 5)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0, 16.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92, 467.4)
    private val zone = java.time.ZoneId.of("Asia/Kolkata"); private val d0 = java.time.LocalDate.parse("2026-11-30")
    private val house = HouseDay.of(javaClass.getResource("/house_hours_dec.csv")!!.readText().trim().lines().drop(1).map { l -> val p = l.split(",")
        HouseDay.Reading(java.time.LocalDate.parse(p[0]).atTime(p[1].toInt(), 30).atZone(zone).toEpochSecond(), p[2].toDouble(), p[3].toDouble(), null, p[4].toDouble()) }, d0.plusDays(13), zone)!!

    /** day [n]: loaded, empty, feedings by day */
    private fun at(n: Int, fed: Map<Int, Triple<String, String, String>> = emptyMap(), c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = house): OutputData {
        val rows = (0..n).map { d -> val f = fed[d]; DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 50 }, n1 = g.getOrNull(d)?.let { 50 }, feedLoadedAt = f?.first ?: "", pansEmptyAt = f?.second ?: "", feedings = f?.third ?: "",
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = h)
    }
    private val d12 = 12 to Triple("08:30", "15:50", "08:30=8;18:30=8")
    private val d13 = 13 to Triple("05:50", "15:10", "05:50=10;17:00=8")
    private fun h(t: String) = t.split(":").let { it[0].toInt() + it[1].toInt() / 60.0 }

    private val set18 = FeedChoice(hand = false, times = 2, bags = 18.0, bagsDay = 13)
    private fun fed(s: String, c: FeedChoice = set18) = at(13, mapOf(d12, 13 to Triple("05:50", "15:10", s)), c)

    @Test fun theTotalIsWhatWasLoaded() {
        // the farm, 13 Dec: the slider at 18, then 10 and 11 loaded
        val d = fed("05:50=10;18:00=11")
        assertEquals(21.0, d.loadedSum!!, 0.0); assertTrue(d.allLoaded); assertEquals(21.0, d.totalBags, 0.0); assertEquals(18.0, d.dayBags, 0.0)
        // the pans stay as they were set for the plan
        assertEquals(at(13, mapOf(d12), set18).chosen.pattern.openPerLine, d.chosen.pattern.openPerLine)
        // less than planned, all feedings in: what was loaded
        assertEquals(16.0, fed("05:50=10;18:00=6").totalBags, 0.0)
        // one of two in: the plan still, the loaded so far known
        val one = fed("05:50=10"); assertFalse(one.allLoaded); assertEquals(18.0, one.totalBags, 0.0); assertEquals(10.0, one.loadedSum!!, 0.0)
        // a third on top counts too; one feeding with the whole day's bags is the day
        assertEquals(24.0, fed("05:50=10;12:00=6;18:00=8").totalBags, 0.0); assertEquals(19.0, fed("05:50=19").totalBags, 0.0)
        // none loaded, none on the slider: the plan's
        val none = at(13, mapOf(d12)); assertNull(none.loadedSum); assertFalse(none.allLoaded); assertEquals(none.needBags, none.totalBags, 1e-9)
    }

    /** v115: the feedings as a table, the entry of one under it, no popup. */
    @Config(qualifiers = "w360dp-h1600dp-xhdpi") @Test fun theEntryStandsInTheCard() {
        var d by androidx.compose.runtime.mutableStateOf(at(13, mapOf(d12), set18)); var now = 5.9
        var check: Triple<String?, String?, Double?>? = null; var later: Triple<String?, String?, Double?>? = null; var empty: Triple<Int, String?, String>? = null
        var h by androidx.compose.runtime.mutableStateOf(now)
        rule.mainClock.autoAdvance = false
        rule.setContent { com.example.ui.theme.MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBags = {}, onTimes = {}, nowH = h, onFeedCheck = { a, b, c -> check = Triple(a, b, c) },
                onLaterFeeding = { a, b, c -> later = Triple(a, b, c) }, onFeedEmpty = { a, b, c -> empty = Triple(a, b, c) })
        } } }
        fun tap(tag: String) { rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(300) }
        fun roots() = rule.onAllNodes(isRoot()).fetchSemanticsNodes().size
        // v125: a time is set on the round clock that pops up: sun/moon, the hour, the minutes, Save
        fun setTime(hh: Int, mm: Int) {
            tap("feedcheck_time_open"); tap(if (hh >= 12) "feedcheck_time_pm" else "feedcheck_time_am")
            fun at(i: Int) = rule.onNodeWithTag("feedcheck_time_dial").performTouchInput { val r = width * 0.4f; val a = i * Math.PI / 6
                click(androidx.compose.ui.geometry.Offset(centerX + r * kotlin.math.sin(a).toFloat(), centerY - r * kotlin.math.cos(a).toFloat())) }
            at(hh % 12); rule.mainClock.advanceTimeBy(300); at(mm / 5); rule.mainClock.advanceTimeBy(300); tap("feedcheck_time_save")
        }
        rule.mainClock.advanceTimeBy(500)
        assertEquals(1, roots()); rule.onRoot().captureRoboImage("src/test/screenshots/v115_morning.png")
        // the entry is out without a tap, at yesterday's last pans; then the first feeding: a tap on its cell
        rule.onNodeWithText("Last night, empty", useUnmergedTree = true).assertExists(); tap("feedcheck_save"); assertEquals(12, empty!!.first); assertEquals("18:30", empty!!.second)
        tap("feedcheck_loaded"); rule.onNodeWithTag("feedcheck_time", useUnmergedTree = true).assertTextEquals("05:54")
        setTime(5, 50); rule.onNodeWithTag("feedcheck_time", useUnmergedTree = true).assertTextEquals("05:50")
        val b = Math.round(d.bagsOf(0, 2) * 2) / 2.0; tap("feedcheck_bags_n_more"); tap("feedcheck_save")
        assertEquals("05:50", check!!.first); assertEquals(b + 0.5, check!!.third!!, 0.0); assertEquals(1, roots())
        // loaded: the entry goes on to its pans, then to the second feeding; a time after now can't be saved
        d = at(13, mapOf(d12, 13 to Triple("05:50", "", "05:50=10")), set18); h = 15.2; rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Feeding 1 empty", useUnmergedTree = true).assertExists()
        d = fed("05:50=10"); h = 18.0; rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("Feeding 2 loaded", useUnmergedTree = true).assertExists(); rule.onRoot().captureRoboImage("src/test/screenshots/v115_second.png")
        setTime(18, 5); rule.onNodeWithTag("feedcheck_note", useUnmergedTree = true).assertTextEquals("after now"); tap("feedcheck_save"); assertNull(later)
        setTime(18, 0); tap("feedcheck_save"); assertEquals("18:00", later!!.second); assertNull(later!!.first)
        // held, + goes on
        rule.onNodeWithTag("feedcheck_bags_n_more", useUnmergedTree = true).performTouchInput { down(center) }; rule.mainClock.advanceTimeBy(1500)
        rule.onNodeWithTag("feedcheck_bags_n_more", useUnmergedTree = true).performTouchInput { up() }; rule.mainClock.advanceTimeBy(300)
        tap("feedcheck_save"); assertTrue("${later!!.third}", later!!.third!! > d.bagsOf(1, 2) + 3)
        // all in, the last pans still to come: the entry stands at them
        d = fed("05:50=10;18:00=11"); h = 23.3; rule.mainClock.advanceTimeBy(500); assertEquals(1, roots())
        rule.onNodeWithText("Feeding 2 empty", useUnmergedTree = true).assertExists(); rule.onRoot().captureRoboImage("src/test/screenshots/v115_evening.png")
    }

    @Test fun timeStepsOfFive() {
        fun s(t: String, n: Int) = com.example.flock.ui.components.timeStepped(t, n)
        assertEquals(listOf("18:05", "17:55", "18:05", "18:00", "00:00", "23:55"), listOf(s("18:00", 1), s("18:00", -1), s("18:03", 1), s("18:03", -1), s("23:55", 1), s("00:00", -1)))
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun theCardSaysLoadedAndTheSliderNeedsItsKnob() {
        val d = fed("05:50=10;18:00=11"); val set = mutableListOf<Double?>()
        rule.mainClock.autoAdvance = false
        rule.setContent { com.example.ui.theme.MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            FeedSection(d, d.pickedOption, {}, d.needsAt(12.0, d.plannedFeedings), onBags = { set += it }, nowH = 23.3)
        } } }
        rule.mainClock.advanceTimeBy(500)
        rule.onRoot().captureRoboImage("src/test/screenshots/v114_loaded.png")
        rule.onNodeWithText("Bags loaded", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("planned 18.0 · 1,260 kg", substring = true, useUnmergedTree = true).assertExists()
        // v128: the second slider (glance) is gone from the card; the groups name its parts
        rule.onNodeWithTag("glance_bags", useUnmergedTree = true).assertDoesNotExist()
        listOf("how_much", "how", "when", "where", "numbers").forEach { rule.onNodeWithTag("group_$it", useUnmergedTree = true).assertExists() }
        rule.onNodeWithText("yours", useUnmergedTree = true).assertDoesNotExist()
        // a tap on the line, or a swipe that starts away from the knob, sets nothing
        val s = rule.onNodeWithTag("bags_slider", useUnmergedTree = true)
        s.performTouchInput { click(centerRight.copy(x = right - 40f)) }; rule.mainClock.advanceTimeBy(600)
        s.performTouchInput { swipe(centerRight.copy(x = right - 30f), center, 300) }; rule.mainClock.advanceTimeBy(600)
        assertTrue("$set", set.isEmpty())
        // from the knob it does
        // v134: once loaded the knob stands on the loaded total (its own white mark)
        val k0 = d.totalBags
        val m = bagMarksOf(d).map { it.bags } + k0; val lo = m.minOf { it }; val hi = m.maxOf { it }
        rule.onNodeWithTag("bags_loaded", useUnmergedTree = true).assertExists()
        s.performTouchInput { val pad = 14.dp.toPx(); val x = pad + ((k0 - lo) / (hi - lo)).toFloat() * (width - 2 * pad)
            swipe(center.copy(x = x), center.copy(x = if (k0 - lo > hi - k0) pad else width - pad), 400) }
        rule.mainClock.advanceTimeBy(500)
        assertEquals(1, set.size); assertTrue("$set", kotlin.math.abs(set.last()!! - k0) > 1.0)
    }
}
