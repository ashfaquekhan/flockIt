package com.example.flock.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.data.FarmEntity
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Probes
import com.example.flock.ui.Fmt

/**
 * v86: a temperature on the heat map, one continuous scale: blue 3 °C under the day's least, green in the middle of the
 * ideal, red 3 °C over the most — every tenth of a degree shows.
 */
fun heatColor(t: Double, lo: Double, hi: Double): Color {
    val a = lo - 3.0; val b = hi + 3.0
    val f = ((t - a) / (b - a)).coerceIn(0.0, 1.0)
    // hue 220 (blue) → 130 (green) at the middle → 0 (red)
    val hue = if (f < 0.5) 220.0 - (220.0 - 130.0) * (f / 0.5) else 130.0 - 130.0 * ((f - 0.5) / 0.5)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.75f, 0.95f)))
}

/**
 * v86: the house's temperature probes. A chip for each probe (tap: on / off; the chip on is the one a tap on the drawing
 * places); the house's side (length × height) coloured between the probes, at the time on the rail or played through the
 * day; under it each probe now, low and high.
 */
@Composable
fun HouseHeatMap(d: OutputData, readings: List<SensorReadingEntity>, atS: Long, onFarmChange: ((FarmEntity) -> Unit)?) {
    val rs = remember(readings) { readings.filter { it.isReading && it.temps.isNotBlank() }.sortedBy { it.epoch } }
    if (rs.isEmpty()) return
    val farm = d.farm
    val L = farm.usableLengthFt
    val hM = (farm.heightFt * 0.3048).coerceAtLeast(1.5)
    val withData = remember(rs) { rs.flatMap { Probes.values(it.temps).keys }.toSet() }
    var setup by remember(farm.sensorSetup) { mutableStateOf(farm.sensorSetup) }
    val probes = Probes.resolve(setup, L, withData)
    var pick by remember { mutableIntStateOf(probes.firstOrNull { it.on }?.k ?: 1) }
    var playing by remember { mutableStateOf(false) }
    var frame by remember(rs) { mutableIntStateOf(-1) }
    LaunchedEffect(playing, rs) {
        if (!playing) return@LaunchedEffect
        var i = 0
        while (playing) { frame = i; i = (i + maxOf(1, rs.size / 120)) % rs.size; kotlinx.coroutines.delay(60) }
    }
    val r = if (playing && frame in rs.indices) rs[frame] else rs.lastOrNull { it.epoch <= atS } ?: rs.first()
    val now = Probes.values(r.temps)
    val on = probes.filter { it.on && now[it.k] != null }
    val pts = on.map { Triple(it.lengthFt, it.heightM, now[it.k]!!) }
    val lo = d.e.tempMin; val hi = d.e.tempMax
    fun save(ps: List<Probes.Probe>) {
        val s = Probes.encode(ps); setup = s
        onFarmChange?.invoke(farm.copy(sensorSetup = s))
    }

    SectionCard(GIcon.TEMP, "House heat map", null) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            probes.filter { it.k in withData || Probes.parse(setup).containsKey(it.k) }.forEach { p ->
                val sel = p.k == pick && p.on
                Column(Modifier.border(1.dp, Color.White.copy(alpha = if (sel) 1f else 0.35f), RoundedCornerShape(10.dp))
                    .background(if (p.on) Color.White.copy(alpha = if (sel) 1f else 0.12f) else Color.Transparent, RoundedCornerShape(10.dp))
                    .clickable {
                        if (p.on && p.k != pick) pick = p.k
                        else { save(probes.map { if (it.k == p.k) it.copy(on = !it.on) else it }); pick = p.k }
                    }.padding(horizontal = 10.dp, vertical = 4.dp).testTag("probe_${p.k}"), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("T${p.k}", style = MaterialTheme.typography.labelLarge, color = if (sel) Color.Black else if (p.on) Color.White else Color.White.copy(alpha = 0.45f))
                    Text(if (p.on) now[p.k]?.let { Fmt.n(it, 1) } ?: "—" else "off", style = MaterialTheme.typography.labelSmall,
                        color = if (sel) Color.Black.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.6f))
                }
            }
        }
        // the house's side: front on the left, floor at the bottom; tap places the picked probe
        Canvas(Modifier.fillMaxWidth().height(150.dp).testTag("heat_map").pointerInput(probes, pick, L, hM) {
            detectTapGestures { o ->
                val padL = 6.dp.toPx(); val padB = 16.dp.toPx(); val w = size.width - 2 * padL; val h = size.height - padB - 4.dp.toPx()
                val x = ((o.x - padL) / w).coerceIn(0f, 1f) * L
                val y = ((h - o.y) / h).coerceIn(0f, 1f) * hM
                if (probes.any { it.k == pick && it.on }) save(probes.map { if (it.k == pick) it.copy(lengthFt = Math.round(x / 5.0) * 5.0, heightM = Math.round(y * 10) / 10.0) else it })
            }
        }) {
            val padL = 6.dp.toPx(); val padB = 16.dp.toPx(); val w = size.width - 2 * padL; val h = size.height - padB - 4.dp.toPx()
            val nx = 60; val ny = 12
            val cw = w / nx; val ch = h / ny
            for (i in 0 until nx) for (j in 0 until ny) {
                val t = Probes.idw(pts, (i + 0.5) * L / nx, (j + 0.5) * hM / ny) ?: continue
                drawRect(heatColor(t, lo, hi).copy(alpha = 0.75f), Offset(padL + i * cw, h - (j + 1) * ch), Size(cw + 0.5f, ch + 0.5f))
            }
            drawRect(Color.White.copy(alpha = 0.6f), Offset(padL, 0f), Size(w, h), style = Stroke(1.dp.toPx()))
            // the barricades
            listOf(d.penStartFt, d.barricadeFtNow).filter { it > 0.5 && it < L - 0.5 }.forEach { b ->
                val x = padL + (b / L * w).toFloat(); drawLine(Color.White, Offset(x, h * 0.55f), Offset(x, h), 2.dp.toPx())
            }
            val paint = android.graphics.Paint().apply { isAntiAlias = true; textSize = 10.dp.toPx(); color = Color.White.toArgb(); typeface = com.example.ui.theme.AppFonts.mono }
            probes.filter { it.on }.forEach { p ->
                val x = padL + (p.lengthFt / L * w).toFloat(); val y = (h - p.heightM / hM * h).toFloat()
                drawCircle(Color.Black, 6.dp.toPx(), Offset(x, y)); drawCircle(if (p.k == pick) Color.White else Color.White.copy(alpha = 0.7f), 6.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
                val right = x > padL + w * 0.75f
                paint.textAlign = if (right) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText("T${p.k} " + (now[p.k]?.let { Fmt.n(it, 1) } ?: "—"), if (right) x - 8.dp.toPx() else x + 8.dp.toPx(), y - 6.dp.toPx(), paint)
            }
            paint.color = Color.White.copy(alpha = 0.6f).toArgb(); paint.textAlign = android.graphics.Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText("0", padL, size.height - 2.dp.toPx(), paint)
            paint.textAlign = android.graphics.Paint.Align.RIGHT
            drawContext.canvas.nativeCanvas.drawText(Fmt.i(L.roundToIntSafe()) + " ft", padL + w, size.height - 2.dp.toPx(), paint)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val t = java.time.Instant.ofEpochSecond(r.epoch).atZone(java.time.ZoneId.systemDefault())
            Text(if (playing) "❚❚" else "▶", style = MaterialTheme.typography.titleMedium, color = Color.White,
                modifier = Modifier.padding(end = 10.dp).clickable { playing = !playing }.testTag("heat_play"))
            Text(String.format("%02d:%02d", t.hour, t.minute), style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White)
        }
        KeyLine(heatColor(lo - 3, lo, hi) to "< " + Fmt.n(lo, 1), heatColor((lo + hi) / 2, lo, hi) to "ideal", heatColor(hi + 3, lo, hi) to "> " + Fmt.n(hi, 1))
        // each probe: where it hangs, now, the day's low and high
        val dayVals = remember(rs) { (1..Probes.COUNT).associateWith { k -> rs.mapNotNull { Probes.values(it.temps)[k] } } }
        Column(Modifier.fillMaxWidth().testTag("probe_table"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val dim = Color.White.copy(alpha = 0.55f)
            Row { listOf("", "ft", "m", "now", "low", "high").forEachIndexed { i, s -> Text(s, style = MaterialTheme.typography.labelSmall, color = dim, modifier = Modifier.weight(if (i == 0) 0.8f else 1f)) } }
            probes.filter { it.on }.forEach { p ->
                val v = dayVals[p.k].orEmpty()
                Row {
                    listOf("T${p.k}", Fmt.i(p.lengthFt.roundToIntSafe()), Fmt.n(p.heightM, 1), now[p.k]?.let { Fmt.n(it, 1) } ?: "—",
                        v.minOrNull()?.let { Fmt.n(it, 1) } ?: "—", v.maxOrNull()?.let { Fmt.n(it, 1) } ?: "—").forEachIndexed { i, s ->
                        val c = if (i >= 3) s.toDoubleOrNull()?.let { heatColor(it, lo, hi) } ?: Color.White else Color.White
                        Text(s, style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = c, modifier = Modifier.weight(if (i == 0) 0.8f else 1f))
                    }
                }
            }
        }
    }
}

private fun Double.roundToIntSafe(): Int = Math.round(this).toInt()
