package com.photoflow.organizer.presentation.dashboard

import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.model.DashboardCounts

data class DashboardUiState(
    val counts: DashboardCounts = DashboardCounts(),
    val permissionState: MediaPermissionState = MediaPermissionState.DENIED,
    val isSyncing: Boolean = false,
    val syncError: String? = null
)
