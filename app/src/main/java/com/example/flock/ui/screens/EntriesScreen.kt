package com.example.flock.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.AssistChip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import com.example.flock.ui.Fmt
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalContext
import com.example.flock.data.lapsShown
import com.example.flock.data.savedGroups
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.flock.data.sampleList
import androidx.compose.material.icons.filled.Remove
import com.example.flock.ui.EntryDrafts
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FeedTypeEntity
import com.example.flock.data.parseFeedBreakdown
import com.example.flock.engine.PhysiologicalEngine
import com.example.flock.ui.DailyInputs
import com.example.flock.ui.LockStatus
import com.example.ui.theme.BrandEmerald
import com.example.ui.theme.StatusCrit
import com.example.ui.theme.StatusCritWash
import com.example.ui.theme.StatusGood
import com.example.ui.theme.StatusGoodWash
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnWash

/** One sample location: total weight of the birds caught there (g) and how many. */
private class LocRow(w: String = "", n: String = "") {
    var w by mutableStateOf(w)
    var n by mutableStateOf(n)
    val blank get() = w.isBlank() && n.isBlank()
}

/** One editable "feed used" line (type + bags). */
private class FeedUseRow(type: String, bags: String) {
    var type by mutableStateOf(type)
    var bags by mutableStateOf(bags)
}

