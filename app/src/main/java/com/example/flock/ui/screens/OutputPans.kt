package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.flock.ui.Fmt
import com.example.ui.theme.ValuePredicted
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * v79: the pans of one feeder line, drawn short: the hopper, the first pans of the birds' floor in the pattern (on filled,
 * off crossed, "on"/"off" under the first repeat), the last barricade, and the tube on to the sensor pan at the line's end
 * — the feed runs the whole tube before the motor stops. By hand: the pans on the floor only.
 */
@Composable
fun PanStrip(d: OutputData, o: OutputData.FeedOption, pat: OutputData.PanPattern) {
    val pr = kindColor(ValueKind.PREDICTED)
    val dim = Color.White.copy(alpha = 0.6f)
    val num = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    fun ft(x: Double) = x.roundToInt().toString()
    Column(Modifier.fillMaxWidth().testTag("feed_pans")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Pans", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
            Text(pat.label.lowercase(), style = num, color = pr, maxLines = 1, softWrap = false)
        }
        val repeat = max(1, pat.on + pat.off)
        val shown = (if (pat.off == 0) 10 else repeat * max(2, (12 + repeat - 1) / repeat)).coerceAtMost(max(1, d.pansInArea))
        val firstOff = (0 until repeat).firstOrNull { !pat.onInSeries(it) } ?: -1
        Canvas(Modifier.fillMaxWidth().height(78.dp).padding(top = 6.dp)) {
            val px = density
            val p = Paint().apply { isAntiAlias = true; textSize = 12f * px; typeface = com.example.ui.theme.AppFonts.mono; color = dim.toArgb(); textAlign = Paint.Align.CENTER }
            val pOn = Paint(p).apply { color = pr.toArgb() }
            val y = size.height * 0.36f
            val hopW = 26f * px
            val left = hopW + 6f * px
            val sensorX = size.width - 10f * px
            val barX = sensorX - 44f * px
            val step = (barX - left - 22f * px) / shown
            val r = min(step * 0.36f, 9f * px)
            // the tube (by the line): hopper to sensor, the floor's part solid, beyond the barricade dashed
            run {
                drawRect(Color.White.copy(alpha = 0.85f), Offset(0f, y - 16f * px), Size(hopW, 22f * px), style = Stroke(1.5f * px))
                drawContext.canvas.nativeCanvas.drawText("hopper", hopW / 2 + 2f * px, y + 30f * px, p)
                drawLine(ValuePredicted.copy(alpha = 0.8f), Offset(hopW, y - 13f * px), Offset(barX, y - 13f * px), 2f * px)
                drawLine(ValuePredicted.copy(alpha = 0.8f), Offset(barX, y - 13f * px), Offset(sensorX, y - 13f * px), 2f * px,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)))
            }
            for (i in 0 until shown) {
                val c = Offset(left + (i + 0.5f) * step, y)
                if (pat.onInSeries(i)) drawCircle(pr, r, c)
                else {
                    drawCircle(Color.White.copy(alpha = 0.45f), r, c, style = Stroke(1.2f * px))
                    val k = r * 0.6f
                    drawLine(Color.White.copy(alpha = 0.45f), Offset(c.x - k, c.y - k), Offset(c.x + k, c.y + k), 1.2f * px)
                }
                // the words under the first pan on and the first pan off only
                if (pat.off > 0 && (i == 0 || i == firstOff)) drawContext.canvas.nativeCanvas.drawText(if (pat.onInSeries(i)) "on" else "off", c.x, y + r + (if (pat.onInSeries(i) || i - 1 > 0) 16f else 30f) * px, if (pat.onInSeries(i)) pOn else p)
            }
            // … the rest of the floor, then the last barricade
            drawContext.canvas.nativeCanvas.drawText("…", left + shown * step + 10f * px, y + 4f * px, p)
            drawLine(Color.White, Offset(barX, y - 20f * px), Offset(barX, y + 14f * px), 2.4f * px)
            drawContext.canvas.nativeCanvas.drawText(ft(d.barricadeFtNow) + " ft", barX, y + 30f * px, p)
            // the sensor pan at the line's end
            run {
                drawRect(ValuePredicted, Offset(sensorX - 6f * px, y - 6f * px), Size(12f * px, 12f * px))
                drawContext.canvas.nativeCanvas.drawText("sensor", sensorX - 12f * px, y - 22f * px, p)
                drawContext.canvas.nativeCanvas.drawText(ft(d.farm.usableLengthFt), sensorX - 6f * px, y + 30f * px, p)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text((if (o.manual) "max " else "") + pat.openPerLine + " on a line", style = num, color = pr, modifier = Modifier.weight(1f))
            Text(d.pansInArea.toString() + " pans in " + ft(d.penStartFt) + "–" + ft(d.barricadeFtNow) + " ft", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                color = dim, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * v81: the day's bags counted down as the feed runs: a bag that empties, the bags left, of the day's, and the feeding.
 * Timed as the farm view's feeding ([FarmIso]: every feeder line in turn, 2.4 s a line, each feeding after the other),
 * on the same frame clock, so the two keep step.
 */
@Composable
fun FeedingCounter(dayBags: Double, feedings: Int, feederLines: Int, modifier: Modifier = Modifier) {
    if (dayBags <= 0) return
    var t by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) androidx.compose.runtime.withFrameNanos { t = (it / 1_000_000L % 3_600_000L) / 1000f } }
    val nF = max(1, feederLines); val nFeed = max(1, feedings)
    val perLineS = 2.4f; val perFeedS = perLineS * nF + 1.0f
    val pr = kindColor(ValueKind.PREDICTED)
    val tDay = t % (perFeedS * nFeed + 1.6f)
    val feedIdx = (tDay / perFeedS).toInt().coerceAtMost(nFeed - 1)
    val tt = tDay - feedIdx * perFeedS
    val perFeed = dayBags / nFeed
    val left = (dayBags - feedIdx * perFeed - perFeed * (tt / perLineS).coerceIn(0f, nF.toFloat()) / nF).coerceAtLeast(0.0)
    Row(modifier.fillMaxWidth().testTag("feed_counter"), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(22.dp).height(28.dp)) {
            val px = density
            drawRoundRect(Color.White.copy(alpha = 0.8f), style = Stroke(1.4f * px), cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f * px))
            val fill = (left / dayBags).toFloat().coerceIn(0f, 1f)
            val ih = size.height - 4f * px
            drawRect(pr, Offset(2f * px, 2f * px + ih * (1 - fill)), Size(size.width - 4f * px, ih * fill))
        }
        Spacer(Modifier.width(10.dp))
        Text(Fmt.n(left, 1) + " bags", style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = pr, maxLines = 1)
        Spacer(Modifier.width(10.dp))
        Text("of " + Fmt.n(dayBags, 1) + " · feeding " + (feedIdx + 1) + "/" + nFeed, style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
            color = Color.White.copy(alpha = 0.75f), maxLines = 1, softWrap = false)
    }
}

