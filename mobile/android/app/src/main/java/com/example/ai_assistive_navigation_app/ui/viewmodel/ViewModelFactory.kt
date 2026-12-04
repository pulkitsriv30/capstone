package com.example.ai_assistive_navigation_app.ui.viewmodel

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai_assistive_navigation_app.AppContainer
import com.example.ai_assistive_navigation_app.AssistiveApp

/** Builds every ViewModel from the app's single [AppContainer]. */
object AppViewModelProvider {

    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val container = appContainer()
            AssistViewModel(
                apiClient = container.apiClient,
                settingsRepository = container.settingsRepository,
                historyRepository = container.historyRepository,
                camera = container.cameraManager,
                recorder = container.audioRecorder,
                audioPlayer = container.audioPlayer,
                speech = container.speech,
                haptics = container.haptics,
            )
        }
        initializer {
            val container = appContainer()
            HistoryViewModel(
                historyRepository = container.historyRepository,
                audioPlayer = container.audioPlayer,
                speech = container.speech,
            )
        }
        initializer {
            val container = appContainer()
            SosViewModel(
                apiClient = container.apiClient,
                settingsRepository = container.settingsRepository,
                location = container.location,
                audioPlayer = container.audioPlayer,
                speech = container.speech,
                haptics = container.haptics,
            )
        }
        initializer {
            val container = appContainer()
            SettingsViewModel(
                settingsRepository = container.settingsRepository,
                apiClient = container.apiClient,
            )
        }
    }
}

private fun CreationExtras.appContainer(): AppContainer = (this[APPLICATION_KEY] as AssistiveApp).container
