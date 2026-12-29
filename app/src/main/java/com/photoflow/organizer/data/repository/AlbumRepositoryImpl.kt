package com.photoflow.organizer.data.repository

import android.net.Uri
import android.os.Build
import androidx.annotation.VisibleForTesting
import androidx.room.withTransaction
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.database.PhotoFlowDatabase
import com.photoflow.organizer.data.entity.AlbumEntity
import com.photoflow.organizer.data.entity.PhotoAlbumCrossRef
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.data.media.LegacyDeleteOutcome
import com.photoflow.organizer.data.media.MediaStoreDataSource
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.AlbumSourceType
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.AlbumExportMode
import com.photoflow.organizer.domain.repository.AlbumExportStepResult
import com.photoflow.organizer.domain.repository.AlbumRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlbumRepositoryImpl private constructor(
    private val database: PhotoFlowDatabase,
    private val albumDao: AlbumDao,
    private val photoDao: PhotoDao,
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val ioDispatcher: CoroutineDispatcher,
    private val sdkIntProvider: () -> Int,
    private val uriParser: (String) -> Uri
) : AlbumRepository {

    @Inject
    constructor(
        database: PhotoFlowDatabase,
        albumDao: AlbumDao,
        photoDao: PhotoDao,
        mediaStoreDataSource: MediaStoreDataSource,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this(
        database = database,
        albumDao = albumDao,
        photoDao = photoDao,
        mediaStoreDataSource = mediaStoreDataSource,
        ioDispatcher = ioDispatcher,
        sdkIntProvider = { Build.VERSION.SDK_INT },
        uriParser = { Uri.parse(it) }
    )

    @VisibleForTesting
    internal constructor(
        database: PhotoFlowDatabase,
        albumDao: AlbumDao,
        photoDao: PhotoDao,
        mediaStoreDataSource: MediaStoreDataSource,
        ioDispatcher: CoroutineDispatcher,
        sdkInt: Int,
        uriParser: (String) -> Uri
    ) : this(
        database = database,
        albumDao = albumDao,
        photoDao = photoDao,
        mediaStoreDataSource = mediaStoreDataSource,
        ioDispatcher = ioDispatcher,
        sdkIntProvider = { sdkInt },
        uriParser = uriParser
    )

    override fun observeVirtualAlbums(): Flow<List<Album>> {
        return albumDao.observeVirtualAlbumsWithCount().map { list ->
            list.map { item ->
                Album(
                    id = item.id,
                    name = item.name,
                    coverPhotoUri = item.coverPhotoUri,
                    photoCount = item.photoCount,
                    sourceType = AlbumSourceType.VIRTUAL,
                    createdAt = item.createdAt,
                    updatedAt = item.updatedAt
                )
            }
        }
    }

    override fun observePhotosInVirtualAlbum(albumId: Long): Flow<List<Photo>> {
        return albumDao.observePhotosInAlbum(albumId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeAlbumIdsForPhoto(photoId: Long): Flow<List<Long>> {
        return albumDao.observeAlbumIdsForPhoto(photoId)
    }

    override fun observeAlbumNamesForPhoto(photoId: Long): Flow<List<String>> {
        return albumDao.observeAlbumNamesForPhoto(photoId)
    }

    override suspend fun createVirtualAlbum(name: String, coverPhotoUri: String?): Long =
        withContext(ioDispatcher) {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "相簿名稱不可為空白" }
            val now = System.currentTimeMillis()
            albumDao.insertAlbum(
                AlbumEntity(
                    name = trimmed,
                    coverPhotoUri = coverPhotoUri,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }

    override suspend fun renameVirtualAlbum(albumId: Long, newName: String) =
        withContext(ioDispatcher) {
            val trimmed = newName.trim()
            require(trimmed.isNotEmpty()) { "相簿名稱不可為空白" }
            albumDao.renameAlbum(albumId, trimmed, System.currentTimeMillis())
        }

    override suspend fun deleteVirtualAlbum(albumId: Long) = withContext(ioDispatcher) {
        albumDao.deleteAlbumById(albumId)
    }

    override suspend fun addPhotosToVirtualAlbum(albumId: Long, photoIds: List<Long>) =
        withContext(ioDispatcher) {
            if (photoIds.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            database.withTransaction {
                val refs = photoIds.distinct().map { photoId ->
                    PhotoAlbumCrossRef(photoId = photoId, albumId = albumId, addedAt = now)
                }
                albumDao.insertPhotoAlbumCrossRefs(refs)
                val photos = photoDao.getByIds(photoIds)
                photos.forEach { photo ->
                    photoDao.updatePhotoState(
                        photoId = photo.id,
                        isFavorite = photo.isFavorite,
                        isTrashed = photo.isTrashed,
                        trashedAt = photo.trashedAt,
                        isOrganized = true,
                        albumId = photo.albumId ?: albumId
                    )
                }
                val firstCover = photos.firstOrNull()?.uri
                if (firstCover != null) {
                    albumDao.updateAlbumCover(albumId, firstCover, now)
                }
            }
        }

    override suspend fun removePhotosFromVirtualAlbum(albumId: Long, photoIds: List<Long>) =
        withContext(ioDispatcher) {
            if (photoIds.isEmpty()) return@withContext
            database.withTransaction {
                albumDao.removePhotosFromAlbum(albumId, photoIds)
                photoIds.forEach { photoId ->
                    val photo = photoDao.getById(photoId) ?: return@forEach
                    if (photo.albumId == albumId) {
                        val fallbackAlbumId = albumDao.getAlbumIdsForPhoto(photoId).firstOrNull()
                        photoDao.updatePhotoState(
                            photoId = photo.id,
                            isFavorite = photo.isFavorite,
                            isTrashed = photo.isTrashed,
                            trashedAt = photo.trashedAt,
                            isOrganized = photo.isOrganized,
                            albumId = fallbackAlbumId
                        )
                    }
                }
            }
        }

    override suspend fun exportVirtualAlbumToDevice(
        albumId: Long,
        albumName: String,
        mode: AlbumExportMode
    ): AlbumExportStepResult = withContext(ioDispatcher) {
        val photos = albumDao.getPhotosInAlbumOnce(albumId)
        val safeFolder = mediaStoreDataSource.sanitizeFolderName(albumName)
        val targetFolderDisplay = "Pictures/PhotoFlow/$safeFolder"

        if (photos.isEmpty()) {
            return@withContext AlbumExportStepResult.Completed(
                copiedCount = 0,
                movedDeletedOriginalsCount = 0,
                failedOrKeptCount = 0,
                targetFolderDisplay = targetFolderDisplay
            )
        }

        val succeededPairs = mutableListOf<Pair<PhotoEntity, PhotoEntity>>()
        var failedCopyCount = 0

        for (photo in photos) {
            val copiedEntity = mediaStoreDataSource.copyPhotoToDeviceFolder(
                sourceUri = uriParser(photo.uri),
                fileName = photo.fileName,
                mimeType = photo.mimeType,
                dateTaken = photo.dateTaken,
                folderName = albumName
            )
            if (copiedEntity != null) {
                succeededPairs.add(photo to copiedEntity)
            } else {
                failedCopyCount++
            }
        }

        if (succeededPairs.isEmpty()) {
            return@withContext AlbumExportStepResult.Completed(
                copiedCount = 0,
                movedDeletedOriginalsCount = 0,
                failedOrKeptCount = failedCopyCount,
                targetFolderDisplay = targetFolderDisplay
            )
        }

        val now = System.currentTimeMillis()
        database.withTransaction {
            val newEntities = succeededPairs.map { (oldPhoto, newPhoto) ->
                if (mode == AlbumExportMode.MOVE) {
                    newPhoto.copy(
                        albumId = oldPhoto.albumId,
                        isFavorite = oldPhoto.isFavorite,
                        isOrganized = true
                    )
                } else {
                    newPhoto.copy(isOrganized = true)
                }
            }
            photoDao.insertIgnore(newEntities)

            if (mode == AlbumExportMode.MOVE) {
                succeededPairs.forEach { (oldPhoto, newPhoto) ->
                    val oldAlbums = albumDao.getAlbumIdsForPhoto(oldPhoto.id)
                    if (oldAlbums.isNotEmpty()) {
                        albumDao.insertPhotoAlbumCrossRefs(
                            oldAlbums.map { aId ->
                                PhotoAlbumCrossRef(photoId = newPhoto.id, albumId = aId, addedAt = now)
                            }
                        )
                    }
                }
                val firstNewUri = succeededPairs.firstOrNull()?.second?.uri
                if (firstNewUri != null) {
                    albumDao.updateAlbumCover(albumId, firstNewUri, now)
                }
            }
        }

        if (mode == AlbumExportMode.COPY) {
            return@withContext AlbumExportStepResult.Completed(
                copiedCount = succeededPairs.size,
                movedDeletedOriginalsCount = 0,
                failedOrKeptCount = failedCopyCount,
                targetFolderDisplay = targetFolderDisplay
            )
        }

        // MOVE mode: safe copy succeeded; now request OS permission to delete original files.
        val originalDomainPhotos = succeededPairs.map { it.first.toDomain() }
        if (sdkIntProvider() >= Build.VERSION_CODES.R) {
            val intentSender = mediaStoreDataSource.createBatchDeleteIntentSender(
                originalDomainPhotos.map { uriParser(it.uri) }
            )
            if (intentSender != null) {
                return@withContext AlbumExportStepResult.LaunchDeleteOriginalIntentSender(
                    intentSender = intentSender,
                    pendingOriginalPhotos = originalDomainPhotos,
                    totalCopiedCount = succeededPairs.size,
                    failedCopyCount = failedCopyCount,
                    targetFolderDisplay = targetFolderDisplay,
                    isBatchApi30Plus = true
                )
            }
            return@withContext AlbumExportStepResult.Completed(
                copiedCount = succeededPairs.size,
                movedDeletedOriginalsCount = 0,
                failedOrKeptCount = failedCopyCount + originalDomainPhotos.size,
                targetFolderDisplay = targetFolderDisplay
            )
        }

        processLegacyMoveDeletionQueue(
            queue = originalDomainPhotos,
            initialDeletedOriginals = 0,
            totalCopiedCount = succeededPairs.size,
            failedCopyCount = failedCopyCount,
            targetFolderDisplay = targetFolderDisplay
        )
    }

    override suspend fun finalizeMoveToDeviceAfterIntentSender(
        pendingOriginalPhotos: List<Photo>,
        totalCopiedCount: Int,
        failedCopyCount: Int,
        targetFolderDisplay: String,
        isBatchApi30Plus: Boolean,
        resultOk: Boolean
    ): AlbumExportStepResult = withContext(ioDispatcher) {
        if (pendingOriginalPhotos.isEmpty()) {
            return@withContext AlbumExportStepResult.Completed(
                copiedCount = totalCopiedCount,
                movedDeletedOriginalsCount = 0,
                failedOrKeptCount = failedCopyCount,
                targetFolderDisplay = targetFolderDisplay
            )
        }

        if (isBatchApi30Plus) {
            if (!resultOk) {
                return@withContext AlbumExportStepResult.Completed(
                    copiedCount = totalCopiedCount,
                    movedDeletedOriginalsCount = 0,
                    failedOrKeptCount = failedCopyCount + pendingOriginalPhotos.size,
                    targetFolderDisplay = targetFolderDisplay
                )
            }
            val uris = pendingOriginalPhotos.map { uriParser(it.uri) }
            val deletedUris = mediaStoreDataSource.filterNonExistentUris(uris).toSet()
            val deletedIds = pendingOriginalPhotos
                .filter { uriParser(it.uri) in deletedUris }
                .map { it.id }

            deletedIds.chunked(900).forEach { chunk ->
                photoDao.deleteByIds(chunk)
            }

            return@withContext AlbumExportStepResult.Completed(
                copiedCount = totalCopiedCount,
                movedDeletedOriginalsCount = deletedIds.size,
                failedOrKeptCount = failedCopyCount + (pendingOriginalPhotos.size - deletedIds.size),
                targetFolderDisplay = targetFolderDisplay
            )
        }

        val current = pendingOriginalPhotos.first()
        val remaining = pendingOriginalPhotos.drop(1)
        var deletedHere = 0
        var keptHere = 0

        if (resultOk) {
            when (mediaStoreDataSource.deletePhotoLegacyOrRecoverable(uriParser(current.uri))) {
                LegacyDeleteOutcome.Deleted -> {
                    photoDao.deleteByIds(listOf(current.id))
                    deletedHere = 1
                }
                is LegacyDeleteOutcome.RecoverablePermissionRequired,
                LegacyDeleteOutcome.Failed -> keptHere = 1
            }
        } else {
            keptHere = 1
        }

        if (remaining.isEmpty()) {
            AlbumExportStepResult.Completed(
                copiedCount = totalCopiedCount,
                movedDeletedOriginalsCount = deletedHere,
                failedOrKeptCount = failedCopyCount + keptHere,
                targetFolderDisplay = targetFolderDisplay
            )
        } else {
            when (
                val next = processLegacyMoveDeletionQueue(
                    queue = remaining,
                    initialDeletedOriginals = deletedHere,
                    totalCopiedCount = totalCopiedCount,
                    failedCopyCount = failedCopyCount + keptHere,
                    targetFolderDisplay = targetFolderDisplay
                )
            ) {
                is AlbumExportStepResult.Completed -> next
                is AlbumExportStepResult.LaunchDeleteOriginalIntentSender -> next
            }
        }
    }

    private suspend fun processLegacyMoveDeletionQueue(
        queue: List<Photo>,
        initialDeletedOriginals: Int,
        totalCopiedCount: Int,
        failedCopyCount: Int,
        targetFolderDisplay: String
    ): AlbumExportStepResult {
        var deletedOriginals = initialDeletedOriginals
        var keptCount = failedCopyCount

        for (index in queue.indices) {
            val photo = queue[index]
            when (val outcome = mediaStoreDataSource.deletePhotoLegacyOrRecoverable(uriParser(photo.uri))) {
                LegacyDeleteOutcome.Deleted -> {
                    photoDao.deleteByIds(listOf(photo.id))
                    deletedOriginals++
                }
                is LegacyDeleteOutcome.RecoverablePermissionRequired -> {
                    return AlbumExportStepResult.LaunchDeleteOriginalIntentSender(
                        intentSender = outcome.intentSender,
                        pendingOriginalPhotos = queue.subList(index, queue.size).toList(),
                        totalCopiedCount = totalCopiedCount,
                        failedCopyCount = keptCount,
                        targetFolderDisplay = targetFolderDisplay,
                        isBatchApi30Plus = false
                    )
                }
                LegacyDeleteOutcome.Failed -> keptCount++
            }
        }

        return AlbumExportStepResult.Completed(
            copiedCount = totalCopiedCount,
            movedDeletedOriginalsCount = deletedOriginals,
            failedOrKeptCount = keptCount,
            targetFolderDisplay = targetFolderDisplay
        )
    }
}
