package com.example.english

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.content.ContextCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.english.data.Correction
import com.example.english.data.CommonMistakes
import com.example.english.data.Demo
import com.example.english.data.Goal
import com.example.english.data.HelpLanguage
import com.example.english.data.Languages
import com.example.english.data.LearnerSnapshot
import com.example.english.data.Levels
import com.example.english.data.TutorVoiceChoice
import com.example.english.feedback.EnAppFeedback
import com.example.english.feedback.LocalEnFeedback
import com.example.english.feedback.Moment
import com.example.english.theme.EnTheme
import com.example.english.ui.CallScreen
import com.example.english.ui.CallSummary
import com.example.english.ui.CallSummaryScreen
import com.example.english.ui.EnBottomBar
import com.example.english.ui.GoalScreen
import com.example.english.ui.GrammarScreen
import com.example.english.ui.HomeScreen
import com.example.english.ui.JourneyScreen
import com.example.english.ui.LanguageScreen
import com.example.english.ui.PeopleScreen
import com.example.english.ui.PlansScreen
import com.example.english.ui.PracticeHubScreen
import com.example.english.ui.ProfileScreen
import com.example.english.ui.ProgressScreen
import com.example.english.ui.PronunciationScreen
import com.example.english.ui.SpeakingTestScreen
import com.example.english.ui.Tab
import com.example.english.ui.TestResultScreen
import com.example.english.ui.TutorChoiceScreen
import com.example.english.ui.WelcomeScreen
import com.example.english.ui.WordCardScreen
import com.example.english.voice.CallTopics
import com.example.english.voice.LiveTutorSession
import com.example.english.voice.TutorCallRequest
import com.example.english.voice.TutorStart
import com.example.english.voice.TutorTokenClient
import com.example.english.voice.OrbState
import com.example.english.voice.PlacementQuestions
import com.example.english.voice.SpeakingScorer
import com.example.english.voice.SpeechListener
import com.example.english.voice.Turn
import com.example.english.voice.TutorVoice
import com.example.ui.screens.AuthScreen
import com.example.BuildConfig
import com.example.SndmartApp
import com.example.service.PushTokenManager
import com.example.util.SupportConstants
import com.example.english.data.PronunciationWords
import com.example.english.data.WordBank
import com.example.english.theme.En
import com.example.english.voice.MistakeNotebook
import com.example.english.voice.NotebookEntry
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalUriHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Switch for the app's new identity. true = the app opens as the English speaking app and the old
 * Sndmart sections (Stores, Food, Deals, Marketplace, Jobs, Property, Second-hand) are not reachable.
 * Their code stays in the project, so setting this to false brings the old app back unchanged.
 */
object EnglishAppSwitch {
    const val ON = true
    /** Temporary app name, chosen by the owner on 22 Dec. Launcher label is in res/values/strings.xml. */
    const val NAME = "Fluento"
}

/** Learner choices kept on the phone (v1). Backend sync to Supabase comes with the AI tutor backend. */
class LearnerPrefs(context: Context) {
    private val p = context.getSharedPreferences("english_learner", Context.MODE_PRIVATE)
    var onboarded: Boolean get() = p.getBoolean("onboarded", false); set(v) { p.edit().putBoolean("onboarded", v).apply() }
    var language: String? get() = p.getString("language", null); set(v) { p.edit().putString("language", v).apply() }
    var goal: String? get() = p.getString("goal", null); set(v) { p.edit().putString("goal", v).apply() }
    var minutes: Int get() = p.getInt("minutes", 10); set(v) { p.edit().putInt("minutes", v).apply() }
    var tutor: String get() = p.getString("tutor", TutorVoiceChoice.Female.name)!!; set(v) { p.edit().putString("tutor", v).apply() }
    var level: Int get() = p.getInt("level", 0); set(v) { p.edit().putInt("level", v).apply() }
    var step: Int get() = p.getInt("step", 1); set(v) { p.edit().putInt("step", v).apply() }
    var xp: Int get() = p.getInt("xp", 0); set(v) { p.edit().putInt("xp", v).apply() }
    var streak: Int get() = p.getInt("streak", 0); set(v) { p.edit().putInt("streak", v).apply() }
    var calmMotion: Boolean get() = p.getBoolean("calm_motion", false); set(v) { p.edit().putBoolean("calm_motion", v).apply() }
    var lastDay: Long get() = p.getLong("last_day", 0L); set(v) { p.edit().putLong("last_day", v).apply() }
    var freeSecondsUsedToday: Int get() = p.getInt("free_used", 0); set(v) { p.edit().putInt("free_used", v).apply() }

