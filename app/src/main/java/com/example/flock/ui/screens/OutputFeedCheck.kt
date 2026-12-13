package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.flock.data.firstEmpty
import com.example.flock.data.laterEmpties
import com.example.flock.data.loadedBags
import com.example.flock.ui.Fmt
import com.example.flock.domain.FeedDecision
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val Red = Color(0xFFEF5350)
private val Amber = Color(0xFFFFB74D)
private val Sweet = Color(0xFF4FC3F7)
/** v111: the hours no feed is given in */
private val NoFeed = Color(0xFFFF8A65)
private fun hhmm(h: Double): String { val m = ((h * 60).roundToInt() % 1440 + 1440) % 1440; return String.format("%02d:%02d", m / 60, m % 60) }
/** v103: how long, in words ("7 h 20 m"): as "7:20 h" it read as a time of day */
private fun hm(h: Double): String { val m = (h * 60).roundToInt(); return listOfNotNull(if (m >= 60) "${m / 60} h" else null, if (m % 60 > 0 || m < 60) "${m % 60} m" else null).joinToString(" ") }
private fun hourOf(s: String): Double? = FeedDecision.Check.minutes(s)?.let { it / 60.0 }

/** a thin line between the parts of a card */
@Composable
fun CardRule() { Box(Modifier.fillMaxWidth().padding(vertical = 6.dp).height(1.dp).background(Color.White.copy(alpha = 0.18f))) }

/** v102: the first thing on the Feed card: when to feed next, and how much. [nowH]: the hour it is (null: not today, nothing shown). */
@Composable
fun NextFeeding(d: OutputData, o: OutputData.FeedOption, nowH: Double?) {
    if (nowH == null || d.dayBags <= 0) return
    val feeds = d.daySchedule(o.feedings).feeds
    val at = feeds.getOrNull(d.poured.size)
    val num = com.example.ui.theme.NumberFont
    val late = at != null && nowH >= at - 1.0 / 120
    val limit = d.maxGapH + 0.25   // (the hours are in quarters)
    val col = when { !late -> kindColor(ValueKind.PREDICTED); nowH - at!! > limit -> Red; else -> Amber }
    val bags = if (at == null) null else d.bagsOf(d.poured.size, feeds.size)
    Row(Modifier.fillMaxWidth().border(1.5.dp, col, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp).testTag("next_feeding"),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Next feeding", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
            Text(if (late) "Now" else hhmm(at ?: d.tomorrowFirst(o.feedings, feeds, d.emptyHours(feeds).last()).first), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = num),
                color = col, maxLines = 1, softWrap = false, modifier = Modifier.testTag("next_feeding_at"))
            Text(if (at == null) "tomorrow" else if (late) "since " + hhmm(at) else "in " + hm(at - nowH), style = MaterialTheme.typography.labelLarge.copy(fontFamily = num),
                color = if (late) col else Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false)
            // v102: the house then (measured or expected) beside its target
            val hour = (if (late) nowH else at ?: 0.0).toInt().coerceIn(0, 23)
            if (at != null) d.houseDay?.getOrNull(hour)?.let { x -> Text("house " + Fmt.n(x.houseC, 1) + " °C · target " + Fmt.n(d.targetAt(hour), 1), style = MaterialTheme.typography.labelMedium.copy(fontFamily = num),
                color = if (hour in d.sweetHours) Sweet else if (hour in d.hotHours) Amber else Color.White.copy(alpha = 0.7f), maxLines = 2, modifier = Modifier.testTag("next_feeding_house")) }
        }
        if (bags != null) Column(horizontalAlignment = Alignment.End) {
            Text(Fmt.n(bags, 1) + " bags", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = num), color = kindColor(ValueKind.PREDICTED), maxLines = 1, softWrap = false,
                modifier = Modifier.testTag("next_feeding_bags"))
            Text(Fmt.i((bags * d.bagKg).roundToInt()) + " kg", style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false)
        }
    }
}