@Composable
fun EntriesScreen(
    entry: DailyDataEntity?,
    dayNumber: Int,
    dayDate: String,
    yesterdayDate: String,
    feedTypes: List<FeedTypeEntity>,
    lockStatus: LockStatus,
    draftKey: String,
    previousCounts: List<Int?>,
    recentNotes: List<String> = emptyList(),
    onSave: (DailyInputs) -> Unit,
    onClearDay: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** the house, for the sampling map (null: no map) */
    farm: com.example.flock.data.FarmEntity? = null,
    /** the day shown is today (the time of the entries starts at "now"; on a past day at that day's morning) */
    isToday: Boolean = true,
    /** the feed variety entered last on an earlier day: a new day's feed row starts with it */
    lastFeedType: String? = null,
    /** v130: yesterday's loadings on the Feed card: how many and their bags (null: none) — the same day as the bags typed here */
    loadedYesterday: Pair<Int, Double>? = null,
    /**
     * The lifting, saved on its own (v57): birds, kg and when the trucks were loaded (epoch ms, null = now); [done] runs
     * once it is saved. The day's other entries keep their own time (the morning weighing stays the morning's).
     */
    onSaveLift: (birds: Int, kg: Double, at: Long?, done: () -> Unit) -> Unit = { _, _, _, done -> done() },
    /** The day's liftings one by one (v59: a truck or a lap each); [done] runs once they are saved. Null: [onSaveLift] with the day's sum. */
    onSaveLaps: ((laps: List<com.example.flock.data.LiftLap>, done: () -> Unit) -> Unit)? = null,
    /** a closed batch (v59): nothing can be entered — the page shows what was saved */
    readOnly: Boolean = false,
    /** v125: the day's weighings so far, from the event log (each kept; the day row holds the last) */
    weighings: List<com.example.flock.graph.FlockEvents.Weighing> = emptyList()
) {
    val startType = lastFeedType?.takeIf { code -> feedTypes.isEmpty() || feedTypes.any { it.code == code } } ?: (feedTypes.firstOrNull()?.code ?: "B1")
    // sample locations: as many as the last weighing had (5 to start with); + and − change the number
    val locs = remember { mutableStateListOf<LocRow>() }
    // birds weighed one by one (grams) — gives the true CV and uniformity
    var singles by remember { mutableStateOf("") }

    var mortality by remember { mutableStateOf("") }

    // Feed used today — one or more (type, bags) rows.
    val feedUse = remember { mutableStateListOf<FeedUseRow>() }

    var birdsLifted by remember { mutableStateOf("") }
    var weightLifted by remember { mutableStateOf("") }
    var lameSeparated by remember { mutableStateOf("") }
    // the barricades today: the front one, ft from the front wall; the back one, ft from the back wall (empty: none)
    var penFt by remember { mutableStateOf("") }
    var penFrontFt by remember { mutableStateOf("") }
    val houseLen = farm?.usableLengthFt?.takeIf { it > 0 }
    // when what is entered happened: null = the time already saved, else now (today) / 08:00 (a past day)
    var pickedAt by remember(draftKey) { mutableStateOf<String?>(null) }
    // a saved day is locked (so it is not saved again by mistake) until unlocked here; it locks again once saved
    var unlocked by androidx.compose.runtime.saveable.rememberSaveable(draftKey) { mutableStateOf(false) }

    var feedRecB1 by remember { mutableStateOf("") }
    var feedTypeB1 by remember { mutableStateOf("") }
    var feedRecB2 by remember { mutableStateOf("") }
    var feedTypeB2 by remember { mutableStateOf("") }
    var feedRecB3 by remember { mutableStateOf("") }
    var feedTypeB3 by remember { mutableStateOf("") }

    // Miscellaneous notes as separate bullet points (no duplicates within a day).
    val noteItems = remember { mutableStateListOf<String>() }
    var newNote by remember { mutableStateOf("") }
    var noteMsg by remember { mutableStateOf<String?>(null) }
    fun setNotes(raw: String) { noteItems.clear(); noteItems.addAll(parseNoteItems(raw)) }
    fun addNote(text: String) {
        val v = cleanNote(text)
        if (v.isEmpty()) return
        if (noteItems.any { noteKey(it) == noteKey(v) }) { noteMsg = "Already in today's notes"; return }
        noteItems.add(v); newNote = ""; noteMsg = null
    }
    var dieselCansUsed by remember { mutableStateOf("") }
    var waterL by remember { mutableStateOf("") }   // v93: yesterday's water, L (with the feed used yesterday)

    val context = LocalContext.current
    val saved = entry?.savedGroups() ?: emptySet()

    fun currentValues(): Map<String, String> = locs.flatMapIndexed { i, l -> listOf("w${i + 1}" to l.w, "n${i + 1}" to l.n) }.toMap() + mapOf(
        "locs" to locs.size.toString(), "indiv" to singles,
        "mort" to mortality,
        "feed" to feedUse.joinToString(";") { "${it.type}=${it.bags}" },
        "lift" to birdsLifted, "liftKg" to weightLifted, "lame" to lameSeparated, "penBack" to penFt, "penFront" to penFrontFt,
        "rec1" to feedRecB1, "rt1" to feedTypeB1, "rec2" to feedRecB2, "rt2" to feedTypeB2,
        "rec3" to feedRecB3, "rt3" to feedTypeB3, "notes" to noteItems.joinToString("\n"), "noteNew" to newNote,
        "diesel" to dieselCansUsed, "water" to waterL
    )

    // Load the saved day, overlay any unsaved draft typed earlier, then keep the draft updated.
    LaunchedEffect(entry?.updatedAt, entry != null, draftKey) {
        // how many locations: what this day was saved with, else as many as it holds, else as the last weighing (else 5)
        val savedSamples = entry?.sampleList().orEmpty()
        val draft0 = EntryDrafts.load(context, draftKey)
        val shown = listOf(
            entry?.locCount ?: 0,
            savedSamples.indexOfLast { it.first != null || it.second != null } + 1,
            if ((entry?.locCount ?: 0) > 0 || "W" in saved) 0 else (draft0["locs"]?.toCount() ?: previousCounts.size.takeIf { it > 0 } ?: 5)
        ).max().coerceIn(1, com.example.flock.data.MAX_LOCATIONS)
        locs.clear()
        repeat(shown) { i -> locs.add(LocRow(savedSamples.getOrNull(i)?.first?.fmt() ?: "", savedSamples.getOrNull(i)?.second?.toString() ?: "")) }
        singles = entry?.indivWeights ?: ""

        mortality = if ("M" in saved) (entry?.mortality ?: 0).toString()
            else entry?.mortality?.let { if (it > 0) it.toString() else "" } ?: ""

        feedUse.clear()
        val breakdown = parseFeedBreakdown(entry?.feedUsedBreakdown ?: "")
        when {
            breakdown.isNotEmpty() -> breakdown.forEach { (c, b) -> feedUse.add(FeedUseRow(c, b.fmt())) }
            (entry?.feedBagsUsed ?: 0.0) > 0 || "F" in saved ->
                feedUse.add(FeedUseRow(entry?.feedUsedType ?: (feedTypes.firstOrNull()?.code ?: "B1"), (entry?.feedBagsUsed ?: 0.0).fmt()))
            else -> feedUse.add(FeedUseRow(startType, ""))
        }

        // the lifting's fields are for the next truck or lap (v59): the ones saved are listed above them
        birdsLifted = ""; weightLifted = ""
        lameSeparated = entry?.lameSeparated?.let { if (it > 0) it.toString() else "" } ?: ""
        // the back barricade is kept as ft from the front wall (BroodingLength); typed and shown as ft from the back wall
        penFt = entry?.broodingLength?.takeIf { it > 0 && (houseLen == null || it < houseLen - 0.5) }?.let { if (houseLen != null) houseLen - it else it }?.fmt() ?: ""
        penFrontFt = entry?.penStartFt?.takeIf { it > 0 }?.fmt() ?: ""

        feedRecB1 = entry?.feedRecB1?.let { if (it > 0) it.toString() else "" } ?: ""
        feedTypeB1 = entry?.feedTypeB1?.ifEmpty { "B1" } ?: (feedTypes.getOrNull(0)?.code ?: "B1")
        feedRecB2 = entry?.feedRecB2?.let { if (it > 0) it.toString() else "" } ?: ""
        feedTypeB2 = entry?.feedTypeB2?.ifEmpty { "B2" } ?: (feedTypes.getOrNull(1)?.code ?: "B2")
        feedRecB3 = entry?.feedRecB3?.let { if (it > 0) it.toString() else "" } ?: ""
        feedTypeB3 = entry?.feedTypeB3?.ifEmpty { "B3" } ?: (feedTypes.getOrNull(2)?.code ?: "B3")

        setNotes(entry?.notes ?: ""); newNote = ""; noteMsg = null
        dieselCansUsed = entry?.dieselCansUsed?.let { if (it > 0) it.toString() else "" } ?: ""
        waterL = entry?.waterMeterL?.let { if (it > 0) it.fmt() else "" } ?: ""

        // what is saved, before any draft: a draft keeps only what was typed over it, so a newer value loaded from
        // the sheet (another phone's) is never put back to an old one by a stale draft
        val loaded = currentValues()
        // Unsaved draft typed earlier (on a saved day only what stays open there: notes, feed received and the lifting).
        val keepOpen = setOf("rec1", "rt1", "rec2", "rt2", "rec3", "rt3", "notes", "noteNew", "lift", "liftKg", "indiv", "locs") +
            (1..com.example.flock.data.MAX_LOCATIONS).flatMap { listOf("w$it", "n$it") }
        val d = EntryDrafts.load(context, draftKey).let { all ->
            if (!unlocked && (entry?.updatedAt ?: 0L) > 0 && entry?.savedGroups().orEmpty().any { it != "W" }) all.filterKeys { it in keepOpen } else all
        }
        locs.forEachIndexed { i, l -> d["w${i + 1}"]?.let { l.w = it }; d["n${i + 1}"]?.let { l.n = it } }
        d["indiv"]?.let { singles = it }
        // Bird counts per location rarely change: carry the last weighing's counts forward.
        if ("W" !in saved) locs.forEachIndexed { i, l -> if (l.n.isBlank()) previousCounts.getOrNull(i)?.let { l.n = it.toString() } }
        d["mort"]?.let { mortality = it }
        d["feed"]?.takeIf { it.isNotBlank() }?.let { f ->
            val rows = f.split(";").mapNotNull { part -> part.split("=").takeIf { it.size == 2 }?.let { FeedUseRow(it[0], it[1]) } }
            if (rows.isNotEmpty()) { feedUse.clear(); feedUse.addAll(rows) }
        }
        d["lift"]?.let { birdsLifted = it }; d["liftKg"]?.let { weightLifted = it }; d["lame"]?.let { lameSeparated = it }; d["penBack"]?.let { penFt = it }; d["penFront"]?.let { penFrontFt = it }
        d["rec1"]?.let { feedRecB1 = it }; d["rt1"]?.let { feedTypeB1 = it }
        d["rec2"]?.let { feedRecB2 = it }; d["rt2"]?.let { feedTypeB2 = it }
        d["rec3"]?.let { feedRecB3 = it }; d["rt3"]?.let { feedTypeB3 = it }
        d["notes"]?.let { setNotes(it) }; d["noteNew"]?.let { newNote = it }; d["diesel"]?.let { dieselCansUsed = it }; d["water"]?.let { waterL = it }

        snapshotFlow { currentValues() }.drop(1).collectLatest { values ->
            delay(300)
            EntryDrafts.save(context, draftKey, values.filter { (k, v) -> loaded[k] != v })
        }
    }

    // a day to come cannot be entered; a saved day is locked until unlocked (notes and feed received stay open on it)
    val isHardLocked = lockStatus.isFuture || readOnly
    val openDay = !lockStatus.isFuture && !readOnly
    // the lifting has its own save (v57) and stays open on a locked day, like the notes
    // v119: the weights have their own save and time too: open on a locked day, and saved alone they do not lock it
    val dayLocked = openDay && !unlocked && (entry?.updatedAt ?: 0L) > 0 && saved.any { it != "W" }
    var weightsOpen by androidx.compose.runtime.saveable.rememberSaveable(draftKey) { mutableStateOf(false) }
    val weightsSaved = (entry?.weighedAt ?: 0L) > 0 || (entry?.savedGroups().orEmpty().contains("W") && entry?.avgWeight != null)
    val weightsEnabled = openDay && (!weightsSaved || weightsOpen)
    val mortEnabled = openDay && !dayLocked
    val feedEnabled = openDay && !dayLocked
    val othersEnabled = !isHardLocked && !dayLocked
    val zone = remember(farm?.timeZone) { try { java.time.ZoneId.of(farm?.timeZone ?: "Asia/Kolkata") } catch (e: Exception) { java.time.ZoneId.systemDefault() } }
    val dayIso = entry?.date.orEmpty()
    // the time the day's other entries were saved (its save on that same date): a save again keeps it unless another is
    // picked. The weighing (v119) and the lifting (v57) keep their own times.
    val savedAtMs = entry?.updatedAt?.takeIf { it > 0 && saved.any { g -> g != "W" } }?.takeIf { ms ->
            java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString() == dayIso }
    fun hhmmOf(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalTime().let { String.format("%02d:%02d", it.hour, it.minute) }
    val savedHHmm = savedAtMs?.let { hhmmOf(it) }
    // v119: the weighing's own time, as saved
    val weighedMs = (entry?.weighedAt ?: 0L).takeIf { it > 0 }
    val weighedHHmm = weighedMs?.let { hhmmOf(it) }
    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); nowTick = System.currentTimeMillis() } }
    val nowHHmm = java.time.Instant.ofEpochMilli(nowTick).atZone(zone).toLocalTime().let { String.format("%02d:%02d", it.hour, it.minute) }
    val shownHHmm = pickedAt ?: savedHHmm ?: if (isToday) nowHHmm else "08:00"
    /** the moment the entries are about, epoch ms (null: now) — the saved time when none is picked */
    /** [hhmm] on this day, epoch ms (no later than now); the saved moment when nothing was picked; null = now. */
    fun momentOf(picked: String?, savedMs: Long?, hhmm: String): Long? {
        if (picked == null && savedMs != null) return savedMs
        if (picked == null && isToday) return null
        val date = try { java.time.LocalDate.parse(dayIso) } catch (e: Exception) { return null }
        val h = hhmm.substringBefore(":").toCount() ?: return null
        val m = hhmm.substringAfter(":").toCount() ?: return null
        val t = date.atTime(h, m).atZone(zone).toInstant().toEpochMilli()
        return t.coerceAtMost(System.currentTimeMillis())
    }
    fun entryAt(): Long? = momentOf(pickedAt, savedAtMs, shownHHmm)
    // v119: when the birds were weighed: as saved, else now (a past day 08:00), unless picked
    var weighPicked by remember(draftKey) { mutableStateOf<String?>(null) }
    // v125: weights saved lock like the day; "Weigh again" opens them for a new weighing — at the time now (a past day: the time
    // saved) unless picked. It replaces the day's weights; every weighing stays in the log (the Events tab)
    val weighHHmm = weighPicked ?: (if (weightsOpen && isToday) nowHHmm else weighedHHmm) ?: if (isToday) nowHHmm else "08:00"
    fun weighAt(): Long? = momentOf(weighPicked, if (weightsOpen && isToday) null else weighedMs, weighHHmm)
    // the lifting's own time: as saved, else now (today) or 20:00 (a past day: the trucks are loaded in the evening)
    val laps = remember(entry?.liftLaps, entry?.birdsLifted, entry?.weightLifted, entry?.liftedAt) { entry?.lapsShown(zone).orEmpty() }
    var liftPicked by remember(draftKey) { mutableStateOf<String?>(null) }
    // v74: the lifting being added is the lame birds' own
    var liftLame by remember(draftKey) { mutableStateOf(false) }
    // a new lifting: now (today) or 20:00 (a past day: the trucks are loaded in the evening), unless picked
    val liftHHmm = liftPicked ?: if (isToday) nowHHmm else "20:00"
    var removeLap by remember(draftKey) { mutableStateOf<com.example.flock.data.LiftLap?>(null) }
    var remind by remember(draftKey) { mutableStateOf<LiftReminder?>(null) }
    val liftSavedN = entry?.birdsLifted ?: 0
    fun saveLaps(list: List<com.example.flock.data.LiftLap>, done: () -> Unit) {
        val cb = onSaveLaps
        if (cb != null) cb(list, done)
        else onSaveLift(list.sumOf { it.birds }, list.sumOf { it.kg }, momentOf(liftPicked, null, list.lastOrNull()?.hhmm ?: liftHHmm), done)
    }
    fun doSaveLift() {
        val n = birdsLifted.toCount()?.coerceAtLeast(0) ?: 0
        if (n <= 0) return
        val kg = weightLifted.toNum()?.coerceAtLeast(0.0) ?: 0.0
        // the reminder's figures, from the house as it stood before this lifting
        val r = entry?.let { e ->
            val before = e.liveBirds.coerceAtLeast(0)
            val signedLeft = e.liveBirds - n          // v61: below zero when more were lifted than the count held
            val left = signedLeft.coerceAtLeast(0)
            val perBird = if (e.liveBirds > 0) e.totalFeedKg / e.liveBirds else 0.0
            val bagKg = (farm?.feedBagKg ?: 50.0).takeIf { it > 0 } ?: 50.0
            val area = e.occupiedFt2.takeIf { it > 0 }
            LiftReminder(n, liftHHmm, signedLeft,
                kotlin.math.ceil(perBird * before / bagKg).toInt(), kotlin.math.ceil(perBird * left / bagKg).toInt(),
                area?.let { a -> a / before.coerceAtLeast(1) }, area?.let { a -> a / left.coerceAtLeast(1) })
        }
        saveLaps(laps + com.example.flock.data.LiftLap(liftHHmm, n, kg, liftLame)) { remind = r; birdsLifted = ""; weightLifted = ""; liftLame = false }
        liftPicked = null
    }
    fun doSave() {
        val rows = feedUse.filter { (it.bags.toNum() ?: 0.0) > 0.0 }
        val breakdown = rows.joinToString(";") { "${it.type}=${it.bags.toNum() ?: 0.0}" }
        val feedSum = rows.sumOf { it.bags.toNum() ?: 0.0 }
        val firstType = rows.firstOrNull()?.type ?: (feedTypes.firstOrNull()?.code ?: "B1")
        onSave(
            DailyInputs(
                w1 = locs.getOrNull(0)?.w?.toNum(), n1 = locs.getOrNull(0)?.n?.toCount(),
                w2 = locs.getOrNull(1)?.w?.toNum(), n2 = locs.getOrNull(1)?.n?.toCount(),
                w3 = locs.getOrNull(2)?.w?.toNum(), n3 = locs.getOrNull(2)?.n?.toCount(),
                w4 = locs.getOrNull(3)?.w?.toNum(), n4 = locs.getOrNull(3)?.n?.toCount(),
                w5 = locs.getOrNull(4)?.w?.toNum(), n5 = locs.getOrNull(4)?.n?.toCount(),
                moreSamples = com.example.flock.data.formatMoreSamples(locs.drop(5).map { it.w.toNum() to it.n.toCount() }),
                locCount = locs.size,
                indivWeights = PhysiologicalEngine.parseWeights(singles).joinToString(", ") { it.fmt() },
                mortality = mortality.trim().toCount(),
                feedBagsUsed = feedSum,
                feedUsedType = firstType,
                feedUsedBreakdown = breakdown,
                // the lifting is saved with its own button and time (v57): this save leaves it as it is
                birdsLifted = entry?.birdsLifted ?: 0,
                weightLifted = entry?.weightLifted ?: 0.0,
                lameSeparated = lameSeparated.toCount() ?: 0,
                feedRecB1 = feedRecB1.toNum() ?: 0.0, feedTypeB1 = feedTypeB1,
                feedRecB2 = feedRecB2.toNum() ?: 0.0, feedTypeB2 = feedTypeB2,
                feedRecB3 = feedRecB3.toNum() ?: 0.0, feedTypeB3 = feedTypeB3,
                // the back barricade as ft from the front wall (0: the whole house); the front one as typed (0: none)
                broodingLength = penFt.toNum()?.takeIf { it > 0 }?.let { b -> if (houseLen != null) (houseLen - b).coerceAtLeast(10.0) else b }
                    ?: entry?.broodingLength?.let { 0.0 }, actualFans = null, actualFanTime = null,
                outTemp = null, outRH = null,
                // the notes as saved when nothing in them was changed (an untouched note is not re-sent over another phone's)
                notes = (noteItems + listOfNotNull(cleanNote(newNote).takeIf { v -> v.isNotEmpty() && noteItems.none { noteKey(it) == noteKey(v) } })).let { items ->
                    if (entry != null && items == parseNoteItems(entry.notes)) entry.notes else items.joinToString("\n") { "- $it" }
                },
                dieselCansUsed = dieselCansUsed.toNum() ?: 0.0,
                waterMeterL = waterL.toNum()?.takeIf { it > 0 },
                entered = buildSet {
                    if (mortEnabled && mortality.trim().toCount() != null) add("M")
                    if (feedEnabled && feedUse.any { it.bags.trim().toNum() != null }) add("F")
                },
                at = entryAt(),
                weighAt = weighAt(),
                penStartFt = penFrontFt.toNum()?.coerceAtLeast(0.0) ?: entry?.penStartFt?.let { 0.0 }
            )
        )
        pickedAt = null
        weighPicked = null
        unlocked = false
    }
    /** v119: the weights alone, at their own time; the rest of the page stays as typed */
    fun weightInputs(): List<Any?> = listOf(
        (0 until 5).map { locs.getOrNull(it)?.w?.toNum() to locs.getOrNull(it)?.n?.toCount() },
        com.example.flock.data.formatMoreSamples(locs.drop(5).map { it.w.toNum() to it.n.toCount() }),
        PhysiologicalEngine.parseWeights(singles).joinToString(", ") { it.fmt() })
    fun savedWeights(): List<Any?> = entry?.let { e -> listOf(
        listOf(e.w1 to e.n1, e.w2 to e.n2, e.w3 to e.n3, e.w4 to e.n4, e.w5 to e.n5), e.moreSamples,
        PhysiologicalEngine.parseWeights(e.indivWeights).joinToString(", ") { it.fmt() }) } ?: emptyList()
    fun doSaveWeights(at: Long? = weighAt()) {
        onSave(DailyInputs(
            w1 = locs.getOrNull(0)?.w?.toNum(), n1 = locs.getOrNull(0)?.n?.toCount(),
            w2 = locs.getOrNull(1)?.w?.toNum(), n2 = locs.getOrNull(1)?.n?.toCount(),
            w3 = locs.getOrNull(2)?.w?.toNum(), n3 = locs.getOrNull(2)?.n?.toCount(),
            w4 = locs.getOrNull(3)?.w?.toNum(), n4 = locs.getOrNull(3)?.n?.toCount(),
            w5 = locs.getOrNull(4)?.w?.toNum(), n5 = locs.getOrNull(4)?.n?.toCount(),
            moreSamples = com.example.flock.data.formatMoreSamples(locs.drop(5).map { it.w.toNum() to it.n.toCount() }),
            locCount = locs.size,
            indivWeights = PhysiologicalEngine.parseWeights(singles).joinToString(", ") { it.fmt() },
            mortality = null, feedBagsUsed = 0.0, feedUsedType = "", birdsLifted = 0, weightLifted = 0.0, lameSeparated = 0,
            feedRecB1 = 0.0, feedTypeB1 = "", feedRecB2 = 0.0, feedTypeB2 = "", feedRecB3 = 0.0, feedTypeB3 = "",
            broodingLength = null, actualFans = null, actualFanTime = null, outTemp = null, outRH = null, notes = "",
            at = at, weighAt = at, weightsOnly = true))
        weighPicked = null
        weightsOpen = false
    }
    val scrollState = rememberScrollState()

    val liveSamples = locs.map { PhysiologicalEngine.LocationSample(it.w.toNum() ?: 0.0, it.n.toCount() ?: 0) }
    val liveSampleRes = PhysiologicalEngine.computeWeightSamples(liveSamples, PhysiologicalEngine.parseWeights(singles))

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .imePadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // a saved day: what was saved and when; locked until unlocked (notes and feed received stay open)
        if (dayLocked || (saved.isNotEmpty() && (entry?.updatedAt ?: 0L) > 0)) {
            val names = mapOf("W" to "weights", "M" to "mortality", "F" to "feed used")
            val at = java.time.Instant.ofEpochMilli(entry!!.updatedAt).atZone(zone)
            val what = listOf("W", "M", "F").filter { it in saved }.mapNotNull { names[it] }.joinToString(", ")
            val by = entry.updatedBy.substringBefore("@").takeIf { it.isNotBlank() }?.let { " by $it" } ?: ""
            val change = at.toLocalDate().let { if (it.toString() == dayIso) "" else "${it.dayOfMonth} ${it.month.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() }} " } +
                String.format("%02d:%02d", at.hour, at.minute)
            if (dayLocked) {
                InfoBanner(icon = Icons.Default.Lock, tint = StatusGood, wash = StatusGoodWash,
                    text = "Saved and locked · $what" + (savedHHmm?.let { " at $it" } ?: "") + " · changed $change$by")
                OutlinedButton(onClick = { unlocked = true }, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("unlock_day")) {
                    Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock day $dayNumber")
                }
            } else InfoBanner(icon = Icons.Default.LockOpen, tint = StatusWarn, wash = StatusWarnWash,
                text = "Unlocked · locks again once saved")
        }
        if (isHardLocked) {
            InfoBanner(
                icon = Icons.Default.Lock, tint = StatusWarn, wash = StatusWarnWash,
                text = lockStatus.lockReason.ifEmpty { "This day has not come yet." }
            )
        }

        // (the time of the entries is picked at Save, v52: no separate box)
        Section(title = "Weight samples", trailing = { SexSplit(locs.map { it.n.toCount() ?: 0 }, farm?.malesIn10 ?: 3) }) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Location", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.2f))
                Text("Total Weight (g)", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(2f))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Chicks Count", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.5f))
            }
            locs.forEachIndexed { i, l ->
                WeightSampleRow("Loc ${i + 1}", l.w, l.n, weightsEnabled, { l.w = it }, { l.n = it }, "w${i + 1}_input", "n${i + 1}_input")
            }
            // more or fewer locations; the number is kept for the next weighing
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${locs.size} locations", style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont, fontWeight = FontWeight.Normal),
                    modifier = Modifier.weight(1f), maxLines = 1, softWrap = false)
                OutlinedButton(onClick = { if (locs.size > 1) locs.removeAt(locs.size - 1) },
                    enabled = weightsEnabled && locs.size > 1 && locs.last().w.isBlank(),
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("loc_remove")) {
                    Icon(Icons.Default.Remove, contentDescription = "One location fewer", modifier = Modifier.size(18.dp))
                }
                OutlinedButton(onClick = { locs.add(LocRow("", locs.lastOrNull()?.n ?: "")) },
                    enabled = weightsEnabled && locs.size < com.example.flock.data.MAX_LOCATIONS,
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("loc_add")) {
                    Icon(Icons.Default.Add, contentDescription = "One more location", modifier = Modifier.size(18.dp))
                }
            }
            // where to catch the birds (v59: back, plain — the birds' floor and the numbered spots, no lines)
            if (farm != null) SpotMap(locs.size, farm, entry?.occupiedFt2 ?: 0.0)

            OutlinedTextField(
                colors = entryFieldColors(),
                value = singles, onValueChange = { singles = it },
                label = { Text("Birds weighed one by one (g)") },
                placeholder = { Text("352, 361, 340, 355 …") },
                supportingText = { Text("${PhysiologicalEngine.parseWeights(singles).size} birds · ${PhysiologicalEngine.MIN_BIRDS_FOR_CV}+ give the true CV") },
                enabled = weightsEnabled, minLines = 2,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth().testTag("singles_input")
            )
            Spacer(modifier = Modifier.height(4.dp))
            Surface(border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.GlassLine), color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
                ) {
                    val mono = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Normal, fontFamily = com.example.ui.theme.NumberFont)
                    Column {
                        Text("Average", style = MaterialTheme.typography.labelSmall)
                        Text(if (liveSampleRes.hasSample) String.format("%.1f g", liveSampleRes.flockAvgG) else "—", style = mono)
                    }
                    val cv = liveSampleRes.birdCv
                    if (cv != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("CV (birds)", style = MaterialTheme.typography.labelSmall)
                            Text(String.format("%.2f%%", cv), style = mono.copy(color = if (cv >= 12.0) StatusCrit else if (cv >= 10.0) StatusWarn else com.example.ui.theme.ValuePresent))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Uniformity ±10%", style = MaterialTheme.typography.labelSmall)
                            Text(String.format("%.1f%%", liveSampleRes.uniformityPct ?: 0.0), style = mono.copy(color = com.example.ui.theme.ValuePresent))
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Spread between locations", style = MaterialTheme.typography.labelSmall)
                            Text(liveSampleRes.locSpreadPct?.let { String.format("%.2f%%", it) } ?: "—", style = mono)
                        }
                    }
                }
            }
            if (!liveSampleRes.hasSample) {
                Text(
                    text = "No weights entered — the dashboard is running on ideal / projected targets for Day $dayNumber.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            // v119: the weights' own time and save, apart from the day's other entries
            val weightsChanged = entry != null && (liveSampleRes.hasSample || "W" in saved) && weightInputs() != savedWeights()
            // v125: the day's weighings, each at its time (the last is the day's)
            if (weighings.size > 1) Column(Modifier.fillMaxWidth().testTag("weighings_list")) {
                val mono = MaterialTheme.typography.bodyMedium.copy(fontFamily = com.example.ui.theme.NumberFont)
                weighings.forEach { w ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text(hhmmOf(w.at), style = mono, color = Color.White, modifier = Modifier.width(64.dp))
                        Text(String.format("%.1f g", w.avgG), style = mono.copy(color = com.example.ui.theme.ValuePresent), modifier = Modifier.weight(1f))
                        Text("${w.birds} birds", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
            if (openDay && entry != null && weightsSaved && !weightsOpen) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Weights saved" + (weighedHHmm?.let { " at $it" } ?: ""), style = MaterialTheme.typography.titleSmall, color = Color.White,
                        modifier = Modifier.weight(1f).testTag("weights_saved"))
                    OutlinedButton(onClick = { weightsOpen = true; weighPicked = null }, shape = RoundedCornerShape(10.dp), modifier = Modifier.heightIn(min = 48.dp).testTag("update_weights")) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Weigh again")
                    }
                }
            } else if (openDay && entry != null) {
                com.example.flock.ui.components.TimeStepper(weighHHmm,
                    if (weighPicked == null && !weightsOpen && weighedHHmm != null) "weighed at, as saved" else if (weighPicked == null && isToday) "weighed at, now" else "weighed at",
                    "weigh_time") { t -> weighPicked = if (isToday && t > nowHHmm) nowHHmm else t }
                HoldButton(
                    label = "Hold to save the weights · $weighHHmm",
                    onComplete = { doSaveWeights() },
                    enabled = weightsChanged || (weightsOpen && weighPicked != null) || (weighPicked != null && weighedHHmm != null && weighPicked != weighedHHmm),
                    icon = Icons.Default.Check, height = 48, tag = "weights_hold"
                )
                if (weightsSaved) Text("Cancel", style = MaterialTheme.typography.labelLarge, color = Color.White,
                    modifier = Modifier.clickable { weightsOpen = false; weighPicked = null }.padding(8.dp).testTag("weights_cancel"))
            }
        }

        Section(title = "Mortality and feed used") {
            OutlinedTextField(
                colors = entryFieldColors(),
                value = mortality,
                onValueChange = { mortality = it },
                label = { Text("Mortality (chicks dead today)") },
                placeholder = { Text("Leave empty until counted") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                enabled = mortEnabled,
                modifier = Modifier.fillMaxWidth().testTag("mortality_input")
            )
            // v74: lame birds separated today — counted up with +, not typed; they stay alive in their pen until lifted
            Row(Modifier.fillMaxWidth().testTag("lame_row"), verticalAlignment = Alignment.CenterVertically) {
                Text("Lame", style = MaterialTheme.typography.titleSmall, color = Color.White, modifier = Modifier.weight(1f))
                val n = lameSeparated.toCount() ?: 0
                OutlinedButton(onClick = { lameSeparated = (n - 1).coerceAtLeast(0).let { if (it == 0) "" else it.toString() } },
                    enabled = othersEnabled && n > 0, shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("lame_minus")) { Text("−") }
                Text(n.toString(), style = MaterialTheme.typography.titleLarge.copy(fontFamily = com.example.ui.theme.NumberFont),
                    color = if (n > 0) com.example.ui.theme.ValuePresent else Color.White.copy(alpha = 0.5f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(64.dp).testTag("lame_count"))
                Button(onClick = { lameSeparated = (n + 1).toString() }, enabled = othersEnabled,
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("lame_plus")) { Text("+") }
            }

            val isDay0 = dayNumber == 0
            Text(
                text = if (isDay0) "No feed consumed before placement day (Day 0)"
                       else "Feed used yesterday · $yesterdayDate — one row per feed type",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isDay0) {
                feedUse.forEachIndexed { idx, row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            colors = entryFieldColors(),
                            value = row.bags,
                            onValueChange = { row.bags = it },
                            label = { Text("Bags", maxLines = 1, softWrap = false) },
                            placeholder = { Text("used on $yesterdayDate") },
                            singleLine = true,
                            enabled = feedEnabled,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1.4f)
                        )
                        FeedTypeDropdown(
                            selectedCode = row.type,
                            options = feedTypes,
                            enabled = feedEnabled,
                            onSelect = { row.type = it },
                            modifier = Modifier.weight(1.4f)
                        )
                        IconButton(
                            onClick = { if (feedUse.size > 1) feedUse.removeAt(idx) },
                            enabled = feedEnabled && feedUse.size > 1,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Remove feed row", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                // v130: what the Feed card logged for the same day, one tap to take it (the loadings carry the hours, this the day's total)
                // v131 (asked 18 Dec): the loadings' bags already in the box when yesterday's feed is still blank, to save fast
                LaunchedEffect(loadedYesterday, feedEnabled) { loadedYesterday?.let { (_, b) ->
                    if (feedEnabled && feedUse.size == 1 && feedUse[0].bags.isBlank() && b > 0) feedUse[0].bags = com.example.flock.ui.Fmt.n(b, 1) } }
                loadedYesterday?.let { (n, b) ->
                    val typed = feedUse.sumOf { it.bags.replace(',', '.').toDoubleOrNull() ?: 0.0 }
                    val off = typed > 0 && kotlin.math.abs(typed - b) > 0.25
                    Row(Modifier.fillMaxWidth().testTag("feed_loaded_yesterday"), verticalAlignment = Alignment.CenterVertically) {
                        Text("Loaded on the Feed card · $n× · " + com.example.flock.ui.Fmt.n(b, 1) + " bags", style = MaterialTheme.typography.labelLarge,
                            color = if (off) Color(0xFFF2A93B) else Color.White.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
                        if (feedEnabled && feedUse.size == 1 && (typed == 0.0 || off)) OutlinedButton(onClick = { feedUse[0].bags = com.example.flock.ui.Fmt.n(b, 1) },
                            shape = RoundedCornerShape(10.dp), modifier = Modifier.testTag("feed_use_loaded")) { Text("Use") }
                    }
                }
                OutlinedTextField(
                    colors = entryFieldColors(),
                    value = waterL, onValueChange = { waterL = it },
                    label = { Text("Water (L)") },
                    placeholder = { Text("used on $yesterdayDate") },
                    singleLine = true, enabled = feedEnabled,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("water_used")
                )
                if (feedEnabled) {
                    OutlinedButton(
                        onClick = { feedUse.add(FeedUseRow(feedUse.lastOrNull()?.type ?: startType, "")) },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add feed type")
                    }
                }
            }
        }

        Section(title = "Feed received") {
            DeliveryRow("Delivery 1", feedRecB1, feedTypeB1, feedTypes, !isHardLocked, { feedRecB1 = it }, { feedTypeB1 = it })
            DeliveryRow("Delivery 2", feedRecB2, feedTypeB2, feedTypes, !isHardLocked, { feedRecB2 = it }, { feedTypeB2 = it })
            DeliveryRow("Delivery 3", feedRecB3, feedTypeB3, feedTypes, !isHardLocked, { feedRecB3 = it }, { feedTypeB3 = it })
        }

        // the lifting: its own Save and its own time (v57) — the trucks come in the evening, the weighing stays the morning's;
        // open on a locked day, like the notes
        Section(title = "Lifting") {
            val liftOpen = !isHardLocked
            // every truck or lap of the day, each with its time; then the day's sum
            if (laps.isNotEmpty()) Column(Modifier.fillMaxWidth().testTag("lift_laps"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
                laps.forEachIndexed { i, l ->
                    if (removeLap == l) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Remove ${l.hhmm}?", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
                        OutlinedButton(onClick = { removeLap = null }, shape = RoundedCornerShape(10.dp)) { Text("Keep") }
                        OutlinedButton(onClick = { removeLap = null; saveLaps(laps - l) {} }, shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("lift_lap_remove_confirm")) { Text("Remove", color = StatusCrit) }
                    } else Row(Modifier.fillMaxWidth().testTag("lift_lap_$i"), verticalAlignment = Alignment.CenterVertically) {
                        Text("${i + 1}", style = num, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(22.dp))
                        Text(l.hhmm, style = num, color = Color.White, modifier = Modifier.width(54.dp))
                        Text(if (l.lame) "lame" else "", style = MaterialTheme.typography.labelSmall, color = com.example.ui.theme.StatusWarn,
                            modifier = Modifier.width(34.dp).testTag("lift_lap_lame_$i"))
                        Text(String.format("%,d", l.birds), style = num, color = com.example.ui.theme.ValuePresent, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        Text(Fmt.n(l.kg, 1) + " kg", style = num, color = com.example.ui.theme.ValuePresent, modifier = Modifier.weight(1.3f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        Text(if (l.birds > 0 && l.kg > 0) Fmt.n(l.kg / l.birds, 3) else "", style = num, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.weight(0.9f),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End)
                        IconButton(onClick = { removeLap = l }, enabled = openDay && liftOpen, modifier = Modifier.size(36.dp).testTag("lift_lap_remove_$i")) {
                            Icon(Icons.Default.Close, contentDescription = "Remove lifting ${i + 1}", modifier = Modifier.size(16.dp))
                        }
                    }
                }
                if (laps.size > 1) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("all", style = num, color = Color.White.copy(alpha = 0.8f), modifier = Modifier.width(110.dp))
                    Text(String.format("%,d", laps.sumOf { it.birds }), style = num, color = Color.White, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    Text(Fmt.n(laps.sumOf { it.kg }, 1) + " kg", style = num, color = Color.White, modifier = Modifier.weight(1.3f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    Text(laps.sumOf { it.birds }.takeIf { it > 0 }?.let { Fmt.n(laps.sumOf { l -> l.kg } / it, 3) } ?: "", style = num, color = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.weight(0.9f), textAlign = androidx.compose.ui.text.style.TextAlign.End)
                    Spacer(Modifier.width(36.dp))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    colors = entryFieldColors(),
                    value = birdsLifted, onValueChange = { birdsLifted = it },
                    label = { Text(if (liftLame) "Lame birds lifted" else if (laps.isEmpty()) "Birds lifted" else "Birds, lifting ${laps.size + 1}") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    enabled = liftOpen, modifier = Modifier.weight(1f).testTag("birds_lifted_input")
                )
                OutlinedTextField(
                    colors = entryFieldColors(),
                    value = weightLifted, onValueChange = { weightLifted = it },
                    label = { Text("Lift weight (kg)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = liftOpen, modifier = Modifier.weight(1f).testTag("weight_lifted_input")
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.FilterChip(selected = !liftLame, onClick = { liftLame = false }, enabled = liftOpen,
                    label = { Text("Birds") }, modifier = Modifier.testTag("lift_kind_birds"))
                androidx.compose.material3.FilterChip(selected = liftLame, onClick = { liftLame = true }, enabled = liftOpen,
                    label = { Text("Lame") }, modifier = Modifier.testTag("lift_kind_lame"))
            }
            val liftN = birdsLifted.toCount() ?: 0
            val liftKg = weightLifted.replace(",", ".").toNum() ?: 0.0
            if (liftN > 0 && liftKg > 0) Text("Lifted average ${String.format("%.3f", liftKg / liftN)} kg a bird",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = com.example.ui.theme.ValuePresent)
            // the lifting's own time: now (a past day 20:00), moved here; the morning's entries keep theirs
            if (openDay && liftOpen && liftN > 0) com.example.flock.ui.components.TimeStepper(liftHHmm, if (liftPicked == null && isToday) "lifted at, now" else "lifted at",
                "lift_time") { t -> liftPicked = if (isToday && t > nowHHmm) nowHHmm else t }
            HoldButton(
                label = if (laps.isEmpty()) "Hold to save the lifting" else "Hold to add lifting ${laps.size + 1}",
                onComplete = { doSaveLift() },
                enabled = openDay && liftOpen && liftN > 0,
                icon = Icons.Default.Check, height = 48, tag = "lift_hold"
            )
            // once the lifting is saved: what to do in the house now
            remind?.let { r -> LiftReminderCard(r) { remind = null } }
        }

        Section(title = "Barricades") {
            // next-ui: dragged, as on the Feed card (5 ft steps); each holds until changed; at the walls = no barricade
            val L = houseLen ?: 400.0
            val front = (penFrontFt.toNum() ?: 0.0).coerceIn(0.0, L); val back = (penFt.toNum() ?: 0.0).coerceIn(0.0, L - front)
            fun snap(x: Float) = (Math.round(x / 5f) * 5f).toDouble()
            BarricadeSlider(front.toFloat(), (L - back).toFloat(), L.toFloat(), moving = true, onChange = { a0, b0 ->
                if (!othersEnabled) return@BarricadeSlider
                val a = snap(a0).coerceIn(0.0, L); val b = snap(b0).let { if (it > L - 2.5) L else it }
                if (b - a >= 10) { penFrontFt = if (a < 0.5) "" else Fmt.n(a, 0); penFt = if (b > L - 0.5) "" else Fmt.n(L - b, 0) }
            }, modifier = Modifier.testTag("entry_barricade_slider"))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Birds' floor", style = MaterialTheme.typography.labelLarge, color = Color.White, modifier = Modifier.weight(1f))
                Text(if (front < 0.5 && back < 0.5) "none" else "${Fmt.n(front, 0)}–${Fmt.n(L - back, 0)} ft · ${Fmt.n(L - front - back, 0)} ft long",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont), color = Color.White,
                    modifier = Modifier.testTag("entry_barricade_text"))
            }
        }

        Section(title = "Notes and diesel") {
            OutlinedTextField(
                colors = entryFieldColors(),
                value = dieselCansUsed, onValueChange = { dieselCansUsed = it },
                label = { Text("Diesel cans used") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                enabled = othersEnabled, modifier = Modifier.fillMaxWidth()
            )
            Text("Notes — one point each", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            noteItems.forEachIndexed { idx, item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("•", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp))
                    Text(item, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { noteItems.removeAt(idx) }, enabled = !isHardLocked, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Remove note", modifier = Modifier.size(16.dp))
                    }
                }
            }
            if (!isHardLocked) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        colors = entryFieldColors(),
                        value = newNote, onValueChange = { newNote = it; noteMsg = null },
                        placeholder = { Text("Add a point, e.g. litter turned") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { addNote(newNote) }),
                        isError = noteMsg != null,
                        supportingText = noteMsg?.let { m -> { Text(m) } },
                        modifier = Modifier.weight(1f).testTag("notes_input")
                    )
                    IconButton(onClick = { addNote(newNote) }, enabled = newNote.isNotBlank()) {
                        Icon(Icons.Default.Add, contentDescription = "Add note")
                    }
                }
                val reuse = recentNotes.filter { r -> noteItems.none { noteKey(it) == noteKey(r) } }.take(8)
                if (reuse.isNotEmpty()) {
                    Text("Tap to reuse from earlier days", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        reuse.forEach { r -> AssistChip(onClick = { addNote(r) }, label = { Text(r, maxLines = 1) }) }
                    }
                }
            }
        }

        // SAVE — press & hold ~1 s so it can't be tapped by accident; then the time of the entries is picked (as saved, or
        // now) and saved; a locked day saves its notes and feed received at once, its time unchanged
        // v115: the time of the entries stands here (as first saved, else now; a past day 08:00), no popup
        if (openDay && !dayLocked) com.example.flock.ui.components.TimeStepper(shownHHmm,
            if (pickedAt == null && savedHHmm != null) "time, as saved" else if (pickedAt == null && isToday) "time, now" else "time",
            "entry_time") { t -> pickedAt = if (isToday && t > nowHHmm) nowHHmm else t }
        HoldButton(
            label = if (dayLocked) "Hold to save notes and feed received"
                else if (saved.isNotEmpty()) "Hold to update day $dayNumber" else "Hold to save day $dayNumber",
            enabled = openDay,
            onComplete = { doSave() }
        )

        HoldButton(
            label = "Hold to clear every entry of day $dayNumber",
            onComplete = onClearDay,
            container = StatusCrit,
            icon = Icons.Default.Close,
            enabled = !isHardLocked && saved.isNotEmpty() && !dayLocked
        )

        Spacer(modifier = Modifier.height(96.dp).navigationBarsPadding())
    }
}

/** What the lifting changed, for the reminder after it: birds lifted and left, the day's bags and the floor a bird has, before and after. */
private data class LiftReminder(val lifted: Int, val hhmm: String, val left: Int, val bagsWas: Int, val bagsNow: Int, val ft2Was: Double?, val ft2Now: Double?)

/** After a lifting: spread the flock, lower the feed, move the barricades — each with its figure. */
@Composable
private fun LiftReminderCard(r: LiftReminder, onDone: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp)).padding(14.dp).testTag("lift_reminder"), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("${String.format("%,d", r.lifted)} birds lifted at ${r.hhmm}", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.7f))
        if (r.left >= 0) ReminderStep(GIcon.BIRDS, "Spread the flock", "${String.format("%,d", r.left)} birds left", com.example.ui.theme.ValuePresent)
        else ReminderStep(GIcon.BIRDS, "Check the count", "${String.format("%,d", -r.left)} more lifted than the count held", TrendBad)
        if (r.bagsNow > 0) ReminderStep(GIcon.BAGS, "Lower the feed", "${r.bagsNow} bags a day · was ${r.bagsWas}", com.example.ui.theme.ValuePredicted)
        ReminderStep(GIcon.BARRICADE, "Move the barricades",
            r.ft2Now?.let { now -> Fmt.n(now, 2) + " ft² per bird · was " + Fmt.n(r.ft2Was ?: now, 2) } ?: "set them below or in Feed",
            com.example.ui.theme.ValuePresent)
        OutlinedButton(onClick = onDone, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().testTag("lift_reminder_ok")) { Text("OK") }
    }
}

@Composable
private fun ReminderStep(icon: GIcon, title: String, figure: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        GameIcon(icon, 26.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Color.White)
            Text(figure, style = MaterialTheme.typography.labelMedium.copy(fontFamily = com.example.ui.theme.NumberFont), color = color)
        }
    }
}