    private fun today() = System.currentTimeMillis() / 86_400_000L

    /** Adds speaking time to today (kept per day for the week chart). */
    fun addSpokenSeconds(seconds: Int) {
        val k = "spoken_${today()}"
        p.edit().putInt(k, p.getInt(k, 0) + seconds.coerceAtLeast(0)).apply()
    }

    /** Minutes spoken on each day of this week, Monday first. */
    fun weekMinutes(): List<Int> {
        val cal = java.util.Calendar.getInstance()
        val dow = (cal.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7   // Monday = 0
        val monday = today() - dow
        return (0 until 7).map { i -> p.getInt("spoken_${monday + i}", 0) / 60 }
    }

    fun markDoneToday(what: String) {
        val k = "done_${today()}"
        p.edit().putStringSet(k, (p.getStringSet(k, emptySet()).orEmpty() + what).toSet()).apply()
    }

    fun doneToday(): Set<String> = p.getStringSet("done_${today()}", emptySet()).orEmpty().toSet()

    fun saveScores(scores: Map<String, Int>) {
        p.edit().putString("last_scores", scores.entries.joinToString(";") { "${it.key}=${it.value}" }).apply()
    }

    fun lastScores(): Map<String, Int> = p.getString("last_scores", null).orEmpty().split(";")
        .mapNotNull { it.split("=").takeIf { kv -> kv.size == 2 }?.let { kv -> kv[1].toIntOrNull()?.let { v -> kv[0] to v } } }
        .toMap(LinkedHashMap())
}

private object R2 { // routes
    const val Welcome = "welcome"; const val Language = "language"; const val Goal = "goal"; const val Test = "test"
    const val Result = "result"; const val Tutor = "tutor"; const val SignIn = "signin"; const val Main = "main"
    const val Call = "call"; const val Summary = "summary"; const val Journey = "journey"; const val Words = "words"
    const val Pron = "pronunciation"; const val Grammar = "grammar"; const val Plans = "plans"; const val Profile = "profile"
}

@Composable
fun EnglishApp(repository: SndmartRepository, sessionManager: UserSessionManager) {
    val context = LocalContext.current
    val prefs = remember { LearnerPrefs(context) }
    val feedback = remember { EnAppFeedback(context) }
    val systemNoAnim = remember {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
    var calmMotion by remember { mutableStateOf(prefs.calmMotion) }
    var soundOn by remember { mutableStateOf(feedback.soundOn) }
    var hapticsOn by remember { mutableStateOf(feedback.hapticsOn) }

    // onboarding state
    var language by remember { mutableStateOf(prefs.language?.let { Languages.byCode(it) }) }
    var goal by remember { mutableStateOf(prefs.goal?.let { g -> Goal.entries.firstOrNull { it.name == g } }) }
    var minutes by remember { mutableIntStateOf(prefs.minutes) }
    var tutor by remember { mutableStateOf(TutorVoiceChoice.valueOf(prefs.tutor)) }
    var estimate by remember { mutableStateOf<SpeakingScorer.Estimate?>(null) }
    var lastSummary by remember { mutableStateOf<CallSummary?>(null) }
    val userName by sessionManager.userName.collectAsState()

    // new day: reset the free minutes
    LaunchedEffect(Unit) {
        val today = System.currentTimeMillis() / 86_400_000L
        if (prefs.lastDay != today) {
            if (prefs.lastDay != 0L && prefs.lastDay < today - 1) prefs.streak = 0
            prefs.freeSecondsUsedToday = 0
        }
    }

    fun learner(): LearnerSnapshot = Demo.learner.copy(
        name = userName?.split(" ")?.firstOrNull()?.takeIf { it.isNotBlank() } ?: "Friend",
        language = language ?: Languages.all.first(),
        level = Levels.all[prefs.level.coerceIn(0, Levels.all.lastIndex)],
        step = prefs.step,
        streakDays = prefs.streak,
        xp = prefs.xp,
        tutor = tutor,
        goal = goal ?: Goal.Daily,
        todayMinutesGoal = minutes,
        todayMinutesDone = (prefs.freeSecondsUsedToday / 60).coerceAtMost(minutes),
        weekMinutes = prefs.weekMinutes(),
        todayDone = prefs.doneToday(),
        scores = prefs.lastScores(),
        freeCallSecondsLeft = (180 - prefs.freeSecondsUsedToday).coerceAtLeast(0)
    )

    CompositionLocalProvider(LocalEnFeedback provides feedback) {
        EnTheme(stillMotion = systemNoAnim || calmMotion) {
            val nav = rememberNavController()
            NavHost(
                nav, startDestination = if (prefs.onboarded) R2.Main else R2.Welcome, modifier = Modifier.fillMaxSize(),
                enterTransition = { fadeIn(tween(260)) }, exitTransition = { fadeOut(tween(180)) }
            ) {
                composable(R2.Welcome) {
                    WelcomeScreen(onStart = { nav.navigate(R2.Language) }, onHaveAccount = { nav.navigate(R2.SignIn) })
                }
                composable(R2.Language) {
                    LanguageScreen(language, { language = it; prefs.language = it.code }, { nav.navigate(R2.Goal) }, { nav.popBackStack() })
                }
                composable(R2.Goal) {
                    GoalScreen(goal, minutes, { goal = it; prefs.goal = it.name }, { minutes = it; prefs.minutes = it }, { nav.navigate(R2.Test) }, { nav.popBackStack() })
                }
                composable(R2.Test) {
                    PlacementTestRoute(language ?: Languages.all.first(), tutor, onDone = { e ->
                        estimate = e; prefs.level = e.levelIndex; prefs.step = e.step
                        nav.navigate(R2.Result) { popUpTo(R2.Goal) }
                    }, onBack = { nav.popBackStack() })
                }
                composable(R2.Result) {
                    val reveal = remember { Animatable(0f) }
                    val view = LocalView.current
                    LaunchedEffect(Unit) { feedback.play(Moment.LevelUp, view); reveal.animateTo(1f, tween(2200)) }
                    TestResultScreen(estimate ?: SpeakingScorer.Estimate(0, 1, 20, 20, 20, 20), language ?: Languages.all.first(), reveal.value) { nav.navigate(R2.Tutor) }
                }
                composable(R2.Tutor) {
                    var playing by remember { mutableStateOf<TutorVoiceChoice?>(null) }
                    val voices = remember { mutableStateOf<TutorVoice?>(null) }
                    DisposableEffect(Unit) { onDispose { voices.value?.shutdown() } }
                    TutorChoiceScreen(
                        tutor, playing,
                        onChoose = { tutor = it; prefs.tutor = it.name },
                        onPlay = { t ->
                            voices.value?.shutdown()
                            val v = TutorVoice(context, t == TutorVoiceChoice.Female); voices.value = v
                            playing = t
                            // TTS needs a moment to start the first time
                            v.say(t.line) { playing = null }
                        },
                        onNext = {
                            prefs.onboarded = true
                            if (sessionManager.isLoggedIn.value) nav.navigate(R2.Main) { popUpTo(0) } else nav.navigate(R2.SignIn)
                        },
                        onBack = { nav.popBackStack() }
                    )
                }
                composable(R2.SignIn) {
                    // Same phone OTP login as before (Supabase Auth), so existing customers keep their account.
                    AuthScreen(
                        repository = repository, sessionManager = sessionManager,
                        onNavigateToHome = { prefs.onboarded = true; nav.navigate(R2.Main) { popUpTo(0) } },
                        onNavigateToCityOnboarding = { prefs.onboarded = true; nav.navigate(R2.Main) { popUpTo(0) } },
                        onBack = { nav.popBackStack() }, canGoBack = true,
                        brandName = EnglishAppSwitch.NAME
                    )
                }
                composable(R2.Main) { MainTabs(nav, learner(), prefs, accessToken = { sessionManager.getAccessToken() }) }
                composable(R2.Call) {
                    CallRoute(
                        learner(), prefs, accessToken = { sessionManager.getAccessToken() },
                        onEnd = { s -> lastSummary = s; nav.navigate(R2.Summary) { popUpTo(R2.Main) } },
                        onNoMinutes = { nav.navigate(R2.Plans) { popUpTo(R2.Main) } }
                    )
                }
                composable(R2.Summary) {
                    val reveal = remember { Animatable(0f) }
                    val view = LocalView.current
                    LaunchedEffect(Unit) { feedback.play(Moment.Complete, view); reveal.animateTo(1f, tween(1600)) }
                    val s = lastSummary ?: CallSummary(0, 0, 0, 0, emptyMap(), emptyList(), emptyList(), 0)
                    CallSummaryScreen(s, language ?: Languages.all.first(), reveal.value, onPracticeMistakes = { nav.navigate(R2.Grammar) }, onDone = { nav.popBackStack(R2.Main, false) })
                }
                composable(R2.Journey) { JourneyScreen(learner()) { nav.popBackStack() } }
                composable(R2.Words) {
                    val words = remember { WordBank.today() }
                    var i by remember { mutableIntStateOf(0) }
                    var flipped by remember { mutableStateOf(false) }
                    val l = language ?: Languages.all.first()
                    val w = words[i]
                    fun next() { if (i + 1 >= words.size) { prefs.markDoneToday("words"); nav.popBackStack() } else { i++; flipped = false } }
                    WordCardScreen(w.word, w.meanings[l.code] ?: "", w.example, l, flipped, i, words.size,
                        onFlip = { flipped = !flipped }, onKnow = { next() }, onPractise = { next() }, onBack = { nav.popBackStack() })
                }
                composable(R2.Pron) { PronunciationRoute(tutor, onDone = { prefs.markDoneToday("pronunciation"); nav.popBackStack() }, onBack = { nav.popBackStack() }) }
                composable(R2.Grammar) {
                    val l = language ?: Languages.all.first()
                    LaunchedEffect(Unit) { prefs.markDoneToday("grammar") }
                    GrammarScreen("“I have” or “I am having”?", grammarExplain(l), l, Demo.corrections.take(2), onPractise = { nav.navigate(R2.Call) }, onBack = { nav.popBackStack() })
                }
                composable(R2.Plans) { PlansScreen(onBack = { nav.popBackStack() }) }
                composable(R2.Profile) {
                    val scope = rememberCoroutineScope()
                    val uri = LocalUriHandler.current
                    val loggedIn by sessionManager.isLoggedIn.collectAsState()
                    var confirmDelete by remember { mutableStateOf(false) }
                    var deleting by remember { mutableStateOf(false) }
                    var deleteError by remember { mutableStateOf<String?>(null) }
                    fun signedOut() {
                        PushTokenManager.forgetRegistration(SndmartApp.instance)
                        sessionManager.logout()
                        nav.navigate(R2.Welcome) { popUpTo(0) }
                    }
                    ProfileScreen(
                        learner(), soundOn, hapticsOn, calmMotion,
                        onSound = { soundOn = it; feedback.soundOn = it },
                        onHaptics = { hapticsOn = it; feedback.hapticsOn = it },
                        onCalmMotion = { calmMotion = it; prefs.calmMotion = it },
                        onLanguage = { nav.navigate(R2.Language) }, onTutor = { nav.navigate(R2.Tutor) },
                        onBack = { nav.popBackStack() },
                        loggedIn = loggedIn,
                        onPrivacy = { runCatching { uri.openUri(SupportConstants.PRIVACY_URL) } },
                        onTerms = { runCatching { uri.openUri(SupportConstants.TERMS_URL) } },
                        onSignIn = { nav.navigate(R2.SignIn) },
                        onLogout = { scope.launch { runCatching { repository.signOut() }; signedOut() } },
                        onDeleteAccount = { deleteError = null; confirmDelete = true },
                        version = BuildConfig.VERSION_NAME
                    )
                    if (confirmDelete) {
                        AlertDialog(
                            onDismissRequest = { if (!deleting) confirmDelete = false },
                            title = { Text("Delete your account?") },
                            text = {
                                Text(
                                    deleteError ?: "Your login, your progress and your saved mistakes and call records are removed. This can't be undone."
                                )
                            },
                            confirmButton = {
                                TextButton(enabled = !deleting, onClick = {
                                    deleting = true
                                    scope.launch {
                                        val r = repository.deleteMyAccount()
                                        deleting = false
                                        if (r.isSuccess) {
                                            confirmDelete = false
                                            context.getSharedPreferences("english_learner", Context.MODE_PRIVATE).edit().clear().apply()
                                            signedOut()
                                        } else deleteError = r.exceptionOrNull()?.message ?: "Couldn't delete right now. Please try again."
                                    }
                                }) { Text(if (deleting) "Deleting…" else "Delete", color = En.Coral) }
                            },
                            dismissButton = { TextButton(enabled = !deleting, onClick = { confirmDelete = false }) { Text("Keep my account") } }
                        )
                    }
                }
            }
        }
    }
}

/** Grammar explanation in the learner's language (v1 has the "have" lesson; native speakers to review). */
fun grammarExplain(l: HelpLanguage): String = when (l.code) {
    "kn-IN" -> "ನಮ್ಮ ಬಳಿ ಇರುವ ವಸ್ತು ಅಥವಾ ಕುಟುಂಬದ ಬಗ್ಗೆ ಹೇಳುವಾಗ \"I have\" ಬಳಸಿ. \"I am having\" ಊಟ ಅಥವಾ ಸಮಯದಂತಹ ಕೆಲಸಗಳಿಗೆ ಮಾತ್ರ: \"I am having lunch\"."
    "hi-IN" -> "अपनी चीज़ या परिवार के बारे में बोलते समय \"I have\" कहिए। \"I am having\" सिर्फ़ खाने या समय जैसे काम के लिए: \"I am having lunch\"।"
    "ta-IN" -> "நம்மிடம் உள்ள பொருள் அல்லது குடும்பம் பற்றிச் சொல்லும்போது \"I have\" சொல்லுங்கள். \"I am having\" சாப்பாடு போன்ற செயல்களுக்கு மட்டும்: \"I am having lunch\"."
    "te-IN" -> "మన దగ్గర ఉన్న వస్తువు లేదా కుటుంబం గురించి చెప్పేటప్పుడు \"I have\" అనండి. \"I am having\" భోజనం లాంటి పనులకు మాత్రమే: \"I am having lunch\"."
    "ml-IN" -> "നമ്മുടെ കൈവശമുള്ള സാധനമോ കുടുംബമോ പറയുമ്പോൾ \"I have\" പറയൂ. \"I am having\" ഭക്ഷണം പോലുള്ള കാര്യങ്ങൾക്ക് മാത്രം: \"I am having lunch\"."
    else -> "Use \"I have\" for things you own and family. Use \"I am having\" only for actions like meals: \"I am having lunch\"."
}

@Composable
private fun MainTabs(nav: NavHostController, learner: LearnerSnapshot, prefs: LearnerPrefs, accessToken: () -> String?) {
    var tab by remember { mutableStateOf(Tab.Home) }
    var notebook by remember { mutableStateOf<List<NotebookEntry>?>(emptyList()) }
    LaunchedEffect(tab) { if (tab == Tab.Practice) notebook = MistakeNotebook.open(accessToken()) }
    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.Home -> HomeScreen(
                    learner, onCall = { nav.navigate(R2.Call) }, onOpenJourney = { nav.navigate(R2.Journey) },
                    onOpenPractice = { k -> nav.navigate(practiceRoute(k)) }, onProfile = { nav.navigate(R2.Profile) }, onPlans = { nav.navigate(R2.Plans) }
                )
                Tab.Practice -> PracticeHubScreen(learner, notebook) { k -> nav.navigate(practiceRoute(k)) }
                Tab.People -> PeopleScreen(learner, onTalkToTutor = { nav.navigate(R2.Call) })
                Tab.Progress -> ProgressScreen(learner) { nav.navigate(R2.Journey) }
            }
        }
        EnBottomBar(tab) { tab = it }
    }
}

