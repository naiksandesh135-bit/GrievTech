package com.grievtech.app.util

import com.grievtech.app.data.model.Category
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.Priority
import com.grievtech.app.data.model.TrackResult
import com.grievtech.app.data.repository.ComplaintRepository
import com.grievtech.app.ui.chat.ChatSender
import com.grievtech.app.ui.chat.ChatViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class ChatEngineTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun extractTrackingId_formatsCorrectly() {
        assertEquals("GT-123456", ChatEngine.extractTrackingId("Please track GT-123456"))
        assertEquals("GT-654321", ChatEngine.extractTrackingId("status for gt654321"))
        assertEquals("GT-000111", ChatEngine.extractTrackingId("GT000111"))
        assertEquals(null, ChatEngine.extractTrackingId("no tracking id here"))
    }

    @Test
    fun detectIntent_matchesKeywords() {
        assertEquals(ChatIntent.GREETING, ChatEngine.detectIntent("Hello assistant"))
        assertEquals(ChatIntent.GREETING, ChatEngine.detectIntent("Namaskara"))
        assertEquals(ChatIntent.SUBMIT_HELP, ChatEngine.detectIntent("How do I submit a new complaint?"))
        assertEquals(ChatIntent.STATUS_HELP, ChatEngine.detectIntent("What does In Progress status mean?"))
        assertEquals(ChatIntent.PHOTO_LOCATION_HELP, ChatEngine.detectIntent("Do I need location GPS for photo?"))
        assertEquals(ChatIntent.EMERGENCY_HELP, ChatEngine.detectIntent("Is open manhole an emergency?"))
        assertEquals(ChatIntent.TRACKING_LOOKUP, ChatEngine.detectIntent("Check GT-999999"))
        assertEquals(ChatIntent.UNKNOWN, ChatEngine.detectIntent("xyz123 random text"))
    }

    @Test
    fun chatViewModel_validTrackingId_repliesWithSummary() = runTest {
        val fakeRepo = FakeComplaintRepositoryForChat()
        val viewModel = ChatViewModel(fakeRepo)

        viewModel.sendMessage("Track GT-112233")
        testDispatcher.scheduler.advanceUntilIdle()

        val messages = viewModel.messages.value
        assertTrue(messages.size >= 2)

        val lastMsg = messages.last()
        assertEquals(ChatSender.BOT, lastMsg.sender)
        assertTrue(lastMsg.text.contains("Found Grievance GT-112233"))
        assertEquals(1, lastMsg.quickReplies.size)
        assertEquals("Open details", lastMsg.quickReplies.first().label)
    }
}

class FakeComplaintRepositoryForChat : ComplaintRepository {
    override fun getComplaints() = flow {
        emit(Resource.Success(emptyList<Complaint>()))
    }

    override suspend fun trackByTrackingId(trackingId: String): Resource<TrackResult> {
        return if (trackingId == "GT-112233") {
            val res = TrackResult(
                trackingId = "GT-112233",
                title = "Pothole Test",
                category = Category.POTHOLES,
                status = ComplaintStatus.IN_PROGRESS,
                priority = Priority.NORMAL
            )
            Resource.Success(res)
        } else {
            Resource.Error("Not found")
        }
    }

    override fun createComplaint(complaint: Complaint, media: MediaProcessResult?) = flow {
        emit(Resource.Error("Not implemented"))
    }
}
