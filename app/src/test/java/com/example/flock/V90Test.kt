package com.example.flock

import com.example.flock.sync.FarmCheck
import com.example.flock.sync.FarmVerdict
import com.example.flock.sync.RetryInterceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v90: read-limit refusals are not asked again within seconds; a sheet with no FlockIt name and no batch here is no farm. */
class V90Test {
    private fun client(answers: MutableList<Int>, calls: IntArray) = OkHttpClient.Builder()
        .addInterceptor(RetryInterceptor(sleep = {}))
        .addInterceptor { c -> calls[0]++
            Response.Builder().request(c.request()).protocol(Protocol.HTTP_1_1).code(answers.removeAt(0)).message("m").body("{}".toResponseBody(null)).build() }
        .build()

    @Test fun readLimitNotRetried() {
        val batchGet = Request.Builder().url("https://sheets.googleapis.com/v4/spreadsheets/S/values:batchGet?ranges=A1").build()
        val get = Request.Builder().url("https://sheets.googleapis.com/v4/spreadsheets/S").build()
        val write = Request.Builder().url("https://sheets.googleapis.com/v4/spreadsheets/S/values:batchUpdate").post("{}".toRequestBody(null)).build()
        assertTrue(RetryInterceptor.sheetsRead(batchGet)); assertTrue(RetryInterceptor.sheetsRead(get)); assertFalse(RetryInterceptor.sheetsRead(write))
        var n = IntArray(1)
        assertEquals(429, client(mutableListOf(429, 200), n).newCall(batchGet).execute().code); assertEquals(1, n[0])
        n = IntArray(1)
        assertEquals(200, client(mutableListOf(429, 200), n).newCall(write).execute().code); assertEquals(2, n[0])
        n = IntArray(1)   // busy (503) reads are still asked again
        assertEquals(200, client(mutableListOf(503, 200), n).newCall(batchGet).execute().code); assertEquals(2, n[0])
    }

    @Test fun strayByName() {
        listOf("KGF", "layout", "Untitled spreadsheet", "INBP Guest List", "Broiler_Master_Management")
            .forEach { assertEquals(it, FarmVerdict.NOT_FARM, FarmCheck.byName(it, false)) }
        assertEquals(FarmVerdict.UNKNOWN, FarmCheck.byName("FlockIt - Maa Tarini", false))
        assertEquals(FarmVerdict.UNKNOWN, FarmCheck.byName("Maa Tarini", true))
    }
}