private fun practiceRoute(key: String) = when (key) {
    "words" -> R2.Words
    "pronunciation", "shadowing" -> R2.Pron
    "grammar" -> R2.Grammar
    else -> R2.Call   // roleplay and interview run as AI calls with that topic
}

private fun hasMic(context: Context) = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Drives the placement test with on-phone speech. The real AI test swaps in behind the same screen. */
@Composable
private fun PlacementTestRoute(language: HelpLanguage, tutor: TutorVoiceChoice, onDone: (SpeakingScorer.Estimate) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val voice = remember { TutorVoice(context, tutor == TutorVoiceChoice.Female) }
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown(); ears.destroy() } }

    var index by remember { mutableIntStateOf(0) }
    var orb by remember { mutableStateOf(OrbState.Idle) }
    var loud by remember { mutableStateOf(0f) }
    var caption by remember { mutableStateOf("") }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val answers = remember { mutableStateListOf<String>() }
    var spokenMs by remember { mutableStateOf(0L) }
    var listenStart by remember { mutableStateOf(0L) }

    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }

    fun ask() {
        orb = OrbState.Speaking; caption = ""
        voice.say(PlacementQuestions.list[index]) { orb = OrbState.Idle }
    }
    LaunchedEffect(index) { delay(500); ask() }

    fun next(answer: String) {
        answers += answer
        if (index + 1 >= PlacementQuestions.list.size) onDone(SpeakingScorer.estimate(answers, (spokenMs / 1000).toInt()))
        else { feedback.play(Moment.Correct, view); index++ }
    }

    SpeakingTestScreen(
        questionIndex = index, question = PlacementQuestions.list[index], orb = orb, loudness = loud, caption = caption,
        language = language, micAllowed = micAllowed,
        onMic = {
            if (orb == OrbState.Listening) { ears.stop(); return@SpeakingTestScreen }
            voice.stop()
            orb = OrbState.Listening; listenStart = System.currentTimeMillis()
            ears.listen(onLevel = { loud = it }, onPartial = { caption = it }, onFinal = { text ->
                spokenMs += System.currentTimeMillis() - listenStart
                loud = 0f; orb = OrbState.Thinking; caption = text
                next(text)
            })
        },
        onAllowMic = { askMic.launch(Manifest.permission.RECORD_AUDIO) },
        onBeginner = { onDone(SpeakingScorer.Estimate(0, 1, 15, 15, 10, 25)) },
        onBack = onBack
    )
}

