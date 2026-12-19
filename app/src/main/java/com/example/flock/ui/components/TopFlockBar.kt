package com.example.flock.ui.components

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flock.data.FlockEntity
import com.example.flock.network.WeatherResult
import com.example.flock.ui.LockStatus
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.StatusCrit
import com.example.ui.theme.StatusCritWash
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnWash

@Composable
fun TopFlockBar(
    farmName: String,
    flock: FlockEntity?,
    selectedDay: Int,
    currentFlockDay: Int,
    dayDate: String,
    lockStatus: LockStatus,
    weather: WeatherResult?,
    syncStatus: String,
    onPrevDay: () -> Unit,
    onNextDay: () -> Unit,
    onSelectDay: (Int) -> Unit,
    onFarmClick: () -> Unit,
    onFlockClick: () -> Unit,
    onWeatherClick: () -> Unit = {},
    /** the last day the day bar reaches: the planned harvest age, or further once the flock has run past it */
    lastDay: Int? = null,
    /** the newest row of the farm's Sensors tab (v68): the marker beside the weather says how old it is */
    sensor: com.example.flock.data.SensorReadingEntity? = null
) {
    // the bar runs over every day that can be opened; a batch with no harvest day set (0) has none past it (v136: it was read as day 1)
    val reach = lastDay ?: flock?.harvestAge?.takeIf { it > 0 } ?: 42
    val plannedHarvest = flock?.harvestAge?.takeIf { it > 0 } ?: reach
    val harvestAge = if (flock?.status == "closed") reach else maxOf(reach, plannedHarvest)
    // no outline round the bar (v58): a square frame is cut by a phone's round corners; the chips inside keep theirs
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("top_flock_bar"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Farm / Flock Selector + Weather + Sync + Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Flock & Farm Chip
                Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onFlockClick() }
                        .testTag("flock_selector_chip"),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (flock?.status == "active") StatusGood else Color.Gray)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = flock?.name ?: "No Batch Selected",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Normal),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$farmName · ${flock?.breed ?: "—"}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Switch batch or farm",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // The air chip (v69): outside at the farm on top (weather service), and — once the farm has a controller — the
                // house under it (the controller's last reading), with a dot (green: readings coming, red: none for
                // 6 minutes) and how long ago it came. Tap: the forecast.
                Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onWeatherClick() }
                        .testTag("weather_chip"),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    val num = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, fontFamily = com.example.ui.theme.NumberFont)
                    val small = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                    Column(Modifier.padding(horizontal = 8.dp, vertical = if (sensor != null) 4.dp else 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // the sky now as an emoji (sun, cloud, rain, storm, moon at night)
                            Text(weather?.emoji ?: "🌡️", style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.width(18.dp).semantics { contentDescription = "Weather " + com.example.flock.network.WeatherEmoji.words(weather?.code) })
                            Spacer(modifier = Modifier.width(4.dp))
                            // Outside temperature and humidity side by side (humidity changes how hot birds feel).
                            Text(weather?.let { String.format("%.1f°C · %.0f%%", it.tempC, it.rhPercent) } ?: "—", style = num, maxLines = 1)
                        }
                        if (sensor != null) {
                            var nowS by remember { mutableLongStateOf(System.currentTimeMillis() / 1000) }
                            LaunchedEffect(sensor.epoch) { while (true) { nowS = System.currentTimeMillis() / 1000; kotlinx.coroutines.delay(30_000) } }
                            val ago = (nowS - sensor.epoch).coerceAtLeast(0)
                            val on = sensor.isReading && ago <= com.example.flock.ui.screens.CONTROLLER_STALE_S
                            val span = when { ago < 90 * 60 -> "${ago / 60}m"; ago < 48 * 3600 -> "${ago / 3600}h"; else -> "${ago / 86400}d" }
                            val bad = com.example.flock.ui.screens.TrendBad
                            Row(Modifier.testTag("sensor_mark").semantics { contentDescription = (if (on) "Controller connected" else "Controller not connected") + ", last reading $span ago" },
                                verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(18.dp), contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (on) StatusGood else bad))
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Text((sensor.avgTemp?.let { String.format("%.1f°C", it) } ?: "—") + " · " + (sensor.humidity?.let { String.format("%.0f%%", it) } ?: "—"),
                                    style = num, color = if (on) MaterialTheme.colorScheme.onSurface else bad, maxLines = 1)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(span, style = small, color = if (on) MaterialTheme.colorScheme.onSurfaceVariant else bad, maxLines = 1)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Sync status chip
                Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onFarmClick() }
                        .testTag("sync_status_chip"),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = when (syncStatus) {
                            "syncing" -> Icons.Default.Refresh
                            "offline" -> Icons.Default.CloudOff
                            else -> Icons.Default.CloudDone
                        }
                        val tint = when (syncStatus) {
                            "syncing" -> StatusWarn
                            "offline" -> Color.Gray
                            else -> StatusGood
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = syncStatus,
                            modifier = Modifier.size(16.dp),
                            tint = tint
                        )
                    }
                }
            }

            // Row 2: Day Stepper (cannot exceed current real flock day) + Date + Cutoff / Lock Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Day chip + "Today" jump (no arrows — use the slider to scrub)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("day_stepper")
                ) {
                    Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                        color = androidx.compose.ui.graphics.Color.Black,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        // the dot carries the colour of the period the day is in (the same colours as the slider)
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            val period = dayPeriods(harvestAge, plannedHarvest).firstOrNull { selectedDay in it.from..it.to }
                            if (period != null) {
                                Box(Modifier.size(8.dp).clip(CircleShape).background(period.color))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = "Day $selectedDay",
                                color = androidx.compose.ui.graphics.Color(0xFFF2F2F0),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal)
                            )
                        }
                    }
                    if (selectedDay != currentFlockDay) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), 
                            color = androidx.compose.ui.graphics.Color.Black,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onSelectDay(currentFlockDay) }.testTag("today_button")
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Today, contentDescription = "Go to today", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Today", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.primary))
                            }
                        }
                    }
                }

                // Date Label
                Text(
                    text = dayDate,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Normal
                    )
                )

                // what the day is: nothing locks with the clock any more (v47) — a past day can be changed, a day to come cannot be entered yet
                val chipColor = if (lockStatus.isFuture) StatusWarnWash else MaterialTheme.colorScheme.surfaceVariant
                val textColor = if (lockStatus.isFuture) StatusWarn else MaterialTheme.colorScheme.onSurfaceVariant
                val labelText = when {
                    lockStatus.isFuture -> "Day to come"
                    lockStatus.isPastDay -> "Past day"
                    else -> "Today"
                }

                Surface(
                    color = chipColor,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = labelText,
                        color = textColor,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Row 3: clean day scrubber — glide across the whole cycle (future days show projections)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onPrevDay, enabled = selectedDay > 0, modifier = Modifier.size(36.dp).testTag("prev_day")) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Previous day")
                }
                // the slider and the flock's periods in one: the track is coloured by period
                DaySlider(selectedDay, harvestAge, plannedHarvest, currentFlockDay, onSelectDay, Modifier.weight(1f), reach = reach)
                IconButton(onClick = onNextDay, enabled = selectedDay < reach, modifier = Modifier.size(36.dp).testTag("next_day")) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Next day")
                }
            }
        }
    }
}


