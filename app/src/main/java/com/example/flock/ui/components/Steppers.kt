package com.example.flock.ui.components

import androidx.compose.foundation.background
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
 * v125: a time (HH:mm): the time alone, a tap opens the round clock over the page, set it and Save (Cancel leaves it). No − / +.
 * ([dialOpen] is kept for the callers; the clock opens on a tap.)
 */
@Composable
fun TimeStepper(valueHHmm: String, name: String, tag: String, modifier: Modifier = Modifier.fillMaxWidth(), color: Color = Color.White,
                dialOpen: Boolean = false, /** v140: where the clock opens when no time is set yet ("") */ start: String = valueHHmm, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(modifier.border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).clickable { open = true }.padding(horizontal = 14.dp, vertical = 8.dp)
        .testTag(tag + "_open"), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Default.Schedule, null, tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp).padding(end = 6.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f), maxLines = 1, softWrap = false, modifier = Modifier.weight(1f))
        Text(valueHHmm.ifEmpty { "--:--" }, style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = color,
            maxLines = 1, softWrap = false, modifier = Modifier.testTag(tag))
    }
    if (open) ClockPopup(valueHHmm.ifEmpty { start }, name, tag, onDismiss = { open = false }) { onPick(it); open = false }
}

/** v125: the round clock in a popup: set the hour, then the minutes, then Save */
@Composable
fun ClockPopup(valueHHmm: String, name: String, tag: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var draft by remember { mutableStateOf(valueHHmm) }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.background(Color(0xFF15181C), RoundedCornerShape(18.dp)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
            ClockDial(draft, tag) { draft = it }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Color.White, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f).border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).clickable { onDismiss() }
                        .padding(vertical = 12.dp).testTag(tag + "_cancel"))
                Text("Save", style = MaterialTheme.typography.labelLarge, color = Color.Black, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.weight(1f).background(Color.White, RoundedCornerShape(10.dp)).clickable { onSave(draft) }
                        .padding(vertical = 12.dp).testTag(tag + "_save"))
            }
        }
    }
}

/** v124: the round clock: HH : mm on top (a tap picks which the ring sets), sun 00–11 / moon 12–23, the ring of 12 */
@Composable
fun ClockDial(valueHHmm: String, tag: String, onPick: (String) -> Unit) {
    val now by rememberUpdatedState(valueHHmm)
    val pick by rememberUpdatedState(onPick)
    fun parts(v: String): Pair<Int, Int> { val p = v.split(":"); return (p.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8) to (p.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0) }
    val (hh, mm) = parts(valueHHmm)
    var minutes by remember { mutableStateOf(false) }
    val minsNow by rememberUpdatedState(minutes)
    fun set(h: Int, m: Int) = pick(String.format("%02d:%02d", Math.floorMod(h, 24), m.coerceIn(0, 59)))
    val big = MaterialTheme.typography.headlineMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
    val sel = Color(0xFF7CB4F0)
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(String.format("%02d", hh), style = big, color = if (!minutes) Color.Black else Color.White,
                modifier = Modifier.background(if (!minutes) sel else Color.Transparent, RoundedCornerShape(8.dp)).clickable { minutes = false }
                    .padding(horizontal = 10.dp, vertical = 2.dp).testTag(tag + "_dial_h"))
            Text(":", style = big, color = Color.White)
            Text(String.format("%02d", mm), style = big, color = if (minutes) Color.Black else Color.White,
                modifier = Modifier.background(if (minutes) sel else Color.Transparent, RoundedCornerShape(8.dp)).clickable { minutes = true }
                    .padding(horizontal = 10.dp, vertical = 2.dp).testTag(tag + "_dial_m"))
            Box(Modifier.size(16.dp))
            for ((pm, icon) in listOf(false to androidx.compose.material.icons.Icons.Default.WbSunny, true to androidx.compose.material.icons.Icons.Default.DarkMode)) {
                val on = (hh >= 12) == pm
                Box(Modifier.padding(start = 6.dp).size(40.dp).background(if (on) sel else Color.Transparent, RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = if (on) 0f else 0.5f), RoundedCornerShape(10.dp))
                    .clickable { if (!on) { val (h, m) = parts(now); set(if (pm) h + 12 else h - 12, m) } }
                    .testTag(tag + if (pm) "_pm" else "_am"), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(icon, if (pm) "12 to 23" else "00 to 11", tint = if (on) Color.Black else Color.White, modifier = Modifier.size(22.dp))
                }
            }
        }
        val text = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
        val measurer = androidx.compose.ui.text.rememberTextMeasurer()
        androidx.compose.foundation.Canvas(Modifier.padding(top = 10.dp).size(240.dp).testTag(tag + "_dial")
            .pointerInput(Unit) {
                fun idx(o: androidx.compose.ui.geometry.Offset): Int {
                    val a = kotlin.math.atan2((o.x - size.width / 2f).toDouble(), (size.height / 2f - o.y).toDouble())
                    return Math.floorMod(Math.round(a / (Math.PI / 6)).toInt(), 12)
                }
                fun apply(o: androidx.compose.ui.geometry.Offset) { val (h, m) = parts(now); val i = idx(o)
                    if (minsNow) set(h, i * 5) else set((if (h >= 12) 12 else 0) + i, m) }
                awaitEachGesture {
                    val down = awaitFirstDown(); apply(down.position)
                    while (true) { val ev = awaitPointerEvent(); val ch = ev.changes.firstOrNull() ?: break
                        if (!ch.pressed) break; ch.consume(); apply(ch.position) }
                    if (!minsNow) minutes = true
                }
            }) {
            val c = androidx.compose.ui.geometry.Offset(size.width / 2, size.height / 2); val R = size.minDimension / 2
            drawCircle(Color.White.copy(alpha = 0.08f), R, c)
            val on = if (minutes) Math.floorMod(Math.round(mm / 5.0).toInt(), 12) else hh % 12
            val rr = R - 24.dp.toPx()
            fun at(i: Int) = androidx.compose.ui.geometry.Offset(c.x + rr * kotlin.math.sin(i * Math.PI / 6).toFloat(), c.y - rr * kotlin.math.cos(i * Math.PI / 6).toFloat())
            drawLine(sel, c, at(on), 2.dp.toPx()); drawCircle(sel, 4.dp.toPx(), c); drawCircle(sel, 20.dp.toPx(), at(on))
            for (i in 0 until 12) {
                val l = if (minutes) String.format("%02d", i * 5) else String.format("%02d", (if (hh >= 12) 12 else 0) + i)
                val t = measurer.measure(l, text.copy(color = if (i == on) Color.Black else Color.White))
                val p = at(i); drawText(t, topLeft = androidx.compose.ui.geometry.Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
            }
        }
    }
}
