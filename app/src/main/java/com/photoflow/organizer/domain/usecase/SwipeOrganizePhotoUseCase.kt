package com.photoflow.organizer.domain.usecase

import com.photoflow.organizer.domain.repository.OrganizeRepository
import javax.inject.Inject

class SwipeOrganizePhotoUseCase @Inject constructor(
    private val organizeRepository: OrganizeRepository
) {
    suspend fun favorite(photoId: Long, isFavorite: Boolean) {
        organizeRepository.setFavorite(photoId, isFavorite)
    }

    suspend fun trash(photoId: Long) {
        organizeRepository.moveToTrash(photoId)
    }

    suspend fun markReviewed(photoId: Long) {
        organizeRepository.markReviewedOnSwipeNext(photoId)
    }

    suspend fun toggleAlbum(photoId: Long, albumId: Long): Boolean {
        return organizeRepository.togglePhotoAlbum(photoId, albumId)
    }
}
