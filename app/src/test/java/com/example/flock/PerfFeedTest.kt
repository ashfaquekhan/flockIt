package com.example.flock

import com.example.flock.data.*
import com.example.flock.domain.HouseDay
import com.example.flock.ui.screens.*
import org.junit.Test

/** Timing probe (prints only): what a drag of the bags or the split costs. */
class PerfFeedTest {
    private fun ms(t0: Long) = (System.nanoTime() - t0) / 1e6
    @Test fun dragCost() {
        val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
            feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 3.5, feedBagKg = 60.0,
            drinkerLines = 5, manualFeeders = 150, timeZone = "Asia/Kolkata")
        val nov = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
        val day = 19
        val rows = (0..50).map { d -> DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = java.time.LocalDate.parse("2026-11-30").plusDays(d.toLong()).toString(),
            mortality = if (d in 1..day) 15 else 0, feedBagsUsed = if (d in 1..day) 2.0 + d * 1.35 else 0.0, feedUsedType = "B1",
            w1 = if (d in 1..day) com.example.flock.engine.PhysiologicalEngine.bwFromDay(d.toDouble(), "Ross308") * 50 * 0.95 else null, n1 = if (d in 1..day) 50 else null,
            feedLoadedAt = if (d in 12 until day) "05:30" else "", feedings = if (d in 12 until day) "05:30=${(d * 0.5)};16:00=${d * 0.8}" else "", pansEmptyAt = if (d in 12 until day) "11:30;16:00>03:30" else "") }
        val r = FlockCalc.compute(nov, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        val house = (0..23).map { h -> HouseDay.Hour(h, 26.0 + 3 * kotlin.math.sin((h - 9) / 24.0 * 6.28), 55.0, 22.0, h < 10, 26.5, 26.0 + 3 * kotlin.math.sin((h - 9) / 24.0 * 6.28), 55.0, 26.5) }
        fun full(c: FeedChoice) = OutputData(nov, farm, r.first { it.dayNumber == day }, r, emptyList(), null, emptyList(), true, false, c, houseDay = house)
        val parts = linkedMapOf<String, Double>()
        fun <T> t(k: String, f: () -> T): T { val t0 = System.nanoTime(); val x = f(); parts[k] = (parts[k] ?: 0.0) + ms(t0); return x }
        val N = 30
        repeat(2) { round -> parts.clear()
            for (i in 0 until N) {
                val d = t("construct") { full(FeedChoice(bags = 26.0 + (i % 8) / 2.0, bagsDay = day, split = listOf(0.4, 0.6), splitDay = day)) }
                t("warm") { d.warm() }
                t("withChoice + warmFeed") { d.withChoice(d.feedChoice.copy(split = listOf(0.45, 0.55))).warmFeed() }
                t("withChoice + warm") { d.withChoice(d.feedChoice.copy(split = listOf(0.45, 0.55))).warm() }
                t("daySchedule") { d.daySchedule(2) }
                t("daySchedule again x10") { repeat(10) { d.daySchedule(2) } }
                val f = d.daySchedule(2).feeds
                t("sharesFor x10") { repeat(10) { d.sharesFor(2) } }
                t("suggested") { d.suggestedShares(2) }
                t("idealDay") { d.idealDay(f) }
                t("emptyHours") { d.emptyHours(f) }
                t("tomorrowFirst") { d.tomorrowFirst(2, f, 1.0) }
                t("heatHours+ladder") { d.heatHours; d.ladder }
                t("bagMarks") { bagMarksOf(d) }
                t("isoFarm") { isoFarmOf(d, d.feedPattern, 0.0, 299.0, false, 12) }
                t("houseMap") { houseMapOf(d, 12) }
                t("needs") { d.needsAt(12.0, d.plannedFeedings) }
                t("before") { d.beforeEntry }
                if (i == 0) println("PERF speed=${d.eatSpeed} noFeed=${d.noFeed} split=${f.indices.map { d.bagsOf(it, 2) }}")
            } }
        parts.forEach { (k, v) -> println(String.format("PERF %-24s %7.2f ms", k, v / N)) }
    }
}
