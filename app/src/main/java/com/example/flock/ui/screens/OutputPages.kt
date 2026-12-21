package com.example.flock.ui.screens

import com.example.flock.data.loadedBags
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.flock.domain.Litter
import com.example.flock.domain.SpacePlan
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.Fmt
import com.example.flock.ui.U
import kotlinx.coroutines.flow.conflate
import kotlin.math.abs
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.max
import kotlin.math.roundToInt

private val P = ValueKind.PRESENT
/** v108: entered on a day before the one shown, or a fact of the batch: white, never green */
private val E = ValueKind.EARLIER
private val PR = ValueKind.PREDICTED
private val C = ValueKind.COMMERCIAL
private val I = ValueKind.IDEAL
private val MN = ValueKind.MIN
private val MX = ValueKind.MAX
private val NE = ValueKind.NEUTRAL

// =================================== the pieces every section uses ===================================

/**
 * One number of a section, in the v46 line: its name, the arrow and the value (coloured by what it is: entered,
 * projected …) on the first line; com and ideal (or the limits that apply) on the second; then the slim bar — the
 * company's ±5 % band and tick under the line, the ideal's above, the flock's dot — or, for a number with a safe range,
 * the range bar. [sensor] numbers show where a house sensor's reading will go (none yet).
 */
class PLine(
    val name: String, val value: V, val unit: String = "",
    val trend: TrendMark? = null,
    val com: Double? = null, val ideal: Double? = null, val dec: Int = 1, val better: Better = Better.HIGHER,
    /** the ideal as a band or a limit ("≤ 8.0") when it is not one number */
    val idealText: String? = null,
    /** lines in place of com and ideal, each in its own colour */
    val refs: List<Pair<String, Color>>? = null,
    /** a short note on the second line's left (how many feedings, a likelihood …) */
    val sub: String? = null,
    /** what the note's numbers are (entered, projected …): coloured so (v56); null = words, grey */
    val subKind: ValueKind? = null,
    val actual: Double? = null,
    /** a safe range: the range bar instead of the comparison bar */
    val min: Double? = null, val max: Double? = null, val band: Pair<Double, Double>? = null,
    val sensor: Boolean = false,
    val tag: String? = null,
    val extra: (@Composable () -> Unit)? = null,
    /** the flock's own curve for this number (v60): "own 372.1" in orange and a mark on the bar */
    val own: Double? = null,
    /** the projection, shown under the value when the value is the last one entered (v60: the present leads) */
    val projected: V? = null,
    /** v86: the farm's goal for this number: "goal 372" beside com and ideal */
    val goal: Double? = null,
    /** v84: a number whose rule or reference is not confirmed (published or measured on the farm): ⚠ before its name */
    val unconfirmed: Boolean = false
)

/**
 * v84: the numbers whose rule or reference is not confirmed — one list for every card (ISSUES: O9, O10, O11, O13, O138,
 * O139 and the rest). A name here gets ⚠ wherever it is shown.
 */
object Unconfirmed {
    val NAMES = setOf(
        "Walk to feed",          // the walk limits by age (O138)
        "Farm factor",              // v93: the check's 2 h / 4 h, +5 / +10 %, 3 days, 5 % are engineering choices (O153)
        "Pans",                  // v95: the limit is the breeders'; the least feed a hand pour gives a pan is not published (O139)
        "Feed for the heat",     // the feed effect of the house air is a model
        "Side holes",            // v129: pressure by width (Cobb) and the cold-jet line (UGA, two points), discharge 0.6 — derived, not a table
        "Feeder trays",          // trays kept by age: a rule of thumb
        "Feed paper",            // ≥ 70 % of the brooding floor (2025 guide), not this farm's
        "Nipple height",         // v95: no published height by age found, only "chick eye level, then 45°"
        "Foot temperature",      // no official target (O9)
        "Breast height"          // an estimate from weight (O10)
    )
    fun of(t: PLine) = t.unconfirmed || t.name in NAMES
}

/** v86: the farm's goals, beside com and ideal */
val GOAL_COLOR = Color(0xFFC5A3FF)

@Composable
fun ParamLine(t: PLine) {
    fun f(x: Double) = if (t.dec == 0) Fmt.i(Math.round(x).toInt()) else Fmt.n(x, t.dec)
    val ranged = t.min != null || t.max != null || t.band != null
    val refs = t.refs ?: buildList {
        if (!ranged) add("com " + (t.com?.let { f(it) } ?: "NA") to kindColor(C))
        t.own?.let { add("own " + f(it) to com.example.ui.theme.ValueOwn) }
        t.goal?.let { add("goal " + f(it) to GOAL_COLOR) }
        // a number with only a limit (air speed, CO₂) shows the limit alone
        if (!ranged || t.ideal != null || t.idealText != null) add("ideal " + (t.idealText ?: t.ideal?.let { f(it) } ?: "NA") to kindColor(I))
        t.min?.let { add("min " + f(it) to kindColor(MN)) }
        t.max?.let { add("max " + f(it) to kindColor(MX)) }
    }
    Column(Modifier.fillMaxWidth().let { if (t.tag != null) it.testTag(t.tag) else it }) {
        CompactLine(if (Unconfirmed.of(t)) "⚠ " + t.name else t.name, t.unit, t.sub ?: if (t.sensor) "sensor —" else null, t.value, t.trend, refs, projected = t.projected,
            subColor = t.subKind?.let { if (t.sub != null) kindColor(it) else null })
        when {
            ranged -> RangeBar(t.min, t.ideal, t.max, t.actual, if (t.value.text == "—") NE else t.value.kind, t.band, slim = true)
            t.com != null || t.ideal != null -> SlimCompareBar(Kpi(t.name, t.unit, t.actual, t.value.kind, t.com, t.ideal, t.better, t.dec, own = t.own))
        }
        t.extra?.invoke()
    }
}

/** The numbers of a section, one under the other. */
@Composable
fun LineList(lines: List<PLine>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { lines.forEach { ParamLine(it) } }
}

/**
 * A section of the page, straight on the black (no outline, no panel): its sign and name (and what sits beside it), its
 * ⓘ, then what it holds.
 */
@Composable
fun SectionCard(icon: GIcon, title: String, info: String?, modifier: Modifier = Modifier, trailing: @Composable (() -> Unit)? = null,
                content: @Composable ColumnScope.() -> Unit) {
    val anchors = LocalScrollAnchors.current
    Column(modifier.ownLayer().fillMaxWidth().padding(top = 10.dp).onGloballyPositioned { anchors?.report("card:$title", it.positionInRoot().y) },
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides Color.White) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GameIcon(icon, 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = Color.White, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            trailing?.invoke()
            if (info != null) { Spacer(Modifier.width(6.dp)); InfoButton(info) }
        }
        content()
        }
    }
}

/** A row of choices, the chosen one white, and a small word under each when given. */
@Composable
fun PickChips(items: List<Pair<String, String>>, current: String, onPick: (String) -> Unit, tagPrefix: String, subs: Map<String, String> = emptyMap(),
              icons: Map<String, GIcon> = emptyMap(), /** v106: the chips whose small text is red */ bad: Set<String> = emptySet()) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (key, label) ->
            val on = key == current
            Column(Modifier.weight(1f).background(if (on) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(alpha = if (on) 1f else 0.35f), RoundedCornerShape(10.dp)).clickable { onPick(key) }
                .padding(horizontal = 4.dp, vertical = 5.dp).testTag("${tagPrefix}_$key"), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icons[key]?.let { GameIcon(it, 18.dp); Spacer(Modifier.width(4.dp)) }
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Color.Black else Color.White, maxLines = 1, softWrap = false)
                }
                subs[key]?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = if (key in bad) (if (on) Color(0xFFB0545E) else kindColor(MX)) else if (on) Color.Black.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false) }
            }
        }
    }
}

private fun pct(x: Double) = Fmt.n(x * 100, 1)

// =================================== 1. birds: the window and their numbers ===================================

/**
 * The birds in the farm's order — live birds, weight, FCR, cFCR, mortality, CV (with how the weights spread) and
 * stocking density — each against the company and the ideal; the one-score radar under them.
 */
