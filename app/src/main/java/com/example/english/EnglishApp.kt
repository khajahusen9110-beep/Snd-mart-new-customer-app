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
import androidx.compose.runtime.SideEffect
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
import com.example.english.data.Roadmap
import com.example.english.data.RoadmapPlanner
import com.example.english.data.Interview
import com.example.english.data.InterviewScore
import com.example.english.data.MistakeLesson
import com.example.english.data.Scenario
import com.example.english.ui.InterviewResultScreen
import com.example.english.ui.FinalResultScreen
import com.example.english.ui.MakePlanCard
import com.example.english.ui.RoadmapHomeCard
import com.example.english.ui.RoadmapRevealScreen
import com.example.english.ui.RoadmapScreen
import com.example.english.ui.TodayLessonScreen
import com.example.english.ui.lessonStepDone
import com.example.english.ui.InterviewSetupScreen
import com.example.english.ui.MistakeLessonItem
import com.example.english.ui.MistakeLessonScreen
import com.example.english.ui.RoleplayBriefScreen
import com.example.english.ui.RoleplayPickerScreen
import com.example.english.voice.DailyReminder
import com.example.english.voice.MemoryNote
import com.example.english.voice.TutorMemory
import com.example.english.voice.LiveCallClient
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
import com.example.english.data.DailyMission
import com.example.english.data.DemoStudy
import com.example.english.data.QuizQuestion
import com.example.english.data.ReadAloud
import com.example.english.data.Study
import com.example.english.data.StudyKind
import com.example.english.data.StudyStatus
import com.example.english.data.TopicTalk
import com.example.english.ui.LearnHubScreen
import com.example.english.ui.LessonTab
import com.example.english.ui.QuizDoneScreen
import com.example.english.ui.QuizScreen
import com.example.english.ui.ReadAloudScreen
import com.example.english.ui.StudyLessonScreen
import com.example.english.ui.StudyLinkScreen
import com.example.english.ui.StudyReadingScreen
import com.example.english.ui.TalkReportScreen
import com.example.english.ui.TopicTalkScreen
import com.example.english.voice.StudyClient
import com.example.english.voice.StudyStart
import com.example.english.voice.TutorCallService
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.platform.LocalClipboardManager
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
        val avg = scores.values.takeIf { it.isNotEmpty() }?.average()?.toInt()
        p.edit().putString("last_scores", scores.entries.joinToString(";") { "${it.key}=${it.value}" })
            .apply { if (avg != null) putInt("day_score_${today()}", avg) }   // for the roadmap's daily check
            .apply()
    }

    /** Personal roadmap (made after the starting test, checked every day). */
    var roadmap: Roadmap?
        get() = Roadmap.fromJson(p.getString("roadmap", null))
        set(v) { p.edit().putString("roadmap", v?.toJson()).apply() }

    fun todayDay() = today()

    fun dayScores(from: Long): Map<Long, Int> = (from..today()).mapNotNull { d ->
        p.getInt("day_score_$d", -1).takeIf { it >= 0 }?.let { d to it }
    }.toMap()

    fun practisedDays(from: Long): Set<Long> = (from..today()).filter { d -> p.getStringSet("done_$d", emptySet()).orEmpty().isNotEmpty() }.toSet()

    /** The daily check's note per day, newest first, for the roadmap screen. */
    fun saveCheck(day: Long, note: String, progress: Int) { p.edit().putString("check_$day", "$progress|$note").putLong("check_day", day).apply() }
    val lastCheckDay: Long get() = p.getLong("check_day", 0L)
    fun checks(from: Long, count: Int = 7): List<Triple<Long, Int, String>> = (today() downTo from).asSequence().mapNotNull { d ->
        p.getString("check_$d", null)?.split("|", limit = 2)?.takeIf { it.size == 2 }?.let { Triple(d, it[0].toIntOrNull() ?: 0, it[1]) }
    }.take(count).toList()

    fun lastScores(): Map<String, Int> = p.getString("last_scores", null).orEmpty().split(";")
        .mapNotNull { it.split("=").takeIf { kv -> kv.size == 2 }?.let { kv -> kv[1].toIntOrNull()?.let { v -> kv[0] to v } } }
        .toMap(LinkedHashMap())
}

private object R2 { // routes
    const val Welcome = "welcome"; const val Language = "language"; const val Goal = "goal"; const val Test = "test"
    const val Result = "result"; const val Tutor = "tutor"; const val SignIn = "signin"; const val Main = "main"
    const val Call = "call"; const val Summary = "summary"; const val Journey = "journey"; const val Words = "words"
    const val Pron = "pronunciation"; const val Grammar = "grammar"; const val Plans = "plans"; const val Profile = "profile"
    const val StudyLink = "study_link"; const val StudyReading = "study_reading"; const val StudyLesson = "study_lesson"
    const val Quiz = "quiz"; const val QuizDone = "quiz_done"; const val StudyCall = "study_call"
    const val ReadAloud = "read_aloud"; const val Talk60 = "talk60"; const val TalkReport = "talk_report"
    const val Roleplay = "roleplay"; const val RoleplayBrief = "roleplay_brief"; const val RoleplayCall = "roleplay_call"
    const val Interview = "interview"; const val InterviewCall = "interview_call"; const val InterviewResult = "interview_result"
    const val Mistakes = "mistakes"
    const val RoadmapReveal = "roadmap_reveal"; const val TodayLesson = "today_lesson"; const val Roadmap = "roadmap"
    const val FinalResult = "final_result"
}

/** Why the speaking test is running: first time, making a plan later, or the plan's final test. */
private enum class TestPurpose { Start, Plan, Final }

private fun scoresOf(e: SpeakingScorer.Estimate): Map<String, Int> =
    linkedMapOf("Fluency" to e.fluency, "Grammar" to e.grammar, "Words" to e.words, "Clarity" to e.clarity)

