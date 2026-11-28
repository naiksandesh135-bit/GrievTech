package com.grievtech.app.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.*
import com.grievtech.app.data.repository.ComplaintRepository
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

@HiltViewModel
class ComplaintReadViewModel @Inject constructor(private val repository: ComplaintRepository) : ViewModel() {
    private val _list = MutableStateFlow<Resource<List<Complaint>>>(Resource.Loading)
    val list = _list.asStateFlow()
    private val _track = MutableStateFlow<Resource<TrackResult>>(Resource.Loading)
    val track = _track.asStateFlow()
    private var job: Job? = null
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch { repository.getComplaints().collect { _list.value = it } }
    }
    fun track(id: String, byInternalId: Boolean = false) {
        job?.cancel()
        _track.value = Resource.Loading
        job = viewModelScope.launch {
            val trackingId = if (byInternalId) {
                when (val result = repository.getComplaint(id)) {
                    is Resource.Success -> result.data.trackingId
                    else -> { _track.value = Resource.Error("NOT_FOUND"); return@launch }
                }
            } else id
            _track.value = repository.trackByTrackingId(trackingId)
        }
    }
}