@Composable
fun BirdsSection(d: OutputData, view: OutputData.NowView, entryHHmm: String?, live: Boolean, onNow: () -> Unit, hour: Int,
                 /** v73: what the app projected for the time shown before the day's entries were made (null: none that day) */
                 pre: OutputData.NowView? = null, preData: OutputData? = null) {
    val m = d.mass
    val beforeToday = d.lostBefore
    val mort = if (d.mk == P) d.mortTDPct else (beforeToday + view.deaths) * 100.0 / d.entryBirds
    // v60: the present leads — the last value entered (and the day it is from, when not today) — with the projection for
    // the time on the rail under it; the references are the company, the flock's own curve (orange) and the ideal
    val viewH = (view.hhmm.substringBefore(":").toIntOrNull() ?: hour) + (view.hhmm.substringAfter(":").toIntOrNull() ?: 0) / 60.0
    fun asOf(day: Int?) = day?.takeIf { it != d.day }?.let { "day $it" }
    fun differs(a: Double?, b: Double?, tol: Double) = a == null || b == null || kotlin.math.abs(a - b) > tol
    val s = d.space
    val areaM2 = d.areaInUseFt2 * 0.092903
    // v108: green only for what was entered on this day; the last value of a day before is white, its day beside it
    fun from(day: Int?) = if (day == d.day) P else E
    val mk = if (d.mk == P) P else E; val wk = from(d.lastWeighedRow?.dayNumber); val rk = from(d.lastFcrDay)
    /** what a line shows: the day's entry with its projection under it; before the entry the projection leads and is what is compared
     *  (a day before's weight against today's company weight read as far behind), the last value entered under it in white with its day */
    class Lead(val value: V, val projected: V?, val actual: Double?, val old: String?, val oldKind: ValueKind)
    fun lead(present: Double?, proj: Double?, kind: ValueKind, day: Int?, show: (Double, ValueKind) -> V): Lead =
        if (kind == P || proj == null) Lead(present?.let { show(it, kind) } ?: vt("—", NE), proj?.let { show(it, PR) }, present ?: proj, if (kind == P) null else day?.let { "day $it" }, if (kind == P) P else E)
        else Lead(show(proj, PR), null, proj, present?.let { x -> (day?.let { "day $it · " } ?: "") + show(x, E).text }, E)
    // birds: today's count once the deaths are in (then each truck comes off at its time), else the last count entered
    val lm = d.lastMortRow
    val livePresent: Double? = if (d.mortEntered) view.live else lm?.let { d.bookLiveOn(it.dayNumber).toDouble() }
    // v73: the projection always shows under the entry — after the day's entries, what the app projected before them
    val pv = pre ?: view
    val liveProj: Double? = if (d.mortEntered && pre == null) null else pv.live
    // weight: the last weighing; the projection grows it on to the time shown
    val lw = d.lastWeighedRow
    val weightPresent: Double? = lw?.avgWeight
    val weightProj: Double? = if (pre != null) pre.weightG else view.weightG.takeIf { differs(weightPresent, it, 0.5) }
    // FCR and cFCR: the last day that had a weighing and its feed; the projection by the clock
    val lf = d.lastFcrDay
    val fcrPresent: Double? = lf?.let { d.massByDay[it]?.fcr }
    val fcrProj: Double? = if (pre != null) pre.fcr else view.fcr?.takeIf { lf != d.day }
    val cfcrPresent: Double? = lf?.let { d.massByDay[it]?.cFcrCompany }
    // v142: the bird weight the projected FCR was made with (the clock's), with the lifted birds, not the morning's
    val cfcrBwKg: Double = run { val w = pv.weightG / 1000.0; val lb = m?.liftedBirds ?: 0; val lv = pv.live
        if (lb > 0 && lv + lb > 0) (lv * w + (m?.liftedKg ?: 0.0)) / (lv + lb) else w }
    val cfcrProj: Double? = fcrProj?.let { PhysiologicalEngine.computeCorrectedFcr(cfcrBwKg, it) }   // the one company formula
    // mortality (the dead and the culls): through the last day entered; the projection adds today's expected deaths
    val mortPresent: Double? = if (d.mortEntered) d.mortTDPct else lm?.cumMortPct
    val lostBefore = d.lostBefore
    val mortProj: Double? = if (d.mortEntered && pre == null) null else (lostBefore + pv.deaths) * 100.0 / d.entryBirds
    val deathsNow = if (d.mortEntered) d.mortToday.toDouble() else view.deaths
    // the floor: the birds and weight last entered over the floor in use; the projection for the time shown
    // v61: a count that does not add up (more lifted than counted; a closed batch with birds never lifted) is shown
    // as it is, signed and red — never bent to fit
    fun count(x: Double, kind: ValueKind): V {
        val n = Math.round(x).toInt()
        return vBook(n, kind, n < 0 || ((d.countGap ?: 0) > 0 && d.liftedBy(viewH)))
    }
    val liveOff = listOfNotNull(livePresent, liveProj).any { count(it, P).color != null }
    val liftedNow = d.liftTD - d.e.birdsLifted + d.liftedCountBy(viewH)
    val kgM2Now = if (areaM2 > 0) view.live.coerceAtLeast(0.0) * view.weightG / 1000.0 / areaM2 else s.kgM2
    val kgM2Present: Double? = if (livePresent != null && weightPresent != null && areaM2 > 0) livePresent.coerceAtLeast(0.0) * weightPresent / 1000.0 / areaM2 else null
    val ft2Present = livePresent?.takeIf { it > 0 }?.let { d.areaInUseFt2 / it }
    val dk = if (mk == P && wk == P) P else E
    val liveL = lead(livePresent, liveProj, mk, lm?.dayNumber) { x, k -> count(x, k) }
    val weightL = lead(weightPresent, weightProj, wk, lw?.dayNumber) { x, k -> v(x, 1, k) }
    val fcrL = lead(fcrPresent, fcrProj, rk, lf) { x, k -> v(x, 3, k) }
    val cfcrL = lead(cfcrPresent, cfcrProj, rk, lf) { x, k -> v(x, 3, k) }
    val mortL = lead(mortPresent, mortProj, mk, lm?.dayNumber) { x, k -> v(x, 2, k) }
    val kgL = lead(kgM2Present, kgM2Now.takeIf { differs(kgM2Present, it, 0.05) }, dk, null) { x, k -> v(U.kgFt2(x), 2, k) }
    val live1 = liveL.actual; val weight1 = weightL.actual; val fcr1 = fcrL.actual; val cfcr1 = cfcrL.actual; val mort1 = mortL.actual; val kg1 = kgL.actual
    val u = remember(d) { uniformityOf(d) }
    val lines = listOfNotNull(
        PLine("Live birds", liveL.value, "", if (liveOff) null else trendOf(live1, d.liveCom, Better.HIGHER, 1.0), d.liveCom, d.liveIdeal, 0,
            actual = live1?.takeIf { !liveOff }, tag = "tile_live", refs = if (liveOff) emptyList() else null,
            own = d.liveOwn.takeIf { !liveOff }, projected = liveL.projected,
            sub = (if (liveOff) d.countNote else null) ?: liveL.old, subKind = if (liveOff) null else liveL.oldKind),
        // the birds gone on the trucks so far (v61), as far as the time shown
        if (d.liftTD > 0) PLine("Birds lifted", vi(liftedNow, if (d.e.birdsLifted > 0) P else E), "", null,
            refs = listOf(Fmt.n(d.liftKgTD - d.e.weightLifted + d.liftedKgBy(viewH), 1) + " kg" to kindColor(if (d.e.birdsLifted > 0) P else E), "of " + Fmt.i(d.entryBirds) + " received" to kindColor(E)),
            tag = "tile_lifted") else null,
        PLine("Weight", weightL.value, "g", trendOf(weight1, d.bwCom, Better.HIGHER), d.bwCom, d.bwIdeal, 1, actual = weight1,
            own = d.bwOwn, projected = weightL.projected, goal = d.goalWeight,
            sub = listOfNotNull(weightL.old ?: entryHHmm?.takeIf { lw?.dayNumber == d.day }?.let { "weighed $it" },
                "projection held at the safe limit".takeIf { "weight" in view.held }).joinToString(" · ").ifBlank { null }, subKind = if (weightL.old != null) E else null),
        PLine("FCR", fcrL.value, "", trendOf(fcr1, d.fcrCom, Better.LOWER), d.fcrCom, d.fcrIdeal, 3, Better.LOWER, actual = fcr1,
            own = d.fcrOwn, projected = fcrL.projected,
            sub = listOfNotNull(fcrL.old, "projection held at the safe limit".takeIf { "fcr" in view.held && fcrProj != null }).joinToString(" · ").ifBlank { null },
            subKind = if (fcrL.old != null) E else null),
        PLine("cFCR", cfcrL.value, "", trendOf(cfcr1, d.cfcrCom, Better.LOWER), d.cfcrCom, d.cfcrIdeal, 3, Better.LOWER,
            own = d.cfcrOwn, projected = cfcrL.projected, goal = d.goalCfcr,
            sub = cfcrL.old ?: lf?.let { day -> d.massByDay[day] }?.let { mm -> mm.fcr?.let { Fmt.n(it, 3) + " + (2 − " + Fmt.n(mm.cumBwKg, 3) + ") × 0.25" } },
            subKind = cfcrL.oldKind, actual = cfcr1),
        PLine("Mortality", mortL.value, "%", trendOf(mort1, d.comCumPct, Better.LOWER), d.comCumPct, d.ceilingPct, 2, Better.LOWER, actual = mort1,
            own = d.mortOwn, projected = mortL.projected,
            sub = (mortL.old?.let { "$it · " } ?: "") + Fmt.i(d.mortTD) + " dead", subKind = mortL.oldKind),
        // the day's own losses (v59; v60: the dead and the culls): the count, and its share of the birds the day began with
        PLine("Deaths today", if (d.mortEntered) vi(d.mortToday, P) else vt("—", NE), "", trendOf(deathsNow, d.comMortBirdsToday, Better.LOWER, 15.0),
            refs = listOf("com " + Fmt.n(d.comMortBirdsToday, 1) to kindColor(C), Fmt.n(d.comDailyPct, 3) + " %" to kindColor(C)),
            projected = if (pre != null) v(pre.deaths, 1, PR) else if (d.mortEntered) null else v(deathsNow, 1, PR),
            sub = if (d.mortEntered) Fmt.n(if (d.startLive > 0) deathsNow * 100.0 / d.startLive else 0.0, 3) + " % of ${Fmt.i(d.startLive)}" +
                (if (d.e.lameSeparated > 0) " · ${d.e.lameSeparated} lame" else "") else null, subKind = P, tag = "tile_deaths_today"),
        // v74: lame birds, only once there are any — their share of the birds started with against the 3–4 % tolerance
        if (d.lameTD > 0) PLine("Lame", v(d.lamePct, 2, if (d.e.lameSeparated > 0) P else E), "%", rangeTrend(d.lamePct, null, 4.0),
            refs = listOf("ideal ≤ 3.0" to kindColor(I), "max 4.0" to kindColor(MX)), actual = d.lamePct, max = 4.0, band = 0.0 to 3.0,
            sub = "${Fmt.i(d.lameTD)} lame · ${Fmt.i(d.lameInPen)} in pen · ${Fmt.i(d.lameLiftedTD)} lifted", subKind = if (d.e.lameSeparated > 0) P else E, tag = "tile_lame") else null,
        PLine("CV, how even", v(d.cvEst, 1, if (d.cvMeasured) P else PR), "%", d.cvEst?.let { rangeTrend(it, null, 10.0) },
            refs = listOf("ideal ≤ 8.0" to kindColor(I), "max 10.0" to kindColor(MX)), actual = d.cvEst, max = 10.0, band = 0.0 to 8.0, tag = "tile_cv",
            extra = {
                WeightHistogram(u.bins, u.mean, u.measured)
                Row(Modifier.fillMaxWidth()) {
                    listOf("light" to u.lightPct, "even" to u.evenPct, "heavy" to u.heavyPct).forEach { (w, x) ->
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                            Text(Fmt.n(x, 1) + "%", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                                color = kindColor(if (u.measured) P else PR), maxLines = 1, softWrap = false)
                            Spacer(Modifier.width(4.dp))
                            Text(w, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false)
                        }
                    }
                }
                Text(if (u.measured) "${u.n} birds weighed one by one" else "expected at this CV · weigh 10 one by one",
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f))
            }),
        PLine("Stocking density", kgL.value, "kg/ft²", trendOf(kg1, s.targetKgM2, Better.LOWER, 5.0),
            refs = listOf("ideal ≤ " + Fmt.n(U.kgFt2(s.targetKgM2), 2) to kindColor(I), "max " + Fmt.n(U.kgFt2(d.farm.densityCapDefault), 2) to kindColor(MX)),
            projected = kgL.projected,
            sub = ft2Present?.let { Fmt.n(it, 2) + " ft² per bird" }, subKind = dk, actual = kg1?.let { U.kgFt2(it) }, max = U.kgFt2(d.farm.densityCapDefault), band = 0.0 to U.kgFt2(s.targetKgM2))
    )
    SectionCard(GIcon.BIRDS, "Birds", "glance", Modifier.testTag("glance"), trailing = {
        val sky = d.hourly.firstOrNull { it.date == d.e.date && it.hour == hour }
        Text("Day ${d.day} ", style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.8f), maxLines = 1, softWrap = false)
        Text(view.hhmm, style = MaterialTheme.typography.titleSmall.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White,
            maxLines = 1, softWrap = false, modifier = Modifier.testTag("time_shown"))
        if (sky?.emoji != null) Text(" " + sky.emoji, style = MaterialTheme.typography.titleSmall)
        if (!live) {
            Spacer(Modifier.width(6.dp))
            Text("Now", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, softWrap = false,
                modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(8.dp)).clickable { onNow() }
                    .padding(horizontal = 8.dp, vertical = 4.dp).testTag("time_now"))
        }
    }) {
        // v121: the day's numbers, or the last 7 days' totals
        var span by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("day") }
        PickChips(listOf("day" to "Day", "week" to "Week"), span, { span = it }, "birds_span")
        if (span == "week") WeekLines(d) else {
        ColourKey(listOfNotNull(if (mk == P || wk == P) kindColor(P) to "entered " + (entryHHmm ?: "—") else null, if (mk == P && wk == P) null else kindColor(E) to "day before", kindColor(PR) to "projected " + view.hhmm,
            kindColor(C) to "company", com.example.ui.theme.ValueOwn to "own curve", kindColor(I) to "ideal (Ross)"))
        LineList(lines)
        }
    }
}

/**
 * v123: the flock's weeks (days 1–7, 8–14 …): pick one; its weight at the end, what it gained, deaths, feed a bird, its own FCR (feed ÷
 * kilos grown in it) and water, each against the company's and the ideal for the same days; under it every week in one table.
 */
@Composable
fun WeekLines(d: OutputData) {
    var k by androidx.compose.runtime.saveable.rememberSaveable(d.weekNo) { mutableStateOf(d.weekNo) }
    val ws = d.weeks
    val w = ws.getOrNull(k - 1) ?: d.week
    val shown = ws.takeLast(7)
    PickChips(shown.map { it.k.toString() to "W" + it.k }, w.k.toString(), { k = it.toInt() }, "week_pick",
        subs = shown.associate { it.k.toString() to (if (it.full) "" + it.from + "–" + it.to else "to " + it.to) })
    val kind = if (w.weighed) E else PR
    ColourKey(listOf(kindColor(E) to (if (w.from == w.to) "day ${w.to}" else "days ${w.from}–${w.to}"), kindColor(PR) to "projected", kindColor(C) to "company", kindColor(I) to "ideal (Ross)"))
    LineList(listOf(
        PLine("Weight, day ${w.to}", vi(w.endG?.roundToInt(), kind), "g", trendOf(w.endG, w.endCom, Better.HIGHER), w.endCom, w.endIdeal, 0, actual = w.endG, tag = "week_weight"),
        PLine("Gained", vi(w.gainG?.roundToInt(), kind), "g", trendOf(w.gainG, w.gainCom, Better.HIGHER), w.gainCom, w.gainIdeal, 0, actual = w.gainG,
            sub = w.gainG?.let { Fmt.i((it / w.days).roundToInt()) + " g a day" }, subKind = kind, tag = "week_gain"),
        PLine("Deaths", vi(w.deaths, E), "", trendOf(w.deaths?.toDouble(), w.deathsCom, Better.LOWER, 15.0),
            refs = listOf("com " + Fmt.i(w.deathsCom.roundToInt()) to kindColor(C)), sub = w.deathsPct?.let { Fmt.n(it, 2) + " %" }, subKind = E, tag = "week_deaths"),
        PLine("Feed a bird", vi(w.feedG?.roundToInt(), E), "g", trendOf(w.feedG, w.feedCom, Better.CLOSER), w.feedCom, w.feedIdeal, 0, Better.CLOSER, actual = w.feedG,
            sub = w.bags?.let { Fmt.n(it, 1) + " bags" }, subKind = E, tag = "week_feed"),
        PLine("FCR of the week", v(w.fcr, 2, kind), "", trendOf(w.fcr, w.fcrCom, Better.LOWER), w.fcrCom, w.fcrIdeal, 2, Better.LOWER, actual = w.fcr,
            sub = w.cumFcr?.let { "to day ${w.to} " + Fmt.n(it, 3) }, subKind = E, tag = "week_fcr"),
        PLine("Water", vi(w.waterL?.roundToInt(), E), "L", null, refs = listOf("1.6–2.2 L/kg" to kindColor(I)),
            sub = w.waterPerKg?.let { Fmt.n(it, 2) + " L/kg feed" }, subKind = E, tag = "week_water")
    ))
    WeekTable(ws, w.k) { k = it }
}

/** v123: every week in one table: weight at its end, gain a day, deaths %, feed a bird, FCR; the picked one white, a tap picks */
@Composable
private fun WeekTable(ws: List<OutputData.WeekSum>, picked: Int, onPick: (Int) -> Unit) {
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    val dim = Color.White.copy(alpha = 0.6f)
    @Composable fun Cells(cells: List<Pair<String, Color>>, mod: Modifier) = Row(mod.fillMaxWidth().padding(vertical = 5.dp, horizontal = 6.dp)) {
        cells.forEachIndexed { i, (t, c) -> Text(t, style = num, color = c, maxLines = 1, softWrap = false, textAlign = if (i == 0) TextAlign.Start else TextAlign.End,
            modifier = Modifier.weight(if (i == 0) 0.7f else 1f)) }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("week_table")) {
        Cells(listOf("wk" to dim, "g" to dim, "g/day" to dim, "dead %" to dim, "feed g" to dim, "FCR" to dim), Modifier)
        ws.forEach { w ->
            val on = w.k == picked
            val wc = if (w.weighed) Color.White else kindColor(PR)
            val fcrC = when { w.fcr == null || w.fcrCom == null -> wc; w.fcr > w.fcrCom * 1.03 -> kindColor(MX); else -> kindColor(P) }
            Cells(listOf(
                "W" + w.k + (if (w.full) "" else "…") to Color.White,
                (w.endG?.let { Fmt.i(it.roundToInt()) } ?: "—") to wc,
                (w.gainG?.let { Fmt.i((it / w.days).roundToInt()) } ?: "—") to wc,
                (w.deathsPct?.let { Fmt.n(it, 2) } ?: "—") to Color.White,
                (w.feedG?.let { Fmt.i(it.roundToInt()) } ?: "—") to Color.White,
                (w.fcr?.let { Fmt.n(it, 2) } ?: "—") to fcrC),
                Modifier.background(if (on) Color.White.copy(alpha = 0.10f) else Color.Transparent, RoundedCornerShape(8.dp)).clickable { onPick(w.k) }.testTag("week_row_" + w.k))
        }
    }
}

/** How even the flock is: shares of birds in 5 % steps round the average, from single weights (10 or more) or the CV. */
class FlockSpread(val bins: List<Double>, val mean: Double, val measured: Boolean, val n: Int, val lightPct: Double, val evenPct: Double, val heavyPct: Double)

