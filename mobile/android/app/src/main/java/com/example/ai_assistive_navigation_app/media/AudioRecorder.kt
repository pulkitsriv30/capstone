package com.example.ai_assistive_navigation_app.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import java.io.IOException

/** The microphone could not record; [message] is fit to show. */
class RecordingException(override val message: String, cause: Throwable? = null) : Exception(message, cause)

/** Records the voice question as AAC in an MPEG-4 (.m4a) file. Use it from the main thread. */
class AudioRecorder(context: Context) {

    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null

    val isRecording: Boolean
        get() = recorder != null

    /**
     * Starts recording to a new file in the cache directory.
     *
     * @throws RecordingException when the microphone cannot be started.
     */
    fun start() {
        check(recorder == null) { "A recording is already in progress" }
        val file = try {
            File.createTempFile("recording", ".m4a", appContext.cacheDir)
        } catch (e: IOException) {
            throw RecordingException("There's no room to record your question: ${e.message}", e)
        }
        val mediaRecorder = newMediaRecorder()
        try {
            mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            mediaRecorder.start()
        } catch (e: IOException) {
            discard(mediaRecorder, file)
            throw RecordingException("The microphone couldn't be started: ${e.message}", e)
        } catch (e: RuntimeException) {
            // MediaRecorder reports a busy or unavailable microphone as a plain RuntimeException.
            discard(mediaRecorder, file)
            throw RecordingException("The microphone couldn't be started: ${e.message}", e)
        }
        recorder = mediaRecorder
        outputFile = file
    }

    /**
     * Stops recording and returns the recorded file, which the caller deletes when done with it.
     *
     * @throws RecordingException when nothing usable was recorded.
     */
    fun stop(): File {
        val mediaRecorder = checkNotNull(recorder) { "No recording is in progress" }
        val file = checkNotNull(outputFile)
        recorder = null
        outputFile = null
        try {
            mediaRecorder.stop()
        } catch (e: RuntimeException) {
            // MediaRecorder.stop() throws when no audio was captured, typically after a very short press.
            file.delete()
            throw RecordingException("The recording was too short. Hold the button while you speak.", e)
        } finally {
            mediaRecorder.release()
        }
        return file
    }

    /** Stops any recording in progress, deletes it and frees the microphone. */
    fun cancel() {
        val mediaRecorder = recorder ?: return
        val file = outputFile
        recorder = null
        outputFile = null
        discard(mediaRecorder, file)
    }

    // reset() is valid in every state and, unlike stop(), never throws for an empty recording,
    // which does not matter here because the recording is thrown away.
    private fun discard(mediaRecorder: MediaRecorder, file: File?) {
        mediaRecorder.reset()
        mediaRecorder.release()
        file?.delete()
    }

    private fun newMediaRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
}