/** what the dialog is open for: feeding [k] loaded, or ([empty]) the first one's pans empty */
private data class Edit(val k: Int, val empty: Boolean, /** v110: yesterday's last feeding */ val night: Boolean = false)

/**
 * v102: the day's feedings, a row each: the time and the bags — as entered (green, tap to correct) or planned — and its button:
 * Loaded on the next one, Empty on the first once it is loaded (v93: the day's feeding check, the appetite is learned from it).
 * v110: Empty on every feeding once it is loaded (the flock's eating speed is learned from them), with the hour it is expected under it,
 * and yesterday's last one on top until it is entered; [onEmpty] gets the day, the feeding's time (null: the day's first) and the time.
 * [onCheck] gets the first feeding's (loaded, empty, bags), [onLater] a later one's (old time, new time, bags).
 */
@Composable
fun FeedingRows(d: OutputData, o: OutputData.FeedOption, nowH: Double?, onCheck: ((String?, String?, Double?) -> Unit)?, onLater: ((String?, String?, Double?) -> Unit)?,
                onEmpty: ((Int, String?, String) -> Unit)? = null) {
    val feeds = d.daySchedule(o.feedings).feeds; val fed = d.poured.size
    val gaps = remember(d, feeds) { d.emptyHours(feeds) }
    val limit = d.maxGapH + 0.25   // (the hours are in quarters)
    val check = d.checkOf(d.e); val wrong = d.emptyTooLate(d.e)
    var edit by remember(d.day) { mutableStateOf<Edit?>(null) }
    val num = com.example.ui.theme.NumberFont
    val seen = kindColor(ValueKind.PRESENT); val pr = kindColor(ValueKind.PREDICTED)
    Column(Modifier.fillMaxWidth().testTag("feed_times"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val night = d.lastNight
        if (night != null && onEmpty != null && nowH != null && (night.third.isBlank() || fed == 0)) Row(Modifier.fillMaxWidth().testTag("feed_night"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1.5f).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("yesterday", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
                    Text(hhmm(night.first), style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = kindColor(ValueKind.EARLIER), maxLines = 1, softWrap = false)
                }
                Text((night.second?.let { Fmt.n(it, 1) } ?: "—") + " bags", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = kindColor(ValueKind.EARLIER), maxLines = 1, softWrap = false)
            }
            Box(Modifier.weight(1f)) { EmptyButton(night.third, false, null, null, "feed_night_empty") { edit = Edit(0, true, night = true) } }
        }
        feeds.forEachIndexed { k, f ->
            val done = k < fed; val mine = if (k == 0) onCheck != null else onLater != null
            val g = gaps.getOrElse(k) { 0.0 }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.weight(1.5f).then(if (done && mine) Modifier.border(1.dp, seen.copy(alpha = 0.6f), RoundedCornerShape(10.dp)).clickable { edit = Edit(k, false) }
                    .testTag(if (k == 0) "feedcheck_loaded" else "feed_fed_$k") else Modifier).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${k + 1}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = Color.White.copy(alpha = 0.6f), modifier = Modifier.width(18.dp))
                    Text(hhmm(f), style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = if (done) seen else pr, maxLines = 1, softWrap = false)
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        val b = if (done) d.poured[k].second else d.bagsOf(k, feeds.size)
                        Text((b?.let { Fmt.n(it, 1) } ?: "—") + " bags", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = if (done && b != null) seen else if (done) Color.White.copy(alpha = 0.6f) else pr,
                            maxLines = 1, softWrap = false, modifier = if (k == 0 && done) Modifier.testTag("feedcheck_bags") else Modifier)
                        if (g >= 0.5) Text((if (g > limit) "⚠ " else "") + "empty " + Fmt.n(g, 1) + " h", style = MaterialTheme.typography.labelMedium.copy(fontFamily = num),
                            color = if (g > limit) Red else Amber, maxLines = 1, softWrap = false, modifier = Modifier.testTag("feed_gap_$k"))
                    }
                }
                Box(Modifier.weight(1f)) {
                    if (k == 0 && done && onCheck != null) {
                        EmptyButton(d.e.firstEmpty(), wrong, check?.tookH, if (fed == 1) d.pansOutH else null, "feedcheck_empty") { edit = Edit(0, true) }
                    } else if (done && onEmpty != null) {
                        EmptyButton(d.e.laterEmpties()[hhmm(f)] ?: "", false, d.seenEmptyOf(d.e).getOrNull(k)?.let { it - f }, if (k == fed - 1) d.pansOutH else null, "feed_empty_$k") { edit = Edit(k, true) }
                    } else if (k == fed && mine && !d.isFuture) Text("Loaded", style = MaterialTheme.typography.titleSmall, color = Color.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(22.dp)).clickable { edit = Edit(k, false) }.padding(vertical = 11.dp)
                            .testTag(if (k == 0) "feedcheck_loaded" else "feed_load_$k"))
                }
            }
        }
        // after the last one: the hours empty before the first of the next day
        val (next, g) = d.tomorrowFirst(o.feedings, feeds, gaps.last())
        if (g >= 0.5 || next < feeds.first() - 0.1) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("tomorrow " + hhmm(next), style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
                if (g >= 0.5) Text((if (g > limit) "⚠ " else "") + "empty " + Fmt.n(g, 1) + " h", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = if (g > limit) Red else Amber,
                    maxLines = 1, softWrap = false, modifier = Modifier.testTag("feed_gap_after"))
            }
        }
        // one more than planned
        if (fed > 0 && fed == feeds.size && onLater != null) Text("+ feeding", style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)).clickable { edit = Edit(fed, false) }.padding(horizontal = 14.dp, vertical = 8.dp).testTag("feed_load_$fed"))
    }
    // v110: the pans of a later feeding, or of yesterday's last
    edit?.takeIf { it.empty && (it.night || it.k > 0) }?.let { w ->
        val night = d.lastNight
        val from = if (w.night) night?.first else d.poured.getOrNull(w.k)?.first
        if (from == null) { edit = null; return@let }
        val was = if (w.night) night!!.third else d.e.laterEmpties()[hhmm(from)] ?: ""
        // hours from the feeding's midnight
        val now = nowH?.let { if (w.night) it + 24 else it }
        val next = if (w.night) d.poured.firstOrNull()?.first?.plus(24) else d.poured.getOrNull(w.k + 1)?.first
        val start = hourOf(was) ?: (if (w.night) d.pansOutNightH else if (w.k == d.poured.size - 1) d.pansOutH else null)?.takeIf { now == null || it <= now } ?: now ?: from
        FeedCheckDialog("Empty", start % 24, canNotEmpty = true, canClear = true, askBags = false, bags = null, planBags = 0.0, mustBags = false,
            note = { h -> val took = ((h - from) % 24 + 24) % 24; when {
                now != null && from + took > now + 0.02 -> "after now" to false
                next != null && from + took > next + 0.02 -> "after the next feeding" to false
                else -> "lasted " + hm(took) to true } },
            onPick = { t, _ -> onEmpty?.invoke(if (w.night) d.day - 1 else d.day, if (w.night && d.lastNightFirst) null else hhmm(from), t); edit = null }, onDismiss = { edit = null })
    }
    edit?.takeIf { !(it.empty && (it.night || it.k > 0)) }?.let { w ->
        val loadedH = d.loadedH; val first = w.k == 0
        val was = d.poured.getOrNull(w.k)
        val bags = if (first) d.e.loadedBags() else was?.second
        val plan = if (w.k < feeds.size) d.bagsOf(w.k, feeds.size) else o.bagsPerFeeding
        // an empty time that can't be (03:50 for 15:50) opens on the one it was meant to be
        val start = if (w.empty) hourOf(d.e.firstEmpty())?.let { if (wrong) (it + 12) % 24 else it } ?: nowH else was?.first ?: nowH ?: feeds.getOrNull(w.k)
        FeedCheckDialog(if (w.empty) "Empty" else "Loaded", start ?: 8.0, canNotEmpty = w.empty, canClear = w.empty || was != null, askBags = !w.empty || loadedH != null,
            // a later feeding is kept with its bags: the plan's number stands there to be saved or changed
            bags = bags ?: if (first) null else Math.round(plan * 2) / 2.0, planBags = plan, mustBags = !first,
            note = { h -> val took = loadedH?.let { ((h - it) % 24 + 24) % 24 }
                when {
                    w.empty && took != null -> if (nowH != null && loadedH + took > nowH + 0.02) "after now" to false else "lasted " + hm(took) to true
                    nowH != null && h > nowH + 0.02 -> "after now" to false
                    !first && loadedH != null && h <= loadedH -> "before the first" to false
                    else -> "" to true
                } },
            onPick = { t, b -> when {
                w.empty -> onCheck?.invoke(null, t, b)
                first -> onCheck?.invoke(t, null, b)
                else -> onLater?.invoke(was?.first?.let { hhmm(it) }, t.ifBlank { null }, b)
            }; edit = null },
            onDismiss = { edit = null })
    }
}

