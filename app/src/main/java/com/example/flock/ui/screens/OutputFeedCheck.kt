package com.example.flock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * v93: the day's feeding check — two times, once a day, for the first feeding: when it was loaded and when its pans were
 * seen empty (or "not empty" by the next feeding). Any time can be set: now, earlier or later. [onSave] gets
 * (loaded, empty): a value to set ("HH:mm", "none", or "" to clear) or null to leave as it is.
 */
@Composable
fun FeedCheckRow(loaded: String, empty: String, tookH: Double?, onSave: (String?, String?) -> Unit, nowHHmm: () -> String) {
    var editing by remember { mutableStateOf<String?>(null) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { editing = "loaded" }, modifier = Modifier.weight(1f).testTag("feedcheck_loaded")) {
            Text("Loaded " + loaded.ifBlank { "—" }, color = Color.White)
        }
        OutlinedButton(onClick = { editing = "empty" }, modifier = Modifier.weight(1f).testTag("feedcheck_empty")) {
            Text("Empty " + when (empty) { "none" -> "no"; "" -> "—"; else -> empty }, color = Color.White)
        }
        tookH?.let { h ->
            val m = Math.round(h * 60).toInt()
            Text(String.format("%d:%02d h", m / 60, m % 60), style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont),
                color = kindColor(ValueKind.PRESENT), modifier = Modifier.testTag("feedcheck_took"))
        }
    }
    editing?.let { which ->
        val cur = if (which == "loaded") loaded else empty
        FeedCheckDialog(if (which == "loaded") "Loaded" else "Empty", cur.takeIf { it.contains(":") } ?: nowHHmm(), which == "empty",
            onPick = { t -> if (which == "loaded") onSave(t, null) else onSave(null, t); editing = null },
            onDismiss = { editing = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeedCheckDialog(title: String, hhmm: String, canNotEmpty: Boolean, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val parts = hhmm.split(":")
    val state = rememberTimePickerState(parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8,
        parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0, is24Hour = true)
    // a Dialog with a Surface (an AlertDialog never went idle under the screen tests, v88)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface, modifier = Modifier.padding(16.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                TimePicker(state = state)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    if (canNotEmpty) TextButton(onClick = { onPick("none") }, modifier = Modifier.testTag("feedcheck_not_empty")) { Text("Not empty") }
                    TextButton(onClick = { onPick("") }, modifier = Modifier.testTag("feedcheck_clear")) { Text("Clear") }
                    TextButton(onClick = { onPick(String.format("%02d:%02d", state.hour, state.minute)) }, modifier = Modifier.testTag("feedcheck_save")) { Text("Save") }
                }
            }
        }
    }
}
