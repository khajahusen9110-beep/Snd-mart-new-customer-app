package com.example.english.voice

import android.content.Context
import com.example.data.remote.SupabaseConfig
import com.example.english.data.Correction
import io.livekit.android.LiveKit
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.participant.Participant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** What the app sends when it starts a call; the server checks minutes and adds the mistake notebook. */
data class TutorCallRequest(
    val name: String,
    val helpLanguage: String,
    val level: Int,
    val step: Int,
    val goal: String,
    val tutor: String,   // "female" | "male"
    val words: List<String> = emptyList(),   // today's new words, for the tutor to bring in
    val studyId: String? = null              // "Learn from anything": talk about this study
)

sealed class TutorStart {
    data class Ready(val url: String, val token: String, val seconds: Int) : TutorStart()
    /** Not logged in, tutor not switched on yet, offline: the app falls back to on-phone practice. */
    data class Unavailable(val reason: String) : TutorStart()
    /** Today's free minutes are used up and there is no paid balance. */
    object NoMinutes : TutorStart()
}

object TutorTokenClient {
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(12, TimeUnit.SECONDS).build()

    suspend fun start(accessToken: String?, req: TutorCallRequest): TutorStart = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext TutorStart.Unavailable("login")
        val body = JSONObject()
            .put("name", req.name).put("help_language", req.helpLanguage).put("level", req.level)
            .put("step", req.step).put("goal", req.goal).put("tutor", req.tutor)
            .put("words", org.json.JSONArray(req.words))
            .apply { if (req.studyId != null) put("study_id", req.studyId) }
            .toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder()
            .url("${SupabaseConfig.BASE_URL}/functions/v1/english-tutor-token")
            .header("Authorization", "Bearer $accessToken")
            .header("apikey", SupabaseConfig.DEFAULT_ANON_KEY)
            .post(body).build()
        runCatching {
            http.newCall(request).execute().use { r ->
                val text = r.body?.string().orEmpty()
                val j = runCatching { JSONObject(text) }.getOrNull()
                when {
                    r.code == 402 -> TutorStart.NoMinutes
                    r.isSuccessful && j != null && j.has("token") ->
                        TutorStart.Ready(j.getString("url"), j.getString("token"), j.optInt("seconds", 180))
                    else -> TutorStart.Unavailable(j?.optString("code").orEmpty().ifBlank { "http_${r.code}" })
                }
            }
        }.getOrElse { TutorStart.Unavailable("offline") }
    }
}

/**
 * One live AI call in a LiveKit room. The agent (english-tutor/agent/tutor.py) speaks with
 * Sarvam voices; this class turns the room into the same state the call screen already draws:
 * orb state + loudness, captions, and "better way" correction cards.
 */
class LiveTutorSession(context: Context, private val scope: CoroutineScope) {
    private val room: Room = LiveKit.create(context.applicationContext)
    private var pollJob: Job? = null

    private val _orb = MutableStateFlow(OrbState.Thinking)
    val orb: StateFlow<OrbState> = _orb
    private val _loudness = MutableStateFlow(0f)
    val loudness: StateFlow<Float> = _loudness
    private val _turns = MutableStateFlow<List<Turn>>(emptyList())
    val turns: StateFlow<List<Turn>> = _turns
    private val _liveCaption = MutableStateFlow("")
    val liveCaption: StateFlow<String> = _liveCaption
    private val _correction = MutableStateFlow<Correction?>(null)
    val correction: StateFlow<Correction?> = _correction
    private val _ended = MutableStateFlow(false)
    val ended: StateFlow<Boolean> = _ended
    /** True once the tutor agent is in the room. If it never comes, the app falls back to practice mode. */
    /** "Learn from anything" calls: which study question the tutor is asking now (1-based). */
    private val _questionNumber = MutableStateFlow<Int?>(null)
    val questionNumber: StateFlow<Int?> = _questionNumber
    private val _agentJoined = MutableStateFlow(false)
    val agentJoined: StateFlow<Boolean> = _agentJoined

    val corrections = mutableListOf<Correction>()
    private val segments = LinkedHashMap<String, Turn>()   // segment id -> caption line, in order
    private var micMuted = false

