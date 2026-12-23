package com.example.english.ui

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.HelpLanguage
import com.example.english.data.LearnerSnapshot
import com.example.english.data.QuizQuestion
import com.example.english.data.Study
import com.example.english.data.StudyKind
import com.example.english.data.StudyStatus
import com.example.english.feedback.Moment
import com.example.english.theme.En

fun StudyKind.icon(): ImageVector = when (this) {
    StudyKind.Pdf -> Icons.Rounded.PictureAsPdf
    StudyKind.YouTube -> Icons.Rounded.SmartDisplay
    StudyKind.Article -> Icons.Rounded.Newspaper
    StudyKind.Video -> Icons.Rounded.Movie
    StudyKind.Photo -> Icons.Rounded.PhotoCamera
}

fun StudyKind.tint(): Color = when (this) {
    StudyKind.Pdf -> En.Coral
    StudyKind.YouTube -> Color(0xFFE5383B)
    StudyKind.Article -> En.Leaf
    StudyKind.Video -> En.Violet
    StudyKind.Photo -> En.Sky
}

/**
 * "Learn from anything": a student gives notes, a chapter, a video or a YouTube link and gets a lesson,
 * a quiz and a talk about it in English, with help in their own language.
 */
@Composable
fun LearnHubScreen(
    learner: LearnerSnapshot,
    studies: List<Study>?,
    note: String?,
    onPick: (StudyKind) -> Unit,
    onOpen: (Study) -> Unit
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(En.callBackground).padding(20.dp)) {
            Column {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("Learn from anything", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Give a chapter, notes or a video. Get a lesson, a quiz and a talk with ${learner.tutor.tutorName}, explained in ${learner.language.english}.",
                            style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Mitra(size = 70.dp, mood = MitraMood.Happy)
                }
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("Summary", color = Color.White.copy(alpha = 0.14f), textColor = Color.White)
                    Pill("Quiz", color = Color.White.copy(alpha = 0.14f), textColor = Color.White)
                    Pill("Talk", color = Color.White.copy(alpha = 0.14f), textColor = Color.White)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SourceTile(StudyKind.Pdf, Modifier.weight(1f)) { onPick(StudyKind.Pdf) }
            SourceTile(StudyKind.YouTube, Modifier.weight(1f)) { onPick(StudyKind.YouTube) }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SourceTile(StudyKind.Video, Modifier.weight(1f)) { onPick(StudyKind.Video) }
            SourceTile(StudyKind.Photo, Modifier.weight(1f)) { onPick(StudyKind.Photo) }
        }
        Spacer(Modifier.height(12.dp))
        EnCard(Modifier.fillMaxWidth(), onClick = { onPick(StudyKind.Article) }, padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(StudyKind.Article.icon(), StudyKind.Article.tint(), size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(StudyKind.Article.label, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                    Text("Today's news, a blog, an exam topic page", style = MaterialTheme.typography.labelSmall, color = En.InkSoft)
                }
                Pill("New", color = En.LeafSoft, textColor = En.Leaf)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(En.Sand).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = En.InkSoft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "Only you can see your studies. Files are deleted after reading. Please use only your own notes or things you're allowed to share.",
                style = MaterialTheme.typography.bodySmall, color = En.InkSoft
            )
        }
        if (note != null) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(En.CoralSoft).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, null, tint = En.Coral, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(note, style = MaterialTheme.typography.bodySmall, color = En.Ink)
            }
        }
        Spacer(Modifier.height(18.dp))
        SectionHeader("Your studies")
        when {
            studies == null -> Text("Log in to save your studies.", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
            studies.isEmpty() -> Text("Nothing yet. Pick a PDF, a video or a link above.", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
            else -> studies.forEach { s -> StudyRow(s) { onOpen(s) } }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SourceTile(kind: StudyKind, modifier: Modifier, onClick: () -> Unit) {
    EnCard(modifier.height(118.dp), onClick = onClick, padding = 14.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            IconBadge(kind.icon(), kind.tint(), size = 42.dp)
            Column {
                Text(kind.label, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Text(kind.hint, style = MaterialTheme.typography.labelSmall, color = En.InkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun StudyRow(s: Study, onClick: () -> Unit) {
    EnCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(s.kind.icon(), s.kind.tint(), size = 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleSmall, color = En.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(s.kind.label, style = MaterialTheme.typography.labelSmall, color = En.InkMuted)
            }
            when (s.status) {
                StudyStatus.Ready -> Pill("Ready", color = En.LeafSoft, textColor = En.Leaf)
                StudyStatus.Reading -> Pill("Reading…", color = En.MarigoldSoft, textColor = En.MarigoldDeep)
                StudyStatus.Failed -> Pill("Couldn't read", color = En.CoralSoft, textColor = En.Coral)
            }
        }
    }
}

@Composable
fun StudyLinkScreen(kind: StudyKind, link: String, error: String?, busy: Boolean, onChange: (String) -> Unit, onPaste: () -> Unit, onStart: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 2, onBack = onBack)
        Column(Modifier.weight(1f).padding(horizontal = 22.dp)) {
            Spacer(Modifier.height(8.dp))
            IconBadge(kind.icon(), kind.tint(), size = 56.dp)
            Spacer(Modifier.height(14.dp))
            if (kind == StudyKind.Article) ScreenTitle("Paste a news or article link", "A free news story, a blog or a topic page. We read it and make your lesson.")
            else ScreenTitle("Paste a YouTube link", "A class, a talk, a news story: any public video. We watch it and make your lesson.")
            Spacer(Modifier.height(18.dp))
            OutlinedTextField(
                value = link, onValueChange = onChange, singleLine = true,
                placeholder = { Text(if (kind == StudyKind.Article) "https://…" else "https://youtu.be/…") },
                isError = error != null,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = En.Indigo, unfocusedBorderColor = En.Line, focusedContainerColor = En.Card, unfocusedContainerColor = En.Card),
                modifier = Modifier.fillMaxWidth()
            )
            if (error != null) {
                Text(error, style = MaterialTheme.typography.bodySmall, color = En.Coral, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(12.dp))
            EnButton("Paste from clipboard", style = EnButtonStyle.Ghost, icon = Icons.Rounded.ContentPaste, height = 46.dp, onClick = onPaste)
            if (kind == StudyKind.Article) {
                Spacer(Modifier.height(14.dp))
                Text("Pages that need a login or a paid plan can't be read.", style = MaterialTheme.typography.bodySmall, color = En.InkMuted)
            }
        }
        Column(Modifier.padding(20.dp)) {
            EnButton(if (busy) "Starting…" else "Make my lesson", Modifier.fillMaxWidth(), enabled = link.isNotBlank() && !busy, moment = Moment.Select, onClick = onStart)
        }
    }
}

/** While the server reads: friendly steps that tick along, never a frozen spinner. */
@Composable
fun StudyReadingScreen(kind: StudyKind, title: String, elapsedSec: Int, error: String?, onBack: () -> Unit, onRetry: () -> Unit) {
    val steps = listOf("Reading your ${kind.label.lowercase()}", "Writing a short summary", "Making your lesson and words", "Making a quiz and talk questions")
    val doneSteps = when { elapsedSec < 6 -> 0; elapsedSec < 14 -> 1; elapsedSec < 24 -> 2; else -> 3 }
    Box(Modifier.fillMaxSize().background(En.heroBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TopProgress(2, 2, onBack = onBack)
            Spacer(Modifier.weight(0.4f))
            Box(contentAlignment = Alignment.Center) {
                ProgressRing(if (error != null) 1f else (0.15f + doneSteps * 0.25f), size = 190.dp, stroke = 10.dp, color = if (error != null) En.Coral else En.Indigo)
                Mitra(size = 120.dp, mood = if (error != null) MitraMood.Sleepy else MitraMood.Listening)
            }
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.headlineSmall, color = En.Ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(18.dp))
            if (error != null) {
                Text(error, style = MaterialTheme.typography.bodyLarge, color = En.Ink, textAlign = TextAlign.Center)
                Spacer(Modifier.height(18.dp))
                EnButton("Try something else", Modifier.fillMaxWidth(), onClick = onRetry)
            } else {
                EnCard(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        steps.forEachIndexed { i, step ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val done = i < doneSteps
                                val now = i == doneSteps
                                Box(
                                    Modifier.size(24.dp).clip(CircleShape).background(if (done) En.Leaf else if (now) En.IndigoSoft else En.Sand),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    else if (now) Box(Modifier.size(8.dp).scale(0.7f + 0.5f * loopPhase(900)).clip(CircleShape).background(En.Indigo))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(step, style = MaterialTheme.typography.bodyLarge, color = if (done || now) En.Ink else En.InkMuted)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("This takes about a minute. You can leave; it stays in Your studies.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.weight(0.6f))
        }
    }
}

enum class LessonTab(val label: String) { Summary("Summary"), Lesson("Lesson"), Words("Words") }

@Composable
fun StudyLessonScreen(
    study: Study, language: HelpLanguage, tab: LessonTab, showNative: Boolean,
    onTab: (LessonTab) -> Unit, onToggleNative: () -> Unit, onSpeak: (String) -> Unit,
    onQuiz: () -> Unit, onTalk: () -> Unit, tutorName: String, onBack: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(0, 0, onBack = onBack)
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(study.kind.icon(), study.kind.tint(), size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(study.title, style = MaterialTheme.typography.headlineSmall, color = En.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(En.Sand).padding(4.dp)) {
                LessonTab.entries.forEach { t ->
                    val sel = t == tab
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (sel) En.Card else Color.Transparent)
                            .pressable(Moment.Select, true) { onTab(t) }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(t.label, style = MaterialTheme.typography.labelLarge, color = if (sel) En.Indigo else En.InkSoft) }
                }
            }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp)) {
            when (tab) {
                LessonTab.Summary -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (showNative) "In ${language.english}" else "In simple English", style = MaterialTheme.typography.labelMedium, color = En.MarigoldDeep, modifier = Modifier.weight(1f))
                        if (study.summaryNative.isNotBlank()) {
                            Box(Modifier.clip(RoundedCornerShape(50)).pressable(Moment.Select, true, onToggleNative)) {
                                Pill(if (showNative) "Show English" else "Show in ${language.native}", icon = Icons.Rounded.Translate)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    EnCard(Modifier.fillMaxWidth()) {
                        Column {
                            if (showNative) Text(study.summaryNative, style = TextStyle(fontFamily = language.script, fontSize = 18.sp, lineHeight = 29.sp, color = En.Ink))
                            else Text(study.summaryEn, style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp, lineHeight = 28.sp), color = En.Ink)
                            if (!showNative) {
                                Spacer(Modifier.height(10.dp))
                                Box(Modifier.clip(RoundedCornerShape(50)).pressable(Moment.Tap, true) { onSpeak(study.summaryEn) }) {
                                    Pill("Listen", color = En.IndigoSoft, textColor = En.Indigo, icon = Icons.Rounded.VolumeUp)
                                }
                            }
                        }
                    }
                }
                LessonTab.Lesson -> study.points.forEachIndexed { i, p ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Box(Modifier.size(30.dp).clip(CircleShape).background(En.Indigo), contentAlignment = Alignment.Center) {
                            Text("${i + 1}", style = MaterialTheme.typography.titleSmall, color = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.en, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                            if (p.native.isNotBlank()) Text(p.native, style = TextStyle(fontFamily = language.script, fontSize = 15.sp, lineHeight = 23.sp, color = En.InkSoft))
                        }
                    }
                }
                LessonTab.Words -> study.words.forEach { w ->
                    EnCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), padding = 14.dp, onClick = { onSpeak(w.word) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(w.word, style = MaterialTheme.typography.titleLarge, color = En.Ink)
                                    Spacer(Modifier.width(10.dp))
                                    Text(w.meaning, style = TextStyle(fontFamily = language.script, fontSize = 15.sp, color = En.MarigoldDeep))
                                }
                                Text("“${w.example}”", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                            }
                            Icon(Icons.Rounded.VolumeUp, "Hear it", tint = En.Indigo)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(En.Card).padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EnButton("Quiz", Modifier.weight(1f), style = EnButtonStyle.Reward, icon = Icons.Rounded.Quiz, enabled = study.quiz.isNotEmpty(), height = 54.dp, onClick = onQuiz)
            EnButton("Talk with $tutorName", Modifier.weight(1.4f), icon = Icons.Rounded.Forum, moment = Moment.CallConnect, enabled = study.talk.isNotEmpty(), height = 54.dp, onClick = onTalk)
        }
    }
}

/** One multiple-choice question; after a pick it shows right and wrong, and why in the learner's language. */
@Composable
fun QuizScreen(title: String, q: QuizQuestion, index: Int, total: Int, picked: Int?, language: HelpLanguage, onPick: (Int) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(index + 1, total, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = En.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(8.dp))
            Text(q.q, style = MaterialTheme.typography.headlineSmall, color = En.Ink)
            Spacer(Modifier.height(18.dp))
            q.options.forEachIndexed { i, opt ->
                val state = when {
                    picked == null -> 0
                    i == q.answer -> 1
                    i == picked -> 2
                    else -> 3
                }
                val sc by animateFloatAsState(if (state == 1 && picked != null) 1.02f else 1f, label = "opt")
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.padding(vertical = 5.dp).fillMaxWidth().scale(sc).clip(shape)
                        .background(when (state) { 1 -> En.LeafSoft; 2 -> En.CoralSoft; else -> En.Card })
                        .border(if (state == 1 || state == 2) 2.dp else 1.dp, when (state) { 1 -> En.Leaf; 2 -> En.Coral; else -> En.Line }, shape)
                        .pressable(Moment.Select, picked == null) { onPick(i) }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isNative = opt.any { it.code > 0x0900 }
                    Text(
                        opt, modifier = Modifier.weight(1f),
                        style = if (isNative) TextStyle(fontFamily = language.script, fontSize = 17.sp, color = if (state == 3) En.InkMuted else En.Ink)
                        else MaterialTheme.typography.titleMedium.copy(color = if (state == 3) En.InkMuted else En.Ink)
                    )
                    when (state) {
                        1 -> Icon(Icons.Rounded.Check, "Right", tint = En.Leaf)
                        2 -> Icon(Icons.Rounded.Close, "Wrong", tint = En.Coral)
                    }
                }
            }
            if (picked != null && q.why.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                EnCard(Modifier.fillMaxWidth(), color = En.MarigoldSoft, border = null) {
                    Column {
                        Text(if (picked == q.answer) "Right!" else "The right answer is above", style = MaterialTheme.typography.labelMedium, color = En.MarigoldDeep)
                        val isNative = q.why.any { it.code > 0x0900 }
                        Text(q.why, style = if (isNative) TextStyle(fontFamily = language.script, fontSize = 16.sp, lineHeight = 25.sp, color = En.Ink) else MaterialTheme.typography.bodyLarge.copy(color = En.Ink))
                    }
                }
            }
        }
        Column(Modifier.padding(20.dp)) {
            EnButton(if (index + 1 >= total) "See my score" else "Next", Modifier.fillMaxWidth(), enabled = picked != null, moment = Moment.Select, onClick = onNext)
        }
    }
}

@Composable
fun QuizDoneScreen(score: Int, total: Int, revealed: Float, talkLabel: String?, onTalk: () -> Unit, onDone: () -> Unit) {
    Box(Modifier.fillMaxSize().background(En.rewardBackground)) {
        MarigoldPetals(revealed, Modifier.fillMaxSize(), count = if (score * 2 >= total) 30 else 10, seed = 5)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.5f))
            Mitra(size = 130.dp, mood = if (score * 2 >= total) MitraMood.Celebrate else MitraMood.Happy)
            Spacer(Modifier.height(18.dp))
            ProgressRing(score / total.coerceAtLeast(1).toFloat() * revealed.coerceAtMost(1f), size = 120.dp, stroke = 10.dp, label = "$score/$total", sub = "right", color = En.Leaf, track = En.LeafSoft)
            Spacer(Modifier.height(18.dp))
            Text(
                when { score == total -> "Perfect!"; score * 2 >= total -> "Well done!"; else -> "Good try!" },
                style = MaterialTheme.typography.displaySmall, color = En.Ink
            )
            Text(
                if (score == total) "You know this well. Now say it out loud." else "Talking about it is the best way to remember.",
                style = MaterialTheme.typography.bodyLarge, color = En.InkSoft, textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1f))
            if (talkLabel != null) {
                EnButton(talkLabel, Modifier.fillMaxWidth(), icon = Icons.Rounded.Forum, moment = Moment.CallConnect, onClick = onTalk)
                Spacer(Modifier.height(10.dp))
            }
            EnButton("Done", Modifier.fillMaxWidth(), style = if (talkLabel == null) EnButtonStyle.Primary else EnButtonStyle.Ghost, onClick = onDone)
        }
    }
}
