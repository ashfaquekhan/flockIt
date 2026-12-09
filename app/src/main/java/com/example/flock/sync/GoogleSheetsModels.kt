package com.example.flock.sync

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CreateSpreadsheetRequest(
    val properties: SpreadsheetProperties? = null,
    val sheets: List<Sheet>? = null
)

@JsonClass(generateAdapter = true)
data class SpreadsheetProperties(
    val title: String
)

@JsonClass(generateAdapter = true)
data class Sheet(
    val properties: SheetProperties
)

@JsonClass(generateAdapter = true)
data class SheetProperties(
    val sheetId: Int? = null,
    val title: String,
    val index: Int? = null,
    val gridProperties: GridProperties? = null
)

@JsonClass(generateAdapter = true)
data class GridProperties(
    val rowCount: Int? = 100,
    val columnCount: Int? = 80,
    val frozenRowCount: Int? = 1
)

@JsonClass(generateAdapter = true)
data class SpreadsheetResponse(
    val spreadsheetId: String,
    val properties: SpreadsheetProperties? = null,
    val sheets: List<Sheet>? = null
)

@JsonClass(generateAdapter = true)
data class BatchGetValuesResponse(
    val spreadsheetId: String,
    val valueRanges: List<ValueRange>? = null
)

@JsonClass(generateAdapter = true)
data class ValueRange(
    val range: String,
    val majorDimension: String? = "ROWS",
    val values: List<List<Any>>? = null
)

@JsonClass(generateAdapter = true)
data class BatchUpdateValuesRequest(
    val valueInputOption: String = "USER_ENTERED",
    val data: List<ValueRange>
)

@JsonClass(generateAdapter = true)
data class BatchUpdateValuesResponse(
    val spreadsheetId: String,
    val totalUpdatedRows: Int? = null,
    val totalUpdatedColumns: Int? = null,
    val totalUpdatedCells: Int? = null
)

@JsonClass(generateAdapter = true)
data class DriveFileListResponse(
    val files: List<DriveFile>? = null,
    val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class DriveFile(
    val id: String,
    val name: String,
    val mimeType: String? = null,
    val modifiedTime: String? = null,
    val owners: List<DriveUser>? = null,
    val appProperties: Map<String, String>? = null,
    val capabilities: DriveCapabilities? = null
)

/** What the signed-in user may do with a file (only canEdit is asked for). */
@JsonClass(generateAdapter = true)
data class DriveCapabilities(
    val canEdit: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class DriveUser(
    val displayName: String? = null,
    val emailAddress: String? = null
)

@JsonClass(generateAdapter = true)
data class CreatePermissionRequest(
    val role: String, // "writer" or "reader"
    val type: String = "user",
    val emailAddress: String
)

@JsonClass(generateAdapter = true)
data class PermissionResponse(
    val id: String,
    val role: String? = null,
    val type: String? = null,
    val emailAddress: String? = null
)

@JsonClass(generateAdapter = true)
data class AppendValuesResponse(
    val spreadsheetId: String? = null,
    val tableRange: String? = null,
    val updates: UpdateValuesSummary? = null
)

@JsonClass(generateAdapter = true)
data class UpdateValuesSummary(
    val updatedRange: String? = null,
    val updatedRows: Int? = null,
    val updatedColumns: Int? = null,
    val updatedCells: Int? = null
)

@JsonClass(generateAdapter = true)
data class CreateDriveFileRequest(
    val name: String,
    val mimeType: String,
    val parents: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class CopyFileRequest(
    val name: String,
    // Tags a copy as a FlockIt backup of a given farm so discovery never imports it as a farm.
    val appProperties: Map<String, String>? = null
)

/** Drive metadata PATCH body (only non-null fields are sent). */
@JsonClass(generateAdapter = true)
data class DriveFileUpdate(
    val trashed: Boolean? = null,
    val appProperties: Map<String, String>? = null,
    val name: String? = null
)

/** spreadsheets.batchUpdate — structural requests (only grid growth is used). */
@JsonClass(generateAdapter = true)
data class BatchUpdateSpreadsheetRequest(
    val requests: List<SheetRequest>
)

@JsonClass(generateAdapter = true)
data class SheetRequest(
    val appendDimension: AppendDimensionRequest? = null,
    val addSheet: AddSheetRequest? = null
)

/** Adds a missing tab (older farm files lack some). */
@JsonClass(generateAdapter = true)
data class AddSheetRequest(
    val properties: SheetProperties
)

/** values:batchClear — empties the given A1 ranges (formatting stays). */
@JsonClass(generateAdapter = true)
data class BatchClearValuesRequest(
    val ranges: List<String>
)

@JsonClass(generateAdapter = true)
data class AppendDimensionRequest(
    val sheetId: Int,
    val dimension: String, // "ROWS" | "COLUMNS"
    val length: Int
)

data class ActivityLogItem(
    val timestamp: String,
    val userEmail: String,
    val action: String,
    val details: String
)

// ---- appDataFolder index (per-user, cross-device control plane) ----
@JsonClass(generateAdapter = true)
data class FlockItIndex(
    val version: Int = 1,
    val farms: List<IndexFarm> = emptyList()
)

@JsonClass(generateAdapter = true)
data class IndexFarm(
    val spreadsheetId: String,
    val name: String,
    val role: String = "owner",   // "owner" | "editor" | "viewer"
    val deleted: Boolean = false
)
