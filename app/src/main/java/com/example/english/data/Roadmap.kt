package com.example.english.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Personal roadmap: made from the starting speaking test and the learner's goal, then checked every day.
 * Days are counted as whole days since 1 Jan 1970 (same as LearnerPrefs), so no time zone surprises.
 *
 * The numbers are honest estimates from the phone's speaking scores (0-100), not a promise. They move with
 * the learner: missed days and slow progress push the date out, fast progress pulls it in.
 */
data class Milestone(val atPercent: Int, val title: String, val detail: String)

data class Roadmap(
    val target: String,
    val targetDetail: String,
    val goal: Goal,
    val startLevel: Int,
    val targetLevel: Int,
    val dailyMinutes: Int,
    val startDay: Long,
    val plannedEndDay: Long,
    val endDay: Long,                       // moves after each daily check
    val startScores: Map<String, Int>,
    val targetScore: Int,                   // average score that counts as "target reached"
    val milestones: List<Milestone>,
    val finalScores: Map<String, Int>? = null,
    val finalDay: Long? = null
) {
    val startAverage: Int get() = startScores.values.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: 20
    val totalDays: Int get() = (endDay - startDay).toInt().coerceAtLeast(1)

    fun toJson(): String = JSONObject()
        .put("target", target).put("target_detail", targetDetail).put("goal", goal.name)
        .put("start_level", startLevel).put("target_level", targetLevel).put("daily_minutes", dailyMinutes)
        .put("start_day", startDay).put("planned_end_day", plannedEndDay).put("end_day", endDay)
        .put("start_scores", JSONObject(startScores as Map<*, *>)).put("target_score", targetScore)
        .put("milestones", JSONArray(milestones.map { JSONObject().put("at", it.atPercent).put("title", it.title).put("detail", it.detail) }))
        .apply {
            finalScores?.let { put("final_scores", JSONObject(it as Map<*, *>)) }
            finalDay?.let { put("final_day", it) }
        }.toString()

    companion object {
        fun fromJson(s: String?): Roadmap? = runCatching {
            val o = JSONObject(s ?: return null)
            fun scores(key: String): Map<String, Int>? = o.optJSONObject(key)?.let { j ->
                j.keys().asSequence().associateWith { j.getInt(it) }.toMap(LinkedHashMap())
            }
            val ms = o.getJSONArray("milestones")
            Roadmap(
                o.getString("target"), o.optString("target_detail"), Goal.valueOf(o.getString("goal")),
                o.getInt("start_level"), o.getInt("target_level"), o.getInt("daily_minutes"),
                o.getLong("start_day"), o.getLong("planned_end_day"), o.getLong("end_day"),
                scores("start_scores") ?: emptyMap(), o.getInt("target_score"),
                (0 until ms.length()).map { i -> ms.getJSONObject(i).let { Milestone(it.getInt("at"), it.getString("title"), it.optString("detail")) } },
                scores("final_scores"), if (o.has("final_day")) o.getLong("final_day") else null
            )
        }.getOrNull()
    }
}

/** One step of today's lesson. [route] is a practice key the app already knows ("words", "mistakes", "call"...). */
data class LessonStep(val route: String, val title: String, val minutes: Int, val why: String)

data class TodayLesson(val focus: String, val reason: String, val steps: List<LessonStep>)

enum class Pace { OnTrack, Ahead, Behind }

data class Evaluation(
    val progress: Int,            // 0..100, towards the target score
    val expected: Int,            // 0..100, where the plan expected them to be today
    val pace: Pace,
    val newEndDay: Long,
    val missedDays: Int,
    val note: String,
    val milestonesDone: Int
)

object RoadmapPlanner {
    private val skills = listOf("Fluency", "Grammar", "Words", "Clarity")

    /** Builds the roadmap right after the starting test. */
    fun create(goal: Goal, start: Map<String, Int>, startLevel: Int, chosenMinutes: Int, today: Long): Roadmap {
        val (target, detail, wantLevel) = targetFor(goal)
        val targetLevel = maxOf(wantLevel, (startLevel + 1).coerceAtMost(Levels.all.lastIndex))
        val startAvg = start.values.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: 20
        val targetScore = scoreFor(targetLevel).coerceAtLeast(startAvg + 10).coerceAtMost(95)
        // About 2.5 hours of real speaking practice per score point is too slow for beginners and too fast for
        // advanced learners, so the gap is weighted: lower levels move faster.
        val gap = (targetScore - startAvg).coerceAtLeast(10)
        val practiceMinutesNeeded = (gap * (if (startLevel <= 1) 55 else if (startLevel <= 3) 75 else 95))
        val minutes = recommendedMinutes(chosenMinutes, practiceMinutesNeeded)
        val days = ceil(practiceMinutesNeeded / minutes.toDouble()).toInt().coerceIn(21, 240)
        return Roadmap(
            target, detail, goal, startLevel, targetLevel, minutes, today, today + days, today + days,
            LinkedHashMap(start), targetScore, milestonesFor(goal, targetLevel)
        )
    }

