package com.example.ui.screens.market

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.example.util.RazorpayPaymentManager
import com.example.util.RazorpayPaymentResult
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BadgeRow(badges: List<String>) {
    if (badges.isEmpty()) return
    // FlowRow: if three badges do not fit on one line, the last one moves down instead of breaking its words.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        badges.mapNotNull { BADGE_TEXT[it] }.take(3).forEach {
            Surface(shape = RoundedCornerShape(6.dp), color = MarketGreenBg) {
                Text(it, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MarketGreen, maxLines = 1, softWrap = false, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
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
private fun ListingCard(
    l: MarketListing, fav: Boolean = false, compared: Boolean? = null,
    onFav: (() -> Unit)? = null, onCompare: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val temp = remember(l) { trustTemperature(l) }
    Card(
        onClick = onClick, shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(3.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth().height(170.dp).background(Brush.linearGradient(listOf(Color(0xFFE9E5FF), Color(0xFFF4F1FF))))) {
            if (l.coverUrl != null) AsyncImage(l.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0x99000000)))))
            Column(Modifier.align(Alignment.TopStart).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (l.sellerVerified) RadarVerifiedTag()
                if (l.featured) Surface(color = FxGold, shape = RoundedCornerShape(50)) {
                    Text("⭐ Featured", fontSize = 11.sp, fontWeight = FontWeight.Black, color = Color(0xFF3B2300), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            if (onFav != null) HeartButton(fav, onFav, Modifier.align(Alignment.BottomEnd), light = true)
            l.distanceKm?.let {
                Surface(color = Color(0xE6FFFFFF), shape = RoundedCornerShape(50), modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)) {
                    Text("📍 $it km", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                }
            }
            if (l.hasVideo) VideoPlayBadge(Modifier.align(Alignment.Center))
            Text(
                rupees(l.price, l.period), color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            )
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(l.title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, maxLines = 2, color = Color(0xFF111827))
            Text(
                listOfNotNull(l.locality, l.categoryName.takeIf { it.isNotBlank() }).joinToString(" · "),
                fontSize = 12.sp, color = Color(0xFF6B7280), maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (l.sellerName ?: "Seller") + if (l.sellerVerified) " ✓" else "",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF374151), maxLines = 1, modifier = Modifier.weight(1f),
                )
                ratingText(l.rating, l.ratingCount)?.let { Text(it + "  ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309)) }
                TrustTempChip(temp)
            }
            BadgeRow(l.badges)
            if (onCompare != null && compared != null) FilterChip(selected = compared, onClick = onCompare, label = { Text(if (compared) "Added to compare" else "Compare") })
            GoldKeyUnlock(Modifier.fillMaxWidth(), onClick)
        }
    }
}

private data class MarketTile(val cat: MarketCategory, val title: String, val sub: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val glow: Color)
private val TILE_GLOWS = listOf(Color(0xFF38BDF8), Color(0xFFF97316), Color(0xFFEC4899), Color(0xFFFACC15))

/** Quick words under the two big tiles. They search the listing title, so they are easy to understand. */
private val QUICK_PROPERTY = listOf("1 BHK", "2 BHK", "3 BHK", "Shop")
private val QUICK_JOBS = listOf("Hotel", "Shop", "Driver", "Delivery")

/** Marketplace home: safety ticker, glass category tiles, listings with trust temperature, and the golden SELL orb. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onSell: () -> Unit,
    onOffers: () -> Unit,
    onSaved: () -> Unit = {},
    onMap: () -> Unit = {},
    onDashboard: () -> Unit = {},
    /** Opens the compare screen with "id~distance" entries (2 or 3 posts). */
    onCompare: (List<String>) -> Unit = {},
    onRequireLogin: () -> Unit = {},
) {
    val city by sessionManager.selectedCity.collectAsState()
    val userIdNow by sessionManager.userId.collectAsState()
    val favs = rememberFavorites(userIdNow != null)
    var compareIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var savedNote by remember { mutableStateOf<String?>(null) }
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
    // how many live posts each category has: a category with none is not shown to buyers
    var counts by remember { mutableStateOf<Map<String, Long>?>(null) }
    var showAll by remember { mutableStateOf(false) }

    LaunchedEffect(city?.id) {
        val id = city?.id ?: return@LaunchedEffect
        settings = MarketRepository.settings(id).getOrNull()
        counts = MarketRepository.categoryCounts(id)
        MarketRepository.categories().onSuccess { all -> cats = all.filter { it.parentId == null } }
        fix = currentFix(context)
    }
    val searchText = listOf(query.trim(), quick.orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
    LaunchedEffect(city?.id, settings?.enabled, catId, reload, fix, quick, cheapFirst, showAll) {
        val id = city?.id ?: return@LaunchedEffect
        if (settings?.enabled != true) { loading = false; return@LaunchedEffect }
        loading = true; error = null
        val sort = if (cheapFirst) "price_low" else if (fix != null) "nearest" else "newest"
        MarketRepository.nearby(id, fix?.lat, fix?.lng, 25.0, catId, searchText, sort, 0, if (showAll) 50 else 20)
            .onSuccess { items = it.first }
            .onFailure { error = it.message }
        loading = false
    }

    val property = cats.firstOrNull { it.name.contains("propert", ignoreCase = true) }
    val jobs = cats.firstOrNull { it.name.contains("job", ignoreCase = true) }
    val countMap = counts
    val tiles = cats.filter { countMap == null || (countMap[it.id] ?: 0L) > 0L }.mapIndexed { i, c ->
        when (c) {
            property -> MarketTile(c, "Property", "Houses & shops for rent", Icons.Default.Home, Color(0xFF22C55E))
            jobs -> MarketTile(c, "Jobs", "Work near you", Icons.Default.Work, Color(0xFFA855F7))
            else -> MarketTile(
                c, c.name, if (c.kind == "item") "Buy & sell" else "Near you",
                if (c.name.contains("bike", true) || c.name.contains("vehicle", true)) Icons.Default.TwoWheeler
                else if (c.name.contains("mobile", true)) Icons.Default.PhoneAndroid else Icons.Default.ShoppingBag,
                TILE_GLOWS[i % TILE_GLOWS.size],
            )
        }
    }.sortedBy { if (it.cat == property) 0 else if (it.cat == jobs) 1 else 2 }
    val quickWords = when (catId) { property?.id -> QUICK_PROPERTY; jobs?.id -> QUICK_JOBS; else -> emptyList() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Marketplace", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = { TextButton(onClick = onOffers) { Text("My offers", color = FxGold, fontWeight = FontWeight.Bold) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = FxNight, titleContentColor = Color.White, navigationIconContentColor = Color.White),
            )
        },
        bottomBar = {
            if (settings?.enabled == true) SellDock(
                onSell,
                left = { Text("Rent · Jobs", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                right = { TextButton(onClick = onOffers) { Text("My offers", color = FxGold, fontSize = 12.sp, fontWeight = FontWeight.Bold) } },
            )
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
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { MarketBanner(settings?.bannerTitle, settings?.bannerSubtitle, city?.name, Modifier.padding(horizontal = 12.dp)) }
            item { SafetyShieldTicker(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) }
            item {
                GlassStage(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Text("Buy · Rent · Hire in ${city?.name ?: "your city"}", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true, shape = RoundedCornerShape(28.dp),
                        placeholder = { Text("Search a house or a job", color = Color.White.copy(alpha = 0.7f)) },
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.White) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.White.copy(alpha = 0.18f), unfocusedContainerColor = Color.White.copy(alpha = 0.12f),
                            focusedBorderColor = FxNeon, unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                            focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = FxNeon,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { reload++ }),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    )
                    tiles.chunked(2).forEachIndexed { row, pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            pair.forEachIndexed { i, t ->
                                GlassTile(
                                    t.title, t.sub, t.icon, t.glow, catId == t.cat.id, t.cat.imageUrl, phase = (row * 2 + i) * 0.27f,
                                    modifier = Modifier.weight(1f),
                                ) { catId = if (catId == t.cat.id) null else t.cat.id; quick = null }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
            if (quickWords.isNotEmpty()) item {
                LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickWords) { w -> FilterChip(selected = quick == w, onClick = { quick = if (quick == w) null else w }, label = { Text(w) }) }
                }
            }
            val filtering = catId != null || searchText.isNotBlank()
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { if (userIdNow == null) onRequireLogin() else onSaved() }, label = { Text("♥ Saved") })
                    AssistChip(onClick = onMap, label = { Text("📍 City map") })
                    AssistChip(onClick = { if (userIdNow == null) onRequireLogin() else onDashboard() }, label = { Text("📊 My dashboard") })
                    if (filtering) AssistChip(
                        onClick = {
                            if (userIdNow == null) onRequireLogin() else scope.launch {
                                val cid = city?.id ?: return@launch
                                MarketRepository.saveSearch(cid, catId, searchText, null, listOfNotNull(cats.firstOrNull { it.id == catId }?.name, searchText.takeIf { it.isNotBlank() }).joinToString(" · "))
                                    .onSuccess { savedNote = "Done. We will notify you when a new post matches." }
                                    .onFailure { savedNote = if (it.message?.contains("SAVED_LIMIT") == true) "You can keep 10 alerts. Remove one in Saved." else it.message }
                            }
                        },
                        label = { Text("🔔 Alert me") },
                    )
                    if (compareIds.size >= 2) AssistChip(
                        onClick = { onCompare(compareIds.map { id -> id + "~" + (items.firstOrNull { it.id == id }?.distanceKm ?: "") }) },
                        label = { Text("⚖ Compare (${compareIds.size})", fontWeight = FontWeight.Bold) },
                    )
                }
            }
            savedNote?.let { n -> item { Box(Modifier.padding(horizontal = 12.dp)) { Notice(n, error = false) } } }
            val top = items.sortedWith(compareByDescending<MarketListing> { trustTemperature(it).value }.thenBy { it.distanceKm ?: 1e9 }).take(8)
            val showTop = !filtering && !showAll && items.isNotEmpty() && !loading
            if (showTop) {
                item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Today's top posts", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { showAll = true }) { Text("View all", fontWeight = FontWeight.Bold, color = FxPurple) }
                    }
                }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(top, key = { it.id }) { l -> TopPostCard(l) { onOpenListing(l.id) } }
                    }
                }
                item { SellSplashStrip(onSell, Modifier.padding(horizontal = 12.dp)) }
            }
            val rest = if (showTop) items.filter { l -> top.none { it.id == l.id } } else items
            if (!showTop || rest.isNotEmpty()) item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (showAll) "All posts" else if (filtering) "Results" else if (fix != null) "Near you" else "Latest",
                        fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f),
                    )
                    if (showAll) TextButton(onClick = { showAll = false }) { Text("Back") }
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
                else -> items(rest, key = { it.id }) { l ->
                    Box(Modifier.padding(horizontal = 12.dp)) {
                        ListingCard(
                            l, fav = favs.has(l.id), compared = l.id in compareIds,
                            onFav = { if (userIdNow == null) onRequireLogin() else favs.toggle(l.id) },
                            onCompare = { compareIds = if (l.id in compareIds) compareIds - l.id else if (compareIds.size < 3) compareIds + l.id else compareIds },
                        ) { onOpenListing(l.id) }
                    }
                }
            }
        }
    }
}

