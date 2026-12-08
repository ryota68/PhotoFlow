package com.photoflow.organizer.domain.model

import com.photoflow.organizer.presentation.theme.AppThemeMode

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val swipeSensitivity: Float = 1.0f,
    val swipeAnimationEnabled: Boolean = true,
    val showCompletionPrompt: Boolean = true,
    val requireDoubleConfirmDelete: Boolean = true,
    val trashWarningThreshold: Int = 50
)
