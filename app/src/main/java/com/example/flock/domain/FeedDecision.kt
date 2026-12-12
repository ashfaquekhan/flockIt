package com.example.flock.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * v93: what birds eat at a body weight, from the breeders' own tables (as-hatched): Ross 308 AP and Cobb500, both 2022.
 * Intake follows weight far more closely than age, and at the same weight the fast strains differ by a few percent only, so
 * the plan uses the midpoint of the two at the flock's weight and their spread as its error. v95: the tables are the
 * engine's ([com.example.flock.engine.PhysiologicalEngine.STANDARDS]) — one copy for the ideal lines and the plan.
 */
object FeedReference {
    /** day → (weight g, intake that day g/bird) */
    private val ROSS: List<Triple<Int, Double, Double>> = com.example.flock.engine.PhysiologicalEngine.STANDARDS.map { Triple(it.day, it.bwRoss, it.dFeedRoss) }
    private val COBB: List<Triple<Int, Double, Double>> = com.example.flock.engine.PhysiologicalEngine.STANDARDS.map { Triple(it.day, it.bwCobb, it.dFeedCobb) }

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
    /** Ross weight at a day (g), for the growth from one day to the next */
    fun rossWeight(day: Double): Double = at(ROSS, day) { it.second }
}

/**
 * v93: how much feed to give each day, safe whatever the strain, with every input's error carried (research: "Robust feed
 * decisions under error", Dec 2026). Birds are fed to appetite; the number is the pour, never a ration:
 *  - need = the birds × what birds of the flock's weight eat (Ross–Cobb midpoint) × the flock's own appetite × the heat;
 *  - the appetite is learned ONLY from days with a feeding check (first feeding loaded at / its pans empty at): bags poured
 *    alone never teach it, so pouring more cannot make the plan ask for more;
 *  - a little above the need (75th percentile of its error, 5 % at most): running short costs growth, a little extra costs spill;
 *  - pans empty more than 2 h (3 h from day 14) before the next feeding: +5 % the next day, more than 4 h: +10 % and a warning;
 *  - the pour falls below the last one only after the pans were still not empty on 3 days running, by 5 % a day at most;
 *    it rises by 15 % a day at most (not when the pans stood empty more than 4 h);
 *    feed given in past days never holds it (v95: it is eaten or spilt, the birds are as hungry as their weight — v93 did);
 *  - whole bags, the part of a bag left over carried to the next day (rounding never piles up).
 * The thresholds (2–3 h / 4 h, +5 / +10 %, 3 days, 5 %, 15 %, the error sizes) are engineering choices from that report, to
 * be tuned on the farm's own batches.
 */
object FeedDecision {
    /** pans empty longer than this before the next feeding: the birds wanted more. v96: 3 h from day 14, when the crop holds feed for 3–4 h (Svihus 2010, Sacranie 2017) */
    const val LOWER_GAP_H = 2.0
    const val LOWER_GAP_GROWN_H = 3.0
    const val GROWN_DAY = 14
    fun lowerGapH(day: Int): Double = if (day >= GROWN_DAY) LOWER_GAP_GROWN_H else LOWER_GAP_H
    const val ALARM_GAP_H = 4.0
    const val CUT_DAYS = 3
    const val CUT_MAX = 0.05
    const val RISE_MAX = 0.15
    /** v95: the most poured over the need without a check asking for more */
    const val MARGIN_MAX = 0.05
    /** the heat's effect from day 21: intake falls 1.4 % a °C the house runs above its target (Andretta et al. 2021) */
    const val HEAT_PER_C = 0.014
    /**
     * v97: the farm's rule: what is not confirmed on the farm stays out of the bags. They come from the weight, the breeds' curves
     * and the feeding checks; the heat (sensors, outside, forecast) is shown, not applied. True once the farm's own checked days
     * show that its birds eat less on hot days.
     */
    const val HEAT_CONFIRMED = false
    fun heatFactor(day: Int, heatExcessC: Double?): Double =
        if (day >= HEAT_FROM_DAY && heatExcessC != null) (1 - HEAT_PER_C * heatExcessC).coerceIn(0.7, 1.0) else 1.0
    const val HEAT_FROM_DAY = 21
    /** feed for weight: green to 1.05, amber to 1.10, red above */
    const val AMBER = 1.05
    const val RED = 1.10

