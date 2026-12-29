package com.photoflow.organizer.domain.repository

import android.content.IntentSender
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.Photo
import kotlinx.coroutines.flow.Flow

enum class AlbumExportMode {
    COPY,
    MOVE
}

sealed interface AlbumExportStepResult {
    data class LaunchDeleteOriginalIntentSender(
        val intentSender: IntentSender,
        val pendingOriginalPhotos: List<Photo>,
        val totalCopiedCount: Int,
        val failedCopyCount: Int,
        val targetFolderDisplay: String,
        val isBatchApi30Plus: Boolean
    ) : AlbumExportStepResult

    data class Completed(
        val copiedCount: Int,
        val movedDeletedOriginalsCount: Int,
        val failedOrKeptCount: Int,
        val targetFolderDisplay: String
    ) : AlbumExportStepResult
}

interface AlbumRepository {
    fun observeVirtualAlbums(): Flow<List<Album>>
    fun observePhotosInVirtualAlbum(albumId: Long): Flow<List<Photo>>
    fun observeAlbumIdsForPhoto(photoId: Long): Flow<List<Long>>
    fun observeAlbumNamesForPhoto(photoId: Long): Flow<List<String>>
    suspend fun createVirtualAlbum(name: String, coverPhotoUri: String? = null): Long
    suspend fun renameVirtualAlbum(albumId: Long, newName: String)
    suspend fun deleteVirtualAlbum(albumId: Long)
    suspend fun addPhotosToVirtualAlbum(albumId: Long, photoIds: List<Long>)
    suspend fun removePhotosFromVirtualAlbum(albumId: Long, photoIds: List<Long>)
    suspend fun exportVirtualAlbumToDevice(
        albumId: Long,
        albumName: String,
        mode: AlbumExportMode
    ): AlbumExportStepResult
    suspend fun finalizeMoveToDeviceAfterIntentSender(
        pendingOriginalPhotos: List<Photo>,
        totalCopiedCount: Int,
        failedCopyCount: Int,
        targetFolderDisplay: String,
        isBatchApi30Plus: Boolean,
        resultOk: Boolean
    ): AlbumExportStepResult
}
