package com.grievtech.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.grievtech.app.R
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.MediaType
import com.grievtech.app.ui.admin.AdminDetailViewModel
import com.grievtech.app.ui.admin.StatusUpdateUiState
import com.grievtech.app.ui.components.ErrorBanner
import com.grievtech.app.ui.components.GrievButton
import com.grievtech.app.ui.components.GrievButtonType
import com.grievtech.app.ui.components.GrievTopBar
import com.grievtech.app.ui.components.PriorityBadge
import com.grievtech.app.ui.components.StatusChip
import com.grievtech.app.ui.components.StatusTimeline
import com.grievtech.app.ui.theme.Elevation
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.DateFormatter
import com.grievtech.app.util.Resource
import com.grievtech.app.util.labelResource
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminComplaintDetailScreen(
    complaintId: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminDetailViewModel = hiltViewModel()
) {
    val complaintState by viewModel.complaintState.collectAsState()
    val historyState by viewModel.historyState.collectAsState()
    val childrenState by viewModel.childrenState.collectAsState()
    val updateState by viewModel.updateState.collectAsState()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var isUpdateSheetOpen by remember { mutableStateOf(false) }

    LaunchedEffect(complaintId) {
        viewModel.loadComplaintDetail(complaintId)
    }

    LaunchedEffect(updateState) {
        when (updateState) {
            is StatusUpdateUiState.Success -> {
                isUpdateSheetOpen = false
                viewModel.clearUpdateState()
                snackStateLaunch(coroutineScope, snackbarHostState, "Complaint status updated successfully!")
            }
            is StatusUpdateUiState.Error -> {
                val msg = (updateState as StatusUpdateUiState.Error).message
                snackStateLaunch(coroutineScope, snackbarHostState, msg)
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            GrievTopBar(
                title = "Complaint Detail",
                subtitle = "Grievance Administration",
                onBackClick = onBackClick
            )
        },
        bottomBar = {
            val complaint = (complaintState as? Resource.Success)?.data
            if (complaint != null) {
                Surface(
                    shadowElevation = Elevation.medium,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                    ) {
                        GrievButton(
                            text = "Update Status",
                            onClick = { isUpdateSheetOpen = true },
                            type = GrievButtonType.PRIMARY,
                            modifier = Modifier.weight(1f)
                        )

                        GrievButton(
                            text = "Map Trace",
                            onClick = {
                                val lat = complaint.latitude
                                val lng = complaint.longitude
                                if (lat != null && lng != null && !(lat == 0.0 && lng == 0.0)) {
                                    val mapsIntent = Intent(
                                        Intent.ACTION_VIEW,
                                        Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
                                    )
                                    context.startActivity(mapsIntent)
                                } else {
                                    Toast.makeText(context, "No location coordinates for Map Trace.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            type = GrievButtonType.SECONDARY,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (val result = complaintState) {
                is Resource.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is Resource.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.Center
                    ) {
                        ErrorBanner(
                            message = result.message,
                            onRetry = viewModel::refresh
                        )
                    }
                }
                is Resource.Success -> {
                    val complaint = result.data
                    val history = (historyState as? Resource.Success)?.data.orEmpty()
                    val children = (childrenState as? Resource.Success)?.data.orEmpty()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = Shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                        ) {
                            Column(modifier = Modifier.padding(Spacing.md)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = complaint.trackingId,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Tracking ID", complaint.trackingId))
                                            Toast.makeText(context, "Tracking ID copied!", Toast.LENGTH_SHORT).show()
                                        }) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = "Copy Tracking ID",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                        StatusChip(status = complaint.status)
                                        PriorityBadge(priority = complaint.priority)
                                    }
                                }
                            }
                        }

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = Shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(modifier = Modifier.padding(Spacing.md)) {
                                Text(
                                    text = complaint.category.labelResource(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(Spacing.xxs))
                                Text(
                                    text = complaint.title,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(Spacing.xs))
                                Text(
                                    text = complaint.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(modifier = Modifier.height(Spacing.md))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Submitted by: ${complaint.profiles?.fullName ?: "Citizen User"}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        complaint.profiles?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                                            Text(
                                                text = "Phone: $phone",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    complaint.profiles?.phone?.takeIf { it.isNotBlank() }?.let { phone ->
                                        IconButton(onClick = {
                                            val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                            context.startActivity(dialIntent)
                                        }) {
                                            Icon(
                                                imageVector = Icons.Default.Call,
                                                contentDescription = "Call Submitter",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(Spacing.sm))
                                Text(
                                    text = "Submitted: ${DateFormatter.formatDate(complaint.createdAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }

                        complaint.mediaUrl?.takeIf { it.startsWith("https://") }?.let { mediaUrl ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = Shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(Spacing.md)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Attached Evidence",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )

                                        Surface(
                                            shape = CircleShape,
                                            color = if (complaint.photoGeotagged) Color(0xFF2E7D32) else MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = if (complaint.photoGeotagged) "Geotagged" else (complaint.locationSource ?: "Device GPS"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (complaint.photoGeotagged) Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    if (complaint.mediaType == MediaType.IMAGE) {
                                        AsyncImage(
                                            model = mediaUrl,
                                            contentDescription = "Evidence Image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(200.dp)
                                                .clip(Shapes.small)
                                        )
                                    }

                                    TextButton(onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(mediaUrl)))
                                        }
                                    }) {
                                        Text("Open High-Res Evidence")
                                    }
                                }
                            }
                        }

                        val hasLocation = complaint.latitude != null && complaint.longitude != null &&
                                !(complaint.latitude == 0.0 && complaint.longitude == 0.0)

                        if (hasLocation) {
                            val lat = complaint.latitude!!
                            val lng = complaint.longitude!!
                            val latLng = LatLng(lat, lng)

                            LaunchedEffect(latLng) {
                                Log.d("GrievTechAdmin", "AdminDiag mapLoadState: Loading map centered at $lat, $lng")
                            }

                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        val mapsIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
                                        )
                                        context.startActivity(mapsIntent)
                                    },
                                shape = Shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(Spacing.md)) {
                                    Text(
                                        text = if (complaint.locationSource == "photo_exif") "Location from photo" else "Device GPS Location",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(Spacing.xs))
                                    Text(
                                        text = complaint.address ?: String.format(Locale.US, "%.4f° N, %.4f° E", lat, lng),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Spacer(modifier = Modifier.height(Spacing.sm))

                                    val cameraPositionState = rememberCameraPositionState {
                                        position = CameraPosition.fromLatLngZoom(latLng, 16f)
                                    }

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(200.dp)
                                            .clip(Shapes.small)
                                    ) {
                                        GoogleMap(
                                            modifier = Modifier.fillMaxSize(),
                                            cameraPositionState = cameraPositionState,
                                            uiSettings = MapUiSettings(
                                                scrollGesturesEnabled = false,
                                                zoomGesturesEnabled = false,
                                                zoomControlsEnabled = true
                                            )
                                        ) {
                                            Marker(
                                                state = MarkerState(position = latLng),
                                                title = complaint.trackingId,
                                                snippet = complaint.address
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = Shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(Spacing.md)) {
                                    Text(
                                        text = "Location Information",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(Spacing.xs))
                                    Text(
                                        text = "No valid location coordinates available for this complaint.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        StatusTimeline(
                            history = history,
                            currentStatus = complaint.status
                        )

                        if (children.isNotEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = Shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(Spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                                ) {
                                    Text(
                                        text = "Grouped Duplicate Reports (${children.size})",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    children.forEach { child ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = Spacing.xs),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = child.trackingId,
                                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = "By: ${child.profiles?.fullName ?: "Citizen User"} • ${DateFormatter.formatDate(child.createdAt)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusChip(status = child.status)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isUpdateSheetOpen) {
        val complaint = (complaintState as? Resource.Success)?.data
        if (complaint != null) {
            val sheetState = rememberModalBottomSheetState()
            var selectedStatus by remember { mutableStateOf(complaint.status) }
            var noteText by remember { mutableStateOf("") }
            var noteError by remember { mutableStateOf<String?>(null) }

            ModalBottomSheet(
                onDismissRequest = { isUpdateSheetOpen = false },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.lg)
                ) {
                    Text(
                        text = "Update Complaint Status",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(Spacing.md))

                    Text(
                        text = "Forward Status Transitions Only:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(Spacing.xs))

                    ComplaintStatus.entries.forEach { status ->
                        val isAllowed = viewModel.isStatusTransitionAllowed(complaint.status, status)
                        val isSelected = selectedStatus == status
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = isAllowed) { selectedStatus = status }
                                .padding(vertical = Spacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedStatus = status },
                                enabled = isAllowed
                            )
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Text(
                                text = status.labelResource(),
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isAllowed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.md))

                    val isNoteRequired = viewModel.isNoteRequiredForStatus(selectedStatus)
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = {
                            noteText = it.take(300)
                            if (noteError != null) noteError = null
                        },
                        label = { Text(if (isNoteRequired) "Resolution Note (Required)" else "Note (Optional)") },
                        isError = noteError != null,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3
                    )
                    if (noteError != null) {
                        Text(
                            text = noteError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.lg))

                    if (updateState is StatusUpdateUiState.Loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(Spacing.sm))
                    }

                    GrievButton(
                        text = "Confirm Status Update",
                        onClick = {
                            if (selectedStatus == complaint.status) {
                                noteError = "Please select a new status to update."
                            } else if (isNoteRequired && noteText.isBlank()) {
                                noteError = "A resolution note is required when marking as Resolved or Closed."
                            } else {
                                viewModel.updateComplaintStatus(selectedStatus, noteText)
                            }
                        },
                        enabled = updateState !is StatusUpdateUiState.Loading && selectedStatus != complaint.status,
                        type = GrievButtonType.PRIMARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun snackStateLaunch(
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    hostState: SnackbarHostState,
    message: String
) {
    coroutineScope.launch {
        hostState.showSnackbar(message)
    }
}
