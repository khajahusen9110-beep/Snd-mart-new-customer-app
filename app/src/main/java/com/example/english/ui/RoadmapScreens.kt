package com.example.english.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.Evaluation
import com.example.english.data.Levels
import com.example.english.data.Pace
import com.example.english.data.Roadmap
import com.example.english.data.RoadmapPlanner
import com.example.english.data.TodayLesson
import com.example.english.feedback.Moment
import com.example.english.theme.En
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** A day number (days since 1970, as the app stores them) as "14 Mar 2027". */
fun dayLabel(day: Long, withYear: Boolean = true): String =
    SimpleDateFormat(if (withYear) "d MMM yyyy" else "d MMM", Locale.ENGLISH).apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(day * 86_400_000L))

/** Which done-today key ticks a lesson step. */
fun lessonStepDone(route: String, done: Set<String>): Boolean = when (route) {
    "roleplay", "interview", "call" -> "call" in done
    else -> route in done
}

/** Shown once, right after the starting test: the learner's own plan. */
@Composable
fun RoadmapRevealScreen(r: Roadmap, reveal: Float, onStart: () -> Unit) {
    val from = Levels.all[r.startLevel.coerceIn(0, Levels.all.lastIndex)]
    val to = Levels.all[r.targetLevel.coerceIn(0, Levels.all.lastIndex)]
    Box(Modifier.fillMaxSize().background(En.heroBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
                Spacer(Modifier.height(22.dp))
                Pill("Your personal plan", icon = Icons.Rounded.Route)
                Spacer(Modifier.height(12.dp))
                Text("Estimated target", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
                Text(r.target, style = MaterialTheme.typography.headlineMedium, color = En.Ink)
                Text(r.targetDetail, style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
                Spacer(Modifier.height(16.dp))
                EnCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LevelDot(from.number, from.color)
                        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(En.IndigoSoft)) {
                                Box(Modifier.fillMaxWidth(reveal.coerceIn(0.05f, 1f)).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(En.Indigo))
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Level ${from.number} ${from.name}  →  Level ${to.number} ${to.name}", style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
                        }
                        LevelDot(to.number, to.color)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FactTile(Icons.Rounded.Schedule, "${r.dailyMinutes} min", "every day", Modifier.weight(1f))
                    FactTile(Icons.Rounded.CalendarMonth, dayLabel(r.endDay, withYear = false), "about ${(r.endDay - r.startDay + 6) / 7} weeks", Modifier.weight(1f))
                }
                Spacer(Modifier.height(18.dp))
                SectionHeader("Milestones")
                MilestoneList(r, done = 0)
                Spacer(Modifier.height(14.dp))
                Text(
                    "Every day you get a new lesson made from your last scores. The plan checks your progress daily and moves the date if you need more time or go faster.",
                    style = MaterialTheme.typography.bodySmall, color = En.InkSoft
                )
                Spacer(Modifier.height(16.dp))
            }
            Column(Modifier.padding(20.dp)) {
                EnButton("Start my plan", Modifier.fillMaxWidth(), style = EnButtonStyle.Reward, moment = Moment.Select, onClick = onStart)
            }
        }
    }
}

@Composable
private fun LevelDot(n: Int, color: Color) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text("$n", style = MaterialTheme.typography.titleLarge, color = Color.White)
    }
}

@Composable
private fun FactTile(icon: androidx.compose.ui.graphics.vector.ImageVector, big: String, small: String, modifier: Modifier) {
    EnCard(modifier, padding = 14.dp) {
        Column {
            Icon(icon, null, tint = En.Indigo, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(big, style = MaterialTheme.typography.titleLarge, color = En.Ink)
            Text(small, style = MaterialTheme.typography.labelSmall, color = En.InkSoft)
        }
    }
}

@Composable
private fun MilestoneList(r: Roadmap, done: Int) {
    Column {
        r.milestones.forEachIndexed { i, m ->
            val isDone = i < done
            val days = ((r.endDay - r.startDay) * m.atPercent / 100)
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape).background(if (isDone) En.Leaf else if (i == done) En.Indigo else En.Line),
                    contentAlignment = Alignment.Center
                ) {
                    if (isDone) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    else if (i == r.milestones.lastIndex) Icon(Icons.Rounded.Flag, null, tint = if (i == done) Color.White else En.InkMuted, modifier = Modifier.size(16.dp))
                    else Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = if (i == done) Color.White else En.InkSoft)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.title, style = MaterialTheme.typography.titleSmall, color = En.Ink)
                    Text(m.detail, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                }
                Text(dayLabel(r.startDay + days, withYear = false), style = MaterialTheme.typography.labelSmall, color = En.InkMuted)
            }
        }
    }
}

