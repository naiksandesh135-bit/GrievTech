package com.grievtech.app.data.repository

import android.util.Log
import com.grievtech.app.data.model.AnalyticsData
import com.grievtech.app.data.model.MapPoint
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

interface AnalyticsRepository {
    fun getAnalytics(days: Int?): Flow<Resource<AnalyticsData>>
    fun getMapPoints(limit: Int = 2000): Flow<Resource<List<MapPoint>>>
}

@Singleton
class AnalyticsRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : AnalyticsRepository {

    private fun logAdminDiag(callName: String, e: Throwable) {
        val className = e.javaClass.simpleName
        val firstLine = e.message?.lines()?.firstOrNull()?.take(120)?.replace(Regex("Bearer [A-Za-z0-9._-]+"), "[TOKEN]") ?: "No message"
        Log.e("GrievTechAdmin", "AdminDiag analytics $callName: $className: $firstLine")
    }

    override fun getAnalytics(days: Int?): Flow<Resource<AnalyticsData>> = flow {
        emit(Resource.Loading)
        try {
            val payload = buildJsonObject {
                if (days != null) put("p_days", days) else put("p_days", null as Int?)
            }
            val analytics = supabaseClient.postgrest.rpc("admin_analytics", payload)
                .decodeAs<AnalyticsData>()
            emit(Resource.Success(analytics))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getAnalytics", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }

    override fun getMapPoints(limit: Int): Flow<Resource<List<MapPoint>>> = flow {
        emit(Resource.Loading)
        try {
            val payload = buildJsonObject {
                put("p_limit", limit)
            }
            val mapPoints = supabaseClient.postgrest.rpc("admin_map_points", payload)
                .decodeAs<List<MapPoint>>()
            emit(Resource.Success(mapPoints))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logAdminDiag("getMapPoints", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechAdmin"), e))
        }
    }
}
