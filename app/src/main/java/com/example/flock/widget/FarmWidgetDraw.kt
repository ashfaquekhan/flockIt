package com.example.flock.widget

import android.graphics.Bitmap
import com.example.flock.ui.screens.Better
import com.example.flock.ui.screens.Grade
import com.example.flock.ui.screens.trendOf
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import com.example.flock.ui.screens.FansNow
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** What the home screen widget shows. Everything from the controller is [house]; the rest is from the farm's entries and the plan. */
data class WidgetFacts(val farm: String, val day: Int?, val house: House?, /** why the house is not shown as now; null: it is */ val none: None?, val feed: Feed?, val flock: Flock?,
                       val lenFt: Double, val widFt: Double, val highFt: Double, val fanCount: Int, val padFt2: Double,
                       /** v142: the top line's right side: when this phone last read the sheet; [Status.warn]: what is shown is old */ val status: Status = Status("", false, false)) {
    class Status(val text: String, val warn: Boolean, val busy: Boolean)
    class Post(val name: String, val ft: Double, val highFt: Double, val value: String, /** °C of a temperature sensor */ val temp: Double?, val hum: Double?)
    /** [at]: the hour of the reading, with its date when it is not today's */
    class House(val at: String, val avg: Double?, val set: Double?, val out: Double?, val posts: List<Post>, val humAbove: Double, val fans: FansNow, val heater: Boolean?, val padsWet: Boolean?, /** v142: the controller's ventilation level */ val level: Int? = null)
    class None(val title: String, val sub: String, val busy: Boolean)
    /** [pans]: on, off, pans open in the house; null with [few] = too few bags for the lines */
    class Feed(val head: String, val at: String, val bags: Double?, val pans: Triple<Int, Int, Int>?, val few: Boolean, val byHand: Boolean)
    /** the days are named when the number is not today's entry */
    class Flock(val weightG: Double?, val weightDay: Int?, val dead: Int?, val deadDay: Int?, val deadPct: Double?, val fcr: Double?, val cFcr: Double?,
                /** v142: the company's for the same days, to colour them */ val weightCom: Double? = null, val deadPctCom: Double? = null, val fcrCom: Double? = null, val cFcrCom: Double? = null,
                /** v144: the FCR's day when it is not today's */ val fcrDay: Int? = null)
}

/**
 * v141: the pictures of the home screen widget (approved design of 20 Dec). Drawn in the design's own units (a widget 372 × 193) and scaled to
 * the box on the phone, so the words keep their size against the farm. The farm is the Air card's (HouseIso): true proportions, from a corner.
 */
object FarmWidgetDraw {
    const val FRAMES = 10
    val SAGE = Color.parseColor("#8FD4B0"); val SAND = Color.parseColor("#E9C48A"); val ROSE = Color.parseColor("#E8A0A0"); val SKY = Color.parseColor("#9EC3EA")
    private val GREY = Color.parseColor("#AEB4BC"); private val BACK = Color.parseColor("#101317"); private val FLAME = Color.parseColor("#E9A06A"); private val DIM = Color.parseColor("#5B626B")
    private val medium: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    /** a picture of [w] × [h] px whose units are [u] px */
    fun box(w: Int, h: Int, u: Float, draw: Canvas.(Float, Float) -> Unit): Bitmap {
        val b = Bitmap.createBitmap(max(1, w), max(1, h), Bitmap.Config.ARGB_8888); val c = Canvas(b)
        c.scale(u, u); c.draw(w / u, h / u); return b
    }
    /** [b] out of focus and dimmer: halved [times] times, then drawn back up (the same on every Android) */
    fun blur(b: Bitmap, times: Int): Bitmap {
        val sizes = generateSequence(b.width to b.height) { (w, h) -> max(1, w / 2) to max(1, h / 2) }.take(times + 1).toList()
        var x = b
        (sizes.drop(1) + sizes.dropLast(1).reversed()).forEach { (w, h) -> x = Bitmap.createScaledBitmap(x, w, h, true) }
        return Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { Canvas(it).drawBitmap(x, 0f, 0f, Paint().apply { alpha = 150 }) }
    }

