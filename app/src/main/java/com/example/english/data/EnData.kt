package com.example.english.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import com.example.english.theme.En
import com.example.english.theme.EnFonts

/**
 * Static content for v1. Native-language lines are short and should be checked by a native speaker
 * of each language before launch (noted in the research doc).
 */
data class HelpLanguage(
    val code: String,          // BCP-47, also what Sarvam STT/TTS takes later (kn-IN, hi-IN ...)
    val english: String,
    val native: String,
    val script: FontFamily,
    val hello: String,
    val stuckHint: String,     // "Stuck? Say it in <language>"
    val dailyLine: String,     // "Speak a little every day"
    val tint: Color
)

object Languages {
    val all = listOf(
        HelpLanguage("kn-IN", "Kannada", "ಕನ್ನಡ", EnFonts.Kannada, "ನಮಸ್ಕಾರ", "ಸಿಕ್ಕಿಹಾಕಿಕೊಂಡಿರಾ? ಕನ್ನಡದಲ್ಲಿ ಹೇಳಿ", "ಪ್ರತಿದಿನ ಸ್ವಲ್ಪ ಮಾತನಾಡಿ", En.Marigold),
        HelpLanguage("hi-IN", "Hindi", "हिन्दी", EnFonts.Devanagari, "नमस्ते", "अटक गए? हिन्दी में बोलिए", "हर दिन थोड़ा बोलिए", En.Coral),
        HelpLanguage("te-IN", "Telugu", "తెలుగు", EnFonts.Telugu, "నమస్కారం", "ఆగిపోయారా? తెలుగులో చెప్పండి", "ప్రతిరోజూ కొంచెం మాట్లాడండి", En.Sky),
        HelpLanguage("ta-IN", "Tamil", "தமிழ்", EnFonts.Tamil, "வணக்கம்", "தடுமாறுகிறீர்களா? தமிழில் சொல்லுங்கள்", "தினமும் கொஞ்சம் பேசுங்கள்", En.Leaf),
        HelpLanguage("ml-IN", "Malayalam", "മലയാളം", EnFonts.Malayalam, "നമസ്കാരം", "കുടുങ്ങിയോ? മലയാളത്തിൽ പറയൂ", "ദിവസവും കുറച്ച് സംസാരിക്കൂ", En.Violet),
        HelpLanguage("mr-IN", "Marathi", "मराठी", EnFonts.Devanagari, "नमस्कार", "अडकलात? मराठीत बोला", "रोज थोडं बोला", En.Lotus),
        HelpLanguage("bn-IN", "Bengali", "বাংলা", EnFonts.Bengali, "নমস্কার", "আটকে গেছেন? বাংলায় বলুন", "প্রতিদিন একটু বলুন", En.Amber),
        HelpLanguage("gu-IN", "Gujarati", "ગુજરાતી", EnFonts.Gujarati, "નમસ્તે", "અટકી ગયા? ગુજરાતીમાં બોલો", "રોજ થોડું બોલો", En.Indigo),
        HelpLanguage("pa-IN", "Punjabi", "ਪੰਜਾਬੀ", EnFonts.Gurmukhi, "ਸਤ ਸ੍ਰੀ ਅਕਾਲ", "ਅਟਕ ਗਏ? ਪੰਜਾਬੀ ਵਿੱਚ ਬੋਲੋ", "ਹਰ ਰੋਜ਼ ਥੋੜ੍ਹਾ ਬੋਲੋ", En.MarigoldDeep),
        HelpLanguage("od-IN", "Odia", "ଓଡ଼ିଆ", EnFonts.Odia, "ନମସ୍କାର", "ଅଟକି ଗଲେ? ଓଡ଼ିଆରେ କୁହନ୍ତୁ", "ପ୍ରତିଦିନ ଟିକେ କୁହନ୍ତୁ", En.Leaf)
    )
    fun byCode(code: String?) = all.firstOrNull { it.code == code } ?: all.first()
}

