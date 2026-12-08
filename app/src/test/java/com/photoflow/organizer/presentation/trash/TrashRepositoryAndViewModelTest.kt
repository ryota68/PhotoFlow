package com.photoflow.organizer.presentation.trash

import android.content.IntentSender
import android.net.Uri
import android.os.Build
import app.cash.turbine.test
import com.photoflow.organizer.data.dao.PhotoDao
import com.photoflow.organizer.data.media.LegacyDeleteOutcome
import com.photoflow.organizer.data.media.MediaStoreDataSource
import com.photoflow.organizer.data.repository.TrashRepositoryImpl
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.domain.repository.PermanentDeleteStepResult
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.domain.repository.TrashRepository
import com.photoflow.organizer.domain.usecase.ManageTrashUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TrashRepositoryAndViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun api30Plus_cancelledAuthorization_neverDeletesFromRoom() = runTest {
        val photoDao: PhotoDao = mockk(relaxed = true)
        val mediaStoreDataSource: MediaStoreDataSource = mockk()
        val intentSender: IntentSender = mockk()
        val uri1: Uri = mockk()
        val uri2: Uri = mockk()
        val uriMap = mapOf("u1" to uri1, "u2" to uri2)
        val repo = TrashRepositoryImpl(
            photoDao = photoDao,
            mediaStoreDataSource = mediaStoreDataSource,
            ioDispatcher = UnconfinedTestDispatcher(),
            sdkInt = Build.VERSION_CODES.R,
            uriParser = { uriMap.getValue(it) }
        )

        val photos = listOf(sampleTrashedPhoto(1L, "u1"), sampleTrashedPhoto(2L, "u2"))
        every { mediaStoreDataSource.createBatchDeleteIntentSender(listOf(uri1, uri2)) } returns intentSender

        val step1 = repo.beginPermanentDelete(photos)
        assertTrue(step1 is PermanentDeleteStepResult.LaunchIntentSender)

        val finalized = repo.finalizeAfterIntentSender(
            pendingPhotos = photos,
            isBatchApi30Plus = true,
            resultOk = false
        )
        assertEquals(PermanentDeleteStepResult.Completed(0, 2), finalized)
        coVerify(exactly = 0) { photoDao.deleteByIds(any()) }
    }

    @Test
    fun api30Plus_partialVerification_deletesOnlyConfirmedNonExistentPhotos() = runTest {
        val photoDao: PhotoDao = mockk(relaxed = true)
        val mediaStoreDataSource: MediaStoreDataSource = mockk()
        val uri1: Uri = mockk()
        val uri2: Uri = mockk()
        val uriMap = mapOf("u1" to uri1, "u2" to uri2)
        val repo = TrashRepositoryImpl(
            photoDao = photoDao,
            mediaStoreDataSource = mediaStoreDataSource,
            ioDispatcher = UnconfinedTestDispatcher(),
            sdkInt = Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
            uriParser = { uriMap.getValue(it) }
        )

        val photos = listOf(sampleTrashedPhoto(1L, "u1"), sampleTrashedPhoto(2L, "u2"))
        coEvery { mediaStoreDataSource.filterNonExistentUris(listOf(uri1, uri2)) } returns listOf(uri1)

        val finalized = repo.finalizeAfterIntentSender(
            pendingPhotos = photos,
            isBatchApi30Plus = true,
            resultOk = true
        )
        assertEquals(PermanentDeleteStepResult.Completed(1, 1), finalized)
        coVerify(exactly = 1) { photoDao.deleteByIds(listOf(1L)) }
    }

    @Test
    fun preApi30_recoverableSecurityException_pausesAndResumesCleanly() = runTest {
        val photoDao: PhotoDao = mockk(relaxed = true)
        val mediaStoreDataSource: MediaStoreDataSource = mockk()
        val intentSender: IntentSender = mockk()
        val uri1: Uri = mockk()
        val repo = TrashRepositoryImpl(
            photoDao = photoDao,
            mediaStoreDataSource = mediaStoreDataSource,
            ioDispatcher = UnconfinedTestDispatcher(),
            sdkInt = Build.VERSION_CODES.Q,
            uriParser = { uri1 }
        )
        val photo = sampleTrashedPhoto(10L, "u1")

        coEvery { mediaStoreDataSource.deletePhotoLegacyOrRecoverable(uri1) } returnsMany listOf(
            LegacyDeleteOutcome.RecoverablePermissionRequired(intentSender),
            LegacyDeleteOutcome.Deleted
        )

        val step1 = repo.beginPermanentDelete(listOf(photo))
        assertTrue(step1 is PermanentDeleteStepResult.LaunchIntentSender)

        val step2 = repo.finalizeAfterIntentSender(
            pendingPhotos = listOf(photo),
            isBatchApi30Plus = false,
            resultOk = true
        )
        assertEquals(PermanentDeleteStepResult.Completed(1, 0), step2)
        coVerify(exactly = 1) { photoDao.deleteByIds(listOf(10L)) }
    }

    @Test
    fun trashViewModel_requiresSecondaryConfirmation_beforeOsDelete_andSupportsRestore() = runTest {
        val trashed = listOf(sampleTrashedPhoto(1L, "u1"), sampleTrashedPhoto(2L, "u2"))
        val trashRepo: TrashRepository = mockk(relaxed = true)
        val settingsRepo: SettingsRepository = mockk()
        every { trashRepo.observeTrashedPhotos() } returns flowOf(trashed)
        every { settingsRepo.userSettings } returns flowOf(UserSettings())
        coEvery { trashRepo.beginPermanentDelete(any()) } returns PermanentDeleteStepResult.Completed(1, 0)

        val vm = TrashViewModel(trashRepo, settingsRepo, ManageTrashUseCase(trashRepo))

        vm.uiState.test {
            awaitItem()
            advanceUntilIdle()

            vm.toggleSelection(1L)
            advanceUntilIdle()
            assertEquals(1, expectMostRecentItem().selectedCount)

            vm.requestDeleteSelected()
            advanceUntilIdle()
            val withDialog = expectMostRecentItem()
            assertNotNull(withDialog.pendingConfirmation)
            coVerify(exactly = 0) { trashRepo.beginPermanentDelete(any()) }

            vm.confirmPermanentDelete()
            advanceUntilIdle()
            assertNull(expectMostRecentItem().pendingConfirmation)
            coVerify(exactly = 1) { trashRepo.beginPermanentDelete(listOf(trashed.first())) }

            vm.restoreAll()
            advanceUntilIdle()
            coVerify(exactly = 1) { trashRepo.restoreAll() }

            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun sampleTrashedPhoto(id: Long, uri: String) = Photo(
        id = id,
        uri = uri,
        fileName = "TRASH_$id.jpg",
        dateTaken = 1700000000000L,
        dateModified = 1700000000000L,
        fileSize = 1024L,
        width = 1080,
        height = 1920,
        mimeType = "image/jpeg",
        bucketId = 1L,
        bucketName = "Camera",
        albumId = null,
        isFavorite = false,
        isTrashed = true,
        trashedAt = 1700005000000L,
        isOrganized = true,
        fileHash = null,
        dHash = null,
        pHash = null,
        createdAt = 1700000000000L
    )
}
