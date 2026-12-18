package com.example.ui.screens.market

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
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
import coil.compose.AsyncImage
import com.example.data.repository.*
import com.example.data.session.UserSessionManager
import com.example.util.RazorpayPaymentManager
import com.example.util.RazorpayPaymentResult
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------------------------------------------
// Marketplace growth features: favourites, saved searches + alerts, share, compare, live city map, seller dashboard
// with boost, seller rating. The server decides everything (limits, who may rate, what counts as featured).
// ---------------------------------------------------------------------------------------------------------------

/** One pin on the city map. */
data class MapPin(val id: String, val lat: Double, val lng: Double, val title: String, val snippet: String, val featured: Boolean)

/** The posts a person saved. Loads once, then toggles right away and tells the server in the background. */
@Stable
class FavState(private val scope: kotlinx.coroutines.CoroutineScope, initial: Set<String>) {
    var ids by mutableStateOf(initial)
        internal set
    fun has(id: String) = id in ids
    fun toggle(id: String, onError: (String) -> Unit = {}) {
        val was = has(id)
        ids = if (was) ids - id else ids + id
        scope.launch {
            val r = if (was) MarketRepository.removeFavorite(id) else MarketRepository.addFavorite(id)
            r.onFailure { ids = if (was) ids + id else ids - id; onError(it.message ?: "Could not save") }
        }
    }
}

@Composable
internal fun rememberFavorites(loggedIn: Boolean): FavState {
    val scope = rememberCoroutineScope()
    val state = remember { FavState(scope, emptySet()) }
    LaunchedEffect(loggedIn) { state.ids = if (loggedIn) MarketRepository.favoriteIds() else emptySet() }
    return state
}

@Composable
internal fun HeartButton(on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, light: Boolean = false) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            if (on) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (on) "Remove from saved" else "Save",
            tint = if (on) Color(0xFFE11D48) else if (light) Color.White else Color(0xFF6B7280),
        )
    }
}

internal fun ratingText(avg: Double?, count: Int): String? =
    if (avg == null || count <= 0) null else "★ ${"%.1f".format(avg)} ($count)"

internal fun shareListing(context: Context, id: String, title: String, price: Double, period: String) {
    val text = "$title · ${rupees(price, period)}\nSee it on Sndmart: https://sndmart.in/market/$id"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, "Share this post").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Is this text Kannada? Then the translate button gives English, otherwise Kannada. */
internal fun isKannada(s: String) = s.any { it in '\u0C80'..'\u0CFF' }

