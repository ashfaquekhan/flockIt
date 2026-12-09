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
                   val outAvgC: Double?, val outMaxC: Double?, val outAvgRh: Double?, val outMaxRh: Double?,
                   /** v84: the lows too */
                   val houseMinC: Double? = null, val houseMinRh: Double? = null, val outMinC: Double? = null, val outMinRh: Double? = null)

fun airSums(pts: List<AirPoint>, untilS: Long): AirSums {
    val p = pts.filter { it.s <= untilS }
    fun avg(f: (AirPoint) -> Double?) = p.mapNotNull(f).takeIf { it.isNotEmpty() }?.average()
    fun mx(f: (AirPoint) -> Double?) = p.mapNotNull(f).maxOrNull()
    fun mn(f: (AirPoint) -> Double?) = p.mapNotNull(f).minOrNull()
    return AirSums(avg { it.houseC }, mx { it.houseC }, p.filter { it.houseC != null }.maxByOrNull { it.houseC!! }?.s, avg { it.houseRh }, mx { it.houseRh },
        avg { it.outC }, mx { it.outC }, avg { it.outRh }, mx { it.outRh }, mn { it.houseC }, mn { it.houseRh }, mn { it.outC }, mn { it.outRh })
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
 * The day's air (v81): one plot. Temperature and Humidity are toggles (both can be on: °C on the left axis, % on the
 * right; humidity drawn dotted), and so are the sources — Sensor (the house and its setting, from the controller) and GPS
 * (the outside at the farm); more sensors join as more toggles. The values at the time read in a table on top; a red strip
 * under the plot where the house is out of the ideal. Tap or drag on the plot to read a moment; two fingers zoom.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ClimateChart(pts: List<AirPoint>, atS: Long, dayStartS: Long, e: DailyDataEntity, zone: java.time.ZoneId, modifier: Modifier = Modifier) {
    if (pts.isEmpty()) return
    var win by remember(dayStartS) { mutableStateOf(0f..DAY_S) }
    var showT by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var showH by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showSensor by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var showGps by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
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
    fun t1(x: Double?) = Fmt.n(x, 1)
    fun h0(x: Double?) = x?.let { Math.round(it).toString() } ?: "—"
    val hasSensor = pts.any { it.houseC != null || it.houseRh != null }
    val hasGps = pts.any { it.outC != null || it.outRh != null }
    Column(modifier.fillMaxWidth().testTag("climate_chart"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // toggles: what is measured, and where from (each on or off; at least one of each stays on)
        @Composable fun chip(name: String, on: Boolean, tag: String, enabled: Boolean = true, click: () -> Unit) =
            Text(name, style = MaterialTheme.typography.labelLarge, color = if (on) Color.Black else Color.White.copy(alpha = if (enabled) 1f else 0.35f), maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.background(if (on) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                    .border(1.dp, Color.White.copy(alpha = if (on) 1f else 0.4f), RoundedCornerShape(8.dp)).clickable(enabled = enabled) { click() }
                    .padding(horizontal = 10.dp, vertical = 7.dp).testTag(tag))
        androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            chip("Temperature", showT, "climate_pick_temp") { if (!showT || showH) showT = !showT }
            chip("Humidity", showH, "climate_pick_rh") { if (!showH || showT) showH = !showH }
            Spacer(Modifier.width(6.dp))
            chip("Sensor", showSensor && hasSensor, "climate_src_sensor", hasSensor) { if (!showSensor || showGps) showSensor = !showSensor }
            chip("GPS", showGps && hasGps, "climate_src_gps", hasGps) { if (!showGps || showSensor) showGps = !showGps }
        }
        val sens = showSensor && hasSensor; val gps = showGps && hasGps
        // the moment read: one row a line — its mark, its name, its °C and %
        Column(Modifier.fillMaxWidth().testTag("climate_readout"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(hhmm(cursor), style = big, color = Color.White, modifier = Modifier.weight(1f).testTag("climate_time"))
                if (showT) Text("°C", style = small, color = dim, textAlign = end, modifier = Modifier.width(104.dp))
                if (showH) Text("%", style = small, color = dim, textAlign = end, modifier = Modifier.width(60.dp))
            }
            @Composable fun row(name: String, c: Color, kind: Int, tv: String?, hv: String?, tc: Color = c, hc: Color = c) =
                Row(Modifier.testTag("climate_row_" + name.lowercase()), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.width(20.dp).height(10.dp)) {
                        if (kind == 2) drawRect(c.copy(alpha = 0.4f))
                        else drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3f * density,
                            pathEffect = if (kind == 1) PathEffect.dashPathEffect(floatArrayOf(4f * density, 3f * density)) else null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                    if (showT) Text(tv ?: "—", style = big, color = tc, maxLines = 1, textAlign = end, modifier = Modifier.width(104.dp))
                    if (showH) Text(hv ?: "—", style = big, color = hc, maxLines = 1, textAlign = end, modifier = Modifier.width(60.dp))
                }
            fun offT(x: Double?) = x != null && (x > e.tempMax || x < e.tempMin)
            fun offH(x: Double?) = x != null && (x > e.rhMax || x < e.rhMin)
            if (sens && (near.houseC != null || near.houseRh != null)) row("House", CHART_HOUSE, 0, near.houseC?.let { t1(it) }, near.houseRh?.let { h0(it) },
                if (offT(near.houseC)) CHART_OFF else CHART_HOUSE, if (offH(near.houseRh)) CHART_OFF else CHART_HOUSE)
            if (gps && (near.outC != null || near.outRh != null)) row("Outside", CHART_OUT, 0, near.outC?.let { t1(it) }, near.outRh?.let { h0(it) })
            if (sens && (near.setC != null || near.setRh != null)) row("Setting", CHART_SET, 1, near.setC?.let { t1(it) }, near.setRh?.let { h0(it) })
            row("Ideal", CHART_IDEAL, 2, t1(e.tempMin) + "–" + t1(e.tempMax), h0(e.rhMin) + "–" + h0(e.rhMax))
        }
        Canvas(Modifier.fillMaxWidth().height(240.dp).testTag("climate_canvas").pointerInput(dayStartS) {
            val padL = 34.dp.toPx(); val padR = 30.dp.toPx()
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
                        if (abs(moved.x) > slop * 0.6f && abs(moved.x) >= abs(moved.y) * 0.6f) mode = 1 else if (abs(moved.y) > slop * 1.5f) mode = 3
                    }
                    if (mode == 1) { val ch = ev.changes.first(); cur = sAt(ch.position.x); ch.consume() }
                } while (ev.changes.any { it.pressed })
                if (mode == 0) cur = sAt(down.position.x)
            }
        }) { drawClimate(pts, dayStartS, win, cursor, e, showT, showH, sens, gps) }
        if (win.start > 0f || win.endInclusive < DAY_S) Text("whole day", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
            modifier = Modifier.align(Alignment.End).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).clickable { win = 0f..DAY_S }
                .padding(horizontal = 10.dp, vertical = 4.dp).testTag("climate_reset"))
        // the day so far, up to the time on the rail: average and highest
        Column(Modifier.fillMaxWidth().testTag("climate_sums")) {
            Row { listOf("to ${hhmm(atS)}", "low", "avg", "high").forEachIndexed { i, t ->
                Text(t, style = small, color = dim, maxLines = 1, textAlign = if (i == 0) null else end, modifier = Modifier.weight(if (i == 0) 1.4f else 1f)) } }
            @Composable fun line(name: String, c: Color, l: String, a: String, h: String) = Row {
                Text(name, style = small, color = Color.White, maxLines = 1, modifier = Modifier.weight(1.4f))
                Text(l, style = small, color = c, maxLines = 1, textAlign = end, modifier = Modifier.weight(1f))
                Text(a, style = small, color = c, maxLines = 1, textAlign = end, modifier = Modifier.weight(1f))
                Text(h, style = small, color = c, maxLines = 1, textAlign = end, modifier = Modifier.weight(1f))
            }
            if (showT && sens) line("House °C", CHART_HOUSE, t1(sums.houseMinC), t1(sums.houseAvgC), t1(sums.houseMaxC))
            if (showT && gps) line("Outside °C", CHART_OUT, t1(sums.outMinC), t1(sums.outAvgC), t1(sums.outMaxC))
            if (showH && sens) line("House %", CHART_HOUSE, h0(sums.houseMinRh), h0(sums.houseAvgRh), h0(sums.houseMaxRh))
            if (showH && gps) line("Outside %", CHART_OUT, h0(sums.outMinRh), h0(sums.outAvgRh), h0(sums.outMaxRh))
        }
    }
}