fun uniformityOf(d: OutputData): FlockSpread {
    val singles = PhysiologicalEngine.parseWeights(d.e.indivWeights)
    val measured = singles.size >= PhysiologicalEngine.MIN_BIRDS_FOR_CV
    val mean = if (measured) singles.average() else d.bw
    val cvFrac = ((d.cvEst?.coerceIn(3.0, 25.0) ?: 8.0) / 100.0).coerceAtLeast(0.01)
    val edges = (-5..5).map { it * 0.05 }
    val bins: List<Double> = if (measured) {
        val c = DoubleArray(10)
        singles.forEach { w -> val dev = (w - mean) / mean; c[((dev + 0.25) / 0.05).toInt().coerceIn(0, 9)] += 1.0 }
        c.map { it / singles.size }
    } else (0 until 10).map { i ->
        val lo = if (i == 0) -10.0 else edges[i] / cvFrac; val hi = if (i == 9) 10.0 else edges[i + 1] / cvFrac
        normCdf(hi) - normCdf(lo)
    }
    val light = if (measured) singles.count { it < mean * 0.9 } * 100.0 / singles.size else normCdf(-0.1 / cvFrac) * 100
    val heavy = if (measured) singles.count { it > mean * 1.1 } * 100.0 / singles.size else (1 - normCdf(0.1 / cvFrac)) * 100
    return FlockSpread(bins, mean, measured, singles.size, light, 100 - light - heavy, heavy)
}

// =================================== 2. feed and floor ===================================

/** The day as it would be with the barricades at [fromFt]–[toFt] (ft from the front wall): the plan for a floor not yet set. */
fun withBarricades(d: OutputData, fromFt: Double, toFt: Double, sideFromFt: Double = d.sideStartFt, sideToFt: Double = d.sideEndFt): OutputData {
    val L = d.farm.usableLengthFt; val W = d.farm.usableWidthFt
    val e2 = d.e.copy(penStartFt = fromFt, broodingLength = if (toFt >= L - 0.5) 0.0 else toFt,
        penSideStartFt = sideFromFt, penSideEndFt = if (sideToFt >= W - 0.5) 0.0 else sideToFt,
        occupiedFt2 = (toFt - fromFt).coerceAtLeast(10.0) * (sideToFt - sideFromFt).coerceAtLeast(4.0))
    return OutputData(d.flock, d.farm, e2, d.rows.map { if (it.dayNumber == d.day) e2 else it }, d.feedTypes, d.weather, d.hourly, d.isToday, d.envOn, d.feedChoice, d.houseHeatC, d.houseDay, d.feedPast, d.events)
}

/** v96: the day with [bags] given instead of the plan's: the feedings, the lines and the pans for them. */
fun withBags(d: OutputData, bags: Double): OutputData =
    d.withChoice(d.feedChoice.copy(bags = bags.takeIf { abs(it - d.needBags) > 1e-6 }, bagsDay = d.day))

/** v137: what a finger is moving on the Feed card: the day's bags, the feedings' shares, the barricades (null: as they are) */
data class FeedWant(val bags: Double? = null, val split: List<Double>? = null, val bars: List<Double>? = null) {
    val none get() = bags == null && split == null && bars == null
    fun of(d0: OutputData): OutputData {
        var d = bags?.takeIf { abs(it - d0.dayBags) > 1e-6 }?.let { withBags(d0, it) } ?: d0
        split?.let { if (it != d.feedChoice.split || d.feedChoice.splitDay != d.day) d = d.withChoice(d.feedChoice.copy(split = it, splitDay = d.day)) }
        bars?.let { d = withBarricades(d, it[0], it[1], it[2], it[3]) }
        return if (d === d0) d0 else d.warmFeed()
    }
}

/**
 * v137: the day as [want] makes it, worked out off the screen's thread; only the newest is worked out, so the slider never waits for it
 * (before, every step of a drag worked the whole day out on the thread that draws the handle).
 */
@Composable
private fun followed(d0: OutputData, want: FeedWant): OutputData {
    val now = androidx.compose.runtime.rememberUpdatedState(want)
    val shown = remember(d0) { mutableStateOf(if (want.none) d0 else want.of(d0)) }
    androidx.compose.runtime.LaunchedEffect(d0) {
        var done = now.value
        androidx.compose.runtime.snapshotFlow { now.value }.conflate().collect { w ->
            if (w == done) return@collect
            shown.value = if (w.none) d0 else kotlinx.coroutines.withContext(OutputThreads.dispatcher) { w.of(d0) }
            done = w
        }
    }
    return if (want.none) d0 else shown.value
}

/**
 * Feed and floor: the first and last barricade (set here, from this day on), how many feedings, the whole house with
 * every pan as the plan opens it — then the bags, the grams a bird, yesterday's gain and today's from the curve, the
 * pans, the barricades, the walk to feed and the rest of the feed numbers. The plan follows the barricades: no modes.
 */