/** One stretch of the flock's life on the day slider. */
data class DayPeriod(val name: String, val from: Int, val to: Int, val color: Color)

/** Brooding (the floor opens day by day, heat on) to day 10, growing to day 27, finishing to the planned harvest, and any days run past it. */
fun dayPeriods(lastDay: Int, plannedHarvest: Int): List<DayPeriod> = buildList {
    val end = lastDay.coerceAtLeast(1)
    val harvest = plannedHarvest.coerceIn(1, end)
    add(DayPeriod("Brooding", 0, minOf(10, harvest), Color(0xFFCFE0ED)))   // v136: one soft blue, a little deeper each period
    if (harvest > 10) add(DayPeriod("Growing", 11, minOf(27, harvest), Color(0xFFB0CBDF)))
    if (harvest > 27) add(DayPeriod("Finishing", 28, harvest, Color(0xFF93B6D0)))
    if (end > harvest) add(DayPeriod("Past harvest", harvest + 1, end, Color(0xFF7BA2C0)))
}

private val TRACK_PAD = 6.dp

/**
 * The day slider and the flock's periods in one piece: the track itself is coloured by period (shades of
 * one soft blue, deeper with age) — bright up to the chosen day, dim after
 * it — with a white bar at the chosen day and a small white dot at today, and each period's name under its stretch in
 * its colour. Drag or tap to choose a day.
 */
