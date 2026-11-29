package com.grievtech.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.grievtech.app.R
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.NotificationItem
import com.grievtech.app.ui.components.EmptyState
import com.grievtech.app.ui.components.ErrorBanner
import com.grievtech.app.ui.components.GrievTopBar
import com.grievtech.app.ui.components.ShimmerCardSkeleton
import com.grievtech.app.ui.components.StatusChip
import com.grievtech.app.ui.notifications.NotificationViewModel
import com.grievtech.app.ui.theme.Elevation
import com.grievtech.app.ui.theme.GrievTechTheme
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.DateFormatter
import com.grievtech.app.util.NotificationTextBuilder
import com.grievtech.app.util.Resource

@Composable
fun NotificationsScreen(
    onBackClick: () -> Unit,
    onNavigateToTrack: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationViewModel = hiltViewModel()
) {
    val notificationsState by viewModel.notificationsState.collectAsState()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()

    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            GrievTopBar(
                title = "Notifications",
                subtitle = "Status Updates & Alerts",
                onBackClick = onBackClick,
                actions = {
                    IconButton(onClick = viewModel::markAllRead) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = "Mark All Read",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    IconButton(onClick = viewModel::refresh) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (val result = notificationsState) {
                is Resource.Loading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        ShimmerCardSkeleton()
                        ShimmerCardSkeleton()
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
                    val notifications = result.data

                    val todayItems = notifications.filter { NotificationTextBuilder.isToday(it.createdAt) }
                    val earlierItems = notifications.filter { !NotificationTextBuilder.isToday(it.createdAt) }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        item(key = "toggle_card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = Shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(Spacing.md),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Spacer(modifier = Modifier.width(Spacing.sm))
                                        Column {
                                            Text(
                                                text = "Notify about status updates",
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Receive alerts when complaint status changes",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                            )
                                        }
                                    }

                                    Switch(
                                        checked = notificationsEnabled,
                                        onCheckedChange = viewModel::setNotificationsEnabled
                                    )
                                }
                            }
                        }

                        if (notifications.isEmpty()) {
                            item(key = "empty_notifications") {
                                EmptyState(
                                    title = "No Notifications",
                                    description = "You have no status updates at this time."
                                )
                            }
                        } else {
                            if (todayItems.isNotEmpty()) {
                                item(key = "header_today") {
                                    Text(
                                        text = "Today",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                items(todayItems, key = { it.id }) { item ->
                                    NotificationCard(
                                        item = item,
                                        onClick = {
                                            viewModel.markRead(item.id)
                                            if (item.trackingId.isNotBlank()) {
                                                onNavigateToTrack(item.trackingId)
                                            }
                                        }
                                    )
                                }
                            }

                            if (earlierItems.isNotEmpty()) {
                                item(key = "header_earlier") {
                                    Text(
                                        text = "Earlier",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                items(earlierItems, key = { it.id }) { item ->
                                    NotificationCard(
                                        item = item,
                                        onClick = {
                                            viewModel.markRead(item.id)
                                            if (item.trackingId.isNotBlank()) {
                                                onNavigateToTrack(item.trackingId)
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
    }
}

@Composable
private fun NotificationCard(
    item: NotificationItem,
    onClick: () -> Unit
) {
    val statusEnum = ComplaintStatus.entries.find { it.dbValue.equals(item.status, ignoreCase = true) } ?: ComplaintStatus.SUBMITTED
    val isUnread = !item.isRead

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = Shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isUnread) Elevation.low else 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surface
        )
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.trackingId,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                StatusChip(status = statusEnum)
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = NotificationTextBuilder.buildTitle(item),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = NotificationTextBuilder.buildBody(item),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = DateFormatter.formatDate(item.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun NotificationsScreenLightPreview() {
    GrievTechTheme(darkTheme = false) {
        NotificationsScreen(onBackClick = {}, onNavigateToTrack = {})
    }
}

@Preview(name = "Dark Mode", showBackground = true)
@Composable
fun NotificationsScreenDarkPreview() {
    GrievTechTheme(darkTheme = true) {
        NotificationsScreen(onBackClick = {}, onNavigateToTrack = {})
    }
}
