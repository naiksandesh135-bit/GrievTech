package com.grievtech.app.data.repository

import android.util.Log
import com.grievtech.app.data.model.FeedbackSummary
import com.grievtech.app.util.Resource
import com.grievtech.app.util.toUserFriendlyMessage
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

interface FeedbackRepository {
    fun submitFeedback(rating: Int, comment: String): Flow<Resource<Unit>>
    fun getFeedbackSummary(): Flow<Resource<FeedbackSummary>>
}

@Singleton
class FeedbackRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : FeedbackRepository {

    private fun logP9Diag(callName: String, e: Throwable) {
        val className = e.javaClass.simpleName
        val firstLine = e.message?.lines()?.firstOrNull()?.take(120)?.replace(Regex("Bearer [A-Za-z0-9._-]+"), "[TOKEN]") ?: "No message"
        Log.e("GrievTechP9", "P9Diag feedback $callName: $className: $firstLine")
    }

    override fun submitFeedback(rating: Int, comment: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            val payload = buildJsonObject {
                put("p_rating", rating)
                put("p_comment", comment.ifBlank { null })
            }
            supabaseClient.postgrest.rpc("submit_feedback", payload)
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("submitFeedback", e)

            val msg = e.message?.lowercase() ?: ""
            val userMsg = when {
                msg.contains("too soon") -> "You already sent feedback recently. Please try again later."
                msg.contains("invalid rating") -> "Invalid rating. Please select between 1 and 5 stars."
                msg.contains("not allowed") -> "Access denied."
                else -> e.toUserFriendlyMessage("GrievTechP9")
            }
            emit(Resource.Error(userMsg, e))
        }
    }

    override fun getFeedbackSummary(): Flow<Resource<FeedbackSummary>> = flow {
        emit(Resource.Loading)
        try {
            val summary = supabaseClient.postgrest.rpc("admin_feedback_summary")
                .decodeAs<FeedbackSummary>()
            emit(Resource.Success(summary))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("getFeedbackSummary", e)

            val msg = e.message?.lowercase() ?: ""
            val userMsg = when {
                msg.contains("not allowed") -> "Access denied. Only administrators can view feedback."
                else -> e.toUserFriendlyMessage("GrievTechP9")
            }
            emit(Resource.Error(userMsg, e))
        }
    }
}
