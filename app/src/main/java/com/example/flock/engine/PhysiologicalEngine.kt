package com.example.flock.engine

import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure Kotlin mathematical and physiological derivation engine for Broiler grow-out management.
 * Disconnected from Android UI/Context to allow straightforward JVM unit testing.
 *
 * Core premise: Calendar age != physiological weight-age.
 * Sampled body weights map onto the breed's growth curve to derive "WEIGHT-AGE", which
 * subsequently drives temperature, ventilation, feed, water, and density targets.
 */
object PhysiologicalEngine {

    data class StandardPoint(
        val day: Int,
        val bwRoss: Double,
        val bwCobb: Double,
        val dFeedRoss: Double,
        val dFeedCobb: Double,
        val cumFeedRoss: Double,
        val cumFeedCobb: Double,
        val fcrRoss: Double,
        val fcrCobb: Double
    )

    /** The oldest a broiler flock is kept (heavy roasters); the curves run this far. */
    const val MAX_FLOCK_DAY = 70
    /** v136: how far ahead a running flock can be opened, to see its projections: to day 50, or 30 days past today once that is later */
    const val OPEN_TO_DAY = 50
    const val DAYS_AHEAD = 30
    /** the last day a running flock can be opened on: one rule for the day bar, the view model and the day rows (v135 changed the bar alone) */
    fun lastOpenDay(today: Int, harvestAge: Int): Int = maxOf(harvestAge, today + DAYS_AHEAD, OPEN_TO_DAY).coerceIn(1, MAX_FLOCK_DAY)

