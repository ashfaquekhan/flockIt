package com.example.flock.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * v93: what birds eat at a body weight, from the breeders' own tables (as-hatched): Ross 308 (Aviagen 2022) and Cobb500
 * (Cobb-Vantress 2022). Intake follows weight far more closely than age, and at the same weight the fast strains differ
 * by a few percent only, so the plan uses the midpoint of the two at the flock's weight and their spread as its error.
 * Cobb gives days 0–7 only as a total (180 g); it is split in Ross's day shape.
 */
object FeedReference {
    /** day → (weight g, intake that day g/bird) */
    private val ROSS: List<Triple<Int, Double, Double>> = listOf(
        0 to (44.0 to 0.0), 1 to (62.0 to 12.0), 2 to (81.0 to 16.0), 3 to (102.0 to 20.0), 4 to (125.0 to 24.0), 5 to (151.0 to 27.0),
        6 to (181.0 to 31.0), 7 to (213.0 to 35.0), 8 to (249.0 to 39.0), 9 to (288.0 to 44.0), 10 to (330.0 to 48.0),
        11 to (376.0 to 52.0), 12 to (425.0 to 57.0), 13 to (477.0 to 62.0), 14 to (533.0 to 67.0), 15 to (592.0 to 72.0),
        16 to (655.0 to 77.0), 17 to (720.0 to 83.0), 18 to (789.0 to 88.0), 19 to (860.0 to 94.0), 20 to (935.0 to 100.0),
        21 to (1012.0 to 105.0), 22 to (1092.0 to 111.0), 23 to (1174.0 to 117.0), 24 to (1258.0 to 122.0), 25 to (1345.0 to 128.0),
        26 to (1434.0 to 134.0), 27 to (1524.0 to 139.0), 28 to (1616.0 to 145.0), 29 to (1710.0 to 150.0), 30 to (1805.0 to 156.0),
        31 to (1901.0 to 161.0), 32 to (1999.0 to 166.0), 33 to (2097.0 to 171.0), 34 to (2196.0 to 176.0), 35 to (2296.0 to 180.0),
        36 to (2396.0 to 185.0), 37 to (2496.0 to 189.0), 38 to (2597.0 to 193.0), 39 to (2697.0 to 197.0), 40 to (2798.0 to 201.0),
        41 to (2898.0 to 204.0), 42 to (2998.0 to 207.0), 49 to (3681.0 to 225.0)
    ).map { (d, p) -> Triple(d, p.first, p.second) }

    private val COBB: List<Triple<Int, Double, Double>> = run {
        val rossWeek = ROSS.filter { it.first in 1..7 }.sumOf { it.third }
        val week = listOf(0 to 42.0, 1 to 55.0, 2 to 71.0, 3 to 90.0, 4 to 112.0, 5 to 138.0, 6 to 168.0, 7 to 202.0).map { (d, w) ->
            Triple(d, w, if (d == 0) 0.0 else ROSS[d].third * 180.0 / rossWeek)
        }
        week + listOf(
            8 to (240.0 to 40.0), 9 to (283.0 to 44.0), 10 to (330.0 to 50.0), 11 to (382.0 to 57.0), 12 to (440.0 to 64.0),
            13 to (503.0 to 73.0), 14 to (570.0 to 80.0), 15 to (639.0 to 84.0), 16 to (711.0 to 91.0), 17 to (786.0 to 98.0),
            18 to (864.0 to 105.0), 19 to (945.0 to 111.0), 20 to (1029.0 to 118.0), 21 to (1116.0 to 125.0), 22 to (1205.0 to 131.0),
            23 to (1296.0 to 137.0), 24 to (1390.0 to 143.0), 25 to (1486.0 to 149.0), 26 to (1583.0 to 154.0), 27 to (1682.0 to 160.0),
            28 to (1783.0 to 165.0), 29 to (1886.0 to 169.0), 30 to (1989.0 to 174.0), 31 to (2094.0 to 178.0), 32 to (2200.0 to 183.0),
            33 to (2306.0 to 187.0), 34 to (2413.0 to 191.0), 35 to (2521.0 to 194.0), 36 to (2629.0 to 198.0), 37 to (2738.0 to 202.0),
            38 to (2846.0 to 206.0), 39 to (2954.0 to 209.0), 40 to (3062.0 to 213.0), 41 to (3170.0 to 217.0), 42 to (3278.0 to 220.0),
            49 to (4001.0 to 247.0)
        ).map { (d, p) -> Triple(d, p.first, p.second) }
    }

