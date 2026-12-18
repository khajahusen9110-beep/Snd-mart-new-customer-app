package com.example.ui.screens.market

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.location.HighAccuracyLocationManager
import com.example.data.repository.*
import com.example.data.session.UserSessionManager
import com.example.ui.screens.shrinkPhoto
import com.example.util.MARKET_VIDEO_MAX_BYTES
import com.example.util.compressMarketPhoto
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.example.util.perceptualHash
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import java.io.File
import java.util.UUID

// ------------------------------------------------------------------------------------------------ helpers

/** Current GPS fix, or null if location is off / not allowed. */
internal suspend fun currentFix(context: Context): Fix? {
    if (!HighAccuracyLocationManager.hasAnyLocationPermission(context)) return null
    val loc = HighAccuracyLocationManager.getAccurateGpsLocation(context) { } ?: return null
    val mock = if (Build.VERSION.SDK_INT >= 31) loc.isMock else @Suppress("DEPRECATION") loc.isFromMockProvider
    return Fix(loc.latitude, loc.longitude, mock)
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

// ------------------------------------------------------------------------------------------------ sell home

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketSellScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onPost: () -> Unit,
    onOpenListing: (String) -> Unit,
    onRequireLogin: () -> Unit,
) {
    val userId by sessionManager.userId.collectAsState()
    val city by sessionManager.selectedCity.collectAsState()
    val phone by sessionManager.userPhone.collectAsState()
    val scope = rememberCoroutineScope()
    var seller by remember { mutableStateOf<MarketSeller?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var mine by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(userId, reload) {
        val u = userId ?: run { onRequireLogin(); return@LaunchedEffect }
        MarketRepository.mySeller(u).onSuccess { seller = it; error = null }.onFailure { error = it.message }
        if (seller != null) MarketRepository.myListings(u).onSuccess { mine = it }
        loaded = true
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Sell on Sndmart") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val s = seller
            when {
                !loaded -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                s == null || s.status == "rejected" -> BecomeSeller(userId.orEmpty(), city?.id.orEmpty(), phone, s?.rejectionReason) { reload++ }
                s.status == "pending" -> Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("We are checking you", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Your selfie video was sent. The Sndmart team will check it and you will be able to post soon. Come back in a little while.", color = Color(0xFF4B5563))
                    OutlinedButton(onClick = { reload++ }) { Text("Check again") }
                }
                s.status == "blocked" -> Text("Your seller account is blocked. Please contact support.", Modifier.padding(20.dp), color = Color(0xFFB3261E))
                else -> LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Button(onClick = onPost, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen), modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("+ Post a new listing", fontWeight = FontWeight.Bold) }
                        error?.let { Spacer(Modifier.height(8.dp)); Notice(it) }
                    }
                    item { Text("My listings", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                    if (mine.isEmpty()) item { Text("Nothing posted yet.", color = Color(0xFF6B7280)) }
                    items(mine, key = { it.id }) { l ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth().clickable { onOpenListing(l.id) }) {
                            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (l.coverUrl != null) AsyncImage(l.coverUrl, null, modifier = Modifier.size(64.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(l.title, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(rupees(l.price, l.period), color = MarketGreen, fontWeight = FontWeight.ExtraBold)
                                    Text(statusText(l.status), fontSize = 12.sp, color = Color(0xFF6B7280))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (l.needsConfirmation || l.status == "hidden") TextButton(onClick = { scope.launch { MarketRepository.confirmAvailable(l.id).onSuccess { reload++ }.onFailure { error = it.message } } }, contentPadding = PaddingValues(0.dp)) { Text("Still available") }
                                        if (l.status == "live" || l.status == "pending_review") TextButton(onClick = { scope.launch { MarketRepository.markSold(l.id).onSuccess { reload++ }.onFailure { error = it.message } } }, contentPadding = PaddingValues(0.dp)) { Text("Mark sold") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun statusText(s: String) = when (s) {
    "draft" -> "Not posted yet"
    "pending_review" -> "Being checked by Sndmart"
    "live" -> "Live"
    "sold" -> "Sold"
    "expired" -> "Expired"
    "hidden" -> "Hidden. Tap 'Still available' to show it again"
    "rejected" -> "Rejected"
    else -> s
}

// ------------------------------------------------------------------------------------------------ become a seller

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BecomeSeller(userId: String, cityId: String, knownPhone: String?, rejection: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Become a trusted seller", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text("Buyers trust sellers they can see. Record one short selfie video, say your name and what you will sell. You do this only once.", color = Color(0xFF4B5563), fontSize = 14.sp)
        rejection?.let { Notice("Last time it was not approved: $it. You can try again.") }
        OutlinedTextField(name, { if (it.length <= 80) name = it }, label = { Text("Your name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            phone, { phone = it.filter(Char::isDigit).take(10) }, label = { Text("Phone number") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
        )
        Text("I am a", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("individual" to "Person", "owner" to "Owner", "broker" to "Broker", "employer" to "Employer").forEach { (k, v) ->
                FilterChip(selected = type == k, onClick = { type = k }, label = { Text(v) })
            }
        }
        OutlinedButton(onClick = {
            val (f, uri) = newCacheFile(context, "mp4"); pendingFile = f; videoLauncher.launch(uri)
        }, modifier = Modifier.fillMaxWidth()) { Text(if (videoFile != null) "Selfie video recorded ✓ (record again)" else "Record selfie video (15 sec, small file)") }
        OutlinedButton(onClick = { idPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text(if (idBytes != null) "ID photo added ✓" else "Add an ID photo (Aadhaar, Voter ID...) - optional")
        }
        Text("Your video and ID are private. Only the Sndmart team sees them.", fontSize = 12.sp, color = Color(0xFF6B7280))
        error?.let { Notice(it) }
        Button(
            enabled = !busy && name.trim().length >= 2 && phone.length == 10 && videoFile != null && cityId.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = MarketGreen), modifier = Modifier.fillMaxWidth().height(48.dp),
            onClick = {
                busy = true; error = null
                scope.launch {
                    val vPath = MarketRepository.uploadFile(userId, "mp-private", videoFile!!, "video/mp4", "mp4").getOrElse { error = it.message; busy = false; return@launch }
                    val iPath = idBytes?.let { b -> MarketRepository.upload(userId, "mp-private", b, "image/jpeg", "jpg").getOrElse { error = it.message; busy = false; return@launch } }
                    MarketRepository.submitSeller(cityId, name.trim(), type, vPath, iPath, phone).onSuccess { onDone() }.onFailure { error = it.message }
                    busy = false
                }
            },
        ) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) else Text("Send for checking", fontWeight = FontWeight.Bold) }
    }
}

// ------------------------------------------------------------------------------------------------ post a listing

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketPostScreen(
    sessionManager: UserSessionManager, onBack: () -> Unit, onPosted: () -> Unit,
    /** Draws a map where the seller can tap to move the item's pin (the app passes its normal map; tests pass nothing). */
    pinSlot: @Composable (lat: Double, lng: Double, onPick: (Double, Double) -> Unit) -> Unit = { _, _, _ -> },
) {
    val userId by sessionManager.userId.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
    var step by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    // where the phone is, and where the item really is (the seller can move the pin, but only a few km from the phone)
    val city by sessionManager.selectedCity.collectAsState()
    var deviceFix by remember { mutableStateOf<Fix?>(null) }
    var pin by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var showPinMap by remember { mutableStateOf(false) }
    var radiusKm by remember { mutableStateOf(5.0) }

    LaunchedEffect(Unit) { MarketRepository.categories().onSuccess { cats = it } }
    LaunchedEffect(city?.id) {
        city?.id?.let { id -> MarketRepository.settings(id).onSuccess { radiusKm = it.postRadiusKm } }
        deviceFix = currentFix(context)
    }
    LaunchedEffect(catId) {
        values.clear(); fields = emptyList()
        catId?.let { id -> MarketRepository.fields(id).onSuccess { fields = it } }
    }
    val parents = cats.filter { it.parentId == null }
    val children = cats.filter { it.parentId == parentId }
    val cat = cats.firstOrNull { it.id == catId }
    val isItem = cat?.kind == "item"
    val isRent = cat?.kind == "property"
    val isJob = cat?.kind == "job"
    // Plots, land and other things that are sold (not rented): one price, no deposit, no "per month"
    val isSale = cat != null && listOf("sale", "plot", "land").any { cat.name.contains(it, ignoreCase = true) }
    val pinAt = pin ?: deviceFix?.let { it.lat to it.lng }
    val pinKm = if (pinAt != null && deviceFix != null) distanceKm(deviceFix!!.lat, deviceFix!!.lng, pinAt.first, pinAt.second) else null
    val pinTooFar = pinKm != null && pinKm > radiusKm
    // Property and items: 2 photos and an explain video. Jobs: 1 photo, video optional.
    val minPhotos = if (isJob) 1 else 2

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        scope.launch {
            // all the photos are shrunk at the same time
            uris.take(8 - photos.size).map { u -> async { smallPhoto(context, u) } }.awaitAll().filterNotNull().forEach { photos.add(it) }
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

    val requiredOk = fields.filter { it.required }.all { !values[it.key].isNullOrBlank() }
    val canPost = !busy && catId != null && title.trim().length >= 3 && (price.toDoubleOrNull() != null) && photos.size >= minPhotos && selfie != null && (isJob || videoFile != null) && requiredOk && !pinTooFar

    Scaffold(
        topBar = { TopAppBar(title = { Text("New listing") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        if (result != null) {
            Column(Modifier.padding(pad).fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (result == "live") "Your listing is live!" else "Sent for checking", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text(if (result == "live") "Buyers near you can see it now." else "The Sndmart team will check it soon. We will show it to buyers once it is approved.", color = Color(0xFF4B5563))
                Spacer(Modifier.height(16.dp))
                Button(onClick = onPosted, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen)) { Text("Done") }
            }
            return@Scaffold
        }
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Notice("Stand near the item or property when you post. Your phone location must match.", error = false)
            Text("What are you posting?", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                parents.forEach { p -> FilterChip(selected = parentId == p.id, onClick = { parentId = p.id; catId = null }, label = { Text(p.name) }) }
            }
            if (parentId != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                children.forEach { c -> FilterChip(selected = catId == c.id, onClick = { catId = c.id }, label = { Text(c.name) }) }
            }
            if (catId != null) {
                OutlinedTextField(title, { if (it.length <= 120) title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(desc, { if (it.length <= 2000) desc = it }, label = { Text("Details") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    price, { price = it.filter(Char::isDigit).take(9) }, label = { Text(if (isSale) "Price (₹)" else if (isRent) "Rent (₹)" else if (isJob) "Salary (₹)" else "Price (₹)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                if (!isSale && (cat?.kind == "rent" || cat?.kind == "job")) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("month" to "Per month", "day" to "Per day", "once" to "One time").forEach { (k, v) -> FilterChip(selected = period == k, onClick = { period = k }, label = { Text(v) }) }
                }
                if (isRent && !isSale) OutlinedTextField(
                    deposit, { deposit = it.filter(Char::isDigit).take(9) }, label = { Text("Deposit (₹) - optional") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth(),
                )
                if (isItem) {
                    Text("Condition", fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("new" to "New", "like_new" to "Like new", "good" to "Good", "fair" to "Fair").forEach { (k, v) -> FilterChip(selected = condition == k, onClick = { condition = k }, label = { Text(v) }) }
                    }
                }
                OutlinedTextField(locality, { locality = it.take(80) }, label = { Text("Area / street (example: Gandhi Nagar)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("📍 Item location pin", fontWeight = FontWeight.Bold)
                        Text(
                            if (pinAt == null) "Waiting for your phone location..." else "The pin is ${if (pinKm != null) "%.1f".format(pinKm) else "?"} km from you. Buyers see this place on the map.",
                            fontSize = 13.sp, color = if (pinTooFar) Color(0xFFB3261E) else Color(0xFF4B5563),
                        )
                        if (pinTooFar) Text("The pin must be within ${radiusKm.toInt()} km of where you are standing. Move it closer.", fontSize = 12.sp, color = Color(0xFFB3261E), fontWeight = FontWeight.SemiBold)
                        if (pinAt != null) OutlinedButton(onClick = { showPinMap = !showPinMap }, modifier = Modifier.fillMaxWidth()) { Text(if (showPinMap) "Close the map" else "Move the pin on the map") }
                        if (showPinMap && pinAt != null) Box(Modifier.fillMaxWidth().height(240.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFE5E7EB))) {
                            pinSlot(pinAt.first, pinAt.second) { la, ln -> pin = la to ln }
                        }
                    }
                }
                fields.forEach { f ->
                    if (f.type == "select") {
                        Text(f.label + if (f.required) " *" else "", fontWeight = FontWeight.SemiBold)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { f.options.forEach { o -> FilterChip(selected = values[f.key] == o, onClick = { values[f.key] = o }, label = { Text(o) }) } }
                    } else if (f.type == "yesno") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = values[f.key] == "Yes", onCheckedChange = { values[f.key] = if (it) "Yes" else "No" }); Text(f.label)
                        }
                    } else OutlinedTextField(
                        values[f.key].orEmpty(), { values[f.key] = if (f.type == "number") it.filter(Char::isDigit).take(9) else it.take(100) },
                        label = { Text(f.label + if (f.required) " *" else "") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = if (f.type == "number") KeyboardType.Number else KeyboardType.Text),
                    )
                }

                Text(if (isJob) "Photos (at least 1) *" else "Photos (at least 2) *", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { photoPicker.launch("image/*") }, enabled = photos.size < 8, modifier = Modifier.fillMaxWidth()) { Text("Add photos (${photos.size}/8)") }
                Text("Selfie with the item *", fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { val (f, u) = newCacheFile(context, "jpg"); pendingSelfie = f to u; selfieLauncher.launch(u) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (selfie != null) "Selfie taken ✓ (take again)" else "Take a selfie with the item")
                }
                Text(
                    if (isJob) "Explain the job in a short video (optional, buyers trust it more)" else if (isRent) "Walk through the place and explain it in a short video *" else "Explain the item in a short video *",
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedButton(onClick = { val (f, u) = newCacheFile(context, "mp4"); pendingFile = f; videoLauncher.launch(u) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (videoFile != null) "Video added ✓ (record again)" else "Record a video (20 sec)")
                }
                Text("Photos are made small automatically (about 50 KB) and videos are at most 5 MB, so everything uploads fast.", fontSize = 12.sp, color = Color(0xFF6B7280))
                error?.let { Notice(it) }
                if (busy && step.isNotBlank()) Text(step, fontSize = 13.sp, color = Color(0xFF6B7280))
                Button(
                    enabled = canPost, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen), modifier = Modifier.fillMaxWidth().height(48.dp),
                    onClick = {
                        val uid = userId ?: return@Button
                        busy = true; error = null
                        scope.launch {
                            suspend fun fail(m: String?) { error = m ?: "Something went wrong"; busy = false }
                            step = "Checking your location..."
                            val fix = currentFix(context) ?: return@launch fail("Turn on location and allow it for Sndmart, then try again.")
                            step = "Saving..."
                            val attrs = values.filterValues { it.isNotBlank() }.toMap()
                            val id = MarketRepository.createDraft(
                                catId!!, title.trim(), desc.trim(), price.toDouble(), if (isSale) "once" else period, if (isSale) null else deposit.toDoubleOrNull(), condition,
                                pinAt?.first ?: fix.lat, pinAt?.second ?: fix.lng, locality.trim().ifBlank { null }, attrs, fix.lat, fix.lng, deviceHash(context), fix.mock,
                            ).getOrElse { return@launch fail(it.message) }
                            photos.forEachIndexed { i, b ->
                                step = "Uploading photo ${i + 1} of ${photos.size}..."
                                val p = MarketRepository.upload(uid, "mp-listing-media", b, "image/jpeg", "jpg").getOrElse { return@launch fail(it.message) }
                                MarketRepository.addMedia(id, "photo", "mp-listing-media", p, i, MarketRepository.sha256(b), b.size.toLong(), perceptualHash(b)).getOrElse { return@launch fail(it.message) }
                            }
                            step = "Uploading selfie..."
                            selfie!!.let { b ->
                                val p = MarketRepository.upload(uid, "mp-private", b, "image/jpeg", "jpg").getOrElse { return@launch fail(it.message) }
                                MarketRepository.addMedia(id, "selfie", "mp-private", p, 0, MarketRepository.sha256(b), b.size.toLong()).getOrElse { return@launch fail(it.message) }
                            }
                            videoFile?.let { f ->
                                step = "Uploading video..."
                                val p = MarketRepository.uploadFile(uid, "mp-listing-media", f, "video/mp4", "mp4").getOrElse { return@launch fail(it.message) }
                                MarketRepository.addMedia(id, "video", "mp-listing-media", p, 0, null, f.length()).getOrElse { return@launch fail(it.message) }
                            }
                            step = "Posting..."
                            MarketRepository.publish(id).onSuccess { st ->
                                result = st
                                // the AI looks at the post once more; a risky one waits for the City Admin. This never blocks the post.
                                if (st == "live") {
                                    step = "Safety check..."
                                    withTimeoutOrNull(8000) { MarketRepository.scamCheck(id) }
                                    val now = MarketRepository.detail(id).getOrNull()?.listing?.status
                                    if (now != null && now != "live") result = now
                                }
                                busy = false
                            }.onFailure { fail(it.message) }
                        }
                    },
                ) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp) else Text("Post listing", fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}


/** Straight-line distance in km between two points. */
internal fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1); val dLng = Math.toRadians(lng2 - lng1)
    val a = Math.sin(dLat / 2).let { it * it } + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2).let { it * it }
    return 2 * r * Math.asin(Math.sqrt(a))
}
