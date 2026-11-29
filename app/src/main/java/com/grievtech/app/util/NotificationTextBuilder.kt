package com.grievtech.app.util

import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.NotificationItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object NotificationTextBuilder {

    fun buildTitle(item: NotificationItem): String {
        return if (item.title.isNotBlank()) item.title else "Complaint Status Update"
    }

    fun buildBody(item: NotificationItem): String {
        val tracking = item.trackingId.ifBlank { "Grievance" }
        val statusEnum = ComplaintStatus.entries.find { it.dbValue.equals(item.status, ignoreCase = true) }
        val statusLabel = statusEnum?.value ?: item.status
        return "Your complaint $tracking is now $statusLabel."
    }

    fun formatBadgeCount(count: Int): String {
        return if (count > 9) "9+" else count.toString()
    }

    fun isToday(createdAtStr: String?): Boolean {
        if (createdAtStr.isNullOrBlank()) return false
        return try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val createdDate = isoFormat.parse(createdAtStr.take(19)) ?: return false

            val fmt = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
            val todayStr = fmt.format(Date())
            val createdStr = fmt.format(createdDate)

            todayStr == createdStr
        } catch (e: Exception) {
            false
        }
    }
}
