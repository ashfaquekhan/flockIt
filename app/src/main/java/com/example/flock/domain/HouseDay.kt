package com.example.flock.domain

/**
 * v98: the house through one day, hour by hour: measured where the controller has readings, expected for the hours to come.
 * Expected = the last 3 days' house at that hour, moved by how much warmer or cooler it is outside than it was then, times how far
 * this house follows the outside (fitted on those days, 0–1: heaters and fans hold it back), then moved by how far today runs off
 * that (the last 3 measured hours, fading over the next 6). Days further back are left out: the set temperature and the birds' own
 * heat change from day to day. Checked on the running batch (6–11 Dec 2026): the day's peak within about 1 °C.
 */
object HouseDay {
    data class Reading(val epoch: Long, val houseC: Double, val rh: Double?, val outC: Double?, /** v102: the controller's target */ val targetC: Double? = null,
        /** v146: the share of the house's fans running (0–1) */ val fanShare: Double? = null)
    data class Hour(val hour: Int, val houseC: Double, val rh: Double, val outC: Double?, val measured: Boolean, val targetC: Double? = null,
        /** v106: the last 3 days' house, humidity and target at this hour, nothing of today in it: the feeding times rest on it, so they stay put through the day */
        val usualC: Double? = null, val usualRh: Double? = null, val usualTargetC: Double? = null,
        /** v146: the share of fans running this hour (today's), and the last 3 days' at this hour */ val fanShare: Double? = null, val usualFanShare: Double? = null)
    const val DAYS_BACK = 3
    private const val LIVE_H = 3
    private const val FADE_H = 6.0

    private class Mean(val houseC: Double, val rh: Double?, val outC: Double?, val fans: Double? = null)
    private fun hourly(r: List<Reading>, zone: java.time.ZoneId): Map<Pair<java.time.LocalDate, Int>, Mean> =
        r.groupBy { java.time.Instant.ofEpochSecond(it.epoch).atZone(zone).let { z -> z.toLocalDate() to z.hour } }.mapValues { (_, l) ->
            Mean(l.map { it.houseC }.average(), l.mapNotNull { it.rh }.takeIf { it.isNotEmpty() }?.average(), l.mapNotNull { it.outC }.takeIf { it.isNotEmpty() }?.average(),
            l.mapNotNull { it.fanShare }.takeIf { it.isNotEmpty() }?.average()) }

    /** [forecast]: the outside °C by hour on [date]. Null when the days before do not cover the hours still to come. */
    fun of(readings: List<Reading>, date: java.time.LocalDate, zone: java.time.ZoneId, forecast: Map<Int, Double> = emptyMap()): List<Hour>? {
        val all = hourly(readings, zone)
        val today = all.filterKeys { it.first == date }.mapKeys { it.key.second }
        val past = all.filterKeys { it.first < date && it.first >= date.minusDays(DAYS_BACK.toLong()) }
        val pairs = past.values.mapNotNull { m -> m.outC?.let { it to m.houseC } }
        val follow = if (pairs.size < 12) 0.0 else {
            val mx = pairs.map { it.first }.average(); val my = pairs.map { it.second }.average()
            val sxx = pairs.sumOf { (it.first - mx) * (it.first - mx) }
            if (sxx < 1) 0.0 else (pairs.sumOf { (it.first - mx) * (it.second - my) } / sxx).coerceIn(0.0, 1.0)
        }
        fun expected(h: Int): Hour? {
            val p = past.filterKeys { it.second == h }.values.takeIf { it.isNotEmpty() } ?: return null
            val out = forecast[h]; val was = p.mapNotNull { it.outC }.takeIf { it.isNotEmpty() }?.average()
            return Hour(h, p.map { it.houseC }.average() + (if (out != null && was != null) follow * (out - was) else 0.0),
                p.mapNotNull { it.rh }.takeIf { it.isNotEmpty() }?.average() ?: 60.0, out ?: was, false)
        }
        val last = today.keys.maxOrNull()
        val off = if (last == null) 0.0 else (last downTo maxOf(0, last - LIVE_H + 1)).mapNotNull { h -> today[h]?.let { t -> expected(h)?.let { t.houseC - it.houseC } } }
            .takeIf { it.isNotEmpty() }?.average() ?: 0.0
        // the target: each measured hour's own, else the last one read
        val target = readings.filter { it.targetC != null }
        fun targetAt(h: Int): Double? = target.filter { r -> java.time.Instant.ofEpochSecond(r.epoch).atZone(zone).let { it.toLocalDate() == date && it.hour == h } }
            .takeIf { it.isNotEmpty() }?.map { it.targetC!! }?.average() ?: target.maxByOrNull { it.epoch }?.targetC
        val start = date.atStartOfDay(zone).toEpochSecond()
        val usualTarget = target.filter { it.epoch < start }.maxByOrNull { it.epoch }?.targetC
        fun usual(x: Hour) = past.filterKeys { it.second == x.hour }.values.let { p -> x.copy(usualC = p.takeIf { it.isNotEmpty() }?.map { it.houseC }?.average(),
            usualRh = p.mapNotNull { it.rh }.takeIf { it.isNotEmpty() }?.average(), usualTargetC = usualTarget,
            usualFanShare = p.mapNotNull { it.fans }.takeIf { it.isNotEmpty() }?.average()) }
        return (0 until 24).map { h ->
            val tg = targetAt(h)
            (today[h]?.let { Hour(h, it.houseC, it.rh ?: 60.0, it.outC ?: forecast[h], true, tg, fanShare = it.fans) }
                ?: expected(h)?.copy(targetC = tg)?.let { x -> if (last != null && h > last) x.copy(houseC = x.houseC + off * (1 - (h - last) / FADE_H).coerceAtLeast(0.0)) else x }
                ?: return null).let { usual(it) }
        }
    }

