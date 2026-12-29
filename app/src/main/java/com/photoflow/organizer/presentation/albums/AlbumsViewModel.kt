package com.photoflow.organizer.presentation.albums

import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.model.Album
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

data class PendingMoveOriginalDeleteRequest(
    val intentSender: IntentSender,
    val pendingOriginalPhotos: List<Photo>,
    val totalCopiedCount: Int,
    val failedCopyCount: Int,
    val targetFolderDisplay: String,
    val isBatchApi30Plus: Boolean
)

data class AlbumsUiState(
    val virtualAlbums: List<Album> = emptyList(),
    val deviceAlbums: List<Album> = emptyList(),
    val showCreateDialog: Boolean = false,
    val renameTarget: Album? = null,
    val deleteTarget: Album? = null,
    val exportTarget: Album? = null,
    val isExporting: Boolean = false,
    val pendingMoveDeleteRequest: PendingMoveOriginalDeleteRequest? = null,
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

    fun openExportDialog(album: Album) {
        if (album.photoCount <= 0) {
            localState.update { it.copy(message = "「${album.name}」目前沒有照片可匯出") }
            return
        }
        localState.update { it.copy(exportTarget = album) }
    }

    fun dismissExportDialog() {
        localState.update { it.copy(exportTarget = null) }
    }

    fun exportAlbumToDevice(mode: AlbumExportMode) {
        val target = localState.value.exportTarget ?: return
        localState.update { it.copy(exportTarget = null, isExporting = true) }
        viewModelScope.launch {
            val result = manageAlbumsUseCase.exportAlbumToDevice(
                albumId = target.id,
                albumName = target.name,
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
                val msg = formatExportResultMessage(result, mode)
                localState.update { it.copy(isExporting = false, message = msg) }
            }
        }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}

internal fun formatExportResultMessage(
    result: AlbumExportStepResult.Completed,
    mode: AlbumExportMode
): String {
    return when {
        result.copiedCount == 0 ->
            "未能寫入照片至 ${result.targetFolderDisplay}"
        mode == AlbumExportMode.COPY ->
            "已複製 ${result.copiedCount} 張照片至 ${result.targetFolderDisplay}"
        result.movedDeletedOriginalsCount == result.copiedCount ->
            "已搬移 ${result.movedDeletedOriginalsCount} 張照片至 ${result.targetFolderDisplay}"
        result.movedDeletedOriginalsCount > 0 ->
            "已複製 ${result.copiedCount} 張至 ${result.targetFolderDisplay}，已移除 ${result.movedDeletedOriginalsCount} 張原檔"
        else ->
            "已複製 ${result.copiedCount} 張至 ${result.targetFolderDisplay}，未移除原檔（原圖保留）"
    }
}
