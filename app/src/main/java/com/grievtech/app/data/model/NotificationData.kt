package com.grievtech.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class NotificationItem(
    @SerialName("id") val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("complaint_id") val complaintId: String = "",
    @SerialName("tracking_id") val trackingId: String = "",
    @SerialName("type") val type: String = "STATUS_CHANGE",
    @SerialName("status") val status: String = "Submitted",
    @SerialName("title") val title: String = "",
    @SerialName("body") val body: String = "",
    @SerialName("is_read") val isRead: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null
)
