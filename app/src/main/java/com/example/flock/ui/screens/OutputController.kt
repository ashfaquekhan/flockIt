package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.ui.Fmt

private val P = ValueKind.PRESENT
private val I = ValueKind.IDEAL
private val NE = ValueKind.NEUTRAL

/** How the link to the controller stands (v66): from the newest row of the Sensors tab. */
data class LinkState(val text: String, val good: Boolean)

/** A controller cycle comes about every 2 minutes: 6 minutes without one and the link is called down. */
const val CONTROLLER_STALE_S = 6 * 60

/**
 * v117: what stopped, in the farm's words. The app sees only the sheet: the uploader's own mark says the board was not
 * reached or the controller sent nothing; without a mark the readings stopped reaching the sheet (the farm PC, its
 * internet or its Google sign-in), and the controller itself may be fine.
 */
fun gapWords(latest: SensorReadingEntity): String = when (latest.status) {
    "offline" -> "Board not reached"
    "silent" -> "Controller silent"
    else -> "No readings"
}

/** v117: the uploader marked the link down (board not reached, controller silent) */
fun linkMarkedDown(latest: SensorReadingEntity) = !latest.isReading && latest.status in setOf("offline", "silent")

fun linkState(latest: SensorReadingEntity?, nowS: Long, zone: java.time.ZoneId): LinkState {
    if (latest == null) return LinkState("no readings yet: run the uploader on the farm PC", false)
    fun hhmm(ep: Long) = java.time.Instant.ofEpochSecond(ep).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    val ago = nowS - latest.epoch
    fun span(sec: Long) = when { sec < 90 * 60 -> "${maxOf(0, sec / 60)} min"; sec < 48 * 3600 -> "${sec / 3600} h"; else -> "${sec / 86400} days" }
    return when {
        linkMarkedDown(latest) -> LinkState("${gapWords(latest)} · ${hhmm(latest.epoch)}" + (latest.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), false)
        !latest.isReading -> LinkState("${latest.status} since ${hhmm(latest.epoch)}" + (latest.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), false)
        ago > CONTROLLER_STALE_S -> LinkState("No readings since ${hhmm(latest.epoch)} · ${span(ago)}", false)
        else -> LinkState("live · ${hhmm(latest.epoch)}, ${span(ago)} ago", true)
    }
}

/**
 * The day's rows split by batch (v67): the uploader sends every row to the one batch picked on the PC (its FlockId).
 * Rows of [flockId] (or with no batch, e.g. older rows) are this batch's; rows sent to another batch are only counted,
 * never shown as this batch's readings.
 */
fun readingsOfBatch(readings: List<SensorReadingEntity>, flockId: String?): Pair<List<SensorReadingEntity>, Int> {
    if (flockId.isNullOrBlank()) return readings to 0
    val (mine, other) = readings.partition { it.flockId.isBlank() || it.flockId == flockId }
    return mine to other.count { it.isReading }
}

/** The reading at [atS]: the last one at or before it on the day, else the first of the day. */
fun readingAt(readings: List<SensorReadingEntity>, atS: Long): SensorReadingEntity? {
    val r = readings.filter { it.isReading }
    return r.lastOrNull { it.epoch <= atS } ?: r.firstOrNull()
}

/**
 * The farm controller, as the board on its RS485 bus reads it (v68 layout): the link on top; the house temperature (the
 * mean of the controller's sensors — the single sensors stay in the sheet), the humidity and what the birds feel, large,
 * each with the controller's setting under it; then the rest in two quiet columns, no boxes; the day's chart last.
 * Measured numbers green, the controller's settings blue, names white.
 */