/** A quiz in progress: a study's quiz or the daily word quiz. */
private data class ActiveQuiz(val title: String, val questions: List<QuizQuestion>, val studyId: String?, val mission: Boolean)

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
    val studies = remember { mutableStateMapOf<String, Study>() }     // id -> study, for the lesson and call screens
    var readingId by remember { mutableStateOf<String?>(null) }
    var readingKind by remember { mutableStateOf(StudyKind.Pdf) }
    var readingTitle by remember { mutableStateOf("") }
    var openStudyId by remember { mutableStateOf<String?>(null) }
    var quiz by remember { mutableStateOf<ActiveQuiz?>(null) }
    var quizScore by remember { mutableIntStateOf(0) }
    var talkReport by remember { mutableStateOf<Pair<String, TopicTalk.Report>?>(null) }
    var scenario by remember { mutableStateOf<Scenario?>(null) }
    var interviewRole by remember { mutableStateOf(Interview.roles.first()) }
    var interviewJd by remember { mutableStateOf("") }
    var interviewScore by remember { mutableStateOf<InterviewScore?>(null) }
    var testPurpose by remember { mutableStateOf(TestPurpose.Start) }
    var roadmap by remember { mutableStateOf(prefs.roadmap) }
    var comparison by remember { mutableStateOf<RoadmapPlanner.Comparison?>(null) }
    // Daily check: once a day, measure progress and move the finish date if needed.
    val evaluation = roadmap?.let { r ->
        RoadmapPlanner.evaluate(r, prefs.todayDay(), prefs.dayScores(r.startDay), prefs.practisedDays(r.startDay))
    }
    LaunchedEffect(roadmap?.startDay) {
        val r = roadmap ?: return@LaunchedEffect
        val today = prefs.todayDay()
        if (prefs.lastCheckDay == today) return@LaunchedEffect
        val e = RoadmapPlanner.evaluate(r, today, prefs.dayScores(r.startDay), prefs.practisedDays(r.startDay))
        prefs.saveCheck(today, e.note, e.progress)
        if (e.newEndDay != r.endDay) { val nr = r.copy(endDay = e.newEndDay); prefs.roadmap = nr; roadmap = nr }
    }
    val appScope = rememberCoroutineScope()
    val userName by sessionManager.userName.collectAsState()

    // daily practice reminder (phone alarm, no server)
    LaunchedEffect(Unit) { DailyReminder.schedule(context) }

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
                        estimate = e; prefs.level = maxOf(e.levelIndex, if (testPurpose == TestPurpose.Final) prefs.level else 0); prefs.step = e.step
                        val today = prefs.todayDay()
                        val r = roadmap
                        if (testPurpose == TestPurpose.Final && r != null) {
                            val nr = r.copy(finalScores = scoresOf(e), finalDay = today)
                            prefs.roadmap = nr; roadmap = nr; prefs.saveScores(scoresOf(e))
                            comparison = RoadmapPlanner.Comparison(r.startScores, scoresOf(e), r.startLevel, e.levelIndex, (today - r.startDay).toInt())
                            nav.navigate(R2.FinalResult) { popUpTo(R2.Main) }
                        } else {
                            val nr = RoadmapPlanner.create(goal ?: Goal.Daily, scoresOf(e), e.levelIndex, minutes, today)
                            prefs.roadmap = nr; roadmap = nr; prefs.saveScores(scoresOf(e))
                            nav.navigate(R2.Result) { if (testPurpose == TestPurpose.Start) popUpTo(R2.Goal) else popUpTo(R2.Main) }
                        }
                    }, onBack = { nav.popBackStack() })
                }
                composable(R2.Result) {
                    val reveal = remember { Animatable(0f) }
                    val view = LocalView.current
                    LaunchedEffect(Unit) { feedback.play(Moment.LevelUp, view); reveal.animateTo(1f, tween(2200)) }
                    TestResultScreen(estimate ?: SpeakingScorer.Estimate(0, 1, 20, 20, 20, 20), language ?: Languages.all.first(), reveal.value) { nav.navigate(R2.RoadmapReveal) }
                }
                composable(R2.RoadmapReveal) {
                    val r = roadmap
                    if (r == null) { LaunchedEffect(Unit) { nav.navigate(R2.Tutor) }; return@composable }
                    val reveal = remember { Animatable(0f) }
                    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(1400)) }
                    RoadmapRevealScreen(r, reveal.value, onStart = {
                        if (testPurpose == TestPurpose.Start) nav.navigate(R2.Tutor)
                        else nav.navigate(R2.Main) { popUpTo(R2.Main) { inclusive = true } }
                    })
                }
                composable(R2.TodayLesson) {
                    val r = roadmap
                    if (r == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    var open by remember { mutableIntStateOf(0) }
                    LaunchedEffect(Unit) { open = MistakeNotebook.open(sessionManager.getAccessToken())?.size ?: 0 }
                    val lesson = remember(open) { RoadmapPlanner.todayLesson(r, prefs.lastScores(), open, prefs.level) }
                    val done = prefs.doneToday()
                    LaunchedEffect(done) {
                        if ("lesson" !in done && lesson.steps.all { lessonStepDone(it.route, done) }) {
                            prefs.markDoneToday("lesson"); prefs.xp = prefs.xp + 20; feedback.play(Moment.Complete, null)
                        }
                    }
                    TodayLessonScreen(prefs.todayDay(), lesson, done, onStep = { route ->
                        if (route == "quiz") {
                            val l = language ?: Languages.all.first()
                            quiz = ActiveQuiz("Word quiz", DailyMission.wordQuiz(l.code), null, mission = true); quizScore = 0
                            nav.navigate(R2.Quiz)
                        } else nav.navigate(practiceRoute(route))
                    }, onBack = { nav.popBackStack() })
                }
                composable(R2.Roadmap) {
                    val r = roadmap; val e = evaluation
                    if (r == null || e == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    RoadmapScreen(r, e, prefs.lastScores(), prefs.checks(r.startDay), RoadmapPlanner.finalUnlocked(r, e, prefs.todayDay()),
                        onFinal = { testPurpose = TestPurpose.Final; nav.navigate(R2.Test) }, onBack = { nav.popBackStack() })
                }
                composable(R2.FinalResult) {
                    val c = comparison
                    if (c == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    val reveal = remember { Animatable(0f) }
                    val view = LocalView.current
                    LaunchedEffect(Unit) { feedback.play(Moment.LevelUp, view); reveal.animateTo(1f, tween(1800)) }
                    FinalResultScreen(c, reveal.value,
                        onNewTarget = {
                            val nr = RoadmapPlanner.create(goal ?: Goal.Daily, c.after, c.afterLevel, minutes, prefs.todayDay())
                            prefs.roadmap = nr; roadmap = nr; testPurpose = TestPurpose.Plan
                            nav.navigate(R2.RoadmapReveal) { popUpTo(R2.Main) }
                        },
                        onDone = { nav.popBackStack(R2.Main, false) })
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
                            DailyReminder.schedule(context)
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
                composable(R2.Main) {
                    MainTabs(
                        nav, learner(), prefs, accessToken = { sessionManager.getAccessToken() },
                        roadmap = roadmap, evaluation = evaluation,
                        onMakePlan = { testPurpose = TestPurpose.Plan; nav.navigate(R2.Test) },
                        onStudyStarted = { id, kind, title -> readingId = id; readingKind = kind; readingTitle = title; nav.navigate(R2.StudyReading) },
                        onOpenStudy = { st ->
                            when (st.status) {
                                StudyStatus.Ready -> {
                                    if (st.id.startsWith("demo")) { studies[st.id] = st; openStudyId = st.id; nav.navigate(R2.StudyLesson) }
                                    else appScope.launch {
                                        StudyClient.get(sessionManager.getAccessToken(), st.id)?.let { full -> studies[full.id] = full; openStudyId = full.id; nav.navigate(R2.StudyLesson) }
                                    }
                                }
                                else -> { readingId = st.id; readingKind = st.kind; readingTitle = st.title; nav.navigate(R2.StudyReading) }
                            }
                        },
                        onWordQuiz = {
                            val l = language ?: Languages.all.first()
                            quiz = ActiveQuiz("Word quiz", DailyMission.wordQuiz(l.code), null, mission = true); quizScore = 0
                            nav.navigate(R2.Quiz)
                        }
                    )
                }
                composable("${R2.StudyLink}/{kind}") { entry ->
                    val linkKind = StudyKind.of(entry.arguments?.getString("kind"))
                    var link by remember { mutableStateOf("") }
                    var error by remember { mutableStateOf<String?>(null) }
                    var busy by remember { mutableStateOf(false) }
                    val clipboard = LocalClipboardManager.current
                    StudyLinkScreen(
                        linkKind, link, error, busy, onChange = { link = it; error = null },
                        onPaste = { clipboard.getText()?.text?.let { link = it.trim(); error = null } },
                        onStart = {
                            busy = true
                            appScope.launch {
                                val l = language ?: Languages.all.first()
                                when (val r = StudyClient.startFromLink(context, sessionManager.getAccessToken(), link, l.code, prefs.level)) {
                                    is StudyStart.Started -> {
                                        val k = StudyClient.linkKind(link)
                                        readingId = r.id; readingKind = k; readingTitle = if (k == StudyKind.YouTube) "Your YouTube video" else "Your article"
                                        nav.navigate(R2.StudyReading) { popUpTo(R2.Main) }
                                    }
                                    is StudyStart.NotReady -> error = studyNotReady(r.reason)
                                    is StudyStart.Error -> error = r.message
                                }
                                busy = false
                            }
                        },
                        onBack = { nav.popBackStack() }
                    )
                }
                composable(R2.StudyReading) {
                    var elapsed by remember { mutableIntStateOf(0) }
                    var error by remember { mutableStateOf<String?>(null) }
                    val id = readingId
                    LaunchedEffect(id) {
                        if (id == null) return@LaunchedEffect
                        while (true) {
                            delay(1000); elapsed++
                            if (elapsed % 3 != 0) continue
                            val st = StudyClient.get(sessionManager.getAccessToken(), id) ?: continue
                            if (st.title.isNotBlank() && st.title != "Your study") readingTitle = st.title
                            when (st.status) {
                                StudyStatus.Ready -> {
                                    studies[st.id] = st; openStudyId = st.id
                                    feedback.play(Moment.Complete, null)
                                    nav.navigate(R2.StudyLesson) { popUpTo(R2.Main) }
                                    break
                                }
                                StudyStatus.Failed -> { error = st.error ?: "Couldn't read this. Please try another file."; break }
                                StudyStatus.Reading -> if (elapsed > 300) { error = "This is taking too long. Please try again later."; break }
                            }
                        }
                    }
                    StudyReadingScreen(readingKind, readingTitle, elapsed, error, onBack = { nav.popBackStack() }, onRetry = { nav.popBackStack() })
                }
                composable(R2.StudyLesson) {
                    val st = openStudyId?.let { studies[it] }
                    if (st == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    val l = language ?: Languages.all.first()
                    var tab by remember { mutableStateOf(LessonTab.Summary) }
                    var native by remember { mutableStateOf(false) }
                    val voice = remember { TutorVoice(context, tutor == TutorVoiceChoice.Female) }
                    DisposableEffect(Unit) { onDispose { voice.shutdown() } }
                    StudyLessonScreen(
                        st, l, tab, native, onTab = { tab = it }, onToggleNative = { native = !native },
                        onSpeak = { text -> voice.say(text) {} },
                        onQuiz = { quiz = ActiveQuiz(st.title, st.quiz, st.id, mission = false); quizScore = 0; nav.navigate(R2.Quiz) },
                        onTalk = { nav.navigate(R2.StudyCall) },
                        tutorName = tutor.tutorName, onBack = { nav.popBackStack() }
                    )
                }
                composable(R2.Quiz) {
                    val qz = quiz
                    if (qz == null || qz.questions.isEmpty()) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    var i by remember { mutableIntStateOf(0) }
                    var picked by remember { mutableStateOf<Int?>(null) }
                    val view = LocalView.current
                    QuizScreen(
                        qz.title, qz.questions[i], i, qz.questions.size, picked, language ?: Languages.all.first(),
                        onPick = { p ->
                            picked = p
                            val right = p == qz.questions[i].answer
                            if (right) quizScore++
                            feedback.play(if (right) Moment.Correct else Moment.TryAgain, view)
                        },
                        onNext = {
                            if (i + 1 >= qz.questions.size) {
                                if (qz.mission) prefs.markDoneToday(DailyMission.QUIZ)
                                prefs.xp = prefs.xp + quizScore * 5
                                nav.navigate(R2.QuizDone) { popUpTo(R2.Quiz) { inclusive = true } }
                            } else { i++; picked = null }
                        },
                        onBack = { nav.popBackStack() }
                    )
                }
                composable(R2.QuizDone) {
                    val qz = quiz
                    val reveal = remember { Animatable(0f) }
                    val view = LocalView.current
                    LaunchedEffect(Unit) { feedback.play(Moment.Xp, view); reveal.animateTo(1f, tween(1400)) }
                    QuizDoneScreen(
                        quizScore, qz?.questions?.size ?: 0, reveal.value,
                        talkLabel = if (qz?.studyId != null) "Talk about it with ${tutor.tutorName}" else null,
                        onTalk = { openStudyId = qz?.studyId; nav.navigate(R2.StudyCall) { popUpTo(R2.QuizDone) { inclusive = true } } },
                        onDone = { nav.popBackStack() }
                    )
                }
                composable(R2.StudyCall) {
                    val st = openStudyId?.let { studies[it] }
                    CallRoute(
                        learner(), prefs, accessToken = { sessionManager.getAccessToken() },
                        onEnd = { sm -> lastSummary = sm; nav.navigate(R2.Summary) { popUpTo(R2.Main) } },
                        onNoMinutes = { nav.navigate(R2.Plans) { popUpTo(R2.Main) } },
                        study = st
                    )
                }
                composable(R2.ReadAloud) {
                    ReadAloudRoute(prefs.level, tutor, onDone = { prefs.markDoneToday("readaloud"); prefs.xp = prefs.xp + 10; nav.popBackStack() }, onBack = { nav.popBackStack() })
                }
                composable(R2.Talk60) {
                    TopicTalkRoute(goal ?: Goal.Daily, onReport = { topic, r ->
                        talkReport = topic to r
                        prefs.addSpokenSeconds(60); prefs.markDoneToday(DailyMission.SPEAK); prefs.xp = prefs.xp + 10 + r.words / 4
                        nav.navigate(R2.TalkReport) { popUpTo(R2.Talk60) { inclusive = true } }
                    }, onBack = { nav.popBackStack() })
                }
                composable(R2.TalkReport) {
                    val rep = talkReport
                    if (rep == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    TalkReportScreen(rep.first, rep.second, language ?: Languages.all.first(),
                        onTryAgain = { nav.navigate(R2.Talk60) { popUpTo(R2.TalkReport) { inclusive = true } } },
                        onDone = { nav.popBackStack() })
                }
                composable(R2.Roleplay) {
                    RoleplayPickerScreen(tutor.tutorName, onPick = { scenario = it; nav.navigate(R2.RoleplayBrief) }, onBack = { nav.popBackStack() })
                }
                composable(R2.RoleplayBrief) {
                    val sc = scenario
                    if (sc == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    RoleplayBriefScreen(sc, tutor.tutorName, onStart = { nav.navigate(R2.RoleplayCall) }, onBack = { nav.popBackStack() })
                }
                composable(R2.RoleplayCall) {
                    CallRoute(
                        learner(), prefs, accessToken = { sessionManager.getAccessToken() },
                        onEnd = { sm -> lastSummary = sm; nav.navigate(R2.Summary) { popUpTo(R2.Main) } },
                        onNoMinutes = { nav.navigate(R2.Plans) { popUpTo(R2.Main) } },
                        scenario = scenario
                    )
                }
                composable(R2.Interview) {
                    InterviewSetupScreen(interviewRole, interviewJd, onRole = { interviewRole = it }, onJd = { interviewJd = it },
                        onStart = { nav.navigate(R2.InterviewCall) }, onBack = { nav.popBackStack() })
                }
                composable(R2.InterviewCall) {
                    CallRoute(
                        learner(), prefs, accessToken = { sessionManager.getAccessToken() },
                        onEnd = { sm -> lastSummary = sm; nav.navigate(R2.Summary) { popUpTo(R2.Main) } },
                        onNoMinutes = { nav.navigate(R2.Plans) { popUpTo(R2.Main) } },
                        interview = interviewRole.trim() to interviewJd.trim(),
                        onScore = { sc -> interviewScore = sc; nav.navigate(R2.InterviewResult) { popUpTo(R2.Interview) } }
                    )
                }
                composable(R2.InterviewResult) {
                    val sc = interviewScore
                    if (sc == null) { LaunchedEffect(Unit) { nav.popBackStack() }; return@composable }
                    val reveal = remember { Animatable(0f) }
                    val view = LocalView.current
                    LaunchedEffect(Unit) { feedback.play(if (sc.score >= 60) Moment.LevelUp else Moment.Complete, view); reveal.animateTo(1f, tween(1600)) }
                    InterviewResultScreen(interviewRole, sc, language ?: Languages.all.first(), reveal.value,
                        onTryAgain = { nav.navigate(R2.InterviewCall) { popUpTo(R2.Interview) } },
                        onDone = { nav.popBackStack(R2.Main, false) })
                }
                composable(R2.Mistakes) {
                    MistakeLessonRoute(tutor, language ?: Languages.all.first(), accessToken = { sessionManager.getAccessToken() },
                        onDone = { right -> prefs.markDoneToday("mistakes"); prefs.xp = prefs.xp + 5 + right * 5; nav.popBackStack() },
                        onBack = { nav.popBackStack() })
                }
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
                    var reminderOn by remember { mutableStateOf(DailyReminder.isOn(context)) }
                    var reminderHour by remember { mutableIntStateOf(DailyReminder.hour(context)) }
                    var memory by remember { mutableStateOf<List<MemoryNote>?>(emptyList()) }
                    var forgetting by remember { mutableStateOf(false) }
                    LaunchedEffect(loggedIn) { if (loggedIn) memory = TutorMemory.recent(sessionManager.getAccessToken()) }
                    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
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
                        version = BuildConfig.VERSION_NAME,
                        reminderOn = reminderOn, reminderHour = reminderHour,
                        onReminder = { on ->
                            reminderOn = on; DailyReminder.set(context, on)
                            if (on && !DailyReminder.canNotify(context) && android.os.Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        onReminderHour = { h -> reminderHour = h; DailyReminder.set(context, true, h) },
                        memory = memory, forgetting = forgetting,
                        onForget = {
                            forgetting = true
                            scope.launch {
                                if (TutorMemory.forget(sessionManager.getAccessToken())) memory = emptyList()
                                forgetting = false
                            }
                        }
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
private fun MainTabs(
    nav: NavHostController, learner: LearnerSnapshot, prefs: LearnerPrefs, accessToken: () -> String?,
    roadmap: Roadmap?, evaluation: com.example.english.data.Evaluation?, onMakePlan: () -> Unit,
    onStudyStarted: (String, StudyKind, String) -> Unit, onOpenStudy: (Study) -> Unit, onWordQuiz: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(Tab.Home) }
    var notebook by remember { mutableStateOf<List<NotebookEntry>?>(emptyList()) }
    var studyList by remember { mutableStateOf<List<Study>?>(emptyList()) }
    var learnNote by remember { mutableStateOf<String?>(null) }
    var pickKind by remember { mutableStateOf(StudyKind.Pdf) }
    var lessonCount by remember { mutableIntStateOf(0) }
    val reminderPrefs = remember { context.getSharedPreferences("english_learner", Context.MODE_PRIVATE) }
    var askReminder by remember {
        mutableStateOf(DailyReminder.isOn(context) && !DailyReminder.canNotify(context) && !reminderPrefs.getBoolean("reminder_asked", false))
    }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) DailyReminder.set(context, false)
        askReminder = false
    }
    LaunchedEffect(Unit) { lessonCount = MistakeNotebook.lesson(accessToken())?.size ?: 0 }
    LaunchedEffect(tab) {
        if (tab == Tab.Practice) notebook = MistakeNotebook.open(accessToken())
        if (tab == Tab.Learn) studyList = StudyClient.recent(accessToken())
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val f = StudyClient.describe(context, uri)
        StudyClient.problem(pickKind, f)?.let { learnNote = it; return@rememberLauncherForActivityResult }
        learnNote = null
        scope.launch {
            when (val r = StudyClient.startFromFile(context, accessToken(), pickKind, f, learner.language.code, learner.level.number)) {
                is StudyStart.Started -> onStudyStarted(r.id, pickKind, f.name.substringBeforeLast('.'))
                is StudyStart.NotReady -> learnNote = studyNotReady(r.reason)
                is StudyStart.Error -> learnNote = r.message
            }
        }
    }
    BackHandler(enabled = tab != Tab.Home) { tab = Tab.Home }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            when (tab) {
                Tab.Home -> HomeScreen(
                    learner, onCall = { nav.navigate(R2.Call) }, onOpenJourney = { nav.navigate(R2.Journey) },
                    onOpenPractice = { k -> nav.navigate(practiceRoute(k)) }, onProfile = { nav.navigate(R2.Profile) }, onPlans = { nav.navigate(R2.Plans) },
                    onSpeak60 = { nav.navigate(R2.Talk60) }, onWordQuiz = onWordQuiz,
                    mistakeLessonCount = lessonCount, onMistakeLesson = { nav.navigate(R2.Mistakes) },
                    askReminder = askReminder, reminderHour = DailyReminder.hour(context),
                    onAllowReminder = {
                        reminderPrefs.edit().putBoolean("reminder_asked", true).apply()
                        if (android.os.Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS) else askReminder = false
                    },
                    onNoReminder = { reminderPrefs.edit().putBoolean("reminder_asked", true).apply(); DailyReminder.set(context, false); askReminder = false },
                    planCard = {
                        if (roadmap != null && evaluation != null) {
                            val lesson = remember(roadmap, learner.scores) { RoadmapPlanner.todayLesson(roadmap, learner.scores, lessonCount, learner.level.number) }
                            RoadmapHomeCard(roadmap, evaluation, lesson.steps.size, lesson.steps.count { lessonStepDone(it.route, learner.todayDone) },
                                onOpen = { nav.navigate(R2.Roadmap) }, onLesson = { nav.navigate(R2.TodayLesson) })
                        } else MakePlanCard(onMakePlan)
                    }
                )
                Tab.Practice -> PracticeHubScreen(learner, notebook) { k -> nav.navigate(practiceRoute(k)) }
                Tab.Learn -> LearnHubScreen(
                    learner, studyList?.let { if (it.isEmpty()) listOf(DemoStudy.photosynthesis.copy(title = "Sample: How plants make food")) else it },
                    learnNote,
                    onPick = { k ->
                        learnNote = null
                        if (k == StudyKind.YouTube || k == StudyKind.Article) nav.navigate("${R2.StudyLink}/${k.key}")
                        else { pickKind = k; picker.launch(when (k) { StudyKind.Pdf -> "application/pdf"; StudyKind.Video -> "video/*"; else -> "image/*" }) }
                    },
                    onOpen = onOpenStudy
                )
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
    "readaloud" -> R2.ReadAloud
    "talk60" -> R2.Talk60
    "roleplay" -> R2.Roleplay
    "interview" -> R2.Interview
    "mistakes" -> R2.Mistakes
    else -> R2.Call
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

private fun studyNotReady(reason: String) = when (reason) {
    "login" -> "Please log in to make lessons from your files."
    "offline" -> "No internet right now. Please try again."
    else -> "Learn from anything is being switched on. Try the sample lesson below meanwhile."
}

/** Read aloud: the phone's speech recogniser hears the passage; we mark each word. */
@Composable
private fun ReadAloudRoute(level: Int, tutor: TutorVoiceChoice, onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val voice = remember { TutorVoice(context, tutor == TutorVoiceChoice.Female) }
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown(); ears.destroy() } }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }
    val passage = remember { ReadAloud.forLevel(level) }
    var listening by remember { mutableStateOf(false) }
    var live by remember { mutableStateOf("") }
    var heard by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Boolean>?>(null) }
    var wantMore by remember { mutableStateOf(false) }
    var speakingWord by remember { mutableStateOf<Int?>(null) }

    fun finishReading() {
        listening = false; wantMore = false
        val r = ReadAloud.check(passage.text, heard)
        results = r
        feedback.play(if (r.count { it } * 100 >= r.size * 85) Moment.Correct else Moment.TryAgain, view)
    }
    fun listenChunk() {
        ears.listen(onLevel = {}, onPartial = { live = (heard + " " + it).trim() }, onFinal = { text ->
            heard = (heard + " " + text).trim(); live = heard
            // Long passages: keep listening after a pause until the learner taps "I'm done" or reaches the end.
            val readAll = ReadAloud.check(passage.text, heard).lastOrNull() == true
            if (wantMore && !readAll) listenChunk() else finishReading()
        })
    }
    ReadAloudScreen(
        passage, results, listening, live,
        onMic = {
            if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@ReadAloudScreen }
            if (listening) { wantMore = false; ears.stop(); return@ReadAloudScreen }
            voice.stop(); heard = ""; live = ""; results = null; listening = true; wantMore = true
            listenChunk()
        },
        onHear = { voice.say(passage.text) {} },
        onTryAgain = { results = null; heard = ""; live = ""; speakingWord = null },
        onDone = onDone, onBack = onBack,
        onWordTap = { w ->
            val idx = ReadAloud.words(passage.text).indexOfFirst { it.first.contains(w) }
            speakingWord = idx.takeIf { it >= 0 }
            voice.say(w) { speakingWord = null }
        },
        speakingWord = speakingWord
    )
}

/** 60-second talk: keeps the recogniser going through pauses for a full minute, then makes the report. */
@Composable
private fun TopicTalkRoute(goal: Goal, onReport: (String, TopicTalk.Report) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { ears.destroy() } }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }
    val topic = remember { TopicTalk.topicFor(goal) }
    var started by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var seconds by remember { mutableIntStateOf(60) }
    var said by remember { mutableStateOf("") }
    var live by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }

    fun finish() {
        if (done) return
        done = true; listening = false; ears.stop()
        onReport(topic, TopicTalk.report(said, 60 - seconds))
    }
    fun listenChunk() {
        listening = true
        ears.listen(onLevel = {}, onPartial = { live = (said + " " + it).trim() }, onFinal = { text ->
            said = (said + " " + text).trim(); live = said
            if (!done && seconds > 0) listenChunk()
        })
    }
    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        while (seconds > 0 && !done) { delay(1000); seconds-- }
        delay(600)   // let the last words arrive
        finish()
    }
    TopicTalkScreen(
        topic, seconds, listening, live, started,
        onStart = {
            if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@TopicTalkScreen }
            started = true; listenChunk()
        },
        onStop = { finish() }, onBack = onBack
    )
}

