package com.example.flock.domain

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * v106: how much the flock eats today, from the ground up. One product, no rule on top of it:
 *
 *     feed today = birds eating × what a bird of the flock's weight eats (Ross–Cobb midpoint) × the farm's factor
 *
 *  - **Weight**: every weighing so far, not today's alone. The birds grow along the breed's curve from where they are; a weighing
 *    (± 3 % for the catch and the scale, more for few birds, more for chicks) moves the estimate by what it is worth.
 *  - **The farm's factor**: feed poured ÷ feed the curves give for the same birds. Three sources, each weighted by how sure it is:
 *    the curves themselves (1.00), the farm's earlier batches at the same weight, and this batch's last [WINDOW] days taken
 *    TOGETHER. One day's bags swing by ± 15 % (feed stays in the lines and the pans), their sum over a week hardly does.
 *  - **Feeding checks**: pans seen empty early say the birds would have eaten more than was poured, pans never empty that they ate
 *    less; such a day counts only in that direction.
 *
 * It replaces FeedDecision's plan (v93–v105): hold yesterday's pour, +15 % a day at most, +5 / +10 % after an empty pan. Those
 * hung today's bags on yesterday's: the same birds on the same day were given 16.1, 18.4 and 21. Replayed on the farm's September
 * batch (days 5–33) the old plan moved by −31 % to +48 % from one day to the next, this one by +1 to +15 % (the birds' growth), and
 * it was nearer to the next three days' feed (10.9 % against 12.8 %). Past bags can't push it up on their own: the curves
 * pull the factor back to 1 every day.
 */
object FeedNeed {
    /** a day of a batch: the weighing (g, birds on the scale), the birds that ate, the feed poured (kg, 0: not known), its check */
    data class Day(val day: Int, val weighedG: Double?, val weighed: Int, val eaters: Double, val pouredKg: Double,
                   val check: FeedDecision.Check? = null, val feedings: Int = 2,
                   /** birds were lifted: the average of those left (g) */
                   val leftG: Double? = null,
                   /** v130: every stretch the pans stood empty after the day's feedings, to the next loading (h), from the times entered on
                    *  the Feed card; null: not all seen (then only the first feeding's check counts) */
                   val gaps: List<Double>? = null)

    /** the flock's weight on a morning (g): before that day's weighing, with it, and its error as a share */
    data class Weight(val beforeG: Double, val g: Double, val sd: Double)

    private const val CHICK_G = 43.0
    /** growth from one day to the next strays from the breed's by about this share */
    private const val GROWTH_SD = 0.02
    private const val SCALE_SD = 0.03
    private const val CV = 0.12

    /** the weight a day later, on the breed's curve */
    fun grow(g: Double): Double = FeedReference.rossWeight(FeedReference.rossDay(g) + 1)

    /** the flock's weight every morning from day 0 to [to], from the weighings */
    fun weights(days: List<Day>, to: Int): Map<Int, Weight> {
        val by = days.associateBy { it.day }; val out = LinkedHashMap<Int, Weight>()
        var x = ln(CHICK_G); var p = 0.12 * 0.12
        for (d in 0..to) {
            if (d > 0) {
                by[d - 1]?.leftG?.takeIf { it > 0 }?.let { x = ln(it); p += 0.05 * 0.05 }
                x = ln(grow(exp(x))); p += GROWTH_SD * GROWTH_SD
            }
            val before = exp(x); val o = by[d]
            if (o?.weighedG != null && o.weighedG > 0) {
                var r = SCALE_SD * SCALE_SD + CV * CV / max(5, o.weighed) + (if (d < 4) 0.06 * 0.06 else 0.0)
                val e = ln(o.weighedG) - x; val z = abs(e) / sqrt(p + r)
                if (z > 3) r *= z * z / 9          // a weighing far off counts for little
                val k = p / (p + r); x += k * e; p *= 1 - k
            }
            out[d] = Weight(before, exp(x), sqrt(p))
        }
        return out
    }

    /** the feed the curves give [birds] of weight [g] on a morning, for the day (kg) */
    fun curveKg(g: Double, birds: Double): Double = birds * FeedReference.dayFor(g).midG / 1000

    /** a past batch of the farm: its weight, the curves' feed and the feed it was given, day by day */
    data class Past(val days: List<Triple<Double, Double, Double>>)

    /** chicks on trays and paper, and the first fill of the lines, teach nothing: from this day on */
    const val LEARN_FROM = 7
    const val WINDOW = 7

    /** what a day says the birds wanted (kg), [curve] = the curves' feed for them */
    private fun wanted(d: Day, curve: Double): Double {
        // v130: every feeding's empty stretch, the night's too (day 17: 16:45 lasted to 01:50, the next loaded 02:40)
        d.gaps?.takeIf { it.isNotEmpty() }?.let { g ->
            if (d.check?.stillFull == true) return min(d.pouredKg, curve)
            if (g.max() <= FeedDecision.lowerGapH(d.day)) return d.pouredKg
            val idle = g.sumOf { (it - FeedDecision.idleFromH(d.day)).coerceAtLeast(0.0) }.coerceIn(0.0, 12.0)
            return max(d.pouredKg * 24 / (24 - idle), curve)
        }
        val c = d.check ?: return d.pouredKg
        return when (FeedDecision.kindOf(c, d.feedings, d.day)) {
            FeedDecision.Kind.LOWER -> {
                // the hours empty past what the crop holds feed for were hours without eating
                val idle = ((FeedDecision.gapH(c, d.feedings, d.day) ?: 0.0) - FeedDecision.idleFromH(d.day)).coerceIn(0.0, 12.0)
                max(d.pouredKg * 24 / (24 - idle), curve)
            }
            FeedDecision.Kind.UPPER -> min(d.pouredKg, curve)
            else -> d.pouredKg
        }
    }

    fun past(days: List<Day>): Past {
        val w = weights(days, days.maxOfOrNull { it.day } ?: 0)
        return Past(days.filter { it.day >= LEARN_FROM && it.pouredKg > 0 && it.eaters > 0 }.map { d ->
            val g = w.getValue(d.day).g; val c = curveKg(g, d.eaters); Triple(g, c, wanted(d, c)) })
    }

    /** one source of the farm's factor: its value and its error */
    data class Source(val ratio: Double, val sd: Double)
    data class Factor(val k: Double, val sd: Double, val past: Source?, val now: Source?)

    private const val CURVE_SD = 0.05

    /** the farm's earlier batches at this weight: nearer weights count more */
    private fun pastAt(g: Double, past: List<Past>): Source? {
        var n = 0.0; val r = past.mapNotNull { b ->
            var a = 0.0; var c = 0.0; var m = 0.0
            b.days.forEach { (w, curve, fed) -> val u = ln(w / g) / 0.35; val s = exp(-u * u / 2); a += s * fed; c += s * curve; m += s }
            n += m; if (m < 1 || c <= 0) null else a / c
        }
        if (r.isEmpty()) return null
        return Source(r.average(), sqrt(0.07 * 0.07 * (1 + 1.0 / r.size) + 0.15 * 0.15 / n))
    }

    /** the farm's factor on the morning of [day] */
    fun factor(day: Int, weights: Map<Int, Weight>, days: List<Day>, past: List<Past>): Factor {
        val g = weights.getValue(day).g
        val h = pastAt(g, past)
        val t = days.filter { it.day in max(LEARN_FROM, day - WINDOW) until day && it.pouredKg > 0 && it.eaters > 0 }
        val now = if (t.isEmpty()) null else {
            val c = t.map { curveKg(weights.getValue(it.day).g, it.eaters) }
            // the feed left in the lines at both ends (14 % of a day each) and the days' own scatter shrink with the days added up
            Source(t.indices.sumOf { wanted(t[it], c[it]) } / c.sum(), sqrt(0.06 * 0.06 + 2 * (0.14 / t.size).let { it * it } + 0.05 * 0.05 / t.size))
        }
        var s = 1 / (CURVE_SD * CURVE_SD); var sx = s
        listOfNotNull(h, now).forEach { val w = 1 / (it.sd * it.sd); s += w; sx += w * it.ratio }
        return Factor((sx / s).coerceIn(0.85, 1.15), sqrt(1 / s), h, now)
    }

    data class Plan(
        val day: Int, val weight: Weight,
        /** what a bird of the weight eats today by each table (g) */
        val ref: FeedReference.Ref,
        val factor: Factor,
        /** a bird's feed today (g), the house's (kg), and its error as a share */
        val perBirdG: Double, val needKg: Double, val sd: Double,
        /** the least and the most birds of this weight take: the tables' lower less 15 %, their higher plus 15 % (chicks' trays waste more) (g a bird) */
        val minG: Double, val maxG: Double)

    /** today's feed for [eaters] birds. [days]: the batch so far (today's with its weighing), [past]: the farm's earlier batches */
    fun plan(day: Int, eaters: Double, days: List<Day>, past: List<Past> = emptyList()): Plan {
        val w = weights(days, day); val g = w.getValue(day)
        val ref = FeedReference.dayFor(g.g); val f = factor(day, w, days, past)
        val bird = ref.midG * f.k
        val most = 1.15 + 0.45 * ((10 - day) / 10.0).coerceIn(0.0, 1.0)
        return Plan(day, g, ref, f, bird, eaters * bird / 1000, sqrt(f.sd * f.sd + (0.85 * g.sd).let { it * it } + 0.03 * 0.03),
            min(ref.rossG, ref.cobbG) * 0.85, max(ref.rossG, ref.cobbG) * most)
    }
}
