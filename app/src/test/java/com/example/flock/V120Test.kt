package com.example.flock

import com.example.flock.domain.AirLoad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v120: CO₂, ammonia and water from the flock (CIGR 2002, Wheeler et al.), checked against the published tables. */
class V120Test {
    @Test fun heatCo2AndWaterAsCigr() {
        // Ross 308 day 35, 2.296 kg at 20 °C: 19.81 W, 3.66 L/h CO₂, 14.0 g water an hour
        assertEquals(19.81, AirLoad.heatW(2.296, 20.0), 0.02)
        assertEquals(14.0, AirLoad.moistureGh(2.296, 20.0), 0.1)
        // hotter house, less heat (CIGR 2 % a °C): 15.85 W at 30 °C; more of it as water
        assertEquals(15.85, AirLoad.heatW(2.296, 30.0), 0.02)
        assertEquals(15.1, AirLoad.moistureGh(2.296, 30.0), 0.15)
        // 15,500 birds at Aviagen's minimum air (0.95 cfm a bird): about 2,700 ppm, as the report's check
        val ppm = AirLoad.co2Ppm(15500.0, 2.296, 20.0, 0.95 * 15500)!!
        assertEquals(2690.0, ppm, 40.0)
        assertNull(AirLoad.co2Ppm(15500.0, 2.296, 20.0, 0.0))
        assertEquals(217.0, AirLoad.moistureLh(15500.0, 2.296, 20.0), 2.0)
    }

    @Test fun ammoniaAsWheeler() {
        assertEquals(0.0, AirLoad.nh3FreshG(6), 0.0)
        assertEquals(0.25, AirLoad.nh3FreshG(21), 0.005)
        assertEquals(0.63, AirLoad.nh3FreshG(35), 0.005)
        assertEquals(0.89, AirLoad.nh3FreshG(42), 0.005)
        assertEquals(0.08, AirLoad.nh3ReusedG(0), 0.005)
        assertEquals(1.17, AirLoad.nh3ReusedG(35), 0.005)
        // day 35 at the minimum air: about 23 ppm on new bedding, 43 on reused; ten times the air, a tenth
        val fresh = AirLoad.nh3Ppm(1000.0, AirLoad.nh3FreshG(35), 950.0)!!
        assertEquals(23.0, fresh, 1.0)
        assertEquals(43.0, AirLoad.nh3Ppm(1000.0, AirLoad.nh3ReusedG(35), 950.0)!!, 1.5)
        assertEquals(fresh / 10, AirLoad.nh3Ppm(1000.0, AirLoad.nh3FreshG(35), 9500.0)!!, 1e-9)
    }
}
