package com.grievtech.app.data.model

enum class AdminViewMode {
    ALL,
    EMERGENCY_OPEN,
    GROUPED_ONLY,
    PENDING
}

data class AdminFilter(
    val search: String = "",
    val status: ComplaintStatus? = null,
    val category: Category? = null,
    val priority: Priority? = null,
    val viewMode: AdminViewMode = AdminViewMode.ALL
) {
    fun activeCount(): Int {
        var count = 0
        if (search.isNotBlank()) count++
        if (status != null) count++
        if (category != null) count++
        if (priority != null) count++
        if (viewMode != AdminViewMode.ALL) count++
        return count
    }

    fun sanitizeSearch(): String {
        return search.trim()
            .replace("%", "\\%")
            .replace("_", "\\_")
    }
}