/** 7 levels on the CEFR scale, 5 steps each (research doc "Level system"). */
data class Level(val number: Int, val name: String, val cefr: String, val canDo: String, val helpPercent: Int, val color: Color)

object Levels {
    val all = listOf(
        Level(0, "Shuruaat", "Pre-A1", "Greet, say your name, place and numbers", 80, En.Sky),
        Level(1, "Basic", "A1", "Talk about yourself for 30 seconds", 50, En.Leaf),
        Level(2, "Daily talk", "A2", "1 minute about your day", 30, En.Marigold),
        Level(3, "Confident", "B1", "2 minutes on a story or opinion", 10, En.Coral),
        Level(4, "Fluent", "B2", "3-5 minutes, handle interruptions", 0, En.Violet),
        Level(5, "Professional", "C1", "Explain, convince, right tone", 0, En.Indigo),
        Level(6, "Expert", "C2", "Public speaking, teach others", 0, En.IndigoDeep)
    )
}

enum class Goal(val title: String, val subtitle: String, val emoji: String) {
    Interview("Job interview", "Answer HR questions with confidence", "💼"),
    Office("Office and work", "Meetings, calls, customers", "🏢"),
    Daily("Daily talk", "Shops, travel, friends", "☕"),
    Study("Studies", "College, viva, presentations", "🎓"),
    Business("My business", "Talk to customers and suppliers", "🏪"),
    Confidence("Just confidence", "Stop feeling shy", "🌱")
}

enum class TutorVoiceChoice(val label: String, val tutorName: String, val line: String) {
    Female("Female voice", "Meera", "Hi! I'm Meera. Take your time, I'm listening."),
    Male("Male voice", "Arjun", "Hello! I'm Arjun. Let's talk slowly, no hurry.")
}

data class Plan(val id: String, val name: String, val pricePerMonth: Int, val aiMinutes: String, val note: String, val highlight: Boolean = false)

object Plans {
    val all = listOf(
        Plan("free", "Free", 0, "3 min AI call every day", "Unlimited practice drills"),
        Plan("starter", "Starter", 99, "30 min AI call / month", "Unlimited drills, mistake notebook"),
        Plan("plus", "Plus", 199, "90 min AI call / month", "Real-person practice, roleplays", highlight = true),
        Plan("pro", "Pro", 349, "200 min AI call / month", "Interview simulator, weekly voice report")
    )
}

/** One correction the tutor shows after (never during) the learner's turn. */
/**
 * A "better way to say it" card. [live] cards come from the AI tutor, whose native line is in the learner's own
 * language; the on-phone rules only have Kannada lines so far. [pro] marks a "say it like a pro" upgrade.
 */
data class Correction(val said: String, val better: String, val why: String, val nativeWhy: String? = null, val live: Boolean = false, val pro: Boolean = false)

/**
 * Common Indian-English patterns the scripted tutor can catch on-device in v1.
 * The real AI tutor (Sarvam LLM behind LiveKit) replaces this, but keeps the same output shape.
 */
object CommonMistakes {
    private data class Rule(val pattern: Regex, val fix: (MatchResult) -> String, val why: String, val kn: String)

