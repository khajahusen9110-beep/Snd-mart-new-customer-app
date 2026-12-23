package com.example.english.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChromeReaderMode
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.Correction
import com.example.english.data.HelpLanguage
import com.example.english.data.LearnerSnapshot
import com.example.english.data.Levels
import com.example.english.feedback.Moment
import com.example.english.theme.En

@Composable
fun PracticeHubScreen(learner: LearnerSnapshot, notebook: List<com.example.english.voice.NotebookEntry>? = emptyList(), onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        ScreenTitle("Practice", "Short drills, no limit. Speaking with AI uses minutes, these don't.")
        Spacer(Modifier.height(16.dp))
        PracticeRow(Icons.Rounded.AutoStories, En.Marigold, "Daily words", "3 new words in English and ${learner.language.english}") { onOpen("words") }
        PracticeRow(Icons.Rounded.RecordVoiceOver, En.Leaf, "Say it clearly", "Hard words, checked as you say them") { onOpen("pronunciation") }
        PracticeRow(Icons.Rounded.ChromeReaderMode, En.Sky, "Read aloud", "Read a short passage; missed words show in red") { onOpen("readaloud") }
        PracticeRow(Icons.Rounded.Bolt, En.MarigoldDeep, "60-second talk", "Speak on one topic, get a report") { onOpen("talk60") }
        PracticeRow(Icons.Rounded.Spellcheck, En.Violet, "Grammar", "Explained in ${learner.language.english}, practised in English") { onOpen("grammar") }
        PracticeRow(Icons.Rounded.TheaterComedy, En.Coral, "Roleplays", "Shop, bank, doctor, auto, train and more") { onOpen("roleplay") }
        PracticeRow(Icons.Rounded.WorkOutline, En.Sky, "Interview simulator", "Paste a job post, get 5 questions and a score") { onOpen("interview") }
        Spacer(Modifier.height(10.dp))
        SectionHeader("Mistake notebook")
        Text(
            "Mistakes come back until you say them right 3 times.",
            style = MaterialTheme.typography.bodySmall, color = En.InkSoft
        )
        Spacer(Modifier.height(10.dp))
        if (notebook.isNullOrEmpty()) {
            EnCard(Modifier.fillMaxWidth(), color = En.Sand, border = null) {
                Text(
                    if (notebook == null) "Log in and talk to ${learner.tutor.tutorName} to start your notebook."
                    else "No mistakes saved yet. After each call with ${learner.tutor.tutorName}, they show up here.",
                    style = MaterialTheme.typography.bodyMedium, color = En.InkSoft
                )
            }
        }
        notebook.orEmpty().map { "${it.said} → ${it.better}" to it.timesRight }.forEach { (t, n) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(En.Card).border(1.dp, En.Line, RoundedCornerShape(16.dp)).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(t, style = MaterialTheme.typography.titleSmall, color = En.Ink, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) { i -> Box(Modifier.size(10.dp).clip(CircleShape).background(if (i < n) En.Leaf else En.Line)) }
                }
            }
        }
        if (!notebook.isNullOrEmpty()) {
            Spacer(Modifier.height(10.dp))
            EnButton("Practise these now", Modifier.fillMaxWidth(), style = EnButtonStyle.Soft, height = 50.dp) { onOpen("mistakes") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PracticeRow(icon: ImageVector, tint: Color, title: String, sub: String, onClick: () -> Unit) {
    EnCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
            }
            Text("›", fontSize = 26.sp, color = En.InkMuted)
        }
    }
}

