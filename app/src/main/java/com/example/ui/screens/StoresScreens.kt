package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.foundation.border
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ShoppingBasket
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.data.repository.AddToCartResult
import com.example.data.repository.SndmartRepository
import com.example.data.repository.StoresRepository
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Set by "Add" in the search results for a product that needs a size / customising: the shop screen opens its sheet. */
internal object PendingStoreAdd { var productId: String? = null }

// Stores screens: home (search, categories, nearby shops), the shops of one category, and one shop.
// Everything is decided by the server; these only show it. Same flow as the website.

private val SORTS = listOf("cheapest" to "Cheapest", "nearest" to "Nearest", "relevance" to "Best match")

/** Third/fourth tab pill of the Stores screen: Stores (current) · Hotel Food · Quick Helper. */
@Composable
private fun StoresModeTabs(helperOn: Boolean, onFood: () -> Unit, onHelper: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = SurfaceVariantLight, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Surface(shape = RoundedCornerShape(11.dp), color = androidx.compose.ui.graphics.Color(0xFFDCFCE7), shadowElevation = 2.dp, modifier = Modifier.weight(1f)) {
                Box(Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) { Text("Grocery", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = androidx.compose.ui.graphics.Color(0xFF15803D)) }
            }
            Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable(onClick = onFood).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text("Hotel Food", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextSecondary)
            }
            if (helperOn) Box(Modifier.weight(1f).clip(RoundedCornerShape(11.dp)).clickable(onClick = onHelper).padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                Text("Quick Helper", fontWeight = FontWeight.Medium, fontSize = 13.sp, color = TextSecondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StoresScreen(
    repository: SndmartRepository,
    cityId: String?,
    cityName: String?,
    helperOn: Boolean,
    onOpenCategory: (String) -> Unit,
    onOpenStore: (String) -> Unit,
    onOpenGrocery: () -> Unit,
    onOpenFood: () -> Unit,
    onOpenHelper: () -> Unit,
    onOpenAddresses: () -> Unit,
    onNotAvailable: () -> Unit,
    onOpenQuotes: () -> Unit = {},
    onChangeCity: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenWallet: () -> Unit = {},
    onOpenReferEarn: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
    onOpenMarket: (() -> Unit)? = null
) {
    val cfg by produceState<StoresConfig?>(null, cityId) { value = StoresRepository.getConfig(cityId, force = true) }
    var loc by remember { mutableStateOf<StoreLoc?>(null) }
    var locDone by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { loc = StoresRepository.customerLocation(repository); locDone = true }
    LaunchedEffect(cfg) { if (cfg != null && cfg?.enabled != true) onNotAvailable() }

    var stores by remember { mutableStateOf<List<StoreListItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var catId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(cityId, cfg?.enabled, locDone, loc, retry, catId) {
        val id = cityId ?: return@LaunchedEffect
        if (cfg?.enabled != true || !locDone) return@LaunchedEffect
        error = null
        // last list seen shows at once; the fresh one replaces it (and the first shops' menus load in the background)
        stores = StoresRepository.peekStores(id, loc, catId)
        StoresRepository.listStores(id, loc, catId)
            .onSuccess { stores = it; StoresRepository.prefetchMenus(it.map { s -> s.storeId }) }
            .onFailure { if (stores == null) error = it.message }
    }

    var text by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("cheapest") }
    var hits by remember { mutableStateOf<List<StoreProductHit>?>(null) }
    LaunchedEffect(text) { delay(350); query = text.trim() }
    LaunchedEffect(cityId, cfg?.enabled, locDone, loc, query, sort) {
        val id = cityId ?: return@LaunchedEffect
        if (cfg?.enabled != true || !locDone || query.length < 2) { hits = null; return@LaunchedEffect }
        StoresRepository.search(id, loc, query, sort).onSuccess { hits = it; if (it.isNotEmpty()) ShopPrefs.addStoreSearch(query) }.onFailure { error = it.message }
    }
    // favourites, past orders and the filter chips of the shop list (StoresKit.kt)
    val kit = rememberStoreKit(repository)
    val recent by rememberShopPrefs().recentStoreSearches.collectAsState()

    val cartNow by repository.hotelCart.collectAsState()
    val addScope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var conflict by remember { mutableStateOf<AddToCartResult.HotelConflict?>(null) }
    var conflictShop by remember { mutableStateOf("") }
    fun addFromSearch(h: StoreProductHit) {
        addScope.launch {
            StoresRepository.getMenu(h.storeId).onSuccess { m ->
                val p = m.products.firstOrNull { it.id == h.productId }
                when {
                    p == null || !p.isAvailable -> android.widget.Toast.makeText(ctx, "This product is not available right now", android.widget.Toast.LENGTH_SHORT).show()
                    !m.isOpen -> android.widget.Toast.makeText(ctx, "${m.name} is closed now", android.widget.Toast.LENGTH_SHORT).show()
                    p.isCustomizable || p.hasVariants -> { PendingStoreAdd.productId = p.id; onOpenStore(h.storeId) }
                    else -> {
                        repository.sessionManager.cacheCartProductSnapshot(p.id, null, p.name, p.imageUrl, p.unit)
                        val res = repository.addToCart(productId = p.id, vendorId = h.storeId, cityId = cityId, quantityDelta = p.minOrderQty, isHotel = true)
                        if (res is AddToCartResult.HotelConflict) { conflictShop = h.storeName; conflict = res }
                        else android.widget.Toast.makeText(ctx, "${p.name} added", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
            }.onFailure { android.widget.Toast.makeText(ctx, it.message ?: "Could not add", android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    conflict?.let { c ->
        AlertDialog(
            modifier = com.example.ui.components.globalTapFeedbackModifier,
            onDismissRequest = { conflict = null }, title = { Text("Replace your cart?") },
            text = { Text("Your cart already has the most shops you can order from at once (3). Clear it and add from $conflictShop?") },
            confirmButton = { TextButton(onClick = { repository.forceClearHotelCartAndAdd(c.pendingItem); conflict = null }) { Text("Clear & Add") } },
            dismissButton = { TextButton(onClick = { conflict = null }) { Text("Cancel") } }
        )
    }
    val shopsRaw = stores.orEmpty()
    var cardInfo by remember { mutableStateOf<Map<String, StoreCardInfo>>(emptyMap()) }
    LaunchedEffect(stores) { val id = cityId; cardInfo = if (id != null && stores != null) StoresRepository.cardInfo(id, shopsRaw) else emptyMap() }
    val shops = remember(stores) { stores.orEmpty().sortedWith(compareBy<StoreListItem>({ !it.isOpen }, { it.distanceKm ?: 999.0 }, { it.name })) }
    val searching = query.length >= 2

    val unread by repository.sessionManager.unreadNotificationCount.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var allCategoriesOpen by remember { mutableStateOf(false) }
    val homeCtx = androidx.compose.ui.platform.LocalContext.current
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var banners by remember(cityId) { mutableStateOf(repository.getCachedPromoBanners(cityId, "stores")?.takeIf { it.isNotEmpty() } ?: repository.getCachedPromoBanners(cityId, "grocery") ?: emptyList()) }
    // Banners made for the Stores tab; until the city adds any, the Grocery home banners show here
    LaunchedEffect(cityId) { val id = cityId ?: return@LaunchedEffect; banners = repository.getPromoBanners(id, "stores").ifEmpty { repository.getPromoBanners(id, "grocery") } }
    if (menuOpen) HomeMenuSheet(
        items = listOf("My price quotes" to onOpenQuotes, "Wallet" to onOpenWallet, "Refer & Earn" to onOpenReferEarn, "Help & Support" to onOpenHelp, "Chat on WhatsApp" to { openSupportWhatsApp(homeCtx) }),
        onDismiss = { menuOpen = false }
    )
    if (allCategoriesOpen) ModalBottomSheet(modifier = com.example.ui.components.globalTapFeedbackModifier, onDismissRequest = { allCategoriesOpen = false }, containerColor = androidx.compose.ui.graphics.Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp).testTag("all_categories_sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("All categories", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            val all = cfg?.categories.orEmpty()
            all.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c -> Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { RoundCat(c.name, c.imageUrl, catId == c.id) { catId = c.id; allCategoriesOpen = false } } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Scaffold(topBar = {
        HomeBrandHeader(
            cityName = cityName, unreadCount = unread, onMenu = { menuOpen = true }, onCity = onChangeCity,
            onBell = onOpenNotifications, onWhatsApp = { openSupportWhatsApp(homeCtx) }
        )
    }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).testTag("stores_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            item { HomeModeTabs(foodSelected = false, groceryTitle = "Stores", grocerySub = "Local shops", helperOn = helperOn, onGrocery = {}, onFood = onOpenFood, onHelper = onOpenHelper, marketCityId = cityId, onMarket = onOpenMarket) }
            item { com.example.remote.RemoteBlocksStrip("stores", onScreen = { com.example.remote.RemoteActions.open(it) }, modifier = Modifier.offset(x = (-16).dp)) }
            item { HomePillSearch(value = text, onChange = { text = it }, hint = "Search products, stores or food", tag = "stores_search") }
            if (text.isBlank() && recent.isNotEmpty()) item(key = "recent_searches") { RecentSearchesRow(recent, onPick = { text = it }, onClear = { ShopPrefs.clearStoreSearches() }) }
            // Greeting card with live numbers, "My price quotes" and favourites (StoresKit.kt)
            if (!searching) item(key = "stores_hero") {
                StoresHero(
                    DayPart.at(java.time.LocalTime.now().hour), cityName, stores, cfg?.radiusKm ?: 5.0, onOpenQuotes,
                    favCount = kit.favs.size, favOn = kit.filters.favourites
                ) { kit.setFilters(kit.filters.copy(favourites = !kit.filters.favourites)) }
            }
            if (!searching && banners.isNotEmpty()) item {
                com.example.ui.components.PromoBannerCarousel(banners = banners, onOpen = { b -> val t = b.linkValue; if (b.linkType == "url" && t != null && t.startsWith("https://")) runCatching { uriHandler.openUri(t) } else if (b.linkType == "category" && t != null) catId = t }, modifier = Modifier)
            }
            // Sponsored card under the banners (City Admin: placement "Stores home")
            if (!searching) item { com.example.ui.components.SponsoredSlot(repository, cityId, "stores_home") }
            if (locDone && loc == null) item {
                Surface(shape = RoundedCornerShape(14.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenAddresses)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = NaturalPrimary)
                        Column(Modifier.weight(1f)) {
                            Text("Add your address", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Then we show the shops nearest to you first.", fontSize = 12.sp, color = TextMuted)
                        }
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
                    }
                }
            }
            error?.let { msg ->
                item {
                    Surface(shape = RoundedCornerShape(12.dp), color = androidx.compose.ui.graphics.Color(0xFFFEE2E2), modifier = Modifier.fillMaxWidth().clickable { retry++ }) {
                        Text("$msg  (tap to retry)", color = ErrorRed, fontSize = 13.sp, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            if (!searching && cfg?.categories.orEmpty().isNotEmpty()) item { SkSectionTitle("Shop by category", sub = "${cfg?.categories.orEmpty().size} categories", action = "See all") { allCategoriesOpen = true } }
            if (!searching && cfg?.categories.orEmpty().isNotEmpty()) item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.testTag("store_category_row")) {
                    item { RoundCat("All Categories", null, catId == null) { catId = null } }
                    items(cfg?.categories.orEmpty(), key = { it.id }) { c -> RoundCat(c.name, c.imageUrl, catId == c.id) { catId = c.id } }
                    item { RoundCat("More", null, false) { allCategoriesOpen = true } }
                }
            }
            if (searching) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(SORTS) { (k, label) -> StoreChip(label, sort == k) { sort = k } } }
                }
                if (hits == null) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Sk.Brand, trackColor = Sk.BrandSoft) }
                hits?.let { list ->
                    if (list.isEmpty()) item { StoresEmpty("Nothing found", "No shop near you has “$query” right now.") }
                    list.firstOrNull()?.let { first ->
                        if (first.isAlternative) item { Text("No exact match for “$query”. You may like these${first.hint?.let { " (we understood “$it”)" } ?: ""}:", fontSize = 13.sp, color = TextMuted, modifier = Modifier.testTag("search_alternatives")) }
                        else if (first.hint != null) item { Text("Showing results for “${first.hint}”", fontSize = 13.sp, color = TextMuted, modifier = Modifier.testTag("search_hint")) }
                    }
                    items(list, key = { it.storeId + ":" + it.productId }) { h -> StoreProductRow(h, onAdd = { addFromSearch(h) }) { onOpenStore(h.storeId) } }
                }
            } else {
                if (catId == null && cfg?.replaceGrocery == true) item {
                    Surface(shape = RoundedCornerShape(16.dp), color = NaturalPrimaryContainer, border = BorderStroke(1.dp, NaturalPrimary.copy(alpha = 0.3f)), modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenGrocery).testTag("snd_mart_store_card")) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StorePhoto(null, 56)
                            Column(Modifier.weight(1f)) {
                                Text("SND Mart Store", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("Fresh groceries & fruits from SND Mart", fontSize = 12.sp, color = TextMuted)
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
                        }
                    }
                }
                // Favourite shops and "Shop again" (only on the all-categories view, when there is something to show)
                if (catId == null) {
                    val favShops = shops.filter { it.storeId in kit.favs }
                    if (favShops.isNotEmpty()) item(key = "shop_favourites_rail") {
                        ShopRail("Your favourite shops", "Saved on this phone", favShops, { null }, onOpenStore, "shop_favourites_rail")
                    }
                    val again = shops.filter { (kit.ordered[it.storeId] ?: 0) > 0 }.sortedByDescending { kit.ordered[it.storeId] ?: 0 }
                    if (again.isNotEmpty()) item(key = "shop_again_rail") {
                        ShopRail("Shop again", "From your delivered orders", again, { s -> "${kit.ordered[s.storeId]}× ordered" }, onOpenStore, "shop_again_rail")
                    }
                }
                val title = cfg?.categories?.firstOrNull { it.id == catId }?.name ?: "Recommended shops"
                val shown = applyStoreFilters(shops, kit.filters, cardInfo, kit.favs)
                item(key = "shops_title") { SkSectionTitle(title, sub = if (shops.isNotEmpty()) "${shops.size} shop${if (shops.size == 1) "" else "s"} near you" else null) }
                if (shops.isNotEmpty()) stickyHeader(key = "store_filters") { StoreFilterBar(kit, hasLocation = loc != null, resultCount = shown.size) }
                if (stores == null && error == null) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Sk.Brand, trackColor = Sk.BrandSoft) }
                if (stores != null && shops.isEmpty()) item { StoresEmpty("No shops here yet", "We show shops within ${(cfg?.radiusKm ?: 5.0).toInt()} km of you. Please check again soon.") }
                if (shops.isNotEmpty() && shown.isEmpty()) item(key = "store_filters_empty") {
                    SkEmpty("🛍️", "No shops match", "Try removing a filter to see more shops.", action = "Clear filters", onAction = { kit.setFilters(StoreFilters()) }, tag = "store_filters_empty")
                }
                items(shown, key = { it.storeId }) { s ->
                    StoreCard(s, cardInfo[s.storeId], isFav = s.storeId in kit.favs, onToggleFav = { ShopPrefs.toggleShop(s.storeId) }, orderedCount = kit.ordered[s.storeId] ?: 0) { onOpenStore(s.storeId) }
                }
                if (shown.isNotEmpty()) item {
                    StoresFootnote("Open shops first" + (if (loc != null) " · nearest first" else "") + " · within ${(cfg?.radiusKm ?: 5.0).toInt()} km")
                }
            }
        }
    }
}

/** Round shop-category icon (image from the City Admin, first letter when there is none); a purple ring when chosen. */
@Composable
private fun RoundCat(name: String, imageUrl: String?, selected: Boolean, onClick: () -> Unit) {
    Column(Modifier.width(76.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 4.dp).testTag("store_round_category"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(66.dp)
                .then(if (selected) Modifier.border(2.5.dp, Sk.cta, androidx.compose.foundation.shape.CircleShape) else Modifier.border(1.dp, Sk.BrandLine, androidx.compose.foundation.shape.CircleShape))
                .padding(if (selected) 4.dp else 0.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Sk.BrandSoft, Sk.BrandLine))),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) AsyncImage(imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else if (name == "All Categories") Icon(Icons.Filled.ShoppingBasket, contentDescription = null, tint = Sk.Brand, modifier = Modifier.size(28.dp))
            else if (name == "More") Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = Sk.Brand, modifier = Modifier.size(28.dp))
            else Text(name.take(1), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Sk.Brand)
        }
        Text(name, fontSize = 12.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (selected) Sk.Brand else TextSecondary, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 14.sp)
    }
}

