package com.example.english.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.util.Base64
import com.example.data.remote.SupabaseConfig
import com.example.english.data.Correction
import com.example.english.data.InterviewScore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/** Result of asking our server for a Gemini Live call. */
sealed class LiveStart {
    data class Ready(val token: String, val setup: JSONObject, val seconds: Int, val callId: Long?) : LiveStart()
    object NoMinutes : LiveStart()
    /** Not logged in, offline, Gemini not switched on, or Gemini refused: the app tries the next way. */
    data class Unavailable(val reason: String, val message: String? = null) : LiveStart()
}

/** Talks to the "english-live" Supabase function: start a call (one-time Gemini token) and save it at the end. */
object LiveCallClient {
    private val http = OkHttpClient.Builder().connectTimeout(8, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    suspend fun start(accessToken: String?, req: TutorCallRequest): LiveStart = withContext(Dispatchers.IO) {
        if (accessToken.isNullOrBlank()) return@withContext LiveStart.Unavailable("login")
        val body = JSONObject()
            .put("action", "start")
            .put("name", req.name).put("help_language", req.helpLanguage).put("level", req.level)
            .put("step", req.step).put("goal", req.goal).put("tutor", req.tutor)
            .put("words", JSONArray(req.words))
            .apply { if (req.studyId != null) put("study_id", req.studyId) }
            .apply {
                req.scenario?.let { sc ->
                    put("scenario", JSONObject().put("title", sc.title).put("situation", sc.situation)
                        .put("tutor_role", sc.tutorRole).put("learner_role", sc.learnerRole))
                }
                if (!req.interviewRole.isNullOrBlank()) put("interview", JSONObject().put("role", req.interviewRole).put("jd", req.interviewJd.orEmpty().take(2000)))
            }
        val request = Request.Builder().url("${SupabaseConfig.BASE_URL}/functions/v1/english-live")
            .header("Authorization", "Bearer $accessToken").header("apikey", SupabaseConfig.DEFAULT_ANON_KEY)
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        runCatching {
            http.newCall(request).execute().use { r ->
                val j = runCatching { JSONObject(r.body?.string().orEmpty()) }.getOrNull()
                when {
                    r.code == 402 -> LiveStart.NoMinutes
                    r.isSuccessful && j != null && j.optString("token").isNotBlank() && j.optJSONObject("setup") != null ->
                        LiveStart.Ready(j.getString("token"), j.getJSONObject("setup"), j.optInt("seconds", 180),
                            j.optLong("call_id").takeIf { it > 0 })
                    else -> LiveStart.Unavailable(j?.optString("code").orEmpty().ifBlank { "http_${r.code}" }, j?.optString("error"))
                }
            }
        }.getOrElse { LiveStart.Unavailable("offline") }
    }

    /** Saves the call; best effort (the server already counted a minimum when the call started). */
    suspend fun end(accessToken: String?, callId: Long?, seconds: Int, turns: List<Turn>, corrections: List<Correction>, score: InterviewScore?) {
        if (accessToken.isNullOrBlank() || callId == null) return
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("action", "end").put("call_id", callId).put("seconds", seconds)
                .put("transcript", JSONArray(turns.map { JSONObject().put("role", if (it.fromTutor) "assistant" else "user").put("text", it.text) }))
                .put("corrections", JSONArray(corrections.map {
                    JSONObject().put("said", it.said).put("better", it.better).put("why", it.why).put("native_why", it.nativeWhy ?: "").put("pro", it.pro)
                }))
                .apply { score?.let { put("score", it.score) } }
            val request = Request.Builder().url("${SupabaseConfig.BASE_URL}/functions/v1/english-live")
                .header("Authorization", "Bearer $accessToken").header("apikey", SupabaseConfig.DEFAULT_ANON_KEY)
                .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            runCatching { http.newCall(request).execute().close() }
        }
    }
}

/**
 * A live AI tutor call straight to Gemini Live: the phone streams the microphone (16 kHz PCM) over a WebSocket
 * and plays Gemini's natural voice (24 kHz PCM). Captions come from Gemini's own transcription, and the tutor's
 * correction cards, study questions and interview score arrive as tool calls. Exposes the same state the call
 * screen already draws for the LiveKit tutor.
 */
class GeminiLiveSession(context: Context, private val scope: CoroutineScope) {
    private val app = context.applicationContext
    private val audioManager = app.getSystemService(AudioManager::class.java)
    private val ws = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build()
    private var socket: WebSocket? = null
    private var setupJson: JSONObject? = null

