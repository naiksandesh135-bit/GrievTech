package com.grievtech.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.NotificationItem
import com.grievtech.app.data.repository.NotificationRepository
import com.grievtech.app.util.NotificationPreferences
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val notificationPreferences: NotificationPreferences
) : ViewModel() {

    private val _notificationsState = MutableStateFlow<Resource<List<NotificationItem>>>(Resource.Loading)
    val notificationsState: StateFlow<Resource<List<NotificationItem>>> = _notificationsState.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    val notificationsEnabled: StateFlow<Boolean> = notificationPreferences.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    init {
        refresh()
    }

    fun refresh() {
        fetchNotifications()
        fetchUnreadCount()
    }

    fun fetchNotifications() {
        viewModelScope.launch {
            notificationRepository.getNotifications().collectLatest { result ->
                _notificationsState.value = result
            }
        }
    }

    fun fetchUnreadCount() {
        viewModelScope.launch {
            notificationRepository.getUnreadCount().collectLatest { result ->
                if (result is Resource.Success) {
                    _unreadCount.value = result.data
                }
            }
        }
    }

    fun markRead(id: String) {
        viewModelScope.launch {
            notificationRepository.markRead(id).collectLatest { result ->
                if (result is Resource.Success) {
                    refresh()
                }
            }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            notificationRepository.markAllRead().collectLatest { result ->
                if (result is Resource.Success) {
                    refresh()
                }
            }
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPreferences.setNotificationsEnabled(enabled)
        }
    }
}
