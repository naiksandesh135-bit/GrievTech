package com.grievtech.app.ui.notifications

import com.grievtech.app.data.model.NotificationItem
import com.grievtech.app.data.repository.NotificationRepository
import com.grievtech.app.util.NotificationPreferences
import com.grievtech.app.util.NotificationTextBuilder
import com.grievtech.app.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeRepository: FakeNotificationRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeRepository = FakeNotificationRepository()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun notificationTextBuilder_formatsBadgeCountCorrectly() {
        assertEquals("0", NotificationTextBuilder.formatBadgeCount(0))
        assertEquals("5", NotificationTextBuilder.formatBadgeCount(5))
        assertEquals("9", NotificationTextBuilder.formatBadgeCount(9))
        assertEquals("9+", NotificationTextBuilder.formatBadgeCount(10))
        assertEquals("9+", NotificationTextBuilder.formatBadgeCount(99))
    }

    @Test
    fun notificationTextBuilder_buildsCorrectText() {
        val item = NotificationItem(
            id = "n1",
            trackingId = "GT-100200",
            status = "In Progress",
            title = "Status Changed"
        )

        assertEquals("Status Changed", NotificationTextBuilder.buildTitle(item))
        assertEquals("Your complaint GT-100200 is now In Progress.", NotificationTextBuilder.buildBody(item))
    }

    @Test
    fun notificationViewModel_fetchesNotificationsAndUnreadCount() = runTest {
        val mockPrefs = mock(NotificationPreferences::class.java)
        `when`(mockPrefs.notificationsEnabled).thenReturn(flowOf(true))

        val viewModel = NotificationViewModel(fakeRepository, mockPrefs)

        testDispatcher.scheduler.advanceUntilIdle()

        val listState = viewModel.notificationsState.value
        assertTrue(listState is Resource.Success)
        assertEquals(2, (listState as Resource.Success).data.size)

        assertEquals(1, viewModel.unreadCount.value)
    }
}

class FakeNotificationRepository : NotificationRepository {

    private val sampleNotifications = mutableListOf(
        NotificationItem(id = "n1", trackingId = "GT-001", isRead = false),
        NotificationItem(id = "n2", trackingId = "GT-002", isRead = true)
    )

    override fun getNotifications(page: Int, pageSize: Int): Flow<Resource<List<NotificationItem>>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(sampleNotifications))
    }

    override fun getUnreadCount(): Flow<Resource<Int>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(sampleNotifications.count { !it.isRead }))
    }

    override fun markRead(id: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        val index = sampleNotifications.indexOfFirst { it.id == id }
        if (index != -1) {
            sampleNotifications[index] = sampleNotifications[index].copy(isRead = true)
        }
        emit(Resource.Success(Unit))
    }

    override fun markAllRead(): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        for (i in sampleNotifications.indices) {
            sampleNotifications[i] = sampleNotifications[i].copy(isRead = true)
        }
        emit(Resource.Success(Unit))
    }

    override fun subscribeRealtimeNotifications(userId: String): Flow<NotificationItem> = flow {
        // No-op for unit test
    }
}
