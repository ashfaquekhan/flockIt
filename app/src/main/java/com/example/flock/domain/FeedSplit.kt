package com.example.flock.domain

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * v110: the day's feedings from how fast this flock clears its pans. The birds eat a pour at their own speed ([Speed], from the
 * Loaded and Empty times), faster than the day's feed spread over 24 h, so the pans stand empty for a part of every day whatever
 * the clock says. The plan chooses where those hours fall:
 *  - the longest gap goes before the end of the house's warm hours, as long as the age allows ([maxGapH]); the rest is shared by the hours between feedings;
 *  - a pour is the feed for the hours until the next one, less its gap: the bags follow the times, their sum is the day's bags;
 *  - no pour is smaller than the pans need ([pours], least).
 * Hours count from the day's midnight and run on past 24.
 */
object FeedSplit {
    /**
     * The longest the pans may stand empty in one gap, h: none in week 1 (4 h a day off feed from day 1: lighter at day 21, Zhan 2007), 2 h to
     * day 9, 4 h from day 10 (no loss at 4 h, 5 % less gain at 6 h: Fondevila 2019, days 7–19), 6 h from day 21 in hours the birds pant in
     * (Oke 2026, Erensoy 2020). The steps by age are the plan's choice, the trials are the hours.
     */
    fun maxGapH(day: Int, panting: Boolean): Double = when { day <= 7 -> 0.0; day <= 9 -> 2.0
        // v127: the heat window grows with the birds: 5 h to day 27, 6 h to day 34, 8 h after (Oke 2026, Özkan 2003, Lahiry 2025, Teeter)
        panting && day >= 35 -> 8.0; panting && day >= 28 -> 6.0; panting && day >= 21 -> 5.0; else -> 4.0 }
    /** v127: the most hours a day the pans may stand empty in all (litter in the crop past 12 h, Ross; 8 h is the plan's) */
    const val DAY_EMPTY_H = 8.0
    /** v138: the same on a day without heat the birds would pant in: 4 h a day cost no gain, 6 h about 5 % (Fondevila 2020, days 7–19) */
    const val DAY_EMPTY_COOL_H = 5.0
    /** with an 8 h heat window the day may reach the 12 h ceiling (feed withdrawal before slaughter, Ross 8–12 h) */
    fun dayEmptyH(maxGapH: Double, heat: Boolean = true): Double = if (!heat) DAY_EMPTY_COOL_H else if (maxGapH >= 8.0) 12.0 else DAY_EMPTY_H
    /** v138: the longest the day's first feeding waits once the night's pans are empty (before: the day's gap limit, 4 h) */
    const val NIGHT_WAIT_H = 2.0

    /** one pour seen to its end: [ratio] = how fast it went against the day's need spread over 24 h; [midH] the middle hour of it */
    data class Seen(val day: Int, val midH: Double, val bagsPerH: Double, val ratio: Double, /** v140: the hours it lasted */ val tookH: Double = 0.0)

    /** how many times faster than its need over 24 h the flock eats, by day (06–18) and by night */
    data class Speed(val day: Double, val night: Double, val nightSeen: Boolean, val n: Int) {
        fun at(h: Double): Double = if (((h % 24) + 24) % 24 in 6.0..17.999) day else night
    }
    private fun median(l: List<Double>) = l.sorted().let { if (it.size % 2 == 1) it[it.size / 2] else (it[it.size / 2 - 1] + it[it.size / 2]) / 2 }
    private const val LAST = 5
    /** null: no pour was seen to its end yet */
    fun speed(seen: List<Seen>): Speed? {
        val ok = seen.filter { it.ratio in 0.5..4.0 }.sortedWith(compareBy({ it.day }, { it.midH })); if (ok.isEmpty()) return null
        val (d, n) = ok.partition { ((it.midH % 24) + 24) % 24 in 6.0..17.999 }
        val all = median(ok.takeLast(LAST).map { it.ratio })
        return Speed(if (d.isEmpty()) all else median(d.takeLast(LAST).map { it.ratio }), if (n.isEmpty()) all else median(n.takeLast(LAST).map { it.ratio }), n.isNotEmpty(), ok.size)
    }