    /** The learner chose 5/10/15/20 min; the plan asks for a bit more when the target is far, up to 30. */
    fun recommendedMinutes(chosen: Int, needed: Int): Int {
        val forThreeMonths = ceil(needed / 90.0).toInt()
        return maxOf(chosen.coerceAtLeast(10), forThreeMonths).coerceIn(10, 30).let { ((it + 4) / 5) * 5 }
    }

    fun targetFor(goal: Goal): Triple<String, String, Int> = when (goal) {
        Goal.Daily -> Triple("Confident everyday English conversation", "Shops, travel, friends and phone calls without freezing", 3)
        Goal.Interview -> Triple("Clear, confident job interview answers", "Introduce yourself, give examples and answer HR questions", 3)
        Goal.Office -> Triple("Comfortable English at work", "Meetings, customer calls and asking for what you need", 3)
        Goal.Study -> Triple("Speak up in class and in presentations", "Explain a topic, answer viva questions, give a short talk", 3)
        Goal.Business -> Triple("Talk to customers with confidence", "Greet, explain prices, handle complaints and close a sale", 3)
        Goal.Confidence -> Triple("Speak English without fear", "Talk for 2 minutes on any daily topic, mistakes and all", 2)
    }

    private fun scoreFor(level: Int) = when (level) { 0 -> 30; 1 -> 48; 2 -> 62; 3 -> 75; 4 -> 86; else -> 92 }

    fun milestonesFor(goal: Goal, targetLevel: Int): List<Milestone> {
        val last = Levels.all[targetLevel.coerceIn(0, Levels.all.lastIndex)]
        val middle = when (goal) {
            Goal.Interview -> listOf("Introduce yourself for 1 minute" to "Name, studies, work and one strength, no stopping",
                "Answer 5 common HR questions" to "Why this job, strengths, a problem you solved",
                "Score 70+ in a full mock interview" to "Use real examples with numbers")
            Goal.Office -> listOf("Talk about your work for 1 minute" to "What you do and who you work with",
                "Handle a customer call" to "Listen, ask, explain and promise a next step",
                "Speak up in a meeting" to "Give an update and ask one question")
            Goal.Study -> listOf("Explain one topic in simple English" to "From your own notes or a video",
                "Answer viva-style questions" to "Short, clear answers, then one example",
                "Give a 2-minute talk" to "Start, three points, finish")
            Goal.Business -> listOf("Greet and help a customer" to "Ask what they need, suggest an item",
                "Explain prices and offers" to "Numbers, discounts, payment by UPI",
                "Handle a complaint calmly" to "Say sorry, solve it, keep the customer")
            Goal.Confidence -> listOf("Speak for 30 seconds without stopping" to "About yourself or your day",
                "Finish 3 roleplays" to "Shop, auto and doctor",
                "Talk for 1 minute on any topic" to "Mistakes are fine; keep going")
            Goal.Daily -> listOf("Talk about your day for 1 minute" to "Morning, work, evening, in order",
                "Shop, travel and doctor roleplays" to "Ask, bargain, explain a problem",
                "Tell a short story or opinion" to "What happened, how you felt, what you think")
        }
        return listOf(
            Milestone(25, middle[0].first, middle[0].second),
            Milestone(50, middle[1].first, middle[1].second),
            Milestone(75, middle[2].first, middle[2].second),
            Milestone(100, "Reach Level ${last.number}: ${last.name}", last.canDo)
        )
    }

    /** Progress towards the target score, 0..100. */
    fun progress(r: Roadmap, latestAverage: Int?): Int {
        val now = latestAverage ?: r.startAverage
        val span = (r.targetScore - r.startAverage).coerceAtLeast(1)
        return ((now - r.startAverage) * 100 / span).coerceIn(0, 100)
    }

