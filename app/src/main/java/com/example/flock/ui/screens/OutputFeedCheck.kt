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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.flock.data.firstEmpty
import com.example.flock.data.laterEmpties
import com.example.flock.data.loadedBags
import com.example.flock.ui.Fmt
import com.example.flock.ui.components.Stepper
import com.example.flock.ui.components.TimeStepper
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
    Row(Modifier.fillMaxWidth().border(1.5.dp, col, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 10.dp).testTag("next_feeding"),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Next feeding", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
            Text(if (at == null) "tomorrow" else if (late) "since " + hhmm(at) else "in " + hm(at - nowH), style = MaterialTheme.typography.labelLarge.copy(fontFamily = num),
                color = if (late) col else Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(if (late) "Now" else hhmm(at ?: d.tomorrowFirst(o.feedings, feeds, d.emptyHours(feeds).last()).first), style = MaterialTheme.typography.headlineMedium.copy(fontFamily = num),
                color = col, maxLines = 1, softWrap = false, modifier = Modifier.testTag("next_feeding_at"))
            if (bags != null) Text(Fmt.n(bags, 1) + " bags", style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = kindColor(ValueKind.PREDICTED),
                maxLines = 1, softWrap = false, modifier = Modifier.testTag("next_feeding_bags"))
        }
    }
}

/** what is being entered: feeding [k] loaded, or ([empty]) its pans empty */
private data class Edit(val k: Int, val empty: Boolean, /** v110: yesterday's last feeding */ val night: Boolean = false)

/**
 * v115: the day's feedings as one table (loaded, bags, empty) and under it the entry of one of them, always out, no popup:
 * − and + for the time and the bags, then Save. It stands at what comes next (the last feeding's pans, then the next feeding);
 * a tap on any cell moves it there. Green is entered, yellow is the plan's or expected.
 * v110: Empty on every feeding once it is loaded (the flock's eating speed is learned from them), yesterday's last on top until
 * the day's first is loaded. [onEmpty] gets the day, the feeding's time (null: the day's first) and the time; [onCheck] the first
 * feeding's (loaded, empty, bags); [onLater] a later one's (old time, new time, bags).
 */
