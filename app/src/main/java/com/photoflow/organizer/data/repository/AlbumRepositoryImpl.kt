package com.photoflow.organizer.data.repository

import androidx.room.withTransaction
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.database.PhotoFlowDatabase
import com.photoflow.organizer.data.entity.AlbumEntity
import com.photoflow.organizer.data.entity.PhotoAlbumCrossRef
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.AlbumSourceType
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.AlbumRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlbumRepositoryImpl @Inject constructor(
    private val database: PhotoFlowDatabase,
    private val albumDao: AlbumDao,
    private val photoDao: PhotoDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : AlbumRepository {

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
}
