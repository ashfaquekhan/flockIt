package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.flock.data.*
import com.example.flock.domain.*
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.graph.*
import com.example.flock.notify.*
import com.example.flock.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v140: feed factors from one list, the quiet notices from one list, the question after a feeding that lasted longer, the watch with the phone locked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V140Test {
    @get:Rule val rule = createComposeRule()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val zone = java.time.ZoneId.of("Asia/Kolkata")
    private val start = java.time.LocalDate.parse("2026-11-30")
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    /** warm 11–16 as usual; [off]: today's house above that */
    private fun usualAt(h: Int, peak: Double = 5.0) = 24.0 + peak * kotlin.math.exp(-((h - 13.5) * (h - 13.5)) / 8)
    private fun house(off: Double = 0.0, rhOff: Double = 0.0, peak: Double = 5.0) = (0..23).map { h -> val u = usualAt(h, peak); HouseDay.Hour(h, u + off, 60.0 + rhOff, 22.0, true, 24.5, u, 60.0, 24.5) }
    private fun rowsTo(day: Int, loaded: String, feedings: String, empties: String) = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), (0..day).map { d -> val date = start.plusDays(d.toLong())
        DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = date.toString(), updatedAt = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + (if (d == day) -60_000L else 6 * 3_600_000L),
            mortality = if (d in 1..day) 15 else 0, feedBagsUsed = if (d in 1..day) 2.0 + d * 1.35 else 0.0, feedUsedType = "B1",
            w1 = if (d in 1..day) PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (d in 1..day) 50 else null,
            feedLoadedAt = if (d == day) loaded else if (d >= 12) "05:30" else "", feedings = if (d == day) feedings else if (d >= 12) "05:30=${d * 0.5};16:00=${d * 0.8}" else "",
            pansEmptyAt = if (d == day) empties else if (d >= 12) "11:30;16:00>03:30" else "") }, mapOf("B1" to 60.0))
    private fun at(day: Int = 22, loaded: String = "", feedings: String = "", empties: String = "", h: List<HouseDay.Hour> = house(), ev: List<FlockEventEntity> = emptyList(), times: Int? = null): OutputData {
        val r = rowsTo(day, loaded, feedings, empties); return OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true, false, feedChoice = FeedChoice(times = times), houseDay = h, events = ev) }

    // ---- the factors ----
    @Test fun theHouseMovesTheNeedNotThePlan() {
        val plan = at(); val hot = at(h = house(2.0)); val cool = at(h = house(-1.0)); val humid = at(h = house(0.0, 25.0))
        assertEquals("as usual", 0.0, plan.feedNow!!.share, 1e-9); assertTrue(plan.feedNow!!.effects.isEmpty())
        assertTrue("${hot.feedNow!!.share}", hot.feedNow!!.share in -0.028..-0.02); assertTrue(cool.needNowBags!! > cool.needBags)
        assertTrue(humid.feedNow!!.effects.any { it.key == FeedFactors.HUMID && it.share!! < 0 })
        // the plan keeps still: bags, hours, split
        for (d in listOf(hot, cool, humid)) { assertEquals(plan.needBags, d.needBags, 1e-9); assertEquals(plan.dayBags, d.dayBags, 1e-9); assertEquals(plan.daySchedule(2).feeds, d.daySchedule(2).feeds) }
        // before day 21 no effect is proven; without readings nothing is said; a day gone by neither
        assertTrue(at(18, h = house(2.0)).feedNow!!.effects.none { it.share != null })
        val r = rowsTo(22, "", "", ""); assertNull(OutputData(nov, farm, r.last(), r, emptyList(), null, emptyList(), true).feedNow)
    }
    @Test fun aNewFactorIsOneEntry() {
        val co2 = FeedFactors.Factor("co2", "CO₂", "ammonia", "bags", -1, 1) { p -> p["co2"]?.takeIf { it > 3000 }?.let { -0.02 to "high" } }
        val n = FeedFactors.now(FeedFactors.Params(25, mapOf("co2" to 4000.0, FeedFactors.HEAT to 1.0)), FeedFactors.ALL + co2)
        assertEquals(setOf("heat", "CO₂"), n.effects.map { it.label }.toSet()); assertEquals((1 - 0.014) * (1 - 0.02) - 1, n.share, 1e-9)
        assertEquals(FeedFactors.LEAST, FeedFactors.now(FeedFactors.Params(25, mapOf(FeedFactors.HEAT to 40.0))).share, 1e-9)
        // seen, with no number claimed
        assertEquals(0.0, FeedFactors.now(FeedFactors.Params(25, mapOf(FeedFactors.COLD to 2.0, FeedFactors.WATER to 0.7, FeedFactors.MEDICINE to 1.0))).also { assertEquals(3, it.effects.size) }.share, 0.0)
        assertEquals(emptyList<String>(), FlockGraph.check())
        FeedFactors.ALL.forEach { f -> assertTrue(f.key, FlockGraph.depends.any { it.from == f.from && it.to == f.to }) }
        assertEquals(1, FlockGraph.depends.count { it.from == "heatLoad" && it.to == "bags" })
    }

    // ---- lasted longer ----
    private fun seen(day: Int, mid: Double, took: Double, ratio: Double) = FeedSplit.Seen(day, mid, 1.0, ratio, took)
    @Test fun onlyAClearlyLongerFeedingIsAsked() {
        val before = listOf(seen(15, 10.0, 6.0, 1.2), seen(16, 10.0, 6.0, 1.3), seen(17, 10.0, 6.0, 1.25))
        val f = SlowFeed.find(before + seen(18, 9.0, 11.5, 0.95), 18)!!; assertEquals(11.5 * 0.95 / 1.25, f.expectedH, 1e-6); assertEquals("03:15", f.time)
        assertNotNull("yesterday's too", SlowFeed.find(before + seen(18, 9.0, 11.5, 0.95), 19)); assertNull(SlowFeed.find(before + seen(18, 9.0, 11.5, 0.95), 20))
        assertNull("10 % is nothing", SlowFeed.find(before + seen(18, 9.0, 7.0, 1.13), 18)); assertNull("too few seen", SlowFeed.find(before.take(2) + seen(18, 9.0, 11.5, 0.95), 18))
        assertFalse("under an hour", SlowFeed.isSlow(3.9, 3.0))
    }
    @Test fun theCardFindsItAndTheAnswerEndsIt() {
        val d = at(22, "05:30", "05:30=11", "15:00"); val f = d.slowFeed!!; assertEquals("22|05:30", f.key); assertTrue("$f", f.tookH - f.expectedH > 1)
        assertNull(at(22, "05:30", "05:30=11", "11:30").slowFeed)
        val ev = FlockEvents.slowAnswer(f, SlowFeed.Answer(true, false, false, "09:30", " Tylosin "), d.slowFindings(f), "S", "F", "x", 5L, 7L)
        assertEquals(listOf("slow_feed", "medicine", "water_check"), ev.map { it.kind }); assertEquals(7L, ev[1].happenedAt)
        assertEquals("Tylosin", FlockEvents.map(ev[1].newValues)["medicineName"]); assertTrue(FlockEvents.slowAnswered(ev, f))
        assertFalse(FlockEvents.slowAnswered(ev, f.copy(fromH = 16.0)))
        assertTrue(at(23, ev = ev).feedNow!!.effects.any { it.key == FeedFactors.MEDICINE }); assertTrue(at(26, ev = ev).feedNow!!.effects.none { it.key == FeedFactors.MEDICINE })
        assertEquals(listOf("House 1.5 °C hotter than usual"), SlowFeed.findings(house(1.5), 5.5, 15.0, null)); assertTrue(SlowFeed.findings(house(), 5.5, 15.0, true).let { it[0].startsWith("House as usual") && it[1] == "Water low yesterday" })
    }
    @Config(qualifiers = "w360dp-h900dp-xhdpi") @Test fun yesOrNoForSure() {
        var got: SlowFeed.Answer? = null; var later = 0
        rule.setContent { MyApplicationTheme { SlowFeedDialog(SlowFeed.Found(18, 2.67, 11.58, 9.4), listOf("House as usual · most 28.1 °C", "Water low yesterday"), { later++ }) { got = it } } }
        rule.onNodeWithTag("slow_med_at_open").assertDoesNotExist()
        rule.onNodeWithTag("slow_med_yes").performClick(); rule.onNodeWithTag("slow_med_at_open").assertExists()
        rule.onNodeWithTag("slow_save").performClick(); assertNull("two not answered", got)
        rule.onNodeWithTag("slow_routine_no").performClick(); rule.onNodeWithTag("slow_save").performClick(); assertNull("one not answered", got)
        rule.onNodeWithTag("slow_water_yes").performClick()
        rule.onNodeWithTag("slow_dialog").captureRoboImage("src/test/screenshots/v140_why.png")
        rule.onNodeWithTag("slow_save").performClick(); assertEquals(SlowFeed.Answer(true, false, true, "", ""), got); assertEquals(0, later)
    }
    @Config(qualifiers = "w360dp-h700dp-xhdpi") @Test fun theMarksAndTheLineFit() {
        val d = at(h = house(2.0)).let { OutputData(it.flock, it.farm, it.e, it.rows, emptyList(), null, emptyList(), true, houseDay = (house(2.0)).map { h -> h.copy(houseC = h.houseC + 1) }) }
        assertTrue(bagMarksOf(d).any { it.name == "now" })
        rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            SlowFeedAsk(at(22, "05:30", "05:30=11", "15:00")) { _, _, _ -> }
            BagsSlider(d.dayBags, bagMarksOf(d), false, {}, {}) ; BagsSlider(27.0, bagMarksOf(d), true, {}, {}, own = "set" to 27.0) } } }
        rule.step(500); rule.onNodeWithTag("slow_later").performClick(); rule.step(500)
        rule.onNodeWithTag("bags_slider_box".let { "slow_feed" }).assertExists(); rule.onAllNodes(isRoot())[0].captureRoboImage("src/test/screenshots/v140_marks.png")
    }

    // ---- the notices ----
    private val noon = start.plusDays(22).atStartOfDay(zone).toEpochSecond()
    private fun readings(nowS: Long, off: Double, outOff: Double = 0.0) = (0..(80 * 30)).map { k -> val ep = nowS - k * 120L; val h = java.time.Instant.ofEpochSecond(ep).atZone(zone).hour
        SensorReadingEntity("S", ep, "ok", avgTemp = usualAt(h) + (if (k < 30) off else 0.0), targetTemp = 24.5, humidity = 60.0, gpsTemp = 20.0 + (if (k < 30) outOff else 0.0)) }.reversed()
    private fun told(h: Double, off: Double = 0.0, outOff: Double = 0.0, d: OutputData? = null): List<Pair<String, FarmNotices.Notice>> { val now = noon + (h * 3600).toLong()
        return FarmNotices.due(FarmNotices.Facts(now, readings(now, off, outOff), { d?.let { it to h } })).map { it.first.key to it.second } }
    @Test fun timeToLoadWaitsForTheHouseToCool() {
        val gone = at(22, "05:30", "05:30=11", "11:30", times = 2)                        // pans empty from 11:30; the house hot to about 16:00
        for (h in listOf(12.0, 13.0, 14.0)) assertTrue("hot at $h", told(h, d = gone).none { it.first == "load" })
        val due = gone.daySchedule(gone.chosen.feedings).feeds[1]
        val cooled = told(18.5, d = gone).single { it.first == "load" }.second; assertEquals("Pans empty, good time to load", cooled.title); assertTrue(cooled.text, cooled.text.contains("Feeding 2") && cooled.text.contains("empty since 11:30"))
        assertEquals("22|1", cooled.about)
        // hot still at the planned hour: told later, not then
        assertTrue(told(due + 0.1, off = 4.0, d = gone).none { it.first == "load" })
        // cooled early, the heat's top past: told before the planned hour
        assertTrue(told(15.0, off = usualAt(15) * -1 + 24.3, d = gone).any { it.first == "load" })
        // one feeding planned and only 11 bags of it poured: what is left is told as the next
        val one = at(22, "05:30", "05:30=11", "11:30", times = 1); assertTrue(one.allLoaded)
        val left = told(18.5, d = one).single { it.first == "load" }.second; assertTrue(left.text, left.text.contains(String.format("%.1f bags", one.dayBags - 11)))
        // feed in the pans and not due; all loaded
        assertTrue(told(9.0, off = -2.0, d = at(22, "05:30", "05:30=11", "", times = 2)).none { it.first == "load" })
        assertTrue(told(18.5, d = at(22, "05:30", "05:30=11;16:00=20", "11:30", times = 2)).none { it.first == "load" })
    }
    @Test fun hotterAndColderThanUsual() {
        assertTrue(told(9.0).isEmpty()); assertTrue(told(9.0, 1.0, 3.0).none { it.first == "house_off" || it.first == "out_off" })
        assertEquals("House hotter than usual", told(9.0, 2.0).single { it.first == "house_off" }.second.title)
        assertEquals("House colder than usual", told(9.0, -2.0).single { it.first == "house_off" }.second.title)
        assertEquals("Outside colder than usual", told(9.0, 0.0, -5.0).single { it.first == "out_off" }.second.title)
        val one = noon + 9 * 3600; assertNull("one day back is not usual", FarmNotices.usual(readings(one, 0.0).filter { it.epoch > one - 30 * 3600 }, one) { it.avgTemp })
    }
    @Test fun oneFailingRuleStopsNoOther() {
        val rules = listOf(FarmNotices.Rule("bad", 1) { error("x") }, FarmNotices.Rule("good", 1) { listOf(FarmNotices.Notice("a", "b")) })
        assertEquals(listOf("good"), FarmNotices.due(FarmNotices.Facts(0, emptyList()), rules).map { it.first.key })
        assertEquals(FarmNotices.ALL.size, FarmNotices.ALL.map { it.key }.toSet().size)
    }

    // ---- the phone locked ----
    @Test fun aStretchWithoutTheSheetIsKept() {
        val t = 1_797_700_000_000L; FarmWatch.read(ctx, t); FarmWatch.read(ctx, t + 60_000); assertNull(FarmWatch.lastGap(ctx, t + 60_000))
        FarmWatch.read(ctx, t + 3 * 3_600_000L); assertEquals(t + 60_000 to t + 3 * 3_600_000L, FarmWatch.lastGap(ctx, t + 4 * 3_600_000L)); assertNull(FarmWatch.lastGap(ctx, t + 60 * 3_600_000L))
        val am = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager)
        FarmWatch.again(ctx); FarmWatch.again(ctx); assertEquals(1, am.scheduledAlarms.size); FarmWatch.stop(ctx); assertEquals(0, am.scheduledAlarms.size)
    }
    @Test fun theWatchWorksTheDayOutWithoutTheApp() = runBlocking {
        val db = androidx.room.Room.inMemoryDatabaseBuilder(ctx, FlockDatabase::class.java).allowMainThreadQueries().build()
        try {
            db.farmDao().insertOrUpdateFarm(farm); db.flockDao().insertFlock(nov)
            // nothing entered for today yet: its row is made for the sums, not kept
            rowsTo(21, "05:30", "05:30=10;16:00=17", "11:30").forEach { db.dailyDataDao().insertOrUpdateDay(it) }
            val d = CheckNotify.liveData(ctx, db, "S", readings(noon + 5 * 3600, 0.0), today = start.plusDays(22))!!
            assertEquals(22, d.day); assertNotNull(d.houseDay); assertTrue(d.needBags > 20); assertNull(db.dailyDataDao().getDayEntry("S", "F", 22))
            assertNull("past its days", CheckNotify.liveData(ctx, db, "S", emptyList(), today = start.plusDays(400)))
        } finally { db.close() }
    }
    @Test fun pansEmptyIsAskedOnce() {
        val am = org.robolectric.Shadows.shadowOf(ctx.getSystemService(android.content.Context.ALARM_SERVICE) as android.app.AlarmManager); val now = System.currentTimeMillis()
        FeedCheckNotify.scheduleAt(ctx, 22, 2, now + 60_000); assertEquals(1, am.scheduledAlarms.size)
        FeedCheckNotify.cancel(ctx); FeedCheckNotify.onReceive(ctx, android.content.Intent("com.example.flock.notify.FEEDCHECK").putExtra("day", 22).putExtra("n", 2))
        FeedCheckNotify.scheduleAt(ctx, 22, 2, now + 600_000); assertEquals("the hour moved a little: not asked again", 0, am.scheduledAlarms.size)
        FeedCheckNotify.scheduleAt(ctx, 22, 3, now + 600_000); assertEquals(1, am.scheduledAlarms.size)
    }
}
