package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flock.ui.Fmt
import com.example.ui.theme.StatusCrit
import com.example.ui.theme.StatusWarn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// =====================================================================================
// One visual language for every Output topic. Every number sits in a ValueChip whose colour
// and tag say what it is: Present · Projected · Ideal · Commercial · Min · Max.
// =====================================================================================

/** A value and what it is. [tag] overrides the default tag word (e.g. "Ceiling", "Yours"). */
data class V(val text: String, val kind: ValueKind, val tag: String? = null,
             /** its own colour, over the kind's (v61: a bird count that does not add up is red) */
             val color: Color? = null)

/** A count with its sign: −19, and +5 when [plus]. */
fun signedCount(n: Int, plus: Boolean = false): String = (if (n < 0) "−" else if (plus && n > 0) "+" else "") + Fmt.i(kotlin.math.abs(n))
/** Birds by the count (v61): as it is; signed and red when it does not add up ([off]). */
fun vBook(n: Int, kind: ValueKind, off: Boolean): V = if (off) V(signedCount(n, true), kind, color = TrendBad) else vi(n, kind)

fun v(value: Double?, dec: Int, kind: ValueKind, tag: String? = null) = V(Fmt.n(value, dec), if (value == null) ValueKind.NEUTRAL else kind, tag)
fun vt(text: String, kind: ValueKind, tag: String? = null) = V(text, kind, tag)
fun vi(value: Int?, kind: ValueKind, tag: String? = null) = V(Fmt.i(value), if (value == null) ValueKind.NEUTRAL else kind, tag)

/** A value with its coloured tag inside a thin white outline — colour only on the tag and the number. */
@Composable
fun ValueChip(x: V, modifier: Modifier = Modifier, big: Boolean = false) {
    val k = if (x.text == "—") ValueKind.NEUTRAL else x.kind
    val col = kindColor(k)
    Column(modifier.border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 4.dp)) {
        Text(chipTag(x), maxLines = 1, softWrap = false, style = chipTagStyle(), color = col)
        Text(x.text, maxLines = 1, softWrap = false, style = chipNumStyle(big), color = col)
    }
}

private fun chipTag(x: V) = x.tag ?: kindTag(x.kind).ifEmpty { "—" }

@Composable
private fun chipTagStyle() = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal, fontSize = 12.sp, letterSpacing = (-0.1).sp)

@Composable
private fun chipNumStyle(big: Boolean) = MaterialTheme.typography.bodyLarge.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal,
    fontSize = if (big) 17.sp else 15.sp, letterSpacing = (-0.3).sp)

/** Width of the label in front of a row of chips: one short word, never broken (grows with the system text size). */
@Composable
fun leadWidth(): androidx.compose.ui.unit.Dp = 64.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

/** The label in front of a row of chips. */
@Composable
fun LeadLabel(text: String) {
    Text(text, modifier = Modifier.width(leadWidth()), maxLines = 1, softWrap = false,
        style = MaterialTheme.typography.labelMedium, color = Color.White)
}

/**
 * Chips in rows that wrap to fit the screen, split evenly (four make 2 + 2, not 3 + 1): a row holds as many as the
 * longest name or number among them allows (at least ~80 dp each), so nothing is cut.
 */
