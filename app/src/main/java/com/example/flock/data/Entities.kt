package com.example.flock.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "standards")
data class StandardsEntity(
    @PrimaryKey val day: Int,
    val bwRoss: Double,
    val bwCobb: Double,
    val dFeedRoss: Double,
    val dFeedCobb: Double,
    val cumFeedRoss: Double,
    val cumFeedCobb: Double,
    val fcrRoss: Double,
    val fcrCobb: Double
)

@Entity(tableName = "farm_registry")
data class FarmRegistryEntity(
    @PrimaryKey val spreadsheetId: String,
    val farmName: String,
    val role: String = "Owner", // "Owner", "Editor", "Viewer"
    val isOwner: Boolean = true,
    val ownerEmail: String = "",
    val lastOpened: Long = System.currentTimeMillis(),
    val syncStatus: String = "synced", // "synced", "syncing", "offline", "error"
    val locked: Boolean = false,       // when true, all flocks in this farm are read-only
    val deleted: Boolean = false,      // soft delete → recycle bin
    val deletedAt: Long = 0L,
    val lastSyncedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "farm")
data class FarmEntity(
    @PrimaryKey val spreadsheetId: String = "local_default",
    val farmId: String = "farm_1",
    val farmName: String = "Maa Tarini Farm",
    val houseName: String = "House 1",
    val timeZone: String = "Asia/Kolkata",
    val lengthFt: Double = 320.0,
    val widthFt: Double = 40.0,
    val heightFt: Double = 7.5,
    val usableLengthFt: Double = 299.0,
    val usableWidthFt: Double = 39.0,
    val broodDensity: Double = 3.7,
    val fanCount: Int = 10,
    val fanRatedCfm: Double = 25000.0,
    val fanDerate: Double = 0.20,
    val heaterCount: Int = 4,
    val heaterKw: Double = 25.0,
    val hasEC: Boolean = true,
    val padAreaFt2: Double = 720.0,
    val padEffPct: Double = 80.0,
    val drinkerLines: Int = 5,
    val drinkTankL: Double = 2000.0,
    val drinkFillMin: Double = 20.0,
    val feederLines: Int = 4,
    val feederLineBags: Int = 3,       // bags one feeder line holds before it moves
    val feederMoveMin: Double = 15.0,  // minutes a feeder line takes to run/move one pass
    val pansPerFeederLine: Int = 60,   // number of pans per feeder line
    val nippleLineHoldL: Double = 20.0,// litres one nipple/drinker line holds when filled
    val padCount: Int = 2,             // number of evaporative cooling pads
    val dieselCanL: Double = 20.0,     // approx litres one diesel can holds
    val feedBagKg: Double = 60.0,
    val baseFeedings: Int = 4,
    val feedDistDay: Int = 40,
    val feedDistMid: Int = 15,
    val feedDistNight: Int = 45,
    val season: String = "Monsoon",
    val weatherLat: Double = 21.16,
    val weatherLon: Double = 84.08,
    val weatherName: String = "Jujomura, Odisha",
    val densityCapDefault: Double = 39.0,
    val cutoffTime: String = "11:00",
    // User-tunable multipliers (real values often differ from the ideal curve)
    val waterRefillFactor: Double = 1.0,   // actual tank refills ≈ projected × this
    val minVentFactor: Double = 1.0,       // scales minimum-ventilation cfm/bird
    // Store & brooding equipment (v30)
    val godownBags: Double = 0.0,          // bags the feed godown holds (0 = not set)
    val manualFeeders: Int = 150,          // chick feeder trays used in the first week
    val manualDrinkers: Int = 0,           // supplementary (mini) drinkers used in the first days
    val nipplesPerLine: Int = 0,           // nipples on one drinker line (0 = not set)
    val panLipCm: Double = 6.0,            // height of the feeder-pan lip above the litter, cm
    // Feeder line layout (v34)
    val lineFillBags: Double = 3.0,        // bags that fill one whole feeder line from empty (e.g. 3.3)
    val sensorPansPerLine: Int = 2,        // control (sensor) pans at the end of each line — not feed pans
    val panSpacingFt: Double = 2.5,        // pan to pan on a line
    val feederLineGapFt: Double = 0.0,     // feeder line to feeder line (0 = usable width ÷ lines)
    // Bags that fill one line with every pan shut — the tube alone (0 = not known: worked out from the line's length) (v51)
    val lineFillBagsShut: Double = 0.0,
    // v53's barricade count and floor mode: no longer used (v54: the farm sets the barricades, no modes) — kept so the
    // database needs no change
    val barricades: Int = 2,
    val spaceBy: String = "auto",
    // how the cooling pads sit ("side": both side walls · "c": the end wall and both sides) (v53)
    val padLayout: String = "side",
    // males in every 10 birds placed (v59): 3 = 3 males to 7 females; the ideal mix of the birds caught for weighing
    val malesIn10: Int = 3,
    // the farm's alarms (v72), the same on every phone: no controller reading for so many minutes, the house so many °C
    // under or over the controller's set temperature. Whether a phone rings at all is that phone's own choice.
    val alarmOfflineMin: Int = 5,
    val alarmColdBelow: Double = 3.0,
    val alarmHotAbove: Double = 6.0,
    // v73: the house's humidity above this (%) rings the humid alarm (100: off)
    val alarmHumAbove: Double = 80.0,
    // v86: the house's temperature probes T1–T8: "k,on,lengthFt,heightM;…" (a probe not listed: on when it reads, spread
    // along the house at 0.5 m); the feed and growth trims (%) for the breed or the farm; goals by day "day,weightG,cfcr;…"
    val sensorSetup: String = "",
    /** not used since v96 (the bags are set on the slider, for one day); kept so the database and the sheet keep their shape */
    val feedTrimPct: Double = 0.0,
    val growthTrimPct: Double = 0.0,
    val goals: String = "",
    /** v126: alarm and alert switches saved for every phone, "flockId,alarms 0/1,alerts 0/1,savedAtMs;…" (latest per flock) */
    val alarmsAll: String = "",
    /** v129: the cooling pads' thickness (in): 6 in pads take air up to 350 ft/min through their face, 4 in pads 225 */
    val padThickIn: Double = 6.0
)

