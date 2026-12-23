package com.example.english.data

import org.json.JSONArray
import org.json.JSONObject

/** "Learn from anything": a PDF, YouTube or article link, video or photo of notes, read by the server into a lesson. */
enum class StudyKind(val key: String, val label: String, val hint: String) {
    Pdf("pdf", "PDF", "Notes, a chapter, a resume"),
    YouTube("youtube", "YouTube link", "Any public video"),
    Article("article", "News or article link", "A free news page or blog"),
    Video("video", "Video", "From your phone, up to 50 MB"),
    Photo("photo", "Photo of notes", "Book page or handwritten notes");

    companion object { fun of(key: String?) = entries.firstOrNull { it.key == key } ?: Pdf }
}

enum class StudyStatus { Reading, Ready, Failed }

data class StudyPoint(val en: String, val native: String)
data class StudyWord(val word: String, val meaning: String, val example: String)
data class QuizQuestion(val q: String, val options: List<String>, val answer: Int, val why: String)
data class TalkQuestion(val en: String, val native: String)

data class Study(
    val id: String,
    val kind: StudyKind,
    val title: String,
    val status: StudyStatus,
    val error: String? = null,
    val createdAt: String = "",
    val summaryEn: String = "",
    val summaryNative: String = "",
    val points: List<StudyPoint> = emptyList(),
    val words: List<StudyWord> = emptyList(),
    val quiz: List<QuizQuestion> = emptyList(),
    val talk: List<TalkQuestion> = emptyList()
) {
    companion object {
        /** Parses one en_studies row as PostgREST returns it. */
        fun fromRow(o: JSONObject): Study {
            val r = o.optJSONObject("result")
            fun arr(name: String): JSONArray = r?.optJSONArray(name) ?: JSONArray()
            fun <T> JSONArray.map(f: (JSONObject) -> T?): List<T> = (0 until length()).mapNotNull { i -> optJSONObject(i)?.let(f) }
            val status = when (o.optString("status")) { "ready" -> StudyStatus.Ready; "failed" -> StudyStatus.Failed; else -> StudyStatus.Reading }
            return Study(
                id = o.optString("id"),
                kind = StudyKind.of(o.optString("kind")),
                title = o.optString("title").takeIf { it.isNotBlank() && it != "null" } ?: r?.optString("title")?.takeIf { it.isNotBlank() } ?: "Your study",
                status = status,
                error = o.optString("error").takeIf { it.isNotBlank() && it != "null" },
                createdAt = o.optString("created_at"),
                summaryEn = r?.optString("summary_en").orEmpty(),
                summaryNative = r?.optString("summary_native").orEmpty(),
                points = arr("points").map { StudyPoint(it.optString("en"), it.optString("native")) },
                words = arr("words").map { StudyWord(it.optString("word"), it.optString("meaning"), it.optString("example")) },
                quiz = arr("quiz").map { q ->
                    val opts = q.optJSONArray("options") ?: return@map null
                    QuizQuestion(q.optString("q"), (0 until opts.length()).map { opts.optString(it) }, q.optInt("answer"), q.optString("why"))
                }.filter { it.options.size == 4 && it.answer in 0..3 },
                talk = (0 until arr("talk").length()).mapNotNull { i ->
                    val t = arr("talk").opt(i)
                    when (t) {
                        is JSONObject -> TalkQuestion(t.optString("en"), t.optString("native"))
                        is String -> TalkQuestion(t, "")
                        else -> null
                    }
                }.filter { it.en.isNotBlank() }
            )
        }
    }
}

