package com.photoflow.organizer.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.presentation.theme.AppThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "photoflow_settings"
)

@Singleton
class UserPreferencesDataSource @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SWIPE_SENSITIVITY = floatPreferencesKey("swipe_sensitivity")
        val SWIPE_ANIMATION_ENABLED = booleanPreferencesKey("swipe_animation_enabled")
        val SHOW_COMPLETION_PROMPT = booleanPreferencesKey("show_completion_prompt")
        val REQUIRE_DOUBLE_CONFIRM_DELETE = booleanPreferencesKey("require_double_confirm_delete")
        val TRASH_WARNING_THRESHOLD = intPreferencesKey("trash_warning_threshold")
    }

    val userSettings: Flow<UserSettings> = context.userPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            UserSettings(
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { raw -> runCatching { AppThemeMode.valueOf(raw) }.getOrNull() }
                    ?: AppThemeMode.SYSTEM,
                swipeSensitivity = (prefs[Keys.SWIPE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.5f),
                swipeAnimationEnabled = prefs[Keys.SWIPE_ANIMATION_ENABLED] ?: true,
                showCompletionPrompt = prefs[Keys.SHOW_COMPLETION_PROMPT] ?: true,
                requireDoubleConfirmDelete = prefs[Keys.REQUIRE_DOUBLE_CONFIRM_DELETE] ?: true,
                trashWarningThreshold = (prefs[Keys.TRASH_WARNING_THRESHOLD] ?: 50).coerceAtLeast(10)
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setSwipeSensitivity(sensitivity: Float) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.SWIPE_SENSITIVITY] = sensitivity.coerceIn(0.5f, 1.5f)
        }
    }

    suspend fun setSwipeAnimationEnabled(enabled: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.SWIPE_ANIMATION_ENABLED] = enabled
        }
    }

    suspend fun setShowCompletionPrompt(show: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.SHOW_COMPLETION_PROMPT] = show
        }
    }

    suspend fun setRequireDoubleConfirmDelete(required: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.REQUIRE_DOUBLE_CONFIRM_DELETE] = required
        }
    }

    suspend fun setTrashWarningThreshold(threshold: Int) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.TRASH_WARNING_THRESHOLD] = threshold.coerceAtLeast(10)
        }
    }
}
