package com.example.ui.screens.market

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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

internal fun ratingText(avg: Double?, count: Int): String? =
    if (avg == null || count <= 0) null else "★ ${"%.1f".format(avg)} ($count)"

internal fun shareListing(context: Context, id: String, title: String, price: Double, period: String) {
    val text = "$title · ${rupees(price, period)}\nSee it on Sndmart: https://sndmart.in/market/$id"
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(send, "Share this post").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Is this text Kannada? Then the translate button gives English, otherwise Kannada. */
internal fun isKannada(s: String) = s.any { it in '\u0C80'..'\u0CFF' }

/** Small photo + text row used on Saved, Map and Dashboard. */
@Composable
private fun PostRow(
    title: String, imageUrl: String?, icon: ImageVector, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null,
    middle: @Composable ColumnScope.() -> Unit, end: @Composable RowScope.() -> Unit = {},
) {
    MkCard(modifier, padding = 10.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ListingImage(imageUrl, null, icon, Modifier.size(72.dp).clip(MkShape.Md))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MkType.Label, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                middle()
            }
            end()
        }
    }
}

// ------------------------------------------------------------------------------------------------ saved posts + saved searches

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketSavedScreen(
    sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit, onRequireLogin: () -> Unit,
    onTab: ((MarketTab) -> Unit)? = null,
) = MarketTheme {
    val userId by sessionManager.userId.collectAsState()
    val scope = rememberCoroutineScope()
    var posts by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var searches by remember { mutableStateOf<List<MarketSaved>>(emptyList()) }
    var blocked by remember { mutableStateOf<List<MarketBlocked>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    LaunchedEffect(userId, reload) {
        if (userId == null) { onRequireLogin(); return@LaunchedEffect }
        MarketRepository.favorites().onSuccess { posts = it }.onFailure { error = it.message }
        MarketRepository.savedSearches().onSuccess { searches = it }
        MarketRepository.myBlocks().onSuccess { blocked = it }
        loading = false
    }
    Scaffold(
        topBar = { MkTopBar("Saved", onBack) },
        bottomBar = { if (onTab != null) MarketBottomBar(MarketTab.Saved, onTab) },
        containerColor = Mk.Canvas,
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(MkGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            error?.let { item("err") { MkNotice(it, Tone.Danger, action = "Try again", onAction = { error = null; reload++ }) } }
            item("searchHead") { MkSectionHeader("Alerts", sub = "We tell you when a new post matches") }
            if (!loading && searches.isEmpty()) item("searchEmpty") {
                MkCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NotificationsNone, null, tint = Mk.Ink2, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Search on the Marketplace home and tap \"Alert me\". We will send a notification when a new post matches.", style = MkType.BodySm, color = Mk.Ink2)
                    }
                }
            }
            items(searches, key = { it.id }) { s ->
                MkCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Mk.BrandSoft), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.NotificationsActive, null, tint = Mk.BrandDeep, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.label, style = MkType.Label, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                listOfNotNull(s.query?.let { "\"$it\"" }, s.maxPrice?.let { "up to ${rupees(it)}" }).joinToString(" · ").ifBlank { "Any new post" },
                                style = MkType.Caption, color = Mk.Ink3,
                            )
                        }
                        IconButton(onClick = { scope.launch { MarketRepository.deleteSavedSearch(s.id); reload++ } }) {
                            Icon(Icons.Rounded.Close, "Remove alert", tint = Mk.Ink2)
                        }
                    }
                }
            }
            item("postHead") { MkSectionHeader("Saved posts", Modifier.padding(top = 12.dp), sub = if (posts.isNotEmpty()) "${posts.size} saved" else null) }
            if (loading) items(2, key = { "sk$it" }) { Box(Modifier.fillMaxWidth().height(92.dp).skeleton(MkShape.Lg)) }
            else if (posts.isEmpty()) item("postEmpty") { MkEmptyState(Icons.Outlined.FavoriteBorder, "No saved posts", "Tap the heart on a post to keep it here.") }
            items(posts, key = { it.id }) { l ->
                PostRow(
                    l.title, l.coverUrl, categoryIcon(l.categoryName), onClick = { onOpenListing(l.id) },
                    middle = {
                        PriceText(l.price, l.period, style = MkType.Title)
                        if (l.status != "live") MkTag(if (l.status == "sold") "Sold" else "Not available now", Tone.Warn)
                        else if (!l.locality.isNullOrBlank()) Text(l.locality, style = MkType.Caption, color = Mk.Ink3)
                    },
                    end = { HeartButton(true, { scope.launch { MarketRepository.removeFavorite(l.id); reload++ } }) },
                )
            }
            // sellers you blocked: their posts are hidden and they cannot send you offers; undo here
            if (blocked.isNotEmpty()) {
                item("blockHead") { MkSectionHeader("Blocked sellers", Modifier.padding(top = 12.dp), sub = "Their posts are hidden from you") }
                items(blocked, key = { "b" + it.id }) { b ->
                    MkCard(padding = 12.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            MkAvatar(b.name, 36.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(b.name, style = MkType.Label, color = Mk.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            MkTextButton("Unblock", { scope.launch { MarketRepository.unblockSeller(b.id).onFailure { error = it.message }; reload++ } })
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ compare

/** 2 or 3 posts side by side, in one table so every row lines up. The best price and the nearest are marked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketCompareScreen(ids: List<String>, distances: Map<String, Double>, onBack: () -> Unit, onOpenListing: (String) -> Unit) = MarketTheme {
    var rows by remember { mutableStateOf<List<MarketDetail>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(ids) {
        rows = ids.take(3).mapNotNull { id -> MarketRepository.detail(id).onFailure { error = it.message }.getOrNull() }
    }
    Scaffold(topBar = { MkTopBar("Compare", onBack, subtitle = rows?.let { "${it.size} posts" }) }, containerColor = Mk.Canvas) { pad ->
        val r = rows
        if (r == null) {
            Row(Modifier.padding(pad).padding(MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(2) { Box(Modifier.weight(1f).height(320.dp).skeleton(MkShape.Lg)) }
            }
        } else Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            error?.let { MkNotice(it, Tone.Danger) }
            if (r.isEmpty()) MkEmptyState(Icons.Outlined.CompareArrows, "Nothing to compare", "These posts are not available any more.")
            else CompareTable(r, distances, onOpenListing)
        }
    }
}

@Composable
private fun CompareTable(r: List<MarketDetail>, distances: Map<String, Double>, onOpenListing: (String) -> Unit) {
    val cheapest = r.minOfOrNull { it.listing.price }
    val nearest = r.mapNotNull { d -> distances[d.listing.id]?.let { d.listing.id to it } }.minByOrNull { it.second }?.first
    MkCard(padding = 12.dp) {
        // header: photo, title, price, best tags
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            r.forEach { d ->
                val l = d.listing
                Column(Modifier.weight(1f).clip(MkShape.Md).clickable(role = Role.Button, onClickLabel = "Open post") { onOpenListing(l.id) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ListingImage(d.photos.firstOrNull(), null, categoryIcon(l.categoryName), Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(MkShape.Md))
                    Text(l.title, style = MkType.Label, color = Mk.Ink, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(rupees(l.price, l.period), style = MkType.Title, color = if (l.price == cheapest && r.size > 1) Mk.Brand else Mk.Ink)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.heightIn(min = 46.dp)) {
                        if (l.price == cheapest && r.size > 1) MkTag("Lowest price", Tone.Brand)
                        if (l.id == nearest && r.size > 1) MkTag("Nearest", Tone.Info)
                    }
                }
            }
        }
        val temps = r.map { trustTemperature(it.listing.copy(badges = it.badges, hasVideo = it.videoUrl != null)) }
        val lines = buildList {
            add("Deposit" to r.map { d -> d.deposit?.takeIf { it > 0 }?.let { rupees(it) } ?: "—" })
            add("Distance" to r.map { d -> distances[d.listing.id]?.let { "$it km" } ?: "—" })
            add("Place" to r.map { it.listing.locality ?: "—" })
            if (r.any { it.listing.condition != null }) add("Condition" to r.map { it.listing.condition?.replace('_', ' ') ?: "—" })
            add("Seller" to r.map { (it.listing.sellerName ?: "Seller") + if (it.listing.sellerVerified) " ✓" else "" })
            add("Rating" to r.map { ratingText(it.sellerRating, it.sellerRatingCount) ?: "New" })
            add("Trust" to temps.map { "${it.value}° ${it.label}" })
            add("Video" to r.map { if (it.videoUrl != null) "Yes" else "No" })
            r.flatMap { it.attributes.keys }.distinct().take(12).forEach { k ->
                add((r.firstNotNullOfOrNull { it.attrLabels[k] } ?: attrLabel(k)) to r.map { d -> d.attributes[k]?.let { attrValue(k, it) } ?: "—" })
            }
        }
        lines.forEach { (label, values) ->
            MkDivider(Modifier.padding(vertical = 10.dp))
            Text(label, style = MkType.Caption, color = Mk.Ink3)
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                values.forEach { v -> Text(v, style = MkType.BodySm, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)) }
            }
        }
    }
    Text("Tap a photo to open the post and make an offer.", style = MkType.Caption, color = Mk.Ink3, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}


// ------------------------------------------------------------------------------------------------ live city map

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketMapScreen(
    sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit,
    /** Draws the map with these pins (the app passes its normal map; tests pass nothing). */
    mapSlot: @Composable (pins: List<MapPin>, centerLat: Double, centerLng: Double) -> Unit = { _, _, _ -> },
) = MarketTheme {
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
    Scaffold(topBar = { MkTopBar("City bazaar map", onBack, subtitle = city?.name) }, containerColor = Mk.Canvas) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Box(Modifier.fillMaxWidth().weight(0.55f).background(Mk.Sunken)) {
                val c = center
                val first = pins.firstOrNull()
                if (!loading) mapSlot(pins, c?.lat ?: first?.lat ?: 15.77, c?.lng ?: first?.lng ?: 76.76)
                else CircularProgressIndicator(Modifier.align(Alignment.Center), color = Mk.Brand)
            }
            Surface(color = Mk.Canvas, shape = MkShape.Sheet, modifier = Modifier.fillMaxWidth().weight(0.45f).offset(y = (-16).dp)) {
                Column {
                    Box(Modifier.padding(top = 8.dp).size(width = 36.dp, height = 4.dp).clip(MkShape.Pill).background(Mk.LineStrong).align(Alignment.CenterHorizontally))
                    Column(Modifier.padding(horizontal = MkGutter, vertical = 10.dp)) {
                        Text("${pins.size} posts on the map", style = MkType.H2, color = Mk.Ink)
                        Text("Tap a pin to see the price. Tap a row to open the post.", style = MkType.Caption, color = Mk.Ink3)
                    }
                    error?.let { MkNotice(it, Tone.Danger, Modifier.padding(horizontal = MkGutter)) }
                    LazyColumn(contentPadding = PaddingValues(start = MkGutter, end = MkGutter, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(items, key = { it.id }) { l ->
                            PostRow(
                                l.title, l.coverUrl, categoryIcon(l.categoryName), onClick = { onOpenListing(l.id) },
                                middle = {
                                    Text(listOfNotNull(l.locality, l.distanceKm?.let { "$it km" }).joinToString(" · "), style = MkType.Caption, color = Mk.Ink3, maxLines = 1)
                                    if (l.featured) MkTag("Featured", Tone.Gold, icon = Icons.Rounded.Star)
                                },
                                end = { Text(rupees(l.price, l.period), style = MkType.Label, color = Mk.Ink) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ seller dashboard + boost

private fun statusTag(s: String): Pair<String, Tone> = when (s) {
    "live" -> "Live" to Tone.Success
    "pending_review" -> "Being checked" to Tone.Warn
    "sold" -> "Sold" to Tone.Neutral
    "hidden" -> "Hidden" to Tone.Danger
    "rejected" -> "Rejected" to Tone.Danger
    "expired" -> "Expired" to Tone.Neutral
    "draft" -> "Not posted yet" to Tone.Neutral
    else -> s to Tone.Neutral
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MarketDashboardScreen(sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit, onRequireLogin: () -> Unit) = MarketTheme {
    val userId by sessionManager.userId.collectAsState()
    val city by sessionManager.selectedCity.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberHaptics()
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
                    if (ok) { haptics.confirm(); message = "Done! Your post is featured now."; error = null; reload++ }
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

    Scaffold(topBar = { MkTopBar("My dashboard", onBack, subtitle = "How your posts are doing") }, containerColor = Mk.Canvas) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            message?.let { item("msg") { MkNotice(it, Tone.Success) } }
            error?.let { item("err") { MkNotice(it, Tone.Danger) } }
            if (!loading && stats.isNotEmpty()) item("summary") {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(Icons.Outlined.Visibility, stats.sumOf { it.views7d }.toString(), "Views (7 days)", Modifier.weight(1f))
                    StatTile(Icons.Outlined.FavoriteBorder, stats.sumOf { it.favourites }.toString(), "Saved by", Modifier.weight(1f))
                    StatTile(Icons.Outlined.LocalOffer, stats.sumOf { it.offers }.toString(), "Offers", Modifier.weight(1f))
                }
            }
            if (loading) items(3, key = { "sk$it" }) { Box(Modifier.fillMaxWidth().height(120.dp).skeleton(MkShape.Lg)) }
            else if (stats.isEmpty()) item("empty") { MkEmptyState(Icons.Outlined.Insights, "No posts yet", "Post something and see here how many people look at it, save it and send offers.") }
            if (stats.isNotEmpty()) item("head") { MkSectionHeader("Your posts", Modifier.padding(top = 8.dp)) }
            items(stats, key = { it.listingId }) { s ->
                val (tag, tone) = statusTag(s.status)
                MkCard(onClick = { onOpenListing(s.listingId) }) {
                    Row(verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MkType.Title, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(rupees(s.price), style = MkType.BodySm, color = Mk.Ink2)
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            MkTag(tag, tone)
                            if (s.featured) MkTag("Featured", Tone.Gold, icon = Icons.Rounded.Star)
                        }
                    }
                    MkDivider(Modifier.padding(vertical = 12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Metric(Icons.Outlined.Visibility, "${s.viewsTotal} views", "${s.views7d} this week")
                        Metric(Icons.Outlined.FavoriteBorder, "${s.favourites} saved", null)
                        Metric(Icons.Outlined.LocalOffer, "${s.offers} offers", if (s.offersPending > 0) "${s.offersPending} waiting" else null)
                    }
                    if (s.status == "live" && settings?.boostEnabled == true) {
                        Spacer(Modifier.height(12.dp))
                        MkSecondaryButton(if (s.featured) "Boost again" else "Boost this post", { boostFor = s }, Modifier.fillMaxWidth(), enabled = !busy, icon = Icons.Outlined.RocketLaunch, tint = Mk.Gold)
                    }
                }
            }
        }
    }
    boostFor?.let { s ->
        val st = settings
        val days = st?.boostDays ?: 7
        AlertDialog(
            onDismissRequest = { boostFor = null }, shape = MkShape.Sheet, containerColor = Mk.Surface,
            icon = {
                Box(Modifier.size(48.dp).clip(CircleShape).background(Mk.GoldSoft), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.RocketLaunch, null, tint = Mk.Gold, modifier = Modifier.size(24.dp))
                }
            },
            title = { Text("Boost this post", style = MkType.H2, color = Mk.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        "Shows at the top of the Marketplace for $days days",
                        "Gets a ⭐ Featured tag",
                        "The safety checks stay the same",
                    ).forEach { line ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Check, null, tint = Mk.Brand, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(line, style = MkType.BodySm, color = Mk.Ink)
                        }
                    }
                    Text("Fee: ${rupees(st?.boostPrice ?: 0.0)} for $days days", style = MkType.Title, color = Mk.Ink)
                }
            },
            confirmButton = { MkPrimaryButton("Pay ${rupees(st?.boostPrice ?: 0.0)}", { boostFor = null; startBoost(s) }) },
            dismissButton = { MkTextButton("Cancel", { boostFor = null }, color = Mk.Ink2) },
        )
    }
}

@Composable
private fun StatTile(icon: ImageVector, value: String, label: String, modifier: Modifier) {
    MkCard(modifier, padding = 12.dp) {
        Icon(icon, null, tint = Mk.Ink2, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(8.dp))
        Text(value, style = MkType.PriceLg.copy(fontSize = MkType.H1.fontSize), color = Mk.Ink)
        Text(label, style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Metric(icon: ImageVector, main: String, sub: String?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Mk.Ink3, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(main, style = MkType.Caption, color = Mk.Ink)
        if (sub != null) Text("  ·  $sub", style = MkType.Caption, color = if (sub.endsWith("waiting")) Mk.Warn else Mk.Ink3)
    }
}

// ------------------------------------------------------------------------------------------------ small dialogs

private val SELLER_REPORT_REASONS = listOf(
    "scam" to "Asked me for money or advance", "fake" to "Fake or not real seller", "abusive" to "Rude or abusive",
    "wrong_info" to "Posts wrong information", "other" to "Other",
)

@Composable
internal fun SellerReportDialog(busy: Boolean, onDismiss: () -> Unit, onSend: (String, String?) -> Unit) =
    ReasonDialog("Report this seller", SELLER_REPORT_REASONS, busy, onDismiss, onSend)

private val STAR_WORDS = listOf("Very bad", "Bad", "Okay", "Good", "Excellent")

@Composable
internal fun RateDialog(busy: Boolean, onDismiss: () -> Unit, onSend: (Int, String?) -> Unit) {
    var stars by remember { mutableStateOf(5) }
    var note by remember { mutableStateOf("") }
    val haptics = rememberHaptics()
    AlertDialog(
        onDismissRequest = onDismiss, shape = MkShape.Sheet, containerColor = Mk.Surface,
        title = { Text("Rate this seller", style = MkType.H2, color = Mk.Ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    (1..5).forEach { n ->
                        IconButton(onClick = { haptics.tick(); stars = n }, modifier = Modifier.size(52.dp)) {
                            Icon(
                                if (n <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder, "$n star${if (n > 1) "s" else ""}",
                                tint = if (n <= stars) Mk.Star else Mk.LineStrong, modifier = Modifier.size(38.dp),
                            )
                        }
                    }
                }
                Text(STAR_WORDS[stars - 1], style = MkType.Label, color = Mk.Ink2)
                MkField(note, { if (it.length <= 300) note = it }, "Comment (optional)", singleLine = false, minLines = 2, maxChars = 300, placeholder = "How was the deal?")
            }
        },
        confirmButton = { MkPrimaryButton("Submit", { onSend(stars, note.ifBlank { null }) }, loading = busy) },
        dismissButton = { MkTextButton("Cancel", onDismiss, color = Mk.Ink2) },
    )
}
