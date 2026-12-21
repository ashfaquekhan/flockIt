package com.example.flock.domain

/**
 * v86: the house's temperature probes T1–T8 (the controller sends each with every reading): on or off, and where each
 * hangs — along the house (ft from the front) and above the floor (m); always at mid-width. A probe the farm has not set
 * is on when it reads and spread along the house at 0.5 m. The heat map fills the house's side between them by inverse
 * distance weighting (each point takes the probes' readings weighted by 1 ÷ distance²).
 */
object Probes {
    data class Probe(val k: Int, val on: Boolean, val lengthFt: Double, val heightM: Double)
    const val COUNT = 8
    const val DEFAULT_HEIGHT_M = 0.5

    fun parse(s: String): Map<Int, Probe> = s.split(";").mapNotNull { part ->
        val f = part.split(",").map { it.trim() }
        val k = f.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..COUNT } ?: return@mapNotNull null
        Probe(k, f.getOrNull(1) != "0", f.getOrNull(2)?.toDoubleOrNull() ?: -1.0, f.getOrNull(3)?.toDoubleOrNull() ?: DEFAULT_HEIGHT_M)
    }.associateBy { it.k }

    fun encode(ps: Collection<Probe>): String = ps.sortedBy { it.k }.joinToString(";") {
        "${it.k},${if (it.on) 1 else 0},${String.format(java.util.Locale.US, "%.1f", it.lengthFt)},${String.format(java.util.Locale.US, "%.2f", it.heightM)}"
    }

    /** every probe, the farm's settings over the defaults; [reading] = the probes with a value */
    fun resolve(setup: String, houseFt: Double, reading: Set<Int>): List<Probe> {
        val set = parse(setup)
        return (1..COUNT).map { k ->
            val dflt = Probe(k, k in reading, houseFt * (k - 0.5) / COUNT, DEFAULT_HEIGHT_M)
            set[k]?.let { p -> p.copy(lengthFt = if (p.lengthFt < 0) dflt.lengthFt else p.lengthFt.coerceIn(0.0, houseFt)) } ?: dflt
        }
    }

    /** a reading's probes: "28.1;27.9;;…" → {1: 28.1, 2: 27.9} */
    fun values(temps: String): Map<Int, Double> = temps.split(";").mapIndexedNotNull { i, t ->
        t.trim().replace(',', '.').toDoubleOrNull()?.let { (i + 1) to it }
    }.toMap()

    /**
     * the temperature at ([xFt], [yM]) from the probes' readings ([pts]: x ft, y m, °C). Height counts as much as
     * [heightWeight] ft a metre (the air layers by height much faster than along the house).
     */
    fun idw(pts: List<Triple<Double, Double, Double>>, xFt: Double, yM: Double, heightWeight: Double = 30.0): Double? {
        if (pts.isEmpty()) return null
        var num = 0.0; var den = 0.0
        for ((px, py, v) in pts) {
            val dx = xFt - px; val dy = (yM - py) * heightWeight
            val d2 = dx * dx + dy * dy
            if (d2 < 1e-6) return v
            val w = 1.0 / d2
            num += w * v; den += w
        }
        return num / den
    }
}

/**
 * v88: the house's sensors as the farm lists them in the batch settings — temperature (T1…T8, the controller's columns
 * T1…T8) and humidity (H1… ; H1 is the controller's Humidity column, the rest have no column yet) — each on or off, its
 * length along the house (ft from the front) and its height (m); always at mid-width. Kept in the farm's sensorSetup:
 * "T1,1,65,1.20;H1,1,150,1.00"; the v86 form "1,1,65,1.20" reads as temperature.
 */
object Sensors {
    /** v142: [alarm] rings for this sensor; [cold] / [hot] °C off the controller's setting, [hum] % (null: as the house's) */
    data class Sensor(val kind: Char, val n: Int, val on: Boolean, val lengthFt: Double, val heightM: Double,
                      val alarm: Boolean = true, val cold: Double? = null, val hot: Double? = null, val hum: Double? = null) {
        val name: String get() = "$kind$n"
    }
    const val MAX = 8

    fun parse(s: String): List<Sensor> = s.split(";").mapNotNull { part ->
        val f = part.split(",").map { it.trim() }
        val head = f.getOrNull(0)?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        val kind = head.firstOrNull()?.uppercaseChar()?.takeIf { it == 'T' || it == 'H' } ?: 'T'
        val n = (if (head.first().isLetter()) head.drop(1) else head).toIntOrNull()?.takeIf { it in 1..MAX } ?: return@mapNotNull null
        Sensor(kind, n, f.getOrNull(1) != "0", f.getOrNull(2)?.toDoubleOrNull() ?: 0.0, f.getOrNull(3)?.toDoubleOrNull() ?: Probes.DEFAULT_HEIGHT_M,
            f.getOrNull(4) != "0", f.getOrNull(5)?.toDoubleOrNull(), f.getOrNull(6)?.toDoubleOrNull(), f.getOrNull(7)?.toDoubleOrNull())
    }.distinctBy { it.name }.sortedWith(compareBy({ if (it.kind == 'T') 0 else 1 }, { it.n }))

