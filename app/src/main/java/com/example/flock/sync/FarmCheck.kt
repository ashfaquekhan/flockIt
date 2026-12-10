package com.example.flock.sync

/**
 * v84: whether a Drive file is a FlockIt farm. Only a farm sheet is ever listed as a farm: folders, other files,
 * other spreadsheets, backups and pre-repair snapshots are not. UNKNOWN (offline, no access) changes nothing.
 */
enum class FarmVerdict { FARM, NOT_FARM, UNKNOWN }

object FarmCheck {
    const val SHEET_MIME = "application/vnd.google-apps.spreadsheet"
    private val COPY_KINDS = setOf("backup", "snapshot")

    /**
     * [mime], [appProps], [name]: the Drive file (null when Drive could not be asked); [meta]: its _Meta tab; [tabs]: its
     * tab names (null: the sheet could not be read).
     */
    fun verdict(mime: String?, appProps: Map<String, String>?, name: String?, meta: Map<String, String>, tabs: List<String>?): FarmVerdict {
        if (mime != null && mime != SHEET_MIME) return FarmVerdict.NOT_FARM
        if (appProps?.get("flockitKind") in COPY_KINDS || appProps?.containsKey("flockitBackupOf") == true) return FarmVerdict.NOT_FARM
        if (name != null && (name.startsWith("FlockIt backup") || name.startsWith("FlockIt pre-repair"))) return FarmVerdict.NOT_FARM
        if (meta["role"] in COPY_KINDS) return FarmVerdict.NOT_FARM
        // v91: the old upgrade wrote FlockIt tabs into the user's own sheets ("upgraded from 0"); a FlockIt farm is named
        // "FlockIt - <farm>", so such a sheet without FlockIt in its name is not a farm
        if (mistakenUpgrade(meta) && name != null && !name.contains("FlockIt", ignoreCase = true)) return FarmVerdict.NOT_FARM
        if (meta["app"].equals("FlockIt", ignoreCase = true)) return FarmVerdict.FARM
        tabs ?: return FarmVerdict.UNKNOWN
        return if (tabs.containsAll(listOf("_Meta", "DailyData", "Flocks"))) FarmVerdict.FARM else FarmVerdict.NOT_FARM
    }

    /**
     * v87: when the sheet itself can't be read (the per-minute read quota is used up, which the strays caused): FlockIt
     * names every farm sheet "FlockIt - <farm>", so a spreadsheet whose Drive name lacks "FlockIt" and that holds no flock
     * on this phone is no farm. A farm renamed by hand keeps its flocks here, so it stays; its sheet decides when readable.
     */
    fun byName(name: String?, hasLocalFlocks: Boolean): FarmVerdict = when {
        hasLocalFlocks || name == null -> FarmVerdict.UNKNOWN
        name.contains("FlockIt", ignoreCase = true) -> FarmVerdict.UNKNOWN
        else -> FarmVerdict.NOT_FARM
    }

    /** v91: _Meta written by an upgrade of a sheet that had no FlockIt marker at all */
    fun mistakenUpgrade(meta: Map<String, String>) = upgradedFromZero(meta["upgradedFrom"])

    /** v92: the sheet's number 0 reaches the phone as "0.0" (a number cell read unformatted); v91 compared with "0" and missed */
    fun upgradedFromZero(v: String?) = v?.trim()?.toDoubleOrNull() == 0.0

    /** a Sheets API answer that says the id is not a spreadsheet at all (a folder, a file, gone) */
    fun notASheet(httpCode: Int): Boolean = httpCode == 404 || httpCode == 400
}