    suspend fun connect(url: String, token: String) {
        room.registerTextStreamHandler("lk.transcription") { reader, from ->
            val segment = reader.info.attributes["lk.segment_id"] ?: reader.info.id
            val isFinal = reader.info.attributes["lk.transcription_final"] == "true"
            val fromLearner = from.value == room.localParticipant.identity?.value
            scope.launch {
                val sb = StringBuilder()
                reader.flow.collect { chunk ->
                    sb.append(chunk)
                    if (fromLearner && !isFinal) _liveCaption.value = sb.toString()
                    else {
                        segments[segment] = Turn(fromTutor = !fromLearner, text = sb.toString())
                        if (fromLearner) _liveCaption.value = ""
                        _turns.value = segments.values.toList().takeLast(12)
                    }
                }
            }
        }
        room.registerTextStreamHandler("tutor.correction") { reader, _ ->
            scope.launch {
                val sb = StringBuilder()
                reader.flow.collect { sb.append(it) }
                runCatching {
                    val j = JSONObject(sb.toString())
                    val c = Correction(
                        said = j.optString("said"), better = j.optString("better"), why = j.optString("why"),
                        nativeWhy = j.optString("native_why").ifBlank { null }, live = true, pro = j.optBoolean("pro")
                    )
                    corrections += c
                    _correction.value = c
                }
            }
        }
        room.registerTextStreamHandler("tutor.question") { reader, _ ->
            scope.launch {
                val sb = StringBuilder()
                reader.flow.collect { sb.append(it) }
                runCatching { _questionNumber.value = JSONObject(sb.toString()).optInt("number").takeIf { it > 0 } }
            }
        }
        scope.launch {
            room.events.collect { e ->
                if (e is RoomEvent.Disconnected) { _ended.value = true; pollJob?.cancel() }
            }
        }
        room.connect(url, token)
        room.localParticipant.setMicrophoneEnabled(true)
        pollJob = scope.launch {
            while (isActive) {
                val agent = room.remoteParticipants.values.firstOrNull { it.kind == Participant.Kind.AGENT }
                    ?: room.remoteParticipants.values.firstOrNull()
                if (agent != null) _agentJoined.value = true
                val state = agent?.attributes?.get("lk.agent.state")
                _orb.value = when (state) {
                    "speaking" -> OrbState.Speaking
                    "thinking", "initializing", null -> OrbState.Thinking
                    else -> if (micMuted) OrbState.Idle else OrbState.Listening
                }
                _loudness.value = when (_orb.value) {
                    OrbState.Speaking -> (agent?.audioLevel ?: 0f).coerceIn(0f, 1f)
                    OrbState.Listening -> (room.localParticipant.audioLevel * 2.5f).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (_orb.value == OrbState.Speaking) _liveCaption.value = ""
                delay(90)
            }
        }
    }

    suspend fun setMicMuted(muted: Boolean) {
        micMuted = muted
        room.localParticipant.setMicrophoneEnabled(!muted)
    }

    fun dismissCorrection() { _correction.value = null }

    fun end() {
        pollJob?.cancel()
        runCatching { room.disconnect() }
        runCatching { room.release() }
        _ended.value = true
    }
}

/** The learner's open mistakes (said right fewer than 3 times), saved by the tutor after real calls. */
data class NotebookEntry(val said: String, val better: String, val timesRight: Int)

object MistakeNotebook {
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(10, TimeUnit.SECONDS).build()

    /** Null when it can't be read (not logged in or offline); empty when there are no mistakes yet. */
    suspend fun open(accessToken: String?): List<NotebookEntry>? = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext null
        val request = Request.Builder()
            .url("${SupabaseConfig.BASE_URL}/rest/v1/en_mistakes?select=said,better,times_right&times_right=lt.3&order=created_at.desc&limit=5")
            .header("Authorization", "Bearer $accessToken").header("apikey", SupabaseConfig.DEFAULT_ANON_KEY).get().build()
        runCatching {
            http.newCall(request).execute().use { r ->
                if (!r.isSuccessful) return@use null
                val a = org.json.JSONArray(r.body?.string().orEmpty())
                (0 until a.length()).map { i ->
                    val o = a.getJSONObject(i)
                    NotebookEntry(o.optString("said"), o.optString("better"), o.optInt("times_right"))
                }
            }
        }.getOrNull()
    }
}
