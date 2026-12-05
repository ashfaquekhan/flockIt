package com.example.flock.domain

/**
 * v82: a pan series — [on] pans open in every [on] + [off], the shut ones spread through the repeat (3 of 5 is
 * on · off · on · off · on, never two shut together), so the walk to an open pan is the shortest the share allows.
 * Before v82 the shut pans sat together (3 on · 2 off: two shut in a row) and only nine series were tried.
 */
object PanSeries {
    /** pan [k] of the floor (counted from its first pan) is open */
    fun isOn(k: Int, on: Int, off: Int): Boolean {
        if (off <= 0) return true
        if (on <= 0) return false
        val r = on + off
        return (Math.floorMod(k, r) * on) % r < on
    }

    /** the most pans shut together anywhere along the line */
    fun maxShut(on: Int, off: Int): Int {
        if (off <= 0) return 0
        if (on <= 0) return Int.MAX_VALUE
        var run = 0; var best = 0
        for (k in 0 until 2 * (on + off)) { if (isOn(k, on, off)) run = 0 else { run++; if (run > best) best = run } }
        return best
    }

    /** open pans to the next open pan along the line, in pan gaps */
    fun gapPans(on: Int, off: Int): Int = maxShut(on, off) + 1

    /** pans open among the first [count] */
    fun openOf(count: Int, on: Int, off: Int): Int = (0 until count).count { isOn(it, on, off) }

    /** how the series reads: "All on", "1 on · 2 off", "4 on · 1 off", "3 of 5 on" */
    fun label(on: Int, off: Int): String = when {
        on <= 0 -> "All shut"
        off <= 0 -> "All on"
        on == 1 || off == 1 -> "$on on · $off off"
        else -> "$on of ${on + off} on"
    }

    /** v83: an even series, easy to set along a line: all on, "N on · 1 off" or "1 on · N off" */
    fun isEven(on: Int, off: Int): Boolean = off <= 0 || on == 1 || off == 1

    private tailrec fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

    /** every series of up to 8 pans a repeat (in lowest terms), most open first */
    val ALL: List<Pair<Int, Int>> = (listOf(1 to 0) + (2..8).flatMap { r -> (1 until r).map { on -> on to (r - on) } }
        .filter { (on, off) -> gcd(on, off) == 1 })
        .sortedWith(compareByDescending<Pair<Int, Int>> { it.first.toDouble() / (it.first + it.second) }.thenBy { it.first + it.second })
}
