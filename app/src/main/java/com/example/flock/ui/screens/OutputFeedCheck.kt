package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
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

private val Red = Color(0xFFE8A0A0)   // v135: soft rose (was EF5350)
private val Amber = Color(0xFFE9C48A)   // v135: soft sand
private val Sweet = Color(0xFF4FC3F7)
/** v111: the hours no feed is given in */
private val NoFeed = Color(0xFFFF8A65)
private val Sky = Color(0xFF8EC6CA)
private val Ok = Color(0xFF8FD4B0)
/** v128: the calm palette of the feed bar: blue the feed expected, green seen, grey empty, amber only for what needs a look */
private val Calm = Color(0xFF7CB4F0)
private val Attn = Color(0xFFE9C48A)
private val Idle = Color(0xFF6B7178)
private fun hhmm(h: Double): String { val m = ((h * 60).roundToInt() % 1440 + 1440) % 1440; return String.format("%02d:%02d", m / 60, m % 60) }
/** v103: how long, in words ("7 h 20 m"): as "7:20 h" it read as a time of day */
/** v129: a duration as "20 h 40 m" for the other cards */
internal fun durText(h: Double): String = hm(h)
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
                onEmpty: ((Int, String?, String) -> Unit)? = null,
                /** v123: a feeding still to come set ahead: its number, hour and bags */ onPlan: ((Int, Double, Double) -> Unit)? = null) {
    val feeds = d.daySchedule(o.feedings).feeds; val fed = d.poured.size
    val gaps = remember(d, feeds) { d.gapsToTomorrow(o.feedings, feeds) }
    // v126: when every feeding should run out, the ones to come too
    val outs = remember(d, feeds) { d.emptyProjected(feeds) }
    val turns = remember(d, o, feeds) { d.turns(o, feeds) }
    val limit = d.maxGapH + 0.25   // (the hours are in quarters)
    val wrong = d.emptyTooLate(d.e); val night = d.lastNight
    val seen = kindColor(ValueKind.PRESENT); val pr = kindColor(ValueKind.PREDICTED); val past = kindColor(ValueKind.EARLIER)
    fun canLoad(k: Int) = !d.isFuture && k <= fed && (if (k == 0) onCheck != null else onLater != null)
    fun canEmpty(k: Int) = k < fed && (if (k == 0) onCheck != null else onEmpty != null)
    /** v123: a feeding still to come, today or a day ahead, can be set: its time and bags */
    fun canPlan(k: Int) = onPlan != null && k >= fed && k < feeds.size && (nowH != null || d.isFuture)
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
    // v142: under each feeding: how long it lasted (or will) and the wait to the next one
    fun footOf(k: Int): String? {
        val from = if (k < fed) d.poured[k].first else feeds.getOrNull(k) ?: return null
        val out = (if (k < fed) hourOf(emptyOf(k))?.let { e -> from - from % 24 + e + (if (e < from % 24) 24 else 0) } else null) ?: (if (k == fed - 1) d.pansOutH else null) ?: outs.getOrNull(k) ?: return null
        val took = out - from; if (took <= 0) return null
        val past = k < fed && emptyOf(k).let { it.isNotBlank() && it != "none" }
        val wait = gaps.getOrNull(k + 1)
        return listOfNotNull((if (past) "lasted " else "lasts ") + hm(took), wait?.takeIf { it >= 1.0 / 60 }?.let { "wait " + hm(it) }).joinToString(" · ")
    }
    var picked by remember(d.day, d.e.feedLoadedAt, d.e.feedings, d.e.pansEmptyAt, night?.third) { mutableStateOf<Edit?>(null) }
    val at = picked ?: next
    /** v142: the date of an hour [h] of the day [back] days from this one (hours past 24 are the next day): "Mon 21 Dec" */
    fun dayOf(back: Int, h: Double): String = runCatching { java.time.LocalDate.parse(d.e.date).plusDays(back + (h / 24).toLong())
        .format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)) }.getOrDefault("time")
    // v142 (asked 21 Dec): the entry opens under the feeding it is for, not under the list
    val entry: @Composable () -> Unit = { if (at != null) androidx.compose.runtime.key(at) {
            if (at.empty) {
                val from = if (at.night) night!!.first else d.poured[at.k].first
                val was = if (at.night) night!!.third else emptyOf(at.k)
                // hours from the feeding's midnight
                val now = nowH?.let { if (at.night) it + 24 else it }
                val after = if (at.night) d.poured.firstOrNull()?.first?.plus(24) else d.poured.getOrNull(at.k + 1)?.first
                val expected = if (at.night) d.pansOutNightH else if (at.k == fed - 1) d.pansOutH else null
                // an empty time that can't be (03:50 for 15:50) opens on the one it was meant to be
                val start = hourOf(was)?.let { if (wrong && at.k == 0 && !at.night) (it + 12) % 24 else it } ?: expected?.takeIf { now == null || it <= now } ?: now ?: from
                FeedEntry(if (at.night) "Last night, empty" else "Feeding ${at.k + 1} empty", start, null, 0.0, was.isNotBlank(), true, dayLabel = dayOf(if (at.night) -1 else 0, start),
                    note = { h -> val took = ((h - from) % 24 + 24) % 24
                        when {
                            now != null && from + took > now + 0.02 -> "after now" to false
                            after != null && from + took > after + 0.02 -> "after the next one" to false
                            else -> hm(took) to true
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
                val ahead = !canLoad(at.k)
                // v123: the hours it may be set to: an hour after the one before it, an hour before the one after it
                val lo = (if (at.k == 0) null else if (at.k - 1 < fed) d.poured[at.k - 1].first else feeds.getOrNull(at.k - 1))?.plus(com.example.flock.domain.FeedSplit.APART_H)
                val hi = feeds.getOrNull(at.k + 1)?.takeIf { at.k + 1 < feeds.size }?.minus(com.example.flock.domain.FeedSplit.APART_H)
                fun planNote(h: Double) = when {
                    lo != null && h < lo - 0.02 -> "too near feeding ${at.k}" to false
                    hi != null && h > hi + 0.02 -> "too near feeding ${at.k + 2}" to false
                    nowH != null && h <= nowH + 0.02 -> "before now" to false
                    else -> "planned" to true
                }
                FeedEntry(if (ahead) "Feeding ${at.k + 1} plan" else "Feeding ${at.k + 1} loaded",
                    was?.first ?: (if (ahead) feeds.getOrNull(at.k) else nowH) ?: feeds.getOrNull(at.k) ?: 8.0, was?.second, plan, was != null, false,
                    dayLabel = dayOf(0, was?.first ?: feeds.getOrNull(at.k) ?: 8.0),
                    toHeat = { h -> d.bagsUntilHeat(h) },
                    note = { h ->
                        when {
                            ahead -> planNote(h)
                            nowH != null && h > nowH + 0.02 && canPlan(at.k) -> planNote(h)
                            nowH != null && h > nowH + 0.02 -> "after now" to false
                            !first && d.loadedH?.let { h <= it } == true -> "before the first" to false
                            else -> "" to true
                        } },
                    onSave = { t, b ->
                        val h = hourOf(t)
                        if (h != null && canPlan(at.k) && (ahead || (nowH != null && h > nowH + 0.02))) onPlan?.invoke(at.k, h, b ?: plan)
                        else if (first) onCheck?.invoke(t, null, b) else onLater?.invoke(was?.first?.let { hhmm(it) }, t.ifBlank { null }, b)
                        picked = null
                    })
            }
        } }
    Column(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("feed_times")) {
        if (nightShown) FeedRow("yesterday", { CellText(hhmm(night!!.first), past) }, { CellText(night!!.second?.let { Fmt.n(it, 1) } ?: "—", past) },
            { EmptyCell(night!!.third, false, null, "feed_night_empty", at?.night == true) { picked = Edit(0, true, night = true) } }, Modifier.testTag("feed_night"), done = true)
        if (nightShown && at?.night == true) entry()
        for (k in 0 until max(feeds.size, fed)) {
            val done = k < fed
            val mine = at != null && !at.night && at.k == k
            val b = if (done) d.poured[k].second else d.bagsOf(k, feeds.size)
            val tap = if (canLoad(k) || canPlan(k)) Modifier.clickable { picked = Edit(k, false) } else Modifier
            val tag = if (k == 0) "feedcheck_loaded" else if (done) "feed_fed_$k" else "feed_load_$k"
            // v116: a feeding to come shows the pans its own bags take (● on, ○ off, one repeat); too few bags for the lines: red
            val pans = if (done || o.manual || b == null) null else d.panFor(b)
            FeedRow("${k + 1}",
                { CellText(hhmm(if (done) d.poured[k].first else feeds[k]), if (done) seen else pr, if (canLoad(k) || canPlan(k)) tap.testTag(tag) else tap, mine && !at!!.empty) },
                { CellText(b?.let { Fmt.n(it, 1) } ?: "—", if (done && b != null) seen else if (done) Color.White.copy(alpha = 0.6f) else pr,
                    if (k == 0 && done) tap.testTag("feedcheck_bags") else tap, mine && !at!!.empty,
                    sub = if (done || o.manual || b == null) null else pans?.let { panDots(it) } ?: "too few", subColor = if (pans == null) Red else pr, subTag = "feed_pans_$k") },
                { if (done) EmptyCell(emptyOf(k), k == 0 && wrong, if (k == fed - 1) d.pansOutH ?: outs.getOrNull(k) else outs.getOrNull(k), if (k == 0) "feedcheck_empty" else "feed_empty_$k", mine && at!!.empty,
                    if (canEmpty(k)) { { picked = Edit(k, true) } } else null)
                  else EmptyCell("", false, outs.getOrNull(k), "feed_out_$k", false, null) },
                done = done, foot = footOf(k), footColor = if ((gaps.getOrNull(k + 1) ?: 0.0) > limit) Red else Color.White.copy(alpha = 0.8f),
                state = feedState(d, k, nowH), stateTag = "feed_state_$k")
            // only what is wrong is said: the bar under the table shows every hour the pans stand empty
            val g = gaps.getOrElse(k) { 0.0 }
            if (at != null && !at.night && at.k == k) entry()
            if (g > limit) GapText("⚠ pans empty " + Fmt.n(g, 1) + " h before it", "feed_gap_$k")
            // v127: its feed gone before every bird of a pan had a turn
            turns.short.getOrNull(k)?.let { (last, need) -> GapText("⚠ empty in " + hm(last / 60) + " · turns " + hm(need / 60), "feed_turns_$k") }
        }
        val g = gaps.lastOrNull() ?: 0.0
        if (g > limit) GapText("⚠ pans empty " + Fmt.n(g, 1) + " h before tomorrow", "feed_gap_after")
        val allEmpty = gaps.sum()
        if (allEmpty > d.dayEmptyMostH + 0.25) GapText("⚠ pans empty " + Fmt.n(allEmpty, 1) + " h in the day", "feed_gap_day")
        // v138: birds without feed make less heat: a house under its target now is the worst time for empty pans
        if (nowH != null) d.houseDay?.getOrNull(nowH.toInt())?.let { h -> val under = (h.targetC ?: return@let) - h.houseC
            if (h.measured && under >= com.example.flock.notify.FarmAlarms.COOL_EMPTY_C && d.emptySince(nowH) != null)
                GapText("⚠ pans empty · house " + Fmt.n(under, 1) + " °C low", "feed_cold_empty") }
        if (turns.feedH != null && turns.needH != null && turns.feedH + 0.25 < turns.needH)
            GapText("⚠ feed in pans " + Fmt.n(turns.feedH, 1) + " h · turns " + Fmt.n(turns.needH, 1) + " h", "feed_turns_day")
        // one more than planned
        if (fed > 0 && fed >= feeds.size && canLoad(fed)) Text("+ feeding", style = MaterialTheme.typography.labelLarge, color = Color.White,
            modifier = Modifier.padding(vertical = 4.dp).border(1.dp, Color.White.copy(alpha = if (at?.k == fed) 1f else 0.35f), RoundedCornerShape(10.dp))
                .clickable { picked = Edit(fed, false) }.padding(horizontal = 14.dp, vertical = 10.dp).testTag("feed_load_$fed"))
        if (at != null && !at.night && at.k >= max(feeds.size, fed)) entry()


    }
}

@Composable
private fun GapText(t: String, tag: String) =
    Text(t, style = MaterialTheme.typography.labelLarge, color = Red, maxLines = 1, modifier = Modifier.padding(start = 10.dp, bottom = 4.dp).testTag(tag))

/**
 * v142: one feeding on the day's line (asked 21 Dec: simpler than the table): a dot on the rail, its hour, name and bags, then under it when
 * its pans run empty, how long it lasted and the wait to the next one. The rail is solid once loaded, dashed for what is to come.
 */
@Composable
private fun FeedRow(name: String, loaded: @Composable () -> Unit, bags: @Composable () -> Unit, empty: @Composable () -> Unit, modifier: Modifier = Modifier,
                    done: Boolean = false, foot: String? = null, footColor: Color = Color.White.copy(alpha = 0.8f),
                    /** v145: running / next / done, marked and tinted */ state: FeedState? = null, stateTag: String = "") {
    val rail = kindColor(ValueKind.PREDICTED)
    val running = state == FeedState.RUNNING
    val ring = if (!running) 0f else androidx.compose.animation.core.rememberInfiniteTransition(label = "ring").animateFloat(initialValue = 0f, targetValue = 1f, animationSpec =
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1400)), label = "ringR").value
    Row(modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min).background(state?.let { stateTint(it) } ?: Color.Transparent, RoundedCornerShape(10.dp)).padding(vertical = 2.dp)) {
        androidx.compose.foundation.Canvas(Modifier.width(22.dp).fillMaxHeight()) {
            val x = size.width / 2; val y = (if (state == FeedState.RUNNING || state == FeedState.NEXT) 52 else 22).dp.toPx(); val r = 6.dp.toPx(); val w = 2.5.dp.toPx()
            if (done) drawLine(rail, androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x, size.height), w)
            else drawLine(Color.White.copy(alpha = 0.35f), androidx.compose.ui.geometry.Offset(x, y), androidx.compose.ui.geometry.Offset(x, size.height), w,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            if (running) drawCircle(RunGreen.copy(alpha = 0.6f * (1f - ring)), r * (1f + 1.4f * ring), androidx.compose.ui.geometry.Offset(x, y))
            if (done) drawCircle(if (running) RunGreen else rail, r, androidx.compose.ui.geometry.Offset(x, y))
            else { drawCircle(Color.Black, r, androidx.compose.ui.geometry.Offset(x, y)); drawCircle(rail, r, androidx.compose.ui.geometry.Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(w)) }
        }
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            // v145: running / next on its own line over the feeding, so it is never cut on a narrow phone
            if (state == FeedState.RUNNING || state == FeedState.NEXT) Box(Modifier.padding(top = 6.dp, bottom = 2.dp)) { StateChip(state, stateTag) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(82.dp)) { loaded() }
                Row(Modifier.weight(1f).padding(start = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (name.toIntOrNull() != null) "Feeding $name" else name.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, softWrap = false)
                }
                Box(Modifier.width(70.dp)) { bags() }
                Text("bags", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("empty", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f), maxLines = 1, modifier = Modifier.width(52.dp).padding(start = 4.dp))
                Box(Modifier.width(96.dp)) { empty() }
                if (foot != null) Text(foot, style = MaterialTheme.typography.labelMedium, color = footColor, maxLines = 2,
                    modifier = Modifier.weight(1f).padding(start = 8.dp))
            }
        }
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
/**
 * v129: every feeding of the day with its own pans. v145 (asked 21 Dec): "Feeding N" as the title with its hour, the one running and the one
 * next marked and tinted, the pans under it; its bags stand in the split bar above and the feedings below, not again here.
 */