@Composable
fun ValueRow(vals: List<V>, lead: String? = null) {
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val dens = androidx.compose.ui.platform.LocalDensity.current
    val tagStyle = chipTagStyle(); val numStyle = chipNumStyle(false)
    val need = with(dens) { (vals.maxOfOrNull { max(measurer.measure(chipTag(it), tagStyle).size.width, measurer.measure(it.text, numStyle).size.width) } ?: 0).toDp() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val leadW = if (lead != null) leadWidth() else 0.dp
        val chip = maxOf(78.dp, need + 16.dp)
        val fit = ((maxWidth - leadW + 6.dp) / (chip + 6.dp)).toInt().coerceIn(1, 4).coerceAtMost(max(1, vals.size))
        val lines = (vals.size + fit - 1) / fit
        val per = if (lines <= 0) 1 else (vals.size + lines - 1) / lines
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            vals.chunked(max(1, per)).forEachIndexed { i, row ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (lead != null) LeadLabel(if (i == 0) lead else "")
                    row.forEach { ValueChip(it, Modifier.weight(1f)) }
                    repeat(per - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/**
 * One parameter: its name and unit, then one line per scope (e.g. "per bird", "whole farm") with
 * the values side by side — micro and macro together, never repeated elsewhere.
 */
@Composable
fun Param(label: String, unit: String, rows: List<Pair<String?, List<V>>>, note: String? = null, strong: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (strong) FontWeight.Normal else FontWeight.Normal))
            if (unit.isNotEmpty()) Text("  $unit", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.55f))
        }
        rows.forEach { (scope, vals) -> ValueRow(vals, scope) }
    }
}

/** Single-scope shorthand. */
@Composable
fun Param(label: String, unit: String, vararg values: V, note: String? = null, strong: Boolean = false) =
    Param(label, unit, listOf(null to values.toList()), note, strong)

/** Explanatory text is kept out of the Output (numbers and pictures only). */
@Composable
@Suppress("UNUSED_PARAMETER")
fun Note(text: String) {}

@Composable
fun SubHeader(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal), color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp))
}

// =================================== range bar ===================================

/**
 * A parameter with a safe range: Min (cyan) and Max (rose) ticks, the Ideal (blue) point or band,
 * and the Present / Projected reading as a dot. Chips above carry the exact numbers.
 */
@Composable
fun RangeParam(
    label: String, unit: String, min: Double?, ideal: Double?, max: Double?, present: Double?,
    dec: Int = 1, presentKind: ValueKind = ValueKind.PRESENT, idealBand: Pair<Double, Double>? = null, note: String? = null,
    /** a worked-out value for now (not a reading): shown under the line as projected, never in the reading's place */
    projected: Double? = null
) {
    val idealTxt = when {
        idealBand != null && (idealBand.first != min || idealBand.second != max) -> "${Fmt.n(idealBand.first, dec)}–${Fmt.n(idealBand.second, dec)}"
        ideal != null -> Fmt.n(ideal, dec)
        else -> null
    }
    val refs = buildList {
        add("com NA" to kindColor(ValueKind.COMMERCIAL))
        add("ideal " + (idealTxt ?: "NA") to kindColor(ValueKind.IDEAL))
        if (min != null) add("min " + Fmt.n(min, dec) to kindColor(ValueKind.MIN))
        if (max != null) add("max " + Fmt.n(max, dec) to kindColor(ValueKind.MAX))
    }
    // no reading: the ideal is the headline value
    val main: V = when {
        present != null -> v(present, dec, presentKind)
        idealTxt != null -> vt(idealTxt, ValueKind.IDEAL)
        idealBand != null -> vt("${Fmt.n(idealBand.first, dec)}–${Fmt.n(idealBand.second, dec)}", ValueKind.IDEAL)
        else -> vt("—", ValueKind.NEUTRAL)
    }
    // a reading marked as projected by its kind goes under the line too
    val proj = projected ?: present.takeIf { presentKind == ValueKind.PREDICTED }
    val reading = present.takeIf { presentKind != ValueKind.PREDICTED }
    val head: V = when {
        reading != null -> main
        idealTxt != null -> vt(idealTxt, ValueKind.IDEAL)
        idealBand != null -> vt("${Fmt.n(idealBand.first, dec)}–${Fmt.n(idealBand.second, dec)}", ValueKind.IDEAL)
        else -> vt("—", ValueKind.NEUTRAL)
    }
    // the marker beside the headline judges a reading only; a projection shows where it stands on the bar below
    CompactLine(label, unit, null, head, rangeTrend(reading, min, max), refs, projected = proj?.let { v(it, dec, ValueKind.PREDICTED) })
    RangeBar(min, ideal, max, reading ?: proj, if (reading != null) presentKind else ValueKind.PREDICTED, idealBand, slim = true)
}

