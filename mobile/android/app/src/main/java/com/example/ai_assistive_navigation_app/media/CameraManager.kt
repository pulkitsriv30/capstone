package com.example.ai_assistive_navigation_app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCase
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The camera could not be started or could not take a frame; [message] is fit to show. */
class CameraException(override val message: String, cause: Throwable? = null) : Exception(message, cause)

/** The back camera: still frames for the backend, plus an optional on-screen preview. */
class CameraManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(appContext)

    // Decoding, rotating and compressing a full-size frame is too slow for the main thread.
    private val frameExecutor = Executors.newSingleThreadExecutor()

    private val imageCapture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
        .build()

    /**
     * Binds frame capture, plus a preview drawn on [surfaceProvider] when one is given, to
     * [owner]'s lifecycle, replacing every earlier binding. Call it on the main thread.
     *
     * @return false, binding nothing, when [owner] was destroyed while the camera was starting.
     * @throws CameraException when the camera cannot be started.
     */
    suspend fun bindCamera(owner: LifecycleOwner, surfaceProvider: Preview.SurfaceProvider?): Boolean {
        val provider = cameraProvider()
        // The screen closed while the provider was starting, so there is nothing to bind to.
        if (owner.lifecycle.currentState == Lifecycle.State.DESTROYED) return false

        val useCases = mutableListOf<UseCase>(imageCapture)
        if (surfaceProvider != null) {
            useCases += Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) }
        }
        try {
            // A use case can be bound to one lifecycle at a time, so the previous screen's binding
            // has to go first.
            provider.unbindAll()
            provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, *useCases.toTypedArray())
        } catch (e: IllegalArgumentException) {
            throw CameraException("The back camera isn't available: ${e.message}", e)
        } catch (e: IllegalStateException) {
            throw CameraException("The camera couldn't be started: ${e.message}", e)
        }
        return true
    }

    /**
     * Takes one frame from the bound camera and saves it in the cache directory as a JPEG scaled
     * to 800 pixels wide. The caller deletes the file when done with it.
     *
     * @throws CameraException when no frame could be taken or saved.
     */
    suspend fun captureFrame(): File = suspendCancellableCoroutine { continuation ->
        imageCapture.takePicture(
            frameExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        // The caller was cancelled while the frame was taken, or before it got the
                        // file, so nobody else will delete it.
                        continuation.resume(writeScaledJpeg(image)) { _, file, _ -> file.delete() }
                    } catch (e: IOException) {
                        continuation.resumeWithException(
                            CameraException("The camera frame couldn't be saved: ${e.message}", e),
                        )
                    } catch (e: RuntimeException) {
                        // Left uncaught on this executor thread it would crash the app, and the
                        // caller would never resume.
                        continuation.resumeWithException(
                            CameraException("The camera frame couldn't be processed: ${e.message}", e),
                        )
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    continuation.resumeWithException(
                        CameraException("The camera couldn't take a picture: ${exception.message}", exception),
                    )
                }
            },
        )
    }

    private suspend fun cameraProvider(): ProcessCameraProvider =
        suspendCancellableCoroutine { continuation ->
            val future = ProcessCameraProvider.getInstance(appContext)
            future.addListener(
                {
                    try {
                        continuation.resume(future.get())
                    } catch (e: ExecutionException) {
                        continuation.resumeWithException(
                            CameraException("The camera service couldn't start: ${e.cause?.message ?: e.message}", e),
                        )
                    }
                },
                mainExecutor,
            )
        }

    private fun writeScaledJpeg(image: ImageProxy): File {
        val captured = image.toBitmap()
        val rotated = rotate(captured, image.imageInfo.rotationDegrees)
        // Full-size frames are several megabytes, which made uploads time out with HTTP 408.
        val targetHeight = (TARGET_WIDTH_PX * rotated.height.toFloat() / rotated.width).toInt()
        val scaled = Bitmap.createScaledBitmap(rotated, TARGET_WIDTH_PX, targetHeight, true)
        try {
            val file = File.createTempFile("frame", ".jpg", appContext.cacheDir)
            FileOutputStream(file).use { out ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
                    file.delete()
                    throw IOException("JPEG encoding failed")
                }
            }
            return file
        } finally {
            // Each step may hand back its input unchanged, so recycle every distinct bitmap once.
            setOf(captured, rotated, scaled).forEach { it.recycle() }
        }
    }

    private fun rotate(bitmap: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return bitmap
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private companion object {
        const val TARGET_WIDTH_PX = 800
        const val JPEG_QUALITY = 70
    }
}
