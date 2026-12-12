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
 * Rules (Ross broiler management guidance and common hot-climate practice):
 *  - darkness is one unbroken block at night ending at [Inputs.darkEndHour] (lights on at dawn, the coolest
 *    hour), as long as the lighting programme gives (24 − light hours);
 *  - the first feeding is at lights on; each next one when the birds have eaten the one before ([FeedingRhythm]: most after
 *    lights on and before lights off), so equal pours leave no long empty gap (v98; before, the last was always 2.5 h before
 *    the dark: 2 feedings were 15 h apart);
 *  - no feed is loaded in the hours the birds would pant in ([Inputs.hot], from day 21): it waits until they are over when the
 *    pans then stand empty no longer than [Inputs.maxWaitH], else it goes before them;
 *  - the tank is refilled before the birds wake, before the heat and evenly through the light hours, so the
 *    water stays fresh and cool when they drink most (with feed and in the heat);
 *  - the house is walked after lights on, after each feeding, at the peak of the heat and before the dark.
 */
object DaySchedule {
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
        val own: List<Double>? = null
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

    /** Outside temperature through a typical day: coolest at 05:00, hottest at 15:00 (cosine between). */
    fun seasonTemps(coolC: Double, hotC: Double): List<Double> = (0 until 24).map { h ->
        val t = if (h in 5..15) (h - 5) / 10.0 else { val back = if (h > 15) h - 15 else h + 9; 1 - back / 14.0 }
        coolC + (hotC - coolC) * (1 - cos(PI * t)) / 2
    }

    /**
     * v99: the hours of light the pans stand empty before each of [times] (since the one before; the first: since lights on), and
     * last after the last one until the dark. Equal pours; [pourOverNeed] = the day's pour over what the birds eat. The
     * day starts with the pans clean: birds kept waiting eat the late pour faster than usual, so little of it is left by morning.
     */
    fun emptyHours(times: List<Double>, darkEndHour: Double, lightHours: Double, pourOverNeed: Double): List<Double> {
        if (times.isEmpty()) return emptyList()
        val light = lightHours.coerceIn(1.0, 24.0); val on = wrap(darkEndHour)
        val shares = FeedingRhythm.shares(on, light, { h -> if (light >= 24 || fwd(on, h) < light) 1.0 else 0.0 })
        val at = times.map { fwd(on, it) }.sorted()
        val out = DoubleArray(times.size + 1); var stock = 0.0
        var k = 0
        for (s in 0 until (light * 4).roundToInt()) { val h = s / 4.0
            while (k < at.size && at[k] <= h + 1e-9) { stock += pourOverNeed / times.size; k++ }
            val eat = shares[(wrap(on + h) * 4).toInt().coerceIn(0, 95)]
            // the first quarter hour at lights on is not a gap
            if (stock < eat * 0.5) { if (h >= 0.25) out[k] += 0.25; stock = 0.0 } else stock = max(0.0, stock - eat)
        }
        return out.toList()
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
        val n = i.feedings.coerceIn(1, 6)
        val shares = FeedingRhythm.shares(darkEnd, light, { h -> if (inLight(h)) 1.0 else 0.0 })
        // the hour the birds have eaten k of the n pours, from the first one on
        fun eatenAt(k: Int): Double {
            var left = k.toDouble() / n; var h = 0.0
            while (h < lightLen && left > 1e-9) { left -= shares[(wrap(darkEnd + h) * 4).toInt().coerceIn(0, 95)]; h += 0.25 }
            return h
        }
        fun hotAt(since: Double) = wrap(darkEnd + since).toInt() in i.hot
        // hours after lights on; none is dropped: hot all day, or too close to the one before, it stays at its own time
        val since = mutableListOf(0.25)
        for (k in 1 until n) since += run {
                val t = eatenAt(k)
                if (!hotAt(t)) t else {
                    var late = t; while (late < lightLen - 2 && hotAt(late)) late = kotlin.math.floor(late) + 1
                    var early = t; while (early > 1 && hotAt(early)) early -= 0.25
                    val c = if (!hotAt(late) && late - t <= i.maxWaitH) late else early
                    if (hotAt(c) || c - since.last() < 1.5) t else c
                }
        }
        val feeds = i.own?.takeIf { it.size == n } ?: since.map { q(darkEnd + it) }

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
        return Plan(darkStart, darkEnd, order(feeds), order(refills), order(uniqueWalks.filter { inLight(it) || it == q(darkEnd + 0.5) }),
            hotFrom, hotTo, temps)
    }
}
