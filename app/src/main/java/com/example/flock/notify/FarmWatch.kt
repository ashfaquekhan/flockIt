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
 * Farm alarms from the controller's readings (v69). Pure rules here; [FarmWatchService] runs them every minute.
 *
 * Three alarms, each judged on the newest row of the farm's Sensors tab:
 *  - offline: no reading for more than [Rules.offlineMin] minutes (or the uploader marked the board offline / silent);
 *  - cold: the house temperature more than [Rules.coldBelow] °C under the controller's set temperature;
 *  - hot: more than [Rules.hotAbove] °C over it.
 * An alarm rings (sound repeating) until someone taps Attended on that phone, or Snooze (it rings again after the snooze
 * if it is still true). Attended holds until the alarm has cleared; when it comes back it rings again.
 */
object FarmAlarms {
    data class Rules(val on: Boolean = true, val offlineMin: Int = 5, val coldBelow: Double = 3.0, val hotAbove: Double = 6.0)
    data class Alarm(val key: String, val title: String, val text: String)

    fun evaluate(farm: String, latest: SensorReadingEntity?, lastReading: SensorReadingEntity?, nowS: Long, r: Rules): List<Alarm> {
        if (!r.on || latest == null) return emptyList()                 // a farm that never had readings: nothing to watch
        val out = mutableListOf<Alarm>()
        val ago = nowS - (lastReading?.epoch ?: latest.epoch)
        val markedDown = !latest.isReading && latest.status in setOf("offline", "silent")
        if (ago > r.offlineMin * 60L || markedDown) {
            val mins = ago / 60
            val span = if (mins < 90) "$mins min" else if (mins < 48 * 60) "${mins / 60} h" else "${mins / 1440} days"
            out += Alarm("offline", "$farm: controller offline", "No reading for $span" + if (markedDown) " (${latest.status})" else "")
        }
        val t = lastReading?.avgTemp; val set = lastReading?.targetTemp
        // the temperature rules only on a reading that is still fresh (an old one is the offline alarm's)
        if (t != null && set != null && ago <= r.offlineMin * 60L) {
            fun f(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
            if (t < set - r.coldBelow) out += Alarm("cold", "$farm: house too cold", "${f(t)} °C · set ${f(set)} °C (${f(t - set)})")
            if (t > set + r.hotAbove) out += Alarm("hot", "$farm: house too hot", "${f(t)} °C · set ${f(set)} °C (+${f(t - set)})")
        }
        return out
    }

    // ---- what this phone has done about each alarm (attended / snoozed), kept in preferences --------------------------
    private const val PREFS = "flockit_farm_alarms"
    fun rules(ctx: Context): Rules {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Rules(p.getBoolean("on", true), p.getInt("offlineMin", 5), p.getFloat("coldBelow", 3f).toDouble(), p.getFloat("hotAbove", 6f).toDouble())
    }
    fun setRules(ctx: Context, r: Rules) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", r.on).putInt("offlineMin", r.offlineMin.coerceIn(2, 120))
            .putFloat("coldBelow", r.coldBelow.toFloat().coerceIn(0.5f, 15f)).putFloat("hotAbove", r.hotAbove.toFloat().coerceIn(0.5f, 15f)).apply()
    }
    fun attend(ctx: Context, id: String) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("ack|$id", true).remove("snooze|$id").apply()
    fun snooze(ctx: Context, id: String, minutes: Int) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        .putLong("snooze|$id", System.currentTimeMillis() + minutes * 60_000L).apply()

    /** Whether alarm [id] should ring now; an alarm no longer true forgets being attended or snoozed. */
    fun shouldRing(ctx: Context, id: String, active: Boolean): Boolean {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!active) { if (p.contains("ack|$id") || p.contains("snooze|$id")) p.edit().remove("ack|$id").remove("snooze|$id").apply(); return false }
        if (p.getBoolean("ack|$id", false)) return false
        return System.currentTimeMillis() >= p.getLong("snooze|$id", 0L)
    }
}

/** The alarm notifications: a loud channel that repeats its sound until answered, with Attended and Snooze. */
object FarmAlarmNotify {
    const val CHANNEL = "flockit_farm_alarms"
    const val WATCH_CHANNEL = "flockit_farm_watch"
    const val ACTION_ATTEND = "com.example.flock.notify.ALARM_ATTEND"
    const val ACTION_SNOOZE = "com.example.flock.notify.ALARM_SNOOZE"
    const val EX_ID = "id"; const val EX_MIN = "min"