@Composable
fun RangeBar(min: Double?, ideal: Double?, max: Double?, present: Double?, presentKind: ValueKind, idealBand: Pair<Double, Double>? = null, slim: Boolean = false) {
    val pts = listOfNotNull(min, ideal, max, present, idealBand?.first, idealBand?.second)
    if (pts.isEmpty()) return
    val lo0 = pts.min(); val hi0 = pts.max()
    val span = max(hi0 - lo0, max(abs(hi0) * 0.1, 1.0))
    val lo = lo0 - span * 0.25; val hi = hi0 + span * 0.25
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(Modifier.fillMaxWidth().height(if (slim) 12.dp else 18.dp)) {
        fun x(v: Double) = ((v.coerceIn(lo, hi) - lo) / (hi - lo) * size.width).toFloat()
        val h = size.height
        drawRoundRect(track, size = Size(size.width, h), cornerRadius = CornerRadius(9f, 9f))
        // out-of-range washes
        if (min != null) drawRect(kindColor(ValueKind.MIN).copy(alpha = 0.22f), Offset(0f, 0f), Size(x(min), h))
        if (max != null) drawRect(kindColor(ValueKind.MAX).copy(alpha = 0.22f), Offset(x(max), 0f), Size(size.width - x(max), h))
        // acceptable band between the limits
        val a = min ?: lo; val b = max ?: hi
        drawRect(kindColor(ValueKind.IDEAL).copy(alpha = 0.16f), Offset(x(a), 0f), Size(x(b) - x(a), h))
        idealBand?.let { (i0, i1) -> drawRect(kindColor(ValueKind.IDEAL).copy(alpha = 0.45f), Offset(x(i0), h * 0.2f), Size(x(i1) - x(i0), h * 0.6f)) }
        min?.let { drawLine(kindColor(ValueKind.MIN), Offset(x(it), 0f), Offset(x(it), h), strokeWidth = 5f) }
        max?.let { drawLine(kindColor(ValueKind.MAX), Offset(x(it), 0f), Offset(x(it), h), strokeWidth = 5f) }
        ideal?.let { drawLine(kindColor(ValueKind.IDEAL), Offset(x(it), 0f), Offset(x(it), h), strokeWidth = 5f) }
        present?.let {
            val out = (min != null && it < min) || (max != null && it > max)
            drawCircle(if (out) StatusCrit else kindColor(presentKind), h / 2.1f, Offset(x(it), h / 2))
            drawCircle(Color.White, h / 5.5f, Offset(x(it), h / 2))
        } ?: (ideal ?: idealBand?.let { (it.first + it.second) / 2 })?.let {
            // no reading: the dot sits on the ideal, drawn as a ring
            drawCircle(kindColor(ValueKind.IDEAL), h / 2.1f, Offset(x(it), h / 2))
            drawCircle(Color.Black, h / 4f, Offset(x(it), h / 2))
        }
    }
}

// =================================== comparison (KPI) ===================================

enum class Better { HIGHER, LOWER, CLOSER }

/**
 * A KPI: the flock's value against Commercial and Ideal, per bird and (optionally) for the whole
 * flock. [totalFactor] turns a per-bird value into the flock total.
 */
data class Kpi(
    val label: String, val unit: String, val actual: Double?, val actualKind: ValueKind,
    val company: Double?, val ideal: Double?, val better: Better, val decimals: Int,
    val settling: Boolean = false, val idealLabel: String = "Ideal", val points: Boolean = false,
    val totalFactor: Double? = null, val totalUnit: String = "", val totalDec: Int = 1, val scope: String = "per bird",
    /** the flock's own curve for this number (v60): an orange mark on the bar */
    val own: Double? = null
)

private val OkGreen = Color(0xFF8FD4B0)

