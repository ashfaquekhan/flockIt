package com.example.flock.graph

import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FlockEventEntity
import com.example.flock.sync.SheetSchema
import org.json.JSONObject

/**
 * What can happen on the farm (v58). Each kind names the properties it changes ([changes], keys of
 * [FlockGraph.props]) and the things it touches ([touches]).
 */
enum class EventKind(val key: String, val label: String, val changes: List<String>, val touches: List<String>) {
    PLACED("placed", "Chicks placed", listOf("placed"), listOf("flock", "house")),
    WEIGHING("weighing", "Weighing", listOf("samples", "singles"), listOf("flock", "floor")),
    DEATHS("deaths", "Deaths counted", listOf("deaths"), listOf("flock")),
    CULLS("culls", "Culls", listOf("culls"), listOf("flock")),
    FEED_USED("feed_used", "Feed used", listOf("feedUsed"), listOf("flock", "godown")),
    FEED_RECEIVED("feed_received", "Feed received", listOf("received"), listOf("godown", "trucks")),
    FEEDING("feeding", "Feeding poured", listOf("pansFilled"), listOf("feederLines", "pans")),
    LIFTING("lifting", "Lifting", listOf("lifted", "liftedKg", "liftTime"), listOf("flock", "trucks")),
    BARRICADES("barricades", "Barricades moved", listOf("barricades"), listOf("barricades", "floor")),
    WEATHER("weather", "Weather kept", listOf("outTemp", "outRh"), listOf("house")),
    READING("reading", "House reading", listOf("sensors"), listOf("house")),
    NOTES("notes", "Notes", emptyList(), listOf("flock")),
    // v140: asked when a feeding lasted longer; any new kind needs only its line here (the log and the sheet take it as it is)
    SLOW_FEED("slow_feed", "Feed lasted longer", listOf("feedLasts"), listOf("flock", "pans")),
    MEDICINE("medicine", "Medicine given", listOf("medicine"), listOf("flock", "drinkerLines")),
    ROUTINE("routine", "Routine changed", listOf("routine"), listOf("flock")),
    WATER_CHECK("water_check", "Water checked", listOf("waterOk"), listOf("drinkerLines")),
    DIESEL("diesel", "Diesel used", emptyList(), listOf("house")),
    SETTINGS("settings", "Farm settings", listOf("house", "feederLines", "pans", "drinkerLines", "nipples", "fans", "pads", "tank"), listOf("house"));

    /** The event kind's point in the property graph. */
    val nodeKey: String get() = "ev:$key"

    companion object {
        fun of(key: String): EventKind? = values().firstOrNull { it.key == key }

        /** Which kind of event a changed day column (normalised name, see [SheetSchema.norm]) belongs to; null: none. */
        fun ofColumn(c: String): EventKind? = when {
            SheetSchema.isWeightColumn(c) || c == "locations" || c == "weighedat" -> WEIGHING
            c == "mortality" -> DEATHS
            c == "lameseparated" -> CULLS
            c == "feedbagsused" || c == "feedusedtype" || c == "feedusedbreakdown" || (c.startsWith("used") && c != "updatedat" && c != "updatedby") -> FEED_USED
            c.startsWith("feedrecb") || c.startsWith("feedtypeb") -> FEED_RECEIVED
            c == "birdslifted" || c == "weightlifted" || c == "liftedat" || c == "liftlaps" -> LIFTING
            c == "penstartft" || c == "broodinglength" || c == "pensidestartft" || c == "pensideendft" -> BARRICADES
            c == "feedings" || c == "feedloadedat" || c == "pansemptyat" -> FEEDING
            c == "notes" -> NOTES
            c == "dieselcansused" -> DIESEL
            c.startsWith("outtemp") || c.startsWith("outrh") -> WEATHER
            c in READINGS -> READING
            else -> null
        }

        private val READINGS = setOf("waterl", "watertempc", "waterph", "feedmoisturepct", "measuredco2", "measurednh3", "measuredo2",
            "measuredpressure", "measuredairspeed", "padwetmin", "paddrymin", "luxperft2", "actualfans", "actualfantime")
    }
}

/** The event log: what a save changed, as events with their two times (when it happened, when it was entered). */
object FlockEvents {

    /**
     * The events in one save of a day row: the changed columns [cols] (normalised) grouped by kind, each with its new and
     * old values. When it happened: the weighing's time for a weighing, the lifting's for a lifting, the feeding's for a
     * feeding, else [at] (the time picked for the entries) or [now].
     */
    fun fromSave(before: DailyDataEntity, after: DailyDataEntity, cols: Set<String>, by: String, now: Long, at: Long? = null,
                 feedingAt: Long? = null): List<FlockEventEntity> {
        if (cols.isEmpty()) return emptyList()
        val a = SheetSchema.dayValues(after); val b = SheetSchema.dayValues(before)
        return cols.groupBy { EventKind.ofColumn(it) }.mapNotNull { (kind, cs0) ->
            kind ?: return@mapNotNull null
            // v125: a weighing is kept whole — every sample and its time, not only what changed — so each weighing of a day (they
            // may be several) stands on its own in the log, for the feed–weight relation later
            val cs = if (kind == EventKind.WEIGHING) (cs0 + (a.keys + b.keys).filter { (SheetSchema.isWeightColumn(it) || it == "locations" || it == "weighedat") &&
                (SheetSchema.cellText(a[it]).isNotBlank() || SheetSchema.cellText(b[it]).isNotBlank()) }).distinct() else cs0
            val happened = when (kind) {
                EventKind.WEIGHING -> after.weighedAt.takeIf { it > 0 } ?: at ?: now
                EventKind.LIFTING -> after.liftedAt.takeIf { it > 0 } ?: at ?: now
                EventKind.FEEDING -> feedingAt ?: at ?: now
                else -> at ?: now
            }
            FlockEventEntity(
                id = java.util.UUID.randomUUID().toString(), spreadsheetId = after.spreadsheetId, flockId = after.flockId,
                day = after.dayNumber, kind = kind.key, happenedAt = happened, enteredAt = now, enteredBy = by,
                touches = kind.touches.joinToString(","),
                newValues = json(cs.sorted().associateWith { SheetSchema.cellText(a[it]) }),
                oldValues = json(cs.sorted().associateWith { SheetSchema.cellText(b[it]) }))
        }.sortedBy { it.kind }
    }

