package com.grievtech.app.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.grievtech.app.R
import com.grievtech.app.data.model.Category
import com.grievtech.app.data.model.ComplaintStatus
import com.grievtech.app.data.model.MapPoint
import com.grievtech.app.data.model.Priority
import com.grievtech.app.ui.admin.AnalyticsViewModel
import com.grievtech.app.ui.components.GrievButton
import com.grievtech.app.ui.components.GrievButtonType
import com.grievtech.app.ui.components.GrievTopBar
import com.grievtech.app.ui.components.PriorityBadge
import com.grievtech.app.ui.components.StatusChip
import com.grievtech.app.ui.theme.Elevation
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.ClusterEngine
import com.grievtech.app.util.Resource
import com.grievtech.app.util.ZoneColorType
import com.grievtech.app.util.labelResource
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMapScreen(
    onBackClick: () -> Unit,
    onComplaintClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val mapPointsState by viewModel.mapPointsState.collectAsState()
    val mapPoints = (mapPointsState as? Resource.Success)?.data.orEmpty()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedPoint by remember { mutableStateOf<MapPoint?>(null) }
    var hasCameraFitted by remember { mutableStateOf(false) }

    val greenColor = Color(0xFF4ADE80)
    val orangeColor = Color(0xFFF5B84A)
    val redColor = Color(0xFFFF6B6B)

    LaunchedEffect(mapPoints) {
        Log.d("AdminDiag", "fullmap points received=${mapPoints.size}")
    }

    BackHandler(enabled = selectedPoint != null) {
        selectedPoint = null
    }

    Scaffold(
        topBar = {
            GrievTopBar(
                title = "Complaint Hotspots",
                subtitle = "${mapPoints.size} Geotagged Complaints",
                onBackClick = onBackClick
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val mapView = remember {
                Configuration.getInstance().apply {
                    userAgentValue = context.packageName
                    osmdroidBasePath = File(context.cacheDir, "osmdroid")
                    osmdroidTileCache = File(osmdroidBasePath, "tiles")
                }
                MapView(context).apply {
                    setTileSource(TileSourceFactory.MAPNIK)
                    setMultiTouchControls(true)
                    isTilesScaledToDpi = true
                    zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.SHOW_AND_FADEOUT)

                    controller.setZoom(5.0)
                    controller.setCenter(GeoPoint(20.5937, 78.9629))
                }
            }

            fun updateMapClusters() {
                if (mapView.width <= 0 || mapView.height <= 0) return

                mapView.overlays.clear()
                if (mapPoints.isEmpty()) {
                    mapView.invalidate()
                    return
                }

                val clusters = ClusterEngine.clusterPoints(
                    points = mapPoints,
                    cellSizePx = 80.0
                ) { lat, lng ->
                    val point = mapView.projection.toPixels(GeoPoint(lat, lng), null)
                    Pair(point.x.toDouble(), point.y.toDouble())
                }

                var markersCount = 0
                for (cluster in clusters) {
                    val colorArgb = when (cluster.zoneColorType) {
                        ZoneColorType.GREEN -> greenColor.toArgb()
                        ZoneColorType.ORANGE -> orangeColor.toArgb()
                        ZoneColorType.RED -> redColor.toArgb()
                    }

                    val markerBitmap = createClusterMarkerBitmap(context, cluster.totalReports, colorArgb)
                    val marker = Marker(mapView).apply {
                        position = GeoPoint(cluster.centerLat, cluster.centerLng)
                        icon = android.graphics.drawable.BitmapDrawable(context.resources, markerBitmap)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        setOnMarkerClickListener { _, _ ->
                            if (cluster.points.size > 1) {
                                mapView.controller.zoomIn()
                                mapView.controller.animateTo(GeoPoint(cluster.centerLat, cluster.centerLng))
                            } else {
                                selectedPoint = cluster.points.firstOrNull()
                            }
                            true
                        }
                    }
                    mapView.overlays.add(marker)
                    markersCount++
                }
                Log.d("AdminDiag", "fullmap clusters=${clusters.size} markers added=$markersCount")
                mapView.invalidate()
            }

            fun fitMapBounds() {
                if (mapPoints.isEmpty() || mapView.width <= 0 || mapView.height <= 0) return

                try {
                    val minLat = mapPoints.minOf { it.lat }
                    val maxLat = mapPoints.maxOf { it.lat }
                    val minLng = mapPoints.minOf { it.lng }
                    val maxLng = mapPoints.maxOf { it.lng }
                    val latDiff = Math.abs(maxLat - minLat)
                    val lngDiff = Math.abs(maxLng - minLng)

                    if (mapPoints.size == 1 || (latDiff < 0.0001 && lngDiff < 0.0001)) {
                        val center = GeoPoint(mapPoints.first().lat, mapPoints.first().lng)
                        mapView.controller.setZoom(16.0)
                        mapView.controller.setCenter(center)
                        Log.d("AdminDiag", "fullmap camera: zoom=16.0 center=${center.latitude},${center.longitude}")
                    } else {
                        val box = BoundingBox(maxLat, maxLng, minLat, minLng)
                        mapView.zoomToBoundingBox(box, false, 64, 16.0, 0)
                        Log.d("AdminDiag", "fullmap camera: zoom=${mapView.zoomLevelDouble} center=${mapView.mapCenter.latitude},${mapView.mapCenter.longitude} bbox=$box")
                    }
                } catch (e: Exception) {
                    Log.e("AdminDiag", "fullmap camera fit error: ${e.message}")
                }
            }

            LaunchedEffect(mapPoints) {
                mapView.post {
                    updateMapClusters()
                    if (!hasCameraFitted && mapPoints.isNotEmpty()) {
                        fitMapBounds()
                        hasCameraFitted = true
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val listener = object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        updateMapClusters()
                        return false
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean {
                        updateMapClusters()
                        return false
                    }
                }
                mapView.addMapListener(listener)

                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> mapView.onResume()
                        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                        Lifecycle.Event.ON_DESTROY -> mapView.onDetach()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)

                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                    mapView.removeMapListener(listener)
                    mapView.onDetach()
                }
            }

            AndroidView(
                factory = {
                    mapView.post {
                        updateMapClusters()
                        if (!hasCameraFitted && mapPoints.isNotEmpty()) {
                            fitMapBounds()
                            hasCameraFitted = true
                        }
                    }
                    mapView
                },
                update = { view ->
                    view.post {
                        updateMapClusters()
                        if (!hasCameraFitted && mapPoints.isNotEmpty()) {
                            fitMapBounds()
                            hasCameraFitted = true
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Zone Legend Bar
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(Spacing.md),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shadowElevation = Elevation.medium
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapZoneChip(color = greenColor, label = "Green (<5)")
                    MapZoneChip(color = orangeColor, label = "Orange (5-9)")
                    MapZoneChip(color = redColor, label = "Red (10+)")
                }
            }

            // Recenter FAB
            FloatingActionButton(
                onClick = {
                    mapView.post {
                        fitMapBounds()
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = Spacing.lg, bottom = 80.dp),
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = "Recenter Map"
                )
            }
        }

        if (selectedPoint != null) {
            val pt = selectedPoint!!
            val sheetState = rememberModalBottomSheetState()

            ModalBottomSheet(
                onDismissRequest = { selectedPoint = null },
                sheetState = sheetState
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(Spacing.lg)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = pt.trackingId,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            val status = ComplaintStatus.entries.find { it.dbValue.equals(pt.status, ignoreCase = true) } ?: ComplaintStatus.SUBMITTED
                            val priority = Priority.entries.find { it.name.equals(pt.priority, ignoreCase = true) } ?: Priority.NORMAL
                            StatusChip(status = status)
                            PriorityBadge(priority = priority)
                        }
                    }

                    Spacer(modifier = Modifier.height(Spacing.sm))

                    Text(
                        text = pt.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(Spacing.xs))

                    val cat = Category.fromDbValue(pt.department)
                    Text(
                        text = "Department: ${cat.labelResource()}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (pt.reports > 1) {
                        Spacer(modifier = Modifier.height(Spacing.xs))
                        Text(
                            text = stringResource(R.string.p6_grouped, pt.reports),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    Spacer(modifier = Modifier.height(Spacing.lg))

                    GrievButton(
                        text = "Open Details",
                        onClick = {
                            val id = pt.id
                            selectedPoint = null
                            onComplaintClick(id)
                        },
                        type = GrievButtonType.PRIMARY,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun MapZoneChip(color: Color, label: String) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.2f),
        border = androidx.compose.foundation.BorderStroke(1.dp, color)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Spacer(modifier = Modifier.width(Spacing.xxs))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun createClusterMarkerBitmap(context: Context, count: Int, colorArgb: Int): Bitmap {
    val radius = (18 + kotlin.math.min(count, 50)).coerceIn(18, 36)
    val size = radius * 2
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val paintCircle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        style = Paint.Style.FILL
    }
    canvas.drawCircle(radius.toFloat(), radius.toFloat(), radius.toFloat(), paintCircle)

    val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textSize = 14f * context.resources.displayMetrics.density
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }

    val text = if (count > 99) "99+" else count.toString()
    val bounds = Rect()
    paintText.getTextBounds(text, 0, text.length, bounds)
    val y = (size / 2) + (bounds.height() / 2)

    canvas.drawText(text, radius.toFloat(), y.toFloat(), paintText)
    return bitmap
}