/** the Empty button of a feeding: the time entered ([value]: "", "none" or "HH:mm") and how long the feed lasted, or the hour it is [expected] */
@Composable
private fun EmptyButton(value: String, wrong: Boolean, tookH: Double?, expected: Double?, tag: String, onClick: () -> Unit) {
    val num = com.example.ui.theme.NumberFont
    OutlinedButton(onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp), modifier = Modifier.fillMaxWidth().testTag(tag)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text((if (wrong) "⚠ " else "") + "Empty " + when (value) { "none" -> "no"; "" -> "—"; else -> value }, color = if (wrong) Red else Color.White, maxLines = 1, softWrap = false)
            if (tookH != null) Text("lasted " + hm(tookH), style = MaterialTheme.typography.labelMedium.copy(fontFamily = num), color = kindColor(ValueKind.PRESENT), maxLines = 1, softWrap = false,
                modifier = Modifier.testTag(if (tag == "feedcheck_empty") "feedcheck_took" else tag + "_took"))
            else if (value.isBlank() && expected != null) Text("≈ " + hhmm(expected), style = MaterialTheme.typography.labelMedium.copy(fontFamily = num), color = kindColor(ValueKind.PREDICTED), maxLines = 1, softWrap = false,
                modifier = Modifier.testTag(tag + "_expected"))
        }
    }
}

