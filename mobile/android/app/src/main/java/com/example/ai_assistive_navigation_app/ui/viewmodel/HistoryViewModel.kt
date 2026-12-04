package com.example.ai_assistive_navigation_app.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai_assistive_navigation_app.data.HistoryEntry
import com.example.ai_assistive_navigation_app.data.HistoryRepository
import com.example.ai_assistive_navigation_app.data.HistoryUiState
import com.example.ai_assistive_navigation_app.media.AudioPlayer
import com.example.ai_assistive_navigation_app.services.SpeechFeedback
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

class HistoryViewModel(
    private val historyRepository: HistoryRepository,
    private val audioPlayer: AudioPlayer,
    private val speech: SpeechFeedback,
) : ViewModel() {

    val uiState: StateFlow<HistoryUiState> = historyRepository.entries
        .map { HistoryUiState(entries = it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, HistoryUiState(historyRepository.entries.value))

    init {
        runReportingFailure("Your history couldn't be loaded.") { historyRepository.load() }
    }

    /** Reads [entry]'s answer aloud with the on-device voice, interrupting anything playing. */
    fun replay(entry: HistoryEntry) {
        audioPlayer.stop()
        speech.speak(entry.response)
    }

    fun delete(id: String) = runReportingFailure("That answer couldn't be deleted.") {
        historyRepository.delete(id)
    }

    fun clearAll() = runReportingFailure("Your history couldn't be cleared.") {
        historyRepository.clear()
    }

    // HistoryUiState has no error field, so a failure is spoken, which reaches screen reader users
    // too, and its cause is logged.
    private fun runReportingFailure(spokenFailure: String, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: IOException) {
                Log.e(TAG, spokenFailure, e)
                speech.speak(spokenFailure)
            }
        }
    }

    private companion object {
        const val TAG = "HistoryViewModel"
    }
}