@Entity(tableName = "config")
data class ConfigEntity(
    @PrimaryKey val spreadsheetId: String = "local_default",
    val tempBand: Double = 1.5,
    val rhMin: Double = 50.0,
    val rhMax: Double = 70.0,
    val nh3Warn: Double = 10.0,
    val nh3Crit: Double = 20.0,
    val co2Warn: Double = 3000.0,
    val co2Crit: Double = 3500.0,
    val cvWarn: Double = 10.0,
    val cvCrit: Double = 12.0,
    val wfRatio: Double = 1.8,
    val feedHeatK: Double = 0.012,
    val waterHeatK: Double = 0.06,
    val cFcrDivisor: Double = 0.25,
    val cycleSec: Int = 300,
    val minOnSec: Int = 50,
    val tunTrigYoung: Double = 4.5,
    val tunTrigBig: Double = 3.0
)

@Entity(
    tableName = "feed_types",
    primaryKeys = ["spreadsheetId", "code"]
)
data class FeedTypeEntity(
    val spreadsheetId: String = "local_default",
    val code: String, // "B1", "B2", "B3", "B4", etc.
    val name: String, // "Pre-starter", "Starter", "Finisher", etc.
    val bagKg: Double = 60.0,
    val phase: String = "starter", // "starter", "grower", "finisher", "custom"
    val sortOrder: Int = 1
)

