package com.grievtech.app.data.repository

import android.util.Log
import com.grievtech.app.data.model.NotificationItem
import com.grievtech.app.util.Resource
import com.grievtech.app.util.toUserFriendlyMessage
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Count
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

interface NotificationRepository {
    fun getNotifications(page: Int = 1, pageSize: Int = 20): Flow<Resource<List<NotificationItem>>>
    fun getUnreadCount(): Flow<Resource<Int>>
    fun markRead(id: String): Flow<Resource<Unit>>
    fun markAllRead(): Flow<Resource<Unit>>
    fun subscribeRealtimeNotifications(userId: String): Flow<NotificationItem>
}

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : NotificationRepository {

    private fun logP9Diag(callName: String, e: Throwable) {
        val className = e.javaClass.simpleName
        val firstLine = e.message?.lines()?.firstOrNull()?.take(120)?.replace(Regex("Bearer [A-Za-z0-9._-]+"), "[TOKEN]") ?: "No message"
        Log.e("GrievTechP9", "P9Diag notification $callName: $className: $firstLine")
    }

    override fun getNotifications(page: Int, pageSize: Int): Flow<Resource<List<NotificationItem>>> = flow {
        emit(Resource.Loading)
        try {
            val fromIndex = ((page - 1) * pageSize).toLong()
            val toIndex = (page * pageSize - 1).toLong()

            val list = supabaseClient.postgrest["notifications"]
                .select {
                    range(fromIndex, toIndex)
                }
                .decodeList<NotificationItem>()

            emit(Resource.Success(list))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("getNotifications", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun getUnreadCount(): Flow<Resource<Int>> = flow {
        emit(Resource.Loading)
        try {
            val result = supabaseClient.postgrest["notifications"]
                .select {
                    count(Count.EXACT)
                    filter {
                        eq("is_read", false)
                    }
                }
            val count = result.countOrNull()?.toInt() ?: 0
            emit(Resource.Success(count))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("getUnreadCount", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun markRead(id: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            supabaseClient.postgrest["notifications"]
                .update(
                    update = {
                        set("is_read", true)
                    }
                ) {
                    filter {
                        eq("id", id)
                    }
                }
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("markRead", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun markAllRead(): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        try {
            supabaseClient.postgrest["notifications"]
                .update(
                    update = {
                        set("is_read", true)
                    }
                ) {
                    filter {
                        eq("is_read", false)
                    }
                }
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("markAllRead", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun subscribeRealtimeNotifications(userId: String): Flow<NotificationItem> = flow {
        try {
            val channel = supabaseClient.realtime.channel("user_notifications_$userId")
            val changeFlow = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
                table = "notifications"
            }
            channel.subscribe()

            changeFlow.collect { action ->
                val record = action.record
                if (record != null) {
                    try {
                        val item = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromJsonElement(
                            NotificationItem.serializer(),
                            record
                        )
                        if (item.userId == userId) {
                            emit(item)
                        }
                    } catch (e: Exception) {
                        logP9Diag("realtimeDecode", e)
                    }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("subscribeRealtime", e)
        }
    }
}