/**
 * v102: the day as one bar: feed in the pans (green as seen, yellow as expected), the hours they stand empty (red), the hours too
 * hot to feed in (orange over it), the time now, and the feedings still to come as pins to slide: 15 min steps, an hour apart.
 */
@Composable
fun FeedTimeline(d: OutputData, o: OutputData.FeedOption, nowH: Double?, onTimes: ((List<Double>?) -> Unit)?) {
    val plan = d.daySchedule(o.feedings); val fed = d.poured.size
    val pr = kindColor(ValueKind.PREDICTED); val seen = kindColor(ValueKind.PRESENT); val dim = Color.White.copy(alpha = 0.6f)
    var moved by remember(d.day, plan.feeds) { mutableStateOf<List<Double>?>(null) }
    val feeds = moved ?: plan.feeds
    if (feeds.isEmpty()) return
    val gaps = remember(d, feeds) { d.emptyHours(feeds) }
    val limit = d.maxGapH + 0.25   // (the hours are in quarters)
    val setNow by rememberUpdatedState(onTimes)
    val feedsNow by rememberUpdatedState(feeds)
    val dNow by rememberUpdatedState(d)
    // the bar starts at 5 (or at an earlier first feeding) and runs 24 h
    val ax = remember(d.day, plan.feeds) { floor(min(plan.feeds.first(), 5.0)) }
    fun s(h: Double) = ((h - ax) % 24 + 24) % 24
    /** the times to keep for the days to come: those poured as the farm usually has them, not today's */
    fun kept(): List<Double> { val f = feedsNow; val p = d.pinnedTimes(f.size)
        val l = f.mapIndexed { k, h -> if (k >= fed) h else p?.get(k) ?: if (k == 0) d.firstH else h }
        return if (l.zipWithNext().all { (a, b) -> b > a }) l else f }
    val check = d.checkOf(d.e)
    fun inZone(h: Double) = d.noFeed?.let { h % 24 >= it.from && h % 24 < it.to - 1e-6 } == true
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).testTag("day_plan")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (onTimes != null && fed < feeds.size) "Slide the times" else "Feed in the pans", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            if (onTimes != null && d.pinnedTimes(o.feedings) != null) Text("★ " + d.daySchedule(o.feedings, own = false).feeds.drop(fed).joinToString(" · ") { hhmm(it) }.ifBlank { "plan" },
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = pr, maxLines = 1, softWrap = false,
                modifier = Modifier.border(1.dp, pr.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).clickable { onTimes(null) }.padding(horizontal = 10.dp, vertical = 5.dp).testTag("feed_times_plan"))
        }
        Canvas(Modifier.fillMaxWidth().height(114.dp).testTag("feed_pins").then(if (onTimes == null) Modifier else Modifier.pointerInput(d.day, o.feedings, fed, ax) {
            val pad = 14f * density; val w = size.width - 2 * pad
            var which = -1
            detectHorizontalDragGestures(
                onDragStart = { p -> which = feedsNow.indices.filter { it >= fed }.minByOrNull { kotlin.math.abs(pad + (s(feedsNow[it]) / 24).toFloat() * w - p.x) } ?: -1 },
                onDragEnd = { if (which >= 0) setNow?.invoke(kept()) }, onDragCancel = { if (which >= 0) setNow?.invoke(kept()) }) { ch, _ ->
                ch.consume()
                if (which >= 0) {
                    val f = feedsNow; val at = (((ch.position.x - pad) / w).coerceIn(0f, 1f) * 24.0 * 4).roundToInt() / 4.0
                    val lo = if (which == 0) 0.0 else ceil((s(f[which - 1]) + 1) * 4 - 1e-6) / 4
                    val hi = if (which == f.size - 1) 24 - ax - 0.25 else floor((s(f[which + 1]) - 1) * 4 + 1e-6) / 4
                    if (hi >= lo) {
                        fun with(v: Double) = f.toMutableList().also { it[which] = (ax + v) % 24 }
                        // v102: the pin stops where the pans would stand empty more than 4 h
                        var v = at.coerceIn(lo, hi); while (v - 0.25 >= lo && dNow.emptyHours(with(v))[which] > max(dNow.maxGapH, FeedDecision.ALARM_GAP_H)) v -= 0.25
                        moved = with(v)
                    }
                }
            }
        })) {
            val px = density; val pad = 14f * px; val w = size.width - 2 * pad
            val top = 52f * px; val h = 18f * px; val bot = top + h
            fun x(hour: Double) = pad + (s(hour) / 24).toFloat() * w
            /** hours [from] + [len] on the bar, round its end */
            fun part(from: Double, len: Double, col: Color, y: Float = top, high: Float = h) {
                if (len <= 1e-6) return
                val a = s(from); val b = min(24.0, a + len)
                drawRect(col, Offset(pad + (a / 24).toFloat() * w, y), Size(((b - a) / 24).toFloat() * w, high))
                if (a + len > 24) drawRect(col, Offset(pad, y), Size(((a + len - 24) / 24).toFloat() * w, high))
            }
            part(ax, 24.0, pr.copy(alpha = 0.32f))
            // what was seen: each pour until its pans were empty, the next pour, or now
            d.poured.forEachIndexed { k, (from, _) ->
                val until = listOfNotNull(if (k == 0) check?.tookH else d.seenEmptyOf(d.e).getOrNull(k)?.let { it - from }, d.poured.getOrNull(k + 1)?.let { it.first - from }, nowH?.let { it - from }?.takeIf { it > 0 }).minOrNull()
                if (until != null && (k < fed - 1 || d.seenEmptyOf(d.e).getOrNull(k) != null || nowH != null)) part(from, until, seen.copy(alpha = 0.75f))
            }
            // empty: up to each feeding, and after the last up to the first of the next day
            val ends = feeds + (feeds.first() + 24)
            val tomorrow = d.tomorrowFirst(o.feedings, feeds, gaps.last()).first
            // tomorrow's first feeding earlier than today's: fed again from there
            gaps.mapIndexed { k, g -> if (k == gaps.size - 1 && tomorrow < feeds.first()) max(0.0, g - (feeds.first() - tomorrow)) else g }.forEachIndexed { k, g -> if (g >= 0.5) part((if (k == gaps.size - 1) ends[k] - gaps.last() else ends[k] - g), g, if (g > limit) Red else Red.copy(alpha = 0.55f)) }
            // due and not loaded yet, its pans seen empty
            if (nowH != null && check?.tookH != null && fed == 1 && feeds.size > 1 && nowH > feeds[1]) part(feeds[1], nowH - feeds[1], Red)
            for (q in 0 until 24) if (q in d.hotHours) part(q.toDouble(), 1.0, Amber, bot + 3f * px, 4f * px)
                else if (q in d.sweetHours && !inZone(q.toDouble())) part(q.toDouble(), 1.0, Sweet, bot + 3f * px, 4f * px)
            // v111: the no-feed hours: a hatched window over the bar, taller than it
            d.noFeed?.let { z ->
                val y0 = top - 7f * px; val y1 = bot + 7f * px
                fun window(a: Double, b: Double) { val xa = pad + (a / 24).toFloat() * w; val xb = pad + (b / 24).toFloat() * w
                    drawRect(NoFeed.copy(alpha = 0.22f), Offset(xa, y0), Size(xb - xa, y1 - y0))
                    clipRect(xa, y0, xb, y1) { var q = xa - (y1 - y0); while (q < xb) { drawLine(NoFeed.copy(alpha = 0.75f), Offset(q, y1), Offset(q + (y1 - y0), y0), 1.2f * px); q += 7f * px } }
                    drawRect(NoFeed, Offset(xa, y0), Size(xb - xa, y1 - y0), style = Stroke(1.5f * px)) }
                val a = s(z.from); val b = a + (z.to - z.from)
                window(a, min(24.0, b)); if (b > 24) window(0.0, b - 24)
            }
            drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(pad, top), Size(w, h), CornerRadius(2f * px), style = Stroke(px))
            val p = android.graphics.Paint().apply { isAntiAlias = true; textSize = 12f * px; typeface = com.example.ui.theme.AppFonts.mono; textAlign = android.graphics.Paint.Align.CENTER; color = dim.toArgb() }
            val c = drawContext.canvas.nativeCanvas
            for (q in 0 until 24) if (q % 3 == 0) c.drawText(q.toString(), x(q.toDouble()), bot + 22f * px, p)
            // the first one's pans seen empty
            check?.emptyMin?.let { drawCircle(Color.Black, 6f * px, Offset(x(it / 60.0), top + h / 2)); drawCircle(seen, 6f * px, Offset(x(it / 60.0), top + h / 2), style = Stroke(2f * px)) }
            nowH?.let { n -> drawLine(Color.White, Offset(x(n), top - 5f * px), Offset(x(n), bot + 5f * px), 2f * px)
                p.color = Color.White.toArgb(); c.drawText("now", x(n), bot + 36f * px, p) }
            var lastX = -1e9f; var up = false
            feeds.forEachIndexed { k, f ->
                val xx = x(f); val done = k < fed; val col = if (done) seen else if (inZone(f)) Red else pr
                up = xx - lastX < 46f * px && !up; lastX = xx
                val cy = top - 12f * px
                drawLine(col, Offset(xx, cy), Offset(xx, bot), 2f * px)
                if (done || onTimes == null) drawCircle(col, 5f * px, Offset(xx, cy)) else { drawCircle(Color.White, 11f * px, Offset(xx, cy)); drawCircle(col, 7f * px, Offset(xx, cy)) }
                p.color = col.toArgb(); p.textSize = 13f * px
                c.drawText(hhmm(f), xx.coerceIn(pad + 8f * px, pad + w - 8f * px), cy - (if (up) 29f else 15f) * px, p)
            }
        }
        d.noFeed?.let { z -> Row(Modifier.padding(bottom = 4.dp).testTag("no_feed"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.width(18.dp).height(12.dp).background(NoFeed.copy(alpha = 0.4f)).border(1.dp, NoFeed))
            Text("No feed " + hhmm(z.from) + "–" + hhmm(z.to), style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = NoFeed, maxLines = 1, softWrap = false)
        } }
        KeyLine(*listOfNotNull(if (fed > 0) seen to "in pans" else null, pr.copy(alpha = 0.5f) to "expected", if (gaps.any { it >= 0.5 }) Red to "empty" else null,
            if (d.sweetHours.isNotEmpty()) Sweet to "at target" else null, if (d.hotHours.isNotEmpty()) Amber to "hot" else null).toTypedArray())
    }
}

