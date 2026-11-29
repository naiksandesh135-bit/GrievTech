package com.grievtech.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class RatingDistributionItem(
    @SerialName("rating") val rating: Int = 0,
    @SerialName("count") val count: Int = 0
)

@Serializable
data class FeedbackCommentItem(
    @SerialName("rating") val rating: Int = 0,
    @SerialName("comment") val comment: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("name") val name: String? = null
)

@Serializable
data class FeedbackSummary(
    @SerialName("count") val count: Int = 0,
    @SerialName("average") val average: Double = 0.0,
    @SerialName("distribution") val distribution: List<RatingDistributionItem> = emptyList(),
    @SerialName("recent") val recent: List<FeedbackCommentItem> = emptyList()
)
