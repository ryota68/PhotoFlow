package com.photoflow.organizer.domain.repository

import androidx.paging.PagingData
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.DashboardCounts
import com.photoflow.organizer.domain.model.Photo
import kotlinx.coroutines.flow.Flow

sealed interface SyncResult {
    data class Success(val syncedCount: Int, val isPartialAccess: Boolean) : SyncResult
    data object PermissionDenied : SyncResult
    data class Error(val message: String) : SyncResult
}

interface PhotoRepository {
    fun observeDashboardCounts(): Flow<DashboardCounts>
    fun observeAllActivePhotosPaged(): Flow<PagingData<Photo>>
    fun observeOrganizeQueue(): Flow<List<Photo>>
    fun observeFavorites(): Flow<List<Photo>>
    fun observeTrashed(): Flow<List<Photo>>
    fun observePhotosByBucket(bucketId: Long): Flow<List<Photo>>
    fun observeDeviceBuckets(): Flow<List<Album>>
    suspend fun getPhotoById(photoId: Long): Photo?
    suspend fun syncWithMediaStore(permissionState: MediaPermissionState): SyncResult
}
