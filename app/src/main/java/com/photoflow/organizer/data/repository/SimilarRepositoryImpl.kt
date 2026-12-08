package com.photoflow.organizer.data.repository

import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.dao.SimilarGroupDao
import com.photoflow.organizer.data.entity.SimilarGroupEntity
import com.photoflow.organizer.data.media.ThumbnailDecoder
import com.photoflow.organizer.di.DefaultDispatcher
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.model.SimilarGroup
import com.photoflow.organizer.domain.model.SimilarMatchType
import com.photoflow.organizer.domain.model.SimilarMember
import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.SimilarRepository
import com.photoflow.organizer.domain.repository.SimilarityScanProgress
import com.photoflow.organizer.domain.similarity.ImageSimilarityAnalyzer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.coroutineContext

@Singleton
class SimilarRepositoryImpl @Inject constructor(
    private val photoDao: PhotoDao,
    private val similarGroupDao: SimilarGroupDao,
    private val thumbnailDecoder: ThumbnailDecoder,
    private val organizeRepository: OrganizeRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher
) : SimilarRepository {

    private val analyzer = ImageSimilarityAnalyzer()

    override fun observeSimilarGroups(): Flow<List<SimilarGroup>> {
        return similarGroupDao.observeGroupsWithMembers().map { groups ->
            groups.mapNotNull { groupWithMembers ->
                val activeMembers = groupWithMembers.members
                    .filter { !it.photo.isTrashed }
                    .map { memberWithPhoto ->
                        SimilarMember(
                            photo = memberWithPhoto.photo.toDomain(),
                            similarityScore = memberWithPhoto.member.similarityScore
                        )
                    }
                if (activeMembers.size < 2) {
                    null
                } else {
                    SimilarGroup(
                        id = groupWithMembers.group.id,
                        matchType = runCatching {
                            SimilarMatchType.valueOf(groupWithMembers.group.matchType)
                        }.getOrDefault(SimilarMatchType.PERCEPTUAL_PHASH),
                        members = activeMembers,
                        createdAt = groupWithMembers.group.createdAt
                    )
                }
            }
        }
    }

    override suspend fun scanAndGroupSimilarPhotos(
        onProgress: (SimilarityScanProgress) -> Unit
    ): Int = withContext(ioDispatcher) {
        val activeEntities = photoDao.getActivePhotos()
        val total = activeEntities.size
        if (total < 2) {
            similarGroupDao.clearAllGroups()
            onProgress(SimilarityScanProgress(total, total))
            return@withContext 0
        }

        val updatedPhotos = activeEntities.mapIndexed { index, entity ->
            coroutineContext.ensureActive()
            val needsHash = entity.fileHash == null || entity.dHash == null || entity.pHash == null
            val resolvedEntity = if (needsHash) {
                val fp = thumbnailDecoder.computeFingerprints(entity.uri)
                photoDao.updateHashes(entity.id, fp.fileHash, fp.dHash, fp.pHash)
                entity.copy(
                    fileHash = fp.fileHash,
                    dHash = fp.dHash,
                    pHash = fp.pHash
                )
            } else {
                entity
            }
            onProgress(SimilarityScanProgress(index + 1, total))
            resolvedEntity.toDomain()
        }

        val clusteredGroups = withContext(defaultDispatcher) {
            analyzer.groupSimilarPhotos(updatedPhotos)
        }

        val now = System.currentTimeMillis()
        val entitiesToPersist = clusteredGroups.map { group ->
            SimilarGroupEntity(
                matchType = group.matchType.name,
                createdAt = now
            ) to group.members.map { (photo, score) -> photo.id to score }
        }

        similarGroupDao.replaceAllGroups(entitiesToPersist)
        clusteredGroups.size
    }

    override suspend fun moveUnwantedPhotosToTrash(photoIds: List<Long>) {
        if (photoIds.isEmpty()) return
        organizeRepository.moveToTrashBatch(photoIds)
    }
}
