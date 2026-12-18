package com.example.flock.ui

import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import com.example.flock.ui.components.FlockPullIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.flock.data.locationsShown
import com.example.flock.data.savedGroups
import com.example.flock.data.sampleList
import com.example.flock.ui.components.TopFlockBar
import com.example.flock.ui.components.WeatherForecastDialog
import com.example.flock.ui.screens.EntriesScreen
import com.example.flock.ui.screens.OutputScreen
import com.example.flock.ui.screens.StockScreen
import com.example.flock.ui.screens.TasksScreen
import com.example.ui.theme.BrandEmerald
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** v132: entry events whose change of an earlier value marks the day as edited again */
private val EDIT_KINDS = setOf("deaths", "culls", "feed_used", "weighing", "feed_received")

enum class FlockNavTab(val label: String, val icon: ImageVector) {
    ENTRY("ENTRY", Icons.Default.EditNote),
    OUTPUT("OUTPUT", Icons.Default.Dashboard),
    STOCK("STOCK", Icons.Default.Inventory2),
    TASKS("TASKS", Icons.Default.CheckCircle)
}

/**
 * The single-flock dashboard: ENTRY / OUTPUT / STOCK / TASKS. Reached by opening a flock from the
 * Flocks screen. The top bar's farm/flock taps navigate back up the stack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainFlockScreen(
    viewModel: FlockViewModel,
    onNavFarms: () -> Unit,
    onNavFlocks: () -> Unit,
    modifier: Modifier = Modifier
) {
    var currentTab by remember { mutableStateOf(FlockNavTab.OUTPUT) }
    // a closed batch (v59): its pictures and reports only — nothing can be entered, so no Entry and no Tasks page
    // … and so does a farm shared to look only (a viewer): the sheet would refuse the entries anyway
    val viewer = viewModel.farms.collectAsState().value.firstOrNull { it.spreadsheetId == viewModel.selectedSpreadsheetId.collectAsState().value }?.role.equals("Viewer", ignoreCase = true)
    val closedBatch = viewModel.activeFlock.collectAsState().value?.status == "closed" || viewer
    // next-ui: no Entry tab — the Entry button floats over the page and opens the form
    val tabsShown = if (closedBatch) listOf(FlockNavTab.OUTPUT, FlockNavTab.STOCK) else listOf(FlockNavTab.OUTPUT, FlockNavTab.STOCK, FlockNavTab.TASKS)
    if (currentTab !in tabsShown && !(currentTab == FlockNavTab.ENTRY && !closedBatch)) currentTab = FlockNavTab.OUTPUT
    androidx.activity.compose.BackHandler(enabled = currentTab == FlockNavTab.ENTRY) { currentTab = FlockNavTab.OUTPUT }
    // whether the weather acts on the house and birds (one view for everything since v47)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var weatherOn by remember { mutableStateOf(com.example.flock.network.ViewPrefs.weatherOn(ctx)) }
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val loadedAt by viewModel.loadedAt.collectAsState()
    // while a flock is open the sheet is loaded again every few minutes (another phone's entries come in by themselves)
    // — only while the app is on screen (it never loads, or says it could not, from behind another app)
    val life = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.LaunchedEffect(life) {
        life.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) { kotlinx.coroutines.delay(3 * 60_000L); viewModel.refreshIfStale(3 * 60_000L) }
        }
    }

    val activeFlock by viewModel.activeFlock.collectAsState()
    val flockEvents by viewModel.flockEvents.collectAsState()
    val daySensors by viewModel.daySensors.collectAsState()
    val pastSensors by viewModel.pastSensors.collectAsState()
    val dayClimate by viewModel.dayClimate.collectAsState()
    val crowdCap by viewModel.crowdCap.collectAsState()
    val feedPast by viewModel.feedPast.collectAsState()
    val latestSensor by viewModel.latestSensor.collectAsState()
    // v69: once a farm has controller readings, the farm watch (alarms) runs, also with the app closed
    val hasSensor = latestSensor != null
    androidx.compose.runtime.LaunchedEffect(hasSensor) { if (hasSensor) com.example.flock.notify.FarmWatch.start(ctx) }
    val farm by viewModel.farm.collectAsState()
    val feedTypes by viewModel.feedTypes.collectAsState()

    val selectedDay by viewModel.selectedDay.collectAsState()
    val currentDayEntry by viewModel.currentDayEntry.collectAsState()
    val dailyRows by viewModel.dailyRows.collectAsState()
    val feedStockSummary by viewModel.feedStockSummary.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val lockStatus by viewModel.lockStatus.collectAsState()
    val weather by viewModel.weather.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val showForecast by viewModel.showForecast.collectAsState()
    val forecast by viewModel.forecast.collectAsState()
    val hourly by viewModel.hourly.collectAsState()
    // v98: the house through the day shown: the controller's readings of it and of the 3 days before, the outside to come
    val houseDay = remember(daySensors, pastSensors, hourly, activeFlock, farm.timeZone, selectedDay) {
        val date = try { java.time.LocalDate.parse(activeFlock?.startDate ?: "").plusDays(selectedDay.toLong()) } catch (e: Exception) { null }
        val zone = try { java.time.ZoneId.of(farm.timeZone) } catch (e: Exception) { java.time.ZoneId.systemDefault() }
        date?.let { dt -> com.example.flock.domain.HouseDay.of(com.example.flock.ui.screens.readingsOfBatch(pastSensors + daySensors, activeFlock?.flockId).first.mapNotNull { r ->
            r.avgTemp?.takeIf { r.isReading }?.let { t -> com.example.flock.domain.HouseDay.Reading(r.epoch, t, r.humidity, r.gpsTemp, r.targetTemp) } },
            dt, zone, hourly.filter { it.date == dt.toString() }.associate { it.hour to it.tempC }) }
    }
    val spreadsheetId by viewModel.selectedSpreadsheetId.collectAsState()
    // Location bird counts from the most recent earlier weighing (carried forward as defaults).
    // Points noted on recent days, most used first, offered as one-tap chips (no retyping, no near-duplicates).
    val recentNotes = remember(dailyRows, selectedDay) {
        dailyRows.filter { it.dayNumber in (selectedDay - 14) until selectedDay }
            .flatMap { com.example.flock.ui.screens.parseNoteItems(it.notes) }
            .groupBy { com.example.flock.ui.screens.noteKey(it) }
            .entries.sortedByDescending { it.value.size }
            .map { it.value.last() }
    }
    val previousCounts = remember(dailyRows, selectedDay) {
        // every location of the last weighing (so today's entry opens with the same number of locations)
        dailyRows.filter { it.dayNumber < selectedDay && it.sampleList().any { s -> s.second != null } }
            .maxByOrNull { it.dayNumber }
            ?.let { r -> r.sampleList().map { it.second }.take(maxOf(r.locationsShown(), 1)) } ?: List(5) { null }
    }

    val (dayDateStr, yesterdayDateStr) = remember(activeFlock, selectedDay, farm.timeZone) {
        try {
            val start = activeFlock?.startDate?.let { LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE) }
                ?: LocalDate.now()
            val targetDate = start.plusDays(selectedDay.toLong())
            val dtf = DateTimeFormatter.ofPattern("EEE dd MMM", Locale.US)
            Pair(targetDate.format(dtf), targetDate.minusDays(1).format(dtf))
        } catch (e: Exception) {
            Pair("Day $selectedDay", "Day ${if (selectedDay > 0) selectedDay - 1 else 0}")
        }
    }

    val currentFlockDay = remember(activeFlock, farm.timeZone) {
        try {
            if (activeFlock == null) 0
            else {
                val zone = ZoneId.of(farm.timeZone)
                val start = LocalDate.parse(activeFlock!!.startDate, DateTimeFormatter.ISO_LOCAL_DATE)
                java.time.temporal.ChronoUnit.DAYS.between(start, LocalDate.now(zone)).toInt().coerceAtLeast(0)
            }
        } catch (e: Exception) { 0 }
    }

    // no fixed last day: the planned harvest age, or tomorrow once the flock has run past it (up to the oldest a broiler is kept)
    // v56: no harvest age ahead — up to tomorrow, and the days entered (the flock runs on day by day)
    val lastDay = (if (activeFlock?.status == "closed") com.example.flock.data.FlockCalc.lastEnteredDay(dailyRows)   // v66: a closed batch ends there
        // v81: the days ahead up to the planned harvest age (the projections run on to it), or tomorrow once past it
        else maxOf(activeFlock?.harvestAge ?: 42, currentFlockDay + 1, dailyRows.filter { it.savedGroups().isNotEmpty() }.maxOfOrNull { it.dayNumber } ?: 0))
        .coerceIn(1, com.example.flock.engine.PhysiologicalEngine.MAX_FLOCK_DAY)
    // v66: a closed batch has no "today": its last day stands in for it, shown as a day gone by
    val closedFlock = activeFlock?.status == "closed"
    val todayDay = if (closedFlock) lastDay else currentFlockDay
    val isTodayShown = selectedDay == currentFlockDay && !closedFlock

    Scaffold(
        modifier = modifier.fillMaxSize().testTag("main_flock_screen"),
        topBar = {
            TopFlockBar(
                farmName = farm.farmName,
                flock = activeFlock,
                selectedDay = selectedDay,
                currentFlockDay = todayDay,
                dayDate = dayDateStr,
                lockStatus = lockStatus,
                weather = weather,
                syncStatus = syncStatus,
                onPrevDay = { if (selectedDay > 0) viewModel.selectDay(selectedDay - 1) },
                onNextDay = {
                    if (selectedDay < lastDay) viewModel.selectDay(selectedDay + 1)
                },
                onSelectDay = { viewModel.selectDay(it) },
                onFarmClick = onNavFarms,
                onFlockClick = onNavFlocks,
                onWeatherClick = { viewModel.openWeatherForecast() },
                lastDay = lastDay,
                sensor = latestSensor,
                showDaySlider = false
            )
        },
        floatingActionButton = {
            if (currentTab == FlockNavTab.OUTPUT && !closedBatch) {
                val done = currentDayEntry?.savedGroups() ?: emptySet()
                // v132: changed again after it was first saved: an entry event of the day that replaced a value
                val edited = flockEvents.any { e -> e.day == selectedDay && e.kind in EDIT_KINDS &&
                    try { val o = org.json.JSONObject(e.oldValues); o.keys().asSequence().any { o.optString(it).isNotBlank() } } catch (x: Exception) { false } }
                val state = when {
                    !("M" in done && "F" in done) -> com.example.flock.ui.components.EntryState.PENDING
                    edited -> com.example.flock.ui.components.EntryState.EDITED
                    else -> com.example.flock.ui.components.EntryState.DONE
                }
                com.example.flock.ui.components.EntryFab(state) { currentTab = FlockNavTab.ENTRY }
            }
        },
        bottomBar = {
            androidx.compose.foundation.layout.Column {
            // v132: the days as numbered dots, along the bottom
            if (currentTab != FlockNavTab.ENTRY) com.example.flock.ui.components.DayDots(lastDay, selectedDay, todayDay,
                dailyRows.filter { it.savedGroups().isNotEmpty() }.map { it.dayNumber }.toSet(), { viewModel.selectDay(it) })
            NavigationBar(
                containerColor = androidx.compose.ui.graphics.Color.Black,
                tonalElevation = 0.dp,
                modifier = Modifier.testTag("bottom_nav_bar").drawBehind { drawLine(com.example.ui.theme.GlassLine, androidx.compose.ui.geometry.Offset(0f, 0f), androidx.compose.ui.geometry.Offset(size.width, 0f), 1.dp.toPx()) }
            ) {
                tabsShown.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            // the chosen tab is marked with a small white bar (a mark, not a kind of value)
                            androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                Icon(tab.icon, contentDescription = tab.label)
                                Box(Modifier.padding(top = 2.dp).size(width = 18.dp, height = 3.dp)
                                    .background(if (selected) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.RoundedCornerShape(2.dp)))
                            }
                        },
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Normal else FontWeight.Normal
                                )
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = androidx.compose.ui.graphics.Color(0xFFF2F2F0),
                            selectedTextColor = androidx.compose.ui.graphics.Color(0xFFF2F2F0),
                            indicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                            unselectedIconColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f),
                            unselectedTextColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.testTag("tab_${tab.name.lowercase()}")
                    )
                }
            }
            }
        }
    ) { innerPadding ->
        val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(innerPadding)) {
        // loading from the sheet: a bar and a line of text, so a load is never silent
        com.example.flock.ui.components.LoadingStrip(isRefreshing, syncStatus, loadedAt, farm.timeZone)
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refreshCurrentFarm() },
            state = pullState,
            indicator = { FlockPullIndicator(pullState, isRefreshing) },
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (currentTab) {
                FlockNavTab.ENTRY -> androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
                    com.example.flock.ui.components.EntryTopRow { currentTab = FlockNavTab.OUTPUT }
                    EntriesScreen(
                    entry = currentDayEntry,
                    dayNumber = selectedDay,
                    dayDate = dayDateStr,
                    yesterdayDate = yesterdayDateStr,
                    feedTypes = feedTypes,
                    lockStatus = lockStatus,
                    draftKey = EntryDrafts.key(spreadsheetId, activeFlock?.flockId ?: "", selectedDay),
                    previousCounts = previousCounts,
                    loadedYesterday = dailyRows.firstOrNull { it.dayNumber == selectedDay - 1 }?.let { com.example.flock.data.parseFeedings(it.feedings) }
                        ?.takeIf { it.isNotEmpty() }?.let { f -> f.size to f.sumOf { it.second } },
                    recentNotes = recentNotes,
                    onSave = { inputs -> viewModel.saveDayEntry(inputs) },
                    onClearDay = { viewModel.clearDay() },
                    onSaveLaps = { laps, done -> viewModel.saveLiftLaps(laps, done) },
                    readOnly = closedBatch,
                    farm = farm,
                    isToday = isTodayShown,
                    weighings = com.example.flock.graph.FlockEvents.weighings(flockEvents, selectedDay),
                    lastFeedType = dailyRows.filter { it.dayNumber < selectedDay && it.feedBagsUsed > 0 }.maxByOrNull { it.dayNumber }
                        ?.let { r -> com.example.flock.data.FlockCalc.usedSplit(r).maxByOrNull { it.value }?.key }
                )
                }
                FlockNavTab.OUTPUT -> OutputScreen(
                    flock = activeFlock,
                    farm = farm,
                    entry = currentDayEntry,
                    dailyRows = dailyRows,
                    feedStockSummary = feedStockSummary,
                    feedTypes = feedTypes,
                    weather = weather,
                    hourly = hourly,
                    isToday = isTodayShown,
                    onCloseBatch = activeFlock?.takeIf { !closedBatch }?.let { f -> { viewModel.closeFlock(f.flockId) } },
                    onFarmChange = if (closedBatch) null else { f -> viewModel.updateFarm(f) },
                    onLogFeeding = { bags, at -> if (!closedBatch) viewModel.logFeeding(bags, at) },
                    onFeedCheck = if (closedBatch) null else { l, e, b -> viewModel.setFeedCheck(l, e, b) },
                    onLaterFeeding = if (closedBatch) null else { o, n, b -> viewModel.setLaterFeeding(o, n, b) },
                    onFeedEmpty = if (closedBatch) null else { day, t, e -> viewModel.setFeedEmpty(day, t, e) },
                    onUndoFeeding = { if (!closedBatch) viewModel.undoLastFeeding() },
                    onBarricades = if (closedBatch) null else { s, e, ss, se -> viewModel.setBarricades(s, e, ss, se) },
                    flockEvents = flockEvents,
                    sensors = daySensors,
                    houseDay = houseDay,
                    feedPast = feedPast,
                    dayClimate = dayClimate,
                    crowdCap = crowdCap,
                    syncStatus = syncStatus,
                    loadedAt = loadedAt,
                    latestSensor = latestSensor,
                    weatherOn = weatherOn,
                    onWeatherOn = { weatherOn = it; com.example.flock.network.ViewPrefs.setWeatherOn(ctx, it) },
                    onSelectDay = { viewModel.selectDay(it) }
                )
                FlockNavTab.STOCK -> StockScreen(
                    flock = activeFlock,
                    farm = farm,
                    entry = currentDayEntry,
                    dailyRows = dailyRows,
                    feedTypes = feedTypes
                )
                FlockNavTab.TASKS -> TasksScreen(
                    allTasks = tasks,
                    dayNumber = selectedDay,
                    harvestAge = com.example.flock.engine.PhysiologicalEngine.MAX_FLOCK_DAY,
                    onSaveTask = { id, block, label, time, s, e, rec, n, alert, kind ->
                        viewModel.saveTask(id, block, label, time, s, e, rec, n, alert, kind)
                    },
                    onDeleteTask = { taskId -> viewModel.deleteTask(taskId) },
                    onToggleComplete = { id, day, done -> viewModel.toggleTaskComplete(id, day, done) },
                    onToggleAlert = { id, en -> viewModel.toggleTaskAlert(id, en) },
                    onCopyToRange = { id, f, t -> viewModel.copyTaskToRange(id, f, t) },
                    // the day clock sits under the tasks
                    footer = {
                        com.example.flock.ui.screens.DayClockSection(activeFlock, farm, currentDayEntry, dailyRows, feedTypes, weather, hourly,
                            isTodayShown, weatherOn, houseDay, feedPast ?: emptyList())
                    }
                )
            }
        }
        }
    }

    if (showForecast) {
        WeatherForecastDialog(forecast = forecast, onDismiss = { viewModel.closeWeatherForecast() })
    }
    // values two phones changed differently: the farm keeps one (v55); "Later" hides these until another clash comes
    val clashes by viewModel.clashes.collectAsState()
    var later by remember { mutableStateOf(emptySet<String>()) }
    val waiting = clashes.filter { "${it.day}|${it.column}|${it.theirs}" !in later }
    if (waiting.isNotEmpty()) com.example.flock.ui.components.ClashDialog(waiting, { c, mine -> viewModel.resolveClash(c, mine) },
        { later = later + waiting.map { "${it.day}|${it.column}|${it.theirs}" } })
}
