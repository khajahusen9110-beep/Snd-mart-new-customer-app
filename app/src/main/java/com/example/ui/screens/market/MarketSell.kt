package com.example.ui.screens.market

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.location.HighAccuracyLocationManager
import com.example.data.repository.*
import com.example.data.session.UserSessionManager
import com.example.ui.screens.shrinkPhoto
import com.example.util.MARKET_VIDEO_MAX_BYTES
import com.example.util.compressMarketPhoto
import com.example.util.perceptualHash
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

// ------------------------------------------------------------------------------------------------ helpers

/** Current GPS fix, or null if location is off / not allowed. */
internal suspend fun currentFix(context: Context): Fix? {
    if (!HighAccuracyLocationManager.hasAnyLocationPermission(context)) return null
    val loc = HighAccuracyLocationManager.getAccurateGpsLocation(context) { } ?: return null
    val mock = if (Build.VERSION.SDK_INT >= 31) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
    return Fix(loc.latitude, loc.longitude, mock).also { LastFix.value = it }
}

/** Short selfie / item video: low quality and at most 5 MB, so it is small from the start and uploads fast on mobile data. */
private class CaptureShortVideo(private val front: Boolean, private val seconds: Int = 15) : ActivityResultContract<Uri, Boolean>() {
    override fun createIntent(context: Context, input: Uri) = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
        putExtra(MediaStore.EXTRA_OUTPUT, input)
        putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 0)
        putExtra(MediaStore.EXTRA_DURATION_LIMIT, seconds)
        putExtra(MediaStore.EXTRA_SIZE_LIMIT, MARKET_VIDEO_MAX_BYTES)
        if (front) { putExtra("android.intent.extras.CAMERA_FACING", 1); putExtra("android.intent.extras.LENS_FACING_FRONT", 1); putExtra("android.intent.extra.USE_FRONT_CAMERA", true) }
        addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    override fun parseResult(resultCode: Int, intent: Intent?) = resultCode == Activity.RESULT_OK
}

private fun newCacheFile(context: Context, ext: String): Pair<File, Uri> {
    val dir = File(context.cacheDir, "market").apply { mkdirs() }
    val f = File(dir, "${UUID.randomUUID()}.$ext")
    return f to FileProvider.getUriForFile(context, "${context.packageName}.marketfiles", f)
}

internal fun deviceHash(context: Context): String {
    val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
    return MarketRepository.sha256("sndmart-mp:$id".toByteArray())
}

/** An ID photo must stay readable, so it is only shrunk a little. */
private suspend fun savePhoto(context: Context, uri: Uri): ByteArray? = shrinkPhoto(context, uri)

/** Item photos and the item selfie: shrunk hard, to about 50 KB each. */
private suspend fun smallPhoto(context: Context, uri: Uri): ByteArray? = compressMarketPhoto(context, uri)

/** The camera app was asked for 5 MB at most. Some phones ignore it, so the file is checked here. */
private fun videoOk(f: File?): Boolean = f != null && f.length() in 1..(MARKET_VIDEO_MAX_BYTES + 400_000)

/** "a", "a and b", "a, b and c" */
private fun joinAnd(items: List<String>): String =
    if (items.size <= 1) items.joinToString() else items.dropLast(1).joinToString(", ") + " and " + items.last()

/** A photo we already have as bytes (before upload). */
@Composable
private fun BytesImage(bytes: ByteArray, label: String?, modifier: Modifier = Modifier) {
    val bmp = remember(bytes) { runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap() }.getOrNull() }
    if (bmp != null) Image(bmp, label, contentScale = ContentScale.Crop, modifier = modifier)
    else Box(modifier.background(Mk.Sunken), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.Image, label, tint = Mk.LineStrong) }
}

/** A big tap target for a camera / video / file step, showing whether it is done. */
@Composable
private fun MediaTile(icon: ImageVector, title: String, sub: String, done: Boolean, doneText: String, action: String, onClick: () -> Unit, thumb: ByteArray? = null) {
    MkCard(onClick = onClick, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(56.dp).clip(MkShape.Md).background(if (done) Mk.BrandSoft else Mk.Sunken), contentAlignment = Alignment.Center) {
                if (thumb != null) BytesImage(thumb, null, Modifier.matchParentSize())
                else Icon(if (done) Icons.Rounded.Check else icon, null, tint = if (done) Mk.BrandDeep else Mk.Ink2, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MkType.Label, color = Mk.Ink)
                Text(if (done) doneText else sub, style = MkType.Caption, color = if (done) Mk.Brand else Mk.Ink2)
            }
            Spacer(Modifier.width(8.dp))
            Text(action, style = MkType.Label, color = Mk.Brand)
        }
    }
}

/** One plain line under a post in My listings: why it is hidden, why it was not approved, or what to do next. */
private fun statusNoteFor(l: MarketListing): String? {
    val reason = l.reviewReason?.trim()?.trimEnd('.')?.takeIf { it.isNotEmpty() }
    return when (l.status) {
        "live" -> if (l.needsConfirmation) "Is it still available? Tap 'Still available', or it will be hidden soon." else null
        "pending_review" -> if (reason == "edited_by_seller") "Hidden for a short time while Myzaar checks your change." else "Myzaar is checking this post. It shows to buyers after that."
        "hidden" -> when (reason) {
            "no_confirmation" -> "Hidden because you did not confirm it. Tap 'Still available' to show it again."
            "auto_hidden_reports" -> "Hidden while Myzaar checks reports from buyers. We will tell you."
            "seller_blocked" -> "Hidden because your seller account is blocked."
            null -> "Hidden by Myzaar. Contact support if you have a question."
            else -> "Hidden by Myzaar: $reason. Contact support if you have a question."
        }
        "rejected" -> (if (reason != null) "Not approved: $reason. " else "Not approved. ") + "Fix it and post again."
        "expired" -> "This post expired. Post it again to reach buyers."
        else -> null
    }
}