/**
 * Where to catch the birds for weighing (v59, plain): the birds' floor from above, front on the left, one numbered spot
 * per location — spread evenly along it, left and right in turn — and the feet along the bottom. No lines, no text.
 */
@Composable
fun SpotMap(locations: Int, farm: com.example.flock.data.FarmEntity, occupiedFt2: Double, modifier: Modifier = Modifier) {
    val widthFt = farm.usableWidthFt.coerceAtLeast(1.0)
    val lenFt = (if (occupiedFt2 > 0) occupiedFt2 / widthFt else farm.usableLengthFt).coerceIn(10.0, farm.usableLengthFt.coerceAtLeast(10.0))
    val n = locations.coerceIn(1, com.example.flock.data.MAX_LOCATIONS)
    val spots = (0 until n).map { i -> ((i + 0.5) / n) to (if (n == 1) 0.5 else if (i % 2 == 0) 0.3 else 0.7) }
    androidx.compose.foundation.Canvas(modifier.fillMaxWidth().height(84.dp).testTag("spot_map")) {
        val px = density
        val padL = 34f * px; val padR = 6f * px; val padT = 4f * px; val padB = 18f * px
        val w = size.width - padL - padR; val h = size.height - padT - padB
        fun at(fx: Double, fy: Double) = androidx.compose.ui.geometry.Offset(padL + (fx * w).toFloat(), padT + (fy * h).toFloat())
        drawRect(Color.White.copy(alpha = 0.45f), androidx.compose.ui.geometry.Offset(padL, padT), androidx.compose.ui.geometry.Size(w, h),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1f * px))
        val pts = listOf(at(0.0, 0.5)) + spots.map { at(it.first, it.second) }
        for (i in 1 until pts.size) drawLine(Color.White.copy(alpha = 0.35f), pts[i - 1], pts[i], 1f * px,
            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(5f * px, 4f * px)))
        val paint = android.graphics.Paint().apply { isAntiAlias = true; textAlign = android.graphics.Paint.Align.CENTER; typeface = com.example.ui.theme.AppFonts.mono }
        val r = (if (n > 12) 7.5f else 9.5f) * px
        spots.forEachIndexed { i, sp ->
            val c = at(sp.first, sp.second)
            drawCircle(Color.Black, r, c); drawCircle(Color.White, r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * px))
            paint.textSize = (if (n > 12) 9f else 11f) * px; paint.color = android.graphics.Color.WHITE
            drawContext.canvas.nativeCanvas.drawText("${i + 1}", c.x, c.y + paint.textSize * 0.36f, paint)
        }
        paint.textSize = 10f * px; paint.color = Color.White.copy(alpha = 0.8f).toArgb()
        drawContext.canvas.nativeCanvas.drawText("front", padL / 2, padT + h / 2 + paint.textSize * 0.36f, paint)
        listOf(0.0, 0.5, 1.0).forEach { f ->
            paint.textAlign = if (f == 0.0) android.graphics.Paint.Align.LEFT else if (f == 1.0) android.graphics.Paint.Align.RIGHT else android.graphics.Paint.Align.CENTER
            drawContext.canvas.nativeCanvas.drawText(String.format("%.0f ft", lenFt * f), padL + (f * w).toFloat(), size.height - 4f * px, paint)
        }
    }
}