    private fun mix(a: Int, b: Int, t: Double): Int { fun m(x: Int, y: Int): Int { return (x + (y - x) * t).toInt() }
        return Color.rgb(m(Color.red(a), Color.red(b)), m(Color.green(a), Color.green(b)), m(Color.blue(a), Color.blue(b))) }
    /** blue under the controller's target, green at it, sand then rose over it */
    fun tempColor(t: Double?, set: Double?): Int {
        if (t == null) return GREY
        if (set == null) return SAGE
        val d = t - set; val p = listOf(-2.5 to SKY, 0.0 to SAGE, 1.2 to SAGE, 2.6 to SAND, 4.0 to ROSE)
        if (d <= p[0].first) return SKY
        for (i in 1 until p.size) if (d <= p[i].first) return mix(p[i - 1].second, p[i].second, (d - p[i - 1].first) / (p[i].first - p[i - 1].first))
        return ROSE
    }
    private fun f1(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
    private fun paint(size: Float, color: Int, bold: Boolean = false) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = if (bold) medium else Typeface.DEFAULT }

    /** words one after another from [x] on the line [y], all smaller when they are wider than [most]; returns where they end */
    private fun Canvas.line(x: Float, y: Float, most: Float, right: Boolean, vararg parts: Triple<String, Float, Int>): Float {
        fun p(t: Triple<String, Float, Int>, k: Float) = paint(t.second * k, t.third, t.third != GREY)
        val w = parts.sumOf { p(it, 1f).measureText(it.first).toDouble() }.toFloat(); val k = if (w > most) most / w else 1f
        var at = if (right) x - min(w, most) else x
        parts.forEach { val q = p(it, k); drawText(it.first, at, y, q); at += q.measureText(it.first) }
        return at
    }

