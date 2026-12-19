package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Short, original UI sounds for the food section (offer popup, discount unlocked, add to cart).
 * The tones are synthesised on the phone, so no sound files from anyone else are used. They play
 * only when the phone's ringer is on normal (never in silent or vibrate mode) and when the customer
 * hasn't turned food sounds off.
 */
object FoodSounds {
    private const val RATE = 44100

    /** One tone: frequency in Hz, start and ring length in seconds, loudness 0..1. */
    data class Tone(val hz: Double, val start: Double, val ring: Double, val gain: Double = 0.6)

    private val executor = Executors.newSingleThreadExecutor()
    @Volatile private var appContext: Context? = null
    @Volatile var enabled: Boolean = true

    fun init(context: Context) {
        if (appContext == null) appContext = context.applicationContext
    }

    /** Offer popup: a bright rising four-note chime. */
    fun celebrate() = play(
        listOf(
            Tone(784.0, 0.00, 0.35), Tone(988.0, 0.08, 0.35), Tone(1175.0, 0.16, 0.40),
            Tone(1568.0, 0.24, 0.70, 0.55), Tone(2093.0, 0.26, 0.55, 0.18)
        )
    )

    /** Discount or free delivery unlocked: a two-note "ding-ding". */
    fun unlock() = play(listOf(Tone(1319.0, 0.00, 0.30), Tone(1760.0, 0.10, 0.55)))

    /** Dish added to cart: a soft short pop. */
    fun pop() = play(listOf(Tone(988.0, 0.0, 0.10, 0.35), Tone(1480.0, 0.02, 0.10, 0.18)))

    /** Builds the samples for a set of tones (exposed for tests). */
    fun synthesize(tones: List<Tone>): ShortArray {
        if (tones.isEmpty()) return ShortArray(0)
        val total = tones.maxOf { it.start + it.ring } + 0.02
        val n = (total * RATE).toInt()
        val mix = DoubleArray(n)
        for (t in tones) {
            val s0 = (t.start * RATE).toInt()
            val len = (t.ring * RATE).toInt()
            val attack = (0.004 * RATE).toInt().coerceAtLeast(1)
            for (i in 0 until len) {
                val idx = s0 + i
                if (idx >= n) break
                val time = i.toDouble() / RATE
                val env = (if (i < attack) i.toDouble() / attack else 1.0) * exp(-time * 5.5 / t.ring)
                val w = 2 * PI * t.hz * time
                mix[idx] += t.gain * env * (sin(w) + 0.3 * sin(2 * w) + 0.1 * sin(3 * w))
            }
        }
        val peak = mix.maxOf { kotlin.math.abs(it) }.coerceAtLeast(1.0)
        return ShortArray(n) { i -> (mix[i] / peak * 0.55 * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun ringerAllowsSound(ctx: Context): Boolean = try {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        am == null || am.ringerMode == AudioManager.RINGER_MODE_NORMAL
    } catch (_: Exception) {
        false
    }

    private fun play(tones: List<Tone>) {
        val ctx = appContext ?: return
        if (!enabled || !ringerAllowsSound(ctx)) return
        executor.execute {
            var track: AudioTrack? = null
            try {
                val pcm = synthesize(tones)
                if (pcm.isEmpty()) return@execute
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((pcm.size * 1000L / RATE) + 60)
            } catch (_: Exception) {
            } finally {
                try { track?.release() } catch (_: Exception) {}
            }
        }
    }
}

/** A cart amount that unlocks something (free delivery, a coupon's minimum order). */
data class OfferMilestone(val key: String, val amount: Double, val title: String, val subtitle: String)

/** Milestones the cart has just crossed going up from [previous] to [current] (none when it went down). */
fun newlyReachedMilestones(previous: Double, current: Double, milestones: List<OfferMilestone>): List<OfferMilestone> =
    if (current <= previous) emptyList()
    else milestones.filter { it.amount > 0 && previous < it.amount && current >= it.amount }
