package com.example.flock.domain

import com.example.flock.engine.PhysiologicalEngine
import kotlin.math.max

/**
 * v120: what the flock puts into the house air, and what that makes in the air the fans move.
 *
 *  - Heat: CIGR 2002, 10.62 × kg^0.75 W a bird at 20 °C ([PhysiologicalEngine.heatW]); 2 % less a °C above 20 (CIGR Eq. 26).
 *  - CO₂: 0.185 L/h per W of heat (CIGR 2002 / Pedersen et al. 2008, birds and litter); outside air 420 ppm.
 *  - Moisture: the latent part of the heat (CIGR Eq. 33, the same split as [PhysiologicalEngine.sensibleFrac]) at
 *    2,450 kJ/kg: 1.469 g water an hour per W.
 *  - NH₃: Wheeler et al. 2006/2008, 12 US broiler houses, g a bird a day by age. New bedding each flock: none to day 6, then
 *    0.0004 d² + 0.0051 d − 0.034. Reused (built-up) litter: 0.0311 d + 0.0824 from placement.
 *  - In the air: what is given off an hour ÷ the air moved an hour (m³), well mixed. 1 ppm NH₃ = 0.708 mg/m³ at 20 °C.
 */
object AirLoad {
    const val CO2_L_H_PER_W = 0.185
    const val OUTSIDE_CO2_PPM = 420.0
    /** Aviagen / Cobb: at most 3,000 ppm CO₂ in the house */
    const val CO2_MAX_PPM = 3000.0
    const val G_WATER_PER_WH = 3600.0 / 2450.0
    const val MG_M3_PER_PPM_NH3 = 0.708
    private const val M3H_PER_CFM = 1.0 / 0.588578

    /** Heat a bird gives off at the house temperature, W (CIGR: 2 % less a °C above 20 °C). */
    fun heatW(kg: Double, houseC: Double): Double = PhysiologicalEngine.heatW(kg) * max(0.3, 1 + 0.02 * (20 - houseC))

    /** Water a bird breathes out (with the litter's share), g an hour. */
    fun moistureGh(kg: Double, houseC: Double): Double {
        val tot = max(0.3, 1 + 0.02 * (20 - houseC))
        val latent = max(0.0, tot - PhysiologicalEngine.sensibleFrac(houseC))
        return PhysiologicalEngine.heatW(kg) * latent * G_WATER_PER_WH
    }

    /** The flock's water vapour, L an hour. */
    fun moistureLh(birds: Double, kg: Double, houseC: Double): Double = birds * moistureGh(kg, houseC) / 1000.0

    /** CO₂ in the house with [cfm] of air moved, ppm. Null without air. */
    fun co2Ppm(birds: Double, kg: Double, houseC: Double, cfm: Double): Double? {
        if (cfm <= 0 || birds <= 0) return null
        val lh = birds * heatW(kg, houseC) * CO2_L_H_PER_W
        return OUTSIDE_CO2_PPM + lh / (cfm * M3H_PER_CFM * 1000.0) * 1e6
    }

    /** NH₃ a bird gives off on new bedding, g a day (none to day 6). */
    fun nh3FreshG(day: Int): Double = if (day < 7) 0.0 else max(0.0, 0.0004 * day * day + 0.0051 * day - 0.034)

    /** NH₃ a bird gives off on reused litter, g a day. */
    fun nh3ReusedG(day: Int): Double = if (day < 0) 0.0 else 0.0311 * day + 0.0824

    /** NH₃ in the house with [cfm] of air moved, ppm, from [gBirdDay] a bird. Null without air. */
    fun nh3Ppm(birds: Double, gBirdDay: Double, cfm: Double): Double? {
        if (cfm <= 0 || birds <= 0) return null
        val mgH = birds * gBirdDay * 1000.0 / 24.0
        return mgH / (cfm * M3H_PER_CFM) / MG_M3_PER_PPM_NH3
    }
}
