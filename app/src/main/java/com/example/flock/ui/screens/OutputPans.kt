package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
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
            // v96: birds a pan: blue to the ideal 45, white to the limit, red over it
            if (pat.birdsPerPan < 1e6) Text(Fmt.i(pat.birdsPerPan.roundToInt()) + " a pan", style = num, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.2f).testTag("birds_a_pan"),
                color = when { pat.birdsPerPan <= com.example.flock.domain.SpacePlan.AIM_BIRDS_PER_PAN -> kindColor(ValueKind.IDEAL)
                    com.example.flock.domain.PanSpace.crowded(pat.birdsPerPan, d.bw) -> kindColor(ValueKind.MAX); else -> Color.White })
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
            // v100: the pans on in the whole house, then on one line
            Text((if (o.manual) "max " else "") + o.pansOn(d.feederLines) + " pans on", style = num, color = pr, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f).testTag("pans_on"))
            Text(pat.openPerLine.toString() + " on a line", style = num, color = pr, maxLines = 1, softWrap = false)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
    Row(Modifier.fillMaxWidth().testTag(if (manual) "feed_sign_manual" else "feed_sign_auto"), verticalAlignment = Alignment.CenterVertically) {
        GameIcon(if (manual) GIcon.HAND else GIcon.AUTOFEED, 34.dp)
        Spacer(Modifier.width(10.dp))
        Text(if (manual) "Manual feeding preferred" else "Auto feeder", style = MaterialTheme.typography.titleMedium,
            color = if (manual) kindColor(ValueKind.MAX) else kindColor(ValueKind.PREDICTED))
    }
}

/**
 * v98: the day's plan on one line of 24 hours: the house measured (white) and expected (amber, dashed), the outside (blue), the
 * dark, the hours too hot to feed in (red), and each feeding, its time and bags under it. v99: the feedings are pins to slide
 * (15 min steps, in the light, 1 h apart at least); the hours the pans would stand empty are drawn red under them and counted.
 * v101: the first feeding as entered: loaded at, its pans empty at, and the hours it lasted under them.
 */
