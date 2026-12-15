package com.example.flock

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.flock.data.FlockDatabase
import com.example.flock.data.FlockRepository
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Safety
import com.example.flock.sync.SheetSchema
import com.example.flock.ui.screens.linkState
import com.example.flock.ui.screens.readingsOfBatch
import com.example.flock.ui.screens.readingAt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v66: the controller's readings (Sensors tab), a closed batch's days, and the safe limits of the projections. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SensorsTest {
    /** The uploader's columns, exactly as tools/flockit_sheets.py writes them (copied when this test was written). */
    private val uploaderHeaders = listOf<Any?>("Time", "Epoch", "Seq", "Boot", "Status", "Fresh", "Note", "Node", "FlockId", "FlockDay", "AvgTemp", "TargetTemp", "FeltTemp", "Chill", "Humidity", "TargetHum", "HeaterOn", "Heaters", "VentLevel", "OnSec", "CycleSec", "AirM3h", "Age", "Birds", "Placed", "Running", "Fans", "Light", "TempAlarm", "T1", "T2", "T3", "T4", "T5", "T6", "T7", "T8", "Pressure", "GpsTemp", "GpsRh", "GpsAt", "GpsSource", "Uploaded", "GpsSpread", "GpsModels")
    private fun row(vararg kv: Pair<String, Any>): List<Any?> = uploaderHeaders.map { h -> kv.toMap()[h] ?: "" }

    @Test fun theSensorsTabIsReadByName() {
        val rows = listOf(
            row("Time" to "2026-11-29 20:54:03", "Epoch" to 1795997043.0, "Seq" to 8.0, "Status" to "ok", "Fresh" to "1 2 3",
                "FlockId" to "F1", "FlockDay" to 0.0, "AvgTemp" to 22.8, "TargetTemp" to 34.5, "FeltTemp" to 22.4, "Chill" to 0.4,
                "Humidity" to 71.0, "TargetHum" to 60.0, "HeaterOn" to 1.0, "Heaters" to "1", "VentLevel" to 1.0, "OnSec" to 30.0,
                "CycleSec" to 300.0, "AirM3h" to 7400.0, "Age" to 0.0, "Birds" to 15400.0, "Placed" to "15400", "Running" to 0.0,
                "Fans" to "-", "Light" to "1", "TempAlarm" to 2.0, "T3" to 22.8, "Pressure" to 0.0, "GpsTemp" to 19.4, "GpsRh" to 82.0,
                "GpsAt" to "21:00", "GpsSource" to "open-meteo 15 min"),
            row("Epoch" to 1796000000.0, "Status" to "offline", "Note" to "board not reachable since 21:40"),
            row("Time" to "no epoch: skipped"))
        val r = SheetSchema.parseSensors("S", uploaderHeaders, rows, 2)
        assertEquals(2, r.size)
        val a = r[0]
        assertEquals(1795997043L, a.epoch); assertEquals(8L, a.seq); assertEquals("ok", a.status); assertTrue(a.isReading)
        assertEquals(22.8, a.avgTemp!!, 1e-9); assertEquals(34.5, a.targetTemp!!, 1e-9); assertEquals(71.0, a.humidity!!, 1e-9)
        assertEquals(60.0, a.targetHum!!, 1e-9); assertEquals(1, a.heaterOn); assertEquals(1, a.ventLevel); assertEquals(30, a.onSec)
        assertEquals(300, a.cycleSec); assertEquals(0.4, a.chill!!, 1e-9); assertEquals(0, a.age); assertEquals(15400, a.birds)
        assertEquals(15400, a.placed); assertEquals(19.4, a.gpsTemp!!, 1e-9); assertEquals(82.0, a.gpsRh!!, 1e-9)
        assertEquals(";;22.8;;;;;", a.temps); assertEquals(2, a.sheetRow); assertEquals("F1", a.flockId)
        assertEquals("offline", r[1].status); assertFalse(r[1].isReading); assertEquals(3, r[1].sheetRow)
        // the columns in another order (moved by hand in the sheet): still read by name
        assertEquals(22.8, SheetSchema.parseSensors("S", uploaderHeaders.reversed(), listOf(rows[0].reversed()), 2)[0].avgTemp!!, 1e-9)
        assertTrue(SheetSchema.parseSensors("S", null, null, 2).isEmpty())
    }

    /** v71: the ventilation rules against their published examples. */
    @Test fun ventilationFollowsThePublishedRules() {
        val V = com.example.flock.domain.Ventilation
        // Auburn: 5,000 cfm needed from 30,000 cfm of fans on a 5-minute timer = 50 s on
        assertEquals(50.0, V.idealOnSec(5000.0, 30000.0, 300), 1e-9)
        // the Poultry Site example: 2,400 cfm from 20,000 cfm = 12 % = 36 s of 300
        assertEquals(36.0, V.idealOnSec(2400.0, 20000.0, 300), 1e-9)
        assertEquals(300.0, V.idealOnSec(50000.0, 20000.0, 300), 1e-9)              // cannot: the whole cycle
        // the controller's time-averaged air back to its fans' capacity: 6,727 m³/h at 30 s of 330 s
        assertEquals(6727 * V.M3H_TO_CFM * 11, V.capacityCfm(6727.0, 30, 330)!!, 1e-6)
        assertEquals(6727 * V.M3H_TO_CFM, V.capacityCfm(6727.0, 330, 330)!!, 1e-6)  // running: as reported
        assertNull(V.capacityCfm(null, 30, 330))
        // Stull (2011): 20 °C at 50 % RH has a wet bulb of 13.7 °C
        assertEquals(13.7, V.wetBulbC(20.0, 50.0), 0.1)
        assertEquals(35.0 - 0.75 * (35.0 - V.wetBulbC(35.0, 40.0)), V.padAirC(35.0, 40.0), 1e-9)
        // pads: not under 28 °C in the house, not at night, little use in humid air, useful in a hot dry afternoon
        assertEquals(com.example.flock.domain.Ventilation.Pads.NOT_NEEDED, V.padAdvice(26.0, 35.0, 40.0, 14).pads)
        assertEquals(com.example.flock.domain.Ventilation.Pads.NIGHT, V.padAdvice(31.0, 30.0, 60.0, 22).pads)
        assertEquals(com.example.flock.domain.Ventilation.Pads.LITTLE_USE, V.padAdvice(31.0, 30.0, 95.0, 14).pads)
        assertEquals(com.example.flock.domain.Ventilation.Pads.USEFUL, V.padAdvice(31.0, 36.0, 35.0, 14).pads)
        // litter (Dunlop 2016): air drier than 95 % RH takes water from it
        assertEquals(25.0, V.litterDrying(70.0), 1e-9); assertTrue(V.litterDrying(97.0) < 0)
    }

    /** v69 / v73: the farm alarms — offline, cold, hot, humid at the first reading; Attended waits two readings; Snooze. */
    @Test fun theFarmAlarmsRingAndAreAnswered() {
        val A = com.example.flock.notify.FarmAlarms
        val r = com.example.flock.notify.FarmAlarms.Rules()
        val now = 1_800_000_000L
        fun reading(ago: Long, t: Double, set: Double = 33.0, rh: Double? = 60.0) = SensorReadingEntity("S", now - ago, "ok", avgTemp = t, targetTemp = set, humidity = rh)
        fun two(t: Double, t2: Double = t, ago: Long = 60) = listOf(reading(ago, t), reading(ago + 120, t2))
        fun keys(rs: List<SensorReadingEntity>, latest: SensorReadingEntity? = rs.firstOrNull(), rules: com.example.flock.notify.FarmAlarms.Rules = r) =
            A.evaluate("KGF", latest, rs, now, rules).map { it.key }
        assertEquals(emptyList<String>(), keys(two(32.0)))                            // 1 °C under: fine
        assertEquals(listOf("cold"), keys(two(29.9, 31.0)))                           // v73: the newest reading alone rings (v72 waited for two)
        assertEquals(listOf("cold"), keys(listOf(reading(60, 29.9))))
        assertEquals(emptyList<String>(), keys(two(30.0)))                            // exactly 3 under: not yet
        assertEquals(listOf("hot"), keys(two(39.1)))                                  // 6.1 over
        assertEquals(listOf("humid"), keys(listOf(reading(60, 33.0, rh = 84.0))))     // humidity over 80 %
        assertEquals(emptyList<String>(), keys(listOf(reading(60, 33.0, rh = 84.0)), rules = r.copy(humAbove = 100.0)))   // 100: off
        assertTrue(A.evaluate("KGF", reading(60, 29.0), listOf(reading(60, 29.0, rh = 72.0)), now, r)[0].text.contains("72 %"))   // the values in the alarm
        assertEquals(listOf("offline"), keys(two(25.0, ago = 6 * 60)))                // 6 min old: offline only (not judged cold)
        val mark = SensorReadingEntity("S", now - 30, "offline", note = "board not reachable")
        assertEquals(emptyList<String>(), keys(two(33.0, ago = 200), mark))           // the uploader's mark alone does not ring before the limit
        assertEquals("KGF: board not reached", A.evaluate("KGF", mark, two(33.0, ago = 400), now, r)[0].title)
        assertTrue(A.evaluate("KGF", null, emptyList(), now, r).isEmpty())            // a farm without a controller
        assertTrue(A.evaluate("KGF", reading(60, 20.0), two(20.0), now, r.copy(on = false)).isEmpty())
        assertTrue(A.evaluate("KGF", reading(60, 29.0), two(29.0), now, r)[0].text.contains("set 33.0"))
        assertTrue(A.valuesLine(reading(60, 29.84, rh = 64.0)).startsWith("29.8 °C · 64 %"))
        // the rules are the farm's
        val farm = com.example.flock.data.FarmEntity(spreadsheetId = "S", alarmOfflineMin = 10, alarmColdBelow = 5.0, alarmHotAbove = 2.0, alarmHumAbove = 90.0)
        val fr = A.rulesOf(farm)
        assertTrue(A.evaluate("KGF", reading(400, 30.0), listOf(reading(400, 30.0, rh = 85.0)), now, fr).isEmpty())  // 6.7 min old, 10 allowed; 3 under, 5 allowed; 85 % under 90
        assertEquals(listOf("hot"), A.evaluate("KGF", reading(60, 35.5), two(35.5), now, fr).map { it.key })
        // Attended: quiet for the next two readings; still wrong after them, it rings again
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val id = "S|cold"; val t0 = 1_000_000L; val min = 60_000L
        assertTrue(A.shouldRing(ctx, id, true, 0, t0))
        A.attend(ctx, id, t0); assertFalse(A.shouldRing(ctx, id, true, 0, t0))         // attended
        assertFalse(A.shouldRing(ctx, id, true, 1, t0 + 2 * min))                     // one reading since: still quiet
        assertTrue(A.shouldRing(ctx, id, true, 2, t0 + 4 * min))                      // two readings since, not corrected: rings
        A.attend(ctx, id, t0 + 5 * min)
        assertFalse(A.shouldRing(ctx, id, false, 1, t0 + 6 * min))                    // corrected meanwhile
        assertFalse(A.shouldRing(ctx, id, false, 2, t0 + 8 * min))                    // two readings, fine: forgotten
        assertNull(A.attendedAt(ctx, id))
        assertTrue(A.shouldRing(ctx, id, true, 0, t0 + 10 * min))                     // back later: rings at once
        A.attend(ctx, "S|offline", t0)                                                // offline: no readings come …
        assertFalse(A.shouldRing(ctx, "S|offline", true, 0, t0 + 20 * min))
        assertTrue(A.shouldRing(ctx, "S|offline", true, 0, t0 + 31 * min))           // … rings again after 30 min
        A.snooze(ctx, id, 10, t0 + 16 * min); assertFalse(A.shouldRing(ctx, id, true, 0, t0 + 20 * min))   // snoozed
        assertTrue(A.shouldRing(ctx, id, true, 0, t0 + 27 * min))                     // snooze over, still true
        A.setRingsHere(ctx, false); assertFalse(A.ringsHere(ctx)); A.setRingsHere(ctx, true)
    }

    /** v72: the farm's alarm settings travel in the _Farm tab, so every phone uses the same; nonsense is brought in range. */
    @Test fun theAlarmSettingsAreTheFarms() {
        val f = com.example.flock.data.FarmEntity(spreadsheetId = "S", alarmOfflineMin = 8, alarmColdBelow = 4.5, alarmHotAbove = 5.0)
        val kv = SheetSchema.farmToKV(f).map { row -> row.map { it as Any? } }
        val back = SheetSchema.kvToFarm("S", kv, com.example.flock.data.FarmEntity(spreadsheetId = "S"))
        assertEquals(8, back.alarmOfflineMin); assertEquals(4.5, back.alarmColdBelow, 0.0); assertEquals(5.0, back.alarmHotAbove, 0.0)
        val bad = SheetSchema.kvToFarm("S", listOf(listOf("Key", "Value"), listOf("alarmOfflineMin", "0"), listOf("alarmColdBelow", "99")),
            com.example.flock.data.FarmEntity(spreadsheetId = "S"))
        assertEquals(SheetSchema.ALARM_OFFLINE_MIN, bad.alarmOfflineMin); assertEquals(SheetSchema.ALARM_MARGIN_MAX, bad.alarmColdBelow, 0.0)
        assertEquals(6.0, bad.alarmHotAbove, 0.0)                                     // not in the sheet: the default
        val hum = SheetSchema.kvToFarm("S", listOf(listOf("Key", "Value"), listOf("alarmHumAbove", "20")), com.example.flock.data.FarmEntity(spreadsheetId = "S"))
        assertEquals(SheetSchema.ALARM_HUM_MIN, hum.alarmHumAbove, 0.0)
        val f2 = com.example.flock.data.FarmEntity(spreadsheetId = "S", alarmHumAbove = 85.0)
        assertEquals(85.0, SheetSchema.kvToFarm("S", SheetSchema.farmToKV(f2).map { row -> row.map { it as Any? } }, com.example.flock.data.FarmEntity(spreadsheetId = "S")).alarmHumAbove, 0.0)
    }

    /** v67: the uploader sends to the one batch picked on the PC; another batch's rows are counted, not shown. */
    @Test fun onlyThisBatchsReadingsAreShown() {
        val rs = listOf(SensorReadingEntity("S", 1, "ok", flockId = "F1", avgTemp = 20.0),
            SensorReadingEntity("S", 2, "ok", flockId = "F2", avgTemp = 30.0),
            SensorReadingEntity("S", 3, "offline", flockId = "F2"),
            SensorReadingEntity("S", 4, "ok", avgTemp = 21.0))
        val (mine, other) = readingsOfBatch(rs, "F1")
        assertEquals(listOf(1L, 4L), mine.map { it.epoch }); assertEquals(1, other)
        assertEquals(4, readingsOfBatch(rs, null).first.size)
        assertEquals("F2", SheetSchema.parseSensors("S", uploaderHeaders, listOf(row("Epoch" to 5.0, "Status" to "ok", "Node" to "house1", "FlockId" to "F2")), 2)[0].flockId)
    }

    @Test fun theLinkSaysWhetherReadingsComeIn() {
        val z = java.time.ZoneId.of("Asia/Kolkata")
        val now = 1796000000L
        val live = SensorReadingEntity("S", now - 90, "ok", avgTemp = 22.0)
        assertTrue(linkState(live, now, z).good); assertTrue(linkState(live, now, z).text.startsWith("live"))
        val old = live.copy(epoch = now - 20 * 60)
        assertFalse(linkState(old, now, z).good); assertTrue(linkState(old, now, z).text.startsWith("No readings since"))
        val off = SensorReadingEntity("S", now - 60, "offline", note = "board not reachable")
        assertFalse(linkState(off, now, z).good); assertTrue(linkState(off, now, z).text.startsWith("Board not reached"))
        assertFalse(linkState(null, now, z).good)
        // the reading at a time: the last at or before it; connection marks are not readings
        val day = listOf(SensorReadingEntity("S", 100, "ok", avgTemp = 1.0), SensorReadingEntity("S", 200, "gap"), SensorReadingEntity("S", 300, "ok", avgTemp = 3.0))
        assertEquals(1.0, readingAt(day, 250)!!.avgTemp!!, 0.0); assertEquals(3.0, readingAt(day, 999)!!.avgTemp!!, 0.0)
        assertEquals(1.0, readingAt(day, 50)!!.avgTemp!!, 0.0)
        assertNull(readingAt(listOf(SensorReadingEntity("S", 1, "offline")), 5))
    }

    @Test fun readingsAreKeptOnceAndFollowedByDay() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, FlockDatabase::class.java).allowMainThreadQueries().build()
        val repo = FlockRepository(db)
        val dao = db.sensorDao()
        val a = (0 until 10).map { SensorReadingEntity("S", 1000L + it * 120, "ok", avgTemp = 20.0 + it, sheetRow = 2 + it) }
        dao.upsert(a); dao.upsert(a.take(3).map { it.copy(gpsTemp = 18.0) })            // read again with the weather filled in
        assertEquals(11, dao.lastRow("S"))
        val got = repo.sensorsFlow("S", 1000, 1000 + 4 * 120).first()
        assertEquals(5, got.size); assertEquals(18.0, got[0].gpsTemp!!, 0.0)
        assertEquals(29.0, repo.latestSensorFlow("S").first()!!.avgTemp!!, 0.0)
        db.close()
    }

    @Test fun aClosedBatchHasNoMoreDays() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, FlockDatabase::class.java).allowMainThreadQueries().build()
        val repo = FlockRepository(db)
        val rows = KgfFlock.computed(44)
        val f = KgfFlock.flock
        assertTrue(repo.lastDayFor(f, KgfFlock.farm.timeZone, rows) > 44)                          // running: up to the calendar's next day
        assertEquals(44, repo.lastDayFor(f.copy(status = "closed"), KgfFlock.farm.timeZone, rows))  // closed: its last entered day
        db.close()
    }

    @Test fun projectionsStayInsideTheSafeLimits() {
        // a weighing typed 10 times too heavy, a feed entry 10 times too big, a day of 600 dead
        val base = KgfFlock.rows(lastDay = 30, upTo = 29)
        val wd = base.last { it.dayNumber in 15..24 && it.w1 != null }.dayNumber        // a weighing day
        val bad = base.map {
            when (it.dayNumber) {
                wd -> it.copy(w1 = it.w1?.times(10), w2 = it.w2?.times(10), w3 = it.w3?.times(10), w4 = it.w4?.times(10), w5 = it.w5?.times(10))
                25 -> it.copy(feedBagsUsed = it.feedBagsUsed * 10, feedUsedBreakdown = "")
                27 -> it.copy(mortality = 600, savedFields = "M")
                else -> it
            }
        }
        val c = com.example.flock.data.FlockCalc.compute(KgfFlock.flock, KgfFlock.farm, KgfFlock.config, bad, KgfFlock.kgOf)
        val p = com.example.flock.data.FlockCalc.projections(KgfFlock.flock, KgfFlock.farm, c, KgfFlock.kgOf).associateBy { it.day }
        for (d in 1..30) {
            val x = p[d] ?: continue
            val std = com.example.flock.engine.PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308")
            listOfNotNull(x.weightG, x.feedKg, x.feedPerBirdG, x.fcr, x.deaths, x.live, x.cumMortPct).forEach { assertTrue("day $d finite", it.isFinite()) }
            assertTrue("day $d weight ${x.weightG}", x.weightG!! in std * Safety.WEIGHT_LO - 1e-6..std * Safety.WEIGHT_HI + 1e-6)
            x.live?.let { assertTrue(it >= 0) }
        }
        assertTrue("the weight after the bad weighing is held: ${p[wd + 1]!!.held}", "weight" in p[wd + 1]!!.held)
        assertTrue("the day of 600 dead is not carried on in full: ${p[28]!!.deaths} ${p[28]!!.held}", "deaths" in p[28]!!.held)
        // what a held value is, plainly
        assertEquals(Safety.Held(1.5 * 1000, true), Safety.weight(9000.0, 1000.0))
        assertEquals(Safety.Held(1100.0, false), Safety.weight(1100.0, 1000.0))
        assertEquals(null, Safety.finite(Double.NaN))
        // the clock's view of that flock: finite everywhere
        val o = com.example.flock.ui.screens.OutputData(KgfFlock.flock, KgfFlock.farm, c.first { it.dayNumber == wd + 1 }, c, KgfFlock.feedTypes, null, emptyList(), false, false)
        val z = java.time.ZoneId.of(KgfFlock.farm.timeZone)
        val v = o.nowView(java.time.LocalDate.parse(o.e.date).atTime(18, 0).atZone(z))
        assertTrue(v.weightG.isFinite() && (v.fcr?.isFinite() ?: true) && v.live.isFinite())
        // the flock's own curve stays inside its range too
        assertTrue(o.bwOwn!! <= com.example.flock.engine.CompanyStandard.bw(wd + 1)!! * Safety.WEIGHT_HI + 1e-6)
    }
}
