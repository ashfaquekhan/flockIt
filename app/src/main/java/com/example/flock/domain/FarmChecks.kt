package com.example.flock.domain

/**
 * v86: the farm's checks — each one says WHEN it is looked at (after the day's entry, at the midday check, or due by the
 * birds' age), how important it is, and what to do with its number. Only what is due and important is shown or sent.
 * The rules by age are farm practice, not published tables: marked [unconfirmed] (⚠).
 */
object FarmChecks {
    enum class When { AFTER_ENTRY, MIDDAY, AGE }

    data class Check(
        val id: String, val name: String, val whenDue: When, val level: Int,
        /** what to do, short ("raise to 6 in", "flush every line") */
        val act: String,
        val value: Double? = null, val unit: String = "", val dec: Int = 1,
        val ref: Double? = null, val refName: String = "",
        val icon: String = "CHECK",
        val unconfirmed: Boolean = false
    )

    /** What the checks by age need for one day (yesterday's values to see a step). */
    data class Day(
        val day: Int,
        /** nipple line height to the birds (in) and the water column (in), today and yesterday */
        val nippleIn: Double, val nippleInY: Double,
        val pressureIn: Double, val pressureInY: Double,
        /** the birds' breast height (cm) today and yesterday, and the farm's pan lip (cm) */
        val breastCm: Double, val breastCmY: Double, val panLipCm: Double,
        /** the floor the birds have (ft of house) and the floor they need today */
        val floorFt: Double, val idealFloorFt: Double, val houseFt: Double,
        /** the litter's moisture now (%) and its limit; null: not known */
        val litterMoistPct: Double? = null, val litterMoistMax: Double = 35.0
    )

    /** a value passed a whole [step] since yesterday */
    private fun stepped(today: Double, yday: Double, step: Double) = kotlin.math.floor(today / step) > kotlin.math.floor(yday / step)

    /** The checks due by the birds' age on [d]. */
    fun byAge(d: Day): List<Check> = buildList {
        if (d.day >= 1 && stepped(d.nippleIn, d.nippleInY, 1.0))
            add(Check("nipple_height", "Nipple line height", When.AGE, 2, "raise to " + f1(d.nippleIn) + " in", d.nippleIn, "in", 1,
                d.nippleInY, "yesterday", "NIPPLE"))
        if (d.day >= 1 && stepped(d.pressureIn, d.pressureInY, 1.0))
            add(Check("nipple_pressure", "Nipple line pressure", When.AGE, 2, "water column " + f1(d.pressureIn) + " in", d.pressureIn, "in", 1,
                d.pressureInY, "yesterday", "PRESSURE"))
        // pans: the lip at the birds' breast once they are past it, raised every inch (v89: inches, not cm)
        if (d.breastCm > d.panLipCm && stepped(d.breastCm * 0.393701, d.breastCmY * 0.393701, 1.0))
            add(Check("feeder_height", "Feeder line height", When.AGE, 2, "pan lip to " + f1(d.breastCm * 0.393701) + " in", d.breastCm * 0.393701, "in", 1,
                d.panLipCm * 0.393701, "pan lip", "PANS", unconfirmed = true))
        // the floor: the birds need more than they have (5 ft or more), and the house is not all theirs yet
        if (d.floorFt < d.houseFt - 0.5 && d.idealFloorFt - d.floorFt >= 5.0)
            add(Check("brooding_length", "Brooding length", When.AGE, 2, "open to " + kotlin.math.ceil(d.idealFloorFt).toInt() + " ft",
                d.idealFloorFt, "ft", 0, d.floorFt, "now", "BARRICADE"))
        // flush the nipple lines: every day in the first week, then every third day
        if (d.day in 1..7 || (d.day > 7 && d.day % 3 == 0))
            add(Check("nipple_flush", "Nipple line cleaning", When.AGE, 2, "flush every line", icon = "WATER", unconfirmed = true))
        // rake: every third day from day 8, every day when the litter is wet
        val wet = d.litterMoistPct?.let { it > d.litterMoistMax } == true
        if (d.day >= 8 && (wet || d.day % 3 == 2))
            add(Check("raking", "Raking", When.AGE, if (wet) 3 else 2, if (wet) "wet litter · rake and dry" else "rake the litter",
                d.litterMoistPct, "%", 0, if (wet) d.litterMoistMax else null, "max", "LITTER", unconfirmed = true))
    }

    private fun f1(x: Double) = String.format(java.util.Locale.US, "%.1f", x)

    /** The checks due at [w] from all the farm's checks; the important ones (level ≥ 2), most important first. */
    fun due(all: List<Check>, w: When): List<Check> = all.filter { it.whenDue == w && it.level >= 2 }.sortedByDescending { it.level }

    /** The key a check is marked done under, for a flock's day. */
    fun doneKey(flockId: String, day: Int, id: String) = "$flockId|$day|$id"
}
