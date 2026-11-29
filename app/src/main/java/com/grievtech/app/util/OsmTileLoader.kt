package com.grievtech.app.util

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class OsmTileLoader(private val context: Context) {

    private val memoryCache = LruCache<String, ImageBitmap>(36)
    private val diskCacheDir = File(context.cacheDir, "osm_tiles").apply { mkdirs() }

    private val _loadedTiles = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val loadedTiles: StateFlow<Map<String, ImageBitmap>> = _loadedTiles.asStateFlow()

    private val pool = Executors.newFixedThreadPool(3).asCoroutineDispatcher()
    private var loadJob: Job? = null

    fun loadTilesForViewport(
        viewport: WebMercator.Viewport,
        coroutineScope: CoroutineScope
    ) {
        loadJob?.cancel()

        val z = viewport.zoom
        val requiredKeys = mutableListOf<String>()

        for (x in viewport.minTileX..viewport.maxTileX) {
            for (y in viewport.minTileY..viewport.maxTileY) {
                requiredKeys.add("${z}_${x}_${y}")
            }
        }

        val currentMap = _loadedTiles.value.toMutableMap()
        var cacheHits = 0

        for (key in requiredKeys) {
            if (!currentMap.containsKey(key)) {
                val cached = memoryCache.get(key) ?: loadFromDisk(key)
                if (cached != null) {
                    memoryCache.put(key, cached)
                    currentMap[key] = cached
                    cacheHits++
                }
            }
        }
        _loadedTiles.value = currentMap

        val missingKeys = requiredKeys.filter { !currentMap.containsKey(it) }
        Log.d("AdminDiag", "hotspot tiles z=$z needed=${requiredKeys.size} missing=${missingKeys.size} cacheHits=$cacheHits")

        if (missingKeys.isEmpty()) return

        loadJob = coroutineScope.launch(pool) {
            for (key in missingKeys) {
                val parts = key.split("_")
                if (parts.size != 3) continue
                val tileZ = parts[0].toIntOrNull() ?: continue
                val tileX = parts[1].toIntOrNull() ?: continue
                val tileY = parts[2].toIntOrNull() ?: continue

                val bitmap = fetchAndCacheTile(key, tileZ, tileX, tileY)
                if (bitmap != null) {
                    withContext(Dispatchers.Main) {
                        _loadedTiles.value = _loadedTiles.value + (key to bitmap)
                    }
                }
            }
        }
    }

    private fun loadFromDisk(key: String): ImageBitmap? {
        val file = File(diskCacheDir, "$key.png")
        if (file.exists() && file.length() > 0) {
            return try {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                bmp?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
        return null
    }

    private suspend fun fetchAndCacheTile(key: String, z: Int, x: Int, y: Int): ImageBitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val urlString = "https://tile.openstreetmap.org/$z/$x/$y.png"
                val url = URL(urlString)
                val conn = url.openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 8000
                conn.setRequestProperty("User-Agent", "${context.packageName}/1.0 (GrievTech)")

                if (conn.responseCode == 200) {
                    val bytes = conn.inputStream.readBytes()
                    conn.disconnect()

                    val diskFile = File(diskCacheDir, "$key.png")
                    diskFile.writeBytes(bytes)

                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    val imgBmp = bmp?.asImageBitmap()
                    if (imgBmp != null) {
                        memoryCache.put(key, imgBmp)
                    }
                    imgBmp
                } else {
                    conn.disconnect()
                    null
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    fun clear() {
        loadJob?.cancel()
        pool.close()
    }
}
