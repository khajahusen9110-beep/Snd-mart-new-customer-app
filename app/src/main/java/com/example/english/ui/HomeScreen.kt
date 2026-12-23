package com.example.english.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.LearnerSnapshot
import com.example.english.data.Levels
import com.example.english.feedback.Moment
import com.example.english.theme.En
import com.example.english.voice.OrbState

enum class Tab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Rounded.Home),
    Practice("Practice", Icons.Rounded.MenuBook),
    Learn("Learn", Icons.Rounded.AutoStories),
    People("People", Icons.Rounded.Groups),
    Progress("Progress", Icons.Rounded.Insights)
}

@Composable
fun EnBottomBar(current: Tab, onTab: (Tab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(En.Card).navigationBarsPadding().padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround
    ) {
        Tab.entries.forEach { t ->
            val sel = t == current
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).pressable(Moment.Select, true) { onTab(t) }.padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.clip(RoundedCornerShape(50)).background(if (sel) En.IndigoSoft else Color.Transparent).padding(horizontal = 16.dp, vertical = 4.dp)
                ) { Icon(t.icon, t.label, tint = if (sel) En.Indigo else En.InkMuted) }
                Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (sel) En.Indigo else En.InkMuted, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
fun HomeScreen(
    learner: LearnerSnapshot,
    onCall: () -> Unit,
    onOpenJourney: () -> Unit,
    onOpenPractice: (String) -> Unit,
    onProfile: () -> Unit,
    onPlans: () -> Unit,
    onSpeak60: () -> Unit = {},
    onWordQuiz: () -> Unit = {},
    mistakeLessonCount: Int = 0, onMistakeLesson: () -> Unit = {},
    askReminder: Boolean = false, reminderHour: Int = 19, onAllowReminder: () -> Unit = {}, onNoReminder: () -> Unit = {},
    planCard: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxSize().background(En.Paper).verticalScroll(rememberScrollState())) {
        // header
        Box(Modifier.fillMaxWidth().background(En.heroBackground).statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(En.Indigo).pressable(Moment.Tap, true, onProfile),
                        contentAlignment = Alignment.Center
                    ) { Text(learner.name.take(1), style = MaterialTheme.typography.titleLarge, color = Color.White) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(learner.language.hello + ", " + learner.name, style = TextStyle(fontFamily = learner.language.script, fontSize = 15.sp, color = En.InkSoft))
                        Text("Ready to talk today?", style = MaterialTheme.typography.headlineSmall, color = En.Ink)
                    }
                    StreakChip(learner.streakDays)
                }
                Spacer(Modifier.height(16.dp))
                CallHero(learner, onCall)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            if (planCard != null) {
                Spacer(Modifier.height(18.dp))
                planCard()
            }
            Spacer(Modifier.height(18.dp))
            MissionCard(
                speakDone = com.example.english.data.DailyMission.SPEAK in learner.todayDone,
                quizDone = com.example.english.data.DailyMission.QUIZ in learner.todayDone,
                onSpeak = onSpeak60, onQuiz = onWordQuiz
            )
            if (mistakeLessonCount > 0) {
                Spacer(Modifier.height(14.dp))
                MistakeLessonCard(mistakeLessonCount, done = "mistakes" in learner.todayDone, onStart = onMistakeLesson)
            }
            if (askReminder) {
                Spacer(Modifier.height(14.dp))
                ReminderAskCard(hourLabel(reminderHour), onAllow = onAllowReminder, onNotNow = onNoReminder)
            }
            Spacer(Modifier.height(18.dp))
            TodayPlan(learner)
            Spacer(Modifier.height(18.dp))
            JourneyCard(learner, onOpenJourney)
            Spacer(Modifier.height(18.dp))
            SectionHeader("Practise by yourself")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickTile("Speak a\nroleplay", Icons.Rounded.TheaterComedy, En.Coral, Modifier.weight(1f)) { onOpenPractice("roleplay") }
                QuickTile("Say it\nclearly", Icons.Rounded.RecordVoiceOver, En.Leaf, Modifier.weight(1f)) { onOpenPractice("pronunciation") }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickTile("Grammar in\n${learner.language.english}", Icons.Rounded.Spellcheck, En.Violet, Modifier.weight(1f)) { onOpenPractice("grammar") }
                QuickTile("Interview\npractice", Icons.Rounded.WorkOutline, En.Sky, Modifier.weight(1f)) { onOpenPractice("interview") }
            }
            Spacer(Modifier.height(18.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.MarigoldSoft, border = null, onClick = onPlans) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("3 free minutes every day", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                        Text("Bigger plans with more talking time are coming soon.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                    }
                    Pill("See plans", color = En.Marigold, textColor = En.Ink)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun StreakChip(days: Int) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(En.Card).border(1.dp, En.MarigoldSoft, RoundedCornerShape(50)).padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Diya(size = 34.dp, lit = days > 0)
        Text("$days", style = MaterialTheme.typography.titleLarge, color = En.MarigoldDeep)
    }
}

@Composable
private fun CallHero(learner: LearnerSnapshot, onCall: () -> Unit) {
    val shape = RoundedCornerShape(30.dp)
    Box(
        Modifier.fillMaxWidth().shadow(18.dp, shape, ambientColor = En.Indigo, spotColor = En.Indigo).clip(shape)
            .background(En.callBackground).pressable(Moment.CallConnect, true, onCall).padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Pill("Free today · ${learner.freeCallSecondsLeft / 60} min", color = Color.White.copy(alpha = 0.14f), textColor = Color.White)
                Spacer(Modifier.height(10.dp))
                Text("Call ${learner.tutor.tutorName}", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text("Talk about: ${learner.goal.title.lowercase()}", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(En.Marigold).padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Call, null, tint = En.Ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start call", style = MaterialTheme.typography.labelLarge, color = En.Ink)
                }
            }
            VoiceOrb(OrbState.Idle, 0f, size = 130.dp, modifier = Modifier.offset(x = 10.dp))
        }
    }
}

