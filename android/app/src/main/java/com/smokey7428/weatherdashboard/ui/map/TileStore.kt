package com.smokey7428.weatherdashboard.ui.map

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.smokey7428.weatherdashboard.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/* Tile images for the map. Memory cache first, then a private disk cache, then
 * the network — always through Http, so the host allow-list still applies. */
class TileStore(private val context: Context, private val http: Http) {

    private val memory = object : LruCache<String, ImageBitmap>(96) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = 1
    }
    private val permits = Semaphore(6)
    private val diskDir = File(context.cacheDir, "tiles").apply { mkdirs() }

    @Volatile
    private var pruned = false

    suspend fun load(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
        memory.get(url)?.let { return@withContext it }
        permits.withPermit {
            memory.get(url)?.let { return@withContext it }
            try {
                pruneOnce()
            } catch (e: Exception) {
                // a cache that cannot be pruned is still usable
            }
            val file = File(diskDir, digest(url) + ".tile")
            val bytes = try {
                if (file.isFile && file.length() > 0) {
                    file.readBytes()
                } else {
                    val fresh = http.getBytes(url)
                    runCatching { file.writeBytes(fresh) }
                    fresh
                }
            } catch (e: Exception) {
                return@withContext null
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: return@withContext null
            val image = bitmap.asImageBitmap()
            memory.put(url, image)
            image
        }
    }

    /* Radar frames get a new URL every ten minutes, so without a cap the disk
     * cache would grow forever. Keep a week and at most ~1200 tiles. */
    private fun pruneOnce() {
        if (pruned) return
        pruned = true
        val cutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val files = diskDir.listFiles() ?: return
        for (f in files) {
            if (f.lastModified() < cutoff) f.delete()
        }
        val remaining = diskDir.listFiles() ?: return
        if (remaining.size > MAX_TILES) {
            remaining.sortedBy { it.lastModified() }
                .take(remaining.size - MAX_TILES)
                .forEach { it.delete() }
        }
    }

    private fun digest(url: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append((b.toInt() and 0xFF).toString(16).padStart(2, '0'))
        return sb.toString()
    }

    companion object {
        private const val MAX_TILES = 1200
    }
}