    /** bags eaten from [a] to [b] at [rate] bags an hour by the hour */
    fun eaten(a: Double, b: Double, rate: (Double) -> Double): Double {
        var s = 0.0; var t = a
        while (t < b - 1e-9) { val e = min(b, (Math.floor(t + 1e-9) + 1)); s += rate(t + 1e-6) * (e - t); t = e }
        return s
    }
    /** the hour [bags] poured at [from] are gone */
    fun emptyAt(from: Double, bags: Double, rate: (Double) -> Double): Double {
        var left = bags; var t = from
        while (left > 1e-9 && t < from + 72) { val e = Math.floor(t + 1e-9) + 1; val r = rate(t + 1e-6); val can = r * (e - t)
            if (r > 0 && can >= left) return t + left / r; left -= can; t = e }
        return t
    }

    /** the house's warm stretch round its hottest hour [top], up to its first cooler hour */
    data class Warm(val from: Double, val to: Double, val top: Double = from)
    private const val PEAK = 0.4
    private const val FLAT_C = 1.0
    /**
     * how far over the target ([over], 24 hours) an hour must be to count as warm: past the programme's band, and in the upper part of the
     * day's own swing, so on a day that runs warm all through it is still the peak that counts. Null: no peak, every hour much the same.
     */
    fun warmFrom(over: List<Double>, band: Double): Double? = if (over.max() - over.min() < FLAT_C) null else max(band, over.min() + PEAK * (over.max() - over.min()))
    fun warm(over: List<Double>, hours: Set<Int>): Warm? {
        val top = hours.maxByOrNull { over[it] } ?: return null
        var a = top; while (a > 0 && a - 1 in hours) a--
        var b = top; while (b < 24 && b in hours) b++
        return if (b > 22) null else Warm(a.toDouble(), b.toDouble(), top.toDouble())
    }

    /**
     * v111: the hours no feed is given in: the end of the warm stretch with its hottest hour in it, as long as the pans may stand
     * empty at this age ([maxGap]; none in week 1). Pans that run out in them wait for their end, which is never longer than allowed; pans that run out before are filled then.
     */
    fun noFeed(warm: Warm?, maxGap: Double): Warm? = if (warm == null || maxGap < 1) null
        else max(warm.from, min(warm.to - maxGap, warm.top)).let { Warm(it, min(warm.to, it + maxGap), warm.top) }
    /** the hour [h], or the end of the no-feed hours when it falls in them */
    fun outOf(zone: Warm?, h: Double): Double = if (zone != null && h % 24 >= zone.from - 1e-6 && h % 24 < zone.to - 1e-6) h - h % 24 + zone.to else h

    /** the gap before the end of each stretch [times]k … next (last: [end]): the warm one as long as allowed, the rest by the stretches' lengths */
    private fun gaps(times: List<Double>, end: Double, left: Double, rate: (Double) -> Double, warm: Warm?, maxGap: Double): DoubleArray {
        val n = times.size; val to = List(n) { if (it < n - 1) times[it + 1] else end }
        // the stretch the warm hours end in
        val k = if (warm == null) -1 else (0 until n).indexOfFirst { warm.to - 0.25 > times[it] && warm.to - 0.25 <= to[it] }
        val most = if (k < 0) 0.0 else min(maxGap, to[k] - max(warm!!.from, times[k])).coerceAtLeast(0.0)
        val others = (0 until n).filter { it != k }.map { to[it] - times[it] }; val mean = if (others.isEmpty()) 1.0 else max(0.1, others.average())
        fun g(x: Double) = DoubleArray(n) { i -> min(to[i] - times[i], if (i == k) max(x, min(most, x * 1000)) else x * (to[i] - times[i]) / mean) }
        fun fed(x: Double) = g(x).let { g -> (0 until n).sumOf { eaten(times[it], to[it] - g[it], rate) } }
        if (fed(0.0) <= left + 1e-9) return DoubleArray(n)
        var lo = 0.0; var hi = 24.0
        repeat(48) { val m = (lo + hi) / 2; if (fed(m) > left) lo = m else hi = m }
        return g(hi)
    }