    /** the day (fractional) a table reaches weight [w] g */
    private fun dayAt(t: List<Triple<Int, Double, Double>>, w: Double): Double {
        if (w <= t.first().second) return t.first().first.toDouble()
        for (i in 1 until t.size) {
            val (d0, w0, _) = t[i - 1]; val (d1, w1, _) = t[i]
            if (w <= w1) return d0 + (d1 - d0) * (w - w0) / (w1 - w0)
        }
        return t.last().first.toDouble()
    }
    /** a column of a table at a fractional day */
    private fun at(t: List<Triple<Int, Double, Double>>, day: Double, col: (Triple<Int, Double, Double>) -> Double): Double {
        if (day <= t.first().first) return col(t.first())
        for (i in 1 until t.size) {
            val a = t[i - 1]; val b = t[i]
            if (day <= b.first) return col(a) + (col(b) - col(a)) * (day - a.first) / (b.first - a.first)
        }
        return col(t.last())
    }
    /** what a bird eats on the day it grows to [w] g (g/day; the intake on a table's day is for growing to that day's weight) */
    private fun intakeAt(t: List<Triple<Int, Double, Double>>, w: Double) = at(t, max(1.0, dayAt(t, w))) { it.third }
    private fun cumAt(t: List<Triple<Int, Double, Double>>, w: Double): Double {
        val d = dayAt(t, w); var sum = 0.0
        for (r in t) { if (r.first == 0) continue; val prev = t[t.indexOf(r) - 1]
            if (r.first <= d) sum += r.third * (r.first - prev.first)   // day 42 → 49 is one row: its intake for each of the 7 days
            else { if (d > prev.first) sum += r.third * (d - prev.first); break } }
        return sum
    }

    data class Ref(val rossG: Double, val cobbG: Double) {
        val midG: Double get() = (rossG + cobbG) / 2
        /** half the gap between the two strains, as a share of the midpoint */
        val spread: Double get() = if (midG > 0) abs(cobbG - rossG) / 2 / midG else 0.0
    }
    fun at(weightG: Double): Ref = Ref(intakeAt(ROSS, weightG), intakeAt(COBB, weightG))
    /** feed a bird has eaten by the time it weighs [weightG] (g), midpoint of the two strains */
    fun cumMid(weightG: Double): Double = (cumAt(ROSS, weightG) + cumAt(COBB, weightG)) / 2
    /** Ross 308 weight at a day (g), for the growth from one day to the next */
    fun rossWeight(day: Double): Double = at(ROSS, day) { it.second }
}

/**
 * v93: how much feed to give each day, safe whatever the strain, with every input's error carried (research: "Robust feed
 * decisions under error", Dec 2026). Birds are fed to appetite; the number is the pour, never a ration:
 *  - need = the birds × what birds of the flock's weight eat (Ross–Cobb midpoint) × the flock's own appetite × the heat;
 *  - the appetite is learned ONLY from days with a feeding check (first feeding loaded at / its pans empty at): bags poured
 *    alone never teach it, so pouring more cannot make the plan ask for more;
 *  - a little above the need (75th percentile of its error): running short costs growth, a little extra costs spill;
 *  - pans empty more than 2 h before the next feeding: +5 % the next day, more than 4 h: +10 % and a warning;
 *  - the pour falls below the last one only after the pans were still not empty on 3 days running, by 5 % a day at most;
 *    it rises by 15 % a day at most (not when the pans stood empty more than 4 h), and not at all while the feed poured to
 *    date is already more than 5 % above what birds eat to reach the flock's weight, unless a check shows the pans empty early;
 *  - whole bags, the part of a bag left over carried to the next day (rounding never piles up).
 * The thresholds (2 h / 4 h, +5 / +10 %, 3 days, 5 %, 15 %, the error sizes) are engineering choices from that report, to
 * be tuned on the farm's own batches.
 */
object FeedDecision {
    const val LOWER_GAP_H = 2.0
    const val ALARM_GAP_H = 4.0
    const val CUT_DAYS = 3
    const val CUT_MAX = 0.05
    const val RISE_MAX = 0.15
    /** the heat's effect from day 21: intake falls 1.4 % a °C the house runs above its target (Andretta et al. 2021) */
    const val HEAT_PER_C = 0.014
    const val HEAT_FROM_DAY = 21
    /** feed for weight: green to 1.05, amber to 1.10, red above */
    const val AMBER = 1.05
    const val RED = 1.10

