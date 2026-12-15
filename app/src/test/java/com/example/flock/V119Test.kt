package com.example.flock

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.flock.data.DailyDataEntity
import com.example.flock.data.FlockDatabase
import com.example.flock.data.FlockRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** v119: the weighing has its own time, apart from the day's other entries; weights can be entered or updated later. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V119Test {
    private val sid = "S"

    @Test fun theWeighingKeepsItsOwnTime() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(ctx, FlockDatabase::class.java).allowMainThreadQueries().build()
        val repo = FlockRepository(db)
        val dao = db.dailyDataDao()
        val zone = java.time.ZoneId.of("Asia/Kolkata")
        val start = java.time.LocalDate.now(zone).minusDays(20)
        db.flockDao().insertFlock(com.example.flock.data.FlockEntity(spreadsheetId = sid, flockId = "F1", name = "T", startDate = start.toString(), birdsPlaced = 5000, harvestAge = 0))
        dao.insertDailyData((0..20).map { d -> DailyDataEntity(spreadsheetId = sid, flockId = "F1", dayNumber = d, date = start.plusDays(d.toLong()).toString()) })
        fun at(h: Int, m: Int) = start.plusDays(12).atTime(h, m).atZone(zone).toInstant().toEpochMilli()

        // the morning: deaths and feed, no weights yet
        repo.saveDayEntry(sid, "F1", 12, "a@b", setOf("M"), at(7, 0)) { it.copy(mortality = 3) }.getOrThrow()
        assertEquals(0L, dao.getDayEntry(sid, "F1", 12)!!.weighedAt)
        // the evening: the weights alone, at 18:30; the morning's entries stay
        repo.saveDayEntry(sid, "F1", 12, "a@b", emptySet(), at(18, 30), weighAt = at(18, 30)) { it.copy(w1 = 6000.0, n1 = 10) }.getOrThrow()
        dao.getDayEntry(sid, "F1", 12)!!.let { assertEquals(at(18, 30), it.weighedAt); assertEquals(3, it.mortality); assertEquals(6000.0, it.w1!!, 0.0) }
        // one save, two times: the deaths at 19:00, the weighing at 18:30
        repo.saveDayEntry(sid, "F1", 12, "a@b", setOf("M"), at(19, 0), weighAt = at(18, 30)) { it.copy(mortality = 4, w1 = 6100.0) }.getOrThrow()
        dao.getDayEntry(sid, "F1", 12)!!.let { assertEquals(at(18, 30), it.weighedAt); assertEquals(6100.0, it.w1!!, 0.0) }
        // the weighing's time corrected alone (same weights): moved
        repo.saveDayEntry(sid, "F1", 12, "a@b", emptySet(), at(18, 0), weighAt = at(18, 0)) { it }.getOrThrow()
        assertEquals(at(18, 0), dao.getDayEntry(sid, "F1", 12)!!.weighedAt)
        // the others saved again without a weighing time: the weighing's stays
        repo.saveDayEntry(sid, "F1", 12, "a@b", setOf("M"), at(20, 0)) { it.copy(mortality = 5) }.getOrThrow()
        assertEquals(at(18, 0), dao.getDayEntry(sid, "F1", 12)!!.weighedAt)
        // the event log: the weighing happened at its own time
        org.junit.Assert.assertTrue(db.flockEventDao().events(sid, "F1").any { it.kind == "weighing" && it.happenedAt == at(18, 30) })
        db.close()
    }
}
