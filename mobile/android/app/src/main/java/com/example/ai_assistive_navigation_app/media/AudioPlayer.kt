package com.example.ai_assistive_navigation_app.media

import android.content.Context
import android.media.MediaPlayer
import java.io.File
import java.io.IOException

/**
 * Plays the backend's spoken answers (MP3). Use it from the main thread; its callbacks run there.
 */
class AudioPlayer(context: Context) {

    private val appContext = context.applicationContext
    private var player: MediaPlayer? = null
    private var playingFile: File? = null
    private var onFinished: ((String?) -> Unit)? = null

    /**
     * Plays [audioBytes], replacing anything already playing. [onFinished] is called exactly once:
     * with null when playback completes or is stopped, or with a message when it could not play.
     */
    fun play(audioBytes: ByteArray, onFinished: (error: String?) -> Unit) {
        stop()
        val file = try {
            File.createTempFile("response", ".mp3", appContext.cacheDir)
        } catch (e: IOException) {
            onFinished("The answer's audio couldn't be stored: ${e.message}")
            return
        }
        try {
            file.writeBytes(audioBytes)
        } catch (e: IOException) {
            file.delete()
            onFinished("The answer's audio couldn't be stored: ${e.message}")
            return
        }
        val mediaPlayer = MediaPlayer()
        player = mediaPlayer
        playingFile = file
        this.onFinished = onFinished
        mediaPlayer.setOnCompletionListener { finish(error = null) }
        mediaPlayer.setOnErrorListener { _, what, extra ->
            finish(error = "The answer's audio stopped with player error $what ($extra).")
            true
        }
        try {
            mediaPlayer.setDataSource(file.absolutePath)
            mediaPlayer.prepare()
            mediaPlayer.start()
        } catch (e: IOException) {
            finish(error = "The answer's audio couldn't be played: ${e.message}")
        } catch (e: IllegalStateException) {
            finish(error = "The answer's audio couldn't be played: ${e.message}")
        } catch (e: IllegalArgumentException) {
            finish(error = "The answer's audio couldn't be played: ${e.message}")
        }
    }

    /** Stops playback, if any; its callback reports a normal finish. */
    fun stop() = finish(error = null)

    private fun finish(error: String?) {
        val mediaPlayer = player ?: return
        val callback = onFinished
        player = null
        onFinished = null
        // release() is valid in every player state and stops playback first.
        mediaPlayer.release()
        playingFile?.delete()
        playingFile = null
        callback?.invoke(error)
    }
}
