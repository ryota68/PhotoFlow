package com.photoflow.organizer.presentation.similar

import com.photoflow.organizer.domain.model.SimilarGroup
import com.photoflow.organizer.domain.repository.SimilarityScanProgress

enum class CompareDisplayMode {
    SIDE_BY_SIDE,
    TOGGLE_SWITCH
}

data class SimilarUiState(
    val groups: List<SimilarGroup> = emptyList(),
    val isScanning: Boolean = false,
    val hasScannedAtLeastOnce: Boolean = false,
    val scanProgress: SimilarityScanProgress = SimilarityScanProgress(0, 0),
    val selectedGroupId: Long? = null,
    val compareMode: CompareDisplayMode = CompareDisplayMode.SIDE_BY_SIDE,
    val leftIndex: Int = 0,
    val rightIndex: Int = 1,
    val toggleShowingSecond: Boolean = false,
    val markedForTrashIds: Set<Long> = emptySet(),
    val message: String? = null
) {
    val activeGroup: SimilarGroup?
        get() = groups.find { it.id == selectedGroupId }
}