    /**
     * [left] bags over the pours at [times] (the last lasts to [end]). v129, the night first (research 17 Dec 2026: the cool night is
     * when the birds eat most, so it is the worst time for empty pans; withdrawal belongs in the heat): when the bags are fewer than
     * the hours eat, every stretch but the warm one gets what is eaten until the next pour, the last (the night) first, and the warm
     * stretch takes what is left, so its pans run out as the heat starts. No warm hours: each stretch's gap by its length (as before).
     * Never under [least] (feed that stops short of the sensor leaves the far pans empty all day) unless a gap goes over an hour past
     * [maxGap] for it. More feed than the hours can take is shared as the hours are.
     */
    fun pours(times: List<Double>, end: Double, left: Double, rate: (Double) -> Double, warm: Warm?, maxGap: Double, least: Double = 0.0): List<Double> {
        val n = times.size; if (n == 0) return emptyList(); if (left <= 0) return List(n) { 0.0 }
        val to = List(n) { if (it < n - 1) times[it + 1] else end }
        val need = List(n) { eaten(times[it], to[it], rate) }
        // v142 (asked 21 Dec): with no warm hours the night still comes first, the stretch before it takes the gap (a fuller evening pour
        // only lasts longer; what does not fit the lines is poured a little later)
        val k = if (n < 2) -1 else if (warm == null) (if (maxGap >= 1 && n == 2) 0 else -1) else (0 until n).indexOfFirst { warm.to - 0.25 > times[it] && warm.to - 0.25 <= to[it] }
        if (k >= 0 && need.sum() > left + 1e-9) {
            val b = MutableList(n) { 0.0 }; var rem = left
            val keep = min(least, left / n)
            for (i in (0 until n).reversed()) if (i != k) { b[i] = min(need[i], max(0.0, rem - keep)); rem -= b[i] }
            b[k] = rem
            // v129: when even so the hot stretch's pans stand empty past the limit, the night gives up to [NIGHT_BREAK_H] at its end
            // (asked 18 Dec: an hour or two of break in the cool night rather than the heat's gap over its limit)
            val last = n - 1
            if (last != k && maxGap > 0) {
                val out = emptyAt(times[k], b[k], rate); val over = (to[k] - out) - maxGap
                val nightOut = emptyAt(times[last], b[last], rate); val room = NIGHT_BREAK_H - max(0.0, to[last] - nightOut)
                if (over > 1e-6 && room > 1e-6) {
                    val x = min(eaten(max(times[last], nightOut - room), nightOut, rate), eaten(out, out + over, rate)).coerceAtMost(b[last])
                    b[last] -= x; b[k] += x
                }
            }
            // v142: no warm hours: the day's gap never past its limit; what is still short comes off the night
            if (warm == null && maxGap > 0) {
                val most = eaten(times[k], max(times[k], to[k] - maxGap), rate)
                if (b[k] < most - 1e-9) { var lack = most - b[k]
                    for (i in (0 until n).reversed()) if (i != k && lack > 1e-9) { val take = min(lack, max(0.0, b[i] - least)); b[i] -= take; b[k] += take; lack -= take } }
            }
            if (b[k] < least - 1e-9 && least * n <= left) {
                // the warm one must still reach the sensor pans: the others give it what it lacks, the earliest first
                var lack = least - b[k]; b[k] = least
                for (i in 0 until n) if (i != k && lack > 1e-9) { val take = min(lack, max(0.0, b[i] - least)); b[i] -= take; lack -= take }
            }
            return b
        }
        val g = gaps(times, end, left, rate, warm, maxGap)
        val b = MutableList(n) { eaten(times[it], max(times[it], to[it] - g[it]), rate) }
        val s = b.sum(); if (s <= 0) return List(n) { left / n }
        for (i in 0 until n) b[i] = b[i] * left / s
        val low = b.indices.filter { b[it] < least }
        if (low.isEmpty() || least * n > left) return b
        val c = b.toMutableList(); val rest = left - least * low.size; val high = b.indices.filter { it !in low }; val hs = high.sumOf { b[it] }
        low.forEach { c[it] = least }; high.forEach { c[it] = b[it] * rest / hs }
        val most = max(maxGap, g.max()) + 1.0
        return if (c.any { it < least - 1e-9 } || emptyHours(times, end, c, rate).any { it > most }) b else c
    }

