package com.example.english.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R

/**
 * Every important moment gets sound and touch together, timed with its animation.
 * Rules (from Android haptics guidance and UX sound research):
 *  - Clear, short haptics from system constants or composed primitives; no long buzzy one-shots.
 *  - Frequent events (taps) are the quietest and shortest; rare events (level up) can be rich.
 *  - Positive = rising notes, "try again" = soft falling notes, never a buzzer.
 *  - All sounds share one marimba-like timbre in one pentatonic scale, so they sound like one family.
 *  - Phone on silent/vibrate = no UI sounds. Users can switch sounds and vibration off separately.
 *  - Nothing important is sound-only: every sound has a visual twin.
 */
enum class Moment { Tap, Select, Correct, TryAgain, MicOn, MicOff, CallConnect, CallEnd, Pop, Xp, Complete, LevelUp, Streak }

interface EnFeedback {
    fun play(moment: Moment, view: View? = null)
    var soundOn: Boolean
    var hapticsOn: Boolean
}

/** Used by previews and screenshot tests: does nothing. */
object SilentFeedback : EnFeedback {
    override fun play(moment: Moment, view: View?) {}
    override var soundOn: Boolean = false
    override var hapticsOn: Boolean = false
}

val LocalEnFeedback = staticCompositionLocalOf<EnFeedback> { SilentFeedback }

class EnAppFeedback(context: Context) : EnFeedback {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("english_feedback", Context.MODE_PRIVATE)
    private val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()

    private val ids: Map<Moment, Int> = mapOf(
        Moment.Tap to R.raw.en_sfx_tap,
        Moment.Select to R.raw.en_sfx_select,
        Moment.Correct to R.raw.en_sfx_correct,
        Moment.TryAgain to R.raw.en_sfx_try_again,
        Moment.MicOn to R.raw.en_sfx_mic_on,
        Moment.MicOff to R.raw.en_sfx_mic_off,
        Moment.CallConnect to R.raw.en_sfx_call_connect,
        Moment.CallEnd to R.raw.en_sfx_call_end,
        Moment.Pop to R.raw.en_sfx_pop,
        Moment.Xp to R.raw.en_sfx_xp,
        Moment.Complete to R.raw.en_sfx_complete,
        Moment.LevelUp to R.raw.en_sfx_level_up,
        Moment.Streak to R.raw.en_sfx_streak
    ).mapValues { (_, res) -> pool.load(app, res, 1) }

    // quiet sounds stay quiet; hero sounds a little louder
    private val volume = mapOf(
        Moment.Tap to 0.35f, Moment.Select to 0.5f, Moment.Xp to 0.4f, Moment.Pop to 0.55f,
        Moment.MicOn to 0.55f, Moment.MicOff to 0.5f
    )

    override var soundOn: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) { prefs.edit().putBoolean("sound", v).apply() }
    override var hapticsOn: Boolean
        get() = prefs.getBoolean("haptics", true)
        set(v) { prefs.edit().putBoolean("haptics", v).apply() }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION") app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    override fun play(moment: Moment, view: View?) {
        if (soundOn && audio.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            ids[moment]?.let { pool.play(it, volume[moment] ?: 0.8f, volume[moment] ?: 0.8f, 1, 0, 1f) }
        }
        if (hapticsOn) haptic(moment, view)
    }

    private fun haptic(moment: Moment, view: View?) {
        // 1) System constants first: consistent with the rest of the phone, automatic fallbacks.
        val constant: Int? = when (moment) {
            Moment.Tap -> HapticFeedbackConstants.VIRTUAL_KEY
            Moment.Select, Moment.Xp, Moment.Pop -> HapticFeedbackConstants.CLOCK_TICK
            Moment.MicOn, Moment.MicOff -> if (Build.VERSION.SDK_INT >= 23) HapticFeedbackConstants.CONTEXT_CLICK else HapticFeedbackConstants.VIRTUAL_KEY
            Moment.Correct -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else null
            else -> null
        }
        if (constant != null && view != null) {
            view.performHapticFeedback(constant)
            return
        }
        // 2) Rich moments: composed primitives where the motor supports them (Android 11+).
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 30) {
            val c = VibrationEffect.Composition.PRIMITIVE_CLICK
            val tick = VibrationEffect.Composition.PRIMITIVE_TICK
            val rise = VibrationEffect.Composition.PRIMITIVE_SLOW_RISE
            val effect: VibrationEffect? = when (moment) {
                Moment.Correct -> if (v.areAllPrimitivesSupported(tick, c)) VibrationEffect.startComposition()
                    .addPrimitive(tick, 0.4f).addPrimitive(c, 0.7f, 70).compose() else null
                Moment.TryAgain -> if (v.areAllPrimitivesSupported(tick)) VibrationEffect.startComposition()
                    .addPrimitive(tick, 0.25f).compose() else null
                Moment.CallConnect, Moment.Complete -> if (v.areAllPrimitivesSupported(tick, c)) VibrationEffect.startComposition()
                    .addPrimitive(tick, 0.3f).addPrimitive(tick, 0.5f, 110).addPrimitive(c, 0.8f, 110).compose() else null
                Moment.CallEnd -> if (v.areAllPrimitivesSupported(c, tick)) VibrationEffect.startComposition()
                    .addPrimitive(c, 0.5f).addPrimitive(tick, 0.3f, 130).compose() else null
                Moment.LevelUp -> if (v.areAllPrimitivesSupported(rise, c, tick)) VibrationEffect.startComposition()
                    .addPrimitive(rise, 0.6f).addPrimitive(c, 1f, 60).addPrimitive(tick, 0.5f, 120).addPrimitive(tick, 0.4f, 120).compose() else null
                Moment.Streak -> if (v.areAllPrimitivesSupported(rise, c)) VibrationEffect.startComposition()
                    .addPrimitive(rise, 0.4f).addPrimitive(c, 0.7f, 40).compose() else null
                else -> null
            }
            if (effect != null) { v.vibrate(effect); return }
        }
        // 3) Fallback on older or simpler motors: predefined effects, never long one-shot buzzes.
        if (Build.VERSION.SDK_INT >= 29) {
            val predefined = when (moment) {
                Moment.LevelUp, Moment.Complete, Moment.Streak -> VibrationEffect.EFFECT_HEAVY_CLICK
                Moment.Correct, Moment.CallConnect, Moment.CallEnd -> VibrationEffect.EFFECT_CLICK
                Moment.TryAgain -> VibrationEffect.EFFECT_TICK
                else -> VibrationEffect.EFFECT_TICK
            }
            v.vibrate(VibrationEffect.createPredefined(predefined))
        } else if (view != null) {
            // Android 7-9: only the system's own key feedback, which phones tune themselves.
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
    }
}