@Composable
fun DayPlanChart(d: OutputData, o: OutputData.FeedOption, onTimes: ((List<Double>?) -> Unit)? = null) {
    val plan = d.daySchedule(o.feedings); val house = d.houseDay
    val pr = kindColor(ValueKind.PREDICTED); val sky = Color(0xFF7FB8FF); val dim = Color.White.copy(alpha = 0.55f)
    val out = house?.map { it.outC }?.takeIf { l -> l.all { it != null } }?.map { it!! } ?: d.dayTemps
    val num = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val light = d.e.lightHours
    /** hours since lights on: the pins move and keep their order in it */
    fun since(h: Double) = ((h - plan.darkEnd) % 24 + 24) % 24
    /** v101: the first feeding is loaded: its pin stays where it was */
    val fixed = if (d.loadedH != null) 1 else 0
    fun sinceOn(h: Double) = maxOf(0.0, com.example.flock.domain.DaySchedule.sinceOn(h, plan.darkEnd, light))
    var moved by androidx.compose.runtime.remember(d.day, plan.feeds) { androidx.compose.runtime.mutableStateOf<List<Double>?>(null) }
    val feeds = moved ?: plan.feeds
    val gaps = androidx.compose.runtime.remember(d, feeds) { d.emptyHours(feeds) }
    val limit = com.example.flock.domain.FeedDecision.lowerGapH(d.day)
    val setNow by androidx.compose.runtime.rememberUpdatedState(onTimes)
    val feedsNow by androidx.compose.runtime.rememberUpdatedState(feeds)
    /** the times to keep for the days to come: the first one as planned, not today's loading */
    fun kept(): List<Double> = if (fixed == 0) feedsNow else listOf(d.pinnedTimes(feedsNow.size)?.first() ?: ((plan.darkEnd + 0.25) % 24)) + feedsNow.drop(1)
    val check = d.checkOf(d.e); val seen = kindColor(ValueKind.PRESENT)
    val red = Color(0xFFEF5350)
    fun hhmm(h: Double): String { val m = (h * 60).roundToInt() % 1440; return String.format("%02d:%02d", m / 60, m % 60) }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("day_plan")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Day plan", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
            // back to the plan's times, once the farm's own are set
            if (onTimes != null && d.pinnedTimes(o.feedings) != null) Text("★ " + d.daySchedule(o.feedings, own = false).feeds.joinToString(" · ") { hhmm(it) },
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = pr, maxLines = 1, softWrap = false,
                modifier = Modifier.border(1.dp, pr.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .clickable { onTimes(null) }.padding(horizontal = 10.dp, vertical = 5.dp).testTag("feed_times_plan"))
        }
        Canvas(Modifier.fillMaxWidth().height(156.dp).testTag("feed_pins").then(if (onTimes == null) Modifier else Modifier.pointerInput(d.day, o.feedings, light, d.loadedH) {
            val left = 26f * density; val w = size.width - left - 6f * density
            var which = -1
            detectHorizontalDragGestures(
                onDragStart = { p -> which = feedsNow.indices.filter { it >= fixed }.minByOrNull { kotlin.math.abs(left + (feedsNow[it] / 24).toFloat() * w - p.x) } ?: -1 },
                onDragEnd = { if (which >= 0) setNow?.invoke(kept()) }, onDragCancel = { if (which >= 0) setNow?.invoke(kept()) }) { ch, _ ->
                ch.consume()
                if (which >= 0) {
                    val h = (((ch.position.x - left) / w).coerceIn(0f, 1f) * 24.0 * 4).roundToInt() / 4.0
                    val f = feedsNow; val lo = if (which == 0) 0.0 else sinceOn(f[which - 1]) + 1; val hi = if (which == f.size - 1) light - 0.5 else sinceOn(f[which + 1]) - 1
                    // in the dark: the nearer end of the light
                    val s = since(h).let { if (it > light) (if (24 - it < it - light) 0.0 else light) else it }
                    if (hi >= lo) moved = f.toMutableList().also { it[which] = (plan.darkEnd + s.coerceIn(lo, hi)) % 24 }
                }
            }
        })) {
            val px = density; val left = 26f * px; val w = size.width - left - 6f * px; val top = 24f * px; val bot = size.height - 18f * px
            val all = out + (house?.map { it.houseC } ?: emptyList())
            val lo = kotlin.math.floor(all.min() - 1); val hi = kotlin.math.ceil(all.max() + 1)
            fun x(h: Double) = left + (h / 24).toFloat() * w
            fun y(t: Double) = bot - ((t - lo) / (hi - lo)).toFloat() * (bot - top)
            val p = Paint().apply { isAntiAlias = true; textSize = 11f * px; typeface = com.example.ui.theme.AppFonts.mono; color = dim.toArgb() }
            for (q in 0 until 96) { val h = q / 4.0
                val since = ((h - plan.darkEnd) % 24 + 24) % 24
                if (since >= d.e.lightHours - 1e-9) drawRect(Color.White.copy(alpha = 0.10f), Offset(x(h), top), Size(w / 96, bot - top))
                if (h.toInt() in d.hotHours) drawRect(Color(0xFFEF5350).copy(alpha = 0.28f), Offset(x(h), top), Size(w / 96, bot - top)) }
            drawLine(Color.White.copy(alpha = 0.3f), Offset(left, bot), Offset(left + w, bot), px)
            // the pans empty: red, ending at each feeding (and at the dark)
            val ends = feeds.map { sinceOn(it) } + light
            gaps.forEachIndexed { k, g -> if (g >= 0.5) { var a = ends[k] - g
                while (a < ends[k] - 1e-9) { drawRect(if (g > limit) red else red.copy(alpha = 0.5f), Offset(x((plan.darkEnd + a) % 24), bot - 6f * px), Size(w / 96 + 0.5f, 6f * px)); a += 0.25 } } }
            p.textAlign = Paint.Align.CENTER
            for (h in 0..24 step 6) drawContext.canvas.nativeCanvas.drawText(h.toString(), x(h.toDouble()), size.height - 4f * px, p)
            p.textAlign = Paint.Align.RIGHT
            listOf(lo + 1, hi - 1).forEach { t -> drawContext.canvas.nativeCanvas.drawText(t.toInt().toString() + "°", left - 4f * px, y(t) + 4f * px, p) }
            for (h in 0 until 23) drawLine(sky.copy(alpha = 0.8f), Offset(x(h + 0.5), y(out[h])), Offset(x(h + 1.5), y(out[h + 1])), 1.5f * px)
            house?.let { l -> for (h in 0 until 23) { val m = l[h + 1].measured
                drawLine(if (m) Color.White else pr, Offset(x(h + 0.5), y(l[h].houseC)), Offset(x(h + 1.5), y(l[h + 1].houseC)), 2.4f * px,
                    pathEffect = if (m) null else PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px))) } }
            // v101: what was seen: the pins inside the chart, under the plan's
            val loadedH = check?.loadedMin?.let { it / 60.0 }; val emptyH = check?.emptyMin?.let { it / 60.0 }
            if (loadedH != null) {
                val lasted = check?.tookH ?: if (check?.stillFull == true) feeds.map { ((it - loadedH) % 24 + 24) % 24 }.filter { it > 1 }.minOrNull() else null
                lasted?.let { l -> var a = 0.0; while (a < l - 1e-9) { drawRect(seen, Offset(x((loadedH + a) % 24), bot - 6f * px), Size((minOf(0.25, l - a) / 24 * w).toFloat() + 0.5f, 6f * px)); a += 0.25 } }
            }
            p.color = seen.toArgb()
            listOf(Triple(loadedH, "loaded", 0), Triple(emptyH, "empty", 1)).forEach { (h, name, row) -> if (h != null) {
                val c = Offset(x(h), top + (12f + 17f * row) * px); val r = 4.5f * px
                drawLine(seen, Offset(c.x, c.y + r), Offset(c.x, bot), 1.6f * px)
                if (row == 0) drawCircle(seen, r, c) else drawCircle(seen, r, c, style = Stroke(1.8f * px))
                val right = h < 18; p.textAlign = if (right) Paint.Align.LEFT else Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(name, c.x + (if (right) 8f else -8f) * px, c.y + 4f * px, p)
            } }
            feeds.drop(fixed).forEach { f -> drawLine(pr, Offset(x(f), top - 4f * px), Offset(x(f), bot), 2f * px)
                drawCircle(if (onTimes != null) Color.White else pr, (if (onTimes != null) 10f else 5f) * px, Offset(x(f), top - 12f * px))
                if (onTimes != null) drawCircle(pr, 6f * px, Offset(x(f), top - 12f * px)) }
        }
        KeyLine(*listOfNotNull(if (house?.any { it.measured } == true) Color.White to "house" else null, if (house?.any { !it.measured } == true) pr to "expected" else null,
            sky to "outside", if (d.hotHours.isNotEmpty()) Color(0xFFEF5350) to "hot" else null, if (gaps.any { it >= 0.5 }) red to "pans empty" else null,
            if (check?.loadedMin != null && check.done) seen to "feed in pans" else null).toTypedArray())
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("feed_times"), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            feeds.forEachIndexed { k, f ->
                // the hours empty before this feeding; the last box has those after it too
                val g = maxOf(gaps[k], if (k == feeds.size - 1) gaps.last() else 0.0)
                Column(Modifier.weight(1f).border(1.dp, if (g > limit) red else pr.copy(alpha = 0.5f), androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(hhmm(f), style = num, color = if (k < fixed) seen else pr, maxLines = 1, softWrap = false)
                    Text(Fmt.n(d.bagsOf(k, feeds.size), 1) + " bags", style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White, maxLines = 1, softWrap = false)
                    if (g >= 0.5) Text((if (g > limit) "⚠ " else "") + "empty " + Fmt.n(g, 1) + " h", style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont),
                        color = if (g > limit) red else Color(0xFFFFB74D), maxLines = 1, softWrap = false, modifier = Modifier.testTag("feed_gap_$k"))
                }
            }
        }
    }
}
