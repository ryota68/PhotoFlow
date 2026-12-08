package com.photoflow.organizer.utils

import android.content.Context
import coil.imageLoader
import com.photoflow.organizer.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun getCacheSizeBytes(): Long = withContext(ioDispatcher) {
        directorySize(context.cacheDir)
    }

    suspend fun clearAppCache(): Long = withContext(ioDispatcher) {
        runCatching {
            context.imageLoader.memoryCache?.clear()
            context.imageLoader.diskCache?.clear()
        }
        context.cacheDir.listFiles()?.forEach { child ->
            child.deleteRecursively()
        }
        directorySize(context.cacheDir)
    }

    private fun directorySize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { directorySize(it) } ?: 0L
    }
}
