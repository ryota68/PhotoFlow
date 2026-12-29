package com.photoflow.organizer.presentation.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.AlbumSourceType
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.AlbumExportMode
import com.photoflow.organizer.domain.repository.AlbumExportStepResult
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

data class AlbumDetailUiState(
    val albumId: Long = 0L,
    val albumName: String = "",
    val sourceType: AlbumSourceType = AlbumSourceType.VIRTUAL,
    val photos: List<Photo> = emptyList(),
    val allAvailablePhotos: List<Photo> = emptyList(),
    val virtualAlbums: List<Album> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val selectionMode: Boolean = false,
    val previewPhoto: Photo? = null,
    val showAlbumPicker: Boolean = false,
    val showAddPhotosSheet: Boolean = false,
    val addCandidateSelectedIds: Set<Long> = emptySet(),
    val showExportDialog: Boolean = false,
    val isExporting: Boolean = false,
    val pendingMoveDeleteRequest: PendingMoveOriginalDeleteRequest? = null,
    val message: String? = null
)

@HiltViewModel
class AlbumDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    photoRepository: PhotoRepository,
    albumRepository: AlbumRepository,
    private val manageAlbumsUseCase: ManageAlbumsUseCase
) : ViewModel() {

    private val albumId: Long = savedStateHandle.get<Long>("albumId") ?: 0L
    private val albumName: String = savedStateHandle.get<String>("albumName") ?: "相簿"
    private val sourceType: AlbumSourceType = savedStateHandle.get<String>("sourceType")
        ?.let { runCatching { AlbumSourceType.valueOf(it) }.getOrNull() }
        ?: AlbumSourceType.VIRTUAL

    private val localState = MutableStateFlow(
        AlbumDetailUiState(
            albumId = albumId,
            albumName = albumName,
            sourceType = sourceType
        )
    )

    private val albumPhotosFlow = when (sourceType) {
        AlbumSourceType.VIRTUAL -> albumRepository.observePhotosInVirtualAlbum(albumId)
        AlbumSourceType.DEVICE_BUCKET -> photoRepository.observePhotosByBucket(albumId)
    }

    val uiState: StateFlow<AlbumDetailUiState> = combine(
        albumPhotosFlow,
        photoRepository.observeOrganizeQueue(),
        albumRepository.observeVirtualAlbums(),
        localState
    ) { albumPhotos, allActivePhotos, virtualAlbums, local ->
        val validIds = albumPhotos.map { it.id }.toSet()
        val filteredSelection = local.selectedIds.intersect(validIds)
        val candidates = allActivePhotos.filterNot { it.id in validIds }
        local.copy(
            photos = albumPhotos,
            allAvailablePhotos = candidates,
            virtualAlbums = virtualAlbums,
            selectedIds = filteredSelection,
            selectionMode = local.selectionMode && filteredSelection.isNotEmpty(),
            previewPhoto = local.previewPhoto?.let { p -> albumPhotos.find { it.id == p.id } }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = localState.value
    )

    fun onPhotoClick(photo: Photo) {
        if (uiState.value.selectionMode) {
            toggleSelection(photo.id)
        } else {
            localState.update { it.copy(previewPhoto = photo) }
        }
    }

    fun onPhotoLongClick(photo: Photo) {
        localState.update { it.copy(selectionMode = true, selectedIds = it.selectedIds + photo.id) }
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

    fun clearSelection() {
        localState.update { it.copy(selectionMode = false, selectedIds = emptySet()) }
    }

    fun removeSelectedFromVirtualAlbum() {
        if (sourceType != AlbumSourceType.VIRTUAL) return
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.removePhotosFromAlbum(albumId, ids)
            localState.update {
                it.copy(
                    selectionMode = false,
                    selectedIds = emptySet(),
                    message = "已從「$albumName」移出 ${ids.size} 張照片"
                )
            }
        }
    }

    fun addSelectedToOtherAlbum(targetAlbumId: Long) {
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.addPhotosToAlbum(targetAlbumId, ids)
            localState.update {
                it.copy(
                    selectionMode = false,
                    selectedIds = emptySet(),
                    showAlbumPicker = false,
                    message = "已將 ${ids.size} 張照片加入相簿"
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

    fun favoriteSelected() {
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.setFavoriteBatch(ids, true)
            localState.update {
                it.copy(selectionMode = false, selectedIds = emptySet(), message = "已加入收藏")
            }
        }
    }

    fun trashSelected() {
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.moveToTrashBatch(ids)
            localState.update {
                it.copy(selectionMode = false, selectedIds = emptySet(), message = "已移至暫存垃圾桶")
            }
        }
    }

    fun toggleAddCandidate(photoId: Long) {
        localState.update { state ->
            val updated = if (photoId in state.addCandidateSelectedIds) {
                state.addCandidateSelectedIds - photoId
            } else {
                state.addCandidateSelectedIds + photoId
            }
            state.copy(addCandidateSelectedIds = updated)
        }
    }

    fun confirmAddPhotosToCurrentAlbum() {
        val ids = uiState.value.addCandidateSelectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageAlbumsUseCase.addPhotosToAlbum(albumId, ids)
            localState.update {
                it.copy(
                    showAddPhotosSheet = false,
                    addCandidateSelectedIds = emptySet(),
                    message = "已加入 ${ids.size} 張照片至「$albumName」"
                )
            }
        }
    }

    fun setShowExportDialog(show: Boolean) {
        if (show && uiState.value.photos.isEmpty()) {
            localState.update { it.copy(message = "「$albumName」目前沒有照片可匯出") }
            return
        }
        localState.update { it.copy(showExportDialog = show) }
    }

    fun exportToDeviceFolder(mode: AlbumExportMode) {
        if (sourceType != AlbumSourceType.VIRTUAL) return
        localState.update { it.copy(showExportDialog = false, isExporting = true) }
        viewModelScope.launch {
            val result = manageAlbumsUseCase.exportAlbumToDevice(
                albumId = albumId,
                albumName = albumName,
                mode = mode
            )
            handleExportStepResult(result, mode)
        }
    }

    fun onOsDeleteOriginalResult(resultOk: Boolean) {
        val pending = localState.value.pendingMoveDeleteRequest ?: return
        localState.update { it.copy(pendingMoveDeleteRequest = null, isExporting = true) }
        viewModelScope.launch {
            val result = manageAlbumsUseCase.finalizeMoveToDevice(
                pendingOriginalPhotos = pending.pendingOriginalPhotos,
                totalCopiedCount = pending.totalCopiedCount,
                failedCopyCount = pending.failedCopyCount,
                targetFolderDisplay = pending.targetFolderDisplay,
                isBatchApi30Plus = pending.isBatchApi30Plus,
                resultOk = resultOk
            )
            handleExportStepResult(result, AlbumExportMode.MOVE)
        }
    }

    private fun handleExportStepResult(
        result: AlbumExportStepResult,
        mode: AlbumExportMode
    ) {
        when (result) {
            is AlbumExportStepResult.LaunchDeleteOriginalIntentSender -> {
                localState.update {
                    it.copy(
                        isExporting = false,
                        pendingMoveDeleteRequest = PendingMoveOriginalDeleteRequest(
                            intentSender = result.intentSender,
                            pendingOriginalPhotos = result.pendingOriginalPhotos,
                            totalCopiedCount = result.totalCopiedCount,
                            failedCopyCount = result.failedCopyCount,
                            targetFolderDisplay = result.targetFolderDisplay,
                            isBatchApi30Plus = result.isBatchApi30Plus
                        )
                    )
                }
            }
            is AlbumExportStepResult.Completed -> {
                localState.update {
                    it.copy(
                        isExporting = false,
                        message = formatExportResultMessage(result, mode)
                    )
                }
            }
        }
    }

    fun setShowAlbumPicker(show: Boolean) {
        localState.update { it.copy(showAlbumPicker = show) }
    }

    fun setShowAddPhotosSheet(show: Boolean) {
        localState.update {
            it.copy(showAddPhotosSheet = show, addCandidateSelectedIds = emptySet())
        }
    }

    fun dismissPreview() {
        localState.update { it.copy(previewPhoto = null) }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
