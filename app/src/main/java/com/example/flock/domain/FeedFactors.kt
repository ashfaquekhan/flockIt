package com.example.flock.domain

import kotlin.math.max

/**
 * v140: what may move the feed a flock wants today away from the day's plan, one entry a factor. To add one: give its number a key,
 * put the number in [Params] (OutputData.feedParams) and add a [Factor] to [ALL]. The Feed card, the mark on the bags slider and the
 * links of the property graph ([com.example.flock.graph.FlockGraph]) all come from the list; nothing else has to change.
 *
 * Every effect is against the last 3 days, not against an ideal: the farm's factor ([FeedNeed]) is learned from those days' bags, so
 * their heat is in the plan already. The result is shown beside the plan, for the farm to take; it moves no bags or hours by itself.
 */
object FeedFactors {
    /** °C the air ran over the target, mean of the day's 24 hours, against the last 3 days: by the air's temperature, and by its humidity */
    const val HEAT = "heatC"
    const val HUMID = "humidC"
    /** °C the house ran under its target, the same way */
    const val COLD = "coldC"
    /** yesterday's water to feed against the flock's own (1: as usual) */
    const val WATER = "water"
    /** 1: given or changed in the last [EVENT_DAYS] days */
    const val MEDICINE = "medicine"
    const val ROUTINE = "routine"
    const val EVENT_DAYS = 2

    class Params(val day: Int, private val v: Map<String, Double>) { operator fun get(key: String): Double? = v[key] }

    /** [share]: more (+) or less (−) feed as a share of the plan; null: seen, but how much it moves the feed is not known, so nothing is claimed */
    data class Effect(val key: String, val label: String, val share: Double?, val text: String)

    /**
     * [from]: the property it comes from and [to] what it moves, in the graph, with its direction ([sign]), [strength] and whether it acts
     * later ([lag]). [effect] null: nothing to say today.
     */
    class Factor(val key: String, val label: String, val from: String, val to: String, val sign: Int, val strength: Int, val lag: Boolean = false,
                 private val effect: (Params) -> Pair<Double?, String>?) {
        fun of(p: Params): Effect? = effect(p)?.let { (s, t) -> Effect(key, label, s, t) }
    }

    /** under this the house is as usual: the readings' own noise (the farm's house, 8–19 Dec 2026: hours stray 0.6 °C from the 3 days before) */
    private const val QUIET_C = 0.2
    private const val COLD_TELL_C = 0.5
    private fun f(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
    /** from day 21 a °C over the target costs 1.4 % of the feed (Andretta et al. 2021) */
    private fun heat(p: Params, key: String): Pair<Double?, String>? = p[key]?.takeIf { p.day >= FeedDecision.HEAT_FROM_DAY && kotlin.math.abs(it) >= QUIET_C }
        ?.let { c -> -FeedDecision.HEAT_PER_C * c to (if (c > 0) "+" else "−") + f(kotlin.math.abs(c)) + " °C" }

    val ALL: List<Factor> = listOf(
        Factor(HEAT, "heat", "heatLoad", "bags", -1, 1) { heat(it, HEAT) },
        Factor(HUMID, "humidity", "houseRh", "bags", -1, 1) { heat(it, HUMID) },
        // mild cold is said to raise the feed, hard cold lowered it by 22 % (Olfati et al. 2018, 12 °C): no number is given
        Factor(COLD, "cold", "houseTemp", "appetite", 0, 1) { p -> p[COLD]?.takeIf { it >= COLD_TELL_C }?.let { null to f(it) + " °C" } },
        Factor(WATER, "water low", "water", "appetite", +1, 2, lag = true) { p -> p[WATER]?.takeIf { it < 0.85 }?.let { null to "−" + Math.round((1 - it) * 100) + " %" } },
        Factor(MEDICINE, "medicine", "medicine", "appetite", 0, 1) { p -> p[MEDICINE]?.takeIf { it > 0 }?.let { null to "" } },
        Factor(ROUTINE, "routine", "routine", "appetite", 0, 1) { p -> p[ROUTINE]?.takeIf { it > 0 }?.let { null to "" } },
    )

    const val LEAST = -0.15
    const val MOST = 0.10
    data class Now(val effects: List<Effect>) {
        /** all the known effects together, kept within [LEAST]…[MOST] */
        val share: Double get() = (effects.mapNotNull { it.share }.fold(1.0) { a, s -> a * (1 + s) } - 1).coerceIn(LEAST, MOST)
    }
    fun now(p: Params, all: List<Factor> = ALL): Now = Now(all.mapNotNull { it.of(p) })

    /** [HEAT], [HUMID] and [COLD] of a day: the house today (measured, then expected) against the same hours of the last 3 days */
    fun houseParams(hours: List<HouseDay.Hour>): Map<String, Double> {
        fun over(t: Double, rh: Double, target: Double) = max(0.0, FeedDecision.feltC(t, rh) - target)
        val d = hours.mapNotNull { h ->
            val u = h.usualC ?: return@mapNotNull null; val tg = h.targetC ?: return@mapNotNull null; val ut = h.usualTargetC ?: tg; val urh = h.usualRh ?: h.rh
            val dry = over(h.houseC, urh, tg)
            Triple(dry - over(u, urh, ut), over(h.houseC, h.rh, tg) - dry, max(0.0, tg - h.houseC) - max(0.0, ut - u)) }
        if (d.size < 12) return emptyMap()
        return mapOf(HEAT to d.map { it.first }.average(), HUMID to d.map { it.second }.average(), COLD to d.map { it.third }.average())
    }
}

/** v140: a feeding that lasted clearly longer than the flock's own speed says: the farm is asked why, and what the app sees itself is put beside it */
object SlowFeed {
    /** this much longer, and by an hour at least. On the farm's 12 pours of 12–19 Dec 2026 it picks day 18's first one (11 h 35 m, about 9½ expected). */
    const val LONGER = 1.2
    const val LEAST_H = 1.0
    /** feedings seen to their end before it is judged */
    const val SEEN = 3

