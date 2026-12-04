package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.ui.Fmt
import kotlin.math.abs

/**
 * Projected against entered (v81, made plain): pick a number; the day read — what the app projected beside what was
 * entered, and how far off (green within 5 %, amber within 10 %, red beyond); how close the app has been (100 − the
 * average miss) over the last 7 days and the whole flock; one chart, day by day — the entered values as white dots, the
 * app's projection amber, the flock's own curve orange dashed: when the lines lie on the dots the projection is right.
 * A tap or a drag reads a day.
 */
@Composable
fun AccuracyCard(d: OutputData) {
    val all = d.kpiAccuracy
    var pick by rememberSaveable { mutableStateOf("weight") }
    val k = all.firstOrNull { it.key == pick } ?: all.first()
    var sel by remember(d.day, k.key) { mutableStateOf(k.checks.lastOrNull()?.day) }
    val cApp = kindColor(ValueKind.PREDICTED); val cOwn = com.example.ui.theme.ValueOwn; val cEnt = Color.White
    val dim = Color.White.copy(alpha = 0.6f)
    val num = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val mono = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    fun offColor(e: Double) = when { abs(e) <= 5 -> TrendGood; abs(e) <= 10 -> Color(0xFFF2B84B); else -> TrendBad }
    SectionCard(GIcon.TREND, "Projected vs entered", "accuracy", Modifier.testTag("accuracy")) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEach { a ->
                val on = a.key == k.key
                Text(a.title, style = MaterialTheme.typography.labelLarge, color = if (on) Color.Black else Color.White,
                    modifier = Modifier.background(if (on) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                        .border(1.dp, Color.White.copy(alpha = if (on) 1f else 0.35f), RoundedCornerShape(10.dp))
                        .clickable { pick = a.key }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("acc_pick_${a.key}"))
            }
        }
        if (k.checks.isEmpty()) { Text("—", style = mono, color = dim); return@SectionCard }
        fun u(x: Double?) = (if (k.dec == 0) x?.let { Fmt.i(Math.round(it).toInt()) } ?: "—" else Fmt.n(x, k.dec)) + if (k.unit.isNotEmpty()) " " + k.unit else ""
        val c = k.checks.firstOrNull { it.day == sel } ?: k.latest!!
        // the day read: projected | entered | off
        Text("Day ${c.day}", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.testTag("acc_day"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            @Composable fun tile(name: String, value: String, col: Color, tag: String) =
                Column(Modifier.weight(1f).testTag(tag)) {
                    Text(name, style = MaterialTheme.typography.labelLarge, color = dim, maxLines = 1)
                    Text(value, style = num, color = col, maxLines = 1, softWrap = false)
                }
            tile("Projected", u(c.projected), cApp, "acc_projected")
            tile("Entered", u(c.entered), cEnt, "acc_entered")
            tile("Off", Fmt.signed(c.errPct, 1) + " %", offColor(c.errPct), "acc_off")
        }
        // how close: 100 − the average miss, last 7 days and the whole flock
        Row(Modifier.fillMaxWidth().testTag("acc_stats"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            @Composable fun score(name: String, s: OutputData.ErrStats) = Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.labelLarge, color = dim, maxLines = 1)
                val acc = s.accuracy
                Text(if (acc == null) "—" else Fmt.n(acc, 0) + " %", style = num, color = s.miss?.let { offColor(it) } ?: dim, maxLines = 1)
                if (acc != null) Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                    drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = CornerRadius(3f * density))
                    drawRoundRect(s.miss?.let { offColor(it) } ?: dim, size = Size(size.width * (acc / 100.0).toFloat().coerceIn(0f, 1f), size.height), cornerRadius = CornerRadius(3f * density))
                }
            }
            score("Hit, 7 days", k.app7)
            score("Hit, flock", k.app)
        }
        DaysChart(k, sel, { sel = it }, cApp, cOwn, cEnt)
        Row(verticalAlignment = Alignment.CenterVertically) {
            listOf("entered" to cEnt, "projected" to cApp, "own curve" to cOwn).forEach { (t, col) ->
                Canvas(Modifier.width(9.dp).height(9.dp)) { drawCircle(col) }
                Spacer(Modifier.width(4.dp))
                Text(t, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                Spacer(Modifier.width(12.dp))
            }
        }
    }
}

