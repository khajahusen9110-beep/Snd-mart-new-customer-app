package com.example.ui.screens.market

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.MarketCategory
import com.example.data.repository.MarketListing
import com.example.data.repository.MarketRepository
import com.example.data.repository.MarketSettings
import com.example.data.session.UserSessionManager
import kotlinx.coroutines.launch

// Property and Second-hand each have their own page, opened from their tiles on the app home.
// Both read the same Marketplace posts, but only their own section (the server's listing kind).

private const val PAGE = 30

/** What a section page loads and shows; the two pages share it. */
private class SectionState {
    var settings by mutableStateOf<MarketSettings?>(null)
    var cats by mutableStateOf<List<MarketCategory>>(emptyList())
    var counts by mutableStateOf<Map<String, Long>?>(null)
    var fix by mutableStateOf<Fix?>(null)
    var items by mutableStateOf<List<MarketListing>>(emptyList())
    var total by mutableStateOf(0L)
    var loading by mutableStateOf(true)
    var loadingMore by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var reload by mutableStateOf(0)
}

@Composable
private fun rememberSection(
    sessionManager: UserSessionManager, kind: String, categoryId: String?, query: String, filter: MarketFilter,
): SectionState {
    val city by sessionManager.selectedCity.collectAsState()
    val context = LocalContext.current
    val st = remember { SectionState() }
    LaunchedEffect(city?.id) {
        val id = city?.id ?: return@LaunchedEffect
        st.settings = MarketRepository.settings(id).getOrNull()
        st.counts = MarketRepository.categoryCounts(id)
        MarketRepository.categories().onSuccess { all -> st.cats = all.filter { it.kind == kind } }
        st.fix = currentFix(context)
    }
    LaunchedEffect(city?.id, st.settings?.enabled, categoryId, query, filter, st.fix, st.reload) {
        val id = city?.id ?: return@LaunchedEffect
        if (st.settings?.enabled != true) { st.loading = false; return@LaunchedEffect }
        if (!st.refreshing) st.loading = true
        st.error = null
        // a pull to refresh updates the tile numbers too, so they stay in step with the list
        if (st.refreshing) st.counts = MarketRepository.categoryCounts(id) ?: st.counts
        MarketRepository.nearby(id, st.fix?.lat, st.fix?.lng, filter.radiusKm, categoryId, query, filter.serverSort(st.fix != null), 0, PAGE, filter.toArgs(), kind = kind)
            .onSuccess { (list, n) -> st.items = list; st.total = maxOf(n, list.size.toLong()) }
            .onFailure { st.error = it.message }
        st.loading = false; st.refreshing = false
    }
    return st
}

private suspend fun SectionState.loadMore(cityId: String?, kind: String, categoryId: String?, query: String, filter: MarketFilter) {
    val id = cityId ?: return
    if (loadingMore || items.size >= total) return
    loadingMore = true
    MarketRepository.nearby(id, fix?.lat, fix?.lng, filter.radiusKm, categoryId, query, filter.serverSort(fix != null), items.size, PAGE, filter.toArgs(), kind = kind)
        .onSuccess { (list, _) -> items = (items + list).distinctBy { it.id }; if (list.isEmpty()) total = items.size.toLong() }
    loadingMore = false
}

// ================================================================================================ Second-hand