/** Home card for learners with a plan. */
@Composable
fun RoadmapHomeCard(r: Roadmap, e: Evaluation, lessonSteps: Int, lessonDoneSteps: Int, onOpen: () -> Unit, onLesson: () -> Unit) {
    val paceColor = when (e.pace) { Pace.Behind -> En.MarigoldDeep; Pace.Ahead -> En.Leaf; Pace.OnTrack -> En.Indigo }
    EnCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(e.progress / 100f, size = 64.dp, stroke = 7.dp, label = "${e.progress}%", color = En.Indigo)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Your plan", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
                    Text(r.target, style = MaterialTheme.typography.titleMedium, color = En.Ink, maxLines = 2)
                    Text(
                        when (e.pace) { Pace.OnTrack -> "On track"; Pace.Ahead -> "Ahead"; Pace.Behind -> "Needs a few more days" } + " · done by ${dayLabel(e.newEndDay, withYear = false)}",
                        style = MaterialTheme.typography.labelMedium, color = paceColor
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val allDone = lessonSteps > 0 && lessonDoneSteps >= lessonSteps
            EnButton(
                if (allDone) "Today's lesson done" else if (lessonDoneSteps > 0) "Continue today's lesson · $lessonDoneSteps of $lessonSteps" else "Start today's lesson · ${r.dailyMinutes} min",
                Modifier.fillMaxWidth(), style = if (allDone) EnButtonStyle.Soft else EnButtonStyle.Primary, height = 50.dp,
                enabled = true, moment = Moment.Select, onClick = onLesson
            )
        }
    }
}

/** Home card for learners who started before plans existed. */
@Composable
fun MakePlanCard(onMake: () -> Unit) {
    EnCard(Modifier.fillMaxWidth(), color = En.IndigoSoft, border = null, onClick = onMake) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(Icons.Rounded.Route, En.Indigo, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Get your personal plan", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Text("A 2-minute speaking test, then your target, daily time and finish date.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
            }
            Pill("Start", color = En.Indigo, textColor = Color.White)
        }
    }
}

