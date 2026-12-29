package com.photoflow.organizer.data.repository

import android.content.IntentSender
import android.net.Uri
import android.os.Build
import androidx.room.withTransaction
import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.database.PhotoFlowDatabase
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.data.media.MediaStoreDataSource
import com.photoflow.organizer.domain.repository.AlbumExportMode
import com.photoflow.organizer.domain.repository.AlbumExportStepResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExportAlbumToDeviceTest {

    private val database: PhotoFlowDatabase = mockk(relaxed = true)
    private val albumDao: AlbumDao = mockk(relaxed = true)
    private val photoDao: PhotoDao = mockk(relaxed = true)
    private val mediaStoreDataSource: MediaStoreDataSource = mockk(relaxed = true)

    @Before
    fun setup() {
        mockkStatic("androidx.room.RoomDatabaseKt")
        val lambdaSlot = slot<suspend () -> Any?>()
        coEvery { database.withTransaction(capture(lambdaSlot)) } coAnswers {
            lambdaSlot.captured.invoke()
        }
        every { mediaStoreDataSource.sanitizeFolderName(any()) } answers {
            firstArg<String>().trim()
        }
    }

    @After
    fun teardown() {
        unmockkStatic("androidx.room.RoomDatabaseKt")
    }

    @Test
    fun copyMode_copiesToPicturesPhotoFlow_withoutDeletingOriginals() = runTest {
        val oldUri: Uri = mockk()
        val newUri: Uri = mockk()
        val oldEntity = sampleEntity(id = 1L, uri = "old_1")
        val newEntity = sampleEntity(id = 101L, uri = "new_101")
        val uriMap = mapOf("old_1" to oldUri, "new_101" to newUri)

        coEvery { albumDao.getPhotosInAlbumOnce(5L) } returns listOf(oldEntity)
        coEvery {
            mediaStoreDataSource.copyPhotoToDeviceFolder(
                sourceUri = oldUri,
                fileName = oldEntity.fileName,
                mimeType = oldEntity.mimeType,
                dateTaken = oldEntity.dateTaken,
                folderName = "旅遊"
            )
        } returns newEntity

        val repo = AlbumRepositoryImpl(
            database = database,
            albumDao = albumDao,
            photoDao = photoDao,
            mediaStoreDataSource = mediaStoreDataSource,
            ioDispatcher = UnconfinedTestDispatcher(),
            sdkInt = Build.VERSION_CODES.R,
            uriParser = { uriMap.getValue(it) }
        )

        val result = repo.exportVirtualAlbumToDevice(5L, "旅遊", AlbumExportMode.COPY)

        assertEquals(
            AlbumExportStepResult.Completed(
                copiedCount = 1,
                movedDeletedOriginalsCount = 0,
                failedOrKeptCount = 0,
                targetFolderDisplay = "Pictures/PhotoFlow/旅遊"
            ),
            result
        )
        coVerify(exactly = 1) { photoDao.insertIgnore(match { it.size == 1 && it.first().id == 101L }) }
        coVerify(exactly = 0) { photoDao.deleteByIds(any()) }
    }

    @Test
    fun moveMode_api30Plus_copiesFirst_andOnlyDeletesConfirmedOriginals() = runTest {
        val oldUri: Uri = mockk()
        val newUri: Uri = mockk()
        val intentSender: IntentSender = mockk()
        val oldEntity = sampleEntity(id = 10L, uri = "old_10").copy(isFavorite = true)
        val newEntity = sampleEntity(id = 210L, uri = "new_210")
        val uriMap = mapOf("old_10" to oldUri, "new_210" to newUri)

        coEvery { albumDao.getPhotosInAlbumOnce(8L) } returns listOf(oldEntity)
        coEvery { albumDao.getAlbumIdsForPhoto(10L) } returns listOf(8L)
        coEvery {
            mediaStoreDataSource.copyPhotoToDeviceFolder(
                sourceUri = oldUri,
                fileName = oldEntity.fileName,
                mimeType = oldEntity.mimeType,
                dateTaken = oldEntity.dateTaken,
                folderName = "工作"
            )
        } returns newEntity
        every { mediaStoreDataSource.createBatchDeleteIntentSender(listOf(oldUri)) } returns intentSender

        val repo = AlbumRepositoryImpl(
            database = database,
            albumDao = albumDao,
            photoDao = photoDao,
            mediaStoreDataSource = mediaStoreDataSource,
            ioDispatcher = UnconfinedTestDispatcher(),
            sdkInt = Build.VERSION_CODES.R,
            uriParser = { uriMap.getValue(it) }
        )

        val step1 = repo.exportVirtualAlbumToDevice(8L, "工作", AlbumExportMode.MOVE)
        assertTrue(step1 is AlbumExportStepResult.LaunchDeleteOriginalIntentSender)
        val launch = step1 as AlbumExportStepResult.LaunchDeleteOriginalIntentSender

        // Cancelled -> keeps old entity in Room
        val cancelled = repo.finalizeMoveToDeviceAfterIntentSender(
            pendingOriginalPhotos = launch.pendingOriginalPhotos,
            totalCopiedCount = launch.totalCopiedCount,
            failedCopyCount = launch.failedCopyCount,
            targetFolderDisplay = launch.targetFolderDisplay,
            isBatchApi30Plus = true,
            resultOk = false
        )
        assertEquals(
            AlbumExportStepResult.Completed(1, 0, 1, "Pictures/PhotoFlow/工作"),
            cancelled
        )
        coVerify(exactly = 0) { photoDao.deleteByIds(any()) }

        // Confirmed -> removes old entity from Room
        coEvery { mediaStoreDataSource.filterNonExistentUris(listOf(oldUri)) } returns listOf(oldUri)
        val confirmed = repo.finalizeMoveToDeviceAfterIntentSender(
            pendingOriginalPhotos = launch.pendingOriginalPhotos,
            totalCopiedCount = launch.totalCopiedCount,
            failedCopyCount = launch.failedCopyCount,
            targetFolderDisplay = launch.targetFolderDisplay,
            isBatchApi30Plus = true,
            resultOk = true
        )
        assertEquals(
            AlbumExportStepResult.Completed(1, 1, 0, "Pictures/PhotoFlow/工作"),
            confirmed
        )
        coVerify(exactly = 1) { photoDao.deleteByIds(listOf(10L)) }
    }

    private fun sampleEntity(id: Long, uri: String) = PhotoEntity(
        id = id,
        uri = uri,
        fileName = "IMG_$id.jpg",
        dateTaken = 1700000000000L,
        dateModified = 1700000000000L,
        fileSize = 2048L,
        width = 1920,
        height = 1080,
        mimeType = "image/jpeg",
        bucketId = 1L,
        bucketName = "Camera",
        createdAt = 1700000000000L
    )
}