    /** the broiler index (0.85 × air + 0.15 × wet bulb) at which half the birds pant, by weight (De Baets et al. 2026, 1.5–3 kg) */
    fun pantIndexC(weightG: Double): Double = 29.03 - 1.753 * weightG / 1000
    fun indexC(tC: Double, rhPct: Double): Double = 0.85 * tC + 0.15 * Ventilation.wetBulbC(tC, rhPct)
    /** from day 21 heat lowers what birds eat (Andretta et al. 2021): the hours no feed is loaded are those the birds would pant in */
    const val HOT_FROM_DAY = 21
    /** v128: the house temperature (°C) at which birds of [weightG] start to pant at humidity [rhPct]: the index's line turned into °C */
    fun hotC(weightG: Double, rhPct: Double): Double {
        val want = pantIndexC(weightG); var lo = 10.0; var hi = 50.0
        repeat(40) { val m = (lo + hi) / 2; if (indexC(m, rhPct) < want) lo = m else hi = m }
        return (lo + hi) / 2
    }
    fun hotHours(day: Int, weightG: Double, air: List<Triple<Int, Double, Double>>): Set<Int> =
        if (day < HOT_FROM_DAY) emptySet() else air.filter { (_, t, rh) -> indexC(t, rh) >= pantIndexC(weightG) }.map { it.first }.toSet()

    // ------------------------------- v146: the birds' heat, also when the controller holds the house at its set with fans -------------------------------
    /** at least this share of the fans running for most of an hour: the house has no reserve left, the birds carry the heat (Aviagen; not trialled) */
    const val FULL_FANS = 0.9
    /** the cooling the tunnel's air gives birds of [day] when the fans run hard (°C off the house): feathered birds only (report 21 Dec, step 1) */
    fun airCreditC(day: Int, fanShare: Double?): Double = if (day < HOT_FROM_DAY || (fanShare ?: 0.0) < 0.5) 0.0 else if (day < 28) 1.0 else 2.0
    /**
     * v146: the hours the birds would pant in, from the house hours: the index at the house's air less the tunnel's credit against the birds'
     * line for their weight (De Baets 2026), or the fans all running (the controller holding the heat back). From day 21 only.
     */
    fun birdHotHours(day: Int, weightG: Double, hours: List<Hour>): Set<Int> = if (day < HOT_FROM_DAY) emptySet() else hours.filter { x ->
        val t = x.usualC ?: x.houseC; val rh = x.usualRh ?: x.rh; val fans = x.usualFanShare ?: x.fanShare
        indexC(t - airCreditC(day, fans), rh) >= pantIndexC(weightG) || (fans ?: 0.0) >= FULL_FANS
    }.map { it.hour }.toSet()
    /** v146: the hottest hour for the birds (the most over their line), and by how much (°C of index; below 0: under it) */
    fun birdPeak(day: Int, weightG: Double, hours: List<Hour>): Pair<Int, Double>? = hours.maxByOrNull { x ->
        indexC((x.usualC ?: x.houseC) - airCreditC(day, x.usualFanShare ?: x.fanShare), x.usualRh ?: x.rh) }?.let { x ->
        x.hour to indexC((x.usualC ?: x.houseC) - airCreditC(day, x.usualFanShare ?: x.fanShare), x.usualRh ?: x.rh) - pantIndexC(weightG) }
}
