package com.example.flock.ui.screens

import com.example.flock.data.firstEmpty
import com.example.flock.data.laterEmpties
import com.example.flock.data.loadedBags
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.lapsShown
import com.example.flock.data.inHouse
import com.example.flock.data.lameLifted
import com.example.flock.data.lameLiftedKg
import com.example.flock.data.savedGroups
import com.example.flock.data.FarmEntity
import com.example.flock.data.FeedTypeEntity
import com.example.flock.data.FlockEntity
import com.example.flock.data.savedGroups
import com.example.flock.engine.CompanyStandard
import com.example.flock.engine.IbController
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.network.HourPoint
import com.example.flock.network.WeatherResult
import com.example.flock.ui.Fmt
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.max

/** Standard spacings: pans every 0.76 m (2.5 ft), nipples every 0.25 m; first pan ~5 ft from the front wall. */
const val PAN_SPACING_FT = 2.5
/** Ross: one feeder tray to 100 chicks (v77) */
const val TRAY_CHICKS = 100.0
const val NIPPLE_SPACING_FT = 0.82
const val LINE_START_FT = 5.0
/** breaths a minute above which birds are panting (heat stress) */
const val PANT_ABOVE_PER_MIN = 60.0
/** The safe walk to feed or water for grown birds (m); the most is 3 m, see [com.example.flock.domain.Travel]. */
const val ALLOWED_TRAVEL_M = 2.0
/** Ross: water drunk ÷ feed eaten at 21 °C (1.6–2.0). */
const val WATER_PER_FEED = 1.8
/** Feed a pan line's tube holds when full, kg a metre (a 45 mm tube round its auger, feed at about 650 kg/m³). */
const val TUBE_KG_PER_M = 0.72

/** The five Output topics, in the order the farm reads them. */
enum class Topic(val emoji: String, val title: String) {
    VENT("🌀", "Ventilation"),
    ENV("🌡️", "Environment"),
    BIRDS("🐔", "Birds"),
    FEED("🥣", "Feed & Water"),
    STOCK("📦", "Stock")
}

/** level 1 = watch, 2 = act now. */
data class TopicAlert(val level: Int, val text: String,
    /** v80: drawn — its sign, short name, the number against a reference (company, cap, critical), and what to do */
    val icon: GIcon? = null, val name: String? = null, val value: Double? = null, val ref: Double? = null,
    val refName: String = "company", val unit: String = "", val dec: Int = 1, val act: String? = null)

/** One outside-temperature case for the ventilation plan (coolest / middle / hottest hour). */
data class VentScenario(
    val label: String, val emoji: String, val hour: Int, val outC: Double, val outRh: Double,
    val state: IbController.HouseState, val level: IbController.Level, val airFpm: Double, val mode: String
)

/** v83: how the farm feeds — by hand or the auto feeder, how many times a day, even pans only (null: the plan's own pick) */
data class FeedChoice(val hand: Boolean? = null, val times: Int? = null, val even: Boolean = false,
    /** v96: the bags the farm gives on day [bagsDay], set on the slider (null: the plan's); no other day is touched */
    val bags: Double? = null, val bagsDay: Int = -1,
    /** v99: the farm's own feeding times (hours of the day), one a feeding; used while as many feedings are picked (null: the plan's) */
    val at: List<Double>? = null,
    /** v102: the day [at] was last set on */
    val atDay: Int = -1,
    /** v118: each feeding's share of the day's bags, set on the split slider for day [splitDay] (null: even) */
    val split: List<Double>? = null, val splitDay: Int = -1)

/**
 * Every number the Output tab shows, worked out once for the selected day, plus the alerts for
 * each topic. Present = logged/measured, Projected = estimated (no sample / not logged),
 * Ideal = Ross 308 breed objective, Commercial = the company's all-branches standard.
 */
