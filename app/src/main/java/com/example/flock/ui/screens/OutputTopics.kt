package com.example.flock.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.height
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flock.engine.CompanyStandard
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.Fmt
import com.example.ui.theme.GlassLine
import com.example.ui.theme.StatusCrit
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.ValueIdeal
import com.example.ui.theme.ValuePresent
import kotlin.math.max
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.ceil

private val P = ValueKind.PRESENT
private val E = ValueKind.EARLIER      // v108: entered before the day shown
private val PR = ValueKind.PREDICTED
private val I = ValueKind.IDEAL
private val C = ValueKind.COMMERCIAL
private val MN = ValueKind.MIN
private val MX = ValueKind.MAX


// =================================== page pieces ===================================

@Composable
fun SectionLabel(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Normal, letterSpacing = 1.6.sp),
        color = Color.White.copy(alpha = 0.6f), modifier = Modifier.padding(top = 10.dp))
}

@Composable
fun AlertList(alerts: List<TopicAlert>) {
    if (alerts.isEmpty()) return
    OutputCard(title = "Needs attention") {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            alerts.sortedByDescending { it.level }.take(4).forEachIndexed { i, a -> AlertTile(a, i) }
        }
    }
}

/**
 * v80: one alert drawn — its sign with a ring pulsing in the alert's colour, the short name and what to do, the number;
 * under it a bar from the reference (company, cap, critical) to the number, the gap swept in again and again.
 */
@Composable
fun AlertTile(a: TopicAlert, index: Int = 0) {
    val col = alertColor(a.level)
    var t by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) androidx.compose.runtime.withFrameNanos { t = (it / 1_000_000L % 600_000L) / 1000f } }
    fun f(x: Double) = if (a.dec == 0) Fmt.i(x.roundToInt()) else Fmt.n(x, a.dec)
    Column(Modifier.fillMaxWidth().testTag("alert_tile")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
                androidx.compose.foundation.Canvas(Modifier.size(46.dp)) {
                    val ph = ((t / 1.6f) + index * 0.25f) % 1f
                    drawCircle(col.copy(alpha = 0.18f), size.minDimension * 0.36f)
                    drawCircle(col.copy(alpha = (1f - ph) * 0.8f), size.minDimension * (0.34f + 0.16f * ph),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.2f * density))
                }
                if (a.icon != null) GameIcon(a.icon, 26.dp)
                else Text("!", style = MaterialTheme.typography.titleLarge, color = col)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(a.name ?: a.text, style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 2)
                a.act?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = col, maxLines = 1) }
            }
            a.value?.let { v ->
                Text(f(v) + (if (a.unit.isNotEmpty()) " " + a.unit else ""), style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont),
                    color = col, maxLines = 1, softWrap = false)
            }
        }
        val v = a.value; val r = a.ref
        if (v != null && r != null) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(34.dp).padding(start = 56.dp)) {
                val px = density
                val lo = minOf(v, r, 0.0); val hi = maxOf(v, r) * 1.15 + 1e-9
                fun X(x: Double) = ((x - lo) / (hi - lo) * size.width).toFloat()
                val y = 9f * px
                drawRoundRect(Color.White.copy(alpha = 0.12f), androidx.compose.ui.geometry.Offset(0f, y - 3f * px),
                    androidx.compose.ui.geometry.Size(size.width, 6f * px), androidx.compose.ui.geometry.CornerRadius(3f * px))
                // the gap from the reference to the number, swept in
                val k = ((t / 2.2f + index * 0.3f) % 1f).let { if (it < 0.7f) it / 0.7f else 1f }
                val e = k * k * (3 - 2 * k)
                val xr = X(r); val xv = xr + (X(v) - xr) * e
                drawLine(col, androidx.compose.ui.geometry.Offset(xr, y), androidx.compose.ui.geometry.Offset(xv, y), 6f * px)
                drawLine(Color.White, androidx.compose.ui.geometry.Offset(xr, y - 7f * px), androidx.compose.ui.geometry.Offset(xr, y + 7f * px), 2f * px)
                drawCircle(col, 6f * px, androidx.compose.ui.geometry.Offset(xv, y))
                val p = android.graphics.Paint().apply { isAntiAlias = true; textSize = 12f * px; typeface = com.example.ui.theme.AppFonts.mono
                    color = Color.White.copy(alpha = 0.75f).toArgb(); textAlign = android.graphics.Paint.Align.CENTER }
                val label = a.refName + " " + f(r)
                val tw = p.measureText(label)
                drawContext.canvas.nativeCanvas.drawText(label, xr.coerceIn(tw / 2, size.width - tw / 2), y + 22f * px, p)
            }
        }
    }
}