    /** [fromH], hours from the midnight of [day]; [tookH] so far when [still]: not empty yet when the next was loaded */
    data class Found(val day: Int, val fromH: Double, val tookH: Double, val expectedH: Double, val still: Boolean = false) {
        val time: String get() { val m = (Math.round(fromH * 60) % 1440).toInt(); return String.format("%02d:%02d", m / 60, m % 60) }
        val key: String get() = "$day|$time"
    }
    fun isSlow(tookH: Double, expectedH: Double) = tookH >= expectedH * LONGER && tookH - expectedH >= LEAST_H

    /** the newest slow feeding of [day] or the day before, judged by the feedings seen before its day */
    fun find(seen: List<FeedSplit.Seen>, day: Int): Found? = seen.filter { it.day in (day - 1)..day && it.tookH > 0 }.sortedWith(compareBy({ it.day }, { it.midH })).asReversed()
        .firstNotNullOfOrNull { s ->
            val before = seen.filter { it.day < s.day }; val v = if (before.size < SEEN) null else FeedSplit.speed(before)
            v?.let { s.tookH * s.ratio / it.at(s.midH) }?.takeIf { isSlow(s.tookH, it) }?.let { Found(s.day, s.midH - s.tookH / 2, s.tookH, it) } }

    const val HOUSE_C = 1.0
    const val RH = 10.0
    /** what the app sees itself in the hours [from]..[to] of [hours]: the house off its usual, yesterday's water low; empty: as usual */
    fun findings(hours: List<HouseDay.Hour>?, from: Double, to: Double, waterLow: Boolean?): List<String> = buildList {
        val h = hours.orEmpty().filter { it.measured && it.usualC != null && it.hour + 1 > from && it.hour < to }
        if (h.size >= 2) {
            val t = h.map { (it.houseC - (it.targetC ?: 0.0)) - (it.usualC!! - (it.usualTargetC ?: it.targetC ?: 0.0)) }.average()
            val rh = h.mapNotNull { x -> x.usualRh?.let { x.rh - it } }.takeIf { it.isNotEmpty() }?.average()
            val hot = h.maxOf { it.houseC }
            if (kotlin.math.abs(t) >= HOUSE_C) add("House " + String.format(java.util.Locale.US, "%.1f", kotlin.math.abs(t)) + " °C " + (if (t > 0) "hotter" else "colder") + " than usual")
            if (rh != null && kotlin.math.abs(rh) >= RH) add("Humidity " + Math.round(kotlin.math.abs(rh)) + " % " + (if (rh > 0) "over" else "under") + " usual")
            if (isEmpty()) add("House as usual · most " + String.format(java.util.Locale.US, "%.1f", hot) + " °C")
        }
        if (waterLow == true) add("Water low yesterday") else if (waterLow == false) add("Water as usual yesterday")
    }

    /** the farm's answer: the three are yes or no, always; the medicine's hour and name only with a yes, the name may be left out */
    data class Answer(val medicine: Boolean, val routine: Boolean, val waterOk: Boolean, val medicineAt: String = "", val medicineName: String = "")
}
