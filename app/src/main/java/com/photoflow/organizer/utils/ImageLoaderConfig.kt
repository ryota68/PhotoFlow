package com.photoflow.organizer.utils

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache

/**
 * Configures Coil's shared [ImageLoader] to favor memory/disk thumbnail caching
 * so large photo libraries remain responsive without loading full bitmaps unnecessarily.
 */
object ImageLoaderConfig {

    private const val DISK_CACHE_DIR = "image_cache"
    private const val MEMORY_CACHE_PERCENT = 0.25
    private const val DISK_CACHE_MAX_BYTES = 150L * 1024L * 1024L // 150 MB

    fun create(context: Context): ImageLoader {
        return ImageLoader.Builder(context)
            .memoryCache {
                MemoryCache.Builder(context)
                    .maxSizePercent(MEMORY_CACHE_PERCENT)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(context.cacheDir.resolve(DISK_CACHE_DIR))
                    .maxSizeBytes(DISK_CACHE_MAX_BYTES)
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
    }
}
