package com.example.flock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockCalc
import com.example.flock.data.FlockDatabase
import com.example.flock.data.FlockRepository
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Probes
import com.example.flock.domain.Sensors
import com.example.flock.notify.CheckNotify
import com.example.flock.notify.FarmAlarms
import com.example.flock.notify.FarmWatch
import com.example.flock.notify.FlockItOpen
import com.example.flock.sync.GoogleAuthManager
import com.example.flock.sync.SheetsSyncManager
import com.example.flock.ui.screens.OutputData
import com.example.flock.ui.screens.fansAt
import com.example.flock.widget.FarmWidgetDraw.fanRow
import com.example.flock.widget.FarmWidgetDraw.fanText
import com.example.flock.widget.FarmWidgetDraw.farm
import com.example.flock.widget.FarmWidgetDraw.heat
import com.example.flock.widget.FarmWidgetDraw.pans
import com.example.flock.widget.FarmWidgetDraw.side
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * v141: the farm on the home screen. Drawn again by the farm watch when something on it changed, when the app is left, every half hour by
 * Android, and by its own Refresh button. It reads nothing of its own while the watch runs. No readings: the house out of focus, since when, and Refresh.
 */
object FarmWidget {
    const val ACTION_REFRESH = "com.example.flock.widget.REFRESH"
    private const val REQ = 7_410
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private fun p(ctx: Context) = ctx.getSharedPreferences("flockit_widget", Context.MODE_PRIVATE)
    private fun mgr(ctx: Context) = AppWidgetManager.getInstance(ctx)
    private fun ids(ctx: Context): IntArray = try { mgr(ctx)?.getAppWidgetIds(ComponentName(ctx, FarmWidgetProvider::class.java)) ?: IntArray(0) } catch (e: Exception) { IntArray(0) }

    /** the farm last opened in the app is the one shown */
    fun farmOpened(ctx: Context, sid: String) = p(ctx).edit().putString("farm", sid).apply()
    suspend fun farmOf(ctx: Context, db: FlockDatabase): FarmEntity? {
        val all = db.farmRegistryDao().getAllFarmsOnce(); val want = p(ctx).getString("farm", null)
        val sid = all.firstOrNull { it.spreadsheetId == want }?.spreadsheetId
            ?: all.maxByOrNull { (if (db.sensorDao().lastRow(it.spreadsheetId) != null) 1L shl 60 else 0L) + it.lastOpened }?.spreadsheetId ?: return null
        return db.farmDao().getFarm(sid)
    }

    // ---- what it shows ----
    private fun hm(h: Double): String { val m = ((Math.round(h * 60) % 1440 + 1440) % 1440).toInt(); return String.format("%02d:%02d", m / 60, m % 60) }
    /** to 5 minutes: "in 2 h 15 m" */
    private fun inWords(h: Double): String { val m = (Math.ceil(h * 12 - 1e-6) * 5).toInt().coerceAtLeast(5); return "in " + listOfNotNull(if (m >= 60) "${m / 60} h" else null, if (m % 60 > 0) "${m % 60} m" else null).joinToString(" ") }
    /** the hour of [epoch], with its date when that is not today */
    fun clock(epoch: Long, nowS: Long, zone: ZoneId): String { val t = Instant.ofEpochSecond(epoch).atZone(zone); val today = Instant.ofEpochSecond(nowS).atZone(zone).toLocalDate()
        return (if (t.toLocalDate() == today) "" else t.format(java.time.format.DateTimeFormatter.ofPattern("d MMM ", java.util.Locale.US))) + String.format("%02d:%02d", t.hour, t.minute) }

