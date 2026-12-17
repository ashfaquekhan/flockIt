package com.example.flock.domain

import kotlin.math.atan
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Ventilation, pads and litter drying from what the controller measures (v71). Pure Kotlin; only rules with a published
 * source are used, each named where it is used.
 *
 *  - Minimum ventilation timer (Auburn Univ. poultry ventilation newsletters; Cobb ventilation guide): the fans must run
 *    the share of the time the air needed is of the fans' capacity: on = needed ÷ capacity × cycle. A 5-minute
 *    (300 s) cycle is preferred, never longer than 10 minutes (600 s).
 *  - The fans' capacity is taken from the controller's own air figure: it reports the air of the level as a time
 *    average (capacity × on ÷ cycle), so capacity = air × cycle ÷ on (fan output falls with static pressure: measured
 *    is better than the nameplate).
 *  - Wet bulb (Stull 2011, J. Appl. Meteor. Climatol. 50: 2267): within about 1 °C for 5–99 % RH and −20–50 °C.
 *  - Pads (Mississippi State, Univ. of Arkansas, Univ. of Tennessee extension): a pad cools the air passing it by its
 *    efficiency × (dry bulb − wet bulb), about 75 % for 6-inch cellulose pads; below about 28 °C (82 °F) in the house
 *    pads mostly wet the house and the litter; not at night (outside humidity high); with every tunnel fan running.
 *  - Litter drying (Dunlop et al. 2016, J. Environ. Manage. 172): litter at 22–33 % moisture already has a water
 *    activity of about 0.95 — it gives water to air drier than 95 % RH and takes it up from air wetter than that; the
 *    gap (95 − RH) is how hard the air can dry it.
 */
object Ventilation {
    const val M3H_TO_CFM = 0.588578

    /** v84: air speed through an inlet at [pa] Pa: v = Cd · √(2 ΔP / ρ), Cd 0.6 (a sharp-edged opening), ρ 1.2 kg/m³ */
    const val INLET_CD = 0.6
    fun inletSpeedMs(pa: Double): Double = INLET_CD * kotlin.math.sqrt(2.0 * pa.coerceAtLeast(0.0) / 1.2)
    const val CYCLE_PREFERRED_S = 300
    const val CYCLE_MAX_S = 600
    // ---- v129: least open area and the pressure, side holes and pads (research 17 Dec 2026: Downloads/reports/Broiler air inlets pads and feed split.md)
    const val PA_PER_IN = 249.089
    /** air speed through an opening at [inWc] inches of water (UGA: 1,200 ft/min at 0.10 in): 4005 · √ΔP */
    fun holeFpm(inWc: Double): Double = 4005.0 * kotlin.math.sqrt(inWc.coerceAtLeast(0.0))
    /** the side holes' pressure: 0.01 in for every 2 ft the air is thrown (Cobb), half the width with holes on both walls; chicks in a
     *  cold house want a faster jet: 500 + 27 ft/min for every °C the house is over the outside (UGA, two points); 0.05–0.15 in */
    fun sidePressureIn(widthFt: Double, insideOverOutsideC: Double? = null): Double {
        val byWidth = 0.0025 * widthFt
        val byCold = insideOverOutsideC?.takeIf { it > 0 }?.let { (500 + 27 * it) / 4005.0 }?.let { it * it } ?: 0.0
        return max(byWidth, byCold).coerceIn(0.05, 0.15)
    }
    /** the least open area of the side holes for [cfm] of fans running at [inWc] (discharge 0.6; UGA 750 cfm a ft² at 0.10 in) */
    fun sideAreaFt2(cfm: Double, inWc: Double): Double = cfm / (INLET_CD * holeFpm(inWc))
    /** the most air through the pads' face: 350 ft/min for 6 in pads (Ross 2025, UGA), 225 for 4 in (UGA); in between on a line */
    fun padMaxFpm(thickIn: Double): Double = when { thickIn >= 6.0 -> 350.0; thickIn <= 4.0 -> 225.0; else -> 225.0 + (thickIn - 4.0) / 2.0 * 125.0 }
    /** the least pad area for [cfm] of tunnel air */
    fun padLeastFt2(cfm: Double, thickIn: Double): Double = cfm / padMaxFpm(thickIn)
    /** the house in tunnel: 0.05–0.10 in (Auburn, Aviagen), high to 0.12, too high after (Mississippi State) */
    const val TUNNEL_LO_IN = 0.05
    const val TUNNEL_HI_IN = 0.10
    const val TUNNEL_MAX_IN = 0.12
    /** an open end or holes with no pads: at most 900 ft/min through them (Univ. of Kentucky) */
    const val OPEN_MAX_FPM = 900.0