@Composable
fun FeedSection(d0: OutputData, pick0: Int, onPick: (Int) -> Unit, needs: com.example.flock.domain.FlockNeeds.State,
                onBarricades: ((Double, Double, Double, Double) -> Unit)? = null, view: OutputData.NowView? = null, hour: Int = d0.hour,
                onBags: ((Double?) -> Unit)? = null, onTimes: ((List<Double>?) -> Unit)? = null,
                onFeedCheck: ((String?, String?, Double?) -> Unit)? = null,
                /** v102: a feeding after the first (old time, new time, bags); [nowH]: the hour it is, on the day itself */
                onLaterFeeding: ((String?, String?, Double?) -> Unit)? = null, nowH: Double? = null,
                /** v110: the pans of a later feeding, or of yesterday's last, seen empty (day, the feeding's time, the time) */
                onFeedEmpty: ((Int, String?, String) -> Unit)? = null,
                /** v118: the feedings' shares set on the split slider (null: even) */
                onSplit: ((List<Double>?) -> Unit)? = null,
                /** v123: a feeding to come set ahead, all at once: the times, the shares, the day's bags (null: as they are) */
                onPlanChoice: ((List<Double>?, List<Double>?, Double?) -> Unit)? = null,
                /** v140: why a feeding lasted longer (null: not asked: another day, a closed batch) */
                onSlow: ((com.example.flock.domain.SlowFeed.Found, com.example.flock.domain.SlowFeed.Answer, List<String>) -> Unit)? = null) {
    val L = d0.farm.usableLengthFt
    val curFrom = d0.penStartFt; val curTo = d0.barricadeFtNow
    // barricades moved but not set yet: the plan, the drawing and the numbers show them at once
    val W = d0.farm.usableWidthFt
    val curSideFrom = d0.sideStartFt; val curSideTo = d0.sideEndFt
    // [first, last, near side, far side], ft
    var pending by remember(d0.day, curFrom, curTo, curSideFrom, curSideTo) { mutableStateOf<List<Double>?>(null) }
    // v96: the bags under the finger: shown at once, until the page has them
    var bagsNow by remember(d0.day, d0.feedChoice) { mutableStateOf<Double?>(null) }
    // v137: the split under the finger: the pans, the hours and the plot follow it too (before, only its own bar did)
    var splitNow by remember(d0.day, d0.feedChoice) { mutableStateOf<List<Double>?>(null) }
    val d = followed(d0, FeedWant(bagsNow, splitNow, pending))
    // the plan's own pick moves with the bags; the farm's stays
    val pick = if (bagsNow == null) pick0 else d.pickedOption
    val o = d.feedOptions[pick.coerceIn(0, d.feedOptions.size - 1)]
    // v116: the pans are those of the next feeding, for its own bags (before: one setting for the day's smallest feeding)
    val nextBags = d.poured.size.takeIf { it < o.feedings }?.let { d.bagsOf(it, o.feedings) }
    val pat = (if (o.manual) null else nextBags?.let { d.panFor(it) }) ?: d.patternFor(pick)
    val reach = if (o.manual || nextBags == null) o.canFill else d.pansFilledBy(nextBags / max(1, d.feederLines))
    val from = d.penStartFt
    val to = d.barricadeFtNow
    // set on this day or before (else the brooding plan's floor, drawn dashed)
    val isSet = pending == null && d0.rows.any { it.dayNumber <= d0.day && (it.penStartFt != null || it.broodingLength != null) }
    val iso = remember(d, pat, from, to, isSet, hour) { isoFarmOf(d, pat, from, to, !isSet, hour) }
    val perBird = d.totalBags * d.bagKg * 1000 / d.liveSafe   // v114: of the bags loaded, once they all are
    val fedKind = if (d.allLoaded) P else PR
    val walk = d.feedWalkM(pat)
    val lim = d.walkLimits
    fun ft(x: Double) = x.roundToInt().toString()
    // ideal barricades: the first as it stands, the last where the ideal floor ends (moved forward when the house ends first)
    val idealTo = (from + d.idealFloorFt).coerceAtMost(L); val idealFrom = (idealTo - d.idealFloorFt).coerceAtLeast(0.0)
    val idealText = if (idealFrom < 0.5 && idealTo > L - 0.5) "none" else "${ft(idealFrom)}–${ft(idealTo)}"
    val barText = when {
        from > 0.5 && to < L - 0.5 -> "${ft(from)}–${ft(to)}"
        to < L - 0.5 -> "0–${ft(to)}"
        from > 0.5 -> "${ft(from)}–${ft(L)}"
        else -> "none"
    }
    val lines = buildList {
        // v76: the bags (by hand, auto feeder, a feeding, a line) are in the pour table above the list
        add(PLine("Feed per bird", v(perBird, 1, fedKind), "g", trendOf(perBird, d.comPerBird, Better.CLOSER), d.comPerBird, d.idealPerBird, 1, Better.CLOSER, actual = perBird, own = d.feedOwn))
        // v84: the feed for the day's heat, as the other numbers
        if (d.feedNow == null) d.heatFeedPerBird?.let { hf ->   // v140: with house readings "With the house now" says it
            val f = d.heatFeedF ?: 1.0
            add(PLine("Feed for the heat", v(hf, 1, PR), "g", trendOf(hf, d.comPerBird, Better.CLOSER), d.comPerBird, d.idealPerBird, 1, Better.CLOSER,
                sub = Fmt.signed(((f - 1.0) * 1000).roundToInt() / 10.0, 1) + " %" + (d.heatFeedHouseC?.let { " · " + Fmt.n(it, 1) + " °C" } ?: ""),
                subKind = PR, actual = hf, tag = "line_heat_feed"))
        }
        add(PLine("Yesterday's gain", v(d.gainYesterday, 1, if (d.gainYesterdayKind == P && d.vk != P) E else d.gainYesterdayKind), "g", trendOf(d.gainYesterday, d.gainYesterdayCom, Better.HIGHER),
            d.gainYesterdayCom, d.gainYesterdayIdeal, 1, actual = d.gainYesterday))
        add(PLine("Gain today, curve", v(d.gainToday, 1, PR), "g", null, d.gainTodayCom, d.gainTodayIdeal, 1, actual = d.gainToday))
        add(PLine("Pans", vt(pat.label.lowercase(), PR), "", null,
            refs = listOf((if (pat.birdsPerPan < 1e6) Fmt.n(pat.birdsPerPan, 1) else "—") + (if (o.manual && d.traysOnFloor > 0) " per pan or tray" else " per pan") to kindColor(PR),
                "ideal " + SpacePlan.AIM_BIRDS_PER_PAN.roundToInt() to kindColor(I), "max " + d.birdsPerPanMax.roundToInt() to kindColor(MX)),
            sub = "${pat.openPerLine} a line", subKind = PR, actual = pat.birdsPerPan.takeIf { it < 1e6 },
            min = SpacePlan.FEW_BIRDS_PER_PAN, max = d.birdsPerPanMax, band = SpacePlan.FEW_BIRDS_PER_PAN to SpacePlan.AIM_BIRDS_PER_PAN, tag = "tile_pans"))
        add(PLine("Barricades", vt(barText, if (isSet) E else PR), if (barText == "none") "" else "ft", null,
            refs = listOf("ideal $idealText" to kindColor(I)), sub = if (pending != null) "not set yet" else if (isSet) "as set" else "brooding plan", tag = "tile_barricades"))
        add(PLine("Walk to feed", v(U.ft(walk), 1, PR), "ft", rangeTrend(walk, null, lim.maxM),
            refs = listOf("ideal ≤ " + Fmt.n(U.ft(lim.safeM), 1) to kindColor(I), "max " + Fmt.n(U.ft(lim.maxM), 1) to kindColor(MX)), actual = U.ft(walk), max = U.ft(lim.maxM), band = 0.0 to U.ft(lim.safeM),
            tag = "line_walk_feed", extra = { WalkFeedDrawing(d, pat) }))
        // v106: the need at the flock's weight (Ross and Cobb) and the farm's factor with what it comes from; feed for weight, water
        val fp = d.feedPlan
        add(PLine("Need per bird", v(fp.perBirdG, 1, PR), "g", null, refs = listOf("Ross " + Fmt.n(fp.ref.rossG, 1) to kindColor(I),
            "Cobb " + Fmt.n(fp.ref.cobbG, 1) to kindColor(I)), sub = Fmt.i(fp.weight.g.roundToInt()) + " g this morning", subKind = PR, tag = "line_need"))
        add(PLine("Farm factor", vt("×" + Fmt.n(fp.factor.k, 2), PR), "", null,
            refs = listOfNotNull("curves 1.00" to kindColor(I), fp.factor.past?.let { "past " + Fmt.n(it.ratio, 2) to kindColor(E) },
                fp.factor.now?.let { "7 days " + Fmt.n(it.ratio, 2) to kindColor(E) }), tag = "line_appetite"))
        // v112: what a line needs for the feed to get to its sensor with these pans on (v115: here, off the pour table)
        if (!o.manual) add(PLine("To the sensor", v(d.bagsToReach(pat.openPerLine) / max(1, d.feederLines), 2, PR), "bags a line", null, refs = emptyList(), tag = "feed_to_sensor"))
        // v110: how fast the flock clears its pans, from the Loaded and Empty times
        d.eatSpeed?.let { s -> val b = d.needBags / 24
            add(PLine("Eating speed", v(b * s.day, 2, PR), "bags/h", null, refs = listOfNotNull(if (s.nightSeen) "night " + Fmt.n(b * s.night, 2) to kindColor(PR) else null,
                d.pansSeen.lastOrNull()?.let { "last seen " + Fmt.n(it.bagsPerH, 2) to kindColor(E) }), sub = s.n.toString() + " seen empty", subKind = E, tag = "line_eat_speed"))
        }
        d.feedForWeight?.let { r ->
            val col = when { r <= 1.05 -> Color(0xFF8FD4B0); r <= 1.10 -> Color(0xFFE9C48A); else -> Color(0xFFE8A0A0) }
            val fwk = if (d.vk == P) P else E
            add(PLine("Feed for weight", vt("×" + Fmt.n(r, 2), fwk), "", null, refs = listOf((when { r <= 1.05 -> "ok"; r <= 1.10 -> "check pans"; else -> "waste?" }) to col,
                "≤ 1.05" to Color(0xFF8FD4B0), "1.10" to Color(0xFFE8A0A0)),
                sub = Fmt.i(d.bw.roundToInt()) + " g", subKind = fwk, tag = "line_feed_for_weight"))
        }
        d.waterRatioY?.let { w ->
            add(PLine("Water : feed", v(w, 2, E), "L/kg", null, refs = listOfNotNull("1.6–2.2" to kindColor(I),
                if (d.waterLowY) "low" to Color(0xFFE8A0A0) else null), sub = "yesterday", subKind = E, tag = "line_water_feed"))
        }
        // follows the time on the rail (v59): what the birds have likely eaten of the day's feed by then
        if (view != null) add(PLine("Eaten so far", v(view.eatenBags, 1, PR), "bags", null, refs = listOf(pct(view.eatShare) + " % of the day" to kindColor(PR)),
            sub = "by " + view.hhmm, tag = "tile_eaten_now"))
        add(PLine("Eaten yesterday", v(d.usedPerBirdY, 1, E), "g", trendOf(d.usedPerBirdY, d.comPerBirdY, Better.CLOSER), d.comPerBirdY, d.idealPerBirdY, 1,
            Better.CLOSER, actual = d.usedPerBirdY, own = d.feedOwnY))
        val c = d.correction
        if (c.pct != 0.0) add(PLine("Correction", vt((if (c.pct > 0) "+" else "") + Fmt.n(c.pct, 1), PR), "%", null, refs = emptyList(),
            sub = Fmt.n(d.correctedBags, 1) + " bags with it", subKind = PR))
        if (d.day <= 7) {
            add(PLine("Feeder trays", v(kotlin.math.ceil(d.farm.manualFeeders * d.trayKeepFrac), 0, PR), "", null,
                refs = listOf("ideal " + Fmt.n(d.traysKeepIdeal, 0) to kindColor(I)), sub = "yours ${d.farm.manualFeeders}", subKind = E))
            if (d.day <= 4) add(PLine("Feed paper", v(d.paperFt2, 0, I), "ft²", null, refs = emptyList(), sub = "≥ 70 % of the floor"))
        }
    }
    SectionCard(GIcon.BAGS, "Feed", "plan", Modifier.testTag("card_feed")) {
        // v121: the answer first (when, how much), then 1 the bags, 2 how many feedings, 3 the split (v124: before the times), 4 the times
        NextFeeding(d, o, nowH)
        if (onSlow != null) SlowFeedAsk(d0, onSlow)
        CardRule()
        // v128: the card in groups — how much, how, when, where, the numbers — each said once
        GroupTitle("How much")
        // v96: the day's bags: the number, then the slider with min, ideal, com, predicted and max on it; what the farm sets is
        // kept for this day, and the feedings, the lines, the pans and the times right under it follow the finger
        val picked = d.bagsPicked != null
        // v114: once the day's feed is loaded the total is what was loaded, the plan beside it
        val bagsKind = if (picked || d.allLoaded) P else PR
        val loaded = d.loadedSum
        ParamLine(PLine(if (d.allLoaded) "Bags loaded" else "Bags to use", v(d.totalBags, 1, bagsKind), "bags", trendOf(d.totalBags, d.comBags, Better.CLOSER, 10.0), refs = emptyList(),
            sub = (if (d.allLoaded) "planned " + Fmt.n(d.dayBags, 1) else if (loaded != null) "loaded " + Fmt.n(loaded, 1) else "pour " + Math.round(d.dayBags)) +
                " · " + Fmt.i((d.totalBags * d.bagKg).roundToInt()) + " kg · " + Fmt.n(perBird, 1) + " g a bird",
            subKind = bagsKind, tag = "feed_conclusion"))
        // v140: the need as today's house stands against the last 3 days, following each reading; beside the plan, which keeps still
        d.feedNow?.let { f -> val n = d.needNowBags!!
            ParamLine(PLine("With the house now", v(n, 1, PR), "bags", null,
                refs = f.effects.map { x -> (listOf(x.label, x.share?.let { (if (it < 0) "−" else "+") + Fmt.n(abs(it * d.needBags), 1) } ?: x.text).filter { it.isNotEmpty() }.joinToString(" ")) to
                    kindColor(if (x.share == null) MX else PR) }.ifEmpty { listOf("as usual" to kindColor(I)) }, tag = "need_now")) }
        // v134: what was loaded (all feedings in) or set stands on the slider as its own white mark, the one in use
        val own = when { d.allLoaded && d.totalBags > 0 -> "loaded" to d.totalBags; picked -> "set" to d.dayBags; else -> null }
        if (onBags != null && d.dayBags > 0) BagsSlider(own?.second ?: d.dayBags, bagMarksOf(d), picked || own != null, own = own,
            // v137: the last feeding is in: the day's bags are what was loaded, the slider only shows them
            locked = d.allLoaded || d.poured.size >= o.feedings, onMove = { bagsNow = it },
            onSet = { b -> bagsNow = b ?: d0.needBags; onBags(b) })
        // v129: how long the day's bags keep feed in the pans on the ★ day: birds eat faster than bags ÷ 24 while there is feed, so
        // the bags run out before 24 h; the rest is the empty time, in the heat when split night first
        d.idealDay(d.daySchedule(o.feedings).feeds)?.let { (_, ig) -> val empty = ig.sum()
            ParamLine(PLine("Bags last", vt(durText(24 - empty), PR), "", null, refs = listOf("empty " + durText(empty) to kindColor(if (empty > d.dayEmptyMostH + 0.25) MX else I)),
                tag = "bags_last")) }
        CardRule()
        GroupTitle("How")
        // v83: the farm picks — auto or by hand, 2, 3 or 4 times, spread or even pans — and the plan follows it (★ the plan's own)
        val rec = d.feedOptions[d.recommendedOption]
        if (d.feedOptions.any { it.manual }) {
            fun modeIdx(manual: Boolean) = d.feedOptions.indexOfFirst { it.manual == manual && it.feedings == o.feedings }
                .takeIf { it >= 0 } ?: d.feedOptions.indexOfFirst { it.manual == manual }
            PickChips(listOf("auto" to "Auto", "manual" to "By hand"), if (o.manual) "manual" else "auto",
                { onPick(modeIdx(it == "manual")) }, "feed",
                subs = mapOf("auto" to (if (rec.manual) " " else "★"), "manual" to (if (rec.manual) "★" else " ")),
                icons = mapOf("auto" to GIcon.AUTOFEED, "manual" to GIcon.HAND))
        }
        val times = d.feedOptions.withIndex().filter { it.value.manual == o.manual }
        PickChips(times.map { (i, opt) -> i.toString() to "${opt.feedings} ×" }, pick.coerceIn(0, d.feedOptions.size - 1).toString(), { onPick(it.toInt()) },
            "feedings_pick", subs = times.associate { (i, opt) -> i.toString() to ((if (i == d.recommendedOption) "★ " else "") + opt.pansOn(d.feederLines) + " pans") },
            bad = times.filter { d.notGood(it.value) }.map { it.index.toString() }.toSet())
        // v95: the lines can't feed these birds without crowding the pans — by hand
        if (d.handBetter(o)) FeedMode(true)
        // v124: 3 each feeding's bags (the split) right under how many, then 4 when (the feedings and their times), then the ladder
        if (onSplit != null) SplitSlider(d, o.feedings, onMove = { splitNow = it }, onSplit = { splitNow = it; onSplit(it) })
        // v129: each feeding's pans on its own line, under the split (asked 18 Dec): its hour, bags, the pattern and the pans open
        if (!o.manual) FeedingPans(d, o.feedings, nowH)
        CardRule()
        // v142 (asked 21 Dec): not "When" in grey: the feedings with the day's date, and the time now when it is today
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp).testTag("group_when"), verticalAlignment = Alignment.CenterVertically) {
            Text("Feedings", style = MaterialTheme.typography.titleMedium, color = Color.White, modifier = Modifier.weight(1f))
            val date = runCatching { java.time.LocalDate.parse(d.e.date).format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.ENGLISH)) }.getOrDefault("")
            Text(date + (nowH?.let { h -> val m = (h * 60).toInt(); String.format(" · %02d:%02d", (m / 60) % 24, m % 60) } ?: ""),
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White, maxLines = 1, softWrap = false)
        }
        // v123: a feeding to come set ahead: its hour goes to the day's times, its bags to the split (the last one left: the day's bags)
        val onPlan: ((Int, Double, Double) -> Unit)? = onPlanChoice?.let { set -> { k, h, b ->
            val feeds = d.daySchedule(o.feedings).feeds; val n = feeds.size; val fed = d.poured.size.coerceAtMost(n)
            val pins = d.pinnedTimes(n)
            val times = feeds.mapIndexed { j, x -> if (j < fed) pins?.get(j) ?: (if (j == 0) d.firstH else x) else if (j == k) h else x }
            val newTimes = if (kotlin.math.abs(feeds[k] - h) > 0.01 && times.zipWithNext().all { (a, c) -> c > a }) times else null
            val planned = (fed until n).map { d.bagsOf(it, n) }; val left = planned.sum()
            var split: List<Double>? = null; var dayBags: Double? = null
            if (kotlin.math.abs(planned[k - fed] - b) > 0.01) {
                if (n - fed == 1) dayBags = (0 until fed).sumOf { d.bagsOf(it, n) } + b
                else {
                    val bb = b.coerceIn(0.5, kotlin.math.max(0.5, left - 0.5 * (n - fed - 1)))
                    val others = planned.withIndex().filter { it.index != k - fed }; val os = others.sumOf { it.value }
                    val nb = planned.mapIndexed { i, x -> if (i == k - fed) bb else if (os > 1e-9) (left - bb) * x / os else (left - bb) / others.size }
                    val sh = d.sharesFor(n); val rem = 1.0 - sh.take(fed).sum()
                    split = sh.take(fed) + nb.map { rem * it / left }
                }
            }
            if (newTimes != null || split != null || dayBags != null) set(newTimes, split, dayBags)
        } }
        FeedingRows(d, o, nowH, onFeedCheck, onLaterFeeding, onFeedEmpty, onPlan)
        FeedTimeline(d, o, nowH, onTimes)
        CardRule()
        // v122: each hour's feed by that hour's air (sensors, else the weather), the feeding times on it
        FeedLadder(d, o, nowH)
        CardRule()
        GroupTitle("Where")
        // (v128: the second bags slider, "glance a pattern", is gone: the bags slider and the split show the same)
        FeedPourTable(d, o, pat)
        // v76: the floor plan's line only once it is the plan in force (grown or lifted birds); young birds follow the pans below
        if (!d.space.young) Text(d.space.why, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.testTag("space_why"))
        // v77: the feeding drawn on the farm view: a marker runs down each line from its hopper and fills the open pans
        FarmIso(iso.copy(fillReach = reach, byHand = o.manual, dayBags = d.dayBags, feedings = o.feedings), IsoView.FEED, Modifier.testTag("feeder_anim"))
        KeyLine(kindColor(PR) to "pan on", Color.White.copy(alpha = 0.55f) to "off", Color.White to "barricade", kindColor(I) to "ideal")
        // the first and last barricade: drag them along the house (5 ft steps), then set them from this day on
        if (onBarricades != null) {
            val all = pending ?: listOf(curFrom, curTo, curSideFrom, curSideTo)
            val shown = all[0] to all[1]
            fun snap(x: Float) = ((x / 5f).roundToInt() * 5f).toDouble().let { if (it > L - 2.5) L else it }
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BarricadeSlider(shown.first.toFloat(), shown.second.toFloat(), L.toFloat(), pending != null || !isSet, ideal = idealFrom.toFloat() to idealTo.toFloat(), onChange = { a0, b0 ->
                    val a = snap(a0); val b = snap(b0); if (b - a >= 10) pending = listOf(a, b, all[2], all[3]) }, modifier = Modifier.testTag("barricade_slider"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Barricades", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                    Text("ideal $idealText  ", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = kindColor(I),
                        maxLines = 1, softWrap = false, modifier = Modifier.testTag("barricade_ideal"))
                    Text(if (shown.first < 0.5 && shown.second > L - 0.5) "none" else ft(shown.first) + "–" + ft(shown.second) + " ft",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = kindColor(if (pending != null || !isSet) PR else E))
                }
                // barricades along the house (v60): the floor across the width, near wall to far wall (1 ft steps)
                BarricadeSlider(all[2].toFloat(), all[3].toFloat(), W.toFloat(), pending != null, ends = "near wall" to "far wall", onChange = { a0, b0 ->
                    val a = Math.round(a0).toDouble(); val b = Math.round(b0).toDouble().let { if (it > W - 0.5) W else it }
                    if (b - a >= 4) pending = listOf(all[0], all[1], a, b) }, modifier = Modifier.testTag("barricade_side_slider"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Across", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(if (all[2] < 0.5 && all[3] > W - 0.5) "none" else ft(all[2]) + "–" + ft(all[3]) + " ft",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = kindColor(if (pending != null) PR else E),
                        modifier = Modifier.testTag("barricade_side_text"))
                }
                if (pending != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Set from day ${d0.day}", style = MaterialTheme.typography.labelLarge, color = Color.Black,
                        modifier = Modifier.background(Color.White, RoundedCornerShape(10.dp)).clickable {
                            pending?.let { p -> onBarricades(p[0], p[1], p[2], p[3]) }; pending = null
                        }.padding(horizontal = 14.dp, vertical = 8.dp).testTag("barricade_set"))
                    Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Color.White,
                        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).clickable { pending = null }
                            .padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        }
        CardRule()
        GroupTitle("Numbers")
        // v102: the four that go with the floor; the rest opens on a tap
        val main = setOf("Feed per bird", "Pans", "Barricades", "Walk to feed")
        LineList(lines.filter { it.name in main })
        var all by rememberSaveable { mutableStateOf(false) }
        Text(if (all) "Less" else "More numbers · " + lines.count { it.name !in main }, style = MaterialTheme.typography.labelLarge, color = Color.White, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)).clickable { all = !all }.padding(vertical = 10.dp).testTag("feed_more"))
        if (all) LineList(lines.filter { it.name !in main })
    }
}

