package com.photoflow.organizer.domain.usecase

import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.UndoResult
import javax.inject.Inject

class UndoLastActionUseCase @Inject constructor(
    private val organizeRepository: OrganizeRepository
) {
    suspend operator fun invoke(): UndoResult? {
        return organizeRepository.undoLastAction()
    }
}
