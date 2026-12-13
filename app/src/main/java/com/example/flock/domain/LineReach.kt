package com.example.flock.domain

/**
 * v112, v113: the pans a pour reaches. The farm's way: "bags to fill 1 line" is for all its pans on from empty, so some of them on take that
 * share of it (with "pans shut" entered: the tube, and that share of the rest). The pans fill one after the other from the hopper; the
 * sensor at the end stops the line.
 *  1. [IN] of the feeding has gone in when the feed gets to the sensor; the rest waits in the hopper and is pulled as the sensor pan empties.
 *  2. The birds eat while the line runs: it fills in [moveMin] minutes, and birds that waited at empty pans eat [HUNGRY] times the day's
 *     even rate. A bigger pour runs longer, so it is a share of the pour.
 */
object LineReach {
    /** the farm's: 90 % of a feeding in when the sensor stops the line */
    const val IN = 0.90
    /** still good when the 90 % can't be kept with enough pans on: the feed gets there with 5 % of it left */
    const val IN_MOST = 0.95
    /** chosen, not measured: birds eat about two to three times the even rate in the first hour after a gap */
    const val HUNGRY = 2.5

    /** the share of a pour the birds eat before it reaches the sensor: [needBags] a day over [lines], [lineBags] fill a line in [moveMin] */
    fun eatenShare(needBags: Double, lines: Int, lineBags: Double, moveMin: Double): Double =
        if (needBags <= 0 || lines <= 0 || lineBags <= 0 || moveMin <= 0) 0.0
        else (needBags / 24 / lines * HUNGRY * (moveMin / 60) / lineBags).coerceIn(0.0, 0.4)

    /** the share of a pour that is in the line and its pans when the sensor stops it */
    fun share(needBags: Double, lines: Int, lineBags: Double, moveMin: Double): Double = IN - eatenShare(needBags, lines, lineBags, moveMin)
}
