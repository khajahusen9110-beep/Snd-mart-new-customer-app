package com.example.ui.screens.market

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.example.data.repository.*
import com.example.data.session.UserSessionManager
import kotlinx.coroutines.launch

internal val MarketGreen = Color(0xFF15803D)
internal val MarketGreenBg = Color(0xFFDCFCE7)

internal fun rupees(v: Double, period: String = "once"): String {
    val n = if (v % 1.0 == 0.0) "%,d".format(java.util.Locale("en", "IN"), v.toLong()) else "%.2f".format(v)
    return "₹$n" + when (period) { "month" -> "/month"; "day" -> "/day"; else -> "" }
}

internal val BADGE_TEXT = mapOf(
    "phone_verified" to "Phone verified",
    "selfie_verified" to "Selfie verified",
    "ownership_proof" to "Ownership proof",
    "documents_checked" to "Documents checked",
    "sndmart_checked" to "Sndmart checked",
)

@Composable
internal fun BadgeRow(badges: List<String>) {
    if (badges.isEmpty()) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        badges.mapNotNull { BADGE_TEXT[it] }.take(3).forEach {
            Surface(shape = RoundedCornerShape(6.dp), color = MarketGreenBg) {
                Text(it, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MarketGreen, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
    }
}

@Composable
internal fun Notice(text: String, error: Boolean = true) {
    Surface(shape = RoundedCornerShape(10.dp), color = if (error) Color(0xFFFEE2E2) else MarketGreenBg, modifier = Modifier.fillMaxWidth()) {
        Text(text, color = if (error) Color(0xFF991B1B) else MarketGreen, fontSize = 13.sp, modifier = Modifier.padding(10.dp))
    }
}

/** Where the phone is now, for "near me" and the 5 km rule. null if location is off. */
internal data class Fix(val lat: Double, val lng: Double, val mock: Boolean)

@Composable
private fun ListingCard(l: MarketListing, onClick: () -> Unit) {
    Card(onClick = onClick, colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(1.dp), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(92.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF1F0F6))) {
                if (l.coverUrl != null) AsyncImage(l.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (l.hasVideo) Surface(color = Color(0xAA000000), shape = RoundedCornerShape(6.dp), modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)) {
                    Text("Video", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(l.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 2)
                Text(rupees(l.price, l.period), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = MarketGreen)
                Text(
                    listOfNotNull(l.locality, l.distanceKm?.let { "$it km" }).joinToString(" · ").ifBlank { l.categoryName },
                    fontSize = 12.sp, color = Color(0xFF6B7280), maxLines = 1,
                )
                if (l.sellerName != null) Text(l.sellerName + if (l.sellerVerified) " ✓" else "", fontSize = 12.sp, color = Color(0xFF6B7280), maxLines = 1)
                BadgeRow(l.badges)
            }
        }
    }
}

/** Quick words under the two big tiles. They search the listing title, so they are easy to understand. */
private val QUICK_PROPERTY = listOf("1 BHK", "2 BHK", "3 BHK", "Shop")
private val QUICK_JOBS = listOf("Hotel", "Shop", "Driver", "Delivery")

@Composable
private fun BigTile(title: String, sub: String, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean, tint: Color, modifier: Modifier, imageUrl: String? = null, onClick: () -> Unit) {
    Surface(
        onClick = onClick, shape = RoundedCornerShape(18.dp), modifier = modifier,
        color = if (selected) tint else Color.White, contentColor = if (selected) Color.White else Color(0xFF111827),
        shadowElevation = if (selected) 4.dp else 1.dp,
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (imageUrl != null) AsyncImage(imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
            else Icon(icon, null, modifier = Modifier.size(30.dp), tint = if (selected) Color.White else tint)
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            Text(sub, fontSize = 12.sp, color = if (selected) Color.White.copy(alpha = 0.9f) else Color(0xFF6B7280))
        }
    }
}

/** Marketplace home. Easy on purpose: search, two big choices (rent a house, jobs), what is near you, and one Post button. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onSell: () -> Unit,
    onOffers: () -> Unit,
) {
    val city by sessionManager.selectedCity.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var settings by remember { mutableStateOf<MarketSettings?>(null) }
    var cats by remember { mutableStateOf<List<MarketCategory>>(emptyList()) }
    var catId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var quick by remember { mutableStateOf<String?>(null) }
    var cheapFirst by remember { mutableStateOf(false) }
    var fix by remember { mutableStateOf<Fix?>(null) }
    var items by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(city?.id) {
        val id = city?.id ?: return@LaunchedEffect
        settings = MarketRepository.settings(id).getOrNull()
        MarketRepository.categories().onSuccess { all -> cats = all.filter { it.parentId == null } }
        fix = currentFix(context)
    }
    val searchText = listOf(query.trim(), quick.orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
    LaunchedEffect(city?.id, settings?.enabled, catId, reload, fix, quick, cheapFirst) {
        val id = city?.id ?: return@LaunchedEffect
        if (settings?.enabled != true) { loading = false; return@LaunchedEffect }
        loading = true; error = null
        val sort = if (cheapFirst) "price_low" else if (fix != null) "nearest" else "newest"
        MarketRepository.nearby(id, fix?.lat, fix?.lng, 25.0, catId, searchText, sort, 0)
            .onSuccess { items = it.first }
            .onFailure { error = it.message }
        loading = false
    }

    val property = cats.firstOrNull { it.name.contains("propert", ignoreCase = true) }
    val jobs = cats.firstOrNull { it.name.contains("job", ignoreCase = true) }
    val others = cats.filter { it != property && it != jobs }
    val quickWords = when (catId) { property?.id -> QUICK_PROPERTY; jobs?.id -> QUICK_JOBS; else -> emptyList() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Marketplace", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = onOffers) { Text("My offers") } },
            )
        },
        bottomBar = {
            if (settings?.enabled == true) Surface(shadowElevation = 8.dp) {
                Button(
                    onClick = onSell, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen),
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(50.dp),
                ) { Text("+ Post a house or a job", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
        },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        if (settings?.enabled == false) {
            Column(Modifier.padding(pad).fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Marketplace is coming soon", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text("Houses for rent and local jobs in ${city?.name ?: "your city"}, from people you can trust. It opens here very soon.", color = Color(0xFF6B7280))
            }
            return@Scaffold
        }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true, shape = RoundedCornerShape(28.dp),
                    placeholder = { Text("Search a house or a job") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                    colors = OutlinedTextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { reload++ }),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                )
            }
            if (property != null || jobs != null) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (property != null) BigTile("Rent a house", "Flats, houses, shops", Icons.Default.Home, catId == property.id, Color(0xFF15803D), Modifier.weight(1f), property.imageUrl) {
                        catId = if (catId == property.id) null else property.id; quick = null
                    }
                    if (jobs != null) BigTile("Jobs", "Work near you", Icons.Default.Work, catId == jobs.id, Color(0xFF6236D9), Modifier.weight(1f), jobs.imageUrl) {
                        catId = if (catId == jobs.id) null else jobs.id; quick = null
                    }
                }
            }
            if (others.isNotEmpty()) item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(others) { c ->
                        val on = catId == c.id
                        Surface(
                            onClick = { catId = if (on) null else c.id; quick = null }, shape = RoundedCornerShape(14.dp),
                            color = if (on) MarketGreen else Color.White, contentColor = if (on) Color.White else Color(0xFF111827), shadowElevation = 1.dp,
                        ) {
                            Column(Modifier.width(84.dp).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFF1F0F6)), contentAlignment = Alignment.Center) {
                                    if (c.imageUrl != null) AsyncImage(c.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                    else Text(c.name.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, color = Color(0xFF6B7280))
                                }
                                Text(c.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
            item {
                Surface(shape = RoundedCornerShape(12.dp), color = MarketGreenBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Text(
                        "Verified sellers  ·  Watch the video  ·  Phone number is shown only after the seller accepts your offer",
                        fontSize = 12.sp, color = MarketGreen, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp),
                    )
                }
            }
            if (quickWords.isNotEmpty()) item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickWords) { w -> FilterChip(selected = quick == w, onClick = { quick = if (quick == w) null else w }, label = { Text(w) }) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (fix != null) "Near you" else "Latest", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                    FilterChip(selected = cheapFirst, onClick = { cheapFirst = !cheapFirst }, label = { Text("Lowest price first") })
                }
                if (fix == null) Text(
                    "Tap here and turn on location to see what is near you.", fontSize = 12.sp, color = Color(0xFF6B7280),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp).clickable { scope.launch { fix = currentFix(context) } },
                )
            }
            error?.let { item { Box(Modifier.padding(horizontal = 12.dp)) { Notice(it) } } }
            when {
                loading -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                items.isEmpty() -> item { Text("Nothing here yet. Be the first to post!", color = Color(0xFF6B7280), modifier = Modifier.padding(24.dp)) }
                else -> items(items, key = { it.id }) { l -> Box(Modifier.padding(horizontal = 12.dp)) { ListingCard(l) { onOpenListing(l.id) } } }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ detail

@Composable
private fun VideoBox(url: String) {
    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                setVideoPath(url)
                setOnPreparedListener { seekTo(1) }
            }
        },
        modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(12.dp)),
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketDetailScreen(
    listingId: String,
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onRequireLogin: () -> Unit,
    onOffers: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val userId by sessionManager.userId.collectAsState()
    var detail by remember { mutableStateOf<MarketDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var showOffer by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var showVideo by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(listingId) {
        MarketRepository.detail(listingId).onSuccess { detail = it }.onFailure { error = it.message }
    }
    val d = detail
    val mine = d != null && d.sellerId == userId

    Scaffold(
        topBar = { TopAppBar(title = { Text("Listing") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        bottomBar = {
            if (d != null && !mine && d.listing.status == "live") Surface(shadowElevation = 8.dp) {
                Button(
                    onClick = { if (userId == null) onRequireLogin() else showOffer = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MarketGreen),
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(48.dp),
                ) { Text("Make an offer", fontWeight = FontWeight.Bold) }
            }
        },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        if (d == null) {
            Box(Modifier.padding(pad).fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                if (error != null) Notice(error!!) else CircularProgressIndicator()
            }
            return@Scaffold
        }
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (d.photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(d.photos) { u -> AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.height(220.dp).width(300.dp).clip(RoundedCornerShape(12.dp))) }
            }
            if (d.videoUrl != null) {
                if (showVideo) VideoBox(d.videoUrl) else OutlinedButton(onClick = { showVideo = true }, modifier = Modifier.fillMaxWidth()) { Text("Play the seller's video") }
            }
            Text(d.listing.title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(rupees(d.listing.price, d.listing.period), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MarketGreen)
            if (d.deposit != null && d.deposit > 0) Text("Deposit: ${rupees(d.deposit)}", fontSize = 14.sp)
            Text(listOfNotNull(d.listing.categoryName, d.listing.locality, d.listing.condition?.replace('_', ' ')).joinToString(" · "), color = Color(0xFF6B7280), fontSize = 13.sp)
            BadgeRow(d.badges)
            if (d.listing.needsConfirmation) Notice("The seller has not confirmed lately that this is still available. Ask before you go.", error = false)
            d.description?.let { Text(it, fontSize = 15.sp) }
            if (d.attributes.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    d.attributes.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(k.replace('_', ' ').replaceFirstChar { it.uppercase() }, color = Color(0xFF6B7280), fontSize = 13.sp)
                            Text(v, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Seller", fontWeight = FontWeight.Bold)
                    Text((d.listing.sellerName ?: "Seller") + if (d.listing.sellerVerified) "  ✓ Verified by Sndmart" else "")
                    Text("The phone number is shared only after the seller accepts your offer.", fontSize = 12.sp, color = Color(0xFF6B7280))
                }
            }
            if (d.history.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Listing history", fontWeight = FontWeight.Bold)
                    d.history.forEach { Text(it, fontSize = 13.sp, color = Color(0xFF4B5563)) }
                }
            }
            info?.let { Notice(it, error = false) }
            error?.let { Notice(it) }
            if (mine) {
                Text("This is your listing.", color = Color(0xFF6B7280))
            } else if (userId != null) {
                TextButton(onClick = { showReport = true }) { Text("Report this listing", color = Color(0xFFB3261E)) }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showOffer && d != null) OfferDialog(d.listing.price, busy, onDismiss = { showOffer = false }) { amount, msg ->
        busy = true
        scope.launch {
            MarketRepository.makeOffer(d.listing.id, amount, msg)
                .onSuccess { info = "Offer sent. You will see the answer in My offers."; error = null; showOffer = false }
                .onFailure { error = it.message; showOffer = false }
            busy = false
        }
    }
    if (showReport && d != null) ReportDialog(busy, onDismiss = { showReport = false }) { reason, note ->
        busy = true
        scope.launch {
            MarketRepository.report(d.listing.id, reason, note)
                .onSuccess { info = "Thank you. We will check this listing."; error = null }
                .onFailure { error = it.message }
            showReport = false; busy = false
        }
    }
}

@Composable
private fun OfferDialog(price: Double, busy: Boolean, onDismiss: () -> Unit, onSend: (Double, String?) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Make an offer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Asking price: ${rupees(price)}", fontSize = 13.sp, color = Color(0xFF6B7280))
                OutlinedTextField(amount, { amount = it.filter(Char::isDigit).take(9) }, label = { Text("Your offer (₹)") }, singleLine = true)
                OutlinedTextField(msg, { if (it.length <= 300) msg = it }, label = { Text("Message (optional)") }, minLines = 2)
            }
        },
        confirmButton = { Button(enabled = !busy && (amount.toDoubleOrNull() ?: 0.0) > 0, onClick = { onSend(amount.toDouble(), msg) }) { Text("Send offer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private val REPORT_REASONS = listOf(
    "scam" to "Looks like a scam", "fake" to "Fake or not real", "wrong_info" to "Wrong information",
    "sold" to "Already sold", "banned_item" to "Not allowed item", "abusive" to "Abusive", "other" to "Other",
)

@Composable
private fun ReportDialog(busy: Boolean, onDismiss: () -> Unit, onSend: (String, String?) -> Unit) {
    var reason by remember { mutableStateOf("scam") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report this listing") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                REPORT_REASONS.forEach { (k, label) ->
                    Row(Modifier.fillMaxWidth().clickable { reason = k }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == k, onClick = { reason = k }); Text(label)
                    }
                }
                OutlinedTextField(note, { if (it.length <= 500) note = it }, label = { Text("Details (optional)") }, minLines = 2)
            }
        },
        confirmButton = { Button(enabled = !busy, onClick = { onSend(reason, note) }) { Text("Report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ------------------------------------------------------------------------------------------------ offers

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketOffersScreen(sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit, onRequireLogin: () -> Unit) {
    val userId by sessionManager.userId.collectAsState()
    val scope = rememberCoroutineScope()
    var offers by remember { mutableStateOf<List<MarketOffer>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var counterFor by remember { mutableStateOf<MarketOffer?>(null) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(userId, reload) {
        val u = userId ?: run { onRequireLogin(); return@LaunchedEffect }
        loading = true
        MarketRepository.myOffers(u).onSuccess { offers = it }.onFailure { error = it.message }
        loading = false
    }
    fun run(block: suspend () -> Result<*>, ok: String) = scope.launch {
        block().onSuccess { message = ok; error = null; reload++ }.onFailure { error = it.message }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("My offers") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { message?.let { Notice(it, error = false) }; error?.let { Notice(it) } }
            if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (offers.isEmpty()) item { Text("No offers yet.", color = Color(0xFF6B7280), modifier = Modifier.padding(16.dp)) }
            items(offers, key = { it.id }) { o ->
                var phone by remember(o.id) { mutableStateOf<String?>(null) }
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(o.listingTitle, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenListing(o.listingId) })
                        Text(
                            (if (o.isMine) "You offered " else if (o.sellerSide) "Buyer offered " else "Seller replied ") + rupees(o.amount),
                            fontWeight = FontWeight.ExtraBold, color = MarketGreen,
                        )
                        o.message?.let { Text("\"$it\"", fontSize = 13.sp, color = Color(0xFF4B5563)) }
                        Text("Status: ${o.status}", fontSize = 12.sp, color = Color(0xFF6B7280))
                        if (o.status == "pending" && !o.isMine) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { run({ MarketRepository.respondOffer(o.id, "accept") }, "Offer accepted. You can now see the phone number.") }, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen)) { Text("Accept") }
                            OutlinedButton(onClick = { run({ MarketRepository.respondOffer(o.id, "reject") }, "Offer rejected.") }) { Text("Reject") }
                            if (o.sellerSide) OutlinedButton(onClick = { counterFor = o }) { Text("Counter") }
                        }
                        if (o.status == "pending" && o.isMine) OutlinedButton(onClick = { run({ MarketRepository.withdrawOffer(o.id) }, "Offer withdrawn.") }) { Text("Withdraw") }
                        if (o.status == "accepted") {
                            if (phone == null) Button(
                                onClick = { scope.launch { MarketRepository.contact(o.id).onSuccess { phone = it.second ?: it.first ?: "-" }.onFailure { error = it.message } } },
                                colors = ButtonDefaults.buttonColors(containerColor = MarketGreen),
                            ) { Text("Show phone number") } else Text("Call / WhatsApp: $phone", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    counterFor?.let { o ->
        var amt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { counterFor = null }, title = { Text("Your counter offer") },
            text = { OutlinedTextField(amt, { amt = it.filter(Char::isDigit).take(9) }, label = { Text("Amount (₹)") }, singleLine = true) },
            confirmButton = {
                Button(enabled = (amt.toDoubleOrNull() ?: 0.0) > 0, onClick = {
                    val v = amt.toDouble(); counterFor = null
                    run({ MarketRepository.respondOffer(o.id, "counter", v) }, "Counter offer sent.")
                }) { Text("Send") }
            },
            dismissButton = { TextButton(onClick = { counterFor = null }) { Text("Cancel") } },
        )
    }
}
