package com.photoflow.organizer.presentation.settings

import app.cash.turbine.test
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.presentation.theme.AppThemeMode
import com.photoflow.organizer.utils.CacheManager
import io.mockk.coEvery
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
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val settingsRepository: SettingsRepository = mockk(relaxed = true)
    private val cacheManager: CacheManager = mockk()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        every { settingsRepository.userSettings } returns flowOf(UserSettings())
        coEvery { cacheManager.getCacheSizeBytes() } returns 4_096_000L
        coEvery { cacheManager.clearAppCache() } returns 0L
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updatesSettingsAndClearsCache() = runTest {
        val vm = SettingsViewModel(settingsRepository, cacheManager)

        vm.uiState.test {
            awaitItem()
            advanceUntilIdle()
            assertEquals(4_096_000L, expectMostRecentItem().cacheSizeBytes)

            vm.setThemeMode(AppThemeMode.DARK)
            vm.setSwipeSensitivity(1.3f)
            vm.setSwipeAnimationEnabled(false)
            vm.setShowCompletionPrompt(false)
            vm.setTrashWarningThreshold(100)
            vm.clearCache()
            advanceUntilIdle()

            coVerify { settingsRepository.setThemeMode(AppThemeMode.DARK) }
            coVerify { settingsRepository.setSwipeSensitivity(1.3f) }
            coVerify { settingsRepository.setSwipeAnimationEnabled(false) }
            coVerify { settingsRepository.setShowCompletionPrompt(false) }
            coVerify { settingsRepository.setTrashWarningThreshold(100) }
            coVerify { cacheManager.clearAppCache() }
            assertEquals(0L, expectMostRecentItem().cacheSizeBytes)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