// =================================== TABS ===================================

internal fun normCdf(z: Double): Double {
    // Abramowitz & Stegun 7.1.26
    val t = 1 / (1 + 0.3275911 * kotlin.math.abs(z) / Math.sqrt(2.0))
    val y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * Math.exp(-z * z / 2)
    return if (z >= 0) (1 + y) / 2 else (1 - y) / 2
}

/** Bars of the share of birds in each 5 % step around the average; the even band (±10 %) stands out. */
@Composable
internal fun WeightHistogram(bins: List<Double>, mean: Double, measured: Boolean) {
    val top = bins.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val evenCol = if (measured) ValuePresent else ValueIdeal
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val px = density
        val padB = 30f * px; val padT = 16f * px
        val bw = size.width / bins.size
        val paint = android.graphics.Paint().apply { isAntiAlias = true; textSize = 10.5f * px; typeface = com.example.ui.theme.AppFonts.mono; textAlign = android.graphics.Paint.Align.CENTER }
        bins.forEachIndexed { i, f ->
            val h = ((f / top) * (size.height - padB - padT)).toFloat()
            val isEven = i in 3..6
            drawRect((if (isEven) evenCol else Color.White.copy(alpha = 0.4f)).copy(alpha = if (measured) 1f else 0.7f),
                androidx.compose.ui.geometry.Offset(i * bw + 2f * px, size.height - padB - h), androidx.compose.ui.geometry.Size(bw - 4f * px, h))
            if (f >= 0.005) { paint.color = Color.White.copy(alpha = 0.75f).toArgb(); drawContext.canvas.nativeCanvas.drawText(Fmt.n(f * 100, 0), i * bw + bw / 2, size.height - padB - h - 3f * px, paint) }
        }
        // the average and ±10 % marks, with weights under them
        paint.color = Color.White.copy(alpha = 0.6f).toArgb()
        listOf(-0.2, -0.1, 0.0, 0.1, 0.2).forEach { dev ->
            val x = ((dev + 0.25) / 0.5 * size.width).toFloat()
            drawLine(Color.White.copy(alpha = if (dev == 0.0) 0.8f else 0.3f), androidx.compose.ui.geometry.Offset(x, padT), androidx.compose.ui.geometry.Offset(x, size.height - padB), 1f * px)
            drawContext.canvas.nativeCanvas.drawText((if (dev > 0) "+" else "") + Fmt.n(dev * 100, 0) + "%", x, size.height - padB + 12f * px, paint)
            drawContext.canvas.nativeCanvas.drawText(Fmt.n(mean * (1 + dev), 0), x, size.height - padB + 25f * px, paint)
        }
    }
}


/** The farm's time zone (the phone's if the setting can't be read). */
fun farmZone(f: com.example.flock.data.FarmEntity): java.time.ZoneId = try { java.time.ZoneId.of(f.timeZone) } catch (e: Exception) { java.time.ZoneId.systemDefault() }