    private val rules = listOf(
        Rule(Regex("\\bi am having (a|an|two|one|many)\\b", RegexOption.IGNORE_CASE), { "I have ${it.groupValues[1]}" },
            "For things you own, say \"I have\", not \"I am having\".", "ಸ್ವಂತ ವಸ್ತುಗಳಿಗೆ \"I have\" ಹೇಳಿ."),
        Rule(Regex("\\b(he|she|it) don't\\b", RegexOption.IGNORE_CASE), { "${it.groupValues[1]} doesn't" },
            "With he / she / it, use \"doesn't\".", "he / she / it ಜೊತೆ \"doesn't\" ಬಳಸಿ."),
        Rule(Regex("\\bmyself is\\b", RegexOption.IGNORE_CASE), { "My name is" },
            "Say \"My name is ...\" or \"I am ...\".", "\"My name is ...\" ಎಂದು ಹೇಳಿ."),
        Rule(Regex("\\bmy native is\\b", RegexOption.IGNORE_CASE), { "I am from" },
            "Say \"I am from ...\" for your home town.", "ಊರಿಗೆ \"I am from ...\" ಹೇಳಿ."),
        Rule(Regex("\\bdo the needful\\b", RegexOption.IGNORE_CASE), { "please help with this" },
            "\"Do the needful\" sounds old. Say what you need clearly.", "ಏನು ಬೇಕು ಎಂದು ನೇರವಾಗಿ ಹೇಳಿ."),
        Rule(Regex("\\b(i|we|they) (is)\\b", RegexOption.IGNORE_CASE), { "${it.groupValues[1]} ${if (it.groupValues[1].equals("i", true)) "am" else "are"}" },
            "I am, we are, they are.", "I am, we are, they are."),
        Rule(Regex("\\bi am (working|studying|living) (here|in [a-z]+) since\\b", RegexOption.IGNORE_CASE), { "I have been ${it.groupValues[1]} ${it.groupValues[2]} since" },
            "With \"since\", say \"I have been ...ing\".", "\"since\" ಜೊತೆ \"I have been ...ing\" ಬಳಸಿ."),
        Rule(Regex("\\byesterday i (go|eat|see|come|do)\\b", RegexOption.IGNORE_CASE), { m ->
            val past = mapOf("go" to "went", "eat" to "ate", "see" to "saw", "come" to "came", "do" to "did")
            "Yesterday I ${past[m.groupValues[1].lowercase()]}"
        }, "For yesterday, use the past form.", "ನಿನ್ನೆ ಬಗ್ಗೆ ಹೇಳುವಾಗ past form ಬಳಸಿ."),
        Rule(Regex("\\bcan you (repeat|tell) (it )?again\\b", RegexOption.IGNORE_CASE), { "Can you say that again" },
            "\"Repeat again\" says \"again\" twice. Say \"Can you say that again?\"", "\"repeat\" ಎಂದರೆ ಈಗಾಗಲೇ \"again\"."),
        Rule(Regex("\\bi didn't (went|ate|saw|came|did)\\b", RegexOption.IGNORE_CASE), { m ->
            val base = mapOf("went" to "go", "ate" to "eat", "saw" to "see", "came" to "come", "did" to "do")
            "I didn't ${base[m.groupValues[1].lowercase()]}"
        }, "After \"didn't\", use the simple form.", "\"didn't\" ನಂತರ simple form ಬಳಸಿ.")
    )

    fun find(sentence: String): List<Correction> = rules.mapNotNull { r ->
        r.pattern.find(sentence)?.let { m ->
            val better = sentence.replaceRange(m.range, r.fix(m))
            Correction(said = sentence, better = better.replaceFirstChar { it.uppercase() }, why = r.why, nativeWhy = r.kn)
        }
    }
}

/** Demo progress used by first-run screens and screenshot tests until the backend is wired. */
data class LearnerSnapshot(
    val name: String,
    val language: HelpLanguage,
    val level: Level,
    val step: Int,               // 1..5 inside the level
    val streakDays: Int,
    val todayMinutesDone: Int,
    val todayMinutesGoal: Int,
    val freeCallSecondsLeft: Int,
    val xp: Int,
    val weekMinutes: List<Int>,  // Mon..Sun
    val scores: Map<String, Int>,
    val tutor: TutorVoiceChoice,
    val goal: Goal,
    val todayDone: Set<String> = emptySet()   // "words", "call", "grammar", "pronunciation"
)

object Demo {
    val learner = LearnerSnapshot(
        name = "Ravi",
        language = Languages.byCode("kn-IN"),
        level = Levels.all[1],
        step = 3,
        streakDays = 6,
        todayMinutesDone = 6,
        todayMinutesGoal = 10,
        freeCallSecondsLeft = 180,
        xp = 1240,
        weekMinutes = listOf(8, 12, 10, 0, 14, 9, 6),
        scores = linkedMapOf("Fluency" to 58, "Grammar" to 64, "Words" to 52, "Clarity" to 71),
        tutor = TutorVoiceChoice.Female,
        goal = Goal.Interview,
        todayDone = setOf("words", "call")
    )

