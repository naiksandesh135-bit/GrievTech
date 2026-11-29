package com.grievtech.app.ui.notifications

import com.grievtech.app.data.model.NotificationItem
import com.grievtech.app.data.repository.NotificationRepository
import com.grievtech.app.util.NotificationPreferences
import com.grievtech.app.util.NotificationTextBuilder
import com.grievtech.app.util.Resource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    fun markRead_success_countDrops() = runTest {
        val mockPrefs = mock(NotificationPreferences::class.java)
        `when`(mockPrefs.notificationsEnabled).thenReturn(flowOf(true))

        val viewModel = NotificationViewModel(fakeRepository, mockPrefs)
        viewModel.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(3, viewModel.unreadCount.value)

        viewModel.markRead("n1")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(2, viewModel.unreadCount.value)
    }

    @Test
    fun markRead_failure_rollsBack() = runTest {
        val mockPrefs = mock(NotificationPreferences::class.java)
        `when`(mockPrefs.notificationsEnabled).thenReturn(flowOf(true))

        fakeRepository.shouldFailMarkRead = true
        val viewModel = NotificationViewModel(fakeRepository, mockPrefs)
        viewModel.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(3, viewModel.unreadCount.value)

        viewModel.markRead("n1")
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(3, viewModel.unreadCount.value)
    }

    @Test
    fun markAllRead_clearsUnreadCount() = runTest {
        val mockPrefs = mock(NotificationPreferences::class.java)
        `when`(mockPrefs.notificationsEnabled).thenReturn(flowOf(true))

        val viewModel = NotificationViewModel(fakeRepository, mockPrefs)
        viewModel.refresh()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(3, viewModel.unreadCount.value)

        viewModel.markAllRead()
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(0, viewModel.unreadCount.value)
    }
}

class FakeNotificationRepository : NotificationRepository {

    var shouldFailMarkRead = false

    private val sampleNotifications = mutableListOf(
        NotificationItem(id = "n1", trackingId = "GT-001", isRead = false),
        NotificationItem(id = "n2", trackingId = "GT-002", isRead = false),
        NotificationItem(id = "n3", trackingId = "GT-003", isRead = false)
    )

    private val _notificationsState = MutableStateFlow<Resource<List<NotificationItem>>>(Resource.Success(sampleNotifications))
    override val notificationsState: StateFlow<Resource<List<NotificationItem>>> = _notificationsState.asStateFlow()

    private val _unreadCount = MutableStateFlow(3)
    override val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    override fun refresh(source: String): Flow<Resource<List<NotificationItem>>> = flow {
        emit(Resource.Loading)
        _notificationsState.value = Resource.Success(sampleNotifications)
        _unreadCount.value = sampleNotifications.count { !it.isRead }
        emit(Resource.Success(sampleNotifications))
    }

    override fun fetchUnreadCount(source: String): Flow<Resource<Int>> = flow {
        emit(Resource.Loading)
        val count = sampleNotifications.count { !it.isRead }
        _unreadCount.value = count
        emit(Resource.Success(count))
    }

    override fun markRead(id: String): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        val previousList = (_notificationsState.value as? Resource.Success)?.data.orEmpty()
        val updatedList = previousList.map { if (it.id == id) it.copy(isRead = true) else it }
        _notificationsState.value = Resource.Success(updatedList)
        _unreadCount.value = updatedList.count { !it.isRead }

        if (shouldFailMarkRead) {
            _notificationsState.value = Resource.Success(previousList)
            _unreadCount.value = previousList.count { !it.isRead }
            emit(Resource.Error("Mark read failed"))
        } else {
            val idx = sampleNotifications.indexOfFirst { it.id == id }
            if (idx != -1) sampleNotifications[idx] = sampleNotifications[idx].copy(isRead = true)
            emit(Resource.Success(Unit))
        }
    }

    override fun markAllRead(): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        for (i in sampleNotifications.indices) {
            sampleNotifications[i] = sampleNotifications[i].copy(isRead = true)
        }
        _notificationsState.value = Resource.Success(sampleNotifications)
        _unreadCount.value = 0
        emit(Resource.Success(Unit))
    }

    override fun subscribeRealtimeNotifications(userId: String): Flow<NotificationItem> = flow {
    }

    override fun clearState() {
        _unreadCount.value = 0
        _notificationsState.value = Resource.Success(emptyList())
    }
}