/** Five hard words, checked with the phone's speech recogniser (works offline on most phones). */
@Composable
private fun PronunciationRoute(tutor: TutorVoiceChoice, onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val voice = remember { TutorVoice(context, tutor == TutorVoiceChoice.Female) }
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown(); ears.destroy() } }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }
    val items = PronunciationWords.all
    var i by remember { mutableIntStateOf(0) }
    var listening by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf<String?>(null) }
    var clear by remember { mutableStateOf<Boolean?>(null) }
    val item = items[i]
    PronunciationScreen(
        item, i, items.size, listening, heard, clear,
        onHear = { voice.say(item.word) {} },
        onMic = {
            if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@PronunciationScreen }
            if (listening) { ears.stop(); return@PronunciationScreen }
            voice.stop(); listening = true; heard = null; clear = null
            ears.listen(onLevel = {}, onPartial = {}, onFinal = { text ->
                listening = false
                heard = text
                val ok = text.lowercase().split(Regex("[^a-z]+")).any { it == item.word }
                clear = ok
                feedback.play(if (ok) Moment.Correct else Moment.TryAgain, view)
            })
        },
        onNext = { if (i + 1 >= items.size) onDone() else { i++; heard = null; clear = null } },
        onBack = onBack
    )
}

private enum class CallMode { Checking, Live, Practice }
private const val TUTOR_JOIN_TIMEOUT_MS = 15_000L