@Entity(
    tableName = "flocks",
    primaryKeys = ["spreadsheetId", "flockId"]
)
data class FlockEntity(
    val spreadsheetId: String = "local_default",
    val flockId: String,
    val name: String,
    val breed: String = "Ross308",
    val startDate: String, // ISO 8601 YYYY-MM-DD
    val startTime: String = "08:00", // HH:mm the chicks were placed
    val birdsPlaced: Int,
    val receptionMort: Int = 0, // transit / reception mortality at placement
    val targetWeight: Double = 3200.0,
    val harvestAge: Int = 42,
    val season: String = "Monsoon",
    val status: String = "active", // "active", "closed"
    val locked: Boolean = false,   // when true, daily entries can't be edited
    val deleted: Boolean = false,  // soft delete → recycle bin
    val deletedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "daily_data",
    primaryKeys = ["spreadsheetId", "flockId", "dayNumber"],
    indices = [Index(value = ["spreadsheetId", "flockId", "dayNumber"])]
)
data class DailyDataEntity(
    val spreadsheetId: String = "local_default",
    val flockId: String,
    val dayNumber: Int,
    val date: String, // ISO 8601 YYYY-MM-DD
    val locked: Boolean = false,
    val sampleEntered: Boolean = false,
    // Set true once the day's important fields (samples, mortality, feed) are saved;
    // those fields then become read-only (display only).
    val committed: Boolean = false,
    // Which important fields have been saved (and are therefore locked): "W" weights, "M" mortality,
    // "F" feed used. Empty + committed=true means a legacy day where everything is locked.
    val savedFields: String = "",

    // 5 location weight samples (total weight g + chicks counted)
    val w1: Double? = null,
    val n1: Int? = null,
    val w2: Double? = null,
    val n2: Int? = null,
    val w3: Double? = null,
    val n3: Int? = null,
    val w4: Double? = null,
    val n4: Int? = null,
    val w5: Double? = null,
    val n5: Int? = null,

    // Day inputs
    val mortality: Int = 0,
    val feedBagsUsed: Double = 0.0,       // total bags used today (sum of breakdown)
    val feedUsedType: String = "B1",      // dominant type (first in breakdown) — engine compat
    // Multiple feed types used today, "CODE=bags;CODE=bags" e.g. "B1=2.5;B2=1.0". "" = single/none.
    val feedUsedBreakdown: String = "",
    val birdsLifted: Int = 0,
    val weightLifted: Double = 0.0,
    val lameSeparated: Int = 0,

    // Deliveries (up to 3 slots)
    val feedRecB1: Double = 0.0,
    val feedTypeB1: String = "B1",
    val feedRecB2: Double = 0.0,
    val feedTypeB2: String = "B2",
    val feedRecB3: Double = 0.0,
    val feedTypeB3: String = "B3",

    // Operational measurements
    val broodingLength: Double? = null,
    val actualFans: Int? = null,
    val actualFanTime: Int? = null,
    val outTemp: Double? = null,
    val outRH: Double? = null,
    val notes: String = "",

    // Derived values calculated by the engine
    val avgWeight: Double? = null,
    val cv: Double? = null,
    val weightAge: Double = 0.0,
    val idealWeight: Double = 0.0,
    val liveBirds: Int = 0,
    val cumMort: Int = 0,
    val cumMortPct: Double? = null,
    val livability: Double? = null,
    val densityKgM2: Double? = null,
    val setTemp: Double = 20.0,
    val feedPerBird: Double = 0.0,
    val totalFeedKg: Double = 0.0,
    val feedBags: Int = 0,
    val waterPerBird: Double = 0.0,
    val totalWaterL: Double = 0.0,
    val tankRefills: Int = 0,
    val cfmPerBird: Double = 0.0,
    val fansToRun: Int = 1,
    val fanOnSec: Int = 300,
    val fanOffSec: Int = 0,
    val ventMode: Int = 0,
    val fcr: Double? = null,
    val cFcr: Double? = null,
    val projected: Boolean = false,

    // Climate & space display columns
    val tempMin: Double = 18.5,
    val tempIdeal: Double = 20.0,
    val tempMax: Double = 21.5,
    val rhMin: Double = 50.0,
    val rhIdeal: Double = 60.0,
    val rhMax: Double = 70.0,
    val co2Max: Double = 3000.0,
    val nh3Max: Double = 10.0,
    val airspeed: Double = 0.0,
    val windChill: Double? = null,
    val lightHours: Double = 20.0,
    val maxMortPct: Double = 4.4,
    val occupiedFt2: Double = 0.0,
    val barricadeFt: Int = 0,
    val ftPerBird: Double = 0.0,
    val minFtPerBird: Double = 0.0,
    val stockOnHand: Double = 0.0,
    val ventText: String = "Minimum Ventilation",
    val cycleText: String = "Continuous",
    val alertLevel: String = "ok", // "ok", "warn", "crit"
    val alertText: String = "All targets nominal",
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: String = "",

    // Measured readings the app cannot compute (farmer enters; null = no reading)
    val waterTempC: Double? = null,
    val waterPh: Double? = null,
    val feedMoisturePct: Double? = null,
    val measuredCo2: Double? = null,
    val measuredNh3: Double? = null,
    val measuredO2: Double? = null,
    val measuredPressure: Double? = null,   // static pressure, Pa
    val measuredAirspeed: Double? = null,   // ft/min
    val padWetMin: Double? = null,          // honeycomb pad wet time, minutes
    val padDryMin: Double? = null,          // honeycomb pad dry time, minutes
    val luxPerFt2: Double? = null,          // measured light, lux
    val dieselCansUsed: Double = 0.0,

    // Additional computed display values (engine-written)
    val gainPerBird: Double = 0.0,          // approx daily gain, g/bird
    val drinkerPressureIn: Double = 0.0,    // drinker line pressure, inches
    val drinkerFlowLHrLine: Double = 0.0,   // water per drinker line, L/hr
    val waterLowL: Double = 0.0,            // total water at cooler day (−3°C)
    val waterHighL: Double = 0.0,           // total water at hotter day (+3°C)
    // Local edit not yet written to the sheet. While true, a refresh keeps this row and
    // re-sends it; otherwise the sheet's row always wins (so direct sheet edits are picked up).
    val dirty: Boolean = false,
    // Birds weighed one by one, grams, comma separated — the only way to get the true CV (v37)
    val indivWeights: String = "",
    // Spread between the 5 location averages, % (bulk weighing: not the bird-to-bird CV)
    val locSpreadPct: Double? = null,
    // Birds within ±10 % of the mean, % (needs individual weights)
    val uniformityPct: Double? = null,
    // Sample locations beyond the fifth, "weight:count;weight:count" (a blank location is ":") (v41)
    val moreSamples: String = "",
    // How many sample locations the day's entry shows (0 = not set: as the last weighing, else 5)
    val locCount: Int = 0,
    // When the day's weights were saved (epoch ms; 0 = not known): the starting point of the time-based projections (v43)
    val weighedAt: Long = 0,
    // When the day's birds were lifted (epoch ms; 0 = not known): whether the day's weighing was before or after the lifting (v47)
    val liftedAt: Long = 0,
    // Feedings poured that day, "HH:mm=bags;HH:mm=bags" — on the sheet, so every phone sees them (v47)
    val feedings: String = "",
    // The day's liftings one by one (v59: a truck or a lap each), "HH:mm=birds:kg;HH:mm=birds:kg"; birdsLifted and
    // weightLifted are their sums, liftedAt the last one's time. Empty on days lifted before v59 (one lifting, as entered).
    val liftLaps: String = "",
    // The sheet columns (normalised names) this phone changed and has not sent yet: only these are written,
    // so a value another phone entered meanwhile is not overwritten (v47). Never on the sheet.
    val dirtyFields: String = "",
    // The front barricade, ft from the front wall (null: not set that day; 0: none) — with [broodingLength] (the back
    // barricade, ft from the front wall) it bounds the birds' floor at both ends (v51)
    val penStartFt: Double? = null,
    // Barricades along the house (v60): the birds' floor across the width, ft from the near side wall — where it starts
    // (0: at the wall) and where it ends (0: at the far wall). null: not set that day (the last day's holds).
    val penSideStartFt: Double? = null,
    val penSideEndFt: Double? = null,
    // v93: the day's feeding check — the first feeding of the day loaded at, and its pans seen empty at ("HH:mm";
    // "none": still feed in the pans at the next feeding; "": not checked), and the water meter's litres for the day
    val feedLoadedAt: String = "",
    val pansEmptyAt: String = "",
    val waterMeterL: Double? = null,
    // The day's outside weather at the farm — lowest, average and highest °C and % RH — kept once the day is over, for the
    // house and bird models (v53)
    val outTempMin: Double? = null, val outTempAvg: Double? = null, val outTempMax: Double? = null,
    val outRhMin: Double? = null, val outRhAvg: Double? = null, val outRhMax: Double? = null,
    // What the sheet held in each column this phone changed, when it changed it ("colvalue" joined by ): a
    // sheet cell that has since become something else was changed by another phone — a clash, not overwritten (v55).
    // Never on the sheet.
    val dirtyBase: String = "",
    // Clashes waiting for the farm's choice: column → the other phone's value (same encoding). Never on the sheet. (v55)
    val conflicts: String = ""
)