private enum class CallMode { Checking, Gemini, Live, Practice }
private const val TUTOR_JOIN_TIMEOUT_MS = 15_000L

/**
 * Starts a real AI tutor call (LiveKit room + Sarvam voice agent) when the learner is logged in and the
 * tutor is switched on. Otherwise it falls back to the on-phone practice call, so the button always works.
 */
@Composable
private fun CallRoute(
    learner: LearnerSnapshot, prefs: LearnerPrefs, accessToken: () -> String?, onEnd: (CallSummary) -> Unit, onNoMinutes: () -> Unit,
    study: Study? = null,
    scenario: Scenario? = null,
    interview: Pair<String, String>? = null,          // job role, job description
    onScore: (InterviewScore) -> Unit = {}
) {
    val context = LocalContext.current
    var mode by remember { mutableStateOf(CallMode.Checking) }
    var ready by remember { mutableStateOf<TutorStart.Ready?>(null) }
    var gemini by remember { mutableStateOf<com.example.english.voice.LiveStart.Ready?>(null) }
    var offlineWhy by remember { mutableStateOf<String?>(null) }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it; if (!it) mode = CallMode.Practice }
    LaunchedEffect(micAllowed) {
        if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@LaunchedEffect }
        val req = TutorCallRequest(
            name = learner.name, helpLanguage = learner.language.code, level = learner.level.number, step = learner.step,
            goal = learner.goal.name, tutor = if (learner.tutor == TutorVoiceChoice.Male) "male" else "female",
            words = WordBank.today().map { it.word }, studyId = study?.id?.takeUnless { it.startsWith("demo") },
            scenario = scenario, interviewRole = interview?.first, interviewJd = interview?.second
        )
        // 1) Gemini Live: natural voice, needs only the Gemini key on the server.
        when (val g = com.example.english.voice.LiveCallClient.start(accessToken(), req)) {
            is com.example.english.voice.LiveStart.Ready -> { gemini = g; mode = CallMode.Gemini; return@LaunchedEffect }
            com.example.english.voice.LiveStart.NoMinutes -> { onNoMinutes(); return@LaunchedEffect }
            is com.example.english.voice.LiveStart.Unavailable -> offlineWhy = when (g.reason) {
                "login" -> "Log in to talk to the AI tutor."
                "offline" -> "No internet right now."
                else -> null
            }
        }
        // 2) The LiveKit tutor (only if its agent is hosted), 3) basic practice on the phone.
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
        CallMode.Gemini -> GeminiCallRoute(learner, prefs, gemini!!, accessToken, onEnd, study, scenario, interview, onScore,
            onFailed = { why -> offlineWhy = why; mode = CallMode.Practice })
        CallMode.Live -> LiveCallRoute(learner, prefs, ready!!, onEnd, study, scenario, interview, onScore)
        CallMode.Practice -> ScriptedCallRoute(learner, prefs, onEnd, label = OFFLINE_LABEL, study = study, scenario = scenario, interview = interview,
            onScore = onScore, offlineWhy = offlineWhy)
    }
}

