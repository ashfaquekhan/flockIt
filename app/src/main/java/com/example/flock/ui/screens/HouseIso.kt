package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Probes
import com.example.flock.domain.Sensors
import com.example.flock.domain.Ventilation
import com.example.flock.ui.Fmt
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** v107: what the house drawing shows */
enum class AirLayer(val label: String) { TEMP("Temp"), HUMID("Humidity"), LITTER("Litter"), DENSITY("Density") }

/** v107: the fans of a reading: their numbers on the wall, and how they run: [onS] of every [cycleS] seconds */
class FansNow(val on: Set<Int>, val onS: Int, val cycleS: Int, val avgCfm: Double, /** while the fans turn */ val runCfm: Double) {
    val timed: Boolean get() = cycleS > 0 && onS in 1 until cycleS
    /** seconds the air has moved after [s] seconds of the fans' clock */
    fun movedS(s: Double): Double = if (!timed) s else Math.floor(s / cycleS) * onS + min(s % cycleS, onS.toDouble())
}

/**
 * The fans on at [r]. Between two bursts of the timer the controller sends "-": the fans are then the ones it last ran at the same
 * level, at most 30 minutes before or after.
 */
fun fansAt(rs: List<SensorReadingEntity>, r: SensorReadingEntity, fanCount: Int): FansNow {
    fun nums(x: SensorReadingEntity) = x.fans.split(' ', ',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..max(1, fanCount) }.toSet()
    val avg = (r.airM3h ?: 0.0) * Ventilation.M3H_TO_CFM
    val on = nums(r).ifEmpty {
        if ((r.airM3h ?: 0.0) <= 0) emptySet()
        else rs.filter { it.ventLevel == r.ventLevel && abs(it.epoch - r.epoch) <= 1800 && nums(it).isNotEmpty() }
            .minByOrNull { abs(it.epoch - r.epoch) }?.let { nums(it) } ?: emptySet()
    }
    return FansNow(on, r.onSec ?: 0, r.cycleSec ?: 0, avg, Ventilation.capacityCfm(r.airM3h, r.onSec, r.cycleSec) ?: avg)
}

/** the air and the fans' timer are drawn this many times faster than they run */
const val AIR_TIMES = 20.0

private val green: Color get() = kindColor(ValueKind.PRESENT)

/** v107: every fan by its number: lit when the controller runs it, its blades turning while the timer has it on */
@Composable
fun FanRow(n: Int, f: FansNow, t: () -> Float) {
    if (n <= 0) return
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Fans", style = MaterialTheme.typography.labelLarge, color = Color.White)
        Canvas(Modifier.weight(1f).padding(horizontal = 8.dp).height(34.dp).testTag("fan_row")) {
            val s = t().toDouble() * AIR_TIMES
            val w = size.width / n; val rad = min(w * 0.42f, 9.dp.toPx())
            val paint = Paint().apply { isAntiAlias = true; textSize = 9.5f * density; typeface = com.example.ui.theme.AppFonts.mono; textAlign = Paint.Align.CENTER }
            for (k in 1..n) {
                val c = Offset(w * (k - 0.5f), rad + 2.dp.toPx())
                val on = k in f.on; val col = if (on) green else Color.White.copy(alpha = 0.35f)
                drawCircle(col, rad, c, style = Stroke(1.4.dp.toPx()))
                val a0 = if (on) f.movedS(s) * 0.6 else 0.0
                for (b in 0 until 3) {
                    val a = a0 + b * 2 * PI / 3
                    drawLine(col, c, Offset(c.x + (rad * 0.8 * cos(a)).toFloat(), c.y + (rad * 0.8 * sin(a)).toFloat()), 1.6.dp.toPx())
                }
                paint.color = col.toArgb()
                drawContext.canvas.nativeCanvas.drawText(k.toString(), c.x, size.height - 1.dp.toPx(), paint)
            }
        }
        Text(if (f.avgCfm <= 0) "off" else if (f.timed) "${f.onS} of ${f.cycleS} s" else "running",
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = green, maxLines = 1, modifier = Modifier.testTag("fan_timer"))
    }
}

