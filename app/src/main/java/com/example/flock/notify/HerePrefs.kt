package com.example.flock.notify

import android.content.Context

/**
 * v123: this phone's own switches for one flock: whether its alarms ring here and whether its alerts (feedings, pans empty, checks,
 * tasks, the air outside rising) are shown here. Kept on the phone only — each person sharing a farm sets their own.
 */
object HerePrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("flockit_here", Context.MODE_PRIVATE)
    fun alarms(ctx: Context, flockId: String?): Boolean = flockId == null || p(ctx).getBoolean("alarms|$flockId", true)
    fun alerts(ctx: Context, flockId: String?): Boolean = flockId == null || p(ctx).getBoolean("alerts|$flockId", true)
    fun setAlarms(ctx: Context, flockId: String, on: Boolean) = p(ctx).edit().putBoolean("alarms|$flockId", on).apply()
    fun setAlerts(ctx: Context, flockId: String, on: Boolean) = p(ctx).edit().putBoolean("alerts|$flockId", on).apply()
    /** the flock a farm's alarms and alerts are for: its running one (the latest started, not closed) */
    fun runningFlockId(flocks: List<com.example.flock.data.FlockEntity>): String? =
        flocks.filter { !it.deleted && it.status != "closed" }.maxByOrNull { it.startDate }?.flockId
}