    private fun o(x: Double?) = x?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: ""
    /** [waitMin]: v142, how long an alarm's value must last before it rings (kept in the same text, "wait,10") */
    fun encode(ss: List<Sensor>, waitMin: Int = 0): String = (ss.map {
        "${it.name},${if (it.on) 1 else 0},${String.format(java.util.Locale.US, "%.1f", it.lengthFt)},${String.format(java.util.Locale.US, "%.3f", it.heightM)}" +
            (if (!it.alarm || it.cold != null || it.hot != null || it.hum != null) ",${if (it.alarm) 1 else 0},${o(it.cold)},${o(it.hot)},${o(it.hum)}" else "")
    } + listOfNotNull(if (waitMin > 0) "wait,$waitMin" else null)).joinToString(";")
    /** v142: the minutes an alarm waits (0: rings at the first reading) */
    fun waitOf(s: String): Int = s.split(";").firstOrNull { it.trim().startsWith("wait,") }?.substringAfter(",")?.trim()?.toIntOrNull()?.coerceIn(0, WAIT_MAX) ?: 0
    const val WAIT_MAX = 60
    /** the temperature sensors that ring, and H1 when it has its own limit (else the house's humidity alarm is it) */
    fun alarmed(s: String): List<Sensor> = parse(s).filter { it.on && it.alarm && (it.kind == 'T' || it.hum != null) }

    /**
     * [count] sensors of [kind]: more adds the lowest numbers not listed (spread along the house at the default height);
     * fewer drops the ones switched off first, then the highest numbers.
     */
    fun resize(ss: List<Sensor>, kind: Char, count: Int, houseFt: Double): List<Sensor> {
        val others = ss.filter { it.kind != kind }
        val mine = ss.filter { it.kind == kind }.toMutableList()
        val c = count.coerceIn(0, MAX)
        while (mine.size > c) mine.remove(mine.filter { !it.on }.maxByOrNull { it.n } ?: mine.maxBy { it.n })
        var n = 1
        while (mine.size < c) {
            while (mine.any { it.n == n }) n++
            mine += Sensor(kind, n, true, Math.round(houseFt * (n - 0.5) / MAX).toDouble(), Probes.DEFAULT_HEIGHT_M)
        }
        return parse(encode(others + mine))
    }

    /** the temperature sensors as heat-map probes: the listed ones; with none listed, every probe that reads (v86 defaults) */
    fun probes(setup: String, houseFt: Double, reading: Set<Int>): List<Probes.Probe> {
        val t = parse(setup).filter { it.kind == 'T' }
        return if (t.isEmpty()) Probes.resolve("", houseFt, reading).filter { it.on }
        else {
            val listed = t.map { Probes.Probe(it.n, it.on, it.lengthFt.coerceIn(0.0, houseFt), it.heightM) }
            // v107: one listed is silent while another that is not listed reads (T2 listed, the wire is on T3): that one is shown too
            val silent = listed.any { it.on && it.k !in reading }
            listed + if (silent) Probes.resolve("", houseFt, reading).filter { it.on && listed.none { l -> l.k == it.k } } else emptyList()
        }
    }

    /** v107: the humidity sensor the controller reads (H1): as listed; not listed but reading: mid-house, [Probes.DEFAULT_HEIGHT_M]; null: switched off or none */
    fun humidity(setup: String, houseFt: Double, reads: Boolean): Sensor? {
        val h = parse(setup).firstOrNull { it.kind == 'H' && it.n == 1 }
        return if (h != null) h.takeIf { it.on }?.copy(lengthFt = h.lengthFt.coerceIn(0.0, houseFt)) else if (reads) Sensor('H', 1, true, houseFt / 2, Probes.DEFAULT_HEIGHT_M) else null
    }
    /** v107: where the sensor hangs was set by the farm */
    fun placed(setup: String, name: String): Boolean = parse(setup).any { it.name == name }
}

/**
 * v86: the farm's goals by day — weight (g) and cFCR — as points the farm sets; between them a straight line, before the
 * first and after the last the nearest. With no goal set the weight goal is the company curve × the growth trim.
 */
object Goals {
    data class Point(val day: Int, val weightG: Double?, val cfcr: Double?)

    fun parse(s: String): List<Point> = s.split(";").mapNotNull { part ->
        val f = part.split(",").map { it.trim() }
        val d = f.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        Point(d, f.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0 }, f.getOrNull(2)?.toDoubleOrNull()?.takeIf { it > 0 })
    }.sortedBy { it.day }

    fun encode(ps: List<Point>): String = ps.sortedBy { it.day }.joinToString(";") { p ->
        "${p.day},${p.weightG?.let { String.format(java.util.Locale.US, "%.0f", it) } ?: ""},${p.cfcr?.let { String.format(java.util.Locale.US, "%.3f", it) } ?: ""}"
    }

    private fun at(ps: List<Pair<Int, Double>>, day: Int): Double? {
        if (ps.isEmpty()) return null
        if (day <= ps.first().first) return ps.first().second
        if (day >= ps.last().first) return ps.last().second
        val i = ps.indexOfLast { it.first <= day }
        val (d0, v0) = ps[i]; val (d1, v1) = ps[i + 1]
        return v0 + (v1 - v0) * (day - d0) / (d1 - d0).toDouble()
    }

    fun weightAt(ps: List<Point>, day: Int): Double? = at(ps.mapNotNull { p -> p.weightG?.let { p.day to it } }, day)
    fun cfcrAt(ps: List<Point>, day: Int): Double? = at(ps.mapNotNull { p -> p.cfcr?.let { p.day to it } }, day)
}
