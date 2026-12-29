package com.photoflow.organizer.presentation.organize

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.photoflow.organizer.domain.model.ActionType
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.domain.repository.UndoResult
import com.photoflow.organizer.domain.usecase.SwipeOrganizePhotoUseCase
import com.photoflow.organizer.domain.usecase.UndoLastActionUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrganizeViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val photosFlow = MutableStateFlow(
        listOf(
            samplePhoto(10L, "IMG_10.jpg"),
            samplePhoto(20L, "IMG_20.jpg"),
            samplePhoto(30L, "IMG_30.jpg")
        )
    )

    private val photoRepository: PhotoRepository = mockk()
    private val albumRepository: AlbumRepository = mockk()
    private val organizeRepository: OrganizeRepository = mockk(relaxed = true)
    private val settingsRepository: SettingsRepository = mockk()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { photoRepository.observeOrganizeQueue() } returns photosFlow
        every { albumRepository.observeVirtualAlbums() } returns flowOf(emptyList<Album>())
        every { albumRepository.observeAlbumIdsForPhoto(any()) } returns flowOf(emptyList())
        every { albumRepository.observeAlbumNamesForPhoto(any()) } returns flowOf(emptyList())
        every { organizeRepository.observeLatestAction() } returns flowOf(null)
        every { settingsRepository.userSettings } returns flowOf(UserSettings())
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun startPhotoId_jumpsDirectlyToRequestedPhoto() = runTest {
        val vm = createViewModel(startPhotoId = 20L)

        vm.uiState.test {
            awaitItem() // initial
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertEquals(1, state.currentIndex)
            assertEquals(20L, state.currentPhoto?.id)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun swipeActions_andUndo_invokeUseCasesAndRestoreIndex() = runTest {
        val vm = createViewModel()
        coEvery { organizeRepository.undoLastAction() } answers {
            photosFlow.value = listOf(
                samplePhoto(10L, "IMG_10.jpg"),
                samplePhoto(20L, "IMG_20.jpg"),
                samplePhoto(30L, "IMG_30.jpg")
            )
            UndoResult(
                photoId = 10L,
                photoUri = "content://media/external/images/media/10",
                undoneActionType = ActionType.TRASH
            )
        }

        vm.uiState.test {
            awaitItem()
            advanceUntilIdle()

            // Swipe left -> next photo
            vm.onNextPhoto()
            advanceUntilIdle()
            assertEquals(20L, expectMostRecentItem().currentPhoto?.id)

            // Swipe up -> trash current photo
            vm.onSwipeUpTrash()
            advanceUntilIdle()
            coVerify { organizeRepository.moveToTrash(20L) }

            // Swipe down -> favorite
            vm.onSwipeDownFavorite()
            advanceUntilIdle()
            coVerify { organizeRepository.setFavorite(20L, true) }

            // Undo -> jumps back to restored photo 10L
            vm.onUndoLastAction()
            advanceUntilIdle()
            assertEquals(10L, expectMostRecentItem().currentPhoto?.id)

            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun pageSelection_avoidsDbWrites_andQuickFolderShortcut_autoAdvances() = runTest {
        coEvery { organizeRepository.togglePhotoAlbum(any(), any()) } returns true
        val vm = createViewModel()

        vm.uiState.test {
            awaitItem()
            advanceUntilIdle()

            vm.onPageSelected(1)
            advanceUntilIdle()
            assertEquals(20L, expectMostRecentItem().currentPhoto?.id)
            coVerify(exactly = 0) { organizeRepository.markReviewedOnSwipeNext(any()) }

            vm.onQuickFolderShortcutClick(albumId = 7L, albumName = "旅遊")
            advanceUntilIdle()
            coVerify(exactly = 1) { organizeRepository.togglePhotoAlbum(20L, 7L) }
            assertEquals(30L, expectMostRecentItem().currentPhoto?.id)

            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun createViewModel(startPhotoId: Long = -1L): OrganizeViewModel {
        return OrganizeViewModel(
            savedStateHandle = SavedStateHandle(mapOf("startPhotoId" to startPhotoId)),
            photoRepository = photoRepository,
            albumRepository = albumRepository,
            organizeRepository = organizeRepository,
            settingsRepository = settingsRepository,
            swipeOrganizePhotoUseCase = SwipeOrganizePhotoUseCase(organizeRepository),
            undoLastActionUseCase = UndoLastActionUseCase(organizeRepository)
        )
    }

    private fun samplePhoto(id: Long, name: String) = Photo(
        id = id,
        uri = "content://media/external/images/media/$id",
        fileName = name,
        dateTaken = 1700000000000L,
        dateModified = 1700000000000L,
        fileSize = 4096L,
        width = 1920,
        height = 1080,
        mimeType = "image/jpeg",
        bucketId = 1L,
        bucketName = "Camera",
        albumId = null,
        isFavorite = false,
        isTrashed = false,
        trashedAt = null,
        isOrganized = false,
        fileHash = null,
        dHash = null,
        pHash = null,
        createdAt = 1700000000000L
    )
}
