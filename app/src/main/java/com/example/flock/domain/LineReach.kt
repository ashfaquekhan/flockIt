package com.example.flock.domain

/**
 * v112: how much of a pour is left to fill the pans on the way to the sensor. The pans fill one after the other from the hopper, so what
 * goes missing is missing at the far end, where the sensor is. Before, a pour was taken to fill its pans to the last gram (and 3 % more):
 * the farm's 10 bags on day 13 stopped short with 3 on · 1 off, which needs 8.9 bags for the pans alone.
 *  1. The birds eat while the line runs. It fills in [moveMin] minutes; birds that waited at empty pans eat [HUNGRY] times the day's even
 *     rate. A bigger pour runs longer, so it is a share of the pour.
 *  2. [SPARE]: pans set or filled a little fuller, lines that do not share the pour evenly, a tube run part empty.
 */
object LineReach {
    /** chosen, not measured: grown birds eat about twice to three times the even rate in the first hour after a gap */
    const val HUNGRY = 2.5
    /** chosen so that the farm's 10 bags fall short of 3 on · 1 off; to be measured on the farm */
    const val SPARE = 0.15

    /** the share of a pour the birds eat before it reaches the sensor: [needBags] a day over [lines], [lineBags] fill a line in [moveMin] */
    fun eatenShare(needBags: Double, lines: Int, lineBags: Double, moveMin: Double): Double =
        if (needBags <= 0 || lines <= 0 || lineBags <= 0 || moveMin <= 0) 0.0
        else (needBags / 24 / lines * HUNGRY * (moveMin / 60) / lineBags).coerceIn(0.0, 0.4)

    /** the share of a pour that fills pans */
    fun share(needBags: Double, lines: Int, lineBags: Double, moveMin: Double): Double =
        (1 - eatenShare(needBags, lines, lineBags, moveMin)) * (1 - SPARE)
}