    /** v129: the most the night's pans give up when the hot gap would go past its limit (aim: under 2 h in cool hours, research 17 Dec) */
    const val NIGHT_BREAK_H = 2.0
    private fun q(h: Double) = Math.round(h * 4) / 4.0
    const val APART_H = 1.0
    /**
     * The hours of [n] feedings, the first at [first]: one at the end of the warm hours (the third of 4, else the second), those before
     * and after it spread over the hours left. No warm hours: evenly round the clock. None planned after [lastBy].
     */
    fun times(n: Int, first: Double, bags: Double, rate: (Double) -> Double, warm: Warm?, maxGap: Double, end: Double = first + 24, lastBy: Double = DaySchedule.LAST_FEED_H): List<Double> {
        val j = if (n >= 4) 2 else 1
        val out = DoubleArray(n) { first + (end - first) * it / n }
        if (warm != null && n >= 2 && warm.to - first >= j * 2.0 && warm.to <= lastBy) {
            val empty = max(0.0, end - first - bags / max(1e-6, eaten(0.0, 24.0, rate) / 24))
            val gap = min(min(maxGap, empty), warm.to - max(warm.from, first))
            for (i in 0 until j) out[i] = first + (warm.to - gap - first) * i / j
            for (i in j until n) out[i] = warm.to + (end - warm.to) * (i - j) / (n - j)
        }
        val by = max(lastBy, first)
        for (i in 1 until n) out[i] = min(q(outOf(warm, out[i])), by - (n - 1 - i) * APART_H)
        for (i in 1 until n) out[i] = max(out[i], out[i - 1] + APART_H)
        return out.toList()
    }

    /**
     * The hour of the next feeding once its pans run out at [empty], planned for [planned]: the plan's hour when that wait is allowed;
     * still eating then, or a longer wait: when they run out. Never in the no-feed hours ([noFeed], v111): at their end.
     */
    fun next(empty: Double, planned: Double, zone: Warm?, maxGap: Double): Double =
        outOf(zone, if (empty < planned && planned - empty <= maxGap + 1e-9) planned else empty)

    /**
     * Hours empty before each of [times] (the first: 0), then after the last until [end]. [seen]: the hour the pans of a pour were seen empty;
     * [full]: the first one's were not empty at the next.
     */
    fun emptyHours(times: List<Double>, end: Double, pours: List<Double>, rate: (Double) -> Double, seen: List<Double?> = emptyList(), full: Boolean = false): List<Double> {
        if (times.isEmpty()) return emptyList()
        val out = mutableListOf(0.0); var until = times[0]
        for (k in times.indices) {
            val to = if (k < times.size - 1) times[k + 1] else end
            until = seen.getOrNull(k) ?: emptyAt(max(until, times[k]), pours.getOrElse(k) { 0.0 }, rate)
            if (k == 0 && full && times.size > 1) until = to
            out += max(0.0, to - until)
        }
        return out
    }
}