    // ---- the farm ----
    fun Canvas.farm(x: WidgetFacts, w: Float, h: Float, frame: Int) {
        val o = x.house; val L = x.lenFt.coerceAtLeast(20.0); val W = x.widFt.coerceAtLeast(8.0); val H = x.highFt.coerceAtLeast(5.0)
        val ca = cos(0.64); val sa = sin(0.64); val se = sin(0.62); val ce = cos(0.62); val px = 6.0; val top = 22.0; val bot = 4.0
        val s = min((w - 2 * px) / (L * ca + W * sa), (h - top - bot) / ((L * sa + W * ca) * se + H * ce))
        val wide = (L * ca + W * sa) * s; val high = ((L * sa + W * ca) * se + H * ce) * s
        val x0 = (w - wide) / 2; val y0 = h - bot - (h - top - bot - high) / 2
        fun pt(a: Double, y: Double, z: Double) = floatArrayOf((x0 + (a * ca - z * sa + W * sa) * s).toFloat(), (y0 - ((a * sa + z * ca) * se + y * ce) * s).toFloat())
        val fill = Paint(Paint.ANTI_ALIAS_FLAG); val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        fun path(vararg p: FloatArray) = Path().apply { p.forEachIndexed { i, q -> if (i == 0) moveTo(q[0], q[1]) else lineTo(q[0], q[1]) }; close() }
        fun shape(p: Path, color: Int, al: Double) { fill.color = color; fill.alpha = (al * 255).toInt(); drawPath(p, fill) }
        fun rim(p: Path, al: Double, wd: Float = 0.6f) { edge.color = Color.WHITE; edge.alpha = (al * 255).toInt(); edge.strokeWidth = wd; drawPath(p, edge) }

        // the air's colour along the house, between its temperature sensors
        val ts = o?.posts.orEmpty().filter { it.temp != null }.sortedBy { it.ft }
        fun tAt(a: Double): Double? { if (ts.isEmpty()) return o?.avg
            val i = ts.indexOfFirst { it.ft >= a }; if (i == 0) return ts[0].temp; if (i < 0) return ts.last().temp
            val l = ts[i - 1]; val r = ts[i]; return if (r.ft - l.ft < 1e-6) r.temp else l.temp!! + (r.temp!! - l.temp) * (a - l.ft) / (r.ft - l.ft) }
        val n = 60; val cols = IntArray(n) { tempColor(tAt(L * (it + 0.5) / n), o?.set) }
        fun colAt(a: Double) = cols[(a / L * n).toInt().coerceIn(0, n - 1)]
        for (i in 0 until n) { val a = L * i / n; val b = L * (i + 1) / n; fill.isAntiAlias = false        // the strips meet without a seam
            shape(path(pt(a, 0.0, 0.0), pt(b, 0.0, 0.0), pt(b, 0.0, W), pt(a, 0.0, W)), cols[i], 0.55)
            shape(path(pt(a, 0.0, W), pt(b, 0.0, W), pt(b, H, W), pt(a, H, W)), cols[i], 0.32) }
        fill.isAntiAlias = true
        rim(path(pt(0.0, 0.0, W), pt(L, 0.0, W), pt(L, H, W), pt(0.0, H, W)), 0.6)
        path(pt(L, 0.0, 0.0), pt(L, 0.0, W), pt(L, H, W), pt(L, H, 0.0)).let { shape(it, Color.BLACK, 0.5); rim(it, 0.6) }
        val padL = (x.padFt2 / 5.0 / 2).coerceIn(0.0, L * 0.5)
        if (padL > 1) for (z in listOf(W, 0.0)) shape(path(pt(0.0, 0.5, z), pt(padL, 0.5, z), pt(padL, min(H, 5.5), z), pt(0.0, min(H, 5.5), z)),
            if (o?.padsWet == true) Color.parseColor("#5DB8EC") else Color.parseColor("#D2B07A"), if (z > 0) 0.75 else 0.4)

        // the fans on the back wall
        val fans = x.fanCount.coerceIn(0, 24); val on = o?.fans?.on.orEmpty().filter { it <= fans }.sorted()
        val perRow = max(1, min(max(1, fans), (W / 4.5).toInt())); val rows = max(1, ceil(fans / perRow.toDouble()).toInt()); val rad = min(W / perRow, H / rows) * 0.44
        fun fanZ(k: Int) = W * ((k - 1) % perRow + 0.5) / perRow
        fun fanY(k: Int) = H * ((k - 1) / perRow + 0.5) / rows
        for (k in 1..fans) { val p = path(*Array(14) { q -> val a = q / 14.0 * 2 * PI; pt(L, fanY(k) + rad * sin(a), fanZ(k) + rad * cos(a)) })
            if (k in on) shape(p, SAGE, 1.0); rim(p, if (k in on) 1.0 else 0.4, 0.7f) }

        // the wind: in at the pads, along the house, out by the fans that run; one loop of the frames moves each streak to the next one's place
        if (on.isNotEmpty()) {
            val lanes = if (on.size > 5) 13 else if (on.size > 1) 8 else 5; val each = if (on.size > 5) 6 else 5
            for (l in 0 until lanes) for (m in 0 until each) {
                val r2 = (l * 0.6180 + 0.07) % 1; val r3 = (l * 0.7549) % 1; val from = (l * 0.41) % 1 * max(4.0, padL); val span = L - from
                val lane = W * (0.06 + 0.88 * r2); val y = H * (0.25 + 0.6 * r3); val wall = if (l % 2 == 1) W else 0.0; val fan = on[l % on.size]
                fun at(p: Double): FloatArray { val u = p.coerceIn(0.0, span); val i = min(1.0, u / 25); val e = ((u - span + 30) / 30).coerceIn(0.0, 1.0); val z = wall + (lane - wall) * i * (2 - i)
                    return pt(from + u, y + (fanY(fan) - y) * e, z + (fanZ(fan) - z) * e) }
                val p = ((m + r3 + frame / FRAMES.toDouble()) / each) % 1 * span; val a = at(p - 13); val b = at(p)
                edge.color = Color.BLACK; edge.alpha = 115; edge.strokeWidth = 2f; drawLine(a[0], a[1], b[0], b[1], edge)
                edge.color = Color.WHITE; edge.alpha = 230; edge.strokeWidth = 1f; drawLine(a[0], a[1], b[0], b[1], edge)
                fill.color = colAt(from + p); drawCircle(b[0], b[1], 1.4f, fill)
            }
        }
        rim(path(pt(0.0, 0.0, 0.0), pt(L, 0.0, 0.0), pt(L, H, 0.0), pt(0.0, H, 0.0)), 0.6); rim(path(pt(0.0, 0.0, 0.0), pt(0.0, 0.0, W), pt(0.0, H, W), pt(0.0, H, 0.0)), 0.6)

        // the sensors, each on its post, its label over it; two near each other stand at different heights
        var lastX = -99f; var lift = 0f
        o?.posts.orEmpty().sortedBy { it.ft }.forEach { p ->
            val a = pt(p.ft, p.highFt.coerceIn(0.5, H), W / 2); lift = if (a[0] - lastX < 44f) (if (lift > 0f) 0f else 13f) else 0f; lastX = a[0]
            val up = 17f + lift; val c = if (p.hum != null) (if (p.hum > o!!.humAbove) SAND else SAGE) else tempColor(p.temp, o?.set)
            edge.color = Color.WHITE; edge.alpha = 255; edge.strokeWidth = 1f; drawLine(a[0], a[1], a[0], a[1] - up, edge)
            fill.color = Color.BLACK; drawCircle(a[0], a[1], 3.5f, fill); fill.color = c; drawCircle(a[0], a[1], 2.3f, fill); drawCircle(a[0], a[1], 3f, edge)
            val t = p.name + " " + p.value; val q = paint(12f, c, true).apply { textAlign = Paint.Align.CENTER }; val half = q.measureText(t) / 2
            val cx = (a[0] - 9f).coerceIn(half + 1, w - half - 1); val cy = max(11f, a[1] - up - 4f)
            q.style = Paint.Style.STROKE; q.strokeWidth = 3f; q.strokeJoin = Paint.Join.ROUND; q.color = BACK; drawText(t, cx, cy, q)
            q.style = Paint.Style.FILL; q.color = c; drawText(t, cx, cy, q)
        }
        // the house in the corner over it, the hour of the reading in the corner under it
        if (x.none != null) return
        if (o != null) {
            line(0f, 20f, w * 0.4f, false, Triple((o.avg?.let { f1(it) } ?: "—") + "°", 23f, tempColor(o.avg, o.set)))
            o.set?.let { line(0f, 34f, 70f, false, Triple("set " + f1(it), 11f, GREY)) }; o.out?.let { line(0f, 48f, 70f, false, Triple("out " + f1(it), 11f, GREY)) }
        }
    }