// =================================== 3. lifting ===================================

/**
 * Lifting: where the flock's meat is (in the house, lifted, dead and culled — each with its kilos and its share), the birds
 * lifted, livability, EPEF and what was produced. (v56: no target weight or harvest day — the app follows the flock and
 * its curves; FCR and cFCR are in Birds, one of each.)
 */
@Composable
fun LiftSection(d: OutputData, view: OutputData.NowView? = null, learnedCap: Double? = null) {
    val m = d.mass
    val crowd = remember(d, learnedCap) { d.crowd(learnedCap) }
    val lines = buildList {
        // v74: crowding first — the floor's cap, the days before the flock reaches it, the birds to lift to stay under it
        crowd?.let { c ->
            add(PLine("Density", v(U.kgFt2(c.nowKgM2), 2, d.vk), "kg/ft²", rangeTrend(c.nowKgM2, null, c.capKgM2),
                refs = listOf("cap " + Fmt.n(U.kgFt2(c.capKgM2), 2) to kindColor(MX)), actual = U.kgFt2(c.nowKgM2), max = U.kgFt2(c.capKgM2),
                band = 0.0 to U.kgFt2(c.capKgM2 - com.example.flock.domain.Congestion.MARGIN), dec = 2, tag = "crowd_density"))
            add(PLine("Days before crowding", vt(when (c.daysLeft) { null -> "14+"; 0 -> "now"; else -> c.daysLeft.toString() },
                if (c.daysLeft != null && c.daysLeft <= 3) MX else PR), "", null, refs = emptyList(), tag = "crowd_days",
                extra = { CrowdStrip(c) }))
            if (c.lift3 > 0 || c.deathsUp) add(PLine(if (c.deathsUp) "Deaths up · thin now" else "Lift to stay under",
                vi(c.lift3, PR), "birds", TrendMark(1, Grade.BAD), refs = listOf("3 days" to kindColor(PR), "7 days " + Fmt.i(c.lift7) to kindColor(PR)),
                sub = listOfNotNull(c.recentPct?.let { "deaths " + Fmt.n(it, 3) + " %/day" }, c.usualPct?.let { "usual " + Fmt.n(it, 3) }).joinToString(" · ").ifBlank { null },
                subKind = E, tag = "crowd_lift"))
        }
        // the day's own liftings, truck by truck (v59), as far as the time on the rail
        if (d.lapsToday.isNotEmpty()) {
            val h = view?.let { (it.hhmm.substringBefore(":").toIntOrNull() ?: 0) + (it.hhmm.substringAfter(":").toIntOrNull() ?: 0) / 60.0 } ?: 24.0
            val gone = d.liftedCountBy(h)
            add(PLine("Lifted today", vi(gone, P), "", null,
                refs = listOf(Fmt.n(d.liftedKgBy(h), 1) + " kg" to kindColor(P), "of " + Fmt.i(d.e.birdsLifted) to kindColor(P)),
                sub = d.lapsToday.joinToString("  ") { it.hhmm + " " + Fmt.i(it.birds) }, subKind = P, tag = "tile_lift_laps"))
        }
        // v61: what came in, what went out, and what the count says is left — with its sign when it does not add up
        add(PLine("Birds received", vi(d.placed, E), "", null,
            refs = listOfNotNull(if (d.reception > 0) "started with " + Fmt.i(d.entryBirds) to kindColor(E) else null),
            sub = if (d.reception > 0) "${Fmt.i(d.reception)} died on the way" else null, subKind = E, tag = "tile_received"))
        val lifted = m?.liftedBirds ?: d.liftTD
        val days = d.rows.filter { it.birdsLifted > 0 && it.dayNumber <= d.day }.map { it.dayNumber }
        val lk = if (d.e.birdsLifted > 0) P else E; val ck = if (d.mk == P) P else E
        add(PLine("Birds lifted", vi(lifted, lk), "", null, refs = listOf(Fmt.n(m?.liftedKg ?: d.liftKgTD, 1) + " kg" to kindColor(lk)),
            sub = if (days.isEmpty()) "none yet" else "days " + days.joinToString(","), subKind = if (days.isEmpty()) null else lk))
        add(PLine("Left by the count", vBook(d.bookLive, ck, d.countGap != null), "", null,
            refs = listOfNotNull(Fmt.i(d.mortTD) + " dead" to kindColor(ck), if (d.lameInPen > 0) Fmt.i(d.lameInPen) + " lame in pen" to kindColor(ck) else null),
            sub = d.countNote ?: "received − dead − lifted", subKind = null, tag = "tile_count"))
        if (m != null && m.liftedBirds > 0) add(PLine("Lifted, per bird", v(m.liftedKg / m.liftedBirds, 3, lk), "kg", null,
            refs = listOfNotNull(if (m.liftedToday > 0) "left " + Fmt.n(m.avgAfterKg * 1000, 0) + " g" to kindColor(PR) else null),
            sub = if (m.liftedToday > 0) "today ${m.liftedToday} · " + Fmt.n(m.liftAvgKg, 3) + " kg" else null, subKind = P))
        // v62: said, not hidden — the birds left would weigh outside −20 % / +10 % of the flock's average by the truck's kilos
        if (m != null && m.afterHeld) add(PLine("Birds left, weight", v(m.avgAfterKg * 1000, 0, PR), "g", null, refs = emptyList(),
            sub = "held at the limit: truck kilos and weighing disagree", tag = "tile_after_held"))
        add(PLine("Livability", v(d.e.livability, 2, d.mk), "%", trendOf(d.e.livability, 100 - d.comCumPct, Better.HIGHER, 1.0),
            100 - d.comCumPct, 100 - d.ceilingPct, 2, actual = d.e.livability))
        add(PLine("EPEF", v(d.epef, 1, d.fcrKind), "", trendOf(d.epef, d.epefCom, Better.HIGHER), d.epefCom, d.epefIdeal, 1, actual = d.epef))
        if (m != null) add(PLine("Produced", v(m.producedKg, 0, d.vk), "kg", null, refs = emptyList(),
            sub = Fmt.n(m.cumBwKg, 3) + " kg per bird, lifted ones too", subKind = d.vk))
    }
    SectionCard(GIcon.TRUCK, "Lifting", "lifting") {
        if (m != null) MeatShares(m, d.vk)
        LineList(lines)
    }
}

/**
 * v74: the next 14 days' density as a row of days, each against the cap: clear under it, amber within [Congestion.MARGIN] × 2,
 * red at or over it. The day it is reached is outlined.
 */
@Composable
private fun CrowdStrip(c: com.example.flock.domain.Congestion.Outlook) {
    Column(Modifier.fillMaxWidth().testTag("crowd_strip"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            c.ahead.forEachIndexed { i, k ->
                val col = when {
                    k >= c.capKgM2 -> com.example.ui.theme.StatusCrit
                    k >= c.capKgM2 - 2 * com.example.flock.domain.Congestion.MARGIN -> com.example.ui.theme.StatusWarn
                    else -> Color.White.copy(alpha = 0.18f)
                }
                Box(Modifier.weight(1f).height(14.dp).background(col, RoundedCornerShape(2.dp))
                    .then(if (i == c.daysLeft) Modifier.border(1.dp, Color.White, RoundedCornerShape(2.dp)) else Modifier))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("today", "+7", "+14").forEachIndexed { i, t ->
                Text(t, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.weight(1f),
                    textAlign = when (i) { 0 -> TextAlign.Start; 1 -> TextAlign.Center; else -> TextAlign.End })
            }
        }
    }
}

/**
 * Where the flock's meat is, read at a glance (v56): one line each — in the house, lifted, dead and culled — its name and
 * kilos above a thin bar filled to its share of all of it.
 */
@Composable
private fun MeatShares(m: com.example.flock.data.FlockCalc.Mass, liveKind: ValueKind) {
    val parts = listOf(Triple("In the house", m.liveKg, liveKind), Triple("Lifted", m.liftedKg, if (m.liftedToday > 0) P else E), Triple("Dead", m.deadKg, PR))
    val total = parts.sumOf { it.second }.takeIf { it > 0 } ?: return
    Column(Modifier.fillMaxWidth().testTag("meat_bar"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Where the meat is · ${Fmt.i(total.roundToInt())} kg in all", style = MaterialTheme.typography.labelLarge, color = Color.White)
        parts.forEach { (name, kg, kind) ->
            val share = kg / total
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(name, style = MaterialTheme.typography.labelMedium, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(Fmt.i(kg.roundToInt()) + " kg", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                        color = kindColor(kind), maxLines = 1, softWrap = false)
                    Text("  " + Fmt.n(share * 100, 1) + " %", style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont),
                        color = kindColor(kind), maxLines = 1, softWrap = false)
                }
                Canvas(Modifier.fillMaxWidth().height(3.dp)) {
                    drawRoundRect(Color.White.copy(alpha = 0.12f), size = size, cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f))
                    drawRoundRect(kindColor(kind), size = Size((share * size.width).toFloat().coerceAtLeast(2f), size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f, 2f))
                }
            }
        }
    }
}

// =================================== 4. air and ventilation ===================================

/**
 * Air and ventilation in four views of the same house (air · fans · pads · litter), the whole house small and still;
 * each view's numbers under it with their ideal and the place for a sensor's reading.
 */