@Entity(
    tableName = "tasks",
    primaryKeys = ["spreadsheetId", "taskId"]
)
data class TaskEntity(
    val spreadsheetId: String = "local_default",
    val taskId: String,
    val flockId: String,
    val block: String, // "Morning" / "Evening" / "Night" time band
    val label: String,
    val time: String, // HH:mm
    val everyDay: Boolean = true,       // legacy
    val dayNumber: Int? = null,         // legacy: null = every day
    val createdAt: Long = System.currentTimeMillis(),
    // Planner scheduling (backward compatible; -1 / "" → derive from legacy fields)
    val startDay: Int = -1,             // first flock-day the task applies
    val endDay: Int = -1,               // last flock-day
    val recurrence: String = "",        // "" legacy | "daily" | "once" | "everyN"
    val everyN: Int = 1,                // step for "everyN"
    val alertEnabled: Boolean = false,  // fire an OS notification at `time`
    val completedDays: String = "",     // comma list of day numbers marked done
    val kind: String = "task"           // "task" | "waterfill" (increasing daily reminder)
) {
    private fun effStart(harvestAge: Int) = if (startDay >= 0) startDay else if (everyDay) 0 else (dayNumber ?: 0)
    private fun effEnd(harvestAge: Int) = if (endDay >= 0) endDay else if (everyDay) harvestAge else (dayNumber ?: harvestAge)

    /** Does this task occur on flock-day [day]? */
    fun appliesOn(day: Int, harvestAge: Int): Boolean {
        val s = effStart(harvestAge); val e = effEnd(harvestAge)
        if (day < s || day > e) return false
        return when (recurrence) {
            "once" -> day == s
            "everyN" -> ((day - s) % everyN.coerceAtLeast(1)) == 0
            "daily" -> true
            else -> if (everyDay) true else (dayNumber == day) // legacy
        }
    }

    fun isCompletedOn(day: Int): Boolean =
        completedDays.split(",").mapNotNull { it.trim().toIntOrNull() }.contains(day)

    fun withCompletion(day: Int, done: Boolean): TaskEntity {
        val set = completedDays.split(",").mapNotNull { it.trim().toIntOrNull() }.toMutableSet()
        if (done) set.add(day) else set.remove(day)
        return copy(completedDays = set.sorted().joinToString(","))
    }
}

