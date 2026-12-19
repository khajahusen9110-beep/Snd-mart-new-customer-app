package com.example.ui.screens.market

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.MarketApplicant
import com.example.data.repository.MarketApplication
import com.example.data.repository.MarketRepository
import kotlinx.coroutines.launch

// Jobs: people apply (no price offers). The employer sees who applied, with their phone, and can shortlist.
// Same idea as the big job apps: apply in one tap, the employer calls the people they like.

internal val EXPERIENCE_CHOICES = listOf("Fresher", "1-3 years", "3+ years")

/** Words for an application's status, for the job seeker and for the employer. */
internal fun applicationStatusText(status: String, employerSide: Boolean): Pair<String, Tone> = when (status) {
    "applied" -> (if (employerSide) "New" else "Applied") to Tone.Info
    "shortlisted" -> "Shortlisted" to Tone.Success
    "hired" -> "Hired" to Tone.Success
    "rejected" -> (if (employerSide) "Not picked" else "Not selected") to Tone.Neutral
    "withdrawn" -> "Withdrawn" to Tone.Neutral
    else -> status to Tone.Neutral
}

/** Plain 10-digit Indian number for tel: and WhatsApp links. */
internal fun phoneDigits(p: String): String = p.filter(Char::isDigit).let { if (it.length == 12 && it.startsWith("91")) it.drop(2) else it }

internal fun callNumber(ctx: Context, phone: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phoneDigits(phone)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

internal fun whatsAppNumber(ctx: Context, phone: String, text: String) {
    val url = "https://wa.me/91${phoneDigits(phone)}?text=${Uri.encode(text)}"
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Apply for a job: name, phone, experience and a short note, in a sheet from the bottom. The phone goes to the employer. */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ApplySheet(
    jobTitle: String, knownName: String?, knownPhone: String?, busy: Boolean,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    onDismiss: () -> Unit, onSend: (name: String, phone: String, experience: String?, note: String?) -> Unit,
) {
    var name by remember { mutableStateOf(knownName.orEmpty().take(80)) }
    var phone by remember { mutableStateOf(phoneDigits(knownPhone.orEmpty()).takeLast(10)) }
    var exp by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    val ok = name.trim().length >= 2 && phone.length == 10
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Mk.Surface, shape = MkShape.Sheet) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp)) {
            Column(Modifier.padding(horizontal = MkGutter)) {
                Text("Apply for this job", style = MkType.H1, color = Mk.Ink)
                Text(jobTitle, style = MkType.BodySm, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = MkGutter, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MkField(name, { if (it.length <= 80) name = it }, "Your name", placeholder = "Name the employer will see")
                MkField(phone, { phone = it.filter(Char::isDigit).take(10) }, "Phone number", phone = true, prefix = "+91 ", helper = "The employer will call you on this number.")
                Text("Experience", style = MkType.Label, color = Mk.Ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    EXPERIENCE_CHOICES.forEach { e -> MkPill(e, exp == e, { exp = if (exp == e) null else e }) }
                }
                MkField(note, { if (it.length <= 300) note = it }, "Message (optional)", singleLine = false, minLines = 2, maxChars = 300, placeholder = "Example: I can join on Monday. I have a bike.")
                MkNotice("Never pay money to get a job. A real employer does not ask for a fee.", Tone.Warn)
            }
            Row(Modifier.padding(horizontal = MkGutter).padding(top = 4.dp, bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MkSecondaryButton("Cancel", onDismiss, Modifier.weight(1f))
                MkPrimaryButton("Send application", { onSend(name.trim(), phone, exp, note.ifBlank { null }) }, Modifier.weight(1.6f), enabled = ok, loading = busy)
            }
        }
    }
}

/** How applying works, shown on a job post in place of the offer steps. */
@Composable
internal fun JobApplySteps() {
    MkCard {
        Text("How applying works", style = MkType.Title, color = Mk.Ink)
        Spacer(Modifier.height(14.dp))
        val steps = listOf(
            "Tap Apply" to "Send your name, phone and experience. It is free.",
            "Employer checks" to "They see your application and can shortlist you.",
            "You get a call" to "When you are shortlisted, the employer's number also shows in My applications.",
        )
        steps.forEachIndexed { i, (t, s) ->
            Row(Modifier.padding(bottom = if (i < steps.lastIndex) 12.dp else 0.dp)) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(Mk.BrandSoft), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", style = MkType.Micro, color = Mk.BrandDeep)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(t, style = MkType.Label, color = Mk.Ink)
                    Text(s, style = MkType.BodySm, color = Mk.Ink2)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        MkNotice("Never pay any fee or deposit to get a job. Report the post if someone asks.", Tone.Warn)
    }
}

/** The job seeker's own applications (a tab of My offers). */
@Composable
internal fun MyApplicationsList(onOpenListing: (String) -> Unit, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<MarketApplication>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(reload) { MarketRepository.myApplications().onSuccess { items = it; error = null }.onFailure { error = it.message; items = emptyList() } }
    val list = items
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        error?.let { e -> item("err") { MkNotice(e, Tone.Danger, action = "Try again", onAction = { reload++ }) } }
        when {
            list == null -> items(2) { ListingSkeleton() }
            list.isEmpty() && error == null -> item("empty") {
                MkEmptyState(Icons.Outlined.WorkOutline, "No applications yet", "Jobs you apply for show here, with the employer's answer.")
            }
            else -> items(list, key = { it.id }) { a ->
                val (tag, tone) = applicationStatusText(a.status, employerSide = false)
                MkCard(onClick = { onOpenListing(a.listingId) }) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(a.title, style = MkType.Title, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(listOfNotNull(a.employerName, a.locality).joinToString("  ·  "), style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            PriceText(a.salary, a.period, style = MkType.Title)
                        }
                        MkTag(tag, tone)
                    }
                    Text("Applied on ${shortDate(a.createdAt)}" + if (a.listingStatus != "live") "  ·  Job closed" else "", style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.padding(top = 6.dp))
                    val phone = a.employerPhone
                    if (phone != null) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MkPrimaryButton("Call", { callNumber(ctx, phone) }, Modifier.weight(1f), icon = Icons.Outlined.Call)
                        MkSecondaryButton("WhatsApp", { whatsAppNumber(ctx, phone, "Hi, I applied on Sndmart for \"${a.title}\".") }, Modifier.weight(1f), icon = Icons.Outlined.Chat)
                    } else if (a.status == "applied" || a.status == "shortlisted") {
                        MkTextButton("Withdraw application", {
                            scope.launch { MarketRepository.withdrawApplication(a.id).onSuccess { reload++ }.onFailure { error = it.message } }
                        }, color = Mk.Ink2, modifier = Modifier.offset(x = (-12).dp))
                    }
                }
            }
        }
    }
}

