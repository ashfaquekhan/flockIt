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
 * v123: when the farm has set the feedings to come (their times or bags), a notice [BEFORE_MIN] minutes before the next one only:
 * "Feeding 2 at 17:30 · 9.0 bags". One at a time; set again after each loading or change.
 */
object NextFeedNotify {
    const val BEFORE_MIN = 15L
    private const val ACTION = "com.example.flock.notify.NEXTFEED"
    private const val CODE = 0x46F1

    private fun pi(ctx: Context, i: Intent) = PendingIntent.getBroadcast(ctx, CODE, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    private fun intent(ctx: Context, title: String = "", text: String = "") = Intent(ctx, NextFeedReceiver::class.java).apply {
        action = ACTION; putExtra("title", title); putExtra("text", text) }

    /** the notice for the feeding at [feedAtMs]; none when its 15 minutes before have passed */
    fun schedule(ctx: Context, feedAtMs: Long, title: String, text: String, now: Long = System.currentTimeMillis()) {
        val at = feedAtMs - BEFORE_MIN * 60_000L
        cancel(ctx, keepShown = true)
        if (at <= now) return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi(ctx, intent(ctx, title, text))) } catch (e: Exception) { }
    }

    fun cancel(ctx: Context, keepShown: Boolean = false) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        try { am.cancel(pi(ctx, intent(ctx))) } catch (e: Exception) { }
        if (!keepShown) (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(CODE)
    }

    internal fun post(ctx: Context, title: String, text: String) {
        TaskNotify.ensureChannel(ctx)
        val mgr = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(ctx, TaskNotify.CHANNEL_ID) else @Suppress("DEPRECATION") Notification.Builder(ctx)
        b.setSmallIcon(com.example.R.drawable.ic_stat_flockit).setContentTitle(title).setContentText(text)
            .setContentIntent(FlockItOpen.intent(ctx, CODE + 1)).setAutoCancel(true)
        try { mgr.notify(CODE, b.build()) } catch (e: SecurityException) { }
    }
}

class NextFeedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NextFeedNotify.post(context, intent.getStringExtra("title") ?: "Feeding", intent.getStringExtra("text") ?: "")
    }
}
