package com.example.english.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiPeople
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.Goal
import com.example.english.data.HelpLanguage
import com.example.english.data.Languages
import com.example.english.data.Levels
import com.example.english.data.TutorVoiceChoice
import com.example.english.feedback.Moment
import com.example.english.theme.En
import com.example.english.voice.OrbState
import com.example.english.voice.SpeakingScorer

@Composable
fun WelcomeScreen(onStart: () -> Unit, onHaveAccount: () -> Unit) {
    Box(Modifier.fillMaxSize().background(En.heroBackground)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(0.4f))
            Text(
                com.example.english.EnglishAppSwitch.NAME,
                style = MaterialTheme.typography.headlineMedium, color = En.Indigo, textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(0.2f))
            Box(contentAlignment = Alignment.Center) {
                // greeting bubbles in a few languages float around Mitra
                Mitra(size = 170.dp, mood = MitraMood.Happy)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Languages.all.take(4).forEach { l ->
                    Text(l.hello, style = TextStyle(fontFamily = l.script, fontSize = 15.sp, color = l.tint))
                }
            }
            Spacer(Modifier.height(26.dp))
            Text(
                "Speak English\nwithout fear", style = MaterialTheme.typography.displayMedium, color = En.Ink, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "Practise with a patient AI friend who understands your language. Mistakes are welcome here.",
                style = MaterialTheme.typography.bodyLarge, color = En.InkSoft, textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1f))
            EnButton("Start speaking in 2 minutes", Modifier.fillMaxWidth(), moment = Moment.Select, onClick = onStart)
            Spacer(Modifier.height(10.dp))
            Text("No sign-up needed to try", style = MaterialTheme.typography.bodySmall, color = En.InkMuted)
            Spacer(Modifier.height(8.dp))
            EnButton("I already have an account", Modifier.fillMaxWidth(), style = EnButtonStyle.Ghost, height = 50.dp, onClick = onHaveAccount)
        }
    }
}

@Composable
fun LanguageScreen(selected: HelpLanguage?, onSelect: (HelpLanguage) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 4, onBack = onBack)
        ScreenTitle(
            "Which language do you speak at home?",
            "Your tutor will explain in this language when you need help.",
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(Languages.all) { l -> LanguageTile(l, l.code == selected?.code) { onSelect(l) } }
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Continue to English", Modifier.fillMaxWidth(), enabled = selected != null, moment = Moment.Select, onClick = onNext)
        }
    }
}

@Composable
private fun LanguageTile(l: HelpLanguage, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val sc by animateFloatAsState(if (selected) 1.03f else 1f, label = "lt")
    Column(
        Modifier.scale(sc).height(104.dp).clip(shape)
            .background(if (selected) l.tint.copy(alpha = 0.12f) else En.Card)
            .border(if (selected) 2.dp else 1.dp, if (selected) l.tint else En.Line, shape)
            .pressable(Moment.Select, true, onClick)
            .padding(16.dp)
    ) {
        Text(l.native, style = TextStyle(fontFamily = l.script, fontSize = 24.sp, lineHeight = 34.sp, color = En.Ink, fontWeight = FontWeight.SemiBold), maxLines = 1)
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(l.english, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
            Text("  →  English", style = MaterialTheme.typography.labelMedium, color = if (selected) l.tint else En.InkMuted)
        }
    }
}

