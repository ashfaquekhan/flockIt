package com.example.flock.notify

import com.example.flock.data.FlockEventEntity
import com.example.flock.data.SensorReadingEntity
import com.example.flock.domain.HouseDay
import com.example.flock.ui.screens.OutputData
import kotlin.math.abs

/**
 * v140: every quiet notice the farm watch gives, one [Rule] each. To add one, write a function from [Facts] to a notice (or null) and put
 * it in [ALL]: the watch runs the list each minute, says each at most once in its [Rule.repeatMs], with this phone's alerts switch.
 * (The loud alarms are [FarmAlarms.evaluate].)
 */
object FarmNotices {
    /**
     * What the rules may look at. [readings]: the last 3 days and today, oldest first. [d]: the flock's day, worked out only when a rule
     * asks for it; [nowH]: hours from the midnight of its day.
     */
    class Facts(val nowS: Long, val readings: List<SensorReadingEntity>, flock: () -> Pair<OutputData, Double>? = { null }, val events: List<FlockEventEntity> = emptyList()) {
        private val f by lazy(flock)
        val d: OutputData? get() = f?.first
        val nowH: Double? get() = f?.second
        val lastHour: List<SensorReadingEntity> by lazy { readings.filter { it.epoch > nowS - 2 * 3600 } }
        /** °C the house runs under its target (the middle of the last 15 minutes); null: too few readings */
        val under: Double? by lazy { FarmAlarms.underTarget(lastHour, nowS) }
    }
    /** [about]: what the notice is for (a feeding …), so the next one is told at once */
    class Notice(val title: String, val text: String, val about: String = "")
    class Rule(val key: String, val repeatMs: Long, /** shown over the lock screen with a sound */ val urgent: Boolean = false, val check: (Facts) -> List<Notice>)

    private fun f1(x: Double) = String.format(java.util.Locale.US, "%.1f", x)
    private fun hm(h: Double): String { val m = ((Math.round(h * 60) % 1440 + 1440) % 1440).toInt(); return String.format("%02d:%02d", m / 60, m % 60) }
    private fun dur(h: Double): String { val m = Math.round(h * 60).toInt(); return if (m < 60) "$m m" else "${m / 60} h ${m % 60} m" }
    private const val HOUR = 3_600_000L

    // ---- colder or hotter than usual at this hour ------------------------------------------------------------------------------------
    /** off the same hour of the last 3 days. The farm's own readings of 8–19 Dec 2026 stray 0.6 °C in the house, 2 °C outside: about twice that. */
    const val HOUSE_OFF_C = 1.5
    const val OUT_OFF_C = 4.0
    private const val DAY_S = 86_400L
    private fun middle(l: List<Double>): Double? = if (l.isEmpty()) null else l.sorted()[l.size / 2]
    /** the mean of [v] at this hour (± 30 min) over the last 3 days; null: fewer than 2 of them read */
    fun usual(r: List<SensorReadingEntity>, nowS: Long, v: (SensorReadingEntity) -> Double?): Double? =
        (1..HouseDay.DAYS_BACK).mapNotNull { k -> r.filter { it.isReading && abs(it.epoch - (nowS - k * DAY_S)) <= 1800 }.mapNotNull(v).takeIf { it.isNotEmpty() }?.average() }
            .takeIf { it.size >= 2 }?.average()
    private fun lately(x: Facts, s: Long, v: (SensorReadingEntity) -> Double?): List<Double> = x.lastHour.filter { it.isReading && it.epoch in (x.nowS - s)..x.nowS }.mapNotNull(v)

    /** the house against its target, so a target going down with age is not "colder" */
    private fun houseOff(x: Facts): List<Notice> {
        val v = { r: SensorReadingEntity -> r.avgTemp?.let { t -> r.targetTemp?.let { t - it } } }
        val now = lately(x, 900, v).takeIf { it.size >= 3 }?.let { middle(it) } ?: return emptyList()
        val was = usual(x.readings, x.nowS, v) ?: return emptyList()
        val t = middle(lately(x, 900) { it.avgTemp }) ?: return emptyList(); val off = now - was
        return if (abs(off) < HOUSE_OFF_C) emptyList() else listOf(Notice(if (off > 0) "House hotter than usual" else "House colder than usual",
            f1(t) + " °C · usual " + f1(t - off) + " at this hour", if (off > 0) "hot" else "cold"))
    }
    private fun outsideOff(x: Facts): List<Notice> {
        val now = middle(lately(x, 1800) { it.gpsTemp }) ?: return emptyList()
        val was = usual(x.readings, x.nowS) { it.gpsTemp } ?: return emptyList(); val off = now - was
        return if (abs(off) < OUT_OFF_C) emptyList() else listOf(Notice(if (off > 0) "Outside hotter than usual" else "Outside colder than usual",
            f1(now) + " °C · usual " + f1(was) + " at this hour", if (off > 0) "hot" else "cold"))
    }