    const val PAD_EFFICIENCY = 0.75
    const val PADS_FROM_HOUSE_C = 28.0
    const val LITTER_AW_RH = 95.0

    /** The fans' capacity (cfm) behind the controller's time-averaged air: air × cycle ÷ on (on = cycle: running). */
    fun capacityCfm(airM3h: Double?, onSec: Int?, cycleSec: Int?): Double? {
        val air = airM3h?.takeIf { it > 0 } ?: return null
        val on = onSec ?: return air * M3H_TO_CFM
        val cyc = cycleSec ?: return air * M3H_TO_CFM
        return if (on in 1 until cyc) air * M3H_TO_CFM * cyc / on else air * M3H_TO_CFM
    }

    /** Seconds on in a [cycleSec] cycle that give [needCfm] from fans of [capacityCfm]; the whole cycle when they cannot. */
    fun idealOnSec(needCfm: Double, capacityCfm: Double, cycleSec: Int): Double =
        if (capacityCfm <= 0) cycleSec.toDouble() else (needCfm / capacityCfm * cycleSec).coerceIn(0.0, cycleSec.toDouble())

    /** Wet-bulb temperature (°C), Stull 2011. */
    fun wetBulbC(tC: Double, rhPct: Double): Double {
        val rh = rhPct.coerceIn(5.0, 99.0)
        return tC * atan(0.151977 * sqrt(rh + 8.313659)) + atan(tC + rh) - atan(rh - 1.676331) +
            0.00391838 * rh.pow(1.5) * atan(0.023101 * rh) - 4.686035
    }

    /** The air leaving a wet pad (°C): dry bulb − efficiency × (dry bulb − wet bulb). */
    fun padAirC(outC: Double, outRh: Double, eff: Double = PAD_EFFICIENCY): Double = outC - eff * max(0.0, outC - wetBulbC(outC, outRh))

    enum class Pads(val word: String) { NOT_NEEDED("not needed"), NIGHT("not at night"), LITTLE_USE("little use"), USEFUL("useful") }

    data class PadAdvice(val pads: Pads, val coolC: Double, val padAirC: Double, val why: String)

    /** Whether the pads would help now: the house's air (measured), the outside air at the farm, the hour. */
    fun padAdvice(houseC: Double?, outC: Double, outRh: Double, hour: Int): PadAdvice {
        val air = padAirC(outC, outRh)
        val cool = outC - air
        fun f(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
        return when {
            houseC != null && houseC < PADS_FROM_HOUSE_C ->
                PadAdvice(Pads.NOT_NEEDED, cool, air, "house under ${f(PADS_FROM_HOUSE_C)} °C: pads would mostly wet the house and litter")
            hour >= 20 || hour < 6 -> PadAdvice(Pads.NIGHT, cool, air, "night air is humid: pads would wet the house")
            cool < 2.0 -> PadAdvice(Pads.LITTLE_USE, cool, air, "outside air too humid: pads cool it only ${f(cool)} °C")
            else -> PadAdvice(Pads.USEFUL, cool, air, "pads cool the outside air ${f(cool)} °C, to ${f(air)} °C, with every tunnel fan on")
        }
    }

    /** How hard the house air can dry the litter: 95 − RH (points); at or below 0 the litter takes water up. */
    fun litterDrying(rhPct: Double): Double = LITTER_AW_RH - rhPct
}
