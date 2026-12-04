package com.example.ai_assistive_navigation_app

import android.content.Context
import com.example.ai_assistive_navigation_app.data.HistoryRepository
import com.example.ai_assistive_navigation_app.data.SettingsRepository
import com.example.ai_assistive_navigation_app.media.AudioPlayer
import com.example.ai_assistive_navigation_app.media.AudioRecorder
import com.example.ai_assistive_navigation_app.media.CameraManager
import com.example.ai_assistive_navigation_app.network.NavigationApiClient
import com.example.ai_assistive_navigation_app.services.Haptics
import com.example.ai_assistive_navigation_app.services.LocationProvider
import com.example.ai_assistive_navigation_app.services.SpeechFeedback
import kotlinx.coroutines.runBlocking

/** The app's single instances of every repository and device service, created once per process. */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val settingsRepository = SettingsRepository(appContext)
    val historyRepository = HistoryRepository(appContext)

    // The client calls this on its I/O thread for every request, so blocking until the saved
    // address is read is safe, and a request made right at launch still uses the saved address.
    val apiClient = NavigationApiClient(baseUrl = { runBlocking { settingsRepository.current().backendUrl } })

    val speech = SpeechFeedback(appContext)
    val audioPlayer = AudioPlayer(appContext)
    val audioRecorder = AudioRecorder(appContext)
    val cameraManager = CameraManager(appContext)
    val location = LocationProvider(appContext)
    val haptics = Haptics(appContext)
}
