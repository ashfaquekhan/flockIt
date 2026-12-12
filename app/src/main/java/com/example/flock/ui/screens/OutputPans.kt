package com.example.flock.ui.screens

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import com.example.flock.ui.Fmt
import com.example.ui.theme.ValuePredicted
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * v79: the pans of one feeder line, drawn short: the hopper, the first pans of the birds' floor in the pattern (on filled,
 * off crossed, "on"/"off" under the first repeat), the last barricade, and the tube on to the sensor pan at the line's end
 * — the feed runs the whole tube before the motor stops. By hand: the pans on the floor only.
 */
@Composable
fun PanStrip(d: OutputData, o: OutputData.FeedOption, pat: OutputData.PanPattern) {
    val pr = kindColor(ValueKind.PREDICTED)
    val dim = Color.White.copy(alpha = 0.6f)
    val num = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    fun ft(x: Double) = x.roundToInt().toString()
    Column(Modifier.fillMaxWidth().testTag("feed_pans")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Pans", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
            // v96: birds a pan: blue to the ideal 45, white to the limit, red over it
            if (pat.birdsPerPan < 1e6) Text(Fmt.i(pat.birdsPerPan.roundToInt()) + " a pan", style = num, maxLines = 1, softWrap = false, modifier = Modifier.weight(1.2f).testTag("birds_a_pan"),
                color = when { pat.birdsPerPan <= com.example.flock.domain.SpacePlan.AIM_BIRDS_PER_PAN -> kindColor(ValueKind.IDEAL)
                    com.example.flock.domain.PanSpace.crowded(pat.birdsPerPan, d.bw) -> kindColor(ValueKind.MAX); else -> Color.White })
            Text(pat.label.lowercase(), style = num, color = pr, maxLines = 1, softWrap = false)
        }
        val repeat = max(1, pat.on + pat.off)
        val shown = (if (pat.off == 0) 10 else repeat * max(2, (12 + repeat - 1) / repeat)).coerceAtMost(max(1, d.pansInArea))
        val firstOff = (0 until repeat).firstOrNull { !pat.onInSeries(it) } ?: -1
        Canvas(Modifier.fillMaxWidth().height(78.dp).padding(top = 6.dp)) {
            val px = density
            val p = Paint().apply { isAntiAlias = true; textSize = 12f * px; typeface = com.example.ui.theme.AppFonts.mono; color = dim.toArgb(); textAlign = Paint.Align.CENTER }
            val pOn = Paint(p).apply { color = pr.toArgb() }
            val y = size.height * 0.36f
            val hopW = 26f * px
            val left = hopW + 6f * px
            val sensorX = size.width - 10f * px
            val barX = sensorX - 44f * px
            val step = (barX - left - 22f * px) / shown
            val r = min(step * 0.36f, 9f * px)
            // the tube (by the line): hopper to sensor, the floor's part solid, beyond the barricade dashed
            run {
                drawRect(Color.White.copy(alpha = 0.85f), Offset(0f, y - 16f * px), Size(hopW, 22f * px), style = Stroke(1.5f * px))
                drawContext.canvas.nativeCanvas.drawText("hopper", hopW / 2 + 2f * px, y + 30f * px, p)
                drawLine(ValuePredicted.copy(alpha = 0.8f), Offset(hopW, y - 13f * px), Offset(barX, y - 13f * px), 2f * px)
                drawLine(ValuePredicted.copy(alpha = 0.8f), Offset(barX, y - 13f * px), Offset(sensorX, y - 13f * px), 2f * px,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)))
            }
            for (i in 0 until shown) {
                val c = Offset(left + (i + 0.5f) * step, y)
                if (pat.onInSeries(i)) drawCircle(pr, r, c)
                else {
                    drawCircle(Color.White.copy(alpha = 0.45f), r, c, style = Stroke(1.2f * px))
                    val k = r * 0.6f
                    drawLine(Color.White.copy(alpha = 0.45f), Offset(c.x - k, c.y - k), Offset(c.x + k, c.y + k), 1.2f * px)
                }
                // the words under the first pan on and the first pan off only
                if (pat.off > 0 && (i == 0 || i == firstOff)) drawContext.canvas.nativeCanvas.drawText(if (pat.onInSeries(i)) "on" else "off", c.x, y + r + (if (pat.onInSeries(i) || i - 1 > 0) 16f else 30f) * px, if (pat.onInSeries(i)) pOn else p)
            }
            // … the rest of the floor, then the last barricade
            drawContext.canvas.nativeCanvas.drawText("…", left + shown * step + 10f * px, y + 4f * px, p)
            drawLine(Color.White, Offset(barX, y - 20f * px), Offset(barX, y + 14f * px), 2.4f * px)
            drawContext.canvas.nativeCanvas.drawText(ft(d.barricadeFtNow) + " ft", barX, y + 30f * px, p)
            // the sensor pan at the line's end
            run {
                drawRect(ValuePredicted, Offset(sensorX - 6f * px, y - 6f * px), Size(12f * px, 12f * px))
                drawContext.canvas.nativeCanvas.drawText("sensor", sensorX - 12f * px, y - 22f * px, p)
                drawContext.canvas.nativeCanvas.drawText(ft(d.farm.usableLengthFt), sensorX - 6f * px, y + 30f * px, p)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // v100: the pans on in the whole house, then on one line
            Text((if (o.manual) "max " else "") + o.pansOn(d.feederLines) + " pans on", style = num, color = pr, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f).testTag("pans_on"))
            Text(pat.openPerLine.toString() + " on a line", style = num, color = pr, maxLines = 1, softWrap = false)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(d.pansInArea.toString() + " pans in " + ft(d.penStartFt) + "–" + ft(d.barricadeFtNow) + " ft", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                color = dim, maxLines = 1, softWrap = false)
        }
    }
}

/** v82: by hand or by the auto feeder, its sign and its name */
@Composable
fun FeedMode(manual: Boolean) {
    Row(Modifier.fillMaxWidth().testTag(if (manual) "feed_sign_manual" else "feed_sign_auto"), verticalAlignment = Alignment.CenterVertically) {
        GameIcon(if (manual) GIcon.HAND else GIcon.AUTOFEED, 34.dp)
        Spacer(Modifier.width(10.dp))
        Text(if (manual) "Manual feeding preferred" else "Auto feeder", style = MaterialTheme.typography.titleMedium,
            color = if (manual) kindColor(ValueKind.MAX) else kindColor(ValueKind.PREDICTED))
    }
}
