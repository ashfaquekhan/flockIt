package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.SensorReadingEntity
import com.example.flock.ui.Fmt
import kotlin.math.abs

/** One moment of the day's air: the house (controller), its settings, and the outside (the farm's GPS weather). */
data class AirPoint(val s: Long, val houseC: Double?, val setC: Double?, val outC: Double?, val houseRh: Double?, val setRh: Double?, val outRh: Double?)

/** The day's air in numbers up to a time: average and highest of the house and the outside. */
data class AirSums(val houseAvgC: Double?, val houseMaxC: Double?, val houseMaxAt: Long?, val houseAvgRh: Double?, val houseMaxRh: Double?,
                   val outAvgC: Double?, val outMaxC: Double?, val outAvgRh: Double?, val outMaxRh: Double?)

fun airSums(pts: List<AirPoint>, untilS: Long): AirSums {
    val p = pts.filter { it.s <= untilS }
    fun avg(f: (AirPoint) -> Double?) = p.mapNotNull(f).takeIf { it.isNotEmpty() }?.average()
    fun mx(f: (AirPoint) -> Double?) = p.mapNotNull(f).maxOrNull()
    return AirSums(avg { it.houseC }, mx { it.houseC }, p.filter { it.houseC != null }.maxByOrNull { it.houseC!! }?.s, avg { it.houseRh }, mx { it.houseRh },
        avg { it.outC }, mx { it.outC }, avg { it.outRh }, mx { it.outRh })
}

/** The day's points: the controller's readings; without them, the weather's hours at the farm (outside only). */
fun airPointsOf(readings: List<SensorReadingEntity>, outsideHours: List<Pair<Long, Pair<Double, Double>>>): List<AirPoint> {
    val rs = readings.filter { it.isReading }
    if (rs.isNotEmpty()) return rs.map { AirPoint(it.epoch, it.avgTemp, it.targetTemp, it.gpsTemp, it.humidity, it.targetHum, it.gpsRh) }
    return outsideHours.map { (s, tr) -> AirPoint(s, null, null, tr.first, null, null, tr.second) }
}

private const val DAY_S = 86400f

/**
 * v75: the chart's own colours, one per line, used for nothing else: the house white, the outside sky blue, the
 * controller's setting yellow (dashed), the ideal a green band. v76: the house stays white; the times it is out of the
 * ideal are a red strip under the plot.
 */
val CHART_HOUSE = Color.White
val CHART_OUT = Color(0xFF5EC8F2)
val CHART_SET = Color(0xFFFFC94D)
val CHART_IDEAL = Color(0xFF3FBF7F)
val CHART_OFF = Color(0xFFE5533D)

/**
 * The day's air (v76): Temperature or Humidity (one at a time, picked on top), the values at the time read in a table,
 * the plot, a red strip where the house is out of the ideal, and a time slider under it. A tap on the plot or the slider
 * reads a moment; two fingers zoom along the day.
 */