@Composable
private fun CategoryCard(c: StoreCategory, modifier: Modifier, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = modifier.clickable(onClick = onClick).testTag("store_category_card")) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(Modifier.fillMaxWidth().height(72.dp).clip(RoundedCornerShape(12.dp)).background(NaturalPrimaryContainer), contentAlignment = Alignment.Center) {
                if (c.imageUrl != null) AsyncImage(c.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Text(c.name.take(1), fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = NaturalPrimary)
            }
            Spacer(Modifier.height(4.dp))
            Text(c.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
            if (c.nameKn != null) Text(c.nameKn, fontSize = 12.sp, color = TextMuted, maxLines = 1)
            Text("${c.storeCount} shop${if (c.storeCount == 1) "" else "s"}", fontSize = 12.sp, color = TextMuted)
        }
    }
}

@Composable
private fun StoresEmpty(title: String, text: String) {
    SkEmpty("🏪", title, text)
}

/** The shops of one category: open first, the nearest on top (marked "Nearest"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreCategoryScreen(
    repository: SndmartRepository, cityId: String?, categoryId: String,
    onBack: () -> Unit, onOpenStore: (String) -> Unit
) {
    val cfg by produceState<StoresConfig?>(null, cityId) { value = StoresRepository.getConfig(cityId) }
    var stores by remember { mutableStateOf<List<StoreListItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(cityId, categoryId, retry) {
        val id = cityId ?: return@LaunchedEffect
        error = null
        val loc = StoresRepository.customerLocation(repository)
        StoresRepository.peekStores(id, loc, categoryId)?.let { stores = it }
        StoresRepository.listStores(id, loc, categoryId)
            .onSuccess { stores = it; StoresRepository.prefetchMenus(it.map { s -> s.storeId }) }
            .onFailure { if (stores == null) error = it.message }
    }
    val cat = cfg?.categories?.firstOrNull { it.id == categoryId }
    var catInfo by remember { mutableStateOf<Map<String, StoreCardInfo>>(emptyMap()) }
    LaunchedEffect(stores) { val id = cityId; val list = stores; catInfo = if (id != null && list != null) StoresRepository.cardInfo(id, list) else emptyMap() }
    val favShops by rememberShopPrefs().favShops.collectAsState()
    val ordered = rememberOrderedVendors(repository)
    Scaffold(topBar = {
        TopAppBar(
            title = { Column { Text(cat?.name ?: "Shops", fontWeight = FontWeight.Bold); if (cat?.nameKn != null) Text(cat.nameKn, fontSize = 12.sp, color = TextMuted) } },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).testTag("store_category_screen"), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            error?.let { msg -> item { Text("$msg  (tap to retry)", color = ErrorRed, modifier = Modifier.clickable { retry++ }) } }
            if (stores == null && error == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (stores != null && stores!!.isEmpty()) item { StoresEmpty("No shops here yet", "We show shops within ${(cfg?.radiusKm ?: 5.0).toInt()} km of you.") }
            items(stores.orEmpty(), key = { it.storeId }) { s ->
                StoreCard(s, catInfo[s.storeId], isFav = s.storeId in favShops, onToggleFav = { ShopPrefs.toggleShop(s.storeId) }, orderedCount = ordered[s.storeId] ?: 0) { onOpenStore(s.storeId) }
            }
        }
    }
}

/** One shop: its details, its products by category, and the cart (one shop at a time, like a hotel). */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StoreDetailScreen(repository: SndmartRepository, cityId: String?, storeId: String, onBack: () -> Unit, onCheckout: () -> Unit, onOpenQuotes: () -> Unit = {}) {
    var menu by remember { mutableStateOf<StoreMenu?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var cat by remember { mutableStateOf<String?>(null) } // null = Recommended
    var find by remember { mutableStateOf("") }
    // product order + "On offer" filter, and the heart in the top bar (StoresKit.kt)
    var productSort by remember { mutableStateOf(ProductSort.RECOMMENDED) }
    var offersOnly by remember { mutableStateOf(false) }
    val favShops by rememberShopPrefs().favShops.collectAsState()
    val cart by repository.hotelCart.collectAsState()
    var conflict by remember { mutableStateOf<AddToCartResult.HotelConflict?>(null) }
    var customising by remember { mutableStateOf<StoreMenuProduct?>(null) }
    var quoting by remember { mutableStateOf<StoreMenuProduct?>(null) }
    // the shop delivery fee of the city rule (1 shop, within the base distance), shown on the shop page
    val deliveryFee by produceState<Double?>(null, cityId) { value = cityId?.let { StoresRepository.getCheckoutFees(it, 0.0, 0.0)?.deliveryFee } }
    val quoteContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(storeId, retry) {
        error = null
        // last menu seen shows at once; the fresh one replaces it a moment later
        StoresRepository.peekMenu(storeId)?.let { menu = it }
        StoresRepository.getMenu(storeId).onSuccess { menu = it; StoresRepository.rememberStore(storeId) }.onFailure { if (menu == null) error = it.message }
    }
    val m = menu
    val rating by produceState<com.example.data.model.StoreRatingSummary?>(null, storeId) { value = StoresRepository.ratingSummary(storeId) }
    LaunchedEffect(m) {
        val want = PendingStoreAdd.productId
        if (m != null && want != null) { PendingStoreAdd.productId = null; m.products.firstOrNull { it.id == want && it.isAvailable }?.takeIf { m.isOpen }?.let { customising = it } }
    }
    val mine = cart.filter { it.vendorId == storeId }
    fun qty(id: String) = mine.filter { it.productId == id }.sumOf { it.quantity }
    val priceOf = { id: String -> m?.products?.firstOrNull { it.id == id }?.price ?: 0.0 }
    fun lineUnit(ci: com.example.data.model.CartItem): Double {
        val p = m?.products?.firstOrNull { it.id == ci.productId }
        val extra = if (!ci.customNote.isNullOrBlank() || !ci.customPhotoPath.isNullOrBlank()) (p?.customExtraCharge ?: 0.0) else 0.0
        return (p?.variants?.firstOrNull { it.id == ci.variantId }?.price ?: p?.price ?: 0.0) + extra
    }
    val cartCount = mine.sumOf { it.quantity }
    val cartTotal = mine.sumOf { lineUnit(it) * it.quantity }
    val cartSaved = cartSavings(mine.filter { it.variantId == null }.map { ci -> m?.products?.firstOrNull { it.id == ci.productId } to ci.quantity })
    fun change(p: StoreMenuProduct, delta: Int) {
        if (delta > 0) repository.sessionManager.cacheCartProductSnapshot(p.id, null, p.name, p.imageUrl, p.unit)
        // a shop's minimum order: the first add brings the minimum, and going below it removes the line
        val cur = qty(p.id)
        var d = delta
        if (delta > 0 && cur == 0) d = p.minOrderQty
        if (delta < 0 && cur > 0 && cur - 1 < p.minOrderQty) d = -cur
        val res = repository.addToCart(productId = p.id, vendorId = storeId, cityId = cityId, quantityDelta = d, isHotel = true)
        if (res is AddToCartResult.HotelConflict) conflict = res
    }
    fun addCustom(p: StoreMenuProduct, note: String?, photo: String?, q: Int, variantId: String?) {
        // a plain customisable product already in the cart: only its message / photo change
        if (!p.hasVariants && qty(p.id) > 0) { repository.setCartCustomization(p.id, null, note, photo); return }
        val label = p.availableVariants.firstOrNull { it.id == variantId }?.label
        repository.sessionManager.cacheCartProductSnapshot(p.id, variantId, if (label != null) "${p.name} - $label" else p.name, p.imageUrl, p.unit)
        val res = repository.addToCart(productId = p.id, vendorId = storeId, cityId = cityId, variantId = variantId, quantityDelta = q, isHotel = true, customNote = note, customPhotoPath = photo)
        if (res is AddToCartResult.HotelConflict) conflict = res
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text(m?.name ?: "Shop", fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis); if (m?.categoryName != null) Text(m.categoryName, fontSize = 12.sp, color = TextMuted) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = {
                    val fav = storeId in favShops
                    IconButton(onClick = { ShopPrefs.toggleShop(storeId) }, modifier = Modifier.testTag("store_detail_fav")) {
                        Icon(if (fav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = if (fav) "Remove from favourites" else "Add to favourites", tint = if (fav) Sk.Rose else LocalContentColor.current)
                    }
                    IconButton(onClick = {
                        val name = m?.name ?: "this shop"
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, "Shop at $name on SND Mart!\nhttps://sndmart.in/stores/s/$storeId")
                        }
                        runCatching { quoteContext.startActivity(android.content.Intent.createChooser(send, "Share $name")) }
                    }, modifier = Modifier.testTag("store_detail_share")) { Icon(Icons.Filled.Share, contentDescription = "Share shop") }
                }
            )
        },
        bottomBar = { StoreBottomBar(m?.phone, cartCount, cartTotal, savings = cartSaved, onCheckout = onCheckout) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).testTag("store_detail_screen"), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            error?.let { msg -> item { Text("$msg  (tap to retry)", color = ErrorRed, modifier = Modifier.clickable { retry++ }) } }
            if (m == null && error == null) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (m != null) {
                item { StoreHero(m) }
                item { StoreInfoCard(m, rating) }
                item { StoreInfoStrip(m, deliveryFee) }
                rating?.takeIf { it.count > 0 }?.let { r -> item { StoreRatingContent(r) } }
                // Sponsored card between the shop's info and its products (City Admin: placement "Shop page")
                if (find.isBlank()) item { com.example.ui.components.SponsoredSlot(repository, cityId, "store_page") }
                item {
                    OutlinedTextField(
                        value = find, onValueChange = { find = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                        placeholder = { Text("Search in ${m.name}") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = { if (find.isNotEmpty()) IconButton(onClick = { find = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") } },
                        modifier = Modifier.fillMaxWidth().testTag("store_find")
                    )
                }
                if (find.isBlank()) stickyHeader {
                    Surface(color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            StoreCategoryTiles(m, cat) { cat = it }
                            ProductControlsRow(productSort, { productSort = it }, offersOnly, { offersOnly = it }, hasOffers = m.products.any { it.discountPercent > 0 })
                        }
                    }
                }
                // Recommended = the shop's best picks: products on offer first, then the rest in the shop's own order
                val picked = when {
                    find.isNotBlank() -> m.products.filter { it.name.contains(find.trim(), ignoreCase = true) }
                    cat == null -> m.products.filter { it.isAvailable }.withIndex().sortedWith(compareBy({ if (it.value.mrp != null && it.value.mrp!! > it.value.price) 0 else 1 }, { it.index })).map { it.value }.take(12)
                    else -> m.products.filter { it.categoryId == cat }
                }
                val shown = sortStoreProducts(picked, productSort, offersOnly && find.isBlank())
                if (shown.isEmpty()) item {
                    if (offersOnly && picked.isNotEmpty()) SkEmpty("🏷️", "No offers here", "Nothing in this section is on offer right now.", action = "Show all", onAction = { offersOnly = false })
                    else StoresEmpty("No products yet", "This shop has not added products here.")
                }
                // two equal square cards per row, like the old grocery grid
                items(shown.chunked(2), key = { row -> row.first().id }) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { p ->
                            MenuProductCard(p, canOrder = m.isOpen, quantity = qty(p.id), onCustomise = { customising = p }, onQuote = { quoting = p }, modifier = Modifier.weight(1f)) { d -> change(p, d) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
    quoting?.let { p ->
        QuoteRequestSheet(repository, storeId, p, onDismiss = { quoting = null }, onSent = { quoting = null; android.widget.Toast.makeText(quoteContext, "Request sent. The shop will send you a price.", android.widget.Toast.LENGTH_LONG).show(); onOpenQuotes() })
    }
    customising?.let { p ->
        val line = if (p.hasVariants) null else mine.firstOrNull { it.productId == p.id }
        CustomiseSheet(
            product = p, repository = repository, initialNote = line?.customNote, initialPhotoPath = line?.customPhotoPath,
            initialQty = line?.quantity ?: 1, editing = line != null && !p.hasVariants,
            onDismiss = { customising = null },
            onDone = { note, photo, q, vid -> addCustom(p, note, photo, q, vid); customising = null }
        )
    }
    conflict?.let { c ->
        AlertDialog(
            modifier = com.example.ui.components.globalTapFeedbackModifier,
            onDismissRequest = { conflict = null },
            title = { Text("Replace your cart?") },
            text = { Text("Your cart already has the most shops you can order from at once (3). Clear it and add from ${m?.name ?: "this shop"}?") },
            confirmButton = { TextButton(onClick = { repository.forceClearHotelCartAndAdd(c.pendingItem); conflict = null }) { Text("Clear & Add") } },
            dismissButton = { TextButton(onClick = { conflict = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun MenuProductCard(p: StoreMenuProduct, canOrder: Boolean, quantity: Int, onCustomise: () -> Unit, onQuote: () -> Unit, modifier: Modifier = Modifier, onChange: (Int) -> Unit) {
    val white = androidx.compose.ui.graphics.Color.White
    Surface(
        shape = RoundedCornerShape(20.dp), color = white,
        border = BorderStroke(if (quantity > 0) 1.5.dp else 1.dp, if (quantity > 0) Sk.Brand.copy(alpha = 0.55f) else OutlineSoft),
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxHeight().testTag("store_menu_product")
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Sk.BrandSoft, Sk.BrandLine))), contentAlignment = Alignment.Center) {
                if (p.imageUrl != null) AsyncImage(model = p.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), colorFilter = if (p.isAvailable) null else Sk.greyscale)
                else Icon(Icons.Filled.Storefront, contentDescription = null, tint = Sk.Brand)
                if (!p.hasVariants && p.discountPercent > 0) Text(
                    "${p.discountPercent}% OFF", color = white, fontSize = 10.5.sp, fontWeight = FontWeight.Black,
                    modifier = Modifier.align(Alignment.TopStart).clip(RoundedCornerShape(topStart = 14.dp, bottomEnd = 12.dp)).background(Sk.Rose).padding(horizontal = 8.dp, vertical = 4.dp)
                )
                if (!p.isAvailable) Text(
                    "Out of stock", color = white, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(RoundedCornerShape(999.dp)).background(androidx.compose.ui.graphics.Color(0xD9111014)).padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Text(p.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2, minLines = 2, color = TextPrimary)
            val unitLine = listOfNotNull(p.unit, p.unitPrice?.let { "${rupee(it)}/${p.unitLabel}" }).joinToString(" · ")
            if (unitLine.isNotBlank()) Text(unitLine, fontSize = 12.sp, color = TextMuted, maxLines = 1)
            if (p.minOrderQty > 1) Text("Minimum order ${p.minOrderQty}", fontSize = 11.sp, color = Sk.AmberInk, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f, fill = false))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (p.hasVariants) "from ${rupee(p.fromPrice)}" else rupee(p.price), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = TextPrimary)
                if (!p.hasVariants && p.mrp != null && p.mrp > p.price) Text(rupee(p.mrp), fontSize = 11.5.sp, color = TextMuted, textDecoration = TextDecoration.LineThrough)
            }
            val btn = Modifier.fillMaxWidth().height(36.dp)
            if (p.isAvailable && canOrder && p.needsQuote) OutlinedButton(onClick = onQuote, border = BorderStroke(1.5.dp, Sk.Brand), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), shape = RoundedCornerShape(12.dp), modifier = btn.testTag("store_quote_button")) {
                Text("Get a quote", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Sk.Brand)
            }
            else if (p.isAvailable && canOrder) {
                if (p.isCustomizable || p.hasVariants) Button(onClick = onCustomise, colors = ButtonDefaults.buttonColors(containerColor = Sk.BrandSoft, contentColor = Sk.BrandMid), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), shape = RoundedCornerShape(12.dp), modifier = btn.testTag("store_customise_button")) {
                    Text(if (quantity > 0) "$quantity in cart · ${if (p.hasVariants) "Add" else "Edit"}" else if (p.hasVariants) "Choose" else "Customise", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                }
                else if (quantity > 0) Row(btn.clip(RoundedCornerShape(12.dp)).background(Sk.cta), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    IconButton(onClick = { onChange(-1) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Remove, contentDescription = "Remove one", tint = white) }
                    Text("$quantity", fontWeight = FontWeight.ExtraBold, color = white)
                    IconButton(onClick = { onChange(1) }, modifier = Modifier.size(36.dp)) { Icon(Icons.Filled.Add, contentDescription = "Add one", tint = white) }
                } else OutlinedButton(onClick = { onChange(1) }, border = BorderStroke(1.5.dp, Sk.Brand), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp), shape = RoundedCornerShape(12.dp), modifier = btn.testTag("store_add_button")) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Sk.Brand, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ADD", fontWeight = FontWeight.Black, fontSize = 13.sp, color = Sk.Brand, letterSpacing = 0.5.sp)
                }
            }
        }
    }
}

@Composable
private fun MenuProductRow(p: StoreMenuProduct, canOrder: Boolean, quantity: Int, onCustomise: () -> Unit, onQuote: () -> Unit, onChange: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = Modifier.fillMaxWidth().testTag("store_menu_product")) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StorePhoto(p.imageUrl, 56)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(p.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
                val unitLine = listOfNotNull(p.unit, p.unitPrice?.let { "${rupee(it)}/${p.unitLabel}" }).joinToString(" · ")
                if (unitLine.isNotBlank()) Text(unitLine, fontSize = 12.sp, color = TextMuted)
                if (p.minOrderQty > 1) Text("Minimum order ${p.minOrderQty}", fontSize = 11.sp, color = TextMuted)
                if (!p.isAvailable) StoreBadge("Out of stock", androidx.compose.ui.graphics.Color(0xFFFEE2E2), androidx.compose.ui.graphics.Color(0xFF991B1B))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (p.hasVariants) "from ${rupee(p.fromPrice)}" else rupee(p.price), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                if (!p.hasVariants && p.mrp != null && p.mrp > p.price) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(rupee(p.mrp), fontSize = 11.sp, color = TextMuted, textDecoration = TextDecoration.LineThrough)
                    StoreBadge("${p.discountPercent}% OFF", androidx.compose.ui.graphics.Color(0xFFDCFCE7), androidx.compose.ui.graphics.Color(0xFF166534))
                }
                if (p.isAvailable && canOrder && p.needsQuote) FilledTonalButton(onClick = onQuote, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp), modifier = Modifier.height(32.dp).testTag("store_quote_button")) { Text("Get a quote", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                else if (p.isAvailable && canOrder) {
                    if (p.isCustomizable || p.hasVariants) FilledTonalButton(onClick = onCustomise, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp), modifier = Modifier.height(32.dp).testTag("store_customise_button")) { Text(if (quantity > 0) "$quantity in cart · ${if (p.hasVariants) "Add" else "Edit"}" else if (p.hasVariants) "Choose" else "Customise", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                    else if (quantity > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onChange(-1) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Remove, contentDescription = "Remove one") }
                        Text("$quantity", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                        IconButton(onClick = { onChange(1) }, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Add, contentDescription = "Add one") }
                    } else FilledTonalButton(onClick = { onChange(1) }, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp), modifier = Modifier.height(32.dp).testTag("store_add_button")) { Text("Add", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp) }
                }
            }
        }
    }
}