@Composable
fun GoalScreen(goal: Goal?, minutes: Int, onGoal: (Goal) -> Unit, onMinutes: (Int) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(2, 4, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ScreenTitle("Why do you want to speak English?", "We'll pick conversations for this goal.", Modifier.padding(4.dp, 8.dp))
            Spacer(Modifier.height(10.dp))
            Goal.entries.forEach { g ->
                ChoiceTile(g == goal, Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = { onGoal(g) }) {
                    IconBadge(goalIcon(g), goalTint(g), size = 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(g.title, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                        Text(g.subtitle, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("How much time each day?", style = MaterialTheme.typography.titleLarge, color = En.Ink, modifier = Modifier.padding(start = 4.dp))
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(5 to "Easy", 10 to "Steady", 20 to "Serious").forEach { (m, label) ->
                    val sel = m == minutes
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(20.dp))
                            .background(if (sel) En.Indigo else En.Card)
                            .border(1.dp, if (sel) En.Indigo else En.Line, RoundedCornerShape(20.dp))
                            .pressable(Moment.Select, true) { onMinutes(m) }
                            .padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("$m min", style = MaterialTheme.typography.titleLarge, color = if (sel) Color.White else En.Ink)
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (sel) Color.White.copy(alpha = 0.8f) else En.InkSoft)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Next: a 2-minute chat", Modifier.fillMaxWidth(), enabled = goal != null, moment = Moment.Select, onClick = onNext)
        }
    }
}

/**
 * Placement test, done as a friendly chat, not an exam.
 * Calm design choices: no countdown timer, no red, the tutor waits; "I can't speak English yet"
 * is a respected answer that starts the learner at Level 0 without shame.
 */
fun goalIcon(g: Goal) = when (g) {
    Goal.Interview -> Icons.Rounded.WorkOutline
    Goal.Office -> Icons.Rounded.Apartment
    Goal.Daily -> Icons.Rounded.LocalCafe
    Goal.Study -> Icons.Rounded.School
    Goal.Business -> Icons.Rounded.Storefront
    Goal.Confidence -> Icons.Rounded.EmojiPeople
}

fun goalTint(g: Goal) = when (g) {
    Goal.Interview -> En.Sky; Goal.Office -> En.Indigo; Goal.Daily -> En.MarigoldDeep
    Goal.Study -> En.Violet; Goal.Business -> En.Leaf; Goal.Confidence -> En.Coral
}

@Composable
fun SpeakingTestScreen(
    questionIndex: Int,
    question: String,
    orb: OrbState,
    loudness: Float,
    caption: String,
    language: HelpLanguage,
    micAllowed: Boolean,
    onMic: () -> Unit,
    onAllowMic: () -> Unit,
    onBeginner: () -> Unit,
    onBack: () -> Unit
) {
    Box(Modifier.fillMaxSize().background(En.callBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { TopProgressOnDark(questionIndex + 1, 5, onBack) }
            }
            Spacer(Modifier.height(8.dp))
            Pill("Speaking check · ${questionIndex + 1} of 5", color = Color.White.copy(alpha = 0.12f), textColor = Color.White)
            Spacer(Modifier.weight(0.5f))
            AnimatedContent(
                targetState = question,
                transitionSpec = { (fadeIn(tween(300)) + slideInVertically { it / 6 }) togetherWith fadeOut(tween(200)) },
                label = "q"
            ) { q ->
                Text(q, style = MaterialTheme.typography.headlineMedium, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp))
            }
            Spacer(Modifier.height(8.dp))
            VoiceOrb(orb, loudness, size = 250.dp)
            Box(Modifier.height(64.dp).padding(horizontal = 28.dp), contentAlignment = Alignment.Center) {
                Text(
                    when {
                        caption.isNotBlank() -> "“$caption”"
                        orb == OrbState.Speaking -> "Listen…"
                        orb == OrbState.Listening -> "I'm listening. Take your time."
                        else -> "Tap the mic and answer in English"
                    },
                    style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f), textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.weight(1f))
            // help in the learner's language: always visible, never hidden behind a menu
            Row(
                Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.08f)).padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Translate, null, tint = En.Marigold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(language.stuckHint, style = TextStyle(fontFamily = language.script, fontSize = 15.sp, color = Color.White))
            }
            Spacer(Modifier.height(20.dp))
            if (micAllowed) {
                MicButton(listening = orb == OrbState.Listening, onClick = onMic)
            } else {
                EnButton("Allow microphone", Modifier.padding(horizontal = 24.dp).fillMaxWidth(), style = EnButtonStyle.Reward, icon = Icons.Rounded.Mic, onClick = onAllowMic)
                Spacer(Modifier.height(6.dp))
                Text("Only used while you practise. Nothing is shared.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.6f))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "I can't speak English yet",
                style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.pressable(Moment.Tap, true, onBeginner).padding(12.dp)
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TopProgressOnDark(step: Int, total: Int, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Close, "Close", tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.pressable(Moment.Tap, true, onBack).padding(10.dp))
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(total) { i ->
                Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i < step) En.Marigold else Color.White.copy(alpha = 0.18f)))
            }
        }
        Spacer(Modifier.width(16.dp))
    }
}

