package com.example.flock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.flock.domain.Sensors

/**
 * v88: the batch settings — the house's sensors: how many temperature and how many humidity sensors, and for each one
 * on / off, its length along the house (ft) and its height (ft; kept in metres for the heat map). Typed in; nothing changes until Save.
 */
@Composable
fun BatchSettingsDialog(batchName: String, setup: String, houseFt: Double, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var list by remember(setup) { mutableStateOf(Sensors.parse(setup)) }
    // the typed text of each sensor's length and height, by name
    val lenText = remember(setup) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val htText = remember(setup) { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    fun num(t: String?) = t?.replace(",", ".")?.toDoubleOrNull()
    fun withTyped() = list.map { s -> s.copy(lengthFt = num(lenText[s.name])?.coerceIn(0.0, houseFt) ?: s.lengthFt,
        heightM = num(htText[s.name])?.coerceIn(0.0, 30.0)?.let { it / 3.28084 } ?: s.heightM) }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(0.95f).padding(vertical = 24.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$batchName · batch settings", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(rememberScrollState()).testTag("batch_settings"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((kind, label) in listOf('T' to "Temperature sensors", 'H' to "Humidity sensors")) {
                    val count = list.count { it.kind == kind }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
                        Stepper("−", "sensors_minus_$kind") { list = Sensors.resize(withTyped(), kind, count - 1, houseFt) }
                        Text("$count", style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp).testTag("sensors_count_$kind"))
                        Stepper("+", "sensors_plus_$kind") { list = Sensors.resize(withTyped(), kind, count + 1, houseFt) }
                    }
                    list.filter { it.kind == kind }.forEach { s ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(s.name, style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.width(26.dp))
                            Text(if (s.on) "on" else "off", style = MaterialTheme.typography.labelLarge,
                                color = if (s.on) Color.Black else Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.background(if (s.on) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                    .clickable { list = list.map { if (it.name == s.name) it.copy(on = !s.on) else it } }
                                    .padding(horizontal = 10.dp, vertical = 4.dp).testTag("sensor_on_${s.name}"))
                            OutlinedTextField(lenText[s.name] ?: fmt(s.lengthFt, 0), { lenText[s.name] = it }, label = { Text("Length ft") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f).testTag("sensor_len_${s.name}"))
                            OutlinedTextField(htText[s.name] ?: fmt(s.heightM * 3.28084, 1), { htText[s.name] = it }, label = { Text("Height ft") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f).testTag("sensor_ht_${s.name}"))
                        }
                    }
                }
            }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    TextButton(onClick = { onSave(Sensors.encode(withTyped(), Sensors.waitOf(setup))) }, modifier = Modifier.testTag("batch_settings_save")) { Text("Save") }
                }
            }
        }
    }
}

private fun fmt(v: Double, dec: Int): String = if (dec == 0) Math.round(v).toString() else String.format(java.util.Locale.US, "%.${dec}f", v).trimEnd('0').trimEnd('.')

@Composable
private fun Stepper(t: String, tag: String, on: () -> Unit) =
    Text(t, style = MaterialTheme.typography.titleLarge, color = Color.White,
        modifier = Modifier.border(1.dp, Color.White.copy(alpha = 0.5f), RoundedCornerShape(10.dp)).clickable(onClick = on)
            .padding(horizontal = 14.dp, vertical = 0.dp).testTag(tag))
