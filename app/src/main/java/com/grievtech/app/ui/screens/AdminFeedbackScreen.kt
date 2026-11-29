package com.grievtech.app.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.grievtech.app.R
import com.grievtech.app.data.model.FeedbackCommentItem
import com.grievtech.app.data.model.FeedbackSummary
import com.grievtech.app.ui.components.EmptyState
import com.grievtech.app.ui.components.ErrorBanner
import com.grievtech.app.ui.components.GrievTopBar
import com.grievtech.app.ui.components.ShimmerCardSkeleton
import com.grievtech.app.ui.feedback.AdminFeedbackViewModel
import com.grievtech.app.ui.theme.Elevation
import com.grievtech.app.ui.theme.GrievTechTheme
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.DateFormatter
import com.grievtech.app.util.Resource
import java.util.Locale

@Composable
fun AdminFeedbackScreen(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AdminFeedbackViewModel = hiltViewModel()
) {
    val summaryState by viewModel.summaryState.collectAsState()

    Scaffold(
        topBar = {
            GrievTopBar(
                title = "Citizen Feedback",
                subtitle = "User Satisfaction & Ratings",
                onBackClick = onBackClick,
                actions = {
                    IconButton(onClick = viewModel::fetchSummary) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            when (val result = summaryState) {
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
                            onRetry = viewModel::fetchSummary
                        )
                    }
                }
                is Resource.Success -> {
                    val summary = result.data
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.md)
                    ) {
                        item(key = "feedback_summary_card") {
                            FeedbackSummaryCard(summary = summary)
                        }

                        item(key = "recent_comments_header") {
                            Text(
                                text = "Recent Comments (${summary.recent.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        if (summary.recent.isEmpty()) {
                            item(key = "empty_comments") {
                                EmptyState(
                                    title = "No Feedback Comments Yet",
                                    description = "Citizens haven't submitted any text comments."
                                )
                            }
                        } else {
                            items(summary.recent, key = { "${it.name}_${it.createdAt}" }) { comment ->
                                FeedbackCommentCard(comment = comment)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackSummaryCard(summary: FeedbackSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = Shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = String.format(Locale.US, "%.1f", summary.average),
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        (1..5).forEach { star ->
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = if (star <= summary.average.toInt()) Color(0xFFF5B84A) else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(Spacing.xxs))
                    Text(
                        text = "Based on ${summary.count} ratings",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    modifier = Modifier.width(180.dp),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xxs)
                ) {
                    (5 downTo 1).forEach { star ->
                        val item = summary.distribution.find { it.rating == star }
                        val count = item?.count ?: 0
                        val fraction = if (summary.count > 0) (count.toFloat() / summary.count.toFloat()).coerceIn(0f, 1f) else 0f

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            Text(
                                text = "$star ★",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = Color(0xFFF5B84A),
                                trackColor = MaterialTheme.colorScheme.surface
                            )
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedbackCommentCard(comment: FeedbackCommentItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = Shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = comment.name ?: "Anonymous Citizen",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Row {
                    (1..5).forEach { star ->
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = if (star <= comment.rating) Color(0xFFF5B84A) else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (comment.comment.isNotBlank()) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = comment.comment,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Text(
                text = DateFormatter.formatDate(comment.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun AdminFeedbackScreenLightPreview() {
    GrievTechTheme(darkTheme = false) {
        AdminFeedbackScreen(onBackClick = {})
    }
}

@Preview(name = "Dark Mode", showBackground = true)
@Composable
fun AdminFeedbackScreenDarkPreview() {
    GrievTechTheme(darkTheme = true) {
        AdminFeedbackScreen(onBackClick = {})
    }
}
