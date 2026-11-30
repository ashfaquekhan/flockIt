package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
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
 * The farm controller, as the board on its RS485 bus reads it (v66): the house's own temperature and humidity against
 * the controller's targets, its ventilation, heaters and fans, and the outside air at the farm beside it — at the time
 * on the rail. Numbers here are measured (green); the targets are the controller's settings. A chart of the day under it.
 */
@Composable
fun ControllerSection(d: OutputData, all: List<SensorReadingEntity>, latest: SensorReadingEntity?, viewMs: Long, zone: java.time.ZoneId) {
    val nowS = System.currentTimeMillis() / 1000
    val (readings, elsewhere) = readingsOfBatch(all, d.flock?.flockId)
    val link = linkState(latest, nowS, zone)
    val r = readingAt(readings, viewMs / 1000)
    fun hhmm(ep: Long) = java.time.Instant.ofEpochSecond(ep).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    SectionCard(GIcon.CONTROL, "Controller", "controller") {
        Text(link.text, style = MaterialTheme.typography.labelMedium, color = if (link.good) kindColor(P) else TrendBad,
            modifier = Modifier.testTag("controller_link"))
        if (elsewhere > 0) Text("$elsewhere reading(s) of this day were sent to another batch: pick this batch in the uploader " +
            "on the farm PC (flockit_sheets.py select)", style = MaterialTheme.typography.labelMedium, color = TrendBad,
            modifier = Modifier.testTag("controller_other_batch"))
        if (r == null) {
            Text(if (readings.isEmpty()) "No readings for this day." else "Only connection marks for this day.",
                style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f))
            readings.filter { !it.isReading }.forEach { m ->
                Text("${hhmm(m.epoch)} ${m.status}" + (m.note.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = TrendBad)
            }
            return@SectionCard
        }
        val at = "at ${hhmm(r.epoch)}" + if (r.status == "partial") " · part of this cycle lost, last good values" else ""
        val stopped = r.running == 1
        val lines = buildList {
            add(PLine("House temp", v(r.avgTemp, 1, P), "°C", trendOf(r.avgTemp, r.targetTemp, Better.CLOSER, 1.0),
                refs = listOfNotNull(r.targetTemp?.let { "set " + Fmt.n(it, 1) to kindColor(I) }, "app ideal " + Fmt.n(d.e.tempIdeal, 1) to kindColor(I)),
                sub = at, subKind = null, actual = r.avgTemp, tag = "ctl_temp"))
            add(PLine("Birds feel", v(r.feltTemp, 1, P), "°C", null,
                refs = listOfNotNull(r.chill?.let { "chill " + Fmt.n(it, 1) to kindColor(P) }), tag = "ctl_felt"))
            add(PLine("Humidity", v(r.humidity, 0, P), "%", trendOf(r.humidity, r.targetHum, Better.CLOSER, 10.0),
                refs = listOfNotNull(r.targetHum?.let { "set " + Fmt.n(it, 0) to kindColor(I) }), actual = r.humidity, tag = "ctl_rh"))
            add(PLine("Outside (farm GPS)", if (r.gpsTemp != null) vt(Fmt.n(r.gpsTemp, 1) + " °C · " + Fmt.n(r.gpsRh, 0) + " %", P) else vt("—", NE), "",
                null, refs = emptyList(), sub = r.gpsAt.takeIf { it.isNotBlank() }?.let { "weather at $it" } ?: "weather not in yet",
                tag = "ctl_gps"))
            add(PLine("Ventilation level", vi(r.ventLevel, P), "", null, refs = listOfNotNull(r.airM3h?.let { Fmt.i(it.toInt()) + " m³/h" to kindColor(P) }),
                sub = if (r.onSec != null && r.cycleSec != null) "on ${r.onSec} s of a ${r.cycleSec} s cycle" else null, subKind = P, tag = "ctl_vent"))
            add(PLine("Heaters", vt(when (r.heaterOn) { 1 -> "on"; 0 -> "off"; else -> "—" }, P), "", null, refs = emptyList(),
                sub = r.heaters.takeIf { it.isNotBlank() && it != "-" }?.let { "heater $it" }, subKind = P, tag = "ctl_heat"))
            add(PLine("Exhaust fans on", vt(r.fans.ifBlank { "—" }.replace("-", "none"), P), "", null, refs = emptyList(), tag = "ctl_fans"))
            add(PLine("Controller", vt(if (stopped) "stopped" else "running", P), "", null, refs = emptyList(),
                sub = listOfNotNull(r.age?.let { "age $it d" }, r.birds?.let { Fmt.i(it) + " birds" }).joinToString(" · "), subKind = P, tag = "ctl_state"))
            add(PLine("The app", vt("day ${d.day}", P), "", null, refs = emptyList(), sub = Fmt.i(d.bookLive) + " birds by the count", subKind = P, tag = "ctl_app"))
            r.temps.split(";").mapIndexedNotNull { i, t -> t.takeIf { it.isNotBlank() }?.let { "T${i + 1} $it" } }.takeIf { it.isNotEmpty() }?.let {
                add(PLine("Sensors", vt(it.size.toString(), P), "", null, refs = emptyList(), sub = it.joinToString("  "), subKind = P, tag = "ctl_sensors"))
            }
        }
        LineList(lines)
        ControllerDayChart(readings, viewMs / 1000, zone)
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
