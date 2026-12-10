package com.example.flock

import com.example.flock.sync.FarmCheck
import com.example.flock.sync.FarmVerdict
import com.example.flock.sync.SheetSchema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v91: the app writes its tabs only into FlockIt sheets; sheets the old upgrade turned into "farms" are not farms. */
class V91Test {
    private val SHEET = FarmCheck.SHEET_MIME
    private fun meta(vararg kv: Pair<String, String>) = listOf(listOf<Any?>("Key", "Value")) + kv.map { listOf<Any?>(it.first, it.second) }
    private val flockHdr = listOf<Any?>("flockId", "name")
    private val dayHdr = listOf<Any?>("flockId", "dayNumber")

    @Test fun onlyFlockItFilesAreWritten() {
        // someone's own sheet: no _Meta, no flocks
        assertFalse(SheetSchema.isFlockItFile(SheetSchema.RawFile(titles = setOf("layout"))))
        assertFalse(SheetSchema.isFlockItFile(SheetSchema.RawFile(titles = setOf("Sheet1", "Flocks"), flocks = listOf(listOf("x")))))
        // the old upgrade's mark, nothing in it
        assertFalse(SheetSchema.isFlockItFile(SheetSchema.RawFile(titles = setOf("layout", "_Meta", "Flocks", "DailyData"),
            meta = meta("app" to "FlockIt", "upgradedFrom" to "0.0"), flocks = listOf(flockHdr), days = listOf(dayHdr))))
        // the real farm (upgraded from 12, flocks and days)
        assertTrue(SheetSchema.isFlockItFile(SheetSchema.RawFile(titles = setOf("_Meta", "Flocks", "DailyData"),
            meta = meta("app" to "FlockIt", "upgradedFrom" to "12.0"), flocks = listOf(flockHdr, listOf("f1", "Nov")), days = listOf(dayHdr, listOf("f1", 1)))))
        // a new farm (no upgrade mark, no flock yet)
        assertTrue(SheetSchema.isFlockItFile(SheetSchema.RawFile(titles = setOf("_Meta"), meta = meta("app" to "FlockIt"))))
        // a farm from before _Meta: its own flocks
        assertTrue(SheetSchema.isFlockItFile(SheetSchema.RawFile(titles = setOf("Flocks", "DailyData"), flocks = listOf(flockHdr, listOf("f1", "A")))))
    }

    @Test fun mistakenUpgradeIsNoFarm() {
        val m = mapOf("app" to "FlockIt", "upgradedFrom" to "0.0", "role" to "primary")   // as the phone reads the number 0
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict(SHEET, null, "layout", m + ("upgradedFrom" to "0"), null))
        listOf("layout", "vim_cheatSheet", "INBP Guest List", "Diesel_GenSet_Log")
            .forEach { assertEquals(it, FarmVerdict.NOT_FARM, FarmCheck.verdict(SHEET, null, it, m, null)) }
        assertEquals(FarmVerdict.FARM, FarmCheck.verdict(SHEET, null, "FlockIt - KGF", m + ("upgradedFrom" to "12.0"), null))
        assertEquals(FarmVerdict.FARM, FarmCheck.verdict(SHEET, null, "FlockIt - Old farm", m, null))
        assertEquals(FarmVerdict.FARM, FarmCheck.verdict(SHEET, null, "Renamed farm", m - "upgradedFrom", null))
    }
}
