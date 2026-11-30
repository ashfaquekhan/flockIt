package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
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

fun linkState(latest: SensorReadingEntity?, nowS: Long, zone: java.time.ZoneId): LinkState {
    if (latest == null) return LinkState("no readings yet: run the uploader on the farm PC", false)
    fun hhmm(ep: Long) = java.time.Instant.ofEpochSecond(ep).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    val ago = nowS - latest.epoch
    fun span(sec: Long) = when { sec < 90 * 60 -> "${maxOf(0, sec / 60)} min"; sec < 48 * 3600 -> "${sec / 3600} h"; else -> "${sec / 86400} days" }
    return when {
        !latest.isReading -> LinkState("${latest.status} since ${hhmm(latest.epoch)}" + (latest.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), false)
        ago > CONTROLLER_STALE_S -> LinkState("connection lost · last reading ${hhmm(latest.epoch)} (${span(ago)} ago)", false)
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
fun ControllerSection(d: OutputData, all: List<SensorReadingEntity>, latest: SensorReadingEntity?, viewMs: Long, zone: java.time.ZoneId) {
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
        if (elsewhere > 0) Text("$elsewhere reading(s) of this day were sent to another batch: pick this batch in the uploader " +
            "on the farm PC (flockit_sheets.py select)", style = small, color = TrendBad, modifier = Modifier.testTag("controller_other_batch"))
        if (r == null) {
            Text(if (readings.isEmpty()) "No readings for this day." else "Only connection marks for this day.", style = small, color = dim)
            readings.filter { !it.isReading }.forEach { m ->
                Text("${hhmm(m.epoch)} ${m.status}" + (m.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = TrendBad)
            }
            return@SectionCard
        }
        Text("reading at ${hhmm(r.epoch)}" + if (r.status == "partial") " · part of this cycle lost, last good values" else "",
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
            r.airM3h?.let { Triple("Air", Fmt.i(it.toInt()) + " m³/h", "ctl_air") },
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
        ControllerDayChart(readings, viewMs / 1000, zone)
        AlarmSettings()
    }
}

/**
 * The farm alarms for this phone (v69): on or off, and when they ring — no reading for so many minutes, the house so many
 * °C under or over the controller's setting. Every phone with FlockIt rings on its own; Attended or Snooze on the alarm.
 */
@Composable
private fun AlarmSettings() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var r by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.example.flock.notify.FarmAlarms.rules(ctx)) }
    fun set(n: com.example.flock.notify.FarmAlarms.Rules) {
        com.example.flock.notify.FarmAlarms.setRules(ctx, n); r = com.example.flock.notify.FarmAlarms.rules(ctx)
        if (r.on) com.example.flock.notify.FarmWatch.start(ctx) else com.example.flock.notify.FarmWatch.stop(ctx)
    }
    val dim = Color.White.copy(alpha = 0.6f)
    val mono = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    Column(Modifier.fillMaxWidth().testTag("alarm_settings"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Alarms on this phone", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = r.on, onCheckedChange = { set(r.copy(on = it)) }, modifier = Modifier.testTag("alarm_on"),
                colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White,
                    uncheckedThumbColor = Color.White.copy(alpha = 0.7f), uncheckedTrackColor = Color.Black, uncheckedBorderColor = Color.White.copy(alpha = 0.5f)))
        }
        if (!r.on) return@Column
        @Composable fun Step(name: String, value: String, tag: String, minus: () -> Unit, plus: () -> Unit) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.labelMedium, color = dim, modifier = Modifier.weight(1f))
                Text("−", style = MaterialTheme.typography.titleMedium, color = Color.White,
                    modifier = Modifier.clickable { minus() }.padding(horizontal = 12.dp, vertical = 2.dp).testTag(tag + "_minus"))
                Text(value, style = mono, color = kindColor(I), modifier = Modifier.width(64.dp).testTag(tag),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text("+", style = MaterialTheme.typography.titleMedium, color = Color.White,
                    modifier = Modifier.clickable { plus() }.padding(horizontal = 12.dp, vertical = 2.dp).testTag(tag + "_plus"))
            }
        }
        Step("No reading for", "${r.offlineMin} min", "alarm_offline", { set(r.copy(offlineMin = r.offlineMin - 1)) }, { set(r.copy(offlineMin = r.offlineMin + 1)) })
        Step("Colder than set by", Fmt.n(r.coldBelow, 1) + " °C", "alarm_cold", { set(r.copy(coldBelow = r.coldBelow - 0.5)) }, { set(r.copy(coldBelow = r.coldBelow + 0.5)) })
        Step("Hotter than set by", Fmt.n(r.hotAbove, 1) + " °C", "alarm_hot", { set(r.copy(hotAbove = r.hotAbove - 0.5)) }, { set(r.copy(hotAbove = r.hotAbove + 0.5)) })
        Text("Rings until Attended (or Snooze 10 / 30 min) on each phone with FlockIt; checks every minute, also with the app closed.",
            style = MaterialTheme.typography.labelSmall, color = dim)
    }
}

