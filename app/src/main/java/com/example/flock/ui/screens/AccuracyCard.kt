package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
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
 * Projected against entered (v73), KPI by KPI: the last day entered (what the app projected, what was entered, how far
 * off), bias, average miss and spread over the flock and the last 7 days, for the app's projection and the flock's own
 * curve (which corrects itself with every entry); a scatter of projected against entered and the error day by day.
 * A tap or a drag reads a day.
 */
@Composable
fun AccuracyCard(d: OutputData) {
    val all = d.kpiAccuracy
    var pick by rememberSaveable { mutableStateOf("weight") }
    val k = all.firstOrNull { it.key == pick } ?: all.first()
    var sel by remember(d.day, k.key) { mutableStateOf(k.checks.lastOrNull()?.day) }
    val cApp = kindColor(ValueKind.PREDICTED); val cOwn = com.example.ui.theme.ValueOwn; val cEnt = kindColor(ValueKind.PRESENT)
    val dim = Color.White.copy(alpha = 0.6f)
    val mono = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    SectionCard(GIcon.TREND, "Projected vs entered", "accuracy", Modifier.testTag("accuracy")) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            all.forEach { a ->
                val on = a.key == k.key
                Text(a.title, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = if (on) 1f else 0.7f),
                    modifier = Modifier.border(if (on) 2.dp else 1.dp, Color.White.copy(alpha = if (on) 1f else 0.3f), RoundedCornerShape(10.dp))
                        .clickable { pick = a.key }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("acc_pick_${a.key}"))
            }
        }
        if (k.checks.isEmpty()) { Text("—", style = mono, color = dim); return@SectionCard }
        fun u(x: Double?) = Fmt.n(x, k.dec) + if (k.unit.isNotEmpty()) " " + k.unit else ""
        // the day read (the last one entered unless another is picked)
        val c = k.checks.firstOrNull { it.day == sel } ?: k.latest!!
        Row(Modifier.fillMaxWidth().testTag("acc_day"), verticalAlignment = Alignment.CenterVertically) {
            Text("Day ${c.day}", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.width(64.dp))
            Column(Modifier.weight(1f)) {
                Text("entered ${u(c.entered)}", style = mono, color = cEnt)
                Text("projected ${u(c.projected)} · ${Fmt.signed(c.errPct, 1)} %", style = mono, color = cApp)
                c.own?.let { Text("own ${u(it)} · ${Fmt.signed(c.ownErrPct, 1)} %", style = mono, color = cOwn) }
            }
        }
        // bias, average miss and spread: all the flock's days and the last 7
        Column(Modifier.fillMaxWidth().testTag("acc_stats"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row { listOf("", "bias", "miss", "spread", "days").forEachIndexed { i, h ->
                Text(h, style = MaterialTheme.typography.labelSmall, color = dim, modifier = Modifier.weight(if (i == 0) 1.3f else 1f)) } }
            @Composable fun row(name: String, s: OutputData.ErrStats, col: Color) = Row {
                Text(name, style = MaterialTheme.typography.labelMedium, color = col, modifier = Modifier.weight(1.3f), maxLines = 1)
                Text(Fmt.signed(s.bias, 1) + "%", style = mono, color = col, modifier = Modifier.weight(1f))
                Text(Fmt.n(s.miss, 1) + "%", style = mono, color = col, modifier = Modifier.weight(1f))
                Text("±" + Fmt.n(s.sd, 1) + "%", style = mono, color = col, modifier = Modifier.weight(1f))
                Text(s.n.toString(), style = mono, color = dim, modifier = Modifier.weight(1f))
            }
            row("app", k.app, cApp); row("app, 7 d", k.app7, cApp)
            if (k.own.n > 0) { row("own", k.own, cOwn); row("own, 7 d", k.own7, cOwn) }
        }
        Text("Projected against entered", style = MaterialTheme.typography.labelMedium, color = Color.White)
        Scatter(k, sel, { sel = it }, cApp, cOwn)
        Text("Off by, % a day", style = MaterialTheme.typography.labelMedium, color = Color.White)
        ErrorDays(k, sel, { sel = it }, cApp, cOwn)
    }
}