// ------------------------------------------------------------------------------------------------ saved posts + saved searches

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketSavedScreen(sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit, onRequireLogin: () -> Unit) {
    val userId by sessionManager.userId.collectAsState()
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var searches by remember { mutableStateOf<List<MarketSaved>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(userId, reload) {
        if (userId == null) { onRequireLogin(); return@LaunchedEffect }
        loading = true
        MarketRepository.favorites().onSuccess { posts = it }.onFailure { error = it.message }
        MarketRepository.savedSearches().onSuccess { searches = it }
        loading = false
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Saved") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            error?.let { item { Notice(it) } }
            item { Text("Saved searches", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            if (searches.isEmpty()) item {
                Text("Search for something on the Marketplace home and tap \"Alert me\". We will send a notification when a new post matches.", fontSize = 13.sp, color = Color(0xFF6B7280))
            }
            items(searches, key = { it.id }) { s ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("🔔 ${s.label}", fontWeight = FontWeight.Bold)
                            Text(listOfNotNull(s.query?.let { "\"$it\"" }, s.maxPrice?.let { "up to ${rupees(it)}" }).joinToString(" · ").ifBlank { "Any new post" }, fontSize = 12.sp, color = Color(0xFF6B7280))
                        }
                        TextButton(onClick = { scope.launch { MarketRepository.deleteSavedSearch(s.id); reload++ } }) { Text("Remove", color = Color(0xFFB3261E)) }
                    }
                }
            }
            item { Spacer(Modifier.height(4.dp)); Text("Saved posts", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (posts.isEmpty()) item { Text("Tap the heart on a post to keep it here.", fontSize = 13.sp, color = Color(0xFF6B7280)) }
            items(posts, key = { it.id }) { l ->
                Card(onClick = { onOpenListing(l.id) }, colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE9E5FF))) {
                            if (l.coverUrl != null) AsyncImage(l.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        Column(Modifier.weight(1f)) {
                            Text(l.title, fontWeight = FontWeight.Bold, maxLines = 2)
                            Text(rupees(l.price, l.period), fontWeight = FontWeight.ExtraBold, color = MarketGreen)
                            if (l.status != "live") Text(if (l.status == "sold") "Sold" else "Not available now", fontSize = 12.sp, color = Color(0xFFB45309), fontWeight = FontWeight.SemiBold)
                        }
                        HeartButton(true, { scope.launch { MarketRepository.removeFavorite(l.id); reload++ } })
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ compare

/** 2 or 3 posts side by side. The best price and the nearest are marked, so the choice is easy. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketCompareScreen(ids: List<String>, distances: Map<String, Double>, onBack: () -> Unit, onOpenListing: (String) -> Unit) {
    var rows by remember { mutableStateOf<List<MarketDetail>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ids) {
        val out = ids.take(3).mapNotNull { id -> MarketRepository.detail(id).onFailure { error = it.message }.getOrNull() }
        rows = out
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("Compare") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        val r = rows
        if (r == null) { Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }; return@Scaffold }
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            error?.let { Notice(it) }
            val cheapest = r.minOfOrNull { it.listing.price }
            val nearest = r.mapNotNull { d -> distances[d.listing.id]?.let { d.listing.id to it } }.minByOrNull { it.second }?.first
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                r.forEach { d ->
                    val l = d.listing
                    val temp = trustTemperature(l.copy(badges = d.badges, hasVideo = d.videoUrl != null))
                    Card(onClick = { onOpenListing(l.id) }, colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.width(if (r.size == 2) 170.dp else 150.dp)) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFE9E5FF))) {
                                if (d.photos.isNotEmpty()) AsyncImage(d.photos.first(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            }
                            Text(l.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
                            Text(rupees(l.price, l.period), fontWeight = FontWeight.ExtraBold, color = MarketGreen)
                            if (l.price == cheapest && r.size > 1) Tag("Lowest price", Color(0xFF16A34A))
                            if (l.id == nearest && r.size > 1) Tag("Nearest", Color(0xFF2563EB))
                            CompareLine("Deposit", d.deposit?.takeIf { it > 0 }?.let { rupees(it) } ?: "—")
                            CompareLine("Distance", distances[l.id]?.let { "$it km" } ?: "—")
                            CompareLine("Condition", l.condition?.replace('_', ' ') ?: "—")
                            CompareLine("Place", l.locality ?: "—")
                            CompareLine("Seller", (l.sellerName ?: "Seller") + if (l.sellerVerified) " ✓" else "")
                            CompareLine("Rating", ratingText(d.sellerRating, d.sellerRatingCount) ?: "New")
                            CompareLine("Trust", "${temp.value}°")
                            CompareLine("Video", if (d.videoUrl != null) "Yes" else "No")
                            d.attributes.entries.take(8).forEach { (k, v) -> CompareLine(k.replace('_', ' ').replaceFirstChar { it.uppercase() }, v) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Surface(color = color.copy(alpha = 0.12f), shape = RoundedCornerShape(50)) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

@Composable
private fun CompareLine(label: String, value: String) {
    Column {
        Text(label, fontSize = 11.sp, color = Color(0xFF6B7280))
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
    }
}

// ------------------------------------------------------------------------------------------------ live city map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketMapScreen(
    sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit,
    /** Draws the map with these pins (the app passes its normal map; tests pass nothing). */
    mapSlot: @Composable (pins: List<MapPin>, centerLat: Double, centerLng: Double) -> Unit = { _, _, _ -> },
) {
    val city by sessionManager.selectedCity.collectAsState()
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var center by remember { mutableStateOf<Fix?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(city?.id) {
        val id = city?.id ?: return@LaunchedEffect
        center = currentFix(context)
        MarketRepository.nearby(id, center?.lat, center?.lng, 25.0, null, "", if (center != null) "nearest" else "newest", 0, 50)
            .onSuccess { items = it.first }.onFailure { error = it.message }
        loading = false
    }
    val pins = items.filter { it.lat != null && it.lng != null && it.lat != 0.0 }.map {
        MapPin(it.id, it.lat!!, it.lng!!, it.title, rupees(it.price, it.period), it.featured)
    }
    Scaffold(
        topBar = { TopAppBar(title = { Text("City bazaar map") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(0.5f).background(Color(0xFFE5E7EB))) {
                val c = center
                val first = pins.firstOrNull()
                if (!loading) mapSlot(pins, c?.lat ?: first?.lat ?: 15.77, c?.lng ?: first?.lng ?: 76.76)
                else CircularProgressIndicator(Modifier.align(Alignment.Center))
            }
            error?.let { Notice(it) }
            Text("${pins.size} posts on the map. Tap a pin to see the price.", fontSize = 12.sp, color = Color(0xFF6B7280), modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
            LazyColumn(Modifier.weight(0.5f), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(items, key = { it.id }) { l ->
                    Card(onClick = { onOpenListing(l.id) }, colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) {
                                Text((if (l.featured) "⭐ " else "") + l.title, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(listOfNotNull(l.locality, l.distanceKm?.let { "$it km" }).joinToString(" · "), fontSize = 12.sp, color = Color(0xFF6B7280), maxLines = 1)
                            }
                            Text(rupees(l.price, l.period), fontWeight = FontWeight.ExtraBold, color = MarketGreen)
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ seller dashboard + boost

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketDashboardScreen(sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit, onRequireLogin: () -> Unit) {
    val userId by sessionManager.userId.collectAsState()
    val city by sessionManager.selectedCity.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var stats by remember { mutableStateOf<List<MarketStat>>(emptyList()) }
    var settings by remember { mutableStateOf<MarketSettings?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    var boostFor by remember { mutableStateOf<MarketStat?>(null) }
    var busy by remember { mutableStateOf(false) }
    var paying by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(userId, reload) {
        if (userId == null) { onRequireLogin(); return@LaunchedEffect }
        loading = true
        city?.id?.let { settings = MarketRepository.settings(it).getOrNull() }
        MarketRepository.sellerStats().onSuccess { stats = it }.onFailure { error = it.message }
        loading = false
    }

    LaunchedEffect(Unit) {
        RazorpayPaymentManager.paymentResult.collectLatest { result ->
            val cur = paying ?: return@collectLatest
            paying = null
            when (result) {
                is RazorpayPaymentResult.Error -> { MarketRepository.syncBoost(cur.first); error = "Payment not completed. You can try again." }
                is RazorpayPaymentResult.Success -> {
                    busy = true
                    val pid = result.paymentData?.paymentId ?: result.razorpayPaymentId ?: ""
                    val oid = result.paymentData?.orderId?.takeIf { it.isNotBlank() } ?: cur.second
                    val sig = result.paymentData?.signature ?: result.paymentData?.data?.optString("razorpay_signature").orEmpty()
                    val ok = pid.isNotBlank() && MarketRepository.verifyBoost(cur.first, oid, pid, sig).isSuccess
                    if (!ok) MarketRepository.syncBoost(cur.first)
                    busy = false
                    if (ok) { message = "Done! Your post is featured now."; error = null; reload++ }
                    else error = "We are confirming your payment. Check again in a minute."
                }
            }
        }
    }

    fun startBoost(s: MarketStat) {
        busy = true
        scope.launch {
            MarketRepository.createBoostOrder(s.listingId).onSuccess { po ->
                paying = s.listingId to po.razorpayOrderId
                val activity = context as? Activity
                val res = if (activity == null) Result.failure(Exception("Cannot open the payment screen"))
                else RazorpayPaymentManager.startUpiCheckout(
                    activity = activity, keyId = po.keyId, amountInPaise = po.amountPaise, currency = po.currency,
                    razorpayOrderId = po.razorpayOrderId, orderNumber = "Sndmart Boost",
                    userPhone = sessionManager.userPhone.value, userEmail = sessionManager.userEmail.value,
                )
                if (res.isFailure) { paying = null; error = res.exceptionOrNull()?.message ?: "Could not open the payment screen" }
            }.onFailure { error = it.message }
            busy = false
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("My dashboard") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
        containerColor = Color(0xFFF5F5F8),
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { message?.let { Notice(it, error = false) }; error?.let { Notice(it) } }
            if (!loading && stats.isNotEmpty()) item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryBox("Views (7 days)", stats.sumOf { it.views7d }.toString(), Modifier.weight(1f))
                    SummaryBox("Saved by", stats.sumOf { it.favourites }.toString(), Modifier.weight(1f))
                    SummaryBox("Offers", stats.sumOf { it.offers }.toString(), Modifier.weight(1f))
                }
            }
            if (loading) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else if (stats.isEmpty()) item { Text("You have no posts yet. Post one and see how many people look at it here.", color = Color(0xFF6B7280)) }
            items(stats, key = { it.listingId }) { s ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(s.title, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onOpenListing(s.listingId) })
                        Text(
                            rupees(s.price) + " · " + when (s.status) { "live" -> "Live"; "pending_review" -> "Waiting for check"; "sold" -> "Sold"; "hidden" -> "Hidden"; else -> s.status } + if (s.featured) " · ⭐ Featured" else "",
                            fontSize = 12.sp, color = Color(0xFF6B7280),
                        )
                        Text("👁 ${s.viewsTotal} views (${s.views7d} this week)   ♥ ${s.favourites} saved   💬 ${s.offers} offers" + if (s.offersPending > 0) " (${s.offersPending} waiting)" else "", fontSize = 13.sp)
                        if (s.status == "live" && settings?.boostEnabled == true) {
                            OutlinedButton(enabled = !busy, onClick = { boostFor = s }) {
                                Text(if (s.featured) "⭐ Boost again" else "⭐ Boost this post", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
    boostFor?.let { s ->
        val st = settings
        AlertDialog(
            onDismissRequest = { boostFor = null },
            title = { Text("Boost this post") },
            text = { Text("Your post shows at the top of the Marketplace for ${st?.boostDays ?: 7} days, with a ⭐ Featured tag. Fee: ${rupees(st?.boostPrice ?: 0.0)}. Boost does not change the safety checks.") },
            confirmButton = { Button(onClick = { boostFor = null; startBoost(s) }) { Text("Pay ${rupees(st?.boostPrice ?: 0.0)}") } },
            dismissButton = { TextButton(onClick = { boostFor = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SummaryBox(label: String, value: String, modifier: Modifier) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = modifier) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontWeight = FontWeight.Black, fontSize = 22.sp, color = FxPurple)
            Text(label, fontSize = 11.sp, color = Color(0xFF6B7280))
        }
    }
}

// ------------------------------------------------------------------------------------------------ small dialogs

private val SELLER_REPORT_REASONS = listOf(
    "scam" to "Asked me for money or advance", "fake" to "Fake or not real seller", "abusive" to "Rude or abusive",
    "wrong_info" to "Posts wrong information", "other" to "Other",
)

@Composable
internal fun SellerReportDialog(busy: Boolean, onDismiss: () -> Unit, onSend: (String, String?) -> Unit) {
    var reason by remember { mutableStateOf("scam") }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report this seller") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SELLER_REPORT_REASONS.forEach { (k, label) ->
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

@Composable
internal fun RateDialog(busy: Boolean, onDismiss: () -> Unit, onSend: (Int, String?) -> Unit) {
    var stars by remember { mutableStateOf(5) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate this seller") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    (1..5).forEach { n ->
                        Text(if (n <= stars) "★" else "☆", fontSize = 34.sp, color = Color(0xFFF59E0B), modifier = Modifier.clickable { stars = n })
                    }
                }
                OutlinedTextField(note, { if (it.length <= 300) note = it }, label = { Text("Comment (optional)") }, minLines = 2)
            }
        },
        confirmButton = { Button(enabled = !busy, onClick = { onSend(stars, note) }) { Text("Submit") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