    /** a day's feeding check: the first feeding's minutes after midnight, loaded and empty; [stillFull]: not empty by the next */
    data class Check(val loadedMin: Int?, val emptyMin: Int?, val stillFull: Boolean) {
        /** hours the first feeding took to be eaten (an empty time before the loading time is after midnight) */
        val tookH: Double? get() = if (loadedMin == null || emptyMin == null) null else ((emptyMin - loadedMin + 1440) % 1440) / 60.0
        val done: Boolean get() = stillFull || tookH != null
        companion object {
            fun of(loaded: String, empty: String): Check? {
                val l = minutes(loaded); val full = empty.trim().equals("none", true); val e = if (full) null else minutes(empty)
                return if (l == null && e == null && !full) null else Check(l, e, full)
            }
            fun minutes(s: String): Int? = Regex("^(\\d{1,2}):(\\d{2})$").find(s.trim())?.let { m ->
                val h = m.groupValues[1].toInt(); val mm = m.groupValues[2].toInt(); if (h in 0..23 && mm in 0..59) h * 60 + mm else null }
        }
    }
    /** hours the pans stood empty before the next feeding ([feedings] a day, evenly apart); null: not known */
    fun gapH(c: Check?, feedings: Int): Double? = c?.tookH?.let { 24.0 / feedings.coerceIn(1, 8) - it }

    enum class Kind { EXACT, LOWER, UPPER }
    fun kindOf(c: Check?, feedings: Int): Kind? = when {
        c == null -> null
        c.stillFull -> Kind.UPPER
        else -> gapH(c, feedings)?.let { if (it > LOWER_GAP_H) Kind.LOWER else Kind.EXACT }
    }

    /** a past day: feed poured during it (kg), the birds that ate (mid-day), their weight at its end (g), its check */
    data class Day(val day: Int, val pouredKg: Double, val birds: Double, val weightG: Double, val check: Check?)

    /** the appetite: ln(eaten ÷ reference at the weight), its variance, how many checked days it rests on */
    data class Appetite(val a: Double, val p: Double, val used: Int) { val k: Double get() = exp(a) }

    /**
     * One scalar filter over the checked days (prior: as the breeds, SD 0.10; it may drift 1 % a day). A day the pans
     * stood empty more than 2 h early only says the birds would have eaten more (a lower bound), a day still full only
     * that they ate less (an upper bound): those move it in that direction only. An entry far off (more than 5 of its SDs)
     * is left out, one 3–5 SDs off counts less.
     */
    fun appetite(days: List<Day>, feedings: Int): Appetite {
        var a = 0.0; var p = 0.10 * 0.10; var used = 0; var last: Int? = null
        for (d in days.sortedBy { it.day }) {
            last?.let { p += 0.0001 * (d.day - it) }; last = d.day
            val kind = kindOf(d.check, feedings) ?: continue
            if (d.pouredKg <= 0 || d.birds <= 0 || d.weightG <= 0) continue
            val ref = FeedReference.at(d.weightG).midG
            if (ref <= 0) continue
            val y = ln(d.pouredKg * 1000 / d.birds / ref)
            if (kind == Kind.LOWER && y <= a) continue
            if (kind == Kind.UPPER && y >= a) continue
            var r2 = (if (d.day < 14) 0.08 else 0.04).let { it * it }
            val z = abs(y - a) / sqrt(p + r2)
            if (z > 5) continue
            if (z > 3) r2 *= z * z / 9
            val k = p / (p + r2); a += k * (y - a); p *= (1 - k); used++
        }
        return Appetite(a, p, used)
    }

    /** the mean °C the house ran above its target over the readings (T + 0.15 × (RH − 60), weighted by the time each covers) */
    fun heatExcessC(readings: List<Triple<Long, Double, Double?>>, target: (Long) -> Double?): Double? {
        val r = readings.sortedBy { it.first }
        if (r.size < 2) return null
        var sum = 0.0; var span = 0.0
        for (i in 0 until r.size - 1) {
            val dt = (r[i + 1].first - r[i].first).coerceIn(0, 1800).toDouble()
            val tg = target(r[i].first) ?: continue
            val eff = r[i].second + 0.15 * ((r[i].third ?: 60.0) - 60.0)
            sum += max(0.0, eff - tg) * dt; span += dt
        }
        return if (span >= 3600) sum / span else null
    }

    data class Plan(
        /** what a bird of the flock's weight eats, Ross and Cobb (g/day) */
        val ref: FeedReference.Ref,
        val appetite: Appetite,
        val heatF: Double,
        /** the need, whole house (kg) */
        val needKg: Double,
        /** its error as a share */
        val sd: Double,
        /** the pour before the limits (need + margin + the check's raise) (kg) */
        val wantKg: Double,
        /** +0.05 / +0.10 from the last check */
        val raise: Double,
        /** the pans stood empty more than 4 h */
        val alarm: Boolean,
        /** the pour, after the limits (kg) */
        val pourKg: Double,
        /** why the pour is not what is wanted: "hold" (no evidence to cut), "cut" (cut at 5 %), "rise" (capped at +15 %) */
        val limit: String?,
        val bagsExact: Double,
        val bags: Int,
        /** the last checks, newest last */
        val recentChecks: List<Kind?>,
    ) {
        val needPerBirdG: Double get() = ref.midG * appetite.k * heatF
    }

