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
import androidx.compose.material.icons.rounded.Check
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

data class Room(val title: String, val band: String, val people: Int, val host: String, val womenOnly: Boolean = false, val listenOnly: Boolean = false)

/**
 * Real-person practice. Safety is visible, not buried: numbers are never shown, every room has an AI
 * moderator, women-only rooms, 18+ only, report in one tap. If no partner is found in 20 seconds,
 * the AI partner joins so nobody waits alone.
 */
@Composable
fun PeopleScreen(learner: LearnerSnapshot, rooms: List<Room>, onFindPartner: () -> Unit, onRoom: (Room) -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        ScreenTitle("Talk to real people", "Learners like you, at your level. Safe and friendly.")
        Spacer(Modifier.height(14.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(En.callBackground).padding(20.dp)) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(En.Leaf))
                    Spacer(Modifier.width(8.dp))
                    Text("128 learners online at Level 1-2", style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.8f))
                }
                Spacer(Modifier.height(10.dp))
                Text("1-to-1 practice call", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text("5 minutes, a topic card to help, AI partner if nobody is free in 20 s.", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
                Spacer(Modifier.height(14.dp))
                EnButton("Find a partner", style = EnButtonStyle.Reward, moment = Moment.CallConnect, height = 50.dp, onClick = onFindPartner)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Number hidden", color = En.LeafSoft, textColor = En.Leaf, icon = Icons.Rounded.Shield)
            Pill("18+ only", color = En.SkySoft, textColor = En.Sky)
            Pill("1-tap report", color = En.CoralSoft, textColor = En.Coral, icon = Icons.Rounded.Flag)
        }
        Spacer(Modifier.height(18.dp))
        SectionHeader("Voice rooms now")
        rooms.forEach { r -> RoomCard(r) { onRoom(r) } }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RoomCard(r: Room, onClick: () -> Unit) {
    EnCard(Modifier.fillMaxWidth().padding(vertical = 5.dp), onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // stacked avatars
            Box(Modifier.width(62.dp).height(40.dp)) {
                listOf(En.Marigold, En.Sky, En.Lotus).forEachIndexed { i, c ->
                    Box(
                        Modifier.padding(start = (i * 14).dp).size(36.dp).clip(CircleShape).background(c).border(2.dp, En.Card, CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text(listOf("A", "S", "P")[i], style = MaterialTheme.typography.labelMedium, color = Color.White) }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, color = En.Ink)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Level ${r.band} · ${r.people} inside · ${r.host}", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                }
                if (r.womenOnly || r.listenOnly) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (r.womenOnly) Pill("Women only", color = En.LotusSoft, textColor = En.Lotus)
                        if (r.listenOnly) Pill("Listen only for you", color = En.Sand, textColor = En.InkSoft, icon = Icons.Rounded.Headset)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Text("Join", style = MaterialTheme.typography.labelLarge, color = En.Indigo)
        }
    }
}

@Composable
fun ProgressScreen(learner: LearnerSnapshot, onJourney: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(14.dp))
        ScreenTitle("Your progress")
        Spacer(Modifier.height(14.dp))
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
                Text("From your last 5 calls", style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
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
                    Text("Before and after", style = MaterialTheme.typography.titleMedium, color = En.IndigoDeep)
                    Text("Hear your first day's voice next to today's. Ready after 7 days.", style = MaterialTheme.typography.bodySmall, color = En.IndigoDeep.copy(alpha = 0.8f))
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

/**
 * Honest pricing (top complaint in competitor reviews is billing):
 * monthly only, no weekly traps, reminder before any charge, cancel in 2 taps, pay-once option.
 */
@Composable
fun PlansScreen(selected: String, onSelect: (Plan) -> Unit, onContinue: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(En.Paper).statusBarsPadding().navigationBarsPadding()) {
        TopProgress(1, 1, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            ScreenTitle("Talk more, pay fairly", "Monthly plans. No weekly charges. No surprises.")
            Spacer(Modifier.height(14.dp))
            Plans.all.forEach { p ->
                val sel = p.id == selected
                Box(Modifier.padding(top = if (p.highlight) 16.dp else 6.dp, bottom = 6.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                            .background(if (sel) En.IndigoSoft else En.Card)
                            .border(if (sel) 2.dp else 1.dp, if (sel) En.Indigo else En.Line, RoundedCornerShape(24.dp))
                            .pressable(Moment.Select, true) { onSelect(p) }
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleLarge, color = En.Ink)
                            Text(p.aiMinutes, style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                            Text(p.note, style = MaterialTheme.typography.bodySmall, color = En.InkSoft)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(if (p.pricePerMonth == 0) "₹0" else "₹${p.pricePerMonth}", style = MaterialTheme.typography.headlineMedium, color = En.Ink)
                            Text(if (p.pricePerMonth == 0) "always" else "per month", style = MaterialTheme.typography.labelSmall, color = En.InkSoft)
                        }
                    }
                    if (p.highlight) {
                        Pill("Most chosen", Modifier.align(Alignment.TopEnd).offset(y = (-12).dp).padding(end = 18.dp), color = En.Marigold, textColor = En.Ink)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            listOf(
                "Reminder 2 days before every charge",
                "Cancel in 2 taps, inside the app",
                "Pay once for a month, without autopay, if you like",
                "Unused minutes are shown clearly, never hidden"
            ).forEach { line ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Check, null, tint = En.Leaf, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(line, style = MaterialTheme.typography.bodyMedium, color = En.Ink)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Column(Modifier.padding(20.dp)) {
            EnButton(if (selected == "free") "Keep free plan" else "Continue", Modifier.fillMaxWidth(), moment = Moment.Select, onClick = onContinue)
            Text("Payments are not switched on in this test version.", style = MaterialTheme.typography.bodySmall, color = En.InkMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        }
    }
}

@Composable
fun ProfileScreen(
    learner: LearnerSnapshot,
    soundOn: Boolean, hapticsOn: Boolean, calmMotion: Boolean,
    onSound: (Boolean) -> Unit, onHaptics: (Boolean) -> Unit, onCalmMotion: (Boolean) -> Unit,
    onLanguage: () -> Unit, onTutor: () -> Unit, onPartnerPrefs: () -> Unit, onReminder: () -> Unit, onBack: () -> Unit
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
            SettingRow(Icons.Rounded.Person, "Practice partner settings", "Who you can be matched with", null, onPartnerPrefs)
            SettingRow(Icons.Rounded.Notifications, "Daily reminder", "7:30 PM", null, onReminder)
            Spacer(Modifier.height(10.dp))
            SectionHeader("Feel")
            ToggleRow(Icons.Rounded.VolumeUp, "Sounds", "Soft sounds for right answers and calls", soundOn, onSound)
            ToggleRow(Icons.Rounded.Vibration, "Vibration", "Gentle taps you can feel", hapticsOn, onHaptics)
            ToggleRow(Icons.Rounded.Animation, "Calm motion", "Fewer moving things on screen", calmMotion, onCalmMotion)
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

object DemoRooms {
    val list = listOf(
        Room("Introduce yourself", "0-1", 6, "AI host"),
        Room("Talk about your village or town", "0-1", 4, "AI host"),
        Room("Job interview practice", "2-3", 8, "Mentor Priya", listenOnly = true),
        Room("Evening chai chat", "0-1", 5, "AI host", womenOnly = true)
    )
}