@Composable
fun StockBlock(d: OutputData) {
    val f = d.farm
    OutputCard(title = "Feed store", info = "stock") {
        // v132: how long the store lasts at the company's feed, first
        val toHarvest = (d.stockTo - d.day).coerceAtLeast(0)
        val out = d.stockOutDay
        Param("Store lasts", "days",
            v(if (out != null) (out - d.day).toDouble() else toHarvest.toDouble(), 0, if (out != null && out - d.day <= STOCK_WARN_DAYS) MX else PR, if (out != null) "To day $out" else if (d.harvestAge > 0) "To harvest" else "To day ${d.stockTo}"),
            v(toHarvest.toDouble(), 0, MX, (if (d.harvestAge > 0) "Harvest day " else "Day ") + d.stockTo))
        StockChart(d)
        if (f.godownBags > 0) {
            FillBar(d.stockBagsTotal / f.godownBags, Color.White.copy(alpha = 0.7f))
            Param("Godown", "bags", v(d.stockBagsTotal, 2, E, "In store"), v(f.godownBags, 1, MX, "Holds"), v(d.godownFree, 2, E, "Free"))
        }
        val maxBags = d.stockCodes.maxOfOrNull { max(d.recByCode[it] ?: 0.0, d.stockBags(it)) } ?: 0.0
        val unit = listOf(1.0, 2.0, 5.0, 10.0, 20.0, 50.0, 100.0).firstOrNull { maxBags / it <= 20 } ?: 200.0
        (d.stockCodes + d.needToHarvest.keys).distinct().forEach { code -> FeedTypeBlock(d, code, unit) }
        CardRule()
        Text("All types, bags", style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Normal))
        StockRow(d.recBagsTD, d.usedBagsTD, d.stockBagsTotal)
        val canL = f.dieselCanL
        Param("Diesel", "L", v(d.e.dieselCansUsed * canL, 1, if (d.e.dieselCansUsed > 0) P else E, "Today"), v(d.dieselTD * canL, 1, E, "Till date"))
    }
}

/** v132: the store can run out this many days ahead before it is marked */
const val STOCK_WARN_DAYS = 3

/**
 * v132: bags in store through the flock: the days entered (white), the company's feed running it down to the harvest age
 * (dashed), the bags received as bars from the floor.
 */
@Composable
private fun StockChart(d: OutputData) {
    // the run-down stops where the store is empty (nothing below the floor)
    val past = d.stockByDay; val rec = d.receivedDays
    val ahead = d.stockAhead.let { a -> val o = a.indexOfFirst { it.second <= 0 }; if (o < 0) a else a.take(o) + (a[o].first to 0.0) }
    if (past.isEmpty() && ahead.isEmpty()) return
    val com = kindColor(C); val white = Color.White; val dim = Color.White.copy(alpha = 0.18f); val warn = kindColor(MX)
    val lastDay = max(d.stockTo, past.maxOfOrNull { it.first } ?: 0)
    val top = listOf(past.maxOfOrNull { it.second } ?: 0.0, ahead.maxOfOrNull { it.second } ?: 0.0, rec.maxOfOrNull { it.second } ?: 0.0, 1.0).max() * 1.12
    val low = minOf(0.0, past.minOfOrNull { it.second } ?: 0.0)
    val dens = LocalDensity.current
    val labelPx = with(dens) { 11.sp.toPx() }
    Canvas(Modifier.fillMaxWidth().height(150.dp).testTag("stock_chart")) {
        val l = labelPx * 2.6f; val bottom = size.height - labelPx * 1.6f; val w = size.width - l
        fun x(day: Int) = l + w * day / lastDay.toFloat()
        fun y(b: Double) = (bottom - (b - low) / (top - low) * bottom).toFloat()
        val paint = android.graphics.Paint().apply { color = Color.White.copy(alpha = 0.7f).toArgb(); textSize = labelPx; isAntiAlias = true }
        // floor, and zero when the run-down goes below it
        drawLine(dim, Offset(l, y(0.0)), Offset(size.width, y(0.0)), 1.5f)
        listOf(0.0, top / 1.12 / 2, top / 1.12).forEach { b ->
            drawContext.canvas.nativeCanvas.drawText(Fmt.n(b, 0), 0f, y(b) + labelPx * 0.35f, paint)
        }
        // received bags: bars from the floor
        rec.forEach { (day, b) ->
            val cx = x(day)
            drawLine(com.copy(alpha = 0.35f), Offset(cx, y(0.0)), Offset(cx, y(b)), 5f)
        }
        // today and the harvest day
        drawLine(Color.White.copy(alpha = 0.35f), Offset(x(d.day), 0f), Offset(x(d.day), bottom), 1.5f)
        // the run-down ahead
        if (ahead.size > 1) {
            val path = androidx.compose.ui.graphics.Path().apply { ahead.forEachIndexed { i, (day, b) -> if (i == 0) moveTo(x(day), y(b)) else lineTo(x(day), y(b)) } }
            drawPath(path, com, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3f, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
            d.stockOutDay?.let { o -> drawCircle(warn, 7f, Offset(x(o), y(0.0))) }
        }
        // the days entered
        if (past.size > 1) {
            val path = androidx.compose.ui.graphics.Path().apply { past.forEachIndexed { i, (day, b) -> if (i == 0) moveTo(x(day), y(b)) else lineTo(x(day), y(b)) } }
            drawPath(path, white, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5f))
        }
        past.lastOrNull()?.let { (day, b) -> drawCircle(white, 6f, Offset(x(day), y(b))) }
        // day marks
        val step = if (lastDay > 30) 7 else 5
        (0..lastDay step step).forEach { day ->
            drawContext.canvas.nativeCanvas.drawText("$day", x(day) - labelPx * 0.4f, size.height - 2f, paint)
        }
    }
    KeyLine(Color.White to "In store", kindColor(C) to "Com feed ahead", kindColor(C).copy(alpha = 0.5f) to "Received")
}

