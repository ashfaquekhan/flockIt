package com.example.flock.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import com.example.ui.theme.GlassFill
import com.example.ui.theme.GlassFillTop
import com.example.ui.theme.GlassLine
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FeedStockSummary
import com.example.flock.data.FeedTypeEntity
import com.example.flock.data.FlockEntity
import com.example.flock.network.HourPoint
import com.example.flock.network.WeatherResult
import com.example.flock.ui.Fmt
import com.example.flock.data.savedGroups
import kotlinx.coroutines.launch
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.StatusCrit
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.ValueCommercial
import com.example.ui.theme.ValueCommercialWash
import com.example.ui.theme.ValueIdeal
import com.example.ui.theme.ValueIdealWash
import com.example.ui.theme.ValueMax
import com.example.ui.theme.ValueMaxWash
import com.example.ui.theme.ValueMin
import com.example.ui.theme.ValueMinWash
import com.example.ui.theme.ValuePredicted
import com.example.ui.theme.ValuePredictedWash
import com.example.ui.theme.ValuePresent
import com.example.ui.theme.ValuePresentWash
import kotlin.math.abs

/**
 * How a displayed number was produced — every value carries one of these tags and its colour:
 * PRESENT = logged / measured, PREDICTED ("Projected") = estimated because nothing was logged,
 * IDEAL = Ross 308 breed objective, COMMERCIAL = the company's all-branches standard.
 */
/** PRESENT (green): entered on the day shown, or the controller's reading at the time shown. EARLIER (white, v108): entered, but on a day before, or a fact of the batch. */
enum class ValueKind { PRESENT, EARLIER, PREDICTED, IDEAL, COMMERCIAL, MIN, MAX, NEUTRAL }

fun kindColor(k: ValueKind): Color = when (k) {
    ValueKind.PRESENT -> ValuePresent
    ValueKind.EARLIER -> Color(0xFFE8EAED)
    ValueKind.PREDICTED -> ValuePredicted
    ValueKind.IDEAL -> ValueIdeal
    ValueKind.COMMERCIAL -> ValueCommercial
    ValueKind.MIN -> ValueMin
    ValueKind.MAX -> ValueMax
    ValueKind.NEUTRAL -> Color(0xFF9AA0A6)
}

fun kindWash(k: ValueKind): Color = when (k) {
    ValueKind.PRESENT -> ValuePresentWash
    ValueKind.EARLIER -> Color(0xFF26292E)
    ValueKind.PREDICTED -> ValuePredictedWash
    ValueKind.IDEAL -> ValueIdealWash
    ValueKind.COMMERCIAL -> ValueCommercialWash
    ValueKind.MIN -> ValueMinWash
    ValueKind.MAX -> ValueMaxWash
    ValueKind.NEUTRAL -> Color(0xFF26292E)
}

fun kindTag(k: ValueKind): String = when (k) {
    ValueKind.PRESENT -> "Present"
    ValueKind.EARLIER -> "Earlier"
    ValueKind.PREDICTED -> "Projected"
    ValueKind.IDEAL -> "Ideal"
    ValueKind.COMMERCIAL -> "Commercial"
    ValueKind.MIN -> "Min"
    ValueKind.MAX -> "Max"
    ValueKind.NEUTRAL -> ""
}

/** Density is stored kg/m² but displayed in kg/ft² (1 m² = 10.7639 ft²). */
fun kgPerFt2(kgPerM2: Double): Double = kgPerM2 * 0.092903