/**
 * The ideal mix of the birds caught (v58): an as-hatched flock is about half males and half females, and males grow
 * heavier, so each spot's catch should be half and half too — worked out from the counts typed (a spot each when they are
 * all the same, else in all). With no count yet, the ♀♂ mark alone.
 */
@Composable
private fun SexSplit(counts: List<Int>, malesIn10: Int = 3) {
    // v59: the flock's own mix — [malesIn10] males in every 10 birds (a farm setting; 3 : 7 unless changed)
    val typed = counts.filter { it > 0 }
    val same = typed.distinct().singleOrNull()
    val n = same ?: typed.sum()
    if (n <= 0) { SexesMark(); return }
    val males = Math.round(n * malesIn10.coerceIn(0, 10) / 10.0).toInt(); val females = n - males
    val num = MaterialTheme.typography.labelLarge.copy(fontFamily = com.example.ui.theme.NumberFont)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.testTag("sex_split")) {
        Text("ideal ", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
        Text("$females", style = num, color = com.example.ui.theme.ValueIdeal, modifier = Modifier.testTag("sex_split_f"))
        SexGlyph(male = false)
        Spacer(Modifier.width(6.dp))
        Text("$males", style = num, color = com.example.ui.theme.ValueIdeal, modifier = Modifier.testTag("sex_split_m"))
        SexGlyph(male = true)
        Text(if (same != null) " a spot" else " in all", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
    }
}

/** One sign, thin and white: ♂ ([male]) a ring with its arrow, ♀ a ring with its cross. */
@Composable
private fun SexGlyph(male: Boolean) {
    androidx.compose.foundation.Canvas(Modifier.padding(start = 2.dp).size(14.dp)) {
        val px = density; val w = 1.3f * px
        val col = Color.White.copy(alpha = 0.85f); val round = androidx.compose.ui.graphics.StrokeCap.Round
        val r = 3.6f * px
        if (male) {
            val c = androidx.compose.ui.geometry.Offset(5.5f * px, 8.5f * px)
            drawCircle(col, r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            val k = 0.7071f
            val a0 = androidx.compose.ui.geometry.Offset(c.x + r * k, c.y - r * k); val a1 = androidx.compose.ui.geometry.Offset(12.5f * px, 1.5f * px)
            drawLine(col, a0, a1, w, round)
            drawLine(col, a1, androidx.compose.ui.geometry.Offset(a1.x - 3.2f * px, a1.y), w, round)
            drawLine(col, a1, androidx.compose.ui.geometry.Offset(a1.x, a1.y + 3.2f * px), w, round)
        } else {
            val c = androidx.compose.ui.geometry.Offset(7f * px, 5f * px)
            drawCircle(col, r, c, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
            drawLine(col, androidx.compose.ui.geometry.Offset(c.x, c.y + r), androidx.compose.ui.geometry.Offset(c.x, 13.5f * px), w, round)
            drawLine(col, androidx.compose.ui.geometry.Offset(c.x - 2.8f * px, 11f * px), androidx.compose.ui.geometry.Offset(c.x + 2.8f * px, 11f * px), w, round)
        }
    }
}

/** A small mark for the weighing: the female and male signs, linked (a mixed, as-hatched flock). Thin white lines. */
@Composable
private fun SexesMark(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier.size(width = 34.dp, height = 28.dp).testTag("sexes_mark")) {
        val px = density
        val w = 1.4f * px
        val col = Color.White.copy(alpha = 0.85f)
        val round = androidx.compose.ui.graphics.StrokeCap.Round
        val r = 5.8f * px
        // ♀: a ring, a stem down and its cross
        val f = androidx.compose.ui.geometry.Offset(11f * px, 10f * px)
        drawCircle(col, r, f, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
        drawLine(col, androidx.compose.ui.geometry.Offset(f.x, f.y + r), androidx.compose.ui.geometry.Offset(f.x, f.y + r + 8f * px), w, round)
        drawLine(col, androidx.compose.ui.geometry.Offset(f.x - 3.5f * px, f.y + r + 4f * px), androidx.compose.ui.geometry.Offset(f.x + 3.5f * px, f.y + r + 4f * px), w, round)
        // ♂: a ring through the first, its arrow up and to the right
        val m = androidx.compose.ui.geometry.Offset(19.5f * px, 14f * px)
        drawCircle(col, r, m, style = androidx.compose.ui.graphics.drawscope.Stroke(w))
        val k = 0.7071f
        val a0 = androidx.compose.ui.geometry.Offset(m.x + r * k, m.y - r * k)
        val a1 = androidx.compose.ui.geometry.Offset(a0.x + 6.5f * px, a0.y - 6.5f * px)
        drawLine(col, a0, a1, w, round)
        drawLine(col, a1, androidx.compose.ui.geometry.Offset(a1.x - 4.5f * px, a1.y), w, round)
        drawLine(col, a1, androidx.compose.ui.geometry.Offset(a1.x, a1.y + 4.5f * px), w, round)
    }
}

/** Field colours: saved (locked) values stay clearly readable instead of fading to grey on black. */
@Composable
fun entryFieldColors() = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
    disabledTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
    disabledBorderColor = com.example.ui.theme.GlassLine,
    disabledLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
    disabledPlaceholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
    disabledSupportingTextColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
    disabledTrailingIconColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
)

/** Note text without leading bullet marks or extra spaces. */
fun cleanNote(raw: String): String = raw.trim().trimStart('-', '•', '*', '·', '–').trim().replace(Regex("\\s+"), " ")

/** Case- and punctuation-insensitive key, so "Litter turned." and "litter turned" count as the same point. */
fun noteKey(raw: String): String = cleanNote(raw).lowercase().trimEnd('.', '!', ',')

/** Splits saved notes (one point per line, any bullet style) into unique points. */
fun parseNoteItems(raw: String): List<String> =
    raw.lines().map { cleanNote(it) }.filter { it.isNotEmpty() }.distinctBy { noteKey(it) }

private fun Double.fmt(): String = if (this % 1.0 == 0.0) this.toInt().toString() else this.toString()

/** A number as typed: "3.5", "3,5" (a keyboard's comma decimal), " 12 " and "1,234.5" all read. */
internal fun String.toNum(): Double? {
    val t = trim().replace(" ", "")
    if (t.isEmpty()) return null
    return (if ('.' in t) t.replace(",", "") else t.replace(',', '.')).toDoubleOrNull()
}

/** A count as typed: "12", "12.0" or "1,234"; a fraction is not a count. */
internal fun String.toCount(): Int? {
    val x = trim().replace(" ", "").replace(",", "").toDoubleOrNull() ?: return null
    return if (kotlin.math.abs(x - Math.rint(x)) < 1e-9) Math.rint(x).toInt() else null
}

/**
 * A full-width button that must be pressed and held for [holdSeconds] to fire, so it can't be triggered by an
 * accidental tap. While held a fill sweeps left to right with a bright edge, a ring round the icon closes and the text
 * counts up; let go early and it runs back. It waits while another function runs ([LocalBusy]).
 */
@Composable
fun HoldButton(
    label: String,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdSeconds: Float = 1.0f,
    container: Color = BrandEmerald,
    icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Default.Check,
    height: Int = 56,
    tag: String = "hold_button"
) {
    // the edge and icon carry the button's colour when it is a risky one (clear); the save button stays white on black
    val accent = if (container == BrandEmerald) Color.White else container
    val busy = com.example.flock.ui.components.LocalBusy.current
    val active = enabled && busy == null
    val holdMs = holdSeconds * 1000f
    // the latest action, not the one from the first time the button was drawn (the gesture below lives on)
    val fire by androidx.compose.runtime.rememberUpdatedState(onComplete)
    var progress by remember { mutableStateOf(0f) }
    var pressed by remember { mutableStateOf(false) }
    var doneFlash by remember { mutableStateOf(false) }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.97f else 1f, label = "holdScale")
    // let go early: the fill runs back instead of vanishing
    val shownProgress by androidx.compose.animation.core.animateFloatAsState(progress, if (pressed) androidx.compose.animation.core.snap()
        else androidx.compose.animation.core.tween(220), label = "holdFill")
    androidx.compose.runtime.LaunchedEffect(doneFlash) { if (doneFlash) { delay(900); doneFlash = false } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (active || doneFlash) 1f else 0.45f }
            .clip(RoundedCornerShape(12.dp))
            // drawn behind the text (a child box can't fill the height inside a scrolling page)
            .drawBehind {
                val f = if (doneFlash) 1f else shownProgress
                if (f > 0f) {
                    drawRect(accent.copy(alpha = if (doneFlash) 0.30f else 0.24f), size = androidx.compose.ui.geometry.Size(size.width * f, size.height))
                    if (!doneFlash) drawRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(size.width * f - 3.dp.toPx(), 0f),
                        size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height))
                }
            }
            .border(if (pressed || doneFlash) 2.dp else 1.5.dp, if (!active) com.example.ui.theme.GlassLine.copy(alpha = 0.3f) else if (pressed || doneFlash) Color.White else accent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .then(
                if (!active) Modifier
                else Modifier.pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            progress = 0f
                            pressed = true
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                            coroutineScope {
                                // timed by the screen's frames: the fill moves every frame the finger stays down
                                val anim = launch {
                                    val t0 = androidx.compose.runtime.withFrameNanos { it }
                                    while (true) {
                                        val elapsed = (androidx.compose.runtime.withFrameNanos { it } - t0) / 1_000_000f
                                        progress = (elapsed / holdMs).coerceIn(0f, 1f)
                                        if (progress >= 1f) {
                                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                                            doneFlash = true
                                            fire(); break
                                        }
                                    }
                                }
                                tryAwaitRelease()
                                anim.cancel()
                            }
                            pressed = false
                            progress = 0f
                        }
                    )
                }
            )
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            // the icon in a ring that closes as the hold goes on
            Box(Modifier.size(30.dp).drawBehind {
                val stroke = 2.5.dp.toPx()
                drawCircle(Color.White.copy(alpha = 0.18f), radius = size.minDimension / 2 - stroke / 2, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
                val f = if (doneFlash) 1f else shownProgress
                if (f > 0f) drawArc(accent, -90f, 360f * f, false, topLeft = androidx.compose.ui.geometry.Offset(stroke / 2, stroke / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }, contentAlignment = Alignment.Center) {
                Icon(if (doneFlash) Icons.Default.Check else icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = when {
                    doneFlash -> "Done"
                    busy != null -> "Wait: ${busy.replaceFirstChar { it.lowercase() }}…"
                    progress in 0.001f..0.999f -> "Keep holding… ${(progress * 100).toInt()} %"
                    else -> label
                },
                color = Color.White,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3
            )
        }
    }
}

private val ENTRY_EMOJI = mapOf("Weight samples" to "⚖️", "Mortality and feed used" to "🐔", "Feed received" to "🚚", "Lifting" to "🏷️",
    "Barricades" to "🚧", "Notes and diesel" to "📝")
private val ENTRY_SECOND = mapOf("Weight samples" to "वज़न", "Mortality and feed used" to "मृत्यु और दाना", "Feed received" to "दाना आया", "Lifting" to "उठान",
    "Barricades" to "बैरिकेड", "Notes and diesel" to "नोट और डीज़ल")

@Composable
private fun Section(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    // no outline or panel (v54): the section's title and its fields straight on the black
    Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // next-ui: an emoji before each heading and the second language after it, small
                ENTRY_EMOJI[title]?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp)) }
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium), color = Color.White)
                com.example.flock.ui.components.SecondWord(ENTRY_SECOND[title] ?: "", Modifier.padding(start = 8.dp).weight(1f))
                if (ENTRY_SECOND[title] == null) Spacer(Modifier.weight(1f))
                trailing?.invoke()
            }
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