private fun DrawScope.drawClimate(pts: List<AirPoint>, day0: Long, win: ClosedFloatingPointRange<Float>, cursor: Long, e: DailyDataEntity,
                                  showT: Boolean, showH: Boolean, sens: Boolean, gps: Boolean) {
    val px = density
    val padL = 34f * px; val padR = 30f * px; val padB = 18f * px; val strip = 6f * px; val top = 6f * px
    val gw = size.width - padL - padR
    val pH = size.height - padB - strip - 4f * px - top
    fun x(s: Long) = padL + ((s - day0 - win.start) / (win.endInclusive - win.start)) * gw
    // one scale for each quantity shown: °C on the left, % on the right
    fun scale(vals: List<Double>, step: Double, pct: Boolean): Pair<Double, Double> {
        var lo = kotlin.math.floor((vals.min() - step / 2) / step) * step
        var hi = kotlin.math.ceil((vals.max() + step / 2) / step) * step
        if (pct) { lo = lo.coerceAtLeast(0.0); hi = hi.coerceAtMost(100.0) }
        return lo to hi
    }
    val tVals = pts.flatMap { listOfNotNull(it.houseC.takeIf { sens }, it.setC.takeIf { sens }, it.outC.takeIf { gps }) } + listOf(e.tempMin, e.tempMax)
    val hVals = pts.flatMap { listOfNotNull(it.houseRh.takeIf { sens }, it.setRh.takeIf { sens }, it.outRh.takeIf { gps }) } + listOf(e.rhMin, e.rhMax)
    val (tLo, tHi) = scale(tVals, 2.0, false)
    val (hLo, hHi) = scale(hVals, 10.0, true)
    fun yT(v: Double) = (top + pH - (v - tLo) / (tHi - tLo) * pH).toFloat()
    fun yH(v: Double) = (top + pH - (v - hLo) / (hHi - hLo) * pH).toFloat()
    val nc = drawContext.canvas.nativeCanvas
    val lbl = Paint().apply { isAntiAlias = true; textSize = 10.5f * px; color = Color.White.copy(alpha = 0.6f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
    fun gridStep(lo: Double, hi: Double, base: Double) = run { var s = base; while ((hi - lo) / s > 6) s *= 2; s }
    if (showT) {
        lbl.textAlign = Paint.Align.RIGHT
        val gs = gridStep(tLo, tHi, 2.0); var g = kotlin.math.ceil(tLo / gs) * gs
        while (g <= tHi + 1e-9) { drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, yT(g)), Offset(padL + gw, yT(g)), 1f)
            nc.drawText(Math.round(g).toString() + "°", padL - 4f * px, yT(g) + 3.5f * px, lbl); g += gs }
    }
    if (showH) {
        lbl.textAlign = Paint.Align.LEFT
        val gs = gridStep(hLo, hHi, 10.0); var g = kotlin.math.ceil(hLo / gs) * gs
        while (g <= hHi + 1e-9) { if (!showT) drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, yH(g)), Offset(padL + gw, yH(g)), 1f)
            nc.drawText(Math.round(g).toString() + "%", padL + gw + 4f * px, yH(g) + 3.5f * px, lbl); g += gs }
    }
    lbl.textAlign = Paint.Align.CENTER
    val span = win.endInclusive - win.start
    val stepH = when { span <= 3 * 3600f -> 1; span <= 8 * 3600f -> 2; span <= 14 * 3600f -> 3; else -> 6 }
    for (hh in 0..24 step stepH) { val s = day0 + hh * 3600L; val xx = x(s); if (xx in padL..(padL + gw))
        nc.drawText(String.format("%02d", hh % 24), xx, size.height - 3f * px, lbl) }
    val stripY = top + pH + 4f * px
    val dots = PathEffect.dashPathEffect(floatArrayOf(2f * px, 3.5f * px))
    clipRect(padL, 0f, padL + gw, top + pH) {
        // the ideal: the temperature's band (the humidity's when only humidity is shown)
        if (showT) drawRect(CHART_IDEAL.copy(alpha = 0.22f), Offset(padL, yT(e.tempMax)), Size(gw, yT(e.tempMin) - yT(e.tempMax)))
        else drawRect(CHART_IDEAL.copy(alpha = 0.22f), Offset(padL, yH(e.rhMax)), Size(gw, yH(e.rhMin) - yH(e.rhMax)))
        fun series(c: Color, width: Float, f: (AirPoint) -> Double?, y: (Double) -> Float, eff: PathEffect?) {
            // v81: one path a line, so a dashed or dotted line keeps its pattern along it
            val path = Path()
            var prev: AirPoint? = null
            pts.forEach { p ->
                val v = f(p) ?: run { prev = null; return@forEach }
                val q = prev
                if (q != null && f(q) != null && p.s - q.s <= maxOf(CONTROLLER_STALE_S.toLong(), 3700L)) path.lineTo(x(p.s), y(v))
                else path.moveTo(x(p.s), y(v))
                prev = p
            }
            drawPath(path, c, style = Stroke(width * px, pathEffect = eff))
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px))
        if (showH) {
            if (sens) series(CHART_SET.copy(alpha = 0.7f), 1.3f, { it.setRh }, ::yH, dots)
            if (gps) series(CHART_OUT.copy(alpha = if (showT) 0.75f else 1f), 2f, { it.outRh }, ::yH, if (showT) dots else null)
            if (sens) series(CHART_HOUSE.copy(alpha = if (showT) 0.75f else 1f), 2.4f, { it.houseRh }, ::yH, if (showT) dots else null)
        }
        if (showT) {
            if (sens) series(CHART_SET, 1.5f, { it.setC }, ::yT, dash)
            if (gps) series(CHART_OUT, 2f, { it.outC }, ::yT, null)
            if (sens) series(CHART_HOUSE, 2.6f, { it.houseC }, ::yT, null)
        }
    }
    // the times the house was out of the ideal: a red strip under the plot
    val house: (AirPoint) -> Double? = if (showT) { p -> p.houseC } else { p -> p.houseRh }
    val lo = if (showT) e.tempMin else e.rhMin; val hi = if (showT) e.tempMax else e.rhMax
    clipRect(padL, stripY, padL + gw, stripY + strip) {
        drawRect(Color.White.copy(alpha = 0.06f), Offset(padL, stripY), Size(gw, strip))
        if (sens) {
            var prev: AirPoint? = null
            pts.forEach { p ->
                val v = house(p); val q = prev
                if (v != null && q != null && house(q) != null && (v > hi || v < lo) && p.s - q.s <= 3700L)
                    drawRect(CHART_OFF, Offset(x(q.s), stripY), Size((x(p.s) - x(q.s)).coerceAtLeast(1f), strip))
                if (v != null) prev = p
            }
        }
    }
    // the moment read: a line and a dot on each line
    val cx = x(cursor)
    if (cx in padL..(padL + gw)) {
        drawLine(Color.White.copy(alpha = 0.7f), Offset(cx, top), Offset(cx, stripY + strip), 1f * px)
        val near = pts.minByOrNull { abs(it.s - cursor) }
        if (near != null) {
            val nx = x(near.s)
            if (showH) {
                if (sens) near.setRh?.let { drawCircle(CHART_SET, 3f * px, Offset(nx, yH(it))) }
                if (gps) near.outRh?.let { drawCircle(CHART_OUT, 3.5f * px, Offset(nx, yH(it))) }
                if (sens) near.houseRh?.let { drawCircle(CHART_HOUSE, 4f * px, Offset(nx, yH(it))) }
            }
            if (showT) {
                if (sens) near.setC?.let { drawCircle(CHART_SET, 3f * px, Offset(nx, yT(it))) }
                if (gps) near.outC?.let { drawCircle(CHART_OUT, 3.5f * px, Offset(nx, yT(it))) }
                if (sens) near.houseC?.let { drawCircle(CHART_HOUSE, 4f * px, Offset(nx, yT(it))) }
            }
        }
    }
}
