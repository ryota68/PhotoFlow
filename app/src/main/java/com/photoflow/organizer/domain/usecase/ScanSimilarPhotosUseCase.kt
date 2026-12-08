package com.photoflow.organizer.domain.usecase

import com.photoflow.organizer.domain.repository.SimilarRepository
import com.photoflow.organizer.domain.repository.SimilarityScanProgress
import javax.inject.Inject

class ScanSimilarPhotosUseCase @Inject constructor(
    private val similarRepository: SimilarRepository
) {
    suspend fun scan(onProgress: (SimilarityScanProgress) -> Unit): Int {
        return similarRepository.scanAndGroupSimilarPhotos(onProgress)
    }

    suspend fun moveUnwantedToTrash(photoIds: List<Long>) {
        similarRepository.moveUnwantedPhotosToTrash(photoIds)
    }
}