/** Second-hand: bikes, cars, tractors, mobiles, furniture and more, from people near you. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecondHandScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onSell: () -> Unit,
    onSaved: () -> Unit = {},
    onRequireLogin: () -> Unit = {},
) = MarketTheme {
    val city by sessionManager.selectedCity.collectAsState()
    val userIdNow by sessionManager.userId.collectAsState()
    val favs = rememberFavorites(userIdNow != null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val haptics = rememberHaptics()
    val snackbar = remember { SnackbarHostState() }
    val grid = rememberLazyGridState()
    val topBarScroll = TopAppBarDefaults.pinnedScrollBehavior()

    var group by rememberSaveable { mutableStateOf<String?>(null) }
    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var typing by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableStateOf(MarketFilter()) }
    var showFilters by remember { mutableStateOf(false) }
    var showSafety by remember { mutableStateOf(false) }
    val st = rememberSection(sessionManager, "item", type ?: group, query, filter)

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) scope.launch { st.fix = currentFix(context) }
    }
    fun needLogin(go: () -> Unit) { if (userIdNow == null) onRequireLogin() else go() }
    fun clearAll() { group = null; type = null; typing = ""; query = ""; filter = MarketFilter(); focus.clearFocus() }

    val groups = st.cats.filter { it.parentId == null }
    val types = st.cats.filter { it.parentId != null && it.parentId == group }
    val picked = st.cats.firstOrNull { it.id == (type ?: group) }
    val filtering = group != null || query.isNotBlank() || filter.activeCount > 0

    Scaffold(
        modifier = Modifier.nestedScroll(topBarScroll.nestedScrollConnection),
        topBar = {
            MkTopBar("Second-hand", onBack, subtitle = city?.name, scroll = topBarScroll) {
                IconButton(onClick = { needLogin(onSaved) }) { Icon(Icons.Outlined.FavoriteBorder, "Saved", tint = Color.White) }
            }
        },
        floatingActionButton = {
            if (st.settings?.enabled == true) {
                val expanded by remember { derivedStateOf { grid.firstVisibleItemIndex < 4 } }
                ExtendedFloatingActionButton(
                    text = { Text("Sell", style = MkType.Label) }, icon = { Icon(Icons.Rounded.Add, null) },
                    expanded = expanded, onClick = { haptics.tick(); onSell() }, shape = MkShape.Lg, containerColor = Mk.Orange, contentColor = Mk.OnOrange,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Mk.Canvas,
    ) { pad ->
        if (st.settings?.enabled == false) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                MkEmptyState(Icons.Outlined.Storefront, "Second-hand is coming soon", "Buy and sell bikes, mobiles, furniture and more in ${city?.name ?: "your city"}. It opens here very soon.")
            }
            return@Scaffold
        }
        PullToRefreshBox(isRefreshing = st.refreshing, onRefresh = { st.refreshing = true; st.reload++ }, modifier = Modifier.padding(pad).fillMaxSize()) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), state = grid, modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = MkGutter, end = MkGutter, bottom = 112.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item("search", span = { GridItemSpan(maxLineSpan) }) {
                    SectionSearch(typing, { typing = it }, "Search bikes, mobiles, sofa...",
                        onSearch = { query = typing.trim(); focus.clearFocus() }, onClear = { typing = ""; query = "" }, Modifier.padding(top = 4.dp))
                }
                if (groups.isNotEmpty()) item("groups", span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(top = 6.dp)) {
                        groups.chunked(3).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { c ->
                                    EmojiTile(
                                        secondHandEmoji(c.slug, c.name), secondHandLabel(c.slug, c.name), c.imageUrl, group == c.id,
                                        count = st.counts?.get(c.id), modifier = Modifier.weight(1f),
                                    ) {
                                        haptics.tick()
                                        if (group == c.id) { group = null; type = null } else { group = c.id; type = null }
                                        filter = filter.copy(attrs = emptyMap())
                                    }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
                if (types.isNotEmpty()) item("types", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item("all") { MkPill("All", type == null, { type = null; filter = filter.copy(attrs = emptyMap()) }) }
                        items(types, key = { it.id }) { c ->
                            MkPill("${secondHandEmoji(c.slug, c.name)}  ${c.name}", type == c.id, { type = if (type == c.id) null else c.id; filter = filter.copy(attrs = emptyMap()) })
                        }
                    }
                }
                item("safety", span = { GridItemSpan(maxLineSpan) }) { SafetyStrip({ showSafety = true }, Modifier.padding(top = 4.dp), offers = true) }
                item("head", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(if (query.isNotBlank()) "Results" else picked?.let { secondHandLabel(it.slug, it.name) } ?: "Fresh near you", style = MkType.H2, color = Mk.Ink)
                        if (!st.loading) Text(
                            when {
                                st.items.isEmpty() -> "No items yet"
                                else -> "${st.total} ${if (st.total == 1L) "item" else "items"}" + if (st.fix != null && filter.sort == "auto") ", closest first" else ""
                            } + if (query.isNotBlank()) " for \"$query\"" else "",
                            style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item("filters") { FilterPill(filter.activeCount) { showFilters = true } }
                            items(SECOND_HAND_QUICK, key = { it.label }) { q -> MkPill(q.label, q.isOn(filter), { filter = q.toggle(filter) }) }
                            if (filtering) item("clear") { MkPill("Clear", false, ::clearAll, icon = Icons.Rounded.Close) }
                        }
                        if (st.fix == null) MkNotice(
                            "Turn on location to see what is near you.", Tone.Info, icon = Icons.Outlined.MyLocation, action = "Turn on",
                            onAction = { askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                        )
                    }
                }
                st.error?.let { e -> item("error", span = { GridItemSpan(maxLineSpan) }) { MkNotice(e, Tone.Danger, action = "Try again", onAction = { st.reload++ }) } }
                when {
                    st.loading -> items(4, key = { "sk$it" }) { ItemSkeleton() }
                    st.items.isEmpty() && st.error == null -> item("empty", span = { GridItemSpan(maxLineSpan) }) {
                        if (filtering) MkEmptyState(Icons.Outlined.SearchOff, "Nothing matches yet", "Try another word or group. New things are posted every day.", action = "Show everything", onAction = ::clearAll)
                        else SellInvite(
                            "♻️", "Sell what you don't use", "Bikes, mobiles, furniture, farm tools. Post free and meet buyers near your home.",
                            "Sell something", "item", onSell,
                        )
                    }
                    else -> {
                        items(st.items.size, key = { st.items[it].id }) { i ->
                            val l = st.items[i]
                            ItemGridCard(l, favs.has(l.id), onFav = { needLogin { favs.toggle(l.id) { m -> scope.launch { snackbar.showSnackbar(m) } } } }) { onOpenListing(l.id) }
                        }
                        if (st.items.size < st.total) item("more", span = { GridItemSpan(maxLineSpan) }) {
                            MkSecondaryButton(if (st.loadingMore) "Loading..." else "Show more", {
                                scope.launch { st.loadMore(city?.id, "item", type ?: group, query, filter) }
                            }, Modifier.fillMaxWidth(), enabled = !st.loadingMore)
                        }
                    }
                }
            }
        }
    }
    if (showSafety) SafetySheet { showSafety = false }
    if (showFilters) FilterSheet(
        start = filter, parent = groups.firstOrNull { it.id == group } ?: groups.firstOrNull(), subTypes = types, startSubType = type,
        haveLocation = st.fix != null, onDismiss = { showFilters = false },
        onApply = { f, sub -> filter = f; type = sub; showFilters = false },
    )
}

/** A Second-hand post in the two-column grid: a clean photo, and under it price, title, the one fact that matters, distance and age. */
@Composable
private fun ItemGridCard(l: MarketListing, fav: Boolean, onFav: () -> Unit, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Surface(onClick = onClick, interactionSource = src, shape = MkShape.Lg, color = Mk.Surface, border = MkHairline, modifier = Modifier.fillMaxWidth().pressScale(src)) {
        Column(Modifier.padding(7.dp)) {
            Box(Modifier.fillMaxWidth().height(132.dp).clip(MkShape.Md)) {
                ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName, "item"), Modifier.matchParentSize())
                HeartButton(fav, onFav, Modifier.align(Alignment.TopEnd), light = true)
            }
            // every line keeps its place, so two cards side by side are equally tall
            Column(Modifier.padding(start = 6.dp, end = 5.dp, top = 7.dp, bottom = 4.dp)) {
                lakhPrice(l.price, l.period)?.let { Text(it, style = MkType.Price, color = Mk.Ink, maxLines = 1) } ?: PriceText(l.price, l.period)
                Text(l.title, style = MkType.Label, color = Mk.Ink, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(itemFacts(l).orEmpty(), style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val where = listOfNotNull(l.distanceKm?.let { distanceText(it) } ?: l.locality?.takeIf { it.isNotBlank() }, postedAgo(l.publishedAt).ifBlank { null }).joinToString(" · ")
                Text(where, style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(Modifier.padding(top = 4.dp).heightIn(min = 22.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    when { l.featured -> MkTag("Featured", Tone.Gold); l.sellerVerified -> MkTag("Verified", Tone.Success, icon = Icons.Rounded.CheckCircle) }
                    if (l.hasVideo) MkTag("Video", Tone.Dark, icon = Icons.Rounded.PlayArrow)
                }
            }
        }
    }
}

@Composable
private fun ItemSkeleton() {
    Column(Modifier.fillMaxWidth().clip(MkShape.Lg).background(Mk.Surface)) {
        Box(Modifier.fillMaxWidth().height(170.dp).background(Mk.Sunken))
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth(0.5f).height(16.dp).clip(MkShape.Sm).background(Mk.Sunken))
            Box(Modifier.fillMaxWidth(0.8f).height(12.dp).clip(MkShape.Sm).background(Mk.Sunken))
        }
    }
}

