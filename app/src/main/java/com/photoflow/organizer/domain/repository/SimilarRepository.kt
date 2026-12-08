package com.photoflow.organizer.domain.repository

import com.photoflow.organizer.domain.model.SimilarGroup
import kotlinx.coroutines.flow.Flow

data class SimilarityScanProgress(
    val processed: Int,
    val total: Int
)

interface SimilarRepository {
    fun observeSimilarGroups(): Flow<List<SimilarGroup>>
    suspend fun scanAndGroupSimilarPhotos(
        onProgress: (SimilarityScanProgress) -> Unit
    ): Int
    suspend fun moveUnwantedPhotosToTrash(photoIds: List<Long>)
}
