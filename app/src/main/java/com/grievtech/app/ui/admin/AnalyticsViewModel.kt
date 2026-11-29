package com.grievtech.app.ui.admin

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.AnalyticsData
import com.grievtech.app.data.model.MapPoint
import com.grievtech.app.data.repository.AnalyticsRepository
import com.grievtech.app.util.ClusterEngine
import com.grievtech.app.util.NormalizedCluster
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

sealed interface AnalyticsUiState {
    object Loading : AnalyticsUiState
    data class Content(
        val data: AnalyticsData,
        val isRefreshing: Boolean = false,
        val lastUpdated: String = ""
    ) : AnalyticsUiState
    data class Error(
        val message: String,
        val previousData: AnalyticsData? = null
    ) : AnalyticsUiState
}

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    private val analyticsRepository: AnalyticsRepository,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _rangeDays = MutableStateFlow<Int?>(savedStateHandle.get<Int>("rangeDays"))
    val rangeDays: StateFlow<Int?> = _rangeDays.asStateFlow()

    private val _uiState = MutableStateFlow<AnalyticsUiState>(AnalyticsUiState.Loading)
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    private val _mapPointsState = MutableStateFlow<Resource<List<MapPoint>>>(Resource.Loading)
    val mapPointsState: StateFlow<Resource<List<MapPoint>>> = _mapPointsState.asStateFlow()

    private val _precomputedClusters = MutableStateFlow<List<NormalizedCluster>>(emptyList())
    val precomputedClusters: StateFlow<List<NormalizedCluster>> = _precomputedClusters.asStateFlow()

    private var analyticsJob: Job? = null
    private var mapPointsJob: Job? = null
    private var currentLoadingRange: Int? = -999

    init {
        Log.d("AdminDiag", "AnalyticsViewModel created")
        refreshAll(trigger = "initial")
    }

    override fun onCleared() {
        super.onCleared()
        Log.d("AdminDiag", "AnalyticsViewModel cleared")
    }

    fun refreshAll(trigger: String = "manual") {
        Log.d("AdminDiag", "analytics refresh requested by trigger=$trigger")
        fetchAnalytics(isExplicitUserAction = true)
        fetchMapPoints()
    }

    fun setRangeDays(days: Int?) {
        if (_rangeDays.value == days && _uiState.value is AnalyticsUiState.Content) return
        savedStateHandle["rangeDays"] = days
        _rangeDays.value = days
        fetchAnalytics(isExplicitUserAction = true)
    }

    fun fetchAnalytics(isExplicitUserAction: Boolean = false) {
        val targetRange = _rangeDays.value

        if (!isExplicitUserAction && analyticsJob?.isActive == true && currentLoadingRange == targetRange) {
            Log.d("AdminDiag", "fetchAnalytics skipped (already loading range=$targetRange)")
            return
        }

        analyticsJob?.cancel()
        currentLoadingRange = targetRange

        analyticsJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            Log.d("AdminDiag", "fetchAnalytics START range=$targetRange")

            val previousData = when (val current = _uiState.value) {
                is AnalyticsUiState.Content -> {
                    _uiState.value = current.copy(isRefreshing = true)
                    current.data
                }
                is AnalyticsUiState.Error -> current.previousData
                else -> null
            }

            if (_uiState.value is AnalyticsUiState.Loading && previousData == null) {
                _uiState.value = AnalyticsUiState.Loading
            }

            try {
                withTimeout(15_000L) {
                    analyticsRepository.getAnalytics(targetRange).collectLatest { result ->
                        val elapsed = System.currentTimeMillis() - startTime
                        when (result) {
                            is Resource.Success -> {
                                val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                                Log.d("AdminDiag", "fetchAnalytics SUCCESS in ${elapsed}ms total=${result.data.total}")
                                _uiState.value = AnalyticsUiState.Content(
                                    data = result.data,
                                    isRefreshing = false,
                                    lastUpdated = timeStr
                                )
                            }
                            is Resource.Error -> {
                                Log.e("AdminDiag", "fetchAnalytics ERROR in ${elapsed}ms: ${result.message.take(120)}")
                                _uiState.value = AnalyticsUiState.Error(
                                    message = result.message,
                                    previousData = previousData
                                )
                            }
                            is Resource.Loading -> {
                                // Handled via isRefreshing or initial Loading
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                val elapsed = System.currentTimeMillis() - startTime
                Log.e("AdminDiag", "fetchAnalytics EXCEPTION in ${elapsed}ms: ${e.javaClass.simpleName}: ${e.message?.take(120)}")
                _uiState.value = AnalyticsUiState.Error(
                    message = "Request timed out or failed: ${e.localizedMessage}",
                    previousData = previousData
                )
            } finally {
                currentLoadingRange = -999
            }
        }
    }

    fun fetchMapPoints() {
        mapPointsJob?.cancel()
        mapPointsJob = viewModelScope.launch {
            val startTime = System.currentTimeMillis()
            Log.d("AdminDiag", "fetchMapPoints START")

            try {
                withTimeout(15_000L) {
                    analyticsRepository.getMapPoints(2000).collectLatest { result ->
                        val elapsed = System.currentTimeMillis() - startTime
                        when (result) {
                            is Resource.Success -> {
                                Log.d("AdminDiag", "fetchMapPoints SUCCESS in ${elapsed}ms size=${result.data.size}")
                                _mapPointsState.value = result

                                val clusters = ClusterEngine.computeNormalizedClusters(result.data)
                                _precomputedClusters.value = clusters
                            }
                            is Resource.Error -> {
                                Log.e("AdminDiag", "fetchMapPoints ERROR in ${elapsed}ms: ${result.message.take(120)}")
                                _mapPointsState.value = result
                            }
                            is Resource.Loading -> {
                                _mapPointsState.value = Resource.Loading
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                val elapsed = System.currentTimeMillis() - startTime
                Log.e("AdminDiag", "fetchMapPoints EXCEPTION in ${elapsed}ms: ${e.javaClass.simpleName}: ${e.message?.take(120)}")
                _mapPointsState.value = Resource.Error("Map points request timed out.")
            }
        }
    }
}
