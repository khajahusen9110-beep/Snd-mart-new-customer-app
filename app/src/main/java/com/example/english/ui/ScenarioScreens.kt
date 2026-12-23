package com.example.english.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.HelpLanguage
import com.example.english.data.Interview
import com.example.english.data.InterviewScore
import com.example.english.data.Scenario
import com.example.english.data.Scenarios
import com.example.english.feedback.Moment
import com.example.english.theme.En

/** Pick a real-life scene; the tutor plays the other person. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleplayPickerScreen(tutorName: String, onPick: (Scenario) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 2, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ScreenTitle("Pick a scene", "$tutorName plays the other person. You speak like you would in real life.")
            Spacer(Modifier.height(16.dp))
            Scenarios.all.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { sc ->
                        EnCard(Modifier.weight(1f).heightIn(min = 132.dp), onClick = { onPick(sc) }, padding = 14.dp) {
                            Column {
                                Text(sc.emoji, fontSize = 30.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(sc.title, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                                Text("${tutorName} is ${sc.tutorRole}", style = MaterialTheme.typography.labelSmall, color = En.InkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** Before the roleplay call: the situation and a few useful lines. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoleplayBriefScreen(sc: Scenario, tutorName: String, onStart: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(2, 2, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Text(sc.emoji, fontSize = 44.sp)
            Spacer(Modifier.height(8.dp))
            ScreenTitle(sc.title, sc.situation)
            Spacer(Modifier.height(16.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.IndigoSoft, border = null) {
                Column {
                    Text("$tutorName plays: ${sc.tutorRole}", style = MaterialTheme.typography.titleSmall, color = En.IndigoDeep)
                    Text("You play: ${sc.learnerRole}", style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("Useful lines")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sc.useful.forEach { Pill(it, color = En.Card, textColor = En.Ink) }
            }
            Spacer(Modifier.height(16.dp))
            Text("Don't worry about mistakes. Better ways to say things pop up as cards.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Start the scene", Modifier.fillMaxWidth(), icon = Icons.Rounded.Mic, moment = Moment.Select, onClick = onStart)
        }
    }
}

/** Interview practice: pick or type the job, optionally paste the job description. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterviewSetupScreen(
    role: String, jd: String, onRole: (String) -> Unit, onJd: (String) -> Unit, onStart: () -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 2, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            IconBadge(Icons.Rounded.WorkOutline, En.Sky, size = 56.dp)
            Spacer(Modifier.height(14.dp))
            ScreenTitle("Interview practice", "A real-style HR interview: 5 questions, then your score and tips.")
            Spacer(Modifier.height(18.dp))
            Text("Which job?", style = MaterialTheme.typography.titleSmall, color = En.Ink)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Interview.roles.forEach { r ->
                    val on = r == role
                    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) En.Indigo else En.Card).pressable(Moment.Select, true) { onRole(r) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Text(r, style = MaterialTheme.typography.labelLarge, color = if (on) Color.White else En.Ink)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = role, onValueChange = { onRole(it.take(80)) }, singleLine = true,
                label = { Text("Or type the job") }, shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = En.Indigo, unfocusedBorderColor = En.Line, focusedContainerColor = En.Card, unfocusedContainerColor = En.Card),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            Text("Job description (optional)", style = MaterialTheme.typography.titleSmall, color = En.Ink)
            Text("Paste it from the job post. Questions will match the job.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = jd, onValueChange = { onJd(it.take(2000)) }, minLines = 4, maxLines = 8,
                placeholder = { Text("We are looking for a sales executive who can…") }, shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = En.Indigo, unfocusedBorderColor = En.Line, focusedContainerColor = En.Card, unfocusedContainerColor = En.Card),
                modifier = Modifier.fillMaxWidth()
            )
            Text("Leave out your phone number and address.", style = MaterialTheme.typography.labelSmall, color = En.InkMuted, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(12.dp))
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Start interview", Modifier.fillMaxWidth(), enabled = role.isNotBlank(), icon = Icons.Rounded.Mic, moment = Moment.Select, onClick = onStart)
        }
    }
}

/** The interview score card. */
@Composable
fun InterviewResultScreen(role: String, score: InterviewScore, language: HelpLanguage, reveal: Float, onTryAgain: () -> Unit, onDone: () -> Unit) {
    val tone = when { score.score >= 75 -> En.Leaf; score.score >= 50 -> En.MarigoldDeep; else -> En.Coral }
    Box(Modifier.fillMaxSize().background(En.heroBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(26.dp))
            Text("Interview score", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            Text(role, style = MaterialTheme.typography.headlineSmall, color = En.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            ProgressRing(score.score / 100f * reveal, size = 170.dp, stroke = 12.dp, color = tone,
                label = "${(score.score * reveal).toInt()}", sub = "out of 100")
            Spacer(Modifier.height(10.dp))
            Pill(
                when { score.score >= 75 -> "Ready for the real one"; score.score >= 50 -> "Getting there"; else -> "Practise a few more times" },
                color = tone.copy(alpha = 0.14f), textColor = tone
            )
            Spacer(Modifier.height(18.dp))
            EnCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.Check, null, tint = En.Leaf, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column { Text("What went well", style = MaterialTheme.typography.titleSmall, color = En.Ink); Text(score.strengths, style = MaterialTheme.typography.bodyMedium, color = En.InkSoft) }
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Rounded.TaskAlt, null, tint = En.MarigoldDeep, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column { Text("Work on this", style = MaterialTheme.typography.titleSmall, color = En.Ink); Text(score.improve, style = MaterialTheme.typography.bodyMedium, color = En.InkSoft) }
                    }
                    if (score.nativeTip != null) {
                        Text(score.nativeTip, style = TextStyle(fontFamily = language.script, fontSize = 15.sp, color = En.IndigoDeep))
                    }
                }
            }
            if (!score.fromTutor) {
                Spacer(Modifier.height(10.dp))
                Text("Practice-mode score from this phone. The AI tutor gives a fuller score.", style = MaterialTheme.typography.bodySmall, color = En.InkMuted, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EnButton("Try again", Modifier.weight(1f), style = EnButtonStyle.Ghost, icon = Icons.Rounded.Replay, onClick = onTryAgain)
                EnButton("Done", Modifier.weight(1f), moment = Moment.Complete, onClick = onDone)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** One mistake card in the next-day lesson: see the old sentence, say the better one. */
data class MistakeLessonItem(val said: String, val better: String, val why: String, val nativeWhy: String?)

@Composable
fun MistakeLessonScreen(
    item: MistakeLessonItem, index: Int, total: Int, language: HelpLanguage,
    listening: Boolean, heard: String?, right: Boolean?,
    onHear: () -> Unit, onMic: () -> Unit, onNext: () -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(index + 1, total, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Text("Mistake lesson", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            Text("Say it the better way", style = MaterialTheme.typography.headlineMedium, color = En.Ink)
            Spacer(Modifier.height(16.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.CoralSoft, border = null) {
                Column {
                    Text("You said", style = MaterialTheme.typography.labelMedium, color = En.Coral)
                    Text(item.said, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                }
            }
            Spacer(Modifier.height(10.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.LeafSoft, border = null, onClick = onHear) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Better", style = MaterialTheme.typography.labelMedium, color = En.Leaf)
                        Text(item.better, style = MaterialTheme.typography.headlineSmall, color = En.Ink)
                    }
                    Icon(Icons.Rounded.VolumeUp, "Hear it", tint = En.Leaf, modifier = Modifier.size(26.dp))
                }
            }
            if (item.why.isNotBlank() || item.nativeWhy != null) {
                Spacer(Modifier.height(10.dp))
                if (item.why.isNotBlank()) Text(item.why, style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
                if (item.nativeWhy != null) Text(item.nativeWhy, style = TextStyle(fontFamily = language.script, fontSize = 15.sp, color = En.IndigoDeep))
            }
            Spacer(Modifier.height(16.dp))
            when {
                listening -> Text(heard ?: "Listening…", style = MaterialTheme.typography.bodyLarge, color = En.InkSoft)
                right == true -> Pill("Perfect! That's right.", color = En.LeafSoft, textColor = En.Leaf, icon = Icons.Rounded.Check)
                right == false -> Column {
                    Pill("Almost. Hear it once and try again.", color = En.MarigoldSoft, textColor = En.MarigoldDeep)
                    if (!heard.isNullOrBlank()) Text("I heard: $heard", style = MaterialTheme.typography.bodySmall, color = En.InkMuted, modifier = Modifier.padding(top = 6.dp))
                }
                else -> Text("Tap the mic and say the green sentence.", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
            }
        }
        Column(Modifier.padding(20.dp)) {
            if (right == true) EnButton(if (index + 1 >= total) "Finish" else "Next", Modifier.fillMaxWidth(), moment = Moment.Complete, onClick = onNext)
            else Row(verticalAlignment = Alignment.CenterVertically) {
                EnButton("Skip", style = EnButtonStyle.Ghost, height = 50.dp, onClick = onNext)
                Spacer(Modifier.width(12.dp))
                EnButton(if (listening) "Stop" else "Say it", Modifier.weight(1f), icon = Icons.Rounded.Mic,
                    style = if (listening) EnButtonStyle.Reward else EnButtonStyle.Primary,
                    moment = if (listening) Moment.MicOff else Moment.MicOn, onClick = onMic)
            }
        }
    }
}

/** Home card: yesterday's mistakes become today's short lesson. */
@Composable
fun MistakeLessonCard(count: Int, done: Boolean, onStart: () -> Unit) {
    EnCard(Modifier.fillMaxWidth(), color = if (done) En.LeafSoft else En.CoralSoft, border = null, onClick = if (done) null else onStart) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(if (done) Icons.Rounded.TaskAlt else Icons.Rounded.History, if (done) En.Leaf else En.Coral, size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (done) "Mistake lesson done" else "Your mistake lesson", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Text(
                    if (done) "Well done. Those mistakes are getting fixed." else "$count sentences from your last calls. Say each one right. 2 minutes.",
                    style = MaterialTheme.typography.bodySmall, color = En.InkSoft
                )
            }
            if (!done) Pill("Start", color = En.Coral, textColor = Color.White)
        }
    }
}

/** Home card shown once when reminders are on but the phone hasn't allowed notifications yet. */
@Composable
fun ReminderAskCard(hourLabel: String, onAllow: () -> Unit, onNotNow: () -> Unit) {
    EnCard(Modifier.fillMaxWidth(), color = En.IndigoSoft, border = null) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.NotificationsActive, En.Indigo, size = 44.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("A daily reminder?", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                    Text("One nudge at $hourLabel, only on days you haven't practised.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EnButton("Not now", Modifier.weight(1f), style = EnButtonStyle.Ghost, height = 46.dp, onClick = onNotNow)
                EnButton("Yes, remind me", Modifier.weight(1f), height = 46.dp, onClick = onAllow)
            }
        }
    }
}

fun hourLabel(h: Int): String = when {
    h == 0 -> "12 AM"; h < 12 -> "$h AM"; h == 12 -> "12 PM"; else -> "${h - 12} PM"
}
