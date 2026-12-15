package com.example.flock.ui.screens

import androidx.compose.foundation.layout.padding
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.flock.domain.Travel
import com.example.flock.ui.Fmt
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sqrt

/** The walk's three colours: the furthest bird's walk now (green), the ideal (blue), the most (red). */
private val WalkNow = TrendGood
private val WalkIdeal get() = kindColor(ValueKind.IDEAL)
private val WalkMost = TrendBad
/** v79: a bird that walks further than the ideal but within the most */
private val WalkFar = Color(0xFFF2B84B)


/**
 * What the floor looks like to a bird looking for feed or water, seen from above and to scale: lines [gapM] apart with
 * points on them [alongM] apart (open or shut), or — for trays and chick drinkers — points spread on a square grid.
 */
private class Layout(val gapM: Double, val alongM: Double, val open: (Int) -> Boolean, val grid: Boolean = false)

/**
 * The walk to feed, drawn (v56, back from v52): the floor from above, to scale — the pans on their lines, open and shut
 * (or the trays while the chicks have them), the furthest bird (✕) and its walk to the nearest open pan, and round that
 * pan the walk now (green), the ideal (blue, dashed) and the most (red, dashed).
 */
@Composable
fun WalkFeedDrawing(d: OutputData, pat: OutputData.PanPattern) {
    val floorM2 = d.areaInUseFt2 / 10.7639
    val trays = Travel.spread(floorM2, d.traysOnFloor)
    val lay = if (trays != null && trays < pat.travelM) sqrt(floorM2 / d.traysOnFloor).let { Layout(it, it, { true }, grid = true) }
        else Layout(d.feederGapFt * 0.3048, d.panSpacingFt * 0.3048, { pat.onInSeries(it) })
    WalkFloor(lay, d.feedWalkM(pat), d.walkLimits, "walk_feed")
    WalkCaption(lay, if (lay.grid) "trays" else "pans", d.walkLimits)
}

/** The walk to water, drawn the same way: the nipples on their lines (or the chick drinkers while they are down). */
@Composable
fun WalkWaterDrawing(d: OutputData) {
    val floorM2 = d.areaInUseFt2 / 10.7639
    val drinkers = Travel.spread(floorM2, d.chickDrinkersOnFloor)
    val lay = if (drinkers != null && drinkers < Travel.furthest(d.drinkerGapFt * 0.3048, d.nippleGapM))
        sqrt(floorM2 / d.chickDrinkersOnFloor).let { Layout(it, it, { true }, grid = true) }
        else Layout(d.drinkerGapFt * 0.3048, d.nippleGapM, { true })
    WalkFloor(lay, d.waterWalkM, d.walkLimits, "walk_water")
    WalkCaption(lay, if (lay.grid) "chick drinkers" else "nipples", d.walkLimits)
}

/** Under a walk drawing: what the circles are, and the spacing drawn. */
@Composable
private fun WalkCaption(lay: Layout, points: String, l: Travel.Limits) {
    ColourKey(listOf(WalkNow to "walk now", WalkIdeal to "ideal ${Fmt.n(com.example.flock.ui.U.ft(l.safeM), 1)} ft", WalkMost to "most ${Fmt.n(com.example.flock.ui.U.ft(l.maxM), 1)} ft"))
    ColourKey(listOf(WalkNow to "bird near", WalkFar to "far", WalkMost to "too far"))
    Text(if (lay.grid) "$points one every ${Fmt.n(com.example.flock.ui.U.ft(lay.gapM), 1)} ft" else "lines ${Fmt.n(com.example.flock.ui.U.ft(lay.gapM), 1)} ft apart · $points ${Fmt.n(com.example.flock.ui.U.ft(lay.alongM), 1)} ft apart",
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White.copy(alpha = 0.7f))
}

/**
 * The floor from above, to scale: two lines with the floor halfway to the next ones on either side (or a grid of trays),
 * the open and shut points, the furthest bird (✕) and its walk to the nearest open point, and round that point the
 * walk now (green), the ideal (blue) and the most (red).
 */