/**
 * Starts a real AI tutor call (LiveKit room + Sarvam voice agent) when the learner is logged in and the
 * tutor is switched on. Otherwise it falls back to the on-phone practice call, so the button always works.
 */
@Composable
private fun CallRoute(learner: LearnerSnapshot, prefs: LearnerPrefs, accessToken: () -> String?, onEnd: (CallSummary) -> Unit, onNoMinutes: () -> Unit) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(CallMode.Checking) }
    var ready by remember { mutableStateOf<TutorStart.Ready?>(null) }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it; if (!it) mode = CallMode.Practice }
    LaunchedEffect(micAllowed) {
        if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@LaunchedEffect }
        val req = TutorCallRequest(
            name = learner.name, helpLanguage = learner.language.code, level = learner.level.number, step = learner.step,
            goal = learner.goal.name, tutor = if (learner.tutor == TutorVoiceChoice.Male) "male" else "female"
        )
        when (val r = TutorTokenClient.start(accessToken(), req)) {
            is TutorStart.Ready -> { ready = r; mode = CallMode.Live }
            TutorStart.NoMinutes -> onNoMinutes()
            is TutorStart.Unavailable -> mode = CallMode.Practice
        }
    }
    when (mode) {
        CallMode.Checking -> CallScreen(
            learner.tutor, learner.language, learner.freeCallSecondsLeft, OrbState.Thinking, 0f,
            listOf(Turn(true, "Connecting to ${learner.tutor.tutorName}…")), "", null, null, true,
            {}, {}, {}, {}, { onEnd(CallSummary(0, 0, 0, 0, emptyMap(), emptyList(), emptyList(), 0)) }
        )
        CallMode.Live -> LiveCallRoute(learner, prefs, ready!!, onEnd)
        CallMode.Practice -> ScriptedCallRoute(learner, prefs, onEnd)
    }
}

