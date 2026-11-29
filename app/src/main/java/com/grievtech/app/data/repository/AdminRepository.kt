package com.grievtech.app.data.repository

import android.util.Log
import com.grievtech.app.data.model.AdminFilter
import com.grievtech.app.data.model.AdminStats
import com.grievtech.app.data.model.AdminViewMode
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.Priority
import com.grievtech.app.data.model.TrackEvent
import com.grievtech.app.data.model.UpdateStatusResponse
import com.grievtech.app.util.Resource
import com.grievtech.app.util.toUserFriendlyMessage
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Count
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import javax.inject.Inject
import javax.inject.Singleton

interface AdminRepository {
    fun getStats(): Flow<Resource<AdminStats>>
    fun getComplaints(filter: AdminFilter, page: Int = 1, pageSize: Int = 20): Flow<Resource<List<Complaint>>>
    fun getComplaint(id: String): Flow<Resource<Complaint>>
    fun getChildren(parentId: String): Flow<Resource<List<Complaint>>>
    fun getHistory(complaintId: String): Flow<Resource<List<TrackEvent>>>
    fun updateStatus(id: String, newStatus: ComplaintStatus, note: String): Flow<Resource<Unit>>
    fun exportAll(filter: AdminFilter, onProgress: ((Int) -> Unit)? = null): Flow<Resource<List<Complaint>>>
}

@Singleton
class AdminRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : AdminRepository {

    private fun logAdminDiag(callName: String, e: Throwable) {
        val className = e.javaClass.simpleName
        val firstLine = e.message?.lines()?.firstOrNull()?.take(120)?.replace(Regex("Bearer [A-Za-z0-9._-]+"), "[TOKEN]") ?: "No message"
        Log.e("GrievTechAdmin", "AdminDiag $callName: $className: $firstLine")
    }

    override fun getStats(): Flow<Resource<AdminStats>> = flow {
        emit(Resource.Loading)
        try {
            val stats = supabaseClient.postgrest.rpc("admin_stats")
                .decodeAs<AdminStats>()
            emit(Resource.Success(stats))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getStats", e)

            try {
                Log.d("GrievTechAdmin", "RPC admin_stats failed; attempting fallback count queries...")
                val totalCount = supabaseClient.postgrest["complaints"]
                    .select {
                        count(Count.EXACT)
                        filter { exact("duplicate_of", null) }
                    }.countOrNull() ?: 0L

                val emergencyOpenCount = supabaseClient.postgrest["complaints"]
                    .select {
                        count(Count.EXACT)
                        filter {
                            exact("duplicate_of", null)
                            eq("priority", Priority.EMERGENCY.name)
                            neq("status", ComplaintStatus.RESOLVED.dbValue)
                            neq("status", ComplaintStatus.CLOSED.dbValue)
                        }
                    }.countOrNull() ?: 0L

                val resolvedCount = supabaseClient.postgrest["complaints"]
                    .select {
                        count(Count.EXACT)
                        filter {
                            exact("duplicate_of", null)
                            isIn("status", listOf(ComplaintStatus.RESOLVED.dbValue, ComplaintStatus.CLOSED.dbValue))
                        }
                    }.countOrNull() ?: 0L

                val submittedCount = supabaseClient.postgrest["complaints"]
                    .select {
                        count(Count.EXACT)
                        filter {
                            exact("duplicate_of", null)
                            eq("status", ComplaintStatus.SUBMITTED.dbValue)
                        }
                    }.countOrNull() ?: 0L

                val assignedCount = supabaseClient.postgrest["complaints"]
                    .select {
                        count(Count.EXACT)
                        filter {
                            exact("duplicate_of", null)
                            eq("status", ComplaintStatus.ASSIGNED.dbValue)
                        }
                    }.countOrNull() ?: 0L

                val inProgressCount = supabaseClient.postgrest["complaints"]
                    .select {
                        count(Count.EXACT)
                        filter {
                            exact("duplicate_of", null)
                            eq("status", ComplaintStatus.IN_PROGRESS.dbValue)
                        }
                    }.countOrNull() ?: 0L

                val fallbackStats = AdminStats(
                    total = totalCount.toInt(),
                    emergencyOpen = emergencyOpenCount.toInt(),
                    resolved = resolvedCount.toInt(),
                    submitted = submittedCount.toInt(),
                    assigned = assignedCount.toInt(),
                    inProgress = inProgressCount.toInt()
                )
                emit(Resource.Success(fallbackStats))
            } catch (fallbackEx: Exception) {
                if (fallbackEx is CancellationException) throw fallbackEx
                logAdminDiag("getStatsFallback", fallbackEx)
                emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
            }
        }
    }

