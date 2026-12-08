package com.photoflow.organizer.data.repository

import android.net.Uri
import android.os.Build
import androidx.annotation.VisibleForTesting
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.media.LegacyDeleteOutcome
import com.photoflow.organizer.data.media.MediaStoreDataSource
import com.photoflow.organizer.di.IoDispatcher
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.PermanentDeleteStepResult
import com.photoflow.organizer.domain.repository.TrashRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrashRepositoryImpl private constructor(
    private val photoDao: PhotoDao,
    private val mediaStoreDataSource: MediaStoreDataSource,
    private val ioDispatcher: CoroutineDispatcher,
    private val sdkIntProvider: () -> Int,
    private val uriParser: (String) -> Uri
) : TrashRepository {

    @Inject
    constructor(
        photoDao: PhotoDao,
        mediaStoreDataSource: MediaStoreDataSource,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this(
        photoDao = photoDao,
        mediaStoreDataSource = mediaStoreDataSource,
        ioDispatcher = ioDispatcher,
        sdkIntProvider = { Build.VERSION.SDK_INT },
        uriParser = { Uri.parse(it) }
    )

    @VisibleForTesting
    internal constructor(
        photoDao: PhotoDao,
        mediaStoreDataSource: MediaStoreDataSource,
        ioDispatcher: CoroutineDispatcher,
        sdkInt: Int,
        uriParser: (String) -> Uri
    ) : this(
        photoDao = photoDao,
        mediaStoreDataSource = mediaStoreDataSource,
        ioDispatcher = ioDispatcher,
        sdkIntProvider = { sdkInt },
        uriParser = uriParser
    )

    override fun observeTrashedPhotos(): Flow<List<Photo>> {
        return photoDao.observeTrashed().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun restorePhotos(photoIds: List<Long>) = withContext(ioDispatcher) {
        if (photoIds.isEmpty()) return@withContext
        photoIds.chunked(900).forEach { chunk ->
            photoDao.restoreFromTrashBatch(chunk)
        }
    }

    override suspend fun restoreAll() = withContext(ioDispatcher) {
        photoDao.restoreAllTrashed()
    }

    override suspend fun beginPermanentDelete(photos: List<Photo>): PermanentDeleteStepResult =
        withContext(ioDispatcher) {
            if (photos.isEmpty()) {
                return@withContext PermanentDeleteStepResult.Completed(0, 0)
            }

            if (sdkIntProvider() >= Build.VERSION_CODES.R) {
                val uris = photos.map { uriParser(it.uri) }
                val intentSender = mediaStoreDataSource.createBatchDeleteIntentSender(uris)
                if (intentSender != null) {
                    return@withContext PermanentDeleteStepResult.LaunchIntentSender(
                        intentSender = intentSender,
                        pendingPhotos = photos,
                        isBatchApi30Plus = true
                    )
                }
                return@withContext PermanentDeleteStepResult.Completed(0, photos.size)
            }

            processLegacyQueue(photos, initialDeletedCount = 0)
        }

    override suspend fun finalizeAfterIntentSender(
        pendingPhotos: List<Photo>,
        isBatchApi30Plus: Boolean,
        resultOk: Boolean
    ): PermanentDeleteStepResult = withContext(ioDispatcher) {
        if (pendingPhotos.isEmpty()) {
            return@withContext PermanentDeleteStepResult.Completed(0, 0)
        }

        if (isBatchApi30Plus) {
            if (!resultOk) {
                return@withContext PermanentDeleteStepResult.Completed(
                    deletedCount = 0,
                    skippedOrDeniedCount = pendingPhotos.size
                )
            }
            val uris = pendingPhotos.map { uriParser(it.uri) }
            val deletedUris = mediaStoreDataSource.filterNonExistentUris(uris).toSet()

            val deletedIds = pendingPhotos
                .filter { uriParser(it.uri) in deletedUris }
                .map { it.id }

            deletedIds.chunked(900).forEach { chunk ->
                photoDao.deleteByIds(chunk)
            }

            return@withContext PermanentDeleteStepResult.Completed(
                deletedCount = deletedIds.size,
                skippedOrDeniedCount = pendingPhotos.size - deletedIds.size
            )
        }

        val current = pendingPhotos.first()
        val remaining = pendingPhotos.drop(1)
        var deletedHere = 0
        var skippedHere = 0

        if (resultOk) {
            when (mediaStoreDataSource.deletePhotoLegacyOrRecoverable(uriParser(current.uri))) {
                LegacyDeleteOutcome.Deleted -> {
                    photoDao.deleteByIds(listOf(current.id))
                    deletedHere = 1
                }
                is LegacyDeleteOutcome.RecoverablePermissionRequired,
                LegacyDeleteOutcome.Failed -> {
                    skippedHere = 1
                }
            }
        } else {
            skippedHere = 1
        }

        if (remaining.isEmpty()) {
            PermanentDeleteStepResult.Completed(deletedHere, skippedHere)
        } else {
            when (val nextStep = processLegacyQueue(remaining, initialDeletedCount = deletedHere)) {
                is PermanentDeleteStepResult.Completed -> PermanentDeleteStepResult.Completed(
                    deletedCount = nextStep.deletedCount,
                    skippedOrDeniedCount = nextStep.skippedOrDeniedCount + skippedHere
                )
                is PermanentDeleteStepResult.LaunchIntentSender -> nextStep
            }
        }
    }

    private suspend fun processLegacyQueue(
        queue: List<Photo>,
        initialDeletedCount: Int
    ): PermanentDeleteStepResult {
        var deletedCount = initialDeletedCount
        var failedCount = 0

        for (index in queue.indices) {
            val photo = queue[index]
            when (val outcome = mediaStoreDataSource.deletePhotoLegacyOrRecoverable(uriParser(photo.uri))) {
                LegacyDeleteOutcome.Deleted -> {
                    photoDao.deleteByIds(listOf(photo.id))
                    deletedCount++
                }
                is LegacyDeleteOutcome.RecoverablePermissionRequired -> {
                    return PermanentDeleteStepResult.LaunchIntentSender(
                        intentSender = outcome.intentSender,
                        pendingPhotos = queue.subList(index, queue.size).toList(),
                        isBatchApi30Plus = false
                    )
                }
                LegacyDeleteOutcome.Failed -> {
                    failedCount++
                }
            }
        }

        return PermanentDeleteStepResult.Completed(deletedCount, failedCount)
    }
}
