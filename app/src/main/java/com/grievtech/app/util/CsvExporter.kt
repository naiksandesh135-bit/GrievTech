package com.grievtech.app.util

import com.grievtech.app.data.model.Complaint

object CsvExporter {

    val HEADERS = listOf(
        "tracking_id",
        "category",
        "title",
        "description",
        "priority",
        "status",
        "submitter_name",
        "submitter_phone",
        "address",
        "latitude",
        "longitude",
        "location_source",
        "photo_geotagged",
        "media_url",
        "report_count",
        "grouped_under",
        "created_at",
        "updated_at",
        "resolved_at"
    )

    fun buildCsvRowString(complaint: Complaint): String {
        val row = listOf(
            complaint.trackingId,
            complaint.category.dbValue,
            complaint.title,
            complaint.description,
            complaint.priority.name,
            complaint.status.dbValue,
            complaint.profiles?.fullName ?: "",
            complaint.profiles?.phone ?: "",
            complaint.address ?: "",
            complaint.latitude?.toString() ?: "",
            complaint.longitude?.toString() ?: "",
            complaint.locationSource ?: "device_gps",
            complaint.photoGeotagged.toString(),
            complaint.mediaUrl ?: "",
            complaint.reportCount.toString(),
            complaint.duplicateOf ?: "",
            complaint.createdAt ?: "",
            complaint.updatedAt ?: "",
            complaint.resolvedAt ?: ""
        )
        return row.joinToString(",") { CsvEscape.escapeCell(it) }
    }

    fun exportToCsvBytes(complaints: List<Complaint>): ByteArray {
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.append(HEADERS.joinToString(",") { CsvEscape.escapeCell(it) }).append("\r\n")

        for (complaint in complaints) {
            sb.append(buildCsvRowString(complaint)).append("\r\n")
        }

        return sb.toString().toByteArray(Charsets.UTF_8)
    }
}
