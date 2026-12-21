package com.example.ui.screens.market

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.repository.*
import com.example.data.session.UserSessionManager
import com.example.util.RazorpayPaymentManager
import com.example.util.RazorpayPaymentResult
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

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

/** Where the phone is now, for "near me" and the 5 km rule. null if location is off. */
internal data class Fix(val lat: Double, val lng: Double, val mock: Boolean)

private data class MarketTile(val cat: MarketCategory, val title: String, val sub: String)

/** Shown under the search box before typing. Each one is a real search. */
private val SEARCH_IDEAS = listOf("2 BHK", "1 BHK", "Shop", "PG", "Plot", "Driver", "Hotel", "Delivery")

// ================================================================================================ home

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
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
    /** Moves between the Marketplace's own tabs (Home, Saved, Sell, Offers). null = no bottom bar. */
    onTab: ((MarketTab) -> Unit)? = null,
    /** "property" or "item": the screen shows only that section (opened from its own tile on the app home). */
    section: String? = null,
) = MarketTheme {
    val city by sessionManager.selectedCity.collectAsState()
    val userIdNow by sessionManager.userId.collectAsState()
    val favs = rememberFavorites(userIdNow != null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val haptics = rememberHaptics()
    val motion = rememberMotionOn()
    val snackbar = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val topBarScroll = TopAppBarDefaults.pinnedScrollBehavior()

    var compareIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var settings by remember { mutableStateOf<MarketSettings?>(null) }
    var cats by remember { mutableStateOf<List<MarketCategory>>(emptyList()) }
    var catId by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var quick by remember { mutableStateOf<String?>(null) }
    // the filter sheet: price, details, posted by, distance, order; subCat = the type picked inside a main category
    var filter by remember { mutableStateOf(MarketFilter()) }
    var subCat by remember { mutableStateOf<String?>(null) }
    var showFilters by remember { mutableStateOf(false) }
    var allCats by remember { mutableStateOf<List<MarketCategory>>(emptyList()) }
    var fix by remember { mutableStateOf<Fix?>(null) }
    var items by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    // how many live posts each category has: a category with none is not shown to buyers
    var counts by remember { mutableStateOf<Map<String, Long>?>(null) }
    var showAll by remember { mutableStateOf(false) }
    var searchFocused by remember { mutableStateOf(false) }
    var showSafety by remember { mutableStateOf(false) }

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) scope.launch { fix = currentFix(context) }
    }

    LaunchedEffect(city?.id) {
        val id = city?.id ?: return@LaunchedEffect
        settings = MarketRepository.settings(id).getOrNull()
        counts = MarketRepository.categoryCounts(id)
        MarketRepository.categories().onSuccess { all ->
            allCats = all
            cats = all.filter { it.parentId == null && (section == null || it.kind == section) }
            // a section with one main category (Property) opens straight on it, so its types show at once
            if (section != null && catId == null) cats.singleOrNull()?.let { catId = it.id }
        }
        fix = currentFix(context)
    }
    val searchText = listOf(query.trim(), quick.orEmpty()).filter { it.isNotBlank() }.joinToString(" ")
    LaunchedEffect(city?.id, settings?.enabled, catId, subCat, reload, fix, quick, filter, showAll) {
        val id = city?.id ?: return@LaunchedEffect
        if (settings?.enabled != true) { loading = false; return@LaunchedEffect }
        if (!refreshing) loading = true
        error = null
        MarketRepository.nearby(id, fix?.lat, fix?.lng, filter.radiusKm, subCat ?: catId, searchText, filter.serverSort(fix != null), 0, if (showAll) 50 else 20, filter.toArgs())
            .onSuccess { r -> items = r.first.filter { section == null || it.kind == null || it.kind == section } }
            .onFailure { error = it.message }
        loading = false; refreshing = false
    }

    fun runSearch() { focus.clearFocus(); reload++ }
    fun clearFilters() { query = ""; quick = null; catId = null; subCat = null; filter = MarketFilter(); showAll = false; focus.clearFocus(); reload++ }
    fun needLogin(go: () -> Unit) { if (userIdNow == null) onRequireLogin() else go() }

    val property = cats.firstOrNull { it.name.contains("propert", ignoreCase = true) }
    val jobs = cats.firstOrNull { it.name.contains("job", ignoreCase = true) }
    val countMap = counts
    val tiles = cats.map { c ->
        when (c) {
            property -> MarketTile(c, "Property", "Rent, PG, shops, plots")
            jobs -> MarketTile(c, "Jobs", "Work near you")
            else -> MarketTile(c, c.name, if (c.kind == "item") "Buy and sell" else "Near you")
        }
    }.sortedBy { if (it.cat == property) 0 else if (it.cat == jobs) 1 else 2 }
    val subTypes = allCats.filter { it.parentId != null && it.parentId == catId }
    val filtering = catId != null || searchText.isNotBlank() || filter.activeCount > 0

    Scaffold(
        modifier = Modifier.nestedScroll(topBarScroll.nestedScrollConnection),
        topBar = {
            MkTopBar(sectionTitle(section), onBack, subtitle = city?.name, scroll = topBarScroll) {
                // the shortcuts live up here, so the screen starts with categories and posts
                IconButton(onClick = onMap) { Icon(Icons.Outlined.Map, "City map", tint = Mk.Ink) }
                if (onTab == null) IconButton(onClick = { needLogin(onSaved) }) { Icon(Icons.Outlined.FavoriteBorder, "Saved", tint = Mk.Ink) }
                if (onTab == null) IconButton(onClick = { needLogin(onOffers) }) { Icon(Icons.Outlined.LocalOffer, "My offers", tint = Mk.Ink) }
                IconButton(onClick = { needLogin(onDashboard) }) { Icon(Icons.Outlined.Insights, "My dashboard", tint = Mk.Ink) }
            }
        },
        floatingActionButton = {
            if (settings?.enabled == true && compareIds.isEmpty() && onTab == null) {
                val expanded by remember { derivedStateOf { listState.firstVisibleItemIndex < 3 } }
                ExtendedFloatingActionButton(
                    text = { Text("Post free", style = MkType.Label) }, icon = { Icon(Icons.Rounded.Add, null) },
                    expanded = expanded, onClick = onSell, shape = MkShape.Lg, containerColor = Mk.Brand, contentColor = Color.White,
                )
            }
        },
        bottomBar = {
            Column {
                AnimatedVisibility(
                    compareIds.isNotEmpty(),
                    enter = if (motion) slideInVertically { it } + fadeIn() else EnterTransition.None,
                    exit = if (motion) slideOutVertically { it } + fadeOut() else ExitTransition.None,
                ) {
                    CompareBar(compareIds.size, onClear = { compareIds = emptyList() }) {
                        onCompare(compareIds.map { id -> id + "~" + (items.firstOrNull { it.id == id }?.distanceKm ?: "") })
                    }
                }
                if (onTab != null && compareIds.isEmpty()) MarketBottomBar(MarketTab.Home, onTab)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Mk.Canvas,
    ) { pad ->
        if (settings?.enabled == false) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                MkEmptyState(
                    Icons.Outlined.Storefront, "Marketplace is coming soon",
                    "Houses for rent and local jobs in ${city?.name ?: "your city"}, from people you can trust. It opens here very soon.",
                )
            }
            return@Scaffold
        }
        PullToRefreshBox(isRefreshing = refreshing, onRefresh = { refreshing = true; reload++ }, modifier = Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp)) {
                item("search") {
                    SearchBox(
                        query, { query = it }, onSearch = ::runSearch,
                        onClear = { query = ""; reload++ }, onFocus = { searchFocused = it },
                        modifier = Modifier.padding(horizontal = MkGutter).padding(top = 4.dp),
                    )
                }
                item("ideas") {
                    AnimatedVisibility(searchFocused && query.isBlank(), enter = if (motion) expandVertically() + fadeIn() else EnterTransition.None, exit = if (motion) shrinkVertically() + fadeOut() else ExitTransition.None) {
                        Column(Modifier.padding(horizontal = MkGutter).padding(top = 12.dp)) {
                            Text("Popular searches", style = MkType.Caption, color = Mk.Ink3)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SEARCH_IDEAS.forEach { w -> MkPill(w, false, { query = w; runSearch() }, icon = Icons.Rounded.Search) }
                            }
                        }
                    }
                }
                if (tiles.isNotEmpty()) item("cats") {
                    Column(Modifier.padding(horizontal = MkGutter).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        MkSectionHeader("Browse", action = if (catId != null) "Show all" else null, onAction = { catId = null; subCat = null; filter = filter.copy(attrs = emptyMap()); quick = null })
                        tiles.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { t ->
                                    CategoryCard(t.cat, t.title, t.sub, countMap?.get(t.cat.id), catId == t.cat.id, Modifier.weight(1f).fillMaxHeight(), wide = pair.size == 1) {
                                        haptics.tick(); catId = if (catId == t.cat.id) null else t.cat.id; subCat = null; filter = filter.copy(attrs = emptyMap()); quick = null
                                    }
                                }
                            }
                        }
                    }
                }
                if (subTypes.isNotEmpty()) item("types") {
                    LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                        item("all") { MkPill("All", subCat == null, { subCat = null; filter = filter.copy(attrs = emptyMap()) }) }
                        items(subTypes, key = { it.id }) { c -> MkPill(c.name, subCat == c.id, { subCat = if (subCat == c.id) null else c.id; filter = filter.copy(attrs = emptyMap()) }) }
                    }
                }
                // the city banner sits under the categories: the screen starts with what people came for
                if (!filtering && !showAll) item("hero") { MarketHero(settings?.bannerTitle, settings?.bannerSubtitle, city?.name, Modifier.padding(horizontal = MkGutter).padding(top = 20.dp)) }
                item("safety") { SafetyStrip({ showSafety = true }, Modifier.padding(horizontal = MkGutter).padding(top = 16.dp)) }

                val top = items.sortedWith(compareByDescending<MarketListing> { trustTemperature(it).value }.thenBy { it.distanceKm ?: 1e9 }).take(8)
                val showTop = !filtering && !showAll && items.isNotEmpty() && !loading
                if (showTop) {
                    item("topHead") {
                        MkSectionHeader("Today's top posts", Modifier.padding(start = MkGutter, end = 4.dp).padding(top = 24.dp), sub = "Most trusted, closest first", action = "View all", onAction = { showAll = true })
                    }
                    item("topRow") {
                        LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                            items(top, key = { it.id }) { l -> CompactListingCard(l) { onOpenListing(l.id) } }
                        }
                    }
                    item("invite") { PostInviteCard(onSell, Modifier.padding(horizontal = MkGutter).padding(top = 20.dp)) }
                }
                val rest = if (showTop) items.filter { l -> top.none { it.id == l.id } } else items
                if (!showTop || rest.isNotEmpty()) item("listHead") {
                    Column(Modifier.padding(horizontal = MkGutter).padding(top = 24.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if (showAll) "All posts" else if (filtering) "Results" else if (fix != null) "Near you" else "Latest", style = MkType.H2, color = Mk.Ink)
                                if (!loading) Text(
                                    if (items.isEmpty()) "No posts" else "${items.size} ${if (items.size == 1) "post" else "posts"}" + if (searchText.isNotBlank()) " for \"$searchText\"" else "",
                                    style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (showAll) MkTextButton("Back", { showAll = false })
                        }
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPill(filter.activeCount) { showFilters = true }
                            if (filtering) MkPill("Alert me", false, {
                                needLogin {
                                    scope.launch {
                                        val cid = city?.id ?: return@launch
                                        MarketRepository.saveSearch(cid, subCat ?: catId, searchText, filter.maxPrice, listOfNotNull(allCats.firstOrNull { it.id == (subCat ?: catId) }?.name, searchText.takeIf { it.isNotBlank() }, filter.maxPrice?.let { "up to ${rupees(it)}" }).joinToString(" · "))
                                            .onSuccess { haptics.confirm(); snackbar.showSnackbar("Done. We will notify you when a new post matches.") }
                                            .onFailure { snackbar.showSnackbar(if (it.message?.contains("SAVED_LIMIT") == true) "You can keep 10 alerts. Remove one in Saved." else it.message ?: "Could not save") }
                                    }
                                }
                            }, icon = Icons.Outlined.NotificationsNone)
                            if (filtering) MkPill("Clear", false, ::clearFilters, icon = Icons.Rounded.Close)
                        }
                        if (fix == null) MkNotice(
                            "Turn on location to see what is near you.", Tone.Info, icon = Icons.Outlined.MyLocation, action = "Turn on",
                            onAction = { askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                        )
                    }
                }
                error?.let { e -> item("error") { MkNotice(e, Tone.Danger, Modifier.padding(horizontal = MkGutter, vertical = 8.dp), action = "Try again", onAction = { reload++ }) } }
                when {
                    loading -> items(3, key = { "sk$it" }) { ListingSkeleton(Modifier.padding(horizontal = MkGutter, vertical = 6.dp)) }
                    items.isEmpty() && error == null -> item("empty") {
                        if (filtering) MkEmptyState(Icons.Outlined.SearchOff, "No posts match", "Try another word or category. Or tap Alert me and we will tell you when one is posted.", action = "Clear filters", onAction = ::clearFilters)
                        else MarketColdStart(city?.name, onSell, Modifier.padding(horizontal = MkGutter, vertical = 8.dp))
                    }
                    else -> items(rest, key = { it.id }) { l ->
                        ListingCard(
                            l, Modifier.padding(horizontal = MkGutter, vertical = 6.dp).animateItem(),
                            fav = favs.has(l.id), compared = l.id in compareIds,
                            onFav = { needLogin { favs.toggle(l.id) { m -> scope.launch { snackbar.showSnackbar(m) } } } },
                            onCompare = { compareIds = if (l.id in compareIds) compareIds - l.id else if (compareIds.size < 3) compareIds + l.id else compareIds },
                        ) { onOpenListing(l.id) }
                    }
                }
            }
        }
    }
    if (showSafety) SafetySheet { showSafety = false }
    if (showFilters) FilterSheet(
        start = filter, parent = cats.firstOrNull { it.id == catId }, subTypes = subTypes, startSubType = subCat, haveLocation = fix != null,
        onDismiss = { showFilters = false },
        onApply = { f, sub -> filter = f; subCat = sub; showFilters = false },
    )
}

