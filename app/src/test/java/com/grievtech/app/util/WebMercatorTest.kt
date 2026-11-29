package com.grievtech.app.util

import com.grievtech.app.data.model.MapPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WebMercatorTest {

    @Test
    fun lngToWorldX_centerLng_returnsHalfWorldWidth() {
        // At zoom 1, world width = 256 * 2^1 = 512
        val x = WebMercator.lngToWorldX(0.0, 1)
        assertEquals(256.0, x, 0.001)
    }

    @Test
    fun latToWorldY_clampedLatitude() {
        val yNormal = WebMercator.latToWorldY(80.0, 1)
        val yOver = WebMercator.latToWorldY(90.0, 1)
        // 90 is clamped to 85.05112878, so yOver should equal yClamped
        val yClamped = WebMercator.latToWorldY(85.05112878, 1)
        assertEquals(yClamped, yOver, 0.001)
        assertTrue(yNormal > 0)
    }

    @Test
    fun bengaluruCoordinates_atZoom12_returnsCorrectTileXAndY() {
        val lat = 12.9716
        val lng = 77.5946
        val zoom = 12

        val worldX = WebMercator.lngToWorldX(lng, zoom)
        val worldY = WebMercator.latToWorldY(lat, zoom)

        val tileX = WebMercator.worldXToTileX(worldX, zoom)
        val tileY = WebMercator.worldYToTileY(worldY, zoom)

        // Expected tile for Bengaluru at zoom 12 is tileX=2930, tileY=1899
        assertEquals(2930, tileX)
        assertEquals(1899, tileY)
    }

    @Test
    fun calculateViewport_singlePoint_returnsZoom15() {
        val points = listOf(
            MapPoint(id = "p1", lat = 12.9716, lng = 77.5946)
        )
        val viewport = WebMercator.calculateViewport(points, canvasWidthPx = 1000f, canvasHeightPx = 600f)
        assertEquals(15, viewport.zoom)
    }

    @Test
    fun calculateViewport_emptyPoints_centersOnIndia() {
        val viewport = WebMercator.calculateViewport(emptyList(), canvasWidthPx = 1000f, canvasHeightPx = 600f)
        assertEquals(4, viewport.zoom)
    }
}
