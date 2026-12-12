package com.example.flock.ui.screens

import com.example.flock.ui.Fmt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * v93: the day's feeding check — two times, once a day, for the first feeding: when it was loaded and when its pans were
 * seen empty (or "not empty" by the next feeding). Any time can be set: now, earlier or later. v101: and about how many
 * [bags] it took ([planBags] until entered: shown, never saved by itself). [onSave] gets (loaded, empty, bags): a value to
 * set ("HH:mm", "none", or "" to clear) or null to leave as it is.
 */
@Composable
fun FeedCheckRow(loaded: String, empty: String, tookH: Double?, onSave: (String?, String?, Double?) -> Unit, bags: Double? = null, planBags: Double = 0.0, nowHHmm: () -> String) {
    var editing by remember { mutableStateOf<String?>(null) }
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { editing = "loaded" }, modifier = Modifier.weight(1f).testTag("feedcheck_loaded")) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Loaded " + loaded.ifBlank { "—" }, color = Color.White, maxLines = 1, softWrap = false)
                if (loaded.isNotBlank()) Text((bags?.let { Fmt.n(it, 1) } ?: "—") + " bags", style = num, color = if (bags != null) kindColor(ValueKind.PRESENT) else Color.White.copy(alpha = 0.6f),
                    maxLines = 1, softWrap = false, modifier = Modifier.testTag("feedcheck_bags"))
            }
        }
        OutlinedButton(onClick = { editing = "empty" }, modifier = Modifier.weight(1f).testTag("feedcheck_empty")) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Empty " + when (empty) { "none" -> "no"; "" -> "—"; else -> empty }, color = Color.White, maxLines = 1, softWrap = false)
                tookH?.let { h ->
                    val m = Math.round(h * 60).toInt()
                    Text(String.format("%d:%02d h", m / 60, m % 60), style = num, color = kindColor(ValueKind.PRESENT), maxLines = 1, softWrap = false, modifier = Modifier.testTag("feedcheck_took"))
                }
            }
        }
    }
    editing?.let { which ->
        val cur = if (which == "loaded") loaded else empty
        // the bags belong to the loading time: asked with Empty too once that is known
        FeedCheckDialog(if (which == "loaded") "Loaded" else "Empty", cur.takeIf { it.contains(":") } ?: nowHHmm(), which == "empty",
            askBags = which == "loaded" || loaded.isNotBlank(), bags = bags, planBags = planBags,
            onPick = { t, b -> if (which == "loaded") onSave(t, null, b) else onSave(null, t, b); editing = null },
            onDismiss = { editing = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedCheckDialog(title: String, hhmm: String, canNotEmpty: Boolean, askBags: Boolean, bags: Double?, planBags: Double,
                            onPick: (String, Double?) -> Unit, onDismiss: () -> Unit) {
    val parts = hhmm.split(":")
    val state = rememberTimePickerState(parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8,
        parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0, is24Hour = true)
    var text by remember { mutableStateOf(bags?.let { Fmt.n(it, 1) } ?: "") }
    val typed = text.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it in 0.0..500.0 }
    // half bags, from the plan's number until one is entered
    fun step(by: Double) { text = Fmt.n((Math.round((typed ?: planBags) * 2) / 2.0 + (if (typed == null) 0.0 else by)).coerceAtLeast(0.5), 1) }
    /** the bags to save: null leaves what is there, 0 takes it out */
    fun out(): Double? = if (!askBags) null else if (text.isBlank()) (if (bags != null) 0.0 else null) else typed
    // a Dialog with a Surface (an AlertDialog never went idle under the screen tests, v88)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(16.dp)) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                if (askBags) Row(Modifier.align(Alignment.CenterHorizontally), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { step(-0.5) }, modifier = Modifier.testTag("feedcheck_bags_less")) { Text("−", color = Color.White) }
                    OutlinedTextField(text, { t -> text = t.filter { it.isDigit() || it == '.' || it == ',' }.take(5) }, label = { Text("Bags") }, singleLine = true,
                        placeholder = { Text(Fmt.n(planBags, 1), color = kindColor(ValueKind.PREDICTED).copy(alpha = 0.6f)) }, isError = text.isNotBlank() && typed == null,
                        textStyle = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont, color = Color.White),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.width(110.dp).testTag("feedcheck_bags_field"))
                    OutlinedButton(onClick = { step(0.5) }, modifier = Modifier.testTag("feedcheck_bags_more")) { Text("+", color = Color.White) }
                }
                TimePicker(state = state)
                val ok = text.isBlank() || typed != null
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (canNotEmpty) TextButton(onClick = { onPick("none", out()) }, enabled = ok, modifier = Modifier.testTag("feedcheck_not_empty")) { Text("Not empty") }
                    TextButton(onClick = { onPick("", null) }, modifier = Modifier.testTag("feedcheck_clear")) { Text("Clear") }
                    TextButton(onClick = { onPick(String.format("%02d:%02d", state.hour, state.minute), out()) }, enabled = ok, modifier = Modifier.testTag("feedcheck_save")) { Text("Save") }
                }
            }
        }
    }
}
