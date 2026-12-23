package com.example.english.data

import kotlin.math.max
import kotlin.math.roundToInt

/** Read aloud: short passages by level band. The phone's speech recogniser checks each word (free, offline on most phones). */
object ReadAloud {
    data class Passage(val title: String, val text: String)

    private val easy = listOf(
        Passage("My morning", "I wake up at six. I drink a cup of tea. Then I help my mother in the kitchen. I like quiet mornings."),
        Passage("At the shop", "I go to the shop near my house. I buy milk, bread and rice. The shopkeeper is very friendly. He always smiles.")
    )
    private val middle = listOf(
        Passage("A new job", "Last month I started a new job in an office. The work was difficult at first, but my team helped me. Now I feel more confident every day."),
        Passage("Saving money", "Saving a little money every month is a good habit. It helps us when we have an emergency. I try to save before I spend.")
    )
    private val hard = listOf(
        Passage("Learning a language", "Learning to speak a new language takes patience. Mistakes are a natural part of the process, and every conversation makes you a little more fluent."),
        Passage("Working from home", "Many companies now allow people to work from home. It saves travel time, but it also requires discipline and clear communication with the team.")
    )

    fun forLevel(level: Int, day: Long = System.currentTimeMillis() / 86_400_000L): Passage {
        val band = when { level <= 1 -> easy; level <= 3 -> middle; else -> hard }
        return band[(day % band.size).toInt()]
    }

    /** Words of the passage as shown, and their plain lowercase form for matching. */
    fun words(text: String): List<Pair<String, String>> =
        text.split(Regex("\\s+")).filter { it.isNotBlank() }.map { it to clean(it) }

    fun clean(w: String) = w.lowercase().replace(Regex("[^a-z']"), "")

    /**
     * Marks each passage word as read (true) or missed/misread (false), by the longest common run of words
     * between the passage and what the phone heard. Null before the learner has read.
     */
    fun check(text: String, heard: String): List<Boolean> {
        val a = words(text).map { it.second }
        val b = heard.split(Regex("\\s+")).map(::clean).filter { it.isNotBlank() }
        val dp = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) {
            dp[i][j] = if (a[i] == b[j]) dp[i + 1][j + 1] + 1 else max(dp[i + 1][j], dp[i][j + 1])
        }
        val ok = BooleanArray(a.size)
        var i = 0; var j = 0
        while (i < a.size && j < b.size) {
            when {
                a[i] == b[j] -> { ok[i] = true; i++; j++ }
                dp[i + 1][j] >= dp[i][j + 1] -> i++
                else -> j++
            }
        }
        return ok.toList()
    }
}

/** 60-second speaking: a topic, a minute of talking, and a report made on the phone. */
object TopicTalk {
    fun topicFor(goal: Goal, day: Long = System.currentTimeMillis() / 86_400_000L): String {
        val list = when (goal) {
            Goal.Interview -> listOf("Tell me about yourself.", "What is your biggest strength?", "Why should we hire you?", "Where do you see yourself in five years?")
            Goal.Office -> listOf("Describe your work day.", "Talk about a problem you solved at work.", "How do you work in a team?")
            Goal.Study -> listOf("Talk about your favourite subject.", "How do you prepare for exams?", "What do you want to study next?")
            Goal.Business -> listOf("Describe your business to a new customer.", "How do you handle an unhappy customer?", "What makes your product special?")
            else -> listOf("Talk about your home town.", "Describe your best friend.", "What did you do last weekend?", "What is your favourite food and why?")
        }
        return list[(day % list.size).toInt()]
    }

    private val fillerWords = setOf("um", "umm", "uh", "uhh", "hmm", "like", "basically", "actually", "so", "means")

    data class Report(
        val words: Int, val wordsPerMinute: Int, val fillers: Int, val fillerWords: List<String>,
        val uniqueWords: Int, val corrections: List<Correction>, val levelGuess: String, val tip: String
    )

