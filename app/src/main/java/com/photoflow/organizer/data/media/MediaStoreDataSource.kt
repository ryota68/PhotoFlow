package com.photoflow.organizer.data.media

import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.database.Cursor
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.di.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

sealed interface LegacyDeleteOutcome {
    data object Deleted : LegacyDeleteOutcome
    data class RecoverablePermissionRequired(val intentSender: IntentSender) : LegacyDeleteOutcome
    data object Failed : LegacyDeleteOutcome
}

@Singleton
class MediaStoreDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val contentResolver: ContentResolver
        get() = context.contentResolver

    private val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.SIZE,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
        MediaStore.Images.Media.MIME_TYPE,
        MediaStore.Images.Media.BUCKET_ID,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME
    )

    /**
     * Incrementally queries MediaStore in batches so very large photo libraries do not exhaust
     * memory. Uses SQL LIMIT/OFFSET Bundle args on API 30+ and chunked cursor iteration on API 26-29.
     */
    suspend fun queryAllPhotosPaged(
        pageSize: Int = 500,
        onPage: suspend (List<PhotoEntity>) -> Unit
    ): Boolean = withContext(ioDispatcher) {
        val now = System.currentTimeMillis()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            queryPagedApi30Plus(pageSize, now, onPage)
        } else {
            queryChunkedPreApi30(pageSize, now, onPage)
        }
    }

    private suspend fun queryPagedApi30Plus(
        pageSize: Int,
        now: Long,
        onPage: suspend (List<PhotoEntity>) -> Unit
    ): Boolean {
        var offset = 0
        var anyQuerySucceeded = false

        while (true) {
            val queryArgs = Bundle().apply {
                putInt(ContentResolver.QUERY_ARG_LIMIT, pageSize)
                putInt(ContentResolver.QUERY_ARG_OFFSET, offset)
                putStringArray(
                    ContentResolver.QUERY_ARG_SORT_COLUMNS,
                    arrayOf(
                        MediaStore.Images.Media.DATE_TAKEN,
                        MediaStore.Images.Media.DATE_MODIFIED,
                        MediaStore.Images.Media._ID
                    )
                )
                putInt(
                    ContentResolver.QUERY_ARG_SORT_DIRECTION,
                    ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                )
            }

            val cursor = contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                queryArgs,
                null
            ) ?: break

            anyQuerySucceeded = true
            val batch = ArrayList<PhotoEntity>(pageSize)
            cursor.use { c ->
                val indices = CursorIndices.from(c)
                while (c.moveToNext()) {
                    batch.add(c.toPhotoEntity(indices, now))
                }
            }

            if (batch.isNotEmpty()) {
                onPage(batch)
            }
            if (batch.size < pageSize) {
                break
            }
            offset += pageSize
        }

        return anyQuerySucceeded
    }

    private suspend fun queryChunkedPreApi30(
        pageSize: Int,
        now: Long,
        onPage: suspend (List<PhotoEntity>) -> Unit
    ): Boolean {
        val sortOrder =
            "${MediaStore.Images.Media.DATE_TAKEN} DESC, " +
                "${MediaStore.Images.Media.DATE_MODIFIED} DESC, " +
                "${MediaStore.Images.Media._ID} DESC"

        val cursor = contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            sortOrder
        ) ?: return false

        cursor.use { c ->
            val indices = CursorIndices.from(c)
            val batch = ArrayList<PhotoEntity>(pageSize)
            while (c.moveToNext()) {
                batch.add(c.toPhotoEntity(indices, now))
                if (batch.size >= pageSize) {
                    onPage(batch.toList())
                    batch.clear()
                }
            }
            if (batch.isNotEmpty()) {
                onPage(batch.toList())
            }
        }
        return true
    }

    private fun Cursor.toPhotoEntity(indices: CursorIndices, now: Long): PhotoEntity {
        val id = getLong(indices.id)
        val contentUri = ContentUris.withAppendedId(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            id
        )
        val dateModifiedSec = getLong(indices.dateModified)
        val dateModifiedMs = if (dateModifiedSec > 0L) dateModifiedSec * 1000L else now
        val rawDateTaken = if (isNull(indices.dateTaken)) 0L else getLong(indices.dateTaken)
        val dateTakenMs = if (rawDateTaken > 0L) rawDateTaken else dateModifiedMs

        return PhotoEntity(
            id = id,
            uri = contentUri.toString(),
            fileName = getString(indices.fileName) ?: "IMG_$id",
            dateTaken = dateTakenMs,
            dateModified = dateModifiedMs,
            fileSize = getLong(indices.fileSize).coerceAtLeast(0L),
            width = getInt(indices.width).coerceAtLeast(0),
            height = getInt(indices.height).coerceAtLeast(0),
            mimeType = getString(indices.mimeType) ?: "image/*",
            bucketId = getLong(indices.bucketId),
            bucketName = getString(indices.bucketName)?.takeIf { it.isNotBlank() } ?: "其他相簿",
            createdAt = now
        )
    }

    private class CursorIndices(
        val id: Int,
        val fileName: Int,
        val dateTaken: Int,
        val dateModified: Int,
        val fileSize: Int,
        val width: Int,
        val height: Int,
        val mimeType: Int,
        val bucketId: Int,
        val bucketName: Int
    ) {
        companion object {
            fun from(cursor: Cursor) = CursorIndices(
                id = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID),
                fileName = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME),
                dateTaken = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN),
                dateModified = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED),
                fileSize = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE),
                width = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH),
                height = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT),
                mimeType = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE),
                bucketId = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID),
                bucketName = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            )
        }
    }

    /**
     * Android 11+ (API 30+) system-managed batch delete confirmation IntentSender.
     */
    fun createBatchDeleteIntentSender(uris: List<Uri>): IntentSender? {
        if (uris.isEmpty()) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(contentResolver, uris).intentSender
        } else {
            null
        }
    }

    /**
     * Android 8 - 10 (API 26 - 29) single-item delete handling RecoverableSecurityException.
     */
    suspend fun deletePhotoLegacyOrRecoverable(uri: Uri): LegacyDeleteOutcome =
        withContext(ioDispatcher) {
            try {
                val rowsDeleted = contentResolver.delete(uri, null, null)
                if (rowsDeleted > 0) LegacyDeleteOutcome.Deleted else LegacyDeleteOutcome.Failed
            } catch (securityException: SecurityException) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                    securityException is RecoverableSecurityException
                ) {
                    LegacyDeleteOutcome.RecoverablePermissionRequired(
                        securityException.userAction.actionIntent.intentSender
                    )
                } else {
                    LegacyDeleteOutcome.Failed
                }
            }
        }

    /**
     * Checks which URIs no longer exist in MediaStore after an OS delete authorization completes,
     * so cancelled or skipped deletions are never falsely reported as deleted.
     */
    suspend fun filterNonExistentUris(uris: List<Uri>): List<Uri> = withContext(ioDispatcher) {
        uris.filter { uri ->
            val exists = runCatching {
                contentResolver.query(
                    uri,
                    arrayOf(MediaStore.Images.Media._ID),
                    null,
                    null,
                    null
                )?.use { cursor -> cursor.moveToFirst() } ?: false
            }.getOrDefault(false)
            !exists
        }
    }

    /**
     * Copies a photo into the device's Pictures/PhotoFlow/<folderName> folder via MediaStore.
     * Returns the newly created [PhotoEntity] if successful, or null on failure.
     */
    suspend fun copyPhotoToDeviceFolder(
        sourceUri: Uri,
        fileName: String,
        mimeType: String,
        dateTaken: Long,
        folderName: String
    ): PhotoEntity? = withContext(ioDispatcher) {
        val safeFolder = sanitizeFolderName(folderName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            copyPhotoApi29Plus(sourceUri, fileName, mimeType, dateTaken, safeFolder)
        } else {
            copyPhotoLegacyPre29(sourceUri, fileName, safeFolder)
        }
    }

    fun sanitizeFolderName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .trim()
            .trim('.')
        return cleaned.ifBlank { "PhotoFlowAlbum" }
    }

    private fun copyPhotoApi29Plus(
        sourceUri: Uri,
        fileName: String,
        mimeType: String,
        dateTaken: Long,
        safeFolder: String
    ): PhotoEntity? {
        val relativePath = "${Environment.DIRECTORY_PICTURES}/PhotoFlow/$safeFolder"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType.ifBlank { "image/jpeg" })
            put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
            if (dateTaken > 0L) {
                put(MediaStore.Images.Media.DATE_TAKEN, dateTaken)
            }
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val destUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return null

        val copied = runCatching {
            contentResolver.openInputStream(sourceUri)?.use { input ->
                contentResolver.openOutputStream(destUri)?.use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                } ?: error("Cannot open destination output stream")
            } ?: error("Cannot open source input stream")
        }.isSuccess

        if (!copied) {
            runCatching { contentResolver.delete(destUri, null, null) }
            return null
        }

        val publishValues = ContentValues().apply {
            put(MediaStore.Images.Media.IS_PENDING, 0)
        }
        contentResolver.update(destUri, publishValues, null, null)
        return queryPhotoByUri(destUri)
    }

    @Suppress("DEPRECATION")
    private suspend fun copyPhotoLegacyPre29(
        sourceUri: Uri,
        fileName: String,
        safeFolder: String
    ): PhotoEntity? {
        val picturesRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val targetDir = File(picturesRoot, "PhotoFlow/$safeFolder")
        if (!targetDir.exists() && !targetDir.mkdirs()) {
            return null
        }

        val targetFile = resolveUniqueFile(targetDir, fileName)
        val copied = runCatching {
            contentResolver.openInputStream(sourceUri)?.use { input ->
                targetFile.outputStream().use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: error("Cannot open source input stream")
        }.isSuccess

        if (!copied) {
            targetFile.delete()
            return null
        }

        val scannedUri = scanFileBlocking(targetFile.absolutePath) ?: return null
        return queryPhotoByUri(scannedUri)
    }

    private fun resolveUniqueFile(directory: File, fileName: String): File {
        val initial = File(directory, fileName)
        if (!initial.exists()) return initial
        val dotIndex = fileName.lastIndexOf('.')
        val base = if (dotIndex > 0) fileName.substring(0, dotIndex) else fileName
        val ext = if (dotIndex > 0) fileName.substring(dotIndex) else ""
        var counter = 1
        while (true) {
            val candidate = File(directory, "${base}_$counter$ext")
            if (!candidate.exists()) return candidate
            counter++
        }
    }

    private suspend fun scanFileBlocking(path: String): Uri? =
        suspendCancellableCoroutine { cont ->
            MediaScannerConnection.scanFile(
                context,
                arrayOf(path),
                null
            ) { _, uri ->
                if (cont.isActive) {
                    cont.resume(uri)
                }
            }
        }

    private fun queryPhotoByUri(uri: Uri): PhotoEntity? {
        val now = System.currentTimeMillis()
        return runCatching {
            contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.toPhotoEntity(CursorIndices.from(cursor), now)
                } else {
                    null
                }
            }
        }.getOrNull()
    }
}