// ================================================================================================ Property

/** Property: houses and rooms for rent, houses and shops to buy, plots and land. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PropertyScreen(
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onOpenListing: (String) -> Unit,
    onSell: () -> Unit,
    onSaved: () -> Unit = {},
    onMap: () -> Unit = {},
    onRequireLogin: () -> Unit = {},
) = MarketTheme {
    val city by sessionManager.selectedCity.collectAsState()
    val userIdNow by sessionManager.userId.collectAsState()
    val favs = rememberFavorites(userIdNow != null)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val haptics = rememberHaptics()
    val snackbar = remember { SnackbarHostState() }
    val list = rememberLazyListState()
    val topBarScroll = TopAppBarDefaults.pinnedScrollBehavior()

    var type by rememberSaveable { mutableStateOf<String?>(null) }
    var typing by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by remember { mutableStateOf(MarketFilter()) }
    var showFilters by remember { mutableStateOf(false) }
    var showSafety by remember { mutableStateOf(false) }

    // all property sits under one main category: the page filters by its types
    val st = rememberSection(sessionManager, "property", type, query, filter)
    val parent = st.cats.firstOrNull { it.parentId == null }
    val types = st.cats.filter { it.parentId != null && it.parentId == parent?.id }
    val picked = types.firstOrNull { it.id == type }
    val quick = propertyQuickChips(picked?.slug)
    val filtering = type != null || query.isNotBlank() || filter.activeCount > 0

    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) scope.launch { st.fix = currentFix(context) }
    }
    fun needLogin(go: () -> Unit) { if (userIdNow == null) onRequireLogin() else go() }
    fun clearAll() { type = null; typing = ""; query = ""; filter = MarketFilter(); focus.clearFocus() }

    Scaffold(
        modifier = Modifier.nestedScroll(topBarScroll.nestedScrollConnection),
        topBar = {
            MkTopBar("Property", onBack, subtitle = city?.name, scroll = topBarScroll) {
                IconButton(onClick = onMap) { Icon(Icons.Outlined.Map, "City map", tint = Color.White) }
                IconButton(onClick = { needLogin(onSaved) }) { Icon(Icons.Outlined.FavoriteBorder, "Saved", tint = Color.White) }
            }
        },
        floatingActionButton = {
            if (st.settings?.enabled == true) {
                val expanded by remember { derivedStateOf { list.firstVisibleItemIndex < 3 } }
                ExtendedFloatingActionButton(
                    text = { Text("Post property", style = MkType.Label) }, icon = { Icon(Icons.Rounded.Add, null) },
                    expanded = expanded, onClick = { haptics.tick(); onSell() }, shape = MkShape.Lg, containerColor = Mk.Orange, contentColor = Mk.OnOrange,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = Mk.Canvas,
    ) { pad ->
        if (st.settings?.enabled == false) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) {
                MkEmptyState(Icons.Outlined.Home, "Property is coming soon", "Houses, rooms, shops and plots in ${city?.name ?: "your city"}, from people you can trust. It opens here very soon.")
            }
            return@Scaffold
        }
        PullToRefreshBox(isRefreshing = st.refreshing, onRefresh = { st.refreshing = true; st.reload++ }, modifier = Modifier.padding(pad).fillMaxSize()) {
            LazyColumn(state = list, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 112.dp)) {
                item("search") {
                    SectionSearch(typing, { typing = it }, "Area, road or landmark",
                        onSearch = { query = typing.trim(); focus.clearFocus() }, onClear = { typing = ""; query = "" },
                        Modifier.padding(horizontal = MkGutter).padding(top = 4.dp))
                }
                if (types.isNotEmpty()) item("types") {
                    LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 14.dp)) {
                        item("all") {
                            EmojiTile(propertyEmoji(null), "All", null, type == null, count = parent?.let { st.counts?.get(it.id) }, modifier = Modifier.width(112.dp)) {
                                haptics.tick(); type = null; filter = MarketFilter(radiusKm = filter.radiusKm, sort = filter.sort)
                            }
                        }
                        items(types, key = { it.id }) { c ->
                            EmojiTile(propertyEmoji(c.slug), propertyLabel(c.slug, c.name), c.imageUrl, type == c.id, count = st.counts?.get(c.id), modifier = Modifier.width(112.dp)) {
                                haptics.tick()
                                type = if (type == c.id) null else c.id
                                // each type has its own details: start its quick filters fresh
                                filter = MarketFilter(radiusKm = filter.radiusKm, sort = filter.sort)
                            }
                        }
                    }
                }
                item("quick") {
                    LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                        item("filters") { FilterPill(filter.activeCount) { showFilters = true } }
                        items(quick, key = { it.label }) { q -> MkPill(q.label, q.isOn(filter), { haptics.tick(); filter = q.toggle(filter) }) }
                        if (filtering) item("clear") { MkPill("Clear", false, ::clearAll, icon = Icons.Rounded.Close) }
                    }
                }
                item("head") {
                    Column(Modifier.padding(horizontal = MkGutter).padding(top = 18.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                when {
                                    st.loading -> picked?.let { propertyLabel(it.slug, it.name) } ?: "Near you"
                                    st.items.isEmpty() -> "No posts yet"
                                    else -> "${st.total} ${if (st.total == 1L) "post" else "posts"}" + if (st.fix != null) " near you" else ""
                                } + if (query.isNotBlank()) " for \"$query\"" else "",
                                style = MkType.H2, color = Mk.Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                when (filter.serverSort(st.fix != null)) { "nearest" -> "Nearest first"; "price_low" -> "Lowest price"; "price_high" -> "Highest price"; else -> "Newest first" },
                                style = MkType.Caption, color = Mk.Ink3,
                            )
                        }
                        if (st.fix == null) MkNotice(
                            "Turn on location to see houses near you first.", Tone.Info, icon = Icons.Outlined.MyLocation, action = "Turn on",
                            onAction = { askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) },
                        )
                    }
                }
                st.error?.let { e -> item("error") { MkNotice(e, Tone.Danger, Modifier.padding(horizontal = MkGutter, vertical = 8.dp), action = "Try again", onAction = { st.reload++ }) } }
                when {
                    st.loading -> items(3, key = { "sk$it" }) { ListingSkeleton(Modifier.padding(horizontal = MkGutter, vertical = 6.dp)) }
                    st.items.isEmpty() && st.error == null -> item("empty") {
                        Column(Modifier.padding(horizontal = MkGutter, vertical = 8.dp)) {
                            if (filtering) MkEmptyState(Icons.Outlined.SearchOff, "No posts match", "Try another type or remove a filter. New houses are posted every week.", action = "Show all property", onAction = ::clearAll)
                            else SellInvite(
                                "🏠", "Have a house, room or shop?", "Rent it out or sell it. Post free and people near you see it first.",
                                "Post property free", "property", onSell,
                            )
                        }
                    }
                    else -> {
                        items(st.items, key = { it.id }) { l ->
                            PropertyRowCard(
                                l, favs.has(l.id), Modifier.padding(horizontal = MkGutter, vertical = 6.dp).animateItem(),
                                onFav = { needLogin { favs.toggle(l.id) { m -> scope.launch { snackbar.showSnackbar(m) } } } },
                            ) { onOpenListing(l.id) }
                        }
                        if (st.items.size < st.total) item("more") {
                            MkSecondaryButton(if (st.loadingMore) "Loading..." else "Show more", {
                                scope.launch { st.loadMore(city?.id, "property", type, query, filter) }
                            }, Modifier.fillMaxWidth().padding(horizontal = MkGutter, vertical = 8.dp), enabled = !st.loadingMore)
                        }
                    }
                }
                item("safety") { SafetyStrip({ showSafety = true }, Modifier.padding(horizontal = MkGutter).padding(top = 16.dp)) }
            }
        }
    }
    if (showSafety) SafetySheet { showSafety = false }
    if (showFilters) FilterSheet(
        start = filter, parent = parent, subTypes = types, startSubType = type, haveLocation = st.fix != null,
        onDismiss = { showFilters = false },
        onApply = { f, sub -> filter = f; type = sub; showFilters = false },
    )
}

/** A property post as one big photo: who posted it on top; price, what it is and where on the photo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PropertyRowCard(l: MarketListing, fav: Boolean, modifier: Modifier = Modifier, onFav: () -> Unit, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Surface(onClick = onClick, interactionSource = src, shape = MkShape.Sheet, color = Mk.Surface, border = MkHairline, modifier = modifier.fillMaxWidth().pressScale(src, 0.985f)) {
        Column(Modifier.padding(8.dp)) {
            Box(Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(20.dp))) {
                ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName, "property"), Modifier.matchParentSize())
                HeartButton(fav, onFav, Modifier.align(Alignment.TopEnd).padding(2.dp), light = true)
            }
            Column(Modifier.padding(start = 8.dp, end = 6.dp, top = 9.dp, bottom = 6.dp)) {
                FlowRow(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (posterOf(l)) {
                        "Owner" -> MkTag("Owner", Tone.Success)
                        "Broker" -> MkTag("Broker", Tone.Gold)
                        "Builder" -> MkTag("Builder", Tone.Info)
                    }
                    if (l.sellerVerified) MkTag("Verified", Tone.Brand, icon = Icons.Rounded.CheckCircle)
                    if (l.featured) MkTag("Featured", Tone.Gold)
                    if (l.photoCount > 1) MkTag("${l.photoCount} photos", Tone.Dark)
                    else if (l.hasVideo) MkTag("Video", Tone.Dark, icon = Icons.Rounded.PlayArrow)
                }
                lakhPrice(l.price, l.period)?.let { Text(it, style = MkType.PriceLg, color = Mk.Ink, maxLines = 1) } ?: PriceText(l.price, l.period, style = MkType.PriceLg)
                Text(propertyFacts(l) ?: l.title, style = MkType.Title, color = Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (propertyFacts(l) != null) Text(l.title, style = MkType.BodySm, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val where = listOfNotNull(l.locality?.takeIf { it.isNotBlank() }, l.distanceKm?.let { distanceText(it) }, postedAgo(l.publishedAt).ifBlank { null }).joinToString(" · ")
                if (where.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Place, null, tint = Mk.Ink3, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(where, style = MkType.BodySm, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ================================================================================================ shared parts

/** A picture tile with a short name on it (Mobiles, Bikes, Rent, PG...). The whole tile is one button. Tap again to clear. */
@Composable
private fun EmojiTile(emoji: String, label: String, imageUrl: String?, selected: Boolean, count: Long?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val src = remember { MutableInteractionSource() }
    Column(
        modifier.height(104.dp).pressScale(src, 0.95f).clip(MkShape.Md).background(if (selected) Mk.Brand else if (imageUrl != null) Mk.Surface else com.example.ui.components.pastelFor(label))
            .selectable(selected = selected, interactionSource = src, indication = null, role = Role.Tab, onClick = onClick).padding(5.dp),
    ) {
        // picture on top, words on a plain strip under it
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (imageUrl != null) ListingImage(imageUrl, null, Icons.Outlined.Sell, Modifier.matchParentSize().clip(RoundedCornerShape(13.dp)))
            else Text(emoji, fontSize = 32.sp, lineHeight = 40.sp, modifier = Modifier.align(Alignment.Center))
            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = if (imageUrl != null) Mk.Brand else Color.White, modifier = Modifier.align(Alignment.TopStart).padding(3.dp).size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(if (imageUrl != null) Color.White else Color.Transparent))
            if (count != null && count > 0) Text(
                "$count", style = MkType.Caption, fontWeight = FontWeight.Bold, color = if (selected) Mk.Brand else Mk.Ink2, maxLines = 1,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.9f))
                    .padding(horizontal = 7.dp, vertical = 1.dp).testTag("tile_count"),
            )
        }
        // the whole name, on two short lines when it is long ("House for rent")
        Text(
            label, style = MkType.Label, lineHeight = 15.sp, color = if (selected) Color.White else Mk.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 4.dp, top = 3.dp, bottom = 2.dp),
        )
    }
}