private fun status(k: Kpi): Pair<String, Color> {
    val grey = Color(0xFF9AA0A6)
    val a = k.actual ?: return "not logged" to grey
    val c = k.company ?: return "—" to grey
    if (k.settling) return "settling" to grey
    val pct = if (c != 0.0) (a - c) / c * 100 else 0.0
    val txt = if (k.points) Fmt.signed(a - c, 2) + " pt" else Fmt.signed(pct, 1) + "%"
    // good or bad only (green or red), judged by what the number is, not by which way it moved
    val col = when (k.better) {
        Better.HIGHER -> if (pct >= -5) OkGreen else StatusCrit
        Better.LOWER -> if (pct <= 5) OkGreen else StatusCrit
        Better.CLOSER -> if (abs(pct) <= 10) OkGreen else StatusCrit
    }
    return "$txt vs com" to col
}

@Composable
fun KpiCard(title: String, kpis: List<Kpi>, info: String? = null) {
    OutputCard(title = title, info = info) {
        kpis.forEach { KpiLine(it) }
    }
}

/**
 * A KPI on one line: name (and the whole-flock figure), the trend marker, the value, then commercial
 * and ideal in small type, with the comparison bar under it.
 */
@Composable
fun KpiLine(k: Kpi, plan: Boolean = false) {
    // a value that is only projected never sits in the entered value's place: that place shows "—" and the
    // projection goes on the line under it, marked as such ([plan]: the value is a plan by nature, shown as it is)
    val projected = !plan && k.actualKind == ValueKind.PREDICTED && k.actual != null
    val t = if (k.settling || projected) null else trendOf(k.actual, k.company ?: k.ideal, k.better)
    fun f(x: Double, dec: Int) = if (dec == 0) Fmt.i(x.roundToInt()) else Fmt.n(x, dec)
    val refs = buildList {
        add("com " + (k.company?.let { f(it, k.decimals) } ?: "NA") to kindColor(ValueKind.COMMERCIAL))
        add(k.idealLabel.lowercase() + " " + (k.ideal?.let { f(it, k.decimals) } ?: "NA") to kindColor(ValueKind.IDEAL))
    }
    val total = k.totalFactor?.let { fac -> k.actual?.let { "flock " + f(it * fac, k.totalDec) + " " + k.totalUnit } }
    val value = if (k.decimals == 0) vi(k.actual?.roundToInt(), k.actualKind) else v(k.actual, k.decimals, k.actualKind)
    if (projected) CompactLine(k.label, k.unit, null, vt("—", ValueKind.NEUTRAL), null, refs, projected = value)
    else CompactLine(k.label, k.unit, total, value, t, refs)
    SlimCompareBar(k)
}

/**
 * First line: the name (all the width the value leaves, so words are never split), the trend marker, the
 * value and its unit. Second line: an optional note on the left and the references (com, ideal, min, max)
 * on the right; the references wrap as whole items when the text is large.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun CompactLine(label: String, unit: String, sub: String?, value: V, trend: TrendMark?, refs: List<Pair<String, Color>>, projected: V? = null,
                /** the note's colour: a number in it takes the colour of what it is (v56); words stay grey */
                subColor: Color? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f).padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal), color = Color.White, maxLines = 2)
            if (trend != null) { TrendIcon(trend); Spacer(Modifier.width(5.dp)) }
            // v121: the number big enough to find at a glance (was 16 sp)
            Text(value.text, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal),
                color = value.color ?: kindColor(if (value.text == "—") ValueKind.NEUTRAL else value.kind), maxLines = 1, softWrap = false)
            if (unit.isNotEmpty()) Text(" $unit", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
        }
        if (sub != null || refs.isNotEmpty() || projected != null) Row(verticalAlignment = Alignment.CenterVertically) {
            if (projected != null) Text("projected " + projected.text, Modifier.padding(end = 8.dp).testTag("line_projected"),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal),
                color = projected.color ?: kindColor(ValueKind.PREDICTED), maxLines = 1, softWrap = false)
            else if (sub != null) Text(sub, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.NumberFont),
                color = subColor ?: Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
            androidx.compose.foundation.layout.FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                refs.forEach { (t, c) -> Text(t, style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = c, maxLines = 1, softWrap = false) }
            }
        }
        // with a projection under the value, the note takes a line of its own
        if (projected != null && sub != null) Text(sub, style = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.NumberFont),
            color = subColor ?: Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
    }
}