@Composable
fun AirSection(d: OutputData, hour: Int, needs: com.example.flock.domain.FlockNeeds.State, weatherOn: Boolean, onWeatherOn: (Boolean) -> Unit,
               map: com.example.flock.models.HouseMap.Field?, ctl: com.example.flock.data.SensorReadingEntity? = null,
               dayCtl: List<com.example.flock.data.SensorReadingEntity> = emptyList()) {
    var view by rememberSaveable { mutableStateOf("air") }
    if (view == "pads") view = "air"          // v71: the pads are in the air view
    val iv = when (view) { "fans" -> IsoView.FANS; "litter" -> IsoView.LITTER; else -> IsoView.AIR }
    val layer = when (iv) { IsoView.AIR -> com.example.flock.models.HouseMap.Layer.HEAT; IsoView.LITTER -> com.example.flock.models.HouseMap.Layer.LITTER; else -> null }
    val iso = remember(d, hour, map) { isoFarmOf(d, d.feedPattern, d.penStartFt, d.barricadeFtNow, false, hour, map) }
    val e = d.e
    val h = d.envAt(hour)
    val sky = d.env?.at(hour)
    val l = remember(d, hour, ctl) { litterOf(d, hour, ctl) }
    val fans = h?.fans ?: d.minLevel.avgFans
    val fpm = d.airFpm(fans)
    val lv = d.minLevel
    val live = d.liveSafe.toDouble()
    val out = d.outsideHours.getOrNull(hour.coerceIn(0, 23))
    // the weather at the farm: hours gone by are as measured (green), hours to come a forecast (amber); the season's typical day projected
    val wx = if (d.outsideSource != com.example.flock.domain.BirdEnvironment.Source.WEATHER || d.isFuture || (d.isToday && hour > d.hour)) PR else P
    val maxAir = PhysiologicalEngine.maxAirSpeedFpm(d.day)
    // v71: the controller's numbers lead (green, measured); the app's ventilation plan gives the ideal, the min and the max;
    // the flock's own figure ("own", orange) is the day's average of the controller's readings so far. Without a reading the
    // value is "—": nothing that only a sensor in the house can know is projected.
    val VN = com.example.flock.domain.Ventilation
    val ctlLive = d.bookLive.coerceAtLeast(1).toDouble()
    fun own(f: (com.example.flock.data.SensorReadingEntity) -> Double?): Double? =
        dayCtl.filter { it.isReading }.mapNotNull(f).takeIf { it.isNotEmpty() }?.average()
    fun at(ep: Long) = java.time.Instant.ofEpochSecond(ep).atZone(farmZone(d.farm)).let { String.format("%02d:%02d", it.hour, it.minute) }
    val needCfm = d.plan.needCfm
    val capCfm = VN.capacityCfm(ctl?.airM3h, ctl?.onSec, ctl?.cycleSec)
    val cycle = ctl?.cycleSec
    val idealOn = if (capCfm != null && cycle != null) VN.idealOnSec(needCfm, capCfm, cycle) else null
    val ctlAirCfm = ctl?.airM3h?.let { it * VN.M3H_TO_CFM }
    val planChill = com.example.flock.engine.IbController.levelChill(lv, d.day, d.plan.comfort, d.fanCfm, d.plan.crossFt2)
    val maxChill = com.example.flock.engine.IbController.chillC(maxAir, d.day, d.plan.comfort)
    val outC = ctl?.gpsTemp ?: sky?.outC ?: out?.second
    val outRh = ctl?.gpsRh ?: sky?.outRh ?: out?.third
    val pad = if (outC != null && outRh != null) VN.padAdvice(ctl?.avgTemp, outC, outRh, hour) else null
    val lines: List<PLine> = when (view) {
        "fans" -> buildList {
            add(PLine("Ventilation level", ctl?.ventLevel?.let { vi(it, P) } ?: vt("—", NE), "", rangeTrend(ctl?.ventLevel?.toDouble(), d.plan.minLevel.toDouble(), d.plan.maxLevel.toDouble()),
                ideal = d.plan.minLevel.toDouble(), actual = ctl?.ventLevel?.toDouble(), min = d.plan.minLevel.toDouble(), max = d.plan.maxLevel.toDouble(), dec = 0,
                own = own { it.ventLevel?.toDouble() }, sub = if (ctl != null) at(ctl.epoch) else null,
                subKind = if (ctl != null) P else null, tag = "vent_level"))
            add(PLine("Fan on time", ctl?.onSec?.let { vi(it, P) } ?: vt("—", NE), "s", rangeTrend(ctl?.onSec?.toDouble(), idealOn, cycle?.toDouble()),
                ideal = idealOn ?: lv.on.toDouble().takeIf { lv.isTimer }, actual = ctl?.onSec?.toDouble(), min = idealOn, max = cycle?.toDouble(), dec = 0,
                own = own { it.onSec?.toDouble() },
                sub = if (idealOn != null) "of ${cycle} s · ideal ${Fmt.i(idealOn.roundToInt())} s"
                      else "plan " + (if (lv.isTimer) "${lv.on} / ${lv.off} s" else "running"),
                subKind = if (idealOn != null) P else I, tag = "fan_on"))
            add(PLine("Fan cycle", cycle?.let { vi(it, P) } ?: vt("—", NE), "s", rangeTrend(cycle?.toDouble(), null, VN.CYCLE_MAX_S.toDouble()),
                ideal = VN.CYCLE_PREFERRED_S.toDouble(), actual = cycle?.toDouble(), max = VN.CYCLE_MAX_S.toDouble(), dec = 0,
                tag = "fan_cycle"))
            add(PLine("Minimum air", ctlAirCfm?.let { v(it / ctlLive, 3, P) } ?: vt("—", NE), "cfm per bird", rangeTrend(ctlAirCfm?.div(ctlLive), needCfm / ctlLive, null),
                ideal = needCfm / ctlLive, actual = ctlAirCfm?.div(ctlLive), min = needCfm / ctlLive, dec = 3,
                own = own { r -> r.airM3h?.let { it * VN.M3H_TO_CFM / ctlLive } },
                sub = "house " + (ctl?.airM3h?.let { Fmt.i((it * VN.M3H_TO_CFM).roundToInt()) } ?: "—") + " cfm · needs " + Fmt.i(needCfm.roundToInt()) + " cfm",
                subKind = if (ctl != null) P else I, tag = "min_air"))
            val burstFpm = capCfm?.let { it / d.plan.crossFt2 }
            add(PLine("Air speed (fans on)", burstFpm?.let { v(it, 0, P) } ?: vt("—", NE), "ft/min", rangeTrend(burstFpm, null, maxAir),
                actual = burstFpm, max = maxAir, dec = 0, tag = "air_speed"))
            // v129: the side holes' least open area for the fans running (else the minimum air) at the pressure that throws the air to the
            // middle of the house (by its width; more when the house is much warmer than outside), and the pads' face speed with every
            // tunnel fan on against the most the pads' thickness takes (research 17 Dec 2026). Pressure in inches of water.
            run {
                val q = capCfm ?: needCfm
                val tgtC = ctl?.targetTemp ?: e.tempIdeal
                val pIn = VN.sidePressureIn(d.farm.usableWidthFt, outC?.let { tgtC - it })
                val area = VN.sideAreaFt2(q, pIn)
                val measIn = e.measuredPressure?.takeIf { it > 0 }?.let { it / VN.PA_PER_IN }
                add(PLine("Side holes", v(area, 0, PR), "ft² open at least", null, refs = listOfNotNull(
                    "at " + Fmt.n(pIn, 2) + " in" to kindColor(I),
                    measIn?.let { "measured " + Fmt.n(it, 2) + " in" to kindColor(P) }),
                    sub = Fmt.i(VN.holeFpm(pIn).roundToInt()) + " ft/min · " + Fmt.i(q.roundToInt()) + " cfm", subKind = if (capCfm != null) P else I, tag = "air_side_holes"))
                val tunnel = d.farm.fanCount * d.farm.fanRatedCfm * (1 - d.farm.fanDerate)
                if (tunnel > 0) {
                    val padMax = VN.padMaxFpm(d.farm.padThickIn)
                    val face = if (d.farm.padAreaFt2 > 0) tunnel / d.farm.padAreaFt2 else null
                    add(PLine("Through the pads", face?.let { v(it, 0, PR) } ?: vt("—", NE), "ft/min", rangeTrend(face, null, padMax),
                        actual = face, max = padMax, dec = 0, refs = listOf(
                            "max " + Fmt.i(padMax.roundToInt()) to kindColor(MX),
                            "least pad " + Fmt.i(VN.padLeastFt2(tunnel, d.farm.padThickIn).roundToInt()) + " ft²" to kindColor(I)),
                        sub = Fmt.i(d.farm.padAreaFt2.roundToInt()) + " ft² · " + Fmt.n(d.farm.padThickIn, 0) + " in · " + Fmt.i(tunnel.roundToInt()) + " cfm · house " +
                            Fmt.n(VN.TUNNEL_LO_IN, 2) + "–" + Fmt.n(VN.TUNNEL_HI_IN, 2) + " in", subKind = E, tag = "air_pads_face"))
                    add(PLine("Open end, no pads", v(tunnel / VN.OPEN_MAX_FPM, 0, PR), "ft² open at least", null, refs = listOf(
                        "≤ " + Fmt.i(VN.OPEN_MAX_FPM.roundToInt()) + " ft/min" to kindColor(MX)), tag = "air_open_end"))
                }
            }
            add(PLine("Chill", ctl?.chill?.let { v(it, 1, P) } ?: vt("—", NE), "°C", rangeTrend(ctl?.chill, null, maxChill),
                ideal = planChill, actual = ctl?.chill, max = maxChill, own = own { it.chill }, tag = "chill"))
            add(PLine("Set temperature", ctl?.targetTemp?.let { v(it, 1, P) } ?: vt("—", NE), "°C", ctl?.targetTemp?.let { trendOf(it, d.plan.set, Better.CLOSER, 1.0) },
                ideal = d.plan.set, actual = ctl?.targetTemp, better = Better.CLOSER, refs = listOf("plan " + Fmt.n(d.plan.set, 1) to kindColor(I),
                    "heat on " + Fmt.n(d.plan.heat, 1) to kindColor(I)), sub = "comfort " + Fmt.n(d.plan.comfort, 1) + " °C still air", subKind = I, tag = "set_temp"))
            add(PLine("Heaters", vt(when (ctl?.heaterOn) { 1 -> "on"; 0 -> "off"; else -> "—" }, if (ctl != null) P else NE), "", null, refs = emptyList(),
                sub = "plan: on below " + Fmt.n(d.plan.heat, 1) + " °C" + (ctl?.avgTemp?.let { " · house " + Fmt.n(it, 1) } ?: ""), subKind = I, tag = "heaters"))
            add(PLine("Exhaust fans on", vt(ctl?.fans?.ifBlank { null }?.replace("-", "none") ?: "—", if (ctl != null) P else NE), "", null,
                refs = listOf("allowed ${d.plan.maxFans}" to kindColor(MX)), tag = "fans_on"))
            add(PLine("Air changes", ctlAirCfm?.takeIf { d.houseVolFt3 > 0 }?.let { v(it * 60 / d.houseVolFt3, 1, P) } ?: vt("—", NE), "per hour", null,
                refs = listOf("ideal " + Fmt.n(if (d.houseVolFt3 > 0) needCfm * 60 / d.houseVolFt3 else null, 1) to kindColor(I))))
        }
        "litter" -> buildList {
            add(PLine("Moisture", v(l.moisturePct, 1, PR), "%", rangeTrend(l.moisturePct, null, Litter.IDEAL_MOIST_HI), actual = l.moisturePct,
                max = Litter.MOIST_MAX, band = Litter.IDEAL_MOIST_LO to Litter.IDEAL_MOIST_HI, idealText = Fmt.n(Litter.IDEAL_MOIST_LO, 0) + "–" + Fmt.n(Litter.IDEAL_MOIST_HI, 0), sensor = true))
            add(PLine("Drying power", ctl?.humidity?.let { v(VN.litterDrying(it), 0, P) } ?: vt("—", NE), "pts", ctl?.humidity?.let { trendOf(VN.litterDrying(it), 25.0, Better.HIGHER) },
                ideal = 25.0, actual = ctl?.humidity?.let { VN.litterDrying(it) }, better = Better.HIGHER, refs = listOf("ideal ≥ 25" to kindColor(I)),
                sub = ctl?.humidity?.let { if (VN.litterDrying(it) <= 0) "wets the litter" else null }, subKind = if (ctl?.humidity != null) P else null, tag = "litter_drying"))
            add(PLine("Litter temp", v(l.tempC, 1, PR), "°C", rangeTrend(l.tempC, d.litterTemp.first, d.litterTemp.third), ideal = d.litterTemp.second, actual = l.tempC,
                min = d.litterTemp.first, max = d.litterTemp.third, sensor = true,
                sub = if (ctl?.avgTemp != null) "from the house air measured " + Fmt.n(ctl.avgTemp, 1) + " °C" else null, subKind = if (ctl?.avgTemp != null) P else null))
            add(PLine("Under drinkers", v(l.underDrinkersPct, 1, PR), "%", rangeTrend(l.underDrinkersPct, null, Litter.MOIST_MAX), actual = l.underDrinkersPct,
                max = Litter.MOIST_MAX, band = Litter.IDEAL_MOIST_LO to Litter.IDEAL_MOIST_HI, idealText = Fmt.n(Litter.IDEAL_MOIST_LO, 0) + "–" + Fmt.n(Litter.IDEAL_MOIST_HI, 0)))
            val reusedNh3 = com.example.flock.domain.AirLoad.nh3Ppm(ctlLive, com.example.flock.domain.AirLoad.nh3ReusedG(d.day), airCfmOf(d, hour, ctl))
            add(PLine("Ammonia", v(l.nh3Ppm, 1, PR), "ppm", rangeTrend(l.nh3Ppm, null, Litter.NH3_MAX), actual = l.nh3Ppm, max = Litter.NH3_MAX,
                band = 0.0 to Litter.NH3_IDEAL, idealText = "≤ " + Fmt.n(Litter.NH3_IDEAL, 0), sensor = true,
                sub = "new bedding · reused " + Fmt.n(reusedNh3, 1) + " ppm · " + Fmt.i(airCfmOf(d, hour, ctl).roundToInt()) + " cfm", subKind = PR, tag = "nh3"))
            add(PLine("Depth", v(U.inch(l.depthCm), 1, PR), "in", null, actual = U.inch(l.depthCm), band = U.inch(Litter.IDEAL_DEPTH_LO) to U.inch(Litter.IDEAL_DEPTH_HI),
                idealText = Fmt.n(U.inch(Litter.IDEAL_DEPTH_LO), 1) + "–" + Fmt.n(U.inch(Litter.IDEAL_DEPTH_HI), 1), sub = "bedding " + Fmt.n(U.inch(l.beddingCm), 1) + " in", subKind = I))
            add(PLine("Caked floor", v(l.cakedPct, 1, PR), "%", rangeTrend(l.cakedPct, null, 20.0), ideal = 0.0, actual = l.cakedPct, max = 20.0))
        }
        else -> buildList {
            // v70: the house's temperature and humidity are measured, never projected
            val ctlT = ctl?.avgTemp; val ctlRh = ctl?.humidity
            add(PLine("Temperature", if (ctlT != null) v(ctlT, 1, P) else vt("—", NE), "°C", rangeTrend(ctlT, e.tempMin, e.tempMax),
                ideal = e.tempIdeal, actual = ctlT, min = e.tempMin, max = e.tempMax, tag = "air_temp", own = own { it.avgTemp },
                sub = if (ctl != null) at(ctl.epoch) + (ctl.targetTemp?.let { " · set " + Fmt.n(it, 1) } ?: "") else null,
                subKind = if (ctl != null) P else null))
            add(PLine("Humidity", if (ctlRh != null) v(ctlRh, 0, P) else vt("—", NE), "%", rangeTrend(ctlRh, e.rhMin, e.rhMax),
                ideal = e.rhIdeal, actual = ctlRh, min = e.rhMin, max = e.rhMax, dec = 0, tag = "air_rh", own = own { it.humidity },
                sub = if (ctl != null) at(ctl.epoch) + (ctl.targetHum?.let { " · set " + Fmt.n(it, 0) } ?: "") else null,
                subKind = if (ctl != null) P else null))
            add(PLine("Birds feel", ctl?.feltTemp?.let { v(it, 1, P) } ?: vt("—", NE), "°C", ctl?.feltTemp?.let { trendOf(it, d.plan.comfort, Better.CLOSER) },
                ideal = d.plan.comfort, actual = ctl?.feltTemp, better = Better.CLOSER, own = own { it.feltTemp },
                refs = listOf("ideal " + Fmt.n(d.plan.comfort, 1) to kindColor(I)), sub = ctl?.chill?.let { "chill " + Fmt.n(it, 1) + " °C" },
                subKind = if (ctl != null) P else null, tag = "air_felt"))
            // v120: what the flock puts into the air (CIGR 2002) and what it makes in the air the fans move
            val cfmNow = airCfmOf(d, hour, ctl); val tNow = houseCOf(d, hour, ctl); val kgNow = d.bw / 1000.0
            val co2 = com.example.flock.domain.AirLoad.co2Ppm(ctlLive, kgNow, tNow, cfmNow)
            val co2Max = com.example.flock.domain.AirLoad.CO2_MAX_PPM
            add(PLine("CO₂", co2?.let { vi(it.roundToInt(), PR) } ?: vt("—", NE), "ppm", rangeTrend(co2, null, co2Max), actual = co2, max = co2Max, dec = 0,
                refs = listOf("max " + Fmt.i(co2Max.roundToInt()) to kindColor(MX)), sub = Fmt.i(cfmNow.roundToInt()) + " cfm", subKind = PR, tag = "air_co2"))
            val wetLh = com.example.flock.domain.AirLoad.moistureLh(ctlLive, kgNow, tNow)
            add(PLine("Water breathed out", vi(wetLh.roundToInt(), PR), "L an hour", null, refs = emptyList(), dec = 0,
                sub = "heat " + Fmt.i((ctlLive * com.example.flock.domain.AirLoad.heatW(kgNow, tNow) / 1000.0).roundToInt()) + " kW", subKind = PR, tag = "air_water"))
            // the pads in the air view (v71): whether they would help now, and how much they could cool the outside air
            add(PLine("Pads", vt(pad?.pads?.word ?: "—", I), "", null,
                refs = listOfNotNull(pad?.let { "could cool to " + Fmt.n(it.padAirC, 1) + " °C" to kindColor(I) }),
                sub = pad?.why ?: "no outside weather", subKind = null, tag = "pads"))
            add(PLine("Pad layout", vt(if (d.farm.padLayout == "c") "C-type" else "side by side", NE), "", null, refs = emptyList(),
                sub = Fmt.n(d.farm.padAreaFt2, 0) + " ft² · ${d.farm.padCount} pads · wet / dry " + listOf(e.padWetMin, e.padDryMin).joinToString(" / ") { Fmt.n(it, 0) } + " min", subKind = E))
            add(PLine("Outside", v(outC, 1, if (ctl?.gpsTemp != null) P else wx), "°C", null,
                refs = listOfNotNull(Fmt.n(outRh, 0) + " % RH" to kindColor(if (ctl?.gpsRh != null) P else wx),
                    outC?.let { c -> outRh?.let { "wet bulb " + Fmt.n(VN.wetBulbC(c, it), 1) to kindColor(I) } }),
                sub = if (ctl?.gpsTemp != null) "farm GPS" else d.env?.let { "low " + Fmt.n(it.outMinC, 1) + " · high " + Fmt.n(it.outMaxC, 1) },
                subKind = if (ctl?.gpsTemp != null) null else wx))
            add(PLine("Static pressure", v(e.measuredPressure, 1, P), "Pa", rangeTrend(e.measuredPressure, 20.0, 25.0), actual = e.measuredPressure,
                band = 20.0 to 25.0, idealText = "20–25", sensor = true))
            add(PLine("CO₂", v(e.measuredCo2, 0, P), "ppm", rangeTrend(e.measuredCo2, null, e.co2Max), actual = e.measuredCo2, max = e.co2Max, sensor = true))
            add(PLine("Body temp", v(h?.r?.bodyTempC, 1, PR), "°C", h?.r?.bodyTempC?.let { rangeTrend(it, d.bodyTemp.first, d.bodyTemp.third) },
                ideal = d.bodyTemp.second, actual = h?.r?.bodyTempC, min = d.bodyTemp.first, max = d.bodyTemp.third))
            add(PLine("Panting now", vt(pct(needs.panting), PR), "%", null, refs = emptyList(), sub = "likelihood"))
            add(PLine("Light", v(d.lightH, 1, E), "h", null,
                refs = listOf("ideal " + Fmt.n(e.lightHours, 1) + " h · " + Fmt.n(d.lightLux.first, 0) + "–" + Fmt.n(d.lightLux.second, 0) + " lux" to kindColor(I)), sub = "dark " + Fmt.n(24 - d.lightH, 1) + " h", subKind = P, sensor = true))
            if (d.envOn && d.env != null) add(PLine("Weather on the day", vt(Fmt.signed((d.envFeedF - 1) * 100, 1), PR), "% feed", null,
                refs = listOf("water " + Fmt.signed((d.envWaterF - 1) * 100, 1) + " %" to kindColor(PR), "growth " + Fmt.signed((d.envGainF - 1) * 100, 1) + " %" to kindColor(PR))))
        }
    }
    SectionCard(GIcon.FAN, "Air and ventilation", "air", trailing = {
        Text("weather", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = if (weatherOn) 0.9f else 0.5f))
        Spacer(Modifier.width(6.dp))
        androidx.compose.material3.Switch(checked = weatherOn, onCheckedChange = onWeatherOn, modifier = Modifier.testTag("weather_switch"),
            colors = androidx.compose.material3.SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = Color.White,
                uncheckedThumbColor = Color.White.copy(alpha = 0.7f), uncheckedTrackColor = Color.Black, uncheckedBorderColor = Color.White.copy(alpha = 0.5f)))
    }) {
        PickChips(listOf("air" to "Air", "fans" to "Fans", "litter" to "Litter"), view, { view = it }, "air_view")
        // v107: with a controller the house is drawn once, in the card above, on its readings; without one the modelled house stands here
        val drawnAbove = dayCtl.any { it.isReading }
        if (!drawnAbove) FarmIso(iso, iv, zoomable = false, layer = layer)
        if (iv == IsoView.FANS) FanBank(iso)
        if (!drawnAbove && layer != null && map != null) LayerKey(map, layer)
        LineList(lines)
        if (view == "litter") LitterSideView(l, d.litterTemp.second)
    }
}

