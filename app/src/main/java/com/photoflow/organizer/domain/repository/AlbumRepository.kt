package com.photoflow.organizer.domain.repository

import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.Photo
import kotlinx.coroutines.flow.Flow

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
}