@Composable
private fun SectionSearch(text: String, onChange: (String) -> Unit, hint: String, onSearch: () -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = text, onValueChange = onChange, singleLine = true, shape = MkShape.Lg, textStyle = MkType.Body.copy(color = Mk.Ink),
        placeholder = { Text(hint, style = MkType.Body, color = Mk.Ink3) },
        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Mk.Ink2) },
        trailingIcon = { if (text.isNotEmpty()) IconButton(onClick = onClear) { Icon(Icons.Rounded.Close, "Clear search", tint = Mk.Ink2) } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Mk.Brand, unfocusedBorderColor = Mk.Line,
            focusedContainerColor = Mk.Surface, unfocusedContainerColor = Mk.Surface, cursorColor = Mk.Brand,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
    )
}

/** Shown when a section has no posts yet: what to post, and one button to post it. */
@Composable
private fun SellInvite(emoji: String, title: String, body: String, button: String, section: String, onSell: () -> Unit) {
    MkCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 34.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MkType.H2, color = Mk.Ink)
                Text(body, style = MkType.BodySm, color = Mk.Ink2)
            }
        }
        Spacer(Modifier.height(14.dp))
        MkPrimaryButton(button, onSell, Modifier.fillMaxWidth(), icon = Icons.Rounded.Add)
        Spacer(Modifier.height(6.dp))
        Text("Every post is checked by Myzaar. " + phoneNote(section), style = MkType.Caption, color = Mk.Ink3)
    }
}
