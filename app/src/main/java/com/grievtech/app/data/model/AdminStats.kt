package com.grievtech.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AdminStats(
    @SerialName("total") val total: Int = 0,
    @SerialName("emergency_open") val emergencyOpen: Int = 0,
    @SerialName("resolved") val resolved: Int = 0,
    @SerialName("submitted") val submitted: Int = 0,
    @SerialName("assigned") val assigned: Int = 0,
    @SerialName("in_progress") val inProgress: Int = 0,
    @SerialName("grouped_parents") val groupedParents: Int = 0
)

@Serializable
data class UpdateStatusResponse(
    @SerialName("id") val id: String = "",
    @SerialName("status") val status: String = ""
)
