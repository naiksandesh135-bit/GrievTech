package com.grievtech.app.ui.feedback

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.repository.FeedbackRepository
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface FeedbackSubmitState {
    object Idle : FeedbackSubmitState
    object Loading : FeedbackSubmitState
    object Success : FeedbackSubmitState
    data class Error(val message: String) : FeedbackSubmitState
}

@HiltViewModel
class CitizenFeedbackViewModel @Inject constructor(
    private val feedbackRepository: FeedbackRepository
) : ViewModel() {

    private val _submitState = MutableStateFlow<FeedbackSubmitState>(FeedbackSubmitState.Idle)
    val submitState: StateFlow<FeedbackSubmitState> = _submitState.asStateFlow()

    fun submitFeedback(rating: Int, comment: String) {
        if (_submitState.value is FeedbackSubmitState.Loading) return
        if (rating !in 1..5) {
            _submitState.value = FeedbackSubmitState.Error("Please select a rating between 1 and 5 stars.")
            return
        }

        viewModelScope.launch {
            _submitState.value = FeedbackSubmitState.Loading
            feedbackRepository.submitFeedback(rating, comment).collectLatest { result ->
                when (result) {
                    is Resource.Success -> _submitState.value = FeedbackSubmitState.Success
                    is Resource.Error -> _submitState.value = FeedbackSubmitState.Error(result.message)
                    is Resource.Loading -> _submitState.value = FeedbackSubmitState.Loading
                }
            }
        }
    }

    fun resetState() {
        _submitState.value = FeedbackSubmitState.Idle
    }
}