/** The most sample locations a day can have. */
const val MAX_LOCATIONS = 12

/** "5200:14;:;4800:13" → locations 6, 7, 8 … as (total weight g, birds); a blank location is (null, null). */
fun parseMoreSamples(raw: String): List<Pair<Double?, Int?>> =
    if (raw.isBlank()) emptyList() else raw.split(";").map { part ->
        val p = part.split(":")
        p.getOrNull(0)?.trim()?.toDoubleOrNull() to p.getOrNull(1)?.trim()?.toDoubleOrNull()?.let { kotlin.math.round(it).toInt() }
    }.take(MAX_LOCATIONS - 5)

/** The reverse of [parseMoreSamples]; blank locations at the end are dropped. */
fun formatMoreSamples(list: List<Pair<Double?, Int?>>): String {
    val l = list.take(MAX_LOCATIONS - 5).dropLastWhile { it.first == null && it.second == null }
    fun num(v: Double) = if (v == kotlin.math.floor(v)) v.toLong().toString() else v.toString()
    return l.joinToString(";") { (w, n) -> (w?.let { num(it) } ?: "") + ":" + (n?.toString() ?: "") }
}

/** Every sample location of the day, in order: the five fixed ones, then the extra ones. */
fun DailyDataEntity.sampleList(): List<Pair<Double?, Int?>> =
    listOf(w1 to n1, w2 to n2, w3 to n3, w4 to n4, w5 to n5) + parseMoreSamples(moreSamples)

/** The day's locations with a weight and a bird count. */
fun DailyDataEntity.filledSamples(): List<Pair<Double, Int>> =
    sampleList().mapNotNull { (w, n) -> if ((w ?: 0.0) > 0 && (n ?: 0) > 0) w!! to n!! else null }

