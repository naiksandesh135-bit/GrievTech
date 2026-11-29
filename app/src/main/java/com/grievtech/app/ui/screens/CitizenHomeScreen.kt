package com.grievtech.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.grievtech.app.R
import com.grievtech.app.data.model.*
import com.grievtech.app.ui.components.*
import com.grievtech.app.ui.notifications.NotificationViewModel
import com.grievtech.app.util.NotificationTextBuilder
import com.grievtech.app.util.Resource
import com.grievtech.app.util.labelResource

@Composable
fun CitizenHomeScreen(
    userProfile: Profile?,
    onLogoutClick: () -> Unit,
    onSubmitComplaintClick: () -> Unit,
    onTrackComplaintsClick: () -> Unit,
    onComplaintClick: (String) -> Unit,
    onFeedbackClick: () -> Unit = {},
    onNotificationClick: () -> Unit = {},
    onChatClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: ComplaintReadViewModel = hiltViewModel(),
    notificationViewModel: NotificationViewModel = hiltViewModel()
) {
    val state by viewModel.list.collectAsState()
    val unreadCount by notificationViewModel.unreadCount.collectAsState()

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(Unit) {
        viewModel.refresh()
        notificationViewModel.refresh("citizen_home_launched")
    }

    val rows = (state as? Resource.Success)?.data.orEmpty()
    Scaffold(
        modifier = modifier,
        topBar = {
            GrievTopBar(
                title = stringResource(R.string.p5_dashboard),
                subtitle = userProfile?.fullName.orEmpty(),
                actions = {
                    BadgedBox(
                        badge = {
                            if (unreadCount > 0) {
                                Badge {
                                    Text(NotificationTextBuilder.formatBadgeCount(unreadCount))
                                }
                            }
                        }
                    ) {
                        IconButton(onClick = onNotificationClick) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications"
                            )
                        }
                    }
                    TextButton(onClick = onLogoutClick) { Text(stringResource(R.string.p5_logout)) }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onChatClick,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.Chat,
                    contentDescription = "Help Assistant"
                )
            }
        }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.p5_dashboard), style = MaterialTheme.typography.headlineSmall)
                        if (state is Resource.Success) {
                            Text(stringResource(R.string.p5_summary, rows.size, rows.count { it.status == ComplaintStatus.RESOLVED || it.status == ComplaintStatus.CLOSED }))
                        }
                        Button(onClick = onSubmitComplaintClick, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.p5_submit)) }
                        OutlinedButton(onClick = onTrackComplaintsClick, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.p5_track)) }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.p5_my), style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = viewModel::refresh) { Text(stringResource(R.string.p5_refresh)) }
                }
                OutlinedTextField(query, { query = it }, label = { Text(stringResource(R.string.p5_search)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                var expanded by remember { mutableStateOf(false) }
                Box {
                    TextButton(onClick = { expanded = true }) { Text(ComplaintStatus.entries.firstOrNull { it.name == filter }?.labelResource() ?: stringResource(R.string.p5_all)) }
                    DropdownMenu(expanded, { expanded = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.p5_all)) }, onClick = { filter = ""; expanded = false })
                        ComplaintStatus.entries.forEach { status -> DropdownMenuItem(text = { Text(status.labelResource()) }, onClick = { filter = status.name; expanded = false }) }
                    }
                }
            }
            when (state) {
                Resource.Loading -> item { CircularProgressIndicator() }
                is Resource.Error -> item { Text(stringResource(R.string.p5_error)); Button(onClick = viewModel::refresh) { Text(stringResource(R.string.p5_refresh)) } }
                is Resource.Success -> {
                    val visible = rows.filter { (filter.isEmpty() || it.status.name == filter) && (it.title.contains(query, true) || it.trackingId.contains(query, true) || it.description.contains(query, true)) }.sortedByDescending { it.createdAt }
                    if (visible.isEmpty()) item { Text(stringResource(R.string.p5_empty)) }
                    items(visible, key = { it.id }) { complaint ->
                        Card(onClick = { onComplaintClick(complaint.id) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(complaint.trackingId, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                Text(complaint.title, style = MaterialTheme.typography.titleMedium)
                                Text(complaint.category.labelResource())
                                StatusChip(complaint.status); PriorityBadge(complaint.priority)
                                Text(complaint.description, maxLines = 2)
                                complaint.createdAt?.let { Text(stringResource(R.string.p5_created, it.take(10))) }
                                complaint.resolvedAt?.let { Text(stringResource(R.string.p5_resolved, it.take(10))) }
                                if (complaint.duplicateOf != null || complaint.reportCount > 1) Text(stringResource(R.string.p6_grouped, complaint.reportCount))
                                if (complaint.mediaType == MediaType.IMAGE && complaint.mediaUrl != null) AsyncImage(model = complaint.mediaUrl, contentDescription = stringResource(R.string.p5_evidence), modifier = Modifier.fillMaxWidth().height(120.dp))
                            }
                        }
                    }
                }
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onFeedbackClick,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Rate Our System", style = MaterialTheme.typography.titleMedium)
                            Text("Help us improve municipal services with your feedback.", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = onFeedbackClick) {
                            Text("Feedback")
                        }
                    }
                }
            }
        }
    }
}
