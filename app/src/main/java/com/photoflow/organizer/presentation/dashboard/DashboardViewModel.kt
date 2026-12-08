package com.photoflow.organizer.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.repository.PhotoRepository
import com.photoflow.organizer.domain.repository.SyncResult
import com.photoflow.organizer.domain.usecase.SyncMediaPhotosUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    photoRepository: PhotoRepository,
    private val syncMediaPhotosUseCase: SyncMediaPhotosUseCase
) : ViewModel() {

    private val permissionStateFlow = MutableStateFlow(MediaPermissionState.DENIED)
    private val isSyncingFlow = MutableStateFlow(false)
    private val syncErrorFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = combine(
        photoRepository.observeDashboardCounts(),
        permissionStateFlow,
        isSyncingFlow,
        syncErrorFlow
    ) { counts, permissionState, isSyncing, syncError ->
        DashboardUiState(
            counts = counts,
            permissionState = permissionState,
            isSyncing = isSyncing,
            syncError = syncError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DashboardUiState()
    )

    fun onPermissionStateChanged(newState: MediaPermissionState, forceSync: Boolean = false) {
        val previous = permissionStateFlow.value
        permissionStateFlow.value = newState
        if (newState != MediaPermissionState.DENIED && (forceSync || previous == MediaPermissionState.DENIED)) {
            syncMediaLibrary()
        }
    }

    fun syncMediaLibrary() {
        val state = permissionStateFlow.value
        if (state == MediaPermissionState.DENIED || isSyncingFlow.value) return

        viewModelScope.launch {
            isSyncingFlow.value = true
            syncErrorFlow.value = null
            when (val result = syncMediaPhotosUseCase(state)) {
                is SyncResult.Success -> Unit
                SyncResult.PermissionDenied -> {
                    permissionStateFlow.value = MediaPermissionState.DENIED
                }
                is SyncResult.Error -> {
                    syncErrorFlow.value = result.message
                }
            }
            isSyncingFlow.value = false
        }
    }
}
