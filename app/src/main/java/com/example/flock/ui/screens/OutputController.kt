package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
        AlarmSettings(d.farm, onFarmChange)
    }
}

/**
 * The farm alarms (v69; v72: the settings are the farm's). When they ring — no reading for so many minutes, the house so
 * many °C under or over the controller's setting — is kept with the farm in the sheet, the same on every phone; a change
 * is saved for everyone with "Save for all phones". Whether this phone rings is its own switch.
 */
@Composable
private fun AlarmSettings(farm: com.example.flock.data.FarmEntity, onFarmChange: ((com.example.flock.data.FarmEntity) -> Unit)?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val FA = com.example.flock.notify.FarmAlarms
    val S = com.example.flock.sync.SheetSchema
    var here by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(FA.ringsHere(ctx)) }
    // the farm's settings being edited; follows the farm when it changes (another phone, a sync)
    var edit by androidx.compose.runtime.remember(farm.alarmOfflineMin, farm.alarmColdBelow, farm.alarmHotAbove, farm.alarmHumAbove) {
        androidx.compose.runtime.mutableStateOf(FA.rulesOf(farm)) }
    val saved = FA.rulesOf(farm)
    val dim = Color.White.copy(alpha = 0.6f)
    val mono = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    Column(Modifier.fillMaxWidth().testTag("alarm_settings"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Alarms on this phone", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = here, modifier = Modifier.testTag("alarm_on"),
                onCheckedChange = {
                    FA.setRingsHere(ctx, it); here = it
                    if (it) com.example.flock.notify.FarmWatch.start(ctx) else com.example.flock.notify.FarmWatch.stop(ctx)
                },
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White,
                    uncheckedThumbColor = Color.White.copy(alpha = 0.7f), uncheckedTrackColor = Color.Black, uncheckedBorderColor = Color.White.copy(alpha = 0.5f)))
        }
        // v140: whether the phone lets the watch run while it is locked, and when it last did not
        if (here) {
            val W = com.example.flock.notify.FarmWatch
            var free by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(W.runsFreely(ctx)) }
            androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { free = W.runsFreely(ctx) }
            Row(Modifier.fillMaxWidth().then(if (free) Modifier else Modifier.clickable { W.askToRunFreely(ctx) }).padding(vertical = 4.dp).testTag("watch_free"), verticalAlignment = Alignment.CenterVertically) {
                Text("With the phone locked", style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                Text(if (free) "allowed" else "Allow", style = MaterialTheme.typography.labelLarge, color = if (free) kindColor(I) else Color(0xFFE9C48A))
            }
            W.lastGap(ctx)?.let { (a, b) -> Row(Modifier.fillMaxWidth().testTag("watch_gap"), verticalAlignment = Alignment.CenterVertically) {
                fun t(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).let { String.format("%02d:%02d", it.hour, it.minute) }
                Text("Sheet not read", style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                Text(t(a) + "–" + t(b) + " · " + durText((b - a) / 3_600_000.0), style = mono, color = Color(0xFFE9C48A)) } }
        }
        val canEdit = onFarmChange != null
        @Composable fun Step(name: String, value: String, tag: String, minus: () -> Unit, plus: () -> Unit) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                if (canEdit) Text("−", style = MaterialTheme.typography.titleMedium, color = Color.White,
                    modifier = Modifier.clickable { minus() }.padding(horizontal = 12.dp, vertical = 2.dp).testTag(tag + "_minus"))
                Text(value, style = mono, color = kindColor(I), modifier = Modifier.width(64.dp).testTag(tag),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (canEdit) Text("+", style = MaterialTheme.typography.titleMedium, color = Color.White,
                    modifier = Modifier.clickable { plus() }.padding(horizontal = 12.dp, vertical = 2.dp).testTag(tag + "_plus"))
            }
        }
        fun mins(v: Int) = v.coerceIn(S.ALARM_OFFLINE_MIN, S.ALARM_OFFLINE_MAX)
        fun deg(v: Double) = v.coerceIn(S.ALARM_MARGIN_MIN, S.ALARM_MARGIN_MAX)
        Step("No reading for", "${edit.offlineMin} min", "alarm_offline", { edit = edit.copy(offlineMin = mins(edit.offlineMin - 1)) }, { edit = edit.copy(offlineMin = mins(edit.offlineMin + 1)) })
        Step("Colder than set by", Fmt.n(edit.coldBelow, 1) + " °C", "alarm_cold", { edit = edit.copy(coldBelow = deg(edit.coldBelow - 0.5)) }, { edit = edit.copy(coldBelow = deg(edit.coldBelow + 0.5)) })
        Step("Hotter than set by", Fmt.n(edit.hotAbove, 1) + " °C", "alarm_hot", { edit = edit.copy(hotAbove = deg(edit.hotAbove - 0.5)) }, { edit = edit.copy(hotAbove = deg(edit.hotAbove + 0.5)) })
        fun hum(v: Double) = v.coerceIn(S.ALARM_HUM_MIN, S.ALARM_HUM_MAX)
        Step("Humidity over", if (edit.humAbove >= S.ALARM_HUM_MAX) "off" else Fmt.n(edit.humAbove, 0) + " %", "alarm_hum",
            { edit = edit.copy(humAbove = hum(edit.humAbove - 5)) }, { edit = edit.copy(humAbove = hum(edit.humAbove + 5)) })
        if (canEdit && edit != saved) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Save", style = MaterialTheme.typography.labelLarge, color = Color.White,
                modifier = Modifier.clickable { onFarmChange?.invoke(farm.copy(alarmOfflineMin = edit.offlineMin, alarmColdBelow = edit.coldBelow, alarmHotAbove = edit.hotAbove, alarmHumAbove = edit.humAbove)) }
                    .padding(vertical = 6.dp).testTag("alarm_save"))
            Text("Undo", style = MaterialTheme.typography.labelLarge, color = dim,
                modifier = Modifier.clickable { edit = saved }.padding(vertical = 6.dp).testTag("alarm_undo"))
        }
    }
}
