package com.photoflow.organizer.domain.usecase

import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.OrganizeRepository
import javax.inject.Inject

class ManageAlbumsUseCase @Inject constructor(
    private val albumRepository: AlbumRepository,
    private val organizeRepository: OrganizeRepository
) {
    suspend fun createAlbum(name: String): Long =
        albumRepository.createVirtualAlbum(name)

    suspend fun renameAlbum(albumId: Long, newName: String) =
        albumRepository.renameVirtualAlbum(albumId, newName)

    suspend fun deleteAlbum(albumId: Long) =
        albumRepository.deleteVirtualAlbum(albumId)

    suspend fun addPhotosToAlbum(albumId: Long, photoIds: List<Long>) =
        albumRepository.addPhotosToVirtualAlbum(albumId, photoIds)

    suspend fun removePhotosFromAlbum(albumId: Long, photoIds: List<Long>) =
        albumRepository.removePhotosFromVirtualAlbum(albumId, photoIds)

    suspend fun setFavoriteBatch(photoIds: List<Long>, favorite: Boolean) =
        organizeRepository.setFavoriteBatch(photoIds, favorite)

    suspend fun moveToTrashBatch(photoIds: List<Long>) =
        organizeRepository.moveToTrashBatch(photoIds)
}