/** The comparison bar, full width and slim: commercial ±5 % band and tick, ideal tick, the flock's dot. */
@Composable
fun SlimCompareBar(k: Kpi) {
    val c = k.company ?: k.ideal ?: return
    val dotC = kindColor(k.actualKind)
    Canvas(Modifier.fillMaxWidth().height(16.dp)) {
        val pad = 7.dp.toPx()
        val pts = listOfNotNull(c * 0.95, c * 1.05, k.ideal?.times(0.97), k.ideal?.times(1.03), k.actual, k.own)
        val span = max(pts.max() - pts.min(), abs(c) * 0.1)
        val lo = pts.min() - span * 0.08; val hi = pts.max() + span * 0.08
        val w = size.width - pad * 2
        fun x(v: Double) = pad + ((v.coerceIn(lo, hi) - lo) / (hi - lo) * w).toFloat()
        val mid = size.height / 2
        drawLine(Color.White.copy(alpha = 0.3f), Offset(pad, mid), Offset(pad + w, mid), strokeWidth = 2f)
        // the flock's own curve: an orange diamond on the line
        k.own?.let { o ->
            val cx = x(o); val r = 4.dp.toPx()
            drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(cx, mid - r); lineTo(cx + r, mid); lineTo(cx, mid + r); lineTo(cx - r, mid); close() }, com.example.ui.theme.ValueOwn)
        }
        k.company?.let { co ->
            drawRect(kindColor(ValueKind.COMMERCIAL).copy(alpha = 0.32f), Offset(x(co * 0.95), mid + 1.dp.toPx()), Size(x(co * 1.05) - x(co * 0.95), 5.5.dp.toPx()))
            drawLine(kindColor(ValueKind.COMMERCIAL), Offset(x(co), mid), Offset(x(co), mid + 7.dp.toPx()), strokeWidth = 2.dp.toPx())
        }
        k.ideal?.let { id ->
            drawRect(kindColor(ValueKind.IDEAL).copy(alpha = 0.32f), Offset(x(id * 0.97), mid - 6.5.dp.toPx()), Size(x(id * 1.03) - x(id * 0.97), 5.5.dp.toPx()))
            drawLine(kindColor(ValueKind.IDEAL), Offset(x(id), mid - 7.dp.toPx()), Offset(x(id), mid), strokeWidth = 2.dp.toPx())
        }
        k.actual?.let { drawCircle(dotC, 5.dp.toPx(), Offset(x(it), mid)); drawCircle(Color.Black, 1.8.dp.toPx(), Offset(x(it), mid)) }
    }
}

// =================================== trend markers ===================================

/** Good or bad, nothing in between (the user's rule, v52): green or red. */
enum class Grade { GOOD, BAD }
/** [dir] 1 above the reference, −1 below, 0 on par — only a marker; [grade] (its colour) says whether that is good. */
data class TrendMark(val dir: Int, val grade: Grade)

val TrendGood = Color(0xFF8FD4B0)
/** the house map's "past the ideal" step between green and red (a map scale, not a grade) */
val TrendAverage = Color(0xFFF0A23A)
val TrendBad = Color(0xFFE8A0A0)
fun gradeColor(g: Grade) = when (g) { Grade.GOOD -> TrendGood; Grade.BAD -> TrendBad }

/**
 * Against a standard. The arrow is only the direction (up = above the standard, down = below, = within ±[tolPct] %);
 * the colour says whether that is good, which depends on the number, not on the direction: a higher weight, gain,
 * EPEF or livability is good, a higher FCR or mortality bad. On par is good. Where being on target is the aim
 * ([Better.CLOSER]: feed and water amounts) it is good within twice the tolerance either way.
 */