@Composable
private fun FeedTypeBlock(d: OutputData, code: String, unit: Double) {
    val ft = d.feedTypes.firstOrNull { it.code == code }
    val rec = d.recByCode[code] ?: 0.0
    val used = d.usedByCode[code] ?: 0.0
    val stock = d.stockBags(code)
    val need = d.needToHarvest[code] ?: 0.0
    val short = need - max(0.0, stock)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("$code · ${ft?.name ?: "Feed"}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal), modifier = Modifier.weight(1f))
            Text(Fmt.n(stock, 2), style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal),
                color = if (stock < 0) StatusCrit else kindColor(E))
        }
        if (rec > 0 || used > 0) SackStrip(max(0.0, stock) / unit, kotlin.math.min(used, rec) / unit, Color.White.copy(alpha = 0.8f))
        StockRow(rec, used, stock)
        // v132: what the company's birds still eat of it to the harvest age, and what is short or to spare
        if (need > 0.05) {
            val from = d.phaseFrom(code)?.takeIf { it > d.day }
            Param(if (d.harvestAge > 0) "To harvest" else "To day ${d.stockTo}", "bags",
                v(need, 1, C, if (from != null) "Com from day $from" else "Com"),
                if (short > 0.05) v(short, 1, MX, "Short") else v(-short, 1, PR, "Spare"))
        }
    }
}

/** What is in store, used (out of it) and received (into it), each with its symbol. */
@Composable
private fun StockRow(rec: Double, used: Double, stock: Double) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        // v81: in store first, then used, then received
        StockChip(Icons.Filled.Inventory2, "In store", v(stock, 2, if (stock < 0) MX else E), Modifier.weight(1f))
        StockChip(Icons.Filled.Upload, "Used", v(used, 2, E), Modifier.weight(1f))
        StockChip(Icons.Filled.Download, "Received", v(rec, 2, E), Modifier.weight(1f))
    }
}

@Composable
private fun StockChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, x: V, modifier: Modifier = Modifier) {
    val col = kindColor(x.kind)
    Column(modifier.background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(icon, contentDescription = label, tint = col.copy(alpha = 0.9f), modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text(label, maxLines = 1, softWrap = false, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal, fontSize = 10.5.sp, letterSpacing = (-0.1).sp), color = col.copy(alpha = 0.9f))
        }
        Text(x.text, maxLines = 1, softWrap = false,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal, fontSize = 15.sp, letterSpacing = (-0.3).sp), color = col)
    }
}

// =================================== MORTALITY ===================================


// =================================== ENVIRONMENT ===================================



