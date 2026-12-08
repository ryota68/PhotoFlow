package com.photoflow.organizer.data.repository

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.data.media.MediaStoreDataSource
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.AlbumSourceType
import com.photoflow.organizer.domain.model.DashboardCounts
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.repository.SyncResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PhotoRepositoryImpl @Inject constructor(
    private val photoDao: PhotoDao,
    private val albumDao: AlbumDao,
    private val mediaStoreDataSource: MediaStoreDataSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : PhotoRepository {

    override fun observeDashboardCounts(): Flow<DashboardCounts> {
        return combine(
            photoDao.observeDashboardCounts(),
            albumDao.observeVirtualAlbumCount(),
            photoDao.observeDeviceBuckets()
        ) { photoCounts, virtualAlbums, deviceBuckets ->
            DashboardCounts(
                totalPhotos = photoCounts.totalPhotos,
                organizedPhotos = photoCounts.organizedPhotos,
                unorganizedPhotos = photoCounts.unorganizedPhotos,
                favoritePhotos = photoCounts.favoritePhotos,
                trashedPhotos = photoCounts.trashedPhotos,
                albumCount = virtualAlbums + deviceBuckets.size
            )
        }
    }

    override fun observeAllActivePhotosPaged(): Flow<PagingData<Photo>> {
        return Pager(
            config = PagingConfig(
                pageSize = 60,
                prefetchDistance = 24,
                enablePlaceholders = false
            ),
            pagingSourceFactory = { photoDao.pagingSourceAllActivePhotos() }
        ).flow.map { pagingData ->
            pagingData.map { it.toDomain() }
        }
    }

    override fun observeOrganizeQueue(): Flow<List<Photo>> {
        return photoDao.observeActivePhotos().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeFavorites(): Flow<List<Photo>> {
        return photoDao.observeFavorites().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeTrashed(): Flow<List<Photo>> {
        return photoDao.observeTrashed().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observePhotosByBucket(bucketId: Long): Flow<List<Photo>> {
        return photoDao.observePhotosByBucket(bucketId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun observeDeviceBuckets(): Flow<List<Album>> {
        return photoDao.observeDeviceBuckets().map { buckets ->
            buckets.map { bucket ->
                Album(
                    id = bucket.bucketId,
                    name = bucket.bucketName,
                    coverPhotoUri = bucket.coverPhotoUri,
                    photoCount = bucket.photoCount,
                    sourceType = AlbumSourceType.DEVICE_BUCKET,
                    createdAt = bucket.latestDateTaken,
                    updatedAt = bucket.latestDateTaken
                )
            }
        }
    }

    override suspend fun getPhotoById(photoId: Long): Photo? = withContext(ioDispatcher) {
        photoDao.getById(photoId)?.toDomain()
    }

    override suspend fun syncWithMediaStore(permissionState: MediaPermissionState): SyncResult =
        withContext(ioDispatcher) {
            if (permissionState == MediaPermissionState.DENIED) {
                return@withContext SyncResult.PermissionDenied
            }

            return@withContext try {
                val seenIds = HashSet<Long>()
                val querySucceeded = mediaStoreDataSource.queryAllPhotosPaged(pageSize = 500) { batch ->
                    photoDao.syncFromMediaStore(batch)
                    batch.forEach { seenIds.add(it.id) }
                }

                // Only prune photos missing from MediaStore when full permission is granted
                // so temporary partial selection or revoked permissions never erase user metadata.
                if (querySucceeded && permissionState == MediaPermissionState.GRANTED_ALL) {
                    val existingIds = photoDao.getAllPhotoIds()
                    val deletedIds = existingIds.filterNot { it in seenIds }
                    deletedIds.chunked(900).forEach { chunk ->
                        photoDao.deleteByIds(chunk)
                    }
                }

                SyncResult.Success(
                    syncedCount = seenIds.size,
                    isPartialAccess = permissionState == MediaPermissionState.GRANTED_PARTIAL
                )
            } catch (e: SecurityException) {
                SyncResult.PermissionDenied
            } catch (e: Exception) {
                SyncResult.Error(e.message ?: "同步媒體庫失敗")
            }
        }
}
