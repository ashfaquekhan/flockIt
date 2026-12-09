package com.example.flock.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.flock.data.ConfigEntity
import com.example.flock.data.FarmEntity
import com.example.flock.data.FeedTypeEntity
import com.example.ui.theme.BrandEmerald

@Composable
fun FarmSettingsDialog(
    farm: FarmEntity,
    config: ConfigEntity,
    feedTypes: List<FeedTypeEntity>,
    onDismiss: () -> Unit,
    onSaveFarmSettings: (FarmEntity, ConfigEntity) -> Unit,
    onSaveFeedType: (FeedTypeEntity) -> Unit,
    onDeleteFeedType: (String) -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }

    // Farm name IS the house name (one house per farm).
    var farmName by remember { mutableStateOf(farm.farmName) }
    var timeZone by remember { mutableStateOf(farm.timeZone) }
    var cutoffTime by remember { mutableStateOf(farm.cutoffTime) }
    var lengthFt by remember { mutableStateOf(farm.lengthFt.toString()) }
    var widthFt by remember { mutableStateOf(farm.widthFt.toString()) }
    var heightFt by remember { mutableStateOf(farm.heightFt.toString()) }
    var fanCount by remember { mutableStateOf(farm.fanCount.toString()) }
    var fanCfm by remember { mutableStateOf(farm.fanRatedCfm.toString()) }
    var drinkTankL by remember { mutableStateOf(farm.drinkTankL.toString()) }
    var feedBagKg by remember { mutableStateOf(farm.feedBagKg.toString()) }
    // Density stored kg/m² but shown/edited in kg/ft² (1 m² = 10.7639 ft²).
    var densityCap by remember { mutableStateOf(String.format("%.2f", farm.densityCapDefault * 0.092903)) }

    // Placement area, cooling pads, drinker/feeder hardware, heaters & fuel
    var usableLengthFt by remember { mutableStateOf(farm.usableLengthFt.toString()) }
    var usableWidthFt by remember { mutableStateOf(farm.usableWidthFt.toString()) }
    var padAreaFt2 by remember { mutableStateOf(farm.padAreaFt2.toString()) }
    var padCount by remember { mutableStateOf(farm.padCount.toString()) }
    var heaterCount by remember { mutableStateOf(farm.heaterCount.toString()) }
    var heaterKw by remember { mutableStateOf(farm.heaterKw.toString()) }
    var drinkerLines by remember { mutableStateOf(farm.drinkerLines.toString()) }
    var nippleLineHoldL by remember { mutableStateOf(farm.nippleLineHoldL.toString()) }
    var feederLines by remember { mutableStateOf(farm.feederLines.toString()) }
    var lineFillBags by remember { mutableStateOf(farm.lineFillBags.toString()) }
    var lineFillBagsShut by remember { mutableStateOf(if (farm.lineFillBagsShut > 0) farm.lineFillBagsShut.toString() else "") }
    var sensorPans by remember { mutableStateOf(farm.sensorPansPerLine.toString()) }
    var panSpacingFt by remember { mutableStateOf(farm.panSpacingFt.toString()) }
    var feederLineGapFt by remember { mutableStateOf(farm.feederLineGapFt.toString()) }
    var feederMoveMin by remember { mutableStateOf(farm.feederMoveMin.toString()) }
    var dieselCanL by remember { mutableStateOf(farm.dieselCanL.toString()) }
    var godownBags by remember { mutableStateOf(farm.godownBags.toString()) }
    var manualFeeders by remember { mutableStateOf(farm.manualFeeders.toString()) }
    var manualDrinkers by remember { mutableStateOf(farm.manualDrinkers.toString()) }
    var nipplesPerLine by remember { mutableStateOf(farm.nipplesPerLine.toString()) }
    var panLipCm by remember { mutableStateOf(farm.panLipCm.toString()) }
    // how the cooling pads sit (v53)
    var padLayout by remember { mutableStateOf(farm.padLayout) }
    var malesIn10 by remember { mutableStateOf(farm.malesIn10.coerceIn(0, 10)) }
    // v86: the feed and growth trims (%), the goals by day
    var feedTrim by remember { mutableStateOf(if (farm.feedTrimPct == 0.0) "0" else farm.feedTrimPct.toString()) }
    var growthTrim by remember { mutableStateOf(if (farm.growthTrimPct == 0.0) "0" else farm.growthTrimPct.toString()) }
    val goalRows = remember { androidx.compose.runtime.mutableStateListOf<Triple<String, String, String>>().apply {
        com.example.flock.domain.Goals.parse(farm.goals).forEach { p -> add(Triple(p.day.toString(), p.weightG?.let { String.format(java.util.Locale.US, "%.0f", it) } ?: "",
            p.cfcr?.let { String.format(java.util.Locale.US, "%.3f", it) } ?: "")) } } }
    // pans on a line counted all together, the sensor pans among them (v54: "inclusive or exclusive?" — said plainly)
    var totalPans by remember { mutableStateOf((farm.pansPerFeederLine + farm.sensorPansPerLine).toString()) }

    // v73: the farm's place, marked once from the phone's GPS; the weather is fetched for it from then on (no GPS needed)
    var lat by remember { mutableStateOf(farm.weatherLat) }
    var lon by remember { mutableStateOf(farm.weatherLon) }
    var gpsNote by remember { mutableStateOf<String?>(null) }
    val gpsCtx = androidx.compose.ui.platform.LocalContext.current
    val askGps = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) { gpsNote = "…"; FarmGps.once(gpsCtx) { loc -> if (loc != null) { lat = loc.first; lon = loc.second; gpsNote = null } else gpsNote = "no fix" } }
        else gpsNote = "no permission"
    }
    var waterRefillFactor by remember { mutableStateOf(farm.waterRefillFactor.toString()) }
    var minVentFactor by remember { mutableStateOf(farm.minVentFactor.toString()) }

    var tempBand by remember { mutableStateOf(config.tempBand.toString()) }
    var rhMin by remember { mutableStateOf(config.rhMin.toString()) }
    var rhMax by remember { mutableStateOf(config.rhMax.toString()) }
    var cvWarn by remember { mutableStateOf(config.cvWarn.toString()) }
    var cvCrit by remember { mutableStateOf(config.cvCrit.toString()) }

    // FeedType Add state
    var newFeedCode by remember { mutableStateOf("") }
    var newFeedName by remember { mutableStateOf("") }
    var newFeedBagKg by remember { mutableStateOf("60.0") }
    var newFeedPhase by remember { mutableStateOf("grower") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.9f)
                .padding(vertical = 24.dp)
                .imePadding()
                .testTag("farm_settings_dialog"),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Farm & Shed Configuration",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Normal)
                        )
                        Text(
                            text = farm.farmName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("House & Climate") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Feed types") }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedTab == 0) {
                        // House & Specs
                        Text("Shed Geometry & Hardware", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = farmName,
                                onValueChange = { farmName = it },
                                label = { Text("Farm / house name") },
                                modifier = Modifier.weight(1f)
                            )
                            TimePickerField(
                                label = "Daily lock-out time",
                                valueHHmm = cutoffTime,
                                onPick = { cutoffTime = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = timeZone,
                            onValueChange = { timeZone = it },
                            label = { Text("Time Zone (IANA)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().testTag("farm_location")) {
                            Column(Modifier.weight(1f)) {
                                Text("Farm location", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon) + (gpsNote?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = com.example.ui.theme.NumberFont), modifier = Modifier.testTag("farm_location_value"))
                            }
                            androidx.compose.material3.OutlinedButton(onClick = {
                                askGps.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION))
                            }, border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), modifier = Modifier.testTag("farm_gps")) {
                                Text("Mark from GPS", color = androidx.compose.ui.graphics.Color.White)
                            }
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lengthFt,
                                onValueChange = { lengthFt = it },
                                label = { Text("Length (ft)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = widthFt,
                                onValueChange = { widthFt = it },
                                label = { Text("Width (ft)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = heightFt,
                                onValueChange = { heightFt = it },
                                label = { Text("Height (ft)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = fanCount,
                                onValueChange = { fanCount = it },
                                label = { Text("Fan Count") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = fanCfm,
                                onValueChange = { fanCfm = it },
                                label = { Text("Fan Rated CFM") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = drinkTankL,
                                onValueChange = { drinkTankL = it },
                                label = { Text("Drink Tank (L)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = feedBagKg,
                                onValueChange = { feedBagKg = it },
                                label = { Text("Feed Bag (kg)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = densityCap,
                                onValueChange = { densityCap = it },
                                label = { Text("Density cap (kg/ft²)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("Placement Area & Cooling Pads", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(usableLengthFt, { usableLengthFt = it }, label = { Text("Placement length (ft)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(usableWidthFt, { usableWidthFt = it }, label = { Text("Placement width (ft)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(padAreaFt2, { padAreaFt2 = it }, label = { Text("Pad area (ft²)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(padCount, { padCount = it }, label = { Text("Number of pads") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        Text("Honeycomb pads", style = MaterialTheme.typography.labelLarge, color = Color.White)
                        ChoiceRow(listOf("side" to "Side by side", "c" to "C-type"), padLayout, { padLayout = it }, "pad_layout")

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        // the mix of the birds placed (v59): the ideal males and females among the birds caught for weighing
                        Text("Males : females placed", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.material3.OutlinedButton(onClick = { if (malesIn10 > 0) malesIn10-- }, shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("males_less")) { Text("−", color = Color.White) }
                            Text("$malesIn10 : ${10 - malesIn10}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.NumberFont),
                                color = Color.White, modifier = Modifier.weight(1f).testTag("males_ratio"), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            androidx.compose.material3.OutlinedButton(onClick = { if (malesIn10 < 10) malesIn10++ }, shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("males_more")) { Text("+", color = Color.White) }
                        }
                        Text("$malesIn10 males and ${10 - malesIn10} females in every 10 birds", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("Heaters & Fuel", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(heaterCount, { heaterCount = it }, label = { Text("Heaters") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(heaterKw, { heaterKw = it }, label = { Text("Heater kW each") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(dieselCanL, { dieselCanL = it }, label = { Text("Diesel can (L)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("Drinkers & Feeders", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(drinkerLines, { drinkerLines = it }, label = { Text("Drinker lines") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(nippleLineHoldL, { nippleLineHoldL = it }, label = { Text("Water 1 drinker line holds (L)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(feederLines, { feederLines = it }, label = { Text("Feeder lines") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(lineFillBags, { lineFillBags = it }, label = { Text("Bags to fill 1 line, pans open") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        // optional: the tube alone (it stays full between feedings, so a feeding only fills the open pans)
                        OutlinedTextField(lineFillBagsShut, { lineFillBagsShut = it }, label = { Text("Bags to fill 1 line, pans shut (optional)") },
                            supportingText = { Text("The tube alone: filling a line takes it as well as the open pans. Empty: not counted. About " +
                                com.example.flock.ui.Fmt.n(0.72 * ((totalPans.toIntOrNull() ?: (farm.pansPerFeederLine + farm.sensorPansPerLine)) *
                                    (panSpacingFt.replace(",", ".").toDoubleOrNull() ?: farm.panSpacingFt)) * 0.3048 / (if (farm.feedBagKg > 0) farm.feedBagKg else 50.0), 2) +
                                " bags for a line this long") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                        val feedPansNow = ((totalPans.toIntOrNull() ?: 0) - (sensorPans.toIntOrNull() ?: 0))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(totalPans, { totalPans = it.filter { c -> c.isDigit() } }, label = { Text("Pans on 1 line, all") },
                                supportingText = { Text("sensor pans included") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag("total_pans"))
                            OutlinedTextField(sensorPans, { sensorPans = it.filter { c -> c.isDigit() } }, label = { Text("Sensor pans of them") },
                                supportingText = { Text(if (feedPansNow > 0) "$feedPansNow feed pans" else "more than all?") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f).testTag("sensor_pans"))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(panSpacingFt, { panSpacingFt = it }, label = { Text("Pan spacing (ft)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(feederMoveMin, { feederMoveMin = it }, label = { Text("Feeder move (min)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(feederLineGapFt, { feederLineGapFt = it }, label = { Text("Feeder line gap (ft, 0 = auto)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(nipplesPerLine, { nipplesPerLine = it }, label = { Text("Nipples/drinker line") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(panLipCm, { panLipCm = it }, label = { Text("Pan lip height (cm)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Text("First week", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(manualFeeders, { manualFeeders = it }, label = { Text("Manual feeders (trays)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(manualDrinkers, { manualDrinkers = it }, label = { Text("Manual drinkers") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        // v86: trims and goals
                        Text("Trims and goals", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(feedTrim, { feedTrim = it }, label = { Text("Feed trim (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("feed_trim"))
                            OutlinedTextField(growthTrim, { growthTrim = it }, label = { Text("Growth trim (%)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("growth_trim"))
                        }
                        goalRows.forEachIndexed { i, (gd, gw, gc) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(gd, { goalRows[i] = Triple(it, gw, gc) }, label = { Text("Day") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.7f))
                                OutlinedTextField(gw, { goalRows[i] = Triple(gd, it, gc) }, label = { Text("Weight g") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                                OutlinedTextField(gc, { goalRows[i] = Triple(gd, gw, it) }, label = { Text("cFCR") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                                Text("✕", color = Color.White, modifier = Modifier.clickable { goalRows.removeAt(i) }.padding(6.dp))
                            }
                        }
                        androidx.compose.material3.OutlinedButton(onClick = { goalRows.add(Triple("", "", "")) }, shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("goal_add")) { Text("+ Goal", color = Color.White) }

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("Godown (feed store)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        OutlinedTextField(godownBags, { godownBags = it }, label = { Text("Bags the godown holds") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("Calibration (tune to your farm)", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(waterRefillFactor, { waterRefillFactor = it }, label = { Text("Water refill ×") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                            OutlinedTextField(minVentFactor, { minVentFactor = it }, label = { Text("Min-vent ×") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        }
                        Text(
                            "e.g. water refill × 1.5 if you actually refill ~50% more than projected; min-vent × to scale the airflow curve.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        Text("Target Comfort Bands", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal))

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = tempBand,
                                onValueChange = { tempBand = it },
                                label = { Text("Temp Band (±°C)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rhMin,
                                onValueChange = { rhMin = it },
                                label = { Text("RH Min %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = rhMax,
                                onValueChange = { rhMax = it },
                                label = { Text("RH Max %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = cvWarn,
                                onValueChange = { cvWarn = it },
                                label = { Text("CV Warn %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = cvCrit,
                                onValueChange = { cvCrit = it },
                                label = { Text("CV Crit %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        // User-Defined Feed Types (_FeedTypes)
                        Text(
                            text = "Feed types",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal)
                        )
                        Text(
                            text = "Define feed types available on your farm for delivery logging and stock tracking.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        for (ft in feedTypes) {
                            Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "${ft.code} — ${ft.name}",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal)
                                        )
                                        Text(
                                            text = "${ft.bagKg} kg/bag · Phase: ${ft.phase}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteFeedType(ft.code) },
                                        enabled = feedTypes.size > 1
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete feed type", tint = Color.Gray)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Add Feed Type Form
                        Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Add Custom Feed Type", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal))

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newFeedCode,
                                        onValueChange = { newFeedCode = it.uppercase() },
                                        label = { Text("Code (e.g. B4)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = newFeedName,
                                        onValueChange = { newFeedName = it },
                                        label = { Text("Name (e.g. Withdrawal)") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newFeedBagKg,
                                        onValueChange = { newFeedBagKg = it },
                                        label = { Text("Bag Weight (kg)") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = newFeedPhase,
                                        onValueChange = { newFeedPhase = it },
                                        label = { Text("Phase") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Button(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                                    onClick = {
                                        if (newFeedCode.isNotBlank() && newFeedName.isNotBlank()) {
                                            val newFt = FeedTypeEntity(
                                                spreadsheetId = farm.spreadsheetId,
                                                code = newFeedCode,
                                                name = newFeedName,
                                                bagKg = newFeedBagKg.toDoubleOrNull() ?: 50.0,
                                                phase = newFeedPhase,
                                                sortOrder = feedTypes.size + 1
                                            )
                                            onSaveFeedType(newFt)
                                            newFeedCode = ""
                                            newFeedName = ""
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color.White,
                                        disabledContainerColor = Color.Transparent, disabledContentColor = Color.White.copy(alpha = 0.4f)),
                                    enabled = newFeedCode.isNotBlank() && newFeedName.isNotBlank()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Feed Type")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Bottom actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Button(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                        onClick = {
                            val updatedFarm = farm.copy(
                                farmName = farmName.ifBlank { farm.farmName },
                                houseName = farmName.ifBlank { farm.houseName },
                                timeZone = timeZone,
                                cutoffTime = cutoffTime,
                                lengthFt = lengthFt.toDoubleOrNull() ?: farm.lengthFt,
                                widthFt = widthFt.toDoubleOrNull() ?: farm.widthFt,
                                heightFt = heightFt.toDoubleOrNull() ?: farm.heightFt,
                                fanCount = fanCount.toIntOrNull() ?: farm.fanCount,
                                fanRatedCfm = fanCfm.toDoubleOrNull() ?: farm.fanRatedCfm,
                                drinkTankL = drinkTankL.toDoubleOrNull() ?: farm.drinkTankL,
                                feedBagKg = feedBagKg.toDoubleOrNull() ?: farm.feedBagKg,
                                densityCapDefault = densityCap.toDoubleOrNull()?.let { it / 0.092903 } ?: farm.densityCapDefault,
                                usableLengthFt = usableLengthFt.toDoubleOrNull() ?: farm.usableLengthFt,
                                usableWidthFt = usableWidthFt.toDoubleOrNull() ?: farm.usableWidthFt,
                                padAreaFt2 = padAreaFt2.toDoubleOrNull() ?: farm.padAreaFt2,
                                padCount = padCount.toIntOrNull() ?: farm.padCount,
                                heaterCount = heaterCount.toIntOrNull() ?: farm.heaterCount,
                                heaterKw = heaterKw.toDoubleOrNull() ?: farm.heaterKw,
                                drinkerLines = drinkerLines.toIntOrNull() ?: farm.drinkerLines,
                                nippleLineHoldL = nippleLineHoldL.toDoubleOrNull() ?: farm.nippleLineHoldL,
                                feederLines = feederLines.toIntOrNull() ?: farm.feederLines,
                                lineFillBags = lineFillBags.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 } ?: farm.lineFillBags,
                                feederLineBags = lineFillBags.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 }?.let { kotlin.math.round(it).toInt().coerceAtLeast(1) } ?: farm.feederLineBags,
                                lineFillBagsShut = lineFillBagsShut.replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                                sensorPansPerLine = sensorPans.toIntOrNull()?.coerceAtLeast(0) ?: farm.sensorPansPerLine,
                                panSpacingFt = panSpacingFt.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 } ?: farm.panSpacingFt,
                                feederLineGapFt = feederLineGapFt.replace(",", ".").toDoubleOrNull()?.coerceAtLeast(0.0) ?: farm.feederLineGapFt,
                                feederMoveMin = feederMoveMin.toDoubleOrNull() ?: farm.feederMoveMin,
                                pansPerFeederLine = totalPans.toIntOrNull()?.let { t -> (t - (sensorPans.toIntOrNull() ?: farm.sensorPansPerLine)).coerceAtLeast(1) } ?: farm.pansPerFeederLine,
                                dieselCanL = dieselCanL.toDoubleOrNull() ?: farm.dieselCanL,
                                waterRefillFactor = waterRefillFactor.toDoubleOrNull() ?: farm.waterRefillFactor,
                                minVentFactor = minVentFactor.toDoubleOrNull() ?: farm.minVentFactor,
                                godownBags = godownBags.toDoubleOrNull() ?: farm.godownBags,
                                manualFeeders = manualFeeders.toIntOrNull() ?: farm.manualFeeders,
                                manualDrinkers = manualDrinkers.toIntOrNull() ?: farm.manualDrinkers,
                                nipplesPerLine = nipplesPerLine.toIntOrNull() ?: farm.nipplesPerLine,
                                panLipCm = panLipCm.toDoubleOrNull() ?: farm.panLipCm,
                                padLayout = padLayout,
                                malesIn10 = malesIn10,
                                weatherLat = lat, weatherLon = lon,
                                feedTrimPct = feedTrim.replace(",", ".").toDoubleOrNull()?.coerceIn(-30.0, 30.0) ?: farm.feedTrimPct,
                                growthTrimPct = growthTrim.replace(",", ".").toDoubleOrNull()?.coerceIn(-30.0, 30.0) ?: farm.growthTrimPct,
                                goals = com.example.flock.domain.Goals.encode(goalRows.mapNotNull { (gd, gw, gc) ->
                                    gd.toIntOrNull()?.let { d -> com.example.flock.domain.Goals.Point(d, gw.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 },
                                        gc.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 }) }
                                }.filter { it.weightG != null || it.cfcr != null })
                            )
                            val updatedConfig = config.copy(
                                tempBand = tempBand.toDoubleOrNull() ?: config.tempBand,
                                rhMin = rhMin.toDoubleOrNull() ?: config.rhMin,
                                rhMax = rhMax.toDoubleOrNull() ?: config.rhMax,
                                cvWarn = cvWarn.toDoubleOrNull() ?: config.cvWarn,
                                cvCrit = cvCrit.toDoubleOrNull() ?: config.cvCrit
                            )
                            onSaveFarmSettings(updatedFarm, updatedConfig)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        modifier = Modifier.testTag("farm_settings_save")
                    ) {
                        Text("Save settings", color = Color.Black)
                    }
                }
            }
        }
    }
}

/** A row of choices, the chosen one white. */
@Composable
private fun ChoiceRow(items: List<Pair<String, String>>, current: String, onPick: (String) -> Unit, tag: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (k, label) ->
            val on = k == current
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (on) Color.Black else Color.White, maxLines = 1,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.weight(1f).background(if (on) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                    .border(1.dp, Color.White.copy(alpha = if (on) 1f else 0.45f), RoundedCornerShape(10.dp))
                    .clickable { onPick(k) }.padding(vertical = 8.dp).testTag("${tag}_$k"))
        }
    }
}


/** The phone's position once (v73): GPS when on, else the network's; null when there is no fix. Nothing is kept running. */
object FarmGps {
    @android.annotation.SuppressLint("MissingPermission")
    fun once(ctx: android.content.Context, done: (Pair<Double, Double>?) -> Unit) {
        val lm = ctx.getSystemService(android.content.Context.LOCATION_SERVICE) as? android.location.LocationManager ?: return done(null)
        val provider = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        fun last() = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER)
            .mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }?.let { it.latitude to it.longitude }
        if (provider == null) { done(last()); return }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                lm.getCurrentLocation(provider, null, ctx.mainExecutor) { loc -> done(loc?.let { it.latitude to it.longitude } ?: last()) }
            } else {
                @Suppress("DEPRECATION")
                lm.requestSingleUpdate(provider, { loc -> done(loc.latitude to loc.longitude) }, android.os.Looper.getMainLooper())
            }
        } catch (e: Exception) { done(last()) }
    }
}