/** Compact card for the "Today's top posts" row. */
@Composable
private fun TopPostCard(l: MarketListing, onClick: () -> Unit) {
    val temp = remember(l) { trustTemperature(l) }
    Card(
        onClick = onClick, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(3.dp), modifier = Modifier.width(240.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.linearGradient(listOf(Color(0xFFE9E5FF), Color(0xFFF4F1FF))))) {
            if (l.coverUrl != null) AsyncImage(l.coverUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color(0x99000000)))))
            if (l.sellerVerified) RadarVerifiedTag(Modifier.align(Alignment.TopStart).padding(8.dp))
            l.distanceKm?.let {
                Surface(color = Color(0xE6FFFFFF), shape = RoundedCornerShape(50), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Text("📍 $it km", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111827), modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                }
            }
            if (l.hasVideo) VideoPlayBadge(Modifier.align(Alignment.Center))
            Text(rupees(l.price, l.period), color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.align(Alignment.BottomStart).padding(10.dp))
        }
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(l.title, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, color = Color(0xFF111827))
            Text(listOfNotNull(l.locality, l.categoryName.takeIf { it.isNotBlank() }).joinToString(" · "), fontSize = 11.sp, color = Color(0xFF6B7280), maxLines = 1)
            TrustTempChip(temp)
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
    /** Draws the map for the item's location (the app passes its normal map; screenshot tests pass nothing). */
    mapSlot: @Composable (lat: Double, lng: Double) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val userId by sessionManager.userId.collectAsState()
    var showSafety by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<MarketDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var showOffer by remember { mutableStateOf(false) }
    var showReport by remember { mutableStateOf(false) }
    var showVideo by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val favs = rememberFavorites(userId != null)
    var showSellerReport by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    var translated by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var showTranslated by remember { mutableStateOf(false) }

    LaunchedEffect(listingId) {
        MarketRepository.detail(listingId).onSuccess { detail = it }.onFailure { error = it.message }
        MarketRepository.trackView(listingId, deviceHash(context))
    }
    val d = detail
    val mine = d != null && d.sellerId == userId

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Listing", fontWeight = FontWeight.ExtraBold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                actions = {
                    if (d != null) {
                        IconButton(onClick = { shareListing(context, d.listing.id, d.listing.title, d.listing.price, d.listing.period) }) { Icon(Icons.Default.Share, "Share", tint = Color.White) }
                        if (!mine) HeartButton(favs.has(d.listing.id), { if (userId == null) onRequireLogin() else favs.toggle(d.listing.id) { error = it } }, light = true)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = FxNight, titleContentColor = Color.White, navigationIconContentColor = Color.White),
            )
        },
        bottomBar = {
            if (d != null && !mine && d.listing.status == "live") Surface(color = FxNight, shadowElevation = 8.dp) {
                Button(
                    onClick = { if (userId == null) onRequireLogin() else showSafety = true },
                    colors = ButtonDefaults.buttonColors(containerColor = FxGold, contentColor = Color(0xFF3B2300)),
                    modifier = Modifier.fillMaxWidth().padding(12.dp).height(50.dp).navigationBarsPadding(),
                ) { Text("🔑  Make an offer", fontWeight = FontWeight.Black, fontSize = 16.sp) }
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
            val temp = remember(d) { trustTemperature(d.listing.copy(badges = d.badges, hasVideo = d.videoUrl != null)) }
            Box {
                if (d.photos.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(d.photos) { u -> AsyncImage(u, null, contentScale = ContentScale.Crop, modifier = Modifier.height(240.dp).width(320.dp).clip(RoundedCornerShape(18.dp))) }
                } else Box(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFE9E5FF)))
                if (d.listing.sellerVerified) RadarVerifiedTag(Modifier.align(Alignment.TopStart).padding(10.dp))
            }
            if (d.videoUrl != null) {
                if (showVideo) VideoBox(d.videoUrl) else Surface(
                    onClick = { showVideo = true }, shape = RoundedCornerShape(14.dp), color = FxNight, modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        VideoPlayBadge()
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Watch the seller's video", color = Color.White, fontWeight = FontWeight.ExtraBold)
                            Text("See the real place before you go", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        }
                    }
                }
            }
            if (d.listing.featured) Surface(color = FxGold, shape = RoundedCornerShape(50)) {
                Text("⭐ Featured", fontSize = 12.sp, fontWeight = FontWeight.Black, color = Color(0xFF3B2300), modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
            }
            Text(if (showTranslated) translated?.first ?: d.listing.title else d.listing.title, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(rupees(d.listing.price, d.listing.period), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = MarketGreen)
            if (d.deposit != null && d.deposit > 0) Text("Deposit: ${rupees(d.deposit)}", fontSize = 14.sp)
            Text(listOfNotNull(d.listing.categoryName, d.listing.locality, d.listing.condition?.replace('_', ' ')).joinToString(" · "), color = Color(0xFF6B7280), fontSize = 13.sp)
            TrustTempChip(temp)
            BadgeRow(d.badges)
            if (!mine && d.listing.status == "live") GoldKeyUnlock(Modifier.fillMaxWidth()) { if (userId == null) onRequireLogin() else showSafety = true }
            if (d.listing.needsConfirmation) Notice("The seller has not confirmed lately that this is still available. Ask before you go.", error = false)
            d.description?.let { Text(if (showTranslated) translated?.second ?: it else it, fontSize = 15.sp) }
            TextButton(
                enabled = !busy,
                onClick = {
                    if (translated != null) { showTranslated = !showTranslated; return@TextButton }
                    busy = true
                    scope.launch {
                        MarketRepository.translate(d.listing.title, d.description, if (isKannada(d.listing.title + d.description.orEmpty())) "en" else "kn")
                            .onSuccess { translated = it; showTranslated = true; error = null }
                            .onFailure { error = it.message }
                        busy = false
                    }
                },
            ) { Text(if (showTranslated) "Show original" else if (isKannada(d.listing.title + d.description.orEmpty())) "🌐 Translate to English" else "🌐 ಕನ್ನಡದಲ್ಲಿ ನೋಡಿ (Kannada)") }
            if (d.attributes.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    d.attributes.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(k.replace('_', ' ').replaceFirstChar { it.uppercase() }, color = Color(0xFF6B7280), fontSize = 13.sp)
                            Text(v, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (!d.lat.isNaN() && !d.lng.isNaN() && d.lat != 0.0) Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("📍 Where is it", fontWeight = FontWeight.Bold)
                    Text(d.listing.locality ?: "Near the pin on the map", fontSize = 13.sp, color = Color(0xFF4B5563))
                    Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFFE5E7EB))) { mapSlot(d.lat, d.lng) }
                    OutlinedButton(
                        onClick = {
                            val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${d.lat},${d.lng}?q=${d.lat},${d.lng}(${Uri.encode(d.listing.title)})")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(i) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open in Maps") }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Seller", fontWeight = FontWeight.Bold)
                    Text((d.listing.sellerName ?: "Seller") + if (d.listing.sellerVerified) "  ✓ Verified by Sndmart" else "")
                    Text(ratingText(d.sellerRating, d.sellerRatingCount)?.let { "$it from buyers" } ?: "No ratings yet", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFB45309))
                    Text("🔒 The seller's WhatsApp number is hidden. It opens only after the seller accepts your offer.", fontSize = 12.sp, color = Color(0xFF6B7280))
                    Text("Never pay any advance before you see the place and meet the seller. Sndmart never asks for OTP or UPI PIN.", fontSize = 12.sp, color = Color(0xFFB45309), fontWeight = FontWeight.SemiBold)
                }
            }
            if (d.history.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showReport = true }) { Text("Report listing", color = Color(0xFFB3261E)) }
                    TextButton(onClick = { showSellerReport = true }) { Text("Report seller", color = Color(0xFFB3261E)) }
                    TextButton(onClick = { confirmBlock = true }) { Text("Block seller", color = Color(0xFF6B7280)) }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showSafety && d != null) SafetyDialog(
        intro = "Your offer goes to the seller. If they accept, you can open their WhatsApp. Please read this first.",
        confirmLabel = "I agree, make an offer", fee = null,
        onAgree = { showSafety = false; showOffer = true }, onDismiss = { showSafety = false },
    )
    if (showOffer && d != null) OfferDialog(d.listing.price, busy, onDismiss = { showOffer = false }) { amount, msg ->
        busy = true
        scope.launch {
            MarketRepository.makeOffer(d.listing.id, amount, msg)
                .onSuccess { info = "Offer sent. You will see the answer in My offers."; error = null; showOffer = false }
                .onFailure { error = it.message; showOffer = false }
            busy = false
        }
    }
    if (showSellerReport && d != null) SellerReportDialog(busy, onDismiss = { showSellerReport = false }) { reason, note ->
        busy = true
        scope.launch {
            MarketRepository.reportSeller(d.sellerId, reason, note)
                .onSuccess { info = "Thank you. We will look at this seller."; error = null }
                .onFailure { error = it.message }
            showSellerReport = false; busy = false
        }
    }
    if (confirmBlock && d != null) AlertDialog(
        onDismissRequest = { confirmBlock = false },
        title = { Text("Block this seller?") },
        text = { Text("You will not see this seller's posts any more, and they cannot send you offers. You can undo this later.") },
        confirmButton = {
            Button(onClick = {
                confirmBlock = false
                scope.launch {
                    MarketRepository.blockSeller(d.sellerId).onSuccess { info = "Seller blocked."; error = null; onBack() }.onFailure { error = it.message }
                }
            }) { Text("Block") }
        },
        dismissButton = { TextButton(onClick = { confirmBlock = false }) { Text("Cancel") } },
    )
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
    val context = LocalContext.current
    var offers by remember { mutableStateOf<List<MarketOffer>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var counterFor by remember { mutableStateOf<MarketOffer?>(null) }
    var reload by remember { mutableStateOf(0) }
    // offer id -> the number once it was opened
    var numbers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    // the offer that waits for the buyer to read the safety words (and the fee, if the City Admin switched it on)
    var safetyFor by remember { mutableStateOf<Pair<MarketOffer, MarketUnlock>?>(null) }
    var payBusy by remember { mutableStateOf(false) }
    var rateFor by remember { mutableStateOf<MarketOffer?>(null) }
    // the offer being paid in Razorpay right now (offer id, Razorpay order id)
    var paying by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(userId, reload) {
        val u = userId ?: run { onRequireLogin(); return@LaunchedEffect }
        loading = true
        MarketRepository.myOffers(u).onSuccess { offers = it }.onFailure { error = it.message }
        loading = false
    }
    fun run(block: suspend () -> Result<*>, ok: String) = scope.launch {
        block().onSuccess { message = ok; error = null; reload++ }.onFailure { error = it.message }
    }

    /** Gets the number from the server and opens WhatsApp with a first message. */
    fun reveal(o: MarketOffer) {
        scope.launch {
            MarketRepository.contact(o.id).onSuccess { c ->
                val number = (c.second ?: c.first)?.filter(Char::isDigit).orEmpty()
                if (number.isBlank()) { error = "The number is not available."; return@onSuccess }
                numbers = numbers + (o.id to number)
                error = null
                val full = if (number.length == 10) "91$number" else number
                val text = "Hi, I saw your listing \"${o.listingTitle}\" on Sndmart."
                val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$full?text=${Uri.encode(text)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(i) }
            }.onFailure { error = it.message }
        }
    }

    // Razorpay tells us how the payment went
    LaunchedEffect(Unit) {
        RazorpayPaymentManager.paymentResult.collectLatest { result ->
            val cur = paying ?: return@collectLatest
            paying = null
            val offer = offers.firstOrNull { it.id == cur.first } ?: return@collectLatest
            when (result) {
                is RazorpayPaymentResult.Error -> {
                    // the payment may still have gone through in the UPI app: the server checks with Razorpay
                    MarketRepository.syncUnlock(offer.id)
                    error = "Payment not completed. You can try again."
                }
                is RazorpayPaymentResult.Success -> {
                    payBusy = true
                    val pid = result.paymentData?.paymentId ?: result.razorpayPaymentId ?: ""
                    val oid = result.paymentData?.orderId?.takeIf { it.isNotBlank() } ?: cur.second
                    val sig = result.paymentData?.signature ?: result.paymentData?.data?.optString("razorpay_signature").orEmpty()
                    val ok = pid.isNotBlank() && MarketRepository.verifyUnlock(offer.id, oid, pid, sig).isSuccess
                    if (!ok) MarketRepository.syncUnlock(offer.id)
                    payBusy = false
                    if (ok) { message = "Payment received."; reveal(offer) }
                    else error = "We are confirming your payment. Tap the WhatsApp button again in a minute."
                }
            }
        }
    }

    fun startPay(o: MarketOffer) {
        payBusy = true
        scope.launch {
            MarketRepository.createUnlockOrder(o.id).onSuccess { po ->
                paying = o.id to po.razorpayOrderId
                val activity = context as? Activity
                val res = if (activity == null) Result.failure(Exception("Cannot open the payment screen"))
                else RazorpayPaymentManager.startUpiCheckout(
                    activity = activity, keyId = po.keyId, amountInPaise = po.amountPaise, currency = po.currency,
                    razorpayOrderId = po.razorpayOrderId, orderNumber = "Sndmart Marketplace",
                    userPhone = sessionManager.userPhone.value, userEmail = sessionManager.userEmail.value,
                )
                if (res.isFailure) { paying = null; error = res.exceptionOrNull()?.message ?: "Could not open the payment screen" }
            }.onFailure { error = it.message }
            payBusy = false
        }
    }

    /** Step 1: ask the server if a fee applies, then show the safety words. */
    fun begin(o: MarketOffer) {
        scope.launch {
            MarketRepository.unlockInfo(o.id).onSuccess { safetyFor = o to it; error = null }.onFailure { error = it.message }
        }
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
                            Button(onClick = { run({ MarketRepository.respondOffer(o.id, "accept") }, "Offer accepted. The buyer can now open your WhatsApp.") }, colors = ButtonDefaults.buttonColors(containerColor = MarketGreen)) { Text("Accept") }
                            OutlinedButton(onClick = { run({ MarketRepository.respondOffer(o.id, "reject") }, "Offer rejected.") }) { Text("Reject") }
                            if (o.sellerSide) OutlinedButton(onClick = { counterFor = o }) { Text("Counter") }
                        }
                        if (o.status == "pending" && o.isMine) OutlinedButton(onClick = { run({ MarketRepository.withdrawOffer(o.id) }, "Offer withdrawn.") }) { Text("Withdraw") }
                        if (o.status == "accepted") {
                            val shown = numbers[o.id]
                            Button(
                                enabled = !payBusy,
                                onClick = { begin(o) },
                                colors = ButtonDefaults.buttonColors(containerColor = MarketGreen),
                            ) { Text(if (payBusy) "Please wait..." else if (o.sellerSide) "💬 WhatsApp the buyer" else "💬 WhatsApp the seller", fontWeight = FontWeight.Bold) }
                            if (shown != null) Text("Number: $shown", fontWeight = FontWeight.Bold)
                            if (!o.sellerSide) TextButton(onClick = { rateFor = o }) { Text("★ Rate this seller") }
                        }
                    }
                }
            }
        }
    }
    safetyFor?.let { (o, info) ->
        val fee = if (info.required && !info.paid) info.amount else null
        SafetyDialog(
            intro = if (o.sellerSide) "Before you talk to the buyer, please read this." else "The seller accepted your offer. Before you talk to the seller, please read this.",
            confirmLabel = if (fee != null) "I agree, pay ${rupees(fee)}" else "I agree, open WhatsApp",
            fee = fee,
            onAgree = { safetyFor = null; if (fee != null) startPay(o) else reveal(o) },
            onDismiss = { safetyFor = null },
        )
    }
    rateFor?.let { o ->
        RateDialog(payBusy, onDismiss = { rateFor = null }) { stars, note ->
            rateFor = null
            scope.launch {
                MarketRepository.rateSeller(o.id, stars, note).onSuccess { message = "Thank you for rating."; error = null }.onFailure { error = it.message }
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