/** The time (as the phone shows it: am/pm or 24 h) and the bags of a feeding; [note] says what the time means, and if it can be. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedCheckDialog(title: String, atH: Double, canNotEmpty: Boolean, canClear: Boolean, askBags: Boolean, bags: Double?, planBags: Double, mustBags: Boolean,
                            note: (Double) -> Pair<String, Boolean>, onPick: (String, Double?) -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val m0 = ((atH * 60).roundToInt() % 1440 + 1440) % 1440
    val state = rememberTimePickerState(m0 / 60, m0 % 60, is24Hour = android.text.format.DateFormat.is24HourFormat(ctx))
    var text by remember { mutableStateOf(bags?.let { Fmt.n(it, 1) } ?: "") }
    val typed = text.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it in 0.0..500.0 }
    // half bags, from the plan's number until one is entered
    fun step(by: Double) { text = Fmt.n((Math.round((typed ?: planBags) * 2) / 2.0 + (if (typed == null) 0.0 else by)).coerceAtLeast(0.5), 1) }
    /** the bags to save: null leaves what is there, 0 takes it out */
    fun out(): Double? = if (!askBags) null else if (text.isBlank()) (if (bags != null) 0.0 else null) else typed
    // a Dialog with a Surface (an AlertDialog never went idle under the screen tests, v88)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(16.dp)) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                if (askBags) Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { step(-0.5) }, modifier = Modifier.testTag("feedcheck_bags_less")) { Text("−", color = Color.White) }
                    OutlinedTextField(text, { t -> text = t.filter { it.isDigit() || it == '.' || it == ',' }.take(5) }, label = { Text("Bags") }, singleLine = true,
                        placeholder = { Text(Fmt.n(planBags, 1), color = kindColor(ValueKind.PREDICTED).copy(alpha = 0.6f)) }, isError = text.isNotBlank() && typed == null,
                        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont, color = Color.White),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.width(110.dp).testTag("feedcheck_bags_field"))
                    OutlinedButton(onClick = { step(0.5) }, modifier = Modifier.testTag("feedcheck_bags_more")) { Text("+", color = Color.White) }
                }
                TimePicker(state = state)
                val (says, can) = note(state.hour + state.minute / 60.0)
                Text(String.format("%02d:%02d", state.hour, state.minute) + (if (says.isEmpty()) "" else " · $says"), style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont),
                    color = if (can) kindColor(ValueKind.PRESENT) else Red, modifier = Modifier.align(Alignment.CenterHorizontally).testTag("feedcheck_note"))
                val ok = if (mustBags) typed != null && typed > 0 else text.isBlank() || typed != null
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (canNotEmpty) TextButton(onClick = { onPick("none", out()) }, enabled = ok, modifier = Modifier.testTag("feedcheck_not_empty")) { Text("Not empty") }
                    if (canClear) TextButton(onClick = { onPick("", null) }, modifier = Modifier.testTag("feedcheck_clear")) { Text("Clear") }
                    TextButton(onClick = { onPick(String.format("%02d:%02d", state.hour, state.minute), out()) }, enabled = ok && can, modifier = Modifier.testTag("feedcheck_save")) { Text("Save") }
                }
            }
        }
    }
}
