package com.photoflow.organizer.presentation.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.usecase.ManageAlbumsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FavoritesUiState(
    val favorites: List<Photo> = emptyList(),
    val virtualAlbums: List<Album> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val selectionMode: Boolean = false,
    val previewPhoto: Photo? = null,
    val showAlbumPicker: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    photoRepository: PhotoRepository,
    albumRepository: AlbumRepository,
    private val manageAlbumsUseCase: ManageAlbumsUseCase
) : ViewModel() {

    private val localState = MutableStateFlow(FavoritesUiState())

    val uiState: StateFlow<FavoritesUiState> = combine(
        photoRepository.observeFavorites(),
        albumRepository.observeVirtualAlbums(),
        localState
    ) { favorites, albums, local ->
        val validIds = favorites.map { it.id }.toSet()
        val filteredSelection = local.selectedIds.intersect(validIds)
        val refreshedPreview = local.previewPhoto?.let { p -> favorites.find { it.id == p.id } }
        local.copy(
            favorites = favorites,
            virtualAlbums = albums,
            selectedIds = filteredSelection,
            selectionMode = local.selectionMode && filteredSelection.isNotEmpty(),
            previewPhoto = refreshedPreview
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FavoritesUiState()
    )

    fun onPhotoClick(photo: Photo) {
        if (uiState.value.selectionMode) {
            toggleSelection(photo.id)
        } else {
            localState.update { it.copy(previewPhoto = photo) }
        }
    }

    fun onPhotoLongClick(photo: Photo) {
        localState.update { state ->
            state.copy(selectionMode = true, selectedIds = state.selectedIds + photo.id)
        }
    }

    fun toggleSelection(photoId: Long) {
        localState.update { state ->
            val updated = if (photoId in state.selectedIds) {
                state.selectedIds - photoId
            } else {
                state.selectedIds + photoId
            }
            state.copy(selectedIds = updated, selectionMode = updated.isNotEmpty())
        }
    }

    fun selectAll() {
        val allIds = uiState.value.favorites.map { it.id }.toSet()
        if (allIds.isEmpty()) return
        localState.update { it.copy(selectionMode = true, selectedIds = allIds) }
    }

    fun clearSelection() {
        localState.update { it.copy(selectionMode = false, selectedIds = emptySet()) }
    }

    fun unfavoriteSingle(photoId: Long) {
        viewModelScope.launch {
            manageAlbumsUseCase.setFavoriteBatch(listOf(photoId), favorite = false)
            localState.update { it.copy(previewPhoto = null, message = "已取消收藏") }
        }
    }

    fun unfavoriteSelected() {
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.setFavoriteBatch(ids, favorite = false)
            localState.update {
                it.copy(
                    selectionMode = false,
                    selectedIds = emptySet(),
                    message = "已取消收藏 ${ids.size} 張照片"
                )
            }
        }
    }

    fun addSelectedToAlbum(albumId: Long) {
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.addPhotosToAlbum(albumId, ids)
            localState.update {
                it.copy(
                    selectionMode = false,
                    selectedIds = emptySet(),
                    showAlbumPicker = false,
                    message = "已將 ${ids.size} 張收藏照片加入相簿"
                )
            }
        }
    }

    fun createAlbumAndAddSelected(name: String) {
        val ids = uiState.value.selectedIds.toList()
        viewModelScope.launch {
            val newId = manageAlbumsUseCase.createAlbum(name)
            if (ids.isNotEmpty()) {
                manageAlbumsUseCase.addPhotosToAlbum(newId, ids)
            }
            localState.update {
                it.copy(
                    selectionMode = false,
                    selectedIds = emptySet(),
                    showAlbumPicker = false,
                    message = "已建立「$name」並加入照片"
                )
            }
        }
    }

    fun setShowAlbumPicker(show: Boolean) {
        localState.update { it.copy(showAlbumPicker = show) }
    }

    fun dismissPreview() {
        localState.update { it.copy(previewPhoto = null) }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