/** Flip card: English word on the front, meaning in the learner's language + example on the back. */
@Composable
fun WordCardScreen(word: String, meaning: String, example: String, language: HelpLanguage, flipped: Boolean, index: Int, total: Int, onFlip: () -> Unit, onKnow: () -> Unit, onPractise: () -> Unit, onBack: () -> Unit) {
    val rot by animateFloatAsState(if (flipped) 180f else 0f, tween(450), label = "flip")
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(index + 1, total, onBack = onBack)
        Spacer(Modifier.height(20.dp))
        Box(
            Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(360.dp)
                .graphicsLayer { rotationY = rot; cameraDistance = 14f * density }
                .clip(RoundedCornerShape(32.dp))
                .background(if (rot <= 90f) En.Card else En.IndigoSoft)
                .border(1.dp, En.Line, RoundedCornerShape(32.dp))
                .pressable(Moment.Select, true, onFlip),
            contentAlignment = Alignment.Center
        ) {
            if (rot <= 90f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Pill("NEW WORD", color = En.MarigoldSoft, textColor = En.MarigoldDeep)
                    Spacer(Modifier.height(18.dp))
                    Text(word, style = MaterialTheme.typography.displayMedium, color = En.Ink)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.VolumeUp, null, tint = En.Indigo)
                        Spacer(Modifier.width(6.dp))
                        Text("Tap to hear and flip", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                    }
                }
            } else {
                Column(Modifier.graphicsLayer { rotationY = 180f }.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(word, style = MaterialTheme.typography.headlineSmall, color = En.InkSoft)
                    Spacer(Modifier.height(6.dp))
                    Text(meaning, style = TextStyle(fontFamily = language.script, fontSize = 34.sp, color = En.IndigoDeep))
                    Spacer(Modifier.height(16.dp))
                    Text("“$example”", style = MaterialTheme.typography.titleLarge, color = En.Ink, textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            EnButton("I know it", Modifier.weight(1f), style = EnButtonStyle.Soft, moment = Moment.Correct, onClick = onKnow)
            EnButton("Say it", Modifier.weight(1f), moment = Moment.MicOn, onClick = onPractise)
        }
    }
}

/**
 * Pronunciation: each sound of the word gets a colour after you say it.
 * Green = clear, amber = almost, grey = not heard. No red, and the score is about being understood.
 */
/** Say a hard word; the phone's speech recogniser tells us whether it heard the right word. */
@Composable
fun PronunciationScreen(
    item: com.example.english.data.PronunciationWords.Item, index: Int, total: Int,
    listening: Boolean, heard: String?, clear: Boolean?,
    onHear: () -> Unit, onMic: () -> Unit, onNext: () -> Unit, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TopProgress(index + 1, total, onBack = onBack)
        Spacer(Modifier.height(16.dp))
        Text("Say this word", style = MaterialTheme.typography.titleMedium, color = En.InkSoft)
        Spacer(Modifier.height(18.dp))
        val partColor = when (clear) { true -> En.Leaf; false -> En.Amber; null -> En.Ink }
        Text(
            buildAnnotatedString {
                item.parts.forEachIndexed { i, part ->
                    withStyle(SpanStyle(color = partColor)) { append(part) }
                    if (i < item.parts.lastIndex) withStyle(SpanStyle(color = En.Line)) { append("·") }
                }
            },
            style = MaterialTheme.typography.displayLarge
        )
        Spacer(Modifier.height(6.dp))
        Text(item.ipa, style = MaterialTheme.typography.bodyLarge, color = En.InkSoft)
        Spacer(Modifier.height(12.dp))
        EnButton("Hear it", style = EnButtonStyle.Ghost, icon = Icons.Rounded.VolumeUp, height = 44.dp, onClick = onHear)
        Spacer(Modifier.height(16.dp))
        if (heard != null) {
            EnCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), color = if (clear == true) En.LeafSoft else En.MarigoldSoft, border = null) {
                Column {
                    Text(if (clear == true) "Clear!" else "Almost. Try once more.", style = MaterialTheme.typography.titleMedium, color = if (clear == true) En.Leaf else En.MarigoldDeep)
                    Text(if (heard.isBlank()) "We didn't hear anything. Speak a little louder." else "We heard: “$heard”", style = MaterialTheme.typography.bodyLarge, color = En.Ink)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        EnCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), color = En.Card) {
            Column {
                Text("Tip", style = MaterialTheme.typography.labelMedium, color = En.MarigoldDeep)
                Text(item.tip, style = MaterialTheme.typography.bodyLarge, color = En.Ink)
            }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(120.dp).clip(CircleShape).background(En.IndigoNight), contentAlignment = Alignment.Center) {
            VoiceOrb(if (listening) com.example.english.voice.OrbState.Listening else com.example.english.voice.OrbState.Idle, if (listening) 0.5f else 0f, size = 120.dp)
        }
        Spacer(Modifier.height(10.dp))
        if (clear == true) {
            EnButton(if (index + 1 >= total) "Finish" else "Next word", Modifier.padding(horizontal = 40.dp).fillMaxWidth(), style = EnButtonStyle.Reward, moment = Moment.Correct, onClick = onNext)
        } else {
            MicButtonLight(listening, onMic)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MicButtonLight(listening: Boolean, onClick: () -> Unit) {
    EnButton(if (listening) "I'm done" else "Tap and say it", Modifier.padding(horizontal = 40.dp).fillMaxWidth(), style = if (listening) EnButtonStyle.Reward else EnButtonStyle.Primary, moment = if (listening) Moment.MicOff else Moment.MicOn, onClick = onClick)
}

@Composable
private fun Legend(c: Color, t: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(c)); Spacer(Modifier.width(6.dp))
        Text(t, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
    }
}

