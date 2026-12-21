package com.example.flock.notify

import android.content.Context
import com.example.flock.data.FlockDatabase
import com.example.flock.domain.FarmChecks
import com.example.flock.ui.screens.OutputData

/**
 * v86: the checks sent to the phone — after the day's entry is saved (weight, mortality, feed, and what is due by age
 * today) and once at midday (air, litter, gas, and what is due by age and not yet done). Only the important ones.
 */
object CheckNotify {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("flockit_checks", Context.MODE_PRIVATE)

    /** the day's numbers for the farm's running flock (its last day up to today) */
    suspend fun dataFor(db: FlockDatabase, sid: String, flockId: String? = null, day: Int? = null): OutputData? {
        val farm = db.farmDao().getFarm(sid) ?: return null
        val flocks = db.flockDao().getAllFlocksList(sid).filter { !it.deleted }
        val f = flocks.firstOrNull { it.flockId == flockId } ?: flocks.filter { it.status != "closed" }.maxByOrNull { it.startDate } ?: return null
        val rows = db.dailyDataDao().getDailyDataList(sid, f.flockId).sortedBy { it.dayNumber }
        val today = java.time.LocalDate.now().toString()
        val row = (day?.let { d -> rows.firstOrNull { it.dayNumber == d } }) ?: rows.filter { it.date <= today }.maxByOrNull { it.dayNumber } ?: return null
        val types = db.feedTypeDao().getFeedTypes(sid)
        val past = flocks.filter { it.flockId != f.flockId && it.startDate < f.startDate }.map { p ->
            com.example.flock.data.FlockCalc.feedPast(p, farm, db.dailyDataDao().getDailyDataList(sid, p.flockId), types.associate { it.code to it.bagKg }) }
        return OutputData(f, farm, row, rows, types, null, emptyList(), true, feedPast = past.filter { it.days.isNotEmpty() })
    }

    /**
     * v140: the running flock's day as the Output page works it out — the house from the controller, the farm's own pick of feedings, today's
     * row made (not saved) when nothing is entered yet. Null: no running flock, or today is past its days.
     */
    suspend fun liveData(ctx: Context, db: FlockDatabase, sid: String, readings: List<com.example.flock.data.SensorReadingEntity>, events: List<com.example.flock.data.FlockEventEntity> = emptyList(),
                         today: java.time.LocalDate? = null): OutputData? {
        val farm = db.farmDao().getFarm(sid) ?: return null
        val flocks = db.flockDao().getAllFlocksList(sid).filter { !it.deleted }
        val f = flocks.filter { it.status != "closed" }.maxByOrNull { it.startDate } ?: return null
        val zone = com.example.flock.data.FlockCalc.zoneOf(farm); val date = today ?: java.time.LocalDate.now(zone)
        val day = java.time.temporal.ChronoUnit.DAYS.between(java.time.LocalDate.parse(f.startDate), date).toInt()
        if (day < 0 || day > com.example.flock.engine.PhysiologicalEngine.MAX_FLOCK_DAY) return null
        val kept = db.dailyDataDao().getDailyDataList(sid, f.flockId).sortedBy { it.dayNumber }
        val types = db.feedTypeDao().getFeedTypes(sid); val kg = types.associate { it.code to it.bagKg }
        val rows = if (kept.any { it.dayNumber == day }) kept else com.example.flock.data.FlockCalc.compute(f, farm, db.configDao().getConfig(sid) ?: com.example.flock.data.ConfigEntity(spreadsheetId = sid),
            (kept + com.example.flock.data.DailyDataEntity(spreadsheetId = sid, flockId = f.flockId, dayNumber = day, date = date.toString())).sortedBy { it.dayNumber }, kg)
        val house = com.example.flock.domain.HouseDay.of(com.example.flock.ui.screens.readingsOfBatch(readings, f.flockId).first.mapNotNull { r ->
            r.avgTemp?.takeIf { r.isReading }?.let { t -> com.example.flock.domain.HouseDay.Reading(r.epoch, t, r.humidity, r.gpsTemp, r.targetTemp, com.example.flock.ui.screens.fanShareOf(r, farm.fanCount)) } }, date, zone)
        val past = flocks.filter { it.flockId != f.flockId && it.startDate < f.startDate }.map { p -> com.example.flock.data.FlockCalc.feedPast(p, farm, db.dailyDataDao().getDailyDataList(sid, p.flockId), kg) }
        return OutputData(f, farm, rows.first { it.dayNumber == day }, rows, types, null, emptyList(), true, feedChoice = com.example.flock.network.ViewPrefs.feedChoice(ctx, f.flockId),
            houseDay = house, feedPast = past.filter { it.days.isNotEmpty() }, events = events)
    }

    /** v138: the hours from the midnight of [date] to now; null: not today's or yesterday's row */
    fun hoursInto(date: String, now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Double? =
        runCatching { java.time.Duration.between(java.time.LocalDate.parse(date).atStartOfDay(), now).toMinutes() / 60.0 }.getOrNull()?.takeIf { it >= 0 && it < 48 }

    /** the lines a notification carries: the checks due at [w] and, by age, those not done */
    fun lines(ctx: Context, d: OutputData, w: FarmChecks.When): List<String> {
        d.flock?.flockId ?: return emptyList()
        // v132: the important alerts only — the checks by age are no longer asked
        return FarmChecks.due(d.checksAll, w).filter { it.whenDue != FarmChecks.When.AGE }.map { c ->
            c.name + " · " + c.act + (c.value?.let { v -> " (" + String.format(java.util.Locale.US, "%.${c.dec}f", v) + (if (c.unit.isNotEmpty()) " " + c.unit else "") + ")" } ?: "")
        }
    }

    fun post(ctx: Context, sid: String, farmName: String, d: OutputData, w: FarmChecks.When) {
        if (!HerePrefs.alerts(ctx, d.flock?.flockId)) return     // v123: this phone's alerts off for the flock
        val ls = lines(ctx, d, w)
        if (ls.isEmpty()) return
        val title = farmName + " · day " + d.day + " · " + (if (w == FarmChecks.When.MIDDAY) "midday check" else "after the entry")
        FarmAlarmNotify.alert(ctx, FarmAlarmNotify.idOf(sid, "checks_" + w.name), FarmAlarms.Alarm("checks", title, ls.joinToString("\n")))
    }

    /** after the day's entry is saved */
    suspend fun afterEntry(ctx: Context, sid: String, flockId: String, day: Int) {
        val db = FlockDatabase.getDatabase(ctx.applicationContext, kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO))
        val d = runCatching { dataFor(db, sid, flockId, day) }.getOrNull() ?: return
        val name = db.farmRegistryDao().getFarm(sid)?.farmName ?: d.farm.farmName
        post(ctx, sid, name, d, FarmChecks.When.AFTER_ENTRY)
    }

    /** the midday check: once a day between 12:00 and 14:00 */
    fun middayDue(ctx: Context, sid: String, now: java.time.LocalDateTime = java.time.LocalDateTime.now()): Boolean =
        now.hour in 12..13 && prefs(ctx).getString("midday|$sid", "") != now.toLocalDate().toString()

    fun middayDone(ctx: Context, sid: String, now: java.time.LocalDate = java.time.LocalDate.now()) =
        prefs(ctx).edit().putString("midday|$sid", now.toString()).apply()
}
