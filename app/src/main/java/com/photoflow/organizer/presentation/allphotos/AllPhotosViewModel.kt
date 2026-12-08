package com.photoflow.organizer.presentation.allphotos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.usecase.ManageAlbumsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AllPhotosUiState(
    val selectedIds: Set<Long> = emptySet(),
    val selectionMode: Boolean = false,
    val virtualAlbums: List<Album> = emptyList(),
    val showAlbumPicker: Boolean = false,
    val previewPhoto: Photo? = null,
    val detailPhoto: Photo? = null,
    val message: String? = null
)

@HiltViewModel
class AllPhotosViewModel @Inject constructor(
    photoRepository: PhotoRepository,
    albumRepository: AlbumRepository,
    private val manageAlbumsUseCase: ManageAlbumsUseCase
) : ViewModel() {

    val pagedPhotos: Flow<PagingData<Photo>> =
        photoRepository.observeAllActivePhotosPaged().cachedIn(viewModelScope)

    private val localState = MutableStateFlow(AllPhotosUiState())

    val uiState: StateFlow<AllPhotosUiState> = combine(
        localState,
        albumRepository.observeVirtualAlbums()
    ) { local, albums ->
        local.copy(virtualAlbums = albums)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AllPhotosUiState()
    )

    fun onPhotoClick(photo: Photo) {
        if (localState.value.selectionMode) {
            toggleSelection(photo.id)
        } else {
            localState.update { it.copy(previewPhoto = photo) }
        }
    }

    fun onPhotoLongClick(photo: Photo) {
        localState.update { state ->
            val updated = state.selectedIds + photo.id
            state.copy(selectionMode = true, selectedIds = updated)
        }
    }

    fun toggleSelection(photoId: Long) {
        localState.update { state ->
            val updated = if (photoId in state.selectedIds) {
                state.selectedIds - photoId
            } else {
                state.selectedIds + photoId
            }
            state.copy(
                selectedIds = updated,
                selectionMode = updated.isNotEmpty()
            )
        }
    }

    fun clearSelection() {
        localState.update { it.copy(selectedIds = emptySet(), selectionMode = false) }
    }

    fun favoriteSelected() {
        val ids = localState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.setFavoriteBatch(ids, favorite = true)
            localState.update {
                it.copy(
                    selectedIds = emptySet(),
                    selectionMode = false,
                    message = "已將 ${ids.size} 張照片加入收藏"
                )
            }
        }
    }

    fun trashSelected() {
        val ids = localState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.moveToTrashBatch(ids)
            localState.update {
                it.copy(
                    selectedIds = emptySet(),
                    selectionMode = false,
                    message = "已將 ${ids.size} 張照片移至暫存垃圾桶"
                )
            }
        }
    }

    fun addSelectedToAlbum(albumId: Long) {
        val ids = localState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.addPhotosToAlbum(albumId, ids)
            localState.update {
                it.copy(
                    selectedIds = emptySet(),
                    selectionMode = false,
                    showAlbumPicker = false,
                    message = "已將 ${ids.size} 張照片加入虛擬相簿"
                )
            }
        }
    }

    fun createAlbumAndAddSelected(name: String) {
        val ids = localState.value.selectedIds.toList()
        viewModelScope.launch {
            val newId = manageAlbumsUseCase.createAlbum(name)
            if (ids.isNotEmpty()) {
                manageAlbumsUseCase.addPhotosToAlbum(newId, ids)
            }
            localState.update {
                it.copy(
                    selectedIds = emptySet(),
                    selectionMode = false,
                    showAlbumPicker = false,
                    message = "已建立「$name」並加入 ${ids.size} 張照片"
                )
            }
        }
    }

    fun setShowAlbumPicker(show: Boolean) {
        localState.update { it.copy(showAlbumPicker = show) }
    }

    fun setPreviewPhoto(photo: Photo?) {
        localState.update { it.copy(previewPhoto = photo) }
    }

    fun setDetailPhoto(photo: Photo?) {
        localState.update { it.copy(detailPhoto = photo) }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