/**
 * The day's house temperature (green) against the controller's target (blue) and the outside air at the farm (amber), 0–24 h;
 * a line breaks where readings are more than 6 minutes apart, and connection marks are red ticks on the base line.
 */
@Composable
private fun ControllerDayChart(readings: List<SensorReadingEntity>, atS: Long, zone: java.time.ZoneId) {
    val rs = readings.filter { it.isReading }
    if (rs.size < 2) return
    val day0 = java.time.Instant.ofEpochSecond(rs.first().epoch).atZone(zone).toLocalDate().atStartOfDay(zone).toEpochSecond()
    val vals = rs.flatMap { listOfNotNull(it.avgTemp, it.targetTemp, it.gpsTemp) }
    if (vals.isEmpty()) return
    val lo = kotlin.math.floor(vals.min() - 1); val hi = kotlin.math.ceil(vals.max() + 1)
    val cHouse = kindColor(P); val cSet = kindColor(I); val cOut = kindColor(ValueKind.PREDICTED)
    Column(Modifier.fillMaxWidth().testTag("ctl_chart")) {
        Canvas(Modifier.fillMaxWidth().height(110.dp)) {
            val w = size.width; val h = size.height - 8.dp.toPx()
            fun x(ep: Long) = ((ep - day0) / 86400f * w).coerceIn(0f, w)
            fun y(v: Double) = (h - (v - lo) / (hi - lo) * h).toFloat()
            for (k in 0..4) { val gx = w * k / 4; drawLine(Color.White.copy(alpha = 0.10f), Offset(gx, 0f), Offset(gx, h), 1f) }
            fun series(c: Color, f: (SensorReadingEntity) -> Double?) {
                val path = Path(); var prev: SensorReadingEntity? = null
                rs.forEach { r ->
                    val v = f(r) ?: run { prev = null; return@forEach }
                    val p = prev
                    if (p == null || r.epoch - p.epoch > CONTROLLER_STALE_S || f(p) == null) path.moveTo(x(r.epoch), y(v)) else path.lineTo(x(r.epoch), y(v))
                    prev = r
                }
                drawPath(path, c, style = Stroke(2.dp.toPx()))
            }
            series(cSet) { it.targetTemp }
            series(cOut) { it.gpsTemp }
            series(cHouse) { it.avgTemp }
            readings.filter { !it.isReading }.forEach { m -> drawLine(TrendBad, Offset(x(m.epoch), h), Offset(x(m.epoch), h + 8.dp.toPx()), 3.dp.toPx()) }
            drawLine(Color.White, Offset(x(atS), 0f), Offset(x(atS), h), 1.5.dp.toPx())
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            listOf("house" to cHouse, "set" to cSet, "outside" to cOut).forEach { (t, c) ->
                Canvas(Modifier.width(10.dp).height(3.dp)) { drawRect(c) }
                Spacer(Modifier.width(4.dp))
                Text(t, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                Spacer(Modifier.width(10.dp))
            }
            Spacer(Modifier.weight(1f))
            Text("${Fmt.n(lo, 0)}–${Fmt.n(hi, 0)} °C · 0–24 h", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
        }
    }
}