@Composable
fun OutputScreen(
    flock: FlockEntity?,
    farm: FarmEntity,
    entry: DailyDataEntity?,
    dailyRows: List<DailyDataEntity>,
    feedStockSummary: FeedStockSummary,
    feedTypes: List<FeedTypeEntity> = emptyList(),
    weather: WeatherResult? = null,
    hourly: List<HourPoint> = emptyList(),
    isToday: Boolean = false,
    onCloseBatch: (() -> Unit)? = null,
    onFarmChange: ((FarmEntity) -> Unit)? = null,
    modifier: Modifier = Modifier,
    /** a feeding poured: bags, at (epoch ms) — kept on the sheet with the day */
    onLogFeeding: (Double, Long) -> Unit = { _, _ -> },
    /** v93: the day's feeding check (loaded at, empty at); null: not on this phone (closed batch) */
    onFeedCheck: ((String?, String?, Double?) -> Unit)? = null,
    /** v102: a feeding after the first: its old time (null: new), its time (null: take it out), its bags */
    onLaterFeeding: ((String?, String?, Double?) -> Unit)? = null,
    /** v110: the pans of a feeding after the first, or of yesterday's last, seen empty (day, the feeding's time; null: the day's first, the time) */
    onFeedEmpty: ((Int, String?, String) -> Unit)? = null,
    onUndoFeeding: () -> Unit = {},
    /** the weather at the farm acts on the house and the birds */
    weatherOn: Boolean = false,
    onWeatherOn: (Boolean) -> Unit = {},
    /** opens another day (a day tapped in the flock book) */
    onSelectDay: ((Int) -> Unit)? = null,
    /** sets the first and last barricade (ft from the front wall) from the day shown on */
    onBarricades: ((Double, Double, Double, Double) -> Unit)? = null,
    /** the flock's event log (v58), newest first: shown under the map */
    flockEvents: List<com.example.flock.data.FlockEventEntity> = emptyList(),
    /** the controller's readings for the day shown, and the newest one (v66: the sheet's Sensors tab) */
    sensors: List<com.example.flock.data.SensorReadingEntity> = emptyList(),
    /** v98: the house through the day, measured and expected */
    houseDay: List<com.example.flock.domain.HouseDay.Hour>? = null,
    /** v106: the farm's earlier batches for the feed (null: still being read, the page waits for them) */
    feedPast: List<com.example.flock.domain.FeedNeed.Past>? = emptyList(),
    latestSensor: com.example.flock.data.SensorReadingEntity? = null,
    /** v73: each day's house and outside air from the controller, by flock day (the flock book's highs) */
    dayClimate: Map<Int, com.example.flock.data.DayClimate> = emptyMap(),
    /** v74: the farm's own crowding cap from its earlier flocks (kg/m²) */
    crowdCap: Double? = null,
    /** v74: the sheet's last load and its state — old data is veiled, not shown as now */
    syncStatus: String = "synced",
    loadedAt: Long = 0L
) {
    // one scroll position for every day; the section being read stays put when the day changes
    val scroll = rememberScrollState()
    val anchors = remember { ScrollAnchors(scroll) }
    val day = entry?.dayNumber ?: Int.MIN_VALUE
    anchors.hasContent = entry != null
    androidx.compose.runtime.SideEffect { anchors.dayShown(day) }
    androidx.compose.runtime.LaunchedEffect(Unit) { androidx.compose.runtime.snapshotFlow { scroll.value }.collect { anchors.capture() } }
    androidx.compose.runtime.LaunchedEffect(day) {
        repeat(2) { androidx.compose.runtime.withFrameNanos { } }
        anchors.restoreTarget()?.let { scroll.scrollTo(it) }
        anchors.settled(day)
    }
    if (entry == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "No data for this day. Enter data in the ENTRY tab.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    // v66: the day's numbers are worked out off the screen's thread; until they are ready the day before stays on the
    // screen (with a thin bar at the top), so moving through the days never freezes it
    // v83: the flock's feeding as the farm picked it (kept on the phone)
    val ctxFeed = androidx.compose.ui.platform.LocalContext.current
    val feedKey = flock?.flockId ?: "none"
    var feedChoice by remember(feedKey) { mutableStateOf(com.example.flock.network.ViewPrefs.feedChoice(ctxFeed, feedKey)) }
    fun setFeedChoice(c: FeedChoice) { feedChoice = c; com.example.flock.network.ViewPrefs.setFeedChoice(ctxFeed, feedKey, c) }
    // v93: how far above its target the house ran on the day (the controller's own readings of this batch)
    val houseHeat = remember(sensors, flock?.flockId) {
        com.example.flock.domain.FeedDecision.heatExcessC(readingsOfBatch(sensors, flock?.flockId).first
            .mapNotNull { r -> r.avgTemp?.let { t -> Triple(r.epoch, t, r.humidity) } }) { ep -> sensors.firstOrNull { it.epoch == ep }?.targetTemp }
    }
    val built = androidx.compose.runtime.produceState<OutputData?>(null, flock, farm, entry, dailyRows, feedTypes, weather, hourly, isToday, weatherOn, feedChoice, houseHeat, houseDay, feedPast) {
        val past = feedPast ?: return@produceState
        // v68: a burst of changes (a sync, a save) is waited out briefly and worked out once, not once for each change
        if (value != null) kotlinx.coroutines.delay(OutputThreads.settleMs)
        value = kotlinx.coroutines.withContext(OutputThreads.dispatcher) {
            OutputData(flock, farm, entry, dailyRows, feedTypes, weather, hourly, isToday, weatherOn, feedChoice, houseHeat, houseDay, past).warm()
        }
    }
    val wantDay = entry.dayNumber
    val d = built.value ?: run {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(color = Color.White, modifier = Modifier.testTag("output_loading"))
        }
        return
    }
    val catching = d.day != wantDay
    @Suppress("NAME_SHADOWING") val entry = d.e
    @Suppress("NAME_SHADOWING") val isToday = d.isToday
    // feedings logged (on the sheet with their day; older ones kept on this phone) drive the coop's feeder; re-worked every 30 s
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val flockKey = flock?.flockId ?: "none"
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(30_000); now = System.currentTimeMillis() } }
    val zone = remember(farm.timeZone) { try { java.time.ZoneId.of(farm.timeZone) } catch (e: Exception) { java.time.ZoneId.systemDefault() } }
    val localEvents = remember(flockKey) { FeedLog.load(ctx, flockKey) }
    // feedings: those on the sheet, and on a day with none the model's own (the farm window feeds the birds at them)
    val due = if (isToday) now / 300_000 else 0L
    val events = remember(dailyRows, localEvents, zone, d, due) {
        val logged = feedEvents(dailyRows, localEvents, zone)
        val date = try { java.time.LocalDate.parse(entry.date) } catch (e: Exception) { null }
        val onDay = d.poured.isNotEmpty() || logged.any { date != null && java.time.Instant.ofEpochMilli(it.t).atZone(zone).toLocalDate() == date }
        // v101: a day with its first feeding entered is fed the rest of its bags at the plan's later times
        if (date == null) logged else if (onDay) {
            val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
            val of = logged.filter { java.time.Instant.ofEpochMilli(it.t).atZone(zone).toLocalDate() == date }
            // v102: the first feeding counts with the plan's bags when its own were not entered; a feeding that is due and not entered is still to come
            val fed = if (d.poured.isEmpty()) of.map { (it.t - start) / 3600_000.0 to it.bags } else d.poured.mapIndexed { k, (h, _) -> h to d.bagsOf(k, maxOf(d.feedings, d.poured.size)) }
            val nowH = if (isToday) (now - start) / 3600_000.0 else 0.0
            ((logged - of.toSet()) + (fed + restOfDay(fed, d.daySchedule(d.feedings).feeds, d.dayBags).map { (h, b) -> maxOf(h, nowH + 0.1) to b })
                .map { (h, b) -> FeedEvent(start + (h * 3600_000).toLong(), b) }).sortedBy { it.t }
        } else logged + d.daySchedule(d.feedings).feeds.mapIndexed { k, h ->
            FeedEvent(date.atStartOfDay(zone).toInstant().toEpochMilli() + (h * 3600_000).toLong(), d.bagsOf(k, d.feedings)) }.sortedBy { it.t }
    }
    // v123: the next feeding, when the farm set the ones to come: a notice 15 minutes before it (this phone's alerts on for the flock)
    val nextFeedings = d.daySchedule(d.feedOptions[d.pickedOption.coerceIn(0, d.feedOptions.size - 1)].feedings).feeds
    if (isToday) androidx.compose.runtime.LaunchedEffect(d.day, d.poured.size, nextFeedings, d.feedChoice) {
        val app = ctx.applicationContext
        val fc = d.feedChoice
        val set = fc.atDay == d.day || fc.splitDay == d.day || fc.bagsDay == d.day
        val k = d.poured.size
        val start = try { java.time.LocalDate.parse(entry.date).atStartOfDay(zone).toInstant().toEpochMilli() } catch (e: Exception) { null }
        val h = nextFeedings.getOrNull(k)
        if (set && h != null && start != null && com.example.flock.notify.HerePrefs.alerts(app, d.flock?.flockId))
            com.example.flock.notify.NextFeedNotify.schedule(app, start + (h * 3600_000).toLong(),
                "Feeding ${k + 1} at " + hhmmOf(h), "Day ${d.day} · " + Fmt.n(d.bagsOf(k, nextFeedings.size), 1) + " bags")
        else com.example.flock.notify.NextFeedNotify.cancel(app, keepShown = true)
    }
    // v110: "Pans empty?" at the hour the last feeding should run out, for every feeding
    if (isToday && onFeedEmpty != null && com.example.flock.notify.HerePrefs.alerts(ctx, d.flock?.flockId)) androidx.compose.runtime.LaunchedEffect(d.day, d.poured.size, d.pansOutH) {
        val out = d.pansOutH; val n = d.poured.size
        val start = try { java.time.LocalDate.parse(entry.date).atStartOfDay(zone).toInstant().toEpochMilli() } catch (e: Exception) { null }
        if (out != null && start != null && n > 0 && d.seenEmptyOf(d.e).lastOrNull() == null)
            com.example.flock.notify.FeedCheckNotify.scheduleAt(ctx.applicationContext, d.day, n, start + (out * 3600_000).toLong())
    }
    val light = LightProgram(d.lightH)
    // the time the page shows: today the clock (until the time slider is moved), another day midday
    val nowZ = remember(now, zone) { java.time.Instant.ofEpochMilli(now).atZone(zone) }
    var pinned by remember(d.day) { mutableStateOf<Int?>(null) }
    val live = isToday && pinned == null
    // (v61) a day gone by opens at its last time — everything that happened in it is in; a day to come at midday
    val minutesNow = pinned ?: if (isToday) nowZ.hour * 60 + nowZ.minute else if (d.isFuture) 12 * 60 else 1435
    val dayDate = remember(entry.date) { try { java.time.LocalDate.parse(entry.date) } catch (e: Exception) { null } }
    val viewZ = if (live || dayDate == null) nowZ else dayDate.atTime(minutesNow / 60, minutesNow % 60).atZone(zone)
    val viewMs = viewZ.toInstant().toEpochMilli()
    // v74: data that may be old is veiled, not shown as now: the sheet not read for 30 min (or out of reach), the
    // controller silent past its limit — each veil says since when, a tap lifts it
    fun hm(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    fun ago(ms: Long) = ((now - ms) / 60_000).let { m -> if (m < 60) "$m min" else "${m / 60} h ${m % 60} min" }
    val sheetStale: String? = if (!isToday) null else when {
        syncStatus == "offline" -> "Sheet " + (if (loadedAt > 0) hm(loadedAt) + " · " + ago(loadedAt) else "not reached")
        syncStatus == "synced" && loadedAt > 0 && now - loadedAt > SHEET_STALE_MS -> "Sheet " + hm(loadedAt) + " · " + ago(loadedAt)
        else -> null
    }
    // v117: said as what the sheet shows ("Controller 21:16" was read as the controller down while its PC had lost Google)
    val lastReadS = sensors.filter { it.isReading }.maxOfOrNull { it.epoch } ?: latestSensor?.takeIf { it.isReading }?.epoch
    val sensorStale: String? = latestSensor?.takeIf { isToday && (linkMarkedDown(it) || now / 1000 - (lastReadS ?: it.epoch) > CONTROLLER_STALE_S) }?.let {
        val since = (lastReadS ?: it.epoch) * 1000
        gapWords(it) + " since " + hm(since) + " · " + ago(since) }
    // when the day's entries were made: the weighing, else the last save on that day (the lifting keeps its own time, v57)
    val entryHHmm = remember(d) { d.entryAtMs?.let { java.time.Instant.ofEpochMilli(it).atZone(zone) }?.let { String.format("%02d:%02d", it.hour, it.minute) } }
    // v68: the controller's reading at the time shown (this batch's, within 6 minutes of it): the window's birds feel
    // the house as the controller measures it, and its numbers are shown on the window
    val batchSensors = remember(sensors, flock?.flockId) { readingsOfBatch(sensors, flock?.flockId).first }
    val params = remember { com.example.flock.models.ModelStore.params(ctx) }
    // v73: everything that follows the time shown is worked out off the screen's thread, once the rail rests; before the
    // day's entries were made the page shows the day as it stood then (every number projected)
    val tvKey = listOf(d, viewMs, events, batchSensors)
    val first = remember { timeViewOf(d, viewZ, events, zone, batchSensors, params, tvKey) }
    val tvState = androidx.compose.runtime.produceState(first, tvKey) {
        if (value.key != tvKey) value = kotlinx.coroutines.withContext(OutputThreads.dispatcher) { timeViewOf(d, viewZ, events, zone, batchSensors, params, tvKey) }
    }
    val tv = tvState.value
    val dv = tv.dv
    val view = tv.view
    val hour = tv.hour
    val air = dv.envAt(hour)
    val needsNow = tv.needs
    val feeder = tv.feeder
    val ctl = tv.ctl
    val houseMap = tv.houseMap
    // kept for the long-term data: the house map's run and the day's inputs and projections (one line each a day)
    androidx.compose.runtime.LaunchedEffect(flockKey, d.day, isToday) {
        if (isToday && flock != null) {
            val t = System.currentTimeMillis()
            val runs = listOf(houseMap.record(flockKey, d.day, t), dayRecord(d, flockKey, t))
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runs.forEach { com.example.flock.models.ModelStore.record(ctx, it) } }
        }
    }
    val ctlNow = ctl?.let { r ->
        ControllerNow(r.avgTemp, r.targetTemp, r.humidity, r.targetHum, r.feltTemp, r.ventLevel, r.heaterOn, r.fans,
            java.time.Instant.ofEpochSecond(r.epoch).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) },
            live = latestSensor != null && System.currentTimeMillis() / 1000 - latestSensor.epoch <= CONTROLLER_STALE_S)
    }
    val coop = CoopInput(
        age = dv.day, meanG = view.weightG.takeIf { dv.vk != ValueKind.PRESENT } ?: dv.bw, cvPct = dv.cvEst?.coerceIn(3.0, 20.0), live = dv.live, entry = dv.entryBirds, stage = dv.stage, light = light, feeder = feeder,
        zoneId = zone, airC = air?.air?.tempC ?: entry.tempIdeal, rhPct = air?.air?.rhPct ?: entry.rhIdeal, feelsC = air?.r?.feltC ?: dv.plan.comfort,
        chillC = com.example.flock.engine.IbController.levelChill(dv.minLevel, dv.day, dv.plan.comfort, dv.fanCfm, dv.plan.crossFt2),
        pressurePa = 22.5, litterC = dv.litterTemp.second, litterMoist = 25.0, bodyC = dv.bodyTemp.second,
        waterC = 18.0 to 21.0, waterPh = 6.0 to 6.8, travelM = ALLOWED_TRAVEL_M,
        layout = FarmLayout(farm.usableLengthFt, farm.usableWidthFt, dv.lineOrder, dv.lineGapFt, dv.lineStartFt, dv.panSpacingFt, dv.pansPerLine,
            dv.sensorPans, dv.feedPattern.on, dv.feedPattern.off, dv.pansInArea, NIPPLE_SPACING_FT, dv.drinkerLenFt, dv.drinkerHtIn * 0.0254,
            dv.barricadeFtNow, dv.live.toDouble() / dv.areaInUseFt2, dv.penStartFt),
        minVentCfmBird = dv.minVentCfmBird, minVentCfm = dv.minVentCfmBird * dv.live, idealC = entry.tempIdeal,
        nh3Max = entry.nh3Max, co2Max = entry.co2Max, ventC = dv.bodyTemp, feetC = dv.footTemp.second,
        breaths = dv.breathsIdeal, pantAbove = PANT_ABOVE_PER_MIN, weightMeasured = dv.vk == ValueKind.PRESENT,
        heatLoadC = air?.r?.heatLoadC ?: 0.0, airModelled = air != null, bodyNowC = air?.r?.bodyTempC, breathsNow = air?.r?.breathsPerMin,
        stateWord = air?.r?.state?.label, airFrom = air?.air?.source?.label,
        densityKgFt2 = dv.live * dv.bwNow / 1000.0 / dv.areaInUseFt2, cvEstimated = !dv.cvMeasured, compact = false,
        hungry = needsNow.hungry, thirsty = needsNow.thirsty, panting = needsNow.panting,
        atMs = if (live) null else viewMs, ft2PerBird = dv.space.ft2PerBird, roam = dv.roam,
        map = houseMap, facts = emptyList(), controller = ctlNow
    ).let { c ->
        if (ctl == null) c else c.copy(airC = ctl.avgTemp ?: c.airC, rhPct = ctl.humidity ?: c.rhPct, feelsC = ctl.feltTemp ?: c.feelsC,
            chillC = ctl.chill ?: c.chillC, heatLoadC = (ctl.feltTemp ?: ctl.avgTemp)?.let { it - dv.plan.comfort } ?: c.heatLoadC,
            airFrom = "the controller")
    }
    var confirmClose by remember { mutableStateOf(false) }

    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun minutesOf(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).let { it.hour * 60 + it.minute }
    val entryMin = d.entryAtMs?.let { minutesOf(it) }

    // the page's sections in the farm's order (v53): the birds (the window and their numbers), feed and floor, air and
    // ventilation, lifting, water, then the graphs and the records
    val tabs = listOf("birds" to "Birds & weather", "feed" to "Feed plan", "water" to "Water", "lift" to "Lifting", "graphs" to "Graphs")
    val dens = androidx.compose.ui.platform.LocalDensity.current
    var tabsPx by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val tabsDp = with(dens) { tabsPx.toDp() }
    val reading by remember { androidx.compose.runtime.derivedStateOf { anchors.currentOf(tabs.map { it.first }, scroll.value + tabsPx + with(dens) { 24.dp.toPx() }) } }
    // how many times to feed today: chosen in the feed card; the pans it opens count in the glance and the walk too
    val feedPick = dv.pickedOption
    val pat = dv.patternFor(feedPick)

    // v132: one Basic / Advanced for the whole page (kept on this phone)
    val adv = com.example.flock.ui.components.rememberAdvanced()
    androidx.compose.runtime.CompositionLocalProvider(LocalScrollAnchors provides anchors, com.example.flock.ui.components.LocalAdvanced provides adv.value) {
    Box(modifier.fillMaxSize().onGloballyPositioned { anchors.viewportTop = it.positionInRoot().y }) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(start = 30.dp, end = 12.dp, top = tabsDp + 6.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // next-ui: birds and weather — the birds' window (locked) with the house slider under it, the birds' numbers, then the house's
        // sensors, the controller and the air (ventilation in here too)
        Anchored("birds") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { com.example.flock.ui.components.SectionHead("Birds & weather") }
                com.example.flock.ui.components.ModeSwitch(adv)
            }
            val atR = remember(batchSensors, viewMs) { readingAt(batchSensors, viewMs / 1000) }
            val pins = remember(atR, farm.sensorSetup, farm.usableLengthFt) {
                if (atR == null) emptyList() else {
                    val v = com.example.flock.domain.Probes.values(atR.temps)
                    com.example.flock.domain.Sensors.probes(farm.sensorSetup, farm.usableLengthFt, v.keys).filter { it.on && v[it.k] != null }
                        .map { p -> SliderPin("T${p.k} " + Fmt.n(v.getValue(p.k), 1), p.lengthFt, heatColor(v.getValue(p.k), entry.tempMin, entry.tempMax)) } +
                    listOfNotNull(com.example.flock.domain.Sensors.humidity(farm.sensorSetup, farm.usableLengthFt, atR.humidity != null)?.let { h ->
                        atR.humidity?.let { rh -> SliderPin("H1 " + Fmt.n(rh, 0) + " %", h.lengthFt, humidColor(rh, entry.rhMin, entry.rhMax)) } })
                }
            }
            val extras = listOf(
                SliderLayer("Air temp", along = { x -> heatColor(houseMap.airC(x), entry.tempMin, entry.tempMax) }),
                SliderLayer("Walk to feed", below = { WalkFeedDrawing(dv, pat) }),
                SliderLayer("Walk to water", below = { WalkWaterDrawing(dv) }))
            val slider = remember(dv, pat, hour, houseMap) { isoFarmOf(dv, pat, dv.penStartFt, dv.barricadeFtNow, false, hour, houseMap) }
            Coop3D(coop.copy(feedTimes = dv.modelFeedTimes(dv.feedOptions[feedPick.coerceIn(0, dv.feedOptions.size - 1)].feedings)), extras = extras, pins = pins, slider = slider)
            StaleVeil(sheetStale) { BirdsSection(dv, view, entryHHmm, live, { pinned = null }, hour, tv.pre, tv.pre?.let { d.beforeEntry }) }
            // v68: only what needs doing (the important alerts), in short words
            AlertList(dv.allAlerts.filter { it.level >= 2 })
            // v86: the checks due by the birds' age today
            ChecksCard(dv.checksByAge, dv.flock?.flockId ?: "none", dv.day)
            // the house's sensors (numbers; their drawing is the slider above), the controller, then the air and ventilation
            HouseHeatMap(d, sensors, viewMs / 1000, drawing = false)
            if (sensors.isNotEmpty() || latestSensor != null) StaleVeil(sensorStale) { ControllerSection(d, sensors, latestSensor, viewMs, zone, onFarmChange) }
            if (adv.value || sensors.isEmpty()) AirSection(dv, hour, needsNow, weatherOn, onWeatherOn, houseMap, ctl, batchSensors)
        }
        // feed: the bags, the feedings, the split and the pans (the barricades are set in the entry form)
        Anchored("feed") {
            com.example.flock.ui.components.SectionHead("Feed plan")
            run {
            StaleVeil(sheetStale) { FeedSection(dv, feedPick, { setFeedChoice(dv.choiceOf(it)) }, needsNow, null, view, hour, advanced = adv.value,
            onBags = { b -> setFeedChoice(feedChoice.copy(bags = b, bagsDay = if (b == null) -1 else dv.day)) },
            onTimes = { t -> setFeedChoice(feedChoice.copy(at = t, atDay = if (t == null) -1 else dv.day)) }, onFeedCheck = onFeedCheck, onLaterFeeding = onLaterFeeding,
            nowH = if (isToday) nowZ.hour + nowZ.minute / 60.0 else null, onFeedEmpty = onFeedEmpty,
            onSplit = { s -> setFeedChoice(feedChoice.copy(split = s, splitDay = if (s == null) -1 else dv.day)) },
            onPlanChoice = { t, s, b -> setFeedChoice(feedChoice.copy(
                at = t ?: feedChoice.at, atDay = if (t != null) dv.day else feedChoice.atDay,
                split = s ?: feedChoice.split, splitDay = if (s != null) dv.day else feedChoice.splitDay,
                bags = b ?: feedChoice.bags, bagsDay = if (b != null) dv.day else feedChoice.bagsDay)) }) } } }
        Anchored("water") { com.example.flock.ui.components.SectionHead("Water"); WaterSection(dv, needsNow, onFarmChange, view) }
        Anchored("lift") { com.example.flock.ui.components.SectionHead("Lifting"); StaleVeil(sheetStale) { LiftSection(dv, view, crowdCap) } }
        Anchored("graphs") {
            com.example.flock.ui.components.SectionHead("Graphs & analysis")
            GraphsCard(d)
            if (adv.value) { AccuracyCard(d); TrendsSection(d) }
            FlockBookCard(d, dayClimate)
        }
        if (onCloseBatch != null && flock?.status != "closed") {
            OutlinedButton(onClick = { confirmClose = true }, modifier = Modifier.fillMaxWidth(),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassLine)) {
                Text("Close batch and save", color = MaterialTheme.colorScheme.onSurface)
            }
        }
        Spacer(modifier = Modifier.height(32.dp))
    }
    // the sections, always at the top: the one being read is lit, a tap goes to another
    SectionTabs(tabs, reading, onJump = { key ->
        anchors.topOf(key)?.let { y -> scope.launch { scroll.animateScrollTo((y - tabsPx - with(dens) { 8.dp.toPx() }.toInt()).coerceAtLeast(0)) } }
    }, modifier = Modifier.align(Alignment.TopStart).onGloballyPositioned { tabsPx = it.size.height })
    if (catching || tv.key != tvKey) androidx.compose.material3.LinearProgressIndicator(color = Color.White,
        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).testTag("output_catching"))
    // the time of the day: a rail down the right edge, opened by touching it
    TimeRail(minutesNow, if (isToday) nowZ.hour * 60 + nowZ.minute else null, entryMin, light, { pinned = it }, { pinned = null },
        side = if (isToday) 0 else if (dv.isFuture) 1 else -1,
        left = true, modifier = Modifier.align(Alignment.CenterStart).padding(top = tabsDp, bottom = 64.dp))
    // back to the present in one tap, wherever the page is scrolled to
    if (isToday && pinned != null) NowButton({ pinned = null }, Modifier.align(Alignment.BottomStart).padding(start = 8.dp, bottom = 12.dp))
    }
    }
    if (confirmClose) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("Close ${flock?.name ?: "batch"}?") },
            text = { Text("Saves every day of this batch to the Google Sheet, then marks it closed and read-only.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { confirmClose = false; onCloseBatch?.invoke() }) { Text("Close batch") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { confirmClose = false }) { Text("Cancel") } }
        )
    }
}

