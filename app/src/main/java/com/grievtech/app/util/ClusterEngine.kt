package com.grievtech.app.util

import com.grievtech.app.data.model.MapPoint

enum class ZoneColorType {
    GREEN, ORANGE, RED
}

data class Cluster(
    val centerLat: Double,
    val centerLng: Double,
    val totalReports: Int,
    val points: List<MapPoint>
) {
    val zoneColorType: ZoneColorType
        get() = when {
            totalReports < 5 -> ZoneColorType.GREEN
            totalReports in 5..9 -> ZoneColorType.ORANGE
            else -> ZoneColorType.RED
        }

    val hasEmergency: Boolean
        get() = points.any { it.priority.equals("Emergency", ignoreCase = true) }
}

data class NormalizedCluster(
    val normX: Float,
    val normY: Float,
    val totalReports: Int,
    val zoneColorType: ZoneColorType,
    val hasEmergency: Boolean = false
)

object ClusterEngine {

    fun clusterPointsByGeo(
        points: List<MapPoint>,
        cellSizeDegrees: Double
    ): List<Cluster> {
        if (points.isEmpty()) return emptyList()

        val grid = mutableMapOf<Pair<Long, Long>, MutableList<MapPoint>>()

        for (point in points) {
            val gridX = (point.lng / cellSizeDegrees).toLong()
            val gridY = (point.lat / cellSizeDegrees).toLong()
            val cellKey = Pair(gridX, gridY)

            grid.getOrPut(cellKey) { mutableListOf() }.add(point)
        }

        return grid.values.map { cellPoints ->
            val sumReports = cellPoints.sumOf { it.reports.coerceAtLeast(1) }
            val avgLat = cellPoints.map { it.lat }.average()
            val avgLng = cellPoints.map { it.lng }.average()

            Cluster(
                centerLat = avgLat,
                centerLng = avgLng,
                totalReports = sumReports,
                points = cellPoints
            )
        }
    }

    fun clusterPoints(
        points: List<MapPoint>,
        cellSizePx: Double = 80.0,
        projection: (Double, Double) -> Pair<Double, Double>
    ): List<Cluster> {
        if (points.isEmpty()) return emptyList()

        val grid = mutableMapOf<Pair<Long, Long>, MutableList<MapPoint>>()

        for (point in points) {
            val (px, py) = projection(point.lat, point.lng)
            val gridX = (px / cellSizePx).toLong()
            val gridY = (py / cellSizePx).toLong()
            val cellKey = Pair(gridX, gridY)

            grid.getOrPut(cellKey) { mutableListOf() }.add(point)
        }

        return grid.values.map { cellPoints ->
            val sumReports = cellPoints.sumOf { it.reports.coerceAtLeast(1) }
            val avgLat = cellPoints.map { it.lat }.average()
            val avgLng = cellPoints.map { it.lng }.average()

            Cluster(
                centerLat = avgLat,
                centerLng = avgLng,
                totalReports = sumReports,
                points = cellPoints
            )
        }
    }

    fun computeNormalizedClusters(points: List<MapPoint>): List<NormalizedCluster> {
        if (points.isEmpty()) return emptyList()

        val minLat = points.minOf { it.lat }
        val maxLat = points.maxOf { it.lat }
        val minLng = points.minOf { it.lng }
        val maxLng = points.maxOf { it.lng }

        val latSpan = (maxLat - minLat).coerceAtLeast(0.0001)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.0001)

        val clusters = clusterPoints(
            points = points,
            cellSizePx = 60.0
        ) { lat, lng ->
            val x = (lng - minLng) / lngSpan
            val y = 1.0 - ((lat - minLat) / latSpan)
            Pair(x * 500.0, y * 300.0)
        }

        return clusters.map { c ->
            val x = ((c.centerLng - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
            val y = (1f - ((c.centerLat - minLat) / latSpan).toFloat()).coerceIn(0f, 1f)
            NormalizedCluster(
                normX = x,
                normY = y,
                totalReports = c.totalReports,
                zoneColorType = c.zoneColorType,
                hasEmergency = c.hasEmergency
            )
        }
    }

    fun formatAvgResolutionTime(hours: Double?): String {
        if (hours == null || hours < 0.0) return "N/A"
        val totalHoursInt = hours.toInt()
        val days = totalHoursInt / 24
        val remainingHours = totalHoursInt % 24

        return if (days > 0) {
            "${days}d ${remainingHours}h"
        } else {
            "${totalHoursInt}h"
        }
    }

    fun calculatePercentage(count: Int, total: Int): Int {
        if (total <= 0) return 0
        return kotlin.math.round((count.toDouble() / total.toDouble()) * 100).toInt()
    }
}
