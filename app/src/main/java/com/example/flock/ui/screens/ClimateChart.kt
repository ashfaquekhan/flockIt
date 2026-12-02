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
 * The day's air (v73), temperature over humidity on one time axis: the house (green), the controller's setting (blue), the
 * outside at the farm (amber), the ideal band (blue wash); stretches hotter or more humid than the most red, colder than
 * the least blue. A tap or a sideways drag reads a moment; two fingers zoom and move along the day.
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
    val cHouse = kindColor(ValueKind.PRESENT); val cSet = kindColor(ValueKind.IDEAL); val cOut = kindColor(ValueKind.PREDICTED)
    val dim = Color.White.copy(alpha = 0.6f)
    Column(modifier.fillMaxWidth().testTag("climate_chart"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // the day so far, up to the time on the rail: average and highest
        val small = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.NumberFont)
        Column(Modifier.fillMaxWidth().testTag("climate_sums")) {
            Row { listOf("to ${hhmm(atS)}" to dim, "avg °C" to dim, "hi °C" to dim, "avg %" to dim, "hi %" to dim).forEachIndexed { i, (t, c) ->
                Text(t, style = small, color = c, maxLines = 1, modifier = Modifier.weight(if (i == 0) 1.4f else 1f)) } }
            @Composable fun line(name: String, c: Color, vararg v: String) = Row {
                Text(name, style = small, color = c, maxLines = 1, modifier = Modifier.weight(1.4f))
                v.forEach { Text(it, style = small, color = c, maxLines = 1, modifier = Modifier.weight(1f)) }
            }
            line("house", cHouse, Fmt.n(sums.houseAvgC, 1), Fmt.n(sums.houseMaxC, 1), Fmt.n(sums.houseAvgRh, 0), Fmt.n(sums.houseMaxRh, 0))
            line("outside", cOut, Fmt.n(sums.outAvgC, 1), Fmt.n(sums.outMaxC, 1), Fmt.n(sums.outAvgRh, 0), Fmt.n(sums.outMaxRh, 0))
        }
        Canvas(Modifier.fillMaxWidth().height(280.dp).testTag("climate_canvas").pointerInput(dayStartS) {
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
        }) { drawClimate(pts, dayStartS, win, cursor, e, cHouse, cSet, cOut, ::hhmm) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            listOf("house" to cHouse, "set" to cSet, "outside" to cOut, "ideal" to cSet.copy(alpha = 0.6f), "too hot / humid" to TrendBad.copy(alpha = 0.5f)).forEach { (t, c) ->
                Canvas(Modifier.width(10.dp).height(6.dp)) { drawRect(c) }
                Spacer(Modifier.width(3.dp))
                Text(t, style = MaterialTheme.typography.labelSmall, color = dim, maxLines = 1)
                Spacer(Modifier.width(8.dp))
            }
        }
        if (win.start > 0f || win.endInclusive < DAY_S) Text("whole day", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1,
            modifier = Modifier.align(Alignment.End).border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).clickable { win = 0f..DAY_S }
                .padding(horizontal = 10.dp, vertical = 4.dp).testTag("climate_reset"))
    }
}