/** Day by day: entered (white dots), projected (amber line), the own curve (orange dashed); a tap or a drag reads a day. */
@Composable
private fun DaysChart(k: OutputData.KpiAccuracy, sel: Int?, onSel: (Int) -> Unit, cApp: Color, cOwn: Color, cEnt: Color) {
    val pick by rememberUpdatedState(onSel)
    val vals = k.checks.flatMap { listOfNotNull(it.projected, it.entered, it.own) }
    val lo0 = vals.min(); val hi0 = vals.max(); val pad = ((hi0 - lo0) * 0.08).coerceAtLeast(abs(hi0) * 0.02 + 1e-6)
    val lo = (lo0 - pad).let { if (lo0 >= 0) it.coerceAtLeast(0.0) else it }; val hi = hi0 + pad
    val d0 = k.checks.first().day; val d1 = k.checks.last().day.coerceAtLeast(d0 + 1)
    fun dayAt(xx: Float, w: Float, padL: Float, padR: Float): Int? {
        val dd = d0 + ((xx - padL) / (w - padL - padR)).coerceIn(0f, 1f) * (d1 - d0); return k.checks.minByOrNull { abs(it.day - dd) }?.day }
    Canvas(Modifier.fillMaxWidth().height(220.dp).testTag("acc_errors").pointerInput(k.key) {
        detectTapGestures { o -> dayAt(o.x, size.width.toFloat(), 44.dp.toPx(), 8.dp.toPx())?.let { pick(it) } }
    }.pointerInput(k.key + "drag") {
        detectHorizontalDragGestures { ch, _ -> ch.consume(); dayAt(ch.position.x, size.width.toFloat(), 44.dp.toPx(), 8.dp.toPx())?.let { pick(it) } }
    }) {
        val px = density
        val padL = 44f * px; val padR = 8f * px; val padB = 20f * px; val top = 8f * px
        val gw = size.width - padL - padR; val gh = size.height - padB - top
        fun x(dd: Int) = padL + ((dd - d0).toFloat() / (d1 - d0)) * gw
        fun y(v: Double) = top + (gh - (v - lo) / (hi - lo) * gh).toFloat()
        val lbl = Paint().apply { isAntiAlias = true; textSize = 11f * px; color = Color.White.copy(alpha = 0.6f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
        lbl.textAlign = Paint.Align.RIGHT
        listOf(lo, (lo + hi) / 2, hi).forEach { v ->
            drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, y(v)), Offset(padL + gw, y(v)), 1f)
            drawContext.canvas.nativeCanvas.drawText(if (k.dec == 0) Fmt.i(Math.round(v).toInt()) else Fmt.n(v, k.dec), padL - 4f * px, y(v) + 4f * px, lbl)
        }
        lbl.textAlign = Paint.Align.CENTER
        val every = listOf(1, 2, 5, 7, 10).firstOrNull { (d1 - d0) / it <= 6 } ?: 14
        for (dd in d0..d1) if (dd % every == 0) drawContext.canvas.nativeCanvas.drawText("d$dd", x(dd), size.height - 4f * px, lbl)
        // the gap each day, projected to entered, in the day's colour
        k.checks.forEach { c ->
            val col = when { abs(c.errPct) <= 5 -> TrendGood; abs(c.errPct) <= 10 -> Color(0xFFF2B84B); else -> TrendBad }
            drawLine(col.copy(alpha = 0.55f), Offset(x(c.day), y(c.projected)), Offset(x(c.day), y(c.entered)), 2f * px)
        }
        val dash = PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px))
        k.checks.zipWithNext().forEach { (a, b) ->
            if (a.own != null && b.own != null) drawLine(cOwn, Offset(x(a.day), y(a.own)), Offset(x(b.day), y(b.own)), 1.6f * px, pathEffect = dash)
            drawLine(cApp, Offset(x(a.day), y(a.projected)), Offset(x(b.day), y(b.projected)), 2.2f * px)
        }
        k.checks.forEach { c -> drawCircle(cEnt, 3.6f * px, Offset(x(c.day), y(c.entered))) }
        sel?.let { s ->
            drawLine(Color.White.copy(alpha = 0.7f), Offset(x(s), top), Offset(x(s), top + gh), 1.2f * px)
            k.checks.firstOrNull { it.day == s }?.let { c ->
                drawCircle(cEnt, 6f * px, Offset(x(s), y(c.entered)), style = Stroke(1.6f * px))
                drawCircle(cApp, 4.5f * px, Offset(x(s), y(c.projected)))
            }
        }
    }
}