/** True proportions: one scale for length, width and height; the length runs to the upper right, the width to the upper left. */
private class CornerGeo(L: Double, private val W: Double, H: Double, wPx: Float, dens: Float) {
    private val ca = cos(TURN); private val sa = sin(TURN); private val se = sin(EYE); private val ce = cos(EYE)
    private val padX = 22f * dens; private val top = 26f * dens; private val bottom = 18f * dens
    /** px a foot */
    val s = ((wPx - 2 * padX) / (L * ca + W * sa)).toFloat()
    val hPx = ((L * sa + W * ca) * se * s + H * ce * s).toFloat() + top + bottom
    fun at(x: Double, y: Double, z: Double) = Offset(padX + ((x * ca - z * sa + W * sa) * s).toFloat(), hPx - bottom - (((x * sa + z * ca) * se + y * ce) * s).toFloat())
    private companion object { const val TURN = 0.64; const val EYE = 0.62 }
}

/** What stands in the house at the time shown. */
class HouseScene(val lenFt: Double, val widFt: Double, val highFt: Double, val fanCount: Int, val padAreaFt2: Double, val barricades: List<Double>,
                 /** the floor's colours, along × across */ val cells: List<List<Color>>, /** the layer is the air's (it stands to the roof), not the floor's */ val airy: Boolean,
                 /** the air's colour from the front to the fans */ val air: List<Color>, val fans: FansNow, val padsWet: Boolean,
                 /** label, ft from the front, height in m, colour, how far over it the label stands (dp) */ val sensors: List<Post>)
class Post(val label: String, val ft: Double, val highM: Double, val color: Color, val up: Float)

/** v107: the whole house from a corner at its true proportions; two fingers zoom and move it, a double tap fits it again. */
@Composable
fun HouseIso(h: HouseScene, t: () -> Float) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var px by remember { mutableFloatStateOf(0f) }
    var py by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val dens = LocalDensity.current.density; val wPx = constraints.maxWidth.toFloat()
        val g = remember(h.lenFt, h.widFt, h.highFt, wPx, dens) { CornerGeo(h.lenFt, h.widFt, h.highFt, wPx, dens) }
        Canvas(Modifier.fillMaxWidth().height(with(LocalDensity.current) { g.hPx.toDp() }).clipToBounds().testTag("heat_map")
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val ev = awaitPointerEvent()
                        if (ev.changes.count { it.pressed } >= 2) {
                            val z1 = (zoom * ev.calculateZoom()).coerceIn(1f, 8f)
                            val c = ev.calculateCentroid(); val cx = size.width / 2f; val cy = size.height / 2f
                            px = c.x - cx - (c.x - cx - px) * z1 / zoom + ev.calculatePan().x
                            py = c.y - cy - (c.y - cy - py) * z1 / zoom + ev.calculatePan().y
                            zoom = z1
                            val mx = size.width * (zoom - 1) / 2; val my = size.height * (zoom - 1) / 2
                            px = px.coerceIn(-mx, mx); py = py.coerceIn(-my, my)
                            ev.changes.forEach { it.consume() }
                        }
                    } while (ev.changes.any { it.pressed })
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoom = 1f; px = 0f; py = 0f }) }) {
            val cx = size.width / 2; val cy = size.height / 2
            drawHouse(h, t().toDouble() * AIR_TIMES, g.s * zoom) { x, y, z ->
                val b = g.at(x, y, z)
                Offset(cx + (b.x - cx) * zoom + px, cy + (b.y - cy) * zoom + py)
            }
        }
    }
}

