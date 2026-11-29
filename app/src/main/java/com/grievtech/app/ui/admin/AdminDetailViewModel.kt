package com.grievtech.app.ui.admin

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.TrackEvent
import com.grievtech.app.data.repository.AdminRepository
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed class StatusUpdateUiState {
    object Idle : StatusUpdateUiState()
    object Loading : StatusUpdateUiState()
    object Success : StatusUpdateUiState()
    data class Error(val message: String) : StatusUpdateUiState()
}

@HiltViewModel
class AdminDetailViewModel @Inject constructor(
    private val adminRepository: AdminRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _complaintState = MutableStateFlow<Resource<Complaint>>(Resource.Loading)
    val complaintState: StateFlow<Resource<Complaint>> = _complaintState.asStateFlow()

    private val _historyState = MutableStateFlow<Resource<List<TrackEvent>>>(Resource.Loading)
    val historyState: StateFlow<Resource<List<TrackEvent>>> = _historyState.asStateFlow()

    private val _childrenState = MutableStateFlow<Resource<List<Complaint>>>(Resource.Loading)
    val childrenState: StateFlow<Resource<List<Complaint>>> = _childrenState.asStateFlow()

    private val _updateState = MutableStateFlow<StatusUpdateUiState>(StatusUpdateUiState.Idle)
    val updateState: StateFlow<StatusUpdateUiState> = _updateState.asStateFlow()

    private var currentComplaintId: String? = null

    fun loadComplaintDetail(complaintId: String) {
        currentComplaintId = complaintId
        fetchComplaint(complaintId)
        fetchHistory(complaintId)
        fetchChildren(complaintId)
    }

    fun refresh() {
        currentComplaintId?.let { loadComplaintDetail(it) }
    }

    private fun fetchComplaint(complaintId: String) {
        viewModelScope.launch {
            adminRepository.getComplaint(complaintId).collectLatest { result ->
                _complaintState.value = result
            }
        }
    }

    private fun fetchHistory(complaintId: String) {
        viewModelScope.launch {
            adminRepository.getHistory(complaintId).collectLatest { result ->
                _historyState.value = result
            }
        }
    }

    private fun fetchChildren(parentId: String) {
        viewModelScope.launch {
            adminRepository.getChildren(parentId).collectLatest { result ->
                _childrenState.value = result
            }
        }
    }

    fun isStatusTransitionAllowed(current: ComplaintStatus, target: ComplaintStatus): Boolean {
        return target.ordinal > current.ordinal
    }

    fun isNoteRequiredForStatus(target: ComplaintStatus): Boolean {
        return target == ComplaintStatus.RESOLVED || target == ComplaintStatus.CLOSED
    }

    fun updateComplaintStatus(
        newStatus: ComplaintStatus,
        note: String
    ) {
        val complaintId = currentComplaintId ?: return
        val currentStatus = (_complaintState.value as? Resource.Success)?.data?.status ?: ComplaintStatus.SUBMITTED

        if (!isStatusTransitionAllowed(currentStatus, newStatus)) {
            _updateState.value = StatusUpdateUiState.Error("Status cannot move backward.")
            return
        }

        if (isNoteRequiredForStatus(newStatus) && note.isBlank()) {
            _updateState.value = StatusUpdateUiState.Error("A resolution note is required when marking as Resolved or Closed.")
            return
        }

        viewModelScope.launch {
            _updateState.value = StatusUpdateUiState.Loading
            adminRepository.updateStatus(complaintId, newStatus, note.trim()).collectLatest { result ->
                when (result) {
                    is Resource.Success -> {
                        _updateState.value = StatusUpdateUiState.Success
                        refresh()
                        // TODO Phase 9: Trigger push notification to citizen
                    }
                    is Resource.Error -> {
                        _updateState.value = StatusUpdateUiState.Error(result.message)
                    }
                    is Resource.Loading -> {
                        _updateState.value = StatusUpdateUiState.Loading
                    }
                }
            }
        }
    }

    fun clearUpdateState() {
        _updateState.value = StatusUpdateUiState.Idle
    }
}
