package com.example.english.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.VolumeUp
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
import com.example.english.data.HelpLanguage
import com.example.english.data.ReadAloud
import com.example.english.data.TopicTalk
import com.example.english.feedback.Moment
import com.example.english.theme.En
import com.example.english.voice.OrbState

/** Read a short passage aloud; words the phone heard turn green, missed or misread words turn red. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadAloudScreen(
    passage: ReadAloud.Passage, results: List<Boolean>?, listening: Boolean, liveText: String,
    onMic: () -> Unit, onHear: () -> Unit, onTryAgain: () -> Unit, onDone: () -> Unit, onBack: () -> Unit,
    onWordTap: (String) -> Unit = {}, speakingWord: Int? = null
) {
    val words = ReadAloud.words(passage.text)
    val right = results?.count { it } ?: 0
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(if (results == null) 1 else 2, 2, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Text("Read aloud", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            Text(passage.title, style = MaterialTheme.typography.headlineMedium, color = En.Ink)
            Spacer(Modifier.height(14.dp))
            EnCard(Modifier.fillMaxWidth(), padding = 20.dp) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    words.forEachIndexed { i, (shown, _) ->
                        val ok = results?.getOrNull(i)
                        val playing = speakingWord == i
                        Text(
                            shown,
                            style = MaterialTheme.typography.headlineSmall.copy(fontSize = 23.sp, lineHeight = 32.sp),
                            color = when { playing -> Color.White; ok == true -> En.Leaf; ok == false -> En.Coral; else -> En.Ink },
                            // Red words can be tapped to hear the right sound.
                            modifier = if (ok == false) Modifier.clip(RoundedCornerShape(6.dp)).background(if (playing) En.Coral else En.CoralSoft)
                                .clickable(onClickLabel = "Hear $shown") { onWordTap(shown.trim { !it.isLetterOrDigit() && it != '\'' }) }
                                .padding(horizontal = 3.dp) else Modifier
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (results != null) {
                val pct = if (words.isEmpty()) 0 else right * 100 / words.size
                EnCard(Modifier.fillMaxWidth(), color = if (pct >= 85) En.LeafSoft else En.MarigoldSoft, border = null) {
                    Column {
                        Text(
                            when { pct >= 95 -> "Excellent reading!"; pct >= 85 -> "Very good!"; pct >= 60 -> "Good. The red words need one more try."; else -> "Let's try again, a little slower." },
                            style = MaterialTheme.typography.titleMedium, color = if (pct >= 85) En.Leaf else En.MarigoldDeep
                        )
                        Text("$right of ${words.size} words were clear.", style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                        if (right < words.size) {
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.VolumeUp, null, tint = En.Coral, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tap a red word to hear it, then say it once.", style = MaterialTheme.typography.labelLarge, color = En.Ink)
                            }
                        }
                        Text("Phones sometimes mishear. If a red word felt right, try it once more.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                    }
                }
            } else if (listening && liveText.isNotBlank()) {
                Text(liveText, style = MaterialTheme.typography.bodyLarge, color = En.InkSoft)
            } else {
                Text("Tap the mic and read the whole passage at your normal speed.", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
            }
        }
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (results == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EnButton("Hear it", style = EnButtonStyle.Ghost, icon = Icons.Rounded.VolumeUp, height = 50.dp, onClick = onHear)
                    Spacer(Modifier.width(12.dp))
                    EnButton(
                        if (listening) "I'm done" else "Start reading", Modifier.weight(1f),
                        style = if (listening) EnButtonStyle.Reward else EnButtonStyle.Primary, icon = Icons.Rounded.Mic,
                        moment = if (listening) Moment.MicOff else Moment.MicOn, onClick = onMic
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    EnButton("Try again", Modifier.weight(1f), style = EnButtonStyle.Ghost, icon = Icons.Rounded.Replay, onClick = onTryAgain)
                    EnButton("Done", Modifier.weight(1f), moment = Moment.Complete, onClick = onDone)
                }
            }
        }
    }
}

/** Speak on one topic for 60 seconds. */
@Composable
fun TopicTalkScreen(topic: String, secondsLeft: Int, listening: Boolean, liveText: String, started: Boolean, onStart: () -> Unit, onStop: () -> Unit, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().background(En.callBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(18.dp))
            Pill("60-second talk", color = Color.White.copy(alpha = 0.14f), textColor = Color.White, icon = Icons.Rounded.Bolt)
            Spacer(Modifier.height(16.dp))
            Text(topic, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                if (started) "Keep going. It's fine to pause and think." else "Think for a moment, then speak for one minute.",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(0.5f))
            Box(contentAlignment = Alignment.Center) {
                ProgressRing(
                    secondsLeft / 60f, size = 230.dp, stroke = 12.dp,
                    color = if (secondsLeft > 10) En.Marigold else En.Coral, track = Color.White.copy(alpha = 0.12f)
                )
                VoiceOrb(if (listening) OrbState.Listening else OrbState.Idle, if (listening) 0.45f else 0f, size = 170.dp)
                Text("$secondsLeft", style = MaterialTheme.typography.displayMedium, color = Color.White)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                liveText.takeLast(120), style = MaterialTheme.typography.bodyLarge, color = En.Marigold, textAlign = TextAlign.Center,
                modifier = Modifier.height(72.dp)
            )
            Spacer(Modifier.weight(0.5f))
            if (!started) EnButton("Start talking", Modifier.fillMaxWidth(), style = EnButtonStyle.Reward, icon = Icons.Rounded.Mic, moment = Moment.MicOn, onClick = onStart)
            else EnButton("Finish now", Modifier.fillMaxWidth(), style = EnButtonStyle.OnDark, moment = Moment.MicOff, onClick = onStop)
            Spacer(Modifier.height(10.dp))
            EnButton("Back", style = EnButtonStyle.OnDark, height = 44.dp, onClick = onBack)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun TalkReportScreen(topic: String, r: TopicTalk.Report, language: HelpLanguage, onTryAgain: () -> Unit, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(16.dp))
            Text("Your 60-second report", style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            Text(topic, style = MaterialTheme.typography.headlineSmall, color = En.Ink)
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ReportStat("${r.words}", "words", En.Indigo, Modifier.weight(1f))
                ReportStat("${r.wordsPerMinute}", "words / min", En.Leaf, Modifier.weight(1f))
                ReportStat("${r.fillers}", "fillers", if (r.fillers >= 4) En.Coral else En.MarigoldDeep, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.IndigoSoft, border = null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Level guess: about ${r.levelGuess}", style = MaterialTheme.typography.titleMedium, color = En.IndigoDeep)
                        Text("A rough guess from one minute, not a test result.", style = MaterialTheme.typography.bodySmall, color = En.IndigoDeep.copy(alpha = 0.75f))
                    }
                    Text(r.levelGuess, style = MaterialTheme.typography.headlineMedium, color = En.Indigo)
                }
            }
            Spacer(Modifier.height(12.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.MarigoldSoft, border = null) {
                Column {
                    Text("Next time", style = MaterialTheme.typography.labelMedium, color = En.MarigoldDeep)
                    Text(r.tip, style = MaterialTheme.typography.bodyLarge, color = En.Ink)
                    if (r.fillerWords.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Fillers you used: " + r.fillerWords.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                    }
                }
            }
            if (r.corrections.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                SectionHeader("Better ways to say it")
                r.corrections.forEach { c ->
                    BetterWayCard(c, language, Modifier.padding(vertical = 5.dp), light = true)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EnButton("Try again", Modifier.weight(1f), style = EnButtonStyle.Ghost, icon = Icons.Rounded.Replay, onClick = onTryAgain)
            EnButton("Done", Modifier.weight(1f), moment = Moment.Complete, onClick = onDone)
        }
    }
}

@Composable
private fun ReportStat(value: String, label: String, color: Color, modifier: Modifier) {
    EnCard(modifier.height(96.dp), padding = 12.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
            Text(label, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
        }
    }
}

/** Home card: today's mission is one speaking task and one quick quiz. */
@Composable
fun MissionCard(speakDone: Boolean, quizDone: Boolean, onSpeak: () -> Unit, onQuiz: () -> Unit, modifier: Modifier = Modifier) {
    val count = (if (speakDone) 1 else 0) + (if (quizDone) 1 else 0)
    EnCard(modifier.fillMaxWidth(), color = if (count == 2) En.LeafSoft else En.Card) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (count == 2) "Mission complete!" else "Today's mission", style = MaterialTheme.typography.titleLarge, color = En.Ink)
                    Text(if (count == 2) "Come back tomorrow for a new one." else "2 small tasks, about 3 minutes", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                }
                ProgressRing(count / 2f, size = 52.dp, stroke = 6.dp, label = "$count/2", color = En.Leaf, track = En.LeafSoft)
            }
            Spacer(Modifier.height(12.dp))
            MissionRow(Icons.Rounded.Bolt, En.Marigold, "Speak for 60 seconds", speakDone, onSpeak)
            Spacer(Modifier.height(8.dp))
            MissionRow(Icons.Rounded.Quiz, En.Violet, "Word quiz, 5 questions", quizDone, onQuiz)
        }
    }
}

@Composable
private fun MissionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, text: String, done: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(if (done) Color.White.copy(alpha = 0.6f) else En.Paper)
            .pressable(Moment.Tap, !done, onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, tint, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.titleSmall, color = if (done) En.InkMuted else En.Ink, modifier = Modifier.weight(1f))
        if (done) Box(Modifier.size(24.dp).clip(CircleShape).background(En.Leaf), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
        } else Text("Start", style = MaterialTheme.typography.labelLarge, color = En.Indigo)
    }
}
