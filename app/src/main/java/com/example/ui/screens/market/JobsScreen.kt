package com.example.ui.screens.market

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.GovtJob
import com.example.data.repository.MarketCategory
import com.example.data.repository.MarketListing
import com.example.data.repository.MarketRepository
import com.example.data.session.UserSessionManager
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

// =====================================================================================================================
// Jobs: its own section on the app home, with three tabs.
//  - Local work: daily work near you (construction, farm, loading...). Call or WhatsApp the poster straight away.
//  - Private jobs: monthly jobs with Apply (the number stays hidden until the employer shortlists).
//  - Government: only the Sndmart team posts here, every job has its official link, and Sndmart never asks money.
// =====================================================================================================================

enum class JobsTab { Local, Private, Government }

/** Which tab to open when the Jobs screen is opened from the home (read once). */
object JobsRequest {
    @Volatile var tab: JobsTab? = null
    fun take(): JobsTab? = tab.also { tab = null }
}

/** What the person said for "Post work by voice", handed to the post form (read once). */
data class VoiceJobDraft(
    val categoryId: String?, val title: String, val description: String, val price: String?, val period: String,
    val values: Map<String, String>,
) {
    companion object {
        @Volatile private var pending: VoiceJobDraft? = null
        fun put(d: VoiceJobDraft) { pending = d }
        fun take(): VoiceJobDraft? = pending.also { pending = null }
    }
}

/** Sample data for screenshots and tests. */
data class JobsSample(
    val cats: List<MarketCategory>, val jobTypes: Map<String, String>, val listings: List<MarketListing>, val govt: List<GovtJob>,
)