@Composable
fun FeedingRows(d: OutputData, o: OutputData.FeedOption, nowH: Double?, onCheck: ((String?, String?, Double?) -> Unit)?, onLater: ((String?, String?, Double?) -> Unit)?,
                onEmpty: ((Int, String?, String) -> Unit)? = null) {
    val feeds = d.daySchedule(o.feedings).feeds; val fed = d.poured.size
    val gaps = remember(d, feeds) { d.emptyHours(feeds) }
    val limit = d.maxGapH + 0.25   // (the hours are in quarters)
    val wrong = d.emptyTooLate(d.e); val night = d.lastNight
    val seen = kindColor(ValueKind.PRESENT); val pr = kindColor(ValueKind.PREDICTED); val past = kindColor(ValueKind.EARLIER)
    fun canLoad(k: Int) = !d.isFuture && k <= fed && (if (k == 0) onCheck != null else onLater != null)
    fun canEmpty(k: Int) = k < fed && (if (k == 0) onCheck != null else onEmpty != null)
    fun emptyOf(k: Int) = if (k == 0) d.e.firstEmpty() else d.e.laterEmpties()[hhmm(d.poured[k].first)] ?: ""
    val nightShown = night != null && onEmpty != null && nowH != null && (night.third.isBlank() || fed == 0)
    // what comes next, on the day itself
    val next = when {
        nowH == null -> null
        wrong && canEmpty(0) -> Edit(0, true)
        nightShown && fed == 0 && night!!.third.isBlank() -> Edit(0, true, night = true)
        fed > 0 && canEmpty(fed - 1) && emptyOf(fed - 1).isBlank() -> Edit(fed - 1, true)
        fed < feeds.size && canLoad(fed) -> Edit(fed, false)
        else -> null
    }
    var picked by remember(d.day, d.e.feedLoadedAt, d.e.feedings, d.e.pansEmptyAt, night?.third) { mutableStateOf<Edit?>(null) }
    val at = picked ?: next
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("feed_times")) {
        FeedRow("", { HeadText("loaded") }, { HeadText("bags") }, { HeadText("empty") })
        if (nightShown) FeedRow("yesterday", { CellText(hhmm(night!!.first), past) }, { CellText(night!!.second?.let { Fmt.n(it, 1) } ?: "—", past) },
            { EmptyCell(night!!.third, false, null, "feed_night_empty", at?.night == true) { picked = Edit(0, true, night = true) } }, Modifier.testTag("feed_night"))
        for (k in 0 until max(feeds.size, fed)) {
            val done = k < fed
            val mine = at != null && !at.night && at.k == k
            val b = if (done) d.poured[k].second else d.bagsOf(k, feeds.size)
            val tap = if (canLoad(k)) Modifier.clickable { picked = Edit(k, false) } else Modifier
            val tag = if (k == 0) "feedcheck_loaded" else if (done) "feed_fed_$k" else "feed_load_$k"
            // v116: a feeding to come shows the pans its own bags take (● on, ○ off, one repeat); too few bags for the lines: red
            val pans = if (done || o.manual || b == null) null else d.panFor(b)
            FeedRow("${k + 1}",
                { CellText(hhmm(if (done) d.poured[k].first else feeds[k]), if (done) seen else pr, if (canLoad(k)) tap.testTag(tag) else tap, mine && !at!!.empty) },
                { CellText(b?.let { Fmt.n(it, 1) } ?: "—", if (done && b != null) seen else if (done) Color.White.copy(alpha = 0.6f) else pr,
                    if (k == 0 && done) tap.testTag("feedcheck_bags") else tap, mine && !at!!.empty,
                    sub = if (done || o.manual || b == null) null else pans?.let { panDots(it) } ?: "too few", subColor = if (pans == null) Red else pr, subTag = "feed_pans_$k") },
                { if (done) EmptyCell(emptyOf(k), k == 0 && wrong, if (k == fed - 1) d.pansOutH else null, if (k == 0) "feedcheck_empty" else "feed_empty_$k", mine && at!!.empty,
                    if (canEmpty(k)) { { picked = Edit(k, true) } } else null) })
            // only what is wrong is said: the bar under the table shows every hour the pans stand empty
            val g = gaps.getOrElse(k) { 0.0 }
            if (g > limit) GapText("⚠ pans empty " + Fmt.n(g, 1) + " h before it", "feed_gap_$k")
        }
        val g = gaps.lastOrNull() ?: 0.0
        if (g > limit) GapText("⚠ pans empty " + Fmt.n(g, 1) + " h before tomorrow", "feed_gap_after")
        // one more than planned
        if (fed > 0 && fed >= feeds.size && canLoad(fed)) Text("+ feeding", style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.padding(vertical = 4.dp).border(1.dp, Color.White.copy(alpha = if (at?.k == fed) 1f else 0.35f), RoundedCornerShape(10.dp))
                .clickable { picked = Edit(fed, false) }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("feed_load_$fed"))

        if (at != null) androidx.compose.runtime.key(at) {
            if (at.empty) {
                val from = if (at.night) night!!.first else d.poured[at.k].first
                val was = if (at.night) night!!.third else emptyOf(at.k)
                // hours from the feeding's midnight
                val now = nowH?.let { if (at.night) it + 24 else it }
                val after = if (at.night) d.poured.firstOrNull()?.first?.plus(24) else d.poured.getOrNull(at.k + 1)?.first
                val expected = if (at.night) d.pansOutNightH else if (at.k == fed - 1) d.pansOutH else null
                // an empty time that can't be (03:50 for 15:50) opens on the one it was meant to be
                val start = hourOf(was)?.let { if (wrong && at.k == 0 && !at.night) (it + 12) % 24 else it } ?: expected?.takeIf { now == null || it <= now } ?: now ?: from
                FeedEntry(if (at.night) "Yesterday's pans empty at" else "Feeding ${at.k + 1}, pans empty at", start, null, 0.0, was.isNotBlank(), true,
                    note = { h -> val took = ((h - from) % 24 + 24) % 24
                        when {
                            now != null && from + took > now + 0.02 -> "after now" to false
                            after != null && from + took > after + 0.02 -> "after the next one" to false
                            else -> "lasted " + hm(took) to true
                        } },
                    onSave = { t, _ ->
                        if (at.night) onEmpty?.invoke(d.day - 1, if (d.lastNightFirst) null else hhmm(from), t)
                        else if (at.k == 0) onCheck?.invoke(null, t, null)
                        else onEmpty?.invoke(d.day, hhmm(from), t)
                        picked = null
                    })
            } else {
                val first = at.k == 0; val was = d.poured.getOrNull(at.k)
                val plan = if (at.k < feeds.size) d.bagsOf(at.k, feeds.size) else o.bagsPerFeeding
                FeedEntry("Feeding ${at.k + 1}, loaded at", was?.first ?: nowH ?: feeds.getOrNull(at.k) ?: 8.0, was?.second, plan, was != null, false,
                    note = { h ->
                        when {
                            nowH != null && h > nowH + 0.02 -> "after now" to false
                            !first && d.loadedH?.let { h <= it } == true -> "before the first" to false
                            else -> "" to true
                        } },
                    onSave = { t, b ->
                        if (first) onCheck?.invoke(t, null, b) else onLater?.invoke(was?.first?.let { hhmm(it) }, t.ifBlank { null }, b)
                        picked = null
                    })
            }
        }
    }
}

