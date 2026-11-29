package com.example.flock.domain

import kotlin.math.max

/**
 * Safe limits for what the app PROJECTS (v66) — never for what was entered. A projection is carried forward from a
 * few numbers; one wrong entry (10 kg typed for 1.0 kg, 100 bags for 10) or a day's disaster carried on for a week can
 * send it far outside anything a flock does. Here every projected number is
 *  - finite (NaN / infinity → none), and
 *  - held inside the range a broiler flock of that age can be in, measured against the breed's own standard:
 *      weight            0.40 – 1.50 × the breed's weight for the day
 *      feed a bird a day 0.50 – 1.60 × the standard's feed for the day
 *      FCR               0.50 – 2.00 × the breed's FCR for the day
 *      deaths carried on at most 1 % of the flock a day (or 6 × the standard's daily rate when that is higher)
 *      live birds        never below none, never above the birds there were
 * A held value says so ([Held.held]), so the page can mark it: the limit is shown, not hidden.
 * Pure Kotlin.
 */
object Safety {
    data class Held(val value: Double, val held: Boolean)

    const val WEIGHT_LO = 0.40; const val WEIGHT_HI = 1.50
    const val FEED_LO = 0.50; const val FEED_HI = 1.60
    const val FCR_LO = 0.50; const val FCR_HI = 2.00
    const val MORT_DAY_MAX_PCT = 1.0
    const val MORT_STD_TIMES = 6.0

    fun finite(x: Double?): Double? = x?.takeIf { it.isFinite() }

    /** [x] within [lo]–[hi]; a bad bound (not finite, or lo > hi) leaves it as it is. */
    fun hold(x: Double, lo: Double, hi: Double): Held =
        if (!lo.isFinite() || !hi.isFinite() || lo > hi) Held(x, false)
        else if (x < lo) Held(lo, true) else if (x > hi) Held(hi, true) else Held(x, false)

    fun weight(g: Double, standardG: Double): Held = if (standardG > 0) hold(g, standardG * WEIGHT_LO, standardG * WEIGHT_HI) else Held(g, false)
    fun feed(gPerBird: Double, standardG: Double): Held = if (standardG > 0) hold(gPerBird, standardG * FEED_LO, standardG * FEED_HI) else Held(gPerBird, false)
    fun fcr(fcr: Double, standard: Double): Held = if (standard > 0) hold(fcr, standard * FCR_LO, standard * FCR_HI) else Held(fcr, false)
    fun dailyMortPct(pct: Double, standardPct: Double): Held = hold(pct, 0.0, max(MORT_DAY_MAX_PCT, standardPct * MORT_STD_TIMES))
    fun live(birds: Double, most: Double): Held = hold(birds, 0.0, max(0.0, most))
}
