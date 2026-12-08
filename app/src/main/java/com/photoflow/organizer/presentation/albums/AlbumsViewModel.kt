package com.photoflow.organizer.presentation.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.model.Album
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

data class AlbumsUiState(
    val virtualAlbums: List<Album> = emptyList(),
    val deviceAlbums: List<Album> = emptyList(),
    val showCreateDialog: Boolean = false,
    val renameTarget: Album? = null,
    val deleteTarget: Album? = null,
    val message: String? = null
)

@HiltViewModel
class AlbumsViewModel @Inject constructor(
    albumRepository: AlbumRepository,
    photoRepository: PhotoRepository,
    private val manageAlbumsUseCase: ManageAlbumsUseCase
) : ViewModel() {

    private val localState = MutableStateFlow(AlbumsUiState())

    val uiState: StateFlow<AlbumsUiState> = combine(
        albumRepository.observeVirtualAlbums(),
        photoRepository.observeDeviceBuckets(),
        localState
    ) { virtualAlbums, deviceAlbums, local ->
        local.copy(
            virtualAlbums = virtualAlbums,
            deviceAlbums = deviceAlbums
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AlbumsUiState()
    )

    fun openCreateDialog() {
        localState.update { it.copy(showCreateDialog = true) }
    }

    fun dismissCreateDialog() {
        localState.update { it.copy(showCreateDialog = false) }
    }

    fun createAlbum(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.createAlbum(trimmed)
            localState.update {
                it.copy(showCreateDialog = false, message = "已建立虛擬相簿「$trimmed」")
            }
        }
    }

    fun openRenameDialog(album: Album) {
        localState.update { it.copy(renameTarget = album) }
    }

    fun dismissRenameDialog() {
        localState.update { it.copy(renameTarget = null) }
    }

    fun renameAlbum(albumId: Long, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.renameAlbum(albumId, trimmed)
            localState.update {
                it.copy(renameTarget = null, message = "已將相簿重新命名為「$trimmed」")
            }
        }
    }

    fun openDeleteDialog(album: Album) {
        localState.update { it.copy(deleteTarget = album) }
    }

    fun dismissDeleteDialog() {
        localState.update { it.copy(deleteTarget = null) }
    }

    fun deleteAlbum(album: Album) {
        viewModelScope.launch {
            manageAlbumsUseCase.deleteAlbum(album.id)
            localState.update {
                it.copy(deleteTarget = null, message = "已刪除虛擬相簿「${album.name}」（原圖保留於手機）")
            }
        }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
