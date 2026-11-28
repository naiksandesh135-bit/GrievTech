package com.grievtech.app.data.model

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Only client-writable fields; status, IDs, timestamps and grouping are database-owned. */
internal fun Complaint.toInsertPayload(ownerId: String): JsonObject = buildJsonObject {
    put("user_id", ownerId)
    put("category", category.dbValue)
    put("title", title)
    put("description", description)
    put("priority", priority.value)
    put("latitude", latitude)
    put("longitude", longitude)
    put("address", address)
    put("media_url", mediaUrl)
    put("media_type", mediaType?.value)
    put("location_source", locationSource)
    put("photo_geotagged", photoGeotagged)
}