private val GOVT_SCOPES = listOf(
    null to "All", "karnataka" to "Karnataka", "central" to "Central", "railway" to "Railway", "police" to "Police",
    "bank" to "Bank", "teacher" to "Teacher", "defence" to "Defence",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JobsScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    /** Opens the normal post form (it picks up a voice draft if there is one). */
    onPostWork: () -> Unit,
    onRequireLogin: () -> Unit,
    onReport: () -> Unit = {},
    /** For tests and screenshots: show these instead of loading (null = load from the server). */
    sample: JobsSample? = null,
    startTab: JobsTab? = null,
) = MarketTheme {
    val city by sessionManager.selectedCity.collectAsState()
    val userId by sessionManager.userId.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptics = rememberHaptics()

    var tab by remember { mutableStateOf(startTab ?: JobsRequest.take() ?: JobsTab.Local) }
    var cats by remember { mutableStateOf<List<MarketCategory>>(emptyList()) }
    var jobTypes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var listings by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var govt by remember { mutableStateOf<List<GovtJob>>(emptyList()) }
    var govtScope by remember { mutableStateOf<String?>(null) }
    var subCat by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var fix by remember { mutableStateOf(LastFix.value) }
    var openGovt by remember { mutableStateOf<GovtJob?>(null) }
    var showVoice by remember { mutableStateOf(false) }
    var calling by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (sample != null) { cats = sample.cats; jobTypes = sample.jobTypes; return@LaunchedEffect }
        MarketRepository.categories().onSuccess { cats = it }
        jobTypes = MarketRepository.jobTypes()
        if (fix == null) fix = currentFix(context)
    }
    val jobsParent = cats.firstOrNull { it.parentId == null && it.kind == "job" }
    val jobCats = cats.filter { it.parentId != null && it.parentId == jobsParent?.id }
    val localCats = jobCats.filter { jobTypes[it.id] == "local" }
    val privateCats = jobCats.filter { jobTypes[it.id] != "local" }

    LaunchedEffect(city?.id, tab, govtScope, jobsParent?.id, subCat, reload, fix) {
        if (sample != null) { listings = sample.listings; govt = sample.govt.filter { govtScope == null || it.scope == govtScope }; loading = false; return@LaunchedEffect }
        val id = city?.id ?: return@LaunchedEffect
        loading = true; error = null
        if (tab == JobsTab.Government) {
            MarketRepository.govtJobs(id, govtScope).onSuccess { govt = it }.onFailure { govt = emptyList(); error = govtError(it.message) }
        } else {
            val parent = jobsParent?.id
            if (parent != null) {
                MarketRepository.nearby(id, fix?.lat, fix?.lng, 30.0, subCat ?: parent, query.trim(), if (fix != null) "nearest" else "newest", 0, 50)
                    .onSuccess { listings = it.first }.onFailure { error = it.message }
            } else listings = emptyList()
        }
        loading = false
    }
    val shown = when (tab) {
        JobsTab.Local -> listings.filter { it.categoryId != null && jobTypes[it.categoryId] == "local" }
        JobsTab.Private -> listings.filter { it.categoryId == null || jobTypes[it.categoryId] != "local" }
        JobsTab.Government -> emptyList()
    }

    fun contact(l: MarketListing, whatsapp: Boolean) {
        if (userId == null) { onRequireLogin(); return }
        calling = l.id
        scope.launch {
            MarketRepository.localJobContact(l.id)
                .onSuccess { (_, phone, wa) ->
                    haptics.confirm()
                    val digits = (if (whatsapp) wa else phone).filter { it.isDigit() }.takeLast(10)
                    val intent = if (whatsapp) {
                        val text = Uri.encode("Namaskara, I saw your Sndmart post: ${l.title}. Is the work still there?")
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$digits?text=$text"))
                    } else Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
                    try { context.startActivity(intent) } catch (e: ActivityNotFoundException) {
                        snackbar.showSnackbar(if (whatsapp) "WhatsApp is not on this phone." else "This phone cannot make calls.")
                    }
                }
                .onFailure { snackbar.showSnackbar(it.message ?: "Could not get the number") }
            calling = null
        }
    }

    Scaffold(
        topBar = { MkTopBar("Jobs", onBack, subtitle = city?.name) },
        floatingActionButton = {
            if (tab != JobsTab.Government) ExtendedFloatingActionButton(
                text = { Text(if (tab == JobsTab.Local) "Post work · bolkar" else "Post a job", style = MkType.Label) },
                icon = { Icon(if (tab == JobsTab.Local) Icons.Rounded.Mic else Icons.Outlined.Add, null) },
                onClick = { if (userId == null) onRequireLogin() else if (tab == JobsTab.Local) showVoice = true else onPostWork() },
                shape = MkShape.Lg, containerColor = Mk.Brand, contentColor = Color.White,
                modifier = Modifier.testTag("jobs_post"),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Mk.Canvas,
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp)) {
            if (tab != JobsTab.Government) item("search") {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(if (tab == JobsTab.Local) "Search work: mason, driver, farm…" else "Search jobs or company", style = MkType.Body, color = Mk.Ink3) },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, tint = Mk.Ink) },
                    shape = MkShape.Pill,
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { reload++ }),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Mk.Surface, unfocusedContainerColor = Mk.Surface, unfocusedBorderColor = Mk.LineStrong),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = MkGutter),
                )
            }
            item("tabs") { JobsTabs(tab, Modifier.padding(horizontal = 12.dp).padding(top = 12.dp)) { t -> if (t != tab) { haptics.tick(); tab = t; subCat = null } } }

            when (tab) {
                JobsTab.Government -> {
                    item("warn") { GovtWarning(Modifier.padding(horizontal = MkGutter).padding(top = 12.dp)) }
                    item("scopes") {
                        LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                            items(GOVT_SCOPES, key = { it.second }) { (k, label) -> MkPill(label, govtScope == k, { govtScope = k }) }
                        }
                    }
                    error?.let { e -> item("err") { MkNotice(e, Tone.Info, Modifier.padding(MkGutter)) } }
                    if (loading) items(3, key = { "gs$it" }) { ListingSkeleton(Modifier.padding(horizontal = MkGutter, vertical = 6.dp)) }
                    else if (govt.isEmpty() && error == null) item("gempty") {
                        MkEmptyState(Icons.Outlined.AccountBalance, "No government jobs right now", "The Sndmart team adds new ones from official notifications. Check again soon.", Modifier.padding(MkGutter))
                    }
                    else items(govt, key = { it.id }) { g -> GovtJobCard(g, Modifier.padding(horizontal = MkGutter, vertical = 6.dp)) { openGovt = g } }
                }
                else -> {
                    val subs = if (tab == JobsTab.Local) localCats else privateCats
                    if (subs.isNotEmpty()) item("subs") {
                        LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                            item("all") { MkPill("All", subCat == null, { subCat = null }) }
                            items(subs, key = { it.id }) { c -> MkPill(shortJobName(c.name), subCat == c.id, { subCat = if (subCat == c.id) null else c.id }) }
                        }
                    }
                    item("head") {
                        Row(Modifier.padding(horizontal = MkGutter).padding(top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (loading) "Looking near you…" else "${shown.size} ${if (tab == JobsTab.Local) "works" else "jobs"} ${if (fix != null) "near you" else "in your city"}",
                                style = MkType.Title, color = Mk.Ink, modifier = Modifier.weight(1f),
                            )
                            if (fix != null) Text("Nearest first", style = MkType.Caption, color = Mk.Ink3)
                        }
                    }
                    error?.let { e -> item("err") { MkNotice(e, Tone.Danger, Modifier.padding(MkGutter), action = "Try again", onAction = { reload++ }) } }
                    when {
                        loading -> items(3, key = { "s$it" }) { ListingSkeleton(Modifier.padding(horizontal = MkGutter, vertical = 6.dp)) }
                        shown.isEmpty() && error == null -> item("empty") {
                            if (tab == JobsTab.Local) MkEmptyState(
                                Icons.Outlined.Construction, "No daily work posted yet",
                                "Need workers for building, farm or loading? Post it by speaking. Workers call you straight away.",
                                Modifier.padding(MkGutter), action = "Post work", onAction = { if (userId == null) onRequireLogin() else showVoice = true },
                            ) else MkEmptyState(
                                Icons.Outlined.WorkOutline, "No jobs here yet", "Shops and offices in your city post jobs here. Turn on an alert in Market to hear first.",
                                Modifier.padding(MkGutter),
                            )
                        }
                        tab == JobsTab.Local -> items(shown, key = { it.id }) { l ->
                            LocalWorkCard(l, calling == l.id, Modifier.padding(horizontal = MkGutter, vertical = 6.dp), onOpen = { onOpenListing(l.id) },
                                onCall = { contact(l, false) }, onWhatsApp = { contact(l, true) })
                        }
                        else -> items(shown, key = { it.id }) { l -> PrivateJobCard(l, Modifier.padding(horizontal = MkGutter, vertical = 6.dp)) { onOpenListing(l.id) } }
                    }
                }
            }
        }
    }

    openGovt?.let { g -> GovtJobSheet(g, onDismiss = { openGovt = null }, onReport = { openGovt = null; onReport() }) }
    if (showVoice) VoicePostSheet(
        localCats = localCats,
        onDismiss = { showVoice = false },
        onTypeInstead = { showVoice = false; onPostWork() },
        onUse = { d -> showVoice = false; VoiceJobDraft.put(d); onPostWork() },
    )
}

