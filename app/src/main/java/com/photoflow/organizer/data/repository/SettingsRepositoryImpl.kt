package com.photoflow.organizer.data.repository

import com.photoflow.organizer.data.datastore.UserPreferencesDataSource
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.presentation.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val preferencesDataSource: UserPreferencesDataSource
) : SettingsRepository {

    override val userSettings: Flow<UserSettings> = preferencesDataSource.userSettings

    override suspend fun setThemeMode(mode: AppThemeMode) {
        preferencesDataSource.setThemeMode(mode)
    }

    override suspend fun setSwipeSensitivity(sensitivity: Float) {
        preferencesDataSource.setSwipeSensitivity(sensitivity)
    }

    override suspend fun setSwipeAnimationEnabled(enabled: Boolean) {
        preferencesDataSource.setSwipeAnimationEnabled(enabled)
    }

    override suspend fun setShowCompletionPrompt(show: Boolean) {
        preferencesDataSource.setShowCompletionPrompt(show)
    }

    override suspend fun setRequireDoubleConfirmDelete(required: Boolean) {
        preferencesDataSource.setRequireDoubleConfirmDelete(required)
    }

    override suspend fun setTrashWarningThreshold(threshold: Int) {
        preferencesDataSource.setTrashWarningThreshold(threshold)
    }
}