@Composable
fun FeedingPans(d: OutputData, n: Int, nowH: Double? = null) {
    val feeds = d.daySchedule(n).feeds; if (feeds.isEmpty()) return
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    val lines = kotlin.math.max(1, d.feederLines)
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).testTag("feeding_pans"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (k in 0 until n) {
            val done = k < d.poured.size
            val b = if (done) d.poured[k].second ?: d.bagsOf(k, n) else d.bagsOf(k, n)
            val p = d.panFor(b)
            val st = feedState(d, k, nowH)
            Column(Modifier.fillMaxWidth().background(stateTint(st), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 7.dp).testTag("feeding_pans_$k")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Feeding ${k + 1}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, softWrap = false)
                    Text("  " + hhmm(if (done) d.poured[k].first else feeds.getOrElse(k) { feeds.last() }), style = MaterialTheme.typography.titleSmall.copy(fontFamily = com.example.ui.theme.NumberFont),
                        color = if (done) Ok else Calm, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
                    StateChip(st, "feeding_state_$k")
                }
                Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (p == null) Text("too few bags for the lines", style = MaterialTheme.typography.labelLarge, color = Attn, maxLines = 1, modifier = Modifier.weight(1f))
                    else {
                        Text(panDots(p) + "  ", style = num, color = Calm, maxLines = 1, softWrap = false)
                        Text(p.label, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                        Text(Fmt.i(p.openPerLine * lines) + " pans", style = num, color = Color.White, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

/** v145: where a feeding stands today: its pans still being eaten from (running), the next to load, done, or later */
enum class FeedState { DONE, RUNNING, NEXT, LATER }
fun feedState(d: OutputData, k: Int, nowH: Double?): FeedState {
    val fed = d.poured.size
    if (nowH == null) return if (k < fed) FeedState.DONE else FeedState.LATER
    return when {
        k < fed - 1 -> FeedState.DONE
        k == fed - 1 -> (if (k == 0) d.e.firstEmpty() else d.e.laterEmpties()[hhmm(d.poured[k].first)] ?: "").let { if (it.isBlank()) FeedState.RUNNING else FeedState.DONE }
        k == fed -> FeedState.NEXT
        else -> FeedState.LATER
    }
}
private val RunGreen = Color(0xFF8FD4B0); private val NextBlue = Color(0xFF9EC3EA)
fun stateTint(st: FeedState): Color = when (st) { FeedState.RUNNING -> RunGreen.copy(alpha = 0.16f); FeedState.NEXT -> NextBlue.copy(alpha = 0.12f); else -> Color.Transparent }
/** running: a filled green pill with a beating dot; next: a blue outline; done: plain grey; later: nothing */
@Composable
fun StateChip(st: FeedState, tag: String) {
    when (st) {
        FeedState.RUNNING -> {
            val beat by androidx.compose.animation.core.rememberInfiniteTransition(label = "run").animateFloat(initialValue = 0.35f, targetValue = 1f, animationSpec =
                androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(800), androidx.compose.animation.core.RepeatMode.Reverse), label = "runDot")
            Row(Modifier.background(RunGreen, RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 3.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).graphicsLayer { alpha = beat }.background(Color(0xFF0F2E1E), androidx.compose.foundation.shape.CircleShape))
                Text("  running", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = Color(0xFF0F2E1E), maxLines = 1, softWrap = false)
            }
        }
        FeedState.NEXT -> Text("next", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = NextBlue, maxLines = 1, softWrap = false,
            modifier = Modifier.border(1.5.dp, NextBlue, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 3.dp).testTag(tag))
        FeedState.DONE -> Text("done", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f), maxLines = 1, softWrap = false,
            modifier = Modifier.padding(horizontal = 6.dp).testTag(tag))
        FeedState.LATER -> {}
    }
}

fun panDots(p: OutputData.PanPattern): String = "●".repeat(p.on.coerceIn(1, 6)) + "○".repeat(p.off.coerceIn(0, 6))

/**
 * v118: the day's bags split over the feedings still to come: one handle between each two (2 feedings one handle, 3 two, 4 three), even at
 * the start (the marks), dragged in half bags. Under each part: its bags and its pans (●●●○ = 3 on · 1 off), red when the lines can't feed
 * the birds with so few. Then what a line, a feeding and the day take, least to most. A feeding loaded keeps its bags; the rest is split.
 */
private val SplitDone = Color(0xFF8FD4B0)   // v135: split bar — loaded (sage)
private val SplitCalm = Color(0xFF9EC3EA)   // to come (soft blue)
private val SplitFew = Color(0xFFE8A0A0)    // too few for the lines (soft rose)

/** v134: the day's split once every feeding is loaded: one bar in the loaded parts, ★ ticks where the ideal split would cut it */
@Composable
private fun SplitLoaded(d: OutputData, n: Int) {
    val yours = (0 until n).map { d.bagsOf(it, n) }
    val total = yours.sum(); if (total <= 0) return
    val star = remember(d, n) { d.idealDay(d.poured.take(n).map { it.first })?.first?.takeIf { it.size == n } }
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    val green = Color(0xFF8FD4B0); val calm = Color(0xFF9EC3EA)
    fun bags(l: List<Double>) = l.joinToString(" | ") { Fmt.n(Math.round(it * 2) / 2.0, 1) }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("feed_split_loaded"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Split", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            Text(bags(yours), style = num, color = Color.White, maxLines = 1, softWrap = false)
            if (star != null) Text("   ★ " + bags(star), style = num, color = calm, maxLines = 1, softWrap = false)
        }
        Canvas(Modifier.fillMaxWidth().height(22.dp)) {
            val gap = 3.dp.toPx(); val h = 10.dp.toPx(); val y = (size.height - h) / 2
            var x = 0f
            yours.forEach { b ->
                val w = (size.width * (b / total)).toFloat()
                drawRoundRect(green.copy(alpha = 0.75f), Offset(x, y), Size(kotlin.math.max(0f, w - gap), h), androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2))
                x += w
            }
            if (star != null) {
                val st = star.sum().takeIf { it > 0 } ?: return@Canvas
                var c = 0.0
                star.dropLast(1).forEach { b -> c += b; val sx = (size.width * (c / st)).toFloat()
                    drawLine(calm, Offset(sx, 0f), Offset(sx, size.height), 2.dp.toPx()) }
            }
        }
    }
}