    fun channels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(CHANNEL, "Farm alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "The controller offline, the house too cold or too hot"
                setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                enableVibration(true); vibrationPattern = longArrayOf(0, 800, 400, 800)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            })
        if (mgr.getNotificationChannel(WATCH_CHANNEL) == null) mgr.createNotificationChannel(
            NotificationChannel(WATCH_CHANNEL, "Farm watch", NotificationManager.IMPORTANCE_MIN).apply { description = "Shown while the controller is watched" })
    }

    fun idOf(sid: String, key: String) = "$sid|$key"
    private fun code(id: String) = id.hashCode()

    private fun action(ctx: Context, act: String, id: String, min: Int, req: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, req, Intent(ctx, FarmAlarmReceiver::class.java).setAction(act).putExtra(EX_ID, id).putExtra(EX_MIN, min),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun ring(ctx: Context, id: String, a: FarmAlarms.Alarm) {
        channels(ctx)
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val open = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.let {
            PendingIntent.getActivity(ctx, code(id) + 9, it, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE) }
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(android.R.drawable.stat_sys_warning).setContentTitle(a.title).setContentText(a.text)
            .setCategory(Notification.CATEGORY_ALARM).setOngoing(true).setAutoCancel(false).setOnlyAlertOnce(false)
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Attended", action(ctx, ACTION_ATTEND, id, 0, code(id) + 1)).build())
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Snooze 10 min", action(ctx, ACTION_SNOOZE, id, 10, code(id) + 2)).build())
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Snooze 30 min", action(ctx, ACTION_SNOOZE, id, 30, code(id) + 3)).build())
        open?.let { b.setContentIntent(it) }
        if (Build.VERSION.SDK_INT < 26) {
            @Suppress("DEPRECATION") b.setPriority(Notification.PRIORITY_MAX)
            @Suppress("DEPRECATION") b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
        }
        val n = b.build().apply { flags = flags or Notification.FLAG_INSISTENT }     // the sound repeats until answered
        try { mgr.notify(code(id), n) } catch (e: SecurityException) { }
    }

    fun clear(ctx: Context, id: String) =
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(code(id))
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

/** Restarts the watch after the phone starts or the app is updated. */
class FarmWatchBootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) { FarmWatch.start(ctx) }
}

object FarmWatch {
    /** Starts the watch when the alarms are on (from the app, on boot, after an update). */
    fun start(ctx: Context) {
        if (!FarmAlarms.rules(ctx).on) { stop(ctx); return }
        try {
            val i = Intent(ctx, FarmWatchService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        } catch (e: Exception) { /* not allowed now (background start): the app starts it when opened */ }
    }
    fun stop(ctx: Context) { try { ctx.stopService(Intent(ctx, FarmWatchService::class.java)) } catch (e: Exception) { } }
}

/**
 * Reads the newest rows of every farm's Sensors tab once a minute (only farms that have had controller readings), and
 * rings or clears the alarms. Runs as a foreground service — Android keeps it alive and lets it reach the network with
 * the screen off — with a quiet notification saying it is watching. It never writes to the sheet.
 */
class FarmWatchService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var wake: android.os.PowerManager.WakeLock? = null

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

    private fun watchNote(text: String): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, FarmAlarmNotify.WATCH_CHANNEL) else @Suppress("DEPRECATION") Notification.Builder(this)
        return b.setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("FlockIt farm watch").setContentText(text).setOngoing(true).build()
    }

    private suspend fun loop() {
        // the CPU kept awake (a little) so a minute is a minute with the screen off: these are livestock alarms
        wake = (getSystemService(Context.POWER_SERVICE) as android.os.PowerManager)
            .newWakeLock(android.os.PowerManager.PARTIAL_WAKE_LOCK, "flockit:farmwatch").apply { setReferenceCounted(false); acquire() }
        val db = FlockDatabase.getDatabase(applicationContext, scope)
        val auth = GoogleAuthManager(applicationContext)
        val sync = SheetsSyncManager(auth, db)
        while (scope.isActive) {
            val rules = FarmAlarms.rules(this)
            if (!rules.on) { stopSelf(); return }
            val nowS = System.currentTimeMillis() / 1000
            var watched = 0; var ringing = 0
            for (farm in runCatching { db.farmRegistryDao().getAllFarmsOnce() }.getOrDefault(emptyList())) {
                val sid = farm.spreadsheetId
                if (db.sensorDao().lastRow(sid) == null) continue                       // never had a controller
                watched++
                if (auth.authState.value.isSignedIn) runCatching { sync.pullSensors(sid, overlap = 5) }
                val latest = db.sensorDao().latestOnce(sid)
                val lastReading = db.sensorDao().latestReading(sid)
                val active = FarmAlarms.evaluate(farm.farmName, latest, lastReading, nowS, rules).associateBy { it.key }
                for (key in listOf("offline", "cold", "hot")) {
                    val id = FarmAlarmNotify.idOf(sid, key)
                    val a = active[key]
                    if (FarmAlarms.shouldRing(this, id, a != null) && a != null) { FarmAlarmNotify.ring(this, id, a); ringing++ }
                    else if (a == null) FarmAlarmNotify.clear(this, id)
                }
            }
            if (watched == 0) { stopSelf(); return }
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            runCatching { mgr.notify(WATCH_ID, watchNote(if (ringing > 0) "$ringing alarm(s) ringing" else "Watching $watched farm(s) · all well")) }
            delay(60_000)
        }
    }

    override fun onDestroy() {
        job?.cancel(); scope.coroutineContext[Job]?.cancel()
        runCatching { wake?.release() }
        super.onDestroy()
    }

    companion object { const val WATCH_ID = 7_301 }
}