    val corrections = listOf(
        Correction("I am having two brothers.", "I have two brothers.", "For family and things you own, say \"I have\".", "ಸ್ವಂತ ವಸ್ತು ಅಥವಾ ಕುಟುಂಬಕ್ಕೆ \"I have\" ಹೇಳಿ."),
        Correction("Yesterday I go to Raichur.", "Yesterday I went to Raichur.", "For yesterday, use the past form: go → went.", "ನಿನ್ನೆ ಬಗ್ಗೆ: go → went."),
        Correction("My native is Sindhanur.", "I am from Sindhanur.", "Say \"I am from ...\" for your home town.", "ಊರಿಗೆ \"I am from ...\" ಹೇಳಿ.")
    )

    val words = listOf(
        Triple("Confident", "ಆತ್ಮವಿಶ್ವಾಸ", "I feel confident when I practise every day."),
        Triple("Opportunity", "ಅವಕಾಶ", "This job is a good opportunity for me."),
        Triple("Experience", "ಅನುಭವ", "I have two years of experience in sales.")
    )
}

/**
 * Everyday words with their meaning in each help language. Three a day, in order.
 * Meanings still need a native speaker's check before launch (noted in the research doc).
 */
object WordBank {
    data class Word(val word: String, val example: String, val meanings: Map<String, String>)

    private fun m(hi: String, kn: String, te: String, ta: String, ml: String, mr: String, bn: String, gu: String, pa: String, od: String) =
        mapOf("hi-IN" to hi, "kn-IN" to kn, "te-IN" to te, "ta-IN" to ta, "ml-IN" to ml, "mr-IN" to mr, "bn-IN" to bn, "gu-IN" to gu, "pa-IN" to pa, "od-IN" to od)