/** v137: the split bar's measures as they are now, for a drag under way */
private class SplitAt(val left: Double, val done: Double, val total: Double, val lo: Double, val hi: Double, val shares: List<Double>)

@Composable
fun SplitSlider(d: OutputData, n: Int, /** v137: the shares while the finger moves (half-bag steps) */ onMove: (List<Double>) -> Unit = {}, onSplit: (List<Double>?) -> Unit) {
    val m = d.poured.size.coerceAtMost(n)
    val k = n - m
    // v134: all loaded: the split stays in view, as loaded, with the ★ split marked on it
    if (k <= 0) { SplitLoaded(d, n); return }
    val num = com.example.ui.theme.NumberFont
    val pr = kindColor(ValueKind.PREDICTED)
    val shares0 = d.sharesFor(n)
    val planned = (m until n).map { d.bagsOf(it, n) }
    val left = planned.sum()
    val lines = kotlin.math.max(1, d.feederLines)
    val least = d.leastFeedingBags
    val most = d.lineMostBags * lines
    // v137: the finger's split leads until the page says the same (it may still be at an earlier step)
    var live by remember(d.day, n, m) { mutableStateOf<List<Double>?>(null) }
    var held by remember { mutableStateOf(-1) }   // v121: the handle under the finger: its two sides' bags shown over it
    var under by remember { mutableStateOf<Double?>(null) }   // where it is, bags to come before it
    LaunchedEffect(planned, live, held) { if (held < 0) live?.let { l ->
        if (l.zip(planned).any { (a, b) -> kotlin.math.abs(a - b) > 1e-6 }) kotlinx.coroutines.delay(SETTLE_MS); live = null } }
    val bags = live ?: planned
    val even = bags.all { kotlin.math.abs(it - left / k) < 0.26 }
    // v128: the plan's split (★): what each feeding needs until the next, the hot hours allowed for
    val sug = remember(d, n) { d.suggestedShares(n)?.let { s -> val rem = s.drop(m).sum(); if (rem <= 1e-9) null else s.drop(m).map { left * it / rem } } }
    val onSug = sug != null && bags.zip(sug).all { (a, b) -> kotlin.math.abs(a - b) < 0.26 }
    val bagsNow by rememberUpdatedState(bags)
    val splitNow by rememberUpdatedState(onSplit)
    val moveNow by rememberUpdatedState(onMove)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("feed_split"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (m > 0) "Split of the rest" else "Split", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            Text(Fmt.n(left, 1) + " bags", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = pr, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(end = 10.dp).testTag("feed_split_bags"))
            if (sug != null) Text("★ " + sug.joinToString(" | ") { Fmt.n(it, 1) }, style = MaterialTheme.typography.labelLarge.copy(fontFamily = num),
                color = if (onSug) pr.copy(alpha = 0.5f) else pr, maxLines = 1, softWrap = false,
                modifier = Modifier.padding(end = 8.dp).border(1.dp, pr.copy(alpha = if (onSug) 0.3f else 0.8f), RoundedCornerShape(10.dp))
                    .clickable(enabled = !onSug) { live = sug; val rem = 1.0 - shares0.take(m).sum(); splitNow(shares0.take(m) + sug.map { rem * it / left }) }
                    .padding(horizontal = 10.dp, vertical = 4.dp).testTag("feed_split_suggest"))
            if (k >= 2) Text("Even", style = MaterialTheme.typography.labelLarge, color = if (even) Color.White.copy(alpha = 0.45f) else Color.White, maxLines = 1,
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = if (even) 0.25f else 0.6f), RoundedCornerShape(10.dp))
                    .clickable(enabled = !even) {
                        // v129: the day starts at ★, so Even is saved as a split of its own
                        live = List(k) { left / k }; val rem = 1.0 - shares0.take(m).sum(); splitNow(shares0.take(m) + List(k) { rem / k }) }.padding(horizontal = 12.dp, vertical = 4.dp).testTag("feed_split_even"))
        }
        if (left > 0) {
            // v135: one calm bar for the whole day, always shown: the feedings loaded first (sage, fixed), then the ones to come (soft blue),
            // a handle between each two to come (none when one is left). Before, one feeding left drew no bar at all.
            val done = (0 until m).map { d.bagsOf(it, n) }
            val doneSum = done.sum()
            val total = doneSum + left
            // v124: the least one part may take (when the bags are too few for that, as even as they go). No most: a pour over a full
            // line waits in the hopper and runs on as the pans empty (before: held at a full line, so 27 bags in 2 moved only 13–14)
            val lo = kotlin.math.max(0.5, kotlin.math.min(least ?: 0.5, left / k))
            val hi = left
            val at by rememberUpdatedState(SplitAt(left, doneSum, total, lo, hi, shares0))
            Canvas(Modifier.ownLayer().fillMaxWidth().height(if (k >= 2) 62.dp else 36.dp).testTag("feed_split_bar").pointerInput(k, m) {
                if (k < 2) return@pointerInput
                val pad = 12.dp.toPx()
                // (read when a finger moves: the page works itself out again meanwhile, the drag goes on)
                fun shares(b: List<Double>): List<Double> { val rem = 1.0 - at.shares.take(m).sum(); return at.shares.take(m) + b.map { rem * it / at.left } }
                fun xOf(b: Double) = pad + ((at.done + b) / at.total).toFloat() * (size.width - 2 * pad)
                fun bOf(x: Float) = ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * at.total - at.done
                var idx = -1
                // v124: the parts under the finger kept here, so the end of a drag saves what was dragged (not the last drawn)
                var cur = bagsNow
                detectHorizontalDragGestures(onDragStart = { o ->
                    cur = bagsNow
                    val cum = bagsNow.runningReduce { a, b -> a + b }.dropLast(1)
                    idx = cum.indices.minByOrNull { kotlin.math.abs(xOf(cum[it]) - o.x) }?.takeIf { kotlin.math.abs(xOf(cum[it]) - o.x) < 36.dp.toPx() } ?: -1
                    held = idx
                }, onDragEnd = {
                    held = -1; under = null
                    if (idx >= 0) splitNow(shares(cur))
                    idx = -1
                }, onDragCancel = { if (idx >= 0) splitNow(shares(cur)); idx = -1; held = -1; under = null }) { ch, _ ->
                    if (idx < 0) return@detectHorizontalDragGestures
                    ch.consume()
                    val b = cur
                    val cum = b.runningReduce { a, c -> a + c }
                    val prev = if (idx == 0) 0.0 else cum[idx - 1]
                    val next = cum[idx + 1]
                    val min = kotlin.math.max(prev + at.lo, next - at.hi); val max = kotlin.math.min(next - at.lo, prev + at.hi).coerceAtLeast(min)
                    val raw = bOf(ch.position.x)
                    under = raw.coerceIn(min, max)
                    val c = (Math.round(raw * 2) / 2.0).coerceIn(min, max)
                    if (kotlin.math.abs(c - cum[idx]) > 1e-9) {
                        cur = b.toMutableList().also { it[idx] = c - prev; it[idx + 1] = next - c }
                        live = cur; moveNow(shares(cur))
                    }
                }
            }) {
                val pad = 12.dp.toPx()
                val w = size.width - 2 * pad
                val h = 24.dp.toPx(); val y0 = size.height - h - 6.dp.toPx(); val cy = y0 + h / 2
                val gap = 2.dp.toPx()
                fun xAt(b: Double) = pad + (b / total).toFloat() * w
                drawRoundRect(Color.White.copy(alpha = 0.06f), Offset(pad, y0), Size(w, h), CornerRadius(h / 2))
                val tp = android.graphics.Paint().apply { isAntiAlias = true; textSize = 14.dp.toPx(); typeface = com.example.ui.theme.AppFonts.mono }
                val nc = drawContext.canvas.nativeCanvas
                // every part as its own soft pill: loaded sage, to come soft blue, too few soft rose
                // v137: the edge is drawn at the finger, the bags beside it in half bags
                val drawn = under?.takeIf { held in 0 until k - 1 }?.let { u -> val b4 = bags.take(held).sum()
                    bags.toMutableList().also { it[held] = u - b4; it[held + 1] = bags[held] + bags[held + 1] - (u - b4) } } ?: bags
                val said = done + bags
                val parts = done.map { it to SplitDone } + drawn.map { b -> b to (if (least != null && b < least - 1e-6) SplitFew else SplitCalm) }
                var c0 = 0.0
                parts.forEachIndexed { j, (b, col) ->
                    val xa = xAt(c0) + (if (j == 0) 0f else gap / 2); val xb = xAt(c0 + b) - (if (j == parts.size - 1) 0f else gap / 2)
                    val bw = xb - xa
                    if (bw > 0) drawRoundRect(col.copy(alpha = if (j < m) 0.55f else 0.80f), Offset(xa, y0), Size(bw, h), CornerRadius(h / 2))
                    // v124: the part over a full line (what waits in the hopper) lightly striped
                    if (j >= m && col == SplitCalm && b > most + 1e-6 && bw > 0) {
                        val ow = ((b - most) / total).toFloat() * w; val ox = if (j == m) xa else xb - ow
                        val st = 6.dp.toPx(); var sx = ox - h
                        clipRect(ox, y0, ox + ow, y0 + h) { while (sx < ox + ow) { drawLine(Color.Black.copy(alpha = 0.18f), Offset(sx, y0 + h), Offset(sx + h, y0), 1.5.dp.toPx()); sx += st } }
                    }
                    val t = Fmt.n(said[j], 1); val tw = tp.measureText(t)
                    if (tw + 10.dp.toPx() < bw) {
                        tp.color = Color.Black.copy(alpha = 0.8f).toArgb()
                        nc.drawText(t, xa + (bw - tw) / 2, cy + tp.textSize / 3, tp)
                    }
                    c0 += b
                }
                // the even marks over the feedings to come; the plan's (★) as soft dots over the whole day
                if (k >= 2) for (i in 1 until k) { val ex = xAt(doneSum + left * i / k)
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(ex, y0 - 6.dp.toPx()), Offset(ex, y0 - 2.dp.toPx()), 1.5.dp.toPx()) }
                sug?.let { s -> var cs = doneSum; for (i in 0 until k - 1) { cs += s[i]
                    drawCircle(SplitCalm, 3.5.dp.toPx(), Offset(xAt(cs), y0 - 10.dp.toPx())) } }
                // the handles: thin white pills; the one held shows its two sides over it
                var c = doneSum
                for (i in 0 until k - 1) { c += drawn[i]; val hx = xAt(c)
                    drawRoundRect(Color.Black.copy(alpha = 0.6f), Offset(hx - 4.dp.toPx(), y0 - 4.dp.toPx()), Size(8.dp.toPx(), h + 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                    drawRoundRect(Color.White, Offset(hx - 2.dp.toPx(), y0 - 3.dp.toPx()), Size(4.dp.toPx(), h + 6.dp.toPx()), CornerRadius(2.dp.toPx()))
                    if (i == held) {
                        val t = Fmt.n(bags[i], 1) + " | " + Fmt.n(bags[i + 1], 1); tp.textSize = 13.dp.toPx(); val tw = tp.measureText(t)
                        val bx = (hx - tw / 2 - 6.dp.toPx()).coerceIn(0f, size.width - tw - 12.dp.toPx())
                        drawRoundRect(Color.White, Offset(bx, 0f), Size(tw + 12.dp.toPx(), 18.dp.toPx()), CornerRadius(6.dp.toPx()))
                        tp.color = Color.Black.toArgb(); nc.drawText(t, bx + 6.dp.toPx(), 13.5f.dp.toPx(), tp); tp.textSize = 14.dp.toPx()
                    }
                }
            }
        }
        // each feeding to come: its bags and its pans
        Row(Modifier.fillMaxWidth()) {
            bags.forEachIndexed { j, b ->
                val pat = d.panFor(b)
                Column(Modifier.weight(kotlin.math.max(b, left * 0.2 / k).toFloat().coerceAtLeast(0.01f)),
                    horizontalAlignment = if (k == 1) Alignment.Start else if (j == 0) Alignment.Start else if (j == k - 1) Alignment.End else Alignment.CenterHorizontally) {
                    // v145: no lone number or dots under the bar (the bags are in the bar, each feeding's pans follow); only what is short
                    Text(if (pat == null) "too few" else "", style = MaterialTheme.typography.labelLarge.copy(fontFamily = num), color = Red,
                        maxLines = 1, softWrap = false, modifier = Modifier.testTag("feed_split_pans_$j"))
                    if (b > most + 1e-6) Text("+" + Fmt.n(b - most, 1) + " hopper", style = MaterialTheme.typography.labelMedium.copy(fontFamily = num), color = pr,
                        maxLines = 1, softWrap = false, modifier = Modifier.testTag("feed_split_hopper_$j"))
                }
            }
        }
        // least to most: a line, a feeding, the day at this many feedings
        val dim = Color.White.copy(alpha = 0.85f)
        val lst = least
        Row(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("feed_split_range")) {
            for ((name, mul) in listOf("a line" to 1.0 / lines, "a feeding" to 1.0, "the day" to n.toDouble())) {
                Column(Modifier.weight(1f), horizontalAlignment = if (mul == 1.0 / lines) Alignment.Start else if (mul == 1.0) Alignment.CenterHorizontally else Alignment.End) {
                    Text(name, style = MaterialTheme.typography.labelLarge, color = dim, maxLines = 1, softWrap = false)
                    Text((lst?.let { Fmt.n(it * mul, 1) } ?: "—") + "–" + Fmt.n(most * mul, 1), style = MaterialTheme.typography.labelLarge.copy(fontFamily = num),
                        color = Color.White, maxLines = 1, softWrap = false)
                }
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
private fun FeedEntry(title: String, atH: Double, bags: Double?, planBags: Double, entered: Boolean, empty: Boolean, note: (Double) -> Pair<String, Boolean>,
                      /** v129: the bags that last from the hour given to the heat: (the heat's hour, bags) */ toHeat: ((Double) -> Pair<Double, Double>?)? = null,
                      /** v142: the day it is for, by its date ("Mon 21 Dec"), not "time" */ dayLabel: String = "time",
                      onSave: (String, Double?) -> Unit) {
    var time by remember { mutableStateOf<String?>(null) }
    var typed by remember { mutableStateOf<Double?>(null) }
    val t = time ?: hhmm(atH)
    val b = typed ?: bags ?: (Math.round(planBags * 2) / 2.0).coerceAtLeast(0.5)
    val bNow by rememberUpdatedState(b)
    val hNow = if (time == null) ((atH % 24) + 24) % 24 else hourOf(t)!!
    val (says, can) = note(hNow)
    // v129: a warning never blocks: it is asked in a popup, and the farm may save anyway
    var asking by remember { mutableStateOf(false) }
    if (asking) androidx.compose.material3.AlertDialog(onDismissRequest = { asking = false },
        title = { Text("⚠ " + says, color = Color.White) },
        text = { Text(t + (if (empty) "" else " · " + Fmt.n(b, 1) + " bags"), color = Color.White.copy(alpha = 0.8f)) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { asking = false; onSave(t, if (empty) null else b) }, modifier = Modifier.testTag("feedcheck_save_anyway")) { Text("Save anyway") } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { asking = false }, modifier = Modifier.testTag("feedcheck_back")) { Text("Back") } },
        containerColor = Color(0xFF1C1F24))
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(12.dp).testTag("feed_entry"),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
            if (says.isNotEmpty()) Text(says, style = MaterialTheme.typography.labelLarge, color = if (!can) Attn else if (says == "planned") kindColor(ValueKind.PREDICTED) else kindColor(ValueKind.PRESENT), maxLines = 1, softWrap = false,
                modifier = Modifier.testTag("feedcheck_note"))
        }
        // one under the other: side by side they run into their buttons on a narrow phone or with large text
        TimeStepper(t, dayLabel, "feedcheck_time", color = if (can) Color.White else Attn, dialOpen = true) { time = it }
        // half bags
        if (!empty) Stepper(Fmt.n(b, 1), "bags", "feedcheck_bags_n", Modifier.fillMaxWidth()) { n ->
            val half = if (n > 0) floor(bNow * 2 + 1e-6) else ceil(bNow * 2 - 1e-6)
            typed = ((half + n) / 2).coerceIn(0.5, 500.0)
        }
        // v129: the bags that keep feed in the pans from this hour until the heat starts (feed already in the hopper not counted)
        if (!empty) toHeat?.invoke(hNow)?.let { (heatH, need) -> val half = (ceil(need * 2 - 1e-6) / 2).coerceAtLeast(0.5)
            Text("to " + hhmm(heatH) + " heat · " + Fmt.n(half, 1) + " bags", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                color = Calm, maxLines = 1, softWrap = false,
                modifier = Modifier.border(1.dp, Calm.copy(alpha = 0.6f), RoundedCornerShape(10.dp)).clickable { typed = half }
                    .padding(horizontal = 12.dp, vertical = 6.dp).testTag("feedcheck_to_heat")) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (entered) EntryButton("Remove", "feedcheck_clear", false, Modifier.weight(1f)) { onSave("", null) }
            if (empty) EntryButton("Not yet", "feedcheck_not_empty", false, Modifier.weight(1f)) { onSave("none", null) }
            EntryButton("Save", "feedcheck_save", true, Modifier.weight(1.6f)) { if (can) onSave(t, if (empty) null else b) else asking = true }
        }
    }
}