@Composable
fun ClimateChart(pts: List<AirPoint>, atS: Long, dayStartS: Long, e: DailyDataEntity, zone: java.time.ZoneId, modifier: Modifier = Modifier) {
    if (pts.isEmpty()) return
    var win by remember(dayStartS) { mutableStateOf(0f..DAY_S) }
    var temp by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    // the time read: kept while the live clock ticks; a jump of the rail (more than 10 min) takes it back to the rail
    var cur by remember(dayStartS) { mutableStateOf<Long?>(null) }
    var railAt by remember(dayStartS) { mutableStateOf(atS) }
    androidx.compose.runtime.LaunchedEffect(atS) { if (abs(atS - railAt) > 600) { railAt = atS; cur = null } }
    val cursor = (cur ?: atS).coerceIn(dayStartS, dayStartS + DAY_S.toLong() - 60)
    val w by rememberUpdatedState(win)
    val sums = remember(pts, atS) { airSums(pts, atS) }
    fun hhmm(s: Long) = java.time.Instant.ofEpochSecond(s).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    val dim = Color.White.copy(alpha = 0.6f)
    val near = pts.minByOrNull { abs(it.s - cursor) }!!
    val big = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val small = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val end = androidx.compose.ui.text.style.TextAlign.End
    fun v(x: Double?) = if (temp) Fmt.n(x, 1) else x?.let { Math.round(it).toString() } ?: "—"
    val unit = if (temp) "°C" else "%"
    Column(modifier.fillMaxWidth().testTag("climate_chart"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Temperature | Humidity
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(true to "Temperature", false to "Humidity").forEach { (k, name) ->
                val on = k == temp
                Text(name, style = MaterialTheme.typography.labelLarge, color = if (on) Color.Black else Color.White, maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f).background(if (on) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = if (on) 1f else 0.4f), RoundedCornerShape(8.dp)).clickable { temp = k }
                        .padding(vertical = 8.dp).testTag(if (k) "climate_pick_temp" else "climate_pick_rh"))
            }
        }
        // the moment read: one row a line — its mark, its name, its value
        Column(Modifier.fillMaxWidth().testTag("climate_readout"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(hhmm(cursor), style = big, color = Color.White, modifier = Modifier.weight(1f).testTag("climate_time"))
                Text(unit, style = small, color = dim, textAlign = end)
            }
            @Composable fun row(name: String, c: Color, kind: Int, value: String, vc: Color = c) =
                Row(Modifier.testTag("climate_row_" + name.lowercase()), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.width(20.dp).height(10.dp)) {
                        if (kind == 2) drawRect(c.copy(alpha = 0.4f))
                        else drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3f * density,
                            pathEffect = if (kind == 1) PathEffect.dashPathEffect(floatArrayOf(4f * density, 3f * density)) else null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(value, style = big, color = vc, maxLines = 1, textAlign = end)
                }
            val house = if (temp) near.houseC else near.houseRh
            val lo = if (temp) e.tempMin else e.rhMin; val hi = if (temp) e.tempMax else e.rhMax
            if (house != null) row("House", CHART_HOUSE, 0, v(house), if (house > hi || house < lo) CHART_OFF else CHART_HOUSE)
            (if (temp) near.outC else near.outRh)?.let { row("Outside", CHART_OUT, 0, v(it)) }
            (if (temp) near.setC else near.setRh)?.let { row("Setting", CHART_SET, 1, v(it)) }
            row("Ideal", CHART_IDEAL, 2, v(lo) + "–" + v(hi))
        }
        Canvas(Modifier.fillMaxWidth().height(230.dp).testTag("climate_canvas").pointerInput(dayStartS) {
            val padL = 34.dp.toPx(); val padR = 8.dp.toPx()
            fun sAt(x: Float): Long { val gw = (size.width - padL - padR).coerceAtLeast(1f); val f = ((x - padL) / gw).coerceIn(0f, 1f)
                return dayStartS + (w.start + f * (w.endInclusive - w.start)).toLong() }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var cw = w
                var mode = 0          // 0 not yet known, 1 reading, 2 zoom, 3 the page scrolls
                var moved = Offset.Zero
                val slop = viewConfiguration.touchSlop
                do {
                    val ev = awaitPointerEvent()
                    val pressed = ev.changes.count { it.pressed }
                    if (pressed >= 2) {
                        mode = 2
                        val gw = (size.width - padL - padR).coerceAtLeast(1f)
                        val span = cw.endInclusive - cw.start
                        val zoom = ev.calculateZoom().coerceIn(0.5f, 2f)
                        val cx = ((ev.calculateCentroid().x - padL) / gw).coerceIn(0f, 1f)
                        val at = cw.start + cx * span
                        val ns = (span / zoom).coerceIn(1800f, DAY_S)
                        var a = at - cx * ns - ev.calculatePan().x / gw * ns
                        a = a.coerceIn(0f, DAY_S - ns)
                        cw = a..(a + ns); win = cw
                        ev.changes.forEach { it.consume() }
                    } else if (mode == 0) {
                        moved += ev.changes.first().positionChange()
                        // v76: a drag mostly sideways reads (a diagonal one too); only a clearly upright one scrolls the page
                        if (abs(moved.x) > slop * 0.6f && abs(moved.x) >= abs(moved.y) * 0.6f) mode = 1 else if (abs(moved.y) > slop * 1.5f) mode = 3
                    }
                    if (mode == 1) { val ch = ev.changes.first(); cur = sAt(ch.position.x); ch.consume() }
                } while (ev.changes.any { it.pressed })
                if (mode == 0) cur = sAt(down.position.x)
            }
        }) { drawClimate(pts, dayStartS, win, cursor, e, temp) }
        // the time, as a slider the thumb can always take
        androidx.compose.material3.Slider(
            value = ((cursor - dayStartS).toFloat()).coerceIn(win.start, win.endInclusive),
            onValueChange = { cur = dayStartS + it.toLong() },
            valueRange = win,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White.copy(alpha = 0.7f),
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth().testTag("climate_slider"))
        if (win.start > 0f || win.endInclusive < DAY_S) Text("whole day", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
            modifier = Modifier.align(Alignment.End).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).clickable { win = 0f..DAY_S }
                .padding(horizontal = 10.dp, vertical = 4.dp).testTag("climate_reset"))
        // the day so far, up to the time on the rail: average and highest
        Column(Modifier.fillMaxWidth().testTag("climate_sums")) {
            Row { listOf("to ${hhmm(atS)}", "avg $unit", "high $unit").forEachIndexed { i, t ->
                Text(t, style = small, color = dim, maxLines = 1, textAlign = if (i == 0) null else end, modifier = Modifier.weight(if (i == 0) 1.4f else 1f)) } }
            @Composable fun line(name: String, c: Color, a: Double?, h: Double?) = Row {
                Text(name, style = small, color = Color.White, maxLines = 1, modifier = Modifier.weight(1.4f))
                Text(v(a), style = small, color = c, maxLines = 1, textAlign = end, modifier = Modifier.weight(1f))
                Text(v(h), style = small, color = c, maxLines = 1, textAlign = end, modifier = Modifier.weight(1f))
            }
            if (temp) { line("House", CHART_HOUSE, sums.houseAvgC, sums.houseMaxC); line("Outside", CHART_OUT, sums.outAvgC, sums.outMaxC) }
            else { line("House", CHART_HOUSE, sums.houseAvgRh, sums.houseMaxRh); line("Outside", CHART_OUT, sums.outAvgRh, sums.outMaxRh) }
        }
    }
}

