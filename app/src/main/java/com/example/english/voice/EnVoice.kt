package com.example.english.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.english.data.Correction
import com.example.english.data.CommonMistakes
import com.example.english.data.Goal
import com.example.english.data.Levels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * v1 voice layer that works on the phone with no keys: Android text-to-speech for the tutor and
 * Android speech recognition for the learner. The production tutor (LiveKit room + Sarvam STT/LLM/TTS,
 * from the Ai-voice platform) plugs in behind the same [TutorEngine] interface.
 */
enum class OrbState { Idle, Listening, Thinking, Speaking }

data class Turn(val fromTutor: Boolean, val text: String)

interface TutorEngine {
    val state: StateFlow<OrbState>
    val level: StateFlow<Float>          // 0..1 loudness for the orb
    val partial: StateFlow<String>       // live caption of the learner
    val transcript: StateFlow<List<Turn>>
    val corrections: StateFlow<List<Correction>>
    fun start()
    fun stopListening()
    fun end()
}

class TutorVoice(context: Context, private val female: Boolean) {
    private var ready = false
    private var onDone: (() -> Unit)? = null
    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts.language = Locale("en", "IN")
            tts.setSpeechRate(0.92f)    // a little slower than normal for learners
            pickVoice()
        }
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { onDone?.invoke() }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { onDone?.invoke() }
        })
    }

    private fun pickVoice() {
        // Best-sounding English voice first: Indian English, highest quality, then the requested gender.
        val voices = runCatching { tts.voices }.getOrNull().orEmpty().filter { it.locale.language == "en" && !it.isNetworkConnectionRequired }
        val preferred = voices.filter { it.locale.country == "IN" }.ifEmpty { voices }
        fun gender(n: String) = if (female) n.contains("female") || n.contains("-iol-") || n.contains("-ahp-") else n.contains("male") && !n.contains("female")
        val wanted = preferred.sortedWith(compareByDescending<android.speech.tts.Voice> { gender(it.name.lowercase()) }.thenByDescending { it.quality })
            .firstOrNull()
        wanted?.let { tts.voice = it }
    }

    fun say(text: String, then: () -> Unit) {
        if (!ready) { then(); return }
        onDone = then
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "u${System.nanoTime()}")
    }

    fun stop() = tts.stop()
    fun shutdown() = tts.shutdown()
}

class SpeechListener(context: Context, private val languageTag: String = "en-IN") {
    private val recognizer: SpeechRecognizer? =
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null

    val available get() = recognizer != null

    fun listen(onLevel: (Float) -> Unit, onPartial: (String) -> Unit, onFinal: (String) -> Unit) {
        val r = recognizer ?: run { onFinal(""); return }
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { onLevel(((rmsdB + 2f) / 12f).coerceIn(0f, 1f)) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { onLevel(0f) }
            override fun onError(error: Int) { onLevel(0f); onFinal("") }
            override fun onResults(results: Bundle?) {
                onFinal(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty())
            }
            override fun onPartialResults(partialResults: Bundle?) {
                partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // beginners pause a lot: give them time before we decide they are done
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
        }
        r.startListening(intent)
    }

    fun stop() = recognizer?.stopListening()
    fun destroy() = recognizer?.destroy()
}

/** Rough speaking estimate from what was said. It sets a starting level only; lessons correct it in the first week. */
object SpeakingScorer {
    private val fillers = setOf("umm", "um", "uh", "hmm", "actually", "basically", "like")

    data class Estimate(val levelIndex: Int, val step: Int, val fluency: Int, val grammar: Int, val words: Int, val clarity: Int)

    fun estimate(answers: List<String>, secondsSpoken: Int): Estimate {
        val tokens = answers.flatMap { it.lowercase().split(Regex("[^a-z']+")).filter(String::isNotBlank) }
        if (tokens.size < 4) return Estimate(0, 1, 20, 20, 15, 30)
        val unique = tokens.toSet().size
        val wpm = if (secondsSpoken > 0) tokens.size * 60 / secondsSpoken else 0
        val fillerShare = tokens.count { it in fillers }.toFloat() / tokens.size
        val mistakes = answers.sumOf { CommonMistakes.find(it).size }
        val avgLen = tokens.size.toFloat() / answers.size.coerceAtLeast(1)

        val fluency = (wpm.coerceAtMost(140) * 100 / 140 - (fillerShare * 120).toInt()).coerceIn(10, 98)
        val words = (unique * 100 / 80).coerceIn(10, 98)
        val grammar = (85 - mistakes * 12 + (avgLen.coerceAtMost(14f) * 1.5f).toInt()).coerceIn(10, 98)
        val clarity = (55 + (avgLen.coerceAtMost(12f) * 3).toInt()).coerceIn(10, 95)
        val overall = (fluency + words + grammar + clarity) / 4
        val levelIndex = when {
            overall < 30 -> 0; overall < 48 -> 1; overall < 62 -> 2; overall < 75 -> 3; overall < 86 -> 4; else -> 5
        }.coerceAtMost(Levels.all.lastIndex)
        val step = ((overall % 15) / 3).coerceIn(0, 4) + 1
        return Estimate(levelIndex, step, fluency, grammar, words, clarity)
    }
}

/** Questions for the 2-minute speaking test: they get a little harder each time. */
object PlacementQuestions {
    val list = listOf(
        "Hi! What is your name, and where are you from?",
        "Nice! What do you do every day? Tell me about your day.",
        "What did you do last weekend?",
        "Why do you want to speak English better?",
        "If you could change one thing in your town, what would it be, and why?"
    )
}

/** Short, warm topic prompts for the v1 scripted call, by the learner's goal. */
object CallTopics {
    fun forGoal(goal: Goal): List<String> = when (goal) {
        Goal.Interview -> listOf(
            "Let's practise an interview. First, tell me about yourself.",
            "Good. Why do you want this job?",
            "What is one strength you have? Give me an example.",
            "Where do you see yourself in two years?"
        )
        Goal.Office -> listOf(
            "Imagine we work together. How was your work today?",
            "Tell me about a problem you solved at work.",
            "How would you ask your manager for a day off?"
        )
        Goal.Business -> listOf(
            "A customer walks into your shop. How do you greet them?",
            "The customer says the price is too high. What do you say?",
            "How do you tell a customer about a new offer?"
        )
        Goal.Study -> listOf(
            "What are you studying, and why did you choose it?",
            "Tell me about your favourite teacher.",
            "Explain one topic you learnt this week."
        )
        else -> listOf(
            "Hi! How is your day going?",
            "What did you eat today?",
            "Tell me about your best friend.",
            "What do you like to do on Sundays?"
        )
    }
}
