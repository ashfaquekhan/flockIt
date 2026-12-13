package com.example.flock.domain

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The farm's day: when it is dark, when to load the feeders, when to refill the water tank, when to walk
 * the house. Pure rules, no Android — the clock on the Output page only draws what this returns.
 *
 * v102: the farm keeps its lights on all day and night ([LIGHT_H]): the birds eat round the clock, so the day runs from its first
 * feeding to the next day's, and feedings are planned up to [LAST_FEED_H].
 *
 * Rules (Ross broiler management guidance and common hot-climate practice):
 *  - darkness is one unbroken block at night ending at [Inputs.darkEndHour] (lights on at dawn, the coolest
 *    hour), as long as the lighting programme gives (24 − light hours);
 *  - the first feeding is at lights on; each next one when the birds have eaten the one before ([FeedingRhythm]: most after
 *    lights on and before lights off), so equal pours leave no long empty gap (v98; before, the last was always 2.5 h before
 *    the dark: 2 feedings were 15 h apart);
 *  - once the first feeding is loaded ([Inputs.loaded], v101) the day runs from it: each next one is due when the birds have eaten
 *    what was poured, counted from then, or when its pans were seen empty;
 *  - no feed is loaded in the hours the birds would pant in ([Inputs.hot], from day 21): it waits until they are over when the
 *    pans then stand empty no longer than [Inputs.maxWaitH], else it goes before them;
 *  - a feeding due while the house is over its target waits for the hours at the target, no longer than that either (v109, [coolHour]);
 *  - the tank is refilled before the birds wake, before the heat and evenly through the light hours, so the
 *    water stays fresh and cool when they drink most (with feed and in the heat);
 *  - the house is walked after lights on, after each feeding, at the peak of the heat and before the dark.
 */
object DaySchedule {
    /** v102: the hours the farm's lights are on (told by the farm: never off); the programme's ideal stays in the engine */
    const val LIGHT_H = 24.0
    /** the first feeding while none was entered in the last days, and the latest hour one is planned for */
    const val FIRST_FEED_H = 6.0
    const val LAST_FEED_H = 23.0

    data class Inputs(
        val lightHours: Double,
        val darkEndHour: Double = 5.0,
        val feedings: Int,
        val refills: Int,
        /** outside temperature for each hour 0–23 */
        val temps: List<Double>,
        /** v98: the hours (0–23) the house is too hot to feed in, and the longest the pans may wait empty */
        val hot: Set<Int> = emptySet(),
        val maxWaitH: Double = FeedDecision.LOWER_GAP_GROWN_H,
        /** v99: the farm's own times; the plan keeps them as they are */
        val own: List<Double>? = null,
        /** v101: the first feeding as it was: the hour it was loaded, its share of the day's bags, the hour its pans were seen empty */
        val loaded: Double? = null, val loadedShare: Double? = null, val emptyAt: Double? = null,
        /** v102: the feedings poured after the first: the hour, and the share of the day's bags */
        val later: List<Pair<Double, Double?>> = emptyList(),
        /** v102: [own] was set on this very day: it stands even when the pans were seen empty before it */
        val ownToday: Boolean = false,
        /** v102: how far each hour's house (as the birds feel it) is over its target, °C (0: at or under it); null: not known */
        val over: List<Double>? = null,
        /** v109: the hours the house is at its target (or under it): a feeding due in a warmer hour waits for them ([coolHour]) */
        val cool: Set<Int> = emptySet(),
        /** v110: the feedings as worked out from the flock's own eating speed ([FeedSplit]): taken as they are */
        val fixed: List<Double>? = null,
        /** v111: the hours no feed is given in: a feeding the plan sets in them goes to their end */
        val noFeed: FeedSplit.Warm? = null
    )

    data class Plan(
        val darkStart: Double, val darkEnd: Double,
        val feeds: List<Double>, val refills: List<Double>, val walks: List<Double>,
        /** the hottest light hours outside, [hotFrom, hotTo): the tank is filled before them */
        val hotFrom: Double, val hotTo: Double,
        val temps: List<Double>
    )

    private fun wrap(h: Double) = ((h % 24) + 24) % 24
    private fun q(h: Double) = wrap((h * 4).roundToInt() / 4.0)
    /** hours from a to b going forward round the clock */
    private fun fwd(a: Double, b: Double) = wrap(b - a)

    /** hours since lights on; a loading in the last of the dark counts as before them (negative) */
    fun sinceOn(h: Double, darkEndHour: Double, lightHours: Double): Double {
        val s = fwd(wrap(darkEndHour), h); val light = lightHours.coerceIn(1.0, 24.0)
        return if (light < 24 && s > light + (24 - light) / 2) s - 24 else s
    }