@Composable
private fun EntryButton(label: String, tag: String, main: Boolean, modifier: Modifier, ok: Boolean = true, go: () -> Unit) =
    Text(label, style = MaterialTheme.typography.titleSmall, color = if (main) Color.Black else Color.White, textAlign = TextAlign.Center, maxLines = 1, softWrap = false,
        modifier = modifier.background(if (main) Color.White.copy(alpha = if (ok) 1f else 0.35f) else Color.Transparent, RoundedCornerShape(10.dp))
            .border(1.dp, Color.White.copy(alpha = if (main) 0f else 0.5f), RoundedCornerShape(10.dp)).clickable(enabled = ok, onClick = go).padding(vertical = 12.dp).testTag(tag))

/** v128: one stretch of the feed bar: its colour, name, HH:mm–HH:mm and how long */
@Composable
private fun StretchRow(col: Color, name: String, from: Double, to: Double, tag: String, strong: Boolean = false, dashed: Boolean = false,
                       /** v129: the same stretch on the ★ day, when it is 10 min or more off */ ideal: Pair<Double, Double>? = null) {
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    Row(Modifier.fillMaxWidth().testTag(tag), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(14.dp).height(10.dp).then(if (dashed) Modifier.border(1.dp, col) else Modifier.background(col)))
        Text(name, style = MaterialTheme.typography.labelLarge, color = if (strong) col else Color.White, maxLines = 1, modifier = Modifier.padding(start = 8.dp).weight(1f))
        Text(hhmm(from) + "–" + hhmm(to), style = num, color = Color.White.copy(alpha = 0.85f), maxLines = 1, softWrap = false)
        Text(hm(to - from), style = num, color = if (strong) col else Color.White, maxLines = 1, softWrap = false, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
    }
    ideal?.let { (a, b) ->
        Row(Modifier.fillMaxWidth().testTag(tag + "_ideal"), verticalAlignment = Alignment.CenterVertically) {
            Text("★", style = num, color = Calm, modifier = Modifier.padding(start = 22.dp).weight(1f))
            Text(hhmm(a) + "–" + hhmm(b), style = num, color = Calm, maxLines = 1, softWrap = false)
            Text(hm(b - a), style = num, color = Calm, maxLines = 1, softWrap = false, textAlign = TextAlign.End, modifier = Modifier.width(92.dp))
        }
    }
}