fun trendOf(actual: Double?, ref: Double?, better: Better, tolPct: Double = 3.0): TrendMark? {
    if (actual == null || ref == null || ref == 0.0) return null
    val d = (actual - ref) / abs(ref) * 100
    val dir = if (abs(d) < tolPct) 0 else if (d > 0) 1 else -1
    val good = when (better) {
        Better.HIGHER -> d > -tolPct
        Better.LOWER -> d < tolPct
        Better.CLOSER -> abs(d) <= 2 * tolPct
    }
    return TrendMark(dir, if (good) Grade.GOOD else Grade.BAD)
}

/** A reading against its safe range: inside is good (green =), outside bad (red arrow the way it is out). */
fun rangeTrend(actual: Double?, min: Double?, max: Double?): TrendMark? {
    if (actual == null || (min == null && max == null)) return null
    return when {
        max != null && actual > max -> TrendMark(1, Grade.BAD)
        min != null && actual < min -> TrendMark(-1, Grade.BAD)
        else -> TrendMark(0, Grade.GOOD)
    }
}

/** ▲ / ▼ / = in the grade's colour. */
@Composable
fun TrendIcon(t: TrendMark, size: androidx.compose.ui.unit.Dp = 12.dp) {
    val c = gradeColor(t.grade)
    Canvas(Modifier.size(size)) {
        val w = this.size.width; val h = this.size.height
        when (t.dir) {
            1 -> drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w / 2, h * 0.12f); lineTo(w * 0.95f, h * 0.88f); lineTo(w * 0.05f, h * 0.88f); close() }, c)
            -1 -> drawPath(androidx.compose.ui.graphics.Path().apply { moveTo(w * 0.05f, h * 0.12f); lineTo(w * 0.95f, h * 0.12f); lineTo(w / 2, h * 0.88f); close() }, c)
            else -> {
                val pc = c
                drawLine(pc,Offset(w * 0.15f, h * 0.36f), Offset(w * 0.85f, h * 0.36f), strokeWidth = h * 0.14f, cap = StrokeCap.Round)
                drawLine(pc, Offset(w * 0.15f, h * 0.64f), Offset(w * 0.85f, h * 0.64f), strokeWidth = h * 0.14f, cap = StrokeCap.Round)
            }
        }
    }
}

// =================================== tabs and tables ===================================

/** Equal-width tabs with a white outline; the chosen one is outlined brighter and bold. */
@Composable
fun OutputTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, l ->
            val on = i == selected
            Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(10.dp))
                .border(if (on) 2.dp else 1.dp, if (on) Color.White else Color.White.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                .background(if (on) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                .clickable { onSelect(i) }
                .padding(vertical = 10.dp, horizontal = 4.dp)
                .testTagCompat("tab_out_$i"), contentAlignment = Alignment.Center) {
                Text(l, style = MaterialTheme.typography.labelLarge.copy(fontWeight = if (on) FontWeight.Normal else FontWeight.Normal),
                    color = Color.White.copy(alpha = if (on) 1f else 0.7f), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

private fun Modifier.testTagCompat(tag: String) = this.then(androidx.compose.ui.Modifier.testTag(tag))

/** One row of the house / line / pan table (null = not shown for that level). */
data class MMRow(val label: String, val house: V?, val line: V?, val pan: V?)

/** Whole house (macro) next to one line and one pan (micro), same numbers side by side. */
@Composable
fun MacroMicroTable(rows: List<MMRow>, heads: List<String> = listOf("House", "Line", "Pan")) {
    val mono = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal, letterSpacing = (-0.3).sp)
    val grey = Color.White.copy(alpha = 0.6f)
    val wts = listOf(1.25f, 1.1f, 0.8f)
    Column(Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.05f))
            heads.forEachIndexed { i, h -> Text(h, Modifier.weight(wts[i]).padding(start = 4.dp), style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), color = grey, textAlign = androidx.compose.ui.text.style.TextAlign.End) }
        }
        rows.forEach { r ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(r.label, Modifier.weight(1.05f), style = MaterialTheme.typography.labelMedium, color = grey, maxLines = 1, softWrap = false)
                listOf(r.house, r.line, r.pan).forEachIndexed { i, c ->
                    Text(c?.text ?: "", Modifier.weight(wts[i]).padding(start = 4.dp), style = mono, color = c?.let { kindColor(if (it.text == "—") ValueKind.NEUTRAL else it.kind) } ?: grey,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun KpiRow(k: Kpi) {
    val (stTxt, stCol) = status(k)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(k.label + if (k.unit.isNotEmpty()) "  " + k.unit else "", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal), modifier = Modifier.weight(1f))
            Text(stTxt, modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 3.dp),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, color = stCol), maxLines = 1)
        }
        val micro = listOf(v(k.actual, k.decimals, k.actualKind), v(k.company, k.decimals, ValueKind.COMMERCIAL), v(k.ideal, k.decimals, ValueKind.IDEAL, k.idealLabel))
        val rows = buildList {
            add((if (k.totalFactor != null) k.scope else null) to micro)
            k.totalFactor?.let { f ->
                add("whole flock\n${k.totalUnit}" to listOf(
                    v(k.actual?.times(f), k.totalDec, k.actualKind), v(k.company?.times(f), k.totalDec, ValueKind.COMMERCIAL),
                    v(k.ideal?.times(f), k.totalDec, ValueKind.IDEAL, k.idealLabel)))
            }
        }
        rows.forEach { (scope, vals) -> ValueRow(vals, scope ?: "") }
        CompareBar(k)
    }
}

