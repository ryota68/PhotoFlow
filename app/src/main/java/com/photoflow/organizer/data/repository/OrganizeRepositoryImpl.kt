package com.photoflow.organizer.data.repository

import androidx.room.withTransaction
import com.photoflow.organizer.data.dao.ActionHistoryDao
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.database.PhotoFlowDatabase
import com.photoflow.organizer.data.entity.ActionHistoryEntity
import com.photoflow.organizer.data.entity.PhotoAlbumCrossRef
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.model.ActionHistory
import com.photoflow.organizer.domain.model.ActionType
import com.photoflow.organizer.domain.model.PhotoStateSnapshot
import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.UndoResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OrganizeRepositoryImpl @Inject constructor(
    private val database: PhotoFlowDatabase,
    private val photoDao: PhotoDao,
    private val albumDao: AlbumDao,
    private val actionHistoryDao: ActionHistoryDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : OrganizeRepository {

    override fun observeLatestAction(): Flow<ActionHistory?> {
        return actionHistoryDao.observeLatestAction().map { it?.toDomain() }
    }

    override suspend fun setFavorite(photoId: Long, favorite: Boolean) = withContext(ioDispatcher) {
        database.withTransaction {
            val photo = photoDao.getById(photoId) ?: return@withTransaction
            val albumIds = albumDao.getAlbumIdsForPhoto(photoId)
            val prev = photo.toSnapshot(albumIds)
            val next = prev.copy(
                isFavorite = favorite,
                isOrganized = true
            )
            photoDao.updatePhotoState(
                photoId = photo.id,
                isFavorite = next.isFavorite,
                isTrashed = next.isTrashed,
                trashedAt = next.trashedAt,
                isOrganized = next.isOrganized,
                albumId = next.primaryAlbumId
            )
            actionHistoryDao.insert(
                ActionHistoryEntity(
                    photoUri = photo.uri,
                    previousState = prev.encode(),
                    currentState = next.encode(),
                    actionType = if (favorite) ActionType.FAVORITE.name else ActionType.UNFAVORITE.name,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun setFavoriteBatch(photoIds: List<Long>, favorite: Boolean) =
        withContext(ioDispatcher) {
            if (photoIds.isEmpty()) return@withContext
            photoIds.chunked(900).forEach { chunk ->
                photoDao.updateFavoriteBatch(chunk, favorite)
            }
        }

    override suspend fun moveToTrash(photoId: Long) = withContext(ioDispatcher) {
        database.withTransaction {
            val photo = photoDao.getById(photoId) ?: return@withTransaction
            val albumIds = albumDao.getAlbumIdsForPhoto(photoId)
            val now = System.currentTimeMillis()
            val prev = photo.toSnapshot(albumIds)
            val next = prev.copy(
                isTrashed = true,
                trashedAt = now,
                isOrganized = true
            )
            photoDao.updatePhotoState(
                photoId = photo.id,
                isFavorite = next.isFavorite,
                isTrashed = next.isTrashed,
                trashedAt = next.trashedAt,
                isOrganized = next.isOrganized,
                albumId = next.primaryAlbumId
            )
            actionHistoryDao.insert(
                ActionHistoryEntity(
                    photoUri = photo.uri,
                    previousState = prev.encode(),
                    currentState = next.encode(),
                    actionType = ActionType.TRASH.name,
                    createdAt = now
                )
            )
        }
    }

    override suspend fun moveToTrashBatch(photoIds: List<Long>) =
        withContext(ioDispatcher) {
            if (photoIds.isEmpty()) return@withContext
            val now = System.currentTimeMillis()
            photoIds.chunked(900).forEach { chunk ->
                photoDao.markTrashedBatch(chunk, now)
            }
        }

    override suspend fun markReviewedOnSwipeNext(photoId: Long) = withContext(ioDispatcher) {
        database.withTransaction {
            val photo = photoDao.getById(photoId) ?: return@withTransaction
            if (photo.isOrganized) return@withTransaction
            val albumIds = albumDao.getAlbumIdsForPhoto(photoId)
            val prev = photo.toSnapshot(albumIds)
            val next = prev.copy(isOrganized = true)
            photoDao.updatePhotoState(
                photoId = photo.id,
                isFavorite = next.isFavorite,
                isTrashed = next.isTrashed,
                trashedAt = next.trashedAt,
                isOrganized = true,
                albumId = next.primaryAlbumId
            )
            actionHistoryDao.insert(
                ActionHistoryEntity(
                    photoUri = photo.uri,
                    previousState = prev.encode(),
                    currentState = next.encode(),
                    actionType = ActionType.SKIP.name,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    override suspend fun togglePhotoAlbum(photoId: Long, albumId: Long): Boolean =
        withContext(ioDispatcher) {
            var added = false
            database.withTransaction {
                val photo = photoDao.getById(photoId) ?: return@withTransaction
                val currentAlbums = albumDao.getAlbumIdsForPhoto(photoId)
                val now = System.currentTimeMillis()
                val prev = photo.toSnapshot(currentAlbums)

                val updatedAlbums: List<Long>
                val actionType: ActionType
                if (albumId in currentAlbums) {
                    albumDao.removePhotosFromAlbum(albumId, listOf(photoId))
                    updatedAlbums = currentAlbums.filterNot { it == albumId }
                    actionType = ActionType.REMOVE_FROM_ALBUM
                    added = false
                } else {
                    albumDao.insertPhotoAlbumCrossRefs(
                        listOf(PhotoAlbumCrossRef(photoId = photoId, albumId = albumId, addedAt = now))
                    )
                    updatedAlbums = currentAlbums + albumId
                    actionType = ActionType.ADD_TO_ALBUM
                    added = true
                }

                val newPrimaryAlbum = updatedAlbums.firstOrNull()
                val next = prev.copy(
                    isOrganized = true,
                    primaryAlbumId = newPrimaryAlbum,
                    albumIds = updatedAlbums
                )
                photoDao.updatePhotoState(
                    photoId = photo.id,
                    isFavorite = next.isFavorite,
                    isTrashed = next.isTrashed,
                    trashedAt = next.trashedAt,
                    isOrganized = true,
                    albumId = newPrimaryAlbum
                )
                actionHistoryDao.insert(
                    ActionHistoryEntity(
                        photoUri = photo.uri,
                        previousState = prev.encode(),
                        currentState = next.encode(),
                        actionType = actionType.name,
                        createdAt = now
                    )
                )
            }
            added
        }

    override suspend fun undoLastAction(): UndoResult? = withContext(ioDispatcher) {
        var result: UndoResult? = null
        database.withTransaction {
            val latest = actionHistoryDao.getLatestAction() ?: return@withTransaction
            val photo = photoDao.getByUri(latest.photoUri)
            if (photo != null) {
                val previous = PhotoStateSnapshot.decode(latest.previousState)
                photoDao.updatePhotoState(
                    photoId = photo.id,
                    isFavorite = previous.isFavorite,
                    isTrashed = previous.isTrashed,
                    trashedAt = previous.trashedAt,
                    isOrganized = previous.isOrganized,
                    albumId = previous.primaryAlbumId
                )
                albumDao.replacePhotoAlbums(
                    photoId = photo.id,
                    albumIds = previous.albumIds,
                    timestamp = System.currentTimeMillis()
                )
            }
            actionHistoryDao.deleteById(latest.id)
            val actionType = runCatching { ActionType.valueOf(latest.actionType) }
                .getOrDefault(ActionType.SKIP)
            result = UndoResult(
                photoId = photo?.id,
                photoUri = latest.photoUri,
                undoneActionType = actionType
            )
        }
        result
    }

    private fun PhotoEntity.toSnapshot(albumIds: List<Long>): PhotoStateSnapshot {
        return PhotoStateSnapshot(
            isFavorite = isFavorite,
            isTrashed = isTrashed,
            trashedAt = trashedAt,
            isOrganized = isOrganized,
            primaryAlbumId = albumId,
            albumIds = albumIds
        )
    }
}