/**
 * v128: the day's heat under the feed bar, on the same hours: the house (white; dashed when worked out, not read), outside (sky),
 * the target range (green), and the line these birds pant at (amber; it falls as they grow, and with humid air).
 */
@Composable
private fun HeatStrip(d: OutputData, ax: Double) {
    val hs = d.heatHours.filter { it.houseC != null || it.outC != null }
    if (hs.isEmpty()) return
    val vals = d.heatHours.flatMap { listOfNotNull(it.houseC, it.outC, it.lo, it.hi, it.hotC) }
    val yLo = floor(vals.min() - 1); val yHi = ceil(vals.max() + 1)
    val hot = d.heatHours.mapNotNull { it.hotC }
    val measured = d.heatHours.any { it.measured }
    Canvas(Modifier.fillMaxWidth().height(96.dp).testTag("heat_strip")) {
        val px = density; val pad = 14f * px; val w = size.width - 2 * pad; val top = 6f * px; val hh = size.height - 22f * px
        fun x(h: Double) = pad + (((h - ax) % 24 + 24) % 24 / 24).toFloat() * w
        fun y(c: Double) = top + ((yHi - c) / (yHi - yLo)).toFloat() * hh
        fun line(get: (OutputData.HeatHour) -> Double?, col: Color, dash: Boolean, width: Float) {
            val pts = (0..24).mapNotNull { k -> val h = (ax.toInt() + k) % 24; d.heatHours.getOrNull(h)?.let(get)?.let { Offset(pad + k / 24f * w, y(it)) } }
            val path = androidx.compose.ui.graphics.Path(); pts.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
            drawPath(path, col, style = Stroke(width * px, pathEffect = if (dash) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f * px, 4f * px)) else null))
        }
        // the target range as a band
        val band = androidx.compose.ui.graphics.Path()
        (0..24).forEach { k -> val r = d.heatHours[(ax.toInt() + k) % 24]; val xx = pad + k / 24f * w; if (k == 0) band.moveTo(xx, y(r.hi)) else band.lineTo(xx, y(r.hi)) }
        (24 downTo 0).forEach { k -> val r = d.heatHours[(ax.toInt() + k) % 24]; band.lineTo(pad + k / 24f * w, y(r.lo)) }
        band.close(); drawPath(band, Ok.copy(alpha = 0.22f))
        line({ it.hotC }, Attn, true, 1.6f)
        line({ it.outC }, Calm.copy(alpha = 0.8f), false, 1.4f)
        line({ it.houseC }, Color.White, !measured, 2f)
        val p = android.graphics.Paint().apply { isAntiAlias = true; textSize = 11f * px; typeface = com.example.ui.theme.AppFonts.mono; color = Color.White.copy(alpha = 0.6f).toArgb() }
        val c = drawContext.canvas.nativeCanvas
        c.drawText(Fmt.i(yHi.roundToInt()) + "°", 0f, top + 10f * px, p); c.drawText(Fmt.i(yLo.roundToInt()) + "°", 0f, top + hh, p)
    }
    KeyLine(*listOfNotNull(Color.White to (if (measured) "house" else "house ≈"), if (d.heatHours.any { it.outC != null }) Calm to "outside" else null, Ok to "target",
        if (hot.isNotEmpty()) Attn to ("hot ≥ " + Fmt.n(hot.min(), 1) + "°") else null).toTypedArray())
}