    /** Outside temperature through a typical day: coolest at 05:00, hottest at 15:00 (cosine between). */
    fun seasonTemps(coolC: Double, hotC: Double): List<Double> = (0 until 24).map { h ->
        val t = if (h in 5..15) (h - 5) / 10.0 else { val back = if (h > 15) h - 15 else h + 9; 1 - back / 14.0 }
        coolC + (hotC - coolC) * (1 - cos(PI * t)) / 2
    }

    /**
     * v99: the hours of light the pans stand empty before each of [times] (since the one before; the first: since lights on), and
     * last after the last one until the dark. Equal pours, or their shares of the day's ([pours], v101); [pourOverNeed] = the day's pour over what the birds eat. The
     * day starts with the pans clean: birds kept waiting eat the late pour faster than usual, so little of it is left by morning.
     * v101: what was seen of the first feeding counts over what is worked out: its pans empty at [seenEmptyH] (hour of the day), or
     * [stillFull] at the next one.
     */
    fun emptyHours(times: List<Double>, darkEndHour: Double, lightHours: Double, pourOverNeed: Double, pours: List<Double>? = null,
                   seenEmptyH: Double? = null, stillFull: Boolean = false): List<Double> {
        if (times.isEmpty()) return emptyList()
        val light = lightHours.coerceIn(1.0, 24.0); val on = wrap(darkEndHour)
        val shares = FeedingRhythm.shares(on, light, { h -> if (light >= 24 || fwd(on, h) < light) 1.0 else 0.0 })
        val at = times.map { max(0.0, sinceOn(it, darkEndHour, light)) }.sorted()
        val out = DoubleArray(times.size + 1); var stock = 0.0
        val seen = seenEmptyH?.let { fwd(on, it) }?.takeIf { it > at[0] }; var done = false
        var k = 0
        for (s in 0 until (light * 4).roundToInt()) { val h = s / 4.0
            if (seen != null && !done && h >= seen - 1e-9) { stock = 0.0; done = true }
            while (k < at.size && at[k] <= h + 1e-9) { stock += pourOverNeed * (pours?.getOrNull(k) ?: (1.0 / times.size)); k++ }
            val eat = shares[(wrap(on + h) * 4).toInt().coerceIn(0, 95)]
            // seen: feed in the pans up to then
            if (k > 0 && ((seen != null && h < seen - 1e-9) || (stillFull && k == 1 && at.size > 1))) { stock = max(0.0, stock - eat); continue }
            // the first quarter hour at lights on is not a gap
            if (stock < eat * 0.5) { if (h >= 0.25) out[k] += 0.25; stock = 0.0 } else stock = max(0.0, stock - eat)
        }
        return out.toList()
    }

    /** v102: a feeding is digested, and warms the bird, over about this long: the hours that should be near the target */
    const val DIGEST_H = 3.0
    /** how much earlier than the pans run empty a feeding may go to a cooler hour */
    const val EARLY_MAX_H = 2.0
    private const val EARLY_COST = 0.15
    private const val IDLE_COST = 0.3
    private const val WORTH_C = 0.3

    /**
     * v102: the hour near [due] (hours after the day's start, when the pans run empty) with the house nearest its target over the
     * [DIGEST_H] after it: up to [EARLY_MAX_H] earlier, or later by [maxIdleH] at most — the pans never wait empty longer for a
     * cooler hour. An hour empty weighs as [IDLE_COST] °C, so a small gain moves nothing.
     */
    fun sweetHour(due: Double, over: (Double) -> Double, lo: Double, hi: Double, maxIdleH: Double, early: Boolean = true): Double {
        fun cost(t: Double) = (0 until 12).sumOf { over(t + it * DIGEST_H / 12) } / 12 + (if (t > due) (t - due) * IDLE_COST else (due - t) * EARLY_COST)
        val from = max(lo, if (early) due - EARLY_MAX_H else due); val to = min(hi, due + maxIdleH)
        var best = due; var c = cost(due) - WORTH_C
        var t = from
        while (t <= to + 1e-9) { val x = cost(t); if (x < c - 1e-9) { c = x; best = t }; t += 0.25 }
        return best
    }

    private const val COOLER_C = 0.5

    /**
     * v109: a feeding due at [due] while the house is over its target waits for the first hour at the target, up to [maxIdleH] with the
     * pans empty. None that soon: the end of that time when the house is clearly cooler by then (the heat is passing), else null (the
     * heat is still rising: waiting would only put the feed into warmer hours).
     */
    fun coolHour(due: Double, cool: (Double) -> Boolean, over: (Double) -> Double, hi: Double, maxIdleH: Double): Double? {
        if (cool(due)) return null
        val end = min(hi, due + maxIdleH)
        var t = kotlin.math.floor(due * 4) / 4 + 0.25
        while (t <= end + 1e-9) { if (cool(t)) return t; t += 0.25 }
        val last = kotlin.math.floor(end * 4 + 1e-9) / 4
        return last.takeIf { it > due && over(due) - over(it) >= COOLER_C }
    }

