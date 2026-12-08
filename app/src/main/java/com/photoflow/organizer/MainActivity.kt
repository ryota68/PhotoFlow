package com.photoflow.organizer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.photoflow.organizer.domain.model.UserSettings
import com.photoflow.organizer.domain.repository.SettingsRepository
import com.photoflow.organizer.navigation.PhotoFlowNavHost
import com.photoflow.organizer.presentation.theme.PhotoFlowTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.userSettings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            PhotoFlowTheme(themeMode = settings.themeMode) {
                PhotoFlowNavHost()
            }
        }
    }
}