/** Grammar in the learner's own language, then straight to speaking it. */
@Composable
fun GrammarScreen(title: String, nativeExplain: String, language: HelpLanguage, examples: List<Correction>, onPractise: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 3, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Pill("GRAMMAR · LEVEL 1", color = En.IndigoSoft, textColor = En.IndigoDeep)
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.headlineLarge, color = En.Ink)
            Spacer(Modifier.height(12.dp))
            EnCard(Modifier.fillMaxWidth(), color = En.MarigoldSoft, border = null) {
                Column {
                    Text("In ${language.english}", style = MaterialTheme.typography.labelMedium, color = En.MarigoldDeep)
                    Spacer(Modifier.height(4.dp))
                    Text(nativeExplain, style = TextStyle(fontFamily = language.script, fontSize = 18.sp, lineHeight = 28.sp, color = En.Ink))
                }
            }
            Spacer(Modifier.height(16.dp))
            examples.forEach { e ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(En.CoralSoft).padding(12.dp)) {
                        Text("Not quite", style = MaterialTheme.typography.labelSmall, color = En.Coral)
                        Text(e.said, style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                    }
                    Text("  →  ", color = En.InkMuted)
                    Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(En.LeafSoft).padding(12.dp)) {
                        Text("Natural", style = MaterialTheme.typography.labelSmall, color = En.Leaf)
                        Text(e.better, style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                    }
                }
            }
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Now say 3 sentences", Modifier.fillMaxWidth(), moment = Moment.MicOn, onClick = onPractise)
        }
    }
}

/** The journey: 7 levels as a path of diyas. Lit = done, glowing = current, unlit = ahead. */
@Composable
fun JourneyScreen(learner: LearnerSnapshot, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding()) {
        TopProgress(learner.level.number + 1, Levels.all.size, onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ScreenTitle("Your English journey", "7 levels, 5 steps each. Levels never go down.")
            Spacer(Modifier.height(14.dp))
            Levels.all.forEach { lv ->
                val state = when {
                    lv.number < learner.level.number -> 2
                    lv.number == learner.level.number -> 1
                    else -> 0
                }
                val offsetX = listOf(0, 40, 70, 40, 0, 40, 70)[lv.number]
                Row(Modifier.padding(start = offsetX.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(if (state > 0) lv.color.copy(alpha = 0.16f) else En.Sand)
                            .border(if (state == 1) 3.dp else 0.dp, if (state == 1) lv.color else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state == 0) Icon(Icons.Rounded.Lock, null, tint = En.InkMuted) else Diya(size = 44.dp, lit = true)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Level ${lv.number} · ${lv.name}", style = MaterialTheme.typography.titleMedium, color = if (state == 0) En.InkMuted else En.Ink)
                        Text("${lv.cefr} · ${lv.canDo}", style = MaterialTheme.typography.bodySmall, color = En.InkSoft, modifier = Modifier.width(220.dp))
                        if (state == 1) {
                            Spacer(Modifier.height(4.dp))
                            StepBars(learner.step - 1, color = lv.color)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
