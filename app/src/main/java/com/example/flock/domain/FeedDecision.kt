package com.example.flock.domain

import kotlin.math.abs
import kotlin.math.max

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
    /** the day (fractional) Ross reaches [weightG] */
    fun rossDay(weightG: Double): Double = dayAt(ROSS, weightG)
    /** v106: what a bird that weighs [weightG] in the morning eats that day: the tables' next day */
    fun dayFor(weightG: Double): Ref = Ref(at(ROSS, dayAt(ROSS, weightG) + 1) { it.third }, at(COBB, dayAt(COBB, weightG) + 1) { it.third })
}

/**
 * The feeding check (first feeding loaded at / its pans empty at), feed for weight, water and the heat's effect (v93). The day's
 * feed itself is [FeedNeed] (v106).
 */
object FeedDecision {
    /**
     * pans empty longer than this before the next feeding: the birds wanted more (the bags only; how long a feeding may wait is
     * [FeedSplit.maxGapH]). v110: from day 14 as long as a feeding is ever planned to wait, 4 h and from day 21 6 h (was 3 h): a gap the
     * plan itself put in the heat is not hunger and must not raise the bags.
     */
    const val LOWER_GAP_H = 2.0
    const val LOWER_GAP_GROWN_H = 3.0
    const val GROWN_DAY = 14
    fun lowerGapH(day: Int): Double = if (day >= GROWN_DAY) FeedSplit.maxGapH(day, true) else LOWER_GAP_H
    /** the hours of a gap that count as hours without eating: those past this */
    fun idleFromH(day: Int): Double = max(LOWER_GAP_GROWN_H, lowerGapH(day))
    const val ALARM_GAP_H = 4.0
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
            fun of(loaded: String, empties: String): Check? {
                // v110: the first feeding's; the later ones' stand behind it, each with its feeding's time
                val empty = empties.split(";").firstOrNull { ">" !in it } ?: ""
                val l = minutes(loaded); val full = empty.trim().equals("none", true); val e = if (full) null else minutes(empty)
                return if (l == null && e == null && !full) null else Check(l, e, full)
            }
            fun minutes(s: String): Int? = Regex("^(\\d{1,2}):(\\d{2})$").find(s.trim())?.let { m ->
                val h = m.groupValues[1].toInt(); val mm = m.groupValues[2].toInt(); if (h in 0..23 && mm in 0..59) h * 60 + mm else null }
        }
    }
    /**
     * hours the pans stood empty before the next feeding; null: not known. v98: the feedings share the hours of light of the day
     * ([DaySchedule]); v102: the farm's lights are never off, so 24 h: 12 h apart for 2, 8 h for 3.
     */
    fun gapH(c: Check?, feedings: Int, day: Int): Double? =
        c?.tookH?.let { took -> (if (c.nextMin != null && c.loadedMin != null) ((c.nextMin - c.loadedMin + 1440) % 1440) / 60.0
            else DaySchedule.LIGHT_H / feedings.coerceIn(1, 8)) - took }

    enum class Kind { EXACT, LOWER, UPPER }
    /** [day]: the day the check was made */
    fun kindOf(c: Check?, feedings: Int, day: Int): Kind? = when {
        c == null -> null
        c.stillFull -> Kind.UPPER
        else -> gapH(c, feedings, day)?.let { if (it > lowerGapH(day)) Kind.LOWER else Kind.EXACT }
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
}