    fun plan(i: Inputs): Plan {
        val temps = if (i.temps.size == 24) i.temps else seasonTemps(24.0, 32.0)
        val light = i.lightHours.coerceIn(1.0, 24.0)
        val darkEnd = wrap(i.darkEndHour)
        val darkStart = wrap(darkEnd - (24 - light))
        val lightLen = light
        fun inLight(h: Double) = light >= 24 || fwd(darkEnd, h) < lightLen
        fun tAt(h: Double) = temps[wrap(h).toInt().coerceIn(0, 23)]

        // hottest 4 consecutive light hours
        var bestStart = darkEnd; var bestSum = -1e9
        var s = 0.0
        while (s <= lightLen - 4) {
            val st = wrap(darkEnd + s)
            val sum = (0 until 4).sumOf { tAt(st + it) }
            if (sum > bestSum) { bestSum = sum; bestStart = st }
            s += 1.0
        }
        val hotFrom = bestStart; val hotTo = wrap(bestStart + 4)
        val hotSpread = temps.max() - temps.min()
        val heatMatters = hotSpread >= 4 || temps.max() >= 30

        // feedings
        val n = max(i.feedings.coerceIn(1, 6), if (i.loaded == null) 0 else 1 + i.later.size)
        // lights never off: the last feeding by [LAST_FEED_H] (a first one loaded later than that: any time)
        val lastBy = fwd(darkEnd, LAST_FEED_H).takeIf { light >= 24 && it >= 1 } ?: (lightLen - 0.5)
        val shares = FeedingRhythm.shares(darkEnd, light, { h -> if (inLight(h)) 1.0 else 0.0 })
        // the hour the birds have eaten k of the n pours, from the first one on
        fun eatenAt(k: Int): Double {
            var left = k.toDouble() / n; var h = 0.0
            while (h < lightLen && left > 1e-9) { left -= shares[(wrap(darkEnd + h) * 4).toInt().coerceIn(0, 95)]; h += 0.25 }
            return h
        }
        fun hotAt(since: Double) = wrap(darkEnd + since).toInt() in i.hot
        fun overAt(since: Double): Double = i.over?.getOrNull(wrap(darkEnd + since).toInt().coerceIn(0, 23)) ?: 0.0
        fun coolAt(since: Double) = wrap(darkEnd + since + 1e-9).toInt() in i.cool
        /** the hour for a feeding due at [t]: the cool hours first, else the balance of heat and hunger */
        fun best(t: Double, lo: Double, hi: Double, early: Boolean = true): Double =
            (if (i.cool.isEmpty()) null else coolHour(t, ::coolAt, ::overAt, hi, i.maxWaitH)) ?: sweetHour(t, ::overAt, lo, hi, i.maxWaitH, early)
        // hours after lights on; none is dropped: hot all day, or too close to the one before, it stays at its own time
        val since = mutableListOf(0.25)
        for (k in 1 until n) since += run {
                val t = eatenAt(k) + (if (light >= 24) 0.25 else 0.0)
                if (!hotAt(t)) { if (i.over == null) t else best(t, since.last() + 1.5, max(t, lastBy - (n - 1 - k))).let { if (hotAt(it)) t else it } } else {
                    var late = t; while (late < lightLen - 2 && hotAt(late)) late = kotlin.math.floor(late) + 1
                    var early = t; while (early > 1 && hotAt(early)) early -= 0.25
                    val c = if (!hotAt(late) && late - t <= i.maxWaitH) late else early
                    if (hotAt(c) || c - since.last() < 1.5) t else c
                }
        }
        if (light >= 24) for (k in 1 until n) since[k] = since[k].coerceIn(since[k - 1] + 1, max(since[k - 1] + 1, lastBy - (n - 1 - k)))
        // v101: the first one is loaded: the rest follow from it
        val out = (if (i.fixed != null) i.fixed.map { wrap(it) } else if (i.loaded == null) i.own?.takeIf { it.size == n } ?: since.map { q(darkEnd + it) } else {
            val l0 = max(0.0, sinceOn(i.loaded, darkEnd, light))
            val first = (i.loadedShare ?: (1.0 / n)).coerceIn(0.0, 1.0)
            /** when [part] of the feed still to be eaten is gone, from [from]: birds kept waiting catch up, the day's feed is eaten by the dark */
            fun eatenFrom(from: Double, part: Double): Double {
                fun eat(h: Double) = shares[(wrap(darkEnd + h) * 4).toInt().coerceIn(0, 95)]
                var all = 0.0; var h = from; while (h < lightLen) { all += eat(h); h += 0.25 }
                var left = part * all; h = from
                while (h < lightLen && left > 1e-9) { left -= eat(h); h += 0.25 }
                return h
            }
            val at = mutableListOf(l0); val raw = mutableListOf(wrap(i.loaded))
            i.later.forEach { (h, _) -> at += max(at.last(), sinceOn(h, darkEnd, light)); raw += wrap(h) }
            val m = at.size
            val shareOf = listOf(first) + i.later.map { it.second ?: (1.0 / n) }
            // what the last pour is of the feed that was still to be eaten when it was poured
            val lastPart = (shareOf.last() / (1 - shareOf.dropLast(1).sum()).coerceAtLeast(0.01)).coerceIn(0.0, 1.0)
            for (j in m until n) {
                // an hour after the one before at least, and room for those after it before the dark
                val lo = at.last() + 1; val hi = max(lo, lastBy - (n - 1 - j))
                val mine = i.own?.takeIf { it.size == n }?.get(j)?.let { sinceOn(it, darkEnd, light) }?.takeIf { it in lo..max(hi, lightLen - 0.5) }
                val seen = if (j == 1) i.emptyAt?.let { sinceOn(it, darkEnd, light) }?.takeIf { it > l0 } else null
                // pans seen empty before the farm's own time: due then, unless that time was set today
                // (v109: they wait for the hours at the target, never longer than [Inputs.maxWaitH])
                if (seen != null && (mine == null || (seen < mine && !i.ownToday))) {
                    val t = if (i.over == null) seen else best(seen, lo, max(seen, hi), early = false)
                    at += t; raw += if (t == seen) wrap(darkEnd + seen) else q(darkEnd + t); continue
                }
                var t = mine ?: eatenFrom(at.last(), if (j == m) lastPart else 1.0 / (n - j + 1))
                // the hot hours, as above
                if (mine == null && hotAt(t)) {
                    var late = t; while (late < lightLen - 2 && hotAt(late)) late = kotlin.math.floor(late) + 1
                    var early = t; while (early > lo && hotAt(early)) early -= 0.25
                    val c = if (!hotAt(late) && late - t <= i.maxWaitH) late else early
                    if (!hotAt(c) && c >= lo) t = c
                } else if (mine == null && i.over != null) t = best(t, lo, max(t, hi)).let { if (hotAt(it)) t else it }
                at += t.coerceIn(lo, max(lo, if (mine != null) lightLen - 0.5 else hi)); raw += q(darkEnd + at.last())
            }
            raw
        }).toMutableList()

        if (i.noFeed != null && i.fixed == null && i.own == null) for (k in (if (i.loaded == null) 1 else 1 + i.later.size) until out.size) {
            val t = FeedSplit.outOf(i.noFeed, out[k])
            // room for the next one: else it stays
            if (t != out[k] && (k == out.size - 1 || fwd(out[k], out[k + 1]) > t - out[k] + 0.99)) out[k] = t
        }
        val feeds: List<Double> = out

        // refills: before the birds wake, before the heat, then evenly through the light hours
        val k = i.refills.coerceIn(1, 12)
        val refills = mutableListOf(q(darkEnd - 0.5))
        if (k >= 2 && heatMatters) refills += q(hotFrom - 0.5)
        var j = 1
        while (refills.size < k && j < 48) {
            val c = q(darkEnd - 0.5 + lightLen * j / k)
            if (refills.none { val d = fwd(it, c); min(d, 24 - d) < 1.0 }) refills += c
            j++
        }

        // walks: after lights on, an hour after each feeding, at the peak of the heat, before the dark
        val walks = mutableListOf(q(darkEnd + 0.5))
        feeds.forEach { walks += q(it + 1.0) }
        if (heatMatters) walks += q(hotFrom + 2)
        walks += q(darkStart - 0.5)
        val uniqueWalks = walks.sorted().fold(mutableListOf<Double>()) { acc, w -> if (acc.none { val d = fwd(it, w); min(d, 24 - d) < 0.75 }) acc += w; acc }

        fun order(l: List<Double>) = l.sortedBy { fwd(darkEnd - 1, it) }
        return Plan(darkStart, darkEnd, if (i.loaded == null && i.fixed == null) order(feeds) else feeds, order(refills), order(uniqueWalks.filter { inLight(it) || it == q(darkEnd + 0.5) }),
            hotFrom, hotTo, temps)
    }
}
