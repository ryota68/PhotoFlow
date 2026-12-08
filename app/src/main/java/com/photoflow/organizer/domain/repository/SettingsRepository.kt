package com.photoflow.organizer.domain.repository

import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.presentation.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val userSettings: Flow<UserSettings>
    suspend fun setThemeMode(mode: AppThemeMode)
    suspend fun setSwipeSensitivity(sensitivity: Float)
    suspend fun setSwipeAnimationEnabled(enabled: Boolean)
    suspend fun setShowCompletionPrompt(show: Boolean)
    suspend fun setRequireDoubleConfirmDelete(required: Boolean)
    suspend fun setTrashWarningThreshold(threshold: Int)
}