internal fun sectionTitle(section: String?): String = when (section) {
    "property" -> "Property"
    "item" -> "Second-hand"
    "job" -> "Jobs"
    else -> "Marketplace"
}

/** What a brand-new city sees: no posts yet, so the screen explains what to post and makes the first post easy. */
@Composable
internal fun MarketColdStart(cityName: String?, onSell: () -> Unit, modifier: Modifier = Modifier) {
    MkCard(modifier) {
        Text("Be the first in ${cityName ?: "your city"}", style = MkType.H2, color = Mk.Ink)
        Spacer(Modifier.height(4.dp))
        Text("The Marketplace is new here. Post a house, room, shop or job for free and people near you will see it first.", style = MkType.Body, color = Mk.Ink2)
        Spacer(Modifier.height(14.dp))
        listOf(
            Icons.Outlined.Home to "A house or room for rent",
            Icons.Outlined.Storefront to "A shop or office space",
            Icons.Outlined.WorkOutline to "A job at your shop or business",
        ).forEach { (icon, text) ->
            Row(Modifier.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).clip(CircleShape).background(Mk.BrandSoft), contentAlignment = Alignment.Center) {
                    Icon(icon, null, tint = Mk.BrandDeep, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(text, style = MkType.BodySm, color = Mk.Ink)
            }
        }
        Spacer(Modifier.height(14.dp))
        MkPrimaryButton("Post free", onSell, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
        Spacer(Modifier.height(6.dp))
        Text("Every post is checked by Sndmart. Your phone number stays hidden until you accept an offer.", style = MkType.Caption, color = Mk.Ink3)
    }
}

@Composable
private fun SearchBox(query: String, onChange: (String) -> Unit, onSearch: () -> Unit, onClear: () -> Unit, onFocus: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = query, onValueChange = onChange, singleLine = true, shape = MkShape.Lg, textStyle = MkType.Body.copy(color = Mk.Ink),
        placeholder = { Text("Search houses, shops, jobs", style = MkType.Body, color = Mk.Ink3) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Mk.Ink2) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, "Clear search", tint = Mk.Ink2) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Mk.Brand, unfocusedBorderColor = Mk.Line,
            focusedContainerColor = Mk.Surface, unfocusedContainerColor = Mk.Surface, cursorColor = Mk.Brand,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp).onFocusChanged { onFocus(it.isFocused) },
    )
}