@Composable
private fun TodayPlan(learner: LearnerSnapshot) {
    EnCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                learner.todayMinutesDone / learner.todayMinutesGoal.toFloat(), size = 76.dp, stroke = 8.dp,
                label = "${learner.todayMinutesDone}", sub = "of ${learner.todayMinutesGoal} min", color = En.Marigold, track = En.MarigoldSoft
            )
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Today's plan", style = MaterialTheme.typography.titleLarge, color = En.Ink)
                Spacer(Modifier.height(6.dp))
                PlanRow("New words", "3 min", "words" in learner.todayDone)
                PlanRow("Call ${learner.tutor.tutorName}", "3 min", "call" in learner.todayDone)
                PlanRow("Grammar: \"have\" vs \"having\"", "2 min", "grammar" in learner.todayDone)
                PlanRow("Say it clearly", "2 min", "pronunciation" in learner.todayDone)
            }
        }
    }
}

@Composable
private fun PlanRow(text: String, time: String, done: Boolean) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(18.dp).clip(CircleShape).background(if (done) En.Leaf else Color.Transparent).border(2.dp, if (done) En.Leaf else En.Line, CircleShape),
            contentAlignment = Alignment.Center
        ) { if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(12.dp)) }
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = if (done) En.InkMuted else En.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(time, style = MaterialTheme.typography.labelSmall, color = En.InkMuted)
    }
}

@Composable
private fun JourneyCard(learner: LearnerSnapshot, onOpen: () -> Unit) {
    EnCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(learner.level.color), contentAlignment = Alignment.Center) {
                    Text("${learner.level.number}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Level ${learner.level.number} · ${learner.level.name}", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                    Text("Step ${learner.step} of 5 · ${learner.level.cefr}", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                }
                StepBars(learner.step - 1, color = learner.level.color)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(En.Sand).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.ChatBubble, null, tint = En.Indigo, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Level goal: ${Levels.all.getOrNull(learner.level.number + 1)?.canDo ?: learner.level.canDo}",
                    style = MaterialTheme.typography.bodySmall, color = En.Ink
                )
            }
        }
    }
}

@Composable
private fun QuickTile(title: String, icon: ImageVector, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    EnCard(modifier.height(116.dp), onClick = onClick, padding = 16.dp) {
        Column(Modifier.fillMaxSize()) {
            IconBadge(icon, tint)
            Spacer(Modifier.weight(1f))
            Text(title, style = MaterialTheme.typography.titleSmall, color = En.Ink)
        }
    }
}

/** Shared background brush for "dark" hero areas, exposed for other screens. */
val callBrush: Brush get() = En.callBackground