    private val _orb = MutableStateFlow(OrbState.Thinking); val orb: StateFlow<OrbState> = _orb
    private val _loudness = MutableStateFlow(0f); val loudness: StateFlow<Float> = _loudness
    private val _turns = MutableStateFlow<List<Turn>>(emptyList()); val turns: StateFlow<List<Turn>> = _turns
    private val _liveCaption = MutableStateFlow(""); val liveCaption: StateFlow<String> = _liveCaption
    private val _correction = MutableStateFlow<Correction?>(null); val correction: StateFlow<Correction?> = _correction
    private val _ended = MutableStateFlow(false); val ended: StateFlow<Boolean> = _ended
    private val _agentJoined = MutableStateFlow(false); val agentJoined: StateFlow<Boolean> = _agentJoined
    private val _questionNumber = MutableStateFlow<Int?>(null); val questionNumber: StateFlow<Int?> = _questionNumber
    private val _score = MutableStateFlow<InterviewScore?>(null); val score: StateFlow<InterviewScore?> = _score
    /** Why the call stopped early, if it did (shown to the learner instead of a silent fallback). */
    private val _problem = MutableStateFlow<String?>(null); val problem: StateFlow<String?> = _problem

    val corrections = mutableListOf<Correction>()
    private val history = mutableListOf<Turn>()
    private val userText = StringBuilder()
    private val tutorText = StringBuilder()

    @Volatile private var running = false
    @Volatile private var micMuted = false
    @Volatile private var hasAec = false
    private var recorder: AudioRecord? = null
    private var track: AudioTrack? = null
    private val playQueue = LinkedBlockingQueue<ByteArray>()
    @Volatile private var framesWritten = 0L
    @Volatile private var outLevel = 0f
    private var oldMode = AudioManager.MODE_NORMAL

