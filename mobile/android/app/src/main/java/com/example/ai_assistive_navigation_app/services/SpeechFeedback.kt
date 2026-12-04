package com.example.ai_assistive_navigation_app.services

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale
import java.util.UUID

/**
 * On-device speech through [TextToSpeech], for short spoken cues and for answers when the
 * server's voice is off or unavailable.
 *
 * Use it from the main thread. Each `onFinished` callback runs exactly once, on the main thread:
 * with null when the text was spoken or interrupted, or with a message when it could not be
 * spoken. [release] frees the engine; a later [prepare] or [speak] starts a new one.
 */
class SpeechFeedback(context: Context) {

    private class Utterance(
        val text: String,
        val flush: Boolean,
        val onFinished: ((String?) -> Unit)?,
    )

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private var engine: TextToSpeech? = null
    private var engineReady = false

    // Identifies the current engine, so the start-up result of a released one is ignored.
    private var engineGeneration = 0
    private var rate = 1.0f

    // Spoken once the engine has started.
    private val waiting = mutableListOf<Utterance>()

    // Handed to the engine and not finished yet, by utterance id.
    private val inProgress = mutableMapOf<String, (String?) -> Unit>()

    // The engine calls these on a binder thread.
    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = finishLater(utteranceId, error = null)

        override fun onStop(utteranceId: String?, interrupted: Boolean) =
            finishLater(utteranceId, error = null)

        override fun onError(utteranceId: String?, errorCode: Int) =
            finishLater(utteranceId, error = "The speech engine reported error $errorCode.")

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) =
            finishLater(utteranceId, error = "The speech engine reported an error.")
    }

    /** Starts the engine ahead of the first [speak], which would otherwise wait for it to start. */
    fun prepare() {
        if (engine == null) startEngine()
    }

    /**
     * Speaks [text]. With [flush] it interrupts whatever is being said, otherwise it waits its turn.
     */
    fun speak(text: String, flush: Boolean = true, onFinished: ((error: String?) -> Unit)? = null) {
        val utterance = Utterance(text, flush, onFinished)
        val tts = engine ?: startEngine()
        if (!engineReady) {
            if (flush) finishAll(error = null)
            waiting += utterance
            return
        }
        enqueue(tts, utterance)
    }

    /** Stops speaking and drops everything queued. */
    fun stop() {
        if (engineReady) engine?.stop()
        finishAll(error = null)
    }

    /** Sets the speaking rate, where 1.0 is the engine's normal speed. */
    fun setRate(rate: Float) {
        this.rate = rate
        if (engineReady) engine?.setSpeechRate(rate)
    }

    fun release() {
        finishAll(error = null)
        engine?.shutdown()
        engine = null
        engineReady = false
        engineGeneration++
    }

    private fun startEngine(): TextToSpeech {
        val generation = ++engineGeneration
        // The start-up result may arrive on another thread, or even inside this constructor call,
        // before `engine` is assigned; posting it handles both.
        val tts = TextToSpeech(appContext) { status ->
            mainHandler.post { onEngineStarted(generation, status) }
        }
        tts.setOnUtteranceProgressListener(progressListener)
        engine = tts
        return tts
    }

    private fun onEngineStarted(generation: Int, status: Int) {
        val tts = engine
        if (generation != engineGeneration || tts == null) return
        val problem = when {
            status != TextToSpeech.SUCCESS -> "The phone's text-to-speech engine didn't start."
            tts.setLanguage(Locale.US) < TextToSpeech.LANG_AVAILABLE ->
                "No English voice is installed for text-to-speech."
            else -> null
        }
        if (problem != null) {
            Log.e(TAG, problem)
            // Dropped, so the next speak() tries a fresh engine instead of a broken one.
            tts.shutdown()
            engine = null
            engineGeneration++
            finishAll(error = problem)
            return
        }
        tts.setSpeechRate(rate)
        engineReady = true
        val queued = waiting.toList()
        waiting.clear()
        queued.forEach { enqueue(tts, it) }
    }

    private fun enqueue(tts: TextToSpeech, utterance: Utterance) {
        // The engine drops these when flushing; report them now so their callers can move on.
        if (utterance.flush) finishInProgress(error = null)
        val id = UUID.randomUUID().toString()
        utterance.onFinished?.let { inProgress[id] = it }
        val queueMode = if (utterance.flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        if (tts.speak(utterance.text, queueMode, null, id) != TextToSpeech.SUCCESS) {
            inProgress.remove(id)?.invoke("The speech engine rejected the text.")
        }
    }

    private fun finishLater(utteranceId: String?, error: String?) {
        if (utteranceId == null) return
        mainHandler.post { inProgress.remove(utteranceId)?.invoke(error) }
    }

    private fun finishAll(error: String?) {
        val queued = waiting.toList()
        waiting.clear()
        finishInProgress(error)
        queued.forEach { it.onFinished?.invoke(error) }
    }

    // Callbacks are taken out before they run, because a callback may speak again.
    private fun finishInProgress(error: String?) {
        val callbacks = inProgress.values.toList()
        inProgress.clear()
        callbacks.forEach { it(error) }
    }

    private companion object {
        const val TAG = "SpeechFeedback"
    }
}
