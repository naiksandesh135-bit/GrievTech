package com.grievtech.app.data.model

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class TrackingContractTest {
    private val json = Json { ignoreUnknownKeys = true }
    @Test fun unknownTrackingIdReturnsNull() {
        assertNull(json.decodeFromString<TrackResponse>("""{"result":null}""").result)
    }
    @Test fun groupedTrackingIncludesActualHistory() {
        val response = json.decodeFromString<TrackResponse>("""{"result":{"tracking_id":"GT-123456","category":"Streetlight","status":"In Progress","report_count":3,"grouped":true,"history":[{"status":"Submitted","at":"2026-11-01T12:00:00Z"},{"status":"In Progress","note":null}]}}""")
        val result = requireNotNull(response.result)
        assertEquals(Category.STREETLIGHTS, result.category)
        assertEquals(ComplaintStatus.IN_PROGRESS, result.status)
        assertEquals(3, result.reportCount)
        assertTrue(result.grouped)
        assertEquals(2, result.history.size)
        assertNull(result.mediaUrl)
    }
}
