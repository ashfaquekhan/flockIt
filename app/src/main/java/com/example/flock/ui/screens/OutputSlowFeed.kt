package com.example.flock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.flock.domain.SlowFeed
import com.example.flock.graph.FlockEvents
import com.example.flock.ui.components.TimeStepper
import kotlin.math.roundToInt

private val Sand = Color(0xFFE9C48A)

/** v140: a feeding lasted longer and the farm has not said why: one line on the Feed card, and the question over it (again each time the page opens, until answered) */
@Composable
fun SlowFeedAsk(d: OutputData, onAnswer: (SlowFeed.Found, SlowFeed.Answer, List<String>) -> Unit) {
    val s = d.slowFeed ?: return
    if (FlockEvents.slowAnswered(d.events, s)) return
    var open by rememberSaveable(s.key) { mutableStateOf(true) }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp).border(1.dp, Sand.copy(alpha = 0.7f), RoundedCornerShape(10.dp)).clickable { open = true }.padding(horizontal = 12.dp, vertical = 8.dp).testTag("slow_feed"),
        verticalAlignment = Alignment.CenterVertically) {
        Text(s.time + " lasted " + durText(s.tookH - s.expectedH) + " longer", style = MaterialTheme.typography.labelLarge, color = Sand, maxLines = 1, modifier = Modifier.weight(1f))
        Text("Why?", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
    }
    if (open) SlowFeedDialog(s, d.slowFindings(s), { open = false }) { a -> open = false; onAnswer(s, a, d.slowFindings(s)) }
}

@Composable
private fun YesNo(name: String, value: Boolean?, tag: String, set: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
        PickChips(listOf("yes" to "Yes", "no" to "No"), when (value) { true -> "yes"; false -> "no"; null -> "" }, { set(it == "yes") }, tag)
    }
}

/** Save works once all three are answered; "Later" leaves the line on the card and nothing else is held up */
@Composable
fun SlowFeedDialog(s: SlowFeed.Found, seen: List<String>, onLater: () -> Unit, onSave: (SlowFeed.Answer) -> Unit) {
    var med by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var routine by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var water by rememberSaveable { mutableStateOf<Boolean?>(null) }
    var at by rememberSaveable { mutableStateOf("") }   // left empty: no time is made up
    var name by rememberSaveable { mutableStateOf("") }
    val all = med != null && routine != null && water != null
    androidx.compose.ui.window.Dialog(onDismissRequest = onLater, properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false, usePlatformDefaultWidth = false)) {
        Surface(color = Color(0xFF1C1F24), border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(0.94f)) {
            Column(Modifier.padding(16.dp).testTag("slow_dialog"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Feed lasted longer", style = MaterialTheme.typography.titleMedium, color = Color.White)
                Text(s.time + " · " + durText(s.tookH) + (if (s.still) " and not empty" else "") + " · expected " + durText((s.expectedH * 12).roundToInt() / 12.0),
                    style = MaterialTheme.typography.labelLarge, color = Sand)
                seen.forEach { Text(it, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f)) }
                YesNo("Medicine given?", med, "slow_med") { med = it }
                if (med == true) {
                    TimeStepper(at, "given at (optional)", "slow_med_at", dialOpen = true, start = s.time) { at = it }
                    OutlinedTextField(name, { name = it.take(60) }, label = { Text("Medicine (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("slow_med_name"))
                }
                YesNo("Routine changed?", routine, "slow_routine") { routine = it }
                YesNo("Water intake okay?", water, "slow_water") { water = it }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Later", style = MaterialTheme.typography.titleSmall, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)
                        .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).clickable(onClick = onLater).padding(vertical = 12.dp).testTag("slow_later"))
                    Surface(color = Color.White.copy(alpha = if (all) 1f else 0.3f), shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1.6f)
                        .clickable(enabled = all) { onSave(SlowFeed.Answer(med!!, routine!!, water!!, if (med == true) at else "", if (med == true) name else "")) }.testTag("slow_save")) {
                        Text("Save", style = MaterialTheme.typography.titleSmall, color = Color.Black, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 12.dp)) }
                }
            }
        }
    }
}