/** Projected (across) against entered (up): on the line = right; above it the app projected too low. A tap reads a day. */
@Composable
private fun Scatter(k: OutputData.KpiAccuracy, sel: Int?, onSel: (Int) -> Unit, cApp: Color, cOwn: Color) {
    val pick by rememberUpdatedState(onSel)
    val vals = k.checks.flatMap { listOfNotNull(it.projected, it.entered, it.own) }
    val lo0 = vals.min(); val hi0 = vals.max(); val pad = ((hi0 - lo0) * 0.08).coerceAtLeast(abs(hi0) * 0.02 + 1e-6)
    val lo = lo0 - pad; val hi = hi0 + pad
    Canvas(Modifier.fillMaxWidth().height(220.dp).testTag("acc_scatter").pointerInput(k.key) {
        detectTapGestures { o ->
            val padL = 40.dp.toPx(); val padB = 18.dp.toPx(); val gw = size.width - padL - 8.dp.toPx(); val gh = size.height - padB - 6.dp.toPx()
            fun x(v: Double) = padL + ((v - lo) / (hi - lo) * gw).toFloat()
            fun y(v: Double) = 6.dp.toPx() + (gh - (v - lo) / (hi - lo) * gh).toFloat()
            k.checks.minByOrNull { c -> val dx = x(c.projected) - o.x; val dy = y(c.entered) - o.y; dx * dx + dy * dy }?.let { pick(it.day) }
        }
    }) {
        val px = density
        val padL = 40f * px; val padB = 18f * px; val top = 6f * px
        val gw = size.width - padL - 8f * px; val gh = size.height - padB - top
        fun x(v: Double) = padL + ((v - lo) / (hi - lo) * gw).toFloat()
        fun y(v: Double) = top + (gh - (v - lo) / (hi - lo) * gh).toFloat()
        axes(lo, hi, k.dec, padL, top, gw, gh, ::x, ::y)
        // the line of a perfect projection, and ±5 %
        drawLine(Color.White.copy(alpha = 0.5f), Offset(x(lo), y(lo)), Offset(x(hi), y(hi)), 1f * px)
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x(lo), y(lo * 1.05)), Offset(x(hi), y(hi * 1.05)), 1f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * px, 4f * px)))
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x(lo), y(lo * 0.95)), Offset(x(hi), y(hi * 0.95)), 1f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * px, 4f * px)))
        k.checks.forEach { c ->
            c.own?.let { drawCircle(cOwn.copy(alpha = 0.7f), 3f * px, Offset(x(it), y(c.entered))) }
            drawCircle(cApp, 4f * px, Offset(x(c.projected), y(c.entered)))
        }
        k.checks.firstOrNull { it.day == sel }?.let { c ->
            drawCircle(Color.White, 7f * px, Offset(x(c.projected), y(c.entered)), style = Stroke(1.5f * px))
            label("d${c.day}", x(c.projected) + 9f * px, y(c.entered) - 6f * px)
        }
    }
}