    // ---- the numbers beside it ----
    fun Canvas.side(x: WidgetFacts, w: Float, h: Float) {
        val l = 10f; val most = w - l; val step = (h - 4f) / 3
        // v144: as in the app: the number green when entered for today, white from an earlier day; the app's mark after it (▲ ▼ =, green good, rose bad)
        fun cell(cx: Float, y: Float, wd: Float, k: String, v: String?, unit: String, m: Mark? = null, today: Boolean = true) { line(cx, y + 11f, wd, false, Triple(k, 11.5f, GREY))
            if (v == null) { line(cx, y + 29f, wd, false, Triple("—", 17f, GREY)); return }
            val end = line(cx, y + 29f, wd - 13f, false, Triple(v, 17f, if (today) PRESENT else EARLIER), Triple(unit, 11.5f, GREY))
            if (m != null) trend(end + 3f, y + 29f - 11f, 10f, m) }
        val f = x.feed
        line(l, 11f, most, false, Triple("Next feed" + (f?.let { " · " + it.head } ?: ""), 11.5f, GREY))
        if (f == null) line(l, 29f, most, false, Triple("—", 17f, GREY))
        else line(l, 29f, most, false, Triple(f.at + " ", 17f, SKY), Triple(f.bags?.let { " " + f1(it) + " bags" } ?: "", 13f, Color.WHITE))
        val k = x.flock; val c2 = l + most * 0.52f; val cw = most * 0.5f; fun of(d: Int?) = d?.let { " d$it" } ?: ""
        cell(l, step, cw, "Weight" + of(k?.weightDay), k?.weightG?.let { String.format(java.util.Locale.US, "%.3f", it / 1000) }, " kg", mark(k?.weightG, k?.weightCom, true), k?.weightDay == null)
        cell(c2, step, most * 0.48f, "Dead" + of(k?.deadDay) + (k?.dead?.let { " · $it" } ?: ""), k?.deadPct?.let { String.format(java.util.Locale.US, "%.2f", it) }, " %", mark(k?.deadPct, k?.deadPctCom, false), k?.deadDay == null)
        cell(l, step * 2, cw, "FCR" + of(k?.fcrDay), k?.fcr?.let { String.format(java.util.Locale.US, "%.2f", it) }, "", mark(k?.fcr, k?.fcrCom, false), k?.fcrDay == null)
        cell(c2, step * 2, most * 0.48f, "cFCR", k?.cFcr?.let { String.format(java.util.Locale.US, "%.2f", it) }, "", mark(k?.cFcr, k?.cFcrCom, false), k?.fcrDay == null)
    }

