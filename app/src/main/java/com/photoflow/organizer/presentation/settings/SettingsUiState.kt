package com.photoflow.organizer.presentation.settings

import com.photoflow.organizer.BuildConfig
import com.photoflow.organizer.data.media.MediaPermissionState
import com.photoflow.organizer.domain.model.UserSettings

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val permissionState: MediaPermissionState = MediaPermissionState.DENIED,
    val cacheSizeBytes: Long = 0L,
    val isClearingCache: Boolean = false,
    val appVersionName: String = BuildConfig.VERSION_NAME,
    val appVersionCode: Int = BuildConfig.VERSION_CODE,
    val applicationId: String = BuildConfig.APPLICATION_ID,
    val message: String? = null
)