/** Each day's miss (%): the app's (amber) and the own curve's (orange), with the app's bias (dashed) and ±1 spread. */
@Composable
private fun ErrorDays(k: OutputData.KpiAccuracy, sel: Int?, onSel: (Int) -> Unit, cApp: Color, cOwn: Color) {
    val pick by rememberUpdatedState(onSel)
    val errs = k.checks.flatMap { listOfNotNull(it.errPct, it.ownErrPct) }
    val m = (errs.maxOf { abs(it) } * 1.15).coerceAtLeast(2.0)
    val d0 = k.checks.first().day; val d1 = k.checks.last().day.coerceAtLeast(d0 + 1)
    Canvas(Modifier.fillMaxWidth().height(170.dp).testTag("acc_errors").pointerInput(k.key) {
        fun dayAt(xx: Float): Int? { val padL = 40.dp.toPx(); val gw = size.width - padL - 8.dp.toPx()
            val dd = d0 + ((xx - padL) / gw).coerceIn(0f, 1f) * (d1 - d0); return k.checks.minByOrNull { abs(it.day - dd) }?.day }
        detectTapGestures { o -> dayAt(o.x)?.let { pick(it) } }
    }.pointerInput(k.key + "drag") {
        fun dayAt(xx: Float): Int? { val padL = 40.dp.toPx(); val gw = size.width - padL - 8.dp.toPx()
            val dd = d0 + ((xx - padL) / gw).coerceIn(0f, 1f) * (d1 - d0); return k.checks.minByOrNull { abs(it.day - dd) }?.day }
        detectHorizontalDragGestures { ch, _ -> ch.consume(); dayAt(ch.position.x)?.let { pick(it) } }
    }) {
        val px = density
        val padL = 40f * px; val padB = 18f * px; val top = 6f * px
        val gw = size.width - padL - 8f * px; val gh = size.height - padB - top
        fun x(dd: Int) = padL + ((dd - d0).toFloat() / (d1 - d0)) * gw
        fun y(e: Double) = top + (gh / 2 - (e / m) * gh / 2).toFloat()
        val lbl = Paint().apply { isAntiAlias = true; textSize = 9.5f * px; color = Color.White.copy(alpha = 0.55f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
        lbl.textAlign = Paint.Align.RIGHT
        listOf(-m, 0.0, m).forEach { v -> drawLine(Color.White.copy(alpha = if (v == 0.0) 0.45f else 0.08f), Offset(padL, y(v)), Offset(padL + gw, y(v)), 1f)
            drawContext.canvas.nativeCanvas.drawText(Fmt.signed(v, 0) + "%", padL - 4f * px, y(v) + 3f * px, lbl) }
        lbl.textAlign = Paint.Align.CENTER
        val every = listOf(1, 2, 5, 7, 10).firstOrNull { (d1 - d0) / it <= 6 } ?: 14
        for (dd in d0..d1) if (dd % every == 0) drawContext.canvas.nativeCanvas.drawText("d$dd", x(dd), size.height - 3f * px, lbl)
        // the app's bias and spread
        k.app.bias?.let { b ->
            k.app.sd?.let { s -> drawRect(cApp.copy(alpha = 0.10f), Offset(padL, y(b + s)), Size(gw, y(b - s) - y(b + s))) }
            drawLine(cApp.copy(alpha = 0.8f), Offset(padL, y(b)), Offset(padL + gw, y(b)), 1.2f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)))
        }
        k.checks.zipWithNext().forEach { (a, b) ->
            drawLine(cApp.copy(alpha = 0.5f), Offset(x(a.day), y(a.errPct)), Offset(x(b.day), y(b.errPct)), 1f * px)
            if (a.ownErrPct != null && b.ownErrPct != null) drawLine(cOwn.copy(alpha = 0.45f), Offset(x(a.day), y(a.ownErrPct!!)), Offset(x(b.day), y(b.ownErrPct!!)), 1f * px)
        }
        k.checks.forEach { c ->
            c.ownErrPct?.let { drawCircle(cOwn, 3f * px, Offset(x(c.day), y(it))) }
            drawCircle(cApp, 3.5f * px, Offset(x(c.day), y(c.errPct)))
        }
        sel?.let { s -> drawLine(Color.White.copy(alpha = 0.7f), Offset(x(s), top), Offset(x(s), top + gh), 1.2f * px) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        listOf("app" to cApp, "own" to cOwn).forEach { (t, c) ->
            Canvas(Modifier.width(8.dp).height(8.dp)) { drawCircle(c) }
            Spacer(Modifier.width(4.dp))
            Text(t, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
            Spacer(Modifier.width(10.dp))
        }
        Text("+ projected too high", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
    }
}

private fun DrawScope.axes(lo: Double, hi: Double, dec: Int, padL: Float, top: Float, gw: Float, gh: Float, x: (Double) -> Float, y: (Double) -> Float) {
    val px = density
    val lbl = Paint().apply { isAntiAlias = true; textSize = 9.5f * px; color = Color.White.copy(alpha = 0.55f).toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
    listOf(lo, (lo + hi) / 2, hi).forEach { v ->
        drawLine(Color.White.copy(alpha = 0.08f), Offset(padL, y(v)), Offset(padL + gw, y(v)), 1f)
        lbl.textAlign = Paint.Align.RIGHT
        drawContext.canvas.nativeCanvas.drawText(Fmt.n(v, dec), padL - 4f * px, y(v) + 3f * px, lbl)
        lbl.textAlign = Paint.Align.CENTER
        drawContext.canvas.nativeCanvas.drawText(Fmt.n(v, dec), x(v).coerceIn(padL + 12f * px, padL + gw - 12f * px), top + gh + 14f * px, lbl)
    }
}

private fun DrawScope.label(t: String, xx: Float, yy: Float) {
    val p = Paint().apply { isAntiAlias = true; textSize = 10.5f * density; color = android.graphics.Color.WHITE; typeface = com.example.ui.theme.AppFonts.mono }
    val w = p.measureText(t)
    drawRoundRect(Color.Black.copy(alpha = 0.8f), Offset(xx - 2f * density, yy - p.textSize), Size(w + 4f * density, p.textSize * 1.3f), CornerRadius(3f * density))
    drawContext.canvas.nativeCanvas.drawText(t, xx, yy, p)
}
