package com.grievtech.app.ui.screens

import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Pending
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.grievtech.app.R
import com.grievtech.app.data.model.AnalyticsData
import com.grievtech.app.data.model.DepartmentCount
import com.grievtech.app.data.model.MonthCount
import com.grievtech.app.ui.admin.AnalyticsUiState
import com.grievtech.app.ui.admin.AnalyticsViewModel
import com.grievtech.app.ui.components.ErrorBanner
import com.grievtech.app.ui.components.GrievTopBar
import com.grievtech.app.ui.components.LanguageSelector
import com.grievtech.app.ui.components.OsmClusterMapPreviewCard
import com.grievtech.app.ui.components.ShimmerCardSkeleton
import com.grievtech.app.ui.components.StatCard
import com.grievtech.app.ui.theme.GrievTechTheme
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.ClusterEngine
import com.grievtech.app.util.LanguageManager
import com.grievtech.app.util.Resource
import kotlin.math.atan2

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AdminAnalyticsScreen(
    onBackClick: () -> Unit,
    onOpenFullMapClick: (() -> Unit)? = null,
    onComplaintClick: ((String) -> Unit)? = null,
    languageManager: LanguageManager? = null,
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val rangeDays by viewModel.rangeDays.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val mapPointsState by viewModel.mapPointsState.collectAsState()
    val precomputedClusters by viewModel.precomputedClusters.collectAsState()

    DisposableEffect(Unit) {
        Log.d("AdminDiag", "AdminAnalyticsScreen entered composition")
        onDispose {
            Log.d("AdminDiag", "AdminAnalyticsScreen left composition")
        }
    }

    val activeRangeLabel = when (rangeDays) {
        7 -> "Last 7 Days"
        30 -> "Last 30 Days"
        180 -> "Last 6 Months"
        else -> "All Time"
    }

    Scaffold(
        topBar = {
            GrievTopBar(
                title = "Analytics",
                subtitle = activeRangeLabel,
                onBackClick = onBackClick,
                actions = {
                    IconButton(onClick = { viewModel.refreshAll(trigger = "topbar_refresh") }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Data",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (languageManager != null) {
                        LanguageSelector(languageManager = languageManager)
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = Spacing.lg)
            ) {
                // Sticky Range Selector Bar
                stickyHeader(key = "sticky_range") {
                    Log.d("AdminDiag", "recompose sticky_range")
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            FilterChip(
                                selected = rangeDays == 7,
                                onClick = { viewModel.setRangeDays(7) },
                                label = { Text("7 Days") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = rangeDays == 30,
                                onClick = { viewModel.setRangeDays(30) },
                                label = { Text("30 Days") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = rangeDays == 180,
                                onClick = { viewModel.setRangeDays(180) },
                                label = { Text("6 Mo") },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = rangeDays == null,
                                onClick = { viewModel.setRangeDays(null) },
                                label = { Text("All") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Top Progress Bar if Refreshing
                if ((uiState as? AnalyticsUiState.Content)?.isRefreshing == true) {
                    item(key = "refresh_progress") {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                // Summary Header Card
                item(key = "summary_header") {
                    Log.d("AdminDiag", "recompose summary_header")
                    Box(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                        when (val state = uiState) {
                            is AnalyticsUiState.Loading -> ShimmerCardSkeleton()
                            is AnalyticsUiState.Error -> {
                                if (state.previousData != null) {
                                    SummaryHeaderContent(data = state.previousData)
                                } else {
                                    ErrorBanner(message = state.message, onRetry = { viewModel.refreshAll(trigger = "retry") })
                                }
                            }
                            is AnalyticsUiState.Content -> {
                                SummaryHeaderContent(data = state.data)
                            }
                        }
                    }
                }

                // 2x2 Insight Cards Grid
                item(key = "insight_cards") {
                    Log.d("AdminDiag", "recompose insight_cards")
                    val data = when (val state = uiState) {
                        is AnalyticsUiState.Content -> state.data
                        is AnalyticsUiState.Error -> state.previousData
                        else -> null
                    }
                    if (data != null) {
                        val resolvedPct = ClusterEngine.calculatePercentage(data.resolvedClosed, data.total)
                        Column(
                            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                            ) {
                                StatCard(
                                    title = "Avg Resolution Time",
                                    value = ClusterEngine.formatAvgResolutionTime(data.avgResolutionHours),
                                    icon = Icons.Default.Speed,
                                    minHeight = 96.dp,
                                    modifier = Modifier.weight(1f)
                                )

                                StatCard(
                                    title = "Emergency Open",
                                    value = "${data.emergencyOpen}",
                                    icon = Icons.Default.Warning,
                                    iconTint = if (data.emergencyOpen > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    minHeight = 96.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                            ) {
                                StatCard(
                                    title = "Total Reports (Inc. Grouped)",
                                    value = "${data.totalReports}",
                                    icon = Icons.Default.Assignment,
                                    minHeight = 96.dp,
                                    modifier = Modifier.weight(1f)
                                )

                                StatCard(
                                    title = "Resolution Rate",
                                    value = "$resolvedPct%",
                                    icon = Icons.Default.TrendingUp,
                                    iconTint = Color(0xFF4ADE80),
                                    minHeight = 96.dp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Department Donut Chart Card
                item(key = "department_chart") {
                    Log.d("AdminDiag", "recompose department_chart")
                    val data = when (val state = uiState) {
                        is AnalyticsUiState.Content -> state.data
                        is AnalyticsUiState.Error -> state.previousData
                        else -> null
                    }
                    if (data != null) {
                        Box(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                            DepartmentDonutChartCard(byDepartment = data.byDepartment, total = data.total)
                        }
                    }
                }

                // Monthly Trend Line Chart Card
                item(key = "monthly_chart") {
                    Log.d("AdminDiag", "recompose monthly_chart")
                    val data = when (val state = uiState) {
                        is AnalyticsUiState.Content -> state.data
                        is AnalyticsUiState.Error -> state.previousData
                        else -> null
                    }
                    if (data != null) {
                        Box(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                            MonthlyTrendLineChartCard(monthly = data.monthly)
                        }
                    }
                }

                // Priority Stacked Bar Card
                item(key = "priority_chart") {
                    Log.d("AdminDiag", "recompose priority_chart")
                    val data = when (val state = uiState) {
                        is AnalyticsUiState.Content -> state.data
                        is AnalyticsUiState.Error -> state.previousData
                        else -> null
                    }
                    if (data != null) {
                        Box(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                            PriorityStackedBarCard(data = data)
                        }
                    }
                }

                // Geotagged Heatmap Preview Card (Isolated LAST item)
                item(key = "heatmap_preview") {
                    Log.d("AdminDiag", "recompose heatmap_preview")
                    Box(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.xs)) {
                        when (val mapResult = mapPointsState) {
                            is Resource.Loading -> ShimmerCardSkeleton()
                            is Resource.Error -> {
                                ErrorBanner(
                                    message = "Map points unavailable: ${mapResult.message}",
                                    onRetry = viewModel::fetchMapPoints
                                )
                            }
                            is Resource.Success -> {
                                OsmClusterMapPreviewCard(
                                    mapPoints = mapResult.data,
                                    precomputedClusters = precomputedClusters,
                                    onOpenFullMapClick = {
                                        onOpenFullMapClick?.invoke()
                                    }
                                )
                            }
                        }
                    }
                }

                // Footer Caption: Last Updated Time
                if (uiState is AnalyticsUiState.Content) {
                    item(key = "last_updated_footer") {
                        val lastUpdated = (uiState as AnalyticsUiState.Content).lastUpdated
                        if (lastUpdated.isNotBlank()) {
                            Text(
                                text = "Last updated: $lastUpdated",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = Spacing.xs),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryHeaderContent(data: AnalyticsData) {
    val resolvedPercent = ClusterEngine.calculatePercentage(data.resolvedClosed, data.total)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = Shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Text(
                text = "Total Complaints",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(Spacing.xxs))
            Text(
                text = "${data.total}",
                style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MiniStatItem(title = "Pending", value = "${data.pending}")
                MiniStatItem(title = "In Progress", value = "${data.inProgress}")
                MiniStatItem(title = "Resolved", value = "${data.resolvedClosed}")
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            LinearProgressIndicator(
                progress = { (resolvedPercent.toFloat() / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
            )

            Spacer(modifier = Modifier.height(Spacing.xxs))
            Text(
                text = "$resolvedPercent% Resolved",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.End)
            )
        }
    }
}

@Composable
private fun MiniStatItem(title: String, value: String) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun DepartmentDonutChartCard(
    byDepartment: List<DepartmentCount>,
    total: Int
) {
    val colors = listOf(
        Color(0xFF2EE6C5),
        Color(0xFF5CC8FF),
        Color(0xFFF5B84A),
        Color(0xFFFF6B6B),
        Color(0xFF9DB8B4)
    )

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var hasAnimated by rememberSaveable { mutableStateOf(false) }
    val animationProgress = remember { Animatable(if (hasAnimated) 1f else 0f) }

    LaunchedEffect(byDepartment) {
        if (!hasAnimated) {
            animationProgress.animateTo(1f, animationSpec = tween(800))
            hasAnimated = true
        }
    }

    val accessibilityDesc = "Department pie chart: " + byDepartment.joinToString { "${it.department}: ${it.count}" }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibilityDesc },
        shape = Shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Text(
                text = "Department Distribution",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            if (total == 0 || byDepartment.all { it.count == 0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No department data available.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(180.dp)
                            .pointerInput(byDepartment) {
                                detectTapGestures { offset ->
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val dx = offset.x - center.x
                                    val dy = offset.y - center.y
                                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                                    if (angle < 0) angle += 360f

                                    var currentAngle = 0f
                                    byDepartment.forEachIndexed { idx, item ->
                                        val sweep = (item.count.toFloat() / total.toFloat()) * 360f
                                        if (angle in currentAngle..(currentAngle + sweep)) {
                                            selectedIndex = if (selectedIndex == idx) null else idx
                                        }
                                        currentAngle += sweep
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            var startAngle = -90f
                            byDepartment.forEachIndexed { index, item ->
                                val sweep = (item.count.toFloat() / total.toFloat()) * 360f * animationProgress.value
                                if (sweep > 0) {
                                    val isSelected = selectedIndex == index
                                    val strokeWidth = if (isSelected) 36.dp.toPx() else 28.dp.toPx()
                                    drawArc(
                                        color = colors.getOrElse(index) { Color.Gray },
                                        startAngle = startAngle,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth)
                                    )
                                }
                                startAngle += (item.count.toFloat() / total.toFloat()) * 360f
                            }
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$total",
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.md))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        byDepartment.forEachIndexed { index, dept ->
                            val pct = ClusterEngine.calculatePercentage(dept.count, total)
                            val isSelected = selectedIndex == index

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedIndex = if (isSelected) null else index }
                                    .padding(vertical = Spacing.xxs)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(colors.getOrElse(index) { Color.Gray }, CircleShape)
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.xs))
                                    Text(
                                        text = dept.department,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${dept.count} ($pct%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(2.dp))

                                LinearProgressIndicator(
                                    progress = { (pct.toFloat() / 100f).coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape),
                                    color = colors.getOrElse(index) { Color.Gray },
                                    trackColor = MaterialTheme.colorScheme.surface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthlyTrendLineChartCard(
    monthly: List<MonthCount>
) {
    var hasAnimated by rememberSaveable { mutableStateOf(false) }
    val animationProgress = remember { Animatable(if (hasAnimated) 1f else 0f) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(monthly) {
        if (!hasAnimated) {
            animationProgress.animateTo(1f, animationSpec = tween(1000))
            hasAnimated = true
        }
    }

    val maxCount = (monthly.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)
    val busiestMonth = monthly.maxByOrNull { it.count }
    val accessibilityDesc = "Monthly trend chart: " + monthly.joinToString { "${it.month}: ${it.count}" }
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibilityDesc },
        shape = Shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Text(
                text = "6-Month Grievance Trend",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.md))

            if (monthly.isEmpty() || monthly.all { it.count == 0 }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No monthly trend data available.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(monthly) {
                                detectTapGestures { offset ->
                                    val stepX = size.width / (monthly.size - 1).coerceAtLeast(1)
                                    val index = (offset.x / stepX).toInt().coerceIn(0, monthly.size - 1)
                                    selectedIndex = index
                                }
                            }
                    ) {
                        val width = size.width
                        val height = size.height - 40f
                        val stepX = width / (monthly.size - 1).coerceAtLeast(1)

                        val path = Path()
                        val fillPath = Path()

                        fillPath.moveTo(0f, height)

                        monthly.forEachIndexed { index, m ->
                            val x = index * stepX
                            val normalizedY = (m.count.toFloat() / maxCount.toFloat()) * animationProgress.value
                            val y = height - (normalizedY * (height - 20f))

                            if (index == 0) {
                                path.moveTo(x, y)
                                fillPath.lineTo(x, y)
                            } else {
                                path.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                        }

                        fillPath.lineTo(width, height)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(primaryContainer.copy(alpha = 0.5f), Color.Transparent)
                            )
                        )

                        drawPath(
                            path = path,
                            color = primaryColor,
                            style = Stroke(width = 4.dp.toPx())
                        )

                        monthly.forEachIndexed { index, m ->
                            val x = index * stepX
                            val normalizedY = (m.count.toFloat() / maxCount.toFloat()) * animationProgress.value
                            val y = height - (normalizedY * (height - 20f))

                            val isSelected = selectedIndex == index
                            val radius = if (isSelected) 8.dp.toPx() else 5.dp.toPx()

                            drawCircle(
                                color = if (isSelected) Color.White else primaryColor,
                                radius = radius,
                                center = Offset(x, y)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        monthly.forEachIndexed { index, m ->
                            Text(
                                text = m.month.takeLast(2),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedIndex == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(Spacing.xs))

                if (busiestMonth != null) {
                    Text(
                        text = "Busiest month: ${busiestMonth.month} (${busiestMonth.count} complaints)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.End)
                    )
                }
            }
        }
    }
}

@Composable
private fun PriorityStackedBarCard(
    data: AnalyticsData
) {
    val normalCount = data.total - data.emergencyOpen
    val emergencyCount = data.emergencyOpen
    val total = data.total.coerceAtLeast(1)

    val normalPct = ClusterEngine.calculatePercentage(normalCount, total)
    val emergencyPct = ClusterEngine.calculatePercentage(emergencyCount, total)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = Shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            Text(
                text = "Complaints By Priority",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(Spacing.sm))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .clip(CircleShape)
            ) {
                if (normalCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(normalPct.toFloat().coerceAtLeast(1f))
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
                if (emergencyCount > 0) {
                    Box(
                        modifier = Modifier
                            .weight(emergencyPct.toFloat().coerceAtLeast(1f))
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.error)
                    )
                }
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Normal: $normalCount ($normalPct%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Emergency: $emergencyCount ($emergencyPct%)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
fun AdminAnalyticsScreenLightPreview() {
    GrievTechTheme(darkTheme = false) {
        AdminAnalyticsScreen(onBackClick = {})
    }
}

@Preview(name = "Dark Mode", showBackground = true)
@Composable
fun AdminAnalyticsScreenDarkPreview() {
    GrievTechTheme(darkTheme = true) {
        AdminAnalyticsScreen(onBackClick = {})
    }
}