@Composable
private fun LiveCallRoute(learner: LearnerSnapshot, prefs: LearnerPrefs, ready: TutorStart.Ready, onEnd: (CallSummary) -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val scope = rememberCoroutineScope()
    val session = remember { LiveTutorSession(context, scope) }
    val orb by session.orb.collectAsState()
    val loud by session.loudness.collectAsState()
    val turns by session.turns.collectAsState()
    val live by session.liveCaption.collectAsState()
    val correction by session.correction.collectAsState()
    val ended by session.ended.collectAsState()
    var seconds by remember { mutableIntStateOf(ready.seconds) }
    var muted by remember { mutableStateOf(false) }
    var captions by remember { mutableStateOf(true) }
    var hint by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var noTutor by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var finished by remember { mutableStateOf(false) }
    val agentJoined by session.agentJoined.collectAsState()

    fun finish() {
        if (finished) return
        finished = true
        session.end()
        feedback.play(Moment.CallEnd, view)
        val spent = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
        prefs.freeSecondsUsedToday = prefs.freeSecondsUsedToday + spent
        val said = turns.filter { !it.fromTutor }.map { it.text }
        val words = said.sumOf { it.split(" ").count { w -> w.isNotBlank() } }
        val est = SpeakingScorer.estimate(said, (spent / 2).coerceAtLeast(1))
        prefs.addSpokenSeconds(spent)
        if (spent > 30) prefs.markDoneToday("call")
        if (said.isNotEmpty()) prefs.saveScores(linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity))
        val xp = 10 + words / 2
        prefs.xp = prefs.xp + xp
        prefs.lastDay = System.currentTimeMillis() / 86_400_000L
        if (spent > 30) prefs.streak = prefs.streak + 1
        onEnd(CallSummary(spent / 60, spent % 60, words, 0,
            linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity),
            session.corrections.toList(), emptyList(), xp))
    }

    LaunchedEffect(Unit) {
        runCatching { session.connect(ready.url, ready.token) }
            .onSuccess { feedback.play(Moment.CallConnect, view) }
            .onFailure { failed = true }
    }
    // The tutor normally joins in 2-5 seconds. If it doesn't come, leave quietly and practise on the phone.
    LaunchedEffect(Unit) {
        delay(TUTOR_JOIN_TIMEOUT_MS)
        if (!session.agentJoined.value && !finished) { finished = true; noTutor = true; session.end() }
    }
    LaunchedEffect(agentJoined) {
        if (!agentJoined) return@LaunchedEffect
        startedAt = System.currentTimeMillis()
        while (seconds > 0) { delay(1000); seconds-- }
    }
    LaunchedEffect(correction) { if (correction != null) { feedback.play(Moment.Pop, view); delay(9000); session.dismissCorrection() } }
    LaunchedEffect(ended) { if (ended && !finished) finish() }
    DisposableEffect(Unit) { onDispose { if (!finished) session.end() } }

    if (failed || noTutor) { ScriptedCallRoute(learner, prefs, onEnd, "Tutor not available · practice on this phone"); return }

    CallScreen(
        tutor = learner.tutor, language = learner.language, secondsLeft = seconds, orb = if (muted) OrbState.Idle else orb, loudness = loud,
        lastTurns = turns, liveCaption = live, correction = correction, hint = hint, captionsOn = captions,
        onMic = { muted = !muted; scope.launch { session.setMicMuted(muted) } },
        onHint = { hint = when (learner.goal) { Goal.Interview -> "I am a hard-working person. For example…"; else -> "I usually… / Last week I…" } },
        onHelp = { hint = learner.language.stuckHint },
        onToggleCaptions = { captions = !captions },
        onEnd = { finish() },
        modeLabel = when { muted -> "Mic paused"; !agentJoined -> "Connecting to ${learner.tutor.tutorName}…"; else -> null }
    )
}

