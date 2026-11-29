package com.example.flock

import com.example.flock.ui.screens.OutputData
import org.junit.Test

/** Timing probe (prints only): what changing day and moving the time slider cost. */
class PerfProbeTest {
    private fun ms(t0: Long) = (System.nanoTime() - t0) / 1e6
    @Test fun whereTheTimeGoes() {
        val r = KgfFlock.computed(44)
        // warm up the JIT a little, like a phone that has run for a while
        repeat(3) { OutputData(KgfFlock.flock, KgfFlock.farm, r.last(), r, KgfFlock.feedTypes, null, emptyList(), false, false).own }
        val parts = linkedMapOf<String, Double>()
        fun add(k: String, v: Double) { parts[k] = (parts[k] ?: 0.0) + v }
        val days = (10..44)
        for (day in days) {
            val e = r.first { it.dayNumber == day }
            var t = System.nanoTime()
            val d = OutputData(KgfFlock.flock, KgfFlock.farm, e, r, KgfFlock.feedTypes, null, emptyList(), false, true); add("construct", ms(t))
            t = System.nanoTime(); d.massByDay; add("massByDay", ms(t))
            t = System.nanoTime(); d.proj; add("proj", ms(t))
            t = System.nanoTime(); d.own; d.ownBefore; add("own curves", ms(t))
            t = System.nanoTime(); d.env; add("env", ms(t))
            t = System.nanoTime(); d.kpis; d.suggest; d.weightAccuracy; d.feedAccuracy; d.fcrAccuracy; d.mortAccuracy; add("kpis+accuracy", ms(t))
            t = System.nanoTime()
            val z = java.time.ZoneId.of(KgfFlock.farm.timeZone)
            val date = java.time.LocalDate.parse(e.date)
            for (m in 0 until 24 * 60 step 30) d.nowView(date.atTime(m / 60, m % 60).atZone(z))
            add("nowView x48", ms(t))
            t = System.nanoTime(); for (h in 0 until 24) com.example.flock.ui.screens.houseMapOf(d, h); add("houseMap x24", ms(t))
            t = System.nanoTime(); for (h in 0 until 24) d.needsAt(h.toDouble(), d.plannedFeedings); add("needsAt x24", ms(t))
        }
        parts.forEach { (k, v) -> println(String.format("PERF %-16s %8.1f ms total  %6.2f ms per day", k, v, v / days.count())) }
    }
}