@Composable
private fun WalkFloor(lay: Layout, walkM: Double, l: Travel.Limits, tag: String) {
    // v79: the birds walk: each from its spot to the nearest open point and back, coloured by how far it is
    var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { while (true) withFrameNanos { t = (it / 1_000_000L % 600_000L) / 1000f } }
    Canvas(Modifier.fillMaxWidth().padding(top = 10.dp).height(160.dp).testTag(tag)) {
        val px = density
        // two gaps tall: lines at a quarter and three quarters, the furthest bird halfway between them
        val hM = lay.gapM * 2
        val s = (size.height / hM).toFloat()           // px a metre
        val wM = size.width / s
        fun X(m: Double) = (m * s).toFloat()
        val rows = listOf(lay.gapM * 0.5, lay.gapM * 1.5)
        val n = ceil(wM / lay.alongM).toInt() + 1
        val pts = buildList { rows.forEach { y -> for (i in 0 until n) add(Triple(lay.alongM * (i + if (lay.grid) 0.5 else 0.25), y, lay.open(i))) } }
        val open = pts.filter { it.third }
        clipRect {
            if (!lay.grid) rows.forEach { y -> drawLine(Color.White.copy(alpha = 0.45f), Offset(0f, X(y)), Offset(size.width, X(y)), 1.5f * px) }
            val dotR = (if (lay.alongM * s < 9f * px) 1.8f else 3.2f) * px
            pts.forEach { (x, y, on) ->
                val c = Offset(X(x), X(y))
                if (on) drawCircle(Color.White, dotR, c)
                else {
                    drawCircle(Color.White.copy(alpha = 0.4f), dotR, c, style = Stroke(1f * px))
                    drawLine(Color.White.copy(alpha = 0.4f), Offset(c.x - dotR, c.y - dotR), Offset(c.x + dotR, c.y + dotR), 1f * px)
                }
            }
            // the birds: fixed spots over the floor, each walks to its nearest open point, eats, walks back
            if (open.isNotEmpty()) for (b in 0 until 26) {
                val hx = frac(b * 0.6180339 + 0.13) * wM; val hy = frac(b * 0.7548777 + 0.41) * hM
                val nb = open.minByOrNull { hypot(it.first - hx, it.second - hy) }!!
                val dist = hypot(nb.first - hx, nb.second - hy)
                val col = when { dist <= l.safeM -> WalkNow; dist <= l.maxM -> WalkFar; else -> WalkMost }
                val ph = ((t / 5f + b * 0.137f) % 1f)
                val k = when { ph < 0.35f -> ph / 0.35f; ph < 0.55f -> 1f; ph < 0.9f -> 1f - (ph - 0.55f) / 0.35f; else -> 0f }
                val e = (k * k * (3 - 2 * k)) * 0.85f
                val bx = X(hx + (nb.first - hx) * e); val by = X(hy + (nb.second - hy) * e)
                if (k > 0f && k < 1f) drawLine(col.copy(alpha = 0.25f), Offset(X(hx), X(hy)), Offset(bx, by), 1f * px)
                drawCircle(col, 4.2f * px, Offset(bx, by))
                drawCircle(Color.Black, 1.1f * px, Offset(bx + 1.6f * px, by - 1.2f * px))
            }
            // the furthest bird: halfway between the lines, halfway between two open points (the middle of a square on a grid)
            val firstOpen = open.minByOrNull { it.first } ?: return@clipRect
            val sameRow = open.filter { it.second == firstOpen.second }.map { it.first }.sorted()
            val gapAlong = if (sameRow.size >= 2) sameRow[1] - sameRow[0] else lay.alongM
            val fx = (sameRow.firstOrNull { X(it + gapAlong / 2) > size.width * 0.35f } ?: firstOpen.first) + gapAlong / 2
            val fy = lay.gapM
            val near = open.minByOrNull { hypot(it.first - fx, it.second - fy) }!!
            val f = Offset(X(fx), X(fy)); val t = Offset(X(near.first), X(near.second))
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f * px, 4f * px))
            drawCircle(WalkMost, (l.maxM * s).toFloat(), t, style = Stroke(1.6f * px, pathEffect = dash))
            drawCircle(WalkIdeal, (l.safeM * s).toFloat(), t, style = Stroke(1.6f * px, pathEffect = dash))
            drawCircle(WalkNow, (walkM * s).toFloat(), t, style = Stroke(1.8f * px))
            drawLine(WalkNow, f, t, 1.6f * px)
            val k = 5f * px
            drawLine(Color.White, Offset(f.x - k, f.y - k), Offset(f.x + k, f.y + k), 2.2f * px)
            drawLine(Color.White, Offset(f.x - k, f.y + k), Offset(f.x + k, f.y - k), 2.2f * px)
            val p = Paint().apply { isAntiAlias = true; textSize = 13f * px; typeface = com.example.ui.theme.AppFonts.mono; color = WalkNow.toArgb() }
            val label = Fmt.n(com.example.flock.ui.U.ft(walkM), 1) + " ft"
            val tw = p.measureText(label)
            val lx = (f.x + 9f * px).coerceAtMost(size.width - tw - 8f * px); val ly = f.y - 8f * px
            drawRoundRect(Color.Black.copy(alpha = 0.85f), Offset(lx - 4f * px, ly - 14f * px), Size(tw + 8f * px, 19f * px), CornerRadius(4f * px))
            drawContext.canvas.nativeCanvas.drawText(label, lx, ly, p)
            // a foot for scale (in the drawing's metres)
            val bar = X(1.0 / com.example.flock.ui.U.FT_PER_M)
            drawLine(Color.White.copy(alpha = 0.8f), Offset(size.width - bar - 8f * px, size.height - 8f * px), Offset(size.width - 8f * px, size.height - 8f * px), 2f * px)
            val p2 = Paint().apply { isAntiAlias = true; textSize = 9.5f * px; typeface = com.example.ui.theme.AppFonts.mono; color = Color.White.copy(alpha = 0.8f).toArgb(); textAlign = Paint.Align.CENTER }
            drawContext.canvas.nativeCanvas.drawText("1 ft", size.width - bar / 2 - 8f * px, size.height - 12f * px, p2)
        }
    }
}

private fun frac(x: Double) = x - kotlin.math.floor(x)
