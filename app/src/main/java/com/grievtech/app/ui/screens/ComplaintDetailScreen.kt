package com.grievtech.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun ComplaintDetailScreen(complaintId: String, onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    TrackComplaintScreen(complaintId, onBackClick, modifier, byInternalId = true)
}