/** Locations to show for a day: what was set, else as many as hold a value (at least 1). */
fun DailyDataEntity.locationsShown(): Int {
    if (locCount > 0) return locCount.coerceIn(1, MAX_LOCATIONS)
    val lastFilled = sampleList().indexOfLast { it.first != null || it.second != null } + 1
    return lastFilled.coerceIn(0, MAX_LOCATIONS)
}

/**
 * Saved (locked) important-field groups: "W" weights, "M" mortality, "F" feed used.
 * Days saved by older versions have no record, so infer it from what they actually contain —
 * an empty field stays open.
 */
/** One lifting of a day: a truck or a lap — when, how many birds, how many kg; [lame]: the lame birds' own lifting (v74). */
data class LiftLap(val hhmm: String, val birds: Int, val kg: Double, val lame: Boolean = false) {
    val hour: Double get() = (hhmm.substringBefore(":").toIntOrNull() ?: 20) + (hhmm.substringAfter(":").toIntOrNull() ?: 0) / 60.0
}

/** A day's liftings, "HH:mm=birds:kg;…" -> laps in time order. */
fun parseLiftLaps(s: String): List<LiftLap> = s.split(";").mapNotNull { part ->
    val kv = part.split("="); if (kv.size != 2) return@mapNotNull null
    val t = kv[0].trim(); val bk = kv[1].split(":")
    val b = bk.getOrNull(0)?.trim()?.toDoubleOrNull()?.toInt() ?: return@mapNotNull null
    val k = bk.getOrNull(1)?.trim()?.replace(",", ".")?.toDoubleOrNull() ?: 0.0
    // v74: a third part "L" marks the lame birds' lifting (older phones read the birds and kg and pass over it)
    val lame = bk.getOrNull(2)?.trim()?.equals("L", ignoreCase = true) == true
    if (!Regex("^\\d{1,2}:\\d{2}$").matches(t) || b <= 0) null else LiftLap(t.padStart(5, '0'), b, k, lame)
}.sortedBy { it.hhmm }

fun formatLiftLaps(laps: List<LiftLap>): String = laps.sortedBy { it.hhmm }.joinToString(";") {
    it.hhmm + "=" + it.birds + ":" + (if (it.kg % 1.0 == 0.0) it.kg.toLong().toString() else it.kg.toString()) + (if (it.lame) ":L" else "") }

/** Lame birds lifted on a day (v74), and their kg — part of [DailyDataEntity.birdsLifted] and [DailyDataEntity.weightLifted]. */
val DailyDataEntity.lameLifted: Int get() = parseLiftLaps(liftLaps).filter { it.lame }.sumOf { it.birds }
val DailyDataEntity.lameLiftedKg: Double get() = parseLiftLaps(liftLaps).filter { it.lame }.sumOf { it.kg }

/** The day's liftings: its laps, or — a day lifted before laps were kept — the one lifting as entered (at its time, else 20:00). */
/**
 * The birds that can be in the house (v62): the day's count, never fewer than none. [DailyDataEntity.liveBirds] is the
 * count as the entries give it — received − died on the way − dead − culled − lifted — kept WITH its sign (−19: 19 more
 * lifted than the count held), the same on the phone, on the sheet and on the page. Sums that need real birds (feed,
 * floor, air, water) take this instead; nothing else limits the count.
 */
val DailyDataEntity.inHouse: Int get() = liveBirds.coerceAtLeast(0)

fun DailyDataEntity.lapsShown(zone: java.time.ZoneId): List<LiftLap> {
    val laps = parseLiftLaps(liftLaps)
    if (laps.isNotEmpty() || birdsLifted <= 0) return laps
    val t = if (liftedAt > 0) java.time.Instant.ofEpochMilli(liftedAt).atZone(zone).let { String.format("%02d:%02d", it.hour, it.minute) } else "20:00"
    return listOf(LiftLap(t, birdsLifted, weightLifted))
}

/** A day's feedings, "HH:mm=bags;HH:mm=bags" -> (time, bags), in time order. */
fun parseFeedings(s: String): List<Pair<String, Double>> = s.split(";").mapNotNull { part ->
    val kv = part.split("="); if (kv.size != 2) return@mapNotNull null
    val t = kv[0].trim(); val b = kv[1].trim().replace(",", ".").toDoubleOrNull()
    if (Regex("^\\d{1,2}:\\d{2}$").matches(t) && b != null && b > 0) t.padStart(5, '0') to b else null
}.sortedBy { it.first }