    // ---- time to load ----------------------------------------------------------------------------------------------------------------
    /** a planned hour is told for this long when nothing is entered */
    private const val DUE_FOR_H = 3.0
    /** bags left of the day worth another feeding */
    private const val LEFT_BAGS = 2.0
    private const val LEFT_SHARE = 0.1
    /**
     * The next feeding, once the house is at a good temperature (no warmer than its target and the programme's band): at its planned hour, or
     * sooner when the pans are empty and the day's heat is not still to come. Never while the house is hot: it is told when it has cooled.
     */
    fun load(x: Facts): List<Notice> {
        val over = -(x.under ?: return emptyList())
        val d = x.d ?: return emptyList(); val h = x.nowH ?: return emptyList()
        val feeds = d.daySchedule(d.chosen.feedings).feeds; val k = d.poured.size
        if (over > goodOver(d)) return emptyList()
        // every planned feeding is in, but not the day's bags (one feeding planned, 11 of 31 bags poured): what is left counts as the next one
        val left = d.dayBags - (if (k == 0) 0.0 else d.loadedSum ?: d.dayBags)
        val more = k >= feeds.size || d.allLoaded
        if (more && left < maxOf(LEFT_BAGS, d.dayBags * LEFT_SHARE)) return emptyList()
        val empty = d.emptySince(h); val due = !more && h >= feeds[k] - 1e-6 && h < feeds[k] + DUE_FOR_H
        val heatAhead = (d.noFeed ?: d.warmHours)?.let { h < it.top } == true
        if (!due && (empty == null || heatAhead)) return emptyList()
        return listOf(Notice(if (empty != null) "Pans empty, good time to load" else "Time to load feed",
            "Feeding ${k + 1} · " + f1(if (more) left else d.bagsOf(k, feeds.size)) + " bags · house " + f1((d.houseDay?.getOrNull(h.toInt())?.targetC ?: d.e.tempIdeal) + over) + " °C" +
                (empty?.let { (s, seen) -> " · " + (if (seen) "empty since " else "expected empty ") + hm(s) } ?: ""), "${d.day}|$k"))
    }
    private fun goodOver(d: OutputData): Double = maxOf(0.5, (d.e.tempMax - d.e.tempMin) / 2)

    private fun slow(x: Facts): List<Notice> {
        val d = x.d ?: return emptyList(); val s = d.slowFeed ?: return emptyList()
        return if (com.example.flock.graph.FlockEvents.slowAnswered(x.events, s)) emptyList()
            else listOf(Notice("Feed lasted longer", s.time + " feeding · " + dur(s.tookH) + " · expected " + dur(s.expectedH) + " · open to say why", s.key))
    }
    private fun coolEmpty(x: Facts): List<Notice> = if ((x.under ?: 0.0) < FarmAlarms.COOL_EMPTY_C) emptyList()
        else listOfNotNull(FarmAlarms.coolEmpty(x.lastHour, x.nowS, x.nowH?.let { x.d?.emptySince(it) })?.let { Notice(it.title, it.text) })

    val ALL: List<Rule> = listOf(
        Rule("load", 2 * HOUR, urgent = true, check = ::load),
        Rule("cool_empty", 2 * HOUR, check = ::coolEmpty),
        Rule("house_off", 2 * HOUR, check = ::houseOff),
        Rule("out_off", 4 * HOUR, check = ::outsideOff),
        Rule("out_rise", 2 * HOUR) { x -> FarmAlarms.outsideRise(x.lastHour, x.nowS).map { Notice(it.title, it.text, it.key) } },
        Rule("slow_feed", 24 * HOUR, check = ::slow),
    )

    /** every notice true now with its rule; a rule that fails says nothing and stops no other */
    fun due(x: Facts, rules: List<Rule> = ALL): List<Pair<Rule, Notice>> = rules.flatMap { r -> runCatching { r.check(x) }.getOrDefault(emptyList()).map { r to it } }
}