    /** the next feeding as the Feed card has it: today's next, or tomorrow's first when today's are in. Never "now": a hot house may have to wait. */
    fun feedOf(d: OutputData, nowH: Double): WidgetFacts.Feed? {
        if (d.dayBags <= 0) return null
        val o = d.chosen; val feeds = d.daySchedule(o.feedings).feeds; val at = feeds.getOrNull(d.poured.size)
        if (at == null || d.allLoaded) { val t = d.tomorrowFirst(o.feedings, feeds, d.emptyHours(feeds).lastOrNull() ?: 0.0).first; return WidgetFacts.Feed("tomorrow", hm(t), null, null, false, false) }
        val bags = d.bagsOf(d.poured.size, feeds.size); val pan = if (o.manual) null else d.panFor(bags)
        return WidgetFacts.Feed(if (nowH >= at - 1.0 / 120) "due" else inWords(at - nowH), hm(at), bags, pan?.let { Triple(it.on, it.off, it.openPerLine * d.feederLines) }, pan == null && !o.manual, o.manual)
    }
    /** what was entered last, with its day when that is not today */
    fun flockOf(d: OutputData): WidgetFacts.Flock { val w = d.lastWeighedRow; val m = d.lastMortRow; val mass = d.lastFcrDay?.let { d.massByDay[it] }
        val S = com.example.flock.engine.CompanyStandard; val fd = d.lastFcrDay
        return WidgetFacts.Flock(w?.avgWeight, w?.dayNumber?.takeIf { it != d.day }, m?.mortality, m?.dayNumber?.takeIf { it != d.day }, m?.cumMortPct, mass?.fcr, mass?.cFcrCompany,
            w?.let { S.bw(it.dayNumber) }, m?.let { S.cumMortPct(S.deathRow(it.dayNumber)) }, fd?.let { S.fcr(it) }, fd?.let { S.cfcr(it) }, fd?.takeIf { it != d.day }) }

    fun houseOf(farm: FarmEntity, rs: List<SensorReadingEntity>, r: SensorReadingEntity, nowS: Long, zone: ZoneId): WidgetFacts.House {
        val L = farm.usableLengthFt; val v = Probes.values(r.temps); val ft = 3.28084
        val f1 = { x: Double -> String.format(java.util.Locale.US, "%.1f°", x) }
        val posts = Sensors.probes(farm.sensorSetup, L, v.keys).filter { it.on }.map { WidgetFacts.Post("T${it.k}", it.lengthFt, it.heightM * ft, v[it.k]?.let(f1) ?: "—", v[it.k], null) } +
            listOfNotNull(Sensors.humidity(farm.sensorSetup, L, r.humidity != null)?.let { WidgetFacts.Post("H1", it.lengthFt, it.heightM * ft, r.humidity?.let { h -> Math.round(h).toString() + " %" } ?: "—", null, r.humidity) })
        fun lit(s: String): Boolean? = if (s.isBlank()) null else s.any { it in '1'..'9' }
        return WidgetFacts.House(clock(r.epoch, nowS, zone), r.avgTemp, r.targetTemp, r.gpsTemp, posts, farm.alarmHumAbove, fansAt(rs, r, farm.fanCount), r.heaterOn?.let { it > 0 } ?: lit(r.heaters), lit(r.pads), r.ventLevel)
    }

    /** why the house is not shown as now; null: it is. [readS]: when this phone last read the sheet (0: not known) */
    fun noneOf(last: SensorReadingEntity?, offlineMin: Int, nowS: Long, readS: Long, zone: ZoneId, busy: Boolean, failed: String?): WidgetFacts.None? {
        val limit = maxOf(5, offlineMin) * 60L
        if (last != null && nowS - last.epoch <= limit) return null
        if (busy) return WidgetFacts.None("Reading the sheet", "", true)
        // this phone has not read the sheet: the controller may be fine
        val notRead = failed != null || (readS > 0 && nowS - readS > limit)
        if (notRead) return WidgetFacts.None("Sheet not read" + (if (readS > 0) "\nsince " + clock(readS, nowS, zone) else ""), failed ?: "", false)
        return WidgetFacts.None(if (last == null) "No readings yet" else "No readings\nsince " + clock(last.epoch, nowS, zone), if (readS > 0) "checked " + clock(readS, nowS, zone) else "", false)
    }