private fun DrawScope.drawClimate(pts: List<AirPoint>, day0: Long, win: ClosedFloatingPointRange<Float>, cursor: Long, e: DailyDataEntity,
                                  cHouse: Color, cSet: Color, cOut: Color, hhmm: (Long) -> String) {
    val px = density
    val padL = 34f * px; val padR = 8f * px; val padB = 16f * px; val gap = 10f * px
    val gw = size.width - padL - padR
    val h = size.height - padB
    val tH = (h - gap) * 0.55f
    val rTop = tH + gap; val rH = h - rTop
    fun x(s: Long) = padL + ((s - day0 - win.start) / (win.endInclusive - win.start)) * gw
    // the axes: the day's values and the ideal band, with room
    val tVals = pts.flatMap { listOfNotNull(it.houseC, it.setC, it.outC) } + listOf(e.tempMin, e.tempMax)
    val tLo = kotlin.math.floor(tVals.min() - 1.0); val tHi = kotlin.math.ceil(tVals.max() + 1.0)
    val rVals = pts.flatMap { listOfNotNull(it.houseRh, it.setRh, it.outRh) } + listOf(e.rhMin, e.rhMax)
    val rLo = (kotlin.math.floor((rVals.min() - 5) / 10) * 10).coerceAtLeast(0.0); val rHi = (kotlin.math.ceil((rVals.max() + 5) / 10) * 10).coerceAtMost(100.0)
    fun yT(v: Double) = (tH - (v - tLo) / (tHi - tLo) * tH).toFloat()
    fun yR(v: Double) = (rTop + rH - (v - rLo) / (rHi - rLo) * rH).toFloat()
    val lbl = Paint().apply { isAntiAlias = true; textSize = 9.5f * px; color = Color.White.copy(alpha = 0.55f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
    // grid and the scales
    lbl.textAlign = Paint.Align.RIGHT
    listOf(tLo, (tLo + tHi) / 2, tHi).forEach { v -> drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, yT(v)), Offset(padL + gw, yT(v)), 1f)
        drawContext.canvas.nativeCanvas.drawText(Fmt.n(v, 0) + "°", padL - 4f * px, yT(v) + 3f * px, lbl) }
    listOf(rLo, (rLo + rHi) / 2, rHi).forEach { v -> drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, yR(v)), Offset(padL + gw, yR(v)), 1f)
        drawContext.canvas.nativeCanvas.drawText(Fmt.n(v, 0) + "%", padL - 4f * px, yR(v) + 3f * px, lbl) }
    lbl.textAlign = Paint.Align.CENTER
    val span = win.endInclusive - win.start
    val stepH = when { span <= 3 * 3600f -> 1; span <= 8 * 3600f -> 2; span <= 14 * 3600f -> 3; else -> 6 }
    for (hh in 0..24 step stepH) { val s = day0 + hh * 3600L; val xx = x(s); if (xx in padL..(padL + gw))
        drawContext.canvas.nativeCanvas.drawText(String.format("%02d", hh % 24), xx, size.height - 3f * px, lbl) }
    clipRect(padL, 0f, padL + gw, h) {
        // the ideal regions (v73.1: clearly seen): a filled band from the least to the most, solid edges, the ideal dashed
        fun band(lo: Double, hi: Double, mid: Double, y: (Double) -> Float) {
            drawRect(cSet.copy(alpha = 0.20f), Offset(padL, y(hi)), Size(gw, y(lo) - y(hi)))
            drawLine(cSet.copy(alpha = 0.75f), Offset(padL, y(hi)), Offset(padL + gw, y(hi)), 1f * px)
            drawLine(cSet.copy(alpha = 0.75f), Offset(padL, y(lo)), Offset(padL + gw, y(lo)), 1f * px)
            drawLine(cSet.copy(alpha = 0.6f), Offset(padL, y(mid)), Offset(padL + gw, y(mid)), 1f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * px, 4f * px)))
        }
        band(e.tempMin, e.tempMax, e.tempIdeal, ::yT)
        band(e.rhMin, e.rhMax, e.rhIdeal, ::yR)
        // the stretches out of range: too hot or too humid red, too cold blue (the house only)
        pts.zipWithNext().forEach { (a, b) ->
            if (b.s - a.s > CONTROLLER_STALE_S) return@forEach
            val x0 = x(a.s); val wx = x(b.s) - x0
            a.houseC?.let { t -> when {
                t > e.tempMax -> drawRect(TrendBad.copy(alpha = 0.22f), Offset(x0, 0f), Size(wx, tH))
                t < e.tempMin -> drawRect(cSet.copy(alpha = 0.22f), Offset(x0, 0f), Size(wx, tH))
            } }
            a.houseRh?.let { r -> if (r > e.rhMax) drawRect(TrendBad.copy(alpha = 0.22f), Offset(x0, rTop), Size(wx, rH)) }
        }
        fun series(c: Color, width: Float, f: (AirPoint) -> Double?, y: (Double) -> Float, dashed: Boolean = false) {
            val path = Path(); var prev: AirPoint? = null
            pts.forEach { p ->
                val v = f(p) ?: run { prev = null; return@forEach }
                val q = prev
                if (q == null || p.s - q.s > maxOf(CONTROLLER_STALE_S.toLong(), 3700L) || f(q) == null) path.moveTo(x(p.s), y(v)) else path.lineTo(x(p.s), y(v))
                prev = p
            }
            drawPath(path, c, style = Stroke(width * px, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)) else null))
        }
        series(cSet, 1.2f, { it.setC }, ::yT, dashed = true)
        series(cOut, 1.6f, { it.outC }, ::yT)
        series(cHouse, 2.2f, { it.houseC }, ::yT)
        series(cSet, 1.2f, { it.setRh }, ::yR, dashed = true)
        series(cOut, 1.6f, { it.outRh }, ::yR)
        series(cHouse, 2.2f, { it.houseRh }, ::yR)
        // the moment read
        val cx = x(cursor)
        drawLine(Color.White.copy(alpha = 0.8f), Offset(cx, 0f), Offset(cx, h), 1.2f * px)
    }
    // each band's range at its right edge
    val bl = Paint().apply { isAntiAlias = true; textSize = 9.5f * px; color = cSet.toArgb(); typeface = com.example.ui.theme.AppFonts.mono; textAlign = Paint.Align.RIGHT }
    drawContext.canvas.nativeCanvas.drawText("ideal ${Fmt.n(e.tempMin, 1)}–${Fmt.n(e.tempMax, 1)}°", padL + gw - 3f * px, yT(e.tempMax) - 3f * px, bl)
    drawContext.canvas.nativeCanvas.drawText("ideal ${Fmt.n(e.rhMin, 0)}–${Fmt.n(e.rhMax, 0)}%", padL + gw - 3f * px, yR(e.rhMax) - 3f * px, bl)
    // the reading nearest the moment, in a box away from it
    val near = pts.minByOrNull { abs(it.s - cursor) } ?: return
    val rows = buildList {
        add(hhmm(near.s) to Color.White)
        near.houseC?.let { add("house ${Fmt.n(it, 1)}° · ${Fmt.n(near.houseRh, 0)}%" to cHouse) }
        if (near.setC != null || near.setRh != null) add("set ${Fmt.n(near.setC, 1)}° · ${Fmt.n(near.setRh, 0)}%" to cSet)
        near.outC?.let { add("out ${Fmt.n(it, 1)}° · ${Fmt.n(near.outRh, 0)}%" to cOut) }
        add("ideal ${Fmt.n(e.tempMin, 1)}–${Fmt.n(e.tempMax, 1)}° · ${Fmt.n(e.rhMin, 0)}–${Fmt.n(e.rhMax, 0)}%" to cSet)
    }
    val tp = Paint().apply { isAntiAlias = true; textSize = 10.5f * px; typeface = com.example.ui.theme.AppFonts.mono }
    val bw = rows.maxOf { tp.measureText(it.first) } + 12f * px
    val lh = tp.textSize * 1.3f
    val bh = lh * rows.size + 6f * px
    val bx = if (x(cursor) > padL + gw / 2) padL + 4f * px else padL + gw - bw - 4f * px
    drawRoundRect(Color.Black.copy(alpha = 0.85f), Offset(bx, 4f * px), Size(bw, bh), CornerRadius(6f * px))
    drawRoundRect(Color.White.copy(alpha = 0.3f), Offset(bx, 4f * px), Size(bw, bh), CornerRadius(6f * px), style = Stroke(1f))
    rows.forEachIndexed { i, (t, c) -> tp.color = c.toArgb(); drawContext.canvas.nativeCanvas.drawText(t, bx + 6f * px, 4f * px + lh * (i + 0.85f), tp) }
}
