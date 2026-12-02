package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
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
 * v75: the chart's own colours, one per line and the same in both panels, used for nothing else: the house white, the
 * outside sky blue, the controller's setting yellow (dashed), the ideal a green band; red only where the house is out of it.
 */
val CHART_HOUSE = Color.White
val CHART_OUT = Color(0xFF5EC8F2)
val CHART_SET = Color(0xFFFFC94D)
val CHART_IDEAL = Color(0xFF3FBF7F)
val CHART_OFF = Color(0xFFE5533D)

/**
 * The day's air (v75): temperature above, humidity below, on one time axis. On top, a table of the moment read (house,
 * outside, setting, ideal) in the lines' own colours; under the chart the day to the time shown. A tap or a sideways drag
 * reads a moment; two fingers zoom and move along the day.
 */
@Composable
fun ClimateChart(pts: List<AirPoint>, atS: Long, dayStartS: Long, e: DailyDataEntity, zone: java.time.ZoneId, modifier: Modifier = Modifier) {
    if (pts.isEmpty()) return
    var win by remember(dayStartS) { mutableStateOf(0f..DAY_S) }
    var cur by remember(dayStartS, atS) { mutableStateOf<Long?>(null) }
    val cursor = cur ?: atS
    val w by rememberUpdatedState(win)
    val sums = remember(pts, atS) { airSums(pts, atS) }
    fun hhmm(s: Long) = java.time.Instant.ofEpochSecond(s).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) }
    val dim = Color.White.copy(alpha = 0.6f)
    val near = pts.minByOrNull { abs(it.s - cursor) }!!
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    val small = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.NumberFont)
    val end = androidx.compose.ui.text.style.TextAlign.End
    fun i0(x: Double?) = x?.let { Math.round(it).toString() } ?: "—"
    Column(modifier.fillMaxWidth().testTag("climate_chart"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // the moment read: one row a line — its mark, its name, °C and %
        Column(Modifier.fillMaxWidth().testTag("climate_readout"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(hhmm(near.s), style = num, color = Color.White, modifier = Modifier.weight(1.6f))
                Text("°C", style = small, color = dim, modifier = Modifier.weight(1.4f), textAlign = end)
                Text("%", style = small, color = dim, modifier = Modifier.weight(1f), textAlign = end)
            }
            @Composable fun row(name: String, c: Color, kind: Int, t: String, r: String, tc: Color = c, rc: Color = c) =
                Row(Modifier.testTag("climate_row_" + name.lowercase()), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.width(18.dp).height(10.dp)) {
                        if (kind == 2) drawRect(c.copy(alpha = 0.35f))
                        else drawLine(c, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 3f * density,
                            pathEffect = if (kind == 1) PathEffect.dashPathEffect(floatArrayOf(4f * density, 3f * density)) else null)
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1.6f), maxLines = 1)
                    Text(t, style = num, color = tc, maxLines = 1, modifier = Modifier.weight(1.4f), textAlign = end)
                    Text(r, style = num, color = rc, maxLines = 1, modifier = Modifier.weight(1f), textAlign = end)
                }
            val offC = near.houseC?.let { it > e.tempMax || it < e.tempMin } == true
            val offRh = near.houseRh?.let { it > e.rhMax || it < e.rhMin } == true
            if (near.houseC != null || near.houseRh != null) row("House", CHART_HOUSE, 0, Fmt.n(near.houseC, 1), i0(near.houseRh),
                if (offC) CHART_OFF else CHART_HOUSE, if (offRh) CHART_OFF else CHART_HOUSE)
            if (near.outC != null || near.outRh != null) row("Outside", CHART_OUT, 0, Fmt.n(near.outC, 1), i0(near.outRh))
            if (near.setC != null || near.setRh != null) row("Setting", CHART_SET, 1, Fmt.n(near.setC, 1), i0(near.setRh))
            row("Ideal", CHART_IDEAL, 2, Fmt.n(e.tempMin, 1) + "–" + Fmt.n(e.tempMax, 1), i0(e.rhMin) + "–" + i0(e.rhMax))
        }
        Canvas(Modifier.fillMaxWidth().height(300.dp).testTag("climate_canvas").pointerInput(dayStartS) {
            val padL = 34.dp.toPx(); val padR = 8.dp.toPx()
            fun sAt(x: Float): Long { val gw = (size.width - padL - padR).coerceAtLeast(1f); val f = ((x - padL) / gw).coerceIn(0f, 1f)
                return dayStartS + (w.start + f * (w.endInclusive - w.start)).toLong() }
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var cw = w                // the window as the gesture moves it (not waiting for the next frame)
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
                        if (abs(moved.x) > slop && abs(moved.x) > abs(moved.y)) mode = 1 else if (abs(moved.y) > slop) mode = 3
                    }
                    if (mode == 1) { val ch = ev.changes.first(); cur = sAt(ch.position.x); ch.consume() }
                } while (ev.changes.any { it.pressed })
                if (mode == 0) cur = sAt(down.position.x)
            }
        }) { drawClimate(pts, dayStartS, win, cursor, e) }
        if (win.start > 0f || win.endInclusive < DAY_S) Text("whole day", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
            modifier = Modifier.align(Alignment.End).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).clickable { win = 0f..DAY_S }
                .padding(horizontal = 10.dp, vertical = 4.dp).testTag("climate_reset"))
        // the day so far, up to the time on the rail: average and highest
        Column(Modifier.fillMaxWidth().testTag("climate_sums")) {
            Row { listOf("to ${hhmm(atS)}", "avg °C", "high °C", "avg %", "high %").forEachIndexed { i, t ->
                Text(t, style = small, color = dim, maxLines = 1, modifier = Modifier.weight(if (i == 0) 1.4f else 1f)) } }
            @Composable fun line(name: String, c: Color, vararg v: String) = Row {
                Text(name, style = small, color = Color.White, maxLines = 1, modifier = Modifier.weight(1.4f))
                v.forEach { Text(it, style = small, color = c, maxLines = 1, modifier = Modifier.weight(1f)) }
            }
            line("House", CHART_HOUSE, Fmt.n(sums.houseAvgC, 1), Fmt.n(sums.houseMaxC, 1), i0(sums.houseAvgRh), i0(sums.houseMaxRh))
            line("Outside", CHART_OUT, Fmt.n(sums.outAvgC, 1), Fmt.n(sums.outMaxC, 1), i0(sums.outAvgRh), i0(sums.outMaxRh))
        }
    }
}

