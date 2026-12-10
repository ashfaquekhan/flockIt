package com.example.flock

import com.example.flock.sync.FarmCheck
import com.example.flock.sync.FarmVerdict
import org.junit.Assert.assertEquals
import org.junit.Test

/** v87: with the Sheets read quota used up, the Drive name decides: no "FlockIt" in it and no flock here is no farm. */
class V87Test {
    @Test fun theNameDecidesWhenTheSheetCantBeRead() {
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.byName("Untitled spreadsheet", false))
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.byName("vim_cheatSheet", false))
        assertEquals(FarmVerdict.UNKNOWN, FarmCheck.byName("FlockIt - KGF", false))
        assertEquals(FarmVerdict.UNKNOWN, FarmCheck.byName("my renamed farm", true))
        assertEquals(FarmVerdict.UNKNOWN, FarmCheck.byName(null, false))
        // copies stay no farm whatever the name
        assertEquals(FarmVerdict.NOT_FARM, FarmCheck.verdict(FarmCheck.SHEET_MIME, null, "FlockIt backup KGF", emptyMap(), null))
    }
}