    /** One event not tied to a day row's columns (chicks placed, farm settings changed). */
    fun single(kind: EventKind, sid: String, flockId: String, day: Int, by: String, now: Long, values: Map<String, String>,
               before: Map<String, String> = emptyMap(), happenedAt: Long = now) = FlockEventEntity(
        id = java.util.UUID.randomUUID().toString(), spreadsheetId = sid, flockId = flockId, day = day, kind = kind.key,
        happenedAt = happenedAt, enteredAt = now, enteredBy = by, touches = kind.touches.joinToString(","),
        newValues = json(values), oldValues = json(before))

    /** v140: the farm's answer on a feeding that lasted longer, as events: the question with all its answers, and each thing that was so */
    fun slowAnswer(f: com.example.flock.domain.SlowFeed.Found, a: com.example.flock.domain.SlowFeed.Answer, seen: List<String>, sid: String, flockId: String, by: String, now: Long,
                   medicineAtMs: Long? = null): List<FlockEventEntity> {
        fun yn(b: Boolean) = if (b) "yes" else "no"
        fun h(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
        val med = if (!a.medicine) emptyMap() else mapOf("medicineAt" to a.medicineAt, "medicineName" to a.medicineName.trim()).filterValues { it.isNotBlank() }
        return listOfNotNull(
            single(EventKind.SLOW_FEED, sid, flockId, f.day, by, now, mapOf("feeding" to f.time, "lastedH" to h(f.tookH), "expectedH" to h(f.expectedH),
                "medicine" to yn(a.medicine), "routine" to yn(a.routine), "waterOk" to yn(a.waterOk)) + med + (if (seen.isEmpty()) emptyMap() else mapOf("appSaw" to seen.joinToString("; ")))),
            if (a.medicine) single(EventKind.MEDICINE, sid, flockId, f.day, by, now, mapOf("given" to "yes") + med, happenedAt = medicineAtMs ?: now) else null,
            if (a.routine) single(EventKind.ROUTINE, sid, flockId, f.day, by, now, mapOf("changed" to "yes")) else null,
            if (!a.waterOk) single(EventKind.WATER_CHECK, sid, flockId, f.day, by, now, mapOf("ok" to "no")) else null)
    }
    fun slowAnswered(events: List<FlockEventEntity>, f: com.example.flock.domain.SlowFeed.Found): Boolean =
        events.any { it.kind == EventKind.SLOW_FEED.key && it.day == f.day && map(it.newValues)["feeding"] == f.time }
    /** v140: whether a kind happened on [day] or the [back] days before it */
    fun lately(events: List<FlockEventEntity>, kind: EventKind, day: Int, back: Int): Boolean = events.any { it.kind == kind.key && it.day in (day - back)..day }

    /** v125: one weighing of a day as kept in the log: when, the birds weighed and their average (g) */
    data class Weighing(val at: Long, val birds: Int, val avgG: Double, val enteredAt: Long)

    /** v125: every weighing of day [day], oldest first, from the log (each WEIGHING event holds the whole weighing) */
    fun weighings(events: List<FlockEventEntity>, day: Int): List<Weighing> = events.filter { it.day == day && it.kind == EventKind.WEIGHING.key }
        .mapNotNull { e -> val v = map(e.newValues)
            var g = 0.0; var n = 0
            for (i in 1..40) { val w = v["w$i"]?.toDoubleOrNull() ?: continue; val c = v["n$i"]?.toDoubleOrNull()?.toInt() ?: continue
                if (w > 0 && c > 0) { g += w; n += c } }
            val singles = v["individualweights"].orEmpty().split(",", ";", " ").mapNotNull { it.trim().toDoubleOrNull() }.filter { it > 0 }
            g += singles.sum(); n += singles.size
            if (n > 0) Weighing(e.happenedAt, n, g / n, e.enteredAt) else null }
        .sortedWith(compareBy({ it.at }, { it.enteredAt }))

    fun json(m: Map<String, String>): String = JSONObject().apply { m.forEach { (k, v) -> put(k, v) } }.toString()
    fun map(s: String): Map<String, String> = try {
        if (s.isBlank()) emptyMap() else JSONObject(s).let { o -> o.keys().asSequence().associateWith { o.optString(it, "") } }
    } catch (e: Exception) { emptyMap() }

    /** A short line of what an event set: "Deaths 4 (was 3)", "W1 6000 · N1 10". */
    fun summary(e: FlockEventEntity, max: Int = 4): String {
        val now = map(e.newValues); val was = map(e.oldValues)
        return now.entries.filter { it.value.isNotBlank() || was[it.key]?.isNotBlank() == true }.take(max).joinToString(" · ") { (k, v) ->
            val label = SheetSchema.columnLabel(k)
            val old = was[k]
            label + " " + v.ifBlank { "cleared" } + if (!old.isNullOrBlank() && old != v) " (was $old)" else ""
        } + if (now.size > max) " …" else ""
    }
}