    /**
     * Daily check. [dayScores] are the average speaking scores saved per day; [practisedDays] are days with any
     * practice. Missed days add a day each; slow or fast progress moves the date by half the gap, within limits.
     */
    fun evaluate(r: Roadmap, today: Long, dayScores: Map<Long, Int>, practisedDays: Set<Long>): Evaluation {
        val elapsed = (today - r.startDay).coerceAtLeast(0)
        val planned = (r.plannedEndDay - r.startDay).coerceAtLeast(1)
        val missed = (r.startDay until today).count { it !in practisedDays }
        // Average of the last 3 scored days smooths out one bad call.
        val recent = dayScores.filterKeys { it <= today }.toSortedMap().values.toList().takeLast(3)
        val latest = recent.takeIf { it.isNotEmpty() }?.average()?.roundToInt()
        val progress = progress(r, latest)
        val expected = (elapsed * 100 / planned).toInt().coerceIn(0, 100)
        val diff = progress - expected
        val pace = when { elapsed < 3 || kotlin.math.abs(diff) < 10 -> Pace.OnTrack; diff < 0 -> Pace.Behind; else -> Pace.Ahead }
        val paceDays = when (pace) {
            Pace.OnTrack -> 0
            Pace.Behind -> (-diff * planned / 200).toInt().coerceAtMost(planned.toInt() / 2)
            Pace.Ahead -> -(diff * planned / 200).toInt().coerceAtMost(planned.toInt() / 3)
        }
        val newEnd = (r.plannedEndDay + missed + paceDays).coerceAtLeast(today + if (progress >= 100) 0 else 7)
        val note = when {
            progress >= 100 -> "You've reached your target score. Take the final test to see your real improvement."
            elapsed < 3 -> "Your plan has just started. Keep practising every day for the first week."
            pace == Pace.Behind && missed > 0 -> "You missed $missed day${if (missed > 1) "s" else ""}, so the finish date moved. A few days in a row will bring it back."
            pace == Pace.Behind -> "Scores are growing a little slower than planned. The plan now gives you more time and more practice on your weakest skill."
            pace == Pace.Ahead -> "You're improving faster than planned, so the finish date moved earlier. Great work!"
            missed > 0 -> "On track. $missed missed day${if (missed > 1) "s" else ""} added to the end date."
            else -> "On track. Keep your daily lesson going."
        }
        return Evaluation(progress, expected, pace, newEnd, missed, note, r.milestones.count { progress >= it.atPercent })
    }

    /** Builds today's lesson from the last scores, open mistakes and what's done today. */
    fun todayLesson(r: Roadmap, scores: Map<String, Int>, openMistakes: Int, level: Int): TodayLesson {
        val weakest = skills.minByOrNull { scores[it] ?: r.startScores[it] ?: 50 } ?: "Fluency"
        val weakScore = scores[weakest] ?: r.startScores[weakest]
        val reason = if (weakScore != null) "$weakest is your lowest score right now ($weakScore), so today works on it most."
        else "Today starts with speaking, so we can measure your level."
        val focus = when (weakest) {
            "Grammar" -> LessonStep(if (openMistakes > 0) "mistakes" else "grammar",
                if (openMistakes > 0) "Fix your saved mistakes" else "Grammar in your language", 4,
                if (openMistakes > 0) "$openMistakes sentences from your calls, said the right way" else "One rule, explained simply, then practised")
            "Clarity" -> LessonStep(if (level <= 1) "pronunciation" else "readaloud",
                if (level <= 1) "Say it clearly" else "Read aloud", 4, "Clear sounds so people understand you the first time")
            "Words" -> LessonStep("quiz", "Word quiz", 3, "Use today's words until they feel easy")
            else -> LessonStep("talk60", "60-second talk", 3, "Speak without stopping; the report shows your pace and fillers")
        }
        val call = when (r.goal) {
            Goal.Interview -> LessonStep("interview", "Mock interview with your tutor", (r.dailyMinutes / 2).coerceAtLeast(3), "5 questions and a score")
            Goal.Business, Goal.Daily, Goal.Office -> LessonStep("roleplay", "Roleplay with your tutor", (r.dailyMinutes / 2).coerceAtLeast(3), "A real-life scene for your goal")
            else -> LessonStep("call", "Talk with your tutor", (r.dailyMinutes / 2).coerceAtLeast(3), "Use what you practised today")
        }
        val warmUp = LessonStep("words", "3 new words", 2, "Warm up with today's words")
        val steps = buildList {
            add(warmUp); add(focus)
            if (openMistakes > 0 && focus.route != "mistakes") add(LessonStep("mistakes", "Fix your saved mistakes", 2, "$openMistakes sentences from your calls"))
            add(call)
        }
        return TodayLesson(weakest, reason, steps)
    }

    /** Final test: before and after, per skill and overall. */
    data class Comparison(val before: Map<String, Int>, val after: Map<String, Int>, val beforeLevel: Int, val afterLevel: Int, val days: Int) {
        val beforeAvg get() = before.values.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: 0
        val afterAvg get() = after.values.takeIf { it.isNotEmpty() }?.average()?.roundToInt() ?: 0
        val gain get() = afterAvg - beforeAvg
    }

    fun finalUnlocked(r: Roadmap, e: Evaluation, today: Long): Boolean = e.progress >= 90 || today >= r.endDay || today - r.startDay >= 21
}
