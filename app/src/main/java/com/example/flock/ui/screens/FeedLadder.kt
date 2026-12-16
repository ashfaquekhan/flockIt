package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.domain.BirdEnvironment
import com.example.flock.ui.Fmt
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val Sky = Color(0xFF8EC6CA)
private fun hh(h: Double): String { val m = ((h * 60).roundToInt() % 1440 + 1440) % 1440; return String.format("%02d:%02d", m / 60, m % 60) }

/**
 * v122: the feed ladder. One step an hour: the day's bags ÷ 24 × the feed factor of that hour's air, so it falls in the hot hours and rises
 * in the cool ones. Behind it the hour temperatures it comes from (the sensors, the weather's house, the target), the feeding times as lines
 * with each stretch's bags, the ideal and the day's bags as flat lines; under it the factor curve with the day's hours on it. In bags or
 * g a bird. Shown only: the day's bags are not changed by it.
 */
@Composable
fun FeedLadder(d: OutputData, o: OutputData.FeedOption, nowH: Double?) {
    val lad = d.ladder ?: return
    var unit by rememberSaveable { mutableStateOf("bags") }
    val perBird = unit == "g"
    val k = if (perBird) d.bagKg * 1000.0 / d.liveSafe else 1.0
    fun f(b: Double, dec: Int = 1) = if (perBird) Fmt.n(b * k, dec) else Fmt.n(b, dec)
    val num = com.example.ui.theme.NumberFont
    val pr = kindColor(ValueKind.PREDICTED); val seen = kindColor(ValueKind.PRESENT); val ideal = kindColor(ValueKind.IDEAL)
    val dim = Color.White.copy(alpha = 0.6f)
    val total = lad.sumOf { it.bags }
    val base = d.dayBags
    val idealDay = d.idealBags
    val feeds = d.daySchedule(o.feedings).feeds
    val ax = floor(min(feeds.firstOrNull() ?: 5.0, 5.0))
    fun s(h: Double) = ((h - ax) % 24 + 24) % 24
    /** the ladder's bags from hour [a] to [b] (b after a, may pass midnight) */
    fun between(a: Double, b: Double): Double { var t = 0.0; var x = a
        while (x < b - 1e-9) { val nx = min(b, floor(x + 1e-9) + 1.0); t += lad[(floor(x + 1e-9).toInt() % 24 + 24) % 24].bags * (nx - x); x = nx }
        return t }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("feed_ladder"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Feed ladder", style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            Row(Modifier.width(150.dp)) { PickChips(listOf("bags" to "Bags", "g" to "g a bird"), unit, { unit = it }, "ladder_unit") }
        }
        // the sum: the ladder's day against the day's bags and the ideal
        Row(verticalAlignment = Alignment.Bottom) {
            Text(f(total), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = num), color = pr, maxLines = 1, modifier = Modifier.testTag("ladder_total"))
            Text(if (perBird) " g" else " bags", style = MaterialTheme.typography.labelLarge, color = dim, modifier = Modifier.padding(bottom = 4.dp))
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text("day " + f(base) + " · " + Fmt.signed((total / base - 1) * 100, 1) + " %", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num),
                    color = Color.White, maxLines = 1, softWrap = false, modifier = Modifier.testTag("ladder_vs_day"))
                Text("ideal " + f(idealDay), style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = ideal, maxLines = 1, softWrap = false)
            }
        }
        Canvas(Modifier.fillMaxWidth().height(230.dp).testTag("ladder_chart")) {
            val px = density
            val padL = 34f * px; val padR = 34f * px; val top = 30f * px; val bot = size.height - 22f * px
            val w = size.width - padL - padR; val h = bot - top
            fun x(hour: Double) = padL + (s(hour) / 24).toFloat() * w
            val vals = lad.map { it.bags } + base / 24 + idealDay / 24
            val lo = vals.min() * 0.85; val hi = vals.max() * 1.10
            fun y(b: Double) = bot - ((b - lo) / (hi - lo)).toFloat() * h
            val temps = lad.flatMap { listOfNotNull(it.sensorC, it.weatherC, it.targetC) }
            val tLo = (temps.minOrNull() ?: 20.0) - 1; val tHi = (temps.maxOrNull() ?: 30.0) + 1
            fun yt(c: Double) = bot - ((c - tLo) / (tHi - tLo)).toFloat() * h
            val p = android.graphics.Paint().apply { isAntiAlias = true; textSize = 11f * px; typeface = com.example.ui.theme.AppFonts.mono }
            val nc = drawContext.canvas.nativeCanvas
            // the background: the hours' temperatures (°C on the right)
            fun tLine(get: (OutputData.LadderHour) -> Double?, col: Color, dash: Boolean, wide: Float) {
                val order = lad.sortedBy { s(it.h.toDouble()) }
                val path = Path(); var started = false
                order.forEach { lh -> val v = get(lh) ?: return@forEach; val xx = x(lh.h + 0.5); if (!started) { path.moveTo(xx, yt(v)); started = true } else path.lineTo(xx, yt(v)) }
                if (started) drawPath(path, col, style = Stroke(wide * px, pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)) else null))
            }
            tLine({ it.targetC }, ideal.copy(alpha = 0.35f), true, 1.2f)
            tLine({ it.weatherC }, Sky.copy(alpha = 0.45f), false, 1.2f)
            tLine({ it.sensorC }, Color(0xFFF2A93B).copy(alpha = 0.45f), false, 1.6f)
            p.color = dim.toArgb(); p.textAlign = android.graphics.Paint.Align.LEFT
            nc.drawText((tHi - 1).roundToInt().toString() + "°", padL + w + 4f * px, yt(tHi - 1) + 4f * px, p)
            nc.drawText((tLo + 1).roundToInt().toString() + "°", padL + w + 4f * px, yt(tLo + 1) + 4f * px, p)
            // bags an hour on the left
            p.textAlign = android.graphics.Paint.Align.RIGHT
            for (b in listOf(lo + (hi - lo) * 0.15, hi - (hi - lo) * 0.1)) nc.drawText(f(b, 2), padL - 4f * px, y(b) + 4f * px, p)
            // the flat lines: the day's bags with no heat, the ideal
            drawLine(Color.White.copy(alpha = 0.55f), Offset(padL, y(base / 24)), Offset(padL + w, y(base / 24)), 1.2f * px, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * px, 3f * px)))
            drawLine(ideal, Offset(padL, y(idealDay / 24)), Offset(padL + w, y(idealDay / 24)), 1.5f * px)
            // the ladder: one step an hour, filled down to the floor; green where the sensors measured it, yellow ahead
            lad.forEach { lh -> val x0 = x(lh.h.toDouble()); val x1 = x0 + w / 24; val yy = y(lh.bags)
                val col = if (lh.measured && (nowH == null || lh.h + 1 <= nowH + 1e-6 || s(lh.h.toDouble()) < s(nowH))) seen else pr
                drawRect(col.copy(alpha = 0.12f), Offset(x0, yy), Size(x1 - x0, bot - yy))
                drawLine(col, Offset(x0, yy), Offset(x1, yy), 2.4f * px) }
            // the risers between the steps
            val order = lad.sortedBy { s(it.h.toDouble()) }
            order.zipWithNext().forEach { (a, b) -> val xx = x(b.h.toDouble()); drawLine(pr.copy(alpha = 0.6f), Offset(xx, y(a.bags)), Offset(xx, y(b.bags)), 1.2f * px) }
            // the feeding times and each stretch's bags
            if (feeds.isNotEmpty()) {
                val ends = feeds + (feeds.first() + 24)
                feeds.forEachIndexed { i, fh ->
                    val xx = x(fh)
                    drawLine(seen, Offset(xx, top - 6f * px), Offset(xx, bot), 2f * px)
                    p.textAlign = android.graphics.Paint.Align.CENTER; p.color = seen.toArgb()
                    nc.drawText(hh(fh), xx.coerceIn(padL + 16f * px, padL + w - 16f * px), top - 10f * px, p)
                    // the stretch to the next feeding: its bags, and what the flat day would give
                    var b = ends[i + 1]; if (b <= fh) b += 24
                    val got = between(fh, b); val flat = base / 24 * (b - fh)
                    val mid = x(fh) + ((s(b) - s(fh)).let { if (it <= 0) it + 24 else it } / 24).toFloat() * w / 2
                    p.color = Color.White.toArgb(); p.textAlign = android.graphics.Paint.Align.CENTER
                    nc.drawText(f(got) + " " + (if (got >= flat) "▲" else "▼") + Fmt.n(kotlin.math.abs(got - flat) * k, 1), mid.coerceIn(padL + 30f * px, padL + w - 30f * px), top + 12f * px, p)
                }
            }
            nowH?.let { n -> drawLine(Color.White, Offset(x(n), top), Offset(x(n), bot), 1.2f * px) }
            p.color = dim.toArgb(); p.textAlign = android.graphics.Paint.Align.CENTER
            for (q in 0 until 24 step 3) nc.drawText(((ax.toInt() + q) % 24).toString().padStart(2, '0'), x((ax + q) % 24), size.height - 6f * px, p)
        }
        KeyLine(seen to "measured", pr to "projected", Color.White to "day ÷ 24", ideal to "ideal")
        KeyLine(Color(0xFFF2A93B) to "sensor °C", Sky to "weather °C", ideal.copy(alpha = 0.5f) to "target °C")
        // the formula: the factor by how far the birds feel over or under the target, the day's hours on it
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(f(base) + " ÷ 24 × factor", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = Color.White, maxLines = 1, softWrap = false,
                modifier = Modifier.weight(1f).testTag("ladder_formula"))
            Text("= " + f(total), style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = pr, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.fillMaxWidth().height(110.dp).testTag("ladder_factor")) {
            val px = density
            val padL = 34f * px; val padR = 10f * px; val top = 8f * px; val bot = size.height - 20f * px
            val w = size.width - padL - padR; val h = bot - top
            val oLo = -6.0; val oHi = 12.0; val fLo = 0.7; val fHi = 1.1
            fun x(o: Double) = padL + ((o.coerceIn(oLo, oHi) - oLo) / (oHi - oLo)).toFloat() * w
            fun y(v: Double) = bot - ((v.coerceIn(fLo, fHi) - fLo) / (fHi - fLo)).toFloat() * h
            drawLine(Color.White.copy(alpha = 0.25f), Offset(padL, y(1.0)), Offset(padL + w, y(1.0)), 1f * px)
            drawLine(Color.White.copy(alpha = 0.25f), Offset(x(0.0), top), Offset(x(0.0), bot), 1f * px)
            val path = Path(); var o = oLo; path.moveTo(x(o), y(BirdEnvironment.feedFactor(o)))
            while (o < oHi) { o += 0.25; path.lineTo(x(o), y(BirdEnvironment.feedFactor(o))) }
            drawPath(path, ideal, style = Stroke(1.8f * px))
            lad.forEach { lh -> lh.overC?.let { drawCircle(if (lh.measured) seen else pr, 3.2f * px, Offset(x(it), y(lh.factor))) } }
            val p = android.graphics.Paint().apply { isAntiAlias = true; textSize = 11f * px; typeface = com.example.ui.theme.AppFonts.mono; color = dim.toArgb() }
            val nc = drawContext.canvas.nativeCanvas
            p.textAlign = android.graphics.Paint.Align.RIGHT
            for (v in listOf(0.8, 1.0)) nc.drawText(Fmt.n(v, 1), padL - 4f * px, y(v) + 4f * px, p)
            p.textAlign = android.graphics.Paint.Align.CENTER
            for (v in listOf(-4.0, 0.0, 4.0, 8.0, 12.0)) nc.drawText((if (v > 0) "+" else "") + v.roundToInt() + "°", x(v), size.height - 4f * px, p)
        }
        Text("factor · felt − target", style = MaterialTheme.typography.labelMedium, color = dim, maxLines = 1)
        Text("−1.5 %/° > +2 · −3.5 %/° > +8 · +1 %/° < −2", style = MaterialTheme.typography.labelMedium.copy(fontFamily = num), color = dim, maxLines = 1, softWrap = false)
    }
}