    // Ross 308 AP 2022 (as-hatched; checked row by row against Aviagen's 2022 booklet, v43, v95) and Cobb500 2022 (as-hatched,
    // day by day from Cobb's supplement, v95; before, an older Cobb's weekly points joined by straight lines, 7 % light at day 42).
    // Cobb gives days 1–7 feed only as a total (180 g): split in Ross's day shape.
    private val TABLE = listOf(
        StandardPoint(0, 44.0, 42.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        StandardPoint(1, 62.0, 55.0, 12.0, 13.1, 12.0, 13.0, 0.194, 0.236),
        StandardPoint(2, 80.0, 71.0, 16.0, 17.5, 28.0, 31.0, 0.348, 0.437),
        StandardPoint(3, 101.0, 90.0, 20.0, 21.8, 48.0, 52.0, 0.472, 0.578),
        StandardPoint(4, 125.0, 112.0, 24.0, 26.2, 71.0, 79.0, 0.571, 0.705),
        StandardPoint(5, 151.0, 138.0, 27.0, 29.5, 98.0, 108.0, 0.652, 0.783),
        StandardPoint(6, 181.0, 168.0, 31.0, 33.8, 130.0, 142.0, 0.717, 0.845),
        StandardPoint(7, 214.0, 202.0, 35.0, 38.2, 165.0, 180.0, 0.772, 0.891),
        StandardPoint(8, 250.0, 240.0, 39.0, 40.0, 204.0, 220.0, 0.818, 0.917),
        StandardPoint(9, 289.0, 283.0, 44.0, 44.0, 248.0, 264.0, 0.857, 0.933),
        StandardPoint(10, 333.0, 330.0, 48.0, 50.0, 296.0, 314.0, 0.891, 0.952),
        StandardPoint(11, 379.0, 382.0, 53.0, 57.0, 349.0, 371.0, 0.921, 0.971),
        StandardPoint(12, 429.0, 440.0, 58.0, 64.0, 407.0, 435.0, 0.948, 0.991),
        StandardPoint(13, 483.0, 503.0, 63.0, 73.0, 469.0, 508.0, 0.972, 1.012),
        StandardPoint(14, 540.0, 570.0, 68.0, 80.0, 537.0, 588.0, 0.995, 1.029),
        StandardPoint(15, 601.0, 639.0, 73.0, 84.0, 610.0, 672.0, 1.016, 1.05),
        StandardPoint(16, 665.0, 711.0, 79.0, 91.0, 689.0, 763.0, 1.036, 1.072),
        StandardPoint(17, 732.0, 786.0, 84.0, 98.0, 773.0, 861.0, 1.056, 1.094),
        StandardPoint(18, 803.0, 864.0, 90.0, 105.0, 863.0, 966.0, 1.075, 1.116),
        StandardPoint(19, 876.0, 945.0, 96.0, 111.0, 959.0, 1077.0, 1.094, 1.138),
        StandardPoint(20, 953.0, 1029.0, 101.0, 118.0, 1060.0, 1195.0, 1.112, 1.16),
        StandardPoint(21, 1033.0, 1116.0, 107.0, 125.0, 1167.0, 1320.0, 1.130, 1.182),
        StandardPoint(22, 1115.0, 1205.0, 113.0, 131.0, 1280.0, 1451.0, 1.148, 1.203),
        StandardPoint(23, 1200.0, 1296.0, 119.0, 137.0, 1400.0, 1588.0, 1.166, 1.224),
        StandardPoint(24, 1287.0, 1390.0, 125.0, 143.0, 1525.0, 1731.0, 1.185, 1.245),
        StandardPoint(25, 1377.0, 1486.0, 131.0, 149.0, 1655.0, 1880.0, 1.203, 1.265),
        StandardPoint(26, 1468.0, 1583.0, 137.0, 154.0, 1792.0, 2034.0, 1.221, 1.284),
        StandardPoint(27, 1562.0, 1682.0, 142.0, 160.0, 1935.0, 2194.0, 1.239, 1.303),
        StandardPoint(28, 1657.0, 1783.0, 148.0, 165.0, 2083.0, 2359.0, 1.257, 1.322),
        StandardPoint(29, 1754.0, 1886.0, 154.0, 169.0, 2236.0, 2528.0, 1.275, 1.34),
        StandardPoint(30, 1853.0, 1989.0, 159.0, 174.0, 2396.0, 2702.0, 1.293, 1.358),
        StandardPoint(31, 1952.0, 2094.0, 164.0, 178.0, 2560.0, 2880.0, 1.312, 1.375),
        StandardPoint(32, 2053.0, 2200.0, 170.0, 183.0, 2730.0, 3063.0, 1.330, 1.392),
        StandardPoint(33, 2154.0, 2306.0, 175.0, 187.0, 2904.0, 3250.0, 1.349, 1.409),
        StandardPoint(34, 2257.0, 2413.0, 180.0, 191.0, 3084.0, 3441.0, 1.367, 1.425),
        StandardPoint(35, 2360.0, 2521.0, 184.0, 194.0, 3268.0, 3635.0, 1.386, 1.441),
        StandardPoint(36, 2463.0, 2629.0, 189.0, 198.0, 3457.0, 3833.0, 1.404, 1.457),
        StandardPoint(37, 2567.0, 2738.0, 193.0, 202.0, 3650.0, 4035.0, 1.423, 1.474),
        StandardPoint(38, 2671.0, 2846.0, 197.0, 206.0, 3848.0, 4241.0, 1.441, 1.49),
        StandardPoint(39, 2775.0, 2954.0, 201.0, 209.0, 4049.0, 4450.0, 1.460, 1.506),
        StandardPoint(40, 2879.0, 3062.0, 205.0, 213.0, 4254.0, 4663.0, 1.479, 1.522),
        StandardPoint(41, 2982.0, 3170.0, 209.0, 217.0, 4463.0, 4880.0, 1.497, 1.539),
        StandardPoint(42, 3086.0, 3278.0, 212.0, 220.0, 4674.0, 5100.0, 1.516, 1.555),
        StandardPoint(43, 3189.0, 3384.0, 215.0, 224.0, 4890.0, 5324.0, 1.535, 1.573),
        StandardPoint(44, 3291.0, 3490.0, 218.0, 228.0, 5108.0, 5552.0, 1.553, 1.59),
        StandardPoint(45, 3393.0, 3595.0, 221.0, 232.0, 5328.0, 5784.0, 1.572, 1.608),
        StandardPoint(46, 3493.0, 3699.0, 223.0, 236.0, 5552.0, 6020.0, 1.591, 1.627),
        StandardPoint(47, 3594.0, 3801.0, 226.0, 239.0, 5778.0, 6259.0, 1.609, 1.646),
        StandardPoint(48, 3693.0, 3902.0, 228.0, 243.0, 6005.0, 6502.0, 1.628, 1.666),
        StandardPoint(49, 3791.0, 4001.0, 230.0, 247.0, 6235.0, 6749.0, 1.646, 1.686)
    )

    /**
     * The table carried on to day [MAX_FLOCK_DAY], so an older flock still has a curve. Ross: days 50–56 are the
     * published rows; past that (and for Cobb past day 49) a growth model:
     *  - weight follows a Gompertz curve fitted to the table from day 21 (growth slows as the bird nears
     *    its mature weight), joined to the table's last weight;
     *  - daily feed = maintenance (∝ weight^0.75) + growth (∝ daily gain), the two factors taken from the
     *    table's days 42 and 49;
     *  - cumulative feed and FCR follow from those.
     */
    val STANDARDS: List<StandardPoint> = run {
        val last = TABLE.last()
        fun extend(bw: (StandardPoint) -> Double, feed: (StandardPoint) -> Double, cum: (StandardPoint) -> Double): List<Triple<Double, Double, Double>> {
            val pts = TABLE.filter { it.day >= 21 }
            // Gompertz W = A·exp(−exp(a + b·t)): for each trial A, a straight-line fit of ln(−ln(W/A)) on t
            var best = Triple(bw(last) * 2, 0.0, 0.0); var bestErr = Double.MAX_VALUE
            var A = bw(last) * 1.15
            while (A <= bw(last) * 3.0) {
                val xs = pts.map { it.day.toDouble() }; val ys = pts.map { kotlin.math.ln(-kotlin.math.ln(bw(it) / A)) }
                val mx = xs.average(); val my = ys.average()
                val b = xs.indices.sumOf { (xs[it] - mx) * (ys[it] - my) } / xs.sumOf { (it - mx) * (it - mx) }
                val a = my - b * mx
                val err = pts.sumOf { p -> val w = A * kotlin.math.exp(-kotlin.math.exp(a + b * p.day)); (w - bw(p)) * (w - bw(p)) }
                if (err < bestErr) { bestErr = err; best = Triple(A, a, b) }
                A += bw(last) * 0.01
            }
            val (aA, aa, ab) = best
            fun g(t: Double) = aA * kotlin.math.exp(-kotlin.math.exp(aa + ab * t))
            val scale = bw(last) / g(last.day.toDouble())
            // feed = m·W^0.75 + k·gain, from days 42 and 49
            val p42 = TABLE[42]; val p41 = TABLE[41]; val p48 = TABLE[48]
            val w1 = (bw(p42) / 1000).pow(0.75); val g1 = bw(p42) - bw(p41)
            val w2 = (bw(last) / 1000).pow(0.75); val g2 = bw(last) - bw(p48)
            val k = (feed(p42) * w2 - feed(last) * w1) / (g1 * w2 - g2 * w1)
            val m = (feed(last) - k * g2) / w2
            val out = mutableListOf<Triple<Double, Double, Double>>()
            var prevW = bw(last); var cumF = cum(last)
            for (d in last.day + 1..MAX_FLOCK_DAY) {
                val w = scale * g(d.toDouble())
                val f = m * (w / 1000).pow(0.75) + k * (w - prevW)
                cumF += f
                out += Triple(w, f, cumF); prevW = w
            }
            return out
        }
        // Ross 308 AP 2022 publishes days 50–56 as well (weight g, daily intake g): those days are the published
        // rows, and the model carries on from day 56 in the same proportion
        val published = listOf(3888.0 to 232.0, 3984.0 to 233.0, 4079.0 to 235.0, 4173.0 to 236.0, 4265.0 to 237.0, 4356.0 to 238.0, 4446.0 to 239.0)
        val model = extend({ it.bwRoss }, { it.dFeedRoss }, { it.cumFeedRoss })
        val wK = published.last().first / model[published.size - 1].first
        val fK = published.last().second / model[published.size - 1].second
        var cumRoss = last.cumFeedRoss
        val r = model.mapIndexed { i, m ->
            val (w, f) = if (i < published.size) published[i] else (m.first * wK) to (m.second * fK)
            cumRoss += f
            Triple(w, f, cumRoss)
        }
        // Cobb500 2022 publishes days 50–56 too (v95)
        val pubC = listOf(4099.0 to 250.0, 4195.0 to 253.0, 4289.0 to 256.0, 4380.0 to 258.0, 4470.0 to 260.0, 4557.0 to 261.0, 4641.0 to 262.0)
        val modelC = extend({ it.bwCobb }, { it.dFeedCobb }, { it.cumFeedCobb })
        val wC = pubC.last().first / modelC[pubC.size - 1].first
        val fC = pubC.last().second / modelC[pubC.size - 1].second
        var cumCobb = last.cumFeedCobb
        val c = modelC.mapIndexed { i, m ->
            val (w, f) = if (i < pubC.size) pubC[i] else (m.first * wC) to (m.second * fC)
            cumCobb += f
            Triple(w, f, cumCobb)
        }
        TABLE + r.indices.map { i ->
            StandardPoint(last.day + 1 + i, r[i].first, c[i].first, r[i].second, c[i].second, r[i].third, c[i].third,
                r[i].third / r[i].first, c[i].third / c[i].first)
        }
    }

    // Standard curves
    // Air temperature target by body weight (g → °C). Brooding is anchored to Aviagen's table at
    // the dry (~50 % RH) air a heated house actually has: ~33 °C for a 42 g chick, easing to 20 °C at
    // market weight. Lighter chicks sit higher on the curve, so a small delivery (weighed on day 0)
    // is automatically brooded warmer. Humidity compensation lowers it when the air is humid.
    // v95: the points are the table's own 50 % RH column (days 0, 3 … 27: 33.2, 31.2, 29.9, 28.6, 27.8, 26.8, 25.5, 24.7, 23.5,
    // 22.7 °C); before, days 12–27 ran 0.3–0.8 °C under it.
    val CURVE_TEMP_BY_BW = listOf(
        34.0 to 34.6, 44.0 to 33.2, 101.0 to 31.2, 181.0 to 29.9, 289.0 to 28.6, 429.0 to 27.8,
        601.0 to 26.8, 803.0 to 25.5, 1033.0 to 24.7, 1287.0 to 23.5, 1562.0 to 22.7, 1952.0 to 21.3,
        2400.0 to 20.0, 9999.0 to 20.0
    )

    // Ross minimum-ventilation rate by BODY WEIGHT (kg → cfm/bird). This is the theoretical
    // air-quality floor; it scales with metabolic weight (≈ 0.51 × kg^0.75), so it is keyed on
    // weight, not age. (The old age-keyed curve under-ventilated by ~35–40 % from day 21.)
    val CURVE_MINVENT_BY_KG = listOf(
        0.05 to 0.047, 0.10 to 0.083, 0.20 to 0.152, 0.30 to 0.206, 0.50 to 0.303,
        0.75 to 0.410, 1.00 to 0.509, 1.50 to 0.689, 2.00 to 0.855, 2.40 to 0.981,
        3.00 to 1.159, 3.40 to 1.273, 4.00 to 1.438, 4.40 to 1.545
    )

    /** Real houses need more than the theoretical floor to hold RH and NH₃ down. */
    const val AIR_QUALITY_MARGIN = 1.30

    /** Below this the inlet jet never reaches the ceiling apex and cold air drops on birds. */
    const val MIN_ON_FLOOR_SEC = 50

    /** Temperature step between successive fans on the controller ladder. */
    const val LADDER_STEP_C = 0.3

    val CURVE_RH_BY_AGE = listOf(
        0.0 to 65.0, 3.0 to 65.0, 7.0 to 60.0, 14.0 to 55.0, 28.0 to 55.0, 42.0 to 55.0
    )

    val CURVE_AIRSPEED_BY_AGE = listOf(
        0.0 to 30.0, 7.0 to 40.0, 14.0 to 60.0, 21.0 to 120.0, 28.0 to 235.0,
        35.0 to 395.0, 42.0 to 490.0
    )

    val CURVE_LIGHT_BY_AGE = listOf(
        0.0 to 24.0, 1.0 to 23.0, 5.0 to 23.0, 6.0 to 18.0, 38.0 to 18.0,
        39.0 to 23.0, 42.0 to 23.0
    )

    val CURVE_MAXMORT_BY_AGE = listOf(
        0.0 to 0.0, 3.0 to 0.4, 7.0 to 1.0, 14.0 to 1.7, 21.0 to 2.4,
        28.0 to 3.0, 35.0 to 3.7, 42.0 to 4.4, 49.0 to 5.1, 56.0 to 5.8, 63.0 to 6.5, 70.0 to 7.2
    )

    /**
     * Hours of light: 24 h on the first day, 23 h until the chicks reach 130–180 g (day 5), then 18 h in one step (Cobb 2021:
     * 6 h dark from 130–180 g; v95, before: sliding down from day 2), 18 h until 3 days before
     * lifting ([harvestAge] − 3), then 23 h for catching. v96: before, it rose over the last week; deaths go up with every hour of
     * light past 14 h and the feed is used no better (Lewis 2009, Schwean-Lardner 2012).
     */
    fun lightHours(day: Int, harvestAge: Int): Double {
        if (day <= 7) return interpolate(listOf(0.0 to 24.0, 1.0 to 23.0, 5.0 to 23.0, 6.0 to 18.0), day.toDouble())
        if (harvestAge <= 0) return 18.0
        return if (day >= max(harvestAge, 21) - 3) 23.0 else 18.0
    }

    val CURVE_WATERLINE_BY_AGE = listOf(
        0.0 to 4.0, 7.0 to 6.0, 14.0 to 9.0, 21.0 to 12.0, 35.0 to 16.0, 42.0 to 18.0
    )

    val CURVE_DRINKERHT_BY_AGE = listOf(
        0.0 to 2.0, 7.0 to 5.0, 14.0 to 7.0, 21.0 to 9.0, 35.0 to 13.0, 42.0 to 15.0
    )

    fun isCobb(breed: String): Boolean = breed.contains("cobb", ignoreCase = true)

    /**
     * Piecewise-linear interpolation over a list of (X, Y) points, clamped at ends.
     */
    fun interpolate(table: List<Pair<Double, Double>>, x: Double): Double {
        if (table.isEmpty()) return 0.0
        if (x <= table.first().first) return table.first().second
        if (x >= table.last().first) return table.last().second
        for (i in 1 until table.size) {
            val (x0, y0) = table[i - 1]
            val (x1, y1) = table[i]
            if (x <= x1) {
                if (x1 == x0) return y0
                val t = (x - x0) / (x1 - x0)
                return y0 + t * (y1 - y0)
            }
        }
        return table.last().second
    }

    /**
     * Standard body weight (g) for a calendar day or fractional day on breed curve.
     */
    fun bwFromDay(day: Double, breed: String): Double {
        val table = STANDARDS.map { it.day.toDouble() to if (isCobb(breed)) it.bwCobb else it.bwRoss }
        return interpolate(table, day)
    }

    fun dailyFeedFromDay(day: Double, breed: String): Double {
        val table = STANDARDS.map { it.day.toDouble() to if (isCobb(breed)) it.dFeedCobb else it.dFeedRoss }
        return interpolate(table, day)
    }

    fun cumFeedFromDay(day: Double, breed: String): Double {
        val table = STANDARDS.map { it.day.toDouble() to if (isCobb(breed)) it.cumFeedCobb else it.cumFeedRoss }
        return interpolate(table, day)
    }

    fun stdFcrFromDay(day: Double, breed: String): Double {
        val table = STANDARDS.map { it.day.toDouble() to if (isCobb(breed)) it.fcrCobb else it.fcrRoss }
        return interpolate(table, day)
    }

    /**
     * Inverse mapping: find exact fractional "weight-age" (in days) matching a measured body weight (g).
     */
    fun weightAgeFromBW(bw: Double, breed: String): Double {
        if (bw <= 0.0) return 0.0
        val cobb = isCobb(breed)
        for (i in 1 until STANDARDS.size) {
            val prev = STANDARDS[i - 1]
            val curr = STANDARDS[i]
            val b0 = if (cobb) prev.bwCobb else prev.bwRoss
            val b1 = if (cobb) curr.bwCobb else curr.bwRoss
            if (bw <= b1) {
                if (bw <= b0) return prev.day.toDouble()
                return prev.day + (bw - b0) / (b1 - b0)
            }
        }
        return STANDARDS.last().day.toDouble()
    }

    /**
     * Stull (2011) wet-bulb temperature approximation. T in °C, RH in %.
     * The arctangents are in radians (e.g. 20 °C, 50 % → 13.7 °C).
     */
    fun wetBulb(tempC: Double, rh: Double): Double {
        return tempC * atan(0.151977 * sqrt(rh + 8.313659)) +
                atan(tempC + rh) - atan(rh - 1.676331) +
                0.00391838 * rh.pow(1.5) * atan(0.023101 * rh) - 4.686035
    }

    /**
     * Feed heat de-rate: clamp(1 - 0.012 * (meanTemp - 20), 0.75, 1.15)
     */
    fun computeFeedHeatDerate(meanTempC: Double, feedHeatK: Double = 0.012): Double {
        val factor = 1.0 - feedHeatK * (meanTempC - 20.0)
        return factor.coerceIn(0.75, 1.15)
    }

    /**
     * Water heat uplift: +6% per °C above 20°C
     */
    fun computeWaterUplift(meanTempC: Double, waterHeatK: Double = 0.06): Double {
        return 1.0 + waterHeatK * max(0.0, meanTempC - 20.0)
    }

    /**
     * cFCR = (2 - Current Body Weight in kg) * 0.25 + actual FCR
     */
    fun computeCorrectedFcr(currentBwKg: Double, actualFcr: Double, cFcrDivisor: Double = 0.25): Double {
        return (2.0 - currentBwKg) * cFcrDivisor + actualFcr
    }

    data class LocationSample(val totalWeightG: Double, val chickCount: Int) {
        val averageG: Double get() = if (chickCount > 0) totalWeightG / chickCount else 0.0
    }

    /**
     * [birdCv] is the true coefficient of variation, from birds weighed one by one (sample SD ÷ mean,
     * at least [MIN_BIRDS_FOR_CV] birds); [uniformityPct] = birds within ±10 % of their mean.
     * [locSpreadPct] is the spread between the location averages: weighing a bucket of birds together
     * averages away the bird-to-bird spread (by about √birds per bucket), so it is far smaller than the
     * CV and is shown as a location spread, never as the CV. [cvPercent] = birdCv, else 0.
     */
    data class WeightSampleResult(
        val flockAvgG: Double,
        val cvPercent: Double,
        val hasSample: Boolean,
        val totalWeighed: Int,
        val birdCv: Double? = null,
        val uniformityPct: Double? = null,
        val locSpreadPct: Double? = null,
        val birdsWeighedSingly: Int = 0
    )

    const val MIN_BIRDS_FOR_CV = 10

    /** "352, 361 340;355" → weights in grams (anything that isn't a positive number is skipped). */
    fun parseWeights(raw: String): List<Double> =
        raw.split(',', ';', ' ', '\n', '\t', '/').mapNotNull { it.trim().toDoubleOrNull() }.filter { it > 0 }

    fun computeWeightSamples(samples: List<LocationSample>, singles: List<Double> = emptyList()): WeightSampleResult {
        var totalW = 0.0
        var totalN = 0
        val locAverages = mutableListOf<Double>()
        for (s in samples) {
            if (s.totalWeightG > 0 && s.chickCount > 0) {
                totalW += s.totalWeightG
                totalN += s.chickCount
                locAverages.add(s.averageG)
            }
        }
        // birds weighed one by one count towards the average too
        totalW += singles.sum(); totalN += singles.size
        if (totalN == 0) {
            return WeightSampleResult(flockAvgG = 0.0, cvPercent = 0.0, hasSample = false, totalWeighed = 0)
        }
        val avg = totalW / totalN
        val locSpread = if (locAverages.size >= 2) {
            val mean = locAverages.average()
            val sd = sqrt(locAverages.map { (it - mean) * (it - mean) }.average())
            if (mean > 0) sd / mean * 100.0 else null
        } else null
        var birdCv: Double? = null
        var uniformity: Double? = null
        if (singles.size >= MIN_BIRDS_FOR_CV) {
            val m = singles.average()
            val sd = sqrt(singles.sumOf { (it - m) * (it - m) } / (singles.size - 1))
            birdCv = if (m > 0) sd / m * 100.0 else null
            uniformity = singles.count { kotlin.math.abs(it - m) <= 0.10 * m } * 100.0 / singles.size
        }
        return WeightSampleResult(
            flockAvgG = avg, cvPercent = birdCv ?: 0.0, hasSample = true, totalWeighed = totalN,
            birdCv = birdCv, uniformityPct = uniformity, locSpreadPct = locSpread, birdsWeighedSingly = singles.size
        )
    }

    /** Ross theoretical min-vent floor for a bird of [avgKg] (cfm/bird). */
    fun rossMinVentCfmPerBird(avgKg: Double): Double = interpolate(CURVE_MINVENT_BY_KG, avgKg)

    /** Min-vent design rate: Ross floor × air-quality margin × farm calibration (cfm/bird). */
    fun designMinVentCfmPerBird(avgKg: Double, farmFactor: Double = 1.0): Double =
        rossMinVentCfmPerBird(avgKg) * AIR_QUALITY_MARGIN * farmFactor

    /**
     * Longest cycle allowed when the ON time is pinned at the floor. Young chicks need so little
     * air that even 50 s of one big fan is too much, so the OFF time is stretched instead — but
     * not beyond this, or RH/CO₂ build up and the house swings.
     */
    fun maxCycleSec(day: Int): Int = when {
        day <= 3 -> 600
        day <= 6 -> 500
        else -> 450
    }

    /** Gap between set-point and the first continuous fan: wide for chicks, tight for finishers. */
    fun fanStartDiffC(day: Int): Double = when {
        day <= 7 -> 1.5
        day <= 14 -> 1.2
        day <= 21 -> 0.9
        day <= 28 -> 0.6
        else -> 0.3
    }

    /** How far below set-point the heaters switch on. */
    fun heatOnOffsetC(day: Int): Double = when {
        day <= 7 -> 0.5
        day <= 14 -> 0.8
        day <= 21 -> 1.0
        day <= 28 -> 1.5
        else -> 2.0
    }

    /** Highest tunnel air speed allowed at this age (ft/min); caps how many fans may run. */
    fun maxAirSpeedFpm(day: Int): Double = when {
        day <= 7 -> 133.0
        day <= 14 -> 200.0
        day <= 17 -> 267.0
        day <= 21 -> 333.0
        day <= 24 -> 400.0
        day <= 28 -> 467.0
        day <= 31 -> 533.0
        day <= 34 -> 600.0
        else -> 667.0
    }

    /**
     * Fan switch-on order: middle odd fan first, then odd fans spreading outward, then the even
     * fans — keeps airflow symmetric across the bank (10 fans → 5,3,7,1,9,2,4,6,8,10).
     */
    fun fanSequence(fanCount: Int): List<Int> {
        if (fanCount <= 0) return emptyList()
        val odds = (1..fanCount).filter { it % 2 == 1 }
        val evens = (1..fanCount).filter { it % 2 == 0 }
        val mid = (odds.size - 1) / 2
        val seq = mutableListOf(odds[mid])
        var lo = mid - 1
        var hi = mid + 1
        while (lo >= 0 || hi < odds.size) {
            if (lo >= 0) seq.add(odds[lo--])
            if (hi < odds.size) seq.add(odds[hi++])
        }
        return seq + evens
    }

    data class LadderLevel(
        val level: Int,
        val startC: Double,
        val fans: Int,
        val onSec: Int,
        val offSec: Int // 0 = continuous
    )

    data class ControllerLadder(
        val maxFans: Int,            // tunnel cap for this age
        val maxAirSpeedFpm: Double,
        val setPointC: Double,
        val heatOnC: Double,
        val fansStartC: Double,
        val allFansC: Double,
        val alarmHighC: Double,
        val alarmLowC: Double,
        val levels: List<LadderLevel>
    )

    /**
     * Controller level table for one day. Level 1 = min-vent timer at set-point; Level 2 = the
     * same fans running continuously at set-point + age gap; each further level adds one fan
     * [LADDER_STEP_C] warmer, up to the age cap.
     */
    fun controllerLadder(
        day: Int,
        setTempC: Double,
        minVentFans: Int,
        onSec: Int,
        offSec: Int,
        fanCount: Int,
        effFanCfm: Double,
        crossSectionFt2: Double
    ): ControllerLadder {
        val fanCountSafe = max(1, fanCount)
        val l1Fans = minVentFans.coerceIn(1, fanCountSafe)
        val byAge = if (effFanCfm > 0) (maxAirSpeedFpm(day) * crossSectionFt2 / effFanCfm).roundToInt() else fanCountSafe
        val maxFans = min(fanCountSafe, max(l1Fans, byAge.coerceAtLeast(1)))
        val fansStart = setTempC + fanStartDiffC(day)
        val levels = mutableListOf(LadderLevel(1, setTempC, l1Fans, onSec, offSec))
        var lvl = 2
        for (n in l1Fans..maxFans) {
            levels.add(LadderLevel(lvl, fansStart + LADDER_STEP_C * (n - l1Fans), n, 0, 0))
            lvl++
        }
        return ControllerLadder(
            maxFans = maxFans,
            maxAirSpeedFpm = maxAirSpeedFpm(day),
            setPointC = setTempC,
            heatOnC = setTempC - heatOnOffsetC(day),
            fansStartC = fansStart,
            allFansC = levels.last().startC,
            alarmHighC = setTempC + 3.5,
            alarmLowC = setTempC - 2.0,
            levels = levels
        )
    }

    data class VentPlan(
        val fansToRun: Int,          // Level-1 min-vent fans (timer)
        val onSec: Int,              // Level-1 ON
        val offSec: Int,             // Level-1 OFF
        val cycleSec: Int,           // ON + OFF (stretched for chicks)
        val mode: Int,               // today's expected mode: 0 min-vent, 1 transitional, 2 tunnel
        val modeName: String,
        val airspeedFtMin: Int,      // comfort target at bird level
        val cfmDeliveredPerBird: Double,
        val rossCfmPerBird: Double,  // theoretical floor
        val designCfmPerBird: Double,// floor × margin × calibration
        val designCfmTotal: Double,
        val ladder: ControllerLadder
    )

    /**
     * Daily fan-controller plan.
     *
     * Level 1 is the minimum-ventilation TIMER — it runs whenever the house is at or below
     * set-point, every day, regardless of weather. Levels above it are temperature fans that
     * run continuously and are added one at a time as the house warms. The weather only
     * changes which level the house is expected to reach, never the Level-1 timer.
     */
    fun computeVentPlan(
        fanCount: Int,
        fanRatedCfm: Double,
        fanDerate: Double,
        usableWidthFt: Double,
        usableHeightFt: Double,
        avgKg: Double,
        incomingTempC: Double,
        setTempC: Double,
        liveBirds: Int,
        cfmPerBirdReq: Double,
        day: Int,
        cycleSec: Int = 300,
        minOnSec: Int = MIN_ON_FLOOR_SEC,
        tempBand: Double = 1.5,
        tunTrigBig: Double = 3.0,
        tunTrigYoung: Double = 4.5
    ): VentPlan {
        val effFanCfm = fanRatedCfm * (1.0 - fanDerate)
        val crossSection = usableWidthFt * usableHeightFt
        val targetAirspeed = interpolate(CURVE_AIRSPEED_BY_AGE, day.toDouble())
        val totalMinVentCfm = cfmPerBirdReq * liveBirds
        val fanCountSafe = max(1, fanCount)

        // Level 1 — one fan until it would run more than ~80 % of the cycle, then add fans.
        val minVentFans = min(fanCountSafe, max(1, ceil(totalMinVentCfm / (effFanCfm * 0.8)).toInt()))
        val onFloor = max(minOnSec, MIN_ON_FLOOR_SEC).toDouble()
        val baseCycle = cycleSec.coerceAtLeast(60).toDouble()
        val capacity = minVentFans * effFanCfm
        var cycle = baseCycle
        var on = if (capacity > 0) totalMinVentCfm / capacity * baseCycle else baseCycle
        if (on < onFloor) {
            // Too little air needed: hold ON at the floor and stretch the OFF time.
            on = onFloor
            val needCycle = if (totalMinVentCfm > 0) onFloor * capacity / totalMinVentCfm else maxCycleSec(day).toDouble()
            cycle = needCycle.coerceIn(baseCycle, max(baseCycle, maxCycleSec(day).toDouble()))
        }
        val onSec = on.coerceAtMost(cycle).roundToInt()
        val cyc = cycle.roundToInt()
        val offSec = (cyc - onSec).coerceAtLeast(0)

        val ladder = controllerLadder(day, setTempC, minVentFans, onSec, offSec, fanCountSafe, effFanCfm, crossSection)

        // Today's expected mode from the outside temperature
        val overTemp = incomingTempC - setTempC
        val trigger = if (avgKg * 1000.0 >= 1500.0) tunTrigBig else tunTrigYoung
        val mode: Int = when {
            overTemp > trigger && (avgKg * 1000.0 >= 1000.0) -> 2
            overTemp > tempBand -> 1
            else -> 0
        }
        val modeName = when (mode) {
            2 -> "Tunnel cool"
            1 -> "Transitional"
            else -> "Min-vent (cycling)"
        }

        val duty = if (cyc > 0) onSec.toDouble() / cyc else 1.0
        val deliveredCfmPerBird = if (liveBirds > 0) (minVentFans * effFanCfm * duty) / liveBirds else 0.0

        return VentPlan(
            fansToRun = minVentFans,
            onSec = onSec,
            offSec = offSec,
            cycleSec = cyc,
            mode = mode,
            modeName = modeName,
            airspeedFtMin = targetAirspeed.roundToInt(),
            cfmDeliveredPerBird = deliveredCfmPerBird,
            rossCfmPerBird = rossMinVentCfmPerBird(avgKg),
            designCfmPerBird = cfmPerBirdReq,
            designCfmTotal = totalMinVentCfm,
            ladder = ladder
        )
    }

    data class AreaDensityResult(
        val occupiedFt2: Double,
        val barricadeFt: Int,
        val fullHouse: Boolean,
        val densityKgM2: Double,
        val ftPerBird: Double,
        val minFtPerBird: Double
    )

    fun computeAreaAndDensity(
        liveBirds: Int,
        avgKg: Double,
        usableLengthFt: Double,
        usableWidthFt: Double,
        broodDensity: Double = 3.7,
        densityCapDefault: Double = 39.0,
        day: Int,
        /** where the barricade stands (ft from the front wall) when the farm entered one; null = the brooding plan */
        penLengthFt: Double? = null
    ): AreaDensityResult {
        val grossUsableFt2 = usableLengthFt * usableWidthFt

        // Brooding expansion: chicks start on a portion of the house and the barricade is moved
        // back a little EVERY DAY, reaching the full house by ~day 11. This makes the occupied
        // area (and the floor-plan drawing) update daily as the birds grow.
        val broodDays = 11.0
        val startFrac = 0.30 // day 0 ≈ 30% of the house
        val ageFrac = (startFrac + (1.0 - startFrac) * (day / broodDays)).coerceIn(startFrac, 1.0)
        val broodArea = grossUsableFt2 * ageFrac

        // As birds get heavy they need at least the area that keeps them under the density cap.
        val areaCap = if (densityCapDefault > 0) (liveBirds * avgKg / densityCapDefault) / 0.092903 else 0.0
        // a barricade the farm entered is where the birds are, whatever the plan says (the density alert shows if it is too tight)
        val areaNeeded = if (penLengthFt != null && penLengthFt > 0) (penLengthFt * usableWidthFt).coerceAtMost(grossUsableFt2)
            else max(broodArea, areaCap).coerceAtMost(grossUsableFt2)

        val fullHouse = areaNeeded >= grossUsableFt2 * 0.98
        val occupiedFt2 = areaNeeded
        val barricadeFt = min(usableLengthFt, occupiedFt2 / max(1.0, usableWidthFt)).roundToInt()

        val ftPerBird = if (liveBirds > 0) occupiedFt2 / liveBirds else 0.0
        val minFtPerBird = if (densityCapDefault > 0) (avgKg / densityCapDefault) / 0.092903 else 0.0
        // kg of bird on each m2 the birds actually have (the brooding area while they are penned, not the whole house)
        val occupiedM2 = occupiedFt2 * 0.092903
        val densityKgM2 = if (occupiedM2 > 0) (liveBirds * avgKg) / occupiedM2 else 0.0

        return AreaDensityResult(
            occupiedFt2 = occupiedFt2,
            barricadeFt = barricadeFt,
            fullHouse = fullHouse,
            densityKgM2 = densityKgM2,
            ftPerBird = ftPerBird,
            minFtPerBird = minFtPerBird
        )
    }

    /**
     * Heat a bird gives off, W (CIGR: 10.62 × kg^0.75), and the share of it that is sensible heat at an air temperature
     * (the rest leaves as moisture breathed out). v63: the one definition — the controller model, the house map and the
     * page each had a copy.
     */
    fun heatW(kg: Double): Double = 10.62 * max(kg, 0.03).pow(0.75)
    fun sensibleFrac(tC: Double): Double = (0.61 * (1 + 0.02 * (20 - tC)) - 0.000228 * tC * tC).coerceIn(0.15, 0.75)
}