@Composable
fun ControllerSection(d: OutputData, all: List<SensorReadingEntity>, latest: SensorReadingEntity?, viewMs: Long, zone: java.time.ZoneId,
                      onFarmChange: ((com.example.flock.data.FarmEntity) -> Unit)? = null) {
    val nowS = System.currentTimeMillis() / 1000
    val link = linkState(latest, nowS, zone)
    val (readings, elsewhere) = readingsOfBatch(all, d.flock?.flockId)
    val r = readingAt(readings, viewMs / 1000)
    fun hhmm(ep: Long) = java.time.Instant.ofEpochSecond(ep).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    val meas = kindColor(P)
    val dim = Color.White.copy(alpha = 0.6f)
    val small = MaterialTheme.typography.labelMedium
    SectionCard(GIcon.CONTROL, "Controller", "controller") {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("controller_link")) {
            Canvas(Modifier.width(8.dp).height(8.dp)) { drawCircle(if (link.good) meas else TrendBad) }
            Spacer(Modifier.width(8.dp))
            Text(link.text, style = small, color = if (link.good) Color.White else TrendBad)
        }
        if (elsewhere > 0) Text("$elsewhere sent to another batch", style = small, color = TrendBad, modifier = Modifier.testTag("controller_other_batch"))
        if (r == null) {
            Text("No readings", style = small, color = dim)
            readings.filter { !it.isReading }.forEach { m ->
                Text("${hhmm(m.epoch)} ${m.status}" + (m.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = TrendBad)
            }
            return@SectionCard
        }
        Text(hhmm(r.epoch) + if (r.status == "partial") " · partial" else "",
            style = MaterialTheme.typography.labelSmall, color = if (r.status == "partial") TrendAverage else dim)
        // v70: the three that matter most as the page's other numbers are shown — the value, the ideal, the min and the
        // max with the range bar — and the controller's own setting under it
        val e = d.e
        LineList(listOf(
            PLine("House temp", r.avgTemp?.let { v(it, 1, P) } ?: vt("—", NE), "°C", rangeTrend(r.avgTemp, e.tempMin, e.tempMax),
                ideal = e.tempIdeal, actual = r.avgTemp, min = e.tempMin, max = e.tempMax,
                sub = r.targetTemp?.let { "controller set " + Fmt.n(it, 1) }, subKind = I, tag = "ctl_temp"),
            PLine("Humidity", r.humidity?.let { v(it, 0, P) } ?: vt("—", NE), "%", rangeTrend(r.humidity, e.rhMin, e.rhMax),
                ideal = e.rhIdeal, actual = r.humidity, min = e.rhMin, max = e.rhMax, dec = 0,
                sub = r.targetHum?.let { "controller set " + Fmt.n(it, 0) }, subKind = I, tag = "ctl_rh"),
            PLine("Birds feel", r.feltTemp?.let { v(it, 1, P) } ?: vt("—", NE), "°C", r.feltTemp?.let { trendOf(it, d.plan.comfort, Better.CLOSER) },
                ideal = d.plan.comfort, actual = r.feltTemp, dec = 1, better = Better.CLOSER, idealText = Fmt.n(d.plan.comfort, 1),
                refs = listOf("ideal " + Fmt.n(d.plan.comfort, 1) to kindColor(I)),
                sub = r.chill?.let { "chill " + Fmt.n(it, 1) }, subKind = P, tag = "ctl_felt"),
        ))
        Canvas(Modifier.fillMaxWidth().height(1.dp)) { drawRect(Color.White.copy(alpha = 0.12f)) }
        // the rest, two to a row: name in white, number in its colour
        val heat = when (r.heaterOn) { 1 -> "on" + (r.heaters.takeIf { it.isNotBlank() && it != "-" }?.let { " · $it" } ?: ""); 0 -> "off"; else -> "—" }
        val items = listOfNotNull(
            Triple("Ventilation", r.ventLevel?.let { "level $it" } ?: "—", "ctl_vent"),
            Triple("Fan cycle", if (r.onSec != null && r.cycleSec != null) "${r.onSec} s of ${r.cycleSec} s" else "—", "ctl_cycle"),
            Triple("Heaters", heat, "ctl_heat"),
            Triple("Exhaust fans", r.fans.ifBlank { "—" }.replace("-", "none").replace(" ", " · "), "ctl_fans"),
            r.airM3h?.let { Triple("Air", Fmt.i((it * com.example.flock.ui.U.CFM_PER_M3H).toInt()) + " cfm", "ctl_air") },
            Triple("Controller", if (r.running == 1) "stopped" else "running", "ctl_state"),
            Triple("Age", r.age?.let { "$it d" } ?: "—", "ctl_age"),
            Triple("Birds", listOfNotNull(r.birds?.let { Fmt.i(it) }, r.placed?.let { "of " + Fmt.i(it) + " placed" }).joinToString(" ").ifBlank { "—" }, "ctl_birds"),
            Triple("Outside", r.gpsTemp?.let { Fmt.n(it, 1) + "° · " + Fmt.n(r.gpsRh, 0) + "%" } ?: "weather not in yet", "ctl_gps"),
            Triple("The app", "day ${d.day} · " + Fmt.i(d.bookLive) + " birds", "ctl_app"),
        )
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth()) {
                    pair.forEach { (name, value, tag) ->
                        Column(Modifier.weight(1f).testTag(tag)) {
                            Text(name, style = MaterialTheme.typography.labelSmall, color = dim)
                            Text(value, style = small.copy(fontFamily = com.example.ui.theme.NumberFont),
                                color = if (tag == "ctl_app") Color.White else meas, maxLines = 1)
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        val dayStart = java.time.Instant.ofEpochMilli(viewMs).atZone(zone).toLocalDate().atStartOfDay(zone).toEpochSecond()
        val outside = d.hourly.filter { it.date == d.e.date }.map { (dayStart + it.hour * 3600L) to (it.tempC to it.rhPct) }
        ClimateChart(remember(readings, outside) { airPointsOf(readings, outside) }, viewMs / 1000, dayStart, d.e, zone)
        AlarmSettings(d.farm, onFarmChange, readings.lastOrNull { it.isReading })
    }
}

/**
 * The farm alarms (v69; v72: the settings are the farm's, saved for every phone with "Save for all phones"; whether this phone rings is its own switch).
 * v142: folded to one line until opened; the house's limits as four tiles, each sensor its own switch and limits ("like house" until set), and
 * how long a value must last before it rings (the same wait for all).
 */
@Composable
private fun AlarmSettings(farm: com.example.flock.data.FarmEntity, onFarmChange: ((com.example.flock.data.FarmEntity) -> Unit)?, r: SensorReadingEntity? = null) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val FA = com.example.flock.notify.FarmAlarms
    val S = com.example.flock.sync.SheetSchema
    val SN = com.example.flock.domain.Sensors
    var here by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(FA.ringsHere(ctx)) }
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // the farm's settings being edited; follows the farm when it changes (another phone, a sync)
    val savedRules = FA.rulesOf(farm)
    var edit by androidx.compose.runtime.remember(farm.alarmOfflineMin, farm.alarmColdBelow, farm.alarmHotAbove, farm.alarmHumAbove) { androidx.compose.runtime.mutableStateOf(savedRules) }
    val savedList = remember(farm.sensorSetup) { SN.parse(farm.sensorSetup) }
    var list by androidx.compose.runtime.remember(farm.sensorSetup) { androidx.compose.runtime.mutableStateOf(savedList) }
    var wait by androidx.compose.runtime.remember(farm.sensorSetup) { androidx.compose.runtime.mutableStateOf(SN.waitOf(farm.sensorSetup)) }
    var tile by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    val changed = edit.copy(sensors = savedRules.sensors, waitMin = savedRules.waitMin) != savedRules || list != savedList || wait != SN.waitOf(farm.sensorSetup)
    val dim = Color.White.copy(alpha = 0.6f)
    val mono = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val sky = Color(0xFF9EC3EA); val rose = Color(0xFFE8A0A0); val sand = Color(0xFFE9C48A); val sage = Color(0xFF8FD4B0)
    val canEdit = onFarmChange != null
    @Composable fun Toggle(on: Boolean, tag: String, set: (Boolean) -> Unit) = androidx.compose.material3.Switch(checked = on, modifier = Modifier.testTag(tag), onCheckedChange = set,
        colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White,
            uncheckedThumbColor = Color.White.copy(alpha = 0.7f), uncheckedTrackColor = Color.Black, uncheckedBorderColor = Color.White.copy(alpha = 0.5f)))
    @Composable fun Slide(name: String, value: Float, range: ClosedFloatingPointRange<Float>, step: Float, text: String, color: Color, tag: String, set: (Float) -> Unit) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                Text(text, style = mono, color = color, modifier = Modifier.testTag(tag))
            }
            androidx.compose.material3.Slider(value = value, onValueChange = { set((Math.round(it / step) * step)) }, valueRange = range, enabled = canEdit,
                steps = (((range.endInclusive - range.start) / step).toInt() - 1).coerceAtLeast(0), modifier = Modifier.fillMaxWidth().height(28.dp).testTag(tag + "_slider"),
                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = color, inactiveTrackColor = Color.White.copy(alpha = 0.15f),
                    activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent))
        }
    }
    fun deg(x: Double) = (if (x >= 0) "+" else "−") + Fmt.n(kotlin.math.abs(x), 1) + " °C"
    val offAt = S.ALARM_HUM_MAX
    Column(Modifier.fillMaxWidth().testTag("alarm_settings"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // folded: one line that says what rings
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 6.dp).testTag("alarm_open"), verticalAlignment = Alignment.CenterVertically) {
            Text("Alarms", style = MaterialTheme.typography.labelLarge, color = Color.White)
            Text("  " + listOfNotNull(if (here) "on" else "off here", "${edit.sensors.size.let { SN.alarmed(SN.encode(list)).size }} sensors", if (wait > 0) "wait $wait min" else null).joinToString(" · "),
                style = MaterialTheme.typography.labelMedium, color = if (here) dim else sand, modifier = Modifier.weight(1f))
            Text(if (open) "▴" else "▾", style = MaterialTheme.typography.titleMedium, color = Color.White)
        }
        if (!open) return@Column
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("On this phone", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            Toggle(here, "alarm_on") { FA.setRingsHere(ctx, it); here = it
                if (it) com.example.flock.notify.FarmWatch.start(ctx) else com.example.flock.notify.FarmWatch.stop(ctx) }
        }
        // v140: whether the phone lets the watch run while it is locked, and when it last did not
        if (here) {
            val W = com.example.flock.notify.FarmWatch
            var free by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(W.runsFreely(ctx)) }
            androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { free = W.runsFreely(ctx) }
            Row(Modifier.fillMaxWidth().then(if (free) Modifier else Modifier.clickable { W.askToRunFreely(ctx) }).padding(vertical = 2.dp).testTag("watch_free"), verticalAlignment = Alignment.CenterVertically) {
                Text("With the phone locked", style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                Text(if (free) "allowed" else "Allow", style = MaterialTheme.typography.labelLarge, color = if (free) sage else sand)
            }
            W.lastGap(ctx)?.let { (a, b) -> Row(Modifier.fillMaxWidth().testTag("watch_gap"), verticalAlignment = Alignment.CenterVertically) {
                fun t(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).let { String.format("%02d:%02d", it.hour, it.minute) }
                Text("Sheet not read", style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                Text(t(a) + "–" + t(b) + " · " + durText((b - a) / 3_600_000.0), style = mono, color = sand) } }
        }
        // the house: four tiles, one opens its slider
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("House", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            r?.avgTemp?.let { t -> Text(Fmt.n(t, 1) + " °C" + (r.targetTemp?.let { " · set " + Fmt.n(it, 1) } ?: ""), style = mono, color = dim) }
        }
        val tiles = listOf(Triple("alarm_cold", "Colder", "−" + Fmt.n(edit.coldBelow, 1) + " °C" to sky), Triple("alarm_hot", "Hotter", "+" + Fmt.n(edit.hotAbove, 1) + " °C" to rose),
            Triple("alarm_hum", "Humid", (if (edit.humAbove >= offAt) "off" else Fmt.n(edit.humAbove, 0) + " %") to sand), Triple("alarm_offline", "No reading", "${edit.offlineMin} min" to Color.White),
            Triple("alarm_wait", "Wait", (if (wait == 0) "none" else "$wait min") to Color.White))
        tiles.chunked(2).forEach { two -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            two.forEach { (tag, name, vc) -> Column(Modifier.weight(1f).background(if (tile == tag) Color(0xFF262C34) else Color(0xFF161A1F), androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                .clickable { tile = if (tile == tag) "" else tag }.padding(horizontal = 12.dp, vertical = 8.dp).testTag(tag + "_tile")) {
                Text(name, style = MaterialTheme.typography.labelSmall, color = dim)
                Text(vc.first, style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = vc.second, modifier = Modifier.testTag(tag)) } }
            if (two.size == 1) Spacer(Modifier.weight(1f)) } }
        when (tile) {
            "alarm_cold" -> Slide("Colder than set by", edit.coldBelow.toFloat(), S.ALARM_MARGIN_MIN.toFloat()..S.ALARM_MARGIN_MAX.toFloat(), 0.5f, "−" + Fmt.n(edit.coldBelow, 1) + " °C", sky, "alarm_cold_set") { edit = edit.copy(coldBelow = it.toDouble()) }
            "alarm_hot" -> Slide("Hotter than set by", edit.hotAbove.toFloat(), S.ALARM_MARGIN_MIN.toFloat()..S.ALARM_MARGIN_MAX.toFloat(), 0.5f, "+" + Fmt.n(edit.hotAbove, 1) + " °C", rose, "alarm_hot_set") { edit = edit.copy(hotAbove = it.toDouble()) }
            "alarm_hum" -> Slide("Humidity over", edit.humAbove.toFloat(), S.ALARM_HUM_MIN.toFloat()..S.ALARM_HUM_MAX.toFloat(), 5f, if (edit.humAbove >= offAt) "off" else Fmt.n(edit.humAbove, 0) + " %", sand, "alarm_hum_set") { edit = edit.copy(humAbove = it.toDouble()) }
            "alarm_offline" -> Slide("No reading for", edit.offlineMin.toFloat(), S.ALARM_OFFLINE_MIN.toFloat()..S.ALARM_OFFLINE_MAX.toFloat(), 1f, "${edit.offlineMin} min", Color.White, "alarm_offline_set") { edit = edit.copy(offlineMin = it.toInt()) }
            "alarm_wait" -> Slide("Rings when it lasts", wait.toFloat(), 0f..30f, 1f, if (wait == 0) "at once" else "$wait min", Color.White, "alarm_wait_set") { wait = it.toInt() }
        }
        // each sensor: its reading, its limit, its own switch; a tap opens its sliders
        if (list.isNotEmpty()) Text("Each sensor", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.padding(top = 6.dp))
        val temps = r?.let { com.example.flock.domain.Probes.values(it.temps) }.orEmpty()
        var sOpen by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
        list.forEach { s ->
            val value = if (s.kind == 'T') temps[s.n] else r?.humidity
            val lim = if (!s.on) "" else if (s.kind == 'T') listOfNotNull(s.cold?.let { "cold −" + Fmt.n(it, 1) }, s.hot?.let { "hot +" + Fmt.n(it, 1) }).joinToString(" · ").ifBlank { "like house" }
                else s.hum?.let { "over " + Fmt.n(it, 0) + " %" } ?: "like house"
            val over = value != null && r?.targetTemp != null && s.kind == 'T' && (value > r.targetTemp!! + (s.hot ?: edit.hotAbove) || value < r.targetTemp!! - (s.cold ?: edit.coldBelow))
            Row(Modifier.fillMaxWidth().then(if (s.on) Modifier.clickable { sOpen = if (sOpen == s.name) "" else s.name } else Modifier).padding(vertical = 2.dp).testTag("alarm_sensor_" + s.name),
                verticalAlignment = Alignment.CenterVertically) {
                Text(s.name, style = MaterialTheme.typography.titleMedium, color = if (s.on) Color.White else dim, modifier = Modifier.width(44.dp))
                Text(if (s.on) Math.round(s.lengthFt).toString() + " ft" else "—", style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.width(64.dp))
                Text(if (!s.on) "off" else value?.let { if (s.kind == 'T') Fmt.n(it, 1) + "°" else Fmt.n(it, 0) + " %" } ?: "—", style = mono,
                    color = if (!s.on) dim else if (over) sand else sage, modifier = Modifier.width(64.dp))
                Text(lim, style = MaterialTheme.typography.labelMedium, color = if (lim == "like house") dim else sand, modifier = Modifier.weight(1f))
                if (s.on) Toggle(s.alarm, "alarm_sensor_on_" + s.name) { v -> list = list.map { if (it.name == s.name) it.copy(alarm = v) else it } }
            }
            if (sOpen == s.name && s.on) Column(Modifier.fillMaxWidth().background(Color(0xFF161A1F), androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                fun set(f: (com.example.flock.domain.Sensors.Sensor) -> com.example.flock.domain.Sensors.Sensor) { list = list.map { if (it.name == s.name) f(it) else it } }
                if (s.kind == 'T') {
                    Slide("Colder", (s.cold ?: edit.coldBelow).toFloat(), S.ALARM_MARGIN_MIN.toFloat()..S.ALARM_MARGIN_MAX.toFloat(), 0.5f, "−" + Fmt.n(s.cold ?: edit.coldBelow, 1) + " °C", sky, "alarm_${s.name}_cold") { v -> set { it.copy(cold = v.toDouble()) } }
                    Slide("Hotter", (s.hot ?: edit.hotAbove).toFloat(), S.ALARM_MARGIN_MIN.toFloat()..S.ALARM_MARGIN_MAX.toFloat(), 0.5f, "+" + Fmt.n(s.hot ?: edit.hotAbove, 1) + " °C", rose, "alarm_${s.name}_hot") { v -> set { it.copy(hot = v.toDouble()) } }
                } else Slide("Humidity over", (s.hum ?: edit.humAbove).toFloat(), S.ALARM_HUM_MIN.toFloat()..(S.ALARM_HUM_MAX - 5).toFloat(), 5f, Fmt.n(s.hum ?: edit.humAbove, 0) + " %", sand, "alarm_${s.name}_hum") { v -> set { it.copy(hum = v.toDouble()) } }
                if (s.cold != null || s.hot != null || s.hum != null) Text("Like house", style = MaterialTheme.typography.labelLarge, color = Color.White,
                    modifier = Modifier.clickable { set { it.copy(cold = null, hot = null, hum = null) } }.padding(vertical = 6.dp).testTag("alarm_${s.name}_reset"))
            }
        }
        if (canEdit && changed) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Save for all phones", style = MaterialTheme.typography.labelLarge, color = Color.Black,
                modifier = Modifier.weight(1f).background(Color.White, androidx.compose.foundation.shape.RoundedCornerShape(50)).clickable {
                    onFarmChange?.invoke(farm.copy(alarmOfflineMin = edit.offlineMin, alarmColdBelow = edit.coldBelow, alarmHotAbove = edit.hotAbove, alarmHumAbove = edit.humAbove,
                        sensorSetup = SN.encode(list, wait)))
                }.padding(vertical = 10.dp).testTag("alarm_save"), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("Undo", style = MaterialTheme.typography.labelLarge, color = dim,
                modifier = Modifier.clickable { edit = savedRules; list = savedList; wait = SN.waitOf(farm.sensorSetup) }.padding(vertical = 6.dp).testTag("alarm_undo"))
        }
    }
}
