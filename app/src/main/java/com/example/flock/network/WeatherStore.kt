package com.example.flock.network

import android.content.Context

/**
 * The hourly weather at the farm's location, kept on the phone: every refresh adds the newest hours (and the
 * past days the weather service still has), so the days of a running flock stay available — also offline —
 * for the house and bird model. About 80 days are kept, per location.
 */
object WeatherStore {
    private const val KEEP_DAYS = 80L
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("flockit_weather", Context.MODE_PRIVATE)
    private fun key(lat: Double, lon: Double) = String.format(java.util.Locale.US, "%.2f,%.2f", lat, lon)

    fun load(ctx: Context, lat: Double, lon: Double): List<HourPoint> =
        (prefs(ctx).getString(key(lat, lon), "") ?: "").split(';').mapNotNull { part ->
            val f = part.split('|'); if (f.size < 3) return@mapNotNull null
            val t = f[1].toDoubleOrNull(); val rh = f[2].toDoubleOrNull()
            if (t != null && rh != null && f[0].length >= 16) HourPoint(f[0], t, rh, f.getOrNull(3)?.toIntOrNull(), f.getOrNull(4) != "n") else null
        }

    /** Lays [fresh] over what is stored (newer wins hour by hour), saves it and returns everything, oldest first. */
    fun merge(ctx: Context, lat: Double, lon: Double, fresh: List<HourPoint>): List<HourPoint> {
        if (fresh.isEmpty()) return load(ctx, lat, lon)
        val all = LinkedHashMap<String, HourPoint>()
        load(ctx, lat, lon).forEach { all[it.time] = it }
        fresh.forEach { all[it.time] = it }
        val cutoff = try { java.time.LocalDate.parse(fresh.last().date).minusDays(KEEP_DAYS).toString() } catch (e: Exception) { "" }
        val kept = all.values.filter { it.date >= cutoff }.sortedBy { it.time }
        prefs(ctx).edit().putString(key(lat, lon), kept.joinToString(";") { "${it.time}|${it.tempC}|${it.rhPct}|${it.code ?: ""}|${if (it.isDay) "d" else "n"}" }).apply()
        return kept
    }

    /** The first stored date for a location ("" when nothing is stored). */
    fun firstDate(ctx: Context, lat: Double, lon: Double): String = load(ctx, lat, lon).firstOrNull()?.date ?: ""
}

/** What the phone remembers about how the app is shown (not farm data): the weather switch. */
object ViewPrefs {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("flockit_view", Context.MODE_PRIVATE)
    fun weatherOn(ctx: Context): Boolean = prefs(ctx).getBoolean("weather_on", true)
    fun setWeatherOn(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("weather_on", on).apply()
    /** v83: the flock's feeding as picked on the feed card ("hand|times|even", "-" = the plan's) */
    fun feedChoice(ctx: Context, flockId: String): com.example.flock.ui.screens.FeedChoice =
        decodeFeedChoice(prefs(ctx).getString("feed_choice_$flockId", null))
    fun setFeedChoice(ctx: Context, flockId: String, c: com.example.flock.ui.screens.FeedChoice) =
        prefs(ctx).edit().putString("feed_choice_$flockId", encodeFeedChoice(c)).apply()
    /** v86: a check marked done (flock|day|check) */
    fun checkDone(ctx: Context, key: String): Boolean = prefs(ctx).getBoolean("done_$key", false)
    fun setCheckDone(ctx: Context, key: String, done: Boolean) = prefs(ctx).edit().putBoolean("done_$key", done).apply()
    fun encodeFeedChoice(c: com.example.flock.ui.screens.FeedChoice): String =
        listOf(c.hand?.let { if (it) "1" else "0" } ?: "-", c.times?.toString() ?: "-", if (c.even) "1" else "0",
            c.bags?.let { c.bagsDay.toString() + ":" + it } ?: "-",
            c.at?.joinToString(",") ?: "-", c.atDay.toString(),
            c.split?.let { c.splitDay.toString() + ":" + it.joinToString(",") } ?: "-").joinToString("|")
    fun decodeFeedChoice(s: String?): com.example.flock.ui.screens.FeedChoice {
        val p = s?.split("|") ?: return com.example.flock.ui.screens.FeedChoice()
        // v96: "day:bags", the bags set on the slider for that day
        val bags = p.getOrNull(3)?.split(":")?.let { b -> val d = b.getOrNull(0)?.toIntOrNull(); val n = b.getOrNull(1)?.toDoubleOrNull()
            if (d != null && n != null && n > 0) d to n else null }
        // v118: "day:a,b,c", the feedings' shares set on the split slider for that day
        val split = p.getOrNull(6)?.split(":")?.let { b -> val d = b.getOrNull(0)?.toIntOrNull()
            val l = b.getOrNull(1)?.split(",")?.map { it.toDoubleOrNull() }
            if (d != null && l != null && l.size >= 2 && l.all { it != null && it >= 0 }) d to l.map { it!! } else null }
        return com.example.flock.ui.screens.FeedChoice(p.getOrNull(0)?.let { if (it == "1") true else if (it == "0") false else null },
            p.getOrNull(1)?.toIntOrNull(), p.getOrNull(2) == "1",
            bags?.second, bags?.first ?: -1,
            p.getOrNull(4)?.split(",")?.map { it.toDoubleOrNull() }?.takeIf { l -> l.isNotEmpty() && l.all { it != null && it >= 0 && it < 24 } }?.map { it!! },
            p.getOrNull(5)?.toIntOrNull() ?: -1,
            split?.second, split?.first ?: -1)
    }
}