class OutputData(
    val flock: FlockEntity?,
    val farm: FarmEntity,
    val e: DailyDataEntity,
    val rows: List<DailyDataEntity>,
    val feedTypes: List<FeedTypeEntity>,
    val weather: WeatherResult?,
    val hourly: List<HourPoint>,
    val isToday: Boolean,
    /** the switch by the farm window: let the weather at the farm's location act on the house and the birds */
    val envOn: Boolean = false,
    /** v83: how the farm feeds, picked on the feed card and kept: by hand or auto, times a day, even pans */
    val feedChoice: FeedChoice = FeedChoice(),
    /** v93: the mean °C the house ran above its target on this day, from the controller's readings (null: none) */
    val houseHeatC: Double? = null,
    /** v98: the house through the day from the controller: measured, then expected (null: too few readings) */
    val houseDay: List<com.example.flock.domain.HouseDay.Hour>? = null,
    /** v106: the farm's earlier batches, for the feed ([com.example.flock.domain.FeedNeed]) */
    val feedPast: List<com.example.flock.domain.FeedNeed.Past> = emptyList(),
    /** v140: the flock's event log, for what happened lately (medicine, a routine changed) */
    val events: List<com.example.flock.data.FlockEventEntity> = emptyList(),
    /** v137: the same day with another [feedChoice] ([withChoice]): what does not rest on the choice is taken from it */
    private val base: OutputData? = null
) {
    /** v137: worked out once for the day, whatever the farm picks for its feed */
    private fun <T> shared(from: (OutputData) -> T, own: () -> T): Lazy<T> = lazy { val b = base; if (b != null) from(b) else own() }
    /** v137: the same, for what counts with the feedings a day picked */
    private fun <T> sharedFed(from: (OutputData) -> T, own: () -> T): Lazy<T> = lazy { val b = base?.takeIf { it.feedChoice.times == feedChoice.times }; if (b != null) from(b) else own() }
    /** v137: this day with the farm's pick [c]: only what the pick changes is worked out again */
    fun withChoice(c: FeedChoice): OutputData = OutputData(flock, farm, e, rows, feedTypes, weather, hourly, isToday, envOn, c, houseHeatC, houseDay, feedPast, events, base ?: this)

    val day = e.dayNumber
    val breed = flock?.breed ?: "Ross308"
    val harvestAge = flock?.harvestAge ?: 42
    /** The chart's row for what is eaten during this flock day: the next one (v104, see [CompanyStandard.duringDay]). */
    val chartDay = CompanyStandard.duringDay(day)
    /** Weight-derived numbers: Present when a sample was entered today, else Projected. */
    val vk = if (e.projected) ValueKind.PREDICTED else ValueKind.PRESENT
    val byDay = rows.associateBy { it.dayNumber }
    val upto = rows.filter { it.dayNumber <= day }
    private fun bagKgOf(f: FarmEntity) = if (f.feedBagKg > 0) f.feedBagKg else 50.0
    private val farmZone: java.time.ZoneId = try { java.time.ZoneId.of(farm.timeZone) } catch (ex: Exception) { java.time.ZoneId.systemDefault() }
    /**
     * The birds that ate during flock day [d] (v61): those in the house at its end, and the birds lifted that day for the
     * part of the day before their truck left (640 birds loaded at 18:00 ate for three quarters of it). Before v61 a
     * lifting day's feed was divided by the birds left alone, which overstated the feed per bird on those days.
     */
    fun eatersOn(d: Int): Double? = byDay[d]?.let { com.example.flock.data.FlockCalc.eaters(it, farmZone) }?.takeIf { it > 0 }
    private val kgMap = feedTypes.associate { it.code to it.bagKg }
    private val sortedRows = rows.sortedBy { it.dayNumber }
    /** A day after today: nothing in it has happened yet. */
    val isFuture: Boolean = try {
        java.time.LocalDate.parse(e.date).isAfter(java.time.LocalDate.now(java.time.ZoneId.of(farm.timeZone)))
    } catch (ex: Exception) { false }
    private val savedGroups = e.savedGroups()
    /** Today's deaths / yesterday's feed have been entered (a past day counts as entered: nothing more will come). */
    val mortEntered = "M" in savedGroups || e.mortality > 0
    val feedEntered = "F" in savedGroups || e.feedBagsUsed > 0 || day == 0
    private val open = isToday || isFuture
    /** Bird counts and mortality: Present once today's deaths are in, else Projected (yesterday's count carried on). */
    val mk = if (mortEntered || !open) ValueKind.PRESENT else ValueKind.PREDICTED
    /** Feed used to date: Present once yesterday's feed is in. */
    val fk = if (feedEntered || !open) ValueKind.PRESENT else ValueKind.PREDICTED
    /** FCR, cFCR and EPEF need today's weight and yesterday's feed: Present only with both. */
    val fcrKind = if (vk == ValueKind.PRESENT && fk == ValueKind.PRESENT) ValueKind.PRESENT else ValueKind.PREDICTED

    // ------------------------------- birds -------------------------------
    val placed = flock?.birdsPlaced ?: 0
    val reception = flock?.receptionMort ?: 0
    /** The birds that can be in the house: the count, never fewer than none (the count itself, signed, is [bookLive]). */
    val live = e.inHouse
    val liveSafe = live.coerceAtLeast(1)
    /** Birds dead today (v74: a bird culled by hand is entered as dead; lame birds stay alive in their pen). */
    val mortToday = e.mortality
    /** Birds that started the flock: placed minus reception / transit deaths (those are not flock mortality). */
    val entryBirds = max(1, placed - reception)
    val mortTD = upto.sumOf { it.mortality }
    /** The birds in the house when this day began: yesterday's count (the day's deaths, culls and liftings come off it). */
    val startLive: Int = byDay[day - 1]?.inHouse ?: (live + mortToday + e.birdsLifted)
    /** Today's deaths as a share of the birds the day began with (v59: not of the birds left after a lifting): unknown (—) until entered. */
    val mortTodayPct: Double? = if ((mortEntered || !open) && startLive > 0) mortToday * 100.0 / startLive else null
    val mortTDPct: Double? = if (placed > 0) mortTD * 100.0 / entryBirds else e.cumMortPct
    val comDailyPct = CompanyStandard.dailyMortPct(CompanyStandard.deathRow(day))
    val comCumPct = CompanyStandard.cumMortPct(CompanyStandard.deathRow(day))
    val comMortBirdsToday = comDailyPct * startLive / 100.0
    /** Industry benchmark mortality (shown as the Ideal). */
    val ceilingPct = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_MAXMORT_BY_AGE, day.toDouble())
    /** v74: lame birds separated so far, lifted as lame, and in their pen now; their share of the birds started with. */
    val lameTD = upto.sumOf { it.lameSeparated }
    val lameLiftedTD = upto.sumOf { it.lameLifted }
    val lameLiftedKgTD = upto.sumOf { it.lameLiftedKg }
    val lameInPen = max(0, lameTD - lameLiftedTD)
    val lamePct: Double = lameTD * 100.0 / entryBirds
    /** v74: deaths as % a day of the birds each day began with, by day (lifting days left out: their count moves) */
    private fun rateOn(r: DailyDataEntity): Double? = byDay[r.dayNumber - 1]?.inHouse?.takeIf { it > 0 && r.birdsLifted == 0 }?.let { r.mortality * 100.0 / it }
    /**
     * v74: crowding — the floor's cap today (season, the day's heat and humidity, the farm's own [learned] cap, the farm
     * setting), the days before the flock reaches it and the birds to lift to stay under it.
     */
    fun crowd(learned: Double?): com.example.flock.domain.Congestion.Outlook? {
        val areaM2 = farm.usableLengthFt * farm.usableWidthFt * 0.09290304
        val today = hourly.filter { it.date == e.date }
        val cap = com.example.flock.domain.Congestion.cap(farm.season, today.maxOfOrNull { it.tempC }, today.maxOfOrNull { it.rhPct }, learned, farm.densityCapDefault)
        val rates = upto.filter { it.dayNumber >= 1 && (it.dayNumber < day || mortEntered) }.mapNotNull { r -> rateOn(r)?.let { r.dayNumber to it } }
        val recent = rates.takeLast(3).map { it.second }.takeIf { it.size == 3 }?.average()
        val usual = rates.filter { it.first in 14..(day - 4) }.map { it.second }.sorted().takeIf { it.size >= 5 }?.let { it[it.size / 2] }
        val week = rates.takeLast(7).map { it.second }.takeIf { it.isNotEmpty() }?.average() ?: comDailyPct
        return com.example.flock.domain.Congestion.outlook(live, bwNow, areaM2, cap, week,
            { w, n -> com.example.flock.data.FlockCalc.grow(w, n.toDouble(), breed) }, recent, usual)
    }
    val liftTD = upto.sumOf { it.birdsLifted }
    /**
     * The birds by the count (v61): received − died on the way − dead − culled − lifted, with its sign. It is never
     * bent to fit: when the trucks took more birds than the count held it goes below zero (19 more lifted: −19), and
     * the entries stay as they were entered. The house's own numbers (feed, floor, air) work on the birds that can be
     * there (never fewer than none).
     */
    fun bookLiveOn(dayN: Int): Int = placed - reception - rows.filter { it.dayNumber <= dayN }.sumOf { it.mortality + it.birdsLifted }
    val bookLive: Int = placed - reception - mortTD - liftTD
    /** The birds by the count when this day began. */
    val startBook: Int = bookLive + mortToday + e.birdsLifted
    val closed: Boolean = flock?.status == "closed"
    private val lastLiftDay: Int? = rows.filter { it.birdsLifted > 0 }.maxOfOrNull { it.dayNumber }
    /** The count does not add up on [dayN]: more lifted than it held, or a closed batch with birds in the count never lifted. */
    fun countOff(dayN: Int): Boolean {
        if (flock == null) return false
        val n = bookLiveOn(dayN)
        return n < 0 || (closed && n > 0 && lastLiftDay != null && dayN >= lastLiftDay)
    }
    /** How far off the count is on this day (−19: 19 more lifted than counted; +5: 5 counted, never lifted); null when it adds up. */
    val countGap: Int? = bookLive.takeIf { countOff(day) }
    val countNote: String? = countGap?.let { if (it < 0) "${Fmt.i(-it)} more lifted than the count held" else "${Fmt.i(it)} in the count, never lifted" }
    val liftKgTD = upto.sumOf { it.weightLifted }

    val bw: Double = e.avgWeight ?: PhysiologicalEngine.bwFromDay(e.weightAge, breed)
    val bwCom: Double? = CompanyStandard.bw(day)
    val bwIdeal = PhysiologicalEngine.bwFromDay(day.toDouble(), breed)
    /** v125: a weighing taken to the hour the feed entered so far was eaten by (the day's first feeding, else 08:00) — the weight every sum uses */
    fun wAt(r: DailyDataEntity): Double? = com.example.flock.data.FlockCalc.weightAtFeed(r, com.example.flock.data.FlockCalc.zoneOf(farm), breed)
    private val prevSample = rows.filter { it.dayNumber < day && it.avgWeight != null }.maxByOrNull { it.dayNumber }
    val gainMeasured: Double? = if (e.avgWeight != null && prevSample?.avgWeight != null)
        (wAt(e)!! - wAt(prevSample)!!) / (day - prevSample.dayNumber) else null
    val gain: Double? = gainMeasured ?: e.gainPerBird.takeIf { it > 0 }
    val gainKind = if (gainMeasured != null) ValueKind.PRESENT else ValueKind.PREDICTED
    val gainCom: Double? = CompanyStandard.gain(day)
    val gainIdeal = bwIdeal - PhysiologicalEngine.bwFromDay(max(0, day - 1).toDouble(), breed)
    /**
     * Yesterday's gain (v56): yesterday's weighing against the weighing before it, a day's worth — entered (green) when
     * yesterday was weighed, whatever has or has not been entered today; else yesterday's projected gain. (v53–v55 showed
     * today's gain under this name, projected until today's weighing.)
     */
    private val yWeighed = byDay[day - 1]?.takeIf { it.avgWeight != null }
    private val yBefore = yWeighed?.let { y -> rows.filter { it.dayNumber < y.dayNumber && it.avgWeight != null }.maxByOrNull { it.dayNumber } }
    val gainYesterday: Double? = if (yWeighed != null && yBefore != null) (wAt(yWeighed)!! - wAt(yBefore)!!) / (yWeighed.dayNumber - yBefore.dayNumber)
        else byDay[day - 1]?.gainPerBird?.takeIf { it > 0 }
    val gainYesterdayKind = if (yWeighed != null && yBefore != null) ValueKind.PRESENT else ValueKind.PREDICTED
    val gainYesterdayCom: Double? = CompanyStandard.gain(max(0, day - 1))
    val gainYesterdayIdeal: Double = PhysiologicalEngine.bwFromDay(max(0, day - 1).toDouble(), breed) - PhysiologicalEngine.bwFromDay(max(0, day - 2).toDouble(), breed)
    /** The gain to expect over today (this morning to tomorrow's), from the curves: the company's and the breed's, and the
     *  flock's — the company's day scaled by how the flock stands against it. */
    val gainTodayCom: Double? = CompanyStandard.gain(day + 1)
    val gainTodayIdeal: Double = PhysiologicalEngine.bwFromDay(day + 1.0, breed) - bwIdeal
    val gainToday: Double? = gainTodayCom?.let { g -> bwCom?.takeIf { it > 0 }?.let { c -> g * (bw / c).coerceIn(0.5, 1.5) } ?: g }
    val fcrCom: Double? = CompanyStandard.fcr(day)
    val fcrIdeal = PhysiologicalEngine.stdFcrFromDay(day.toDouble(), breed)
    val cfcrCom: Double? = CompanyStandard.cfcr(day)
    /** v86: the farm's goals by day ([com.example.flock.domain.Goals]); no weight goal set: the company curve × the growth trim */
    private val goalPts = com.example.flock.domain.Goals.parse(farm.goals)
    val goalWeight: Double? = com.example.flock.domain.Goals.weightAt(goalPts, day)
        ?: bwCom?.takeIf { farm.growthTrimPct != 0.0 }?.let { it * (1 + farm.growthTrimPct / 100.0) }
    val goalCfcr: Double? = com.example.flock.domain.Goals.cfcrAt(goalPts, day)
    val cfcrIdeal = PhysiologicalEngine.computeCorrectedFcr(bwIdeal / 1000.0, fcrIdeal)
    /** EPEF on the average of every bird produced (lifted ones too) once birds are lifted, else the flock's weight. */
    val epef: Double? get() = com.example.flock.data.FlockCalc.epef(day, e.livability, mass?.cumBwKg ?: (bw / 1000.0), e.fcr)
    val epefCom: Double? = if (day >= 7 && fcrCom != null && bwCom != null)
        (100 - comCumPct) * (bwCom / 1000.0) * 100.0 / (day * fcrCom) else null
    val epefIdeal: Double? = if (day >= 7) (100 - ceilingPct) * (bwIdeal / 1000.0) * 100.0 / (day * fcrIdeal) else null
    val w0 = byDay[0]?.avgWeight ?: PhysiologicalEngine.bwFromDay(0.0, breed)
    val sevenDayMultiple: Double? = byDay[7]?.avgWeight?.takeIf { day >= 7 }?.let { it / w0 }

    // --------------------------- environment / heat ---------------------------
    val avgKg = bw / 1000.0
    val heatPerBirdW = PhysiologicalEngine.heatW(avgKg)
    val sensibleFrac = PhysiologicalEngine.sensibleFrac(e.tempIdeal)
    /** Moisture breathed out, g per bird per hour (latent heat ÷ 2,450 J/g). */
    val moistureGPerBirdHr = heatPerBirdW * (1 - sensibleFrac) * 3600.0 / 2450.0
    val lightIdealLux = if (day <= 7) "30.0–40.0" else "5.0–10.0"

    // ------------------------------- ventilation -------------------------------
    val plan = IbController.dayPlan(day, bw, live, farm)
    val hour = currentHour(farm)
    /** No house sensors yet, so nothing inside the house is estimated from the weather. */
    val now: IbController.HouseState? = null
    val fanCfm = plan.fanCfm
    val allFansCfm = farm.fanCount * fanCfm
    val houseVolFt3 = farm.usableLengthFt * farm.usableWidthFt * farm.heightFt
    val minLevel: IbController.Level = plan.minLv
    val minAvgCfm = minLevel.avgCfm(fanCfm)

    /** The controller level the house mostly sits at in a simulated state. */
    fun levelOf(s: IbController.HouseState): IbController.Level =
        plan.levels[(if (s.frac >= 0.5) s.level else s.level - 1).coerceIn(0, plan.levels.size - 1)]

    fun airFpm(fans: Double) = fans * fanCfm / plan.crossFt2 * IbController.FLOOR_AIR_FACTOR
    fun modeOf(s: IbController.HouseState): String {
        val base = when {
            s.level <= 9 -> "Minimum ventilation · 1 fan on timer"
            s.level <= 11 -> "Transition · fans building up"
            else -> "Tunnel ventilation"
        }
        return base + (if (s.padEff > 0) " + cooling pads" else "") + (if (s.heaterKw > 0.05) " + heaters" else "")
    }

    /** The season's typical day (coolest, middle, hottest hour: hour, °C, % RH) — used only when there is no weather for the day. */
    private val seasonCases: List<Triple<Int, Double, Double>> = when (farm.season.lowercase()) {
        "summer" -> listOf(Triple(5, 27.0, 60.0), Triple(10, 34.0, 40.0), Triple(15, 41.0, 25.0))
        "winter" -> listOf(Triple(5, 10.0, 80.0), Triple(10, 18.0, 60.0), Triple(15, 26.0, 45.0))
        else -> listOf(Triple(5, 24.0, 92.0), Triple(10, 28.0, 80.0), Triple(15, 32.0, 68.0))
    }
    /** v102: the farm's lights, as they are (never off) */
    val lightH: Double = com.example.flock.domain.DaySchedule.LIGHT_H
    private val lightProg = LightProgram(lightH)
    /** Outside air for each hour of this day: the weather at the farm's location when it covers the day, else the season's typical day. */
    val outsideSource: com.example.flock.domain.BirdEnvironment.Source
    val outsideHours: List<Triple<Int, Double, Double>>
    init {
        val pts = hourly.filter { it.date == e.date }.associateBy { it.hour }
        val keptLo = e.outTempMin; val keptHi = e.outTempMax
        if (pts.size >= 24) {
            outsideSource = com.example.flock.domain.BirdEnvironment.Source.WEATHER
            outsideHours = (0 until 24).map { Triple(it, pts[it]!!.tempC, pts[it]!!.rhPct) }
        } else if (keptLo != null && keptHi != null) {
            // the day's weather kept with its row (the hours have gone from the phone): the day's shape between its lowest
            // and highest, the air most humid when coolest
            outsideSource = com.example.flock.domain.BirdEnvironment.Source.WEATHER
            val rhLo = e.outRhMin ?: 50.0; val rhHi = e.outRhMax ?: 85.0
            outsideHours = com.example.flock.domain.DaySchedule.seasonTemps(keptLo, keptHi).mapIndexed { h, t ->
                val f = if (keptHi > keptLo) ((t - keptLo) / (keptHi - keptLo)).coerceIn(0.0, 1.0) else 0.5
                Triple(h, t, rhHi - (rhHi - rhLo) * f)
            }
        } else {
            outsideSource = com.example.flock.domain.BirdEnvironment.Source.SEASON
            val lo = seasonCases.first(); val hi = seasonCases.last()
            val temps = com.example.flock.domain.DaySchedule.seasonTemps(lo.second, hi.second)
            outsideHours = temps.mapIndexed { h, t ->
                val f = if (hi.second > lo.second) ((t - lo.second) / (hi.second - lo.second)).coerceIn(0.0, 1.0) else 0.0
                Triple(h, t, lo.third + (hi.third - lo.third) * f)
            }
        }
    }
    /** Coolest / middle / hottest hour of the selected day: forecast when available, else the season's typical day. */
    val scenarioSource: String
    val scenarios: List<VentScenario>
    init {
        val weather = outsideSource == com.example.flock.domain.BirdEnvironment.Source.WEATHER
        val cases: List<Triple<Int, Double, Double>> = if (weather) {
            val lo = outsideHours.minBy { it.second }; val hi = outsideHours.maxBy { it.second }
            val midT = (lo.second + hi.second) / 2
            listOf(lo, outsideHours.minBy { abs(it.second - midT) }, hi)
        } else seasonCases
        scenarioSource = if (weather) "the weather at the farm" else "typical ${farm.season.lowercase()} day"
        val names = listOf("Coolest" to "", "Middle" to "", "Hottest" to "")
        scenarios = cases.mapIndexed { i, (h, t, rh) ->
            val s = IbController.simulate(plan, t, rh, h, live, bw, farm)
            VentScenario(names[i].first, names[i].second, h, t, rh, s, levelOf(s), airFpm(s.fans), modeOf(s))
        }
    }


    // ------------------------------- cooling grid & fan finder -------------------------------
    /** Hottest outside temperature of the day (forecast, else the season's typical day). */
    val hottestC = scenarios.last().outC
    val hottestHour = scenarios.last().hour
    /** Cooling grid rows: hottest − 8, − 4 and the hottest itself; columns: dry, medium, humid air. */
    val gridTemps = listOf(hottestC - 8, hottestC - 4, hottestC).map { (it * 2).roundToInt() / 2.0 }
    val gridRh = listOf(40.0, 65.0, 90.0)
    fun sim(outC: Double, outRh: Double, hr: Int = 14): IbController.HouseState = IbController.simulate(plan, outC, outRh, hr, live, bw, farm)
    /** Where the fan finder dials start: the weather now if we have it, else the hottest hour. */
    val dialStartC = hottestC
    val dialStartRh = scenarios.last().outRh

    // ------------------------------- the weather at the farm, the house it makes, and the birds in it -------------------------------
    val hotC: Double = outsideHours.maxOf { it.second }
    val coolC: Double = outsideHours.minOf { it.second }
    /** Body temperature of a comfortable bird: 39.4–40.5 °C in the first 2 days; about 41–42 °C once grown. */
    val bodyTemp: Triple<Double, Double, Double> = when {
        day <= 2 -> Triple(39.4, 40.0, 40.5)
        day <= 10 -> Triple(40.0, 40.6, 41.2)
        else -> Triple(40.6, 41.2, 42.0)
    }
    /** The house hour by hour for that weather (fan plan, heaters, pads), and what it does to the birds. */
    val env: com.example.flock.domain.BirdEnvironment.Day? by shared({ it.env }) {
        val hours = outsideHours.map { (h, t, rh) ->
            val st = IbController.simulate(plan, t, rh, h, live, bw, farm)
            val air = com.example.flock.domain.BirdEnvironment.Air(st.houseC, st.houseRh, st.fans * fanCfm / plan.crossFt2, outsideSource)
            com.example.flock.domain.BirdEnvironment.Hour(h, t, rh, air, st.fans,
                com.example.flock.domain.BirdEnvironment.respondFelt(day, bw, st.feltC, plan.comfort, bodyTemp.second))
        }
        com.example.flock.domain.BirdEnvironment.day(hours) { lightProg.level(it + 0.5) }
    }
    /** The weather acts on the plan only when the switch is on (and no outside temperature was typed in for the day: that one is already counted). */
    private val envActs = envOn && e.outTemp == null
    val envFeedF: Double = if (envActs) env?.feedFactor ?: 1.0 else 1.0
    val envWaterF: Double = if (envActs) env?.waterFactor ?: 1.0 else 1.0
    val envGainF: Double = if (envActs) env?.gainFactor ?: 1.0 else 1.0
    val envMortF: Double = if (envActs) env?.mortalityFactor ?: 1.0 else 1.0
    /** The house and the birds at [hourOfDay] of this day (null with the switch off). */
    fun envAt(hourOfDay: Int): com.example.flock.domain.BirdEnvironment.Hour? = if (envOn) env?.at(hourOfDay.coerceIn(0, 23)) else null

    // ------------------------------- feed -------------------------------
    val bagKg = if (farm.feedBagKg > 0) farm.feedBagKg else 50.0
    fun kgPerBag(code: String) = feedTypes.firstOrNull { it.code == code }?.bagKg ?: bagKg
    fun usedKg(r: DailyDataEntity) = usedByType(r).entries.sumOf { (code, bags) -> bags * kgPerBag(code) }
    private fun recKg(r: DailyDataEntity) = receivedByType(r).entries.sumOf { (code, bags) -> bags * kgPerBag(code) }

    /** The day's feed: the company's ration for birds of this weight, less (or more) for the weather when the switch is on. */
    /**
     * v84: the feed for the day's heat — the plan's grams a bird × the day's feed effect of the house air (weather through the
     * controller model), worked out whether or not the weather acts on the plan; null without weather. [heatFeedHouseC] =
     * the house at the day's hottest hour.
     */
    val heatFeedF: Double? get() = env?.feedFactor
    val heatFeedPerBird: Double? get() = env?.let { e.feedPerBird * it.feedFactor }
    val heatFeedHouseC: Double? get() = env?.hottest?.air?.tempC
    val giveKg = e.totalFeedKg * envFeedF
    val giveBags = giveKg / bagKg
    val givePerBird = e.feedPerBird * envFeedF
    /** What the company's birds eat on this day: the chart's next row (see [chartDay]). */
    val comPerBird: Double? = CompanyStandard.feedPerDay(chartDay)
    val idealPerBird = PhysiologicalEngine.dailyFeedFromDay((day + 1).toDouble(), breed)
    val phase = CompanyStandard.feedPhase(chartDay)
    val nextPhaseDay: Int? = (day + 1..CompanyStandard.MAX_DAY).firstOrNull { CompanyStandard.feedPhase(CompanyStandard.duringDay(it)) != phase }

    /** Feed logged today = what the birds ate yesterday. */
    val usedBagsToday = usedByType(e).values.sum()
    val usedKgToday = usedKg(e)
    /** Yesterday's feed per bird: over the birds that ate it; unknown (—) when no bird is on the count for that day (v62: no stand-in bird). */
    val usedPerBirdY: Double? = if (usedKgToday > 0 && day >= 1) eatersOn(day - 1)?.let { usedKgToday * 1000.0 / it } else null
    val comPerBirdY: Double? = CompanyStandard.feedEntered(day)
    val idealPerBirdY = PhysiologicalEngine.dailyFeedFromDay(max(1, day).toDouble(), breed)
    val usedBagsTD = upto.sumOf { usedByType(it).values.sum() }
    val usedKgTD = upto.sumOf { usedKg(it) }
    val planKgTD = rows.filter { it.dayNumber < day }.sumOf { com.example.flock.data.FlockCalc.planEatenKg(it, farmZone) }   // for the birds that ate it (v63)
    /** Commercial / ideal feed the flock should have eaten up to yesterday, for the birds actually alive each day. */
    val comKgTD = rows.filter { it.dayNumber in 0 until day }.sumOf { (CompanyStandard.feedEntered(it.dayNumber + 1) ?: 0.0) * (eatersOn(it.dayNumber) ?: 0.0) / 1000.0 }
    val idealKgTD = rows.filter { it.dayNumber in 0 until day }.sumOf { PhysiologicalEngine.dailyFeedFromDay((it.dayNumber + 1).toDouble(), breed) * (eatersOn(it.dayNumber) ?: 0.0) / 1000.0 }
    /** Feed per bird till date by day (v62): each day's feed over the birds that ate it, added up — see [com.example.flock.data.FlockCalc.cumFeedPerBirdG]. */
    val cumFeedByDay: Map<Int, Double> = com.example.flock.data.FlockCalc.cumFeedPerBirdG(rows, kgMap, bagKgOf(farm), farmZone)
    val cumPerBird: Double? = cumFeedByDay[day]?.takeIf { it > 0 }
    val cumPerBirdCom: Double? = CompanyStandard.cumFeed(day)
    val cumPerBirdIdeal: Double? = if (day >= 1) PhysiologicalEngine.cumFeedFromDay(day.toDouble(), breed) else null
    val remainPlanKg = rows.filter { it.dayNumber in day..harvestAge }.sumOf { it.totalFeedKg }

    // ------------------------------- stock -------------------------------
    val recByCode = HashMap<String, Double>()
    val usedByCode = HashMap<String, Double>()
    init {
        upto.forEach { r ->
            receivedByType(r).forEach { (k, v) -> recByCode[k] = (recByCode[k] ?: 0.0) + v }
            usedByType(r).forEach { (k, v) -> usedByCode[k] = (usedByCode[k] ?: 0.0) + v }
        }
    }
    val stockCodes: List<String> = (feedTypes.sortedBy { it.sortOrder }.map { it.code } + recByCode.keys + usedByCode.keys)
        .distinct().filter { (recByCode[it] ?: 0.0) > 0 || (usedByCode[it] ?: 0.0) > 0 }
    fun stockBags(code: String) = (recByCode[code] ?: 0.0) - (usedByCode[code] ?: 0.0)
    val recBagsTD = recByCode.values.sum()
    val recKgTD = upto.sumOf { recKg(it) }
    val stockBagsTotal = recBagsTD - usedBagsTD
    val stockKgTotal = recKgTD - usedKgTD
    val lastsDays: Double? = if (giveKg > 0) stockKgTotal / giveKg else null
    val toOrderBags = max(0.0, (remainPlanKg - stockKgTotal) / bagKg)

    /** v136: the day the store is planned to: the harvest age, or day 42 when the batch has none set (0: the Stock tab looked no day ahead) */
    val stockTo: Int = if (harvestAge > 0) harvestAge else 42
    /** v132: bags in store at the end of each day entered, all types (received in, used out) */
    val stockByDay: List<Pair<Int, Double>> by shared({ it.stockByDay }) {
        var left = 0.0
        upto.sortedBy { it.dayNumber }.map { r -> left += receivedByType(r).values.sum() - usedByType(r).values.sum(); r.dayNumber to left }
    }
    /** v132: the days bags came in, and how many */
    val receivedDays: List<Pair<Int, Double>> by shared({ it.receivedDays }) { upto.map { it.dayNumber to receivedByType(it).values.sum() }.filter { it.second > 0 } }
    /**
     * v132: the company's feed, in bags, still to be eaten from today to the harvest age, by feed type: each day's chart feed
     * (eaten during flock day n = chart row n+1) for the birds in the house now.
     */
    val needToHarvest: Map<String, Double> by shared({ it.needToHarvest }) {
        val m = LinkedHashMap<String, Double>()
        val birds = live.toDouble().takeIf { it > 0 } ?: return@shared m
        for (n in day until stockTo) {
            val g = CompanyStandard.feedPerDay(CompanyStandard.duringDay(n)) ?: continue
            val code = CompanyStandard.feedPhase(CompanyStandard.duringDay(n))
            m[code] = (m[code] ?: 0.0) + g * birds / 1000.0 / kgPerBag(code)
        }
        m
    }
    /** v132: the store run down by the company's feed from today: (day, bags left) to the harvest age */
    val stockAhead: List<Pair<Int, Double>> by shared({ it.stockAhead }) {
        val birds = live.toDouble().takeIf { it > 0 } ?: return@shared emptyList()
        var left = stockBagsTotal
        listOf(day to left) + (day until stockTo).map { n ->
            left -= (CompanyStandard.feedPerDay(CompanyStandard.duringDay(n)) ?: 0.0) * birds / 1000.0 / bagKg
            (n + 1) to left
        }
    }
    /** v132: the day the store runs out at the company's feed (null: it lasts to the harvest age) */
    val stockOutDay: Int? get() = stockAhead.firstOrNull { it.second <= 0 }?.first
    /** v132: the day a feed type is first eaten in this flock by the chart (its start), today or later */
    fun phaseFrom(code: String): Int? = (0 until stockTo).firstOrNull { CompanyStandard.feedPhase(CompanyStandard.duringDay(it)) == code }
    val dieselTD = upto.sumOf { it.dieselCansUsed }

    // ------------------------------- water -------------------------------
    val tankL = if (farm.drinkTankL > 0) farm.drinkTankL else 2000.0
    val refillF = farm.waterRefillFactor
    /** The day's water, with the weather's effect when the switch is on. */
    val waterL = e.totalWaterL * envWaterF
    val waterPerBird = e.waterPerBird * envWaterF
    val waterTD = upto.sumOf { it.totalWaterL }
    val drinkerHtIn = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_DRINKERHT_BY_AGE, day.toDouble())
    val lines = max(1, farm.drinkerLines)

    // ------------------------------- house layout & feeding plan -------------------------------
    val feederLines = max(1, farm.feederLines)
    val drinkerLinesN = max(0, farm.drinkerLines)
    /** Feed pans on one line; the sensor (control) pans at the end are not counted. */
    val pansPerLine = max(1, farm.pansPerFeederLine)
    val sensorPans = max(0, farm.sensorPansPerLine)
    val panSpacingFt = if (farm.panSpacingFt > 0) farm.panSpacingFt else PAN_SPACING_FT
    /** A feeder line is as long as its pans need (hopper → pans → sensor pans → motor), not the house length. */
    val lineLenFt = (pansPerLine + sensorPans) * panSpacingFt
    val drinkerLenFt = if (farm.nipplesPerLine > 0) farm.nipplesPerLine * NIPPLE_SPACING_FT else lineLenFt
    val lineStartFt = LINE_START_FT
    /** Bags that fill one whole line from empty (farm setting, e.g. 3.3). */
    val bagsFullLine = max(0.1, farm.lineFillBags)
    val houseFloorFt2 = max(1.0, farm.usableLengthFt * farm.usableWidthFt)
    /** The front barricade, ft from the front wall (0: none) — as the last day that set it. */
    val penStartFt: Double = (rows.filter { it.dayNumber <= day }.lastOrNull { it.penStartFt != null }?.penStartFt ?: 0.0)
        .coerceIn(0.0, max(0.0, farm.usableLengthFt - 10))
    /** Barricades along the house (v60): the birds' floor across the width, ft from the near side wall (0 … the width: none). */
    val sideStartFt: Double = (rows.filter { it.dayNumber <= day }.lastOrNull { it.penSideStartFt != null }?.penSideStartFt ?: 0.0)
        .coerceIn(0.0, max(0.0, farm.usableWidthFt - 4))
    val sideEndFt: Double = (rows.filter { it.dayNumber <= day }.lastOrNull { it.penSideEndFt != null }?.penSideEndFt?.takeIf { it > 0 } ?: farm.usableWidthFt)
        .coerceIn(sideStartFt + 4, max(sideStartFt + 4, farm.usableWidthFt))
    val widthInUseFt: Double = (sideEndFt - sideStartFt).coerceAtLeast(4.0)
    /** The back barricade (the brooding one): how far from the front the birds can go today. */
    val barricadeFtNow: Double = if (e.occupiedFt2 > 0) min(farm.usableLengthFt, penStartFt + e.occupiedFt2 / max(1.0, widthInUseFt)) else farm.usableLengthFt
    val openFrac = ((barricadeFtNow - penStartFt) / max(1.0, farm.usableLengthFt)).coerceIn(0.05, 1.0)
    /** The first pan inside the birds' floor (pans counted from the hopper), and the pans inside it on each line. */
    val panFirst: Int = if (penStartFt <= lineStartFt) 0 else ceil((penStartFt - lineStartFt) / panSpacingFt).toInt().coerceIn(0, pansPerLine - 1)
    val pansInArea = (floor((barricadeFtNow - lineStartFt) / panSpacingFt).toInt().coerceIn(0, pansPerLine) - panFirst).coerceAtLeast(0)
    /** Floor the birds have today (between the barricades). */
    val areaInUseFt2 = max(1.0, (barricadeFtNow - penStartFt) * widthInUseFt)
    /** Lines spread evenly across the width, drinkers between feeders: D F D F … D. */
    val lineOrder: List<Char> = buildList {
        val f = feederLines; val dl = drinkerLinesN
        if (dl >= f + 1) { repeat(f) { add('D'); add('F') }; add('D'); repeat(dl - f - 1) { add('D') } }
        else if (dl == f) repeat(f) { add('D'); add('F') }
        else { var dd = dl; repeat(f) { if (dd > 0) { add('D'); dd-- }; add('F') } }
    }
    val lineGapFt = farm.usableWidthFt / max(1, lineOrder.size)
    /** Feeder line to feeder line (farm setting, else the width shared by the lines). */
    val feederGapFt = if (farm.feederLineGapFt > 0) farm.feederLineGapFt else farm.usableWidthFt / feederLines
    /** Feedings by age: small and often for chicks (Ross: top up trays/paper often in days 0–4), 2–3 after the first week. */
    val feedingsWanted = when {
        day <= 3 -> 5
        day <= 7 -> 4
        day <= 21 -> 3
        else -> 2
    }
    /**
     * Filling a line: the tube up to the last open pan as well as the open pans — bags = tube + (whole line − tube) ×
     * open ÷ all pans, so shutting half the pans saves less than half the bags. The tube is the farm's "bags to fill a
     * line, pans shut"; not entered, it is not counted (every pan takes its share of the whole line, as before).
     */
    /** About what the tube holds by the line's length (the hint in the farm settings). */
    val tubeEstimateBags: Double = TUBE_KG_PER_M * lineLenFt * 0.3048 / bagKg
    /**
     * The tube of a line: the farm's "bags to fill a line, pans shut". v113: not entered, the line's bags are shared over its pans as
     * the farm reckons (v81 took a worked-out tube off them, 1 of the 4 bags, so the pans seemed to take less than they do).
     */
    val bagsTubeLine: Double = farm.lineFillBagsShut.coerceIn(0.0, bagsFullLine * 0.9)
    /** Pans one bag fills on a line: the line's fill less its tube, shared over its pans. */
    val pansPerBag = pansPerLine / max(0.05, bagsFullLine - bagsTubeLine)
    /** Open pans on one line a pour of [bagsPerLine] gets past to the sensor ([com.example.flock.domain.LineReach]). */
    fun pansFilledBy(bagsPerLine: Double): Double = max(0.0, max(0.0, bagsPerLine) * reachShare - bagsTubeLine) * pansPerBag
    /** v112: bags to pour, all lines, for the feed to get past [openPerLine] open pans a line to the sensor */
    fun bagsToReach(openPerLine: Int, inAtSensor: Double = com.example.flock.domain.LineReach.IN): Double =
        (feederLines * bagsTubeLine + bagsToFill(openPerLine)) / (reachShare + inAtSensor - com.example.flock.domain.LineReach.IN)
    /** Bags that fill [openPerLine] pans on every line (the tubes apart). */
    fun bagsToFill(openPerLine: Int): Double = feederLines * (openPerLine / pansPerBag)
    /**
     * Birds one pan can serve ([com.example.flock.domain.PanSpace]): 65 to 2 kg, 45 from 3.5 kg. v95: before, the figure was
     * scaled up for small birds, to 160 chicks a pan — no breeder gives that (O139).
     */
    val birdsPerPanMax = com.example.flock.domain.PanSpace.maxBirds(bw)
    val birdsPerPanMin = 45.0

    /**
     * One on/off series of consecutive pans, repeated from the hopper end to the barricade on every line.
     * [travelM] = the furthest any bird is from an open pan: half the feeder-line gap across, half the
     * gap between open pans along. [cellFt2] / [cellBirds] = the floor one open pan serves in the repeat
     * (line gap × repeat length ÷ pans on) and the birds on it at today's density; [birdsPerPan] = every
     * bird shared over the open pans (the feeder-space check).
     */
    /** v78: every bird is planned on the pans (the v77 tray split shut every pan in the first days) */
    val panBirds: Int get() = live

    data class PanPattern(val on: Int, val off: Int, val openPerLine: Int, val lastIdx: Int, val travelM: Double, val birdsPerPan: Double,
                          val cellFt2: Double, val cellBirds: Double, val first: Int = 0, val count: Int = Int.MAX_VALUE) {
        val label get() = com.example.flock.domain.PanSeries.label(on, off)
        /** pan [i] (counted from the hopper) is open: inside the birds' floor and on in the series, which starts at its first pan */
        fun isOpen(i: Int) = i >= first && i - first < count && com.example.flock.domain.PanSeries.isOn(i - first, on, off)
        /** the series alone, counted from the floor's first pan (v82: the shut pans spread through the repeat) */
        fun onInSeries(k: Int) = com.example.flock.domain.PanSeries.isOn(k, on, off)
    }
    /** v77: [on] of every [on] + [off] pans open from the floor's first, over [count] pans of it */
    fun seriesOf(on: Int, off: Int, count: Int): PanPattern {
        val open = (0 until min(count, pansInArea)).filter { com.example.flock.domain.PanSeries.isOn(it, on, off) }
        val gapM = com.example.flock.domain.PanSeries.gapPans(on, off) * panSpacingFt * 0.3048
        val travel = com.example.flock.domain.Travel.furthest(feederGapFt * 0.3048, gapM)
        val n = feederLines * open.size
        val cell = feederGapFt * (on + off) * panSpacingFt / on
        return PanPattern(on, off, open.size, open.lastOrNull()?.let { it + panFirst } ?: -1, travel,
            if (n == 0) Double.MAX_VALUE else panBirds.toDouble() / n, cell, cell * panBirds / areaInUseFt2, panFirst, min(count, pansInArea))
    }
    /** v77: a pour that fills only [n] pans a line: that many, one in every few, spread over the whole floor */
    fun spreadOf(n: Int): PanPattern {
        val k = n.coerceIn(1, max(1, pansInArea))
        val every = max(1, pansInArea / k)
        return seriesOf(1, every - 1, k * every)
    }
    /** v82: every series of up to 8 pans a repeat, the shut pans spread ([com.example.flock.domain.PanSeries]); before, nine */
    val patterns: List<PanPattern> = com.example.flock.domain.PanSeries.ALL
        .filter { (on, off) -> com.example.flock.domain.PanSeries.isEven(on, off) }.map { (on, off) ->
        val open = (0 until pansInArea).filter { com.example.flock.domain.PanSeries.isOn(it, on, off) }
        val gapM = com.example.flock.domain.PanSeries.gapPans(on, off) * panSpacingFt * 0.3048
        val travel = com.example.flock.domain.Travel.furthest(feederGapFt * 0.3048, gapM)
        val n = feederLines * open.size
        val cell = feederGapFt * (on + off) * panSpacingFt / on
        PanPattern(on, off, open.size, open.lastOrNull()?.let { it + panFirst } ?: -1, travel,
            if (n == 0) Double.MAX_VALUE else panBirds.toDouble() / n, cell, cell * panBirds / areaInUseFt2, panFirst, pansInArea)
    }
    /** v82: the furthest a bird of this age may walk to feed (1.5 m to day 3, 2.5 m to day 10, 3 m after; [com.example.flock.domain.Travel]) */
    val walkMaxM: Double get() = com.example.flock.domain.Travel.limits(day).maxM
    private fun safe(p: PanPattern) = p.openPerLine > 0 && p.travelM <= walkMaxM && !com.example.flock.domain.PanSpace.crowded(p.birdsPerPan, bw)

    /** The plan in whole bags — never more than that (15.27 needed → 16). */
    val chartBags: Double = if (giveBags > 0) ceil(giveBags - 1e-6) else 0.0
    // ------------------------------- the feed today (v106: domain/FeedNeed) -------------------------------
    /** a day's own weight (g): weighed, else the flock's curve */
    private fun weightOf(r: DailyDataEntity): Double = wAt(r) ?: PhysiologicalEngine.bwFromDay(r.weightAge, breed)
    /** v102: the pans' empty time of [r] is after the moment it was saved */
    fun emptyTooLate(r: DailyDataEntity): Boolean {
        val c = com.example.flock.domain.FeedDecision.Check.of(r.feedLoadedAt, r.pansEmptyAt) ?: return false
        val took = c.tookH ?: return false
        if (r.updatedAt <= 0) return false
        val start = try { java.time.LocalDate.parse(r.date).atStartOfDay(farmZone).toInstant().toEpochMilli() } catch (e: Exception) { return false }
        return start + (c.loadedMin!! / 60.0 + took) * 3_600_000 > r.updatedAt + 60_000
    }
    /** a day's feeding check */
    fun checkOf(r: DailyDataEntity?): com.example.flock.domain.FeedDecision.Check? =
        r?.let { com.example.flock.domain.FeedDecision.Check.of(it.feedLoadedAt, it.pansEmptyAt)
            // v102: an empty time later than the save it came with can't be (03:50 for 15:50): not used
            ?.let { c -> if (emptyTooLate(r)) c.copy(emptyMin = null) else c }
            // v105: the next feeding as it was poured; else the farm's own time for it; else the plan's
            ?.let { c -> c.copy(nextMin = c.loadedMin?.let { l -> com.example.flock.data.parseFeedings(it.feedings)
                .mapNotNull { f -> com.example.flock.domain.FeedDecision.Check.minutes(f.first) }.filter { m -> m > l }.minOrNull() }
                ?: pinnedTimes(checkFeedings)?.getOrNull(1)?.let { h -> (h * 60).roundToInt() }) } }
    /** the feedings a day the check counts with: the farm's pick (the plan's own [feedings] rests on the pour, so not that) */
    // v98: not picked: the plan's usual (by hand 4 × in week 1, the lines 2 × after)
    val checkFeedings: Int get() = feedChoice.times ?: if (day <= 7) 4 else 2
    /**
     * v106: the day's feed: the birds × what birds of their weight eat × the farm's factor. It rests on what was entered only (weighings,
     * birds, bags, feeding checks, the earlier batches), so it moves when something is entered and not in between. Yesterday's feed counts
     * as it was loaded until it is entered (v105).
     */
    val feedPlan: com.example.flock.domain.FeedNeed.Plan by sharedFed({ it.feedPlan }) {
        com.example.flock.domain.FeedNeed.plan(day, if (live <= 0) 0.0 else eatersOn(day) ?: live.toDouble(), feedDays, feedPast)
    }
    private val feedDays: List<com.example.flock.domain.FeedNeed.Day> by sharedFed({ it.feedDays }) {
        com.example.flock.data.FlockCalc.feedDays(sortedRows.filter { it.dayNumber <= day }, massByDay, kgMap, bagKg, farmZone, breed,
            { if (feedChoice.times != null && it >= day - 1) feedChoice.times else if (it <= 7) 4 else 2 }, { checkOf(it) },
            { r -> com.example.flock.data.parseFeedings(r.feedings).takeIf { r.dayNumber < day && it.size >= checkFeedings }?.sumOf { it.second * bagKg } ?: 0.0 },
            { r -> if (r.dayNumber < day) gapsOf(r) else null })
    }
    /**
     * v130: the hours the pans of [r]'s feedings stood empty, each to the next loading (the last one's to the next day's first), from the
     * Feed card's times; null: a feeding's Empty or the next loading not entered. The Entry page's bags (a day's total) have no hours.
     */
    fun gapsOf(r: DailyDataEntity): List<Double>? {
        val p = pouredOf(r); if (p.isEmpty()) return null
        val seen = seenEmptyOf(r); val next = byDay[r.dayNumber + 1]?.let { pouredOf(it).firstOrNull()?.first }?.plus(24) ?: return null
        return p.indices.map { k -> val s = seen.getOrNull(k) ?: return null
            val to = if (k + 1 < p.size) p[k + 1].first else next; max(0.0, to - s) }
    }
    val needBags: Double by lazy { feedPlan.needKg / bagKg }
    // ------------------------------- v140: what today's house and the last days' events do to the feed (domain/FeedFactors) -------------------------------
    /** the numbers the factors read, by key; a new factor's number goes in here */
    private val feedParams: com.example.flock.domain.FeedFactors.Params by lazy {
        val F = com.example.flock.domain.FeedFactors
        fun was(k: com.example.flock.graph.EventKind) = if (com.example.flock.graph.FlockEvents.lately(events, k, day, F.EVENT_DAYS)) 1.0 else 0.0
        com.example.flock.domain.FeedFactors.Params(day, (houseDay?.let { F.houseParams(it) } ?: emptyMap()) + listOfNotNull(
            waterAgainstUsual?.let { F.WATER to it }, F.MEDICINE to was(com.example.flock.graph.EventKind.MEDICINE), F.ROUTINE to was(com.example.flock.graph.EventKind.ROUTINE)))
    }
    /** null: no house readings. Follows every reading; the plan ([needBags], the hours, what is loaded) does not move with it */
    val feedNow: com.example.flock.domain.FeedFactors.Now? by lazy { if (houseDay == null || !isToday || needBags <= 0) null else com.example.flock.domain.FeedFactors.now(feedParams) }
    val needNowBags: Double? get() = feedNow?.let { needBags * (1 + it.share) }
    /** v140: a feeding of today or yesterday that lasted longer than this flock's feedings do */
    val slowFeed: com.example.flock.domain.SlowFeed.Found? by lazy {
        val S = com.example.flock.domain.SlowFeed
        // "not empty" when the next one was loaded: longer than the time between the two
        val still = if (checkOf(e)?.stillFull == true && poured.size >= 2) poured[0].let { (h, b) ->
            val v = pansSeen.filter { it.day < day }.takeIf { it.size >= S.SEEN }?.let { com.example.flock.domain.FeedSplit.speed(it) }; val to = poured[1].first
            if (v == null || b == null || needBags <= 0) null else (b / (needBags / 24 * v.at((h + to) / 2))).takeIf { S.isSlow(to - h, it) }?.let { com.example.flock.domain.SlowFeed.Found(day, h, to - h, it, true) } } else null
        still ?: S.find(pansSeen, day)
    }
    fun slowFindings(f: com.example.flock.domain.SlowFeed.Found): List<String> = com.example.flock.domain.SlowFeed.findings(if (f.day == day) houseDay else null, f.fromH, f.fromH + f.tookH, if (waterAgainstUsual == null) null else waterLowY)
    /** v112: the share of a pour that fills pans, the rest eaten while the line runs or waiting in the hopper ([com.example.flock.domain.LineReach]) */
    val reachShare: Double by lazy { com.example.flock.domain.LineReach.share(needBags, feederLines, bagsFullLine, farm.feederMoveMin) }

    // ------------------------------- v110: the flock's own eating speed, from its Loaded and Empty times (domain/FeedSplit) -------------------------------
    /** the feedings of a day as poured, in order: the hour and the bags (null: not entered); the first is the one loaded */
    private fun pouredOf(r: DailyDataEntity): List<Pair<Double, Double?>> {
        val l = checkOf(r)?.loadedMin?.let { it / 60.0 } ?: return emptyList()
        return listOf(l to r.loadedBags()) + com.example.flock.data.parseFeedings(r.feedings).mapNotNull { (t, b) ->
            com.example.flock.domain.FeedDecision.Check.minutes(t)?.let { it / 60.0 to b } }.filter { it.first > l + 1e-6 }
    }
    /** the hour each feeding's pans were seen empty, counted from the day's midnight (past 24: the night after); null: not seen */
    fun seenEmptyOf(r: DailyDataEntity): List<Double?> {
        val p = pouredOf(r); if (p.isEmpty()) return emptyList(); val l = r.laterEmpties().mapKeys { com.example.flock.domain.FeedDecision.Check.minutes(it.key) }
        return listOf(checkOf(r)?.tookH?.let { p[0].first + it }) + p.drop(1).map { (h, _) ->
            l[(h * 60).roundToInt()]?.let { com.example.flock.domain.FeedDecision.Check.minutes(it) }?.let { it / 60.0 }?.let { if (it < h) it + 24 else it } }
    }
    /** every pour of the last week that was seen to its end: the next one came after it, the pans were empty before it */
    val pansSeen: List<com.example.flock.domain.FeedSplit.Seen> by sharedFed({ it.pansSeen }) {
        val w = com.example.flock.domain.FeedNeed.weights(feedDays, day)
        (day - 7..day).mapNotNull { byDay[it] }.flatMap { r ->
            val p = pouredOf(r); val s = if (p.isEmpty()) emptyList() else seenEmptyOf(r)
            val need = if (r.dayNumber == day) needBags else com.example.flock.domain.FeedNeed.curveKg(w[r.dayNumber]?.g ?: 0.0, eatersOn(r.dayNumber) ?: 0.0) * feedPlan.factor.k / bagKg
            p.indices.mapNotNull { k ->
                val b = p[k].second; val x = s[k]; val t = p[k].first
                if (b == null || x == null || need <= 0 || x - t < 1 || (k < p.size - 1 && x > p[k + 1].first) || (k > 0 && (s[k - 1] ?: 99.0) > t)) null
                else com.example.flock.domain.FeedSplit.Seen(r.dayNumber, (t + x) / 2, b / (x - t), b / (x - t) * 24 / need, x - t)
            }
        }
    }
    val eatSpeed: com.example.flock.domain.FeedSplit.Speed? by lazy { if (needBags <= 0) null else com.example.flock.domain.FeedSplit.speed(pansSeen) }
    /** bags an hour by the hour of the day while there is feed in the pans; null: no pour seen to its end (the day's feed then counts as eaten evenly, as before v110) */
    private val eatRate: ((Double) -> Double)? by lazy { eatSpeed?.let { s -> { h: Double -> needBags / 24 * s.at(h) } } }
    /** the same from the days before only: what is set in the morning (the first feeding's hour, the pans) stays through the day */
    private val eatRateAm: ((Double) -> Double)? by lazy { if (needBags <= 0) null else com.example.flock.domain.FeedSplit.speed(pansSeen.filter { it.day < day })?.let { s -> { h: Double -> needBags / 24 * s.at(h) } } }
    /** v131: bags an hour the pans empty at, by the hour, for the feed plot: the flock's speed, else the day's need eaten evenly */
    val pansRate: (Double) -> Double by lazy { eatRate ?: eatRateAm ?: { _: Double -> max(0.0, needBags) / 24 } }
    /** the first feeding's hour the day after one at [h]: towards the farm's usual hour, an hour at most: the birds learn the clock */
    private fun steady(h: Double): Double = h + (usualFirstH - h).coerceIn(-1.0, 1.0)
    /** the longest the pans may stand empty in one gap today (6 h only in heat measured in the house) */
    val maxGapH: Double by lazy { com.example.flock.domain.FeedSplit.maxGapH(day, heatToday) }
    private val heatToday: Boolean get() = houseDay != null && hotHours.isNotEmpty()
    /** v138: the most hours the pans may stand empty in the whole day: 5 h without heat measured in the house, 8 h (12 h) with it */
    val dayEmptyMostH: Double get() = com.example.flock.domain.FeedSplit.dayEmptyH(maxGapH, heatToday)
    /**
     * v111: the hours the house runs warm today: the last 3 days' at each hour from the sensors; today's own (measured, and for the hours to
     * come expected from today's readings and the forecast) changes an hour only when it is clearly the other way ([CLEAR_C]), so the
     * hours do not jump with every reading. With no sensors: the hours the air outside is over the target, when the weather covers the day.
     */
    val warmHours: com.example.flock.domain.FeedSplit.Warm? by lazy {
        val band = max(0.5, (e.tempMax - e.tempMin) / 2)
        val over = houseNow ?: return@lazy null
        val line = com.example.flock.domain.FeedSplit.warmFrom(over, band)
        val usual = if (houseDay == null) null else (0..23).map { h -> (usualFelt(h) ?: 0.0) - usualTarget(h) }
        val usualLine = usual?.let { com.example.flock.domain.FeedSplit.warmFrom(it, band) }
        val now = com.example.flock.domain.FeedSplit.warm(over, (0..23).filter { h ->
            if (usual == null) line != null && over[h] > line
            else { val u = usualLine != null && usual[h] > usualLine; val l = line ?: 99.0; if (over[h] > l + CLEAR_C) true else if (over[h] < l - CLEAR_C) false else u } }.toSet())
        // the farm's clock is worth more than an hour: it stays the last days' unless today's heat ends two hours off
        val was = if (usual == null || usualLine == null) null else com.example.flock.domain.FeedSplit.warm(usual, (0..23).filter { usual[it] > usualLine }.toSet())
        if (now != null && was != null && abs(now.to - was.to) < 1.5) was else now
    }
    /** each hour's air as the birds feel it over the target: the house's by its sensors, with none the outside's by the weather (null: neither) */
    private val houseNow: List<Double>? by lazy {
        if (houseDay != null) (0..23).map { h -> (houseFelt(h) ?: 0.0) - targetAt(h) }
        else if (outsideSource != com.example.flock.domain.BirdEnvironment.Source.WEATHER || outsideHours.size != 24) null
        else outsideHours.sortedBy { it.first }.map { (_, t, rh) -> com.example.flock.domain.FeedDecision.feltC(t, rh) - e.tempIdeal }
    }
    /** v111: no feed is given in these hours (null: none): the peak of [warmHours], as long as the age allows; as planned in the morning */
    private val noFeedAm: com.example.flock.domain.FeedSplit.Warm? by lazy { heatBreak ?: com.example.flock.domain.FeedSplit.noFeed(warmHours, maxGapH) }
    /**
     * v146 (report "Broiler heat feed break rules", 21 Dec): from day 21, on a day with 2 or more hours the birds would pant in, no feed through
     * the heat: the pans empty by the peak less max(3 h, N − 2 h) and are filled again N hours later (N = the age's heat gap: 5, 6, 8 h). The
     * day's bags are not cut, only kept out of those hours. Any other day: the warm hours' clean-out as before.
     */
    val heatBreak: com.example.flock.domain.FeedSplit.Warm? by lazy {
        if (day < com.example.flock.domain.HouseDay.HOT_FROM_DAY || hotHours.size < 2) return@lazy null
        val peak = birdPeak?.first?.takeIf { it in hotHours } ?: hotHours.sorted().let { it[it.size / 2] }
        val n = maxGapH
        val from = (peak + 0.5 - max(3.0, n - 2)).coerceAtLeast(0.0)
        com.example.flock.domain.FeedSplit.Warm(from, kotlin.math.min(23.75, from + n), peak + 0.5)
    }
    /**
     * the same through the day: pans that run out in the warm hours before it start it then, when the house is clearly cooler at its end;
     * while the heat is still rising they are filled at once and it stays
     */
    val noFeed: com.example.flock.domain.FeedSplit.Warm? by lazy {
        val z = noFeedAm ?: return@lazy null
        // v146: the heat break stands as planned in the morning (its hours are the birds', the feedings' are golden)
        if (heatBreak != null) return@lazy z
        val w = warmHours ?: return@lazy z; val over = houseNow ?: return@lazy z
        val x = if (poured.size == 1) seenEmptyOf(e).last() ?: pansOutH else null
        if (x == null || x < w.from || x >= z.from) return@lazy z
        val from = Math.floor(x * 4 + 1e-6) / 4; val to = min(w.to, from + maxGapH)
        if (over[from.toInt()] - over[(to + 1e-6).toInt().coerceAtMost(23)] >= CLEAR_C) com.example.flock.domain.FeedSplit.Warm(from, to, z.top) else z
    }
    /** hours of the day as hours running on past midnight */
    private fun onwards(t: List<Double>): List<Double> { var p = -1.0; return t.map { var h = it; while (h < p - 1e-9) h += 24; p = h; h } }
    /** the feedings' hours of a day with nothing poured yet */
    private fun freshTimes(n: Int, bags: Double, own: Boolean, r: (Double) -> Double): List<Double> = (if (own) pinnedTimes(n) else null)?.let { onwards(it) }
        ?: com.example.flock.domain.FeedSplit.times(n, firstH, bags, r, noFeedAm, maxGapH, 24 + steady(firstH))
    /** the smallest of [n] pours of [bags] as planned before the day's first: the pans are set for it, and stay so through the day */
    private fun smallestPour(bags: Double, n: Int): Double = if (bags <= 0) 0.0 else bags * sharesFor(n, bags).min()
    /**
     * v118: the share of the day's bags each of [n] feedings gets: as the farm set it on the split slider for this day, else even (the
     * slider's centre). Before, the plan split by the hours each feeding had to last (5 bags in the morning, 17 at night).
     */
    /**
     * v145 (asked 21 Dec: ★ went to 1 × on day 21 because night first left the day pour at 14 bags, short of the 448 pans): the least
     * a pour of the split may be: what reaches every pan the floor plan opens (half bags, up), when the bags allow it evenly; else the least
     * that feeds these birds by the line. Underfilling the lines is the fault, a pour over them only waits in the hopper.
     */
    fun splitLeast(bags: Double, n: Int): Double {
        val low = leastFeedingBags ?: 0.0
        if (n <= 0) return low
        val all = floorPlan?.let { patternOf(it) }?.let { kotlin.math.ceil(bagsToReach(it.openPerLine, com.example.flock.domain.LineReach.IN_MOST) * 2) / 2.0 } ?: return low
        return max(low, kotlin.math.min(all, kotlin.math.floor(bags / n * 2) / 2.0))
    }
    fun sharesFor(n: Int, bags: Double = dayBags): List<Double> {
        if (n <= 0) return emptyList()
        val s = feedChoice.split?.takeIf { feedChoice.splitDay == day && it.size == n && it.all { x -> x >= 0 } && it.sum() > 1e-6 }
        return s?.let { l -> val t = l.sum(); l.map { it / t } } ?: autoShares(n, bags) ?: List(n) { 1.0 / n }
    }
    /**
     * v129: the split the day starts at when the farm has not moved the slider: the ★ one for the whole day (the night first,
     * [com.example.flock.domain.FeedSplit.pours]) at the planned hours, by the speed up to yesterday so it is set once in the morning
     * and does not move with today's entries; in half bags. Null (even): no speed yet, or one feeding.
     */
    fun autoShares(n: Int, bags: Double = dayBags): List<Double>? {
        val cache = autoCache ?: return null
        if (n < 2 || bags <= 0) return null
        val key = n to bags
        if (cache.containsKey(key)) return cache[key]
        if (autoBusy) return null
        autoBusy = true
        val out = try {
            val rate = eatRateAm ?: eatRate
            if (rate == null) null else {
                val feeds = daySchedule(n).feeds.take(n)
                if (feeds.size < n) null else {
                    val raw = com.example.flock.domain.FeedSplit.pours(feeds, feeds[0] + 24, bags, rate, noFeedAm, maxGapH, splitLeast(bags, feeds.size))
                    val half = raw.dropLast(1).map { max(0.5, Math.round(it * 2) / 2.0) }.let { it + max(0.5, bags - it.sum()) }
                    val t = half.sum(); half.map { it / t }
                }
            }
        } finally { autoBusy = false }
        cache[key] = out; return out
    }
    /**
     * v128: the split the plan suggests for [n] feedings (shares of the day, like [sharesFor]): each feeding still to come gets what the
     * birds eat until the next one (the flock's speed, else the day's need spread over 24 h), less the hours its pans may stand empty
     * (the hot stretch as long as allowed at this age), never less than a feeding needs to reach the sensor pans ([FeedSplit.pours]);
     * in half bags. Null: nothing to split.
     */
    fun suggestedShares(n: Int): List<Double>? {
        val feeds = daySchedule(n).feeds; val m = min(poured.size, n); if (n - m < 2 || dayBags <= 0) return null
        val sh = sharesFor(n); val left = (m until n).sumOf { bagsOf(it, n) }; if (left <= 0) return null
        val rate = eatRate ?: eatRateAm ?: { _: Double -> needBags / 24 }
        val raw = com.example.flock.domain.FeedSplit.pours(feeds.drop(m), feeds[0] + 24, left, rate, noFeed, maxGapH, splitLeast(left, feeds.size - m))
        // half bags, the last takes what is left
        val half = raw.dropLast(1).map { max(0.5, Math.round(it * 2) / 2.0) }.let { it + max(0.5, left - it.sum()) }
        val rem = 1.0 - sh.take(m).sum()
        return sh.take(m) + half.map { rem * it / left }
    }
    /** the day's feedings by the flock's speed: those poured, the next when its pans run out or at the plan's hour, the rest as planned */
    private fun timesBySpeed(n: Int, own: Boolean, r: (Double) -> Double): List<Double> {
        // v118: the golden times: worked out once for the day (the flock's speed up to yesterday, the usual house, the bags) and kept;
        // a feeding loaded early or late is entered as it was, the ones after it stay at their hours (before, each loading and each
        // Empty moved the rest of the day)
        val g = onwards(freshTimes(n, dayBags, own, eatRateAm ?: r))
        if (poured.isEmpty()) return g
        val apart = com.example.flock.domain.FeedSplit.APART_H
        val out = poured.map { it.first }.toMutableList()
        for (j in poured.size until max(n, poured.size)) out += max(g.getOrElse(j) { out.last() + apart }, out.last() + apart)
        return out
    }
    /** the hour (from the day's midnight) the feed poured so far runs out: as seen, else by the flock's speed; null: nothing poured, or no speed */
    val pansOutH: Double? by lazy { val r = eatRate; if (r == null || poured.isEmpty()) null else runsOut(poured.map { it.first to (it.second ?: (dayBags / max(2, poured.size))) }, seenEmptyOf(e), r) }
    /** the same for yesterday's last feeding, from yesterday's midnight */
    val pansOutNightH: Double? get() { val r = eatRate ?: return null; val p = byDay[day - 1]?.let { pouredOf(it) } ?: return null
        return if (p.isEmpty() || p.any { it.second == null }) null else runsOut(p.map { it.first to it.second!! }, seenEmptyOf(byDay[day - 1]!!), r) }
    /**
     * v126: when each of the day's feedings at [feeds] should run out, by the flock's speed: those loaded as entered (an Empty
     * entered stands), those to come at their planned hours with their planned bags; feed left from one carries into the next.
     * null for a feeding: no speed yet, or its pans are still not empty when the next one is loaded.
     */
    fun emptyProjected(feeds: List<Double>): List<Double?> {
        val r = eatRate ?: eatRateAm ?: return List(max(feeds.size, poured.size)) { null }
        val n = max(feeds.size, poured.size); val seen = seenEmptyOf(e)
        val at = List(n) { k -> if (k < poured.size) poured[k].first else feeds[k] }
        var out = 0.0
        val runs = List(n) { k -> val b = if (k < poured.size) poured[k].second ?: bagsOf(k, feeds.size) else bagsOf(k, feeds.size)
            out = seen.getOrNull(k) ?: com.example.flock.domain.FeedSplit.emptyAt(max(out, at[k]), b, r); out }
        return List(n) { k -> runs[k].takeIf { k == n - 1 || it <= at[k + 1] + 0.01 || seen.getOrNull(k) != null } }
    }
    private fun runsOut(p: List<Pair<Double, Double>>, seen: List<Double?>, r: (Double) -> Double): Double {
        var out = 0.0; p.forEachIndexed { k, (h, b) -> out = seen.getOrNull(k) ?: com.example.flock.domain.FeedSplit.emptyAt(max(out, h), b, r) }; return out }
    /** the bags of feedings at [times] (the first as poured): those poured as entered, the rest by the hours each has to last */
    private fun poursAt(times: List<Double>): List<Double>? {
        if (times.isEmpty() || dayBags <= 0) return null
        // v118: by the shares on the split slider (even unless the farm moved it); what is loaded counts as loaded, the rest of the day
        // goes to the feedings still to come in their shares (v110–v117 split by the hours each had to last)
        val s = sharesFor(times.size); val m = min(poured.size, times.size)
        val done = poured.take(m).mapIndexed { k, p -> p.second ?: (dayBags * s[k]) }
        val rs = s.drop(m); val sum = rs.sum(); val left = max(0.0, dayBags - done.sum())
        return done + rs.map { if (sum > 1e-9) left * it / sum else left / rs.size }
    }
    // (here, before the feed options: they ask for these while the page's numbers are being set up)
    /** v102: the day's first feeding: the farm's usual hour, earlier when last night's pans ran empty long before it */
    val firstH: Double by lazy {
        val usual = if (eatRateAm == null) usualFirstH else byDay[day - 1]?.let { pouredOf(it).firstOrNull()?.first }?.let { steady(it) } ?: usualFirstH
        lastNightEmptyH?.let { clampFirst(usual, it, if (eveningMissing && it <= 0) EARLIEST_UNKNOWN_H else 0.0) } ?: usual }
    /** v139: fewer loadings entered yesterday than the farm gives: the evening's is missing, so the pans seen empty were the day's, not the night's */
    private val eveningMissing: Boolean get() = byDay[day - 1]?.let { pouredOf(it).size < checkFeedings } == true
    private val EARLIEST_UNKNOWN_H get() = 4.0
    /** the hour (of today) yesterday's feed ran out, from its feedings as entered; null: not all of them were */
    private val lastNightEmptyH: Double? by lazy {
        val y = byDay[day - 1] ?: return@lazy null
        val c = checkOf(y) ?: return@lazy null; val l = c.loadedMin ?: return@lazy null
        val later = com.example.flock.data.parseFeedings(y.feedings).mapNotNull { (t, b) -> com.example.flock.domain.FeedDecision.Check.minutes(t)?.let { it / 60.0 to b } }.filter { it.first > l / 60.0 }
        val rate = feedPlan.needKg / 24 / bagKg
        // v110: as seen, or by the flock's own speed
        val seen = seenEmptyOf(y); seen.last()?.let { return@lazy it - 24 }
        eatRateAm?.let { r -> val p = pouredOf(y); if (p.size < checkFeedings || p.any { it.second == null }) return@lazy null
            return@lazy runsOut(p.map { it.first to it.second!! }, seen, r) - 24 }
        if (later.isEmpty() || later.size + 1 < checkFeedings || rate <= 0) return@lazy null
        val first = y.loadedBags() ?: (usedKg(e) / bagKg - later.sumOf { it.second }).takeIf { it > 0 } ?: later.first().second
        var out = c.tookH?.let { l / 60.0 + it } ?: (l / 60.0 + first / rate)
        later.forEach { (h, b) -> out = max(out, h) + b / rate }
        out - 24
    }
    /** v102: the hour the farm gives the first feeding: the middle one of the last week's loadings (v106; three days before) */
    val usualFirstH: Double by shared({ it.usualFirstH }) {
        (day - 7 until day).mapNotNull { byDay[it] }.mapNotNull { com.example.flock.domain.FeedDecision.Check.minutes(it.feedLoadedAt) }.sorted()
            .let { if (it.isEmpty()) com.example.flock.domain.DaySchedule.FIRST_FEED_H else it[(it.size - 1) / 2] / 60.0 }   // v110: of two the earlier, cooler one
    }
    val houseOver: List<Double>? by shared({ it.houseOver }) { if (houseDay == null) null else (0..23).map { h -> max(0.0, (usualFelt(h) ?: 0.0) - usualTarget(h)) } }
    /** the hours the house is at its target (± the programme's band): the good hours to feed in */
    val sweetHours: Set<Int> by shared({ it.sweetHours }) { val band = max(0.5, (e.tempMax - e.tempMin) / 2)
        (0..23).filter { h -> usualFelt(h)?.let { abs(it - usualTarget(h)) <= band } == true }.toSet() - hotHours }
    /** v109: the hours no warmer than [sweetHours]: the feedings wait for these */
    private val coolHours: Set<Int> by shared({ it.coolHours }) { val band = max(0.5, (e.tempMax - e.tempMin) / 2)
        (0..23).filter { h -> usualFelt(h)?.let { it - usualTarget(h) <= band } == true }.toSet() - hotHours }
    /** v98: the hours the birds would pant in, in the farm's own house (no readings: the house worked out from the weather) */
    val hotHours: Set<Int> by shared({ it.hotHours }) { houseDay?.let { com.example.flock.domain.HouseDay.birdHotHours(day, bw, it) }
        // v146: the house's hours also count when the fans all run (the controller holding the heat back) and less the tunnel's air on grown birds
        ?: com.example.flock.domain.HouseDay.hotHours(day, bw, env?.hours?.map { Triple(it.hour, it.air.tempC, it.air.rhPct) } ?: emptyList()) }
    /** v146: the birds' hottest hour today and how far over (+) or under (−) their panting line it is, °C of index (null: no house hours) */
    val birdPeak: Pair<Int, Double>? by lazy { houseDay?.let { com.example.flock.domain.HouseDay.birdPeak(day, bw, it) } }
    /** v146: the most fans running in any hour (share 0–1), the last 3 days' */
    val fansMost: Double? by lazy { houseDay?.mapNotNull { it.usualFanShare ?: it.fanShare }?.maxOrNull() }
    private val CLEAR_C get() = 0.5
    private val bagsByTimes = HashMap<Int, List<Double>?>()
    /** v93: feed poured to date against what birds eat to reach today's weight (1.00 = as the breeds) */
    val feedForWeight: Double? by shared({ it.feedForWeight }) {
        // v95: up to the last day whose feed is entered, at that day's weight (a day not entered yet is not a day without feed)
        val last = rows.filter { it.dayNumber in 1..day && usedKg(it) > 0 }.maxByOrNull { it.dayNumber } ?: return@shared null
        val poured = rows.filter { it.dayNumber in 1..last.dayNumber }.sumOf { usedKg(it) }
        val birds = (last.inHouse + last.mortality / 2.0).takeIf { it > 0 } ?: return@shared null
        com.example.flock.domain.FeedDecision.forWeight(poured * 1000 / birds, if (last.dayNumber == day) bw else weightOf(last))
    }
    /** v93: yesterday's water to feed, and whether it fell below the flock's own recent ratio */
    // (both entered with the next day's entry, like the feed: a row's water and feed are the day before's)
    /**
     * v122: the feed ladder: each hour of the day, the day's bags ÷ 24 × the feed factor of that hour's air (BirdEnvironment.feedFactor
     * of felt − target: −1.5 % a °C from 2 °C over, −3.5 % a °C past 8 °C over, +1 % a °C from 2 °C under, to +10 %). The air is the
     * house sensors' where they read (measured, else expected from the last days), otherwise the house worked out from the weather.
     * Shown, not applied: the bags stay those of the weight, the curves and the feeding checks (v97).
     */
    class LadderHour(val h: Int, val sensorC: Double?, val measured: Boolean, val weatherC: Double?, val targetC: Double,
                     /** felt − target, °C, from the sensors when they read, else the weather */ val overC: Double?, val factor: Double, val bags: Double)
    val ladder: List<LadderHour>? by lazy {
        if (dayBags <= 0 || (houseDay == null && env == null)) return@lazy null
        val base = dayBags / 24
        (0..23).map { h ->
            val hd = houseDay?.getOrNull(h)
            val w = env?.at(h)
            val over = if (hd != null) houseFelt(h)?.minus(targetAt(h)) else w?.r?.heatLoadC
            val f = over?.let { com.example.flock.domain.BirdEnvironment.feedFactor(it) } ?: 1.0
            LadderHour(h, hd?.houseC, hd?.measured == true, w?.air?.tempC, targetAt(h), over, f, base * f)
        }
    }

    /**
     * v123: a flock week k: days 7(k−1)+1 … 7k (the last one so far up to the day shown). The weight runs from the row that starts it to
     * the row that ends it, at the hour of the first feeding (FlockCalc), and the feed, deaths and water are the rows after the start up to
     * the end (FeedBagsUsed of row N is day N−1's) — the same days for both, so the week's FCR is feed ÷ the kilos grown in it.
     */
    class WeekSum(val k: Int, val from: Int, val to: Int, val full: Boolean,
                  val endG: Double?, val endCom: Double?, val endIdeal: Double, val weighed: Boolean,
                  val gainG: Double?, val gainCom: Double?, val gainIdeal: Double,
                  val deaths: Int?, val deathsCom: Double, val deathsPct: Double?, val feedG: Double?, val feedCom: Double?, val feedIdeal: Double,
                  val bags: Double?, val waterL: Double?, val waterPerKg: Double?, val fcr: Double?, val fcrCom: Double?, val fcrIdeal: Double, val cumFcr: Double?) {
        val days get() = to - from + 1
    }
    /** the bird's weight at row [n] at the hour of the day's first feeding (null: no row) */
    private fun feedHourBw(n: Int): Double? = if (n <= 0) (byDay[0]?.let { weightOn(it) } ?: CompanyStandard.CHICK_G)
        else byDay[n]?.let { PhysiologicalEngine.bwFromDay(it.weightAge, breed) }
    fun weekSum(k: Int): WeekSum {
        val a = 7 * (k - 1); val b = min(7 * k, day); val rowsIn = (a + 1..b).mapNotNull { byDay[it] }
        val wa = feedHourBw(a); val wb = feedHourBw(b)
        val gain = if (wa != null && wb != null) wb - wa else null
        val deaths = if (rowsIn.isEmpty()) null else rowsIn.sumOf { it.mortality }
        val fed = (a + 1..b).mapNotNull { n -> byDay[n]?.let { r -> val kg = usedKg(r); val live = eatersOn(n - 1); if (kg > 0 && live != null) kg * 1000 / live else null } }
        val feedKg = rowsIn.sumOf { usedKg(it) }
        val water = rowsIn.mapNotNull { it.waterMeterL?.takeIf { w -> w > 0 } }
        // the kilos grown: the birds in the house at the end and those lifted in the week, less the birds at the start
        val liftKg = rowsIn.sumOf { it.weightLifted.coerceAtLeast(0.0) }
        val grownKg = if (wa != null && wb != null) (bookLiveOn(b).coerceAtLeast(0) * wb + 0.0) / 1000.0 + liftKg - bookLiveOn(a).coerceAtLeast(0) * wa / 1000.0 else null
        val bwI = { n: Int -> PhysiologicalEngine.bwFromDay(n.toDouble(), breed) }
        val comFeed = (a + 1..b).sumOf { CompanyStandard.feedEntered(it) ?: 0.0 }.takeIf { it > 0 }
        val idealFeed = (a + 1..b).sumOf { PhysiologicalEngine.dailyFeedFromDay(it.toDouble(), breed) }
        val comGain = if (b > a) comBw(b) - comBw(a) else null
        return WeekSum(k, a + 1, b, b == 7 * k, wb, CompanyStandard.bw(b), bwI(b), byDay[b]?.avgWeight != null,
            gain, comGain, bwI(b) - bwI(a),
            deaths, entryBirds * (CompanyStandard.cumMortPct(b) - CompanyStandard.cumMortPct(a)) / 100.0, deaths?.let { it * 100.0 / bookLiveOn(a).coerceAtLeast(1) },
            if (fed.isEmpty()) null else fed.sum(), comFeed, idealFeed,
            rowsIn.sumOf { it.feedBagsUsed }.takeIf { it > 0 }, if (water.isEmpty()) null else water.sum(),
            if (water.isEmpty() || feedKg <= 0) null else water.sum() / feedKg,
            if (grownKg != null && grownKg > 0 && feedKg > 0) feedKg / grownKg else null,
            if (comFeed != null && comGain != null && comGain > 0) comFeed / comGain else null,
            idealFeed / (bwI(b) - bwI(a)).coerceAtLeast(1.0), byDay[b]?.fcr)
    }
    /** v123: the week the day shown is in */
    val weekNo: Int get() = max(1, (day + 6) / 7)
    val week: WeekSum by lazy { weekSum(weekNo) }
    val weeks: List<WeekSum> by shared({ it.weeks }) { (1..weekNo).map { weekSum(it) } }
    val waterRatioY: Double? get() = com.example.flock.domain.FeedDecision.waterRatio(e.waterMeterL, usedKg(e))
    /** v140: the same against the flock's last days (1: as usual); null: not enough water entered */
    val waterAgainstUsual: Double? get() = waterRatioY?.let { w -> (day - 5 until day).mapNotNull { dd -> byDay[dd]?.let { r -> com.example.flock.domain.FeedDecision.waterRatio(r.waterMeterL, usedKg(r)) } }
        .takeIf { it.size >= 3 }?.sorted()?.let { w / it[it.size / 2] } }
    val waterLowY: Boolean get() = com.example.flock.domain.FeedDecision.waterLow(waterRatioY,
        (day - 5 until day).mapNotNull { dd -> byDay[dd]?.let { r -> com.example.flock.domain.FeedDecision.waterRatio(r.waterMeterL, usedKg(r)) } })
    /** v76: the day's bags are the bags needed ([needBags]) — one number for the pour, the feedings, the lines and the pans. */
    // v96: or the bags the farm set on the slider for this day: the feedings, lines, pans and times follow them
    val bagsPicked: Double? get() = feedChoice.bags?.takeIf { feedChoice.bagsDay == day && it > 0 }
    val dayBags: Double get() = bagsPicked ?: needBags
    /** v114: the bags of the feedings loaded so far, as entered; null: none yet, or one without its bags */
    val loadedSum: Double? get() = poured.takeIf { it.isNotEmpty() && it.all { p -> p.second != null } }?.sumOf { it.second!! }
    /** v114: the day's feed is loaded: every feeding of the plan, or its bags (the plan adds no feeding for a quarter bag) */
    val allLoaded: Boolean get() = loadedSum?.let { poured.size >= feedings || it >= dayBags - 0.25 } == true
    /**
     * v114: the day's bags for every total (bags, kg, g a bird): what was loaded once it all is, the plan's until then.
     * [dayBags] stays the plan: the pans were set for it and do not move after the feed is in.
     */
    val totalBags: Double get() = if (allLoaded) loadedSum!! else dayBags

    // ------------------------------- lifting: where the flock's meat is -------------------------------
    /** The meat balance for every day: lifted, live, dead; FCR on what was produced; both cFCRs. */
    val massByDay: Map<Int, com.example.flock.data.FlockCalc.Mass> by shared({ it.massByDay }) {
        if (flock == null) emptyMap() else FlockSums.mass(flock, farm, sortedRows, kgMap)
    }
    val mass: com.example.flock.data.FlockCalc.Mass? get() = massByDay[day]
    /** The flock's average for the birds in the house now: after any lifting today. */
    val bwNow: Double get() = mass?.avgAfterKg?.let { it * 1000 } ?: bw
    /** This day's liftings one by one (v59: a truck or a lap each; a day lifted before laps were kept is one). */
    val lapsToday: List<com.example.flock.data.LiftLap> = e.lapsShown(try { java.time.ZoneId.of(farm.timeZone) } catch (ex: Exception) { java.time.ZoneId.systemDefault() })
    /** The hour (farm time) the day's last lifting was loaded; null: no lifting this day. */
    val liftHour: Double? = lapsToday.lastOrNull()?.hour
    /**
     * Whether this day's lifting is over by [hourOfDay] (v57): before it the house holds the birds as weighed that
     * morning; from it, the birds left and their average. Always true on a day without a lifting.
     */
    fun liftedBy(hourOfDay: Double): Boolean = liftHour?.let { hourOfDay >= it } ?: true
    /** Birds and kilos gone on the trucks today by [hourOfDay]. */
    fun liftedCountBy(hourOfDay: Double): Int = lapsToday.filter { it.hour <= hourOfDay }.sumOf { it.birds }
    fun liftedKgBy(hourOfDay: Double): Double = lapsToday.filter { it.hour <= hourOfDay }.sumOf { it.kg }
    /** Reception (transit) deaths as a share of the birds placed; and all deaths with them. */
    val receptionPct: Double? = if (placed > 0) reception * 100.0 / placed else null
    val mortWithReceptionPct: Double? = if (placed > 0) (mortTD + reception) * 100.0 / placed else null

    // ------------------------------- the floor: density, walking, barricade or pans, feedings -------------------------------
    /** The floor, pans and feedings for today (first principles, see [com.example.flock.domain.SpacePlan]). */
    val space: com.example.flock.domain.SpacePlan.Out = spaceFor(dayBags)
    private fun spaceFor(bags: Double): com.example.flock.domain.SpacePlan.Out = com.example.flock.domain.SpacePlan.plan(com.example.flock.domain.SpacePlan.In(
        live = live, avgKg = bwNow / 1000.0, day = day, houseLenFt = farm.usableLengthFt, widthFt = farm.usableWidthFt,
        areaFt2 = areaInUseFt2, penFt = e.broodingLength?.takeIf { it > 0 && it < farm.usableLengthFt }
            ?: rows.filter { it.dayNumber <= day }.lastOrNull { it.broodingLength != null }?.broodingLength?.takeIf { it > 0 && it < farm.usableLengthFt },
        feederLines = feederLines, pansPerLine = pansPerLine, panSpacingFt = panSpacingFt, lineStartFt = lineStartFt,
        feederGapFt = feederGapFt, drinkerGapFt = farm.usableWidthFt / max(1, drinkerLinesN),
        capKgM2 = farm.densityCapDefault, hotC = hotC, coolC = coolC, lifted = liftTD > 0,
        dayBags = bags, bagsFullLine = bagsFullLine, birdsPerPanMax = birdsPerPanMax, feedingsWanted = feedingsWanted,
        penStartFt = penStartFt, bagsShutLine = bagsTubeLine, even = true, reach = reachShare))
    /**
     * The ideal floor today, ft of house (v59): the brooding plan's while the chicks are small (a part of the house growing
     * to all of it by day 11), then the whole house, and once birds are lifted the floor that holds those left at the comfortable
     * density (v95: before, that floor from day 11 on — 60 ft for a whole flock of 400 g birds).
     */
    val idealFloorFt: Double = (if (day <= 10) PhysiologicalEngine.computeAreaAndDensity(live, bwNow / 1000.0, farm.usableLengthFt, farm.usableWidthFt,
            farm.broodDensity, farm.densityCapDefault, day, null).occupiedFt2
            else if (liftTD <= 0) farm.usableLengthFt * max(1.0, widthInUseFt) else space.needFt2 * live)   // needFt2 is the floor one bird needs
        .let { it / max(1.0, widthInUseFt) }.coerceIn(10.0, max(10.0, farm.usableLengthFt))
    /** The way the floor is set once the birds are grown or lifted (null: a young flock, the feed plan below decides). */
    val floorPlan: com.example.flock.domain.SpacePlan.Option? = if (space.young) null else space.options[space.best]
    /**
     * v86: the checks due by the birds' age today ([com.example.flock.domain.FarmChecks]): nipple line height and pressure, the
     * feeder line, the brooding length, flushing the nipple lines, raking.
     */
    val checksByAge: List<com.example.flock.domain.FarmChecks.Check> by lazy {
        val y = (day - 1).coerceAtLeast(0).toDouble()
        val bwY = rows.firstOrNull { it.dayNumber == day - 1 }?.let { weightOn(it) } ?: bw
        com.example.flock.domain.FarmChecks.byAge(com.example.flock.domain.FarmChecks.Day(
            day = day,
            nippleIn = drinkerHtIn, nippleInY = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_DRINKERHT_BY_AGE, y),
            pressureIn = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_WATERLINE_BY_AGE, day.toDouble()),
            pressureInY = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_WATERLINE_BY_AGE, y),
            breastCm = breastCm(bw), breastCmY = breastCm(bwY), panLipCm = farm.panLipCm,
            floorFt = barricadeFtNow - penStartFt, idealFloorFt = idealFloorFt, houseFt = farm.usableLengthFt,
            litterMoistPct = runCatching { litterOf(this, 12).moisturePct }.getOrNull(), litterMoistMax = com.example.flock.domain.Litter.MOIST_MAX))
    }
    /** v86: the day's important alerts as checks after the entry (weight, mortality, feed …) and at midday (air, litter, gas) */
    val checksAll: List<com.example.flock.domain.FarmChecks.Check> get() {
        fun of(t: Topic, w: com.example.flock.domain.FarmChecks.When) = alerts[t].orEmpty().filter { it.level >= 2 }.mapIndexed { i, a ->
            com.example.flock.domain.FarmChecks.Check("alert_${t.name}_$i", a.name ?: a.text, w, a.level, a.act ?: a.text, a.value, a.unit, a.dec,
                a.ref, a.refName, a.icon?.name ?: "CHECK")
        }
        return of(Topic.BIRDS, com.example.flock.domain.FarmChecks.When.AFTER_ENTRY) + of(Topic.FEED, com.example.flock.domain.FarmChecks.When.AFTER_ENTRY) +
            of(Topic.VENT, com.example.flock.domain.FarmChecks.When.MIDDAY) + of(Topic.ENV, com.example.flock.domain.FarmChecks.When.MIDDAY)
        // v132: the checks by age (nipple line, feeder line, flushing, raking) are no longer asked
    }

    /** The floor plan's pans as a series over the floor it uses. */
    private fun patternOf(o: com.example.flock.domain.SpacePlan.Option): PanPattern {
        val open = (0 until o.pansInPen).filter { com.example.flock.domain.PanSeries.isOn(it, o.on, o.off) }
        val cell = feederGapFt * (o.on + o.off) * panSpacingFt / o.on
        val first = if (o.penStartFt <= lineStartFt) 0 else ceil((o.penStartFt - lineStartFt) / panSpacingFt).toInt().coerceIn(0, pansPerLine - 1)
        return PanPattern(o.on, o.off, open.size, open.lastOrNull()?.let { it + first } ?: -1, o.walkM, o.birdsPerPan, cell, cell * live / max(1.0, o.areaFt2),
            first, o.pansInPen)
    }

    /**
     * One way to feed the day's bags: [feedings] a day, the same pour on every line each time, and the
     * most open safe series whose open pans that pour fills all the way to the last one (3 % slack for
     * the "3–3.3 bags a line" spread).
     */
    data class FeedOption(
        val feedings: Int, val bagsPerFeeding: Double, val bagsPerLine: Double, val kgPerLine: Double,
        val canFill: Double, val pattern: PanPattern, val safe: Boolean, val adLib: Boolean,
        /** v78: too few bags for this many feedings by the feeder lines: poured by hand into the most pans it fills */
        val manual: Boolean = false
    ) {
        /** v100: the pans on in the whole house, over [lines] feeder lines */
        fun pansOn(lines: Int) = pattern.openPerLine * lines
        /** Share of the open pans the pour fills (100 % = feed reaches the last open pan). */
        val fillPct get() = if (pattern.openPerLine > 0) min(100.0, canFill / pattern.openPerLine * 100) else 0.0
        /** Share of the pour that lands in the open pans at once; the rest waits in the hopper. */
        val usePct get() = if (canFill > 0) min(100.0, pattern.openPerLine / canFill * 100) else 0.0
    }
    /**
     * the ★ split (set up last) sizes the smallest pour. v139: whatever rests on these is worked out when asked for, not while the day is
     * being set up: asked then, they were kept with an even split (v129–v138: pans on the 2 ×/3 ×/4 × options, and the ★, for another split).
     */
    val feedOptions: List<FeedOption> by lazy { feedOptionsFor(dayBags) }
    /** v107: the same for any number of bags (the pattern glance): the day itself is not touched */
    fun feedOptionsFor(bags: Double): List<FeedOption> {
        val floorPlan = if (space.young) null else (if (bags == dayBags) space else spaceFor(bags)).let { it.options[it.best] }
        val planPattern = floorPlan?.let { patternOf(it) }
        return if (floorPlan != null && planPattern != null) {
        // grown or lifted: the floor plan's pans; a number of feedings is safe when each pour reaches the last open pan
        // v145: one a day stays offered while the farm has it picked (the plan may now want 2 at the same bags)
        (if (floorPlan.feedings == 1 || feedChoice.times == 1) 1..4 else 2..4).map { n ->
            val perLine = smallestPour(bags, n) / feederLines
            val can = pansFilledBy(perLine)
            // v145: safe when the smallest pour gets to the last open pan with 95 % in (LineReach.IN_MOST), as each feeding's pans are judged
            FeedOption(n, bags / n, perLine, perLine * bagKg, can, planPattern, perLine * feederLines >= bagsToReach(planPattern.openPerLine, com.example.flock.domain.LineReach.IN_MOST) - com.example.flock.domain.SpacePlan.HALF_BAG, false)
        }
    } else {
        // v78: by hand, the most pans a pour of [n] a day serves (no tube to fill), else one in every few — never all shut
        fun byHand(n: Int): FeedOption {
            val perLine = smallestPour(bags, n) / feederLines
            // v95: shared by the trays on the floor and the pans, at least [PanSpace.LEAST_KG] in each: the most pans it reaches,
            // so the fewest birds to a feeder (before: only pans filled to their level, as few and as crowded as the lines')
            val trays = ceil(farm.manualFeeders * trayKeepFrac).toInt()
            val hand = max(1.0, (perLine * feederLines * bagKg / com.example.flock.domain.PanSpace.LEAST_KG - trays) / feederLines)
            val k = kotlin.math.floor(hand).toInt()
            val p = patterns.filter { it.openPerLine in 1..k }.maxByOrNull { it.openPerLine } ?: spreadOf(k)
            val q = p.copy(birdsPerPan = panBirds.toDouble() / (feederLines * p.openPerLine + trays))
            return FeedOption(n, bags / n, perLine, perLine * bagKg, hand, q, false, false, manual = true)
        }
        // v82: the auto feeder 2, 3 and 4 times, each with the most safe pans its pour reaches (or, when none is safe, the
        // most pans it reaches, marked not safe); and by hand as often as the age wants — both always offered
        val byLines = (2..4).map { n ->
            val perLine = smallestPour(bags, n) / feederLines
            val can = pansFilledBy(perLine)
            // v113: 90 % of it in at the sensor; when that is too few pans for these birds, the fewest that do, as long as it still gets there
            val p = patterns.filter { safe(it) && it.openPerLine <= can + 1e-6 }.maxByOrNull { it.openPerLine }
                ?: patterns.filter { safe(it) }.minByOrNull { it.openPerLine }?.takeIf { bagsToReach(it.openPerLine, com.example.flock.domain.LineReach.IN_MOST) <= perLine * feederLines + 1e-6 }
            if (p != null) FeedOption(n, bags / n, perLine, perLine * bagKg, max(can, p.openPerLine.toDouble()), p, true, p.off == 0 && can >= pansInArea)
            else {
                val q = patterns.filter { it.openPerLine in 1..max(1, kotlin.math.floor(can + 1e-6).toInt()) && (it.off > 0 || can >= pansInArea) }
                    .maxByOrNull { it.openPerLine } ?: spreadOf(max(1, kotlin.math.floor(can).toInt()))
                FeedOption(n, bags / n, perLine, perLine * bagKg, can, q, false, false)
            }
        }
        // v83: by hand 2, 3 and 4 times too — the farm picks
        byLines + (2..4).map { byHand(it) }
    }
    }
    /** v107: the fewest bags (half bags) from which [times] feedings are good for these birds: the pans reached, not crowded, not too far; null: none up to twice the most they take */
    fun leastGoodBags(times: Int, hand: Boolean): Double? {
        var least: Double? = null; var b = Math.floor(feedMaxBags * 4) / 2
        while (b >= 0.5) { val o = feedOptionsFor(b).firstOrNull { it.feedings == times && it.manual == hand } ?: return null
            if (notGood(o)) break; least = b; b -= 0.5 }
        return least
    }
    /** v78: a young flock whose bags are too few to run the lines as often as the age needs: fed by hand (v82: the plan's pick) */
    val manualFeeding: Boolean get() = floorPlan == null && chosen.manual
    /** v106: the feeder lines don't do with this option (the chips name its pans in red; before, "71 a pan" stood beside "356 pans") */
    fun notGood(o: FeedOption): Boolean = autoWhyNot(o) != null
    /** v82: why an auto option is not safe: the walk even with every pan on, or the bags too few for the pans the birds need */
    fun autoWhyNot(o: FeedOption): String? = if (o.safe) null
        else if (o.manual) (if (com.example.flock.domain.PanSpace.crowded(o.pattern.birdsPerPan, bw)) Fmt.i(o.pattern.birdsPerPan.roundToInt()) + " a pan" else null)
        else if (!linesReachAll) "too far"
        else if (com.example.flock.domain.PanSpace.crowded(o.pattern.birdsPerPan, bw)) Fmt.i(o.pattern.birdsPerPan.roundToInt()) + " a pan" else "too few bags"
    /**
     * v95: the lines can't feed these birds well however often they run (2, 3 or 4 times): too far to walk, or the bags fill so
     * few pans that more than the limit + 5 % share one. Or the farm picked an auto feeding that does.
     */
    val handBetter: Boolean get() = floorPlan == null && (feedOptions.none { it.safe && !it.manual } || (!chosen.manual && !chosen.safe))
    fun handBetter(o: FeedOption): Boolean = floorPlan == null && (feedOptions.none { it.safe && !it.manual } || (!o.manual && !o.safe))
    /**
     * The plan's own pick (★, v83), used until the farm picks: the safe auto option with the most pans open (fewer feedings
     * on a tie); no safe auto option, by hand, as often as the age wants without crowding a feeder (2–4). v82 took as many feedings as the age wanted
     * first, which gave 4 × on day 5 with 3 of 7 pans on where 2 × kept 7 on · 1 off.
     */
    val recommendedOption: Int by lazy { if (floorPlan != null) feedOptions.indexOfFirst { it.feedings == floorPlan.feedings }.coerceAtLeast(0)
        else if (feedOptions.none { it.safe && !it.manual })
            // v95: as often as the age wants, as long as no feeder is crowded; if every one is, the least crowded
            feedOptions.indices.filter { feedOptions[it].manual }.let { h ->
                h.filter { feedOptions[it].feedings <= feedingsWanted && !com.example.flock.domain.PanSpace.crowded(feedOptions[it].pattern.birdsPerPan, bw) }
                    .maxByOrNull { feedOptions[it].feedings } ?: h.minByOrNull { feedOptions[it].pattern.birdsPerPan } ?: 0 }
        else feedOptions.indices.filter { feedOptions[it].safe && !feedOptions[it].manual }.sortedWith(compareBy<Int>(
        { -feedOptions[it].pattern.openPerLine },
        { feedOptions[it].feedings }
    )).first() }
    /** v83: the farm's pick (by hand or auto, times a day), kept from day to day; the plan's until the farm picks */
    val pickedOption: Int by lazy {
        val c = feedChoice
        if (c.hand == null && c.times == null) return@lazy recommendedOption
        val rec = feedOptions[recommendedOption]
        val hand = (c.hand ?: rec.manual) && feedOptions.any { it.manual }
        val times = c.times ?: rec.feedings
        feedOptions.indexOfFirst { it.manual == hand && it.feedings == times }.takeIf { it >= 0 }
            ?: feedOptions.indexOfFirst { it.manual == hand }.takeIf { it >= 0 } ?: recommendedOption
    }
    /** the option the farm feeds by (v83: the farm's pick) */
    fun choiceOf(i: Int): FeedChoice = feedOptions[i.coerceIn(0, feedOptions.size - 1)].let { feedChoice.copy(hand = it.manual, times = it.feedings, at = feedChoice.at?.takeIf { a -> a.size == it.feedings }) }
    val chosen: FeedOption by lazy { feedOptions[pickedOption] }

    // ------------------------------- v116: each feeding its own pans; what is left of the day, the farm's way -------------------------------
    /**
     * v116: the pans for one feeding of [bags] (all lines) by the feeder lines: the most pans, safe for these birds, with 90 % of it in when
     * the feed reaches the sensor (the rest the hopper gives once the sensor clears); too few for that, the fewest safe pans as long as 95 %
     * gets there; null: so few bags can't feed these birds by the lines. Grown or lifted birds: the floor plan's pans.
     */
    fun panFor(bags: Double): PanPattern? = floorPlan?.let { patternOf(it) }
        ?: patterns.filter { safe(it) && bagsToReach(it.openPerLine) <= bags + 1e-6 }.maxByOrNull { it.openPerLine }
        ?: patterns.filter { safe(it) }.minByOrNull { it.openPerLine }?.takeIf { bagsToReach(it.openPerLine, com.example.flock.domain.LineReach.IN_MOST) <= bags + 1e-6 }
    /** v116: the least one feeding by the lines takes for these birds (the fewest safe pans, 95 % in); null: no pans safe */
    val leastFeedingBags: Double? get() = patterns.filter { safe(it) }.minByOrNull { it.openPerLine }?.let { bagsToReach(it.openPerLine, com.example.flock.domain.LineReach.IN_MOST) }
    /** v118: the bags a line takes in one feeding: the least that feeds these birds by the line, the most that fills it with every pan on */
    val lineLeastBags: Double? get() = leastFeedingBags?.let { it / max(1, feederLines) }
    val lineMostBags: Double get() = bagsFullLine

    /**
     * v82, what decides the feedings and the pans (the plan chart): the day's bags fill [budget] pans a line a day (once the
     * tube is full), so pans open × feedings = [budget]; the pans may not fall below [minPansPerPan] (birds a pan within
     * [birdsPerPanMax]) nor [minPansWalk] (the walk within [ALLOWED_TRAVEL_M]) nor rise past the floor's [pansInArea].
     * [bestFeedings] = the most feedings the bags carry with the pans still safe.
     */
    val planBudget: Double get() = pansFilledBy(dayBags / max(1, feederLines))
    val minPansPerPan: Int get() = ceil(panBirds / (max(1, feederLines) * birdsPerPanMax * (1 + com.example.flock.domain.PanSpace.OVER)) - 1e-9).toInt()
    val minPansWalk: Int get() = patterns.filter { it.openPerLine > 0 && it.travelM <= walkMaxM }.minOfOrNull { it.openPerLine } ?: Int.MAX_VALUE
    /** the walk can be kept with the lines at all (false in the first days: the lines' gap alone is past the age's limit) */
    val linesReachAll: Boolean get() = minPansWalk != Int.MAX_VALUE
    /** v82: the least feed that fills a line safely: its tube (once) and the fewest safe pans; after the first fill, the pans alone */
    val lineFillLeastBags: Double get() = bagsToReach(minPansSafe) / feederLines
    val feedingLeastBags: Double get() = bagsToReach(minPansSafe) / feederLines
    val minPansSafe: Int get() = max(minPansPerPan, if (linesReachAll) minPansWalk else pansInArea).coerceAtMost(max(1, pansInArea))
    val bestFeedings: Double get() = if (minPansSafe <= 0) 0.0 else planBudget / minPansSafe
    /** The pans open for the feedings picked in the feed card ([pick] = the option's place in [feedOptions]). */
    fun patternFor(pick: Int): PanPattern = feedOptions[pick.coerceIn(0, feedOptions.size - 1)].pattern
    val patternFits: Boolean by lazy { chosen.safe }
    /** First week: trays and paper carry the chicks, pans in the brooding area stay all on. */
    val feedings: Int by lazy { chosen.feedings }
    val feedPattern: PanPattern by lazy { chosen.pattern }
    val planBags: Double = dayBags
    /** The feed the tubes of every feeder line hold (bags): the farm's "pans shut" fill, else worked out from the length. */
    val tubeBagsAll: Double = feederLines * (if (bagsTubeLine > 0) bagsTubeLine else tubeEstimateBags)
    /**
     * v73: bags to pour into the auto feeder today — the day's feed (what the birds eat, as by hand) and the feed that fills
     * the tubes and stays in them, uneaten — in whole bags.
     */
    val autoPourBags: Double get() = if (dayBags <= 0) 0.0 else dayBags + tubeBagsAll
    /** v106: the least and the most birds of the flock's weight take (g a bird, bags): the breeds' curves at that weight, 15 % either side. Before: of its age. */
    val feedMinG: Double get() = feedPlan.minG
    val feedMaxG: Double get() = feedPlan.maxG
    val feedMinBags: Double get() = feedMinG * live / 1000.0 / bagKg
    val feedMaxBags: Double get() = feedMaxG * live / 1000.0 / bagKg
    val bagsPerFeeding: Double by lazy { if (feedings > 0) dayBags / feedings else 0.0 }
    val bagsPerLinePerFeeding: Double by lazy { dayBags / max(1, feedings) / feederLines }
    /** The rounding up to whole bags. */
    val extraBags = planBags - giveBags
    /** Pans one feeding fills per line, and the pans open per line. */
    val pansFilledPerLine by lazy { pansFilledBy(bagsPerLinePerFeeding) }
    val pansOpenPerLine by lazy { max(0, feedPattern.openPerLine) }
    val pansOpen by lazy { pansOpenPerLine * feederLines }
    val birdsPerPan by lazy { if (pansOpen > 0) panBirds.toDouble() / pansOpen else 0.0 }
    val openLenFt = min(lineLenFt, max(0.0, barricadeFtNow - lineStartFt))
    /** Bags that fill every open pan once; what a feeding pours beyond that waits in the hopper. */
    val bagsFillOpen by lazy { bagsToFill(pansOpenPerLine) }
    val hopperBagsPerFeeding by lazy { max(0.0, bagsPerFeeding - bagsFillOpen) }
    val fillsPossible: Double by lazy { if (bagsFillOpen > 0) giveBags / bagsFillOpen else 0.0 }
    val reachOfOpen by lazy { if (pansOpenPerLine > 0) min(1.0, pansFilledPerLine / pansOpenPerLine) else 1.0 }
    val reachFt by lazy { reachOfOpen * (feedPattern.lastIdx + 1) * panSpacingFt }
    fun feedTimesFor(n: Int): List<String> = when (n) {
        1 -> listOf("06:00")
        2 -> listOf("06:00", "17:00")
        3 -> listOf("06:00", "12:00", "18:00")
        4 -> listOf("06:00", "10:00", "14:00", "18:00")
        else -> listOf("06:00", "09:00", "12:00", "15:00", "18:00")
    }
    val feedTimes: List<String> by lazy { feedTimesFor(feedings) }
    /** The feedings' times as the day's model sets them (after lights-on, before lights-off, clear of the hot hours). */
    fun modelFeedTimes(n: Int): List<String> = daySchedule(n).feeds.map { h ->
        val m = (((h % 24) + 24) % 24 * 60).roundToInt().coerceIn(0, 24 * 60 - 1); String.format("%02d:%02d", m / 60, m % 60) }
    // ------------------------------- the farm's day (clock) and feed correction -------------------------------
    /** Outside temperature for each hour of this day: the forecast when it covers the day, else the season's typical day. */
    val dayTemps: List<Double> = run {
        val pts = hourly.filter { it.date == e.date }.associateBy { it.hour }
        if (pts.size >= 24) (0 until 24).map { pts[it]!!.tempC }
        else com.example.flock.domain.DaySchedule.seasonTemps(scenarios.first().outC, scenarios.last().outC)
    }
    /** Tank fills the day's water needs (rounded up), and the refills planned with the farm's multiplier. */
    val waterTanksNeeded: Double get() = if (waterL <= 0) 0.0 else max(1.0, ceil(waterL / tankL))   // v62: an empty house needs none
    val waterRefills: Int get() = (waterTanksNeeded * (if (refillF > 0) refillF else 1.0)).roundToInt().coerceIn(if (waterL <= 0) 0 else 1, 24)
    /** v101: the day's first feeding as entered: the hour it was loaded, and its bags (null: not entered) */
    val loadedH: Double? get() = checkOf(e)?.loadedMin?.let { it / 60.0 }
    val loadedBags: Double? = e.loadedBags()
    /** v110: yesterday's last feeding: its hour and bags as poured, and its pans as entered ("" not yet) */
    val lastNight: Triple<Double, Double?, String>? by lazy { byDay[day - 1]?.let { y -> pouredOf(y).lastOrNull()?.let { (h, b) ->
        val k = pouredOf(y).size; Triple(h, b, if (k == 1) y.firstEmpty() else y.laterEmpties()[String.format("%02d:%02d", (h * 60).roundToInt() / 60, (h * 60).roundToInt() % 60)] ?: "") } } }
    val lastNightFirst: Boolean get() = byDay[day - 1]?.let { pouredOf(it).size == 1 } == true
    /** v102: every feeding poured so far, in order: the hour and the bags (null: not entered); the first is the one loaded */
    val poured: List<Pair<Double, Double?>> by lazy { pouredOf(e) }
    /** v101: the bags of feeding [k] of [n]: those poured as entered, the others share what is left of the day's (v110: by the hours each lasts, [poursAt]) */
    fun bagsOf(k: Int, n: Int): Double {
        bagsByTimes.getOrPut(n) { poursAt(daySchedule(n).feeds) }?.let { return it.getOrElse(k) { 0.0 } }
        val each = if (n > 0) dayBags / n else 0.0
        if (k < poured.size) return poured[k].second ?: each
        val open = n - poured.size
        return if (open <= 0) 0.0 else max(0.0, dayBags - poured.sumOf { it.second ?: each }) / open
    }
    private fun pourShares(n: Int): List<Double>? = if (poured.isEmpty() || dayBags <= 0) null else List(n) { bagsOf(it, n) / dayBags }
    /**
     * the day's first feeding waits at most 2 h after the night's pans ran empty, whatever the hour (v138: before, the day's gap limit,
     * 4 h, and never before 04:00); not before [earliest]: the day's own midnight, or 04:00 when last evening's loading is not entered (v139)
     */
    private fun clampFirst(usual: Double, emptyH: Double, earliest: Double = 0.0): Double =
        min(usual, max(earliest, Math.floor((emptyH + min(maxGapH, com.example.flock.domain.FeedSplit.NIGHT_WAIT_H)) * 4) / 4))
    /** v138: [emptyHours] with the last gap ending at tomorrow's own first feeding ([tomorrowFirst]) when that is the earlier one */
    fun gapsToTomorrow(n: Int, feeds: List<Double>): List<Double> {
        val g = emptyHours(feeds); if (g.isEmpty() || feeds.isEmpty()) return g
        val t = tomorrowFirst(n, feeds, g.last()).first
        return if (t < feeds.first()) g.dropLast(1) + max(0.0, g.last() - (feeds.first() - t)) else g
    }
    /** v138: the pans empty at [nowH] (hours from this day's midnight): since when, and whether it was seen or only expected; null: not empty, or not known */
    fun emptySince(nowH: Double): Pair<Double, Boolean>? {
        val seen: Double?; val out: Double?
        if (poured.isNotEmpty()) { seen = seenEmptyOf(e).lastOrNull(); out = seen ?: pansOutH }
        else { val y = byDay[day - 1] ?: return null; seen = seenEmptyOf(y).lastOrNull(); out = (seen ?: pansOutNightH)?.minus(24) }
        if (out == null || out > nowH) return null
        // long past an expected hour the next loading was most likely just not entered
        return if (seen == null && nowH - out > EXPECTED_FOR_H) null else out to (seen != null)
    }
    private val EXPECTED_FOR_H get() = 4.0
    /** v102: tomorrow's first feeding after [feeds] with the hours empty [lastGap] before today's hour of it: the hour, and the hours empty left */
    fun tomorrowFirst(n: Int, feeds: List<Double>, lastGap: Double): Pair<Double, Double> {
        // v110: the farm's usual hour again, earlier when tonight's pans run out long before it
        if (eatRate != null) { val h = pinnedTimes(n)?.first(); val out = feeds.first() - lastGap; val u = steady(feeds.first()); val t = h ?: if (lastGap > 0) clampFirst(u, out) else u
            return t to (if (lastGap > 0) max(0.0, t - out) else 0.0) }
        pinnedTimes(n)?.first()?.let { return it to max(0.0, lastGap + it - feeds.first()) }
        val t = if (lastGap > 0) clampFirst(feeds.first(), feeds.first() - lastGap) else feeds.first()
        return t to max(0.0, lastGap - (feeds.first() - t))
    }
    /** the hour the day's eating is counted from: a quarter before the first feeding (lights never off), as the plan's lights on */
    private fun dayOn(first: Double) = ((first - 0.25) % 24 + 24) % 24
    /** v99: the farm's own times for [n] feedings (null: not set) */
    fun pinnedTimes(n: Int): List<Double>? = feedChoice.at?.takeIf { it.size == n }
    /**
     * v127: turns at the pan for the feedings at [feeds] of option [o]: for each, whether its feed runs out before every bird had a meal
     * (minutes it lasts, minutes needed; null: fine or not known); and the day's hours with feed in the pans against those needed.
     */
    data class Turns(val short: List<Pair<Double, Double>?>, val feedH: Double?, val needH: Double?)
    fun turns(o: FeedOption, feeds: List<Double>): Turns {
        val outs = emptyProjected(feeds)
        val starts = List(outs.size) { k -> if (k < poured.size) poured[k].first else feeds.getOrNull(k) }
        val bpp = { k: Int -> val b = if (k < poured.size) poured[k].second ?: bagsOf(k, feeds.size) else bagsOf(k, feeds.size)
            (if (o.manual) o.pattern else panFor(b) ?: o.pattern).birdsPerPan }
        val short = outs.mapIndexed { k, out -> val s = starts[k]; if (out == null || s == null) null else {
            val last = (out - s) * 60; val need = com.example.flock.domain.PanSpace.firstTurnMin(bpp(k), bw)
            if (last + 1e-6 < need) last to need else null } }
        val birds = e.inHouse.takeIf { it > 0 }
        val needH = if (birds == null || feedPlan.needKg <= 0) null else com.example.flock.domain.PanSpace.feedHoursNeeded(o.pattern.birdsPerPan, bw, feedPlan.needKg * 1000 / birds)
        val feedH = if (eatRate == null) null else max(0.0, 24 - emptyHours(feeds).sum())
        return Turns(short, feedH, needH)
    }
    /** the hours of the [times] the pans would stand empty in the light before each one, then after the last (v99) */
    fun emptyHours(times: List<Double>): List<Double> = eatRate?.let { r -> poursAt(times)?.let { b -> val t = onwards(times)
        com.example.flock.domain.FeedSplit.emptyHours(t, t[0] + 24, b, r, seenEmptyOf(e), checkOf(e)?.stillFull == true) } } ?: checkOf(e).let { c -> com.example.flock.domain.DaySchedule.emptyHours(times, if (times.isEmpty()) 5.0 else dayOn(times.first()), lightH, if (feedPlan.needKg > 0) dayBags * bagKg / feedPlan.needKg else 1.0, pourShares(times.size),
        c?.emptyMin?.let { it / 60.0 }, c?.stillFull == true) }
    /**
     * v129: the ★ day at [times], with nothing entered counted: each feeding's bags by the night-first split and the hours its pans
     * then stand empty before the next (as [emptyHours]: the first is before the first feeding). Null: no speed yet.
     */
    /**
     * v129: the bags that keep feed in the pans from [h] (hour of the day) until the heat starts (the no-feed hours, else the warm
     * ones), by the flock's speed: (the heat's hour, bags). For a feeding loaded in the night (18 Dec: 13 | 13 ran out at 01:50 and
     * the farm loaded again at 02:30). Null: no heat today, or the heat is past.
     */
    fun bagsUntilHeat(h: Double): Pair<Double, Double>? {
        val z = noFeed ?: warmHours ?: return null
        val r = eatRate ?: eatRateAm ?: if (needBags > 0) { _: Double -> needBags / 24 } else return null
        val from = ((h % 24) + 24) % 24; val to = if (z.from > from + 0.25) z.from else return null
        return z.from to com.example.flock.domain.FeedSplit.eaten(from, to, r)
    }
    fun idealDay(times: List<Double>): Pair<List<Double>, List<Double>>? {
        val r = eatRateAm ?: eatRate ?: return null
        if (dayBags <= 0 || times.size < 2) return null
        val t = onwards(times)
        val b = com.example.flock.domain.FeedSplit.pours(t, t[0] + 24, dayBags, r, noFeedAm, maxGapH, splitLeast(dayBags, t.size))
        return b to com.example.flock.domain.FeedSplit.emptyHours(t, t[0] + 24, b, r)
    }
    /** v137: worked out once for each number of feedings (asked for dozens of times a page); not kept while the page's numbers are being set up */
    fun daySchedule(feedings: Int, own: Boolean = true): com.example.flock.domain.DaySchedule.Plan {
        val c = if (autoBusy) null else schedules
        return c?.get(feedings to own) ?: daySchedule0(feedings, own).also { if (!autoBusy) c?.put(feedings to own, it) }
    }
    private fun daySchedule0(feedings: Int, own: Boolean) = com.example.flock.domain.DaySchedule.plan(
        com.example.flock.domain.DaySchedule.Inputs(lightH, dayOn(loadedH ?: (if (own) pinnedTimes(feedings)?.first() else null) ?: firstH), feedings, waterRefills, dayTemps, hotHours,
            maxGapH, if (own) pinnedTimes(feedings) else null,
            loadedH, if (dayBags > 0) loadedBags?.let { it / dayBags } else null, checkOf(e)?.emptyMin?.let { it / 60.0 },
            later = poured.drop(1).map { (h, b) -> h to b?.let { if (dayBags > 0) it / dayBags else null } }, ownToday = feedChoice.atDay == day, over = houseOver, cool = coolHours, noFeed = noFeed,
            fixed = eatRate?.let { r -> if (dayBags <= 0) null else timesBySpeed(feedings, own, r) }))
    /** v102: the house's target: the controller's when it is read, else the programme's */
    fun targetAt(h: Int): Double = houseDay?.getOrNull(h)?.targetC ?: e.tempIdeal
    /** v106: the house the feeding times rest on: the last 3 days at that hour, nothing of today, so the times do not move with each reading or forecast */
    /**
     * v128: the day's heat hour by hour for the feed bar: the house (sensors' usual hour, else worked out from the weather; [measured]),
     * outside, the target ± the programme's band, and the temperature these birds pant at (by weight and that hour's humidity; from day 21).
     */
    /** the pant line is drawn from day 14, when the house target has come down under it (the feedings dodge the heat from day 21) */
    val HOT_LINE_DAY = 14
    data class HeatHour(val hour: Int, val houseC: Double?, val measured: Boolean, val outC: Double?, val lo: Double, val hi: Double, val hotC: Double?)
    val heatHours: List<HeatHour> by shared({ it.heatHours }) {
        val band = max(0.5, (e.tempMax - e.tempMin) / 2)
        (0..23).map { h -> val hd = houseDay?.getOrNull(h); val ev = env?.hours?.firstOrNull { it.hour == h }
            val house = hd?.let { it.usualC ?: it.houseC } ?: ev?.air?.tempC
            val rh = hd?.let { it.usualRh ?: it.rh } ?: ev?.air?.rhPct ?: 60.0
            val t = usualTarget(h)
            HeatHour(h, house, hd?.measured == true, hd?.outC ?: ev?.outC, t - band, t + band,
                if (day >= HOT_LINE_DAY) com.example.flock.domain.HouseDay.hotC(bw, rh) else null) }
    }
    private fun usualFelt(h: Int): Double? = houseDay?.getOrNull(h)?.let { com.example.flock.domain.FeedDecision.feltC(it.usualC ?: it.houseC, it.usualRh ?: it.rh) }
    private fun usualTarget(h: Int): Double = houseDay?.getOrNull(h)?.usualTargetC ?: targetAt(h)
    /** the house at an hour as the birds feel it (measured or expected; null: no readings) */
    fun houseFelt(h: Int): Double? = houseDay?.getOrNull(h)?.let { com.example.flock.domain.FeedDecision.feltC(it.houseC, it.rh) }
    val correction = com.example.flock.domain.FeedCorrection.advise(day, if (e.sampleEntered) bw else null, bwCom, e.fcr, fcrCom)
    val correctedBags: Double get() = if (correction.pct == 0.0) dayBags else dayBags * (1 + correction.pct / 100)

    /** Ross: let birds clear the pans once a day from day 10–12 — only workable once a day's ration can refill the empty lines. */
    val cleanOutOk by lazy { day >= 10 && giveBags >= bagsFillOpen }

    // ------------------------------- first week equipment -------------------------------
    val chicksPlaced = entryBirds
    /** Ross: feeder trays 1 per 100 chicks; mini drinkers 12 per 1,000 chicks. */
    val traysIdeal = ceil(chicksPlaced / 100.0)
    val miniDrinkersIdeal = ceil(chicksPlaced * 12.0 / 1000.0)
    /** Estimated breast height (cm): ~4.0 cm for a 40 g chick, scaling with weight^(1/3). */
    fun breastCm(g: Double) = 4.0 * Math.cbrt(max(g, 30.0) / 40.0)
    val breastNowCm = breastCm(bw)
    /** First day the birds' breast reaches the pan lip (company curve weights). */
    val panReachDay: Int get() = (0..14).firstOrNull { d -> breastCm(CompanyStandard.bw(d) ?: w0) >= farm.panLipCm } ?: 14
    /** Share of trays to keep: all until day 3 (and until birds reach the pans), then out over ~3 days; none from day 7. */
    val trayKeepFrac: Double get() = run {
        val start = max(4, panReachDay)
        val end = max(7, start + 3)
        when {
            day < start -> 1.0
            day >= end -> 0.0
            else -> 1.0 - (day - start + 1).toDouble() / (end - start + 1)
        }
    }
    val traysKeepIdeal = ceil(traysIdeal * trayKeepFrac)
    val traysKeepYours: Double get() = ceil(farm.manualFeeders * trayKeepFrac)
    /** Ross: supplementary drinkers for the first 3 days. */
    val drinkerKeepFrac = when { day <= 3 -> 1.0; day == 4 -> 0.5; else -> 0.0 }
    /** Ross: feed on paper covering ≥ 70 % of the brooding area; paper out by the end of day 4. */
    val paperFt2 = if (day <= 4) 0.70 * (if (e.occupiedFt2 > 0) e.occupiedFt2 else houseFloorFt2) else 0.0
    val nipples = farm.nipplesPerLine * max(1, farm.drinkerLines)
    val birdsPerNipple: Double? = if (nipples > 0) live.toDouble() / nipples else null
    /** Ross: 10–12 birds per nipple while brooding, 12 below 3 kg, 9 above 3 kg. */
    val birdsPerNippleMax = when { day <= 10 -> 12.0; bw > 3000 -> 9.0; else -> 12.0 }
    /** Ross nipple flow guide, mL/min by age. */
    val nippleFlow: Pair<Double, Double> = when {
        day <= 7 -> 20.0 to 29.0
        day <= 14 -> 30.0 to 39.0
        day <= 21 -> 40.0 to 49.0
        day <= 28 -> 50.0 to 69.0
        else -> 70.0 to 100.0
    }

    // ------------------------------- the walk to feed and water -------------------------------
    /** How far a bird should walk at this age: safe, and the most (see [com.example.flock.domain.Travel]). */
    val walkLimits: com.example.flock.domain.Travel.Limits = com.example.flock.domain.Travel.limits(day)
    private val floorInUseM2 = areaInUseFt2 / 10.7639
    /** Trays and chick drinkers still on the floor (they count while the chicks have them). */
    val traysOnFloor: Int = traysKeepYours.toInt()
    val chickDrinkersOnFloor: Int = ceil(farm.manualDrinkers * drinkerKeepFrac).toInt()
    /** Drinker line to drinker line (ft) and nipple to nipple (m). */
    val drinkerGapFt: Double = farm.usableWidthFt / max(1, drinkerLinesN)
    val nippleGapM: Double = NIPPLE_SPACING_FT * 0.3048
    /** The furthest walk to an open pan of [p], or to a tray while the chicks have them (m). */
    fun feedWalkM(p: PanPattern): Double = com.example.flock.domain.Travel.nearest(p.travelM, com.example.flock.domain.Travel.spread(floorInUseM2, traysOnFloor))
    /** The furthest walk to a nipple, or to a chick drinker while they are down (m). */
    val waterWalkM: Double = com.example.flock.domain.Travel.nearest(
        com.example.flock.domain.Travel.furthest(drinkerGapFt * 0.3048, nippleGapM), com.example.flock.domain.Travel.spread(floorInUseM2, chickDrinkersOnFloor))

    // ------------------------------- the standards for the glance -------------------------------
    /** Ross: birds drink about 1.8 × the feed they eat at 21 °C. */
    val idealBags: Double get() = idealPerBird * live / 1000.0 / bagKg
    /** v78: the company's feed for the birds alive, bags */
    val comBags: Double? get() = comPerBird?.let { it * live / 1000.0 / bagKg }
    val waterIdealL: Double get() = idealPerBird * WATER_PER_FEED * live / 1000.0
    val waterIdealPerBird: Double get() = idealPerBird * WATER_PER_FEED
    /** Birds in the house had the flock died at the company's rate, and at the breed's (lifted birds taken off both). */
    val liveCom: Double get() = entryBirds * (1 - comCumPct / 100.0) - (mass?.liftedBirds ?: liftTD)
    val liveIdeal: Double get() = entryBirds * (1 - ceilingPct / 100.0) - (mass?.liftedBirds ?: liftTD)

    // ------------------------------- bird / litter temperatures -------------------------------
    /** Foot (leg skin) temperature: warm to the touch; thermal-camera studies put comfortable birds at ~32–34 °C. */
    /** minimum air per bird: the day's worked-out value, or the design rule for this weight when it is missing */
    val minVentCfmBird: Double get() = e.cfmPerBird.takeIf { it > 0 } ?: PhysiologicalEngine.designMinVentCfmPerBird(bw / 1000.0, farm.minVentFactor)
    /** resting breaths a minute when the house is at its ideal; chicks breathe faster than grown birds */
    val breathsIdeal: Pair<Double, Double> = if (day <= 7) 30.0 to 50.0 else 20.0 to 40.0
    val footTemp: Triple<Double, Double, Double> = if (day <= 7) Triple(29.0, 31.0, 33.0) else Triple(31.0, 33.0, 35.0)
    /** Litter / floor: Ross 28–32 °C at placement (floor 28–30 °C); afterwards it follows the house air. */
    val litterTemp: Triple<Double, Double, Double> = if (day <= 7) Triple(28.0, 30.0, 32.0) else Triple(e.tempMin, e.tempIdeal, e.tempMax)
    val lightLux: Pair<Double, Double> = if (day <= 7) 30.0 to 40.0 else 5.0 to 10.0

    // ------------------------------- stock by feed type -------------------------------
    /** Bags still needed from today to lifting, split by the feed phase each day falls in. */
    val needByCode: Map<String, Double> = rows.filter { it.dayNumber in day..harvestAge }
        .groupBy { CompanyStandard.feedPhase(it.dayNumber) }
        .mapValues { (code, rs) -> rs.sumOf { it.totalFeedKg } / kgPerBag(code) }
    val allCodes: List<String> = (stockCodes + needByCode.keys).distinct()
    fun orderBags(code: String) = max(0.0, (needByCode[code] ?: 0.0) - max(0.0, stockBags(code)))
    val godownFree: Double? = if (farm.godownBags > 0) farm.godownBags - stockBagsTotal else null

    // ------------------------------- alerts -------------------------------
    val alerts: Map<Topic, List<TopicAlert>> by lazy { buildMap {
        put(Topic.BIRDS, buildList {
            // v86: the farm's own weight goal
            goalWeight?.let { g -> val w = e.avgWeight; if (w != null && w < g * 0.95) add(TopicAlert(2, "Weight under the goal", GIcon.WEIGHT, "Weight", w, g, "goal", "g", 0,
                act = Fmt.n((1 - w / g) * 100, 1) + " % under the goal")) }
            val m = mortTDPct
            if (m != null && m > comCumPct * 1.2) add(TopicAlert(2, "Mortality ${Fmt.pct(m)} · company ${Fmt.pct(comCumPct)}", GIcon.MORTALITY, "Mortality", m, comCumPct, unit = "%", dec = 2))
            else if (m != null && m > comCumPct * 1.05) add(TopicAlert(1, "Mortality ${Fmt.pct(m)} is above commercial ${Fmt.pct(comCumPct)}"))
            val t = mortTodayPct
            if (t != null && t > comDailyPct * 2) add(TopicAlert(2, "Deaths today ${Fmt.pct(t, 3)} · over 2× company", GIcon.MORTALITY, "Deaths today", t, comDailyPct, unit = "%", dec = 3, act = "over 2× company"))
            else if (t != null && t > comDailyPct * 1.3) add(TopicAlert(1, "Today's deaths ${Fmt.pct(t, 3)} above commercial ${Fmt.pct(comDailyPct, 3)}"))
            bwCom?.let { c ->
                val dev = (bw - c) / c * 100
                val tag = if (e.avgWeight == null) " (projected)" else ""
                if (dev < -10) add(TopicAlert(2, "Weight ${Fmt.n(-dev, 1)}% under company$tag", GIcon.WEIGHT, "Weight" + tag, bw, c, unit = "g", dec = 0, act = Fmt.n(-dev, 1) + " % under"))
                else if (dev < -5) add(TopicAlert(1, "Weight ${Fmt.n(bw, 1)} g is ${Fmt.n(-dev, 1)}% under commercial$tag"))
            }
            val f = e.fcr
            if (f != null && fcrCom != null && day >= 7) {
                val dev = (f - fcrCom) / fcrCom * 100
                if (dev > 10) add(TopicAlert(2, "FCR ${Fmt.n(dev, 1)}% worse than company", GIcon.FCR, "FCR", f, fcrCom, dec = 3, act = Fmt.n(dev, 1) + " % worse"))
                else if (dev > 5) add(TopicAlert(1, "FCR ${Fmt.n(f, 3)} is ${Fmt.n(dev, 1)}% worse than commercial"))
            }
            e.cv?.let { cv -> if (cv >= 12) add(TopicAlert(2, "CV ${Fmt.n(cv)}% · grade the flock", GIcon.CV, "CV", cv, 10.0, "ideal ≤", "%", act = "grade the flock")) else if (cv >= 10) add(TopicAlert(1, "Uniformity CV ${Fmt.n(cv)}% — uneven")) }
            e.densityKgM2?.let { d -> if (d > farm.densityCapDefault) add(TopicAlert(2, "Density over the cap · open the barricade", GIcon.DENSITY, "Density", com.example.flock.ui.U.kgFt2(d), com.example.flock.ui.U.kgFt2(farm.densityCapDefault), "cap", "kg/ft²", dec = 2, act = "open the barricade")) }
            if (e.minFtPerBird > 0 && e.ftPerBird < e.minFtPerBird) add(TopicAlert(1, "Floor space ${Fmt.n(e.ftPerBird, 3)} ft²/bird below ${Fmt.n(e.minFtPerBird, 3)} — open the barricade"))
        })
        put(Topic.FEED, buildList {
            val u = usedPerBirdY; val c = comPerBirdY
            if (u != null && c != null) {
                val dev = (u - c) / c * 100
                if (abs(dev) > 20) add(TopicAlert(2, "Feed yesterday ${Fmt.signed(dev, 1)}% vs company", GIcon.EATEN, "Eaten yesterday", u, c, unit = "g", act = Fmt.signed(dev, 1) + " %"))
                else if (abs(dev) > 10) add(TopicAlert(1, "Birds ate ${Fmt.n(u, 1)} g yesterday vs commercial ${Fmt.n(c, 1)} g (${Fmt.signed(dev, 1)}%)"))
            } else if (day >= 2 && usedBagsToday == 0.0) add(TopicAlert(1, "Yesterday's feed use not entered yet"))
            e.waterPh?.let { ph -> if (ph < 6.0 || ph > 6.8) add(TopicAlert(1, "Water pH ${Fmt.n(ph)} outside 6.00–6.80")) }
            e.waterTempC?.let { t -> if (t > 25) add(TopicAlert(1, "Water ${Fmt.n(t, 1)} °C is warm (ideal 10.0–25.0 °C) — flush the lines")) }
            if (day > 7 && !patternFits) add(TopicAlert(2, "No safe pan series for the day's bags", GIcon.PANS, "No safe pan series", act = "too few bags"))
            if (birdsPerPan > birdsPerPanMax) add(TopicAlert(1, "${Fmt.n(birdsPerPan, 1)} birds per open pan — more than ${Fmt.n(birdsPerPanMax, 1)}; open more pans"))
            birdsPerNipple?.let { b -> if (b > birdsPerNippleMax) add(TopicAlert(1, "${Fmt.n(b, 1)} birds per nipple — more than ${Fmt.n(birdsPerNippleMax, 1)}")) }
            if (day <= 3 && farm.manualFeeders < traysIdeal) add(TopicAlert(1, "${farm.manualFeeders} feeder trays; Ross advises ${Fmt.n(traysIdeal, 1)} (1 per 100 chicks)"))
        })
        put(Topic.STOCK, buildList {
            stockCodes.forEach { code -> if (stockBags(code) < -0.001) add(TopicAlert(2, "$code stock below zero · a delivery is missing", GIcon.BAGS, "$code stock", stockBags(code), 0.0, "zero", "bags", act = "a delivery is missing")) }
            if (stockCodes.isEmpty() && day >= 1) add(TopicAlert(1, "No feed deliveries logged yet"))
            godownFree?.let { f -> if (f < 0) add(TopicAlert(2, "Godown over capacity", GIcon.BAGS, "Godown", act = "over capacity")) }
        })
        put(Topic.VENT, buildList {
            scenarios.lastOrNull()?.let { s -> if (s.state.feltC > plan.comfort + 4) add(TopicAlert(1, "Hottest hour: birds may feel ${Fmt.n(s.state.feltC, 1)} °C even with ${Fmt.n(s.state.fans, 1)} fans")) }
            scenarios.firstOrNull()?.let { s ->
                val cap = farm.heaterCount * farm.heaterKw
                if (cap > 0 && s.state.heaterKw >= cap * 0.98) add(TopicAlert(1, "Coolest hour needs all heaters (${Fmt.n(cap, 1)} kW)"))
            }
            e.measuredAirspeed?.let { a -> if (a > PhysiologicalEngine.maxAirSpeedFpm(day)) add(TopicAlert(1, "Measured air speed ${Fmt.n(a, 1)} ft/min above the age cap ${Fmt.n(PhysiologicalEngine.maxAirSpeedFpm(day), 1)}")) }
        })
        put(Topic.ENV, buildList {
            e.measuredNh3?.let { v -> if (v > 20) add(TopicAlert(2, "Ammonia ${Fmt.n(v, 0)} ppm · critical", GIcon.AMMONIA, "Ammonia", v, 20.0, "critical", "ppm", 0)) else if (v > e.nh3Max) add(TopicAlert(1, "Ammonia ${Fmt.n(v, 1)} ppm above ${Fmt.n(e.nh3Max, 1)}")) }
            e.measuredCo2?.let { v -> if (v > 3500) add(TopicAlert(2, "CO₂ ${Fmt.n(v, 0)} ppm · critical", GIcon.GAS, "CO₂", v, 3500.0, "critical", "ppm", 0)) else if (v > e.co2Max) add(TopicAlert(1, "CO₂ ${Fmt.n(v, 1)} ppm above ${Fmt.n(e.co2Max, 1)}")) }
            e.measuredO2?.let { v -> if (v < 19.6) add(TopicAlert(1, "Oxygen ${Fmt.n(v)}% below 19.60%")) }
            e.measuredPressure?.let { v -> if (v < 15 || v > 45) add(TopicAlert(1, "Static pressure ${Fmt.n(v, 1)} Pa outside 15.0–45.0")) }
        })
    } }

    // ------------------------------- trends from the flock's own records -------------------------------
    private fun weightOn(r: DailyDataEntity) = wAt(r) ?: PhysiologicalEngine.bwFromDay(r.weightAge, breed)
    /** Feed per bird (g) eaten during flock day [d] — entered the next morning; null until then. */
    fun eatenOn(d: Int): Double? {
        val next = byDay[d + 1] ?: return null
        if (next.dayNumber > day) return null
        val liveThen = eatersOn(d) ?: return null
        return usedKg(next).takeIf { it > 0 }?.let { it * 1000 / liveThen }
    }
    /** For the flock book (any day, whichever day is open): bags used on day [d] and feed per bird (g) — both entered the next morning. */
    /** Running totals to the end of day [d] for the flock book (v64): the dead and culled; the bags and kilos eaten (each day's feed is entered the next morning). */
    fun mortTDOn(d: Int): Int = rows.filter { it.dayNumber <= d }.sumOf { it.mortality }
    fun liftedTDOn(d: Int): Int = rows.filter { it.dayNumber <= d }.sumOf { it.birdsLifted }
    fun liftKgTDOn(d: Int): Double = rows.filter { it.dayNumber <= d }.sumOf { it.weightLifted }
    fun bagsTDOn(d: Int): Double = rows.filter { it.dayNumber <= d + 1 }.sumOf { usedByType(it).values.sum() }
    fun feedKgTDOn(d: Int): Double = rows.filter { it.dayNumber <= d + 1 }.sumOf { usedKg(it) }
    fun bagsUsedOnDay(d: Int): Double? = byDay[d + 1]?.let { usedByType(it).values.sum() }?.takeIf { it > 0 }
    fun eatenGOn(d: Int): Double? {
        val next = byDay[d + 1] ?: return null
        val liveThen = eatersOn(d) ?: return null
        return usedKg(next).takeIf { it > 0 }?.let { it * 1000 / liveThen }
    }
    val kpis: com.example.flock.domain.FlockKpis.Result = com.example.flock.domain.FlockKpis.compute(
        upto.sortedBy { it.dayNumber }.map { r ->
            com.example.flock.domain.FlockKpis.Day(r.dayNumber, weightOn(r), r.avgWeight != null, eatenOn(r.dayNumber), r.mortality, 0, r.inHouse)
        }, day, entryBirds, usedKgTD)
    val adgCom: Double? = if (day >= 1) bwCom?.let { it / day } else null
    val adgIdeal: Double? = if (day >= 1) bwIdeal / day else null
    private fun comBw(d: Int) = CompanyStandard.bw(d) ?: CompanyStandard.CHICK_G
    val fcr7Com: Double? = if (day >= 7) ((CompanyStandard.cumFeed(day) ?: 0.0) - (CompanyStandard.cumFeed(day - 7) ?: 0.0)) / (comBw(day) - comBw(day - 7)) else null
    val fcr7Ideal: Double? = if (day >= 7) (PhysiologicalEngine.cumFeedFromDay(day.toDouble(), breed) - PhysiologicalEngine.cumFeedFromDay(day - 7.0, breed)) /
        (bwIdeal - PhysiologicalEngine.bwFromDay(day - 7.0, breed)) else null
    val fcr7Kind = if (kpis.fcr7Measured) ValueKind.PRESENT else ValueKind.PREDICTED
    /** The age at which the standard reaches the flock's weight, minus the flock's age: + ahead, − behind. */
    val daysAheadCom: Double = CompanyStandard.ageForWeight(bw) - day
    val daysAheadIdeal: Double = PhysiologicalEngine.weightAgeFromBW(bw, breed) - day
    val firstWeekMortCom = CompanyStandard.cumMortPct(7)
    val firstWeekMortIdeal = PhysiologicalEngine.interpolate(PhysiologicalEngine.CURVE_MAXMORT_BY_AGE, 7.0)
    val mort7Com: Double = (max(0, day - 6)..day).sumOf { CompanyStandard.dailyMortPct(CompanyStandard.deathRow(it)) }

    // ------------------------------- forecasts -------------------------------
    /** The weight the flock is grown to (flock setting). */
    val targetG: Double = flock?.targetWeight?.takeIf { it > 0 } ?: 2200.0
    val growth: com.example.flock.domain.GrowthForecast.Result = com.example.flock.domain.GrowthForecast.forecast(
        rows.filter { it.avgWeight != null && it.dayNumber <= day }.map { com.example.flock.domain.GrowthForecast.Sample(it.dayNumber, wAt(it)!!) },
        { d -> comBw(d) }, day, PhysiologicalEngine.MAX_FLOCK_DAY, targetG, harvestAge)

    // ------------------------------- what the app projected, day by day -------------------------------
    /** The last day anything was entered: days after it are a forecast. */
    val lastEnteredDay: Int = com.example.flock.data.FlockCalc.lastEnteredDay(rows)
    /** For every day, what was projected for it from the days before it (the same numbers the sheet's Projections tab holds). */
    val proj: Map<Int, com.example.flock.domain.Projection.DayOut> by shared({ it.proj }) {
        if (flock == null) emptyMap() else FlockSums.proj(flock, farm, sortedRows, kgMap, massByDay)
    }
    private fun checks(value: (DailyDataEntity) -> Double?, projected: (com.example.flock.domain.Projection.DayOut) -> Double?, from: Int = 1) =
        com.example.flock.domain.FlockKpis.Accuracy(sortedRows.filter { it.dayNumber in from..lastEnteredDay }.mapNotNull { r ->
            val a = value(r) ?: return@mapNotNull null
            val pr = proj[r.dayNumber]?.let(projected) ?: return@mapNotNull null
            com.example.flock.domain.FlockKpis.Check(r.dayNumber, pr, a)
        })
    /** Each weighing against the weight the app was showing for that day (carried on from the weighing before). */
    val weightAccuracy: com.example.flock.domain.FlockKpis.Accuracy by shared({ it.weightAccuracy }) { checks({ wAt(it) }, { it.weightG }) }
    /** The bags the app expected to be entered for a day against what was entered. */
    val feedAccuracy: com.example.flock.domain.FlockKpis.Accuracy by shared({ it.feedAccuracy }) {
        checks({ r -> usedKg(r).takeIf { it > 0 }?.let { it / bagKg } }, { it.feedKg?.let { k -> k / bagKg } }, com.example.flock.domain.IntakeForecast.LEARN_FROM_DAY + 1)
    }
    /** The FCR the app projected against the FCR with the weighing. */
    val fcrAccuracy: com.example.flock.domain.FlockKpis.Accuracy by shared({ it.fcrAccuracy }) { checks({ r -> r.fcr.takeIf { r.avgWeight != null && usedKg(r) > 0 } }, { it.fcr }, 5) }
    /** Mortality till date as projected the day before against the entry. */
    val mortAccuracy: com.example.flock.domain.FlockKpis.Accuracy by shared({ it.mortAccuracy }) { checks({ r -> r.cumMortPct.takeIf { r.mortality > 0 || "M" in r.savedGroups() } }, { it.cumMortPct }, 2) }

    // ------------------------------- projected against entered, KPI by KPI (v73) -------------------------------
    /** One day: what the app projected for it (from the days before), what the flock's own curve expected, what was entered. */
    class KpiCheck(val day: Int, val projected: Double, val entered: Double, val own: Double?) {
        val errPct: Double get() = if (entered != 0.0) (projected - entered) / entered * 100 else 0.0
        val ownErrPct: Double? get() = own?.let { if (entered != 0.0) (it - entered) / entered * 100 else 0.0 }
    }
    /** Errors of a list (%): bias (mean, + = projected too high), the average miss, the spread (standard deviation). */
    class ErrStats(errs: List<Double>) {
        val n = errs.size
        val bias: Double? = errs.takeIf { it.isNotEmpty() }?.average()
        val miss: Double? = errs.takeIf { it.isNotEmpty() }?.map { abs(it) }?.average()
        val sd: Double? = if (errs.size < 2) null else errs.average().let { m -> Math.sqrt(errs.sumOf { (it - m) * (it - m) } / (errs.size - 1)) }
        val variance: Double? get() = sd?.let { it * it }
        val accuracy: Double? get() = miss?.let { (100 - it).coerceAtLeast(0.0) }
    }
    class KpiAccuracy(val key: String, val title: String, val unit: String, val dec: Int, val checks: List<KpiCheck>) {
        val app = ErrStats(checks.map { it.errPct })
        val own = ErrStats(checks.mapNotNull { it.ownErrPct })
        val app7 = ErrStats(checks.takeLast(7).map { it.errPct })
        val own7 = ErrStats(checks.takeLast(7).mapNotNull { it.ownErrPct })
        val latest: KpiCheck? get() = checks.lastOrNull()
    }
    /** Weight, feed, FCR, mortality: every day entered, the app's projection and the own curve's against the entry. */
    val kpiAccuracy: List<KpiAccuracy> by shared({ it.kpiAccuracy }) {
        val owns = HashMap<Int, Own>()
        fun ownBeforeDay(k: Int) = owns.getOrPut(k) { ownFits(k - 1) }
        fun of(a: com.example.flock.domain.FlockKpis.Accuracy, own: (Int) -> Double?) =
            a.upTo(day).checks.map { c -> KpiCheck(c.day, c.projected, c.actual, own(c.day)) }
        listOf(
            KpiAccuracy("weight", "Weight", "g", 0, of(weightAccuracy) { k -> ownBeforeDay(k).weight.at(k) }),
            KpiAccuracy("feed", "Feed", "bags", 1, of(feedAccuracy) { k -> ownBeforeDay(k).feed.at(k)?.let { g -> eatersOn(k - 1)?.let { it * g / 1000.0 / bagKg } } }),
            KpiAccuracy("fcr", "FCR", "", 3, of(fcrAccuracy) { k -> ownBeforeDay(k).fcr.at(k) }),
            KpiAccuracy("mort", "Mortality", "%", 2, of(mortAccuracy) { k -> ownBeforeDay(k).mort.at(k) })
        )
    }

    // ------------------------------- what was entered last (v60: the present leads, the projection sits under it) -------------------------------
    /** The last day (up to this one) whose deaths were entered, its weighing, and the last day with an FCR on a weighing. */
    val lastMortRow: DailyDataEntity? get() = sortedRows.lastOrNull { it.dayNumber <= day && ("M" in it.savedGroups() || it.mortality > 0 || it.dayNumber == 0) }
    val lastWeighedRow: DailyDataEntity? get() = sortedRows.lastOrNull { it.avgWeight != null && it.dayNumber <= day }
    val lastFcrDay: Int? get() = sortedRows.lastOrNull { it.dayNumber <= day && it.avgWeight != null && massByDay[it.dayNumber]?.fcr != null }?.dayNumber

    // ------------------------------- the flock's own curve (v60) -------------------------------
    /** The flock's own curves: the company's, bent to this flock by everything entered up to a day (see [com.example.flock.domain.DynamicCurve]). */
    class Own(val weight: com.example.flock.domain.DynamicCurve.Fit, val feed: com.example.flock.domain.DynamicCurve.Fit,
              val mort: com.example.flock.domain.DynamicCurve.Fit, val fcr: com.example.flock.domain.DynamicCurve.Fit) {
        /** cFCR on the flock's own curve: its FCR brought to a 2 kg bird with its own weight */
        fun cfcr(day: Int): Double? { val f = fcr.at(day); val w = weight.at(day); return if (f != null && w != null) f + (2.0 - w / 1000.0) * 0.25 else null }
    }
    fun ownFits(upTo: Int): Own {
        fun obs(f: (DailyDataEntity) -> Double?) = sortedRows.filter { it.dayNumber <= upTo }.mapNotNull { r -> f(r)?.let { com.example.flock.domain.DynamicCurve.Obs(r.dayNumber, it) } }
        val D = com.example.flock.domain.DynamicCurve
        return Own(
            // a weighing is a measurement: trusted from the first one
            D.fit(obs { wAt(it) }, { CompanyStandard.bw(it) ?: PhysiologicalEngine.bwFromDay(it.toDouble(), breed) }, prior = 0.3, range = com.example.flock.domain.Safety.WEIGHT_LO..com.example.flock.domain.Safety.WEIGHT_HI),
            // feed entered on day x is what a bird ate the day before (the chart's row x)
            D.fit(obs { r -> eatersOn(r.dayNumber - 1)?.let { live -> usedKg(r).takeIf { it > 0 }?.let { it * 1000 / live } } }, { CompanyStandard.feedEntered(it) }, prior = 0.7, range = com.example.flock.domain.Safety.FEED_LO..com.example.flock.domain.Safety.FEED_HI),
            // deaths are few and jumpy: the standard holds longer
            D.fit(obs { r -> r.cumMortPct?.takeIf { r.dayNumber >= 2 && ("M" in r.savedGroups() || r.mortality > 0) } }, { CompanyStandard.cumMortPct(it).takeIf { v -> v > 0 } }, prior = 1.5, halfLife = 6.0, range = 0.0..6.0),
            D.fit(obs { r -> massByDay[r.dayNumber]?.fcr?.takeIf { r.avgWeight != null && r.dayNumber >= 5 } }, { CompanyStandard.fcr(it) }, prior = 0.5, range = com.example.flock.domain.Safety.FCR_LO..com.example.flock.domain.Safety.FCR_HI))
    }
    /** Learned from everything up to this day: for the graphs and the days to come. */
    val own: Own by shared({ it.own }) { ownFits(day) }
    /** Learned from the days before this one: what the flock's own curve expected of today, to hold today's entries against. */
    val ownBefore: Own by shared({ it.ownBefore }) { ownFits(day - 1) }
    val bwOwn: Double? get() = ownBefore.weight.at(day)
    val fcrOwn: Double? get() = ownBefore.fcr.at(day)?.takeIf { day >= 5 }
    val cfcrOwn: Double? get() = ownBefore.cfcr(day)?.takeIf { day >= 5 }
    val mortOwn: Double? get() = ownBefore.mort.at(day)
    val liveOwn: Double? get() = mortOwn?.let { entryBirds * (1 - it / 100.0) - liftTD }
    /** what a bird eats during this day, and what it ate yesterday, on the flock's own curve */
    val feedOwn: Double? get() = own.feed.at(day + 1)
    val feedOwnY: Double? get() = ownBefore.feed.at(day)

    // ------------------------------- evenness -------------------------------
    /** CV from birds weighed one by one when there is one, else the estimate from the group weighings (rough). */
    val cvMeasured: Boolean = e.cv != null
    val cvEst: Double? = e.cv ?: com.example.flock.data.FlockCalc.cvEstimate(rows, day)

    // ------------------------------- the clock: where things stand right now -------------------------------
    private val lastWeighing = sortedRows.lastOrNull { it.avgWeight != null && it.dayNumber <= day }
    /** When the last weighing was saved (the day's 08:00 when the time was not recorded). */
    val weighedAtMs: Long? = lastWeighing?.let { r ->
        if (r.weighedAt > 0) r.weighedAt else try {
            java.time.LocalDate.parse(r.date).atTime(8, 0).atZone(java.time.ZoneId.of(farm.timeZone)).toInstant().toEpochMilli()
        } catch (ex: Exception) { null }
    }
    val weighedDay: Int? = lastWeighing?.dayNumber
    /** What the flock is expected to eat today (kg): v106: the feed plan's need, the one number (before, a second forecast of its own). */
    val likelyEatKg: Double get() = feedPlan.needKg
    /** Deaths to expect today from the flock's own recent days (× the weather's effect when the switch is on). */
    val expectedDeaths: Double get() = (proj[day]?.deaths ?: (comDailyPct * (live + mortToday) / 100.0)) * envMortF

    // ------------------------------- hungry, thirsty, panting: likelihoods (nothing of it is measured) -------------------------------
    /** The day's eating by quarter-hour: the meals after lights-on and before lights-off, the dark, and the hot hours when the weather is on. */
    val eatShares: DoubleArray by shared({ it.eatShares }) {
        com.example.flock.domain.FeedingRhythm.shares(lightProg.darkEndHour, lightH, { lightProg.level(it) }, { h -> envAt(h)?.r?.feedFactor ?: 1.0 })
    }
    /** Heat load (°C) at an hour of this day; 0 with the weather off. */
    fun heatLoadAt(hourOfDay: Double): Double = envAt(hourOfDay.toInt())?.r?.heatLoadC ?: 0.0
    /** The feedings the plan sets for yesterday and today — reckoned with while no feeding has been logged. */
    val plannedFeedings: List<com.example.flock.domain.FlockNeeds.Feeding> get() {
        val kg = bagsPerFeeding * bagKg
        val times = daySchedule(feedings).feeds
        return times.map { com.example.flock.domain.FlockNeeds.Feeding(it - 24, kg) } +
            times.mapIndexed { k, t -> com.example.flock.domain.FlockNeeds.Feeding(t, bagsOf(k, times.size) * bagKg) }
    }
    /** How likely the birds are hungry, thirsty or panting at [hour] (hours since this day's midnight; over 24 = tomorrow). */
    fun needsAt(hour: Double, fed: List<com.example.flock.domain.FlockNeeds.Feeding>): com.example.flock.domain.FlockNeeds.State =
        com.example.flock.domain.FlockNeeds.at(hour, fed, likelyEatKg, eatShares, { lightProg.level(it) }, { heatLoadAt(it) })

    /** The projections that move with the clock. */
    data class NowView(
        val hhmm: String,
        val weightG: Double, val sinceWeighingH: Double?,
        val eatenKg: Double, val eatenBags: Double, val eatShare: Double,
        val drunkL: Double, val deaths: Double, val live: Double, val fcr: Double?,
        val air: com.example.flock.domain.BirdEnvironment.Hour?,
        /** projections held at their safe limit (v66, [com.example.flock.domain.Safety]): "weight", "fcr" */
        val held: Set<String> = emptySet()
    )

    /** The weight / FCR a comparison line shows: the entry when there is one, else the projection — the clock's when [now] is given. */
    fun weightShown(now: NowView?): Double = if (vk == ValueKind.PRESENT) bw else now?.weightG ?: bw
    fun fcrShown(now: NowView?): Double? = if (fcrKind == ValueKind.PRESENT) e.fcr else now?.fcr ?: e.fcr

    // ------------------------------- the day before its entries (v73) -------------------------------
    /**
     * When this day's entries were made: the weighing's time, else the day's last save (on the same date). Before it the
     * page shows the day as it stood then — nothing of the day entered, every number projected.
     */
    val entryAtMs: Long? = run {
        if (savedGroups.none { it == "W" || it == "M" || it == "F" } && e.avgWeight == null && e.mortality == 0 && e.lameSeparated == 0 && e.feedBagsUsed <= 0) return@run null
        val sameDay = { ms: Long -> try { java.time.Instant.ofEpochMilli(ms).atZone(farmZone).toLocalDate().toString() == e.date } catch (ex: Exception) { false } }
        e.weighedAt.takeIf { it > 0 && sameDay(it) } ?: e.updatedAt.takeIf { it > 0 && sameDay(it) }
    }
    /** This day with its entries taken out (weights, deaths and culls, the feed entered), the flock worked out again. */
    val beforeEntry: OutputData? by lazy {
        base?.let { return@lazy it.beforeEntry?.withChoice(feedChoice)?.warm() }
        val f = flock ?: return@lazy null
        if (entryAtMs == null) return@lazy null
        val bare = e.copy(w1 = null, n1 = null, w2 = null, n2 = null, w3 = null, n3 = null, w4 = null, n4 = null, w5 = null, n5 = null,
            moreSamples = "", indivWeights = "", sampleEntered = false, weighedAt = 0, avgWeight = null, cv = null,
            mortality = 0, lameSeparated = 0, feedBagsUsed = 0.0, feedUsedBreakdown = "", savedFields = "", committed = false)
        val rows2 = com.example.flock.data.FlockCalc.compute(f, farm, com.example.flock.data.ConfigEntity(),
            sortedRows.map { if (it.dayNumber == day) bare else it }, kgMap)
        val e2 = rows2.firstOrNull { it.dayNumber == day } ?: return@lazy null
        OutputData(flock, farm, e2, rows2, feedTypes, weather, hourly, isToday, envOn, feedChoice, houseHeatC, houseDay, feedPast, events).warm()
    }

    /**
     * Everything the page reads, worked out at once (v66: called off the screen's thread, so changing day never freezes
     * the screen; what is computed here is not computed again when the page draws).
     */
    fun warm(): OutputData {
        massByDay; proj; own; ownBefore; env; kpis; suggest; cumFeedByDay; space; feedOptions; recommendedOption
        weightAccuracy; feedAccuracy; fcrAccuracy; mortAccuracy; eatShares; kpiAccuracy
        return warmFeed()
    }
    /** v137: what the Feed card reads, worked out before it is drawn */
    fun warmFeed(): OutputData {
        val n = feedOptions[pickedOption.coerceIn(0, feedOptions.size - 1)].feedings
        val t = daySchedule(n).feeds; bagsOf(0, n); suggestedShares(n); plannedFeedings; heatHours; ladder; sweetHours
        if (t.isNotEmpty()) { idealDay(t); emptyHours(t) }
        return this
    }
    /** v137: worked out from the very same entries and readings, so only the farm's pick can differ */
    fun sameDayAs(flock: FlockEntity?, farm: FarmEntity, e: DailyDataEntity, rows: List<DailyDataEntity>, feedTypes: List<FeedTypeEntity>, weather: WeatherResult?, hourly: List<HourPoint>,
                  isToday: Boolean, envOn: Boolean, houseHeatC: Double?, houseDay: List<com.example.flock.domain.HouseDay.Hour>?, feedPast: List<com.example.flock.domain.FeedNeed.Past>, events: List<com.example.flock.data.FlockEventEntity> = emptyList()): Boolean =
        this.flock === flock && this.farm === farm && this.e === e && this.rows === rows && this.feedTypes === feedTypes && this.weather === weather && this.hourly === hourly &&
            this.isToday == isToday && this.envOn == envOn && this.houseHeatC == houseHeatC && this.houseDay === houseDay && this.feedPast === feedPast && this.events == events

    /**
     * v136: a day to come with days before it not entered: the flock as projected up to it ([proj]: the feed and the deaths of every day
     * in between). Before, day 42 seen from day 19 had day 42's weight on day 19's feed: FCR 0.76. Null: today, a day gone by, tomorrow.
     */
    private val before: com.example.flock.domain.Projection.DayOut? by lazy { if (isFuture && day - 1 > lastEnteredDay) proj[day - 1] else null }
    /** the dead up to the morning of this day: as entered, with those projected for the days in between */
    val lostBefore: Double get() = before?.cumMortPct?.let { it * entryBirds / 100 } ?: (mortTD - mortToday).coerceAtLeast(0).toDouble()
    /** Where today stands at [now] (farm time): weight since the last weighing, feed and water gone, birds alive, FCR. */
    fun nowView(now: java.time.ZonedDateTime): NowView {
        val hour = now.hour + now.minute / 60.0
        // the share of the day's feed eaten by now: more of it in the morning and evening meals than at midday
        val eatShare = com.example.flock.domain.FeedingRhythm.eatenBy(hour, eatShares)
        val dayShare = hour / 24.0
        val ms = now.toInstant().toEpochMilli()
        val since = weighedAtMs?.let { max(0L, ms - it) / 86_400_000.0 }
        val w = lastWeighing?.avgWeight
        val grown = if (w != null && since != null) com.example.flock.domain.Projection.grown(w, since, { g, dd -> com.example.flock.data.FlockCalc.grow(g, dd, breed) }, envGainF)
            else PhysiologicalEngine.bwFromDay(day + dayShare, breed)
        // once the day's lifting is over the birds left are what the trucks did not take (v59: here, so every number follows it)
        val m = mass
        val weight0 = if (liftHour != null && liftedBy(hour) && m != null && m.avgAtLiftKg > 0) grown * m.avgAfterKg / m.avgAtLiftKg else grown
        // v66: a projection stays where a flock of this age can be (the breed's weight for the time of day as yardstick)
        val held = mutableSetOf<String>()
        val weight = com.example.flock.domain.Safety.weight(weight0, PhysiologicalEngine.bwFromDay(day + dayShare, breed))
            .also { if (it.held) held += "weight" }.value
        val eaten = likelyEatKg * eatShare
        // projected deaths follow the clock whether or not today's count is in (the entry sits in its own column)
        val deaths = expectedDeaths * dayShare
        // the birds in the house at this time (v59): the day's start less the deaths (entered, else those expected so far),
        // the culls and the birds already on the trucks
        val gone = liftedCountBy(hour)
        // v61: by the count, with its sign — a count that does not add up is shown, not bent to fit
        val liveNow = if (mortEntered) (bookLive + (e.birdsLifted - gone)).toDouble() else (before?.live ?: startBook.toDouble()) - max(deaths, mortToday.toDouble()) - gone
        // feed till now: the entries, yesterday's eating when it is not entered yet, and today's so far
        val yesterday = if (feedEntered || day == 0) 0.0 else proj[day]?.feedKg ?: 0.0
        val cum = (if (before != null) proj[day]?.cumFeedKg else null)?.let { it + eaten } ?: (usedKgTD + yesterday + eaten)
        // FCR on everything the feed has made (v59): the birds in the house and the kilos already lifted
        val liftedKg = (liftKgTD - e.weightLifted) + liftedKgBy(hour)
        val madeKg = max(0.0, liveNow) * weight / 1000.0 + liftedKg
        val fcr = com.example.flock.domain.Safety.finite(if (cum > 0 && madeKg > 0 && day >= 1) cum / madeKg else null)?.let { f ->
            com.example.flock.domain.Safety.fcr(f, PhysiologicalEngine.stdFcrFromDay(day.toDouble(), breed)).also { if (it.held) held += "fcr" }.value }
        return NowView(String.format("%02d:%02d", now.hour, now.minute), weight, since?.times(24), eaten.coerceAtLeast(0.0), eaten.coerceAtLeast(0.0) / bagKg, eatShare,
            (waterL * (0.9 * eatShare + 0.1 * dayShare)).coerceAtLeast(0.0), deaths.coerceAtLeast(0.0), liveNow, fcr, envAt(now.hour), held)
    }

    /**
     * How much the birds roam against the usual: the floor a bird has ÷ the floor it needs, square-rooted (walks grow with
     * the distance across a bird's share of floor), 0.6 – 1.6. Roomy floors after lifting make for more, longer walks —
     * feed spent on walking; tight floors for fewer.
     */
    val roam: Double get() = if (space.young) 1.0 else Math.sqrt(space.roomRatio).coerceIn(0.6, 1.6)

    // ------------------------------- the last 3 and 7 days: what they say -------------------------------
    val suggest: com.example.flock.domain.Suggest.Out by shared({ it.suggest }) {
        com.example.flock.domain.Suggest.advise(sortedRows.filter { it.dayNumber <= day }.map { r ->
            com.example.flock.domain.Suggest.Day(r.dayNumber, eatenOn(r.dayNumber), CompanyStandard.feedEntered(r.dayNumber + 1),
                r.avgWeight, CompanyStandard.bw(r.dayNumber),
                if (r.avgWeight != null) r.cv ?: com.example.flock.data.FlockCalc.cvEstimate(rows, r.dayNumber) else null)
        }, day)
    }

    /** Growth stage name for the day. */
    val stage = when { day <= 3 -> "Day-old chick"; day <= 10 -> "Starter chick"; day <= 21 -> "Grower"; day <= 35 -> "Finisher"; else -> "Market weight" }
    /** shown on the Output page; the store's own alerts sit on the Stock page */
    val allAlerts: List<TopicAlert> get() = alerts.filterKeys { it != Topic.STOCK }.values.flatten()
    val stockAlerts: List<TopicAlert> get() = alerts[Topic.STOCK].orEmpty()

    fun worst(t: Topic): Int = alerts[t].orEmpty().maxOfOrNull { it.level } ?: 0

    // v129: [autoShares] needs the whole page set up (it asks for lazies declared all through the class): until then the split is even
    private var autoCache: MutableMap<Pair<Int, Double>, List<Double>?>? = null
    /** v139: each thread its own: the screen asking while the day is worked out beside it no longer gets (and keeps) the even split */
    private val autoBusyHere = ThreadLocal<Boolean>()
    private var autoBusy: Boolean get() = autoBusyHere.get() == true; set(v) { autoBusyHere.set(v) }
    private var schedules: java.util.concurrent.ConcurrentHashMap<Pair<Int, Boolean>, com.example.flock.domain.DaySchedule.Plan>? = null
    init { autoCache = java.util.Collections.synchronizedMap(HashMap()); schedules = java.util.concurrent.ConcurrentHashMap() }
}

