package com.photoflow.organizer.presentation.albums

import app.cash.turbine.test
import com.photoflow.organizer.domain.model.Album
import com.photoflow.organizer.domain.model.AlbumSourceType
import com.photoflow.organizer.domain.model.Photo
import com.photoflow.organizer.domain.repository.AlbumRepository
import com.photoflow.organizer.domain.repository.OrganizeRepository
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.usecase.ManageAlbumsUseCase
import com.photoflow.organizer.presentation.favorites.FavoritesViewModel
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
class AlbumsAndFavoritesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val albumRepository: AlbumRepository = mockk(relaxed = true)
    private val photoRepository: PhotoRepository = mockk(relaxed = true)
    private val organizeRepository: OrganizeRepository = mockk(relaxed = true)
    private lateinit var manageAlbumsUseCase: ManageAlbumsUseCase

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        manageAlbumsUseCase = ManageAlbumsUseCase(albumRepository, organizeRepository)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun albumsViewModel_separatesVirtualAndDeviceAlbums_andHandlesCrud() = runTest {
        val virtual = Album(1L, "精選", null, 3, AlbumSourceType.VIRTUAL, 100L, 100L)
        val device = Album(99L, "Camera", null, 12, AlbumSourceType.DEVICE_BUCKET, 200L, 200L)
        every { albumRepository.observeVirtualAlbums() } returns flowOf(listOf(virtual))
        every { photoRepository.observeDeviceBuckets() } returns flowOf(listOf(device))

        val vm = AlbumsViewModel(albumRepository, photoRepository, manageAlbumsUseCase)

        vm.uiState.test {
            awaitItem()
            advanceUntilIdle()
            val state = expectMostRecentItem()
            assertEquals(1, state.virtualAlbums.size)
            assertEquals(1, state.deviceAlbums.size)
            assertEquals(AlbumSourceType.VIRTUAL, state.virtualAlbums.first().sourceType)
            assertEquals(AlbumSourceType.DEVICE_BUCKET, state.deviceAlbums.first().sourceType)

            vm.createAlbum("家庭旅遊")
            vm.renameAlbum(1L, "年度精選")
            vm.deleteAlbum(virtual)
            advanceUntilIdle()

            coVerify { albumRepository.createVirtualAlbum("家庭旅遊", null) }
            coVerify { albumRepository.renameVirtualAlbum(1L, "年度精選") }
            coVerify { albumRepository.deleteVirtualAlbum(1L) }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun favoritesViewModel_supportsBatchUnfavoriteAndAlbumAssign() = runTest {
        val fav1 = samplePhoto(1L)
        val fav2 = samplePhoto(2L)
        every { photoRepository.observeFavorites() } returns flowOf(listOf(fav1, fav2))
        every { albumRepository.observeVirtualAlbums() } returns flowOf(emptyList())

        val vm = FavoritesViewModel(photoRepository, albumRepository, manageAlbumsUseCase)

        vm.uiState.test {
            awaitItem()
            advanceUntilIdle()

            vm.selectAll()
            advanceUntilIdle()
            assertEquals(setOf(1L, 2L), expectMostRecentItem().selectedIds)

            vm.addSelectedToAlbum(10L)
            advanceUntilIdle()
            coVerify { albumRepository.addPhotosToVirtualAlbum(10L, listOf(1L, 2L)) }

            vm.selectAll()
            advanceUntilIdle()
            vm.unfavoriteSelected()
            advanceUntilIdle()
            coVerify { organizeRepository.setFavoriteBatch(listOf(1L, 2L), false) }

            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun samplePhoto(id: Long) = Photo(
        id = id,
        uri = "content://media/external/images/media/$id",
        fileName = "FAV_$id.jpg",
        dateTaken = 1700000000000L,
        dateModified = 1700000000000L,
        fileSize = 2048L,
        width = 1080,
        height = 1920,
        mimeType = "image/jpeg",
        bucketId = 1L,
        bucketName = "Camera",
        albumId = null,
        isFavorite = true,
        isTrashed = false,
        trashedAt = null,
        isOrganized = true,
        fileHash = null,
        dHash = null,
        pHash = null,
        createdAt = 1700000000000L
    )
}
