package com.example.english

import com.example.english.data.Goal
import com.example.english.data.Pace
import com.example.english.data.Roadmap
import com.example.english.data.RoadmapPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Robolectric so org.json is the real one (plain JVM tests get Android's empty stubs).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoadmapPlannerTest {
    private val start = linkedMapOf("Fluency" to 40, "Grammar" to 45, "Words" to 35, "Clarity" to 52)
    private val r = RoadmapPlanner.create(Goal.Daily, start, 1, 10, 20_000)

    @Test fun plan_has_target_time_and_milestones() {
        assertEquals("Confident everyday English conversation", r.target)
        assertTrue(r.dailyMinutes in 10..30)
        assertTrue(r.endDay - r.startDay in 21..240)
        assertEquals(4, r.milestones.size)
        assertTrue(r.targetLevel > r.startLevel)
    }

    @Test fun json_round_trip() {
        assertEquals(r, Roadmap.fromJson(r.toJson()))
    }

    @Test fun missed_days_push_the_date() {
        val today = r.startDay + 10
        val practised = ((r.startDay until today).toSet() - setOf(r.startDay + 2, r.startDay + 5))
        val scores = (r.startDay until today).associateWith { r.startAverage + 2 }
        val e = RoadmapPlanner.evaluate(r, today, scores, practised)
        assertEquals(2, e.missedDays)
        assertTrue(e.newEndDay >= r.plannedEndDay + 2 || e.pace == Pace.Ahead)
    }

    @Test fun fast_progress_pulls_the_date_in() {
        val today = r.startDay + 10
        val scores = mapOf(today - 1 to r.targetScore - 2)
        val e = RoadmapPlanner.evaluate(r, today, scores, (r.startDay until today).toSet())
        assertEquals(Pace.Ahead, e.pace)
        assertTrue(e.newEndDay < r.plannedEndDay)
        assertTrue(e.newEndDay >= today + 7)
    }

    @Test fun lesson_targets_weakest_skill() {
        val lesson = RoadmapPlanner.todayLesson(r, start, 0, 1)
        assertEquals("Words", lesson.focus)
        assertTrue(lesson.steps.any { it.route == "quiz" })
        assertTrue(lesson.steps.first().route == "words")
    }
}