// ================================================================================================ detail

@Composable
private fun VideoBox(url: String) {
    AndroidView(
        factory = { ctx ->
            VideoView(ctx).apply {
                setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                setVideoPath(url)
                setOnPreparedListener { seekTo(1); start() }
            }
        },
        modifier = Modifier.fillMaxWidth().height(220.dp).clip(MkShape.Lg).background(Color.Black),
    )
}

private val GALLERY_HEIGHT = 320.dp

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
    /** Opens another post from "More like this". */
    onOpenListing: ((String) -> Unit)? = null,
    /** The job seeker's list of applications. */
    onApplications: () -> Unit = onOffers,
) = MarketTheme {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val userId by sessionManager.userId.collectAsState()
    val userName by sessionManager.userName.collectAsState()
    val userPhone by sessionManager.userPhone.collectAsState()
    var sellerCard by remember { mutableStateOf<MarketSellerCard?>(null) }
    var applyStatus by remember { mutableStateOf<String?>(null) }
    var showApply by remember { mutableStateOf(false) }
    var showApplicants by remember { mutableStateOf(false) }
    var safetyRead by rememberSafetySeen()
    val city by sessionManager.selectedCity.collectAsState()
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
    var reload by remember { mutableStateOf(0) }
    var viewerAt by remember { mutableStateOf<Int?>(null) }
    var related by remember { mutableStateOf<List<MarketListing>>(emptyList()) }
    var unlockFee by remember { mutableStateOf(0.0) }
    var myFix by remember { mutableStateOf(LastFix.value) }

    LaunchedEffect(listingId) { MarketRepository.trackView(listingId, deviceHash(context)) }
    LaunchedEffect(listingId) { if (myFix == null) myFix = currentFix(context) }
    LaunchedEffect(listingId, reload) {
        error = null
        MarketRepository.detail(listingId).onSuccess { detail = it }.onFailure { error = it.message }
    }
    val d = detail
    val mine = d != null && d.sellerId == userId
    val isJob = d?.kind == "job"
    LaunchedEffect(d?.sellerId) { d?.sellerId?.let { sellerCard = MarketRepository.sellerCard(it) } }
    LaunchedEffect(d?.listing?.id, userId, isJob) {
        val u = userId
        if (d != null && isJob && u != null && !mine) applyStatus = MarketRepository.myApplicationStatus(d.listing.id, u)
    }
    LaunchedEffect(d?.listing?.id, city?.id) {
        val cid = city?.id ?: return@LaunchedEffect
        val cur = d ?: return@LaunchedEffect
        unlockFee = MarketRepository.settings(cid).getOrNull()?.unlockFee ?: 0.0
        if (onOpenListing != null) MarketRepository.nearby(cid, null, null, 25.0, null, "", "newest", 0, 30).onSuccess { r ->
            related = r.first.filter { it.id != cur.listing.id && it.categoryName == cur.listing.categoryName }.take(8)
        }
    }

    Scaffold(
        bottomBar = {
            if (d != null && !mine && d.listing.status == "live") MkBottomBar {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (isJob) "Salary" else "Asking price", style = MkType.Caption, color = Mk.Ink3)
                        PriceText(d.listing.price, d.listing.period)
                    }
                    if (isJob) {
                        val applied = applyStatus != null && applyStatus != "withdrawn"
                        if (applied) MkSecondaryButton("Applied", onApplications, icon = Icons.Rounded.CheckCircle, tint = Mk.Success)
                        else MkPrimaryButton("Apply", { if (userId == null) onRequireLogin() else showApply = true }, icon = Icons.Outlined.Send)
                    } else MkPrimaryButton("Make an offer", {
                        // the full safety rules show the first time; after that the offer box has a one-line reminder
                        if (userId == null) onRequireLogin() else if (safetyRead) showOffer = true else showSafety = true
                    }, icon = Icons.Outlined.LocalOffer)
                }
            }
        },
        containerColor = Mk.Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { pad ->
        if (d == null) {
            Column(Modifier.padding(pad).fillMaxSize()) {
                MkTopBar("Post", onBack)
                if (error != null) MkNotice(error!!, Tone.Danger, Modifier.padding(MkGutter), action = "Try again", onAction = { reload++ })
                else Column(Modifier.padding(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.fillMaxWidth().height(240.dp).skeleton(MkShape.Lg))
                    Box(Modifier.fillMaxWidth(0.7f).height(24.dp).skeleton())
                    Box(Modifier.width(140.dp).height(28.dp).skeleton())
                    Box(Modifier.fillMaxWidth().height(80.dp).skeleton(MkShape.Lg))
                }
            }
            return@Scaffold
        }
        val scroll = rememberScrollState()
        val galleryPx = with(LocalDensity.current) { GALLERY_HEIGHT.toPx() }
        val solid by remember { derivedStateOf { scroll.value > galleryPx * 0.72f } }
        val temp = remember(d) { trustTemperature(d.listing.copy(badges = d.badges, hasVideo = d.videoUrl != null)) }
        val kn = isKannada(d.listing.title + d.description.orEmpty())

        Box(Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                Gallery(d.photos, d.listing) { viewerAt = it }
                Column(Modifier.padding(horizontal = MkGutter).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    // what, where, how much
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(listOfNotNull(d.listing.categoryName.takeIf { it.isNotBlank() }, d.listing.locality).joinToString("  ·  "), style = MkType.Caption, color = Mk.Ink3)
                        Text(if (showTranslated) translated?.first ?: d.listing.title else d.listing.title, style = MkType.H1, color = Mk.Ink)
                        PriceText(d.listing.price, d.listing.period, style = MkType.PriceLg)
                        if (d.deposit != null && d.deposit > 0) Text("Deposit ${rupees(d.deposit)}", style = MkType.BodySm, color = Mk.Ink2)
                        val fixNow = myFix
                        if (!mine && fixNow != null && !d.lat.isNaN() && !d.lng.isNaN() && d.lat != 0.0) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.NearMe, null, tint = Mk.Brand, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(distanceText(distanceKm(fixNow.lat, fixNow.lng, d.lat, d.lng)) + " from you", style = MkType.Label, color = Mk.Ink)
                        }
                        if (!d.listing.needsConfirmation && shortDate(d.lastConfirmedAt).isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.EventAvailable, null, tint = Mk.Success, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Seller confirmed it is available on ${shortDate(d.lastConfirmedAt)}", style = MkType.Caption, color = Mk.Success)
                        }
                        MkTextButton(
                            if (busy && translated == null) "Translating..." else if (showTranslated) "Show original" else if (kn) "Translate to English" else "ಕನ್ನಡದಲ್ಲಿ ನೋಡಿ (Kannada)",
                            enabled = !busy, icon = Icons.Outlined.Translate, modifier = Modifier.offset(x = (-12).dp),
                            onClick = {
                                if (translated != null) { showTranslated = !showTranslated; return@MkTextButton }
                                busy = true
                                scope.launch {
                                    MarketRepository.translate(d.listing.title, d.description, if (kn) "en" else "kn")
                                        .onSuccess { translated = it; showTranslated = true; error = null }
                                        .onFailure { error = it.message }
                                    busy = false
                                }
                            },
                        )
                    }
                    if (d.listing.needsConfirmation) MkNotice("The seller has not confirmed lately that this is still available. Ask before you go.", Tone.Warn)

                    FactsGrid(d)

                    d.description?.takeIf { it.isNotBlank() }?.let { desc ->
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("About this post", style = MkType.H2, color = Mk.Ink)
                            Text(if (showTranslated) translated?.second ?: desc else desc, style = MkType.Body, color = Mk.Ink)
                        }
                    }

                    if (d.videoUrl != null) {
                        if (showVideo) VideoBox(d.videoUrl) else MkCard(onClick = { showVideo = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(CircleShape).background(Mk.Ink), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(28.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Watch the seller's video", style = MkType.Title, color = Mk.Ink)
                                    Text("See the real place before you go", style = MkType.Caption, color = Mk.Ink2)
                                }
                            }
                        }
                    }

                    SellerCard(d, temp, sellerCard)
                    if (!mine) { if (isJob) JobApplySteps() else ContactSteps(unlockFee) }
                    if (mine && isJob) MkCard(onClick = { showApplicants = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.PeopleOutline, null, tint = Mk.Brand)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("See who applied", style = MkType.Title, color = Mk.Ink)
                                Text("Call or WhatsApp them, and shortlist the ones you like.", style = MkType.Caption, color = Mk.Ink2)
                            }
                            Icon(Icons.Outlined.ChevronRight, null, tint = Mk.Ink3)
                        }
                    }

                    if (!d.lat.isNaN() && !d.lng.isNaN() && d.lat != 0.0) MkCard {
                        Text(if (d.approximate && !mine) "Approximate location" else "Location", style = MkType.Title, color = Mk.Ink)
                        Text(d.listing.locality ?: "Near the pin on the map", style = MkType.BodySm, color = Mk.Ink2)
                        if (d.approximate && !mine) Text(
                            if (isJob) "The map shows the area, within about 500 m." else "The map shows the area, within about 500 m. You get the exact place after the seller accepts your offer.",
                            style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.padding(top = 2.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Box(Modifier.fillMaxWidth().height(180.dp).clip(MkShape.Md).background(Mk.Sunken)) { mapSlot(d.lat, d.lng) }
                        Spacer(Modifier.height(12.dp))
                        MkSecondaryButton("Open in Maps", {
                            val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:${d.lat},${d.lng}?q=${d.lat},${d.lng}(${Uri.encode(d.listing.title)})")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(i) }
                        }, Modifier.fillMaxWidth(), icon = Icons.Outlined.Directions)
                    }

                    if (d.history.isNotEmpty()) MkCard {
                        Text("Listing history", style = MkType.Title, color = Mk.Ink)
                        Spacer(Modifier.height(12.dp))
                        d.history.forEachIndexed { i, h -> TimelineRow(h, first = i == 0, last = i == d.history.lastIndex) }
                    }

                    info?.let { MkNotice(it, Tone.Success) }
                    error?.let { MkNotice(it, Tone.Danger) }
                    if (mine) MkNotice("This is your post. Offers from buyers show in My offers.", Tone.Info, action = "My offers", onAction = onOffers)
                }

                if (related.isNotEmpty() && onOpenListing != null) {
                    MkSectionHeader("More like this", Modifier.padding(horizontal = MkGutter).padding(top = 28.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                        items(related, key = { it.id }) { l -> CompactListingCard(l) { onOpenListing(l.id) } }
                    }
                }

                if (!mine && userId != null) Column(Modifier.padding(horizontal = MkGutter).padding(top = 28.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Something not right?", style = MkType.Caption, color = Mk.Ink3)
                    MkCard(padding = 4.dp) {
                        ActionRow(Icons.Outlined.Flag, "Report listing", Mk.Danger) { showReport = true }
                        MkDivider(Modifier.padding(horizontal = 12.dp))
                        ActionRow(Icons.Outlined.PersonOff, "Report seller", Mk.Danger) { showSellerReport = true }
                        MkDivider(Modifier.padding(horizontal = 12.dp))
                        ActionRow(Icons.Outlined.Block, "Block seller", Mk.Ink2) { confirmBlock = true }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }

            DetailTopBar(solid, d.listing.title, onBack) {
                MkPhotoIconButton(Icons.Outlined.Share, "Share", { shareListing(context, d.listing.id, d.listing.title, d.listing.price, d.listing.period) }, solid = !solid)
                if (!mine) HeartButton(favs.has(d.listing.id), { if (userId == null) onRequireLogin() else favs.toggle(d.listing.id) { error = it } }, light = !solid)
            }
        }
    }

    viewerAt?.let { start -> if (d != null && d.photos.isNotEmpty()) PhotoViewer(d.photos, start) { viewerAt = null } }
    if (showSafety && d != null) SafetyDialog(
        intro = "Your offer goes to the seller. If they accept, you can open their WhatsApp. Please read this first.",
        confirmLabel = "I agree, make an offer", fee = null,
        onAgree = { markSafetySeen(context); safetyRead = true; showSafety = false; showOffer = true }, onDismiss = { showSafety = false },
    )
    if (showApply && d != null) ApplySheet(d.listing.title, userName, userPhone, busy, onDismiss = { showApply = false }) { name, phone, exp, note ->
        busy = true
        scope.launch {
            MarketRepository.applyJob(d.listing.id, name, phone, exp, note)
                .onSuccess { haptics.confirm(); applyStatus = "applied"; info = "Application sent. The employer will call you. See it in My applications."; error = null; showApply = false }
                .onFailure { error = it.message; showApply = false }
            busy = false
        }
    }
    if (showApplicants && d != null) ApplicantsSheet(d.listing.id, d.listing.title) { showApplicants = false }
    if (showOffer && d != null) OfferDialog(d.listing.price, d.listing.period, busy, showReminder = safetyRead, onReadRules = { showOffer = false; showSafety = true }, onDismiss = { showOffer = false }) { amount, msg ->
        busy = true
        scope.launch {
            MarketRepository.makeOffer(d.listing.id, amount, msg)
                .onSuccess { haptics.confirm(); info = "Offer sent. You will see the answer in My offers."; error = null; showOffer = false }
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
        onDismissRequest = { confirmBlock = false }, shape = MkShape.Sheet, containerColor = Mk.Surface,
        title = { Text("Block this seller?", style = MkType.H2, color = Mk.Ink) },
        text = { Text("You will not see this seller's posts any more, and they cannot send you offers. You can undo this later.", style = MkType.Body, color = Mk.Ink2) },
        confirmButton = {
            MkPrimaryButton("Block", {
                confirmBlock = false
                scope.launch {
                    MarketRepository.blockSeller(d.sellerId).onSuccess { info = "Seller blocked."; error = null; onBack() }.onFailure { error = it.message }
                }
            })
        },
        dismissButton = { MkTextButton("Cancel", { confirmBlock = false }, color = Mk.Ink2) },
    )
    if (showReport && d != null) ReasonDialog("Report this listing", REPORT_REASONS, busy, onDismiss = { showReport = false }) { reason, note ->
        busy = true
        scope.launch {
            MarketRepository.report(d.listing.id, reason, note)
                .onSuccess { info = "Thank you. We will check this listing."; error = null }
                .onFailure { error = it.message }
            showReport = false; busy = false
        }
    }
}

/** Photos you can swipe. Tap one to see it full screen. */
@Composable
private fun Gallery(photos: List<String>, l: MarketListing, onOpen: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().height(GALLERY_HEIGHT).background(Mk.Sunken)) {
        if (photos.isEmpty()) CategoryArt(categoryIcon(l.categoryName, l.kind), Modifier.matchParentSize(), iconSize = 40.dp, label = "No photos yet")
        else {
            val pager = rememberPagerState { photos.size }
            HorizontalPager(pager, Modifier.matchParentSize()) { i ->
                ListingImage(
                    photos[i], "Photo ${i + 1} of ${photos.size}", categoryIcon(l.categoryName),
                    Modifier.fillMaxSize().clickable(onClickLabel = "Open photo") { onOpen(i) },
                )
            }
            if (photos.size > 1) MkTag("${pager.currentPage + 1} / ${photos.size}", Tone.Dark, Modifier.align(Alignment.BottomEnd).padding(14.dp))
        }
        Row(Modifier.align(Alignment.BottomStart).padding(14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (l.featured) MkTag("Featured", Tone.Gold, icon = Icons.Rounded.Star)
            if (l.sellerVerified) MkTag("Verified seller", Tone.Success, icon = Icons.Rounded.CheckCircle)
        }
    }
}

/** Clear over the photo; turns white with the title once you scroll past the photo. */
@Composable
private fun DetailTopBar(solid: Boolean, title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    val motion = rememberMotionOn()
    val bg by animateColorAsState(if (solid) Mk.Surface else Color.Transparent, mkTween(motion), label = "bar")
    val titleAlpha by animateFloatAsState(if (solid) 1f else 0f, mkTween(motion), label = "barTitle")
    Column(Modifier.fillMaxWidth().background(bg)) {
        Row(Modifier.statusBarsPadding().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MkPhotoIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, solid = !solid)
            Text(
                title, style = MkType.Title, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).graphicsLayer { alpha = titleAlpha },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
        if (solid) MkDivider()
    }
}

@Composable
private fun PhotoViewer(photos: List<String>, start: Int, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, photos.lastIndex)) { photos.size }
        var zoomed by remember { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize(), userScrollEnabled = !zoomed) { i -> ZoomableImage(photos[i], "Photo ${i + 1} of ${photos.size}") { zoomed = it } }
            MkPhotoIconButton(Icons.Rounded.Close, "Close", onDismiss, Modifier.align(Alignment.TopStart).statusBarsPadding().padding(12.dp))
            if (photos.size > 1) Text(
                "${pager.currentPage + 1} / ${photos.size}", style = MkType.Label, color = Color.White,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 22.dp),
            )
        }
    }
}