/**
 * The day clock — feed, water, walks, lights and the hot hours round the day — for the Tasks page, under the tasks.
 */
@Composable
fun DayClockSection(
    flock: FlockEntity?, farm: FarmEntity, entry: DailyDataEntity?, dailyRows: List<DailyDataEntity>, feedTypes: List<FeedTypeEntity>,
    weather: WeatherResult?, hourly: List<HourPoint>, isToday: Boolean, weatherOn: Boolean,
    houseDay: List<com.example.flock.domain.HouseDay.Hour>? = null,
    feedPast: List<com.example.flock.domain.FeedNeed.Past> = emptyList()
) {
    if (entry == null) return
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val choice = remember(flock) { com.example.flock.network.ViewPrefs.feedChoice(ctx, flock?.flockId ?: "none") }
    val d = remember(flock, farm, entry, dailyRows, feedTypes, weather, hourly, isToday, weatherOn, choice, houseDay, feedPast) {
        OutputData(flock, farm, entry, dailyRows, feedTypes, weather, hourly, isToday, weatherOn, choice, houseDay = houseDay, feedPast = feedPast)
    }
    val opt = d.chosen
    OutputCard(title = "Day clock", info = "clock") {
        FarmDayClock(d.daySchedule(opt?.feedings ?: d.feedings), farmZone(d.farm),
            amounts = DayAmounts(opt?.bagsPerFeeding, opt?.bagsPerLine, d.waterL / d.waterRefills,
                if (d.poured.isNotEmpty() || d.eatSpeed != null) (opt?.feedings ?: d.feedings).let { n -> List(d.daySchedule(n).feeds.size) { d.bagsOf(it, n) } } else null))
    }
}