    val all = listOf(
        Word("Confident", "I feel confident when I practise every day.", m("आत्मविश्वासी", "ಆತ್ಮವಿಶ್ವಾಸ", "ఆత్మవిశ్వాసం", "தன்னம்பிக்கை", "ആത്മവിശ്വാസം", "आत्मविश्वासू", "আত্মবিশ্বাসী", "આત્મવિશ્વાસુ", "ਆਤਮਵਿਸ਼ਵਾਸੀ", "ଆତ୍ମବିଶ୍ୱାସୀ")),
        Word("Opportunity", "This job is a good opportunity for me.", m("अवसर", "ಅವಕಾಶ", "అవకాశం", "வாய்ப்பு", "അവസരം", "संधी", "সুযোগ", "તક", "ਮੌਕਾ", "ସୁଯୋଗ")),
        Word("Experience", "I have two years of experience in sales.", m("अनुभव", "ಅನುಭವ", "అనుభవం", "அனுபவம்", "അനുഭവം", "अनुभव", "অভিজ্ঞতা", "અનુભવ", "ਤਜਰਬਾ", "ଅଭିଜ୍ଞତା")),
        Word("Improve", "I want to improve my English.", m("सुधारना", "ಸುಧಾರಿಸು", "మెరుగుపరచు", "மேம்படுத்து", "മെച്ചപ്പെടുത്തുക", "सुधारणे", "উন্নতি করা", "સુધારવું", "ਸੁਧਾਰਨਾ", "ଉନ୍ନତି କରିବା")),
        Word("Practice", "A little practice every day helps a lot.", m("अभ्यास", "ಅಭ್ಯಾಸ", "అభ్యాసం", "பயிற்சி", "പരിശീലനം", "सराव", "অনুশীলন", "અભ્યાસ", "ਅਭਿਆਸ", "ଅଭ୍ୟାସ")),
        Word("Mistake", "It's okay to make a mistake.", m("गलती", "ತಪ್ಪು", "తప్పు", "தவறு", "തെറ്റ്", "चूक", "ভুল", "ભૂલ", "ਗਲਤੀ", "ଭୁଲ")),
        Word("Explain", "Can you explain it again, please?", m("समझाना", "ವಿವರಿಸು", "వివరించు", "விளக்கு", "വിശദീകരിക്കുക", "समजावणे", "ব্যাখ্যা করা", "સમજાવવું", "ਸਮਝਾਉਣਾ", "ବୁଝାଇବା")),
        Word("Comfortable", "I am comfortable speaking with my friends.", m("सहज", "ಆರಾಮದಾಯಕ", "సౌకర్యంగా", "வசதியான", "സുഖപ്രദമായ", "सहज", "স্বচ্ছন্দ", "આરામદાયક", "ਸਹਿਜ", "ସହଜ")),
        Word("Prepare", "I prepare for my interview every evening.", m("तैयारी करना", "ತಯಾರಿ ಮಾಡು", "సిద్ధం చేయు", "தயார் செய்", "തയ്യാറെടുക്കുക", "तयारी करणे", "প্রস্তুতি নেওয়া", "તૈયારી કરવી", "ਤਿਆਰੀ ਕਰਨਾ", "ପ୍ରସ୍ତୁତ ହେବା")),
        Word("Decide", "I need to decide by Friday.", m("फ़ैसला करना", "ನಿರ್ಧರಿಸು", "నిర్ణయించు", "முடிவு செய்", "തീരുമാനിക്കുക", "ठरवणे", "সিদ্ধান্ত নেওয়া", "નક્કી કરવું", "ਫੈਸਲਾ ਕਰਨਾ", "ନିଷ୍ପତ୍ତି ନେବା")),
        Word("Achieve", "You can achieve your goal step by step.", m("हासिल करना", "ಸಾಧಿಸು", "సాధించు", "அடை", "നേടുക", "साध्य करणे", "অর্জন করা", "પ્રાપ્ત કરવું", "ਹਾਸਲ ਕਰਨਾ", "ହାସଲ କରିବା")),
        Word("Patient", "My tutor is very patient with me.", m("धैर्यवान", "ತಾಳ್ಮೆಯುಳ್ಳ", "ఓపికగల", "பொறுமையான", "ക്ഷമയുള്ള", "संयमी", "ধৈর্যশীল", "ધીરજવાળું", "ਸਬਰ ਵਾਲਾ", "ଧୈର୍ଯ୍ୟଶୀଳ"))
    )

    /** Today's three words; the set moves on every day. */
    fun today(dayNumber: Long = System.currentTimeMillis() / 86_400_000L): List<Word> {
        val start = ((dayNumber % (all.size / 3)) * 3).toInt()
        return all.subList(start, start + 3)
    }
}

/** Words that many Indian speakers find hard to say; checked with the phone's speech recogniser. */
object PronunciationWords {
    data class Item(val word: String, val ipa: String, val parts: List<String>, val tip: String)

    val all = listOf(
        Item("opportunity", "/ˌɒp.əˈtjuː.nə.ti/", listOf("op", "por", "tu", "ni", "ty"), "Push on \"TU\": op-por-TU-ni-ty."),
        Item("vegetable", "/ˈvedʒ.tə.bəl/", listOf("veg", "ta", "ble"), "Say 3 parts: VEJ-tuh-bul, not ve-ge-ta-ble."),
        Item("comfortable", "/ˈkʌmf.tə.bəl/", listOf("comf", "ta", "ble"), "Say 3 parts: KUMF-tuh-bul."),
        Item("development", "/dɪˈvel.əp.mənt/", listOf("de", "vel", "op", "ment"), "Push on \"VEL\": de-VEL-op-ment."),
        Item("temperature", "/ˈtem.prə.tʃə/", listOf("tem", "pra", "ture"), "Say TEM-pruh-chur, 3 parts.")
    )
}