/**
 * The sums that cover the whole flock — the meat balance and the projections — kept for the last few flocks seen
 * (v66). Every day of a flock has the same rows, so moving from day to day reuses them instead of working the whole
 * flock out again for each day (it was done twice a day: the projections worked the meat balance out again).
 */
object FlockSums {
    private data class Key(val flock: FlockEntity, val farm: FarmEntity, val rows: List<DailyDataEntity>, val kg: Map<String, Double>)
    private fun <V> lru() = java.util.Collections.synchronizedMap(object : LinkedHashMap<Key, V>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, V>?) = size > 3
    })
    private val masses = lru<Map<Int, com.example.flock.data.FlockCalc.Mass>>()
    private val projs = lru<Map<Int, com.example.flock.domain.Projection.DayOut>>()

    fun mass(flock: FlockEntity, farm: FarmEntity, rows: List<DailyDataEntity>, kg: Map<String, Double>): Map<Int, com.example.flock.data.FlockCalc.Mass> {
        val k = Key(flock, farm, rows, kg)
        masses[k]?.let { return it }
        return com.example.flock.data.FlockCalc.mass(flock, farm, com.example.flock.data.ConfigEntity(spreadsheetId = farm.spreadsheetId), rows, kg)
            .associateBy { it.day }.also { masses[k] = it }
    }

    fun proj(flock: FlockEntity, farm: FarmEntity, rows: List<DailyDataEntity>, kg: Map<String, Double>,
             mass: Map<Int, com.example.flock.data.FlockCalc.Mass>): Map<Int, com.example.flock.domain.Projection.DayOut> {
        val k = Key(flock, farm, rows, kg)
        projs[k]?.let { return it }
        return com.example.flock.data.FlockCalc.projections(flock, farm, rows, kg, mass).associateBy { it.day }.also { projs[k] = it }
    }
}
