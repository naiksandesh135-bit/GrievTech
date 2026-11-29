package com.grievtech.app.ui.admin

import androidx.lifecycle.SavedStateHandle
import com.grievtech.app.data.model.AnalyticsData
import com.grievtech.app.data.model.DepartmentCount
import com.grievtech.app.data.model.MapPoint
import com.grievtech.app.data.model.MonthCount
import com.grievtech.app.data.repository.AnalyticsRepository
import com.grievtech.app.util.ClusterEngine
import com.grievtech.app.util.Resource
import com.grievtech.app.util.ZoneColorType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeAnalyticsRepository: FakeAnalyticsRepository
    private lateinit var viewModel: AnalyticsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeAnalyticsRepository = FakeAnalyticsRepository()
        viewModel = AnalyticsViewModel(fakeAnalyticsRepository, SavedStateHandle())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun clusterEngine_zoneThresholds() {
        // Count < 5 -> GREEN
        val pointsGreen = listOf(
            MapPoint(id = "1", reports = 4, lat = 12.97, lng = 77.59)
        )
        val clustersGreen = ClusterEngine.clusterPoints(pointsGreen) { lat, lng -> Pair(lat * 100, lng * 100) }
        assertEquals(1, clustersGreen.size)
        assertEquals(ZoneColorType.GREEN, clustersGreen[0].zoneColorType)

        // Count = 5 -> ORANGE
        val pointsOrange5 = listOf(
            MapPoint(id = "1", reports = 5, lat = 12.97, lng = 77.59)
        )
        val clustersOrange5 = ClusterEngine.clusterPoints(pointsOrange5) { lat, lng -> Pair(lat * 100, lng * 100) }
        assertEquals(ZoneColorType.ORANGE, clustersOrange5[0].zoneColorType)

        // Count = 9 -> ORANGE
        val pointsOrange9 = listOf(
            MapPoint(id = "1", reports = 9, lat = 12.97, lng = 77.59)
        )
        val clustersOrange9 = ClusterEngine.clusterPoints(pointsOrange9) { lat, lng -> Pair(lat * 100, lng * 100) }
        assertEquals(ZoneColorType.ORANGE, clustersOrange9[0].zoneColorType)

        // Count = 10 -> RED
        val pointsRed10 = listOf(
            MapPoint(id = "1", reports = 10, lat = 12.97, lng = 77.59)
        )
        val clustersRed10 = ClusterEngine.clusterPoints(pointsRed10) { lat, lng -> Pair(lat * 100, lng * 100) }
        assertEquals(ZoneColorType.RED, clustersRed10[0].zoneColorType)
    }

    @Test
    fun clusterEngine_emptyPoints_returnsEmptyList() {
        val clusters = ClusterEngine.clusterPoints(emptyList()) { lat, lng -> Pair(lat, lng) }
        assertTrue(clusters.isEmpty())
    }

    @Test
    fun clusterEngine_formatAvgResolutionTime() {
        assertEquals("N/A", ClusterEngine.formatAvgResolutionTime(null))
        assertEquals("N/A", ClusterEngine.formatAvgResolutionTime(-5.0))
        assertEquals("12h", ClusterEngine.formatAvgResolutionTime(12.5))
        assertEquals("1d 12h", ClusterEngine.formatAvgResolutionTime(36.0))
        assertEquals("2d 4h", ClusterEngine.formatAvgResolutionTime(52.0))
    }

    @Test
    fun clusterEngine_calculatePercentage() {
        assertEquals(0, ClusterEngine.calculatePercentage(5, 0))
        assertEquals(50, ClusterEngine.calculatePercentage(5, 10))
        assertEquals(33, ClusterEngine.calculatePercentage(1, 3))
        assertEquals(100, ClusterEngine.calculatePercentage(10, 10))
    }

    @Test
    fun analyticsViewModel_fetchesDataAndUpdatesState() = runTest {
        viewModel.refreshAll()
        testDispatcher.scheduler.advanceUntilIdle()

        val uiState = viewModel.uiState.value
        assertTrue(uiState is AnalyticsUiState.Content)
        assertEquals(25, (uiState as AnalyticsUiState.Content).data.total)

        val mapRes = viewModel.mapPointsState.value
        assertTrue(mapRes is Resource.Success)
        assertEquals(1, (mapRes as Resource.Success).data.size)
    }
}

class FakeAnalyticsRepository : AnalyticsRepository {
    override fun getAnalytics(days: Int?): Flow<Resource<AnalyticsData>> = flow {
        emit(Resource.Loading)
        emit(
            Resource.Success(
                AnalyticsData(
                    total = 25,
                    pending = 5,
                    inProgress = 8,
                    resolvedClosed = 12,
                    avgResolutionHours = 28.5,
                    byDepartment = listOf(DepartmentCount("Garbage", 10), DepartmentCount("Water", 15)),
                    monthly = listOf(MonthCount("2024-10", 12), MonthCount("2024-11", 13))
                )
            )
        )
    }

    override fun getMapPoints(limit: Int): Flow<Resource<List<MapPoint>>> = flow {
        emit(Resource.Loading)
        emit(
            Resource.Success(
                listOf(
                    MapPoint(id = "m1", trackingId = "GT-888888", title = "Pothole Test", lat = 12.9716, lng = 77.5946, reports = 3)
                )
            )
        )
    }
}