/** The feed store on its own page: what came in, what was used and what is left, by feed type. */
@Composable
fun StockScreen(
    flock: FlockEntity?, farm: FarmEntity, entry: DailyDataEntity?, dailyRows: List<DailyDataEntity>,
    feedTypes: List<FeedTypeEntity> = emptyList(), modifier: Modifier = Modifier
) {
    if (entry == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No data for this day. Enter data in the ENTRY tab.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val d = remember(flock, farm, entry, dailyRows, feedTypes) { OutputData(flock, farm, entry, dailyRows, feedTypes, null, emptyList(), false) }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AlertList(d.stockAlerts)
        StockBlock(d)
        Spacer(modifier = Modifier.height(32.dp))
    }
}

/**
 * Log a feeding for the birds in the window: the bags poured into the lines and the time they were given
 * (now, unless another time is picked — a feeding given earlier can be logged afterwards).
 */
@Composable
private fun FeedEntryRow(d: OutputData, feeder: FeederState, zone: java.time.ZoneId, onFeed: (Double, Long) -> Unit, onUndo: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<String?>(null) }          // null = now
    val nowHHmm = java.time.ZonedDateTime.now(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    fun submit() {
        val bags = text.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 } ?: return
        val at = picked?.let { t ->
            val h = t.substringBefore(":").toIntOrNull() ?: return@let null
            val m = t.substringAfter(":").toIntOrNull() ?: return@let null
            val z = java.time.ZonedDateTime.now(zone).withHour(h).withMinute(m).withSecond(0).withNano(0)
            // a time later than now means that time yesterday
            (if (z.toInstant().toEpochMilli() > System.currentTimeMillis() + 60_000) z.minusDays(1) else z).toInstant().toEpochMilli()
        } ?: System.currentTimeMillis()
        onFeed(bags, at); text = ""; picked = null
    }
    Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp)).padding(10.dp).testTag("feed_log"),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Log a feeding", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal))
        com.example.flock.ui.components.TimePickerField(label = if (picked == null) "at, now" else "at", valueHHmm = picked ?: nowHHmm,
            onPick = { picked = it }, modifier = Modifier.fillMaxWidth().testTag("feed_time"))
        run {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = text, onValueChange = { text = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text("Bags fed") }, singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.weight(1f).testTag("feed_bags")
                )
                OutlinedButton(onClick = { submit() }, border = androidx.compose.foundation.BorderStroke(1.dp, GlassLine),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) { Text("Feed", color = MaterialTheme.colorScheme.onSurface) }
            }
            Text(
                "Given today ${Fmt.n(feeder.givenTodayBags, 2)} of ${Fmt.n(d.planBags, 2)} bags" +
                    (feeder.lastFedAt?.let { " · last at " + java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalTime().withNano(0).toString().take(5) } ?: ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (feeder.lastFedAt != null) androidx.compose.material3.TextButton(onClick = onUndo, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                Text("Undo last feeding", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

// =================================== tags ===================================

/** One line: the six value colours. */
@Composable
fun TagLegend() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(listOf(ValueKind.PRESENT, ValueKind.PREDICTED, ValueKind.IDEAL), listOf(ValueKind.COMMERCIAL, ValueKind.MIN, ValueKind.MAX)).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { k ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(7.dp).background(kindColor(k), CircleShape))
                        Spacer(Modifier.width(5.dp))
                        Text(kindTag(k), style = MaterialTheme.typography.labelMedium, color = kindColor(k), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun TagChip(k: ValueKind, modifier: Modifier = Modifier, text: String = kindTag(k), compact: Boolean = false) {
    Surface(color = kindWash(k), shape = RoundedCornerShape(6.dp), modifier = modifier) {
        Row(Modifier.padding(horizontal = if (compact) 4.dp else 7.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            Box(Modifier.size(if (compact) 6.dp else 8.dp).background(kindColor(k), CircleShape))
            Spacer(Modifier.width(if (compact) 3.dp else 5.dp))
            Text(text, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium)
                    .copy(fontWeight = FontWeight.Normal, color = kindColor(k)))
        }
    }
}

fun alertColor(level: Int): Color = when (level) { 2 -> StatusCrit; 1 -> StatusWarn; else -> ValuePresent }

// =================================== card + shared bits ===================================

/**
 * What a card sits in: nothing (v54, "no boundaries for topics and cards" — everything straight on the black, no outline,
 * no panel); kept as one place so the look can change together.
 */
@Composable
fun GlassBox(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

@Composable
fun OutputCard(
    title: String,
    info: String? = null,
    content: @Composable () -> Unit
) {
    val anchors = LocalScrollAnchors.current
    GlassBox(Modifier.fillMaxWidth().onGloballyPositioned { anchors?.report("card:$title", it.positionInRoot().y) }) {
        Column(modifier = Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.weight(1f))
                if (info != null) InfoButton(info)
            }
            content()
        }
    }
}

/** One part of a card that holds several: a thin line, its name (and ⓘ), then its numbers. */
@Composable
fun Part(title: String, info: String? = null, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                color = Color.White, modifier = Modifier.weight(1f))
            if (info != null) InfoButton(info)
        }
        content()
    }
}

data class GistItem(val label: String, val value: String, val sub: String, val kind: ValueKind = ValueKind.NEUTRAL)

@Composable
fun GistTile(item: GistItem, modifier: Modifier = Modifier) {
    val valColor = if (item.value == "—") kindColor(ValueKind.NEUTRAL) else kindColor(item.kind)
    Surface(color = Color.Black, shape = RoundedCornerShape(10.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GlassLine), modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)) {
            Text(item.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(item.value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal, fontFamily = com.example.ui.theme.NumberFont, fontSize = 16.sp),
                color = valColor, maxLines = 2)
            Text(item.sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Population size distribution from today's 5-spot weight sample — how big the birds are and how
 * uniform the flock is.
 */
@Composable
fun PopulationDistributionCard(entry: DailyDataEntity) {
    data class Loc(val label: String, val avg: Double, val count: Int)
    val locs = buildList {
        val pairs = listOf(
            "Spot 1" to (entry.w1 to entry.n1), "Spot 2" to (entry.w2 to entry.n2), "Spot 3" to (entry.w3 to entry.n3),
            "Spot 4" to (entry.w4 to entry.n4), "Spot 5" to (entry.w5 to entry.n5)
        )
        for ((label, wn) in pairs) {
            val w = wn.first ?: 0.0
            val n = wn.second ?: 0
            if (w > 0 && n > 0) add(Loc(label, w / n, n))
        }
    }

    OutputCard(title = "Bird size & uniformity") {
        if (locs.isEmpty()) {
            Text(
                "No weights entered today — weights shown are projected. Weigh 5 spots on the Entry tab to see the size spread.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@OutputCard
        }
        val totalN = locs.sumOf { it.count }
        val mean = entry.avgWeight ?: (locs.sumOf { it.avg * it.count } / totalN)
        val cv = entry.cv
        val minScale = mean * 0.8
        val maxScale = mean * 1.2

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GistTile(GistItem("Mean weight", "${Fmt.n(mean, 1)} g", "$totalN birds weighed", ValueKind.PRESENT), Modifier.weight(1f))
            GistTile(GistItem("CV", Fmt.n(cv, 2) + "%",
                if (cv == null) "need ≥ 2 spots" else if (cv < 10) "uniform" else if (cv < 12) "uneven" else "very uneven", ValueKind.PRESENT), Modifier.weight(1f))
            val spread = locs.maxOf { it.avg } - locs.minOf { it.avg }
            GistTile(GistItem("Spread", "${Fmt.n(spread, 1)} g", "lightest → heaviest", ValueKind.PRESENT), Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (loc in locs) {
                val frac = ((loc.avg - minScale) / (maxScale - minScale)).coerceIn(0.08, 1.0)
                val dev = if (mean > 0) (loc.avg - mean) / mean else 0.0
                val barColor = when {
                    abs(dev) <= 0.05 -> ValuePresent
                    abs(dev) <= 0.10 -> StatusWarn
                    else -> StatusCrit
                }
                Column(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    Text(Fmt.n(loc.avg, 1), style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal))
                    Box(modifier = Modifier.fillMaxWidth().height((frac * 110).dp).background(barColor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)))
                    Text(loc.label, style = MaterialTheme.typography.labelMedium)
                    Text("${loc.count} birds", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        val light = locs.count { it.avg < mean * 0.95 }
        val onTarget = locs.count { it.avg >= mean * 0.95 && it.avg <= mean * 1.05 }
        val heavy = locs.count { it.avg > mean * 1.05 }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BandChip("Light < 95%", light, StatusWarn, Modifier.weight(1f))
            BandChip("On target", onTarget, ValuePresent, Modifier.weight(1f))
            BandChip("Heavy > 105%", heavy, StatusCrit, Modifier.weight(1f))
        }
    }
}

@Composable
private fun BandChip(label: String, count: Int, color: Color, modifier: Modifier = Modifier) {
    Surface(color = Color.Black, shape = RoundedCornerShape(8.dp), border = androidx.compose.foundation.BorderStroke(1.dp, GlassLine), modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$count spots", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal, color = color, fontFamily = com.example.ui.theme.NumberFont))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

// =================================== scroll anchors ===================================

/**
 * Remembers which card is at the top of the screen (and how far into it) while scrolling, and puts the
 * same card back there after the day changes — cards above it may be taller or shorter on another day.
 */
class ScrollAnchors(private val scroll: androidx.compose.foundation.ScrollState) {
    var viewportTop = 0f
    var hasContent = true
    private val tops = HashMap<String, Float>()      // content y of each card
    private val seen = HashMap<String, Int>()         // layout generation each card was last placed in
    private var gen = 0
    private var shown = Int.MIN_VALUE + 1
    private var settledDay = Int.MIN_VALUE + 2
    private var stack: List<Pair<String, Float>> = emptyList()   // cards at/above the top, nearest first, with the offset into each
    fun report(key: String, rootY: Float) { tops[key] = rootY - viewportTop + scroll.value; seen[key] = gen }
    /** where the block [key] starts on the page (scroll position), when it has been laid out */
    fun topOf(key: String): Int? = tops[key]?.toInt()?.coerceAtLeast(0)
    /** the last of [keys] that starts above [y] (a scroll position): the section being read */
    fun currentOf(keys: List<String>, y: Float): String? = keys.lastOrNull { k -> tops[k]?.let { it <= y } == true } ?: keys.firstOrNull()
    fun dayShown(day: Int) { if (day != shown) { shown = day; gen++ } }
    fun settled(day: Int) { settledDay = day }
    fun capture() {
        if (shown != settledDay || !hasContent) return
        val v = scroll.value.toFloat()
        stack = tops.entries.filter { seen[it.key] == gen && it.value <= v + 2f }.sortedByDescending { it.value }.map { it.key to (v - it.value) }
    }
    fun restoreTarget(): Int? {
        if (!hasContent) return null
        val (k, off) = stack.firstOrNull { seen[it.first] == gen } ?: return null
        return ((tops[k] ?: return null) + off).toInt().coerceAtLeast(0)
    }
}

val LocalScrollAnchors = androidx.compose.runtime.staticCompositionLocalOf<ScrollAnchors?> { null }

/** v74: the sheet counts as old when it has not been read for this long (the page reads it every few minutes). */
const val SHEET_STALE_MS = 30 * 60_000L

/**
 * v74: a block that may show old data, veiled — blurred and dimmed, with since when on top; a tap on the mark lifts the
 * veil (and a second tap puts it back). [stale] null: shown as it is.
 */
@Composable
fun StaleVeil(stale: String?, content: @Composable () -> Unit) {
    var lifted by remember(stale == null) { mutableStateOf(false) }
    val veiled = stale != null && !lifted
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().then(if (veiled) Modifier.blur(4.dp).graphicsLayer { alpha = 0.45f } else Modifier),
            verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        if (stale != null) Surface(
            color = com.example.ui.theme.StatusWarn, shape = RoundedCornerShape(10.dp),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp).clickable { lifted = !lifted }.testTag("stale_veil")
        ) {
            Text("⚠ " + stale, style = MaterialTheme.typography.labelLarge, color = Color.White,
                maxLines = 1, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}

/** A block of the Output page that the scroll position can hold on to. */
@Composable
fun Anchored(key: String, content: @Composable () -> Unit) {
    val a = LocalScrollAnchors.current
    // a column (not a box): some blocks emit several cards, which must stack, not overlap
    Column(Modifier.fillMaxWidth().onGloballyPositioned { a?.report(key, it.positionInRoot().y) }, verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}


/** The house map's inputs for the hour shown: the barricades and lines, the birds, the house air and fans, the litter, the weather. */
fun houseMapOf(d: OutputData, hour: Int, params: com.example.flock.models.ModelParams = com.example.flock.models.ModelParams.DEFAULTS,
               ctl: com.example.flock.data.SensorReadingEntity? = null): com.example.flock.models.HouseMap.Field {
    val h = d.envAt(hour)
    val sky = d.env?.at(hour)
    val fans = h?.fans ?: d.minLevel.avgFans
    val lines = d.lineOrder.withIndex()
    // v71: with a controller reading the map's level is the house as measured (its air, its fans' air); the spread over
    // the floor stays the model's
    val houseC = ctl?.avgTemp ?: h?.air?.tempC ?: d.e.tempIdeal
    val houseRh = ctl?.humidity ?: h?.air?.rhPct ?: d.e.rhIdeal
    val airCfm = ctl?.airM3h?.let { it * com.example.flock.domain.Ventilation.M3H_TO_CFM } ?: (fans * d.fanCfm)
    val litter = litterOf(d, hour, ctl)
    // v107: each sensor's own reading where it hangs (before: only the controller's average of them)
    val now = ctl?.let { com.example.flock.domain.Probes.values(it.temps) }.orEmpty()
    val airPts = com.example.flock.domain.Sensors.probes(d.farm.sensorSetup, d.farm.usableLengthFt, now.keys).filter { it.on }.mapNotNull { p -> now[p.k]?.let { p.lengthFt to it } }
    val rhPt = ctl?.humidity?.let { rh -> com.example.flock.domain.Sensors.humidity(d.farm.sensorSetup, d.farm.usableLengthFt, true)?.let { it.lengthFt to rh } }
    return com.example.flock.models.HouseMap.field(com.example.flock.models.HouseMap.In(
        lengthFt = d.farm.usableLengthFt, widthFt = d.farm.usableWidthFt, penStartFt = d.penStartFt, penEndFt = d.barricadeFtNow,
        drinkerYFt = lines.filter { it.value == 'D' }.map { (it.index + 0.5) * d.lineGapFt },
        feederYFt = lines.filter { it.value == 'F' }.map { (it.index + 0.5) * d.lineGapFt },
        live = d.live, avgKg = d.bwNow / 1000.0,
        houseC = houseC, houseRh = houseRh,
        airCfm = airCfm, tunnel = airCfm > d.minLevel.avgFans * d.fanCfm * 1.5 + 0.5 * d.fanCfm, comfortC = d.plan.comfort,
        litterMoistPct = litter.moisturePct, litterWarmC = litter.tempC - houseC, floorLowC = d.litterTemp.first, floorHighC = d.litterTemp.third,
        measured = ctl?.avgTemp != null,
        densityIdeal = d.space.targetKgM2, densityMost = d.farm.densityCapDefault, rhIdeal = d.e.rhMax, rhMost = d.e.rhMax + 10,
        sources = com.example.flock.models.Sources(ctl?.gpsTemp ?: sky?.outC, ctl?.gpsRh ?: sky?.outRh), params = params, airPts = airPts, rhPt = rhPt))
}

/** The day as the models saw it: what was entered, the weather, and what was projected — one line a day in the model log. */
fun dayRecord(d: OutputData, flockId: String, atMs: Long): com.example.flock.models.ModelRecord {
    val e = d.e
    val m = d.mass
    return com.example.flock.models.ModelRecord("day", 1, 0, flockId, d.day, atMs,
        inputs = mapOf("date" to e.date, "liveBirds" to d.live, "mortality" to e.mortality, "avgWeightG" to e.avgWeight, "cv" to e.cv,
            "feedBagsUsed" to e.feedBagsUsed, "birdsLifted" to e.birdsLifted, "weightLiftedKg" to e.weightLifted,
            "penStartFt" to d.penStartFt, "penEndFt" to d.barricadeFtNow, "lightHours" to d.lightH,
            "outsideHours" to d.outsideHours.map { listOf(it.first, it.second, it.third) }, "weatherSource" to d.outsideSource.name,
            "sensors" to emptyList<Any>()),
        outputs = mapOf("ownBwTomorrowG" to d.own.weight.at(d.day + 1), "ownFeedTomorrowG" to d.own.feed.at(d.day + 1), "ownMortTomorrowPct" to d.own.mort.at(d.day + 1),
            "ownFcrTomorrow" to d.own.fcr.at(d.day + 1), "ownEntries" to d.own.weight.n.toDouble(), "bwG" to d.bw, "bwNowG" to d.bwNow, "fcr" to m?.fcr, "cfcr" to m?.cFcrCompany, "epef" to d.epef,
            "dayBags" to d.dayBags, "feedings" to d.feedings, "feedTimes" to d.modelFeedTimes(d.feedings), "waterL" to d.waterL,
            "kgM2" to d.space.kgM2, "walkFeedM" to d.feedWalkM(d.feedPattern), "walkWaterM" to d.waterWalkM,
            "expectedDeaths" to d.expectedDeaths, "litterMoistPct" to litterOf(d, 12).moisturePct))
}

/**
 * Everything on the page that follows the time shown (v73: worked out off the screen's thread once the rail rests):
 * [dv] the day as it stood then (before the day's entries were made: [OutputData.beforeEntry]), the clock's numbers,
 * [pre] what the app projected for that time before the day's entries (null when the day has none or the time is
 * before them), the likelihoods, the feeder, the controller's reading and the house map.
 */
class TimeView(val key: Any, val dv: OutputData, val view: OutputData.NowView, val pre: OutputData.NowView?, val hour: Int,
               val needs: com.example.flock.domain.FlockNeeds.State, val feeder: FeederState,
               val ctl: com.example.flock.data.SensorReadingEntity?, val houseMap: com.example.flock.models.HouseMap.Field)

fun timeViewOf(d: OutputData, viewZ: java.time.ZonedDateTime, events: List<FeedEvent>, zone: java.time.ZoneId,
               batchSensors: List<com.example.flock.data.SensorReadingEntity>, params: com.example.flock.models.ModelParams, key: Any): TimeView {
    val viewMs = viewZ.toInstant().toEpochMilli()
    val at = d.entryAtMs
    val dv = if (at != null && viewMs < at) d.beforeEntry ?: d else d
    val view = dv.nowView(viewZ)
    val pre = if (dv === d && at != null) d.beforeEntry?.nowView(viewZ) else null
    val hour = viewZ.hour
    val logged = loggedFeedings(events, viewMs, zone, dv.kgPerBag(dv.phase))
    val fed = if (logged.isNotEmpty()) logged else dv.plannedFeedings
    val needs = dv.needsAt(hour + viewZ.minute / 60.0, fed)
    val feeder = feederState(events, zone, needs, (dv.bagsFillOpen * dv.kgPerBag(dv.phase)).takeIf { it > 0 } ?: dv.giveKg)
    val ctl = readingAt(batchSensors, viewMs / 1000)?.takeIf { kotlin.math.abs(it.epoch - viewMs / 1000) <= CONTROLLER_STALE_S }
    return TimeView(key, dv, view, pre, hour, needs, feeder, ctl, houseMapOf(dv, hour, params, ctl))
}

/** Where the Output page works its numbers out (v66): off the screen's thread; tests set an immediate dispatcher. */
object OutputThreads {
    @Volatile var dispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
    /** how long a burst of changes is waited out before the page is worked out again (tests: 0) */
    @Volatile var settleMs: Long = 60
}
