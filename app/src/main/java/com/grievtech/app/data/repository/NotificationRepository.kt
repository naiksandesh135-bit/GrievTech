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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

interface NotificationRepository {
    val unreadCount: StateFlow<Int>
    val notificationsState: StateFlow<Resource<List<NotificationItem>>>

    fun refresh(source: String = "manual"): Flow<Resource<List<NotificationItem>>>
    fun fetchUnreadCount(source: String = "manual"): Flow<Resource<Int>>
    fun markRead(id: String): Flow<Resource<Unit>>
    fun markAllRead(): Flow<Resource<Unit>>
    fun subscribeRealtimeNotifications(userId: String): Flow<NotificationItem>
    fun clearState()
}

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val supabaseClient: SupabaseClient
) : NotificationRepository {

    private val _notificationsState = MutableStateFlow<Resource<List<NotificationItem>>>(Resource.Loading)
    override val notificationsState: StateFlow<Resource<List<NotificationItem>>> = _notificationsState.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    override val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private fun logP9Diag(callName: String, e: Throwable) {
        val className = e.javaClass.simpleName
        val firstLine = e.message?.lines()?.firstOrNull()?.take(120)?.replace(Regex("Bearer [A-Za-z0-9._-]+"), "[TOKEN]") ?: "No message"
        Log.e("GrievTechP9", "P9Diag notification $callName: $className: $firstLine")
    }

    override fun clearState() {
        Log.d("GrievTechP9", "P9Diag unreadCount source=clearState value=0")
        _unreadCount.value = 0
        _notificationsState.value = Resource.Success(emptyList())
    }

    override fun refresh(source: String): Flow<Resource<List<NotificationItem>>> = flow {
        emit(Resource.Loading)
        try {
            val list = supabaseClient.postgrest["notifications"]
                .select()
                .decodeList<NotificationItem>()

            _notificationsState.value = Resource.Success(list)
            val count = list.count { !it.isRead }
            _unreadCount.value = count
            Log.d("GrievTechP9", "P9Diag unreadCount source=$source value=$count")

            emit(Resource.Success(list))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("refresh", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun fetchUnreadCount(source: String): Flow<Resource<Int>> = flow {
        emit(Resource.Loading)
        try {
            val result = supabaseClient.postgrest["notifications"]
                .select {
                    count(Count.EXACT)
                    filter {
                        eq("is_read", false)
                    }
                }
            val serverCount = result.countOrNull()?.toInt() ?: 0

            _unreadCount.value = serverCount
            Log.d("GrievTechP9", "P9Diag unreadCount source=$source value=$serverCount")
            emit(Resource.Success(serverCount))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("fetchUnreadCount", e)
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun markRead(id: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        Log.d("GrievTechP9", "P9Diag markRead id=$id start")

        val previousList = (_notificationsState.value as? Resource.Success)?.data.orEmpty()
        val updatedList = previousList.map { item ->
            if (item.id == id) item.copy(isRead = true) else item
        }
        _notificationsState.value = Resource.Success(updatedList)
        val newUnread = updatedList.count { !it.isRead }
        _unreadCount.value = newUnread
        Log.d("GrievTechP9", "P9Diag unreadCount source=local_markRead value=$newUnread")

        try {
            val result = supabaseClient.postgrest["notifications"]
                .update(
                    update = {
                        set("is_read", true)
                    }
                ) {
                    filter {
                        eq("id", id)
                    }
                    select()
                }
                .decodeList<NotificationItem>()

            val affected = result.size
            Log.d("GrievTechP9", "P9Diag markRead affected=$affected")

            if (affected == 0) {
                // Rollback if 0 rows affected
                _notificationsState.value = Resource.Success(previousList)
                _unreadCount.value = previousList.count { !it.isRead }
                Log.d("GrievTechP9", "P9Diag unreadCount source=rollback value=${previousList.count { !it.isRead }}")
                emit(Resource.Error("Could not update notification status on server."))
            } else {
                emit(Resource.Success(Unit))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("markRead", e)
            // Rollback
            _notificationsState.value = Resource.Success(previousList)
            _unreadCount.value = previousList.count { !it.isRead }
            Log.d("GrievTechP9", "P9Diag unreadCount source=rollback value=${previousList.count { !it.isRead }}")
            emit(Resource.Error(e.toUserFriendlyMessage("GrievTechP9"), e))
        }
    }

    override fun markAllRead(): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        Log.d("GrievTechP9", "P9Diag markAllRead start")

        val previousList = (_notificationsState.value as? Resource.Success)?.data.orEmpty()
        val updatedList = previousList.map { it.copy(isRead = true) }
        _notificationsState.value = Resource.Success(updatedList)
        _unreadCount.value = 0
        Log.d("GrievTechP9", "P9Diag unreadCount source=local_markAllRead value=0")

        try {
            val result = supabaseClient.postgrest["notifications"]
                .update(
                    update = {
                        set("is_read", true)
                    }
                ) {
                    filter {
                        eq("is_read", false)
                    }
                    select()
                }
                .decodeList<NotificationItem>()

            val affected = result.size
            Log.d("GrievTechP9", "P9Diag markAllRead affected=$affected")
            emit(Resource.Success(Unit))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            logP9Diag("markAllRead", e)
            _notificationsState.value = Resource.Success(previousList)
            _unreadCount.value = previousList.count { !it.isRead }
            Log.d("GrievTechP9", "P9Diag unreadCount source=rollback value=${previousList.count { !it.isRead }}")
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
                            val currentList = (_notificationsState.value as? Resource.Success)?.data.orEmpty().toMutableList()
                            val existingIndex = currentList.indexOfFirst { it.id == item.id }
                            if (existingIndex != -1) {
                                currentList[existingIndex] = item
                            } else {
                                currentList.add(0, item)
                            }
                            _notificationsState.value = Resource.Success(currentList)
                            val newCount = currentList.count { !it.isRead }
                            _unreadCount.value = newCount
                            Log.d("GrievTechP9", "P9Diag unreadCount source=realtime value=$newCount")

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
