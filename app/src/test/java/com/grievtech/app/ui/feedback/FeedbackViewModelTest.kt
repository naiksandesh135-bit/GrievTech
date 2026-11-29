package com.grievtech.app.ui.feedback

import com.grievtech.app.data.model.FeedbackCommentItem
import com.grievtech.app.data.model.FeedbackSummary
import com.grievtech.app.data.model.RatingDistributionItem
import com.grievtech.app.data.repository.FeedbackRepository
import com.grievtech.app.util.Resource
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
class FeedbackViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeFeedbackRepository
    private lateinit var citizenViewModel: CitizenFeedbackViewModel
    private lateinit var adminViewModel: AdminFeedbackViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeFeedbackRepository()
        citizenViewModel = CitizenFeedbackViewModel(fakeRepository)
        adminViewModel = AdminFeedbackViewModel(fakeRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun citizenFeedback_invalidRating_emitsError() = runTest {
        citizenViewModel.submitFeedback(0, "Invalid")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = citizenViewModel.submitState.value
        assertTrue(state is FeedbackSubmitState.Error)
        assertEquals("Please select a rating between 1 and 5 stars.", (state as FeedbackSubmitState.Error).message)
    }

    @Test
    fun citizenFeedback_validRating_submitsSuccessfully() = runTest {
        citizenViewModel.submitFeedback(5, "Great app!")
        testDispatcher.scheduler.advanceUntilIdle()

        val state = citizenViewModel.submitState.value
        assertTrue(state is FeedbackSubmitState.Success)
    }

    @Test
    fun adminFeedback_fetchesSummarySuccessfully() = runTest {
        adminViewModel.fetchSummary()
        testDispatcher.scheduler.advanceUntilIdle()

        val state = adminViewModel.summaryState.value
        assertTrue(state is Resource.Success)
        val summary = (state as Resource.Success).data
        assertEquals(10, summary.count)
        assertEquals(4.5, summary.average, 0.01)
        assertEquals(1, summary.recent.size)
    }
}

class FakeFeedbackRepository : FeedbackRepository {

    var shouldFailRateLimit = false

    override fun submitFeedback(rating: Int, comment: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        if (shouldFailRateLimit) {
            emit(Resource.Error("You already sent feedback recently. Please try again later."))
        } else {
            emit(Resource.Success(Unit))
        }
    }

    override fun getFeedbackSummary(): Flow<Resource<FeedbackSummary>> = flow {
        emit(Resource.Loading)
        emit(
            Resource.Success(
                FeedbackSummary(
                    count = 10,
                    average = 4.5,
                    distribution = listOf(
                        RatingDistributionItem(5, 6),
                        RatingDistributionItem(4, 4)
                    ),
                    recent = listOf(
                        FeedbackCommentItem(5, "Great service", "2025-02-28T10:00:00Z", "John Doe")
                    )
                )
            )
        )
    }
}
