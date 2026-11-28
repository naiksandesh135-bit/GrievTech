package com.grievtech.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class TrackResult(
    @SerialName("tracking_id") val trackingId: String = "",
    @SerialName("category") val category: Category = Category.OTHER,
    @SerialName("title") val title: String = "",
    @SerialName("status") val status: ComplaintStatus = ComplaintStatus.SUBMITTED,
    @SerialName("priority") val priority: Priority = Priority.NORMAL,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("resolved_at") val resolvedAt: String? = null,
    @SerialName("media_url") val mediaUrl: String? = null,
    @SerialName("media_type") val mediaType: MediaType? = null,
    @SerialName("submitted_by") val submittedBy: String? = null,
    @SerialName("description") val description: String? = null,
    @SerialName("address") val address: String? = null,
    @SerialName("report_count") val reportCount: Int = 1,
    @SerialName("grouped") val grouped: Boolean = false,
    @SerialName("history") val history: List<TrackEvent> = emptyList()
)

@Serializable
data class TrackEvent(
    val status: ComplaintStatus,
    val note: String? = null,
    val at: String? = null
)

@Serializable
data class TrackResponse(val result: TrackResult? = null)
