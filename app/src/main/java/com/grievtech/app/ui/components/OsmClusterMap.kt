package com.grievtech.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.grievtech.app.data.model.MapPoint
import com.grievtech.app.ui.theme.Elevation
import com.grievtech.app.ui.theme.Shapes
import com.grievtech.app.ui.theme.Spacing
import com.grievtech.app.util.ClusterEngine
import com.grievtech.app.util.NormalizedCluster
import com.grievtech.app.util.OsmTileLoader
import com.grievtech.app.util.WebMercator
import com.grievtech.app.util.ZoneColorType

@Composable
fun OsmClusterMapPreviewCard(
    mapPoints: List<MapPoint>,
    modifier: Modifier = Modifier,
    precomputedClusters: List<NormalizedCluster> = emptyList(),
    onOpenFullMapClick: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val greenColor = Color(0xFF4ADE80)
    val orangeColor = Color(0xFFF5B84A)
    val redColor = Color(0xFFFF6B6B)

    val tileLoader = remember { OsmTileLoader(context) }
    val loadedTiles by tileLoader.loadedTiles.collectAsState()

    DisposableEffect(tileLoader) {
        onDispose {
            tileLoader.clear()
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onOpenFullMapClick() },
        shape = Shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = Elevation.low),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(Spacing.md)) {
            // Header: Title & Count
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Complaint Hotspots Heatmap",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 2
                )

                Text(
                    text = "${mapPoints.size} mapped",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }

            Spacer(modifier = Modifier.height(Spacing.xs))

            // Legend Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                ZoneChip(color = greenColor, label = "Green (<5)")
                ZoneChip(color = orangeColor, label = "Orange (5-9)")
                ZoneChip(color = redColor, label = "Red (10+)")
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            var canvasSizePx by remember { mutableStateOf(IntSize.Zero) }

            // Pure Compose Canvas Map Preview with REAL OpenStreetMap Tiles (100% Non-blocking)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(Shapes.small)
                    .background(MaterialTheme.colorScheme.surface)
                    .onSizeChanged { canvasSizePx = it }
            ) {
                if (mapPoints.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No geotagged complaints yet",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (canvasSizePx.width > 0 && canvasSizePx.height > 0) {
                    val w = canvasSizePx.width.toFloat()
                    val h = canvasSizePx.height.toFloat()

                    val viewport = remember(mapPoints, canvasSizePx) {
                        WebMercator.calculateViewport(mapPoints, w, h)
                    }

                    val rawClusters = remember(mapPoints, viewport.zoom) {
                        ClusterEngine.clusterPoints(
                            points = mapPoints,
                            cellSizePx = 80.0
                        ) { lat, lng ->
                            val wx = WebMercator.lngToWorldX(lng, viewport.zoom)
                            val wy = WebMercator.latToWorldY(lat, viewport.zoom)
                            Pair(wx, wy)
                        }
                    }

                    LaunchedEffect(viewport) {
                        tileLoader.loadTilesForViewport(viewport, coroutineScope)
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // 1. Draw OSM Street Tiles
                        val z = viewport.zoom
                        for (tx in viewport.minTileX..viewport.maxTileX) {
                            for (ty in viewport.minTileY..viewport.maxTileY) {
                                val key = "${z}_${tx}_${ty}"
                                val tileBmp = loadedTiles[key]
                                val tileWorldX = tx * 256.0
                                val tileWorldY = ty * 256.0

                                val screenX = (tileWorldX - viewport.originX).toFloat()
                                val screenY = (tileWorldY - viewport.originY).toFloat()

                                if (tileBmp != null) {
                                    drawImage(
                                        image = tileBmp,
                                        dstOffset = IntOffset(screenX.toInt(), screenY.toInt())
                                    )
                                }
                            }
                        }

                        // 2. Scrim Overlay for Contrast
                        drawRect(color = Color.Black.copy(alpha = 0.20f))

                        // 3. Draw Cluster Markers on Top
                        for (cluster in rawClusters) {
                            val wx = WebMercator.lngToWorldX(cluster.centerLng, z)
                            val wy = WebMercator.latToWorldY(cluster.centerLat, z)

                            val cx = (wx - viewport.originX).toFloat()
                            val cy = (wy - viewport.originY).toFloat()

                            val color = when (cluster.zoneColorType) {
                                ZoneColorType.GREEN -> greenColor
                                ZoneColorType.ORANGE -> orangeColor
                                ZoneColorType.RED -> redColor
                            }

                            val radius = (12f + (cluster.totalReports.coerceAtMost(50) * 0.4f)).dp.toPx()

                            drawCircle(
                                color = color.copy(alpha = 0.35f),
                                radius = radius * 1.5f,
                                center = Offset(cx, cy)
                            )

                            drawCircle(
                                color = color,
                                radius = radius,
                                center = Offset(cx, cy)
                            )

                            val textPaint = android.graphics.Paint().apply {
                                this.color = android.graphics.Color.WHITE
                                textSize = 11f * this@Canvas.density
                                typeface = android.graphics.Typeface.DEFAULT_BOLD
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                            val text = if (cluster.totalReports > 99) "99+" else cluster.totalReports.toString()
                            drawContext.canvas.nativeCanvas.drawText(
                                text,
                                cx,
                                cy + (textPaint.textSize / 3f),
                                textPaint
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(Spacing.sm))

            // Footer Row: Caption + Open Full Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "© OpenStreetMap contributors",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxLines = 2,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(Spacing.sm))

                GrievButton(
                    text = "Open Full",
                    onClick = onOpenFullMapClick,
                    type = GrievButtonType.OUTLINED,
                    modifier = Modifier.height(36.dp)
                )
            }
        }
    }
}

@Composable
private fun ZoneChip(color: Color, label: String) {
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
