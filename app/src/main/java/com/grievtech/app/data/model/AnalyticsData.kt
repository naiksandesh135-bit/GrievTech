package com.grievtech.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class DepartmentCount(
    @SerialName("department") val department: String = "Other",
    @SerialName("count") val count: Int = 0
)

@Serializable
data class PriorityCount(
    @SerialName("priority") val priority: String = "Normal",
    @SerialName("count") val count: Int = 0
)

@Serializable
data class MonthCount(
    @SerialName("month") val month: String = "",
    @SerialName("count") val count: Int = 0
)

@Serializable
data class AnalyticsData(
    @SerialName("total") val total: Int = 0,
    @SerialName("total_reports") val totalReports: Int = 0,
    @SerialName("pending") val pending: Int = 0,
    @SerialName("in_progress") val inProgress: Int = 0,
    @SerialName("resolved_closed") val resolvedClosed: Int = 0,
    @SerialName("emergency_open") val emergencyOpen: Int = 0,
    @SerialName("avg_resolution_hours") val avgResolutionHours: Double? = null,
    @SerialName("by_department") val byDepartment: List<DepartmentCount> = emptyList(),
    @SerialName("by_priority") val byPriority: List<PriorityCount> = emptyList(),
    @SerialName("monthly") val monthly: List<MonthCount> = emptyList()
)

@Serializable
data class MapPoint(
    @SerialName("id") val id: String = "",
    @SerialName("tracking_id") val trackingId: String = "",
    @SerialName("title") val title: String = "",
    @SerialName("lat") val lat: Double = 0.0,
    @SerialName("lng") val lng: Double = 0.0,
    @SerialName("department") val department: String = "Other",
    @SerialName("priority") val priority: String = "Normal",
    @SerialName("status") val status: String = "Submitted",
    @SerialName("reports") val reports: Int = 1
)
