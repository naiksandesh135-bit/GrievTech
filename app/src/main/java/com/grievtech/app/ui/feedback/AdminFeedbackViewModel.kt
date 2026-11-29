package com.grievtech.app.ui.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.FeedbackSummary
import com.grievtech.app.data.repository.FeedbackRepository
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AdminFeedbackViewModel @Inject constructor(
    private val feedbackRepository: FeedbackRepository
) : ViewModel() {

    private val _summaryState = MutableStateFlow<Resource<FeedbackSummary>>(Resource.Loading)
    val summaryState: StateFlow<Resource<FeedbackSummary>> = _summaryState.asStateFlow()

    init {
        fetchSummary()
    }

    fun fetchSummary() {
        viewModelScope.launch {
            feedbackRepository.getFeedbackSummary().collectLatest { result ->
                _summaryState.value = result
            }
        }
    }
}
