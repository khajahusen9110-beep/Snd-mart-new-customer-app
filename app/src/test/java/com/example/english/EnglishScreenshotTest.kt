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
import com.example.english.ui.DemoRooms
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
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) { PracticeHubScreen(learner) {} }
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
        PronunciationScreen("opportunity", listOf("op" to 2, "por" to 2, "tu" to 1, "ni" to 2, "ty" to 0), "Say the last part softly: “tee”, not “tie”.", false, {}, {})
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
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.weight(1f)) { PeopleScreen(learner, DemoRooms.list, {}, {}) }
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

    @Test fun s21_plans() = shot("21_plans") { PlansScreen("plus", {}, {}, {}) }

    @Test fun s22_profile() = shot("22_profile_settings") {
        ProfileScreen(learner, true, true, false, {}, {}, {}, {}, {}, {}, {}, {})
    }

    @Test fun s23_home_tamil() = shot("23_home_tamil") {
        HomeScreen(learner.copy(name = "Kavya", language = Languages.byCode("ta-IN"), tutor = TutorVoiceChoice.Male, goal = Goal.Office, streakDays = 12), {}, {}, {}, {}, {})
    }
}
