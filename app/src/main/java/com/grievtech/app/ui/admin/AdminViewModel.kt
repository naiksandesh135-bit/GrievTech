package com.grievtech.app.ui.admin

import android.content.Context
import android.net.Uri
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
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

    fun exportCsvDirect(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _exportProgress.value = "Starting export..."
            val activeFilter = _filter.value
            val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmm", java.util.Locale.US).format(java.util.Date())
            val fileName = "grievtech_complaints_$timestamp.csv"

            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val cacheFile = File(exportsDir, fileName)

            try {
                var fetchedCount = 0

                cacheFile.outputStream().buffered().use { outputStream ->
                    outputStream.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                    outputStream.writer(Charsets.UTF_8).use { writer ->
                        writer.write(CsvExporter.HEADERS.joinToString(",") { CsvEscape.escapeCell(it) })
                        writer.write("\r\n")

                        adminRepository.exportAll(activeFilter) { count ->
                            _exportProgress.value = "Exporting $count..."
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

                val fileSize = cacheFile.length()
                Log.d("GrievTechAdmin", "AdminDiag export fetched=$fetchedCount rows written=$fetchedCount bytes=$fileSize path=$fileName")

                if (fetchedCount == 0) {
                    _exportResult.value = Resource.Error("No complaints match the current filters.")
                    return@launch
                }

                if (fileSize <= 3L) {
                    cacheFile.delete()
                    _exportResult.value = Resource.Error("Export failed, the file is empty.")
                    return@launch
                }

                var publicUri: Uri? = null
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    try {
                        val contentValues = android.content.ContentValues().apply {
                            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                            put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                            put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
                        }
                        val downloadUri = context.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                        if (downloadUri != null) {
                            context.contentResolver.openOutputStream(downloadUri)?.use { os ->
                                cacheFile.inputStream().copyTo(os)
                            }
                            publicUri = downloadUri
                        }
                    } catch (e: Exception) {
                        Log.w("GrievTechAdmin", "Failed to copy to Downloads: ${e.message}")
                    }
                }

                val contentUri = publicUri ?: androidx.core.content.FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    cacheFile
                )

                _exportResult.value = Resource.Success(
                    ExportResultData(
                        uri = contentUri,
                        rowCount = fetchedCount,
                        sizeBytes = fileSize
                    )
                )
            } catch (e: Exception) {
                Log.e("GrievTechAdmin", "AdminDiag export error: ${e.javaClass.simpleName}: ${e.message?.take(120)}")
                _exportResult.value = Resource.Error("Export failed: ${e.localizedMessage}")
            } finally {
                _exportProgress.value = null
            }
        }
    }

    fun clearExportResult() {
        _exportResult.value = null
    }
}