    /** the app's colours: a number entered for the day shown, one from an earlier day; the trend marks' good and bad */
    val PRESENT = Color.parseColor("#8FE3BE"); val EARLIER = Color.parseColor("#E8EAED"); val GOOD = Color.parseColor("#8FD4B0"); val BAD = Color.parseColor("#E8A0A0")
    /** [dir] 1 over the company's, −1 under, 0 on it; [color] the grade's */
    class Mark(val dir: Int, val color: Int) { val sign: String get() = when (dir) { 1 -> "▲"; -1 -> "▼"; else -> "=" } }
    /** v144: the app's own rule (trendOf): within 3 % on par and good; else the way it is off, good when that is the better way */
    fun mark(v: Double?, com: Double?, higherBetter: Boolean): Mark? {
        val t = trendOf(v, com, if (higherBetter) Better.HIGHER else Better.LOWER) ?: return null
        return Mark(t.dir, if (t.grade == Grade.GOOD) GOOD else BAD)
    }
    /** the app's TrendIcon drawn here: ▲ / ▼ filled, = two bars, in a [s] square from ([x], [y]) */
    private fun Canvas.trend(x: Float, y: Float, s: Float, m: Mark) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = m.color }
        when (m.dir) {
            1 -> drawPath(Path().apply { moveTo(x + s / 2, y + s * 0.12f); lineTo(x + s * 0.95f, y + s * 0.88f); lineTo(x + s * 0.05f, y + s * 0.88f); close() }, p)
            -1 -> drawPath(Path().apply { moveTo(x + s * 0.05f, y + s * 0.12f); lineTo(x + s * 0.95f, y + s * 0.12f); lineTo(x + s / 2, y + s * 0.88f); close() }, p)
            else -> { p.strokeWidth = s * 0.14f; p.strokeCap = Paint.Cap.ROUND
                drawLine(x + s * 0.15f, y + s * 0.36f, x + s * 0.85f, y + s * 0.36f, p); drawLine(x + s * 0.15f, y + s * 0.64f, x + s * 0.85f, y + s * 0.64f, p) }
        }
    }

    // ---- the two lines under it ----
    fun Canvas.fanRow(x: WidgetFacts, w: Float, h: Float, frame: Int) {
        val n = x.fanCount.coerceIn(0, 24); if (n == 0) return
        val on = x.house?.fans?.on.orEmpty(); val gap = min(17.8f, w / n); val r = min(gap * 0.41f, h / 2 - 0.8f); val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
        for (k in 1..n) { val cx = gap * (k - 0.5f); val cy = h / 2; p.color = if (k in on) SAGE else DIM; p.strokeWidth = 1.3f; drawCircle(cx, cy, r, p); p.strokeWidth = 1.8f
            for (b in 0 until 3) { val a = (if (k in on) frame * 2 * PI / 3 / FRAMES else 0.0) + b * 2 * PI / 3 - PI / 2; drawLine(cx, cy, cx + (r * 0.74 * cos(a)).toFloat(), cy + (r * 0.74 * sin(a)).toFloat(), p) } }
    }
    fun fanWords(x: WidgetFacts): Pair<String, String> { val f = x.house?.fans ?: return "Fans" to " —"
        return if (f.avgCfm <= 0) "0 of ${x.fanCount}" to " fans" else if (f.on.isEmpty()) "Fans" to " on" else "${f.on.size} of ${x.fanCount}" to " fans · " + (if (f.timed) "${f.onS} of ${f.cycleS} s" else "all the time") }
    fun Canvas.fanText(x: WidgetFacts, w: Float, h: Float) { val (a, b) = fanWords(x); val lv = x.house?.level
        line(w, h / 2 + 4.2f, w - 6f, true, *listOfNotNull(lv?.let { Triple("Level ", 11.5f, GREY) }, lv?.let { Triple("$it   ", 13f, SKY) },
            Triple(a, 13f, if (x.house?.fans?.on.isNullOrEmpty()) GREY else SAGE), Triple(b, 11.5f, GREY)).toTypedArray()) }
    fun Canvas.pans(x: WidgetFacts, w: Float, h: Float) {
        val f = x.feed ?: return; val y = h / 2 + 4.2f; val p = f.pans
        if (p == null) { if (f.byHand) line(0f, y, w, false, Triple("By hand", 13f, SAND)) else if (f.few) line(0f, y, w, false, Triple("Too few bags for the lines", 12f, SAND)); return }
        val q = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 1.2f }; val rep = max(1, p.first + p.second); val n = if (rep > 6) rep else 6
        for (i in 0 until n) { val on = com.example.flock.domain.PanSeries.isOn(i, p.first, p.second); q.color = if (on) SAND else Color.parseColor("#6B727B"); q.style = if (on) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE
            drawCircle(4.5f + i * 9f, h / 2, 3.2f, q) }
        line(n * 9f + 5f, y, w - n * 9f - 6f, false, Triple(if (p.second > 0) "${p.first} on · ${p.second} off" else "All on", 13f, SAND), Triple(" · ${p.third} pans", 11.5f, GREY))
    }
    fun Canvas.heat(x: WidgetFacts, w: Float, h: Float) {
        val y = h / 2 + 4.2f; val o = x.house; val wet = o?.padsWet
        val parts = arrayOf(Triple("Heater ", 11.5f, GREY), Triple(o?.heater?.let { if (it) "on" else "off" } ?: "—", 13f, if (o?.heater == true) FLAME else if (o?.heater == null) GREY else Color.WHITE),
            Triple("   Pads ", 11.5f, GREY), Triple(wet?.let { if (it) "wet" else "dry" } ?: "—", 13f, if (wet == true) SKY else if (wet == null) GREY else Color.WHITE))
        line(w, y, w - 4f, true, *parts)
    }
}
