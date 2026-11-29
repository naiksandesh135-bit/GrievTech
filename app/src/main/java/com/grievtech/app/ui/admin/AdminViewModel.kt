package com.grievtech.app.ui.admin

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.model.AdminFilter
import com.grievtech.app.data.model.AdminStats
import com.grievtech.app.data.model.AdminViewMode
import com.grievtech.app.data.model.Category
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.Priority
import com.grievtech.app.data.repository.AdminRepository
import com.grievtech.app.util.CsvEscape
import com.grievtech.app.util.CsvExporter
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ExportResultData(
    val uri: Uri,
    val rowCount: Int,
    val sizeBytes: Long
)

@HiltViewModel
class AdminViewModel @Inject constructor(
    private val adminRepository: AdminRepository
) : ViewModel() {

    private val _statsState = MutableStateFlow<Resource<AdminStats>>(Resource.Loading)
    val statsState: StateFlow<Resource<AdminStats>> = _statsState.asStateFlow()

    private val _complaintsState = MutableStateFlow<Resource<List<Complaint>>>(Resource.Loading)
    val complaintsState: StateFlow<Resource<List<Complaint>>> = _complaintsState.asStateFlow()

    private val _filter = MutableStateFlow(AdminFilter())
    val filter: StateFlow<AdminFilter> = _filter.asStateFlow()

    private val _exportProgress = MutableStateFlow<String?>(null)
    val exportProgress: StateFlow<String?> = _exportProgress.asStateFlow()

    private val _exportResult = MutableStateFlow<Resource<ExportResultData>?>(null)
    val exportResult: StateFlow<Resource<ExportResultData>?> = _exportResult.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        fetchStats()
        fetchComplaints()
    }

    fun fetchStats() {
        viewModelScope.launch {
            adminRepository.getStats().collectLatest { result ->
                _statsState.value = result
            }
        }
    }

    fun fetchComplaints() {
        viewModelScope.launch {
            adminRepository.getComplaints(_filter.value).collectLatest { result ->
                _complaintsState.value = result
            }
        }
    }

    fun setViewMode(mode: AdminViewMode) {
        _filter.update { it.copy(viewMode = mode) }
        fetchComplaints()
    }

    fun setStatusFilter(status: ComplaintStatus?) {
        _filter.update { it.copy(status = status) }
        fetchComplaints()
    }

    fun setCategoryFilter(category: Category?) {
        _filter.update { it.copy(category = category) }
        fetchComplaints()
    }

    fun setPriorityFilter(priority: Priority?) {
        _filter.update { it.copy(priority = priority) }
        fetchComplaints()
    }

    fun onSearchQueryChanged(query: String) {
        _filter.update { it.copy(search = query) }
        fetchComplaints()
    }

    fun clearFilters() {
        _filter.value = AdminFilter()
        fetchComplaints()
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _exportProgress.value = "Starting export..."
            Log.d("GrievTechAdmin", "AdminDiag export starting for URI: $uri")
            try {
                var fetchedCount = 0
                val activeFilter = _filter.value

                context.contentResolver.openOutputStream(uri, "wt")?.use { outputStream ->
                    outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(CsvExporter.HEADERS.joinToString(",") { CsvEscape.escapeCell(it) })
                        writer.write("\r\n")

                        adminRepository.exportAll(activeFilter) { count ->
                            _exportProgress.value = "Fetched $count records..."
                        }.collectLatest { result ->
                            if (result is Resource.Success) {
                                fetchedCount = result.data.size
                                for (complaint in result.data) {
                                    writer.write(CsvExporter.buildCsvRowString(complaint))
                                    writer.write("\r\n")
                                }
                                writer.flush()
                            }
                        }
                    }
                }

                val fileSize = queryFileSize(context, uri)
                Log.d("GrievTechAdmin", "AdminDiag export fetched=$fetchedCount written=$fetchedCount bytes=$fileSize")

                if (fileSize <= 3L) {
                    try {
                        DocumentsContract.deleteDocument(context.contentResolver, uri)
                    } catch (ignored: Exception) {}
                    _exportResult.value = Resource.Error("Export failed, the file is empty")
                } else {
                    _exportResult.value = Resource.Success(
                        ExportResultData(uri = uri, rowCount = fetchedCount, sizeBytes = fileSize)
                    )
                }
            } catch (e: Exception) {
                Log.e("GrievTechAdmin", "AdminDiag export error: ${e.javaClass.simpleName}: ${e.message?.take(120)}")
                _exportResult.value = Resource.Error("Export failed: ${e.localizedMessage}")
            } finally {
                _exportProgress.value = null
            }
        }
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIndex != -1 && cursor.moveToFirst()) {
                    cursor.getLong(sizeIndex)
                } else 0L
            } ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    fun clearExportResult() {
        _exportResult.value = null
    }

    suspend fun generateCsvBytes(): ByteArray? {
        val result = adminRepository.exportAll(_filter.value).first { it !is Resource.Loading }
        return if (result is Resource.Success) {
            CsvExporter.exportToCsvBytes(result.data)
        } else {
            null
        }
    }
}