private fun DrawScope.drawClimate(pts: List<AirPoint>, day0: Long, win: ClosedFloatingPointRange<Float>, cursor: Long, e: DailyDataEntity, temp: Boolean) {
    val px = density
    val padL = 34f * px; val padR = 8f * px; val padB = 18f * px; val strip = 6f * px; val top = 6f * px
    val gw = size.width - padL - padR
    val pH = size.height - padB - strip - 4f * px - top
    fun x(s: Long) = padL + ((s - day0 - win.start) / (win.endInclusive - win.start)) * gw
    val house: (AirPoint) -> Double? = if (temp) { p -> p.houseC } else { p -> p.houseRh }
    val out: (AirPoint) -> Double? = if (temp) { p -> p.outC } else { p -> p.outRh }
    val set: (AirPoint) -> Double? = if (temp) { p -> p.setC } else { p -> p.setRh }
    val lo = if (temp) e.tempMin else e.rhMin; val hi = if (temp) e.tempMax else e.rhMax
    val vals = pts.flatMap { listOfNotNull(house(it), out(it), set(it)) } + listOf(lo, hi)
    val stepV = if (temp) 2.0 else 10.0
    var vLo = kotlin.math.floor((vals.min() - stepV / 2) / stepV) * stepV
    var vHi = kotlin.math.ceil((vals.max() + stepV / 2) / stepV) * stepV
    if (!temp) { vLo = vLo.coerceAtLeast(0.0); vHi = vHi.coerceAtMost(100.0) }
    val gridStep = run { var s = stepV; while ((vHi - vLo) / s > 6) s *= 2; s }
    fun y(v: Double) = (top + pH - (v - vLo) / (vHi - vLo) * pH).toFloat()
    val nc = drawContext.canvas.nativeCanvas
    val lbl = Paint().apply { isAntiAlias = true; textSize = 10.5f * px; color = Color.White.copy(alpha = 0.6f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
    lbl.textAlign = Paint.Align.RIGHT
    var g = kotlin.math.ceil(vLo / gridStep) * gridStep
    while (g <= vHi + 1e-9) {
        drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, y(g)), Offset(padL + gw, y(g)), 1f)
        nc.drawText(Math.round(g).toString(), padL - 4f * px, y(g) + 3.5f * px, lbl); g += gridStep
    }
    lbl.textAlign = Paint.Align.CENTER
    val span = win.endInclusive - win.start
    val stepH = when { span <= 3 * 3600f -> 1; span <= 8 * 3600f -> 2; span <= 14 * 3600f -> 3; else -> 6 }
    for (hh in 0..24 step stepH) { val s = day0 + hh * 3600L; val xx = x(s); if (xx in padL..(padL + gw))
        nc.drawText(String.format("%02d", hh % 24), xx, size.height - 3f * px, lbl) }
    val stripY = top + pH + 4f * px
    clipRect(padL, 0f, padL + gw, top + pH) {
        drawRect(CHART_IDEAL.copy(alpha = 0.22f), Offset(padL, y(hi)), Size(gw, y(lo) - y(hi)))
        fun series(c: Color, width: Float, f: (AirPoint) -> Double?, dashed: Boolean = false) {
            var prev: AirPoint? = null
            val eff = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)) else null
            pts.forEach { p ->
                val v = f(p) ?: run { prev = null; return@forEach }
                val q = prev; val qv = q?.let(f)
                if (q != null && qv != null && p.s - q.s <= maxOf(CONTROLLER_STALE_S.toLong(), 3700L))
                    drawLine(c, Offset(x(q.s), y(qv)), Offset(x(p.s), y(v)), width * px, pathEffect = eff)
                prev = p
            }
        }
        series(CHART_SET, 1.5f, set, dashed = true)
        series(CHART_OUT, 2f, out)
        series(CHART_HOUSE, 2.6f, house)
    }
    // the times the house was out of the ideal: a red strip under the plot
    clipRect(padL, stripY, padL + gw, stripY + strip) {
        drawRect(Color.White.copy(alpha = 0.06f), Offset(padL, stripY), Size(gw, strip))
        var prev: AirPoint? = null
        pts.forEach { p ->
            val v = house(p); val q = prev
            if (v != null && q != null && house(q) != null && (v > hi || v < lo) && p.s - q.s <= 3700L)
                drawRect(CHART_OFF, Offset(x(q.s), stripY), Size((x(p.s) - x(q.s)).coerceAtLeast(1f), strip))
            if (v != null) prev = p
        }
    }
    // the moment read: a line and a dot on each line
    val cx = x(cursor)
    if (cx in padL..(padL + gw)) {
        drawLine(Color.White.copy(alpha = 0.7f), Offset(cx, top), Offset(cx, stripY + strip), 1f * px)
        val near = pts.minByOrNull { abs(it.s - cursor) }
        if (near != null) {
            val nx = x(near.s)
            set(near)?.let { drawCircle(CHART_SET, 3f * px, Offset(nx, y(it))) }
            out(near)?.let { drawCircle(CHART_OUT, 3.5f * px, Offset(nx, y(it))) }
            house(near)?.let { drawCircle(CHART_HOUSE, 4f * px, Offset(nx, y(it))) }
        }
    }
}