/** The fans on the end wall, numbered, those running now lit — in the order the controller starts them. */
@Composable
private fun FanBank(f: IsoFarm) {
    if (f.fans <= 0) return
    val lit = f.fanOrder.take(f.fansRunning.roundToInt().coerceIn(if (f.fansRunning > 0.05) 1 else 0, f.fans)).toSet()
    // time for the blades: a running fan turns; on a timer it turns for its on-share of each cycle (shown 20 × faster)
    val clock = rememberSceneClock()
    val cycle = (f.fanOnS + f.fanOffS).takeIf { it > 0 }
    val onNow by remember(cycle, f.fanOnS) { androidx.compose.runtime.derivedStateOf { cycle == null || ((clock.t * 20f) % cycle) < f.fanOnS } }
    Row(clock.mod.fillMaxWidth().testTag("fan_bank"), horizontalArrangement = Arrangement.SpaceEvenly) {
        (1..f.fans).forEach { k ->
            val on = k in lit
            val spinning = on && onNow
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Canvas(Modifier.size(22.dp)) {
                    val r = size.minDimension / 2 - 1.5f
                    if (on) drawCircle(Color.White.copy(alpha = if (spinning) 0.25f else 0.12f), r, center)
                    drawCircle(if (on) Color.White else Color.White.copy(alpha = 0.35f), r, center, style = Stroke(1.5f))
                    val turn = if (spinning) clock.t * 12.0 + k else 0.3 * k
                    for (b in 0 until 3) { val a = b * 2 * Math.PI / 3 + turn
                        drawLine(if (on) Color.White else Color.White.copy(alpha = 0.3f), center, Offset(center.x + (r * 0.8f * kotlin.math.cos(a)).toFloat(), center.y + (r * 0.8f * kotlin.math.sin(a)).toFloat()), 1.5f) }
                }
                Text("$k", style = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.NumberFont),
                    color = if (on) Color.White else Color.White.copy(alpha = 0.45f))
            }
        }
    }
}

// =================================== 5. water ===================================

/** Water: the refills, and the water numbers with their ideals (no house drawing: the numbers say it). */
@Composable
fun WaterSection(d: OutputData, needs: com.example.flock.domain.FlockNeeds.State, onFarmChange: ((com.example.flock.data.FarmEntity) -> Unit)?,
                 view: OutputData.NowView? = null) {
    val e = d.e
    val factor = if (d.refillF > 0) d.refillF else 1.0
    val lim = d.walkLimits
    val lines = buildList {
        if (view != null) add(PLine("Drunk so far", v(view.drunkL, 0, PR), "L", null,
            refs = listOf(Fmt.n(if (d.waterL > 0) view.drunkL * 100 / d.waterL else 0.0, 0) + " % of the day" to kindColor(PR)), sub = "by " + view.hhmm, tag = "tile_drunk_now"))
        add(PLine("Water today", v(d.waterL, 0, PR), "L", trendOf(d.waterL, d.waterIdealL, Better.CLOSER), null, d.waterIdealL, 0, Better.CLOSER,
            sub = "${d.waterRefills} " + (if (d.waterRefills == 1) "refill" else "refills") + " of " + d.tankL.roundToInt() + " L", subKind = PR, actual = d.waterL, tag = "tile_water"))
        add(PLine("Water per bird", v(d.waterPerBird, 1, PR), "mL", trendOf(d.waterPerBird, d.waterIdealPerBird, Better.CLOSER), null,
            d.waterIdealPerBird, 1, Better.CLOSER, actual = d.waterPerBird))
        add(PLine("Water per hour, lit", v(d.waterL / d.lightH, 1, PR), "L", null,
            refs = listOf("ideal " + Fmt.n(e.drinkerFlowLHrLine.takeIf { it > 0 }, 1) + " L/h per line" to kindColor(I))))
        add(PLine("Walk to water", v(U.ft(d.waterWalkM), 1, PR), "ft", rangeTrend(d.waterWalkM, null, lim.maxM),
            refs = listOf("ideal ≤ " + Fmt.n(U.ft(lim.safeM), 1) to kindColor(I), "max " + Fmt.n(U.ft(lim.maxM), 1) to kindColor(MX)), actual = U.ft(d.waterWalkM), max = U.ft(lim.maxM), band = 0.0 to U.ft(lim.safeM),
            tag = "line_walk_water", extra = { WalkWaterDrawing(d) }))
        add(PLine("Birds per nipple", v(d.birdsPerNipple, 1, PR), "", d.birdsPerNipple?.let { rangeTrend(it, null, d.birdsPerNippleMax) },
            refs = listOf("max " + Fmt.n(d.birdsPerNippleMax, 0) to kindColor(MX)), actual = d.birdsPerNipple, max = d.birdsPerNippleMax))
        add(PLine("Nipple height", v(d.drinkerHtIn, 1, I), "in", null, refs = listOf("pressure " + Fmt.n(e.drinkerPressureIn.takeIf { it > 0 }, 2) + " in" to kindColor(I))))
        add(PLine("Nipple flow", vt(Fmt.n(d.nippleFlow.first, 0) + "–" + Fmt.n(d.nippleFlow.second, 0), I), "mL/min", null, refs = emptyList(), sub = "for the age", sensor = true))
        add(PLine("Water temp", v(e.waterTempC, 1, P), "°C", rangeTrend(e.waterTempC, 18.0, 21.0), actual = e.waterTempC, band = 18.0 to 21.0, idealText = "18–21", sensor = true))
        add(PLine("Water pH", v(e.waterPh, 2, P), "", rangeTrend(e.waterPh, 6.0, 6.8), actual = e.waterPh, band = 6.0 to 6.8, idealText = "6.0–6.8", sensor = true))
        add(PLine("Thirsty now", vt(pct(needs.thirsty), PR), "%", null, refs = emptyList(), sub = "likelihood"))
    }
    SectionCard(GIcon.WATER, "Water", "water") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("refill ×", style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1, softWrap = false)
            listOf(1.0, 2.0, 3.0, 4.0).forEach { mlt ->
                val on = abs(factor - mlt) < 0.01
                Text("${mlt.roundToInt()}×", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                    color = if (on) Color.Black else Color.White, maxLines = 1, softWrap = false, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).background(if (on) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .border(1.dp, Color.White.copy(alpha = if (on) 1f else 0.35f), RoundedCornerShape(8.dp))
                        .clickable(enabled = onFarmChange != null) { onFarmChange?.invoke(d.farm.copy(waterRefillFactor = mlt)) }.padding(vertical = 6.dp)
                        .testTag("refill_${mlt.toInt()}"))
            }
        }
        LineList(lines)
    }
}

// =================================== 6. trends (with the graphs and the book) ===================================

/**
 * The flock's trends that rest on what was counted and weighed: the start, the removals, the average daily gain, the
 * first week's and the last week's deaths. (v54: no FCR over 7 days — daily feed entries swing too much — no "days
 * ahead", no 3 / 7-day advice, no projection check.)
 */
@Composable
fun TrendsSection(d: OutputData) {
    val k = d.kpis
    val lines = listOf(
        PLine("Placed", vi(d.placed, E), "", null, refs = listOf("started " + Fmt.i(d.entryBirds) to kindColor(E)),
            sub = "reception ${d.reception} · " + Fmt.n(d.receptionPct, 2) + " %", subKind = E),
        PLine("Removed", vi(d.mortTD, d.mk), "", null, refs = listOf("dead ${d.mortTD - d.lameTD}" to kindColor(d.mk), "culls ${d.lameTD}" to kindColor(E))),
        PLine("Daily gain, average", v(k.adg, 1, d.vk), "g", trendOf(k.adg, d.adgCom, Better.HIGHER), d.adgCom, d.adgIdeal, 1, actual = k.adg),
        PLine("First week deaths", v(k.firstWeekMortPct, 2, if (k.firstWeekComplete) (if (d.day <= 7) P else E) else PR), "%", trendOf(k.firstWeekMortPct, d.firstWeekMortCom, Better.LOWER),
            d.firstWeekMortCom, d.firstWeekMortIdeal, 2, Better.LOWER, actual = k.firstWeekMortPct),
        PLine("Deaths, last 7 days", v(k.mort7Pct, 2, d.mk), "%", trendOf(k.mort7Pct, d.mort7Com, Better.LOWER), d.mort7Com, null, 2, Better.LOWER, actual = k.mort7Pct)
    )
    SectionCard(GIcon.TREND, "Trends", "trends") { LineList(lines) }
}

/**
 * Two handles on a thin line (v56: the Material slider was too thick): drag the nearer handle, or tap to move it there.
 * [from] and [to] are in 0…[max]; [onChange] gets the handles where the finger puts them.
 */
/**
 * The barricades under the house drawing (v58): the house from front to back as a thin line, the birds' floor between the
 * two barricades drawn bright, each barricade a short upright with a round grip and its feet above it — drag either one,
 * or tap where it should go. [moving]: not set yet (amber), else as set (green).
 */
