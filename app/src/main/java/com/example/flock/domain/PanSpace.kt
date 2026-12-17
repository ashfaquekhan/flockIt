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

    /**
     * v127: turns at the pan. Birds eating at one 33 cm pan at once: at most 13 seen on a 14-place feeder (Li et al. 2021, Poultry Sci.),
     * 14 to 2 kg, falling to 11 at 3.5 kg (wider birds; the fall is the plan's). A meal takes 8.4 min at the feeder (11.8 meals a day,
     * Alves et al. 2024); birds eat about 2.3 g a minute (139 g/h). [EASE]: the share of places in use the whole time feed is in (plan's).
     */
    const val MEAL_MIN = 8.4
    const val EAT_G_MIN = 2.3
    const val EAT_MIN_LEAST = 70.0
    const val EASE = 0.6
    fun seats(weightG: Double): Double = when { weightG <= 2000 -> 14.0; weightG >= 3500 -> 11.0; else -> 14.0 - 3.0 * (weightG - 2000) / 1500 }
    /** minutes after a pour until every bird of a pan has had one meal */
    fun firstTurnMin(birdsPerPan: Double, weightG: Double): Double = birdsPerPan / seats(weightG) * MEAL_MIN
    /** hours a day feed must stand in the pans for every bird to eat its day's feed ([intakeG] a bird) */
    fun feedHoursNeeded(birdsPerPan: Double, weightG: Double, intakeG: Double): Double =
        birdsPerPan * kotlin.math.max(EAT_MIN_LEAST, intakeG / EAT_G_MIN) / (seats(weightG) * EASE) / 60
}
