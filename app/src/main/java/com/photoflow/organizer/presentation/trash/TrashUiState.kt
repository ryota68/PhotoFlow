package com.photoflow.organizer.presentation.trash

import android.content.IntentSender
import com.photoflow.organizer.domain.model.Photo

data class PendingDeleteConfirmation(
    val photos: List<Photo>,
    val isEmptyTrash: Boolean
)

data class PendingOsDeleteRequest(
    val intentSender: IntentSender,
    val pendingPhotos: List<Photo>,
    val isBatchApi30Plus: Boolean
)

data class TrashUiState(
    val trashedPhotos: List<Photo> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val trashWarningThreshold: Int = 50,
    val requireDoubleConfirmDelete: Boolean = true,
    val pendingConfirmation: PendingDeleteConfirmation? = null,
    val pendingOsDeleteRequest: PendingOsDeleteRequest? = null,
    val previewPhoto: Photo? = null,
    val isDeleting: Boolean = false,
    val message: String? = null
) {
    val selectedCount: Int
        get() = selectedIds.size
}
