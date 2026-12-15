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

/** v115: a time (HH:mm) set in place, 5 minutes a step. */
@Composable
fun TimeStepper(valueHHmm: String, name: String, tag: String, modifier: Modifier = Modifier.fillMaxWidth(), color: Color = Color.White, onPick: (String) -> Unit) {
    val now by rememberUpdatedState(valueHHmm)
    Stepper(valueHHmm, name, tag, modifier, color) { n -> onPick(timeStepped(now, n)) }
}