@Composable
private fun LiveCallRoute(
    learner: LearnerSnapshot, prefs: LearnerPrefs, ready: TutorStart.Ready, onEnd: (CallSummary) -> Unit, study: Study? = null,
    scenario: Scenario? = null, interview: Pair<String, String>? = null, onScore: (InterviewScore) -> Unit = {}
) {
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
    val questionNumber by session.questionNumber.collectAsState()
    var handsFree by remember { mutableStateOf(false) }
    // Screen stays on during a call unless the learner turns on hands-free; the service keeps the mic alive then.
    DisposableEffect(handsFree) { view.keepScreenOn = !handsFree; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(agentJoined) { if (agentJoined) TutorCallService.start(context, learner.tutor.tutorName) }
    DisposableEffect(Unit) { onDispose { TutorCallService.stop(context) } }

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
        if (interview != null) { onScore(session.score.value ?: Interview.estimate(said, session.corrections.size)); return }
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

    if (failed || noTutor) {
        ScriptedCallRoute(learner, prefs, onEnd, OFFLINE_LABEL, study, scenario, interview, onScore); return
    }
    val q = questionNumber?.let { n -> study?.talk?.getOrNull(n - 1) }

    CallScreen(
        tutor = learner.tutor, language = learner.language, secondsLeft = seconds, orb = if (muted) OrbState.Idle else orb, loudness = loud,
        lastTurns = turns, liveCaption = live, correction = correction, hint = hint, captionsOn = captions,
        onMic = { muted = !muted; scope.launch { session.setMicMuted(muted) } },
        onHint = { hint = when (learner.goal) { Goal.Interview -> "I am a hard-working person. For example…"; else -> "I usually… / Last week I…" } },
        onHelp = { hint = learner.language.stuckHint },
        onToggleCaptions = { captions = !captions },
        onEnd = { finish() },
        modeLabel = when { muted -> "Mic paused"; !agentJoined -> "Connecting to ${learner.tutor.tutorName}…"; else -> null },
        topicTitle = study?.title ?: scenario?.let { "${it.emoji} ${it.title}" } ?: interview?.let { "Interview · ${it.first}" }, question = q,
        questionLabel = if (q != null) "Question $questionNumber of ${study?.talk?.size}" else null,
        handsFree = handsFree, onHandsFree = { handsFree = !handsFree }
    )
}

/** The AI tutor over Gemini Live: natural voice, real replies, help in the learner's language. */
@Composable
private fun GeminiCallRoute(
    learner: LearnerSnapshot, prefs: LearnerPrefs, ready: com.example.english.voice.LiveStart.Ready, accessToken: () -> String?,
    onEnd: (CallSummary) -> Unit, study: Study?, scenario: Scenario?, interview: Pair<String, String>?, onScore: (InterviewScore) -> Unit,
    onFailed: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val scope = rememberCoroutineScope()
    val session = remember { com.example.english.voice.GeminiLiveSession(context, scope) }
    val orb by session.orb.collectAsState()
    val loud by session.loudness.collectAsState()
    val turns by session.turns.collectAsState()
    val live by session.liveCaption.collectAsState()
    val correction by session.correction.collectAsState()
    val ended by session.ended.collectAsState()
    val joined by session.agentJoined.collectAsState()
    val problem by session.problem.collectAsState()
    val questionNumber by session.questionNumber.collectAsState()
    var seconds by remember { mutableIntStateOf(ready.seconds) }
    var muted by remember { mutableStateOf(false) }
    var captions by remember { mutableStateOf(true) }
    var hint by remember { mutableStateOf<String?>(null) }
    var handsFree by remember { mutableStateOf(false) }
    var startedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var finished by remember { mutableStateOf(false) }
    DisposableEffect(handsFree) { view.keepScreenOn = !handsFree; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(joined) { if (joined) TutorCallService.start(context, learner.tutor.tutorName) }
    DisposableEffect(Unit) { onDispose { TutorCallService.stop(context); if (!finished) session.end() } }

    fun finish() {
        if (finished) return
        finished = true
        val transcript = session.transcript()
        session.end()
        feedback.play(Moment.CallEnd, view)
        val spent = if (joined) ((System.currentTimeMillis() - startedAt) / 1000).toInt() else 0
        prefs.freeSecondsUsedToday = prefs.freeSecondsUsedToday + spent
        val said = transcript.filter { !it.fromTutor }.map { it.text }
        val words = said.sumOf { it.split(" ").count { w -> w.isNotBlank() } }
        val est = SpeakingScorer.estimate(said, (spent / 2).coerceAtLeast(1))
        prefs.addSpokenSeconds(spent)
        if (spent > 30) prefs.markDoneToday("call")
        if (said.isNotEmpty()) prefs.saveScores(linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity))
        val xp = 10 + words / 2
        prefs.xp = prefs.xp + xp
        prefs.lastDay = System.currentTimeMillis() / 86_400_000L
        if (spent > 30) prefs.streak = prefs.streak + 1
        val corrections = session.corrections.toList()
        val score = session.score.value
        scope.launch { LiveCallClient.end(accessToken(), ready.callId, spent, transcript, corrections, score) }
        if (interview != null) { onScore(score ?: Interview.estimate(said, corrections.size)); return }
        onEnd(CallSummary(spent / 60, spent % 60, words, 0,
            linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity),
            corrections, emptyList(), xp))
    }

    LaunchedEffect(Unit) { session.connect(ready.token, ready.setup) }
    // If Gemini doesn't answer in 12 seconds, say so and fall back to basic practice (never a silent fake).
    LaunchedEffect(Unit) {
        delay(12_000)
        if (!session.agentJoined.value && !finished) { finished = true; session.end(); onFailed("The AI tutor didn't answer.") }
    }
    LaunchedEffect(joined) {
        if (!joined) return@LaunchedEffect
        feedback.play(Moment.CallConnect, view)
        startedAt = System.currentTimeMillis()
        while (seconds > 0) { delay(1000); seconds-- }
        finish()
    }
    LaunchedEffect(correction) { if (correction != null) { feedback.play(Moment.Pop, view); delay(9000); session.dismissCorrection() } }
    LaunchedEffect(ended) {
        if (!ended || finished) return@LaunchedEffect
        if (!joined) { finished = true; onFailed(problem ?: "The AI tutor couldn't connect.") } else finish()
    }

    val q = questionNumber?.let { n -> study?.talk?.getOrNull(n - 1) }
    CallScreen(
        tutor = learner.tutor, language = learner.language, secondsLeft = seconds, orb = if (muted) OrbState.Idle else orb, loudness = loud,
        lastTurns = turns, liveCaption = live, correction = correction, hint = hint, captionsOn = captions,
        onMic = { muted = !muted; scope.launch { session.setMicMuted(muted) } },
        onHint = { hint = when (learner.goal) { Goal.Interview -> "I am a hard-working person. For example…"; else -> "I usually… / Last week I…" } },
        onHelp = { hint = learner.language.stuckHint },
        onToggleCaptions = { captions = !captions },
        onEnd = { finish() },
        modeLabel = when { muted -> "Mic paused"; !joined -> "Connecting to ${learner.tutor.tutorName}…"; else -> null },
        topicTitle = study?.title ?: scenario?.let { "${it.emoji} ${it.title}" } ?: interview?.let { "Interview · ${it.first}" }, question = q,
        questionLabel = if (q != null) "Question $questionNumber of ${study?.talk?.size}" else null,
        handsFree = handsFree, onHandsFree = { handsFree = !handsFree }
    )
}