/** Today's lesson: a few steps chosen from the learner's last scores. */
@Composable
fun TodayLessonScreen(day: Long, lesson: TodayLesson, done: Set<String>, onStep: (String) -> Unit, onBack: () -> Unit) {
    val doneCount = lesson.steps.count { lessonStepDone(it.route, done) }
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(doneCount, lesson.steps.size, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Today's lesson · ${dayLabel(day, withYear = false)}", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            Text("Focus: ${lesson.focus}", style = MaterialTheme.typography.headlineMedium, color = En.Ink)
            Spacer(Modifier.height(6.dp))
            Text(lesson.reason, style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
            Spacer(Modifier.height(16.dp))
            lesson.steps.forEachIndexed { i, st ->
                val isDone = lessonStepDone(st.route, done)
                val next = !isDone && lesson.steps.take(i).all { lessonStepDone(it.route, done) }
                EnCard(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp),
                    color = if (isDone) En.LeafSoft else En.Card, border = if (next) En.Indigo else if (isDone) null else En.Line,
                    onClick = { onStep(st.route) }, padding = 14.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(32.dp).clip(CircleShape).background(if (isDone) En.Leaf else if (next) En.Indigo else En.Line), contentAlignment = Alignment.Center) {
                            if (isDone) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            else Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = if (next) Color.White else En.InkSoft)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(st.title, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                            Text(st.why, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                        }
                        Text("${st.minutes} min", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Column(Modifier.padding(20.dp)) {
            val next = lesson.steps.firstOrNull { !lessonStepDone(it.route, done) }
            if (next != null) EnButton(if (doneCount == 0) "Start" else "Next: ${next.title}", Modifier.fillMaxWidth(), moment = Moment.Select) { onStep(next.route) }
            else EnButton("Lesson done · see you tomorrow", Modifier.fillMaxWidth(), style = EnButtonStyle.Reward, moment = Moment.Complete, onClick = onBack)
        }
    }
}

/** The whole plan: progress, daily checks, milestones and the final test. */
@Composable
fun RoadmapScreen(
    r: Roadmap, e: Evaluation, nowScores: Map<String, Int>, checks: List<Triple<Long, Int, String>>,
    finalUnlocked: Boolean, onFinal: () -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(0, 0, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text("Your plan", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            Text(r.target, style = MaterialTheme.typography.headlineMedium, color = En.Ink)
            Spacer(Modifier.height(14.dp))
            EnCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(e.progress / 100f, size = 92.dp, stroke = 9.dp, label = "${e.progress}%", sub = "of target", color = En.Indigo)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Plan expected ${e.expected}% by today", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                        Text("Done by ${dayLabel(e.newEndDay)}", style = MaterialTheme.typography.titleSmall, color = En.Ink)
                        if (e.newEndDay != r.plannedEndDay) {
                            Text("First plan: ${dayLabel(r.plannedEndDay)}", style = MaterialTheme.typography.labelSmall, color = En.InkMuted)
                        }
                        Text("${r.dailyMinutes} min a day", style = MaterialTheme.typography.labelMedium, color = En.Indigo)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            EnCard(Modifier.fillMaxWidth(), color = when (e.pace) { Pace.Behind -> En.MarigoldSoft; Pace.Ahead -> En.LeafSoft; else -> En.IndigoSoft }, border = null) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.TrendingUp, null, tint = En.Ink, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(e.note, style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("Start vs now")
            EnCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    r.startScores.forEach { (k, before) -> CompareBar(k, before, nowScores[k] ?: before) }
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("Milestones")
            MilestoneList(r, e.milestonesDone)
            if (checks.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                SectionHeader("Daily checks")
                checks.forEach { (d, p, note) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        Text(dayLabel(d, withYear = false), style = MaterialTheme.typography.labelMedium, color = En.InkMuted, modifier = Modifier.width(56.dp))
                        Text("$p%", style = MaterialTheme.typography.labelLarge, color = En.Indigo, modifier = Modifier.width(44.dp))
                        Text(note, style = MaterialTheme.typography.bodySmall, color = En.InkSoft, modifier = Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Column(Modifier.padding(20.dp)) {
            if (finalUnlocked) EnButton("Take the final test", Modifier.fillMaxWidth(), style = EnButtonStyle.Reward, icon = Icons.Rounded.EmojiEvents, moment = Moment.Select, onClick = onFinal)
            else Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(En.Sand).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = En.InkSoft, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text("The final test opens at 90% progress, or 3 weeks into your plan.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
            }
        }
    }
}

@Composable
private fun CompareBar(label: String, before: Int, after: Int) {
    Column {
        Row {
            Text(label, style = MaterialTheme.typography.titleSmall, color = En.Ink, modifier = Modifier.weight(1f))
            val d = after - before
            Text(
                "$before → $after" + if (d != 0) "  (${if (d > 0) "+" else ""}$d)" else "",
                style = MaterialTheme.typography.labelLarge, color = if (d > 0) En.Leaf else if (d < 0) En.Coral else En.InkSoft
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(En.Line)) {
            Box(Modifier.fillMaxWidth((after / 100f).coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(En.Indigo))
            Box(Modifier.fillMaxWidth((before / 100f).coerceIn(0.02f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(En.InkMuted.copy(alpha = 0.55f)))
        }
    }
}

/** Final assessment: the starting test against the final test. */
@Composable
fun FinalResultScreen(c: RoadmapPlanner.Comparison, reveal: Float, onNewTarget: () -> Unit, onDone: () -> Unit) {
    val from = Levels.all[c.beforeLevel.coerceIn(0, Levels.all.lastIndex)]
    val to = Levels.all[c.afterLevel.coerceIn(0, Levels.all.lastIndex)]
    Box(Modifier.fillMaxSize().background(En.heroBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                Mitra(size = 96.dp, mood = if (c.gain > 0) MitraMood.Celebrate else MitraMood.Happy)
                Spacer(Modifier.height(8.dp))
                Text("Your real improvement", style = MaterialTheme.typography.headlineMedium, color = En.Ink, textAlign = TextAlign.Center)
                Text("Starting test vs final test, ${c.days} days apart", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(c.beforeAvg / 100f, size = 92.dp, stroke = 8.dp, label = "${c.beforeAvg}", sub = "start", color = En.InkMuted, track = En.Line)
                    Text("→", fontSize = 30.sp, color = En.InkSoft, modifier = Modifier.padding(horizontal = 14.dp))
                    ProgressRing((c.afterAvg * reveal) / 100f, size = 92.dp, stroke = 8.dp, label = "${(c.afterAvg * reveal).toInt()}", sub = "now", color = En.Leaf, track = En.LeafSoft)
                }
                Spacer(Modifier.height(10.dp))
                Pill(
                    if (c.gain > 0) "+${c.gain} points overall" else "Same as the start this time",
                    color = if (c.gain > 0) En.LeafSoft else En.MarigoldSoft, textColor = if (c.gain > 0) En.Leaf else En.MarigoldDeep
                )
                Spacer(Modifier.height(16.dp))
                EnCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Level ${from.number} ${from.name}  →  Level ${to.number} ${to.name}", style = MaterialTheme.typography.titleSmall, color = En.Ink)
                        c.before.forEach { (k, b) -> CompareBar(k, b, c.after[k] ?: b) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Scores come from this phone's speech check, so treat them as a guide, not an exam result.", style = MaterialTheme.typography.bodySmall, color = En.InkMuted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
            }
            Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EnButton("Done", Modifier.weight(1f), style = EnButtonStyle.Ghost, onClick = onDone)
                EnButton("Set a new target", Modifier.weight(1f), style = EnButtonStyle.Reward, moment = Moment.Select, onClick = onNewTarget)
            }
        }
    }
}