private fun govtError(m: String?): String =
    if (m != null && (m.contains("find the function") || m.contains("PGRST202") || m.contains("HTTP 404"))) "Government jobs come with the next Sndmart update."
    else m ?: "Could not load"

/** "Construction & Mason Helper" -> "Construction", "Billing, Tally & Accountant" -> "Billing". Short chips scroll better. */
internal fun shortJobName(n: String): String = n.split(" & ", ", ", " (").first().trim()

@Composable
private fun JobsTabs(selected: JobsTab, modifier: Modifier = Modifier, onSelect: (JobsTab) -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple(JobsTab.Local, "🧱", "Local work" to "Daily kaam"),
            Triple(JobsTab.Private, "🏢", "Private jobs" to "Monthly salary"),
            Triple(JobsTab.Government, "🏛️", "Government" to "Official only"),
        ).forEach { (t, emoji, words) ->
            val on = t == selected
            Surface(
                onClick = { onSelect(t) }, shape = MkShape.Lg, color = if (on) Mk.Brand else Mk.Surface,
                border = if (on) null else MkHairline, modifier = Modifier.weight(1f).testTag("jobs_tab_${t.name.lowercase()}"),
            ) {
                Column(Modifier.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(emoji, fontSize = 20.sp)
                    Text(words.first, style = MkType.Label, color = if (on) Color.White else Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(words.second, style = MkType.Micro, color = if (on) Color.White.copy(alpha = 0.8f) else Mk.Ink3, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun LocalWorkCard(l: MarketListing, busy: Boolean, modifier: Modifier, onOpen: () -> Unit, onCall: () -> Unit, onWhatsApp: () -> Unit) {
    MkCard(modifier, padding = 14.dp, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(MkShape.Md).background(Mk.WarnSoft), contentAlignment = Alignment.Center) { Text(workEmoji(l.categoryName), fontSize = 24.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(l.title, style = MkType.Title, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(rupees(l.price, l.period), style = MkType.Label.copy(fontSize = 15.sp), color = Mk.Success)
            }
        }
        val place = listOfNotNull(l.locality?.takeIf { it.isNotBlank() }, l.distanceKm?.let { distanceText(it) }).joinToString(" · ")
        if (place.isNotBlank()) Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Place, null, tint = Mk.Ink3, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp))
            Text(place, style = MkType.BodySm, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        l.sellerName?.let { Text("Posted by $it", style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.padding(top = 4.dp)) }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onCall, enabled = !busy, shape = MkShape.Md, modifier = Modifier.weight(1f).height(44.dp)) {
                Icon(Icons.Rounded.Call, null, Modifier.size(18.dp), tint = Mk.Brand); Spacer(Modifier.width(6.dp)); Text("Call", style = MkType.Label, color = Mk.Brand)
            }
            Button(
                onClick = onWhatsApp, enabled = !busy, shape = MkShape.Md, modifier = Modifier.weight(1f).height(44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A8A3F), contentColor = Color.White),
            ) { Icon(Icons.AutoMirrored.Rounded.Chat, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("WhatsApp", style = MkType.Label) }
        }
    }
}

private fun workEmoji(cat: String): String {
    val c = cat.lowercase(Locale.ROOT)
    return when {
        "farm" in c -> "🌾"
        "load" in c -> "📦"
        "house" in c || "clean" in c || "cook" in c -> "🧹"
        "construction" in c || "mason" in c -> "🧱"
        "driver" in c -> "🚚"
        else -> "🛠️"
    }
}

@Composable
private fun PrivateJobCard(l: MarketListing, modifier: Modifier, onOpen: () -> Unit) {
    MkCard(modifier, padding = 14.dp, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MkAvatar(l.sellerName ?: l.title, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(l.title, style = MkType.Title, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(l.sellerName ?: l.categoryName, style = MkType.BodySm, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (l.sellerVerified) { Spacer(Modifier.width(4.dp)); Icon(Icons.Outlined.Verified, "Verified", tint = Mk.Success, modifier = Modifier.size(15.dp)) }
                }
            }
        }
        Text(rupees(l.price, l.period), style = MkType.Label.copy(fontSize = 15.sp), color = Mk.Success, modifier = Modifier.padding(top = 10.dp))
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(listingMeta(l), style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            MkPrimaryButton("Apply", onOpen, Modifier.width(110.dp))
        }
    }
}

private fun listingMeta(l: MarketListing): String =
    listOfNotNull(l.categoryName.takeIf { it.isNotBlank() }?.let(::shortJobName), l.locality?.takeIf { it.isNotBlank() }, l.distanceKm?.let { distanceText(it) }).joinToString(" · ")

@Composable
private fun GovtWarning(modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().clip(MkShape.Lg).background(Mk.DangerSoft).padding(12.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Outlined.Shield, null, tint = Mk.Danger, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Only the Sndmart team posts here", style = MkType.Label, color = Color(0xFF7A1023))
            Text(
                "Every job has its official notification link. Sndmart never asks money for a job. If anyone asks, tap Report.",
                style = MkType.BodySm, color = Color(0xFF7A1023),
            )
        }
    }
}

private val DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private fun day(s: String?): String? = s?.let { runCatching { LocalDate.parse(it.take(10)).format(DAY) }.getOrNull() }
private fun daysLeft(s: String): Long? = runCatching { ChronoUnit.DAYS.between(LocalDate.now(ZoneId.of("Asia/Kolkata")), LocalDate.parse(s.take(10))) }.getOrNull()

@Composable
private fun GovtJobCard(g: GovtJob, modifier: Modifier, onOpen: () -> Unit) {
    MkCard(modifier, padding = 14.dp, onClick = onOpen) {
        MkTag("Checked by Sndmart", Tone.Success, icon = Icons.Outlined.Verified)
        Text(g.title, style = MkType.Title.copy(fontSize = 17.sp), color = Mk.Ink, modifier = Modifier.padding(top = 8.dp))
        Text(g.department, style = MkType.BodySm, color = Mk.Ink2)
        Row(Modifier.padding(top = 10.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Posts", style = MkType.Caption, color = Mk.Ink3)
                Text(g.posts?.let { "%,d".format(Locale("en", "IN"), it) } ?: "See notification", style = MkType.Label, color = Mk.Ink)
            }
            Column(Modifier.weight(1f)) {
                Text("Last date", style = MkType.Caption, color = Mk.Ink3)
                val left = daysLeft(g.lastDate)
                Text(day(g.lastDate) ?: g.lastDate, style = MkType.Label, color = if (left != null && left <= 7) Mk.Heart else Mk.Ink)
            }
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, tint = Mk.Brand, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
            Text("Official notification · ${g.officialHost}", style = MkType.Caption, color = Mk.Brand, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Same rule as the server: https and a government site. The app opens nothing else from a government job. */
internal fun isOfficialLink(url: String): Boolean {
    val host = Regex("""^https://([A-Za-z0-9.-]+)(?::\d+)?(?:[/?#]|$)""").find(url.trim())?.groupValues?.get(1)?.lowercase(Locale.ROOT) ?: return false
    return host.endsWith(".gov.in") || host == "gov.in" || host.endsWith(".nic.in") || host == "nic.in" ||
        listOf("ibps.in", "sbi.co.in", "rbi.org.in").any { host == it || host.endsWith(".$it") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GovtJobSheet(g: GovtJob, onDismiss: () -> Unit, onReport: () -> Unit) {
    val context = LocalContext.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Mk.Canvas) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = MkGutter).padding(bottom = 32.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MkTag("Checked by Sndmart" + (day(g.checkedAt)?.let { " · ${it.substringBeforeLast(' ')}" } ?: ""), Tone.Success)
            }
            Text(g.title, style = MkType.H1, color = Mk.Ink, modifier = Modifier.padding(top = 10.dp))
            Text(listOfNotNull(g.department, g.posts?.let { "%,d posts".format(Locale("en", "IN"), it) }).joinToString(" · "), style = MkType.BodySm, color = Mk.Ink2)
            Column(Modifier.padding(top = 14.dp).fillMaxWidth().clip(MkShape.Lg).background(Mk.Surface).border(MkHairline, MkShape.Lg).padding(horizontal = 14.dp)) {
                listOfNotNull(
                    day(g.applyFrom)?.let { "Apply from" to it }, "Last date" to (day(g.lastDate) ?: g.lastDate),
                    g.examText?.let { "Exam" to it }, g.ageText?.let { "Age" to it }, g.educationText?.let { "Education" to it },
                    "Fee" to (g.feeText ?: "As per official notification"),
                ).forEachIndexed { i, (k, v) ->
                    if (i > 0) MkDivider()
                    Row(Modifier.padding(vertical = 10.dp)) {
                        Text(k, style = MkType.BodySm, color = Mk.Ink3, modifier = Modifier.width(110.dp))
                        Text(v, style = MkType.Label, color = Mk.Ink)
                    }
                }
            }
            val ok = isOfficialLink(g.officialUrl)
            MkPrimaryButton(
                "Open official notification", {
                    if (ok) try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(g.officialUrl))) } catch (_: ActivityNotFoundException) {
                        Toast.makeText(context, "No browser on this phone.", Toast.LENGTH_SHORT).show()
                    }
                },
                Modifier.fillMaxWidth().padding(top = 16.dp), enabled = ok, icon = Icons.AutoMirrored.Outlined.OpenInNew,
            )
            Text("Opens ${g.officialHost} · apply only on the official site", style = MkType.Caption, color = Mk.Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MkSecondaryButton("Remind last date", { remindLastDate(context, g) }, Modifier.weight(1f), icon = Icons.Outlined.NotificationsActive)
                MkSecondaryButton("Share", { shareGovtJob(context, g) }, Modifier.weight(1f), icon = Icons.Outlined.Share)
            }
            GovtWarning(Modifier.padding(top = 14.dp))
            Row(Modifier.padding(top = 12.dp).clickable(onClick = onReport).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Flag, null, tint = Mk.Ink3, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                Text("Someone asked you for money? Report", style = MkType.BodySm, color = Mk.Ink2)
            }
        }
    }
}