/** The employer's list of people who applied for one job. Call, WhatsApp, shortlist or say no. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ApplicantsSheet(listingId: String, jobTitle: String, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<MarketApplicant>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(listingId, reload) {
        MarketRepository.jobApplicants(listingId).onSuccess { items = it; error = null }.onFailure { error = it.message; items = emptyList() }
    }
    fun set(a: MarketApplicant, status: String) {
        // show it at once, then ask the server
        items = items?.map { if (it.id == a.id) it.copy(status = status, isNew = false) else it }
        scope.launch { MarketRepository.setApplicationStatus(a.id, status).onFailure { error = it.message; reload++ } }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Mk.Surface, shape = MkShape.Sheet, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp)) {
            Column(Modifier.padding(horizontal = MkGutter)) {
                Text("People who applied", style = MkType.H1, color = Mk.Ink)
                Text(jobTitle, style = MkType.BodySm, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val list = items
            LazyColumn(contentPadding = PaddingValues(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                error?.let { e -> item("err") { MkNotice(e, Tone.Danger, action = "Try again", onAction = { reload++ }) } }
                when {
                    list == null -> items(2) { ListingSkeleton() }
                    list.isEmpty() && error == null -> item("empty") {
                        MkEmptyState(Icons.Outlined.PeopleOutline, "No one has applied yet", "We will send you a notification when someone applies.")
                    }
                    else -> items(list, key = { it.id }) { a -> ApplicantCard(a, onCall = { callNumber(ctx, a.phone) },
                        onWhatsApp = { whatsAppNumber(ctx, a.phone, "Hi ${a.name}, about your application on Sndmart for \"$jobTitle\".") },
                        onStatus = { set(a, it) }) }
                }
                item("tip") { Text("Call the people you like soon: good people get other jobs fast. Never ask anyone for money.", style = MkType.Caption, color = Mk.Ink3) }
                item("pad") { Spacer(Modifier.navigationBarsPadding().height(8.dp)) }
            }
        }
    }
}

@Composable
private fun ApplicantCard(a: MarketApplicant, onCall: () -> Unit, onWhatsApp: () -> Unit, onStatus: (String) -> Unit) {
    val (tag, tone) = applicationStatusText(if (a.isNew && a.status == "applied") "applied" else a.status, employerSide = true)
    MkCard(padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MkAvatar(a.name, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(a.name, style = MkType.Title, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(a.experience, "Applied ${shortDate(a.createdAt)}".takeIf { shortDate(a.createdAt).isNotBlank() }).joinToString("  ·  "), style = MkType.Caption, color = Mk.Ink3)
            }
            if (a.status != "applied" || a.isNew) MkTag(tag, tone)
        }
        a.note?.let { Text("\"$it\"", style = MkType.BodySm, color = Mk.Ink2, modifier = Modifier.padding(top = 8.dp)) }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MkPrimaryButton("Call", onCall, Modifier.weight(1f), icon = Icons.Outlined.Call)
            MkSecondaryButton("WhatsApp", onWhatsApp, Modifier.weight(1f), icon = Icons.Outlined.Chat)
        }
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            StatusChoice(Icons.Outlined.StarOutline, "Shortlist", a.status == "shortlisted") { onStatus(if (a.status == "shortlisted") "applied" else "shortlisted") }
            StatusChoice(Icons.Outlined.TaskAlt, "Hired", a.status == "hired") { onStatus(if (a.status == "hired") "applied" else "hired") }
            StatusChoice(Icons.Outlined.DoNotDisturbOn, "Not now", a.status == "rejected") { onStatus(if (a.status == "rejected") "applied" else "rejected") }
        }
    }
}

@Composable
private fun StatusChoice(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, shape = MkShape.Md, colors = ButtonDefaults.textButtonColors(contentColor = if (on) Mk.Brand else Mk.Ink2)) {
        Icon(if (on) Icons.Rounded.CheckCircle else icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MkType.Label)
    }
}
