package com.example.flock.ui.screens

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

/** One feeding poured into the lines: when, and how many bags. */
data class FeedEvent(val t: Long, val bags: Double)

/**
 * Feedings entered on the Output page ("bags + Enter"), kept on this phone per flock. They drive the
 * feeder in the coop animation; the day's feed used is still entered on the Entry tab as before.
 */
object FeedLog {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("flockit_feedlog", Context.MODE_PRIVATE)

    fun load(ctx: Context, flockId: String): List<FeedEvent> =
        (prefs(ctx).getString(flockId, "") ?: "").split(";").mapNotNull { part ->
            val kv = part.split(":"); if (kv.size != 2) return@mapNotNull null
            val t = kv[0].toLongOrNull(); val b = kv[1].toDoubleOrNull()
            if (t != null && b != null && b > 0) FeedEvent(t, b) else null
        }.sortedBy { it.t }

    private fun save(ctx: Context, flockId: String, list: List<FeedEvent>) {
        // keep the last 7 days
        val cutoff = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        prefs(ctx).edit().putString(flockId, list.filter { it.t >= cutoff }.joinToString(";") { "${it.t}:${it.bags}" }).apply()
    }

    fun add(ctx: Context, flockId: String, bags: Double, t: Long = System.currentTimeMillis()): List<FeedEvent> {
        val list = load(ctx, flockId) + FeedEvent(t, bags)
        save(ctx, flockId, list); return list
    }

    fun undoLast(ctx: Context, flockId: String): List<FeedEvent> {
        val list = load(ctx, flockId).dropLast(1)
        save(ctx, flockId, list); return list
    }
}

/**
 * Every feeding known: those on the sheet (each day's "HH:mm=bags") and any logged on this phone before v47 that the
 * sheet does not have (same time within two minutes counts as the same feeding).
 */
fun feedEvents(rows: List<com.example.flock.data.DailyDataEntity>, local: List<FeedEvent>, zone: ZoneId): List<FeedEvent> {
    val sheet = rows.flatMap { r ->
        val date = try { LocalDate.parse(r.date) } catch (e: Exception) { return@flatMap emptyList<FeedEvent>() }
        com.example.flock.data.parseFeedings(r.feedings).mapNotNull { (t, bags) ->
            val h = t.substringBefore(":").toIntOrNull() ?: return@mapNotNull null
            val m = t.substringAfter(":").toIntOrNull() ?: return@mapNotNull null
            FeedEvent(date.atTime(h.coerceIn(0, 23), m.coerceIn(0, 59)).atZone(zone).toInstant().toEpochMilli(), bags)
        }
    }
    return (sheet + local.filter { l -> sheet.none { kotlin.math.abs(it.t - l.t) < 120_000 } }).sortedBy { it.t }
}

/**
 * v101: the feedings still to come on a day with [logged] ones (hour, bags): the [plan]'s times after as many as are logged and
 * an hour at least after the last, sharing what is left of [dayBags].
 */
fun restOfDay(logged: List<Pair<Double, Double>>, plan: List<Double>, dayBags: Double): List<Pair<Double, Double>> {
    val last = logged.maxOfOrNull { it.first } ?: return emptyList()
    val times = plan.drop(logged.size).filter { it >= last + 1 }
    val left = dayBags - logged.sumOf { it.second }
    return if (times.isEmpty() || left <= 0) emptyList() else times.map { it to left / times.size }
}

/** Lighting programme: [lightHours] of light a day, the dark period ending at [darkEndHour] (05:00). */
data class LightProgram(val lightHours: Double, val darkEndHour: Double = 5.0) {
    val darkHours get() = (24.0 - lightHours).coerceIn(0.0, 24.0)
    val darkStartHour get() = ((darkEndHour - darkHours) % 24 + 24) % 24
    /** 0 = dark, 1 = full light, with 20-minute dimming at dusk and dawn. */
    fun level(hour: Double): Double {
        if (darkHours < 0.01) return 1.0
        val sinceDarkStart = ((hour - darkStartHour) % 24 + 24) % 24
        val ramp = 1.0 / 3.0
        return when {
            sinceDarkStart < ramp -> 1.0 - sinceDarkStart / ramp               // dusk
            sinceDarkStart < darkHours -> 0.0                                    // night
            sinceDarkStart < darkHours + ramp -> (sinceDarkStart - darkHours) / ramp // dawn
            else -> 1.0
        }
    }
    fun isLight(hour: Double) = level(hour) > 0.5
}

/** What the feeder and the birds' hunger look like right now. */
data class FeederState(
    val levelKg: Double,        // feed left in the lines and pans
    val capacityKg: Double,     // feed that fills every open pan
    val hoursToEmpty: Double?,  // at the current eating rate (null when empty)
    val emptyForH: Double,      // hours since the pans ran empty (0 while there is feed)
    val givenTodayBags: Double,
    val lastFedAt: Long?,
    val hunger: Double          // 0 fed … 1 very hungry, grows gradually once the pans are empty
) {
    /** Share of the open pans holding feed (feed beyond that waits in the hopper). */
    val fillFrac get() = if (capacityKg > 0) (levelKg / capacityKg).coerceAtMost(1.0) else 0.0
    val hopperKg get() = max(0.0, levelKg - capacityKg)
}

/** The feedings logged in the last day and a half, on a clock where today's midnight (farm time) is 0. */
fun loggedFeedings(events: List<FeedEvent>, now: Long, zone: ZoneId, kgPerBag: Double): List<com.example.flock.domain.FlockNeeds.Feeding> {
    // hours from the midnight of the day [now] is on (today, or the day on the time slider)
    val midnight = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()
    return events.filter { it.t <= now && it.t >= now - 36L * 3600_000 }
        .map { com.example.flock.domain.FlockNeeds.Feeding((it.t - midnight) / 3600_000.0, it.bags * kgPerBag) }
}

/**
 * What the farm window shows of the feed: feed in the pans and how hungry the birds are, taken from the
 * likelihood model ([com.example.flock.domain.FlockNeeds]) — no clock time for "empty" is claimed any more.
 */
fun feederState(events: List<FeedEvent>, zone: ZoneId, needs: com.example.flock.domain.FlockNeeds.State, capacityKg: Double): FeederState {
    val today = LocalDate.now(zone)
    val givenToday = events.filter { Instant.ofEpochMilli(it.t).atZone(zone).toLocalDate() == today }.sumOf { it.bags }
    return FeederState(needs.feedLeftKg, capacityKg, null, needs.emptyForH, givenToday, events.lastOrNull()?.t, needs.hungry)
}