fun formatFeedings(list: List<Pair<String, Double>>): String =
    list.sortedBy { it.first }.joinToString(";") { (t, b) -> "$t=" + (if (b == Math.floor(b)) b.toLong().toString() else b.toString()) }

/** v101: the bags of the day's first feeding, as poured: the feeding on record at the time it was loaded (null: not entered) */
fun DailyDataEntity.loadedBags(): Double? =
    if (feedLoadedAt.isBlank()) null else parseFeedings(feedings).firstOrNull { it.first == feedLoadedAt.trim().padStart(5, '0') }?.second

/**
 * v101: the day's feedings with the first one saved as [loadedAt] and [bags] (null: the bags it had; 0: none). It moves with its
 * time; a cleared time takes it out. The other feedings stay.
 */
fun DailyDataEntity.feedingsWithLoaded(loadedAt: String, bags: Double?): String {
    val keep = bags ?: loadedBags()
    val old = feedLoadedAt.trim().padStart(5, '0'); val new = loadedAt.trim().padStart(5, '0')
    val rest = parseFeedings(feedings).filter { it.first != old && it.first != new }
    val list = if (loadedAt.isBlank() || keep == null || keep <= 0) rest else rest + (new to keep)
    // nothing of it changed: the text stays as it is
    return if (list.sortedBy { it.first } == parseFeedings(feedings)) feedings else formatFeedings(list)
}

/**
 * v102: the day's feedings with one of them changed: the one at [old] (null: a new one) set to [new] and [bags]; [new] null
 * takes it out. The others stay.
 */
fun DailyDataEntity.feedingsWith(old: String?, new: String?, bags: Double?): String {
    fun t(s: String) = s.trim().padStart(5, '0')
    val was = parseFeedings(feedings); val keep = bags ?: old?.let { o -> was.firstOrNull { it.first == t(o) }?.second }
    val rest = was.filter { (old == null || it.first != t(old)) && (new == null || it.first != t(new)) }
    return formatFeedings(if (new == null || keep == null || keep <= 0) rest else rest + (t(new) to keep))
}

/**
 * v110: the hour the pans of each feeding after the first were seen empty, kept behind the first one's in PansEmptyAt, each with its
 * feeding's time: "15:50;18:30>01:40" (no new column; an earlier version reads the first one). Feeding time -> "HH:mm" or "none".
 */
fun DailyDataEntity.laterEmpties(): Map<String, String> = pansEmptyAt.split(";").mapNotNull { p ->
    val kv = p.split(">"); if (kv.size != 2 || kv[1].isBlank()) null else kv[0].trim().padStart(5, '0') to kv[1].trim() }.toMap()
/** the first feeding's own part of it */
fun DailyDataEntity.firstEmpty(): String = pansEmptyAt.split(";").firstOrNull { ">" !in it }?.trim() ?: ""
fun formatEmpties(first: String, later: Map<String, String>): String =
    (listOf(first.trim()) + later.toSortedMap().filterValues { it.isNotBlank() }.map { (t, e) -> "$t>$e" }).let { if (it.size == 1) it[0] else it.joinToString(";") }
/** the empty times with the one of the feeding at [feeding] (null: the first) set to [empty] ("" clears it) */
fun DailyDataEntity.emptiesWith(feeding: String?, empty: String): String =
    if (feeding == null) formatEmpties(empty, laterEmpties()) else formatEmpties(firstEmpty(), laterEmpties() + (feeding.trim().padStart(5, '0') to empty.trim()))
/** v110: a later feeding moved from [old] to [new] (null: taken out) takes its empty time along */
fun DailyDataEntity.emptiesMoved(old: String?, new: String?): String {
    val o = old?.trim()?.padStart(5, '0') ?: return pansEmptyAt; val l = laterEmpties(); val was = l[o] ?: return pansEmptyAt
    return formatEmpties(firstEmpty(), l - o + (if (new == null) emptyMap() else mapOf(new.trim().padStart(5, '0') to was)))
}

