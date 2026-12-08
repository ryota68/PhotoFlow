package com.photoflow.organizer.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.presentation.theme.AppThemeMode
import com.photoflow.organizer.utils.CacheManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class SettingsLocalState(
    val permissionState: MediaPermissionState = MediaPermissionState.DENIED,
    val cacheSizeBytes: Long = 0L,
    val isClearingCache: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val cacheManager: CacheManager
) : ViewModel() {

    private val localState = MutableStateFlow(SettingsLocalState())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.userSettings,
        localState
    ) { settings, local ->
        SettingsUiState(
            settings = settings,
            permissionState = local.permissionState,
            cacheSizeBytes = local.cacheSizeBytes,
            isClearingCache = local.isClearingCache,
            message = local.message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    init {
        refreshCacheSize()
    }

    fun updatePermissionState(state: MediaPermissionState) {
        localState.update { it.copy(permissionState = state) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            val bytes = cacheManager.getCacheSizeBytes()
            localState.update { it.copy(cacheSizeBytes = bytes) }
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            settingsRepository.setThemeMode(mode)
        }
    }

    fun setSwipeSensitivity(value: Float) {
        viewModelScope.launch {
            settingsRepository.setSwipeSensitivity(value)
        }
    }

    fun setSwipeAnimationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setSwipeAnimationEnabled(enabled)
        }
    }

    fun setShowCompletionPrompt(show: Boolean) {
        viewModelScope.launch {
            settingsRepository.setShowCompletionPrompt(show)
        }
    }

    fun setRequireDoubleConfirmDelete(required: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRequireDoubleConfirmDelete(required)
        }
    }

    fun setTrashWarningThreshold(threshold: Int) {
        viewModelScope.launch {
            settingsRepository.setTrashWarningThreshold(threshold)
        }
    }

    fun clearCache() {
        if (localState.value.isClearingCache) return
        viewModelScope.launch {
            localState.update { it.copy(isClearingCache = true) }
            val remaining = cacheManager.clearAppCache()
            localState.update {
                it.copy(
                    isClearingCache = false,
                    cacheSizeBytes = remaining,
                    message = "已清除 App 內部快取"
                )
            }
        }
    }

    fun clearMessage() {
        localState.update { it.copy(message = null) }
    }
}
