package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.flock.ui.Fmt
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * v107: look at the pan pattern for any number of bags, for every number of feedings, without changing the day. It stands at the
 * day's bags (predicted, ideal, com, planned or loaded) and goes back there when they change. Green on the line: from the fewest
 * bags the picked feedings are good with, to the most birds of this weight take.
 */
@Composable
fun PatternGlance(d: OutputData, picked: OutputData.FeedOption) {
    if (d.dayBags <= 0) return
    // v114: at the bags loaded once they all are
    var bags by remember(d.day, d.totalBags) { mutableStateOf(d.totalBags) }
    val num = com.example.ui.theme.NumberFont
    val red = kindColor(ValueKind.MAX); val pr = kindColor(ValueKind.PREDICTED); val ok = Color(0xFF66BB6A); val dim = Color.White.copy(alpha = 0.6f)
    val leasts = remember(d, picked.manual) { d.feedOptions.filter { it.manual == picked.manual }.associate { it.feedings to d.leastGoodBags(it.feedings, it.manual) } }
    val least = leasts[picked.feedings]
    val most = d.feedMaxBags
    val lo = Math.floor(min(min(d.feedMinBags, min(d.dayBags, d.totalBags)), least ?: d.feedMinBags))
    val hi = Math.ceil(max(max(most, max(d.dayBags, d.totalBags)), least ?: most))
    if (hi - lo < 1) return
    val rows = remember(d, bags, picked.manual) { d.feedOptionsFor(bags).filter { it.manual == picked.manual } }
    // where to start from: ideal, predicted, com, the bags the farm set on the slider, and (v114) the bags it loaded
    val starts = bagMarksOf(d).filter { it.name != "min" && it.name != "max" }.map { Triple(it.name, it.bags, it.color) } +
        listOfNotNull(if (d.allLoaded) Triple("loaded", d.totalBags, kindColor(ValueKind.PRESENT)) else d.bagsPicked?.let { Triple("planned", it, Color.White) })
    val good = least != null && bags >= least - 1e-6 && bags <= most + 1e-6
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).testTag("pattern_glance"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            Text("Glance a pattern", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
            Text(Fmt.n(bags, 1), style = MaterialTheme.typography.titleLarge.copy(fontFamily = num), color = if (good) pr else red, maxLines = 1, modifier = Modifier.testTag("glance_bags"))
            Text(" bags", style = MaterialTheme.typography.labelLarge, color = dim, maxLines = 1)
        }
        Canvas(Modifier.fillMaxWidth().height(44.dp).testTag("glance_slider")
            .pointerInput(lo, hi) {
                val pad = 14.dp.toPx()
                fun at(x: Float) = (Math.round((lo + ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * (hi - lo)) * 2) / 2.0).coerceIn(lo, hi)
                detectHorizontalDragGestures(onDragStart = { bags = at(it.x) }) { ch, _ -> ch.consume(); bags = at(ch.position.x) }
            }
            .pointerInput(lo, hi) {
                val pad = 14.dp.toPx()
                detectTapGestures { o -> bags = (Math.round((lo + ((o.x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * (hi - lo)) * 2) / 2.0).coerceIn(lo, hi) }
            }) {
            val pad = 14.dp.toPx(); val w = size.width - 2 * pad; val y = size.height / 2
            fun x(v: Double) = pad + ((v - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f) * w
            drawLine(red.copy(alpha = 0.55f), Offset(pad, y), Offset(pad + w, y), 4.dp.toPx())
            if (least != null && least < most) {
                drawLine(ok, Offset(x(least), y), Offset(x(most), y), 4.dp.toPx())
                listOf(least, most).forEach { drawLine(ok, Offset(x(it), y - 11.dp.toPx()), Offset(x(it), y + 11.dp.toPx()), 3.dp.toPx()) }
            }
            // the ideal, the company's and the predicted
            drawCircle(Color.White, 11.dp.toPx(), Offset(x(bags), y)); drawCircle(if (good) pr else red, 6.dp.toPx(), Offset(x(bags), y))
        }
        Row(Modifier.fillMaxWidth()) {
            val small = MaterialTheme.typography.labelLarge.copy(fontFamily = num)
            Text("${picked.feedings} × min safe " + (least?.let { Fmt.n(it, 1) } ?: "—"), style = small, color = if (least != null && least < most) ok else red,
                modifier = Modifier.weight(1f).testTag("glance_min"), maxLines = 1)
            Text("max safe " + Fmt.n(most, 1), style = small, color = ok, maxLines = 1, modifier = Modifier.testTag("glance_max"))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            starts.forEach { (name, b, col) -> val on = abs(bags - b) < 1e-6
                Column(Modifier.weight(1f).border(1.dp, if (on) col else Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)).clickable { bags = b }
                    .padding(vertical = 4.dp).testTag("glance_$name"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(name, style = MaterialTheme.typography.labelLarge, color = col, maxLines = 1, softWrap = false)
                    Text(Fmt.n(b, 1), style = MaterialTheme.typography.titleSmall.copy(fontFamily = num), color = col, maxLines = 1, softWrap = false)
                } }
        }
        rows.forEach { o ->
            val bad = d.notGood(o); val p = o.pattern; val col = if (bad) red else pr
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).testTag("glance_row_${o.feedings}"), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.width(66.dp)) {
                    Text("${o.feedings} ×", style = MaterialTheme.typography.titleMedium, color = if (o.feedings == picked.feedings) Color.White else dim, maxLines = 1)
                    Text("min " + (leasts[o.feedings]?.let { Fmt.n(it, 1) } ?: "—"), style = MaterialTheme.typography.labelMedium.copy(fontFamily = num),
                        color = if (leasts[o.feedings]?.let { it < most } == true) ok else red, maxLines = 1, softWrap = false, modifier = Modifier.testTag("glance_min_${o.feedings}"))
                }
                Column(Modifier.weight(1f)) {
                    Text(p.label.lowercase(), style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = col, maxLines = 1, softWrap = false)
                    // the pans from the hopper, on and off
                    Canvas(Modifier.fillMaxWidth().height(14.dp).padding(end = 10.dp)) {
                        val n = 10; val g = size.width / n; val r = min(g * 0.36f, size.height / 2 - 1)
                        for (i in 0 until n) { val c = Offset(g * (i + 0.5f), size.height / 2)
                            if (p.onInSeries(i)) drawCircle(col, r, c) else drawCircle(dim, r - 1, c, style = Stroke(1.5.dp.toPx())) }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("${o.pansOn(d.feederLines)} pans", style = MaterialTheme.typography.titleSmall.copy(fontFamily = num), color = col, maxLines = 1, softWrap = false)
                    Text(Fmt.n(o.bagsPerFeeding, 1) + " bags · " + (if (p.birdsPerPan < 1e6) p.birdsPerPan.roundToInt().toString() else "—") + " a pan", style = MaterialTheme.typography.labelMedium.copy(fontFamily = num), color = dim,
                        maxLines = 1, softWrap = false, textAlign = TextAlign.End)
                }
            }
        }
    }
}
