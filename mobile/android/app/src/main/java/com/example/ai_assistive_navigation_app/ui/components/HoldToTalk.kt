package com.example.ai_assistive_navigation_app.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription

private const val STATE_LISTENING = "Listening"
private const val STATE_NOT_LISTENING = "Not listening"
private const val ACTION_START = "Start listening"
private const val ACTION_STOP = "Stop and ask"

/**
 * Press and hold to talk: [onPressStart] when a finger goes down, [onPressEnd] when it lifts.
 *
 * Every press start is paired with exactly one end, including when the touch is cancelled, a
 * scrolling parent takes the gesture over, the finger slides off the element, [enabled] turns
 * false mid-press, or the element leaves the screen. Only a press that is in progress is ended
 * that way, so a recording is never left running, and [onPressEnd] can arrive after the owner has
 * already stopped on its own.
 *
 * TalkBack cannot hold, so the element is also a toggle button named [accessibilityLabel] that
 * follows [listening], the owner's real state (for example `phase == AssistPhase.LISTENING`): a
 * double tap calls [onPressEnd] while [listening] and [onPressStart] otherwise, its action reads
 * "Stop and ask" or "Start listening" to match, and its state reads "Listening" or
 * "Not listening". Nothing is remembered between double taps, so the toggle cannot drift from the
 * owner's state (say, after an error ended listening). While [enabled] is false neither touch nor
 * TalkBack calls anything.
 */
fun Modifier.holdToTalk(
    enabled: Boolean,
    listening: Boolean,
    onPressStart: () -> Unit,
    onPressEnd: () -> Unit,
    accessibilityLabel: String,
): Modifier = composed {
    val currentOnPressStart = rememberUpdatedState(onPressStart)
    val currentOnPressEnd = rememberUpdatedState(onPressEnd)
    val press = remember { TouchPress(currentOnPressStart, currentOnPressEnd) }

    // Disabled or removed (say, by navigating away) while a finger is down: still end the press.
    DisposableEffect(enabled) {
        onDispose { press.end() }
    }

    Modifier
        .pointerInput(enabled) {
            if (enabled) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    press.start()
                    try {
                        // Returns on lift, and early when the press is cancelled or taken over.
                        waitForUpOrCancellation()
                    } finally {
                        press.end()
                    }
                }
            }
        }
        .semantics(mergeDescendants = true) {
            contentDescription = accessibilityLabel
            role = Role.Button
            stateDescription = if (listening) STATE_LISTENING else STATE_NOT_LISTENING
            if (enabled) {
                onClick(label = if (listening) ACTION_STOP else ACTION_START) {
                    if (listening) currentOnPressEnd.value() else currentOnPressStart.value()
                    true
                }
            } else {
                disabled()
            }
        }
}

/**
 * Whether a finger is down on the element, so each touch start is ended exactly once (on lift,
 * cancel, disable or dispose). The TalkBack toggle does not use it; it follows the owner's state.
 */
private class TouchPress(
    private val onStart: State<() -> Unit>,
    private val onEnd: State<() -> Unit>,
) {
    private var pressing = false

    fun start() {
        if (pressing) return
        pressing = true
        onStart.value()
    }

    fun end() {
        if (!pressing) return
        pressing = false
        onEnd.value()
    }
}