/** On-phone practice call (no internet or tutor not switched on): Android voice + speech recognition, scripted topics. */
@Composable
private fun ScriptedCallRoute(
    learner: LearnerSnapshot, prefs: LearnerPrefs, onEnd: (CallSummary) -> Unit,
    label: String = "Practice mode · on this phone"
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val scope = rememberCoroutineScope()
    val voice = remember { TutorVoice(context, learner.tutor == TutorVoiceChoice.Female) }
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown(); ears.destroy() } }

    val topics = remember { CallTopics.forGoal(learner.goal) }
    var topic by remember { mutableIntStateOf(0) }
    var orb by remember { mutableStateOf(OrbState.Idle) }
    var loud by remember { mutableStateOf(0f) }
    var live by remember { mutableStateOf("") }
    val turns = remember { mutableStateListOf<Turn>() }
    val found = remember { mutableStateListOf<Correction>() }
    var correction by remember { mutableStateOf<Correction?>(null) }
    var hint by remember { mutableStateOf<String?>(null) }
    var captions by remember { mutableStateOf(true) }
    var seconds by remember { mutableIntStateOf(learner.freeCallSecondsLeft.coerceAtLeast(60)) }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }
    val startedAt = remember { System.currentTimeMillis() }

    var ended by remember { mutableStateOf(false) }
    fun finish() {
        if (ended) return
        ended = true
        voice.stop(); ears.stop()
        feedback.play(Moment.CallEnd, view)
        val spent = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
        prefs.freeSecondsUsedToday = prefs.freeSecondsUsedToday + spent
        val words = turns.filter { !it.fromTutor }.sumOf { it.text.split(" ").count { w -> w.isNotBlank() } }
        val est = SpeakingScorer.estimate(turns.filter { !it.fromTutor }.map { it.text }, spent / 2)
        prefs.addSpokenSeconds(spent)
        if (spent > 30) prefs.markDoneToday("call")
        if (words > 0) prefs.saveScores(linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity))
        val xp = 10 + words / 2
        prefs.xp = prefs.xp + xp
        prefs.lastDay = System.currentTimeMillis() / 86_400_000L
        if (prefs.streak == 0 || spent > 30) prefs.streak = prefs.streak.coerceAtLeast(0) + 1
        onEnd(
            CallSummary(spent / 60, spent % 60, words, 0,
                linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity),
                found.toList(), emptyList(), xp)
        )
    }

    fun tutorSays(text: String) {
        turns += Turn(true, text); orb = OrbState.Speaking
        voice.say(text) { orb = OrbState.Idle }
    }

    LaunchedEffect(Unit) {
        feedback.play(Moment.CallConnect, view)
        delay(700)
        tutorSays(topics[0])
    }
    LaunchedEffect(Unit) {
        while (seconds > 0) { delay(1000); seconds-- }
        finish()
    }

    CallScreen(
        tutor = learner.tutor, language = learner.language, secondsLeft = seconds, orb = orb, loudness = loud,
        lastTurns = turns, liveCaption = live, correction = correction, hint = hint, captionsOn = captions,
        onMic = {
            if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@CallScreen }
            if (orb == OrbState.Listening) { ears.stop(); return@CallScreen }
            voice.stop(); correction = null; hint = null
            orb = OrbState.Listening
            ears.listen(onLevel = { loud = it }, onPartial = { live = it }, onFinal = { said ->
                loud = 0f; live = ""
                if (said.isBlank()) { orb = OrbState.Idle; hint = "I think… / In my opinion…"; return@listen }
                turns += Turn(false, said)
                orb = OrbState.Thinking
                val c = CommonMistakes.find(said).firstOrNull()
                scope.launch {
                    delay(600)
                    if (c != null) { found += c; correction = c; feedback.play(Moment.Pop, view) } else feedback.play(Moment.Correct, view)
                    topic = (topic + 1) % topics.size
                    val praise = if (c == null) listOf("Nice!", "Good answer.", "I like that.").random() else "Good try."
                    tutorSays("$praise ${topics[topic]}")
                }
            })
        },
        onHint = { hint = when (learner.goal) { Goal.Interview -> "I am a hard-working person. For example…"; else -> "I usually… / Last week I…" } },
        onHelp = { hint = learner.language.stuckHint },
        onToggleCaptions = { captions = !captions },
        onEnd = { finish() },
        modeLabel = label
    )
}
