package com.grievtech.app.ui.admin

import com.grievtech.app.data.model.AdminFilter
import com.grievtech.app.data.model.AdminStats
import com.grievtech.app.data.model.AdminViewMode
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.Priority
import com.grievtech.app.data.model.TrackEvent
import com.grievtech.app.data.repository.AdminRepository
import com.grievtech.app.util.CsvEscape
import com.grievtech.app.util.CsvExporter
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var fakeAdminRepository: FakeAdminRepository
    private lateinit var viewModel: AdminViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        fakeAdminRepository = FakeAdminRepository()
        viewModel = AdminViewModel(fakeAdminRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun adminFilter_activeCountAndSanitization() {
        val defaultFilter = AdminFilter()
        assertEquals(0, defaultFilter.activeCount())

        val activeFilter = AdminFilter(
            search = "GT-123456",
            status = ComplaintStatus.SUBMITTED,
            viewMode = AdminViewMode.EMERGENCY_OPEN
        )
        assertEquals(3, activeFilter.activeCount())
        assertEquals("GT-123456", activeFilter.sanitizeSearch())

        val sqlInjectFilter = AdminFilter(search = "%test_item%")
        assertEquals("\\%test\\_item\\%", sqlInjectFilter.sanitizeSearch())
    }

    @Test
    fun csvEscape_escapesCommasQuotesAndFormulaInjection() {
        assertEquals("Normal Text", CsvEscape.escapeCell("Normal Text"))
        assertEquals("\"Text, with comma\"", CsvEscape.escapeCell("Text, with comma"))
        assertEquals("\"Text with \"\"quotes\"\"\"", CsvEscape.escapeCell("Text with \"quotes\""))
        assertEquals("'+12345", CsvEscape.escapeCell("+12345"))
        assertEquals("'=SUM(A1:A10)", CsvEscape.escapeCell("=SUM(A1:A10)"))
    }

    @Test
    fun csvExporter_generatesUtf8BomAndFormattedRows() {
        val complaints = listOf(
            Complaint(
                id = "c1",
                trackingId = "GT-100001",
                title = "Damaged Road",
                description = "Dangerous pothole =100",
                priority = Priority.EMERGENCY,
                status = ComplaintStatus.SUBMITTED
            )
        )

        val csvBytes = CsvExporter.exportToCsvBytes(complaints)
        assertNotNull(csvBytes)
        assertTrue(csvBytes.size > 3)
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
    }

    @Test
    fun csvExporter_largeList1200Rows_exportsHeaderAndExact1200DataRows() {
        val largeList = List(1200) { index ->
            Complaint(
                id = "comp_$index",
                trackingId = "GT-${100000 + index}",
                title = "Complaint #$index",
                description = "Sample description for $index"
            )
        }

        val csvBytes = CsvExporter.exportToCsvBytes(largeList)
        assertNotNull(csvBytes)

        val csvString = String(csvBytes, Charsets.UTF_8)
        val lines = csvString.lines().filter { it.isNotBlank() }

        // 1 Header line + 1200 data lines = 1201 lines total
        assertEquals(1201, lines.size)
        assertTrue(lines[0].contains("tracking_id,category,title"))
    }

    @Test
    fun fetchStatsAndComplaints_loadsDataSuccessfully() = runTest {
        viewModel.refreshAll()
        testDispatcher.scheduler.advanceUntilIdle()

        val statsResult = viewModel.statsState.value
        assertTrue(statsResult is Resource.Success)
        assertEquals(10, (statsResult as Resource.Success).data.total)

        val complaintsResult = viewModel.complaintsState.value
        assertTrue(complaintsResult is Resource.Success)
        assertEquals(1, (complaintsResult as Resource.Success).data.size)
    }
}

class FakeAdminRepository : AdminRepository {
    override fun getStats(): Flow<Resource<AdminStats>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(AdminStats(total = 10, emergencyOpen = 2, resolved = 5)))
    }

    override fun getComplaints(
        filter: AdminFilter,
        page: Int,
        pageSize: Int
    ): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(listOf(Complaint(id = "comp_1", trackingId = "GT-100001", title = "Pothole"))))
    }

    override fun getComplaint(id: String): Flow<Resource<Complaint>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(Complaint(id = id, trackingId = "GT-100001")))
    }

    override fun getChildren(parentId: String): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(emptyList()))
    }

    override fun getHistory(complaintId: String): Flow<Resource<List<TrackEvent>>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(emptyList()))
    }

    override fun updateStatus(
        id: String,
        newStatus: ComplaintStatus,
        note: String
    ): Flow<Resource<Unit>> = flow {
        emit(Resource.Loading)
        emit(Resource.Success(Unit))
    }

    override fun exportAll(
        filter: AdminFilter,
        onProgress: ((Int) -> Unit)?
    ): Flow<Resource<List<Complaint>>> = flow {
        emit(Resource.Loading)
        val sampleList = listOf(Complaint(id = "comp_1", trackingId = "GT-100001"))
        onProgress?.invoke(sampleList.size)
        emit(Resource.Success(sampleList))
    }
}