/** v82: by hand or by the auto feeder, its sign and its name */
@Composable
fun FeedMode(manual: Boolean) {
    Row(Modifier.fillMaxWidth().testTag(if (manual) "feed_manual" else "feed_auto"), verticalAlignment = Alignment.CenterVertically) {
        GameIcon(if (manual) GIcon.HAND else GIcon.AUTOFEED, 34.dp)
        Spacer(Modifier.width(10.dp))
        Text(if (manual) "Manual feeding preferred" else "Auto feeder", style = MaterialTheme.typography.titleMedium,
            color = if (manual) kindColor(ValueKind.MAX) else kindColor(ValueKind.PREDICTED))
    }
}

/**
 * v82: what decides the feedings and the pans. Across, the feedings; up, the pans open on a line. The day's bags fill
 * pans × feedings = the same every way ([OutputData.planBudget], the amber curve); the pans stay under the floor's pans
 * (white) and over the fewest the birds a pan (red) and the walk (red dashed) allow; the age's feedings (green). The
 * green area is safe; the point where the curve meets the higher red line is the most feedings the bags carry. The
 * options are dots (★ the plan); a tap picks one.
 */
@Composable
fun FeedPlanChart(d: OutputData, pick: Int, onPick: (Int) -> Unit) {
    val opts = d.feedOptions
    val budget = d.planBudget
    val floorPans = max(1, d.pansInArea)
    val lo = d.minPansSafe
    val pr = kindColor(ValueKind.PREDICTED); val mx = kindColor(ValueKind.MAX); val ideal = kindColor(ValueKind.IDEAL)
    val dim = Color.White.copy(alpha = 0.6f)
    val num = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val nMax = 6f
    val pickNow by androidx.compose.runtime.rememberUpdatedState(onPick)
    Column(Modifier.fillMaxWidth().testTag("feed_plan_chart")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Feedings and pans", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
            Text(if (d.linesReachAll) "max " + Fmt.n(d.bestFeedings, 1) + " ×" else "by hand", style = num, color = pr, maxLines = 1, softWrap = false, modifier = Modifier.testTag("plan_best"))
        }
        // the limits behind it, names and numbers
        @Composable fun lim(name: String, value: String, col: Color, tag: String) = Row(Modifier.fillMaxWidth().testTag(tag), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = col, maxLines = 1, softWrap = false)
        }
        lim("Walk, age max", Fmt.n(com.example.flock.ui.U.ft(d.walkMaxM), 1) + " ft · lines " + Fmt.n(d.feederGapFt / 2, 1) + " ft", mx, "plan_walk")
        lim("Birds a pan, max", Fmt.n(d.birdsPerPanMax, 0), mx, "plan_perpan")
        lim("Least to fill a line", Fmt.n(d.lineFillLeastBags, 2) + " bags · tube " + Fmt.n(d.bagsTubeLine, 2), pr, "plan_least_fill")
        lim("Least a feeding, a line", Fmt.n(d.feedingLeastBags, 2) + " bags", pr, "plan_least_feed")
        lim("A feeding, a line", Fmt.n(d.dayBags / max(1, d.feederLines) / max(1, opts.getOrNull(pick)?.feedings ?: 1), 2) + " bags", Color.White, "plan_pour")
        Canvas(Modifier.fillMaxWidth().height(220.dp).padding(top = 6.dp).pointerInput(opts.size) {
            detectTapGestures { p ->
                val padL = 34.dp.toPx(); val padR = 64.dp.toPx()
                val n = 1f + (p.x - padL) / (size.width - padL - padR) * (nMax - 1f)
                opts.indices.minByOrNull { kotlin.math.abs(opts[it].feedings - n) }?.let { pickNow(it) }
            }
        }) {
            val px = density
            val padL = 34f * px; val padR = 64f * px; val top = 10f * px; val padB = 22f * px
            val gw = size.width - padL - padR; val gh = size.height - top - padB
            val yTop = floorPans * 1.25f
            fun X(n: Float) = padL + (n - 1f) / (nMax - 1f) * gw
            fun Y(p: Double) = top + gh - (p / yTop).toFloat().coerceIn(-0.02f, 1.02f) * gh
            val lbl = Paint().apply { isAntiAlias = true; textSize = 11.5f * px; typeface = com.example.ui.theme.AppFonts.mono; color = dim.toArgb() }
            fun text(s: String, x: Float, y: Float, col: Color, align: Paint.Align = Paint.Align.LEFT) {
                lbl.color = col.toArgb(); lbl.textAlign = align; drawContext.canvas.nativeCanvas.drawText(s, x, y, lbl) }
            // axes
            drawLine(Color.White.copy(alpha = 0.25f), Offset(padL, top + gh), Offset(padL + gw, top + gh), 1f * px)
            for (n in 1..nMax.toInt()) text("$n×", X(n.toFloat()), size.height - 4f * px, dim, Paint.Align.CENTER)
            text("0", padL - 6f * px, top + gh + 4f * px, dim, Paint.Align.RIGHT)
            // the safe area: above the fewest safe pans, under the pour and the floor
            val safe = androidx.compose.ui.graphics.Path()
            val steps = 60
            var started = false
            val upper = (0..steps).map { k -> val n = 1f + k * (nMax - 1f) / steps; n to min(budget / n, floorPans.toDouble()) }
            upper.forEach { (n, u) -> if (u > lo) { if (!started) { safe.moveTo(X(n), Y(lo.toDouble())); started = true }; safe.lineTo(X(n), Y(u)) } }
            if (started) {
                val lastN = upper.last { it.second > lo }.first
                safe.lineTo(X(lastN), Y(lo.toDouble())); safe.close()
                drawPath(safe, ideal.copy(alpha = 0.16f))
            }
            // the floor's pans
            drawLine(Color.White.copy(alpha = 0.7f), Offset(padL, Y(floorPans.toDouble())), Offset(padL + gw, Y(floorPans.toDouble())), 1.4f * px)
            text("floor $floorPans", padL + gw + 4f * px, Y(floorPans.toDouble()) + 4f * px, Color.White)
            // the fewest pans: birds a pan, and the walk
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f * px, 4f * px))
            val yp = Y(d.minPansPerPan.toDouble()); val yw = Y(min(d.minPansWalk, floorPans * 2).toDouble())
            drawLine(mx, Offset(padL, yp), Offset(padL + gw, yp), 1.6f * px)
            if (d.linesReachAll) drawLine(mx, Offset(padL, yw), Offset(padL + gw, yw), 1.6f * px, pathEffect = dash)
            val close = kotlin.math.abs(yp - yw) < 13f * px
            text("per pan ${d.minPansPerPan}", padL + gw + 4f * px, yp + (if (close && yp <= yw) -3f else 4f) * px, mx)
            if (d.linesReachAll) text("walk ${d.minPansWalk}", padL + gw + 4f * px, yw + (if (close && yw < yp) -3f else if (close) 11f else 4f) * px, mx)
            // the age's feedings
            val xa = X(d.feedingsWanted.toFloat().coerceIn(1f, nMax))
            drawLine(ideal, Offset(xa, top), Offset(xa, top + gh), 1.4f * px, pathEffect = dash)
            text("age ${d.feedingsWanted}×", xa + 4f * px, top + 10f * px, ideal)
            // the pour: pans × feedings = the day's bags
            val pour = androidx.compose.ui.graphics.Path()
            upper.forEachIndexed { k, (n, _) -> val yy = Y(budget / n); if (k == 0) pour.moveTo(X(n), yy) else pour.lineTo(X(n), yy) }
            drawPath(pour, pr, style = Stroke(2.4f * px))
            run { val nb = 1.35f; text("bags", X(nb) + 8f * px, Y(min(budget / nb, yTop.toDouble())) + 4f * px, pr) }
            // the most feedings the bags carry with safe pans
            val best = d.bestFeedings.toFloat()
            if (d.linesReachAll && best in 1f..nMax) {
                val c = Offset(X(best), Y(lo.toDouble()))
                drawCircle(pr, 5f * px, c, style = Stroke(2f * px))
                drawLine(pr.copy(alpha = 0.6f), Offset(c.x, c.y), Offset(c.x, top + gh), 1f * px, pathEffect = dash)
            }
            // the options
            opts.forEachIndexed { i, o ->
                val c = Offset(X(o.feedings.toFloat()), Y(o.pattern.openPerLine.toDouble()))
                // by hand: a square, its number under it; the auto feeder: a dot, its number over it
                if (o.manual) drawRect(Color.White.copy(alpha = 0.85f), Offset(c.x - 5f * px, c.y - 5f * px), Size(10f * px, 10f * px), style = Stroke(1.8f * px))
                else if (o.safe) drawCircle(pr, 6f * px, c) else drawCircle(Color.White.copy(alpha = 0.8f), 6f * px, c, style = Stroke(1.8f * px))
                if (i == pick) drawCircle(Color.White, 10f * px, c, style = Stroke(1.6f * px))
                text((if (i == d.recommendedOption) "★ " else "") + o.pattern.openPerLine, c.x, if (o.manual) c.y + 24f * px else c.y - 13f * px,
                    if (o.safe) pr else Color.White, Paint.Align.CENTER)
            }
        }
        KeyLine(pr to "auto", Color.White to "by hand · floor", mx to "fewest", ideal to "age, safe")
    }
}