    override fun getComplaints(
        filter: AdminFilter,
        page: Int,
        pageSize: Int
    ): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        try {
            val fromIndex = ((page - 1) * pageSize).toLong()
            val toIndex = (page * pageSize - 1).toLong()

            val complaints = supabaseClient.postgrest["complaints"]
                .select(columns = Columns.raw("*,profiles(full_name,phone)")) {
                    filter {
                        exact("duplicate_of", null)

                        if (filter.status != null) {
                            eq("status", filter.status.dbValue)
                        }
                        if (filter.category != null) {
                            eq("category", filter.category.dbValue)
                        }
                        if (filter.priority != null) {
                            eq("priority", filter.priority.name)
                        }

                        when (filter.viewMode) {
                            AdminViewMode.EMERGENCY_OPEN -> {
                                eq("priority", Priority.EMERGENCY.name)
                                neq("status", ComplaintStatus.RESOLVED.dbValue)
                                neq("status", ComplaintStatus.CLOSED.dbValue)
                            }
                            AdminViewMode.GROUPED_ONLY -> {
                                gte("report_count", 2)
                            }
                            AdminViewMode.PENDING -> {
                                isIn("status", listOf(ComplaintStatus.SUBMITTED.dbValue, ComplaintStatus.ASSIGNED.dbValue))
                            }
                            AdminViewMode.ALL -> {}
                        }

                        if (filter.search.isNotBlank()) {
                            val term = filter.sanitizeSearch()
                            or {
                                ilike("tracking_id", "%$term%")
                                ilike("title", "%$term%")
                                ilike("address", "%$term%")
                            }
                        }
                    }
                    range(fromIndex, toIndex)
                }
                .decodeList<Complaint>()

            emit(Resource.Success(complaints))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getComplaints", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }

    override fun getComplaint(id: String): Flow<Resource<Complaint>> = flow {
        emit(Resource.Loading)
        try {
            val complaint = supabaseClient.postgrest["complaints"]
                .select(columns = Columns.raw("*,profiles(full_name,phone)")) {
                    filter {
                        eq("id", id)
                    }
                }
                .decodeSingle<Complaint>()
            emit(Resource.Success(complaint))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getComplaint", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }

    override fun getChildren(parentId: String): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        try {
            val children = supabaseClient.postgrest["complaints"]
                .select(columns = Columns.raw("*,profiles(full_name,phone)")) {
                    filter {
                        eq("duplicate_of", parentId)
                    }
                }
                .decodeList<Complaint>()
            emit(Resource.Success(children))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getChildren", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }

    override fun getHistory(complaintId: String): Flow<Resource<List<TrackEvent>>> = flow {
        emit(Resource.Loading)
        try {
            val history = supabaseClient.postgrest["complaint_status_history"]
                .select {
                    filter {
                        eq("complaint_id", complaintId)
                    }
                }
                .decodeList<TrackEvent>()
            emit(Resource.Success(history))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getHistory", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }

    override fun updateStatus(
        id: String,
        newStatus: ComplaintStatus,
        note: String
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            val payload = buildJsonObject {
                put("p_complaint_id", id)
                put("p_status", newStatus.dbValue)
                put("p_note", note.ifBlank { null })
            }
            supabaseClient.postgrest.rpc("admin_update_status", payload)
                .decodeAs<UpdateStatusResponse>()
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("updateStatus", e)

            val msg = e.message?.lowercase() ?: ""
            val userMsg = when {
                msg.contains("not allowed") -> "Access denied. Only administrators can update status."
                msg.contains("invalid status") -> "Invalid status selected for transition."
                msg.contains("status unchanged") -> "Complaint status is already up to date."
                msg.contains("not found") -> "Complaint record not found."
                else -> e.toUserFriendlyMessage("GrievTechAdmin")
            }
            emit(Resource.Error(userMsg, e))
        }
    }

    override fun exportAll(
        filter: AdminFilter,
        onProgress: ((Int) -> Unit)?
    ): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        try {
            val allComplaints = mutableListOf<Complaint>()
            val pageSize = 500
            var currentPage = 0
            var hasMore = true

            while (hasMore) {
                val fromIndex = (currentPage * pageSize).toLong()
                val toIndex = ((currentPage + 1) * pageSize - 1).toLong()

                val pageData = supabaseClient.postgrest["complaints"]
                    .select(columns = Columns.raw("*,profiles(full_name,phone)")) {
                        filter {
                            if (filter.status != null) {
                                eq("status", filter.status.dbValue)
                            }
                            if (filter.category != null) {
                                eq("category", filter.category.dbValue)
                            }
                            if (filter.priority != null) {
                                eq("priority", filter.priority.name)
                            }

                            when (filter.viewMode) {
                                AdminViewMode.EMERGENCY_OPEN -> {
                                    eq("priority", Priority.EMERGENCY.name)
                                    neq("status", ComplaintStatus.RESOLVED.dbValue)
                                    neq("status", ComplaintStatus.CLOSED.dbValue)
                                }
                                AdminViewMode.GROUPED_ONLY -> {
                                    gte("report_count", 2)
                                }
                                AdminViewMode.PENDING -> {
                                    isIn("status", listOf(ComplaintStatus.SUBMITTED.dbValue, ComplaintStatus.ASSIGNED.dbValue))
                                }
                                AdminViewMode.ALL -> {}
                            }

                            if (filter.search.isNotBlank()) {
                                val term = filter.sanitizeSearch()
                                or {
                                    ilike("tracking_id", "%$term%")
                                    ilike("title", "%$term%")
                                    ilike("address", "%$term%")
                                }
                            }
                        }
                        range(fromIndex, toIndex)
                    }
                    .decodeList<Complaint>()

                allComplaints.addAll(pageData)
                onProgress?.invoke(allComplaints.size)

                if (pageData.size < pageSize) {
                    hasMore = false
                } else {
                    currentPage++
                }
            }

            emit(Resource.Success(allComplaints))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("exportAll", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }
}
