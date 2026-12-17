package com.example.flock.notify

import android.content.Context

/**
 * v123: this phone's own switches for one flock: whether its alarms ring here and whether its alerts (feedings, pans empty, checks,
 * tasks, the air outside rising) are shown here. Kept on the phone; v126: "Save for all phones" puts them in the farm
 * (alarmsAll), and every phone takes them once when it next reads the farm — after that each phone may change its own again.
 */
object HerePrefs {
    private fun p(ctx: Context) = ctx.getSharedPreferences("flockit_here", Context.MODE_PRIVATE)
    fun alarms(ctx: Context, flockId: String?): Boolean = flockId == null || p(ctx).getBoolean("alarms|$flockId", true)
    fun alerts(ctx: Context, flockId: String?): Boolean = flockId == null || p(ctx).getBoolean("alerts|$flockId", true)
    fun setAlarms(ctx: Context, flockId: String, on: Boolean) = p(ctx).edit().putBoolean("alarms|$flockId", on).apply()
    fun setAlerts(ctx: Context, flockId: String, on: Boolean) = p(ctx).edit().putBoolean("alerts|$flockId", on).apply()
    /** v126: one flock's switches saved for every phone (farm alarmsAll) */
    data class Shared(val flockId: String, val alarms: Boolean, val alerts: Boolean, val at: Long)
    fun parseAll(s: String): List<Shared> = s.split(';').mapNotNull { p ->
        val f = p.split(',').map { it.trim() }
        if (f.size < 4 || f[0].isBlank()) null else f[3].toLongOrNull()?.let { Shared(f[0], f[1] == "1", f[2] == "1", it) } }
    /** [old] with [fid]'s switches replaced by these, saved at [at] */
    fun withShared(old: String, fid: String, alarms: Boolean, alerts: Boolean, at: Long): String =
        (parseAll(old).filter { it.flockId != fid } + Shared(fid, alarms, alerts, at))
            .joinToString(";") { it.flockId + "," + (if (it.alarms) 1 else 0) + "," + (if (it.alerts) 1 else 0) + "," + it.at }
    /** Switches saved for every phone that this phone has not taken yet become its own (it can change them again after);
     *  true when something changed here. */
    fun applyShared(ctx: Context, all: String): Boolean {
        var changed = false
        parseAll(all).forEach { s ->
            if (s.at > p(ctx).getLong("shared|${s.flockId}", 0L)) {
                p(ctx).edit().putBoolean("alarms|${s.flockId}", s.alarms).putBoolean("alerts|${s.flockId}", s.alerts)
                    .putLong("shared|${s.flockId}", s.at).apply()
                changed = true
            }
        }
        return changed
    }
    /** the flock a farm's alarms and alerts are for: its running one (the latest started, not closed) */
    fun runningFlockId(flocks: List<com.example.flock.data.FlockEntity>): String? =
        flocks.filter { !it.deleted && it.status != "closed" }.maxByOrNull { it.startDate }?.flockId
}
