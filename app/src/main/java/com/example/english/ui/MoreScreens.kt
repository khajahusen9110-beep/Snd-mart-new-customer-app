package com.example.english.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.english.data.LearnerSnapshot
import com.example.english.data.Plan
import com.example.english.data.Plans
import com.example.english.feedback.Moment
import com.example.english.theme.En

/**
 * Real-person practice is not built yet, so this tab says so plainly and offers the AI tutor meanwhile.
 * The safety rules shown are the ones the feature will launch with (research doc "Real people").
 */
@Composable
fun PeopleScreen(learner: LearnerSnapshot, onTalkToTutor: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        ScreenTitle("Talk to real people", "Practice calls with learners at your level are coming soon.")
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(En.callBackground).padding(20.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill("Coming soon", color = En.Marigold, textColor = En.Ink)
                    Spacer(Modifier.weight(1f))
                    Mitra(size = 64.dp, mood = MitraMood.Happy)
                }
                Spacer(Modifier.height(8.dp))
                Text("Until then, talk to ${learner.tutor.tutorName}", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    "${learner.tutor.tutorName} is patient, never judges, and you get 3 free minutes every day.",
                    style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f)
                )
                Spacer(Modifier.height(14.dp))
                EnButton("Talk to ${learner.tutor.tutorName} now", style = EnButtonStyle.Reward, moment = Moment.CallConnect, height = 50.dp, onClick = onTalkToTutor)
            }
        }
        Spacer(Modifier.height(18.dp))
        SectionHeader("How it will work")
        listOf(
            Triple(Icons.Rounded.Shield, En.Leaf, "Your phone number is never shown to anyone."),
            Triple(Icons.Rounded.Person, En.Sky, "Only adults, matched at your level."),
            Triple(Icons.Rounded.Flag, En.Coral, "Leave and report anyone in one tap.")
        ).forEach { (icon, tint, line) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(icon, tint, size = 40.dp)
                Spacer(Modifier.width(12.dp))
                Text(line, style = MaterialTheme.typography.bodyLarge, color = En.Ink)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ProgressScreen(learner: LearnerSnapshot, onJourney: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        ScreenTitle("Your progress")
        Spacer(Modifier.height(14.dp))
        val (label, step) = com.example.english.data.Confidence.label(learner.weekMinutes.sum() + learner.xp / 20, learner.level.number)
        EnCard(Modifier.fillMaxWidth(), color = En.MarigoldSoft, border = null) {
            Column {
                Text("Speaking confidence: $label", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    com.example.english.data.Confidence.all.forEachIndexed { i, name ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (i <= step) En.MarigoldDeep else Color.White))
                            Spacer(Modifier.height(4.dp))
                            Text(name, style = MaterialTheme.typography.labelSmall, color = if (i == step) En.Ink else En.InkSoft)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard("${learner.streakDays}", "day streak", En.MarigoldDeep, Modifier.weight(1f)) { Diya(size = 30.dp) }
            StatCard("${learner.weekMinutes.sum()}", "min this week", En.Indigo, Modifier.weight(1f))
            StatCard("${learner.xp}", "XP", En.Leaf, Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        EnCard(Modifier.fillMaxWidth()) {
            Column {
                Text("Minutes spoken", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Spacer(Modifier.height(12.dp))
                WeekBars(learner.weekMinutes, learner.todayMinutesGoal)
            }
        }
        Spacer(Modifier.height(16.dp))
        EnCard(Modifier.fillMaxWidth()) {
            Column {
                Text("Speaking scores", style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Text(
                    if (learner.scores.isEmpty()) "Finish your first call with ${learner.tutor.tutorName} to see your scores." else "From your last call",
                    style = MaterialTheme.typography.bodySmall, color = En.InkSoft
                )
                Spacer(Modifier.height(10.dp))
                learner.scores.forEach { (k, v) ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(k, style = MaterialTheme.typography.titleSmall, color = En.Ink, modifier = Modifier.width(80.dp))
                        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(En.IndigoSoft)) {
                            Box(Modifier.fillMaxWidth(v / 100f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(En.Indigo))
                        }
                        Text("  $v", style = MaterialTheme.typography.titleSmall, color = En.Ink)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        EnCard(Modifier.fillMaxWidth(), color = En.IndigoSoft, border = null, onClick = onJourney) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Level ${learner.level.number} · ${learner.level.name}", style = MaterialTheme.typography.titleMedium, color = En.IndigoDeep)
                    Text("Step ${learner.step} of 5. See your whole journey.", style = MaterialTheme.typography.bodySmall, color = En.IndigoDeep.copy(alpha = 0.8f))
                }
                Icon(Icons.Rounded.RecordVoiceOver, null, tint = En.Indigo)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun StatCard(value: String, label: String, color: Color, modifier: Modifier, icon: (@Composable () -> Unit)? = null) {
    EnCard(modifier.height(112.dp), padding = 14.dp) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
            if (icon != null) icon()
            Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
            Text(label, style = MaterialTheme.typography.labelMedium, color = En.InkSoft)
        }
    }
}

@Composable
private fun WeekBars(minutes: List<Int>, goal: Int) {
    val days = listOf("M", "T", "W", "T", "F", "S", "S")
    val max = (minutes.maxOrNull() ?: 1).coerceAtLeast(goal).toFloat()
    Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        minutes.forEachIndexed { i, m ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (m > 0) "$m" else "", style = MaterialTheme.typography.labelSmall, color = En.InkSoft)
                Canvas(Modifier.width(26.dp).height(96.dp)) {
                    val h = size.height * (m / max)
                    drawRoundRect(En.IndigoSoft, Offset.Zero, size, CornerRadius(8.dp.toPx()))
                    if (m > 0) drawRoundRect(if (m >= goal) En.Indigo else Color(0xFF9D93F0), Offset(0f, size.height - h), Size(size.width, h), CornerRadius(8.dp.toPx()))
                    val gy = size.height * (1 - goal / max)
                    drawLine(En.Marigold, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2.dp.toPx())
                }
                Text(days[i], style = MaterialTheme.typography.labelMedium, color = En.InkMuted)
            }
        }
    }
}

/** Payments are not built yet: the free plan is live and paid plans are shown as coming soon. */
@Composable
fun PlansScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 1, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ScreenTitle("Plans", "Talk to your tutor free every day. Bigger plans are coming soon.")
            Spacer(Modifier.height(14.dp))
            Plans.all.forEach { p ->
                val free = p.pricePerMonth == 0
                Box(Modifier.padding(top = 10.dp, bottom = 4.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(if (free) En.IndigoSoft else En.Card)
                            .border(if (free) 2.dp else 1.dp, if (free) En.Indigo else En.Line, RoundedCornerShape(24.dp))
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleLarge, color = if (free) En.Ink else En.InkSoft)
                            Text(p.aiMinutes, style = MaterialTheme.typography.bodyMedium, color = if (free) En.Ink else En.InkSoft)
                            Text(p.note, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(if (free) "₹0" else "₹${p.pricePerMonth}", style = MaterialTheme.typography.headlineMedium, color = if (free) En.Ink else En.InkMuted)
                            Text(if (free) "always" else "per month", style = MaterialTheme.typography.labelSmall, color = En.InkSoft)
                        }
                    }
                    Pill(
                        if (free) "Your plan" else "Coming soon",
                        Modifier.align(Alignment.TopEnd).offset(y = (-12).dp).padding(end = 18.dp),
                        color = if (free) En.Leaf else En.Sand, textColor = if (free) Color.White else En.InkSoft
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "Your free minutes start again every morning. Practice drills like words and grammar don't use minutes.",
                style = MaterialTheme.typography.bodyMedium, color = En.InkSoft
            )
            Spacer(Modifier.height(10.dp))
        }
        Column(Modifier.padding(20.dp)) {
            EnButton("Back to practice", Modifier.fillMaxWidth(), onClick = onBack)
        }
    }
}

@Composable
fun ProfileScreen(
    learner: LearnerSnapshot,
    soundOn: Boolean, hapticsOn: Boolean, calmMotion: Boolean,
    onSound: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit, onCalmMotion: (Boolean) -> Unit,
    onLanguage: () -> Unit, onTutor: () -> Unit, onBack: () -> Unit,
    loggedIn: Boolean = true,
    onPrivacy: () -> Unit = {}, onTerms: () -> Unit = {}, onSignIn: () -> Unit = {}, onLogout: () -> Unit = {}, onDeleteAccount: () -> Unit = {},
    version: String = "",
    reminderOn: Boolean = true, reminderHour: Int = 19, onReminder: (Boolean) -> Unit = {}, onReminderHour: (Int) -> Unit = {},
    memory: List<com.example.english.voice.MemoryNote>? = null, forgetting: Boolean = false, onForget: () -> Unit = {}
) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(0, 0, onBack = onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(En.Indigo), contentAlignment = Alignment.Center) {
                    Text(learner.name.take(1), style = MaterialTheme.typography.headlineLarge, color = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(learner.name, style = MaterialTheme.typography.headlineSmall, color = En.Ink)
                    Text("Level ${learner.level.number} · ${learner.level.name}", style = MaterialTheme.typography.bodyMedium, color = En.InkSoft)
                }
            }
            Spacer(Modifier.height(18.dp))
            SectionHeader("Learning")
            SettingRow(Icons.Rounded.Language, "Help language", learner.language.native, learner.language, onLanguage)
            SettingRow(Icons.Rounded.SmartToy, "Tutor", learner.tutor.tutorName + " · " + learner.tutor.label, null, onTutor)
            ToggleRow(Icons.Rounded.NotificationsActive, "Daily reminder", "At ${hourLabel(reminderHour)}, only on days you haven't practised", reminderOn, onReminder)
            if (reminderOn) {
                Row(Modifier.fillMaxWidth().padding(start = 6.dp, top = 2.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 13, 19, 21).forEach { h ->
                        val on = h == reminderHour
                        Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) En.Indigo else En.Card).pressable(Moment.Select, true) { onReminderHour(h) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text(hourLabel(h), style = MaterialTheme.typography.labelLarge, color = if (on) Color.White else En.Ink)
                        }
                    }
                }
            }
            if (loggedIn) {
                Spacer(Modifier.height(10.dp))
                SectionHeader("What ${learner.tutor.tutorName} remembers")
                EnCard(Modifier.fillMaxWidth(), padding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        when {
                            memory == null -> Text("Couldn't load right now.", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                            memory.isEmpty() -> Text(
                                "Nothing yet. After a call, ${learner.tutor.tutorName} keeps a short note so the next talk can continue from there.",
                                style = MaterialTheme.typography.bodySmall, color = En.InkSoft
                            )
                            else -> {
                                memory.forEach { m ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Icon(Icons.Rounded.History, null, tint = En.InkMuted, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(m.text, style = MaterialTheme.typography.bodySmall, color = En.Ink)
                                    }
                                }
                                Text(
                                    if (forgetting) "Forgetting…" else "Forget all of this",
                                    style = MaterialTheme.typography.labelLarge, color = En.Coral,
                                    modifier = Modifier.pressable(Moment.Tap, !forgetting, onForget).padding(vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionHeader("Feel")
            ToggleRow(Icons.Rounded.VolumeUp, "Sounds", "Soft sounds for right answers and calls", soundOn, onSound)
            ToggleRow(Icons.Rounded.Vibration, "Vibration", "Gentle taps you can feel", hapticsOn, onHaptics)
            ToggleRow(Icons.Rounded.Animation, "Calm motion", "Fewer moving things on screen", calmMotion, onCalmMotion)
            Spacer(Modifier.height(10.dp))
            SectionHeader("Account")
            SettingRow(Icons.Rounded.Shield, "Privacy policy", "", null, onPrivacy)
            SettingRow(Icons.Rounded.Description, "Terms of use", "", null, onTerms)
            if (loggedIn) {
                SettingRow(Icons.AutoMirrored.Rounded.Logout, "Log out", "", null, onLogout)
                Text(
                    "Delete my account", style = MaterialTheme.typography.titleSmall, color = En.Coral,
                    modifier = Modifier.padding(vertical = 14.dp).pressable(Moment.Tap, true, onDeleteAccount).padding(4.dp)
                )
            } else {
                SettingRow(Icons.Rounded.Person, "Log in", "Save your progress and talk to your tutor", null, onSignIn)
            }
            if (version.isNotBlank()) {
                Text("Fluento $version", style = MaterialTheme.typography.labelSmall, color = En.InkMuted, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, value: String, valueLanguage: com.example.english.data.HelpLanguage?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(En.Card).pressable(Moment.Tap, true, onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, En.Indigo, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = En.Ink, modifier = Modifier.weight(1f))
        Text(value, style = if (valueLanguage != null) TextStyle(fontFamily = valueLanguage.script, fontSize = 15.sp, color = En.InkSoft) else MaterialTheme.typography.bodySmall.copy(color = En.InkSoft))
    }
}

@Composable
private fun ToggleRow(icon: ImageVector, title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(18.dp)).background(En.Card).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, En.Marigold, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = En.Ink)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
        }
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedTrackColor = En.Indigo))
    }
}