    /** Cuts a correction of a whole minute of talk down to the few words around the change. */
    private fun around(c: Correction): Correction {
        val a = c.said.split(" "); val b = c.better.split(" ")
        var start = 0
        while (start < a.size && start < b.size && a[start].equals(b[start], ignoreCase = true)) start++
        var endA = a.size; var endB = b.size
        while (endA > start && endB > start && a[endA - 1].equals(b[endB - 1], ignoreCase = true)) { endA--; endB-- }
        val from = (start - 3).coerceAtLeast(0)
        fun piece(w: List<String>, end: Int) = (if (from > 0) "… " else "") + w.subList(from, (end + 3).coerceAtMost(w.size)).joinToString(" ") +
            (if (end + 3 < w.size) " …" else "")
        return if (a.size <= 12) c else c.copy(said = piece(a, endA), better = piece(b, endB))
    }

    fun report(transcript: String, seconds: Int): Report {
        val tokens = transcript.lowercase().split(Regex("[^a-z']+")).filter { it.isNotBlank() }
        val minutes = max(seconds, 10) / 60f
        val wpm = (tokens.size / minutes).roundToInt()
        val fillers = tokens.filter { it in fillerWords }
        val unique = tokens.toSet().size
        val corrections = CommonMistakes.find(transcript).take(3).map(::around)
        val variety = if (tokens.isEmpty()) 0f else unique.toFloat() / tokens.size
        val guess = when {
            tokens.size < 15 -> "A1"
            wpm < 60 -> "A2"
            wpm < 95 || variety < 0.45f -> "B1"
            wpm < 125 -> "B2"
            else -> "C1"
        }
        val tip = when {
            tokens.size < 15 -> "Try to keep talking for the whole minute. Short sentences are fine."
            fillers.size >= 4 -> "You used \"${fillers.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key}\" often. A short pause is better than a filler word."
            corrections.isNotEmpty() -> "Look at the better way below, then try the same topic again."
            wpm < 70 -> "Good start. Next time, try to say a little more in the same minute."
            else -> "Nice flow! Next time, add one example to each point."
        }
        return Report(tokens.size, wpm, fillers.size, fillers.distinct(), unique, corrections, guess, tip)
    }
}

/** Today's mission: one speaking task and one quick quiz. */
object DailyMission {
    const val SPEAK = "talk60"
    const val QUIZ = "quiz"
    fun done(todayDone: Set<String>) = (if (SPEAK in todayDone || "call" in todayDone) 1 else 0) + (if (QUIZ in todayDone) 1 else 0)

    /** Five meaning questions from the word bank, in the learner's language. */
    fun wordQuiz(languageCode: String, day: Long = System.currentTimeMillis() / 86_400_000L): List<QuizQuestion> {
        val all = WordBank.all.filter { it.meanings[languageCode] != null }
        if (all.size < 4) return emptyList()
        val start = (day % all.size).toInt()
        return (0 until 5).map { k ->
            val w = all[(start + k * 2) % all.size]
            val wrong = all.filter { it != w }.shuffled(java.util.Random(day * 31 + k)).take(3).map { it.meanings[languageCode]!! }
            val options = (wrong + w.meanings[languageCode]!!).shuffled(java.util.Random(day * 17 + k))
            QuizQuestion("What does \"${w.word}\" mean?", options, options.indexOf(w.meanings[languageCode]!!), w.example)
        }
    }
}

/** A friendly confidence label from how much the learner has spoken (shown on Progress). */
object Confidence {
    private val steps = listOf("Shy", "Trying", "Talking", "Confident", "Fluent")
    fun label(totalMinutes: Int, level: Int): Pair<String, Int> {
        val score = totalMinutes / 20 + level
        val i = when { score < 1 -> 0; score < 3 -> 1; score < 6 -> 2; score < 9 -> 3; else -> 4 }
        return steps[i] to i
    }
    val all get() = steps
}