    /**
     * Today's pour for [birds] (mid-day) growing to [weightNextG] g by the end of the day. [lastPourKg]: the last day's
     * pour entered (null: none yet). [checks]: the last days' checks, oldest first, yesterday last. [carryBags]: what
     * yesterday's whole bags left over (+) or took ahead (−). [trim]: the farm's own feed trim (1.0 = none).
     */
    fun plan(day: Int, birds: Double, weightNextG: Double, appetite: Appetite, heatExcessC: Double?, lastPourKg: Double?,
             checks: List<Check?>, feedings: Int, bagKg: Double, carryBags: Double = 0.0, trim: Double = 1.0,
             forWeight: Double? = null): Plan {
        val ref = FeedReference.at(weightNextG)
        val heatF = if (day >= HEAT_FROM_DAY && heatExcessC != null) (1 - HEAT_PER_C * heatExcessC).coerceIn(0.7, 1.0) else 1.0
        val needKg = birds * ref.midG * appetite.k * heatF * trim / 1000.0
        val sd = sqrt(ref.spread * ref.spread + 0.02 * 0.02 + appetite.p + 0.03 * 0.03)
        val gap = gapH(checks.lastOrNull(), feedings)
        val lastFull = checks.lastOrNull()?.stillFull == true
        val alarm = !lastFull && gap != null && gap > ALARM_GAP_H
        val raise = when { lastFull || gap == null -> 0.0; gap > ALARM_GAP_H -> 0.10; gap > LOWER_GAP_H -> 0.05; else -> 0.0 }
        val want = needKg * (1 + 0.67 * sd) * (1 + raise)
        var pour = want; var limit: String? = null
        if (lastPourKg != null && lastPourKg > 0) {
            val kinds = checks.map { kindOf(it, feedings) }
            val cutOk = kinds.size >= CUT_DAYS && kinds.takeLast(CUT_DAYS).all { it == Kind.UPPER }
            if (pour < lastPourKg) {
                if (cutOk) { val floor = lastPourKg * (1 - CUT_MAX); if (pour < floor) { pour = floor; limit = "cut" } }
                else { pour = lastPourKg; limit = "hold" }
            } else if (pour > lastPourKg && (forWeight ?: 0.0) > AMBER && raise == 0.0) {
                // already fed more than its weight needs (feed for weight above 1.05) and no check says the pans ran empty
                // early: a shortfall is unlikely, so no rise until a check shows one
                pour = lastPourKg; limit = "hold"
            } else if (pour > lastPourKg * (1 + RISE_MAX) && !alarm) { pour = lastPourKg * (1 + RISE_MAX); limit = "rise" }
        }
        val exact = if (bagKg > 0) pour / bagKg else 0.0
        val bags = if (exact <= 0) 0 else max(1, (exact + carryBags.coerceIn(-1.0, 1.0)).roundToInt())
        return Plan(ref, appetite, heatF, needKg, sd, want, raise, alarm, pour, limit, exact, bags,
            checks.takeLast(CUT_DAYS).map { kindOf(it, feedings) })
    }

    /** v93: feed poured to date against what birds eat to reach the weighed weight: green to 1.05, amber to 1.10, red above */
    fun forWeight(cumPouredPerBirdG: Double, weightG: Double): Double? =
        FeedReference.cumMid(weightG).takeIf { it > 0 && cumPouredPerBirdG > 0 }?.let { cumPouredPerBirdG / it }

    /** the water to feed ratio of a day; null without both */
    fun waterRatio(waterL: Double?, feedKg: Double): Double? = if (waterL != null && waterL > 0 && feedKg > 0) waterL / feedKg else null
    /** the day's water against the flock's own recent ratio: below 0.85 of it is a warning (check lines and birds first) */
    fun waterLow(todayRatio: Double?, recent: List<Double>): Boolean {
        if (todayRatio == null || recent.size < 3) return false
        val med = recent.sorted()[recent.size / 2]
        return todayRatio < 0.85 * med
    }
    @Suppress("unused") private fun clamp(x: Double, lo: Double, hi: Double) = min(hi, max(lo, x))
}
