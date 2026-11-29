package com.grievtech.app.ui.screens

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.grievtech.app.R
import com.grievtech.app.data.model.AdminStats
import com.grievtech.app.data.model.AdminViewMode
import com.grievtech.app.data.model.Category
import com.grievtech.app.data.model.Complaint
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.Priority
import com.grievtech.app.data.model.Profile
import com.grievtech.app.data.model.UserRole
import com.grievtech.app.ui.admin.AdminViewModel
import com.grievtech.app.ui.components.EmptyState
import com.grievtech.app.ui.components.ErrorBanner
import com.grievtech.app.ui.components.GrievButton
import com.grievtech.app.ui.components.GrievButtonType
import com.grievtech.app.ui.components.GrievTopBar
import com.grievtech.app.ui.components.LanguageSelector
import com.grievtech.app.ui.components.PriorityBadge
import com.grievtech.app.ui.components.ShimmerCardSkeleton
import com.grievtech.app.ui.components.StatCard
import com.grievtech.app.ui.components.StatusChip
import com.grievtech.app.ui.theme.Elevation
import com.grievtech.app.ui.theme.GrievTechTheme
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.DateFormatter
import com.grievtech.app.util.LanguageManager
import com.grievtech.app.util.Resource
import com.grievtech.app.util.labelResource
import androidx.compose.material.icons.filled.Star
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminHomeScreen(
    userProfile: Profile?,
    onLogoutClick: () -> Unit,
    onNavigateToAnalytics: () -> Unit,
    onComplaintClick: (String) -> Unit,
    onBackClick: () -> Unit,
    onNavigateToFeedback: (() -> Unit)? = null,
    languageManager: LanguageManager? = null,
    modifier: Modifier = Modifier,
    viewModel: AdminViewModel = hiltViewModel()
) {
    val statsState by viewModel.statsState.collectAsState()
    val complaintsState by viewModel.complaintsState.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val exportProgress by viewModel.exportProgress.collectAsState()
    val exportResult by viewModel.exportResult.collectAsState()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    var isOverflowMenuOpen by remember { mutableStateOf(false) }

    // BackHandler: Double-tap back within 2s finishes activity, NEVER navigates to Login!
    var lastBackPressTime by remember { mutableStateOf(0L) }
    BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackPressTime < 2000L) {
            (context as? Activity)?.finish()
        } else {
            lastBackPressTime = now
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Press back again to exit")
            }
        }
    }

    LaunchedEffect(exportResult) {
        when (val res = exportResult) {
            is Resource.Success -> {
                val data = res.data
                val sizeKb = (data.sizeBytes / 1024L).coerceAtLeast(1L)
                val snackbarRes = snackbarHostState.showSnackbar(
                    message = "Exported ${data.rowCount} complaints (${sizeKb} KB)",
                    actionLabel = "Open",
                    duration = SnackbarDuration.Long
                )
                if (snackbarRes == SnackbarResult.ActionPerformed) {
                    runCatching {
                        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(data.uri, "text/csv")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(viewIntent, "Open CSV"))
                    }.onFailure {
                        Toast.makeText(context, "No app available to open CSV files.", Toast.LENGTH_SHORT).show()
                    }
                }
                viewModel.clearExportResult()
            }
            is Resource.Error -> {
                snackbarHostState.showSnackbar(res.message)
                viewModel.clearExportResult()
            }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            val adminName = userProfile?.fullName?.takeIf { it.isNotBlank() }?.let { "Admin: $it" } ?: "Administrator"
            GrievTopBar(
                title = "Admin Dashboard",
                subtitle = adminName,
                actions = {
                    if (languageManager != null) {
                        LanguageSelector(languageManager = languageManager)
                    }

                    Box {
                        IconButton(onClick = { isOverflowMenuOpen = true }) {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = "More Options",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        DropdownMenu(
                            expanded = isOverflowMenuOpen,
                            onDismissRequest = { isOverflowMenuOpen = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh Data") },
                                leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                onClick = {
                                    isOverflowMenuOpen = false
                                    viewModel.refreshAll()
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Citizen Feedback") },
                                leadingIcon = { Icon(Icons.Default.Star, contentDescription = null) },
                                onClick = {
                                    isOverflowMenuOpen = false
                                    onNavigateToFeedback?.invoke()
                                }
                            )

                            DropdownMenuItem(
                                text = { Text("Log Out") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null) },
                                onClick = {
                                    isOverflowMenuOpen = false
                                    onLogoutClick()
                                }
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            // Emergency Alert Banner (when emergencyOpen > 0)
            item {
                val stats = (statsState as? Resource.Success)?.data
                if (stats != null && stats.emergencyOpen > 0) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.setViewMode(AdminViewMode.EMERGENCY_OPEN) },
                        shape = Shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    ) {
                        Row(
                            modifier = Modifier.padding(Spacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Text(
                                text = "${stats.emergencyOpen} emergency complaints pending immediate response!",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Stat Cards Grid
            item {
                when (val result = statsState) {
                    is Resource.Loading -> ShimmerCardSkeleton()
                    is Resource.Error -> ErrorBanner(message = result.message, onRetry = viewModel::fetchStats)
                    is Resource.Success -> {
                        val stats = result.data
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            // Row 1: Primary Stats (112dp min height)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                            ) {
                                StatCard(
                                    title = "Total",
                                    value = "${stats.total}",
                                    icon = Icons.Default.Assignment,
                                    minHeight = 112.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    title = "Emergency",
                                    value = "${stats.emergencyOpen}",
                                    icon = Icons.Default.Warning,
                                    minHeight = 112.dp,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    containerColor = if (stats.emergencyOpen > 0) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { viewModel.setViewMode(AdminViewMode.EMERGENCY_OPEN) }
                                )
                                StatCard(
                                    title = "Resolved",
                                    value = "${stats.resolved}",
                                    icon = Icons.Default.CheckCircle,
                                    minHeight = 112.dp,
                                    iconTint = Color(0xFF4ADE80),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // Row 2: Secondary Status Stats (92dp min height)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                            ) {
                                StatCard(
                                    title = "Submitted",
                                    value = "${stats.submitted}",
                                    icon = Icons.Default.Assignment,
                                    minHeight = 92.dp,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    title = "Assigned",
                                    value = "${stats.assigned}",
                                    icon = Icons.Default.Assignment,
                                    minHeight = 92.dp,
                                    iconTint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatCard(
                                    title = "In Progress",
                                    value = "${stats.inProgress}",
                                    icon = Icons.Default.Assignment,
                                    minHeight = 92.dp,
                                    iconTint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Action Buttons: View Analytics & Export CSV
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    GrievButton(
                        text = "View Analytics",
                        onClick = onNavigateToAnalytics,
                        type = GrievButtonType.PRIMARY,
                        modifier = Modifier.weight(1f)
                    )

                    GrievButton(
                        text = exportProgress ?: "Export CSV",
                        onClick = { viewModel.exportCsvDirect(context) },
                        enabled = exportProgress == null,
                        type = GrievButtonType.SECONDARY,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Search Bar & Filter Controls
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = Shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(Spacing.md)) {
                        OutlinedTextField(
                            value = filter.search,
                            onValueChange = viewModel::onSearchQueryChanged,
                            placeholder = { Text("Search by ID, title, address...") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (filter.search.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.onSearchQueryChanged("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            modifier = Modifier.fillMaxWidth(),
                            shape = Shapes.medium
                        )

                        Spacer(modifier = Modifier.height(Spacing.sm))

                        // View Mode Segmented Selector
                        Text(
                            text = "View Mode",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(Spacing.xxs))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            AdminViewMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = filter.viewMode == mode,
                                    onClick = { viewModel.setViewMode(mode) },
                                    label = { Text(mode.name.replace("_", " ")) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(Spacing.xs))

                        // Category & Status Filters
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            FilterChip(
                                selected = filter.category != null,
                                onClick = {
                                    val nextCategory = Category.entries.getOrNull(
                                        (Category.entries.indexOf(filter.category) + 1) % (Category.entries.size + 1)
                                    )
                                    viewModel.setCategoryFilter(nextCategory)
                                },
                                label = { Text(filter.category?.labelResource() ?: "All Categories") }
                            )

                            FilterChip(
                                selected = filter.status != null,
                                onClick = {
                                    val nextStatus = ComplaintStatus.entries.getOrNull(
                                        (ComplaintStatus.entries.indexOf(filter.status) + 1) % (ComplaintStatus.entries.size + 1)
                                    )
                                    viewModel.setStatusFilter(nextStatus)
                                },
                                label = { Text(filter.status?.labelResource() ?: "All Statuses") }
                            )

                            FilterChip(
                                selected = filter.priority != null,
                                onClick = {
                                    val nextPriority = if (filter.priority == null) Priority.EMERGENCY else null
                                    viewModel.setPriorityFilter(nextPriority)
                                },
                                label = { Text(filter.priority?.labelResource() ?: "All Priorities") }
                            )
                        }

                        if (filter.activeCount() > 0) {
                            Spacer(modifier = Modifier.height(Spacing.xs))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${filter.activeCount()} Filters Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
                                    )
                                }

                                TextButton(onClick = viewModel::clearFilters) {
                                    Text("Clear Filters", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Paging Complaint Cards List
            when (val result = complaintsState) {
                is Resource.Loading -> {
                    items(3) {
                        ShimmerCardSkeleton()
                    }
                }
                is Resource.Error -> {
                    item {
                        ErrorBanner(
                            message = result.message,
                            onRetry = viewModel::refreshAll
                        )
                    }
                }
                is Resource.Success -> {
                    val complaints = result.data
                    if (complaints.isEmpty()) {
                        item {
                            EmptyState(
                                title = stringResource(R.string.no_complaints_title),
                                description = stringResource(R.string.no_complaints_desc)
                            )
                        }
                    } else {
                        items(complaints, key = { it.id }) { complaint ->
                            AdminComplaintCard(
                                complaint = complaint,
                                onClick = { onComplaintClick(complaint.id) },
                                onMapTraceClick = {
                                    val lat = complaint.latitude
                                    val lng = complaint.longitude
                                    if (lat != null && lng != null && !(lat == 0.0 && lng == 0.0)) {
                                        val mapsIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng")
                                        )
                                        context.startActivity(mapsIntent)
                                    } else {
                                        Toast.makeText(context, "No coordinates available for Map Trace.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminComplaintCard(
    complaint: Complaint,
    onClick: () -> Unit,
    onMapTraceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isEmergency = complaint.priority == Priority.EMERGENCY

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = Shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (isEmergency) BorderStroke(2.dp, MaterialTheme.colorScheme.error) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = complaint.trackingId,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.ExtraBold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusChip(status = complaint.status)
                    PriorityBadge(priority = complaint.priority)
                }
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = complaint.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            if (complaint.description.isNotBlank()) {
                Text(
                    text = complaint.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(Spacing.xxs))
                    Text(
                        text = complaint.profiles?.fullName ?: "Citizen User",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = DateFormatter.formatDate(complaint.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (complaint.reportCount > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.15f)
                    ) {
                        Text(
                            text = stringResource(R.string.p6_grouped, complaint.reportCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                IconButton(onClick = onMapTraceClick) {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Map Trace",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun AdminHomeScreenLightPreview() {
    GrievTechTheme(darkTheme = false) {
        AdminHomeScreen(
            userProfile = Profile(id = "adm_99", fullName = "Admin User", role = UserRole.ADMIN),
            onLogoutClick = {},
            onNavigateToAnalytics = {},
            onComplaintClick = {},
            onBackClick = {}
        )
    }
}

@Preview(name = "Dark Mode", showBackground = true)
@Composable
fun AdminHomeScreenDarkPreview() {
    GrievTechTheme(darkTheme = true) {
        AdminHomeScreen(
            userProfile = Profile(id = "adm_99", fullName = "Admin User", role = UserRole.ADMIN),
            onLogoutClick = {},
            onNavigateToAnalytics = {},
            onComplaintClick = {},
            onBackClick = {}
        )
    }
}