private fun statusTagFor(s: String): Pair<String, Tone> = when (s) {
    "draft" -> "Not posted yet" to Tone.Neutral
    "pending_review" -> "Being checked by Myzaar" to Tone.Warn
    "live" -> "Live" to Tone.Success
    "sold" -> "Sold" to Tone.Neutral
    "expired" -> "Expired" to Tone.Neutral
    "hidden" -> "Hidden" to Tone.Danger
    "rejected" -> "Rejected" to Tone.Danger
    else -> s to Tone.Neutral
}

// ------------------------------------------------------------------------------------------------ sell home

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketSellScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onPost: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRequireLogin: () -> Unit,
    onTab: ((MarketTab) -> Unit)? = null,
    /** property / item when opened from that section's own Sell button. */
    section: String? = null,
    /** Opened from a section's Sell button: a seller who can post goes straight to the post form. */
    autoPost: Boolean = false,
    /** Page title; null = from the section. */
    title: String? = null,
) = MarketTheme {
    val userId by sessionManager.userId.collectAsState()
    val city by sessionManager.selectedCity.collectAsState()
    val phone by sessionManager.userPhone.collectAsState()
    var autoPostDone by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<MarketSettings?>(null) }
    var seller by remember { mutableStateOf<MarketSeller?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var mine by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(userId, reload) {
        val u = userId ?: run { onRequireLogin(); return@LaunchedEffect }
        city?.id?.let { cid -> if (settings == null) settings = MarketRepository.settings(cid).getOrNull() }
        MarketRepository.mySeller(u).onSuccess { seller = it; error = null }.onFailure { error = it.message }
        if (seller != null) {
            MarketRepository.myListings(u).onSuccess { mine = it }
        }
        loaded = true
        // from a section's Sell button: a seller who can post skips this page once
        val st = seller?.status
        if (autoPost && !autoPostDone && st != null && st !in setOf("pending", "rejected", "blocked")) { autoPostDone = true; onPost() }
    }

    Scaffold(
        topBar = { MkTopBar(title ?: postButtonText(section).let { if (section == null) "Sell on Myzaar" else it }, onBack) },
        bottomBar = { if (onTab != null) MarketBottomBar(MarketTab.Sell, onTab) },
        containerColor = Mk.Canvas,
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val s = seller
            when {
                !loaded -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Mk.Brand)
                s == null || s.status == "rejected" -> BecomeSeller(
                    userId.orEmpty(), city?.id.orEmpty(), phone, s?.rejectionReason, settings?.sellerVideoRequired ?: true, settings?.reviewHours,
                    // City Admin > Marketplace > "Selfie video" switch; off = the step is not shown at all
                    showVideo = settings?.showSellerVideo == true, section = section,
                ) { reload++ }
                s.status == "pending" -> SellerPending(settings?.reviewHours) { reload++ }
                s.status == "blocked" -> MkEmptyState(Icons.Outlined.Block, "Your seller account is blocked", "Please contact Myzaar support if you think this is a mistake.", Modifier.align(Alignment.Center))
                else -> LazyColumn(contentPadding = PaddingValues(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item("post") {
                        MkPrimaryButton(if (section == null) "Post a new listing" else postButtonText(section), onPost, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
                        error?.let { Spacer(Modifier.height(8.dp)); MkNotice(it, Tone.Danger) }
                    }
                    item("head") { MkSectionHeader("My listings", Modifier.padding(top = 8.dp), sub = if (mine.isNotEmpty()) "${mine.size} ${if (mine.size == 1) "post" else "posts"}" else null) }
                    if (mine.isEmpty()) item("empty") { MkEmptyState(Icons.Outlined.Inventory2, "Nothing posted yet", "Your posts show here. You can mark them sold or say they are still available.") }
                    items(mine, key = { it.id }) { l ->
                        val (tag, tone) = statusTagFor(l.status)
                        MkCard(padding = 12.dp, onClick = { onOpenListing(l.id) }) {
                            Row {
                                ListingImage(l.coverUrl, null, categoryIcon(l.categoryName), Modifier.size(72.dp).clip(MkShape.Md))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(l.title, style = MkType.Label, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    PriceText(l.price, l.period, style = MkType.Title)
                                    MkTag(tag, tone)
                                }
                            }
                            statusNoteFor(l)?.let { Text(it, style = MkType.Caption, color = Mk.Ink2, modifier = Modifier.padding(top = 8.dp)) }
                            val ends = endsSoonText(l.expiresAt, l.status)
                            ends?.let { Text(it, style = MkType.Caption, color = Mk.Warn, modifier = Modifier.padding(top = 6.dp)) }
                            val launchReady = settings?.launchReady == true
                            // the server only takes "still available" for a live post, or one hidden because nobody confirmed it
                            val canConfirm = (l.status == "live" && l.needsConfirmation) || (l.status == "hidden" && l.reviewReason == "no_confirmation")
                            val canSell = l.status in setOf("live", "pending_review", "hidden")
                            val canRenew = launchReady && (l.status == "expired" || (l.status == "live" && ends != null))
                            if (canRenew) MkSecondaryButton("Renew for free", {
                                scope.launch { MarketRepository.renew(l.id).onSuccess { reload++ }.onFailure { error = it.message } }
                            }, Modifier.fillMaxWidth().padding(top = 8.dp), compact = true, icon = Icons.Outlined.Autorenew)
                            if (canConfirm || canSell) Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (canConfirm) MkSecondaryButton("Still available", {
                                    scope.launch { MarketRepository.confirmAvailable(l.id).onSuccess { reload++ }.onFailure { error = it.message } }
                                }, Modifier.weight(1f), compact = true, icon = Icons.Outlined.EventAvailable)
                                if (canSell) MkSecondaryButton("Mark sold", {
                                    scope.launch { MarketRepository.markSold(l.id).onSuccess { reload++ }.onFailure { error = it.message } }
                                }, Modifier.weight(1f), compact = true, icon = Icons.Outlined.TaskAlt)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerPending(reviewHours: Int? = null, onCheck: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(24.dp))
        Box(Modifier.size(72.dp).clip(CircleShape).background(Mk.InfoSoft), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.HourglassTop, null, tint = Mk.Info, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("We are checking you", style = MkType.H1, color = Mk.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Your details were sent. The Myzaar team checks them, " + (reviewHours?.let { "usually within ${reviewTimeText(it)}. " } ?: "usually the same day. ") + "We will send you a notification when you can post.",
            style = MkType.Body, color = Mk.Ink2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        MkCard {
            listOf(
                Triple("Details sent", true, false),
                Triple("Myzaar team checks it", false, true),
                Triple("You can start posting", false, false),
            ).forEachIndexed { i, (t, done, now) ->
                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape).background(if (done) Mk.Brand else if (now) Mk.InfoSoft else Mk.Sunken),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        else Text("${i + 1}", style = MkType.Micro, color = if (now) Mk.Info else Mk.Ink3)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(t, style = MkType.Label, color = if (done || now) Mk.Ink else Mk.Ink3)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        MkSecondaryButton("Check again", onCheck, icon = Icons.Outlined.Refresh)
    }
}

// ------------------------------------------------------------------------------------------------ become a seller

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BecomeSeller(userId: String, cityId: String, knownPhone: String?, rejection: String?, videoRequiredIn: Boolean = true, reviewHours: Int? = null, showVideo: Boolean = false, section: String? = null, onDone: () -> Unit) {
    // a hidden video is never required
    val videoRequired = showVideo && videoRequiredIn
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("individual") }
    var phone by remember { mutableStateOf(knownPhone.orEmpty().filter(Char::isDigit).takeLast(10)) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var idBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val videoLauncher = rememberLauncherForActivityResult(CaptureShortVideo(front = true)) { ok ->
        if (ok && videoOk(pendingFile)) { videoFile = pendingFile; error = null }
        else error = if (ok && (pendingFile?.length() ?: 0L) > 0) "This video is too big. Record a shorter one (at most 5 MB)." else "Video was not saved. Try again."
    }
    val idPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch { idBytes = savePhoto(context, uri); if (idBytes == null) error = "Could not read this photo" }
    }
    val missing = buildList {
        if (name.trim().length < 2) add("your name")
        if (phone.length != 10) add("a 10-digit phone number")
        if (videoRequired && videoFile == null) add("the selfie video")
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MkGutter), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Mk.BrandSoft), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.VerifiedUser, null, tint = Mk.BrandDeep, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text("Become a trusted seller", style = MkType.H1, color = Mk.Ink)
            Text(
                when {
                    videoRequired -> "Buyers trust sellers they can see. Record one short selfie video, say your name and what you will sell. You do this only once."
                    showVideo -> "Tell us your name and phone. That is all you need to start. A short selfie video is optional, and it gets you the Verified tag faster."
                    else -> "Tell us your name and phone. That is all you need to start. You do this only once."
                },
                style = MkType.Body, color = Mk.Ink2,
            )
            reviewHours?.let { Text("Myzaar usually checks new sellers within ${reviewTimeText(it)}.", style = MkType.Caption, color = Mk.Ink3) }
        }
        rejection?.let { MkNotice("Last time it was not approved: $it. You can try again.", Tone.Danger) }

        MkCard {
            Text("About you", style = MkType.Title, color = Mk.Ink)
            Spacer(Modifier.height(12.dp))
            MkField(name, { if (it.length <= 80) name = it }, "Your name", placeholder = "Name buyers will see")
            Spacer(Modifier.height(14.dp))
            MkField(phone, { phone = it.filter(Char::isDigit).take(10) }, "Phone number", phone = true, prefix = "+91 ", helper = phoneNote(section))
            Spacer(Modifier.height(14.dp))
            Text("I am a", style = MkType.Label, color = Mk.Ink)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("individual" to "Person", "owner" to "Owner", "broker" to "Broker").forEach { (k, v) ->
                    MkPill(v, type == k, { type = k })
                }
            }
        }

        if (showVideo) MediaTile(
            Icons.Outlined.Videocam, if (videoRequired) "Selfie video" else "Selfie video (optional)", "15 seconds. Say your name and what you will sell.",
            done = videoFile != null, doneText = "Recorded", action = if (videoFile != null) "Record again" else "Record",
            onClick = { val (f, uri) = newCacheFile(context, "mp4"); pendingFile = f; videoLauncher.launch(uri) },
        )
        MediaTile(
            Icons.Outlined.Badge, "ID photo (optional)", "Aadhaar, Voter ID... helps us check you faster",
            done = idBytes != null, doneText = "Added", action = if (idBytes != null) "Change" else "Add",
            onClick = { idPicker.launch("image/*") }, thumb = idBytes,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, null, tint = Mk.Ink3, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (showVideo) "Your video and ID are private. Only the Myzaar team sees them." else "Your phone and ID are private. Only the Myzaar team sees them.", style = MkType.Caption, color = Mk.Ink3)
        }
        error?.let { MkNotice(it, Tone.Danger) }
        if (missing.isNotEmpty()) Text("Add ${joinAnd(missing)} to continue.", style = MkType.Caption, color = Mk.Ink3)
        MkPrimaryButton(
            "Send for checking", enabled = missing.isEmpty() && cityId.isNotBlank(), loading = busy, modifier = Modifier.fillMaxWidth(),
            onClick = {
                busy = true; error = null
                scope.launch {
                    val vPath = videoFile?.let { f -> MarketRepository.uploadFile(userId, "mp-private", f, "video/mp4", "mp4").getOrElse { error = it.message; busy = false; return@launch } }
                    val iPath = idBytes?.let { b -> MarketRepository.upload(userId, "mp-private", b, "image/jpeg", "jpg").getOrElse { error = it.message; busy = false; return@launch } }
                    MarketRepository.submitSeller(cityId, name.trim(), type, vPath, iPath, phone).onSuccess { haptics.confirm(); onDone() }.onFailure { error = it.message }
                    busy = false
                }
            },
        )
        Spacer(Modifier.height(16.dp))
    }
}

// ------------------------------------------------------------------------------------------------ post a listing

private val STEP_NAMES = listOf("Type", "Price and details", "Photos and post")

/** Three short segments at the top. Tap an earlier one to go back. */
@Composable
private fun StepBar(step: Int, onGo: (Int) -> Unit) {
    val motion = rememberMotionOn()
    Row(Modifier.fillMaxWidth().background(Mk.Canvas).padding(horizontal = MkGutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        STEP_NAMES.indices.forEach { i ->
            val fill by animateFloatAsState(if (i <= step) 1f else 0f, mkTween(motion, 260), label = "seg")
            Box(
                Modifier.weight(1f).height(16.dp).clip(MkShape.Pill)
                    .clickable(enabled = i < step, role = Role.Button, onClickLabel = "Go back to ${STEP_NAMES[i]}") { onGo(i) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.fillMaxWidth().height(4.dp).clip(MkShape.Pill).background(Mk.Line)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill).background(Mk.Brand))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketPostScreen(
    sessionManager: UserSessionManager, onBack: () -> Unit, onPosted: () -> Unit,
    /** property / item: only that section's categories are offered (opened from its own page). null = all. */
    section: String? = null,
    /** Draws a map where the seller can tap to move the item's pin (the app passes its normal map; tests pass nothing). */
    pinSlot: @Composable (lat: Double, lng: Double, onPick: (Double, Double) -> Unit) -> Unit = { _, _, _ -> },
) = MarketTheme {
    val userId by sessionManager.userId.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    val motion = rememberMotionOn()

    var cats by remember { mutableStateOf<List<MarketCategory>>(emptyList()) }
    var parentId by remember { mutableStateOf<String?>(null) }
    var catId by remember { mutableStateOf<String?>(null) }
    var fields by remember { mutableStateOf<List<MarketRepository.MarketField>>(emptyList()) }
    val values = remember { mutableStateMapOf<String, String>() }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var period by remember { mutableStateOf("once") }
    var deposit by remember { mutableStateOf("") }
    var locality by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf<String?>(null) }
    val photos = remember { mutableStateListOf<ByteArray>() }
    var selfie by remember { mutableStateOf<ByteArray?>(null) }
    var videoFile by remember { mutableStateOf<File?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingSelfie by remember { mutableStateOf<Pair<File, Uri>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progressText by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    var step by remember { mutableStateOf(0) }
    var addingPhotos by remember { mutableStateOf(false) }
    // where the phone is, and where the item really is (the seller can move the pin, but only a few km from the phone)
    val city by sessionManager.selectedCity.collectAsState()
    var deviceFix by remember { mutableStateOf<Fix?>(null) }
    var pin by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var showPinMap by remember { mutableStateOf(false) }
    var radiusKm by remember { mutableStateOf(5.0) }
    // before the launch SQL the server needs both; after it the city decides (off by default)
    var needSelfie by remember { mutableStateOf(false) }
    var needVideo by remember { mutableStateOf(false) }
    // City Admin > Marketplace > "Video on posts" switch; off = no video step at all (Property and Second-hand)
    var showVideo by remember { mutableStateOf(false) }
    // questions that are not required wait behind one tap
    var showMore by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        MarketRepository.categories().onSuccess { cats = it }
    }
    LaunchedEffect(city?.id) {
        city?.id?.let { id -> MarketRepository.settings(id).onSuccess { radiusKm = it.postRadiusKm; needSelfie = it.requirePlaceSelfie; showVideo = it.showListingVideo; needVideo = it.showListingVideo && it.requireListingVideo } }
        deviceFix = currentFix(context)
    }
    val parents = cats.filter { it.parentId == null && (section == null || it.kind == section) }
    // a section with one main category (Property) opens straight on its types
    LaunchedEffect(parents.size) { if (parentId == null && section != null) parents.singleOrNull()?.let { parentId = it.id } }
    val children = cats.filter { it.parentId == parentId }
    val cat = cats.firstOrNull { it.id == catId }
    val isItem = cat?.kind == "item"
    val isRent = cat?.kind == "property"
    // Plots, land and other things that are sold (not rented): one price, no deposit, no "per month"
    // whole words only: "Houses & Flats (Sale)" and "Plots & Land" are sales
    val isSale = cat != null && Regex("""\b(sale|plots?|land)\b""", RegexOption.IGNORE_CASE).containsMatchIn(cat.name)
    LaunchedEffect(catId) {
        values.clear(); fields = emptyList(); showMore = false
        // rent is normally per month; things that are sold have one price
        period = if (!isSale && isRent) "month" else "once"
        catId?.let { id -> MarketRepository.fields(id).onSuccess { fields = it } }
    }
    val pinAt = pin ?: deviceFix?.let { it.lat to it.lng }
    val pinKm = if (pinAt != null && deviceFix != null) distanceKm(deviceFix!!.lat, deviceFix!!.lng, pinAt.first, pinAt.second) else null
    val pinTooFar = pinKm != null && pinKm > radiusKm
    val minPhotos = 2
    val priceWord = if (isSale) "price" else if (isRent) "rent" else "price"

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        addingPhotos = true
        scope.launch {
            // all the photos are shrunk at the same time
            uris.take(8 - photos.size).map { u -> async { smallPhoto(context, u) } }.awaitAll().filterNotNull().forEach { photos.add(it) }
            addingPhotos = false
        }
    }
    val selfieLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val p = pendingSelfie
        if (ok && p != null) scope.launch { selfie = smallPhoto(context, p.second); if (selfie == null) error = "Could not read the selfie" }
    }
    val videoLauncher = rememberLauncherForActivityResult(CaptureShortVideo(front = false, seconds = 20)) { ok ->
        if (ok && videoOk(pendingFile)) { videoFile = pendingFile; error = null }
        else if (ok) error = "This video is too big. Record a shorter one (at most 5 MB)."
    }

    // the title is optional: left empty, it is made from the type and the answers ("2 BHK · Houses & Flats (Rent) · Gandhi Nagar")
    val finalTitle = title.trim().takeIf { it.length >= 3 } ?: autoTitle(cat?.name, values, locality)
    val missingDetails = buildList {
        if (title.isNotBlank() && title.trim().length < 3) add("a longer title")
        if (price.toDoubleOrNull() == null) add("the $priceWord")
        fields.filter { it.required && values[it.key].isNullOrBlank() }.forEach { add(it.label) }
        fields.filter { yearProblem(it.key, values[it.key]) != null }.forEach { add("a correct ${it.label.lowercase()}") }
        if (pinTooFar) add("a pin closer to you")
    }
    val missingMedia = buildList {
        if (photos.size < minPhotos) add(if (minPhotos - photos.size == 1) "1 more photo" else "${minPhotos - photos.size} photos")
        if (needSelfie && selfie == null) add("a selfie")
        if (needVideo && videoFile == null) add("a short video")
    }
    val requiredOk = fields.filter { it.required }.all { !values[it.key].isNullOrBlank() } && fields.none { yearProblem(it.key, values[it.key]) != null }
    val canPost = !busy && catId != null && finalTitle.length >= 3 && missingDetails.isEmpty() && (price.toDoubleOrNull() != null) && photos.size >= minPhotos && (!needSelfie || selfie != null) && (!needVideo || videoFile != null) && requiredOk && !pinTooFar

    BackHandler(enabled = step > 0 && result == null && !busy) { step-- }

    fun post() {
        val uid = userId ?: return
        busy = true; error = null; progress = 0f
        val total = 3f + photos.size + if (videoFile != null) 1 else 0
        var done = 0f
        fun tick(text: String) { progressText = text; progress = (done / total).coerceIn(0f, 1f); done += 1f }
        scope.launch {
            suspend fun fail(m: String?) { error = m ?: "Something went wrong"; busy = false }
            tick("Checking your location...")
            val fix = currentFix(context) ?: return@launch fail("Turn on location and allow it for Myzaar, then try again.")
            val attrs = values.filterValues { it.isNotBlank() }.toMap()
            val id = MarketRepository.createDraft(
                catId!!, finalTitle, desc.trim(), price.toDouble(), if (isSale) "once" else period, if (isSale) null else deposit.toDoubleOrNull(), condition,
                pinAt?.first ?: fix.lat, pinAt?.second ?: fix.lng, locality.trim().ifBlank { null }, attrs, fix.lat, fix.lng, deviceHash(context), fix.mock,
            ).getOrElse { return@launch fail(it.message) }
            photos.forEachIndexed { i, b ->
                tick("Uploading photo ${i + 1} of ${photos.size}...")
                val p = MarketRepository.upload(uid, "mp-listing-media", b, "image/jpeg", "jpg").getOrElse { return@launch fail(it.message) }
                MarketRepository.addMedia(id, "photo", "mp-listing-media", p, i, MarketRepository.sha256(b), b.size.toLong(), perceptualHash(b)).getOrElse { return@launch fail(it.message) }
            }
            selfie?.let { b ->
                tick("Uploading selfie...")
                val p = MarketRepository.upload(uid, "mp-private", b, "image/jpeg", "jpg").getOrElse { return@launch fail(it.message) }
                MarketRepository.addMedia(id, "selfie", "mp-private", p, 0, MarketRepository.sha256(b), b.size.toLong()).getOrElse { return@launch fail(it.message) }
            }
            videoFile?.let { f ->
                tick("Uploading video...")
                val p = MarketRepository.uploadFile(uid, "mp-listing-media", f, "video/mp4", "mp4").getOrElse { return@launch fail(it.message) }
                MarketRepository.addMedia(id, "video", "mp-listing-media", p, 0, null, f.length()).getOrElse { return@launch fail(it.message) }
            }
            tick("Posting...")
            MarketRepository.publish(id).onSuccess { st ->
                // the AI looks at the post once more; a risky one waits for the City Admin. This never blocks the post.
                if (st == "live") {
                    progressText = "Safety check..."
                    withTimeoutOrNull(8000) { MarketRepository.scamCheck(id) }
                    val now = MarketRepository.detail(id).getOrNull()?.listing?.status
                    result = if (now != null && now != "live") now else st
                } else result = st
                progress = 1f
                busy = false
            }.onFailure { fail(it.message) }
        }
    }

    Scaffold(
        topBar = {
            Column {
                MkTopBar(
                    postButtonText(section), onBack = { if (step > 0 && result == null && !busy) step-- else onBack() },
                    subtitle = if (result == null) "Step ${step + 1} of ${STEP_NAMES.size} · ${STEP_NAMES[step]}" else null,
                )
                if (result == null) StepBar(step) { if (!busy) step = it }
            }
        },
        bottomBar = {
            if (result == null && step == 1) {
                val missing = missingDetails
                MkBottomBar {
                    if (missing.isNotEmpty()) Text("Add ${joinAnd(missing)}", style = MkType.Caption, color = Mk.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MkSecondaryButton("Back", { step-- }, Modifier.weight(1f))
                        MkPrimaryButton("Next", { haptics.tick(); step++ }, Modifier.weight(1.6f), enabled = missing.isEmpty())
                    }
                }
            } else if (result == null && step == 2) MkBottomBar {
                if (missingMedia.isNotEmpty() && !busy) Text("Add ${joinAnd(missingMedia)}", style = MkType.Caption, color = Mk.Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (busy) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().clip(MkShape.Pill), color = Mk.Brand, trackColor = Mk.Sunken)
                    Text(progressText, style = MkType.Caption, color = Mk.Ink2)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!busy) MkSecondaryButton("Back", { step-- }, Modifier.weight(1f))
                    MkPrimaryButton("Post free", ::post, Modifier.weight(1.6f).testTag("post_submit"), enabled = canPost, loading = busy, icon = Icons.Outlined.Publish)
                }
            }
        },
        containerColor = Mk.Canvas,
    ) { pad ->
        val r = result
        if (r != null) {
            PostedView(r, Modifier.padding(pad), onPosted)
            return@Scaffold
        }
        AnimatedContent(
            targetState = step, modifier = Modifier.padding(pad).fillMaxSize(), label = "step",
            transitionSpec = {
                if (!motion) EnterTransition.None togetherWith ExitTransition.None
                else {
                    val fwd = targetState > initialState
                    (slideInHorizontally(tween(240)) { w -> if (fwd) w / 4 else -w / 4 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(180)) { w -> if (fwd) -w / 4 else w / 4 } + fadeOut(tween(180)))
                }
            },
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(MkGutter), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (s) {
                    // ---------------------------------------------------------------- 1. what is it
                    0 -> {
                        Text(
                            when (section) { "item" -> "What are you selling?"; "property" -> "What kind of property?"; else -> "What are you posting?" },
                            style = MkType.H1, color = Mk.Ink,
                        )
                        MkNotice(
                            when (section) {
                                "item" -> "Stand near the item when you post. Your phone location must match."
                                "property" -> "Stand at the property when you post. Your phone location must match."
                                else -> "Stand near the item or property when you post. Your phone location must match."
                            },
                            Tone.Info, icon = Icons.Outlined.MyLocation,
                        )
                        parents.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { p ->
                                    val sel = parentId == p.id
                                    MkCard(Modifier.weight(1f).fillMaxHeight().then(if (sel) Modifier.border(1.5.dp, Mk.Brand, MkShape.Lg) else Modifier), padding = 14.dp, onClick = {
                                        haptics.tick()
                                        parentId = p.id; catId = null
                                        if (cats.none { it.parentId == p.id }) { catId = p.id; step = 1 }
                                    }) {
                                        Box(Modifier.size(42.dp).clip(MkShape.Md).background(if (sel) Mk.BrandSoft else Mk.Sunken), contentAlignment = Alignment.Center) {
                                            Icon(categoryIcon(p.name, p.kind), null, tint = if (sel) Mk.BrandDeep else Mk.Ink2, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        Text(p.name, style = MkType.Label, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        if (parentId != null && children.isNotEmpty()) {
                            Text("Choose the type", style = MkType.H2, color = Mk.Ink, modifier = Modifier.padding(top = 4.dp))
                            MkCard(padding = 4.dp) {
                                children.forEachIndexed { i, c ->
                                    if (i > 0) MkDivider(Modifier.padding(horizontal = 12.dp))
                                    Row(
                                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(MkShape.Md)
                                            .clickable(role = Role.Button) { haptics.tick(); catId = c.id; step = 1 }
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(categoryIcon(c.name, c.kind), null, tint = Mk.Ink2, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Text(c.name, style = MkType.Body, color = Mk.Ink, modifier = Modifier.weight(1f))
                                        Icon(if (catId == c.id) Icons.Rounded.CheckCircle else Icons.Outlined.ChevronRight, null, tint = if (catId == c.id) Mk.Brand else Mk.Ink3)
                                    }
                                }
                            }
                        }
                    }

                    // ---------------------------------------------------------------- 2. details + location
                    1 -> {
                        cat?.let { c ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(categoryIcon(c.name, c.kind), null, tint = Mk.Brand, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(c.name, style = MkType.Label, color = Mk.Brand, modifier = Modifier.weight(1f))
                                MkTextButton("Change", { step = 0 })
                            }
                        }
                        MkCard {
                            Text("Basics", style = MkType.Title, color = Mk.Ink)
                            Spacer(Modifier.height(12.dp))
                            MkField(
                                title, { if (it.length <= 120) title = it }, "Title (optional)", maxChars = 120,
                                placeholder = autoTitle(cat?.name, values, locality).takeIf { values.isNotEmpty() || locality.isNotBlank() }
                                    ?: if (isRent) "Example: 2 BHK house near bus stand" else "Example: Hero Splendor 2019, good condition",
                                helper = "Leave it empty and we write it from your answers.",
                            )
                            Spacer(Modifier.height(14.dp))
                            MkField(
                                desc, { if (it.length <= 2000) desc = it }, "Details", singleLine = false, minLines = 4, maxChars = 2000,
                                placeholder = if (isRent || isSale) "Water, parking, road, rules, nearby places..."
                                else "How old is it, any damage, bill or box, why you are selling...",
                            )
                        }
                        MkCard {
                            Text(priceWord.replaceFirstChar { it.uppercase() }, style = MkType.Title, color = Mk.Ink)
                            Spacer(Modifier.height(12.dp))
                            MkField(
                                price, { price = it.filter(Char::isDigit).take(9) },
                                if (isSale) "Price (₹)" else if (isRent) "Rent (₹)" else "Price (₹)",
                                prefix = "₹ ", number = true, required = true, placeholder = "0",
                            )
                            if (!isSale && isRent) {
                                Spacer(Modifier.height(12.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("month" to "Per month", "day" to "Per day", "once" to "One time").forEach { (k, v) -> MkPill(v, period == k, { period = k }) }
                                }
                            }
                            if (isRent && !isSale) {
                                Spacer(Modifier.height(14.dp))
                                MkField(deposit, { deposit = it.filter(Char::isDigit).take(9) }, "Deposit (₹) - optional", prefix = "₹ ", number = true, placeholder = "0")
                            }
                            if (isItem) {
                                Spacer(Modifier.height(14.dp))
                                Text("Condition", style = MkType.Label, color = Mk.Ink)
                                Spacer(Modifier.height(8.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("new" to "New", "like_new" to "Like new", "good" to "Good", "fair" to "Fair").forEach { (k, v) -> MkPill(v, condition == k, { condition = k }) }
                                }
                            }
                        }
                        val mustFields = fields.filter { it.required }
                        val moreFields = fields.filter { !it.required }
                        if (fields.isNotEmpty()) MkCard {
                            Text(if (mustFields.isNotEmpty()) "About it" else "More details", style = MkType.Title, color = Mk.Ink)
                            if (moreFields.isNotEmpty() && mustFields.isNotEmpty() && !showMore) Text("Only the questions buyers need first.", style = MkType.Caption, color = Mk.Ink3)
                            (mustFields + if (showMore || mustFields.isEmpty()) moreFields else emptyList()).forEach { f ->
                                Spacer(Modifier.height(14.dp))
                                when (f.type) {
                                    "select" -> {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(f.label + if (f.required) " *" else "", style = MkType.Label, color = Mk.Ink)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            f.options.forEach { o -> MkPill(o, values[f.key] == o, { values[f.key] = o }) }
                                        }
                                    }
                                    // two clear answers: a switch cannot show "not answered yet", and a required "No" must be easy to pick
                                    "yesno" -> Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(f.label + if (f.required) " *" else "", style = MkType.Label, color = Mk.Ink, modifier = Modifier.weight(1f))
                                        listOf("Yes", "No").forEach { o ->
                                            Spacer(Modifier.width(8.dp))
                                            MkPill(o, values[f.key] == o, { values[f.key] = o })
                                        }
                                    }
                                    // the year shows its problem once 4 digits are typed, not while typing "20"
                                    else -> MkField(
                                        values[f.key].orEmpty(),
                                        { values[f.key] = if (f.type == "number") it.filter(Char::isDigit).take(if (f.key == "year") 4 else 9) else it.take(100) },
                                        f.label + if (f.required) " *" else "", number = f.type == "number", placeholder = f.placeholder,
                                        error = values[f.key]?.takeIf { f.key != "year" || it.length == 4 }?.let { yearProblem(f.key, it) },
                                    )
                                }
                            }
                            if (moreFields.isNotEmpty() && mustFields.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                MkTextButton(
                                    if (showMore) "Hide the extra questions" else "Add more details (optional, ${moreFields.size})",
                                    { showMore = !showMore }, Modifier.testTag("post_more_details"),
                                )
                            }
                        }
                        MkCard {
                            Text("Location", style = MkType.Title, color = Mk.Ink)
                            Spacer(Modifier.height(12.dp))
                            MkField(locality, { locality = it.take(80) }, "Area / street", placeholder = "Example: Gandhi Nagar")
                            Spacer(Modifier.height(14.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.PinDrop, null, tint = if (pinTooFar) Mk.Danger else Mk.Brand, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Item location pin", style = MkType.Label, color = Mk.Ink)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (pinAt == null) "Waiting for your phone location..." else "The pin is ${if (pinKm != null) "%.1f".format(pinKm) else "?"} km from you. Buyers see this place on the map.",
                                style = MkType.BodySm, color = if (pinTooFar) Mk.Danger else Mk.Ink2,
                            )
                            if (pinTooFar) Text("The pin must be within ${radiusKm.toInt()} km of where you are standing. Move it closer.", style = MkType.Caption, color = Mk.Danger)
                            if (pinAt != null) {
                                Spacer(Modifier.height(10.dp))
                                MkSecondaryButton(if (showPinMap) "Close the map" else "Move the pin on the map", { showPinMap = !showPinMap }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Map, compact = true)
                            }
                            if (showPinMap && pinAt != null) {
                                Spacer(Modifier.height(10.dp))
                                Box(Modifier.fillMaxWidth().height(240.dp).clip(MkShape.Md).background(Mk.Sunken)) {
                                    pinSlot(pinAt.first, pinAt.second) { la, ln -> pin = la to ln }
                                }
                            }
                        }
                    }

                    // ---------------------------------------------------------------- 3. photos, selfie, video
                    2 -> {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Photos", style = MkType.H2, color = Mk.Ink)
                            Text(
                                "At least 2 · up to 8. Clear photos in daylight help buyers trust your post.",
                                style = MkType.Caption, color = Mk.Ink2,
                            )
                        }
                        val tiles = photos.size + if (photos.size < 8) 1 else 0
                        (0 until tiles).chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                row.forEach { i ->
                                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                                        if (i < photos.size) {
                                            BytesImage(photos[i], "Photo ${i + 1}", Modifier.matchParentSize().clip(MkShape.Md))
                                            if (i == 0) MkTag("Cover", Tone.Dark, Modifier.align(Alignment.BottomStart).padding(6.dp))
                                            Box(
                                                Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.94f))
                                                    .clickable(role = Role.Button, onClickLabel = "Remove photo ${i + 1}") { photos.removeAt(i) },
                                                contentAlignment = Alignment.Center,
                                            ) { Icon(Icons.Rounded.Close, "Remove photo ${i + 1}", tint = Mk.Ink, modifier = Modifier.size(16.dp)) }
                                        } else {
                                            Column(
                                                Modifier.matchParentSize().clip(MkShape.Md).background(Mk.Surface).border(1.5.dp, Mk.LineStrong, MkShape.Md)
                                                    .clickable(enabled = !addingPhotos, role = Role.Button) { photoPicker.launch("image/*") },
                                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                                            ) {
                                                if (addingPhotos) CircularProgressIndicator(Modifier.size(22.dp), color = Mk.Brand, strokeWidth = 2.dp)
                                                else Icon(Icons.Outlined.AddPhotoAlternate, null, tint = Mk.Brand, modifier = Modifier.size(26.dp))
                                                Spacer(Modifier.height(4.dp))
                                                Text("Add photos (${photos.size}/8)", style = MkType.Micro, color = Mk.Brand, textAlign = TextAlign.Center)
                                            }
                                        }
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                        // the selfie is asked only where the City Admin requires it, the video only where the City Admin shows it
                        if (needSelfie || showVideo) Text(if (needSelfie) "Proof" else "Video", style = MkType.H2, color = Mk.Ink, modifier = Modifier.padding(top = 8.dp))
                        if (needSelfie) MediaTile(
                            Icons.Outlined.PhotoCamera,
                            (if (isRent) "Selfie at the place" else "Selfie with the item") + if (needSelfie) "" else " (optional)",
                            "Only Myzaar sees it. It shows you are really there.",
                            done = selfie != null, doneText = "Selfie taken", action = if (selfie != null) "Retake" else "Take",
                            onClick = { val (f, u) = newCacheFile(context, "jpg"); pendingSelfie = f to u; selfieLauncher.launch(u) }, thumb = selfie,
                        )
                        if (showVideo) MediaTile(
                            Icons.Outlined.Videocam,
                            if (!needVideo) (if (isRent) "Walk-through video (optional)" else "Short video (optional)") else if (isRent) "Walk-through video" else "Explain video",
                            if (isRent) "Walk through the place and explain it (20 sec)." else "Show the item and explain it (20 sec).",
                            done = videoFile != null, doneText = "Video added", action = if (videoFile != null) "Record again" else "Record",
                            onClick = { val (f, u) = newCacheFile(context, "mp4"); pendingFile = f; videoLauncher.launch(u) },
                        )
                        Text(
                            if (showVideo) "Photos are made small automatically (about 50 KB) and videos are at most 5 MB, so everything uploads fast."
                            else "Photos are made small automatically (about 50 KB), so they upload fast.",
                            style = MkType.Caption, color = Mk.Ink3,
                        )
                        // a short look at the post before it goes out (this used to be a fourth step)
                        Text("Your post", style = MkType.H2, color = Mk.Ink, modifier = Modifier.padding(top = 8.dp))
                        MkCard(padding = 0.dp) {
                            Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f)) {
                                photos.firstOrNull()?.let { BytesImage(it, "Cover photo", Modifier.matchParentSize()) }
                                    ?: Box(Modifier.matchParentSize().background(Mk.Sunken), contentAlignment = Alignment.Center) {
                                        Icon(categoryIcon(cat?.name, cat?.kind), null, tint = Mk.LineStrong, modifier = Modifier.size(40.dp))
                                    }
                            }
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                PriceText(price.toDoubleOrNull() ?: 0.0, if (isSale) "once" else period)
                                Text(finalTitle.ifBlank { "No title yet" }, style = MkType.Title, color = Mk.Ink)
                                Text(listOfNotNull(locality.ifBlank { null }, cat?.name).joinToString("  ·  "), style = MkType.BodySm, color = Mk.Ink2)
                            }
                        }
                        MkCard(padding = 4.dp) {
                            ReviewRow("Price and details", missingDetails.isEmpty(), if (missingDetails.isEmpty()) "${priceWord.replaceFirstChar { it.uppercase() }} and details added" else "Add ${joinAnd(missingDetails)}") { step = 1 }
                            MkDivider(Modifier.padding(horizontal = 12.dp))
                            ReviewRow("Location", !pinTooFar && pinAt != null, if (pinAt == null) "Waiting for your phone location" else if (pinTooFar) "Move the pin closer" else "Pin set on the map") { step = 1 }
                        }
                        MkNotice("Myzaar may check your post before buyers see it. You will get a notification.", Tone.Info)
                        error?.let { MkNotice(it, Tone.Danger) }
                    }
                    else -> Unit
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ReviewRow(title: String, ok: Boolean, sub: String, onEdit: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MkShape.Md).clickable(role = Role.Button, onClickLabel = "Edit $title", onClick = onEdit).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Outlined.ErrorOutline, null, tint = if (ok) Mk.Success else Mk.Warn, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MkType.Label, color = Mk.Ink)
            Text(sub, style = MkType.Caption, color = if (ok) Mk.Ink2 else Mk.Warn)
        }
        Text("Edit", style = MkType.Label, color = Mk.Brand)
    }
}

/** The screen after posting: live now, or waiting for the Sndmart check. */
@Composable
private fun PostedView(status: String, modifier: Modifier, onDone: () -> Unit) {
    val haptics = rememberHaptics()
    val motion = rememberMotionOn()
    val scale = remember { Animatable(if (motion) 0.6f else 1f) }
    LaunchedEffect(Unit) { haptics.confirm(); if (motion) scale.animateTo(1f, spring(dampingRatio = 0.55f)) }
    val live = status == "live"
    Column(modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(88.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value }.clip(CircleShape).background(if (live) Mk.SuccessSoft else Mk.InfoSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (live) Icons.Rounded.CheckCircle else Icons.Outlined.HourglassTop, null, tint = if (live) Mk.Success else Mk.Info, modifier = Modifier.size(44.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(if (live) "Your listing is live!" else "Sent for checking", style = MkType.H1, color = Mk.Ink, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            if (live) "Buyers near you can see it now. Buyers who contact you show in My offers." else "The Myzaar team will check it soon. We will show it to buyers once it is approved.",
            style = MkType.Body, color = Mk.Ink2, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        MkPrimaryButton("Done", onDone, Modifier.fillMaxWidth())
    }
}

/** Straight-line distance in km between two points. */
internal fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1); val dLng = Math.toRadians(lng2 - lng1)
    val a = Math.sin(dLat / 2).let { it * it } + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2).let { it * it }
    return 2 * r * Math.asin(Math.sqrt(a))
}

/** "2 hours", "1 day" */
internal fun reviewTimeText(hours: Int): String = when {
    hours <= 1 -> "1 hour"
    hours < 24 -> "$hours hours"
    hours % 24 == 0 && hours / 24 == 1 -> "1 day"
    hours % 24 == 0 -> "${hours / 24} days"
    else -> "$hours hours"
}

/** "Ends in 2 days" for a live post that ends within 3 days; null otherwise. */
internal fun endsSoonText(expiresAt: String?, status: String, now: java.time.Instant = java.time.Instant.now()): String? {
    if (status != "live" || expiresAt == null) return null
    val end = runCatching { java.time.OffsetDateTime.parse(expiresAt).toInstant() }.getOrNull() ?: return null
    val hours = java.time.Duration.between(now, end).toHours()
    return when {
        hours < 0 -> null
        hours < 24 -> "Ends today. Renew it to keep it."
        hours < 48 -> "Ends tomorrow. Renew it to keep it."
        hours < 72 -> "Ends in ${hours / 24} days. Renew it to keep it."
        else -> null
    }
}

/** The title of the post form and its button, for the section it was opened from. */
internal fun postButtonText(section: String?): String = when (section) {
    "item" -> "Sell an item"
    "property" -> "Post a property"
    else -> "New listing"
}

/**
 * A title made from the answers when the seller leaves it empty: the most telling answers first, then the type
 * and the area. Example: "2 BHK · Houses & Flats (Rent) · Gandhi Nagar", "Honda · Activa · 2019 · Bikes & Scooters".
 * Always 3 to 120 characters, as the server wants.
 */
internal fun autoTitle(category: String?, values: Map<String, String>, locality: String): String {
    val order = listOf("bhk", "property_type", "space_type", "for_whom", "plot_type", "area", "brand", "model", "vehicle_type", "device_type", "item_type", "appliance_type", "furniture_type", "year")
    val picked = order.mapNotNull { k -> values[k]?.trim()?.takeIf { it.isNotBlank() }?.let { if (k == "area") listOfNotNull(it, values["area_unit"]).joinToString(" ") else it } }.distinct().take(3)
    val text = (picked + listOfNotNull(category?.trim()?.takeIf { it.isNotBlank() }, locality.trim().takeIf { it.isNotBlank() })).joinToString(" · ")
    return text.ifBlank { "Post" }.take(120).let { if (it.length < 3) "$it post" else it }
}
