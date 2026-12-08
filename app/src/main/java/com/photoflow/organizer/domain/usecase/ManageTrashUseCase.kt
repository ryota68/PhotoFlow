package com.photoflow.organizer.domain.usecase

import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.PermanentDeleteStepResult
import com.photoflow.organizer.domain.repository.TrashRepository
import javax.inject.Inject

class ManageTrashUseCase @Inject constructor(
    private val trashRepository: TrashRepository
) {
    suspend fun restorePhotos(photoIds: List<Long>) =
        trashRepository.restorePhotos(photoIds)

    suspend fun restoreAll() =
        trashRepository.restoreAll()

    suspend fun beginPermanentDelete(photos: List<Photo>): PermanentDeleteStepResult =
        trashRepository.beginPermanentDelete(photos)

    suspend fun finalizePermanentDelete(
        pendingPhotos: List<Photo>,
        isBatchApi30Plus: Boolean,
        resultOk: Boolean
    ): PermanentDeleteStepResult =
        trashRepository.finalizeAfterIntentSender(pendingPhotos, isBatchApi30Plus, resultOk)
}
