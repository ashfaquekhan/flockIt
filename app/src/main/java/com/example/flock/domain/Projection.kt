package com.example.flock.domain

import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * What the app projects, in two forms:
 *
 *  - [history]: for every flock day, the values the app projected for it BEFORE that day's entry — worked out
 *    from the days before it only. Plotted beside the entries it shows how good the projections were; past
 *    the last entry it is the forecast. Because it is recomputed from the records, the whole line exists for
 *    a flock that is already running, and the phone and the sheet show the same numbers.
 *  - [litShare] and [grown]: projections that move with the clock — the weight since the last weighing, the
 *    feed and water gone so far today.
 *
 * Pure Kotlin, no Android.
 */
object Projection {
    /** One flock day as entered, with the feed plan the app made for it. */
    data class DayIn(
        val day: Int,
        /** weighed that day (null: no weighing) */
        val weightG: Double?,
        /** birds alive after the day's deaths, culls and lifting */
        val live: Int,
        val deaths: Int,
        /** feed entered that day, kg — what was eaten the day before (0: nothing entered) */
        val usedKg: Double,
        /** the plan's feed for this day, kg (v63: for the birds that ate it) */
        val planKg: Double,
        /** the birds that ate during this day: those left, and the lifted until their truck (v63) */
        val eaters: Double = live.toDouble(),
        /** kilos lifted till the end of this day (v63: FCR is feed over the birds in the house AND the kilos sold) */
        val liftedKg: Double = 0.0,
        /** the average of the birds left after a lifting this day, g (v63: the days after are carried on from it) */
        val afterLiftG: Double? = null
    )

    /** What was projected for a day from the days before it (null: nothing to project from). */
    data class DayOut(
        val day: Int, val weightG: Double?,
        /** feed expected to be entered that day (eaten the day before): house kg, per bird, running total per bird */
        val feedKg: Double?, val feedPerBirdG: Double?, val cumFeedPerBirdG: Double?,
        val fcr: Double?, val deaths: Double?, val cumMortPct: Double?, val live: Double?,
        /** what was held at its safe limit ([Safety]): "weight", "feed", "fcr", "deaths" (v66) */
        val held: Set<String> = emptySet(),
        /** v136: the house's feed from day 0 with this day's entry, kg: what was entered and the days projected in between */
        val cumFeedKg: Double? = null
    )

    /**
     * @param days        every day of the flock from 0, in order
     * @param entry       birds the flock started with
     * @param lastEntered the last day anything was entered (days after it are a forecast from that day)
     * @param grow        weight (g) of a bird that weighed the first argument, the second argument days later
     * @param startG      the weight to grow from before the first weighing (a placed chick)
     * @param stdMortPct  the standard's daily mortality % for a flock day (used until the flock has its own)
     * @param carrySd     see [IntakeForecast.forecast]
     */
    fun history(
        days: List<DayIn>, entry: Int, lastEntered: Int, grow: (Double, Double) -> Double, startG: Double,
        stdMortPct: (Int) -> Double, carrySd: Double,
        /** the breed's weight (g), feed a bird a day (g) and FCR for a flock day: the yardsticks of [Safety] (v66) */
        stdWeightG: ((Int) -> Double)? = null, stdFeedG: ((Int) -> Double)? = null, stdFcr: ((Int) -> Double)? = null
    ): List<DayOut> {
        val by = days.associateBy { it.day }
        val out = ArrayList<DayOut>(days.size)
        // running totals of what was entered, by day
        var cumKg = 0.0; var cumDeaths = 0
        val cumKgAt = HashMap<Int, Double>(); val cumDeathsAt = HashMap<Int, Int>()
        for (d in days) { cumKg += d.usedKg; cumDeaths += d.deaths; cumKgAt[d.day] = cumKg; cumDeathsAt[d.day] = cumDeaths }
        // feed per bird till date, as entered: each day's feed over the birds that ate it (the feed entered on day x was eaten on x − 1)
        var cumPb = 0.0
        val cumPbAt = HashMap<Int, Double>()
        for (d in days) { val ate = by[d.day - 1]?.eaters ?: 0.0; if (ate > 0) cumPb += d.usedKg * 1000 / ate; cumPbAt[d.day] = cumPb }

        for (d in days) {
            val n = d.day
            if (n < 1) { out += DayOut(n, null, null, null, null, null, null, null, null); continue }
            val k = minOf(n - 1, lastEntered)                    // the last day known when projecting day n
            val ahead = n - k                                     // 1 = the usual next-day projection
            val known = days.filter { it.day <= k }
            val base = by[k]

            // weight: the last weighing carried along the growth curve
            // (v63: after a lifting, from the average of the birds left — the heavier or lighter ones went on the trucks)
            val w0 = known.lastOrNull { it.afterLiftG != null || it.weightG != null }
            val held = mutableSetOf<String>()
            val weight0 = if (w0 != null) grow((w0.afterLiftG ?: w0.weightG)!!, (n - w0.day).toDouble()) else grow(startG, n.toDouble())
            val weight = stdWeightG?.let { st -> Safety.weight(weight0, st(n)).also { if (it.held) held += "weight" }.value } ?: weight0

            // deaths: the flock's own recent daily rate (newer days count more), the standard until it has one
            var rate: Double? = null
            for (x in known) {
                if (x.day < 1) continue
                val before = (by[x.day - 1]?.live ?: entry).takeIf { it > 0 } ?: continue
                val r = x.deaths * 100.0 / before
                rate = if (rate == null) r else 0.7 * rate + 0.3 * r
            }
            val dayRate = Safety.dailyMortPct(rate ?: stdMortPct(n), stdMortPct(n)).also { if (it.held) held += "deaths" }.value
            val liveBase = (base?.live ?: entry).toDouble()
            val liveBefore = liveBase * (1 - dayRate / 100).pow(ahead - 1)
            val deaths = liveBefore * dayRate / 100
            val live = liveBefore - deaths
            val cumMort = if (entry > 0) ((cumDeathsAt[k] ?: 0) + (liveBase - live)) * 100.0 / entry else null

            // feed entered on day n = eaten during day n−1: the plan for that day × what the flock has shown so far
            val hist = known.mapNotNull { x -> val next = by[x.day + 1] ?: return@mapNotNull null
                if (next.day > k || next.usedKg <= 0 || x.planKg <= 0) null else IntakeForecast.Day(x.day, x.planKg, next.usedKg) }
            val plan = by[n - 1]?.planKg ?: 0.0
            val f = IntakeForecast.forecast(hist, plan, carrySd)
            val feedKg = if (plan <= 0) null else if (f.learning) plan else if (ahead == 1) f.load else f.mean
            // feed of the days between the last entry and day n (a forecast more than one day ahead)
            var between = 0.0
            for (m in (k + 1) until n) between += (by[m - 1]?.planKg ?: 0.0) * (if (f.learning) 1.0 else f.ratio)
            val cumFeed = feedKg?.let { (cumKgAt[k] ?: 0.0) + between + it }
            // the birds that ate the feed entered on day n: yesterday's eaters when yesterday is known, else the projected count
            val ateYesterday = if (ahead == 1) (by[n - 1]?.eaters ?: liveBase) else liveBefore
            // per bird till date: what was entered, each day over its own birds, and the days projected in between
            var betweenPb = 0.0
            for (m in (k + 1) until n) {
                val birds = liveBase * (1 - dayRate / 100).pow((m - 1 - k).coerceAtLeast(0))
                if (birds > 0) betweenPb += (by[m - 1]?.planKg ?: 0.0) * (if (f.learning) 1.0 else f.ratio) * 1000 / birds
            }
            val perBird0 = feedKg?.let { if (ateYesterday > 0) it * 1000 / ateYesterday else null }
            val perBird = perBird0?.let { pb -> stdFeedG?.let { st -> Safety.feed(pb, st(n)).also { if (it.held) held += "feed" }.value } ?: pb }
            val soldKg = base?.liftedKg ?: 0.0
            val madeKg = live * weight / 1000 + soldKg
            val fcr = Safety.finite(cumFeed?.let { if (madeKg > 0) it / madeKg else null })?.let { f ->
                stdFcr?.let { st -> Safety.fcr(f, st(n)).also { if (it.held) held += "fcr" }.value } ?: f }
            out += DayOut(
                n, weight, Safety.finite(feedKg), Safety.finite(perBird),
                Safety.finite(perBird?.let { (cumPbAt[k] ?: 0.0) + betweenPb + it }),
                fcr, Safety.finite(deaths), Safety.finite(cumMort)?.coerceIn(0.0, 100.0), Safety.finite(live)?.coerceAtLeast(0.0), held, Safety.finite(cumFeed)
            )
        }
        return out
    }

