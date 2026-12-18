package com.example.flock.ui.screens

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.foundation.layout.size
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.Probes
import com.example.flock.domain.Sensors
import com.example.flock.models.HouseMap
import com.example.flock.ui.Fmt
import kotlin.math.max
import kotlin.math.min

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

/** v107: humidity on the same scale, wet blue and dry red: the ends 15 points past the ideal range */
fun humidColor(rh: Double, lo: Double, hi: Double): Color {
    val mid = (lo + hi) / 2; val half = (hi - lo) / 2 + 15
    return heatColor((mid - rh) / half * 3.0, 0.0, 0.0)
}

/**
 * v107: the house's air and floor through the day, on the whole house at its true proportions (v86–v106: the side of the house only,
 * stretched, and only its temperature): temperature, humidity, litter or density; the fans turning as the controller runs them, the
 * air going from the pads to the fans, and every sensor where it hangs. The slider goes through the day's readings; ▶ plays them.
 */
@Composable
fun HouseHeatMap(d: OutputData, readings: List<SensorReadingEntity>, atS: Long, /** next-ui: false — the numbers only; the drawing is the slider under the birds */ drawing: Boolean = true) {
    val farm = d.farm
    val L = farm.usableLengthFt.coerceAtLeast(20.0); val W = farm.usableWidthFt.coerceAtLeast(10.0); val H = farm.heightFt.takeIf { it > 0 } ?: 8.0
    val zone = remember(farm.timeZone) { farmZone(farm) }
    val day0 = remember(atS, zone) { java.time.Instant.ofEpochSecond(atS).atZone(zone).toLocalDate().atStartOfDay(zone).toEpochSecond() }
    val rs = remember(readings, day0) {
        readings.filter { it.isReading && (it.temps.isNotBlank() || it.avgTemp != null) && it.epoch in day0 until day0 + 86400 }.sortedBy { it.epoch } }
    if (rs.isEmpty()) return
    var layer by rememberSaveable { mutableStateOf(AirLayer.TEMP) }
    // the time under the finger, seconds of the day; null: the page's own time
    // next-ui: the page's main time moves it too (a new time on the rail drops the one slid here)
    var slid by remember(day0, atS) { mutableStateOf<Long?>(null) }
    var playing by remember(day0) { mutableStateOf(false) }
    val firstS = rs.first().epoch - day0; val lastS = rs.last().epoch - day0
    LaunchedEffect(playing, day0) {
        if (!playing) return@LaunchedEffect
        var s = (slid ?: firstS).let { if (it >= lastS - 600) firstS else it }
        while (true) {
            slid = s
            kotlinx.coroutines.delay(150)
            s += 600
            if (s > lastS) { slid = lastS; playing = false; break }
        }
    }
    val r = readingAt(rs, day0 + (slid ?: (atS - day0))) ?: return
    val rHour = java.time.Instant.ofEpochSecond(r.epoch).atZone(zone).hour
    // worked out off the screen's thread; the last one stays until the next is ready
    val first = remember(d) { houseMapOf(d, rHour, ctl = r) }
    val field by produceState(first, d, r) { value = kotlinx.coroutines.withContext(OutputThreads.dispatcher) { houseMapOf(d, rHour, ctl = r) } }
    val fans = remember(rs, r, farm.fanCount) { fansAt(rs, r, farm.fanCount) }
    val padsWet = r.pads.any { it.isDigit() }
    val now = remember(r) { Probes.values(r.temps) }
    val seen = remember(rs) { rs.flatMap { Probes.values(it.temps).keys }.toSet() }
    val probes = remember(farm.sensorSetup, L, seen) { Sensors.probes(farm.sensorSetup, L, seen).filter { it.on } }
    val hum = remember(farm.sensorSetup, L, rs) { Sensors.humidity(farm.sensorSetup, L, rs.any { it.humidity != null }) }
    val lo = d.e.tempMin; val hi = d.e.tempMax; val rhLo = d.e.rhMin; val rhHi = d.e.rhMax
    val P = kindColor(ValueKind.PRESENT); val PR = kindColor(ValueKind.PREDICTED); val dim = Color.White.copy(alpha = 0.8f)
    val numF = com.example.ui.theme.NumberFont
    val airy = layer == AirLayer.TEMP || layer == AirLayer.HUMID
    val mapLayer = if (layer == AirLayer.DENSITY) HouseMap.Layer.DENSITY else HouseMap.Layer.LITTER

    val scene = remember(field, layer, fans, padsWet, probes, hum, now, r) {
        val f = field; val lim = f.limits(mapLayer); val (low, most) = if (airy) 0.0 to 1.0 else f.range(mapLayer)
        fun airAt(x: Double) = if (layer == AirLayer.HUMID) humidColor(f.rh(x), rhLo, rhHi) else heatColor(f.airC(x), lo, hi)
        val cells = (0 until 60).map { a -> val x = (a + 0.5) / 60 * L
            if (airy) airAt(x).let { c -> List(1) { c } } else (0 until 26).map { b -> val v = f.value(mapLayer, x, (b + 0.5) / 26 * W)
                // the colour says good or past the most; the shade, from the least to the most on this floor, shows the pattern
                heatColor(v, lim, low).let { c -> val a = (0.3 + 0.7 * ((v - low) / max(1e-6, most - low)).coerceIn(0.0, 1.0)).toFloat(); Color(0.06f + (c.red - 0.06f) * a, 0.07f + (c.green - 0.07f) * a, 0.06f + (c.blue - 0.06f) * a) } } }
        HouseScene(L, W, H, farm.fanCount, farm.padAreaFt2, listOf(d.penStartFt, d.barricadeFtNow).filter { it > 0.5 && it < L - 0.5 }, cells, airy,
            (0..20).map { airAt(L * it / 20) }, fans, padsWet,
            probes.map { p -> Post("T${p.k} " + (now[p.k]?.let { Fmt.n(it, 1) } ?: "—"), p.lengthFt, p.heightM, now[p.k]?.let { heatColor(it, lo, hi) } ?: Color.White, 22f) } +
                listOfNotNull(hum?.let { h -> Post("H1 " + (r.humidity?.let { num(it, 0) + " %" } ?: "—"), h.lengthFt, h.heightM, r.humidity?.let { humidColor(it, rhLo, rhHi) } ?: Color.White, 40f) }))
    }
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = (it / 1_000_000L % 3_600_000L) / 1000f } }

    var tilt by rememberSaveable { androidx.compose.runtime.mutableFloatStateOf(1f) }
    SectionCard(GIcon.TEMP, if (drawing) "House" else "House sensors", null) {
        if (drawing) {
        PickChips(AirLayer.values().map { it.name to it.label }, layer.name, { layer = AirLayer.valueOf(it) }, "air_layer")
        HouseIso(scene, tilt) { t }
        // next-ui: 2D (the plan from above) ↔ 3D (the corner view)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("2D", style = MaterialTheme.typography.labelLarge, color = if (tilt < 0.5f) Color.White else dim)
            androidx.compose.material3.Slider(tilt, { tilt = it }, Modifier.weight(1f).padding(horizontal = 8.dp).height(30.dp).testTag("house_tilt"),
                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White.copy(alpha = 0.6f),
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)))
            Text("3D", style = MaterialTheme.typography.labelLarge, color = if (tilt >= 0.5f) Color.White else dim)
        } }
        FanRow(farm.fanCount.coerceIn(0, 24), fans) { t }
        // the day on a line (next-ui: only with the drawing; the page's time moves the rest)
        if (drawing) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (playing) "❚❚" else "▶", style = MaterialTheme.typography.titleLarge, color = Color.White,
                modifier = Modifier.clickable { playing = !playing }.padding(end = 12.dp, top = 6.dp, bottom = 6.dp).testTag("heat_play"))
            val tm = java.time.Instant.ofEpochSecond(r.epoch).atZone(zone)
            val tmS = String.format(java.util.Locale.US, "%02d:%02d", tm.hour, tm.minute)
            // the time for screen readers (drawn on the bubble above the thumb)
            androidx.compose.foundation.layout.Box(Modifier.size(1.dp).testTag("heat_time")
                .semantics { text = androidx.compose.ui.text.AnnotatedString(tmS) })
            Canvas(Modifier.weight(1f).padding(start = 4.dp).height(64.dp).testTag("heat_slider")
                .pointerInput(day0, firstS, lastS) {
                    val pad = 22.dp.toPx()
                    fun at(x: Float) = (((x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * 86400).toLong().coerceIn(firstS, lastS)
                    detectHorizontalDragGestures(onDragStart = { playing = false; slid = at(it.x) }) { ch, _ -> ch.consume(); slid = at(ch.position.x) }
                }
                .pointerInput(day0, firstS, lastS) {
                    val pad = 22.dp.toPx()
                    detectTapGestures { o -> playing = false; slid = (((o.x - pad) / (size.width - 2 * pad)).coerceIn(0f, 1f) * 86400).toLong().coerceIn(firstS, lastS) }
                }) {
                val pad = 22.dp.toPx(); val w = size.width - 2 * pad; val y = size.height * 0.58f
                fun x(s: Long) = pad + s / 86400f * w
                drawLine(Color.White.copy(alpha = 0.25f), Offset(pad, y), Offset(pad + w, y), 4.dp.toPx())
                val step = max(1, rs.size / 96)
                for (q in rs.indices step step) {
                    val a = rs[q]; val b = rs[min(rs.size - 1, q + step)]
                    if (b.epoch - a.epoch <= 3600) drawLine(a.avgTemp?.let { heatColor(it, lo, hi) } ?: Color.White, Offset(x(a.epoch - day0), y), Offset(x(b.epoch - day0), y), 4.dp.toPx())
                }
                val paint = Paint().apply { isAntiAlias = true; textSize = 9.5f * density; typeface = com.example.ui.theme.AppFonts.mono
                    color = Color.White.copy(alpha = 0.8f).toArgb(); textAlign = Paint.Align.CENTER }
                for (h in 0..24 step 6) drawContext.canvas.nativeCanvas.drawText(h.toString(), x(h * 3600L), size.height - 2.dp.toPx(), paint)
                drawCircle(Color.White, 9.dp.toPx(), Offset(x(r.epoch - day0), y))
                // next-ui: the time on a bubble above the thumb, where the finger does not cover it
                val tp = Paint().apply { isAntiAlias = true; textSize = 14f * density; typeface = com.example.ui.theme.AppFonts.mono; color = Color.Black.toArgb(); textAlign = Paint.Align.CENTER }
                val bw = tp.measureText(tmS) + 12.dp.toPx(); val bx = x(r.epoch - day0).coerceIn(bw / 2, size.width - bw / 2)
                drawRoundRect(Color.White, Offset(bx - bw / 2, 0f), androidx.compose.ui.geometry.Size(bw, 20.dp.toPx()), androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()))
                drawContext.canvas.nativeCanvas.drawText(tmS, bx, 15.dp.toPx(), tp)
            }
        }
        // what the house does to the air: outside, then at the front, the middle and the fans
        val small = MaterialTheme.typography.labelSmall; val big = MaterialTheme.typography.titleSmall.copy(fontFamily = numF)
        Column(Modifier.fillMaxWidth().testTag("air_way"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val xs = listOf(0.0, L / 2, L)
            Row { listOf("", "outside", "front", "middle", "fans").forEachIndexed { i, s -> Text(s, style = small, color = dim, modifier = Modifier.weight(if (i == 0) 0.7f else 1f), maxLines = 1) } }
            listOf(Triple("°C", 1, listOf(field.i.sources.outsideC) + xs.map { field.airC(it) }), Triple("% RH", 0, listOf(field.i.sources.outsideRh) + xs.map { field.rh(it) })).forEachIndexed { k, (u, dec, vs) ->
                Row {
                    Text(u, style = small, color = dim, modifier = Modifier.weight(0.7f))
                    vs.forEachIndexed { i, x -> Text(x?.let { num(it, dec) } ?: "—", style = big, color = if (i == 0 && r.gpsTemp != null) P else PR,
                        modifier = Modifier.weight(1f).testTag((if (k == 0) "way_c_" else "way_rh_") + i), maxLines = 1) }
                }
            }
        }
        Column(Modifier.fillMaxWidth().testTag("air_facts"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val cross = W * H
            Fact("Air moved", Fmt.i(Math.round(fans.avgCfm).toInt()) + " cfm", P)
            Fact("Air speed, fans on", Fmt.i(Math.round(fans.runCfm / cross).toInt()) + " ft/min", P)
            if (fans.avgCfm > 1) Fact("House air changed in", Math.round(L * cross / fans.avgCfm * 60).let { s -> "${s / 60} min ${s % 60} s" }, PR)
            Fact("Heater", when (r.heaterOn) { 1 -> "on"; 0 -> "off"; else -> "—" }, P)
            Fact("Pads", if (r.pads.isBlank()) "—" else if (padsWet) "wet" else "dry", P)
            if (!airy) field.range(mapLayer).let { (a, b) -> val dec = if (layer == AirLayer.LITTER) 0 else 2
                Fact(if (layer == AirLayer.LITTER) "⚠ Litter moisture" else "⚠ Density", num(a * mapLayer.show, dec) + "–" + num(b * mapLayer.show, dec) + (if (layer == AirLayer.LITTER) " %" else " kg/ft²"), PR) }
        }
        when (layer) {
            AirLayer.TEMP -> KeyLine(heatColor(lo - 3, lo, hi) to "< " + Fmt.n(lo, 1), heatColor((lo + hi) / 2, lo, hi) to "ideal", heatColor(hi + 3, lo, hi) to "> " + Fmt.n(hi, 1))
            AirLayer.HUMID -> KeyLine(humidColor(rhLo - 15, rhLo, rhHi) to "< " + num(rhLo, 0) + " %", humidColor((rhLo + rhHi) / 2, rhLo, rhHi) to "ideal", humidColor(rhHi + 15, rhLo, rhHi) to "> " + num(rhHi, 0) + " %")
            else -> { val l = field.limits(mapLayer); fun f(x: Double) = num(x * mapLayer.show, if (layer == AirLayer.LITTER) 0 else 2)
                KeyLine(TrendGood to "≤ " + f(l.ideal), TrendAverage to "to " + f(l.most), TrendBad to "> " + f(l.most)) }
        }
        // each sensor: where it hangs, now, the day's low and high; ⚠: the farm has not set its place
        Column(Modifier.fillMaxWidth().testTag("probe_table"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row { listOf("", "ft", "high ft", "now", "low", "high").forEachIndexed { i, s -> Text(s, style = small, color = dim, modifier = Modifier.weight(if (i == 0) 0.8f else 1f)) } }
            probes.forEach { p -> val v = remember(rs, p.k) { rs.mapNotNull { Probes.values(it.temps)[p.k] } }
                SensorLine("T${p.k}", farm.sensorSetup, p.lengthFt, p.heightM, listOf(now[p.k], v.minOrNull(), v.maxOrNull()), 1, "", "probe_${p.k}") { heatColor(it, lo, hi) } }
            hum?.let { h -> val v = remember(rs) { rs.mapNotNull { it.humidity } }
                SensorLine("H1", farm.sensorSetup, h.lengthFt, h.heightM, listOf(r.humidity, v.minOrNull(), v.maxOrNull()), 0, " %", "hum_1") { humidColor(it, rhLo, rhHi) } }
            // H2 … have no column in the sheet yet
            Sensors.parse(farm.sensorSetup).filter { it.kind == 'H' && it.on && it.n != 1 }.forEach { h ->
                SensorLine(h.name, farm.sensorSetup, h.lengthFt, h.heightM, listOf(null, null, null), 0, " %", "hum_${h.n}") { Color.White } }
        }
    }
}

/** [Fmt.n] shows one decimal at the least; percents here are whole */
private fun num(x: Double, dec: Int): String = if (dec == 0) Fmt.i(Math.round(x).toInt()) else Fmt.n(x, dec)

@Composable
private fun SensorLine(name: String, setup: String, ft: Double, highM: Double, v: List<Double?>, dec: Int, unit: String, tag: String, col: (Double) -> Color) {
    Row(Modifier.testTag(tag)) {
        val cells = listOf((if (Sensors.placed(setup, name)) "" else "⚠ ") + name, Fmt.i(Math.round(ft).toInt()), Fmt.n(highM * 3.28084, 1)) + v.map { x -> x?.let { num(it, dec) + unit } ?: "—" }
        cells.forEachIndexed { i, s ->
            Text(s, style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = v.getOrNull(i - 3)?.let(col) ?: Color.White,
                modifier = Modifier.weight(if (i == 0) 0.8f else 1f), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun Fact(name: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth()) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = color, maxLines = 1)
    }
}