/** On-phone practice call (no internet or tutor not switched on): Android voice + speech recognition, scripted topics. */
@Composable
private fun ScriptedCallRoute(
    learner: LearnerSnapshot, prefs: LearnerPrefs, onEnd: (CallSummary) -> Unit,
    label: String = "Practice mode · on this phone",
    study: Study? = null,
    scenario: Scenario? = null,
    interview: Pair<String, String>? = null,
    onScore: (InterviewScore) -> Unit = {},
    offlineWhy: String? = null
) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val scope = rememberCoroutineScope()
    val voice = remember { TutorVoice(context, learner.tutor == TutorVoiceChoice.Female) }
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown(); ears.destroy() } }

    val topics = remember {
        when {
            interview != null -> Interview.questions(interview.first, interview.second)
            scenario != null -> scenario.lines
            else -> study?.talk?.map { it.en }?.takeIf { it.isNotEmpty() } ?: CallTopics.forGoal(learner.goal)
        }
    }
    val scripted = interview != null || scenario != null   // these end after the last line instead of looping
    var topic by remember { mutableIntStateOf(0) }
    var orb by remember { mutableStateOf(OrbState.Idle) }
    var loud by remember { mutableStateOf(0f) }
    var live by remember { mutableStateOf("") }
    val turns = remember { mutableStateListOf<Turn>() }
    val found = remember { mutableStateListOf<Correction>() }
    var correction by remember { mutableStateOf<Correction?>(null) }
    // Say plainly that this is not the AI tutor, so nobody mistakes the phone's voice for it.
    var hint by remember { mutableStateOf<String?>((offlineWhy?.let { "$it " } ?: "") + "The AI tutor is offline, so this is basic practice with your phone's voice. Speak after it asks; it listens by itself.") }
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
        if (interview != null) { onScore(Interview.estimate(turns.filter { !it.fromTutor }.map { it.text }, found.size)); return }
        onEnd(
            CallSummary(spent / 60, spent % 60, words, 0,
                linkedMapOf("Fluency" to est.fluency, "Grammar" to est.grammar, "Words" to est.words, "Clarity" to est.clarity),
                found.toList(), emptyList(), xp)
        )
    }

    var listenNext: () -> Unit = {}
    fun tutorSays(text: String) {
        turns += Turn(true, text); orb = OrbState.Speaking
        // Hands-free: listen as soon as the phone's voice finishes, so the learner never has to tap.
        voice.say(text) { orb = OrbState.Idle; if (!ended && micAllowed) scope.launch { delay(250); listenNext() } }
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
            listenNext()
        },
        onHint = { hint = when (learner.goal) { Goal.Interview -> "I am a hard-working person. For example…"; else -> "I usually… / Last week I…" } },
        onHelp = { hint = learner.language.stuckHint },
        onToggleCaptions = { captions = !captions },
        onEnd = { finish() },
        modeLabel = label,
        topicTitle = study?.title ?: scenario?.let { "${it.emoji} ${it.title}" } ?: interview?.let { "Interview · ${it.first}" },
        question = study?.talk?.getOrNull(topic),
        questionLabel = study?.let { "Question ${topic + 1} of ${it.talk.size}" } ?: interview?.let { "Question ${topic + 1} of ${topics.size}" }
    )
    SideEffect {
        listenNext = listen@{
            if (ended || !micAllowed || orb == OrbState.Listening) return@listen
            voice.stop(); correction = null
            orb = OrbState.Listening
            ears.listen(onLevel = { loud = it }, onPartial = { live = it }, onFinal = { said ->
                loud = 0f; live = ""
                if (said.isBlank()) { orb = OrbState.Idle; hint = "I didn't hear you. Tap the mic and try: I think… / In my opinion…"; return@listen }
                turns += Turn(false, said)
                orb = OrbState.Thinking
                val c = CommonMistakes.find(said).firstOrNull()
                scope.launch {
                    delay(600)
                    if (c != null) { found += c; correction = c; feedback.play(Moment.Pop, view) } else feedback.play(Moment.Correct, view)
                    if (scripted && topic + 1 >= topics.size) {
                        tutorSays(if (interview != null) "Thank you. That's the end of the interview. Let's see your score." else "Well done! That's the end of the scene.")
                        delay(3500); finish(); return@launch
                    }
                    topic = (topic + 1) % topics.size
                    val praise = if (scenario != null) "" else if (c == null) listOf("Nice!", "Good answer.", "I like that.").random() else "Good try."
                    tutorSays("$praise ${topics[topic]}".trim())
                }
            })
        }
    }
}

