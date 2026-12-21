package com.example.flock.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import com.example.R
import com.example.flock.data.FarmEntity
import com.example.flock.data.FlockDatabase
import com.example.flock.data.SensorReadingEntity
import com.example.flock.sync.GoogleAuthManager
import com.example.flock.sync.SheetsSyncManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Farm alarms from the controller's readings (v69; v72: the farm's own settings, and no alarm from a phone that cannot
 * check; v73: at the first reading, humidity, Attended waits two readings). Pure rules here; [FarmWatchService] runs them
 * every minute.
 *
 * Four alarms, judged on the farm's Sensors tab as this phone has just read it:
 *  - offline: no controller reading for more than [Rules.offlineMin] minutes (judged only right after this phone read
 *    the sheet: a phone without a connection does not know the controller is offline, so it says it cannot check);
 *  - cold: the newest reading more than [Rules.coldBelow] °C under the controller's set temperature;
 *  - hot: more than [Rules.hotAbove] °C over it;
 *  - humid: the house's humidity above [Rules.humAbove] % (100: off).
 * v73: one reading is enough (v72's two in a row came about 4 minutes late). Attended quiets an alarm for the next
 * [ATTEND_READINGS] readings; still true after them, it rings again with the values then (offline, when no reading
 * comes: after [ATTEND_MAX_MS]). Snooze rings again after its minutes if still true.
 */
object FarmAlarms {
    data class Rules(val on: Boolean = true, val offlineMin: Int = 5, val coldBelow: Double = 3.0, val hotAbove: Double = 6.0, val humAbove: Double = 80.0,
                     /** v142: each sensor's own alarm, and the minutes a value must last before it rings */ val sensors: List<com.example.flock.domain.Sensors.Sensor> = emptyList(), val waitMin: Int = 0)
    data class Alarm(val key: String, val title: String, val text: String)

    val KEYS = listOf("offline", "cold", "hot", "humid")
    /** readings an Attended alarm waits before it may ring again */
    const val ATTEND_READINGS = 2
    /** the longest an Attended alarm stays quiet when no readings come (offline) */
    const val ATTEND_MAX_MS = 30 * 60_000L
    /** a phone that could not read the sheet for this long says so (a quiet notice, not an alarm) */
    const val CANT_CHECK_S = 5 * 60L

    fun rulesOf(farm: FarmEntity, on: Boolean = true) = Rules(on, farm.alarmOfflineMin, farm.alarmColdBelow, farm.alarmHotAbove, farm.alarmHumAbove,
        com.example.flock.domain.Sensors.alarmed(farm.sensorSetup), com.example.flock.domain.Sensors.waitOf(farm.sensorSetup))
    /** v142: every alarm that can ring, the sensors' too (to clear one no longer true) */
    fun keysOf(r: Rules): List<String> = KEYS + (1..com.example.flock.domain.Sensors.MAX).flatMap { listOf("T${it}_cold", "T${it}_hot") } + "H1_hum"
    /** readings to ask for: enough to cover the wait */
    fun readingsFor(r: Rules): Int = ATTEND_READINGS + 2 + r.waitMin

    private fun f(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
    private fun hm(s: Long) = java.time.Instant.ofEpochSecond(s).atZone(java.time.ZoneId.systemDefault()).let { String.format("%02d:%02d", it.hour, it.minute) }

    /** The house in one line for a notification: "29.8 °C · 64 % · 14:02". */
    fun valuesLine(r: SensorReadingEntity): String =
        listOfNotNull(r.avgTemp?.let { f(it) + " °C" }, r.humidity?.let { it.toInt().toString() + " %" }, hm(r.epoch)).joinToString(" · ")

    /** v74: the watch card's house line — each value with the controller's setting: "29.8 °C set 31.0 · 64 % set 60 · 14:02". */
    fun watchLine(r: SensorReadingEntity): String = listOfNotNull(
        r.avgTemp?.let { f(it) + " °C" + (r.targetTemp?.let { t -> " set " + f(t) } ?: "") },
        r.humidity?.let { it.toInt().toString() + " %" + (r.targetHum?.let { t -> " set " + t.toInt() } ?: "") },
        hm(r.epoch)).joinToString(" · ")

    /** "1 2" on, "-" none on, "" not sent */
    private fun onOff(s: String): String? = s.trim().let { if (it.isEmpty()) null else if (it == "-" || it == "0") "off" else "on $it" }

    /** v75: the controller's working parts on the watch card: "vent 3 · heater off · pads on 1 · out 31.2 °C 74 %". */
    fun equipLine(r: SensorReadingEntity): String = listOfNotNull(
        r.ventLevel?.let { "vent $it" }, onOff(r.heaters)?.let { "heater $it" }, onOff(r.pads)?.let { "pads $it" },
        r.gpsTemp?.let { "out " + f(it) + " °C" + (r.gpsRh?.let { h -> " " + h.toInt() + " %" } ?: "") }).joinToString(" · ")

    /** v75: outside warming by this much within [OUT_WINDOW_S] is told */
    const val OUT_RISE_C = 2.0
    /** and humidity rising by this many points */
    const val OUT_RISE_RH = 10.0
    const val OUT_WINDOW_S = 60 * 60L
    /** the same rise is told again after this long while it lasts */
    const val OUT_REPEAT_MS = 2 * 60 * 60_000L

    /**
     * v75: the air outside the shed rising (the farm's GPS weather with each reading): the newest outside value against the
     * lowest of the hour before it. Alerts, not alarms: told once, quietly, again after [OUT_REPEAT_MS] if it lasts.
     */
    fun outsideRise(readings: List<SensorReadingEntity>, nowS: Long): List<Alarm> {
        val rs = readings.filter { it.isReading }.sortedBy { it.epoch }
        val last = rs.lastOrNull { it.gpsTemp != null || it.gpsRh != null } ?: return emptyList()
        if (nowS - last.epoch > 30 * 60) return emptyList()
        val hour = rs.filter { it.epoch in (last.epoch - OUT_WINDOW_S)..last.epoch }
        fun min(f: (SensorReadingEntity) -> Double?) = hour.filter { f(it) != null }.minByOrNull { f(it)!! }
        val out = mutableListOf<Alarm>()
        val lt = min { it.gpsTemp }; val t = last.gpsTemp
        if (lt != null && t != null && t - lt.gpsTemp!! >= OUT_RISE_C) out += Alarm("out_warm", "Outside warming",
            f(lt.gpsTemp!!) + " → " + f(t) + " °C · " + hm(lt.epoch) + "–" + hm(last.epoch))
        val lr = min { it.gpsRh }; val h = last.gpsRh
        if (lr != null && h != null && h - lr.gpsRh!! >= OUT_RISE_RH) out += Alarm("out_humid", "Outside more humid",
            lr.gpsRh!!.toInt().toString() + " → " + h.toInt() + " % · " + hm(lr.epoch) + "–" + hm(last.epoch))
        return out
    }

    /** v138: the house this far under the controller's target, with the pans empty, is told */
    const val COOL_EMPTY_C = 1.0
    private const val COOL_WINDOW_S = 15 * 60L
    /** how far the house ran under its target over the last 15 minutes (the middle reading, so one dip is not told); null: not enough readings */
    fun underTarget(readings: List<SensorReadingEntity>, nowS: Long): Double? {
        val l = readings.filter { it.isReading && it.epoch in (nowS - COOL_WINDOW_S)..nowS }
            .mapNotNull { r -> r.targetTemp?.let { t -> r.avgTemp?.let { t - it } } }.sorted()
        return if (l.size < 3) null else l[l.size / 2]
    }
    /** v138: a quiet alert: the pans empty while the house is under its target. [since]: the hour they ran empty, seen or only expected */
    fun coolEmpty(readings: List<SensorReadingEntity>, nowS: Long, since: Pair<Double, Boolean>?): Alarm? {
        val u = underTarget(readings, nowS) ?: return null
        if (u < COOL_EMPTY_C - 1e-9 || since == null) return null
        val m = ((Math.round(since.first * 60) % 1440 + 1440) % 1440).toInt()
        return Alarm("cool_empty", "Pans empty, house cool", "House " + f(u) + " °C under target · " +
            (if (since.second) "empty since " else "expected empty ") + String.format("%02d:%02d", m / 60, m % 60))
    }
    fun outDue(ctx: Context, id: String, nowMs: Long = System.currentTimeMillis(), repeatMs: Long = OUT_REPEAT_MS): Boolean =
        nowMs - prefs(ctx).getLong("outAt|$id", 0L) >= repeatMs
    fun outTold(ctx: Context, id: String, nowMs: Long = System.currentTimeMillis()) = prefs(ctx).edit().putLong("outAt|$id", nowMs).apply()

    /** v74: the flock on the watch card: "d12 · 0.418 kg · 15,890 birds · 0.94 % dead". */
    fun flockLine(day: Int, avgWeightG: Double?, live: Int, cumMortPct: Double?): String = listOfNotNull(
        "d$day", avgWeightG?.let { String.format(java.util.Locale.US, "%.3f kg", it / 1000) },
        String.format(java.util.Locale.US, "%,d birds", live.coerceAtLeast(0)),
        cumMortPct?.let { String.format(java.util.Locale.US, "%.2f %% dead", it) }).joinToString(" · ")

    /**
     * The alarms true now. [latest] is the newest row of any kind (a reading, or the uploader's offline / silent mark);
     * [recent] the newest readings, newest first.
     */
    fun evaluate(farm: String, latest: SensorReadingEntity?, recent: List<SensorReadingEntity>, nowS: Long, r: Rules): List<Alarm> {
        if (!r.on || latest == null) return emptyList()                 // a farm that never had readings: nothing to watch
        val newest = recent.firstOrNull()
        val ago = nowS - (newest?.epoch ?: latest.epoch)
        if (ago > r.offlineMin * 60L) {
            val mins = ago / 60
            val span = if (mins < 90) "$mins min" else if (mins < 48 * 60) "${mins / 60} h" else "${mins / 1440} days"
            val mark = latest.takeIf { !it.isReading && it.status in setOf("offline", "silent") }
            // v117: what the sheet shows, not "controller offline" (the uploader's PC losing Google looked the same)
            val what = mark?.let { com.example.flock.ui.screens.gapWords(it) } ?: "No readings"
            return listOf(Alarm("offline", "$farm: ${what.lowercase()}", "Last reading ${hm(newest?.epoch ?: latest.epoch)} · $span"))
        }
        val n = newest ?: return emptyList()
        val out = mutableListOf<Alarm>()
        // v142: true in every reading of the last [Rules.waitMin] minutes (and the readings reach that far back), else not yet
        val from = n.epoch - r.waitMin * 60L
        val span = recent.filter { it.isReading && it.epoch >= from }
        val covered = r.waitMin == 0 || recent.any { it.isReading && it.epoch <= from + 90 }
        fun lasts(c: (SensorReadingEntity) -> Boolean): Boolean = c(n) && covered && span.all(c)
        val waited = if (r.waitMin > 0) " · ${r.waitMin} min" else ""
        val t = n.avgTemp; val set = n.targetTemp
        val rh = n.humidity?.let { " · " + it.toInt() + " %" } ?: ""
        if (t != null && set != null) {
            if (lasts { x -> x.avgTemp != null && x.targetTemp != null && x.avgTemp < x.targetTemp - r.coldBelow }) out += Alarm("cold", "$farm: house too cold", "${f(t)} °C · set ${f(set)} (${f(t - set)})$rh$waited · ${hm(n.epoch)}")
            if (lasts { x -> x.avgTemp != null && x.targetTemp != null && x.avgTemp > x.targetTemp + r.hotAbove }) out += Alarm("hot", "$farm: house too hot", "${f(t)} °C · set ${f(set)} (+${f(t - set)})$rh$waited · ${hm(n.epoch)}")
        }
        val h = n.humidity
        if (h != null && r.humAbove < 100.0 && lasts { x -> (x.humidity ?: 0.0) > r.humAbove })
            out += Alarm("humid", "$farm: house too humid", "${h.toInt()} % · most ${r.humAbove.toInt()} %" + (t?.let { " · ${f(it)} °C" } ?: "") + "$waited · ${hm(n.epoch)}")
        // v142: each sensor on its own, against the controller's setting, with its own limits or the house's
        for (s in r.sensors) {
            if (s.kind == 'T') {
                fun v(x: SensorReadingEntity) = com.example.flock.domain.Probes.values(x.temps)[s.n]
                val now = v(n) ?: continue; val st = set ?: continue
                val cold = s.cold ?: r.coldBelow; val hot = s.hot ?: r.hotAbove
                if (lasts { x -> val a = v(x); val b = x.targetTemp; a != null && b != null && a < b - cold }) out += Alarm("${s.name}_cold", "$farm: ${s.name} too cold", "${f(now)} °C · set ${f(st)} (${f(now - st)})$waited · ${hm(n.epoch)}")
                if (lasts { x -> val a = v(x); val b = x.targetTemp; a != null && b != null && a > b + hot }) out += Alarm("${s.name}_hot", "$farm: ${s.name} too hot", "${f(now)} °C · set ${f(st)} (+${f(now - st)})$waited · ${hm(n.epoch)}")
            } else if (s.hum != null && h != null && lasts { x -> (x.humidity ?: 0.0) > s.hum })
                out += Alarm("H1_hum", "$farm: H1 too humid", "${h.toInt()} % · most ${s.hum.toInt()} %$waited · ${hm(n.epoch)}")
        }
        return out
    }

    // ---- this phone: whether it rings, and what it has done about each alarm (attended / snoozed) ----------------------
    private const val PREFS = "flockit_farm_alarms"
    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun ringsHere(ctx: Context): Boolean = prefs(ctx).getBoolean("on", true)
    fun setRingsHere(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("on", on).apply()
    fun attend(ctx: Context, id: String, nowMs: Long = System.currentTimeMillis()) =
        prefs(ctx).edit().putLong("ackAt|$id", nowMs).remove("snooze|$id").apply()
    /** when alarm [id] was attended on this phone (ms), null when it is not */
    fun attendedAt(ctx: Context, id: String): Long? = prefs(ctx).getLong("ackAt|$id", 0L).takeIf { it > 0 }
    fun snooze(ctx: Context, id: String, minutes: Int, nowMs: Long = System.currentTimeMillis()) =
        prefs(ctx).edit().putLong("snooze|$id", nowMs + minutes * 60_000L).apply()

    /**
     * Whether alarm [id] should ring now. [readingsSince] = readings taken since it was attended. Attended: quiet for the
     * next [ATTEND_READINGS] readings (at most [ATTEND_MAX_MS]); after them the answer is forgotten, and an alarm still
     * true rings again.
     */
    fun shouldRing(ctx: Context, id: String, active: Boolean, readingsSince: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        val p = prefs(ctx)
        val ackAt = p.getLong("ackAt|$id", 0L)
        if (ackAt > 0) {
            if (readingsSince < ATTEND_READINGS && nowMs - ackAt < ATTEND_MAX_MS) return false
            p.edit().remove("ackAt|$id").apply()
        }
        if (!active) { p.edit().remove("snooze|$id").apply(); return false }
        return nowMs >= p.getLong("snooze|$id", 0L)
    }
}

/** Tapping any FlockIt notification opens the app as the launcher does (back where it was, when it is open). */
object FlockItOpen {
    fun intent(ctx: Context, req: Int): PendingIntent =
        PendingIntent.getActivity(ctx, req,
            Intent(ctx, com.example.MainActivity::class.java).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

/** The alarm notifications: a loud channel that repeats its sound until answered, with Attended and Snooze. */
object FarmAlarmNotify {
    const val CHANNEL = "flockit_farm_alarms"
    const val WATCH_CHANNEL = "flockit_farm_watch"
    const val CHECK_CHANNEL = "flockit_farm_check"
    const val OUT_CHANNEL = "flockit_outside_rising"
    const val FEED_CHANNEL = "flockit_feed_time"
    const val ACTION_ATTEND = "com.example.flock.notify.ALARM_ATTEND"
    const val ACTION_SNOOZE = "com.example.flock.notify.ALARM_SNOOZE"
    const val EX_ID = "id"; const val EX_MIN = "min"
    const val CANT_CHECK_ID = 7_302

    fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(CHANNEL, "Farm alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "The controller offline, the house too cold, too hot or too humid"
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                enableVibration(true); vibrationPattern = longArrayOf(0, 800, 400, 800)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            })
        if (mgr.getNotificationChannel(OUT_CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(OUT_CHANNEL, "Outside rising", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "The air outside the shed warming or getting more humid" })
        if (mgr.getNotificationChannel(FEED_CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(FEED_CHANNEL, "Time to load feed", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "The next feeding is due and the house is at a good temperature"; enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC })
        if (mgr.getNotificationChannel(WATCH_CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(WATCH_CHANNEL, "Farm watch", NotificationManager.IMPORTANCE_MIN).apply { description = "Shown while the controller is watched" })
        if (mgr.getNotificationChannel(CHECK_CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(CHECK_CHANNEL, "Farm watch cannot check", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "This phone cannot reach the farm's sheet, so it cannot ring the farm alarms" })
    }

    fun idOf(sid: String, key: String) = "$sid|$key"
    private fun code(id: String) = id.hashCode()

    private fun action(ctx: Context, act: String, id: String, min: Int, req: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, req, Intent(ctx, FarmAlarmReceiver::class.java).setAction(act).putExtra(EX_ID, id).putExtra(EX_MIN, min),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun ring(ctx: Context, id: String, a: FarmAlarms.Alarm) {
        channels(ctx)
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(R.drawable.ic_stat_flockit).setContentTitle(a.title).setContentText(a.text)
            .setCategory(Notification.CATEGORY_ALARM).setOngoing(true).setAutoCancel(false).setOnlyAlertOnce(false)
            .setContentIntent(FlockItOpen.intent(ctx, code(id) + 9))                  // the card opens FlockIt
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Attended", action(ctx, ACTION_ATTEND, id, 0, code(id) + 1)).build())
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Snooze 10 min", action(ctx, ACTION_SNOOZE, id, 10, code(id) + 2)).build())
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Snooze 30 min", action(ctx, ACTION_SNOOZE, id, 30, code(id) + 3)).build())
        if (Build.VERSION.SDK_INT < 26) {
            @Suppress("DEPRECATION") b.setPriority(Notification.PRIORITY_MAX)
            @Suppress("DEPRECATION") b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
        }
        val n = b.build().apply { flags = flags or Notification.FLAG_INSISTENT }     // the sound repeats until answered
        try { mgr.notify(code(id), n) } catch (e: SecurityException) { }
    }

    /** v75: a quiet alert (the outside rising): the default sound once, cleared by a tap. */
    fun alert(ctx: Context, id: String, a: FarmAlarms.Alarm, channel: String = OUT_CHANNEL) {
        channels(ctx)
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, channel) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(R.drawable.ic_stat_flockit).setContentTitle(a.title).setContentText(a.text).setAutoCancel(true)
            .setStyle(Notification.BigTextStyle().bigText(a.text)).setContentIntent(FlockItOpen.intent(ctx, code(id) + 9))
        try { mgr.notify(code(id), b.build()) } catch (e: SecurityException) { }
    }

    fun clear(ctx: Context, id: String) =
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(code(id))

    /** This phone could not read the farm's sheet (no connection, signed out): one quiet notice, not an alarm (v72). */
    fun cantCheck(ctx: Context, text: String?) {
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (text == null) { mgr.cancel(CANT_CHECK_ID); return }
        channels(ctx)
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CHECK_CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(R.drawable.ic_stat_flockit).setContentTitle("FlockIt cannot check the farm").setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setOnlyAlertOnce(true).setContentIntent(FlockItOpen.intent(ctx, CANT_CHECK_ID))
        try { mgr.notify(CANT_CHECK_ID, b.build()) } catch (e: SecurityException) { }
    }
}

class FarmAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getStringExtra(FarmAlarmNotify.EX_ID) ?: return
        when (intent.action) {
            FarmAlarmNotify.ACTION_ATTEND -> FarmAlarms.attend(ctx, id)
            FarmAlarmNotify.ACTION_SNOOZE -> FarmAlarms.snooze(ctx, id, intent.getIntExtra(FarmAlarmNotify.EX_MIN, 10))
            else -> return
        }
        FarmAlarmNotify.clear(ctx, id)
    }
}

/** Restarts the watch after the phone starts, the app is updated, or (v140) the phone stopped it. */
class FarmWatchBootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { FarmWatch.start(ctx) }
}

object FarmWatch {
    /** Starts the watch when this phone rings the alarms (from the app, on boot, after an update). */
    fun start(ctx: Context) {
        if (!FarmAlarms.ringsHere(ctx)) { stop(ctx); return }
        try {
            val i = Intent(ctx, FarmWatchService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        } catch (e: Exception) { /* not allowed now (background start): the app starts it when opened */ }
    }
    // ---- v140: kept running with the phone locked ---------------------------------------------------------------------------------
    /** the watch is started again this long after its last round: the timer is put off every minute while it runs, so it only goes off when it stopped */
    const val AGAIN_MS = 10 * 60_000L
    private const val AGAIN_CODE = 7_303
    private fun againIntent(ctx: Context) = PendingIntent.getBroadcast(ctx, AGAIN_CODE, Intent(ctx, FarmWatchBootReceiver::class.java).setAction("com.example.flock.notify.WATCH_AGAIN"),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    fun again(ctx: Context, inMs: Long = AGAIN_MS) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager
        try { am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + inMs, againIntent(ctx)) } catch (e: Exception) { }
    }
    fun noAgain(ctx: Context) = try { (ctx.getSystemService(Context.ALARM_SERVICE) as android.app.AlarmManager).cancel(againIntent(ctx)) } catch (e: Exception) { }

    /** whether Android lets the watch run freely (no battery saving on FlockIt) */
    fun runsFreely(ctx: Context): Boolean = try {
        (ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(ctx.packageName) } catch (e: Exception) { true }
    /** Android's own question to let FlockIt run in the background; the farm answers it */
    @android.annotation.SuppressLint("BatteryLife")
    fun askToRunFreely(ctx: Context) {
        val i = Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(i) } catch (e: Exception) {
            try { ctx.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Exception) { } }
    }
    private fun p(ctx: Context) = ctx.getSharedPreferences("flockit_watch", Context.MODE_PRIVATE)
    /** asked by itself once; after that from the alarm settings */
    fun askOnce(ctx: Context) { if (runsFreely(ctx) || p(ctx).getBoolean("asked", false)) return; p(ctx).edit().putBoolean("asked", true).apply(); askToRunFreely(ctx) }

    /** the sheet was read: a stretch of [GAP_MS] or more without one before it is kept, so it can be seen that (and when) the phone stopped the watch */
    const val GAP_MS = 15 * 60_000L
    fun read(ctx: Context, nowMs: Long = System.currentTimeMillis()) {
        val was = p(ctx).getLong("read", 0L); val e = p(ctx).edit().putLong("read", nowMs)
        if (was > 0 && nowMs - was >= GAP_MS) e.putLong("gapFrom", was).putLong("gapTo", nowMs)
        e.apply()
    }
    /** when the sheet was last read by the watch (ms), 0: not while it runs */
    fun lastRead(ctx: Context): Long = p(ctx).getLong("read", 0L)
    /** the last such stretch, when it ended in the last 2 days */
    fun lastGap(ctx: Context, nowMs: Long = System.currentTimeMillis()): Pair<Long, Long>? =
        (p(ctx).getLong("gapFrom", 0L) to p(ctx).getLong("gapTo", 0L)).takeIf { it.first > 0 && nowMs - it.second < 48 * 3_600_000L }

    fun stop(ctx: Context) {
        noAgain(ctx); p(ctx).edit().remove("read").apply()
        try { ctx.stopService(Intent(ctx, FarmWatchService::class.java)) } catch (e: Exception) { }
        FarmAlarmNotify.cantCheck(ctx, null)
    }
}

/**
 * Reads the newest rows of every farm's Sensors tab once a minute (only farms that have had controller readings), and
 * rings or clears the alarms; every 15 minutes it also reads the farm's alarm settings (another phone may have changed
 * them), and every 10 minutes the whole farm (v140: feedings entered on another phone count here with this one locked; what waits
 * on this phone is sent, as when the app is open). Runs as a foreground service — Android keeps it alive and lets it reach the network with the screen off — with
 * a quiet notification saying it is watching.
 */
class FarmWatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var wake: android.os.PowerManager.WakeLock? = null
    private var screenOn: BroadcastReceiver? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        FarmAlarmNotify.channels(this)
        val n = watchNote("Watching the farm controllers")
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(WATCH_ID, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(WATCH_ID, n)
        } catch (e: Exception) { stopSelf(); return START_NOT_STICKY }
        if (job?.isActive != true) job = scope.launch { loop() }
        return START_STICKY
    }

    private fun watchNote(text: String, title: String? = null): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, FarmAlarmNotify.WATCH_CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setSmallIcon(R.drawable.ic_stat_flockit).setContentTitle(title ?: "FlockIt farm watch").setContentText(text.substringBefore("\n"))
            .setStyle(Notification.BigTextStyle().bigText(text)).setOngoing(true).setOnlyAlertOnce(true)
            .setContentIntent(FlockItOpen.intent(this, WATCH_ID)).build()
    }

    private suspend fun loop() {
        // the CPU kept awake (a little) so a minute is a minute with the screen off: these are livestock alarms
        wake = (getSystemService(Context.POWER_SERVICE) as android.os.PowerManager)
            .newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "flockit:farmwatch").apply { setReferenceCounted(false); acquire() }
        // v141: the widget at once when the screen comes on (with it off it is drawn every 10 minutes)
        runCatching { val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = com.example.flock.widget.FarmWidget.refreshShown(c) }
            registerReceiver(r, android.content.IntentFilter(Intent.ACTION_SCREEN_ON)); screenOn = r }
        val db = FlockDatabase.getDatabase(applicationContext, scope)
        val auth = GoogleAuthManager(applicationContext)
        val sync = SheetsSyncManager(auth, db)
        val started = System.currentTimeMillis() / 1000
        val lastOk = mutableMapOf<String, Long>()                           // when this phone last read each farm's sheet
        var rulesAt = 0L
        val repo = com.example.flock.data.FlockRepository(db).also { it.sync = sync }
        val lives = mutableMapOf<String, Live>()                            // each farm's flock as last worked out
        val pulledAt = mutableMapOf<String, Long>()
        while (scope.isActive) {
            if (!FarmAlarms.ringsHere(this)) { FarmWatch.stop(this); stopSelf(); return }
            FarmWatch.again(this)
            val nowS = System.currentTimeMillis() / 1000
            val refreshRules = nowS - rulesAt >= 15 * 60                    // other phones' changes to the farm's settings
            var watched = 0; var ringing = 0
            val notes = mutableListOf<String>()
            val cant = mutableListOf<String>()
            val farms = runCatching { db.farmRegistryDao().getAllFarmsOnce() }.getOrDefault(emptyList()).filter { !it.deleted }
            for (farm in farms) {
                val sid = farm.spreadsheetId
                // v86: the midday check, once a day
                if (CheckNotify.middayDue(this, sid)) runCatching {
                    CheckNotify.dataFor(db, sid)?.let { d -> CheckNotify.post(this, sid, farm.farmName, d, com.example.flock.domain.FarmChecks.When.MIDDAY) }
                    CheckNotify.middayDone(this, sid)
                }
                if (db.sensorDao().lastRow(sid) == null) continue                       // never had a controller
                watched++
                val read = if (auth.authState.value.isSignedIn) runCatching { sync.checkSensors(sid, overlap = 5) }.getOrNull() else null
                if (read == null) {
                    // the sheet could not be read: the alarms stay as they are (none rung, none cleared) and after a while a
                    // quiet notice says so — the controller may be fine; this phone does not know
                    if (nowS - (lastOk[sid] ?: started) >= FarmAlarms.CANT_CHECK_S) cant += farm.farmName
                    continue
                }
                lastOk[sid] = nowS
                FarmWatch.read(this)
                // v140: the day rows and events too, from the other phones
                if (nowS - (pulledAt[sid] ?: 0L) >= PULL_S) { pulledAt[sid] = nowS
                    runCatching { kotlinx.coroutines.withTimeoutOrNull(60_000) { repo.refreshFromCloud(sid, quiet = true) } } }
                if (refreshRules) runCatching { sync.pullAlarmRules(sid) }
                val rules = db.farmDao().getFarm(sid)?.let { FarmAlarms.rulesOf(it) } ?: FarmAlarms.Rules()
                val latest = db.sensorDao().latestOnce(sid)
                val recent = db.sensorDao().recentReadings(sid, FarmAlarms.readingsFor(rules))
                recent.firstOrNull()?.let { r ->
                    notes += farm.farmName + "  " + FarmAlarms.watchLine(r)
                    FarmAlarms.equipLine(r).takeIf { it.isNotBlank() }?.let { notes += "    $it" }
                    // v74: the flock the reading is for (else the farm's running flock), on the day of the reading
                    runCatching {
                        val fl = db.flockDao().getAllFlocksList(sid).filter { !it.deleted }
                        val f = fl.firstOrNull { it.flockId == r.flockId } ?: fl.filter { it.status != "closed" }.maxByOrNull { it.startDate }
                        if (f != null) {
                            val rows = db.dailyDataDao().getDailyDataList(sid, f.flockId)
                            val today = java.time.LocalDate.now().toString()
                            val row = (if (f.flockId == r.flockId) r.flockDay?.let { d -> rows.firstOrNull { it.dayNumber == d } } else null)
                                ?: rows.filter { it.date <= today }.maxByOrNull { it.dayNumber }
                            if (row != null) notes += "    " + FarmAlarms.flockLine(row.dayNumber, row.avgWeight, row.liveBirds, row.cumMortPct)
                        }
                    }
                }
                // v123: this phone's own switches for the farm's running flock
                runCatching { db.farmDao().getFarm(sid)?.let { HerePrefs.applyShared(this, it.alarmsAll) } }
                val runId = runCatching { HerePrefs.runningFlockId(db.flockDao().getAllFlocksList(sid)) }.getOrNull()
                val ringHere = HerePrefs.alarms(this, runId); val tellHere = HerePrefs.alerts(this, runId)
                val active = if (ringHere) FarmAlarms.evaluate(farm.farmName, latest, recent, nowS, rules).associateBy { it.key } else emptyMap()
                // v140: the quiet notices, all from one list (FarmNotices)
                if (rules.on && tellHere) runCatching {
                    val events = runId?.let { db.flockEventDao().events(sid, it) }.orEmpty()
                    val past = db.sensorDao().betweenOnce(sid, nowS - 4 * 86_400L, nowS)
                    val live = lives[sid]?.takeIf { nowS - it.atS < LIVE_S && it.same(db, sid) } ?: Live.of(this, db, sid, past, events, nowS)?.also { lives[sid] = it }
                    val x = FarmNotices.Facts(nowS, past, { live?.let { l -> CheckNotify.hoursInto(l.d.e.date, java.time.LocalDateTime.now(l.zone))?.let { l.d to it } } }, events)
                    FarmNotices.due(x).forEach { (r, n) ->
                        val id = FarmAlarmNotify.idOf(sid, r.key + (if (n.about.isEmpty()) "" else "|" + n.about))
                        if (FarmAlarms.outDue(this, id, repeatMs = r.repeatMs)) {
                            FarmAlarmNotify.alert(this, id, FarmAlarms.Alarm(r.key, farm.farmName + " · " + n.title, n.text), if (r.urgent) FarmAlarmNotify.FEED_CHANNEL else FarmAlarmNotify.OUT_CHANNEL)
                            FarmAlarms.outTold(this, id) }
                    }
                    // "Pans empty?" at the hour the last feeding should run out, also for one loaded on another phone
                    live?.let { FeedCheckNotify.follow(this, it.d, it.zone) }
                }
                for (key in FarmAlarms.keysOf(rules)) {
                    val id = FarmAlarmNotify.idOf(sid, key)
                    val a = active[key]
                    val since = FarmAlarms.attendedAt(this, id)?.let { at -> recent.count { it.epoch * 1000 > at } } ?: 0
                    if (FarmAlarms.shouldRing(this, id, a != null, since) && a != null) { FarmAlarmNotify.ring(this, id, a); ringing++ }
                    else if (a == null) FarmAlarmNotify.clear(this, id)
                }
            }
            if (refreshRules) rulesAt = nowS
            if (watched == 0) { FarmWatch.noAgain(this); FarmAlarmNotify.cantCheck(this, null); stopSelf(); return }
            FarmAlarmNotify.cantCheck(this, if (cant.isEmpty()) null else cantText(cant, farms.mapNotNull { lastOk[it.spreadsheetId] }.maxOrNull()))
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // v73: the house as last read (temperature, humidity, the reading's time) on the watch's card
            runCatching { mgr.notify(WATCH_ID, watchNote(when {
                cant.isNotEmpty() -> "Cannot reach the sheet"
                notes.isNotEmpty() -> notes.joinToString("\n")
                else -> "Watching" }, if (ringing > 0) "$ringing alarm(s) ringing" else null)) }
            runCatching { com.example.flock.widget.FarmWidget.update(this, db, quiet = true) }        // v141: the home screen widget, when something on it changed
            delay(60_000)
        }
    }

    private fun cantText(farms: List<String>, lastOkS: Long?): String {
        val since = lastOkS?.let { "since " + java.time.Instant.ofEpochSecond(it).atZone(java.time.ZoneId.systemDefault()).toLocalTime().toString().take(5) } ?: "yet"
        return farms.joinToString(", ") + ": no sheet $since"
    }

    override fun onDestroy() {
        job?.cancel(); scope.coroutineContext[Job]?.cancel()
        runCatching { wake?.release() }
        screenOn?.let { r -> runCatching { unregisterReceiver(r) } }
        super.onDestroy()
    }

    /** the app swiped away: some phones stop the watch with it, so it is asked for again in a minute (nothing happens when it still runs) */
    override fun onTaskRemoved(rootIntent: Intent?) { if (FarmAlarms.ringsHere(this)) FarmWatch.again(this, 60_000L); super.onTaskRemoved(rootIntent) }

    /** the running flock's day, worked out again when its entries change or after [LIVE_S] */
    private class Live(val d: com.example.flock.ui.screens.OutputData, val zone: java.time.ZoneId, val atS: Long, val stamp: String) {
        suspend fun same(db: FlockDatabase, sid: String) = stamp(db, sid, d.flock?.flockId ?: "") == stamp
        companion object {
            suspend fun stamp(db: FlockDatabase, sid: String, fid: String) = db.dailyDataDao().getDailyDataList(sid, fid).let { l -> "${l.size}|${l.maxOfOrNull { it.updatedAt }}|${java.time.LocalDate.now()}" }
            suspend fun of(ctx: Context, db: FlockDatabase, sid: String, readings: List<SensorReadingEntity>, events: List<com.example.flock.data.FlockEventEntity>, nowS: Long): Live? {
                val d = CheckNotify.liveData(ctx, db, sid, readings, events) ?: return null
                return Live(d, com.example.flock.data.FlockCalc.zoneOf(d.farm), nowS, stamp(db, sid, d.flock?.flockId ?: ""))
            }
        }
    }

    companion object { const val WATCH_ID = 7_301; private const val PULL_S = 10 * 60L; private const val LIVE_S = 5 * 60L }
}
