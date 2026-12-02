package com.example.flock.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Crowding (v74): how many kilos of bird a square metre of the floor holds before the birds start to die of it, how many
 * days the flock has before it gets there, and how many birds to lift to stay under it.
 *
 * The cap (kg/m²) is the smallest of
 *  - the season's cap for an open-sided house: summer 30, monsoon 33, winter 36, other 34,
 *    less 0.5 for every °C the day's outside high is above 30 (at most 5) and 1 when the air is 85 % humid or more;
 *  - the farm's own: the lowest density at which deaths doubled for two days running in its earlier flocks ([learn]);
 *  - the farm setting.
 * Ahead, the flock grows along its own curve ([grow]) and loses birds at its recent daily rate.
 * Pure Kotlin.
 */
object Congestion {
    const val MARGIN = 1.0             // kg/m² kept under the cap when working out a thinning
    const val LOOK_DAYS = 14
    const val DEATHS_UP = 2.0          // deaths this many times the flock's usual rate
    const val DEATHS_UP_MIN_PCT = 0.06 // and at least this % a day

    fun seasonCap(season: String): Double = when (season.trim().lowercase()) {
        "summer" -> 30.0
        "monsoon", "rainy" -> 33.0
        "winter" -> 36.0
        else -> 34.0
    }

    /** The cap for the day: season, less the day's heat and humidity. */
    fun weatherCap(season: String, outHighC: Double?, rhPct: Double?): Double {
        val hot = outHighC?.let { min(5.0, max(0.0, (it - 30.0) * 0.5)) } ?: 0.0
        val wet = if ((rhPct ?: 0.0) >= 85.0) 1.0 else 0.0
        return seasonCap(season) - hot - wet
    }

    fun cap(season: String, outHighC: Double?, rhPct: Double?, learned: Double?, farmCap: Double?): Double =
        listOfNotNull(weatherCap(season, outHighC, rhPct), learned, farmCap?.takeIf { it > 0 }).min()

    /** One past day of a flock: birds at its start, deaths, the density (kg/m²) the birds were at. */
    data class PastDay(val day: Int, val birdsAtStart: Int, val deaths: Int, val lifted: Int, val kgM2: Double)

    /**
     * The farm's own cap from one earlier flock: the lowest density (from day 25) at which the daily death rate was at
     * least [DEATHS_UP] × the flock's usual rate (the median of days 14–35) and at least [DEATHS_UP_MIN_PCT] %, two days
     * running. Null when it never happened.
     */
    fun learn(days: List<PastDay>): Double? {
        val rate = days.filter { it.birdsAtStart > 0 }.associate { it.day to it.deaths * 100.0 / it.birdsAtStart }
        val usual = days.filter { it.day in 14..35 && it.birdsAtStart > 0 && it.lifted == 0 }.map { rate[it.day]!! }.sorted()
        if (usual.size < 5) return null
        val base = usual[usual.size / 2]
        fun up(d: PastDay) = (rate[d.day] ?: 0.0).let { it >= DEATHS_UP * base && it >= DEATHS_UP_MIN_PCT }
        val byDay = days.associateBy { it.day }
        return days.filter { it.day >= 25 && it.kgM2 > 0 && up(it) && byDay[it.day + 1]?.let { n -> up(n) } == true }
            .minOfOrNull { it.kgM2 }
    }

    data class Outlook(
        val capKgM2: Double,
        val nowKgM2: Double,
        /** days until the density reaches the cap: 0 = now; null = not within [LOOK_DAYS] */
        val daysLeft: Int?,
        /** density each day ahead, today first */
        val ahead: List<Double>,
        /** birds to lift today to stay [MARGIN] under the cap (or, deaths up, under today's density) for 3 and 7 days (0 = none) */
        val lift3: Int, val lift7: Int,
        /** deaths are up while the house is close to its cap: thin now */
        val deathsUp: Boolean,
        /** the flock's recent and usual daily death rate, % */
        val recentPct: Double?, val usualPct: Double?
    )

    /**
     * @param live birds in the house now; [weightG] their average; [areaM2] the whole floor they can have
     * @param dayRatePct the flock's recent daily deaths, %
     * @param grow the average weight [days] on from [weightG]
     * @param recentPct the last 3 days' death rate, % a day; [usualPct] the flock's usual one (median of earlier days)
     */
    fun outlook(live: Int, weightG: Double, areaM2: Double, capKgM2: Double, dayRatePct: Double,
                grow: (Double, Int) -> Double, recentPct: Double?, usualPct: Double?): Outlook? {
        if (live <= 0 || weightG <= 0 || areaM2 <= 0 || !capKgM2.isFinite()) return null
        val r = (dayRatePct / 100).coerceIn(0.0, 0.05)
        fun birdsAt(n: Int) = live * (1 - r).pow(n)
        val ahead = (0..LOOK_DAYS).map { n -> birdsAt(n) * grow(weightG, n) / 1000 / areaM2 }
        val daysLeft = ahead.indexOfFirst { it >= capKgM2 }.takeIf { it >= 0 }
        val up = recentPct != null && usualPct != null && recentPct >= DEATHS_UP * usualPct && recentPct >= DEATHS_UP_MIN_PCT &&
            ahead[0] >= capKgM2 - 3
        // deaths up near the cap: the density they died at is the house's cap today, kept [MARGIN] under
        val keep = if (up) min(capKgM2, ahead[0]) - MARGIN else capKgM2 - MARGIN
        fun liftFor(h: Int): Int {
            val room = keep * areaM2 * 1000 / grow(weightG, h)   // birds the floor holds on day h
            return max(0, ceil(birdsAt(h) - room).toInt())
        }
        return Outlook(capKgM2, ahead[0], daysLeft, ahead, liftFor(3), liftFor(7), up, recentPct, usualPct)
    }
}