    private class Day(val sid: String, val stamp: String, val atS: Long, val d: OutputData?)
    @Volatile private var dayKept: Day? = null
    private const val DAY_S = 5 * 60L
    suspend fun facts(ctx: Context, db: FlockDatabase, nowS: Long = System.currentTimeMillis() / 1000, busy: Boolean = false, failed: String? = null): WidgetFacts? {
        val farm = farmOf(ctx, db) ?: return null; val sid = farm.spreadsheetId; val zone = FlockCalc.zoneOf(farm); val now = LocalDateTime.ofInstant(Instant.ofEpochSecond(nowS), zone)
        val last = db.sensorDao().latestReading(sid)
        val fid = com.example.flock.notify.HerePrefs.runningFlockId(db.flockDao().getAllFlocksList(sid))
        // the day worked out again when an entry or the farm's pick changed, or after 5 minutes
        val stamp = fid?.let { f -> db.dailyDataDao().getDailyDataList(sid, f).let { l -> "$f|${l.size}|${l.maxOfOrNull { it.updatedAt }}|${now.toLocalDate()}|" } + com.example.flock.network.ViewPrefs.encodeFeedChoice(com.example.flock.network.ViewPrefs.feedChoice(ctx, f)) } ?: ""
        val kept = dayKept?.takeIf { it.sid == sid && it.stamp == stamp && nowS - it.atS in 0 until DAY_S }
            ?: Day(sid, stamp, nowS, if (fid == null) null else runCatching { CheckNotify.liveData(ctx, db, sid, db.sensorDao().betweenOnce(sid, nowS - 4 * 86_400L, nowS), db.flockEventDao().events(sid, fid), now.toLocalDate()) }.getOrNull()).also { dayKept = it }
        val d = kept.d; val nowH = d?.let { CheckNotify.hoursInto(it.e.date, now) }
        val near = last?.let { db.sensorDao().betweenOnce(sid, it.epoch - 1800, it.epoch) }.orEmpty()
        val readS = maxOf(FarmWatch.lastRead(ctx), p(ctx).getLong("read", 0L)) / 1000
        val none = noneOf(last, farm.alarmOfflineMin, nowS, readS, zone, busy, failed)
        return WidgetFacts(farm.farmName, d?.day, last?.let { houseOf(farm, near, it, nowS, zone) }, none,
            if (d != null && nowH != null) runCatching { feedOf(d, nowH) }.getOrNull() else null, d?.let { runCatching { flockOf(it) }.getOrNull() },
            farm.usableLengthFt, farm.usableWidthFt, farm.heightFt.takeIf { it > 0 } ?: 8.0, farm.fanCount, farm.padAreaFt2, statusOf(none, last?.epoch, readS, nowS, zone, busy, failed))
    }

    /** v142: the top line's right side, always there and a Refresh: when this phone last read the sheet, ⚠ when what is shown is old */
    fun statusOf(none: WidgetFacts.None?, lastS: Long?, readS: Long, nowS: Long, zone: ZoneId, busy: Boolean, failed: String?): WidgetFacts.Status {
        if (busy) return WidgetFacts.Status("Reading…", false, true)
        val at = if (readS > 0) readS else lastS
        val warn = none != null || failed != null
        return WidgetFacts.Status((if (warn) "⚠ " else "⟳ ") + (if (failed != null) "Not read · " else "Updated ") + (at?.let { clock(it, nowS, zone) } ?: "—"), warn, false)
    }

    /** all that is seen on it, to draw it again only when that changed */
    private fun keyOf(x: WidgetFacts?): String = if (x == null) "-" else listOf(x.farm, x.day, x.house?.run { listOf(at, avg, set, out, posts.map { it.name + it.ft + it.value }, humAbove, fans.on, fans.onS, fans.cycleS, fans.avgCfm > 0, heater, padsWet) },
        x.none?.run { listOf(title, sub, busy) }, x.status.run { listOf(text, warn, busy) }, x.house?.level, x.feed?.run { listOf(head, at, bags, pans, few, byHand) }, x.flock?.run { listOf(weightG, weightDay, dead, deadDay, deadPct, fcr, cFcr, weightCom, deadPctCom, fcrCom, cFcrCom, fcrDay) }, x.lenFt, x.widFt, x.highFt, x.fanCount, x.padFt2).toString()

