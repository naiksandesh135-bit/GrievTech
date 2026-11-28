package com.grievtech.app.data.repository

import android.util.Log
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.TrackResult
import com.grievtech.app.data.model.TrackResponse
import com.grievtech.app.util.MediaProcessResult
import com.grievtech.app.util.Resource
import com.grievtech.app.data.model.toInsertPayload
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

interface ComplaintRepository {
    fun getComplaints(): Flow<Resource<List<Complaint>>>
    fun createComplaint(complaint: Complaint, media: MediaProcessResult?): Flow<Resource<Complaint>>
    suspend fun getComplaint(id: String): Resource<Complaint> = Resource.Error("Unavailable")
    suspend fun trackByTrackingId(trackingId: String): Resource<TrackResult>
}

@Singleton
class ComplaintRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : ComplaintRepository {

    override fun getComplaints(): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        try {
            val userId = supabaseClient.auth.currentUserOrNull()?.id
                ?: supabaseClient.auth.currentSessionOrNull()?.user?.id
                ?: throw IllegalStateException("User not authenticated")

            val complaints = supabaseClient.postgrest["complaints"]
                .select {
                    filter {
                        eq("user_id", userId)
                    }
                }
                .decodeList<Complaint>()

            emit(Resource.Success(complaints))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("GrievTechAuth", "Failed to fetch complaints: ${e.javaClass.simpleName}")
            emit(Resource.Error("Unable to load complaints"))
        }
    }

    override fun createComplaint(
        complaint: Complaint,
        media: MediaProcessResult?
    ): Flow<Resource<Complaint>> = flow {
        emit(Resource.Loading)
        var uploadedObjectPath: String? = null
        var insertAttempted = false
        try {
            val userId = supabaseClient.auth.currentUserOrNull()?.id
                ?: supabaseClient.auth.currentSessionOrNull()?.user?.id
                ?: throw IllegalStateException("User not authenticated")

            var mediaUrl: String? = complaint.mediaUrl
            var mediaType = complaint.mediaType

            if (media is MediaProcessResult.Success) {
                val timestamp = System.currentTimeMillis()
                val randomSuffix = UUID.randomUUID().toString().take(6)
                val objectPath = "$userId/${timestamp}_$randomSuffix.${media.fileName.substringAfterLast('.', "tmp")}"
                uploadedObjectPath = objectPath

                Log.d("GrievTechComplaint", "Uploading evidence")
                val bucket = supabaseClient.storage["complaint-media"]
                bucket.upload(objectPath, media.bytes) {
                    upsert = false
                }
                mediaUrl = bucket.publicUrl(objectPath)
                mediaType = media.mediaType
                Log.d("GrievTechComplaint", "Evidence uploaded")
            }

            val complaintToInsert = complaint.copy(
                userId = userId,
                mediaUrl = mediaUrl,
                mediaType = mediaType
            )

            Log.d("GrievTechAuth", "Inserting complaint row into Supabase 'complaints' table")
            insertAttempted = true
            val createdComplaint = supabaseClient.postgrest["complaints"]
                .insert(complaintToInsert.toInsertPayload(userId)) {
                    select()
                }
                .decodeSingle<Complaint>()

            Log.d("GrievTechComplaint", "Complaint insert returned successfully")
            // INSERT RETURNING may precede AFTER-trigger updates. Read the final row.
            val finalComplaint = when (val refreshed = getComplaint(createdComplaint.id)) {
                is Resource.Success -> refreshed.data
                else -> createdComplaint
            }
            emit(Resource.Success(finalComplaint))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e("GrievTechComplaint", "Submission failed at ${if (insertAttempted) "insert" else "upload"}: ${e.javaClass.simpleName}")

            // Never delete evidence if an insert may have committed before a lost response.
            if (!insertAttempted && uploadedObjectPath != null) {
                try {
                    Log.w("GrievTechComplaint", "Cleaning up failed upload")
                    supabaseClient.storage["complaint-media"].delete(uploadedObjectPath)
                } catch (cleanupException: Exception) {
                    Log.e("GrievTechComplaint", "Upload cleanup failed: ${cleanupException.javaClass.simpleName}")
                }
            }

            emit(Resource.Error(if (insertAttempted)
                "Could not confirm submission. Refresh My complaints before retrying."
            else "Could not upload evidence. Check your connection and try again."))
        }
    }

    // Grouping is performed atomically by the database trigger, not by an RLS-limited client search.

    override suspend fun getComplaint(id: String): Resource<Complaint> = try {
        Resource.Success(supabaseClient.postgrest["complaints"].select {
            filter { eq("id", id) }
        }.decodeSingle<Complaint>())
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        Resource.Error("Complaint unavailable")
    }

    override suspend fun trackByTrackingId(trackingId: String): Resource<TrackResult> {
        return try {
            val result = supabaseClient.postgrest.rpc("track_complaint_v2", buildJsonObject {
                put("p_tracking_id", trackingId)
            }).decodeAs<TrackResponse>().result
            if (result == null) Resource.Error("NOT_FOUND") else Resource.Success(result)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Resource.Error("Unable to load complaint")
        }
    }
}