/** One track: commercial ±5 % band, commercial (violet) and ideal (blue) ticks, the flock's dot. */
@Composable
private fun CompareBar(k: Kpi) {
    val c = k.company ?: k.ideal ?: return
    val dotC = kindColor(k.actualKind)
    Row(Modifier.fillMaxWidth()) {
        Spacer(Modifier.width(62.dp + 6.dp))
        Canvas(Modifier.weight(1f).height(22.dp)) {
            val pad = 9.dp.toPx()
            val pts = listOfNotNull(c * 0.95, c * 1.05, k.ideal, k.actual)
            val span = max(pts.max() - pts.min(), abs(c) * 0.1)
            val lo = pts.min() - span * 0.08; val hi = pts.max() + span * 0.08
            val w = size.width - pad * 2
            fun x(v: Double) = pad + ((v.coerceIn(lo, hi) - lo) / (hi - lo) * w).toFloat()
            val mid = size.height / 2
            drawLine(Color.White.copy(alpha = 0.25f), Offset(pad, mid), Offset(pad + w, mid), strokeWidth = 2f)
            k.company?.let { co ->
                drawRect(kindColor(ValueKind.COMMERCIAL).copy(alpha = 0.28f), Offset(x(co * 0.95), mid - 5.dp.toPx()), Size(x(co * 1.05) - x(co * 0.95), 10.dp.toPx()))
                drawLine(kindColor(ValueKind.COMMERCIAL), Offset(x(co), mid - 8.dp.toPx()), Offset(x(co), mid + 8.dp.toPx()), strokeWidth = 2.5.dp.toPx())
            }
            k.ideal?.let { id -> drawLine(kindColor(ValueKind.IDEAL), Offset(x(id), mid - 8.dp.toPx()), Offset(x(id), mid + 8.dp.toPx()), strokeWidth = 2.5.dp.toPx()) }
            k.actual?.let { drawCircle(dotC, 6.dp.toPx(), Offset(x(it), mid)); drawCircle(Color.Black, 2.dp.toPx(), Offset(x(it), mid)) }
        }
    }
}

// =================================== rotary knob ===================================

/**
 * A rotary dial: drag around it (or tap − / +) to set a value between [lo] and [hi].
 * 270° sweep, value in the middle.
 */
