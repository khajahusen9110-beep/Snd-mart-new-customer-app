package com.example.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Tactile feedback, same behaviour as the website: a short vibration only. No sounds.
 */
object AppFeedback {
    private var appContext: Context? = null

    /** Set by a control that plays its own feedback (cart stepper) so the global tap tick skips that touch. */
    @Volatile var suppressNextTap = false

    fun init(context: Context) {
        if (appContext != null) return
        appContext = context.applicationContext
    }

    // ---- public effects (mirror the website's feedback.* helpers) ----

    /** Any button tap: a crisp, light tick (the phone's own TICK effect where there is one). */
    fun tap() = play(VibrationEffect.EFFECT_TICK, 14, 90)

    /** Item added to cart: a firmer click. */
    fun add() = play(VibrationEffect.EFFECT_CLICK, 24, 170)

    /** Item removed / quantity reduced. */
    fun remove() = play(VibrationEffect.EFFECT_TICK, 16, 110)

    /** Order placed. */
    fun success() = vibrate(longArrayOf(0, 40, 60, 40, 60, 90))

    fun error() = vibrate(longArrayOf(0, 30, 40, 30))

    // ---- internals ----

    private fun vibrator(): Vibrator? {
        val ctx = appContext ?: return null
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun play(effect: Int, fallbackMs: Long, fallbackAmp: Int) {
        try {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> v.vibrate(VibrationEffect.createPredefined(effect))
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> {
                    val amp = if (v.hasAmplitudeControl()) fallbackAmp else VibrationEffect.DEFAULT_AMPLITUDE
                    v.vibrate(VibrationEffect.createOneShot(fallbackMs, amp))
                }
                else -> @Suppress("DEPRECATION") v.vibrate(fallbackMs)
            }
        } catch (_: Exception) {
        }
    }

    private fun vibrate(ms: Long) {
        try {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") v.vibrate(ms)
        } catch (_: Exception) {
        }
    }

    private fun vibrate(pattern: LongArray) {
        try {
            val v = vibrator() ?: return
            if (!v.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) v.vibrate(VibrationEffect.createWaveform(pattern, -1))
            else @Suppress("DEPRECATION") v.vibrate(pattern, -1)
        } catch (_: Exception) {
        }
    }
}

/** Drives the full-screen "Order placed" moment; shown by OrderSuccessHost mounted at the app root. */
object OrderCelebration {
    var shownAt by mutableStateOf<Long?>(null)
        private set

    /** Call right after the server confirms the order (or the payment): vibration + full-screen tick. */
    fun show() {
        AppFeedback.success()
        shownAt = System.currentTimeMillis()
    }

    fun hide() {
        shownAt = null
    }
}