@Composable
private fun GapText(t: String, tag: String) =
    Text(t, style = MaterialTheme.typography.labelLarge, color = Red, maxLines = 1, modifier = Modifier.padding(start = 10.dp, bottom = 4.dp).testTag(tag))

/** one line of the feedings' table: its name, then loaded, bags and empty in their columns */
@Composable
private fun FeedRow(name: String, loaded: @Composable () -> Unit, bags: @Composable () -> Unit, empty: @Composable () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false, modifier = Modifier.width(74.dp))
        Box(Modifier.weight(1f)) { loaded() }
        Box(Modifier.weight(0.8f)) { bags() }
        Box(Modifier.weight(1.2f)) { empty() }
    }
}

@Composable
private fun HeadText(t: String) = Text(t, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.6f), textAlign = TextAlign.Center, maxLines = 1,
    modifier = Modifier.fillMaxWidth())

/** one value of the table; [on]: the one being entered under it; [sub]: a small line under it (v116: the pans of a feeding to come) */
@Composable
private fun CellText(t: String, color: Color, modifier: Modifier = Modifier, on: Boolean = false, sub: String? = null, subColor: Color = color, subTag: String = "") =
    if (sub == null) Text(t, style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = color, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = if (on) 0.18f else 0f), RoundedCornerShape(8.dp)).then(modifier).padding(vertical = 10.dp))
    else Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = if (on) 0.18f else 0f), RoundedCornerShape(8.dp)).then(modifier).padding(vertical = if (sub == null) 10.dp else 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(t, style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = color, textAlign = TextAlign.Center, maxLines = 1, softWrap = false)
        if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium, color = subColor, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
            modifier = if (subTag.isEmpty()) Modifier else Modifier.testTag(subTag))
    }

/** v116: one repeat of a pan pattern: ● on, ○ off ("●●●○" = 3 on · 1 off) */
fun panDots(p: OutputData.PanPattern): String = "●".repeat(p.on.coerceIn(1, 6)) + "○".repeat(p.off.coerceIn(0, 6))

/**
 * v116: what is left of the day once feed is in: 1, 2 or 3 more feedings, the bags shared evenly, each with the pans it takes, the birds
 * a pan and the hours; red where the lines can't do it (too few bags for the birds' pans) or the pans would stand empty too long. A tap
 * picks it: the table, the next feeding and the pans follow.
 */
@Composable
fun RestPicker(d: OutputData, rest: List<OutputData.RestOption>, o: OutputData.FeedOption, onPick: (Int) -> Unit) {
    val num = com.example.ui.theme.NumberFont
    val pr = kindColor(ValueKind.PREDICTED)
    val dim = Color.White.copy(alpha = 0.6f)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("feed_rest"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Left today", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            Text(Fmt.n(d.restBags, 1) + " bags", style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = pr, maxLines = 1, softWrap = false,
                modifier = Modifier.testTag("feed_rest_bags"))
        }
        for (r in rest) {
            val on = !o.manual && o.feedings == d.poured.size + r.feedings
            val p = r.pattern
            val bad = p == null || r.gapOver
            Column(Modifier.fillMaxWidth().border(if (on) 2.dp else 1.dp, Color.White.copy(alpha = if (on) 1f else 0.35f), RoundedCornerShape(12.dp))
                .clickable { onPick(r.pick) }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("feed_rest_${r.feedings}")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${r.feedings} ×", style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = Color.White, maxLines = 1, softWrap = false, modifier = Modifier.width(44.dp))
                    Text(Fmt.n(r.each, 1), style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = pr, maxLines = 1, softWrap = false, modifier = Modifier.width(56.dp))
                    Text(p?.label?.lowercase() ?: "too few bags", style = MaterialTheme.typography.titleMedium.copy(fontFamily = num), color = if (p == null) Red else pr, maxLines = 1,
                        softWrap = false, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.hours.joinToString(" · ") { hhmm(it) }, style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = if (r.gapOver) Red else dim, maxLines = 1,
                        softWrap = false, modifier = Modifier.weight(1f))
                    val s = if (p == null) d.leastFeedingBags?.let { "needs " + Fmt.n(it, 1) } ?: ""
                        else Fmt.i(p.openPerLine * d.feederLines) + " pans · " + Fmt.i(p.birdsPerPan.roundToInt()) + " a pan"
                    Text(s, style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = if (p == null) Red else dim, maxLines = 1, softWrap = false)
                }
                if (r.gapOver && p != null) Text("⚠ pans empty too long", style = MaterialTheme.typography.labelLarge, color = Red, maxLines = 1)
            }
        }
    }
}

