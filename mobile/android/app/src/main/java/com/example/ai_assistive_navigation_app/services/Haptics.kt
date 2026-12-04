package com.example.ai_assistive_navigation_app.services

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Vibration feedback that confirms an action without looking at the screen. Each kind has its own
 * rhythm, so they can be told apart by touch alone. Use it from the main thread.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = defaultVibrator(context.applicationContext)?.takeIf { it.hasVibrator() }

    /** Mirrors the "vibration feedback" setting; while false every call does nothing. */
    var enabled: Boolean = true

    /** A short tap: an action has started, such as listening. */
    fun tick() = vibrate(TICK)

    /** Two quick taps: an answer arrived or an action succeeded. */
    fun confirm() = vibrate(CONFIRM)

    /** Two long pulses: something went wrong. */
    fun warning() = vibrate(WARNING)

    private fun vibrate(pattern: LongArray) {
        val device = vibrator ?: return
        if (!enabled) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            device.vibrate(VibrationEffect.createWaveform(pattern, NO_REPEAT))
        } else {
            @Suppress("DEPRECATION")
            device.vibrate(pattern, NO_REPEAT)
        }
    }

    private companion object {
        const val NO_REPEAT = -1

        // Off and on durations in milliseconds, starting with a zero delay.
        val TICK = longArrayOf(0, 30)
        val CONFIRM = longArrayOf(0, 40, 90, 40)
        val WARNING = longArrayOf(0, 300, 150, 300)
    }
}

private fun defaultVibrator(context: Context): Vibrator? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