    /** Share (0–1) of a day's eating done by [hour] (0–24): birds eat while the lights are on ([light] 0–1 at an hour). */
    fun litShare(hour: Double, light: (Double) -> Double): Double {
        var done = 0.0; var all = 0.0
        var t = 0.125
        while (t < 24.0) { val l = light(t); all += l; if (t <= hour) done += l; t += 0.25 }
        return if (all > 0) (done / all).coerceIn(0.0, 1.0) else (hour / 24).coerceIn(0.0, 1.0)
    }

    /** A weight carried forward [days] along the curve; [gainFactor] slows (or speeds) the growth since the weighing. */
    fun grown(weightG: Double, days: Double, grow: (Double, Double) -> Double, gainFactor: Double = 1.0): Double =
        if (days <= 0) weightG else weightG + (grow(weightG, days) - weightG) * gainFactor
}

/**
 * Evenness of the flock. The true CV needs birds weighed one by one. When birds are weighed in groups
 * (ten in a crate), the group averages still carry it: the average of n birds varies √n less than single
 * birds do, so   bird CV ≈ spread between the group averages × √(birds per group).
 * It is a rough figure — few groups, and a light or heavy corner of the house counts as unevenness too — so
 * it is pooled over the last weighings and shown as an estimate.
 */
object Uniformity {
    /** One weighing: each group's average weight (g) and the birds in it. Returns (CV as a fraction)², and its degrees of freedom. */
    fun relVariance(groups: List<Pair<Double, Int>>): Pair<Double, Int>? {
        val g = groups.filter { it.first > 0 && it.second > 0 }
        if (g.size < 3) return null
        val mean = g.sumOf { it.first * it.second } / g.sumOf { it.second }
        val meanOfMeans = g.map { it.first }.average()
        val between = g.sumOf { (it.first - meanOfMeans) * (it.first - meanOfMeans) } / (g.size - 1)
        val perGroup = g.map { it.second }.average()
        return if (mean > 0) between * perGroup / (mean * mean) to g.size - 1 else null
    }

    /** CV % estimated from the last [use] weighings that had three or more groups (newest last in [weighings]). */
    fun cvFromGroups(weighings: List<List<Pair<Double, Int>>>, use: Int = 3): Double? {
        val v = weighings.mapNotNull { relVariance(it) }.takeLast(use)
        if (v.isEmpty()) return null
        val df = v.sumOf { it.second }
        return sqrt(max(0.0, v.sumOf { it.first * it.second } / df)) * 100
    }
}