@Composable
private fun InfoBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    wash: androidx.compose.ui.graphics.Color,
    text: String
) {
    Surface(color = wash, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text, color = tint, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Normal))
        }
    }
}

@Composable
fun WeightSampleRow(
    loc: String,
    weight: String,
    count: String,
    enabled: Boolean,
    onWeightChange: (String) -> Unit,
    onCountChange: (String) -> Unit,
    weightTag: String,
    countTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(loc, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Normal), modifier = Modifier.weight(1.2f))
        OutlinedTextField(
            colors = entryFieldColors(),
            value = weight, onValueChange = onWeightChange,
            placeholder = { Text("Weight (g)") }, singleLine = true, enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(2f).testTag(weightTag)
        )
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedTextField(
            colors = entryFieldColors(),
            value = count, onValueChange = onCountChange,
            placeholder = { Text("Count") }, singleLine = true, enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1.5f).testTag(countTag)
        )
    }
}

@Composable
fun DeliveryRow(
    slotLabel: String,
    bags: String,
    feedTypeCode: String,
    feedTypes: List<FeedTypeEntity>,
    enabled: Boolean,
    onBagsChange: (String) -> Unit,
    onTypeChange: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            colors = entryFieldColors(),
            value = bags, onValueChange = onBagsChange,
            label = { Text("$slotLabel (bags)") }, singleLine = true, enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.weight(1.8f)
        )
        FeedTypeDropdown(feedTypeCode, feedTypes, enabled, onTypeChange, Modifier.weight(1.2f))
    }
}

@Composable
fun FeedTypeDropdown(
    selectedCode: String,
    options: List<FeedTypeEntity>,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    // the box shows the code only (the names are in the list): "B1 (Pre-starter)" would break mid-word in a narrow box
    val displayLabel = selectedCode.ifEmpty { "Type" }

    Box(modifier = modifier) {
        OutlinedTextField(
            colors = entryFieldColors(),
            value = displayLabel, onValueChange = {}, readOnly = true, enabled = enabled, singleLine = true,
            label = { Text("Type", maxLines = 1, softWrap = false) },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown, contentDescription = "Select feed type",
                    modifier = Modifier.clickable(enabled = enabled) { expanded = true }
                )
            },
            modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (opt in options) {
                DropdownMenuItem(
                    text = { Text("${opt.code} — ${opt.name} (${opt.bagKg}kg)") },
                    onClick = { onSelect(opt.code); expanded = false }
                )
            }
        }
    }
}
