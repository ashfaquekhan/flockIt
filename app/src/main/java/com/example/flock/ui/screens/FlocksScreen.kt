package com.example.flock.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Egg
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.example.flock.ui.components.FlockPullIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.flock.data.FlockEntity
import com.example.flock.ui.components.DatePickerField
import com.example.flock.ui.components.TimePickerField
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.StatusWarn
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlocksScreen(
    farmName: String,
    timeZone: String,
    flocks: List<FlockEntity>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onOpenFlock: (String) -> Unit,
    onCreateFlock: (name: String, breed: String, startDate: String, startTime: String, placed: Int, transitMort: Int, harvestAge: Int) -> Unit,
    onDeleteFlock: (String) -> Unit,
    onToggleLock: (flockId: String, locked: Boolean) -> Unit,
    onCloseFlock: (String) -> Unit = {},
    /** v88: the house's sensors (farm sensorSetup), set in a batch's settings */
    sensorSetup: String = "",
    houseFt: Double = 300.0,
    onSaveSensors: ((String) -> Unit)? = null,
    /** v126: this phone's alarm/alert switches for a flock saved for every phone */
    onShareAlarms: ((flockId: String, alarms: Boolean, alerts: Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var settingsFlock by remember { mutableStateOf<FlockEntity?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var deletingFlock by remember { mutableStateOf<FlockEntity?>(null) }
    var closingFlock by remember { mutableStateOf<FlockEntity?>(null) }
    // Batch numbers follow creation order; the list shows running batches first, newest on top.
    val seqOf = remember(flocks) { flocks.sortedBy { it.createdAt }.mapIndexed { i, f -> f.flockId to i + 1 }.toMap() }
    val ordered = remember(flocks) {
        flocks.sortedWith(compareBy<FlockEntity> { it.status == "closed" }.thenByDescending { it.startDate }.thenByDescending { it.createdAt })
    }

    Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back to farms", tint = MaterialTheme.colorScheme.primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        farmName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal),
                        maxLines = 1
                    )
                    Text(
                        "Batches / flocks",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                state = pullState,
                indicator = { FlockPullIndicator(pullState, isRefreshing) },
                modifier = Modifier.weight(1f)
            ) {
                if (ordered.isEmpty()) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Column(
                                modifier = Modifier.fillParentMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.Egg, contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("No flocks yet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal))
                                Text(
                                    "Add a batch, or pull down to sync.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(ordered.size) { idx ->
                            val flock = ordered[idx]
                            FlockCard(
                                seq = seqOf[flock.flockId] ?: (idx + 1),
                                flock = flock,
                                timeZone = timeZone,
                                onOpen = { onOpenFlock(flock.flockId) },
                                onDelete = { deletingFlock = flock },
                                onToggleLock = { onToggleLock(flock.flockId, !flock.locked) },
                                onClose = { closingFlock = flock },
                                onSettings = if (onSaveSensors != null && flock.status != "closed") ({ settingsFlock = flock }) else null,
                                onShareAlarms = onShareAlarms?.let { f -> { a: Boolean, b: Boolean -> f(flock.flockId, a, b) } }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Button(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                onClick = { showCreate = true },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = androidx.compose.ui.graphics.Color.White)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color.White)
                Text("  New flock / batch", color = Color.White, fontWeight = FontWeight.Normal)
            }
        }
    }

    settingsFlock?.let { f ->
        if (onSaveSensors != null) com.example.flock.ui.components.BatchSettingsDialog(f.name, sensorSetup, houseFt,
            onSave = { onSaveSensors(it); settingsFlock = null }, onDismiss = { settingsFlock = null })
    }
    if (showCreate) {
        CreateFlockDialog(
            defaultName = "Batch #${ordered.size + 1}",
            onDismiss = { showCreate = false },
            onCreate = { name, breed, startDate, startTime, placed, transitMort, harvestAge ->
                onCreateFlock(name, breed, startDate, startTime, placed, transitMort, harvestAge)
                showCreate = false
            }
        )
    }
    closingFlock?.let { f ->
        AlertDialog(
            onDismissRequest = { closingFlock = null },
            title = { Text("Close ${f.name}?") },
            text = { Text("Saves every day of this batch to the Google Sheet, then marks it closed and read-only. You can still open it to look back.") },
            confirmButton = { TextButton(onClick = { onCloseFlock(f.flockId); closingFlock = null }) { Text("Close batch") } },
            dismissButton = { TextButton(onClick = { closingFlock = null }) { Text("Cancel") } }
        )
    }
    deletingFlock?.let { f ->
        AlertDialog(
            onDismissRequest = { deletingFlock = null },
            title = { Text("Delete flock?") },
            text = { Text("Permanently remove \"${f.name}\" and all its daily data and tasks? This cannot be undone.") },
            confirmButton = { TextButton(onClick = { onDeleteFlock(f.flockId); deletingFlock = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deletingFlock = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FlockCard(
    seq: Int,
    flock: FlockEntity,
    timeZone: String,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onToggleLock: () -> Unit,
    onClose: () -> Unit = {},
    onSettings: (() -> Unit)? = null,
    onShareAlarms: ((alarms: Boolean, alerts: Boolean) -> Unit)? = null
) {
    var menuOpen by remember { mutableStateOf(false) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val Here = com.example.flock.notify.HerePrefs
    var alarmsHere by remember(flock.flockId) { mutableStateOf(Here.alarms(ctx, flock.flockId)) }
    var alertsHere by remember(flock.flockId) { mutableStateOf(Here.alerts(ctx, flock.flockId)) }
    val curDay = remember(flock.startDate, timeZone) {
        try {
            val zone = ZoneId.of(timeZone)
            val start = LocalDate.parse(flock.startDate, DateTimeFormatter.ISO_LOCAL_DATE)
            ChronoUnit.DAYS.between(start, LocalDate.now(zone)).toInt().coerceIn(0, com.example.flock.engine.PhysiologicalEngine.MAX_FLOCK_DAY)
        } catch (e: Exception) { 0 }
    }
    val startPretty = remember(flock.startDate) {
        try {
            LocalDate.parse(flock.startDate, DateTimeFormatter.ISO_LOCAL_DATE)
                .format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
        } catch (e: Exception) { flock.startDate }
    }
    val isClosed = flock.status == "closed"

    Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "#$seq · ${flock.name}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                    modifier = Modifier.weight(1f)
                )
                if (flock.locked) {
                    Icon(Icons.Default.Lock, contentDescription = "Locked", tint = StatusWarn, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                }
                FilterChip(
                    selected = !isClosed,
                    onClick = onOpen,
                    label = { Text(if (isClosed) "closed" else "Day $curDay") }
                )
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        if (onSettings != null) DropdownMenuItem(
                            text = { Text("Batch settings") },
                            leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                            onClick = { menuOpen = false; onSettings() }
                        )
                        // v123: this phone's own switches for this flock
                        DropdownMenuItem(
                            text = { Text("Alarms on this phone") },
                            leadingIcon = { androidx.compose.material3.Checkbox(checked = alarmsHere, onCheckedChange = null) },
                            onClick = { alarmsHere = !alarmsHere; Here.setAlarms(ctx, flock.flockId, alarmsHere) },
                            modifier = Modifier.testTag("here_alarms")
                        )
                        DropdownMenuItem(
                            text = { Text("Alerts on this phone") },
                            leadingIcon = { androidx.compose.material3.Checkbox(checked = alertsHere, onCheckedChange = null) },
                            onClick = { alertsHere = !alertsHere; Here.setAlerts(ctx, flock.flockId, alertsHere)
                                if (!alertsHere) { com.example.flock.notify.FeedCheckNotify.cancel(ctx); com.example.flock.notify.NextFeedNotify.cancel(ctx) } },
                            modifier = Modifier.testTag("here_alerts")
                        )
                        if (onShareAlarms != null) DropdownMenuItem(
                            text = { Text("Save for all phones") },
                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                            onClick = { menuOpen = false; onShareAlarms(alarmsHere, alertsHere) },
                            modifier = Modifier.testTag("here_all")
                        )
                        DropdownMenuItem(
                            text = { Text(if (flock.locked) "Unlock (allow edits)" else "Lock (read-only)") },
                            leadingIcon = { Icon(if (flock.locked) Icons.Default.LockOpen else Icons.Default.Lock, contentDescription = null) },
                            onClick = { menuOpen = false; onToggleLock() }
                        )
                        if (!isClosed) DropdownMenuItem(
                            text = { Text("Close batch (save)") },
                            leadingIcon = { Icon(Icons.Default.Archive, contentDescription = null) },
                            onClick = { menuOpen = false; onClose() }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete flock") },
                            leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                            onClick = { menuOpen = false; onDelete() }
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${flock.breed} · ${flock.birdsPlaced} placed · started $startPretty",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "ID: ${flock.flockId}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.NumberFont),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CreateFlockDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onCreate: (name: String, breed: String, startDate: String, startTime: String, placed: Int, transitMort: Int, harvestAge: Int) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var breed by remember { mutableStateOf("Ross308") }
    var startDate by remember { mutableStateOf(LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)) }
    var startTime by remember { mutableStateOf("08:00") }
    var placed by remember { mutableStateOf("") }
    var transitMort by remember { mutableStateOf("0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New flock / batch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Batch name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = breed == "Ross308", onClick = { breed = "Ross308" }, label = { Text("Ross 308") })
                    FilterChip(selected = breed == "Cobb500", onClick = { breed = "Cobb500" }, label = { Text("Cobb 500") })
                }
                DatePickerField(label = "Placement date", valueIso = startDate, onPick = { startDate = it }, modifier = Modifier.fillMaxWidth())
                TimePickerField(label = "Placement time", valueHHmm = startTime, onPick = { startTime = it }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(placed, { placed = it.filter { c -> c.isDigit() } }, label = { Text("Birds placed") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(transitMort, { transitMort = it.filter { c -> c.isDigit() } }, label = { Text("Transit mortality") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = placed.toIntOrNull() ?: 0
                val tm = transitMort.toIntOrNull() ?: 0
                // no harvest age (0): the flock runs on day by day
                if (name.isNotBlank() && p > 0) onCreate(name.trim(), breed, startDate.trim(), startTime.trim(), p, tm, 0)
            }) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
