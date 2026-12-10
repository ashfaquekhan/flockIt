package com.example.flock

import com.example.flock.domain.FarmChecks
import com.example.flock.ui.U
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v89: the farm's units on screen — ft, ft², ft/min, cfm, inches; no metres. */
class V89Test {
    @Test fun conversions() {
        assertEquals(6.56, U.ft(2.0), 0.01)                 // the 2 m walk limit is 6.6 ft
        assertEquals(3.62, U.kgFt2(38.97), 0.01)            // the farm's density cap
        assertEquals(1.97, U.inch(5.0), 0.01)               // 5 cm of bedding
        assertEquals(14714.0, 25000 * U.CFM_PER_M3H, 1.0)   // a controller air reading
        assertEquals(722.0, 3.67 * U.FPM_PER_MS, 1.0)       // inlet air speed
    }

    @Test fun feederHeightInInches() {
        fun day(br: Double, brY: Double) = FarmChecks.Day(12, 3.0, 3.0, 5.0, 5.0, br, brY, 6.0, 150.0, 150.0, 299.0, 25.0, 30.0)
        val c = FarmChecks.byAge(day(8.0, 7.4)).first { it.id == "feeder_height" }   // 3.15 in past the 2.9 in step
        assertEquals("in", c.unit)
        assertTrue(c.act.endsWith(" in"))
        assertTrue(FarmChecks.byAge(day(7.9, 7.7)).none { it.id == "feeder_height" })
    }
}
