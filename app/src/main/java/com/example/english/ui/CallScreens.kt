package com.example.english.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.Correction
import com.example.english.data.HelpLanguage
import com.example.english.data.TutorVoiceChoice
import com.example.english.feedback.Moment
import com.example.english.theme.En
import com.example.english.voice.OrbState
import com.example.english.voice.Turn

/**
 * In-app AI call. Designed to feel like a phone call with a friend, not a test:
 *  - one big orb, big captions, nothing else moving;
 *  - corrections wait until the learner finishes their turn and slide up as small cards ("Better way"),
 *    never interrupting mid-sentence;
 *  - "Hint" shows the next words to say; "Help" switches the tutor to the learner's language for one line.
 */
@Composable
fun CallScreen(
    tutor: TutorVoiceChoice,
    language: HelpLanguage,
    secondsLeft: Int,
    orb: OrbState,
    loudness: Float,
    lastTurns: List<Turn>,
    liveCaption: String,
    correction: Correction?,
    hint: String?,
    captionsOn: Boolean,
    onMic: () -> Unit,
    onHint: () -> Unit,
    onHelp: () -> Unit,
    onToggleCaptions: () -> Unit,
    onEnd: () -> Unit,
    modeLabel: String? = null,
    topicTitle: String? = null,
    question: com.example.english.data.TalkQuestion? = null,
    questionLabel: String? = null,
    handsFree: Boolean? = null,
    onHandsFree: () -> Unit = {}
) {
    Box(Modifier.fillMaxSize().background(En.callBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(14.dp))
            Text(tutor.tutorName, style = MaterialTheme.typography.headlineMedium, color = Color.White)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(if (secondsLeft > 30) En.Leaf else En.Marigold))
                Spacer(Modifier.width(6.dp))
                Text(
                    "%d:%02d left today".format(secondsLeft / 60, secondsLeft % 60),
                    style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.7f)
                )
            }
            if (modeLabel != null) {
                Spacer(Modifier.height(8.dp))
                Pill(modeLabel, color = Color.White.copy(alpha = 0.12f), textColor = Color.White)
            }
            if (topicTitle != null || handsFree != null) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (topicTitle != null) Pill("About: $topicTitle", color = En.Marigold.copy(alpha = 0.22f), textColor = En.Marigold, icon = Icons.Rounded.AutoStories)
                    if (handsFree != null) {
                        Box(Modifier.clip(RoundedCornerShape(50)).pressable(Moment.Select, true, onHandsFree)) {
                            Pill(
                                if (handsFree) "Hands-free on" else "Hands-free",
                                color = if (handsFree) En.Leaf else Color.White.copy(alpha = 0.12f), textColor = Color.White, icon = Icons.Rounded.Headset
                            )
                        }
                    }
                }
            }
            if (question != null) {
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.10f)).padding(16.dp)
                ) {
                    if (questionLabel != null) Text(questionLabel, style = MaterialTheme.typography.labelMedium, color = En.Marigold)
                    Text(question.en, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    if (question.native.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(question.native, style = TextStyle(fontFamily = language.script, fontSize = 15.sp, lineHeight = 22.sp, color = Color.White.copy(alpha = 0.8f)))
                    }
                }
            }
            if (handsFree == true) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "You can lock the phone and keep talking. Earphones work best.",
                    style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f), textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 30.dp)
                )
            }
            Spacer(Modifier.weight(0.4f))
            VoiceOrb(orb, loudness, size = if (question != null) 190.dp else 260.dp)
            Spacer(Modifier.height(4.dp))
            // captions
            if (captionsOn) {
                Column(Modifier.padding(horizontal = 26.dp).height(120.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    lastTurns.takeLast(2).forEach { t ->
                        Text(
                            t.text,
                            style = if (t.fromTutor) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                            color = if (t.fromTutor) Color.White else En.Marigold.copy(alpha = 0.95f),
                            textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                    if (liveCaption.isNotBlank()) {
                        Text(liveCaption, style = MaterialTheme.typography.bodyLarge, color = En.Marigold, textAlign = TextAlign.Center)
                    }
                }
            } else Spacer(Modifier.height(120.dp))
            Spacer(Modifier.weight(0.6f))
            AnimatedVisibility(visible = correction != null, enter = fadeIn() + slideInVertically { it / 2 }) {
                correction?.let { BetterWayCard(it, language, Modifier.padding(horizontal = 18.dp)) }
            }
            AnimatedVisibility(visible = hint != null && correction == null, enter = fadeIn() + slideInVertically { it / 2 }) {
                Row(
                    Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(alpha = 0.12f)).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Lightbulb, null, tint = En.Marigold)
                    Spacer(Modifier.width(10.dp))
                    Text("Try: “${hint ?: ""}”", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                CallAction(Icons.Rounded.Lightbulb, "Hint", onHint)
                CallAction(Icons.Rounded.Translate, language.english, onHelp)
                MicButton(listening = orb == OrbState.Listening, onClick = onMic)
                CallAction(Icons.Rounded.Subtitles, if (captionsOn) "Captions" else "No text", onToggleCaptions)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(54.dp).clip(CircleShape).background(En.Coral).pressable(Moment.CallEnd, true, onEnd),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.CallEnd, "End call", tint = Color.White) }
                    Spacer(Modifier.height(4.dp))
                    Text("End", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun CallAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(54.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)).pressable(Moment.Tap, true, onClick),
            contentAlignment = Alignment.Center
        ) { Icon(icon, label, tint = Color.White) }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
    }
}

