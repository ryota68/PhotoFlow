package com.photoflow.organizer.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.PermanentDeleteStepResult
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.domain.repository.TrashRepository
import com.photoflow.organizer.domain.usecase.ManageTrashUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrashViewModel @Inject constructor(
    trashRepository: TrashRepository,
    settingsRepository: SettingsRepository,
    private val manageTrashUseCase: ManageTrashUseCase
) : ViewModel() {

    private val localState = MutableStateFlow(TrashUiState())

    val uiState: StateFlow<TrashUiState> = combine(
        trashRepository.observeTrashedPhotos(),
        settingsRepository.userSettings,
        localState
    ) { trashed, settings, local ->
        val validIds = trashed.map { it.id }.toSet()
        val filteredSelection = local.selectedIds.intersect(validIds)
        local.copy(
            trashedPhotos = trashed,
            selectedIds = filteredSelection,
            trashWarningThreshold = settings.trashWarningThreshold,
            requireDoubleConfirmDelete = settings.requireDoubleConfirmDelete,
            previewPhoto = local.previewPhoto?.let { p -> trashed.find { it.id == p.id } }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TrashUiState()
    )

    fun toggleSelection(photoId: Long) {
        localState.update { state ->
            val updated = if (photoId in state.selectedIds) {
                state.selectedIds - photoId
            } else {
                state.selectedIds + photoId
            }
            state.copy(selectedIds = updated)
        }
    }

    fun selectAll() {
        val allIds = uiState.value.trashedPhotos.map { it.id }.toSet()
        localState.update { it.copy(selectedIds = allIds) }
    }

    fun clearSelection() {
        localState.update { it.copy(selectedIds = emptySet()) }
    }

    fun restoreSingle(photoId: Long) {
        viewModelScope.launch {
            manageTrashUseCase.restorePhotos(listOf(photoId))
            localState.update { it.copy(message = "已復原照片") }
        }
    }

    fun restoreSelected() {
        val ids = uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            manageTrashUseCase.restorePhotos(ids)
            localState.update {
                it.copy(
                    selectedIds = emptySet(),
                    message = "已復原 ${ids.size} 張照片"
                )
            }
        }
    }

    fun restoreAll() {
        if (uiState.value.trashedPhotos.isEmpty()) return
        viewModelScope.launch {
            manageTrashUseCase.restoreAll()
            localState.update {
                it.copy(selectedIds = emptySet(), message = "已全部復原垃圾桶內的照片")
            }
        }
    }

    fun requestDeleteSingle(photo: Photo) {
        localState.update {
            it.copy(pendingConfirmation = PendingDeleteConfirmation(listOf(photo), isEmptyTrash = false))
        }
    }

    fun requestDeleteSelected() {
        val state = uiState.value
        val targets = state.trashedPhotos.filter { it.id in state.selectedIds }
        if (targets.isEmpty()) return
        localState.update {
            it.copy(pendingConfirmation = PendingDeleteConfirmation(targets, isEmptyTrash = false))
        }
    }

    fun requestEmptyTrash() {
        val targets = uiState.value.trashedPhotos
        if (targets.isEmpty()) return
        localState.update {
            it.copy(pendingConfirmation = PendingDeleteConfirmation(targets, isEmptyTrash = true))
        }
    }

    fun dismissConfirmation() {
        localState.update { it.copy(pendingConfirmation = null) }
    }

    fun confirmPermanentDelete() {
        val targets = uiState.value.pendingConfirmation?.photos ?: return
        localState.update { it.copy(pendingConfirmation = null, isDeleting = true) }
        viewModelScope.launch {
            handleDeleteStepResult(manageTrashUseCase.beginPermanentDelete(targets))
        }
    }

    fun onOsDeleteResult(resultOk: Boolean) {
        val pending = uiState.value.pendingOsDeleteRequest ?: return
        localState.update { it.copy(pendingOsDeleteRequest = null, isDeleting = true) }
        viewModelScope.launch {
            val stepResult = manageTrashUseCase.finalizePermanentDelete(
                pendingPhotos = pending.pendingPhotos,
                isBatchApi30Plus = pending.isBatchApi30Plus,
                resultOk = resultOk
            )
            handleDeleteStepResult(stepResult)
        }
    }

    private fun handleDeleteStepResult(stepResult: PermanentDeleteStepResult) {
        when (stepResult) {
            is PermanentDeleteStepResult.LaunchIntentSender -> {
                localState.update {
                    it.copy(
                        isDeleting = false,
                        pendingOsDeleteRequest = PendingOsDeleteRequest(
                            intentSender = stepResult.intentSender,
                            pendingPhotos = stepResult.pendingPhotos,
                            isBatchApi30Plus = stepResult.isBatchApi30Plus
                        )
                    )
                }
            }
            is PermanentDeleteStepResult.Completed -> {
                val msg = when {
                    stepResult.deletedCount > 0 && stepResult.skippedOrDeniedCount == 0 ->
                        "已永久刪除 ${stepResult.deletedCount} 張照片"
                    stepResult.deletedCount > 0 ->
                        "已刪除 ${stepResult.deletedCount} 張，另有 ${stepResult.skippedOrDeniedCount} 張未獲授權保留於垃圾桶"
                    else ->
                        "未完成系統刪除授權，照片仍保留於暫存垃圾桶"
                }
                localState.update {
                    it.copy(
                        isDeleting = false,
                        selectedIds = emptySet(),
                        message = msg
                    )
                }
            }
        }
    }

    fun setPreviewPhoto(photo: Photo?) {
        localState.update { it.copy(previewPhoto = photo) }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