/** Pinch or double-tap to zoom. Swipe moves to the next photo only when not zoomed. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ZoomableImage(url: String, label: String, onZoom: (Boolean) -> Unit) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val state = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 4f)
        offset = if (scale > 1f) offset + pan else Offset.Zero
        onZoom(scale > 1f)
    }
    AsyncImage(
        url, label, contentScale = ContentScale.Fit,
        modifier = Modifier.fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f
                    onZoom(scale > 1f)
                })
            }
            .transformable(state, canPan = { scale > 1f })
            .graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
    )
}

/** BHK, furnishing, condition... as a neat two-column table. */
@Composable
private fun FactsGrid(d: MarketDetail) {
    val facts = buildList {
        d.listing.condition?.let { add("Condition" to it.replace('_', ' ').replaceFirstChar { c -> c.uppercase() }) }
        d.attributes.forEach { (k, v) -> add((d.attrLabels[k] ?: attrLabel(k)) to attrValue(k, v)) }
    }
    if (facts.isEmpty()) return
    MkCard(padding = 0.dp) {
        facts.chunked(2).forEachIndexed { r, pair ->
            if (r > 0) MkDivider()
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                pair.forEachIndexed { i, (k, v) ->
                    if (i > 0) VerticalDivider(thickness = 1.dp, color = Mk.Line)
                    Column(Modifier.weight(1f).padding(14.dp)) {
                        Text(k, style = MkType.Caption, color = Mk.Ink3)
                        Spacer(Modifier.height(2.dp))
                        Text(v, style = MkType.Label, color = Mk.Ink)
                    }
                }
                if (pair.size == 1) { VerticalDivider(thickness = 1.dp, color = Mk.Line); Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SellerCard(d: MarketDetail, temp: TrustTemp, card: MarketSellerCard? = null) {
    val l = d.listing
    MkCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MkAvatar(card?.name ?: l.sellerName)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(card?.name ?: l.sellerName ?: "Seller", style = MkType.Title, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(card?.let { sellerTypeLabel(it.sellerType) }, if (l.sellerVerified) "Verified by Sndmart" else "Not verified yet").joinToString("  ·  "),
                    style = MkType.Caption, color = if (l.sellerVerified) Mk.Success else Mk.Ink3,
                )
                Text(
                    ratingText(d.sellerRating, d.sellerRatingCount)?.let { "$it from buyers" } ?: "No ratings yet",
                    style = MkType.Caption, color = if (d.sellerRatingCount > 0) Mk.Star else Mk.Ink3,
                )
            }
            TrustTempChip(temp)
        }
        if (card != null) {
            MkDivider(Modifier.padding(vertical = 14.dp))
            Row(Modifier.fillMaxWidth()) {
                SellerFact(memberSince(card.memberSince)?.removePrefix("Member since ") ?: "New", "Member since", Modifier.weight(1f))
                SellerFact("${card.livePosts}", if (card.livePosts == 1L) "Live post" else "Live posts", Modifier.weight(1f))
                SellerFact("${card.soldPosts}", if (l.kind == "job") "Closed" else "Sold / rented", Modifier.weight(1f))
            }
        }
        val badges = d.badges.mapNotNull { BADGE_TEXT[it] }
        if (badges.isNotEmpty()) {
            MkDivider(Modifier.padding(vertical = 14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                badges.forEach { b ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CheckCircle, null, tint = Mk.Success, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(b, style = MkType.BodySm, color = Mk.Ink)
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerFact(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MkType.Title, color = Mk.Ink, maxLines = 1)
        Text(label, style = MkType.Caption, color = Mk.Ink3, maxLines = 1)
    }
}

/** Explains the offer → accept → WhatsApp flow, so nobody expects the number straight away. */
@Composable
private fun ContactSteps(unlockFee: Double) {
    MkCard {
        Text("How contact works", style = MkType.Title, color = Mk.Ink)
        Spacer(Modifier.height(14.dp))
        val steps = listOf(
            "Make an offer" to "Send your price. You can add a short message.",
            "Seller accepts" to "Or sends a counter offer. You see it in My offers.",
            "WhatsApp opens" to (if (unlockFee > 0) "After a one-time fee of ${rupees(unlockFee)}. " else "") + "The seller's WhatsApp number is hidden until then.",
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
        MkNotice("Never pay any advance before you see the place and meet the seller. Sndmart never asks for OTP or UPI PIN.", Tone.Warn)
    }
}

@Composable
private fun TimelineRow(text: String, first: Boolean, last: Boolean) {
    // the history line comes as "2026-12-10: Posted at ₹7000"; show the date small and the money with commas
    val m = Regex("""^(\d{4}-\d{2}-\d{2}): (.*)$""").find(text)
    val date = m?.groupValues?.get(1)?.let { shortDate(it) }.orEmpty()
    val body = (m?.groupValues?.get(2) ?: text).replace(Regex("""₹(\d+)""")) { rupees(it.groupValues[1].toDouble()) }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.width(18.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 5.dp).size(9.dp).clip(CircleShape).background(if (first) Mk.Brand else Mk.LineStrong))
            if (!last) Box(Modifier.width(1.5.dp).weight(1f).background(Mk.Line))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.padding(bottom = if (last) 0.dp else 14.dp)) {
            if (date.isNotEmpty()) Text(date, style = MkType.Caption, color = Mk.Ink3)
            Text(body, style = MkType.BodySm, color = if (first) Mk.Ink else Mk.Ink2)
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, text: String, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MkShape.Md).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(text, style = MkType.Label, color = color, modifier = Modifier.weight(1f))
        Icon(Icons.Outlined.ChevronRight, null, tint = Mk.Ink3, modifier = Modifier.size(20.dp))
    }
}

/** Rounds a suggested offer to a number people actually say (₹6,175 → ₹6,200). */
private fun niceAmount(v: Double): Long = when {
    v >= 10_000 -> Math.round(v / 100.0) * 100
    v >= 1_000 -> Math.round(v / 50.0) * 50
    else -> Math.round(v / 10.0) * 10
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OfferDialog(price: Double, period: String, busy: Boolean, showReminder: Boolean = false, onReadRules: () -> Unit = {}, onDismiss: () -> Unit, onSend: (Double, String?) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val picks = listOf("Asking" to price.toLong(), "5% less" to niceAmount(price * 0.95), "10% less" to niceAmount(price * 0.9))
        .filter { it.second > 0 }.distinctBy { it.second }
    AlertDialog(
        onDismissRequest = onDismiss, shape = MkShape.Sheet, containerColor = Mk.Surface,
        title = { Text("Make an offer", style = MkType.H2, color = Mk.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("Asking  ", style = MkType.BodySm, color = Mk.Ink2)
                    PriceText(price, period, style = MkType.Title)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    picks.forEach { (label, v) -> MkPill("$label · ${rupees(v.toDouble())}", amount == v.toString(), { amount = v.toString() }) }
                }
                MkField(amount, { amount = it.filter(Char::isDigit).take(9) }, "Your offer", prefix = "₹ ", number = true, placeholder = "Enter amount")
                MkField(msg, { if (it.length <= 300) msg = it }, "Message (optional)", singleLine = false, minLines = 2, maxChars = 300, placeholder = "Example: Can I see it on Sunday?")
                Text("The seller can accept, say no, or send a counter offer.", style = MkType.Caption, color = Mk.Ink3)
                if (showReminder) SafetyReminder(onReadRules)
            }
        },
        confirmButton = { MkPrimaryButton("Send offer", { onSend(amount.toDouble(), msg.ifBlank { null }) }, enabled = (amount.toDoubleOrNull() ?: 0.0) > 0, loading = busy) },
        dismissButton = { MkTextButton("Cancel", onDismiss, color = Mk.Ink2) },
    )
}

private val REPORT_REASONS = listOf(
    "scam" to "Looks like a scam", "fake" to "Fake or not real", "wrong_info" to "Wrong information",
    "sold" to "Already sold", "banned_item" to "Not allowed item", "abusive" to "Abusive", "other" to "Other",
)

/** Pick one reason, add a note if you want, send. Used to report a post or a seller. */
@Composable
internal fun ReasonDialog(title: String, reasons: List<Pair<String, String>>, busy: Boolean, onDismiss: () -> Unit, onSend: (String, String?) -> Unit) {
    var reason by remember { mutableStateOf(reasons.first().first) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, shape = MkShape.Sheet, containerColor = Mk.Surface,
        title = { Text(title, style = MkType.H2, color = Mk.Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                reasons.forEach { (k, label) ->
                    Row(
                        Modifier.fillMaxWidth().clip(MkShape.Md).clickable(role = Role.RadioButton) { reason = k }.padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = reason == k, onClick = { reason = k })
                        Text(label, style = MkType.Body, color = Mk.Ink)
                    }
                }
                Spacer(Modifier.height(8.dp))
                MkField(note, { if (it.length <= 500) note = it }, "Details (optional)", singleLine = false, minLines = 2, maxChars = 500)
            }
        },
        confirmButton = { MkPrimaryButton("Report", { onSend(reason, note.ifBlank { null }) }, loading = busy) },
        dismissButton = { MkTextButton("Cancel", onDismiss, color = Mk.Ink2) },
    )
}

// ================================================================================================ offers

private fun offerTag(o: MarketOffer): Pair<String, Tone> = when (o.status) {
    "pending" -> if (o.isMine) "Waiting for reply" to Tone.Neutral else "Waiting for you" to Tone.Warn
    "accepted" -> "Accepted" to Tone.Success
    "countered" -> "Countered" to Tone.Info
    "rejected" -> "Declined" to Tone.Neutral
    "expired" -> "Expired" to Tone.Neutral
    "withdrawn" -> "Withdrawn" to Tone.Neutral
    else -> o.status.replaceFirstChar { it.uppercase() } to Tone.Neutral
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketOffersScreen(
    sessionManager: UserSessionManager, onBack: () -> Unit, onOpenListing: (String) -> Unit, onRequireLogin: () -> Unit,
    /** 0 = offers, 1 = job applications (a "you are shortlisted" notification opens 1). */
    startTab: Int = 0,
    onTab: ((MarketTab) -> Unit)? = null,
) = MarketTheme {
    val userId by sessionManager.userId.collectAsState()
    var tab by rememberSaveable { mutableStateOf(startTab) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptics = rememberHaptics()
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
        if (offers.isEmpty()) loading = true
        MarketRepository.myOffers(u).onSuccess { offers = it }.onFailure { error = it.message }
        loading = false
    }
    fun run(block: suspend () -> Result<*>, ok: String) = scope.launch {
        block().onSuccess { haptics.confirm(); message = ok; error = null; reload++ }.onFailure { error = it.message }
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
                    if (ok) { haptics.confirm(); message = "Payment received."; reveal(offer) }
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

    /** The exact place of the post, opened in Maps (only after the offer was accepted). */
    fun openPlace(o: MarketOffer) {
        scope.launch {
            MarketRepository.offerLocation(o.id).onSuccess { (lat, lng) ->
                val i = Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(o.listingTitle)})")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(i) }
                error = null
            }.onFailure { error = it.message }
        }
    }

    Scaffold(
        topBar = {
            Column {
                MkTopBar(if (tab == 0) "My offers" else "My applications", onBack)
                TabRow(selectedTabIndex = tab, containerColor = Mk.Canvas, contentColor = Mk.Brand) {
                    Tab(tab == 0, { tab = 0 }, text = { Text("Offers", style = MkType.Label) })
                    Tab(tab == 1, { tab = 1 }, text = { Text("Job applications", style = MkType.Label) })
                }
            }
        },
        bottomBar = { if (onTab != null) MarketBottomBar(MarketTab.Offers, onTab) },
        containerColor = Mk.Canvas,
    ) { pad ->
        if (tab == 1) { MyApplicationsList(onOpenListing, Modifier.padding(pad)); return@Scaffold }
        val selling = offers.filter { it.sellerSide }
        val buying = offers.filter { !it.sellerSide }
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            message?.let { item("msg") { MkNotice(it, Tone.Success) } }
            error?.let { item("err") { MkNotice(it, Tone.Danger) } }
            if (loading) items(2, key = { "sk$it" }) { Box(Modifier.fillMaxWidth().height(140.dp).skeleton(MkShape.Lg)) }
            else if (offers.isEmpty()) item("empty") {
                MkEmptyState(Icons.Outlined.LocalOffer, "No offers yet", "Find a post you like and tap Make an offer. Offers on your own posts show here too.")
            }
            @Composable fun card(o: MarketOffer) = OfferCard(
                o, numbers[o.id], payBusy,
                onOpen = { onOpenListing(o.listingId) },
                onAccept = { run({ MarketRepository.respondOffer(o.id, "accept") }, "Offer accepted. The buyer can now open your WhatsApp.") },
                onReject = { run({ MarketRepository.respondOffer(o.id, "reject") }, "Offer rejected.") },
                onCounter = { counterFor = o },
                onWithdraw = { run({ MarketRepository.withdrawOffer(o.id) }, "Offer withdrawn.") },
                onWhatsApp = { begin(o) },
                onRate = { rateFor = o },
                onPlace = { openPlace(o) },
            )
            if (selling.isNotEmpty()) {
                item("sellHead") { MkSectionHeader("Offers on your posts", sub = "${selling.size} ${if (selling.size == 1) "offer" else "offers"}") }
                items(selling, key = { it.id }) { card(it) }
            }
            if (buying.isNotEmpty()) {
                item("buyHead") { MkSectionHeader("Offers you made", Modifier.padding(top = if (selling.isNotEmpty()) 8.dp else 0.dp), sub = "${buying.size} ${if (buying.size == 1) "offer" else "offers"}") }
                items(buying, key = { it.id }) { card(it) }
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
                MarketRepository.rateSeller(o.id, stars, note).onSuccess { haptics.confirm(); message = "Thank you for rating."; error = null }.onFailure { error = it.message }
            }
        }
    }
    counterFor?.let { o ->
        var amt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { counterFor = null }, shape = MkShape.Sheet, containerColor = Mk.Surface,
            title = { Text("Your counter offer", style = MkType.H2, color = Mk.Ink) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("The buyer offered ${rupees(o.amount)}. Send the price you want.", style = MkType.BodySm, color = Mk.Ink2)
                    MkField(amt, { amt = it.filter(Char::isDigit).take(9) }, "Amount", prefix = "₹ ", number = true)
                }
            },
            confirmButton = {
                MkPrimaryButton("Send", {
                    val v = amt.toDouble(); counterFor = null
                    run({ MarketRepository.respondOffer(o.id, "counter", v) }, "Counter offer sent.")
                }, enabled = (amt.toDoubleOrNull() ?: 0.0) > 0)
            },
            dismissButton = { MkTextButton("Cancel", { counterFor = null }, color = Mk.Ink2) },
        )
    }
}

