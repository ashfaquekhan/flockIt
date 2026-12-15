package com.example.flock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.flock.data.*
import com.example.flock.domain.FeedDecision
import com.example.flock.domain.FeedSplit
import com.example.flock.domain.HouseDay
import com.example.flock.sync.SheetSchema
import com.example.flock.ui.screens.FeedChoice
import com.example.flock.ui.screens.OutputData
import com.example.ui.theme.MyApplicationTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** v116: the day's feedings follow what was loaded; the pans are set for each feeding's own bags. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class V116Test {
    @get:Rule val rule = createComposeRule()
    private val farm = FarmEntity(spreadsheetId = "S", lengthFt = 320.0, widthFt = 40.0, usableLengthFt = 299.0, usableWidthFt = 39.0,
        feederLines = 4, feederLineBags = 4, densityCapDefault = 38.97, pansPerFeederLine = 112, sensorPansPerLine = 2, panSpacingFt = 2.5, lineFillBags = 4.0, feederMoveMin = 19.0, feedBagKg = 60.0,
        drinkerLines = 5, manualFeeders = 150)
    private val flock = FlockEntity(spreadsheetId = "S", flockId = "F", name = "Nov", breed = "Ross308", startDate = "2026-11-30", birdsPlaced = 16016, receptionMort = 16)
    private val dead = listOf(0, 7, 17, 14, 16, 7, 11, 22, 23, 22, 23, 15, 11, 5, 10, 14)
    private val bags = listOf(0.0, 6.0, 2.5, 3.5, 6.0, 7.0, 8.0, 10.0, 12.0, 13.0, 14.0, 14.0, 14.0, 16.0, 21.0, 23.0)
    private val g = listOf(null, 53.75, 67.25, 77.75, 109.0, 131.5, 158.17, 185.3, 228.33, 262.38, 319.0, 362.75, 398.92, 467.4, 502.17, 684.08)
    private val zone = java.time.ZoneId.of("Asia/Kolkata"); private val d0 = java.time.LocalDate.parse("2026-11-30")
    private val house = HouseDay.of(javaClass.getResource("/house_hours_dec.csv")!!.readText().trim().lines().drop(1).map { l -> val p = l.split(",")
        HouseDay.Reading(java.time.LocalDate.parse(p[0]).atTime(p[1].toInt(), 30).atZone(zone).toEpochSecond(), p[2].toDouble(), p[3].toDouble(), null, p[4].toDouble()) }, d0.plusDays(13), zone)!!

    /** day [n]: loaded, empty, feedings by day */
    private fun at(n: Int, fed: Map<Int, Triple<String, String, String>> = emptyMap(), c: FeedChoice = FeedChoice(), h: List<HouseDay.Hour>? = house): OutputData {
        val rows = (0..n).map { d -> val f = fed[d]; DailyDataEntity(spreadsheetId = "S", flockId = "F", dayNumber = d, date = d0.plusDays(d.toLong()).toString(),
            mortality = dead.getOrElse(d) { 4 }, feedBagsUsed = bags.getOrElse(d) { 0.0 }, feedUsedType = "B1",
            w1 = g.getOrNull(d)?.let { it * 50 }, n1 = g.getOrNull(d)?.let { 50 }, feedLoadedAt = f?.first ?: "", pansEmptyAt = f?.second ?: "", feedings = f?.third ?: "",
            updatedAt = d0.plusDays(d + 2L).atStartOfDay(zone).toInstant().toEpochMilli()) }
        val r = FlockCalc.compute(flock, farm, ConfigEntity(spreadsheetId = "S"), rows, mapOf("B1" to 60.0))
        return OutputData(flock, farm, r.last(), r, emptyList(), null, emptyList(), true, false, c, houseDay = h)
    }
    private val fedReal = mapOf(12 to Triple("08:30", "15:50", "08:30=8"), 13 to Triple("05:50", "15:10;18:00>05:30", "05:50=10;18:00=11"),
        14 to Triple("06:10", "13:00;16:00>23:00;23:30>06:00", "06:10=8;16:00=8;23:30=7"))
    private fun today(s: String?, c: FeedChoice = FeedChoice(hand = false, times = 2)) = at(15, if (s == null) fedReal else fedReal + (15 to Triple("07:00", "", s)), c)

    @Test fun probe() {
        for ((name, d) in listOf("none" to today(null), "8@7" to today("07:00=8"), "8@7 22.5" to today("07:00=8", FeedChoice(hand = false, times = 2, bags = 22.5, bagsDay = 15)))) {
            println("PROBE $name need %.2f day %.2f bw %.0f poured ${d.poured} feedings ${d.feedings} ".format(d.needBags, d.dayBags, d.bw) +
                d.feedOptions.map { o -> "${o.feedings}x${if (o.manual) "h" else "a"} pl %.2f ${o.pattern.label} ${o.pattern.openPerLine} ${o.safe}".format(o.bagsPerLine) } +
                " planned " + d.plannedFeedings.map { "%.1fkg@%.2f".format(it.kg, it.at) } + " rest %.2f ".format(d.restBags) +
                d.restOptions.map { r -> "${r.feedings}x %.2f ${r.pattern?.label} ${r.pattern?.openPerLine} %.0f ${r.hours} gap ${r.gapOver}".format(r.each, r.pattern?.birdsPerPan ?: 0.0) } +
                " least ${d.leastFeedingBags} pans " + listOf(8.0, 9.4, 11.25, 13.0, 14.5, 17.4, 22.5).map { b -> "$b:${d.panFor(b)?.label}" })
        }
    }

    @Config(qualifiers = "w360dp-h2600dp-xhdpi") @Test fun theCard() {
        val d = today("07:00=8"); rule.mainClock.autoAdvance = false
        rule.setContent { MyApplicationTheme { Column(Modifier.fillMaxSize().background(Color.Black).padding(14.dp)) {
            com.example.flock.ui.screens.FeedSection(d, d.pickedOption, {}, d.needsAt(9.0, d.plannedFeedings), nowH = 9.0, onFeedCheck = { _, _, _ -> }, onLaterFeeding = { _, _, _ -> }, onBags = {}, onTimes = {}, onFeedEmpty = { _, _, _ -> }) } } }
        rule.mainClock.advanceTimeBy(1500); rule.onNodeWithTag("feed_rest", useUnmergedTree = true).assertExists(); rule.onRoot().captureRoboImage("src/test/screenshots/v116_rest.png")
    }
}