private const val OFFLINE_LABEL = "AI tutor offline · basic practice on this phone"

/** Next-day lesson: the learner says each saved mistake the better way; right answers count on the server. */
@Composable
private fun MistakeLessonRoute(tutor: TutorVoiceChoice, language: HelpLanguage, accessToken: () -> String?, onDone: (Int) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val feedback = LocalEnFeedback.current
    val scope = rememberCoroutineScope()
    val voice = remember { TutorVoice(context, tutor == TutorVoiceChoice.Female) }
    val ears = remember { SpeechListener(context) }
    DisposableEffect(Unit) { onDispose { voice.shutdown(); ears.destroy() } }
    var micAllowed by remember { mutableStateOf(hasMic(context)) }
    val askMic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { micAllowed = it }
    var items by remember { mutableStateOf<List<com.example.english.voice.NotebookEntry>?>(null) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val token = accessToken()
        items = MistakeNotebook.lesson(token)?.takeIf { it.isNotEmpty() } ?: MistakeNotebook.open(token, limit = 3)
        loaded = true
    }
    if (!loaded) return
    val list = items.orEmpty()
    if (list.isEmpty()) { LaunchedEffect(Unit) { onBack() }; return }
    var i by remember { mutableIntStateOf(0) }
    var listening by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf<String?>(null) }
    var right by remember { mutableStateOf<Boolean?>(null) }
    var rightCount by remember { mutableIntStateOf(0) }
    val e = list[i]
    MistakeLessonScreen(
        MistakeLessonItem(e.said, e.better, e.why, e.nativeWhy), i, list.size, language, listening, heard, right,
        onHear = { voice.say(e.better) {} },
        onMic = {
            if (!micAllowed) { askMic.launch(Manifest.permission.RECORD_AUDIO); return@MistakeLessonScreen }
            if (listening) { ears.stop(); return@MistakeLessonScreen }
            voice.stop(); listening = true; heard = null; right = null
            ears.listen(onLevel = {}, onPartial = { heard = it }, onFinal = { text ->
                listening = false; heard = text
                val ok = MistakeLesson.saidRight(e.better, text)
                right = ok
                feedback.play(if (ok) Moment.Correct else Moment.TryAgain, view)
                if (ok) { rightCount++; scope.launch { MistakeNotebook.practised(accessToken(), e.id) } }
            })
        },
        onNext = { if (i + 1 >= list.size) onDone(rightCount) else { i++; heard = null; right = null } },
        onBack = onBack
    )
}