/** Puts the last date in the phone's calendar (the person saves it there; nothing is sent anywhere). */
private fun remindLastDate(context: Context, g: GovtJob) {
    val d = runCatching { LocalDate.parse(g.lastDate.take(10)) }.getOrNull() ?: return
    val start = d.atStartOfDay(ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli()
    val intent = Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, "Last date: ${g.title}")
        .putExtra(CalendarContract.Events.DESCRIPTION, "${g.department}\nOfficial notification: ${g.officialUrl}")
        .putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, start + 24 * 3600_000L)
    try { context.startActivity(intent) } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No calendar app on this phone.", Toast.LENGTH_SHORT).show()
    }
}

private fun shareGovtJob(context: Context, g: GovtJob) {
    val text = buildString {
        append(g.title).append(" – ").append(g.department)
        day(g.lastDate)?.let { append("\nLast date: ").append(it) }
        append("\nOfficial notification: ").append(g.officialUrl)
        append("\nApply only on the official site. Never pay anyone for a government job.")
    }
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share job"))
}

// ------------------------------------------------------------------------------------------------ post work by voice

private val LANGS = listOf("kn-IN" to "ಕನ್ನಡ", "hi-IN" to "हिंदी", "en-IN" to "English")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun VoicePostSheet(localCats: List<MarketCategory>, onDismiss: () -> Unit, onTypeInstead: () -> Unit, onUse: (VoiceJobDraft) -> Unit, startHeard: String? = null) {
    var lang by remember { mutableStateOf("kn-IN") }
    var heard by remember { mutableStateOf(startHeard) }
    var failed by remember { mutableStateOf<String?>(null) }
    val draft = remember(heard, localCats) { heard?.let { parseVoiceJob(it, localCats) } }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (r.resultCode == Activity.RESULT_OK && !text.isNullOrBlank()) { heard = text; failed = null } else failed = "Did not hear it. Tap the mic and speak again."
    }
    val context = LocalContext.current
    fun start() {
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say: what work, how many people, pay per day, when, and where")
        try { listen.launch(i) } catch (_: ActivityNotFoundException) { failed = "This phone cannot listen. Tap Type instead." }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Mk.Surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 28.dp)) {
            Text("Post local work", style = MkType.H2, color = Mk.Ink)
            Text("Speak in Kannada, Hindi or English. We fill the form.", style = MkType.BodySm, color = Mk.Ink3)
            FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LANGS.forEach { (code, label) -> MkPill(label, lang == code, { lang = code }) }
            }
            Row(
                Modifier.padding(top = 14.dp).fillMaxWidth().clip(MkShape.Lg).background(Mk.Sunken).clickable { start() }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(Mk.Heart), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Mic, "Speak", tint = Color.White, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (heard == null) "Tap and speak" else "We heard", style = MkType.Label, color = Mk.Heart)
                    Text(heard?.let { "“$it”" } ?: "Example: “Naale ibbaru kooli beku, dina 700 rupayi, Ward 12”", style = MkType.BodySm.copy(fontStyle = FontStyle.Italic), color = Mk.Ink2)
                }
            }
            failed?.let { MkNotice(it, Tone.Warn, Modifier.padding(top = 10.dp)) }
            draft?.let { d ->
                Text("We filled this for you", style = MkType.Label, color = Mk.Ink, modifier = Modifier.padding(top = 16.dp))
                val work = localCats.firstOrNull { it.id == d.categoryId }?.name?.let(::shortJobName) ?: "Daily work"
                listOfNotNull(
                    "Work" to work, d.values["people_needed"]?.let { "People" to it }, d.price?.let { "Pay" to "₹$it per day" },
                    d.values["start_when"]?.let { "When" to it },
                ).forEach { (k, v) ->
                    Row(Modifier.padding(vertical = 8.dp)) {
                        Text(k, style = MkType.BodySm, color = Mk.Ink3, modifier = Modifier.width(80.dp))
                        Text(v, style = MkType.Label, color = Mk.Ink)
                    }
                    MkDivider()
                }
                Text("You can change anything on the next screen. Workers see your number only when they tap Call or WhatsApp.", style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.padding(top = 10.dp))
                MkPrimaryButton("Check & post", { onUse(d) }, Modifier.fillMaxWidth().padding(top = 12.dp))
            }
            MkTextButton("Type instead", onTypeInstead, Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp))
        }
    }
}