    /** a day's feeding check: the first feeding's minutes after midnight, loaded and empty; [stillFull]: not empty by the next */
    data class Check(val loadedMin: Int?, val emptyMin: Int?, val stillFull: Boolean,
                     /** v99: the farm's own time for the second feeding (minutes after midnight); null: the plan's */
                     val nextMin: Int? = null) {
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
    /**
     * hours the pans stood empty before the next feeding; null: not known. v98: the feedings share the hours of light of the day
     * ([DaySchedule]: 18 h → 9 h apart for 2, 6 h for 3); before, 24 h, which called pans eaten on time "empty early".
     */
    fun gapH(c: Check?, feedings: Int, day: Int): Double? =
        c?.tookH?.let { took -> (if (c.nextMin != null && c.loadedMin != null) ((c.nextMin - c.loadedMin + 1440) % 1440) / 60.0
            else com.example.flock.engine.PhysiologicalEngine.lightHours(day, 0) / feedings.coerceIn(1, 8)) - took }

    enum class Kind { EXACT, LOWER, UPPER }
    /** [day]: the day the check was made */
    fun kindOf(c: Check?, feedings: Int, day: Int): Kind? = when {
        c == null -> null
        c.stillFull -> Kind.UPPER
        else -> gapH(c, feedings, day)?.let { if (it > lowerGapH(day)) Kind.LOWER else Kind.EXACT }
    }

    /** a past day: feed poured during it (kg), the birds that ate (mid-day), their weight at its end (g), its check */
    data class Day(val day: Int, val pouredKg: Double, val birds: Double, val weightG: Double, val check: Check?)

    /** the appetite: ln(eaten ÷ reference at the weight), its variance, how many checked days it rests on */
    data class Appetite(val a: Double, val p: Double, val used: Int) { val k: Double get() = exp(a) }

    /**
     * One scalar filter over the checked days (prior: as the breeds, SD 0.10; it may drift 1 % a day). A day the pans
     * stood empty too long ([lowerGapH]) only says the birds would have eaten more (a lower bound), a day still full only
     * that they ate less (an upper bound): those move it in that direction only. An entry far off (more than 5 of its SDs)
     * is left out, one 3–5 SDs off counts less.
     */
    fun appetite(days: List<Day>, feedings: Int): Appetite {
        var a = 0.0; var p = 0.10 * 0.10; var used = 0; var last: Int? = null
        for (d in days.sortedBy { it.day }) {
            last?.let { p += 0.0001 * (d.day - it) }; last = d.day
            val kind = kindOf(d.check, feedings, d.day) ?: continue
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

    /**
     * v96: the temperature a broiler in heat takes the air for (°C): the broiler index is 0.85 × dry + 0.15 × wet bulb (Tao and
     * Xin 2003; De Baets et al. 2026 on 4,314 readings), counted from the same air at 60 % RH. 20 % more humidity is about
     * 0.5 °C (v93 took 3 °C, the brooding table's, which cut about 4 % of the feed for it).
     */
    fun feltC(tC: Double, rhPct: Double?): Double =
        if (rhPct == null) tC else tC + 0.15 * (Ventilation.wetBulbC(tC, rhPct) - Ventilation.wetBulbC(tC, 60.0))

    /** the mean °C the house ran above its target over the readings ([feltC], weighted by the time each covers) */
    fun heatExcessC(readings: List<Triple<Long, Double, Double?>>, target: (Long) -> Double?): Double? {
        val r = readings.sortedBy { it.first }
        if (r.size < 2) return null
        var sum = 0.0; var span = 0.0
        for (i in 0 until r.size - 1) {
            val dt = (r[i + 1].first - r[i].first).coerceIn(0, 1800).toDouble()
            val tg = target(r[i].first) ?: continue
            val eff = feltC(r[i].second, r[i].third)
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
     * yesterday's whole bags left over (+) or took ahead (−).
     */
    fun plan(day: Int, birds: Double, weightNextG: Double, appetite: Appetite, heatExcessC: Double?, lastPourKg: Double?,
             checks: List<Check?>, feedings: Int, bagKg: Double, carryBags: Double = 0.0): Plan {
        val ref = FeedReference.at(weightNextG)
        val heatF = if (HEAT_CONFIRMED) heatFactor(day, heatExcessC) else 1.0
        val needKg = birds * ref.midG * appetite.k * heatF / 1000.0
        val sd = sqrt(ref.spread * ref.spread + 0.02 * 0.02 + appetite.p + 0.03 * 0.03)
        val gap = gapH(checks.lastOrNull(), feedings, day - 1)
        val lastFull = checks.lastOrNull()?.stillFull == true
        val alarm = !lastFull && gap != null && gap > ALARM_GAP_H
        val raise = when { lastFull || gap == null -> 0.0; gap > ALARM_GAP_H -> 0.10; gap > lowerGapH(day - 1) -> 0.05; else -> 0.0 }
        val want = needKg * (1 + min(MARGIN_MAX, 0.67 * sd)) * (1 + raise)
        var pour = want; var limit: String? = null
        if (lastPourKg != null && lastPourKg > 0) {
            val kinds = checks.mapIndexed { i, c -> kindOf(c, feedings, day - checks.size + i) }
            val cutOk = kinds.size >= CUT_DAYS && kinds.takeLast(CUT_DAYS).all { it == Kind.UPPER }
            if (pour < lastPourKg) {
                if (cutOk) { val floor = lastPourKg * (1 - CUT_MAX); if (pour < floor) { pour = floor; limit = "cut" } }
                else { pour = lastPourKg; limit = "hold" }
            } else if (pour > lastPourKg * (1 + RISE_MAX) && !alarm) { pour = lastPourKg * (1 + RISE_MAX); limit = "rise" }
        }
        val exact = if (bagKg > 0) pour / bagKg else 0.0
        val bags = if (exact <= 0) 0 else max(1, (exact + carryBags.coerceIn(-1.0, 1.0)).roundToInt())
        return Plan(ref, appetite, heatF, needKg, sd, want, raise, alarm, pour, limit, exact, bags,
            checks.mapIndexed { i, c -> kindOf(c, feedings, day - checks.size + i) }.takeLast(CUT_DAYS))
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
