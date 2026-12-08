package com.photoflow.organizer.presentation.similar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.domain.repository.SimilarRepository
import com.photoflow.organizer.domain.repository.SimilarityScanProgress
import com.photoflow.organizer.domain.usecase.ScanSimilarPhotosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SimilarViewModel @Inject constructor(
    similarRepository: SimilarRepository,
    private val scanSimilarPhotosUseCase: ScanSimilarPhotosUseCase
) : ViewModel() {

    private val localState = MutableStateFlow(SimilarUiState())
    private var scanJob: Job? = null

    val uiState: StateFlow<SimilarUiState> = combine(
        similarRepository.observeSimilarGroups(),
        localState
    ) { groups, local ->
        val validGroupId = local.selectedGroupId?.takeIf { id -> groups.any { it.id == id } }
        val activeMembers = groups.find { it.id == validGroupId }?.members.orEmpty()
        val validMemberIds = activeMembers.map { it.photo.id }.toSet()
        val maxIdx = (activeMembers.size - 1).coerceAtLeast(0)

        local.copy(
            groups = groups,
            selectedGroupId = validGroupId,
            leftIndex = local.leftIndex.coerceIn(0, maxIdx),
            rightIndex = if (activeMembers.size > 1) {
                local.rightIndex.coerceIn(0, maxIdx)
            } else {
                0
            },
            markedForTrashIds = local.markedForTrashIds.intersect(validMemberIds)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SimilarUiState()
    )

    fun startScan() {
        if (localState.value.isScanning) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            localState.update {
                it.copy(
                    isScanning = true,
                    scanProgress = SimilarityScanProgress(0, 0),
                    message = null
                )
            }
            val groupCount = scanSimilarPhotosUseCase.scan { progress ->
                localState.update { it.copy(scanProgress = progress) }
            }
            localState.update {
                it.copy(
                    isScanning = false,
                    hasScannedAtLeastOnce = true,
                    message = if (groupCount > 0) {
                        "掃描完成，共發現 $groupCount 組相似照片"
                    } else {
                        "掃描完成，未發現重複或相似照片"
                    }
                )
            }
        }
    }

    fun cancelScan() {
        scanJob?.cancel()
        localState.update { it.copy(isScanning = false, message = "已取消掃描") }
    }

    fun openGroupForCompare(groupId: Long) {
        localState.update {
            it.copy(
                selectedGroupId = groupId,
                compareMode = CompareDisplayMode.SIDE_BY_SIDE,
                leftIndex = 0,
                rightIndex = 1,
                toggleShowingSecond = false,
                markedForTrashIds = emptySet()
            )
        }
    }

    fun closeCompare() {
        localState.update {
            it.copy(selectedGroupId = null, markedForTrashIds = emptySet())
        }
    }

    fun setCompareMode(mode: CompareDisplayMode) {
        localState.update { it.copy(compareMode = mode) }
    }

    fun selectLeftPhoto(index: Int) {
        localState.update { it.copy(leftIndex = index, toggleShowingSecond = false) }
    }

    fun selectRightPhoto(index: Int) {
        localState.update { it.copy(rightIndex = index, toggleShowingSecond = true) }
    }

    fun toggleBetweenPair() {
        localState.update { it.copy(toggleShowingSecond = !it.toggleShowingSecond) }
    }

    fun toggleMarkForTrash(photoId: Long) {
        localState.update { state ->
            val updated = if (photoId in state.markedForTrashIds) {
                state.markedForTrashIds - photoId
            } else {
                state.markedForTrashIds + photoId
            }
            state.copy(markedForTrashIds = updated)
        }
    }

    /**
     * Convenience helper that marks all photos except the chosen keeper in UI selection only;
     * never trashes or deletes automatically until the user taps the confirm action.
     */
    fun selectAllExceptKeeper(keeperPhotoId: Long) {
        val group = uiState.value.activeGroup ?: return
        val unwanted = group.members
            .map { it.photo.id }
            .filterNot { it == keeperPhotoId }
            .toSet()
        localState.update { it.copy(markedForTrashIds = unwanted) }
    }

    fun moveMarkedToStagingTrash() {
        val ids = uiState.value.markedForTrashIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            scanSimilarPhotosUseCase.moveUnwantedToTrash(ids)
            localState.update {
                it.copy(
                    markedForTrashIds = emptySet(),
                    message = "已將 ${ids.size} 張不需要的照片移至暫存垃圾桶"
                )
            }
        }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
