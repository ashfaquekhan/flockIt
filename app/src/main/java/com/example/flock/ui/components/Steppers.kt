package com.example.flock.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** v115: one − or + : a tap is one step; held, it goes on, three steps at a time after a second. */
@Composable
private fun StepButton(sign: String, says: String, tag: String, onStep: (Int) -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    var ran by remember { mutableStateOf(false) }
    LaunchedEffect(pressed) {
        if (pressed) {
            ran = false; delay(450)
            var n = 0
            while (true) { ran = true; step(if (n++ < 10) 1 else 3); delay(90) }
        }
    }
    Box(Modifier.size(44.dp).border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
        .clickable(source, null) { if (!ran) step(1); ran = false }
        .semantics { contentDescription = says }.testTag(tag), contentAlignment = Alignment.Center) {
        Text(sign, style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}

/** v115: a number set in place, no popup: − value + with its name under it. [onStep] gets the steps to move, down or up. */
@Composable
fun Stepper(value: String, name: String, tag: String, modifier: Modifier = Modifier, color: Color = Color.White, onStep: (Int) -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        StepButton("−", "$name less", tag + "_less") { onStep(-it) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = color,
                maxLines = 1, softWrap = false, modifier = Modifier.testTag(tag))
            Text(name, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.6f), maxLines = 1, softWrap = false)
        }
        StepButton("+", "$name more", tag + "_more") { onStep(it) }
    }
}

/** "HH:mm" moved by [steps] of 5 minutes, round the clock; the first step lands on a whole 5. */
fun timeStepped(hhmm: String, steps: Int): String {
    val p = hhmm.split(":")
    val m = (p.getOrNull(0)?.toIntOrNull() ?: 8) * 60 + (p.getOrNull(1)?.toIntOrNull() ?: 0)
    val from = if (steps > 0) Math.floorDiv(m, 5) * 5 else -Math.floorDiv(-m, 5) * 5
    val t = Math.floorMod(from + steps * 5, 1440)
    return String.format("%02d:%02d", t / 60, t % 60)
}

/**
 * v115: a time (HH:mm) set in place, 5 minutes a step. v123: under it the hours (00–23) and the minutes (00–55) as two strips: a tap
 * or a slide on each sets it, so any time is two touches; − / + stay for a nudge.
 */
@Composable
fun TimeStepper(valueHHmm: String, name: String, tag: String, modifier: Modifier = Modifier.fillMaxWidth(), color: Color = Color.White, onPick: (String) -> Unit) {
    val now by rememberUpdatedState(valueHHmm)
    val pick by rememberUpdatedState(onPick)
    val p = now.split(":"); val hh = p.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8; val mm = p.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
    fun set(h: Int, m: Int) = pick(String.format("%02d:%02d", h.coerceIn(0, 23), m.coerceIn(0, 59)))
    Column(modifier) {
        Stepper(valueHHmm, name, tag, Modifier.fillMaxWidth(), color) { n -> pick(timeStepped(now, n)) }
        TimeStrip(24, hh, { it % 3 == 0 }, { String.format("%02d", it) }, tag + "_hours") { h ->
            val q = now.split(":"); set(h, q.getOrNull(1)?.toIntOrNull() ?: 0) }
        TimeStrip(12, mm / 5, { true }, { String.format("%02d", it * 5) }, tag + "_mins") { i ->
            val q = now.split(":"); set(q.getOrNull(0)?.toIntOrNull() ?: 8, i * 5) }
    }
}

/** one strip of [n] cells, [on] marked; tap or slide picks; the cells for which [label] shows get their text */
@Composable
private fun TimeStrip(n: Int, on: Int, shows: (Int) -> Boolean, label: (Int) -> String, tag: String, onPick: (Int) -> Unit) {
    val picked by rememberUpdatedState(onPick)
    val text = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().padding(top = 6.dp).height(34.dp).testTag(tag)
        .pointerInput(n) {
            fun at(x: Float) = ((x / size.width) * n).toInt().coerceIn(0, n - 1)
            detectTapGestures { picked(at(it.x)) }
        }
        .pointerInput(n) {
            fun at(x: Float) = ((x / size.width) * n).toInt().coerceIn(0, n - 1)
            var last = -1
            detectHorizontalDragGestures(onDragStart = { last = at(it.x); picked(last) }) { ch, _ -> ch.consume(); val i = at(ch.position.x); if (i != last) { last = i; picked(i) } }
        }) {
        val w = size.width / n; val r = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
        drawRoundRect(Color.White.copy(alpha = 0.35f), size = size, cornerRadius = r, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        drawRoundRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(on * w, 0f), size = androidx.compose.ui.geometry.Size(w, size.height), cornerRadius = r)
        for (i in 0 until n) {
            if (i != on && (!shows(i) || kotlin.math.abs(i - on) == 1)) continue
            val t = measurer.measure(label(i), text.copy(color = if (i == on) Color.Black else Color.White.copy(alpha = 0.7f)))
            val x = (i * w + w / 2 - t.size.width / 2f).coerceIn(0f, size.width - t.size.width)
            drawText(t, topLeft = androidx.compose.ui.geometry.Offset(x, (size.height - t.size.height) / 2f))
        }
    }
}
