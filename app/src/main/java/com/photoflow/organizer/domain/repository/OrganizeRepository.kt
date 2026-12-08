package com.photoflow.organizer.domain.repository

import com.photoflow.organizer.domain.model.ActionHistory
import com.photoflow.organizer.domain.model.ActionType
import kotlinx.coroutines.flow.Flow

data class UndoResult(
    val photoId: Long?,
    val photoUri: String,
    val undoneActionType: ActionType
)

interface OrganizeRepository {
    fun observeLatestAction(): Flow<ActionHistory?>
    suspend fun setFavorite(photoId: Long, favorite: Boolean)
    suspend fun setFavoriteBatch(photoIds: List<Long>, favorite: Boolean)
    suspend fun moveToTrash(photoId: Long)
    suspend fun moveToTrashBatch(photoIds: List<Long>)
    suspend fun markReviewedOnSwipeNext(photoId: Long)
    suspend fun togglePhotoAlbum(photoId: Long, albumId: Long): Boolean
    suspend fun undoLastAction(): UndoResult?
}