private fun DrawScope.drawClimate(pts: List<AirPoint>, day0: Long, win: ClosedFloatingPointRange<Float>, cursor: Long, e: DailyDataEntity) {
    val px = density
    val padL = 34f * px; val padR = 8f * px; val padB = 16f * px; val gap = 14f * px; val title = 18f * px
    val gw = size.width - padL - padR
    val h = size.height - padB
    val tTop = title; val tH = (h - gap - 2 * title) * 0.5f
    val rTop = tTop + tH + gap + title; val rH = h - rTop
    fun x(s: Long) = padL + ((s - day0 - win.start) / (win.endInclusive - win.start)) * gw
    val tVals = pts.flatMap { listOfNotNull(it.houseC, it.setC, it.outC) } + listOf(e.tempMin, e.tempMax)
    val tLo = kotlin.math.floor(tVals.min() - 1.0); val tHi = kotlin.math.ceil(tVals.max() + 1.0)
    val rVals = pts.flatMap { listOfNotNull(it.houseRh, it.setRh, it.outRh) } + listOf(e.rhMin, e.rhMax)
    val rLo = (kotlin.math.floor((rVals.min() - 5) / 10) * 10).coerceAtLeast(0.0); val rHi = (kotlin.math.ceil((rVals.max() + 5) / 10) * 10).coerceAtMost(100.0)
    fun yT(v: Double) = (tTop + tH - (v - tLo) / (tHi - tLo) * tH).toFloat()
    fun yR(v: Double) = (rTop + rH - (v - rLo) / (rHi - rLo) * rH).toFloat()
    val nc = drawContext.canvas.nativeCanvas
    val lbl = Paint().apply { isAntiAlias = true; textSize = 9.5f * px; color = Color.White.copy(alpha = 0.55f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
    val head = Paint().apply { isAntiAlias = true; textSize = 11.5f * px; color = Color.White.toArgb() }
    nc.drawText("Temperature °C", padL, tTop - 4f * px, head)
    nc.drawText("Humidity %", padL, rTop - 4f * px, head)
    lbl.textAlign = Paint.Align.RIGHT
    listOf(tLo, (tLo + tHi) / 2, tHi).forEach { v -> drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, yT(v)), Offset(padL + gw, yT(v)), 1f)
        nc.drawText(Math.round(v).toString(), padL - 4f * px, yT(v) + 3f * px, lbl) }
    listOf(rLo, (rLo + rHi) / 2, rHi).forEach { v -> drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, yR(v)), Offset(padL + gw, yR(v)), 1f)
        nc.drawText(Math.round(v).toString(), padL - 4f * px, yR(v) + 3f * px, lbl) }
    lbl.textAlign = Paint.Align.CENTER
    val span = win.endInclusive - win.start
    val stepH = when { span <= 3 * 3600f -> 1; span <= 8 * 3600f -> 2; span <= 14 * 3600f -> 3; else -> 6 }
    for (hh in 0..24 step stepH) { val s = day0 + hh * 3600L; val xx = x(s); if (xx in padL..(padL + gw))
        nc.drawText(String.format("%02d", hh % 24), xx, size.height - 3f * px, lbl) }
    // each panel drawn inside its own box: no line runs into the other panel or a title
    val near = pts.minByOrNull { abs(it.s - cursor) }
    for (temp in listOf(true, false)) clipRect(padL, if (temp) tTop else rTop, padL + gw, if (temp) tTop + tH else rTop + rH) {
        // the ideal: a green band, nothing else
        if (temp) drawRect(CHART_IDEAL.copy(alpha = 0.22f), Offset(padL, yT(e.tempMax)), Size(gw, yT(e.tempMin) - yT(e.tempMax)))
        else drawRect(CHART_IDEAL.copy(alpha = 0.22f), Offset(padL, yR(e.rhMax)), Size(gw, yR(e.rhMin) - yR(e.rhMax)))
        // each line in its colour; the house red where it is out of the ideal
        fun series(c: Color, width: Float, f: (AirPoint) -> Double?, y: (Double) -> Float, dashed: Boolean = false, off: ((Double) -> Boolean)? = null) {
            var prev: AirPoint? = null
            val eff = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)) else null
            pts.forEach { p ->
                val v = f(p) ?: run { prev = null; return@forEach }
                val q = prev
                val qv = q?.let(f)
                if (q != null && qv != null && p.s - q.s <= maxOf(CONTROLLER_STALE_S.toLong(), 3700L)) {
                    val bad = off != null && off(v) && off(qv)
                    drawLine(if (bad) CHART_OFF else c, Offset(x(q.s), y(qv)), Offset(x(p.s), y(v)), (if (bad) width + 0.8f else width) * px, pathEffect = eff)
                }
                prev = p
            }
        }
        if (temp) {
            series(CHART_SET, 1.4f, { it.setC }, ::yT, dashed = true)
            series(CHART_OUT, 1.8f, { it.outC }, ::yT)
            series(CHART_HOUSE, 2.4f, { it.houseC }, ::yT, off = { it > e.tempMax || it < e.tempMin })
        } else {
            series(CHART_SET, 1.4f, { it.setRh }, ::yR, dashed = true)
            series(CHART_OUT, 1.8f, { it.outRh }, ::yR)
            series(CHART_HOUSE, 2.4f, { it.houseRh }, ::yR, off = { it > e.rhMax || it < e.rhMin })
        }
        // the moment read: a line and a dot on each line
        drawLine(Color.White.copy(alpha = 0.7f), Offset(x(cursor), 0f), Offset(x(cursor), h), 1f * px)
        if (near != null) {
            val nx = x(near.s)
            if (temp) { near.outC?.let { drawCircle(CHART_OUT, 3f * px, Offset(nx, yT(it))) }
                near.houseC?.let { drawCircle(CHART_HOUSE, 3.5f * px, Offset(nx, yT(it))) } }
            else { near.outRh?.let { drawCircle(CHART_OUT, 3f * px, Offset(nx, yR(it))) }
                near.houseRh?.let { drawCircle(CHART_HOUSE, 3.5f * px, Offset(nx, yR(it))) } }
        }
    }
}
