package com.photoflow.organizer.data.repository

import com.photoflow.organizer.data.dao.AlbumDao
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.entity.PhotoEntity
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.data.media.MediaStoreDataSource
import com.photoflow.organizer.domain.repository.SyncResult
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PhotoRepositorySyncTest {

    private val photoDao: PhotoDao = mockk(relaxed = true)
    private val albumDao: AlbumDao = mockk(relaxed = true)
    private val mediaStoreDataSource: MediaStoreDataSource = mockk()
    private val dispatcher = UnconfinedTestDispatcher()

    private val repository = PhotoRepositoryImpl(
        photoDao = photoDao,
        albumDao = albumDao,
        mediaStoreDataSource = mediaStoreDataSource,
        ioDispatcher = dispatcher
    )

    @Test
    fun syncWithMediaStore_whenDenied_skipsQueryAndPruning() = runTest {
        val result = repository.syncWithMediaStore(MediaPermissionState.DENIED)

        assertEquals(SyncResult.PermissionDenied, result)
        coVerify(exactly = 0) { mediaStoreDataSource.queryAllPhotosPaged(any(), any()) }
        coVerify(exactly = 0) { photoDao.deleteByIds(any()) }
    }

    @Test
    fun syncWithMediaStore_whenGrantedAll_syncsPagesAndPrunesDeletedPhotos() = runTest {
        val callbackSlot = slot<suspend (List<PhotoEntity>) -> Unit>()
        coEvery {
            mediaStoreDataSource.queryAllPhotosPaged(any(), capture(callbackSlot))
        } coAnswers {
            callbackSlot.captured.invoke(listOf(sampleEntity(1L), sampleEntity(2L)))
            true
        }
        coEvery { photoDao.getAllPhotoIds() } returns listOf(1L, 2L, 99L)

        val result = repository.syncWithMediaStore(MediaPermissionState.GRANTED_ALL)

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(2, success.syncedCount)
        assertFalse(success.isPartialAccess)
        coVerify(exactly = 1) { photoDao.syncFromMediaStore(match { it.size == 2 }) }
        coVerify(exactly = 1) { photoDao.deleteByIds(listOf(99L)) }
    }

    @Test
    fun syncWithMediaStore_whenPartial_syncsSelectedWithoutPruningOtherRows() = runTest {
        val callbackSlot = slot<suspend (List<PhotoEntity>) -> Unit>()
        coEvery {
            mediaStoreDataSource.queryAllPhotosPaged(any(), capture(callbackSlot))
        } coAnswers {
            callbackSlot.captured.invoke(listOf(sampleEntity(5L)))
            true
        }

        val result = repository.syncWithMediaStore(MediaPermissionState.GRANTED_PARTIAL)

        assertTrue(result is SyncResult.Success)
        val success = result as SyncResult.Success
        assertEquals(1, success.syncedCount)
        assertTrue(success.isPartialAccess)
        coVerify(exactly = 1) { photoDao.syncFromMediaStore(match { it.size == 1 }) }
        coVerify(exactly = 0) { photoDao.deleteByIds(any()) }
    }

    private fun sampleEntity(id: Long) = PhotoEntity(
        id = id,
        uri = "content://media/external/images/media/$id",
        fileName = "IMG_$id.jpg",
        dateTaken = 1700000000000L,
        dateModified = 1700000000000L,
        fileSize = 1024L,
        width = 1920,
        height = 1080,
        mimeType = "image/jpeg",
        bucketId = 10L,
        bucketName = "Camera",
        createdAt = 1700000000000L
    )
}