@Composable
private fun DaySlider(day: Int, lastDay: Int, plannedHarvest: Int, today: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, reach: Int = lastDay) {
    val span = lastDay.coerceAtLeast(1)
    val far = reach.coerceIn(0, span)   // v135: the last day that can be chosen; the days after it are drawn faint
    val periods = remember(span, plannedHarvest) { dayPeriods(span, plannedHarvest) }
    val cut = Color.Black
    val commit by androidx.compose.runtime.rememberUpdatedState(onSelect)
    // v73: the bar follows the finger here alone; the day changes when the finger rests or lets go — not at every step
    // (each step used to open a day: its numbers, its sensors, the whole page)
    var drag by remember { androidx.compose.runtime.mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(drag) {
        val d = drag ?: return@LaunchedEffect
        kotlinx.coroutines.delay(com.example.flock.ui.screens.RAIL_REST_MS); commit(d)
    }
    val select: (Int) -> Unit = { drag = it }
    @Suppress("NAME_SHADOWING") val day = drag ?: day
    androidx.compose.foundation.Canvas(
        modifier.height(42.dp).testTag("day_slider")
            .semantics {
                contentDescription = "Day $day of $span" + (periods.firstOrNull { day in it.from..it.to }?.let { ", " + it.name } ?: "")
                progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(day.toFloat(), 0f..span.toFloat(), (span - 1).coerceAtLeast(0))
                setProgress { v -> commit(v.roundToInt().coerceIn(0, far)); true }
            }
            .pointerInput(span, far) {
                detectTapGestures { o ->
                    val pad = TRACK_PAD.toPx()
                    commit(((o.x - pad) / (size.width - 2 * pad) * span).roundToInt().coerceIn(0, far))
                }
            }
            .pointerInput(span, far) {
                fun dayAt(x: Float): Int { val pad = TRACK_PAD.toPx(); return ((x - pad) / (size.width - 2 * pad) * span).roundToInt().coerceIn(0, far) }
                detectHorizontalDragGestures(onDragStart = { o -> select(dayAt(o.x)) },
                    onDragEnd = { drag?.let { commit(it) }; drag = null }, onDragCancel = { drag?.let { commit(it) }; drag = null }) { change, _ ->
                    change.consume(); select(dayAt(change.position.x)) }
            }
    ) {
        val pad = TRACK_PAD.toPx(); val w = size.width - 2 * pad
        val cy = 15.dp.toPx(); val th = 8.dp.toPx(); val gap = 1.dp.toPx()
        fun x(d: Float) = pad + (d / span).coerceIn(0f, 1f) * w
        val sel = x(day.toFloat())
        fun segments(alpha: Float) = periods.forEach { p ->
            val a = if (p.from <= 0) x(0f) else x(p.from - 0.5f) + gap
            val b = if (p.to >= span) x(span.toFloat()) else x(p.to + 0.5f) - gap
            if (b > a) drawRoundRect(p.color.copy(alpha = alpha), androidx.compose.ui.geometry.Offset(a, cy - th / 2), androidx.compose.ui.geometry.Size(b - a, th),
                androidx.compose.ui.geometry.CornerRadius(th / 2, th / 2))
        }
        clipRect(left = x(far + 0.5f).coerceAtMost(x(span.toFloat()))) { segments(0.10f) }   // v135: days that can't be chosen yet: faint
        clipRect(right = x(far + 0.5f)) { segments(0.30f) }   // the days ahead: dim
        clipRect(right = sel) { segments(1f) }            // up to the chosen day: bright
        // today: a small dot on the track
        if (today in 0..span && today != day) drawCircle(Color.White, 2.5.dp.toPx(), androidx.compose.ui.geometry.Offset(x(today.toFloat()), cy))
        // the chosen day: a white bar, the track cut away beside it
        val tw = 4.dp.toPx()
        drawRect(cut, androidx.compose.ui.geometry.Offset(sel - tw / 2 - 3.dp.toPx(), cy - th), androidx.compose.ui.geometry.Size(tw + 6.dp.toPx(), th * 2))
        drawRoundRect(Color.White, androidx.compose.ui.geometry.Offset(sel - tw / 2, cy - 13.dp.toPx()), androidx.compose.ui.geometry.Size(tw, 26.dp.toPx()),
            androidx.compose.ui.geometry.CornerRadius(tw / 2, tw / 2))
        // while dragging: the day under the finger beside the bar
        if (drag != null) {
            val tp = android.graphics.Paint().apply { isAntiAlias = true; textSize = 11.dp.toPx(); color = android.graphics.Color.WHITE
                typeface = com.example.ui.theme.AppFonts.mono; textAlign = if (sel > size.width * 0.8f) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.LEFT }
            drawContext.canvas.nativeCanvas.drawText("d$day", if (tp.textAlign == android.graphics.Paint.Align.RIGHT) sel - 7.dp.toPx() else sel + 7.dp.toPx(), cy - 6.dp.toPx(), tp)
        }
        // each period's name under its stretch, in its colour (left out where the stretch is too short for it)
        val label = android.graphics.Paint().apply { isAntiAlias = true; textSize = 10.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER
            typeface = com.example.ui.theme.AppFonts.text }
        periods.forEach { p ->
            val a = if (p.from <= 0) x(0f) else x(p.from - 0.5f)
            val b = if (p.to >= span) x(span.toFloat()) else x(p.to + 0.5f)
            val name = if (p.name == "Past harvest") "Past" else p.name
            if (b - a >= label.measureText(name) + 4.dp.toPx()) {
                label.color = p.color.toArgb()
                drawContext.canvas.nativeCanvas.drawText(name, (a + b) / 2, size.height - 2.dp.toPx(), label)
            }
        }
    }
}
