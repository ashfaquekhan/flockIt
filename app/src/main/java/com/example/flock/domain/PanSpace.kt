package com.example.flock.domain

/**
 * v95: how many birds may share a feed pan (33 cm across). Cobb 2021: 45–65 birds a pan; Ross: 45–80, fewer for bigger birds.
 * v113: Ross's 80 for birds to 1 kg (76 and the [OVER] 5 %), Cobb's 65 from 2 kg, 45 from 3.5 kg. Before, 65 for small birds too: 1 on · 1 off
 * (71 a pan), the series the farm's 10 bags fill, was refused for one they do not.
 */
object PanSpace {
    const val DIAMETER_CM = 33.0
    const val MOST_SMALL = 76.0
    const val MOST = 65.0
    const val MOST_HEAVY = 45.0
    /** a share this far over the limit is still taken (the series of open pans go in steps) */
    const val OVER = 0.05
    /** the least a hand pour gives a pan or tray, kg: its bottom covered about ½ cm deep (855 cm² × 0.54 cm × 0.65 g/cm³). Not published. */
    const val LEAST_KG = 0.30

    fun maxBirds(weightG: Double): Double = when {
        weightG <= 1000 -> MOST_SMALL
        weightG <= 2000 -> MOST_SMALL - (MOST_SMALL - MOST) * (weightG - 1000) / 1000
        weightG >= 3500 -> MOST_HEAVY
        else -> MOST - (MOST - MOST_HEAVY) * (weightG - 2000) / 1500
    }
    fun crowded(birdsPerPan: Double, weightG: Double): Boolean = birdsPerPan > maxBirds(weightG) * (1 + OVER)
}