    // ---- drawing it ----
    /** the pictures for a widget of [wDp] × [hDp], [dens] px a dp */
    class Pictures(val farm: List<Bitmap>, val fans: List<Bitmap>, val side: Bitmap, val fanText: Bitmap, val pans: Bitmap, val heat: Bitmap) { val bytes: Long get() = (farm + fans + listOf(side, fanText, pans, heat)).sumOf { it.byteCount.toLong() } }
    fun pictures(x: WidgetFacts, wDp: Float, hDp: Float, dens: Float, moving: Boolean): Pictures {
        val w = (wDp - 20f).coerceAtLeast(120f); val h = (hDp - 14f - 9f - 30f).coerceAtLeast(60f)          // the padding, the top line and the line between, as in widget_farm.xml
        val u = minOf(w / 352f, h / 170f).coerceIn(0.5f, 2.5f) * dens
        fun part(pw: Float, ph: Float, draw: android.graphics.Canvas.(Float, Float) -> Unit) = FarmWidgetDraw.box((w * pw * dens).toInt(), (h * ph * dens).toInt(), u, draw)
        val top = 128f / 166; val row = 19f / 166; val off = x.none != null; val n = if (moving && !off && !x.house?.fans?.on.isNullOrEmpty()) FarmWidgetDraw.FRAMES else 1
        fun soft(b: Bitmap, times: Int = 4) = if (off) FarmWidgetDraw.blur(b, times) else b
        return Pictures(List(n) { f -> soft(part(0.58f, top) { a, b -> farm(x, a, b, f) }) }, List(n) { f -> soft(part(0.52f, row) { a, b -> fanRow(x, a, b, f) }, 3) },
            part(0.42f, top) { a, b -> side(x, a, b) }, soft(part(0.48f, row) { a, b -> fanText(x, a, b) }), part(0.55f, row) { a, b -> pans(x, a, b) }, soft(part(0.45f, row) { a, b -> heat(x, a, b) }))
    }
    private val FARM = intArrayOf(R.id.wg_farm_0, R.id.wg_farm_1, R.id.wg_farm_2, R.id.wg_farm_3, R.id.wg_farm_4, R.id.wg_farm_5, R.id.wg_farm_6, R.id.wg_farm_7, R.id.wg_farm_8, R.id.wg_farm_9)
    private val FANS = intArrayOf(R.id.wg_fans_0, R.id.wg_fans_1, R.id.wg_fans_2, R.id.wg_fans_3, R.id.wg_fans_4, R.id.wg_fans_5, R.id.wg_fans_6, R.id.wg_fans_7, R.id.wg_fans_8, R.id.wg_fans_9)

