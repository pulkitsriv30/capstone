package com.example.ai_assistive_navigation_app.ui.screens.assist

import android.view.View
import androidx.camera.core.Preview
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Full-bleed CameraX viewfinder.
 *
 * The caller binds the camera to the surface provider it receives, which happens once per
 * lifecycle owner: binding to the destination's lifecycle stops the preview when it is left.
 * The view is hidden from accessibility services because it carries no information a screen
 * reader could announce; the screens describe what the camera sees through the assistant.
 */
@Composable
fun CameraPreview(
    onSurfaceReady: (LifecycleOwner, Preview.SurfaceProvider) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnSurfaceReady by rememberUpdatedState(onSurfaceReady)

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // A TextureView-backed preview fades and clips like any other composable content.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    }

    LaunchedEffect(lifecycleOwner, previewView) {
        currentOnSurfaceReady(lifecycleOwner, previewView.surfaceProvider)
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier,
    )
}