/**
 * v131: the day as the bags left in the pans, hour by hour: green as loaded, blue as expected, the ★ split dashed; the pans empty on
 * the zero line (grey to the limit, amber past it), the house hot as a band, the feedings as pins that only show. A finger reads the hour.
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
    // v129: the ★ day at the same hours (the night-first split, nothing entered counted), drawn over yours
    val ideal = remember(d, feeds) { d.idealDay(feeds) }
    val yourBags = remember(d, feeds) { feeds.indices.map { d.bagsOf(it, feeds.size) } }
    val setNow by rememberUpdatedState(onTimes)
    val feedsNow by rememberUpdatedState(feeds)
    val dNow by rememberUpdatedState(d)
    // the bar starts at 5 (or at an earlier first feeding) and runs 24 h
    val ax = remember(d.day, plan.feeds) { floor(min(plan.feeds.first(), 5.0)) }
    /** v129: the hour under the finger, hours from the bar's start (null: none) */
    var cursor by remember(d.day) { mutableStateOf<Double?>(null) }
    fun s(h: Double) = ((h - ax) % 24 + 24) % 24
    /** the times to keep for the days to come: those poured as the farm usually has them, not today's */
    fun kept(): List<Double> { val f = feedsNow; val p = d.pinnedTimes(f.size)
        val l = f.mapIndexed { k, h -> if (k >= fed) h else p?.get(k) ?: if (k == 0) d.firstH else h }
        return if (l.zipWithNext().all { (a, b) -> b > a }) l else f }
    val check = d.checkOf(d.e)
    fun inZone(h: Double) = d.noFeed?.let { h % 24 >= it.from && h % 24 < it.to - 1e-6 } == true
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).testTag("day_plan")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Feed in the pans", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
            if (onTimes != null && d.pinnedTimes(o.feedings) != null) Text("★ " + d.daySchedule(o.feedings, own = false).feeds.drop(fed).joinToString(" · ") { hhmm(it) }.ifBlank { "plan" },
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = pr, maxLines = 1, softWrap = false,
                modifier = Modifier.border(1.dp, pr.copy(alpha = 0.6f), RoundedCornerShape(8.dp)).clickable { onTimes(null) }.padding(horizontal = 10.dp, vertical = 5.dp).testTag("feed_times_plan"))
        }
        // v129: the ideal split and yours, side by side
        ideal?.let { (ib, _) ->
            val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
            fun bags(l: List<Double>) = l.joinToString(" | ") { Fmt.n(Math.round(it * 2) / 2.0, 1) }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp).testTag("split_ideal_yours"), verticalAlignment = Alignment.CenterVertically) {
                Text("★ " + bags(ib), style = num, color = Calm, maxLines = 1, softWrap = false)
                Text("   yours " + yourBags.joinToString(" | ") { Fmt.n(it, 1) }, style = num, color = Color.White, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
            }
        }
        // v128: every stretch of the day with its time range and how long: feed in the pans, empty, no feed
        val ends = feeds + (feeds.first() + 24)
        val gs = remember(d, feeds) { d.gapsToTomorrow(o.feedings, feeds) }
        // v129: how long the pans may stand empty there: the heat's window in the hot hours, the cool hours' limit otherwise (research 17 Dec)
        fun hot(a: Double, b: Double) = d.noFeed?.let { z -> val m = ((a + b) / 2) % 24; m >= z.from - 0.5 && m < z.to + 0.5 } == true ||
            ((a.toInt())..(b.toInt())).count { (it % 24) in d.hotHours } * 2 > (b - a + 1).toInt()
        fun allowed(a: Double, b: Double) = if (hot(a, b)) d.maxGapH else com.example.flock.domain.FeedSplit.maxGapH(d.day, false)
        data class Stretch(val name: String, val from: Double, val to: Double, val feed: Boolean)
        val mine = buildList {
            feeds.forEachIndexed { k, f -> val g = if (k + 1 < gs.size - 1) gs[k + 1] else gs.last(); val until = ends[k + 1] - (if (g >= 0.25) g else 0.0)
                add(Stretch("Feeding ${k + 1}", f, until, true)); if (g >= 0.25) add(Stretch("Empty", until, until + g, false)) } }
        val star = ideal?.second?.let { ig -> buildList {
            feeds.forEachIndexed { k, f -> val g = ig.getOrElse(k + 1) { 0.0 }; val until = ends[k + 1] - g
                add(Stretch("feeding ${k + 1}", f, until, true)); if (g >= 0.25) add(Stretch("empty", until, until + g, false)) } } }
        // v131: the bags left in the pans through the day, every 5 min: each feeding from its pour (with what was still in) to its end
        val rate = d.pansRate
        fun curve(bags: List<Double>, untils: List<Double>): List<List<Pair<Double, Double>>> {
            var carry = 0.0
            return feeds.indices.map { k ->
                val f = feeds[k]; val u = max(f, untils[k]); val l0 = carry + bags.getOrElse(k) { 0.0 }
                val early = u < ends[k + 1] - 1e-6
                val tot = com.example.flock.domain.FeedSplit.eaten(f, u, rate).takeIf { it > 1e-9 }
                val pts = ArrayList<Pair<Double, Double>>(); var t = f
                while (true) { val tt = min(t, u); val e = com.example.flock.domain.FeedSplit.eaten(f, tt, rate)
                    pts.add(tt to (if (early && tot != null) l0 * (1 - e / tot) else max(0.0, l0 - e)).coerceAtLeast(0.0))
                    if (tt >= u - 1e-9) break; t += 1.0 / 12 }
                carry = if (early) 0.0 else pts.last().second
                pts
            }
        }
        val myUntil = feeds.indices.map { k -> mine.filter { it.feed }[k].to }
        val myCurve = remember(d, feeds, gs) { curve(yourBags, myUntil) }
        val starUntil = ideal?.second?.let { ig -> feeds.indices.map { k -> val g = ig.getOrElse(k + 1) { 0.0 }; ends[k + 1] - (if (g >= 0.25) g else 0.0) } }
        val starCurve = remember(d, feeds) { ideal?.let { (ib, _) -> starUntil?.let { curve(ib, it) } } }
        /** what was seen: a feeding poured, to its Empty (or the next pour); the one still in, to now */
        val seenEnd = d.seenEmptyOf(d.e)
        fun factTo(k: Int): Double? = if (k >= fed) null else if (k < fed - 1 || seenEnd.getOrNull(k) != null) Double.MAX_VALUE else nowH
        fun leftAt(c: List<List<Pair<Double, Double>>>?, h: Double): Pair<Int, Double>? {
            c ?: return null
            c.forEachIndexed { k, pts -> for (hh in listOf(h, h + 24, h - 24)) if (pts.size > 1 && hh >= pts.first().first - 1e-6 && hh <= pts.last().first + 1e-6) {
                val j = pts.indexOfFirst { it.first >= hh }.coerceAtLeast(1); val (a, la) = pts[j - 1]; val (b, lb) = pts[j]
                return k to (if (b - a < 1e-9) lb else la + (lb - la) * (hh - a) / (b - a)) } }
            return null
        }
        val yTop = remember(myCurve, starCurve) { val m = (myCurve + (starCurve ?: emptyList())).flatten().maxOfOrNull { it.second } ?: 1.0
            max(2.0, kotlin.math.ceil(m / 2) * 2) }
        // v131 (asked 18 Dec): the bags left in the pans as a line over the day, the pins only show and follow the entries; a finger reads the hour
        Canvas(Modifier.ownLayer().fillMaxWidth().height(196.dp).testTag("feed_pins").pointerInput(d.day, ax) {
            val pad = 14f * density; val w = size.width - 2 * pad
            fun at(x: Float) = (((x - pad) / w).coerceIn(0f, 1f) * 24.0 * 12).roundToInt() / 12.0
            detectHorizontalDragGestures(onDragStart = { p -> cursor = at(p.x) }, onDragEnd = { }, onDragCancel = { }) { ch, _ -> ch.consume(); cursor = at(ch.position.x) }
        }.pointerInput(d.day, ax) {
            val pad = 14f * density; val w = size.width - 2 * pad
            detectTapGestures(onTap = { p: Offset -> cursor = (((p.x - pad) / w).coerceIn(0f, 1f) * 24.0 * 12).roundToInt() / 12.0 })
        }) {
            val px = density; val pad = 14f * px; val w = size.width - 2 * pad
            val top = 40f * px; val bot = 150f * px; val ph = bot - top
            fun x(hour: Double) = pad + (s(hour) / 24).toFloat() * w
            fun y(bags: Double) = bot - (bags / yTop).toFloat().coerceIn(0f, 1.05f) * ph
            fun xs(a: Double, b: Double, f: (Float, Float) -> Unit) { val sa = s(a); val sb = sa + (b - a)
                f(pad + (sa / 24).toFloat() * w, pad + (min(24.0, sb) / 24).toFloat() * w); if (sb > 24) f(pad, pad + ((sb - 24) / 24).toFloat() * w) }
            val p = android.graphics.Paint().apply { isAntiAlias = true; textSize = 11f * px; typeface = com.example.ui.theme.AppFonts.mono; color = dim.toArgb() }
            val c = drawContext.canvas.nativeCanvas
            // the house hot: a faint amber band over the plot, the no-feed hours outlined
            for (q in d.hotHours) xs(q.toDouble(), q + 1.0) { a, b -> drawRect(Attn.copy(alpha = 0.13f), Offset(a, top), Size(b - a, ph)) }
            d.noFeed?.let { z -> xs(z.from, z.to) { a, b -> drawRect(Attn.copy(alpha = 0.8f), Offset(a, top - 4f * px), Size(b - a, ph + 4f * px),
                style = Stroke(1.2f * px, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f * px, 3f * px)))) } }
            // bags grid
            val step = if (yTop > 12) 4.0 else 2.0
            var g = 0.0; while (g <= yTop + 1e-6) { drawLine(Color.White.copy(alpha = if (g == 0.0) 0.45f else 0.1f), Offset(pad, y(g)), Offset(pad + w, y(g)), px)
                if (g > 0) c.drawText(Fmt.i(g.roundToInt()), 0f, y(g) - 2f * px, p); g += step }
            /** one feeding's line: [pts] from [a] to [b] (hours), filled to zero when [fill] */
            fun trace(pts: List<Pair<Double, Double>>, a: Double, b: Double, col: Color, width: Float, fill: Float, dash: Boolean) {
                val q = pts.filter { it.first >= a - 1e-6 && it.first <= b + 1e-6 }; if (q.size < 2) return
                var path = androidx.compose.ui.graphics.Path(); var area = androidx.compose.ui.graphics.Path(); var lastS = -1.0; var first = 0.0
                fun flush(endX: Float) { if (fill > 0) { area.lineTo(endX, bot); area.close(); drawPath(area, col.copy(alpha = fill)) }
                    drawPath(path, col, style = Stroke(width * px, pathEffect = if (dash) androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f * px, 4f * px)) else null)) }
                q.forEachIndexed { i, (h, l) -> val sh = s(h); val xx = pad + (sh / 24).toFloat() * w; val yy = y(l)
                    if (i == 0 || sh < lastS - 1e-6) { if (i > 0) flush(pad + w)
                        path = androidx.compose.ui.graphics.Path(); area = androidx.compose.ui.graphics.Path()
                        val x0 = if (i == 0) xx else pad; path.moveTo(x0, yy); area.moveTo(x0, bot); area.lineTo(x0, yy) }
                    path.lineTo(xx, yy); area.lineTo(xx, yy); lastS = sh; first = h }
                flush(pad + (lastS / 24).toFloat() * w)
            }
            starCurve?.forEach { pts -> trace(pts, pts.first().first, pts.last().first, Calm, 1.5f, 0f, true) }
            myCurve.forEachIndexed { k, pts -> val ft = factTo(k)
                val a = pts.first().first; val z = pts.last().first
                if (ft == null || ft <= a) trace(pts, a, z, Calm, 2f, 0.14f, false)
                else { val cut = min(ft, z); trace(pts, a, cut, Ok, 2.5f, 0.24f, false); if (cut < z) trace(pts, cut, z, Calm, 2f, 0.14f, false) } }
            // empty pans on the zero line: grey up to the limit, amber past it, with how long
            mine.filter { !it.feed }.forEach { st -> val len = st.to - st.from; val lim = allowed(st.from, st.to); val ok = min(len, lim)
                xs(st.from, st.from + ok) { a, b -> drawRect(Idle, Offset(a, bot - 5f * px), Size(b - a, 7f * px)) }
                if (len > ok) xs(st.from + ok, st.to) { a, b -> drawRect(Attn, Offset(a, bot - 5f * px), Size(b - a, 7f * px)) }
                val wPx = (len / 24).toFloat() * w
                if (wPx > 34f * px) { p.textAlign = android.graphics.Paint.Align.CENTER; p.color = (if (len > lim + 0.25) Attn else Color.White.copy(alpha = 0.75f)).toArgb()
                    c.drawText(hm(len), x(st.from) + min(wPx, pad + w - x(st.from)) / 2, bot - 9f * px, p); p.textAlign = android.graphics.Paint.Align.LEFT } }
            // the house under the zero line: green at target, amber hot
            for (q in 0 until 24) { val col = if (q in d.hotHours) Attn else if (q in d.sweetHours && !inZone(q.toDouble())) Ok.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.12f)
                xs(q.toDouble(), q + 1.0) { a, b -> drawRect(col, Offset(a, bot + 5f * px), Size(b - a, 5f * px)) } }
            p.textAlign = android.graphics.Paint.Align.CENTER; p.textSize = 12f * px; p.color = dim.toArgb()
            for (q in 0 until 24) { val xx = x(q.toDouble()); drawLine(dim, Offset(xx, bot + 12f * px), Offset(xx, bot + (if (q % 2 == 0) 17f else 15f) * px), px)
                if (q % 2 == 0) c.drawText(String.format(java.util.Locale.US, "%02d", q), xx, bot + 29f * px, p) }
            // the pins: each feeding's hour and bags, green once loaded
            var lastX = -1e9f; var up = false
            feeds.forEachIndexed { k, f ->
                val xx = x(f); val done = k < fed; val col = if (done) Ok else if (inZone(f)) Attn else Calm
                up = xx - lastX < 70f * px && !up; lastX = xx
                val cy = top - (if (up) 20f else 6f) * px
                drawLine(col.copy(alpha = 0.6f), Offset(xx, cy), Offset(xx, bot), 1.2f * px)
                drawCircle(col, 4.5f * px, Offset(xx, cy))
                p.color = col.toArgb(); p.textSize = 12f * px
                c.drawText(hhmm(f) + " · " + Fmt.n(yourBags.getOrElse(k) { 0.0 }, 1), xx.coerceIn(pad + 36f * px, pad + w - 36f * px), cy - 7f * px, p)
            }
            cursor?.let { cu -> val xx = pad + (cu / 24).toFloat() * w
                drawLine(Color.White.copy(alpha = 0.9f), Offset(xx, top - 2f * px), Offset(xx, bot + 10f * px), 1.5f * px, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f * px, 3f * px)))
                leftAt(myCurve, ax + cu)?.let { (_, l) -> drawCircle(Color.White, 4f * px, Offset(xx, y(l))) } }
            nowH?.let { n -> drawLine(Color.White, Offset(x(n), top), Offset(x(n), bot + 5f * px), 2f * px)
                p.color = Color.White.toArgb(); p.textSize = 11f * px; c.drawText("now", x(n), bot + 42f * px, p) }
        }
        cursor?.let { cu -> val h = ax + cu
            fun find(l: List<Stretch>) = l.firstOrNull { st -> listOf(h, h + 24, h - 24).any { it >= st.from - 1e-6 && it < st.to - 1e-6 } }
            val m = find(mine); val i = star?.let { find(it) }
            val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 6.dp).testTag("feed_scrub")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(hhmm(h), style = num, color = Color.White, maxLines = 1, softWrap = false, modifier = Modifier.padding(end = 10.dp).testTag("feed_scrub_at"))
                    val house = if (((h % 24).toInt()) in d.hotHours) "house hot" else if (((h % 24).toInt()) in d.sweetHours) "house at target" else ""
                    if (m != null) {
                        val len = m.to - m.from; val lim = if (m.feed) null else allowed(m.from, m.to)
                        val sinceStart = ((h - m.from) % 24 + 24) % 24
                        val left = if (m.feed) leftAt(myCurve, h)?.second else null
                        Text(m.name + (if (m.feed) (left?.let { " · " + Fmt.n(it, 1) + " bags left" } ?: "") + " · to " + hhmm(m.to) + " · " + hm(((m.to - h) % 24 + 24) % 24) + " more"
                            else " · " + hm(sinceStart) + " of " + hm(len)) +
                            (lim?.let { " · ok to " + hm(it) } ?: ""), style = MaterialTheme.typography.labelLarge,
                            color = if (m.feed) Calm else if (lim != null && sinceStart > lim) Attn else Color.White, maxLines = 2, modifier = Modifier.weight(1f).testTag("feed_scrub_says"))
                    }
                    if (house.isNotEmpty()) Text(house, style = MaterialTheme.typography.labelLarge, color = if (house == "house hot") Attn else Ok, maxLines = 1, softWrap = false)
                }
                i?.let { Text("★ " + it.name + " " + hhmm(it.from) + "–" + hhmm(it.to) + (if (it.feed) leftAt(starCurve, h)?.second?.let { l -> " · " + Fmt.n(l, 1) + " bags left" } ?: "" else ""),
                    style = num, color = Calm, maxLines = 1, softWrap = false, modifier = Modifier.testTag("feed_scrub_star")) }
            }
        }
        Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp).testTag("feed_stretches"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            feeds.forEachIndexed { k, f ->
                val g = if (k + 1 < gs.size - 1) gs[k + 1] else gs.last()
                val until = ends[k + 1] - (if (g >= 0.5) g else 0.0)
                val ig = ideal?.second?.getOrNull(k + 1); val iu = ig?.let { ends[k + 1] - it }
                fun differs(a: Double?, b: Double) = a != null && kotlin.math.abs(a - b) >= 1.0 / 6
                StretchRow(if (k < fed) Ok else Calm, "Feeding ${k + 1}", f, until, "feed_stretch_$k", ideal = if (differs(iu, until)) f to iu!! else null)
                val lim = allowed(until, until + g); val over = g - lim
                if (g >= 0.5) StretchRow(if (over > 0.25) Attn else Idle, if (over > 0.25) "Empty · " + hm(over) + " over " + hm(lim) else "Empty · ok to " + hm(lim), until, until + g, "empty_stretch_$k", strong = over > 0.25,
                    ideal = if (differs(iu, until) && ig!! >= 0.25) iu!! to ends[k + 1] else null)
            }
            d.noFeed?.let { z -> StretchRow(Attn, if (d.heatBreak != null) "No feed · heat" else "No feed", z.from, z.to, "no_feed", dashed = true) }
        }
        HeatWhy(d)
        KeyLine(*listOfNotNull(Ok to "loaded", Calm to "expected", if (ideal != null) Calm to "★ ideal (dashed)" else null, Idle to "empty", Attn to "empty too long").toTypedArray())
        KeyLine(*listOfNotNull(if (d.sweetHours.isNotEmpty()) Ok to "house at target" else null, if (d.hotHours.isNotEmpty()) Attn to "house hot" else null).toTypedArray())
        androidx.compose.foundation.layout.Spacer(Modifier.height(6.dp))
        HeatStrip(d, ax)
    }
}