private fun DrawScope.drawHouse(h: HouseScene, s: Double, pxFt: Float, pt: (Double, Double, Double) -> Offset) {
    val L = h.lenFt; val W = h.widFt; val H = h.highFt; val fans = h.fans
    fun quad(a: Offset, b: Offset, c: Offset, e: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(e.x, e.y); close() }
    val nx = h.cells.size; val nz = h.cells[0].size
    for (a in 0 until nx) {
        val x1 = L * a / nx; val x2 = min(L, L * (a + 1) / nx + 0.3)
        for (b in 0 until nz) {
            val z1 = W * b / nz; val z2 = min(W, W * (b + 1) / nz + 0.2)
            drawPath(quad(pt(x1, 0.0, z1), pt(x2, 0.0, z1), pt(x2, 0.0, z2), pt(x1, 0.0, z2)), h.cells[a][b].copy(alpha = if (h.airy) 0.6f else 0.8f))
        }
        // the air stands to the roof: the far wall takes its colour too
        if (h.airy) drawPath(quad(pt(x1, 0.0, W), pt(x2, 0.0, W), pt(x2, H, W), pt(x1, H, W)), h.cells[a][nz - 1].copy(alpha = 0.35f))
    }
    val line = Color.White.copy(alpha = 0.6f)
    drawPath(quad(pt(0.0, 0.0, W), pt(L, 0.0, W), pt(L, H, W), pt(0.0, H, W)), line, style = Stroke(1f))
    val back = quad(pt(L, 0.0, 0.0), pt(L, 0.0, W), pt(L, H, W), pt(L, H, 0.0))
    drawPath(back, Color.Black.copy(alpha = 0.45f)); drawPath(back, line, style = Stroke(1f))

    // the fans on the back wall, in two rows when they do not fit in one
    val n = h.fanCount.coerceIn(0, 24)
    val perRow = if (n == 0) 1 else max(1, min(n, (W / 4.5).toInt()))
    val rows = max(1, ceil(n / perRow.toDouble()).toInt())
    val rad = min(W / perRow, H / rows) * 0.44
    fun fanZ(k: Int) = W * ((k - 1) % perRow + 0.5) / perRow
    fun fanY(k: Int) = H * ((k - 1) / perRow + 0.5) / rows
    for (k in 1..n) {
        val on = k in fans.on; val col = if (on) Color.White else Color.White.copy(alpha = 0.35f)
        val ring = Path().apply {
            for (q in 0 until 14) { val a = q / 14.0 * 2 * PI; val p = pt(L, fanY(k) + rad * sin(a), fanZ(k) + rad * cos(a)); if (q == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            close()
        }
        if (on) drawPath(ring, green.copy(alpha = 0.75f))
        drawPath(ring, col, style = Stroke(1.2f))
        if (pxFt > 3f) for (b in 0 until 3) {
            val a = (if (on) fans.movedS(s) * 0.6 else 0.0) + b * 2 * PI / 3
            drawLine(col, pt(L, fanY(k), fanZ(k)), pt(L, fanY(k) + rad * 0.85 * sin(a), fanZ(k) + rad * 0.85 * cos(a)), 1.5f)
        }
    }
    // the pads along both side walls at the front: blue when wet
    val padL = (h.padAreaFt2 / 5.0 / 2).coerceIn(0.0, L * 0.5)
    if (padL > 1) listOf(W, 0.0).forEach { z ->
        drawPath(quad(pt(0.0, 0.5, z), pt(padL, 0.5, z), pt(padL, min(H, 5.5), z), pt(0.0, min(H, 5.5), z)),
            (if (h.padsWet) Color(0xFF5DB8EC) else Color(0xFFD2B07A)).copy(alpha = if (z > 0) 0.7f else 0.35f))
    }
    h.barricades.forEach { x ->
        drawPath(quad(pt(x, 0.0, 0.0), pt(x, 0.0, W), pt(x, 2.4, W), pt(x, 2.4, 0.0)), Color.White.copy(alpha = 0.3f))
        drawLine(Color.White, pt(x, 2.4, 0.0), pt(x, 2.4, W), 2f)
    }

    // the air: in at the pads, along the house at its own speed while the fans turn, out by the fans that run
    if (fans.avgCfm > 0 && fans.on.isNotEmpty()) {
        val gone = fans.movedS(s) * fans.runCfm / (W * H) / 60.0     // feet since the clock began
        val on = fans.on.toList()
        val count = (30 + fans.runCfm / 2500).toInt().coerceAtMost(90) / (if (h.airy) 1 else 3)      // the floor is what is looked at: fewer
        for (k in 0 until count) {
            val r1 = (k * 0.618034) % 1.0; val r2 = (k * 0.754878) % 1.0; val r3 = (k * 0.569840) % 1.0
            val x0 = r1 * max(4.0, padL); val span = L - x0
            val lane = W * (0.06 + 0.88 * r2); val y = H * (0.2 + 0.65 * r3); val wall = if (k % 2 == 0) 0.0 else W
            val fan = on[k % on.size]
            fun at(p: Double): Offset {
                val u = p.coerceIn(0.0, span)
                val i = (u / 25.0).coerceIn(0.0, 1.0); val o = ((u - span + 30) / 30).coerceIn(0.0, 1.0)
                val z = wall + (lane - wall) * i * (2 - i)
                return pt(x0 + u, y + (fanY(fan) - y) * o, z + (fanZ(fan) - z) * o)
            }
            val p = (r3 * span + gone) % span
            val c = if (h.airy) h.air[((x0 + p) / L * (h.air.size - 1)).toInt().coerceIn(0, h.air.size - 1)] else Color.White
            val a = at(max(0.0, p - 9)); val b = at(p)
            drawLine(Color.Black.copy(alpha = 0.5f), a, b, 3.6f)
            drawLine(Color.White.copy(alpha = 0.85f), a, b, 2.2f)
            drawCircle(c, 2.6f + density * 0.5f, b)
        }
    }
    drawPath(quad(pt(0.0, 0.0, 0.0), pt(L, 0.0, 0.0), pt(L, H, 0.0), pt(0.0, H, 0.0)), line, style = Stroke(1f))
    drawPath(quad(pt(0.0, 0.0, 0.0), pt(0.0, 0.0, W), pt(0.0, H, W), pt(0.0, H, 0.0)), line, style = Stroke(1f))

    val paint = Paint().apply { isAntiAlias = true; textSize = 11f * density; typeface = com.example.ui.theme.AppFonts.mono }
    fun text(str: String, x: Float, y: Float, c: Color, al: Paint.Align) {
        paint.textAlign = al
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f * density; paint.color = Color.Black.toArgb(); drawContext.canvas.nativeCanvas.drawText(str, x, y, paint)
        paint.style = Paint.Style.FILL; paint.color = c.toArgb(); drawContext.canvas.nativeCanvas.drawText(str, x, y, paint)
    }
    // every sensor on its post, where the farm hung it, mid-width
    h.sensors.forEach { p ->
        val foot = pt(p.ft, 0.0, W / 2); val at = pt(p.ft, (p.highM * 3.28084).coerceIn(0.5, H), W / 2); val tip = Offset(at.x, at.y - p.up * density)
        drawLine(Color.White, foot, tip, 1.2f * density)
        drawCircle(Color.Black, 5.5f * density, at); drawCircle(p.color, 4f * density, at); drawCircle(Color.White, 5f * density, at, style = Stroke(1.2f * density))
        text(p.label, tip.x, tip.y - 3f * density, p.color, Paint.Align.CENTER)
    }
    // feet along the near wall, and the width
    paint.textSize = 9.5f * density
    val faint = Color.White.copy(alpha = 0.7f)
    var x = 0.0
    while (x < L - 20) { val a = pt(x, 0.0, 0.0); text(Fmt.i(Math.round(x).toInt()), a.x + 4f * density, a.y + 12f * density, faint, Paint.Align.LEFT); x += 50.0 }
    pt(L, 0.0, 0.0).let { text(Fmt.i(Math.round(L).toInt()) + " ft", min(it.x, size.width - 2f * density), it.y + 14f * density, faint, Paint.Align.RIGHT) }
    pt(0.0, 0.0, W / 2).let { text(Fmt.i(Math.round(W).toInt()) + " ft", it.x - 4f * density, it.y + 14f * density, faint, Paint.Align.RIGHT) }
    pt(L, H, W / 2).let { text("fans", min(it.x, size.width - 2f * density), it.y - 8f * density, Color.White, Paint.Align.RIGHT) }
    if (padL > 1) pt(padL / 2, H, W).let { text("pads", it.x, it.y - 6f * density, Color.White, Paint.Align.CENTER) }
}

/** v146: the share of the house's [fanCount] fans a reading has running ("4 5" = 2 of 10 = 0.2); null when the controller sent none */
fun fanShareOf(r: com.example.flock.data.SensorReadingEntity, fanCount: Int): Double? {
    if (fanCount <= 0 || r.fans.isBlank() || r.fans.trim() == "-") return if (r.fans.trim() == "-") 0.0 else null
    return r.fans.split(' ', ',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..fanCount }.toSet().size / fanCount.toDouble()
}
