package com.photoflow.organizer.presentation.organize

import com.photoflow.organizer.domain.model.ActionHistory
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.Photo

data class OrganizeUiState(
    val photos: List<Photo> = emptyList(),
    val currentIndex: Int = 0,
    val virtualAlbums: List<Album> = emptyList(),
    val currentPhotoAlbumIds: Set<Long> = emptySet(),
    val currentPhotoAlbumNames: List<String> = emptyList(),
    val latestAction: ActionHistory? = null,
    val swipeSensitivity: Float = 1.0f,
    val swipeAnimationEnabled: Boolean = true,
    val showCompletionPrompt: Boolean = true,
    val isCompletedSession: Boolean = false,
    val isFullscreen: Boolean = false,
    val showDetailSheet: Boolean = false,
    val showAlbumPicker: Boolean = false,
    val statusBannerMessage: String? = null
) {
    val currentPhoto: Photo?
        get() = photos.getOrNull(currentIndex)

    val remainingCount: Int
        get() = if (photos.isEmpty()) 0 else (photos.size - currentIndex - 1).coerceAtLeast(0)
}
