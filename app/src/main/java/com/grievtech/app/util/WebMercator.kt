package com.grievtech.app.util

import com.grievtech.app.data.model.MapPoint
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin

object WebMercator {

    fun lngToWorldX(lng: Double, zoom: Int): Double {
        val normLng = (lng + 180.0) / 360.0
        return normLng * (256.0 * (1 shl zoom))
    }

    fun latToWorldY(lat: Double, zoom: Int): Double {
        val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
        val rad = Math.toRadians(clampedLat)
        val sinLat = sin(rad)
        val normY = 0.5 - (ln((1.0 + sinLat) / (1.0 - sinLat)) / (4.0 * Math.PI))
        return normY * (256.0 * (1 shl zoom))
    }

    fun worldXToTileX(worldX: Double, zoom: Int): Int {
        val maxTile = (1 shl zoom) - 1
        val tileX = floor(worldX / 256.0).toInt()
        return Math.floorMod(tileX, maxTile + 1)
    }

    fun worldYToTileY(worldY: Double, zoom: Int): Int {
        val maxTile = (1 shl zoom) - 1
        val tileY = floor(worldY / 256.0).toInt()
        return tileY.coerceIn(0, maxTile)
    }

    data class Viewport(
        val zoom: Int,
        val originX: Double,
        val originY: Double,
        val minTileX: Int,
        val maxTileX: Int,
        val minTileY: Int,
        val maxTileY: Int
    )

    fun calculateViewport(
        points: List<MapPoint>,
        canvasWidthPx: Float,
        canvasHeightPx: Float,
        paddingPx: Float = 48f
    ): Viewport {
        if (points.isEmpty()) {
            val defaultLat = 20.5937
            val defaultLng = 78.9629
            val zoom = 4
            val centerX = lngToWorldX(defaultLng, zoom)
            val centerY = latToWorldY(defaultLat, zoom)
            val originX = centerX - (canvasWidthPx / 2f)
            val originY = centerY - (canvasHeightPx / 2f)
            return buildViewport(zoom, originX, originY, canvasWidthPx, canvasHeightPx)
        }

        val minLat = points.minOf { it.lat }
        val maxLat = points.maxOf { it.lat }
        val minLng = points.minOf { it.lng }
        val maxLng = points.maxOf { it.lng }

        val latDiff = Math.abs(maxLat - minLat)
        val lngDiff = Math.abs(maxLng - minLng)

        if (points.size == 1 || (latDiff < 0.0001 && lngDiff < 0.0001)) {
            val zoom = 15
            val centerX = lngToWorldX(points.first().lng, zoom)
            val centerY = latToWorldY(points.first().lat, zoom)
            val originX = centerX - (canvasWidthPx / 2f)
            val originY = centerY - (canvasHeightPx / 2f)
            return buildViewport(zoom, originX, originY, canvasWidthPx, canvasHeightPx)
        }

        val availWidth = (canvasWidthPx - (paddingPx * 2)).coerceAtLeast(10f)
        val availHeight = (canvasHeightPx - (paddingPx * 2)).coerceAtLeast(10f)

        var selectedZoom = 3
        for (z in 16 downTo 3) {
            val xSpan = lngToWorldX(maxLng, z) - lngToWorldX(minLng, z)
            val ySpan = latToWorldY(minLat, z) - latToWorldY(maxLat, z)
            if (xSpan <= availWidth && ySpan <= availHeight) {
                selectedZoom = z
                break
            }
        }

        val centerX = (lngToWorldX(minLng, selectedZoom) + lngToWorldX(maxLng, selectedZoom)) / 2.0
        val centerY = (latToWorldY(minLat, selectedZoom) + latToWorldY(maxLat, selectedZoom)) / 2.0
        val originX = centerX - (canvasWidthPx / 2f)
        val originY = centerY - (canvasHeightPx / 2f)

        return buildViewport(selectedZoom, originX, originY, canvasWidthPx, canvasHeightPx)
    }

    private fun buildViewport(
        zoom: Int,
        originX: Double,
        originY: Double,
        canvasWidthPx: Float,
        canvasHeightPx: Float
    ): Viewport {
        val minTileX = worldXToTileX(originX, zoom)
        val maxTileX = worldXToTileX(originX + canvasWidthPx, zoom)
        val minTileY = worldYToTileY(originY, zoom)
        val maxTileY = worldYToTileY(originY + canvasHeightPx, zoom)

        return Viewport(
            zoom = zoom,
            originX = originX,
            originY = originY,
            minTileX = minTileX,
            maxTileX = maxTileX,
            minTileY = minTileY,
            maxTileY = maxTileY
        )
    }
}