/** Sheet columns to send for a row not yet on the sheet: null = all of them (a row saved before v47), empty = only its bookkeeping. */
fun DailyDataEntity.dirtyColumns(): Set<String>? = when {
    dirtyFields.isBlank() -> null
    else -> dirtyFields.split(",").map { it.trim() }.filter { it.isNotEmpty() && it != "-" }.toSet()
}

/** [old] dirty columns with [add] put in ("-": nothing but the bookkeeping; blank stays blank = everything). */
fun mergeDirtyFields(oldDirty: Boolean, old: String, add: Set<String>): String {
    if (oldDirty && old.isBlank()) return ""
    val all = (old.split(",") + add).map { it.trim() }.filter { it.isNotEmpty() && it != "-" }.toSortedSet()
    return if (all.isEmpty()) "-" else all.joinToString(",")
}

fun DailyDataEntity.savedGroups(): Set<String> =
    if (savedFields.isNotBlank()) savedFields.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    else if (committed) buildSet {
        if (sampleEntered) add("W")
        if (mortality > 0) add("M")
        if (feedBagsUsed > 0.0 || dayNumber == 0) add("F")
    }
    else emptySet()

/**
 * One thing that happened on the farm (v58): the event log kept beside the day rows. [happenedAt] is when it happened at
 * the farm, [enteredAt] when it was put into the app — a lifting entered the next morning keeps its evening. [newValues] and
 * [oldValues] are the event's new and old values (JSON, column → text). Never changed once written; [sent] once the sheet's
 * Events tab has it.
 */
@Entity(tableName = "flock_events")
data class FlockEventEntity(
    @PrimaryKey val id: String,
    val spreadsheetId: String,
    val flockId: String,
    val day: Int,
    val kind: String,
    val happenedAt: Long,
    val enteredAt: Long,
    val enteredBy: String,
    val touches: String = "",
    val newValues: String = "",
    val oldValues: String = "",
    val sent: Boolean = false
)

/**
 * One row of the sheet's Sensors tab (v66): the farm controller's readings for one of its cycles (about every 2 minutes),
 * written by the desktop uploader (poultry-rs485/tools/flockit_sheets.py); the app only reads them. A row with a
 * [status] other than "ok" / "partial" marks the connection: "offline" (the board could not be reached), "silent" (the
 * controller sent nothing), "gap" (history the board no longer had), "resumed", "board reboot", "board renumbered".
 * [running]: the controller's own flag, 0 = running, 1 = stopped. [temps]: T1..T8 joined by ";" (blank: no sensor).
 * [gpsTemp] / [gpsRh]: the outside air at the farm's location at that moment (weather service), beside the house's.
 */
@Entity(tableName = "sensor_readings", primaryKeys = ["spreadsheetId", "epoch", "status"])
data class SensorReadingEntity(
    val spreadsheetId: String,
    /** unix seconds */
    val epoch: Long,
    val status: String,
    val seq: Long? = null,
    val fresh: String = "",
    val note: String = "",
    val flockId: String = "",
    val flockDay: Int? = null,
    val avgTemp: Double? = null,
    val targetTemp: Double? = null,
    val feltTemp: Double? = null,
    val chill: Double? = null,
    val humidity: Double? = null,
    val targetHum: Double? = null,
    val heaterOn: Int? = null,
    val heaters: String = "",
    val ventLevel: Int? = null,
    val onSec: Int? = null,
    val cycleSec: Int? = null,
    val airM3h: Double? = null,
    val age: Int? = null,
    val birds: Int? = null,
    val placed: Int? = null,
    val running: Int? = null,
    val fans: String = "",
    val light: String = "",
    /** v75: the cooling pads on ("1 2"), "-" none on, "" not sent */
    val pads: String = "",
    val tempAlarm: Int? = null,
    val temps: String = "",
    val pressure: Double? = null,
    val gpsTemp: Double? = null,
    val gpsRh: Double? = null,
    val gpsAt: String = "",
    val gpsSource: String = "",
    /** the row's number in the tab when it was read (to read on from there) */
    val sheetRow: Int = 0
) {
    /** A controller reading (not a connection mark). */
    val isReading: Boolean get() = status == "ok" || status == "partial"
}