@Composable
fun BarricadeSlider(from: Float, to: Float, max: Float, moving: Boolean, ideal: Pair<Float, Float>? = null, ends: Pair<String, String> = "front" to "back",
                    onChange: (Float, Float) -> Unit, modifier: Modifier = Modifier) {
    val cur by androidx.compose.runtime.rememberUpdatedState(from to to)
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    // the house drawing above sits 12 dp in from the left and 8 dp from the right: the slider's ends sit under the house's ends
    val padL = 12.dp; val padR = 8.dp
    val dens = androidx.compose.ui.platform.LocalDensity.current.density
    fun moved(xPx: Float, width: Float, padPx: Float, which: Int) {
        val v = ((xPx - padPx) / (width - padPx - padR.value * dens) * max).coerceIn(0f, max)
        if (which == 0) change(minOf(v, cur.second), cur.second) else change(cur.first, maxOf(v, cur.first))
    }
    fun nearer(x: Float, width: Float, padPx: Float): Int {
        val w = width - padPx - padR.value * dens
        return if (abs(x - (padPx + cur.first / max * w)) <= abs(x - (padPx + cur.second / max * w))) 0 else 1
    }
    val accent = kindColor(if (moving) PR else P)
    Canvas(modifier.ownLayer().fillMaxWidth().height(66.dp)
        .pointerInput(max) {
            var which = 0
            detectHorizontalDragGestures(onDragStart = { o -> which = nearer(o.x, size.width.toFloat(), padL.toPx()) }) { ch, _ ->
                ch.consume(); moved(ch.position.x, size.width.toFloat(), padL.toPx(), which) }
        }
        .pointerInput(max) {
            detectTapGestures { o -> moved(o.x, size.width.toFloat(), padL.toPx(), nearer(o.x, size.width.toFloat(), padL.toPx())) }
        }) {
        val padPx = padL.toPx(); val w = size.width - padPx - padR.toPx()
        val y = size.height - 28.dp.toPx()   // v115: the ends' names clear of the ideal marks
        val xa = padPx + from / max * w; val xb = padPx + to / max * w
        val paint = android.graphics.Paint().apply { isAntiAlias = true; typeface = com.example.ui.theme.AppFonts.mono; textSize = 11.dp.toPx() }
        // the house, front to back, and its ends named
        drawLine(Color.White.copy(alpha = 0.3f), Offset(padPx, y), Offset(padPx + w, y), 1.5.dp.toPx())
        listOf(padPx, padPx + w).forEach { x -> drawLine(Color.White.copy(alpha = 0.3f), Offset(x, y - 5.dp.toPx()), Offset(x, y + 5.dp.toPx()), 1.dp.toPx()) }
        paint.color = Color.White.copy(alpha = 0.5f).toArgb(); paint.textSize = 10.dp.toPx()
        paint.textAlign = android.graphics.Paint.Align.LEFT; drawContext.canvas.nativeCanvas.drawText(ends.first, padPx, size.height - 5.dp.toPx(), paint)
        paint.textAlign = android.graphics.Paint.Align.RIGHT; drawContext.canvas.nativeCanvas.drawText(ends.second, padPx + w, size.height - 5.dp.toPx(), paint)
        // the birds' floor
        drawLine(accent, Offset(xa, y), Offset(xb, y), 3.dp.toPx())
        // the ideal barricades (v59): blue marks under the line, where the floor would hold the birds at the ideal density
        ideal?.let { (ia, ib) ->
            val blue = kindColor(I)
            val xi = padPx + ia / max * w; val xj = padPx + ib / max * w
            drawLine(blue.copy(alpha = 0.7f), Offset(xi, y + 7.dp.toPx()), Offset(xj, y + 7.dp.toPx()), 1.5.dp.toPx(),
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
            listOf(xi, xj).forEach { x ->
                val tri = androidx.compose.ui.graphics.Path().apply { moveTo(x, y + 2.dp.toPx()); lineTo(x - 4.dp.toPx(), y + 9.dp.toPx()); lineTo(x + 4.dp.toPx(), y + 9.dp.toPx()); close() }
                drawPath(tri, blue)
            }
        }
        // each barricade: an upright, a grip, its feet
        paint.textSize = 11.dp.toPx(); paint.color = Color.White.toArgb(); paint.textAlign = android.graphics.Paint.Align.CENTER
        listOf(xa to from, xb to to).forEach { (x, ft) ->
            drawLine(Color.White, Offset(x, y - 13.dp.toPx()), Offset(x, y + 5.dp.toPx()), 2.dp.toPx())
            drawCircle(Color.White, 6.dp.toPx(), Offset(x, y - 13.dp.toPx()))
            drawCircle(Color.Black, 2.dp.toPx(), Offset(x, y - 13.dp.toPx()))
            val tx = x.coerceIn(padPx + 12.dp.toPx(), padPx + w - 12.dp.toPx())
            drawContext.canvas.nativeCanvas.drawText(Math.round(ft).toString(), tx, y - 23.dp.toPx(), paint)
        }
    }
}

@Composable
fun ThinRangeSlider(from: Float, to: Float, max: Float, onChange: (Float, Float) -> Unit, modifier: Modifier = Modifier) {
    val cur by androidx.compose.runtime.rememberUpdatedState(from to to)
    val change by androidx.compose.runtime.rememberUpdatedState(onChange)
    fun moved(xPx: Float, width: Float, which: Int) {
        val v = (xPx / width * max).coerceIn(0f, max)
        if (which == 0) change(minOf(v, cur.second), cur.second) else change(cur.first, maxOf(v, cur.first))
    }
    Canvas(modifier.fillMaxWidth().height(26.dp)
        .pointerInput(max) {
            var which = 0
            detectHorizontalDragGestures(onDragStart = { o ->
                val w = size.width.toFloat(); which = if (abs(o.x - cur.first / max * w) <= abs(o.x - cur.second / max * w)) 0 else 1
            }) { ch, _ -> ch.consume(); moved(ch.position.x, size.width.toFloat(), which) }
        }
        .pointerInput(max) {
            detectTapGestures { o -> val w = size.width.toFloat()
                moved(o.x, w, if (abs(o.x - cur.first / max * w) <= abs(o.x - cur.second / max * w)) 0 else 1) }
        }) {
        val y = size.height / 2
        val xa = from / max * size.width; val xb = to / max * size.width
        drawLine(Color.White.copy(alpha = 0.25f), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.9f), Offset(xa, y), Offset(xb, y), 2.dp.toPx())
        listOf(xa, xb).forEach { x -> drawCircle(Color.White, 6.dp.toPx(), Offset(x, y)); drawCircle(Color.Black, 2.dp.toPx(), Offset(x, y)) }
    }
}

/**
 * v76: one line at the next feeding, bags and kg; then the pans. (v102: the feedings themselves are the rows on top of the card.)
 */
@Composable
fun FeedPourTable(d: OutputData, o: OutputData.FeedOption, pat: OutputData.PanPattern) {
    val num = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val name = MaterialTheme.typography.labelLarge
    val small = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val dim = Color.White.copy(alpha = 0.6f)
    val pr = kindColor(PR)
    @Composable fun row(label: String, bags: Double, note: String, tag: String, digits: Int = 1) {
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).testTag(tag), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1.6f)) {
                Text(label, style = name, color = Color.White, maxLines = 1)
                Text(note, style = small, color = dim, maxLines = 1, softWrap = false)
            }
            Text(Fmt.n(bags, digits), style = num, color = pr, maxLines = 1, softWrap = false, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text(Fmt.i((bags * d.bagKg).roundToInt()), style = num, color = pr, maxLines = 1, softWrap = false, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
        }
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).testTag("feed_pour"), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.6f))
            Text("bags", style = small, color = dim, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            Text("kg", style = small, color = dim, textAlign = TextAlign.End, modifier = Modifier.weight(1.1f))
        }
        row("Each line", d.bagsOf(if (d.poured.size < o.feedings) d.poured.size else 0, o.feedings) / max(1, d.feederLines), "× ${d.feederLines} lines", "feed_line", 2)
        // v79: the pans as a short drawing of one line, the pattern in words over it
        Spacer(Modifier.height(10.dp))
        PanStrip(d, o, pat)
    }
}

/** v137: how long a handle let go waits for the page to say the same */
const val SETTLE_MS = 700L

/** v96: one point on the bags slider: min, ideal, com, predicted or max, and its bags. */
data class BagMark(val name: String, val bags: Double, val color: Color, val plan: Boolean = false)

fun bagMarksOf(d: OutputData): List<BagMark> {
    val mid = listOfNotNull(BagMark("ideal", d.idealBags, kindColor(I)), d.comBags?.let { BagMark("com", it, kindColor(C)) },
        // v140: the need with the house now, when it is half a bag or more off the plan: a tap takes it
        d.needNowBags?.takeIf { !d.allLoaded && abs(it - d.needBags) >= 0.5 }?.let { BagMark("now", Math.round(it * 2) / 2.0, Color(0xFF8FD4B0)) },
        BagMark("predicted", d.needBags, kindColor(PR), plan = true)).filter { it.bags > 0 }.sortedBy { it.bags }
    // v106: in the order of their bags: the company's chart may lie past the most birds of this weight take
    return (mid + BagMark("min", d.feedMinBags, kindColor(MN)) + BagMark("max", d.feedMaxBags, kindColor(MX))).sortedBy { it.bags }
}

/**
 * v96: the day's bags on a slider from min to max, the ideal, the company's and the predicted marked on it. Drag the knob to any
 * half bag, or tap a name for exactly its number (v114: only a drag that starts on the knob sets it, so scrolling past cannot). [onMove] while the finger moves, [onSet] when it lets go (null: the predicted).
 */
@Composable
fun BagsSlider(bags: Double, marks0: List<BagMark>, picked: Boolean, onMove: (Double) -> Unit, onSet: (Double?) -> Unit,
               own: Pair<String, Double>? = null, /** v137: shown only, no knob, nothing to set */ locked: Boolean = false) {
    // v134: the farm's number as its own white mark, unless it is one of the marks already (a tapped ideal stays "ideal")
    val ownMark = own?.takeIf { (n, b) -> n == "loaded" || marks0.none { abs(it.bags - b) < 0.05 } }?.let { BagMark(it.first, it.second, Color.White) }
    val marks = (marks0 + listOfNotNull(ownMark)).sortedBy { it.bags }
    val lo = marks.minOf { it.bags }; val hi = marks.maxOf { it.bags }
    if (hi - lo < 0.1) return
    val moveNow by androidx.compose.runtime.rememberUpdatedState(onMove)
    val setNow by androidx.compose.runtime.rememberUpdatedState(onSet)
    // v137: the knob is under the finger, not at the last half bag worked out; let go, it waits at its half bag for the page
    var under by remember { mutableStateOf<Double?>(null) }
    var rest by remember { mutableStateOf<Double?>(null) }
    androidx.compose.runtime.LaunchedEffect(bags, rest) { rest?.let { if (abs(it - bags) > 1e-6) kotlinx.coroutines.delay(SETTLE_MS); rest = null } }
    val at = under ?: rest ?: bags
    val bagsNow by androidx.compose.runtime.rememberUpdatedState(rest ?: bags)
    val accent = if (ownMark != null) Color.White else kindColor(if (picked) P else PR)
    Column(Modifier.fillMaxWidth().testTag("bags_slider_box")) {
        Canvas(Modifier.ownLayer().fillMaxWidth().height(48.dp).testTag("bags_slider")
            .pointerInput(lo, hi, locked) {
                if (locked) return@pointerInput
                val pad = 14.dp.toPx()
                fun raw(x: Float): Double = lo + ((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * (hi - lo)
                fun at(x: Float): Double = (Math.round(raw(x) * 2) / 2.0).coerceIn(lo, hi)
                var last = lo; var from = lo; var held = false
                detectHorizontalDragGestures(onDragStart = { o ->
                    from = bagsNow; last = from
                    val knob = pad + ((from - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f) * (size.width - 2 * pad)
                    held = abs(o.x - knob) <= 36.dp.toPx()
                }, onDragEnd = { if (held) { rest = last; under = null; if (abs(last - from) > 1e-6) setNow(last) } }, onDragCancel = { if (held) { under = null; moveNow(from) } }) { ch, _ ->
                    if (held) { ch.consume(); under = raw(ch.position.x); val b = at(ch.position.x); if (b != last) { last = b; moveNow(b) } } }
            }) {
            val pad = 14.dp.toPx(); val w = size.width - 2 * pad; val y = size.height / 2
            fun x(v: Double) = pad + ((v - lo) / (hi - lo)).toFloat().coerceIn(0f, 1f) * w
            drawLine(Color.White.copy(alpha = 0.3f), Offset(pad, y), Offset(pad + w, y), 3.dp.toPx())
            drawLine(accent, Offset(pad, y), Offset(x(at), y), 3.dp.toPx())
            marks.forEach { m -> drawLine(m.color, Offset(x(m.bags), y - 11.dp.toPx()), Offset(x(m.bags), y + 11.dp.toPx()), 3.dp.toPx()) }
            if (!locked) { drawCircle(Color.White, 11.dp.toPx(), Offset(x(at), y)); drawCircle(accent, 6.dp.toPx(), Offset(x(at), y)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            marks.forEach { m ->
                val on = if (ownMark != null) m === ownMark else if (m.plan) !picked else picked && abs(m.bags - bags) < 0.005
                Column(Modifier.weight(if (m.plan) 1.35f else if (m === ownMark) 1.2f else 1f).border(1.dp, m.color.copy(alpha = if (on) 1f else 0f), RoundedCornerShape(8.dp))
                    .clickable(enabled = !locked) { rest = m.bags; onSet(if (m.plan) null else m.bags) }.padding(vertical = 4.dp).testTag("bags_" + m.name), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(m.name, style = MaterialTheme.typography.labelMedium, color = m.color, maxLines = 1, softWrap = false)
                    Text(Fmt.n(m.bags, 1), style = MaterialTheme.typography.titleSmall.copy(fontFamily = com.example.ui.theme.NumberFont), color = m.color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** v128: the name of one group of a card (How much, How, When, Where, Numbers) */
@Composable
fun GroupTitle(t: String) = Text(t, style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color.White, maxLines = 1,
    modifier = Modifier.padding(top = 2.dp, bottom = 2.dp).testTag("group_" + t.lowercase().replace(' ', '_')))