@Composable
private fun OfferCard(
    o: MarketOffer, shownNumber: String?, payBusy: Boolean,
    onOpen: () -> Unit, onAccept: () -> Unit, onReject: () -> Unit, onCounter: () -> Unit,
    onWithdraw: () -> Unit, onWhatsApp: () -> Unit, onRate: () -> Unit, onPlace: () -> Unit = {},
) {
    val (tag, tone) = offerTag(o)
    MkCard {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                o.listingTitle, style = MkType.Title, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).clip(MkShape.Sm).clickable(role = Role.Button, onClickLabel = "Open post", onClick = onOpen),
            )
            Spacer(Modifier.width(8.dp))
            MkTag(tag, tone)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (o.isMine) "You offered  " else if (o.sellerSide) "Buyer offered  " else "Seller replied  ", style = MkType.BodySm, color = Mk.Ink2)
            Text(rupees(o.amount), style = MkType.Price, color = Mk.Ink)
        }
        o.message?.takeIf { it.isNotBlank() }?.let {
            Spacer(Modifier.height(8.dp))
            Text("\"$it\"", style = MkType.BodySm, color = Mk.Ink, modifier = Modifier.fillMaxWidth().clip(MkShape.Md).background(Mk.Canvas).padding(10.dp))
        }
        shortDate(o.createdAt).takeIf { it.isNotBlank() }?.let { Spacer(Modifier.height(6.dp)); Text(it, style = MkType.Caption, color = Mk.Ink3) }

        if (o.status == "pending" && !o.isMine) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MkPrimaryButton("Accept", onAccept, Modifier.weight(1f))
                if (o.sellerSide) MkSecondaryButton("Counter", onCounter, Modifier.weight(1f))
                MkSecondaryButton("Reject", onReject, Modifier.weight(1f), tint = Mk.Danger)
            }
        }
        if (o.status == "pending" && o.isMine) {
            Spacer(Modifier.height(12.dp))
            MkSecondaryButton("Withdraw offer", onWithdraw, compact = true)
        }
        if (o.status == "accepted") {
            Spacer(Modifier.height(14.dp))
            MkPrimaryButton(
                if (payBusy) "Please wait..." else if (o.sellerSide) "WhatsApp the buyer" else "WhatsApp the seller",
                onWhatsApp, Modifier.fillMaxWidth(), enabled = !payBusy, icon = Icons.Outlined.Chat,
            )
            if (shownNumber != null) Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Phone, null, tint = Mk.Ink2, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Number: $shownNumber", style = MkType.Label, color = Mk.Ink)
            }
            if (!o.sellerSide) Row {
                MkTextButton("See exact place", onPlace, icon = Icons.Outlined.Place, modifier = Modifier.offset(x = (-12).dp))
                MkTextButton("Rate this seller", onRate, icon = Icons.Outlined.StarOutline)
            }
        }
    }
}
