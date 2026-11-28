package com.grievtech.app.data.model

import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.*
import org.junit.Test

class ComplaintInsertTest {
    @Test fun insertOnlyIncludesWritableFields() {
        val payload = Complaint(id = "ignored", trackingId = "GT-123456", reportCount = 9,
            duplicateOf = "ignored", category = Category.STREETLIGHTS, priority = Priority.EMERGENCY,
            mediaType = MediaType.IMAGE, locationSource = "photo_exif", photoGeotagged = true)
            .toInsertPayload("test-owner")
        assertEquals(setOf("user_id", "category", "title", "description", "priority", "latitude",
            "longitude", "address", "media_url", "media_type", "location_source", "photo_geotagged"), payload.keys)
        assertEquals("test-owner", payload.getValue("user_id").jsonPrimitive.content)
        assertEquals("Streetlight", payload.getValue("category").jsonPrimitive.content)
        assertEquals("Emergency", payload.getValue("priority").jsonPrimitive.content)
        assertEquals("image", payload.getValue("media_type").jsonPrimitive.content)
        assertEquals("photo_exif", payload.getValue("location_source").jsonPrimitive.content)
        assertEquals("true", payload.getValue("photo_geotagged").jsonPrimitive.content)
    }
}