private val WORK_WORDS = listOf(
    "farm" to listOf("farm", "hola", "ಹೊಲ", "ಭತ್ತ", "ಕೊಯ್ಲು", "kheti", "खेत", "paddy", "bhatta", "cutting", "spray"),
    "load" to listOf("load", "ಲೋಡ್", "लोड", "lorry", "ಲಾರಿ", "unload", "hamali", "ಹಮಾಲಿ", "हमाली"),
    "house" to listOf("mane kelasa", "ಮನೆ ಕೆಲಸ", "clean", "ಅಡುಗೆ", "cook", "घर का काम", "safai", "सफाई"),
    "construction" to listOf("gaare", "ಗಾರೆ", "mason", "mestri", "ಮೇಸ್ತ್ರಿ", "construction", "building", "cement", "ಸಿಮೆಂಟ್", "मिस्त्री", "कंस्ट्रक्शन"),
)

/** Reads "how many people, how much a day, when, what work" from what was said. Anything not found stays empty. */
internal fun parseVoiceJob(said: String, localCats: List<MarketCategory>): VoiceJobDraft {
    val t = said.lowercase(Locale.ROOT)
    val nums = Regex("""\d{1,5}""").findAll(t).map { it.value.toInt() }.toList()
    val pay = nums.filter { it in 100..5000 }.maxOrNull()
    // "6 people" / "6 jana" first, then number words ("ibbaru" = 2), then a small number that is not a ward or house number
    val counted = Regex("""(\d{1,2})\s*(people|persons|workers|jana|ಜನ|log|लोग|kooli|ಕೂಲಿ)""").find(t)?.groupValues?.get(1)?.toInt()
    val word = when {
        listOf("ibbaru", "ಇಬ್ಬರು", "do log", "दो लोग", "two").any { it in t } -> 2
        listOf("mooru", "ಮೂವರು", "teen", "तीन", "three").any { it in t } -> 3
        listOf("naalku", "ನಾಲ್ವರು", "char", "चार", "four").any { it in t } -> 4
        listOf("aidu", "ಐದು", "paanch", "पांच", "five").any { it in t } -> 5
        else -> null
    }
    val loose = Regex("""(ward|no\.?|#|ವಾರ್ಡ್|वार्ड)?\s*(\d{1,2})(?!\d)""").findAll(t)
        .firstOrNull { m -> m.groupValues[1].isEmpty() && m.groupValues[2].toInt() in 1..60 && m.groupValues[2].toInt() != pay }
        ?.groupValues?.get(2)?.toInt()
    val people = counted ?: word ?: loose
    val whenWord = when {
        listOf("naale", "ನಾಳೆ", "kal", "कल", "tomorrow").any { it in t } -> "Tomorrow"
        listOf("ivattu", "ಇವತ್ತು", "ಇಂದು", "aaj", "आज", "today").any { it in t } -> "Today"
        listOf("ee vaara", "ಈ ವಾರ", "is hafte", "इस हफ्ते", "this week").any { it in t } -> "This week"
        listOf("mundina vaara", "ಮುಂದಿನ ವಾರ", "agle hafte", "अगले हफ्ते", "next week").any { it in t } -> "Next week"
        else -> null
    }
    val kind = WORK_WORDS.firstOrNull { (_, words) -> words.any { it in t } }?.first
    val cat = localCats.firstOrNull { kind != null && kind in it.name.lowercase(Locale.ROOT) }
        ?: localCats.firstOrNull { "other" in it.name.lowercase(Locale.ROOT) } ?: localCats.firstOrNull()
    val work = cat?.name?.let(::shortJobName)?.takeIf { kind != null } ?: "Daily work"
    val title = (work + if (people != null) ", $people ${if (people == 1) "person" else "people"}" else "").take(120)
    return VoiceJobDraft(
        categoryId = cat?.id, title = title, description = said.trim().take(2000), price = pay?.toString(), period = "day",
        values = buildMap {
            people?.let { put("people_needed", it.toString()) }
            whenWord?.let { put("start_when", it) }
        },
    )
}
