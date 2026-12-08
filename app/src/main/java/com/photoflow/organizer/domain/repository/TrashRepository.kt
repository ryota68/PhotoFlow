package com.photoflow.organizer.domain.repository

import android.content.IntentSender
import com.photoflow.organizer.domain.model.Photo
import kotlinx.coroutines.flow.Flow

sealed interface PermanentDeleteStepResult {
    data class LaunchIntentSender(
        val intentSender: IntentSender,
        val pendingPhotos: List<Photo>,
        val isBatchApi30Plus: Boolean
    ) : PermanentDeleteStepResult

    data class Completed(
        val deletedCount: Int,
        val skippedOrDeniedCount: Int
    ) : PermanentDeleteStepResult
}

interface TrashRepository {
    fun observeTrashedPhotos(): Flow<List<Photo>>
    suspend fun restorePhotos(photoIds: List<Long>)
    suspend fun restoreAll()
    suspend fun beginPermanentDelete(photos: List<Photo>): PermanentDeleteStepResult
    suspend fun finalizeAfterIntentSender(
        pendingPhotos: List<Photo>,
        isBatchApi30Plus: Boolean,
        resultOk: Boolean
    ): PermanentDeleteStepResult
}