    fun connect(token: String, setup: JSONObject) {
        setupJson = setup
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContentConstrained?access_token=$token"
        socket = ws.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(JSONObject().put("setup", setup).toString())
            }
            override fun onMessage(webSocket: WebSocket, text: String) = handle(text)
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) = handle(bytes.utf8())
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                if (!_agentJoined.value) _problem.value = "The AI tutor couldn't start ($code). ${reason.take(120)}"
                webSocket.close(1000, null)
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { stopAudio(); _ended.value = true }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!_agentJoined.value) _problem.value = "The AI tutor couldn't connect. Please check the internet and try again."
                stopAudio(); _ended.value = true
            }
        })
    }

    private fun handle(raw: String) {
        val m = runCatching { JSONObject(raw) }.getOrNull() ?: return
        if (m.has("setupComplete")) {
            _agentJoined.value = true
            startAudio()
            // Gemini waits for the learner; a short text nudge makes the tutor greet first, like a real call.
            send(JSONObject().put("realtimeInput", JSONObject().put("text", "(The call has just connected. Greet me by name and ask your first question.)")))
        }
        m.optJSONObject("serverContent")?.let { sc ->
            sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { t ->
                userText.append(t); _liveCaption.value = userText.toString().trim()
            }
            sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { t ->
                commitUser(); tutorText.append(t); publish(tutorPending = true)
            }
            sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
                for (i in 0 until parts.length()) {
                    val data = parts.getJSONObject(i).optJSONObject("inlineData")?.optString("data") ?: continue
                    if (data.isNotEmpty()) { commitUser(); playQueue.offer(Base64.decode(data, Base64.DEFAULT)) }
                }
            }
            if (sc.optBoolean("interrupted")) { playQueue.clear(); track?.let { runCatching { it.pause(); it.flush(); it.play() } }; framesWritten = track?.playbackHeadPosition?.toLong() ?: 0L; commitTutor() }
            if (sc.optBoolean("turnComplete")) commitTutor()
        }
        m.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
            val responses = JSONArray()
            for (i in 0 until calls.length()) {
                val c = calls.getJSONObject(i)
                val result = tool(c.optString("name"), c.optJSONObject("args") ?: JSONObject())
                responses.put(JSONObject().put("id", c.optString("id")).put("name", c.optString("name")).put("response", JSONObject().put("result", result)))
            }
            send(JSONObject().put("toolResponse", JSONObject().put("functionResponses", responses)))
        }
        if (m.has("goAway")) scope.launch { delay(1500); end() }
    }

    private fun tool(name: String, a: JSONObject): String = when (name) {
        "show_correction", "show_upgrade" -> {
            val pro = name == "show_upgrade"
            val c = Correction(
                said = a.optString("said").take(200), better = a.optString(if (pro) "pro" else "better").take(200),
                why = a.optString("why").take(200), nativeWhy = a.optString("native_why").takeIf { it.isNotBlank() }?.take(200), live = true, pro = pro
            )
            if (c.better.isNotBlank()) { corrections += c; _correction.value = c }
            "Card shown. Say the better sentence once, kindly, and continue."
        }
        "show_question" -> { _questionNumber.value = a.optInt("number").takeIf { it > 0 }; "Question shown. Ask it now." }
        "interview_score" -> {
            _score.value = InterviewScore(a.optInt("score").coerceIn(0, 100), a.optString("strengths"), a.optString("improve"),
                a.optString("native_tip").takeIf { it.isNotBlank() }, fromTutor = true)
            "Score shown. Tell the learner the score in one sentence, one strength, and say goodbye."
        }
        "end_practice" -> { scope.launch { delay(600); while (speaking()) delay(200); delay(800); end() }; "Say a short warm goodbye now." }
        else -> "Unknown tool."
    }

    private fun commitUser() {
        val t = userText.toString().trim()
        if (t.isNotEmpty()) { history += Turn(fromTutor = false, text = t); userText.clear(); _liveCaption.value = ""; publish() }
    }

    private fun commitTutor() {
        commitUser()
        val t = tutorText.toString().trim()
        if (t.isNotEmpty()) { history += Turn(fromTutor = true, text = t); tutorText.clear() }
        publish()
    }

    private fun publish(tutorPending: Boolean = false) {
        val shown = history.toMutableList()
        if (tutorPending && tutorText.isNotBlank()) shown += Turn(fromTutor = true, text = tutorText.toString().trim())
        _turns.value = shown.takeLast(12)
    }

    /** Everything said in the call, for saving at the end. */
    fun transcript(): List<Turn> { commitTutor(); return history.toList() }

    private fun send(o: JSONObject) { socket?.send(o.toString()) }

    private fun speaking(): Boolean {
        val t = track ?: return false
        return playQueue.isNotEmpty() || framesWritten - t.playbackHeadPosition.toLong() > 240
    }

    @SuppressLint("MissingPermission")   // the call screen asks for the mic before starting
    private fun startAudio() {
        if (running) return
        running = true
        oldMode = audioManager.mode
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        routeToSpeaker(true)

        val outMin = AudioTrack.getMinBufferSize(24_000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        track = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(24_000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setBufferSizeInBytes(maxOf(outMin, 24_000)).setTransferMode(AudioTrack.MODE_STREAM).build().also { it.play() }

        val inMin = AudioRecord.getMinBufferSize(16_000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 16_000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(inMin, 6400))
        recorder = rec
        if (AcousticEchoCanceler.isAvailable()) runCatching { AcousticEchoCanceler.create(rec.audioSessionId)?.enabled = true; hasAec = true }
        if (NoiseSuppressor.isAvailable()) runCatching { NoiseSuppressor.create(rec.audioSessionId)?.enabled = true }
        rec.startRecording()

        Thread({   // microphone -> Gemini, 100 ms chunks
            val buf = ByteArray(3200)
            while (running) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                val level = rms(buf, n)
                val talkingBack = speaking()
                // Without echo cancelling, the tutor would hear itself through the speaker: mute the mic while it talks.
                if (!micMuted && (hasAec || !talkingBack)) {
                    send(JSONObject().put("realtimeInput", JSONObject().put("audio",
                        JSONObject().put("data", Base64.encodeToString(buf, 0, n, Base64.NO_WRAP)).put("mimeType", "audio/pcm;rate=16000"))))
                }
                _orb.value = when { talkingBack -> OrbState.Speaking; micMuted -> OrbState.Idle; else -> OrbState.Listening }
                _loudness.value = if (talkingBack) outLevel else if (micMuted) 0f else (level * 3f).coerceIn(0f, 1f)
            }
        }, "fluento-mic").start()

        Thread({   // Gemini -> speaker
            while (running) {
                val chunk = runCatching { playQueue.poll(200, TimeUnit.MILLISECONDS) }.getOrNull() ?: continue
                outLevel = (rms(chunk, chunk.size) * 3f).coerceIn(0f, 1f)
                val t = track ?: break
                t.write(chunk, 0, chunk.size)
                framesWritten += chunk.size / 2
            }
        }, "fluento-speaker").start()
    }

    private fun routeToSpeaker(on: Boolean) {
        runCatching {
            if (Build.VERSION.SDK_INT >= 31) {
                if (!on) { audioManager.clearCommunicationDevice(); return }
                val devices = audioManager.availableCommunicationDevices
                // Headphones or Bluetooth win; otherwise the loudspeaker, like a speakerphone call.
                val pick = devices.firstOrNull { it.type in setOf(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET) }
                    ?: devices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                pick?.let { audioManager.setCommunicationDevice(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = on && !audioManager.isWiredHeadsetOn
            }
        }
    }

    private fun rms(b: ByteArray, n: Int): Float {
        var sum = 0.0; var count = 0
        var i = 0
        while (i + 1 < n) { val s = ((b[i + 1].toInt() shl 8) or (b[i].toInt() and 0xff)).toShort().toDouble(); sum += s * s; count++; i += 2 }
        return if (count == 0) 0f else (sqrt(sum / count) / 32768.0).toFloat()
    }

    private fun stopAudio() {
        if (!running) return
        running = false
        runCatching { recorder?.stop() }; runCatching { recorder?.release() }; recorder = null
        runCatching { track?.stop() }; runCatching { track?.release() }; track = null
        playQueue.clear()
        routeToSpeaker(false)
        runCatching { audioManager.mode = oldMode }
    }

    suspend fun setMicMuted(muted: Boolean) { micMuted = muted }

    fun dismissCorrection() { _correction.value = null }

    fun end() {
        runCatching { socket?.close(1000, "bye") }
        socket = null
        stopAudio()
        _ended.value = true
    }
}
