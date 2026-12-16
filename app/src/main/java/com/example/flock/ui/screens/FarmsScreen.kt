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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.flock.data.FarmRegistryEntity
import com.example.flock.ui.components.InitialsAvatar
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.StatusWarn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmsScreen(
    farms: List<FarmRegistryEntity>,
    userEmail: String,
    isDemoMode: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenFarm: (String) -> Unit,
    onCreateFarm: (String) -> Unit,
    onOpenSharedFarm: (String) -> Unit,
    onShareFarm: (FarmRegistryEntity) -> Unit,
    onOpenSettings: (FarmRegistryEntity) -> Unit,
    onRepairSheet: (FarmRegistryEntity) -> Unit,
    onDeleteFarm: (FarmRegistryEntity) -> Unit,
    onToggleLock: (FarmRegistryEntity) -> Unit,
    onOpenAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreate by remember { mutableStateOf(false) }
    var showOpenShared by remember { mutableStateOf(false) }
    var deletingFarm by remember { mutableStateOf<FarmRegistryEntity?>(null) }

    Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    com.example.flock.ui.components.FlockWordmark(markSize = 34.dp, textStyle = MaterialTheme.typography.titleLarge)
                    Text(
                        "Your Farms",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Normal)
                    )
                    Text(
                        text = (if (isDemoMode) "Offline · " else "") + userEmail.ifBlank { "local device" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onOpenAccount) {
                    InitialsAvatar(name = userEmail.ifBlank { "Farmer" }, size = 32.dp)
                }
            }

            Spacer(Modifier.height(12.dp))

            val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                state = pullState,
                indicator = { FlockPullIndicator(pullState, isRefreshing) },
                modifier = Modifier.weight(1f)
            ) {
                if (farms.isEmpty()) {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            Column(
                                modifier = Modifier.fillParentMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Default.Agriculture,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                Text("No farms yet", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal))
                                Text(
                                    "Create a farm, or pull down to sync your account.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(farms, key = { it.spreadsheetId }) { farm ->
                            FarmCard(
                                farm = farm,
                                onOpen = { onOpenFarm(farm.spreadsheetId) },
                                onShare = { onShareFarm(farm) },
                                onOpenSettings = { onOpenSettings(farm) },
                                onRepairSheet = { onRepairSheet(farm) },
                                onDelete = { deletingFarm = farm },
                                onToggleLock = { onToggleLock(farm) }
                            )
                        }
                        // v123: the app's version
                        item { Text("FlockIt v" + com.example.BuildConfig.VERSION_NAME, style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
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
                Text("  New farm", color = Color.White, fontWeight = FontWeight.Normal)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { showOpenShared = true },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Open a shared farm", color = androidx.compose.ui.graphics.Color(0xFFF2F2F0), fontWeight = FontWeight.Normal)
            }
        }
    }

    if (showCreate) {
        TextEntryDialog(
            title = "New farm",
            label = "Farm name",
            confirmText = "Create",
            onConfirm = { name -> if (name.isNotBlank()) onCreateFarm(name.trim()); showCreate = false },
            onDismiss = { showCreate = false }
        )
    }
    if (showOpenShared) {
        TextEntryDialog(
            title = "Open shared farm",
            label = "Google Sheet ID (from the share link)",
            confirmText = "Open",
            onConfirm = { id -> if (id.isNotBlank()) onOpenSharedFarm(id.trim()); showOpenShared = false },
            onDismiss = { showOpenShared = false }
        )
    }
    deletingFarm?.let { f ->
        AlertDialog(
            onDismissRequest = { deletingFarm = null },
            title = { Text("Delete farm?") },
            text = { Text("Remove \"${f.farmName}\" and all its flocks & data from this device? The Google Sheet (if any) is left intact.") },
            confirmButton = { TextButton(onClick = { onDeleteFarm(f); deletingFarm = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deletingFarm = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FarmCard(
    farm: FarmRegistryEntity,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onOpenSettings: () -> Unit,
    onRepairSheet: () -> Unit,
    onDelete: () -> Unit,
    onToggleLock: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth().clickable { onOpen() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    farm.farmName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal)
                )
                Text(
                    text = "${farm.role} · ${farm.syncStatus}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (farm.locked) {
                Icon(Icons.Default.Lock, contentDescription = "Locked", tint = StatusWarn, modifier = Modifier.size(18.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (farm.isOwner) {
                        DropdownMenuItem(
                            text = { Text("Share by email") },
                            leadingIcon = { Icon(Icons.Default.PersonAdd, contentDescription = null) },
                            onClick = { menuOpen = false; onShare() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Farm & shed settings") },
                        leadingIcon = { Icon(Icons.Default.Tune, contentDescription = null) },
                        onClick = { menuOpen = false; onOpenSettings() }
                    )
                    if (farm.isOwner) {
                        DropdownMenuItem(
                            text = { Text("Back up & repair sheet") },
                            leadingIcon = { Icon(Icons.Default.CloudSync, contentDescription = null) },
                            onClick = { menuOpen = false; onRepairSheet() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (farm.locked) "Unlock (allow edits)" else "Lock (read-only)") },
                        leadingIcon = { Icon(if (farm.locked) Icons.Default.LockOpen else Icons.Default.Lock, contentDescription = null) },
                        onClick = { menuOpen = false; onToggleLock() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete farm") },
                        leadingIcon = { Icon(Icons.Default.DeleteOutline, contentDescription = null) },
                        onClick = { menuOpen = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
fun TextEntryDialog(
    title: String,
    label: String,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(label) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(value) }) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
