package com.example.flock.notify

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * v93: "Pans empty?" a few hours after the day's first feeding was loaded (the feeding check). Snooze puts it off 30 min;
 * saving the empty time on the Feed card takes it away.
 */
object FeedCheckNotify {
    const val AFTER_H = 3L
    private const val SNOOZE_MIN = 30L
    private const val ACTION_FIRE = "com.example.flock.notify.FEEDCHECK"
    private const val ACTION_SNOOZE = "com.example.flock.notify.FEEDCHECK_SNOOZE"
    private const val CODE = 0x46EC

    private fun intent(ctx: Context, action: String, day: Int) = Intent(ctx, FeedCheckReceiver::class.java).apply {
        this.action = action; putExtra("day", day)
    }
    private fun pi(ctx: Context, code: Int, i: Intent) =
        PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** the reminder for a feeding loaded at [loadedAtMs]: at loading + [AFTER_H] h; none when that has already passed */
    fun schedule(ctx: Context, day: Int, loadedAtMs: Long, now: Long = System.currentTimeMillis()) {
        val at = loadedAtMs + AFTER_H * 3_600_000L
        cancel(ctx)
        if (at <= now) return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(ctx, CODE, intent(ctx, ACTION_FIRE, day))) } catch (e: Exception) { }
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try { am.cancel(pi(ctx, CODE, intent(ctx, ACTION_FIRE, 0))) } catch (e: Exception) { }
        (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(CODE)
    }

    fun post(ctx: Context, day: Int) {
        TaskNotify.ensureChannel(ctx)
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, TaskNotify.CHANNEL_ID) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(com.example.R.drawable.ic_stat_flockit)
            .setContentTitle("Pans empty?")
            .setContentText("First feeding · Day $day")
            .setContentIntent(FlockItOpen.intent(ctx, CODE + 1))
            .setAutoCancel(true)
            .addAction(@Suppress("DEPRECATION") Notification.Action.Builder(0, "Snooze ${SNOOZE_MIN}m", pi(ctx, CODE + 2, intent(ctx, ACTION_SNOOZE, day))).build())
        try { mgr.notify(CODE, b.build()) } catch (e: SecurityException) { }
    }

    internal fun onReceive(ctx: Context, i: Intent) {
        val day = i.getIntExtra("day", 0)
        when (i.action) {
            ACTION_FIRE -> post(ctx, day)
            ACTION_SNOOZE -> {
                (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(CODE)
                val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
                try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + SNOOZE_MIN * 60_000L,
                    pi(ctx, CODE, intent(ctx, ACTION_FIRE, day))) } catch (e: Exception) { }
            }
        }
    }
}

class FeedCheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = FeedCheckNotify.onReceive(context, intent)
}