/**
 * v146 (asked 21 Dec: "why is there no heat zone?"): the birds' heat today in one line: the hottest hour's house against the house °C these
 * birds pant at (De Baets 2026, by weight, at that hour's humidity), and the most fans the house ran. Under day 21 no heat break is planned.
 */
@Composable
private fun HeatWhy(d: OutputData) {
    val pk = d.birdPeak ?: return
    val hour = d.houseDay?.getOrNull(pk.first) ?: return
    val houseC = hour.usualC ?: hour.houseC; val rh = hour.usualRh ?: hour.rh
    val pantC = com.example.flock.domain.HouseDay.hotC(d.bw, rh) + com.example.flock.domain.HouseDay.airCreditC(d.day, hour.usualFanShare ?: hour.fanShare)
    val title = when {
        d.heatBreak != null -> "Heat break " + hhmm(d.heatBreak!!.from) + "–" + hhmm(d.heatBreak!!.to) + " · " + hm(d.heatBreak!!.to - d.heatBreak!!.from)
        d.day < com.example.flock.domain.HouseDay.HOT_FROM_DAY -> "No heat break · under day 21"
        else -> "No heat break"
    }
    val nums = "peak " + hhmm(pk.first.toDouble()) + " " + Fmt.n(houseC, 1) + "° · birds pant " + Fmt.n(pantC, 1) + "°" +
        (d.fansMost?.let { " · fans " + Math.round(it * 100) + " %" } ?: "")
    Column(Modifier.fillMaxWidth().padding(top = 6.dp).testTag("heat_why")) {
        Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold), color = if (d.heatBreak != null) Attn else Color.White, maxLines = 1)
        Text(nums, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f), maxLines = 2)
    }
}