@Composable
fun Knob(label: String, unit: String, value: Double, lo: Double, hi: Double, step: Double, color: Color, onChange: (Double) -> Unit, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val ink = MaterialTheme.colorScheme.onSurface
    fun snap(x: Double) = ((x / step).roundToInt() * step).coerceIn(lo, hi)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal), color = color)
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(
                Modifier.size(112.dp)
                    .pointerInput(lo, hi) {
                        fun set(o: Offset) {
                            val cx = size.width / 2f; val cy = size.height / 2f
                            var a = Math.toDegrees(atan2((o.y - cy).toDouble(), (o.x - cx).toDouble()))
                            // 0° at 135° (bottom-left), sweep 270° clockwise
                            var t = a - 135.0
                            while (t < 0) t += 360.0
                            if (t > 270.0) t = if (t > 315.0) 0.0 else 270.0
                            onChange(snap(lo + (hi - lo) * t / 270.0))
                        }
                        detectDragGestures(onDragStart = { set(it) }) { ch, _ -> set(ch.position) }
                    }
                    .pointerInput(lo, hi) {
                        detectTapGestures { o ->
                            val cx = size.width / 2f; val cy = size.height / 2f
                            var t = Math.toDegrees(atan2((o.y - cy).toDouble(), (o.x - cx).toDouble())) - 135.0
                            while (t < 0) t += 360.0
                            if (t <= 270.0) onChange(snap(lo + (hi - lo) * t / 270.0))
                        }
                    }
            ) {
                val r = size.minDimension / 2f - 10f
                val tl = Offset(center.x - r, center.y - r)
                drawArc(track, 135f, 270f, false, tl, Size(r * 2, r * 2), style = Stroke(width = 14f, cap = StrokeCap.Round))
                val frac = ((value - lo) / (hi - lo)).coerceIn(0.0, 1.0).toFloat()
                drawArc(color, 135f, 270f * frac, false, tl, Size(r * 2, r * 2), style = Stroke(width = 14f, cap = StrokeCap.Round))
                val ang = (135f + 270f * frac) * PI.toFloat() / 180f
                val knob = Offset(center.x + r * cos(ang), center.y + r * sin(ang))
                drawCircle(Color.White, 11f, knob); drawCircle(color, 7f, knob)
                // tick marks
                for (i in 0..10) {
                    val a2 = (135f + 27f * i) * PI.toFloat() / 180f
                    drawLine(ink.copy(alpha = 0.25f), Offset(center.x + (r - 16f) * cos(a2), center.y + (r - 16f) * sin(a2)),
                        Offset(center.x + (r - 24f) * cos(a2), center.y + (r - 24f) * sin(a2)), strokeWidth = 2f)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(Fmt.n(value, 1), style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal), color = color)
                Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.OutlinedIconButton(onClick = { onChange(snap(value - step)) }, modifier = Modifier.size(34.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))) { Text("−", fontWeight = FontWeight.Normal) }
            androidx.compose.material3.OutlinedIconButton(onClick = { onChange(snap(value + step)) }, modifier = Modifier.size(34.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))) { Text("+", fontWeight = FontWeight.Normal) }
        }
    }
}

/** Simple horizontal fill bar with a label, for capacity-type values (godown, line reach). */
@Composable
fun FillBar(frac: Double, color: Color, modifier: Modifier = Modifier, marker: Double? = null) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        drawRoundRect(track, size = size, cornerRadius = CornerRadius(8f, 8f))
        val f = frac.coerceIn(0.0, 1.0).toFloat()
        drawRoundRect(if (frac > 1.0) StatusCrit else color, size = Size(size.width * f, size.height), cornerRadius = CornerRadius(8f, 8f))
        marker?.let { m -> val mx = (m.coerceIn(0.0, 1.0) * size.width).toFloat(); drawLine(Color.White, Offset(mx, 0f), Offset(mx, size.height), strokeWidth = 3f) }
    }
}

/** Small legend line under a picture. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun KeyLine(vararg items: Pair<Color, String>) {
    // v137: what does not fit goes to the next line whole (before: one row, the last name squeezed to a letter a line)
    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        items.forEach { (c, t) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).background(c, CircleShape))
                Spacer(Modifier.width(4.dp))
                Text(t, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false)
            }
        }
    }
}
