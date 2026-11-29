package com.grievtech.app.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateFormatter {

    fun formatDate(rawDateStr: String?): String {
        if (rawDateStr == null || rawDateStr.trim().isEmpty()) return "N/A"
        return try {
            val strToParse = rawDateStr.take(19)
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val date: Date = isoFormat.parse(strToParse) ?: return rawDateStr.take(10)
            val outputFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).apply {
                timeZone = TimeZone.getDefault()
            }
            outputFormat.format(date)
        } catch (e: Exception) {
            rawDateStr.replace('T', ' ').take(16)
        }
    }
}