/** Sample lesson for first-run screens and screenshot tests (a class 10 science chapter, Kannada learner). */
object DemoStudy {
    val photosynthesis = Study(
        id = "demo-1", kind = StudyKind.Pdf, title = "How plants make food", status = StudyStatus.Ready,
        summaryEn = "Plants make their own food. This is called photosynthesis. Leaves take in sunlight, water and air. " +
            "A green colour called chlorophyll catches the sunlight. The plant makes sugar for energy and gives out oxygen.",
        summaryNative = "ಸಸ್ಯಗಳು ತಮ್ಮ ಆಹಾರವನ್ನು ತಾವೇ ತಯಾರಿಸುತ್ತವೆ. ಇದನ್ನು ದ್ಯುತಿಸಂಶ್ಲೇಷಣೆ ಎನ್ನುತ್ತಾರೆ. ಎಲೆಗಳು ಸೂರ್ಯನ ಬೆಳಕು, ನೀರು ಮತ್ತು ಗಾಳಿಯನ್ನು ಬಳಸುತ್ತವೆ. " +
            "ಕ್ಲೋರೋಫಿಲ್ ಎಂಬ ಹಸಿರು ಬಣ್ಣ ಬೆಳಕನ್ನು ಹಿಡಿಯುತ್ತದೆ. ಸಸ್ಯ ಶಕ್ತಿಗಾಗಿ ಸಕ್ಕರೆ ಮಾಡುತ್ತದೆ ಮತ್ತು ಆಮ್ಲಜನಕ ಬಿಡುತ್ತದೆ.",
        points = listOf(
            StudyPoint("Leaves are the plant's kitchen.", "ಎಲೆಗಳು ಸಸ್ಯದ ಅಡುಗೆಮನೆ."),
            StudyPoint("Plants need sunlight, water and carbon dioxide.", "ಸಸ್ಯಕ್ಕೆ ಬೆಳಕು, ನೀರು, ಕಾರ್ಬನ್ ಡೈಆಕ್ಸೈಡ್ ಬೇಕು."),
            StudyPoint("Chlorophyll makes leaves green.", "ಕ್ಲೋರೋಫಿಲ್ ಎಲೆಗಳನ್ನು ಹಸಿರಾಗಿಸುತ್ತದೆ."),
            StudyPoint("Plants give us the oxygen we breathe.", "ನಾವು ಉಸಿರಾಡುವ ಆಮ್ಲಜನಕ ಸಸ್ಯಗಳಿಂದ ಬರುತ್ತದೆ.")
        ),
        words = listOf(
            StudyWord("Sunlight", "ಸೂರ್ಯನ ಬೆಳಕು", "Leaves need sunlight to make food."),
            StudyWord("Energy", "ಶಕ್ತಿ", "Sugar gives the plant energy to grow."),
            StudyWord("Breathe", "ಉಸಿರಾಡು", "We breathe the oxygen that plants give."),
            StudyWord("Absorb", "ಹೀರಿಕೊಳ್ಳು", "Roots absorb water from the soil."),
            StudyWord("Process", "ಪ್ರಕ್ರಿಯೆ", "Photosynthesis is a slow process."),
            StudyWord("Produce", "ಉತ್ಪಾದಿಸು", "Plants produce oxygen in the day.")
        ),
        quiz = listOf(
            QuizQuestion("What do leaves use to make food?", listOf("Only soil", "Sunlight, water and air", "Milk and sugar", "Moonlight"), 1, "ಎಲೆಗಳು ಬೆಳಕು, ನೀರು ಮತ್ತು ಗಾಳಿಯಿಂದ ಆಹಾರ ಮಾಡುತ್ತವೆ."),
            QuizQuestion("Why are leaves green?", listOf("Because of water", "Because of chlorophyll", "Because of the sun", "Because of oxygen"), 1, "ಕ್ಲೋರೋಫಿಲ್ ಹಸಿರು ಬಣ್ಣದ್ದು."),
            QuizQuestion("What does the plant give out?", listOf("Oxygen", "Smoke", "Salt", "Carbon dioxide only"), 0, "ಸಸ್ಯ ಆಮ್ಲಜನಕ ಬಿಡುತ್ತದೆ."),
            QuizQuestion("What is the food a plant makes?", listOf("Rice", "Oil", "Sugar", "Protein"), 2, "ಸಸ್ಯ ಸಕ್ಕರೆಯನ್ನು ಆಹಾರವಾಗಿ ಮಾಡುತ್ತದೆ."),
            QuizQuestion("Which part of the plant takes in water?", listOf("Flowers", "Roots", "Fruits", "Seeds"), 1, "ಬೇರುಗಳು ನೀರನ್ನು ಹೀರಿಕೊಳ್ಳುತ್ತವೆ.")
        ),
        talk = listOf(
            TalkQuestion("In your own words, what is photosynthesis?", "ನಿಮ್ಮ ಮಾತಿನಲ್ಲಿ, ದ್ಯುತಿಸಂಶ್ಲೇಷಣೆ ಎಂದರೇನು?"),
            TalkQuestion("What three things does a plant need to make food?", "ಆಹಾರ ಮಾಡಲು ಸಸ್ಯಕ್ಕೆ ಯಾವ ಮೂರು ವಸ್ತುಗಳು ಬೇಕು?"),
            TalkQuestion("Why are plants important for us?", "ನಮಗೆ ಸಸ್ಯಗಳು ಏಕೆ ಮುಖ್ಯ?"),
            TalkQuestion("What would happen if there was no sunlight?", "ಸೂರ್ಯನ ಬೆಳಕು ಇಲ್ಲದಿದ್ದರೆ ಏನಾಗುತ್ತಿತ್ತು?")
        )
    )

    val recent = listOf(
        photosynthesis,
        Study("demo-2", StudyKind.YouTube, "Job interview tips", StudyStatus.Ready, createdAt = "yesterday"),
        Study("demo-3", StudyKind.Photo, "Reading…", StudyStatus.Reading)
    )
}