/** The kindest possible correction: what you said, a better way, one short reason, in your language if you want. */
@Composable
fun BetterWayCard(c: Correction, language: HelpLanguage, modifier: Modifier = Modifier, light: Boolean = false) {
    val nativeWhy = c.nativeWhy?.takeIf { it.isNotBlank() && (c.live || language.code == "kn-IN") }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (light) En.Card else Color.White).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (c.pro) Pill("Say it like a pro", color = En.LeafSoft, textColor = En.Leaf, icon = Icons.Rounded.AutoAwesome)
            else Pill("Better way to say it", color = En.CoralSoft, textColor = En.Coral)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Rounded.VolumeUp, "Hear it", tint = En.Indigo, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(
            c.said,
            style = if (c.pro) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyMedium.copy(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough),
            color = En.InkMuted
        )
        Text(c.better, style = MaterialTheme.typography.titleLarge, color = En.Ink)
        Spacer(Modifier.height(6.dp))
        Text(c.why, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
        if (nativeWhy != null) {
            Text(nativeWhy, style = TextStyle(fontFamily = language.script, fontSize = 14.sp, color = En.MarigoldDeep))
        }
    }
}

data class CallSummary(
    val minutes: Int,
    val seconds: Int,
    val wordsSpoken: Int,
    val longestAnswerSec: Int,
    val scores: Map<String, Int>,
    val corrections: List<Correction>,
    val newWords: List<String>,
    val xp: Int
)

@Composable
fun CallSummaryScreen(summary: CallSummary, language: HelpLanguage, revealed: Float, onPracticeMistakes: () -> Unit, onDone: () -> Unit) {
    Box(Modifier.fillMaxSize().background(En.rewardBackground)) {
        MarigoldPetals(revealed, Modifier.fillMaxSize(), count = 24, seed = 3)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            Mitra(size = 96.dp, mood = MitraMood.Celebrate)
            Text("Great call!", style = MaterialTheme.typography.headlineLarge, color = En.Ink)
            Text(
                "You spoke for ${summary.minutes} min ${summary.seconds} s · ${summary.wordsSpoken} words",
                style = MaterialTheme.typography.bodyMedium, color = En.InkSoft
            )
            Spacer(Modifier.height(6.dp))
            Pill("+${(summary.xp * (revealed * 1.8f).coerceAtMost(1f)).toInt()} XP", color = En.Marigold, textColor = En.Ink)
            Spacer(Modifier.height(16.dp))
            EnCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val colors = listOf(En.Indigo, En.Leaf, En.Violet, En.Sky)
                    summary.scores.entries.forEachIndexed { i, (k, v) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val f = (revealed * 1.8f).coerceAtMost(1f)
                            ProgressRing(v / 100f * f, size = 60.dp, stroke = 6.dp, label = "${(v * f).toInt()}", color = colors[i % 4], track = colors[i % 4].copy(alpha = 0.15f))
                            Spacer(Modifier.height(4.dp))
                            Text(k, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Scores check if you were understood, not your accent.",
                style = MaterialTheme.typography.bodySmall, color = En.InkMuted, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            SectionHeader("${summary.corrections.size} things to say better")
            summary.corrections.forEach {
                BetterWayCard(it, language, Modifier.padding(bottom = 10.dp), light = true)
            }
            if (summary.newWords.isNotEmpty()) {
                SectionHeader("New words you used")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.newWords.forEach { Pill(it, color = En.LeafSoft, textColor = En.Leaf) }
                }
            }
            Spacer(Modifier.height(20.dp))
            EnButton("Practise these mistakes (2 min)", Modifier.fillMaxWidth(), style = EnButtonStyle.Reward, moment = Moment.Select, onClick = onPracticeMistakes)
            Spacer(Modifier.height(10.dp))
            EnButton("Done", Modifier.fillMaxWidth(), style = EnButtonStyle.Ghost, height = 50.dp, onClick = onDone)
            Spacer(Modifier.height(20.dp))
            Text(" ", fontWeight = FontWeight.Bold)
        }
    }
}
