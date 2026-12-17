package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockEntity
import com.example.flock.domain.DaySchedule
import com.example.flock.domain.HouseDay
import com.example.flock.data.feedingsWith
import com.example.flock.data.loadedBags
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedDecision.Check
import com.example.flock.domain.FeedDecision.Kind
import com.example.flock.network.ViewPrefs
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.withBags
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v102: lights never off, every feeding entered, an empty time that can't be, the next feeding first on the card. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V102Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.9, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30",
        birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92)
    /** the batch to day [n]; past day 11: not entered yet (or [entered] bags, for the last day) */
    private fun at(n: Int, entered: Double? = null, c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = null): OutputData {
        val rows = (0..n).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d,
            date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(), mortality = dead.getOrElse(d) { 0 },
            feedBagsUsed = bags.getOrElse(d) { entered ?: 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 10 }, n1 = g.getOrNull(d)?.let { 10 }) }
        val r = FlockCalc.compute(flock, farm, com.example.flock.data.ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), false, false, c, houseDay = h)
    }

    private fun today(l: String = "", e: String = "", f: String = "", c: FeedChoice = FeedChoice(), saved: String? = null, h: List<HouseDay.Hour>? = null): OutputData { val d = at(12, 14.0)
        val r = d.e.copy(feedLoadedAt = l, pansEmptyAt = e, feedings = f, updatedAt = saved?.let { java.time.ZonedDateTime.parse("2026-12-12T$it:00+05:30").toInstant().toEpochMilli() } ?: 0L)
        return OutputData(d.flock, d.farm, r, d.rows.map { if (it.dayNumber == 12) r else it }, emptyList(), null, emptyList(), true, false, c, houseDay = h) }

    /** the farm's own entry of 12 December: loaded 08:30, empty typed as 03:50 at 16:12 */
    @Test fun emptyAtNightForTheAfternoonIsNotUsed() {
        val d = today("08:30", "03:50", saved = "16:12")
        assertTrue(d.emptyTooLate(d.e)); assertNull(d.checkOf(d.e)!!.tookH)
        val ok = today("08:30", "15:50", saved = "16:20")
        assertFalse(ok.emptyTooLate(ok.e)); assertEquals(7.33, ok.checkOf(ok.e)!!.tookH!!, 0.01)
        assertEquals("due the moment they were empty", listOf("08:30", "15:50"), ok.modelFeedTimes(2))
        println("PROBE " + ok.dayBags + " " + ok.bagsOf(1, 2) + ok.modelFeedTimes(3) + ok.modelFeedTimes(4) + ok.emptyHours(ok.daySchedule(2).feeds) + ok.emptyHours(ok.daySchedule(3).feeds))
        // a real time after midnight, saved later, stands
        val n = today("20:30", "03:50", saved = "16:12").let { x -> x.e.copy(updatedAt = x.e.updatedAt + 86_400_000) }
        assertFalse(ok.emptyTooLate(n))
    }

    @Test fun theLightsAreNeverOff() {
        val d = today()
        assertEquals(24.0, d.lightH, 0.0); assertEquals(listOf("06:00", "18:00"), d.modelFeedTimes(2)); assertEquals(listOf("06:00", "14:00", "22:00"), d.modelFeedTimes(3))
        assertTrue(d.modelFeedTimes(4).last() <= "23:00"); assertTrue(d.eatShares.all { it > 0 })
        assertEquals(12.0 - 7.5, FeedDecision.gapH(Check.of("08:30", "16:00"), 2, 12)!!, 1e-9)
        // the farm's usual first feeding, from the last days
        val rows = d.rows.map { if (it.dayNumber in 9..11) it.copy(feedLoadedAt = listOf("08:30", "08:00", "09:00")[it.dayNumber - 9]) else it }
        assertEquals(listOf("08:30", "20:30"), OutputData(d.flock, d.farm, d.e, rows, emptyList(), null, emptyList(), true, false, FeedChoice()).modelFeedTimes(2))
    }

    /** the house of 11 December, the target 27.5 °C */
    private val house = listOf(27.0, 26.8, 26.4, 27.0, 27.1, 26.8, 26.7, 27.1, 27.1, 27.2, 27.4, 28.1, 29.0, 29.5, 29.5, 29.0, 27.9, 27.2, 27.1, 27.0, 26.9, 26.5, 26.3, 26.8)
        .mapIndexed { i, t -> HouseDay.Hour(i, t, 60.0, 22.0, i < 16, 27.5) }

    @Test fun feedingsLeanToTheTargetAndNeverWaitTooLong() {
        fun over(peak: Double) = { h: Double -> if (h % 24 in 12.0..16.0) peak else 0.0 }
        fun at(due: Double, peak: Double, max: Double = 2.0, early: Boolean = true) = DaySchedule.sweetHour(due, over(peak), 1.0, 23.0, max, early)
        assertEquals("no heat: where it is", 14.0, at(14.0, 0.0), 0.0); assertEquals("a small gain moves nothing", 14.0, at(14.0, 0.3), 0.0)
        assertTrue(at(15.0, 3.0) in 15.25..17.0)
        for (q in 0..92) for (peak in listOf(0.0, 1.0, 3.0, 12.0)) for (max in listOf(2.0, 3.0)) {
            val t = 1 + q * 0.25 - 0.25 + 0.25; val r = at(t, peak, max); assertTrue("$t $peak $r", r <= t + max + 1e-9 && r >= t - DaySchedule.EARLY_MAX_H - 1e-9)
            assertTrue(at(t, peak, max, false) in t - 1e-9..t + max + 1e-9) }
        // the running batch: times move to the target, the bags do not
        val a = today(h = house); val b = today()
        println("PROBE sweet " + (2..4).map { a.modelFeedTimes(it) } + a.sweetHours + " empty at 15:50: " + today("08:30", "15:50", saved = "16:20", h = house).modelFeedTimes(2))
        assertEquals(b.dayBags, a.dayBags, 0.0); assertEquals(27.5, a.targetAt(5), 0.0); assertFalse(14 in a.sweetHours); assertTrue(7 in a.sweetHours)
        for (n in 2..4) assertTrue(a.emptyHours(a.daySchedule(n).feeds).dropLast(1).all { it <= 2.25 })
    }

    @Test fun tomorrowIsNotLeftWaiting() {
        val d = today("08:30", "15:50", "15:50=8"); val gap = d.emptyHours(d.daySchedule(2).feeds).last()
        assertTrue("$gap", gap > 2); val (h, left) = d.tomorrowFirst(2, d.daySchedule(2).feeds, gap); assertTrue("$h $left", left <= 4.0 && h in 4.0..8.5)
        // and the next day itself opens with it
        val n = at(12, 14.0); val rows = n.rows.map { if (it.dayNumber == 11) it.copy(feedLoadedAt = "08:30", pansEmptyAt = "14:00", feedings = "08:30=6;14:00=6") else it }
        val t = OutputData(n.flock, n.farm, n.e, rows, emptyList(), null, emptyList(), true, false, FeedChoice())
        assertEquals(8.5, t.usualFirstH, 0.0); assertTrue("${t.firstH}", t.firstH in 4.0..8.0)
    }

    @Test fun everyFeedingCounts() {
        val d = today("08:30", "15:50", "08:30=8;16:20=6")
        assertEquals(listOf(8.5 to 8.0, 16 + 20 / 60.0 to 6.0), d.poured)
        assertEquals(listOf("08:30", "16:20"), d.modelFeedTimes(2)); assertEquals(3, d.modelFeedTimes(3).size)
        assertEquals(d.dayBags - 14, d.bagsOf(2, 3), 1e-9); assertTrue(d.modelFeedTimes(3)[2] >= "17:20")
        assertEquals("more than planned", 3, today("08:30", f = "08:30=5;12:00=5;16:00=4").modelFeedTimes(2).size)
        val r = d.e
        assertEquals("08:30=8;16:45=6", r.feedingsWith("16:20", "16:45", null)); assertEquals("08:30=8;16:20=7", r.feedingsWith("16:20", "16:20", 7.0))
        assertEquals("08:30=8", r.feedingsWith("16:20", null, null)); assertEquals("08:30=8;16:20=6;21:00=3.5", r.feedingsWith(null, "21:00", 3.5))
    }

    @Test fun theFarmsOwnTimes() {
        val own = listOf(8.0, 19.0)
        assertEquals("seen empty before it: due then", listOf("08:30", "15:50"), today("08:30", "15:50", c = FeedChoice(times = 2, at = own, atDay = 11)).modelFeedTimes(2))
        assertEquals("slid today: it stays", listOf("08:30", "19:00"), today("08:30", "15:50", c = FeedChoice(times = 2, at = own, atDay = 12)).modelFeedTimes(2))
        val c = FeedChoice(times = 2, at = own, atDay = 12); assertEquals(c, ViewPrefs.decodeFeedChoice(ViewPrefs.encodeFeedChoice(c)))
        assertEquals(own, ViewPrefs.decodeFeedChoice("-|2|0|-|8.0,19.0").at)
    }

    @Config(qualifiers = "w360dp-h1400dp-xhdpi") @Test fun theCardInOrder() {
        var d by androidx.compose.runtime.mutableStateOf(today("08:30", "03:50", saved = "16:12"))
        var check: Triple<String?, String?, Double?>? = null; var later: Triple<String?, String?, Double?>? = null; var times: List<Double>? = null
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(16.33, d.plannedFeedings), onBags = {}, onTimes = { times = it }, onFeedCheck = { l, e, b -> check = Triple(l, e, b) },
                onLaterFeeding = { o, n, b -> later = Triple(o, n, b) }, nowH = 16.5)
        } } }
        fun tap(tag: String) { rule.onNodeWithTag(tag, useUnmergedTree = true).performClick(); rule.mainClock.advanceTimeBy(600) }
        rule.mainClock.advanceTimeBy(500)
        rule.onNodeWithText("⚠ 03:50", useUnmergedTree = true).assertExists()
        // it opens on 15:50, one Save puts it right
        tap("feedcheck_empty"); rule.onNodeWithTag("feedcheck_time", useUnmergedTree = true).assertTextEquals("15:50"); rule.onNodeWithTag("feedcheck_note", useUnmergedTree = true).assertTextEquals("lasted 7 h 20 m")
        rule.onAllNodes(androidx.compose.ui.test.isRoot()).let { it[it.fetchSemanticsNodes().size - 1] }.captureRoboImage("src/test/screenshots/v102_empty_dialog.png")
        tap("feedcheck_save"); assertEquals("15:50", check!!.second)
        d = today("08:30", "15:50", saved = "16:20", h = house); rule.mainClock.advanceTimeBy(600)
        rule.onNodeWithTag("next_feeding_at", useUnmergedTree = true).assertTextEquals("Now")
        rule.onRoot().captureRoboImage("src/test/screenshots/v102_card.png")
        // the next one loaded: now, with the plan's bags standing there
        tap("feed_load_1"); tap("feedcheck_save"); assertNull(later!!.first); assertEquals("16:30", later!!.second); assertEquals(d.bagsOf(1, 2), later!!.third!!, 0.26)
        // three times a day: the last one slides, and is kept
        d = today("08:30", "15:50", "16:30=6", FeedChoice(times = 3), "16:40", house); rule.mainClock.advanceTimeBy(600)
        rule.onRoot().captureRoboImage("src/test/screenshots/v102_card_3.png")
        // v129: the pins don't move by hand any more (they follow the entries); the finger reads the hour instead
        val before = times
        rule.onNodeWithTag("feed_pins", useUnmergedTree = true).performTouchInput { swipe(androidx.compose.ui.geometry.Offset(width * 0.75f, centerY), androidx.compose.ui.geometry.Offset(width * 0.62f, centerY), 300) }
        rule.mainClock.advanceTimeBy(600); assertEquals(before, times)
        rule.onNodeWithTag("feed_scrub_at", useUnmergedTree = true).assertExists()
    }
}