    fun views(ctx: Context, x: WidgetFacts?, wDp: Float, hDp: Float, moving: Boolean = true): RemoteViews {
        val v = RemoteViews(ctx.packageName, R.layout.widget_farm); val m = ctx.resources.displayMetrics
        v.setOnClickPendingIntent(android.R.id.background, FlockItOpen.intent(ctx, REQ))
                val refresh = PendingIntent.getBroadcast(ctx, REQ + 1, Intent(ctx, FarmWidgetProvider::class.java).setAction(ACTION_REFRESH), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        v.setOnClickPendingIntent(R.id.wg_status, refresh)
        v.setTextViewText(R.id.wg_title, x?.let { listOfNotNull(it.farm, it.day?.let { d -> "Day $d" }).joinToString(" · ") } ?: "FlockIt")
        v.setTextViewText(R.id.wg_status, x?.status?.text ?: "")
        v.setTextColor(R.id.wg_status, if (x?.status?.warn == true) FarmWidgetDraw.SAND else android.graphics.Color.parseColor("#C4C9D0"))
        v.setViewVisibility(R.id.wg_status, if (x == null) View.GONE else View.VISIBLE)
        v.setOnClickPendingIntent(R.id.wg_refresh, refresh)
        if (x == null) { v.setViewVisibility(R.id.wg_none, View.VISIBLE); v.setTextViewText(R.id.wg_none_title, "No farm yet"); v.setTextViewText(R.id.wg_none_sub, "Open FlockIt"); v.setViewVisibility(R.id.wg_refresh, View.GONE)
            v.setViewVisibility(R.id.wg_farm_flip, View.GONE); v.setViewVisibility(R.id.wg_fans_flip, View.GONE); return v }
        // Android takes pictures of 1.5 screens in all; well under it, sharper screens drawn a little coarser
        val most = 1.5 * 4 * m.widthPixels * m.heightPixels * 0.6; var dens = minOf(m.density, 3f)
        fun size(d: Float) = wDp.toDouble() * hDp * d * d * 4 * (if (moving) 5.5 else 1.0)
        if (size(dens) > most) dens *= Math.sqrt(most / size(dens)).toFloat()
        val p = pictures(x, wDp, hDp, dens, moving); val runs = p.farm.size > 1
        v.setViewVisibility(R.id.wg_farm_flip, if (runs) View.VISIBLE else View.GONE); v.setViewVisibility(R.id.wg_fans_flip, if (runs) View.VISIBLE else View.GONE)
        v.setViewVisibility(R.id.wg_farm, if (runs) View.GONE else View.VISIBLE); v.setViewVisibility(R.id.wg_fans, if (runs) View.GONE else View.VISIBLE)
        if (runs) { p.farm.forEachIndexed { i, b -> v.setImageViewBitmap(FARM[i], b) }; p.fans.forEachIndexed { i, b -> v.setImageViewBitmap(FANS[i], b) } }
        else { v.setImageViewBitmap(R.id.wg_farm, p.farm[0]); v.setImageViewBitmap(R.id.wg_fans, p.fans[0]) }
        v.setImageViewBitmap(R.id.wg_side, p.side); v.setImageViewBitmap(R.id.wg_fan_text, p.fanText); v.setImageViewBitmap(R.id.wg_pans, p.pans); v.setImageViewBitmap(R.id.wg_heat, p.heat)
        v.setViewVisibility(R.id.wg_none, if (x.none != null) View.VISIBLE else View.GONE)
        x.none?.let { o -> v.setTextViewText(R.id.wg_none_title, o.title); v.setTextViewText(R.id.wg_none_sub, o.sub); v.setViewVisibility(R.id.wg_none_sub, if (o.sub.isEmpty()) View.GONE else View.VISIBLE)
            v.setViewVisibility(R.id.wg_refresh, if (o.busy) View.GONE else View.VISIBLE) }
        v.setContentDescription(android.R.id.background, words(x))
        return v
    }
    /** the widget read aloud */
    fun words(x: WidgetFacts): String = listOfNotNull(x.farm, x.day?.let { "day $it" }, x.none?.title?.replace("\n", " "), x.house?.takeIf { x.none == null }?.let { h -> "house " + h.avg + " °C at " + h.at },
        x.feed?.let { "next feed " + it.head + " " + it.at }, x.flock?.weightG?.let { "weight " + Math.round(it) + " g" }, x.flock?.deadPct?.let { String.format(java.util.Locale.US, "dead %.2f %%", it) }).joinToString(", ")

    // ---- keeping it up ----
    @Volatile private var lastKey = ""
    @Volatile private var lastAt = 0L
    /** draws every widget on this phone when what it shows changed ([force]: always). [quiet]: from the watch; with the screen off at most every 10 minutes */
    suspend fun update(ctx0: Context, db: FlockDatabase, force: Boolean = false, quiet: Boolean = false, busy: Boolean = false, failed: String? = null) {
        val ctx = ctx0.applicationContext; val ids = ids(ctx); if (ids.isEmpty()) return
        lock.withLock {
            val ms = System.currentTimeMillis()
            if (quiet && !awake(ctx) && ms - lastAt in 0 until 10 * 60_000L) return
            val x = facts(ctx, db, ms / 1000, busy, failed); val key = keyOf(x)
            if (!force && key == lastKey) return
            ids.forEach { id ->
                val o = mgr(ctx).getAppWidgetOptions(id)
                val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 340; val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 190
                try { mgr(ctx).updateAppWidget(id, views(ctx, x, w.toFloat(), h.toFloat())) }
                catch (e: IllegalArgumentException) { mgr(ctx).updateAppWidget(id, views(ctx, x, w.toFloat(), h.toFloat(), moving = false)) }        // too much for this phone: a still picture
            }
            lastKey = key; lastAt = ms
        }
    }
    private fun awake(ctx: Context) = try { (ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isInteractive } catch (e: Exception) { true }

    private fun db(ctx: Context) = FlockDatabase.getDatabase(ctx.applicationContext, scope)
    suspend fun redraw(ctx: Context) = update(ctx, db(ctx), force = true)
    /** the app was left, the screen came on: drawn from what this phone has */
    fun refreshShown(ctx: Context) { if (ids(ctx).isEmpty()) return; scope.launch { runCatching { update(ctx, db(ctx)) } } }

    /** the sheet's newest readings and entries, then drawn. [asked]: the farm tapped Refresh */
    suspend fun readAndDraw(ctx: Context, asked: Boolean) {
        val db = db(ctx); runCatching { update(ctx, db, force = true, busy = asked) }
        val farm = farmOf(ctx, db)
        var failed: String? = null
        if (farm != null) {
            val auth = GoogleAuthManager(ctx.applicationContext); val sync = SheetsSyncManager(auth, db); val sid = farm.spreadsheetId
            if (!auth.authState.value.isSignedIn) failed = "Sign in: open FlockIt"
            else {
                val had = db.sensorDao().lastRow(sid) != null
                val n = withTimeoutOrNull(20_000) { runCatching { sync.checkSensors(sid, overlap = 5) }.getOrNull() }
                if (n != null) p(ctx).edit().putLong("read", System.currentTimeMillis()).apply() else if (had) failed = if (netUp(ctx)) "Google did not answer" else "No internet"
                runCatching { update(ctx, db, force = true, failed = failed) }
                if (n != null || !had) withTimeoutOrNull(22_000) { runCatching { FlockRepository(db).also { it.sync = sync }.refreshFromCloud(sid, quiet = true) } }
            }
        }
        runCatching { update(ctx, db, force = true, failed = failed) }
    }
    private fun netUp(ctx: Context): Boolean = try { val c = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        if (android.os.Build.VERSION.SDK_INT >= 23) c.getNetworkCapabilities(c.activeNetwork)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        else @Suppress("DEPRECATION") (c.activeNetworkInfo?.isConnected == true) } catch (e: Exception) { true }
    internal fun launch(work: suspend () -> Unit, done: () -> Unit) { scope.launch { try { withTimeoutOrNull(50_000) { work() } } catch (e: Exception) { } finally { done() } } }
}

class FarmWidgetProvider : AppWidgetProvider() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == FarmWidget.ACTION_REFRESH) { FarmWatch.start(ctx); later(ctx, asked = true) } else super.onReceive(ctx, intent)
    }
    /** put on the home screen, the phone started, and every half hour */
    override fun onUpdate(ctx: Context, m: AppWidgetManager, ids: IntArray) { FarmWatch.start(ctx); later(ctx, asked = false) }
    override fun onAppWidgetOptionsChanged(ctx: Context, m: AppWidgetManager, id: Int, o: Bundle) {
        val r = goAsync(); FarmWidget.launch({ FarmWidget.redraw(ctx) }) { r?.finish() } }
    private fun later(ctx: Context, asked: Boolean) { val r = goAsync(); FarmWidget.launch({ FarmWidget.readAndDraw(ctx.applicationContext, asked) }) { r?.finish() } }
}
