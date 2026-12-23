package com.example.english

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.example.english.data.Demo
import com.example.english.data.Goal
import com.example.english.data.Languages
import com.example.english.data.Levels
import com.example.english.data.TutorVoiceChoice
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
import com.example.english.voice.OrbState
import com.example.english.voice.SpeakingScorer
import com.example.english.voice.Turn
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Design screenshots of the English app (still motion, demo data). Output: src/test/screenshots/english/. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class EnglishScreenshotTest {

    @get:Rule val rule = createComposeRule()

    private val learner = Demo.learner
    private val kn = Languages.byCode("kn-IN")

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { EnTheme(stillMotion = true) { content() } }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/english/$name.png")
    }

    @Test fun s01_welcome() = shot("01_welcome") { WelcomeScreen({}, {}) }

    @Test fun s02_language() = shot("02_language") { LanguageScreen(kn, {}, {}, {}) }

    @Test fun s03_goal() = shot("03_goal") { GoalScreen(Goal.Interview, 10, {}, {}, {}, {}) }

    @Test fun s04_test_question() = shot("04_speaking_test_tutor_asks") {
        SpeakingTestScreen(1, "Nice! What do you do every day? Tell me about your day.", OrbState.Speaking, 0.5f, "", kn, true, {}, {}, {}, {})
    }

    @Test fun s05_test_listening() = shot("05_speaking_test_listening") {
        SpeakingTestScreen(1, "Nice! What do you do every day? Tell me about your day.", OrbState.Listening, 0.7f, "I wake up at six and I go to my shop", kn, true, {}, {}, {}, {})
    }

    @Test fun s06_result() = shot("06_test_result") {
        TestResultScreen(SpeakingScorer.Estimate(1, 3, 58, 64, 52, 71), kn, 0.55f) {}
    }

    @Test fun s07_tutor() = shot("07_tutor_voice") { TutorChoiceScreen(TutorVoiceChoice.Female, TutorVoiceChoice.Female, {}, {}, {}, {}) }

    @Test fun s08_home() = shot("08_home") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) { HomeScreen(learner, {}, {}, {}, {}, {}) }
            EnBottomBar(Tab.Home) {}
        }
    }

    @Test fun s09_call() = shot("09_ai_call") {
        CallScreen(
            TutorVoiceChoice.Female, kn, 134, OrbState.Speaking, 0.5f,
            listOf(Turn(false, "Yesterday I go to Raichur for interview."), Turn(true, "Good try. What did they ask you?")),
            "", Demo.corrections[1], null, true, {}, {}, {}, {}, {}
        )
    }

    @Test fun s10_call_listening() = shot("10_ai_call_listening") {
        CallScreen(
            TutorVoiceChoice.Female, kn, 98, OrbState.Listening, 0.8f,
            listOf(Turn(true, "Let's practise an interview. First, tell me about yourself.")),
            "My name is Ravi and I am from Sindhanur", null, null, true, {}, {}, {}, {}, {}
        )
    }

    @Test fun s11_summary() = shot("11_call_summary") {
        CallSummaryScreen(
            CallSummary(2, 46, 138, 22, learner.scores, Demo.corrections, listOf("confident", "experience", "customer"), 79),
            kn, 0.6f, {}, {}
        )
    }

    @Test fun s12_practice() = shot("12_practice") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                PracticeHubScreen(learner, listOf(com.example.english.voice.NotebookEntry("I am having two brothers.", "I have two brothers.", 2), com.example.english.voice.NotebookEntry("Yesterday I go", "Yesterday I went", 1))) {}
            }
            EnBottomBar(Tab.Practice) {}
        }
    }

    @Test fun s13_word_front() = shot("13_word_card") {
        val w = Demo.words[0]
        WordCardScreen(w.first, w.second, w.third, kn, false, 0, 3, {}, {}, {}, {})
    }

    @Test fun s14_word_back() = shot("14_word_card_meaning") {
        val w = Demo.words[0]
        WordCardScreen(w.first, w.second, w.third, kn, true, 0, 3, {}, {}, {}, {})
    }

    @Test fun s15_pronunciation() = shot("15_pronunciation") {
        PronunciationScreen(com.example.english.data.PronunciationWords.all[0], 0, 5, false, "opportunity", true, {}, {}, {}, {})
    }

    @Test fun s16_grammar() = shot("16_grammar_kannada") {
        GrammarScreen("“I have” or “I am having”?", grammarExplain(kn), kn, Demo.corrections.take(2), {}, {})
    }

    @Test fun s17_grammar_hindi() = shot("17_grammar_hindi") {
        val hi = Languages.byCode("hi-IN")
        GrammarScreen("“I have” or “I am having”?", grammarExplain(hi), hi, Demo.corrections.take(2), {}, {})
    }

    @Test fun s18_people() = shot("18_people") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) { PeopleScreen(learner) {} }
            EnBottomBar(Tab.People) {}
        }
    }

    @Test fun s19_progress() = shot("19_progress") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) { ProgressScreen(learner) {} }
            EnBottomBar(Tab.Progress) {}
        }
    }

    @Test fun s20_journey() = shot("20_journey") { JourneyScreen(learner.copy(level = Levels.all[1])) {} }

    @Test fun s21_plans() = shot("21_plans") { PlansScreen {} }

    @Test fun s22_profile() = shot("22_profile_settings") {
        ProfileScreen(learner, true, true, false, {}, {}, {}, {}, {}, {}, version = "2.0")
    }

    @Test fun s24_pronunciation_try() = shot("24_pronunciation_try_again") {
        PronunciationScreen(com.example.english.data.PronunciationWords.all[1], 1, 5, false, "vegetable table", false, {}, {}, {}, {})
    }

    @Test fun s25_words_hindi() = shot("25_word_card_hindi") {
        val w = com.example.english.data.WordBank.all[0]
        val hi = Languages.byCode("hi-IN")
        WordCardScreen(w.word, w.meanings[hi.code]!!, w.example, hi, true, 0, 3, {}, {}, {}, {})
    }

    @Test fun s26_progress_new() = shot("26_progress_first_day") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                ProgressScreen(learner.copy(weekMinutes = List(7) { 0 }, scores = emptyMap(), streakDays = 0, xp = 0)) {}
            }
            EnBottomBar(Tab.Progress) {}
        }
    }

    @Test fun s23_home_tamil() = shot("23_home_tamil") {
        HomeScreen(learner.copy(name = "Kavya", language = Languages.byCode("ta-IN"), tutor = TutorVoiceChoice.Male, goal = Goal.Office, streakDays = 12), {}, {}, {}, {}, {})
    }

    private val plants = com.example.english.data.DemoStudy.photosynthesis

    @Test fun s27_learn_hub() = shot("27_learn_hub") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) {
                com.example.english.ui.LearnHubScreen(learner, com.example.english.data.DemoStudy.recent, null, {}, {})
            }
            EnBottomBar(Tab.Learn) {}
        }
    }

    @Test fun s28_study_link() = shot("28_learn_youtube_link") {
        com.example.english.ui.StudyLinkScreen(com.example.english.data.StudyKind.YouTube, "https://youtu.be/dQw4w9WgXcQ", null, false, {}, {}, {}, {})
    }

    @Test fun s29_study_reading() = shot("29_learn_reading") {
        com.example.english.ui.StudyReadingScreen(com.example.english.data.StudyKind.Pdf, "Class 10 Science, chapter 6", 16, null, {}, {})
    }

    @Test fun s30_lesson_summary() = shot("30_lesson_summary") {
        com.example.english.ui.StudyLessonScreen(plants, kn, com.example.english.ui.LessonTab.Summary, false, {}, {}, {}, {}, {}, "Meera", {})
    }

    @Test fun s31_lesson_native() = shot("31_lesson_summary_kannada") {
        com.example.english.ui.StudyLessonScreen(plants, kn, com.example.english.ui.LessonTab.Summary, true, {}, {}, {}, {}, {}, "Meera", {})
    }

    @Test fun s32_lesson_points() = shot("32_lesson_points") {
        com.example.english.ui.StudyLessonScreen(plants, kn, com.example.english.ui.LessonTab.Lesson, false, {}, {}, {}, {}, {}, "Meera", {})
    }

    @Test fun s33_lesson_words() = shot("33_lesson_words") {
        com.example.english.ui.StudyLessonScreen(plants, kn, com.example.english.ui.LessonTab.Words, false, {}, {}, {}, {}, {}, "Meera", {})
    }

    @Test fun s34_quiz() = shot("34_quiz_answered") {
        com.example.english.ui.QuizScreen(plants.title, plants.quiz[1], 1, 5, 0, kn, {}, {}, {})
    }

    @Test fun s35_quiz_done() = shot("35_quiz_done") {
        com.example.english.ui.QuizDoneScreen(4, 5, 1f, "Talk about it with Meera", {}, {})
    }

    @Test fun s36_study_call() = shot("36_call_about_study") {
        CallScreen(
            TutorVoiceChoice.Female, kn, 150, OrbState.Speaking, 0.4f,
            listOf(Turn(true, "Great! Now, what three things does a plant need to make food?")),
            "", null, null, true, {}, {}, {}, {}, {},
            topicTitle = plants.title, question = plants.talk[1], questionLabel = "Question 2 of 4", handsFree = false
        )
    }

    @Test fun s37_pro_card() = shot("37_call_pro_upgrade") {
        CallScreen(
            TutorVoiceChoice.Female, kn, 120, OrbState.Listening, 0.3f,
            listOf(Turn(false, "I want to change my job because salary is less."), Turn(true, "That makes sense. What kind of job do you want?")),
            "", com.example.english.data.Correction("I want to change my job because salary is less.", "I'm looking for a new role with better pay.", "Sounds more professional in an interview.", null, live = true, pro = true),
            null, true, {}, {}, {}, {}, {}, handsFree = true
        )
    }

    @Test fun s38_read_aloud() = shot("38_read_aloud_result") {
        val p = com.example.english.data.ReadAloud.forLevel(1, 0)
        val r = com.example.english.data.ReadAloud.check(p.text, "I wake up at six I drink cup of tea then I help my mother in the kitchen I like quite mornings")
        com.example.english.ui.ReadAloudScreen(p, r, false, "", {}, {}, {}, {}, {})
    }

    @Test fun s39_talk60() = shot("39_talk_60_seconds") {
        com.example.english.ui.TopicTalkScreen("Tell me about yourself.", 37, true, "My name is Ravi. I am from Sindhanur. I am working in a shop", true, {}, {}, {})
    }

    @Test fun s40_talk_report() = shot("40_talk_report") {
        val r = com.example.english.data.TopicTalk.report("um my name is Ravi I am from Sindhanur um I am having two brothers actually I work in a shop and I like to talk to customers basically I want a better job", 60)
        com.example.english.ui.TalkReportScreen("Tell me about yourself.", r, kn, {}, {})
    }

    @Test fun s41_mission_done() = shot("41_home_mission_done") {
        HomeScreen(learner.copy(todayDone = setOf("talk60", "quiz", "words", "call")), {}, {}, {}, {}, {})
    }

    // Fluento 2.1: the next 7 features

    @Test fun s42_home_new_cards() = shot("42_home_mistake_lesson_and_reminder") {
        HomeScreen(learner, {}, {}, {}, {}, {}, mistakeLessonCount = 3, askReminder = true, reminderHour = 19)
    }

    @Test fun s43_read_aloud_tap() = shot("43_read_aloud_tap_red_word") {
        val p = com.example.english.data.ReadAloud.forLevel(1, 0)
        val r = com.example.english.data.ReadAloud.check(p.text, "I wake up at six I drink cup of tea then I help my mother in the kitchen I like quite mornings")
        val red = r.indexOfFirst { !it }
        com.example.english.ui.ReadAloudScreen(p, r, false, "", {}, {}, {}, {}, {}, speakingWord = red)
    }

    @Test fun s44_roleplay_pick() = shot("44_roleplay_pick_scene") {
        com.example.english.ui.RoleplayPickerScreen("Meera", {}, {})
    }

    @Test fun s45_roleplay_brief() = shot("45_roleplay_brief") {
        com.example.english.ui.RoleplayBriefScreen(com.example.english.data.Scenarios.all[2], "Meera", {}, {})
    }

    @Test fun s46_roleplay_call() = shot("46_roleplay_call") {
        CallScreen(
            TutorVoiceChoice.Female, kn, 140, OrbState.Speaking, 0.4f,
            listOf(Turn(true, "Hello, please sit. What is the problem?"), Turn(false, "I am having cough since two days."), Turn(true, "Since when do you have this?")),
            "", com.example.english.data.Correction("I am having cough since two days.", "I've had a cough for two days.", "Use \"for\" with a length of time.", "ಸಮಯದ ಅವಧಿಗೆ \"for\" ಬಳಸಿ.", live = true),
            null, true, {}, {}, {}, {}, {}, topicTitle = "🩺 At the doctor"
        )
    }

    @Test fun s47_interview_setup() = shot("47_interview_setup") {
        com.example.english.ui.InterviewSetupScreen("Sales executive", "We need a field sales executive for Raichur district. Good communication in Kannada and English, two-wheeler, basic Excel.", {}, {}, {}, {})
    }

    @Test fun s48_interview_call() = shot("48_interview_call") {
        CallScreen(
            TutorVoiceChoice.Male, kn, 420, OrbState.Listening, 0.5f,
            listOf(Turn(true, "This job needs communication. Tell me about a time you used it.")),
            "Last year in my shop one customer was angry about", null, null, true, {}, {}, {}, {}, {},
            topicTitle = "Interview · Sales executive"
        )
    }

    @Test fun s49_interview_result() = shot("49_interview_score") {
        com.example.english.ui.InterviewResultScreen(
            "Sales executive",
            com.example.english.data.InterviewScore(72, "Clear introduction and a real example from your shop.", "Give numbers: how many customers, how much sales grew.", "ಉತ್ತರಕ್ಕೆ ಒಂದು ನಿಜವಾದ ಉದಾಹರಣೆ ಮತ್ತು ಸಂಖ್ಯೆ ಸೇರಿಸಿ.", fromTutor = true),
            kn, 1f, {}, {}
        )
    }

    @Test fun s50_mistake_lesson() = shot("50_mistake_lesson") {
        com.example.english.ui.MistakeLessonScreen(
            com.example.english.ui.MistakeLessonItem("I am having two brothers.", "I have two brothers.", "Use \"have\" for family and things you own.", "ಕುಟುಂಬದ ಬಗ್ಗೆ \"I have\" ಬಳಸಿ."),
            0, 3, kn, false, "I have two brothers", true, {}, {}, {}, {}
        )
    }

    @Test fun s51_article_link() = shot("51_learn_article_link") {
        com.example.english.ui.StudyLinkScreen(com.example.english.data.StudyKind.Article, "https://www.thehindu.com/news/national/…", null, false, {}, {}, {}, {})
    }

    @Test fun s52_learn_hub() = shot("52_learn_hub_with_article") {
        com.example.english.ui.LearnHubScreen(learner, listOf(com.example.english.data.DemoStudy.photosynthesis), null, {}, {})
    }

    @Test fun s53_profile_memory() = shot("53_profile_reminder_and_memory") {
        ProfileScreen(
            learner, true, true, false, {}, {}, {}, {}, {}, {},
            reminderOn = true, reminderHour = 19,
            memory = listOf(
                com.example.english.voice.MemoryNote("Ravi talked about his mobile shop and the Diwali rush. Ask how the sale went.", "2026-12-22"),
                com.example.english.voice.MemoryNote("Ravi has an interview for a sales job on Monday. Ask how he prepared.", "2026-12-21")
            )
        )
    }

    // Personal roadmap

    private val plan = com.example.english.data.RoadmapPlanner.create(Goal.Daily, linkedMapOf("Fluency" to 40, "Grammar" to 45, "Words" to 35, "Clarity" to 52), 1, 10, 20_810)
    private val planEval = com.example.english.data.RoadmapPlanner.evaluate(
        plan, plan.startDay + 12, (plan.startDay until plan.startDay + 12).associateWith { 45 + (it - plan.startDay).toInt() },
        (plan.startDay until plan.startDay + 12).toSet() - (plan.startDay + 4)
    )

    @Test fun s54_roadmap_reveal() = shot("54_roadmap_after_test") {
        com.example.english.ui.RoadmapRevealScreen(plan, 1f) {}
    }

    @Test fun s55_home_plan() = shot("55_home_with_plan") {
        HomeScreen(learner, {}, {}, {}, {}, {}, planCard = {
            com.example.english.ui.RoadmapHomeCard(plan, planEval, 4, 1, {}, {})
        })
    }

    @Test fun s56_home_make_plan() = shot("56_home_make_plan") {
        HomeScreen(learner, {}, {}, {}, {}, {}, planCard = { com.example.english.ui.MakePlanCard {} })
    }

    @Test fun s57_today_lesson() = shot("57_today_lesson") {
        val lesson = com.example.english.data.RoadmapPlanner.todayLesson(plan, linkedMapOf("Fluency" to 58, "Grammar" to 49, "Words" to 61, "Clarity" to 63), 3, 1)
        com.example.english.ui.TodayLessonScreen(plan.startDay + 12, lesson, setOf("words"), {}, {})
    }

    @Test fun s58_roadmap_screen() = shot("58_roadmap_progress") {
        com.example.english.ui.RoadmapScreen(
            plan.copy(endDay = planEval.newEndDay), planEval, linkedMapOf("Fluency" to 58, "Grammar" to 49, "Words" to 61, "Clarity" to 63),
            listOf(Triple(plan.startDay + 12, planEval.progress, planEval.note), Triple(plan.startDay + 11, 38, "On track. Keep your daily lesson going.")),
            false, {}, {}
        )
    }

    @Test fun s59_final_result() = shot("59_final_test_result") {
        com.example.english.ui.FinalResultScreen(
            com.example.english.data.RoadmapPlanner.Comparison(plan.startScores, linkedMapOf("Fluency" to 72, "Grammar" to 70, "Words" to 68, "Clarity" to 77), 1, 3, 74),
            1f, {}, {}
        )
    }
}