/** when the pans were seen empty ("", "none" or "HH:mm"), else the hour it is [expected] (yellow, ≈) */
@Composable
private fun EmptyCell(value: String, wrong: Boolean, expected: Double?, tag: String, on: Boolean, onClick: (() -> Unit)?) {
    val entered = value.isNotBlank()
    CellText(if (wrong) "⚠ $value" else if (value == "none") "not yet" else if (entered) value else if (expected != null) "≈ " + hhmm(expected) else "—",
        if (wrong) Red else if (entered) kindColor(ValueKind.PRESENT) else if (expected != null) kindColor(ValueKind.PREDICTED) else Color.White.copy(alpha = 0.6f),
        (if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).testTag(tag), on)
}

/**
 * v115: one feeding's entry, in the card: the time, the bags ([empty]: the time alone), what the time means, and Save. What stands
 * there is what is saved. The time follows the clock until it is moved.
 */
@Composable
private fun FeedEntry(title: String, atH: Double, bags: Double?, planBags: Double, entered: Boolean, empty: Boolean, note: (Double) -> Pair<String, Boolean>, onSave: (String, Double?) -> Unit) {
    var time by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf<Double?>(null) }
    val t = time ?: hhmm(atH)
    val b = typed ?: bags ?: (Math.round(planBags * 2) / 2.0).coerceAtLeast(0.5)
    val bNow by rememberUpdatedState(b)
    val (says, can) = note(if (time == null) ((atH % 24) + 24) % 24 else hourOf(t)!!)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(12.dp).testTag("feed_entry"),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            if (says.isNotEmpty()) Text(says, style = MaterialTheme.typography.labelLarge, color = if (can) kindColor(ValueKind.PRESENT) else Red, maxLines = 1, softWrap = false,
                modifier = Modifier.testTag("feedcheck_note"))
        }
        // one under the other: side by side they run into their buttons on a narrow phone or with large text
        TimeStepper(t, "time", "feedcheck_time", color = if (can) Color.White else Red) { time = it }
        // half bags
        if (!empty) Stepper(Fmt.n(b, 1), "bags", "feedcheck_bags_n", Modifier.fillMaxWidth()) { n ->
            val half = if (n > 0) floor(bNow * 2 + 1e-6) else ceil(bNow * 2 - 1e-6)
            typed = ((half + n) / 2).coerceIn(0.5, 500.0)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (entered) EntryButton("Remove", "feedcheck_clear", false, Modifier.weight(1f)) { onSave("", null) }
            if (empty) EntryButton("Not yet", "feedcheck_not_empty", false, Modifier.weight(1f)) { onSave("none", null) }
            EntryButton("Save", "feedcheck_save", true, Modifier.weight(1.6f), can) { onSave(t, if (empty) null else b) }
        }
    }
}

@Composable
private fun EntryButton(label: String, tag: String, main: Boolean, modifier: Modifier, ok: Boolean = true, go: () -> Unit) =
    Text(label, style = MaterialTheme.typography.titleSmall, color = if (main) Color.Black else Color.White, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        modifier = modifier.background(if (main) Color.White.copy(alpha = if (ok) 1f else 0.35f) else Color.Transparent, RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = if (main) 0f else 0.5f), RoundedCornerShape(10.dp)).clickable(enabled = ok, onClick = go).padding(vertical = 12.dp).testTag(tag))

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
