package com.photoflow.organizer.domain.usecase

import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.repository.SyncResult
import javax.inject.Inject

class SyncMediaPhotosUseCase @Inject constructor(
    private val photoRepository: PhotoRepository
) {
    suspend operator fun invoke(permissionState: MediaPermissionState): SyncResult {
        return photoRepository.syncWithMediaStore(permissionState)
    }
}