@Composable
fun MicButton(listening: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pulse = loopPhase(1200, still = 0.5f, reverse = true)
    Box(modifier.size(108.dp), contentAlignment = Alignment.Center) {
        if (listening) {
            Box(Modifier.size((88 + pulse * 20).dp).clip(CircleShape).background(En.Marigold.copy(alpha = 0.25f)))
        }
        Box(
            Modifier.size(84.dp).clip(CircleShape)
                .background(Brush.verticalGradient(if (listening) listOf(Color(0xFFFFCF5C), En.MarigoldDeep) else listOf(Color.White, Color(0xFFE9E6FF))))
                .pressable(if (listening) Moment.MicOff else Moment.MicOn, true, onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(if (listening) Icons.Rounded.GraphicEq else Icons.Rounded.Mic, if (listening) "Done speaking" else "Speak", tint = if (listening) En.Ink else En.Indigo, modifier = Modifier.size(38.dp))
        }
    }
}

@Composable
fun TestResultScreen(estimate: SpeakingScorer.Estimate, language: HelpLanguage, revealed: Float, onNext: () -> Unit) {
    val level = Levels.all[estimate.levelIndex]
    Box(Modifier.fillMaxSize().background(En.rewardBackground)) {
        MarigoldPetals(progress = revealed, modifier = Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))
            Mitra(size = 110.dp, mood = MitraMood.Celebrate)
            Text("Well done! You spoke English.", style = MaterialTheme.typography.headlineMedium, color = En.Ink, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            EnCard(Modifier.fillMaxWidth(), radius = 28.dp, padding = 22.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("YOUR STARTING LEVEL", style = MaterialTheme.typography.labelSmall, color = En.InkMuted)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(54.dp).clip(CircleShape).background(level.color), contentAlignment = Alignment.Center) {
                            Text("${level.number}", style = MaterialTheme.typography.headlineLarge, color = Color.White)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Level ${level.number} · ${level.name}", style = MaterialTheme.typography.headlineSmall, color = En.Ink)
                            Text("${level.cefr} · Step ${estimate.step} of 5", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        listOf("Fluency" to estimate.fluency, "Grammar" to estimate.grammar, "Words" to estimate.words, "Clarity" to estimate.clarity).forEach { (n, v) ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                val k = (revealed * 1.8f).coerceAtMost(1f)
                                ProgressRing(v / 100f * k, size = 58.dp, stroke = 6.dp, label = "${(v * k).toInt()}", color = level.color, track = level.color.copy(alpha = 0.15f))
                                Spacer(Modifier.height(4.dp))
                                Text(n, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Next goal: ${Levels.all.getOrNull(level.number + 1)?.canDo ?: level.canDo}",
                        style = MaterialTheme.typography.bodyMedium, color = En.Ink, textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "This is a first guess from 2 minutes. Your first week of practice will set it exactly.",
                style = MaterialTheme.typography.bodySmall, color = En.InkSoft, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(language.dailyLine, style = TextStyle(fontFamily = language.script, fontSize = 16.sp, color = En.MarigoldDeep))
            Spacer(Modifier.height(22.dp))
            EnButton("Choose my tutor", Modifier.fillMaxWidth(), style = EnButtonStyle.Reward, moment = Moment.Select, onClick = onNext)
        }
    }
}

@Composable
fun TutorChoiceScreen(choice: TutorVoiceChoice, playing: TutorVoiceChoice?, onChoose: (TutorVoiceChoice) -> Unit, onPlay: (TutorVoiceChoice) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(4, 4, onBack = onBack)
        ScreenTitle("Pick your tutor's voice", "Tap play to hear them. You can change it any time.", Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        Spacer(Modifier.height(14.dp))
        TutorVoiceChoice.entries.forEach { t ->
            val sel = t == choice
            val tint = if (t == TutorVoiceChoice.Female) En.Lotus else En.Sky
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 7.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(if (sel) tint.copy(alpha = 0.10f) else En.Card)
                    .border(if (sel) 2.dp else 1.dp, if (sel) tint else En.Line, RoundedCornerShape(26.dp))
                    .pressable(Moment.Select, true) { onChoose(t) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                    VoiceOrb(if (playing == t) OrbState.Speaking else OrbState.Idle, if (playing == t) 0.6f else 0f, size = 64.dp, onDark = false)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(t.tutorName, style = MaterialTheme.typography.headlineSmall, color = En.Ink)
                    Text(t.label, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
                    Spacer(Modifier.height(4.dp))
                    Text("“${t.line}”", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                }
                Box(
                    Modifier.size(46.dp).clip(CircleShape).background(tint).pressable(Moment.Tap, true) { onPlay(t) },
                    contentAlignment = Alignment.Center
                ) {
                    if (playing == t) WaveBars(true, color = Color.White) else Icon(Icons.Rounded.PlayArrow, "Play ${t.tutorName}", tint = Color.White)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(Modifier.padding(horizontal = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Lock, null, tint = En.InkMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Practice partners (real people) come later, with your own filters and safety settings.",
                style = MaterialTheme.typography.bodySmall, color = En.InkMuted
            )
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Save my progress", Modifier.fillMaxWidth(), moment = Moment.Select, onClick = onNext)
        }
    }
}
