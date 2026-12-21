package com.example.flock

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.flock.data.*
import com.example.flock.domain.HouseDay
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.screens.*
import com.example.flock.widget.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v141: the farm on the home screen: what it shows, the house out of focus with Refresh when no reading comes, and that it can be put on a phone at all. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class V141Test {
    private val ctx get() = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val zone = java.time.ZoneId.of("Asia/Kolkata")
    private val start = java.time.LocalDate.parse("2026-11-30")
    private val farm = FarmEntity(spreadsheetId = "S", farmName = "KGF", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0, fanCount = 10, padAreaFt2 = 720.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata", sensorSetup = "T1,1,55,0.305;T2,0,90,0.305;T3,1,245,0.305;H1,1,150,0.305")
    private val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val day0 = start.plusDays(20).atStartOfDay(zone).toEpochSecond()
    private fun rows(day: Int, entered: Boolean = true) = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), (0..day).map { d -> val date = start.plusDays(d.toLong()); val e = d in 1..day && (entered || d < day)
        DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = date.toString(), updatedAt = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() + (if (d == day) -60_000L else 6 * 3_600_000L),
            mortality = if (e) 17 else 0, feedBagsUsed = if (e) 2.0 + d * 1.2 else 0.0, feedUsedType = "B1", w1 = if (e) PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (e) 50 else null,
            feedLoadedAt = if (d >= 12) "05:30" else "", feedings = if (d == day) "05:30=12" else if (d >= 12) "05:30=${d * 0.5};17:00=${d * 0.8}" else "", pansEmptyAt = if (d in 12 until day) "11:30;17:00>03:30" else "") }, mapOf("B1" to 60.0))
    private fun day(entered: Boolean = true) = rows(20, entered).let { OutputData(nov, farm, it.last(), it, emptyList(), null, emptyList(), true, false, feedChoice = FeedChoice(times = 2)) }
    private fun reading(h: Double, t: Double = 26.6, fans: String = "3 5 8", on: Int = 90, cyc: Int = 150, air: Double = 60000.0, heat: Int = 0, pads: String = "-", out: Double = 27.8, rh: Double = 64.0) =
        SensorReadingEntity("S", day0 + (h * 3600).toLong(), "ok", avgTemp = t, targetTemp = 26.0, humidity = rh, heaterOn = heat, onSec = on, cycleSec = cyc, airM3h = air, fans = fans, pads = pads, ventLevel = 3,
            temps = "${t - 0.5};;${t + 0.5};;;;;", gpsTemp = out)
    private fun facts(h: Double, r: SensorReadingEntity?, readS: Long? = null, busy: Boolean = false, failed: String? = null, d: OutputData = day()): WidgetFacts { val now = day0 + (h * 3600).toLong()
        val none = FarmWidget.noneOf(r, 5, now, readS ?: now, zone, busy, failed)
        return WidgetFacts("KGF", 20, r?.let { FarmWidget.houseOf(farm, listOf(it), it, now, zone) }, none, FarmWidget.feedOf(d, h), FarmWidget.flockOf(d), 299.0, 39.0, 7.5, 10, 720.0,
            FarmWidget.statusOf(none, r?.epoch, readS ?: (now - 120), now, zone, busy, failed)) }

    /** the widget as the home screen builds it, [w] × [h] dp */
    private fun shown(x: WidgetFacts?, w: Int = 372, h: Int = 193, frame: Int = 0): Pair<View, Bitmap> {
        val m = ctx.resources.displayMetrics.density; val v = FarmWidget.views(ctx, x, w.toFloat(), h.toFloat()).apply(ctx, FrameLayout(ctx))
        v.findViewById<ViewFlipper>(R.id.wg_farm_flip).displayedChild = frame; v.findViewById<ViewFlipper>(R.id.wg_fans_flip).displayedChild = frame
        val pw = (w * m).toInt(); val ph = (h * m).toInt(); v.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY)); v.layout(0, 0, pw, ph)
        val b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888); v.draw(Canvas(b)); return v to b }
    private fun save(name: String, b: Bitmap) = java.io.File("src/test/screenshots/v141_$name.png").also { it.parentFile?.mkdirs() }.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }

    @Test fun theFourStates() {
        val day = facts(14.34, reading(14.33)); save("normal", shown(day).second); save("normal5", shown(day, frame = 5).second)
        save("hot", shown(facts(15.1, reading(15.08, 29.3, "1 2 3 4 5 6 8 9", 0, 0, 300000.0, pads = "1 2", out = 34.6, rh = 84.0))).second)
        save("cold", shown(facts(4.2, reading(4.17, 24.0, "5", 40, 300, 9000.0, heat = 1, out = 13.9), d = day(false))).second)
        save("none", shown(facts(14.34, reading(11.7))).second); save("busy", shown(facts(14.34, reading(11.7), busy = true)).second); save("notread", shown(facts(14.34, reading(11.7), readS = day0 + 42_200, failed = "No internet")).second)
        save("tight", shown(day, 330, 150).second); save("tall", shown(day, 372, 300).second); save("nofarm", shown(null).second); save("never", shown(facts(14.34, null)).second)
    }
    @Test fun itMovesOnlyWhileFansRun() {
        val (v, _) = shown(facts(14.34, reading(14.33))); val f = v.findViewById<ViewFlipper>(R.id.wg_farm_flip)
        assertEquals(View.VISIBLE, f.visibility); assertEquals(FarmWidgetDraw.FRAMES, f.childCount); assertTrue(f.isAutoStart); assertEquals(View.GONE, v.findViewById<View>(R.id.wg_none).visibility)
        val a = shown(facts(14.34, reading(14.33)), frame = 0).second; val b = shown(facts(14.34, reading(14.33)), frame = 4).second; assertFalse("the wind moves", a.sameAs(b))
        val still = shown(facts(14.34, reading(14.33, fans = "-", air = 0.0))).first; assertEquals(View.GONE, still.findViewById<View>(R.id.wg_farm_flip).visibility); assertEquals(View.VISIBLE, still.findViewById<View>(R.id.wg_farm).visibility)
    }
    @Test fun noReadingsIsOutOfFocusWithRefresh() {
        val (v, _) = shown(facts(14.34, reading(11.7))); fun t(id: Int) = v.findViewById<TextView>(id)
        assertEquals("No readings\nsince 11:42", t(R.id.wg_none_title).text.toString()); assertEquals("checked 14:20", t(R.id.wg_none_sub).text.toString()); assertEquals(View.VISIBLE, t(R.id.wg_refresh).visibility); assertTrue(t(R.id.wg_refresh).hasOnClickListeners())
        assertEquals(View.GONE, v.findViewById<View>(R.id.wg_farm_flip).visibility)
        // what the farm entered stays sharp and the same; the house does not
        val ok = FarmWidget.pictures(facts(14.34, reading(14.33)), 372f, 193f, 2f, true); val none = FarmWidget.pictures(facts(14.34, reading(11.7)), 372f, 193f, 2f, true)
        assertTrue(ok.side.sameAs(none.side)); assertTrue(ok.pans.sameAs(none.pans)); assertFalse(ok.heat.sameAs(none.heat)); assertEquals(1, none.farm.size); assertEquals(ok.farm[0].width, none.farm[0].width)
        // asked: no second tap while it reads
        assertEquals(View.GONE, shown(facts(14.34, reading(11.7), busy = true)).first.findViewById<View>(R.id.wg_refresh).visibility)
    }
    @Test fun whoIsSilentIsNotGuessed() {
        val n = day0 + 14 * 3600L; val old = reading(11.7)
        assertNull(FarmWidget.noneOf(reading(13.95), 5, n, n, zone, false, null)); assertNull("busy over a fresh reading", FarmWidget.noneOf(reading(13.95), 5, n, n, zone, true, null))
        assertEquals("Sheet not read\nsince 11:43", FarmWidget.noneOf(old, 5, n, old.epoch + 60, zone, false, null)!!.title)
        assertEquals("No internet", FarmWidget.noneOf(old, 5, n, n, zone, false, "No internet")!!.sub); assertEquals("No readings yet", FarmWidget.noneOf(null, 5, n, 0, zone, false, null)!!.title)
        assertNull("the farm's own limit", FarmWidget.noneOf(reading(13.7), 30, n, n, zone, false, null)); assertEquals("19 Dec 14:00", FarmWidget.clock(n - 86_400, n, zone))
    }
    @Test fun theNumbersAreTheAppsOwn() {
        val d = day(); val f = FarmWidget.feedOf(d, 14.0)!!; val at = d.daySchedule(d.chosen.feedings).feeds[1]
        assertEquals(d.bagsOf(1, 2), f.bags!!, 1e-9); assertEquals(String.format("%02d:%02d", Math.round(at * 60) / 60, Math.round(at * 60) % 60), f.at); assertTrue(f.head, f.head.startsWith("in "))
        d.panFor(f.bags!!)!!.let { assertEquals(Triple(it.on, it.off, it.openPerLine * 4), f.pans) }
        assertEquals("never told to feed now", "due", FarmWidget.feedOf(d, at + 0.5)!!.head)
        val k = FarmWidget.flockOf(d); assertEquals(d.e.avgWeight, k.weightG); assertNull(k.weightDay); assertEquals(17, k.dead); assertEquals(d.e.cumMortPct, k.deadPct); assertEquals(d.massByDay[20]!!.cFcrCompany, k.cFcr)
        FarmWidget.flockOf(day(false)).let { assertEquals("yesterday's is named", 19, it.weightDay); assertEquals(19, it.deadDay) }
        val h = FarmWidget.houseOf(farm, emptyList(), reading(14.0), day0 + 50_400, zone); assertEquals(listOf("T1", "T3", "H1"), h.posts.map { it.name }); assertEquals(false, h.heater); assertEquals(false, h.padsWet); assertEquals("3 of 10" to " fans · 90 of 150 s", FarmWidgetDraw.fanWords(facts(14.0, reading(14.0))))
    }
    /** Android refuses a widget whose pictures take more than 1.5 screens */
    @Test fun thePicturesFitAnyPhone() {
        for (s in listOf(Triple(720, 1280, 2f), Triple(720, 1600, 1.75f), Triple(1080, 2400, 2.625f), Triple(1440, 3200, 3.5f))) { val m = ctx.resources.displayMetrics; m.widthPixels = s.first; m.heightPixels = s.second; m.density = s.third
            val w = s.first / s.third - 24; for (h in listOf(150f, 200f, 400f)) { val v = FarmWidget.views(ctx, facts(14.34, reading(14.33)), w, h); val used = android.widget.RemoteViews::class.java.getMethod("estimateMemoryUsage").invoke(v) as Int
                assertTrue("$s $h: $used", used in 1..(s.first * s.second * 6)) } }
    }
    @Test fun onThePhone() = runBlocking {
        val db = FlockDatabase.getDatabase(ctx, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)); val today = java.time.LocalDate.now(zone); val nowS = System.currentTimeMillis() / 1000
        db.farmRegistryDao().insertOrUpdate(FarmRegistryEntity(spreadsheetId = "S", farmName = "KGF")); db.farmDao().insertOrUpdateFarm(farm); db.flockDao().insertFlock(nov.copy(startDate = today.minusDays(20).toString()))
        rows(20).forEach { db.dailyDataDao().insertOrUpdateDay(it.copy(date = today.minusDays(20L - it.dayNumber).toString())) }; db.sensorDao().upsert(listOf(reading(0.0).copy(epoch = nowS - 60)))
        val m = android.appwidget.AppWidgetManager.getInstance(ctx); val id = shadowOf(m).createWidget(FarmWidgetProvider::class.java, R.layout.widget_farm)
        FarmWidget.update(ctx, db, force = true); val v = shadowOf(m).getViewFor(id); assertEquals(View.GONE, v.findViewById<View>(R.id.wg_none).visibility); assertTrue(v.contentDescription.toString(), v.contentDescription.startsWith("KGF, day 20, house 26.6"))
        val x = FarmWidget.facts(ctx, db, nowS + 3600)!!; assertNotNull("an hour later", x.none); assertNotNull(x.feed); assertNotNull(x.flock)
        db.farmRegistryDao().insertOrUpdate(FarmRegistryEntity(spreadsheetId = "T", farmName = "Other")); FarmWidget.farmOpened(ctx, "T"); assertNull(FarmWidget.farmOf(ctx, db)); FarmWidget.farmOpened(ctx, "S"); assertEquals("KGF", FarmWidget.farmOf(ctx, db)!!.farmName)
    }
}
