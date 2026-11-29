package com.grievtech.app.ui.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.NotificationItem
import com.grievtech.app.data.repository.NotificationRepository
import com.grievtech.app.util.NotificationPreferences
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val notificationPreferences: NotificationPreferences
) : ViewModel() {

    val notificationsState: StateFlow<Resource<List<NotificationItem>>> = notificationRepository.notificationsState

    val unreadCount: StateFlow<Int> = notificationRepository.unreadCount

    val notificationsEnabled: StateFlow<Boolean> = notificationPreferences.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    init {
        refresh("init")
    }

    fun refresh(source: String = "manual") {
        viewModelScope.launch {
            notificationRepository.refresh(source).collectLatest {}
        }
    }

    fun markRead(id: String) {
        viewModelScope.launch {
            notificationRepository.markRead(id).collectLatest {}
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            notificationRepository.markAllRead().collectLatest {}
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            notificationPreferences.setNotificationsEnabled(enabled)
        }
    }

    fun clearOnSignOut() {
        notificationRepository.clearState()
    }
}
