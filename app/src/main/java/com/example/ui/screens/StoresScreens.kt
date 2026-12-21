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
import com.example.util.StoreFeedback
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Set by "Add" in the search results for a product that needs a size / customising: the shop screen opens its sheet. */
internal object PendingStoreAdd { var productId: String? = null }

// Stores screens: home (search, categories, nearby shops), the shops of one category, and one shop.
// Everything is decided by the server; these only show it. Same flow as the website.

private val SORTS = listOf("cheapest" to "Cheapest", "nearest" to "Nearest", "relevance" to "Best match")

@OptIn(ExperimentalMaterial3Api::class)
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
    onOpenMarket: (() -> Unit)? = null,
    onOpenCart: () -> Unit = {},
    onOpenDeals: (() -> Unit)? = null,
    /** false when opened from a tile on the all-in-one home: only Stores, no Grocery/Food/Market/Deals tabs. */
    showModeTabs: Boolean = true
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember { com.example.data.local.StorePrefs.load(ctx); true }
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
        StoresRepository.listStores(id, loc, catId, force = retry > 0)
            .onSuccess { stores = it; StoresRepository.prefetchMenus(it.map { s -> s.storeId }) }
            .onFailure { if (stores == null) error = it.message }
    }

    // search keeps its text when coming back from a shop
    var text by rememberSaveable { mutableStateOf("") }
    var query by remember { mutableStateOf(text.trim()) }
    var sort by rememberSaveable { mutableStateOf("cheapest") }
    var hits by remember { mutableStateOf<List<StoreProductHit>?>(null) }
    var searchError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(text) { delay(350); query = text.trim() }
    LaunchedEffect(cityId, cfg?.enabled, locDone, loc, query, sort, retry) {
        val id = cityId ?: return@LaunchedEffect
        if (cfg?.enabled != true || !locDone || query.length < 2) { hits = null; searchError = null; return@LaunchedEffect }
        searchError = null
        StoresRepository.search(id, loc, query, sort)
            .onSuccess { hits = it; if (it.isNotEmpty()) com.example.data.local.StorePrefs.addRecent(ctx, query) }
            .onFailure { searchError = it.message }
    }
    val recent by com.example.data.local.StorePrefs.recent.collectAsState()
    val favourites by com.example.data.local.StorePrefs.favourites.collectAsState()
    val trending by produceState<List<String>>(emptyList(), cityId) { value = cityId?.let { StoresRepository.trending(it) }.orEmpty() }
    var voiceOpen by remember { mutableStateOf(false) }
    val startVoice = rememberVoiceSearch { said -> text = said; query = said.trim() }

    val cartNow by repository.hotelCart.collectAsState()
    val addScope = rememberCoroutineScope()
    var conflict by remember { mutableStateOf<AddToCartResult.HotelConflict?>(null) }
    var conflictShop by remember { mutableStateOf("") }
    fun qtyInCart(storeId: String, productId: String) = cartNow.filter { it.vendorId == storeId && it.productId == productId }.sumOf { it.quantity }
    fun addProduct(storeId: String, storeName: String, productId: String) {
        addScope.launch {
            StoresRepository.getMenu(storeId).onSuccess { m ->
                val p = m.products.firstOrNull { it.id == productId }
                val laterOk = canOrderWhileClosed(cfg?.delivery, m.open)
                when {
                    p == null || !p.isAvailable -> { StoreFeedback.error(); android.widget.Toast.makeText(ctx, "This product is not available right now", android.widget.Toast.LENGTH_SHORT).show() }
                    !m.isOpen && !laterOk -> { StoreFeedback.error(); android.widget.Toast.makeText(ctx, "${m.name} is closed now", android.widget.Toast.LENGTH_SHORT).show() }
                    p.isCustomizable || p.hasVariants || p.needsQuote -> { PendingStoreAdd.productId = p.id; onOpenStore(storeId) }
                    else -> {
                        repository.sessionManager.cacheCartProductSnapshot(p.id, null, p.name, p.imageUrl, p.unit)
                        val res = repository.addToCart(productId = p.id, vendorId = storeId, cityId = cityId, quantityDelta = if (qtyInCart(storeId, p.id) == 0) p.minOrderQty else 1, isHotel = true)
                        if (res is AddToCartResult.HotelConflict) { conflictShop = storeName; conflict = res }
                        else StoreFeedback.add()
                    }
                }
            }.onFailure { StoreFeedback.error(); android.widget.Toast.makeText(ctx, "Could not add. Please try again.", android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    conflict?.let { c ->
        AlertDialog(
            modifier = com.example.ui.components.globalTapFeedbackModifier,
            onDismissRequest = { conflict = null }, title = { Text("Replace your cart?") },
            text = { Text("Your cart already has the most shops you can order from at once (3). Clear it and add from $conflictShop?") },
            confirmButton = { TextButton(onClick = { repository.forceClearHotelCartAndAdd(c.pendingItem); conflict = null; StoreFeedback.add() }) { Text("Clear & Add") } },
            dismissButton = { TextButton(onClick = { conflict = null }) { Text("Cancel") } }
        )
    }
    val shopsRaw = stores.orEmpty()
    var cardInfo by remember { mutableStateOf<Map<String, StoreCardInfo>>(emptyMap()) }
    LaunchedEffect(stores) { val id = cityId; cardInfo = if (id != null && stores != null) StoresRepository.cardInfo(id, shopsRaw) else emptyMap() }
    var filters by rememberSaveable(stateSaver = androidx.compose.runtime.saveable.listSaver<Set<ShopFilter>, String>(save = { set -> set.map { f -> f.name } }, restore = { names -> names.map { n -> ShopFilter.valueOf(n) }.toSet() })) { mutableStateOf(emptySet<ShopFilter>()) }
    val sorted = remember(stores) { stores.orEmpty().sortedWith(compareBy<StoreListItem>({ !it.isOpen }, { it.distanceKm ?: 999.0 }, { it.name })) }
    val shops = remember(sorted, cardInfo, filters, favourites) { applyShopFilters(sorted, cardInfo, filters, favourites) }
    val myShops = remember(sorted, favourites) { sorted.filter { it.storeId in favourites } }
    val searching = query.length >= 2
    val shopHits = remember(sorted, query) { matchShops(sorted, query) }

    // "Buy again", "Under ₹99" and "Deals" shelves (empty ones are not shown)
    val buyAgain by produceState<List<StoreQuickItem>>(emptyList(), cityId) { value = if (cityId != null) StoresRepository.buyAgain() else emptyList() }
    val under99 by produceState<List<StoreQuickItem>>(emptyList(), cityId, loc, locDone) { value = if (cityId != null && locDone) StoresRepository.shelf(cityId, "under_99", loc) else emptyList() }
    val deals by produceState<List<StoreQuickItem>>(emptyList(), cityId, loc, locDone) { value = if (cityId != null && locDone) StoresRepository.shelf(cityId, "deals", loc) else emptyList() }
    // the city's live coupon, shown on open shop cards
    val coupon by produceState<com.example.data.model.Coupon?>(null, cityId) { value = cityId?.let { runCatching { repository.getPromoCoupon(it) }.getOrNull() } }
    val offerText = coupon?.let { "${com.example.util.couponHeadline(it)} · code ${it.code}" }

    val unread by repository.sessionManager.unreadNotificationCount.collectAsState()
    var menuOpen by remember { mutableStateOf(false) }
    var allCategoriesOpen by remember { mutableStateOf(false) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    var banners by remember(cityId) { mutableStateOf(repository.getCachedPromoBanners(cityId, "stores")?.takeIf { it.isNotEmpty() } ?: repository.getCachedPromoBanners(cityId, "grocery") ?: emptyList()) }
    // Banners made for the Stores tab; until the city adds any, the Grocery home banners show here
    LaunchedEffect(cityId) { val id = cityId ?: return@LaunchedEffect; banners = repository.getPromoBanners(id, "stores").ifEmpty { repository.getPromoBanners(id, "grocery") } }
    if (menuOpen) HomeMenuSheet(
        items = listOf("My price quotes" to onOpenQuotes, "Wallet" to onOpenWallet, "Refer & Earn" to onOpenReferEarn, "Help & Support" to onOpenHelp, "Chat on WhatsApp" to { openSupportWhatsApp(ctx) }),
        onDismiss = { menuOpen = false }
    )
    if (voiceOpen) VoiceLanguageSheet(onPick = { voiceOpen = false; startVoice(it) }, onDismiss = { voiceOpen = false })
    if (allCategoriesOpen) ModalBottomSheet(modifier = com.example.ui.components.globalTapFeedbackModifier, onDismissRequest = { allCategoriesOpen = false }, containerColor = androidx.compose.ui.graphics.Color.White) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp).testTag("all_categories_sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("All categories", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            val all = cfg?.categories.orEmpty()
            all.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { c -> Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { RoundCat(c.name, c.imageUrl, catId == c.id, c.nameKn) { catId = c.id; allCategoriesOpen = false } } }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    Scaffold(
        topBar = {
            HomeBrandHeader(
                cityName = cityName, unreadCount = unread, onMenu = { menuOpen = true }, onCity = onChangeCity,
                onBell = onOpenNotifications, onWhatsApp = { openSupportWhatsApp(ctx) }
            )
        },
        bottomBar = { StoresCartBar(cartNow, onOpenCart) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).testTag("stores_screen"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)
        ) {
            if (showModeTabs) item { HomeModeTabs(foodSelected = false, groceryTitle = "Stores", grocerySub = "Local shops", helperOn = helperOn, onGrocery = {}, onFood = onOpenFood, onHelper = onOpenHelper, marketCityId = cityId, onMarket = onOpenMarket, onDeals = onOpenDeals) }
            item { HomePillSearch(value = text, onChange = { text = it }, hint = "Search products in nearby shops", tag = "stores_search", onVoice = { voiceOpen = true }) }
            if (!searching) item { SearchSuggestions(recent, trending, onPick = { text = it; query = it }, onClearRecent = { com.example.data.local.StorePrefs.clearRecent(ctx) }) }
            item { com.example.remote.RemoteBlocksStrip("stores", onScreen = { com.example.remote.RemoteActions.open(it) }, modifier = Modifier.offset(x = (-16).dp)) }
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
            if (searching) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(SORTS) { (k, label) -> StoreChip(label, sort == k) { sort = k } } }
                }
                if (shopHits.isNotEmpty()) item { ShopNameHits(shopHits, onOpenStore) }
                searchError?.let { msg -> item { StoresErrorCard(msg, onRetry = { retry++ }) } }
                if (hits == null && searchError == null) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = StoreAccent) }
                hits?.let { list ->
                    if (list.isEmpty() && shopHits.isEmpty()) item { StoresEmpty("Nothing found", "No shop near you has “$query” right now. Try another word, or search by voice.") }
                    list.firstOrNull()?.let { first ->
                        if (first.isAlternative) item { Text("No exact match for “$query”. You may like these${first.hint?.let { " (we understood “$it”)" } ?: ""}:", fontSize = 13.sp, color = TextMuted, modifier = Modifier.testTag("search_alternatives")) }
                        else if (first.hint != null) item { Text("Showing results for “${first.hint}”", fontSize = 13.sp, color = TextMuted, modifier = Modifier.testTag("search_hint")) }
                    }
                    if (list.isNotEmpty()) item { Text("Products", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = TextSecondary) }
                    items(list, key = { it.storeId + ":" + it.productId }) { h -> StoreProductRow(h, onAdd = { addProduct(h.storeId, h.storeName, h.productId) }) { onOpenStore(h.storeId) } }
                }
            } else {
                if (cfg?.categories.orEmpty().isNotEmpty()) item { HomeSectionHeader("Shop by category", "See All") { allCategoriesOpen = true } }
                if (cfg?.categories.orEmpty().isNotEmpty()) item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.testTag("store_category_row")) {
                        item { RoundCat("All", null, catId == null) { catId = null } }
                        items(cfg?.categories.orEmpty(), key = { it.id }) { c -> RoundCat(c.name, c.imageUrl, catId == c.id, c.nameKn) { catId = c.id } }
                    }
                }
                if (banners.isNotEmpty()) item {
                    com.example.ui.components.PromoBannerCarousel(banners = banners, onOpen = { b -> val t = b.linkValue; if (b.linkType == "url" && t != null && t.startsWith("https://")) runCatching { uriHandler.openUri(t) } else if (b.linkType == "category" && t != null) catId = t }, modifier = Modifier)
                }
                if (catId == null && myShops.isNotEmpty() && ShopFilter.FAVOURITES !in filters) item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("my_shops_row")) {
                        Text("My shops", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(myShops, key = { "fav:" + it.storeId }) { s ->
                                Column(Modifier.width(76.dp).clip(RoundedCornerShape(12.dp)).clickable { onOpenStore(s.storeId) }, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box { StorePhoto(cardInfo[s.storeId]?.logoUrl ?: s.bannerUrl, 64); if (!s.isOpen) Box(Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)).background(androidx.compose.ui.graphics.Color(0x66FFFFFF))) }
                                    Text(s.name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 13.sp, modifier = Modifier.padding(top = 4.dp))
                                }
                            }
                        }
                    }
                }
                if (catId == null) item {
                    QuickItemShelf("Buy again", "From your past shop orders", buyAgain, { qtyInCart(it.storeId, it.productId) }, { addProduct(it.storeId, it.storeName, it.productId) }, onOpenStore, "buy_again_row")
                }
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
                val title = cfg?.categories?.firstOrNull { it.id == catId }?.name ?: "Shops near you"
                item { Text(title + if (shops.isNotEmpty()) " · ${shops.size}" else "", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
                if (sorted.isNotEmpty()) item { ShopFilterRow(filters, showFavourites = favourites.isNotEmpty()) { f -> filters = if (f in filters) filters - f else filters + f } }
                error?.let { msg -> item { StoresErrorCard(msg, onRetry = { retry++ }) } }
                if (stores == null && error == null) items(3) { Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(SurfaceVariantLight)) }
                if (stores != null && sorted.isEmpty()) item { StoresEmpty("No shops here yet", "We show shops within ${(cfg?.radiusKm ?: 5.0).toInt()} km of you. Please check again soon.") }
                if (sorted.isNotEmpty() && shops.isEmpty()) item { StoresEmpty("No shop matches these filters", "Remove a filter to see more shops.") }
                shops.forEachIndexed { i, s ->
                    item(key = s.storeId) {
                        ShopCardV2(s, cardInfo[s.storeId], cfg?.delivery, s.storeId in favourites, offerText,
                            onFavourite = { StoreFeedback.favourite(com.example.data.local.StorePrefs.toggleFavourite(ctx, s.storeId)) },
                            onClick = { onOpenStore(s.storeId) })
                    }
                    // Sponsored card after the second shop (City Admin: placement "Stores home")
                    if (i == 1) item(key = "sponsored") { com.example.ui.components.SponsoredSlot(repository, cityId, "stores_home") }
                }
                if (shops.size in 0..1 && stores != null) item(key = "sponsored") { com.example.ui.components.SponsoredSlot(repository, cityId, "stores_home") }
                if (catId == null) item { QuickItemShelf("Under ₹99", "Everyday items from open shops near you", under99, { qtyInCart(it.storeId, it.productId) }, { addProduct(it.storeId, it.storeName, it.productId) }, onOpenStore, "under_99_row") }
                if (catId == null) item { QuickItemShelf("Deals", "Selling below MRP right now", deals, { qtyInCart(it.storeId, it.productId) }, { addProduct(it.storeId, it.storeName, it.productId) }, onOpenStore, "deals_row") }
                if (shops.isNotEmpty()) item {
                    StoresFootnote("Open shops first" + (if (loc != null) " · nearest first" else "") + " · within ${(cfg?.radiusKm ?: 5.0).toInt()} km")
                }
            }
        }
    }
}

/** Round shop-category icon (image from the City Admin, first letter when there is none). */
@Composable
private fun RoundCat(name: String, imageUrl: String?, selected: Boolean, nameKn: String? = null, onClick: () -> Unit) {
    Column(Modifier.width(74.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).testTag("store_round_category"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(64.dp).clip(androidx.compose.foundation.shape.CircleShape).background(NaturalPrimaryContainer)
                .border(if (selected) 2.dp else 0.dp, if (selected) NaturalPrimary else androidx.compose.ui.graphics.Color.Transparent, androidx.compose.foundation.shape.CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl != null) AsyncImage(imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else if (name == "All" || name == "All Categories") Icon(Icons.Filled.ShoppingBasket, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(28.dp))
            else if (name == "More") Icon(Icons.Filled.MoreHoriz, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(28.dp))
            else Text(name.take(1), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = NaturalPrimary)
        }
        Text(name, fontSize = 12.sp, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium, color = if (selected) NaturalPrimary else TextSecondary, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 14.sp)
        if (nameKn != null) Text(nameKn, fontSize = 10.sp, color = TextMuted, maxLines = 1, textAlign = TextAlign.Center)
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
internal fun StoresEmpty(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Icons.Filled.Storefront, contentDescription = null, tint = TextMuted, modifier = Modifier.size(36.dp))
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(text, fontSize = 13.sp, color = TextMuted, textAlign = TextAlign.Center)
    }
}

/** The shops of one category: open first, the nearest on top (marked "Nearest"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoreCategoryScreen(
    repository: SndmartRepository, cityId: String?, categoryId: String,
    onBack: () -> Unit, onOpenStore: (String) -> Unit, onOpenCart: () -> Unit = {}
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember { com.example.data.local.StorePrefs.load(ctx); true }
    val cfg by produceState<StoresConfig?>(null, cityId) { value = StoresRepository.getConfig(cityId) }
    var stores by remember { mutableStateOf<List<StoreListItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(cityId, categoryId, retry) {
        val id = cityId ?: return@LaunchedEffect
        error = null
        val loc = StoresRepository.customerLocation(repository)
        StoresRepository.peekStores(id, loc, categoryId)?.let { stores = it }
        StoresRepository.listStores(id, loc, categoryId, force = retry > 0)
            .onSuccess { stores = it; StoresRepository.prefetchMenus(it.map { s -> s.storeId }) }
            .onFailure { if (stores == null) error = it.message }
    }
    val cat = cfg?.categories?.firstOrNull { it.id == categoryId }
    var catInfo by remember { mutableStateOf<Map<String, StoreCardInfo>>(emptyMap()) }
    LaunchedEffect(stores) { val id = cityId; val list = stores; catInfo = if (id != null && list != null) StoresRepository.cardInfo(id, list) else emptyMap() }
    val favourites by com.example.data.local.StorePrefs.favourites.collectAsState()
    var filters by remember { mutableStateOf(emptySet<ShopFilter>()) }
    val shops = remember(stores, catInfo, filters, favourites) { applyShopFilters(stores.orEmpty(), catInfo, filters, favourites) }
    val cart by repository.hotelCart.collectAsState()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text(cat?.name ?: "Shops", fontWeight = FontWeight.Bold); if (cat?.nameKn != null) Text(cat.nameKn, fontSize = 12.sp, color = TextMuted) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } }
            )
        },
        bottomBar = { StoresCartBar(cart, onOpenCart) }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp).testTag("store_category_screen"), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
            if (!stores.isNullOrEmpty()) item { ShopFilterRow(filters, showFavourites = favourites.isNotEmpty()) { f -> filters = if (f in filters) filters - f else filters + f } }
            error?.let { msg -> item { StoresErrorCard(msg, onRetry = { retry++ }) } }
            if (stores == null && error == null) items(3) { Box(Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(SurfaceVariantLight)) }
            if (stores != null && stores!!.isEmpty()) item { StoresEmpty("No shops here yet", "We show shops within ${(cfg?.radiusKm ?: 5.0).toInt()} km of you.") }
            if (!stores.isNullOrEmpty() && shops.isEmpty()) item { StoresEmpty("No shop matches these filters", "Remove a filter to see more shops.") }
            items(shops, key = { it.storeId }) { s ->
                ShopCardV2(s, catInfo[s.storeId], cfg?.delivery, s.storeId in favourites, null,
                    onFavourite = { StoreFeedback.favourite(com.example.data.local.StorePrefs.toggleFavourite(ctx, s.storeId)) },
                    onClick = { onOpenStore(s.storeId) })
            }
        }
    }
}

/** One shop: its details, its products by category, and the cart (one shop at a time, like a hotel). */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StoreDetailScreen(repository: SndmartRepository, cityId: String?, storeId: String, onBack: () -> Unit, onCheckout: () -> Unit, onOpenQuotes: () -> Unit = {}) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    remember { com.example.data.local.StorePrefs.load(ctx); true }
    var menu by remember { mutableStateOf<StoreMenu?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var cat by remember { mutableStateOf<String?>(null) } // null = Top picks
    var find by remember { mutableStateOf("") }
    val cart by repository.hotelCart.collectAsState()
    var conflict by remember { mutableStateOf<AddToCartResult.HotelConflict?>(null) }
    var customising by remember { mutableStateOf<StoreMenuProduct?>(null) }
    var quoting by remember { mutableStateOf<StoreMenuProduct?>(null) }
    var detail by remember { mutableStateOf<StoreMenuProduct?>(null) }
    var aisleOpen by remember { mutableStateOf(false) }
    val cfg by produceState<StoresConfig?>(null, cityId) { value = StoresRepository.getConfig(cityId) }
    // the shop delivery fee of the city rule (1 shop, within the base distance), shown on the shop page
    val deliveryFee by produceState<Double?>(null, cityId) { value = cityId?.let { StoresRepository.getCheckoutFees(it, 0.0, 0.0)?.deliveryFee } }
    val freeAt by produceState<Double?>(null, cityId) { value = cityId?.let { runCatching { repository.getFreeDeliveryThreshold(it) }.getOrNull() } }
    val coupon by produceState<com.example.data.model.Coupon?>(null, cityId) { value = cityId?.let { runCatching { repository.getPromoCoupon(it) }.getOrNull() } }
    var alerts by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(Unit) { alerts = StoresRepository.myStockAlerts() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(storeId, retry) {
        error = null
        // last menu seen shows at once; the fresh one replaces it a moment later
        StoresRepository.peekMenu(storeId)?.let { menu = it }
        StoresRepository.getMenu(storeId, force = retry > 0).onSuccess { menu = it; StoresRepository.rememberStore(storeId) }.onFailure { if (menu == null) error = it.message }
    }
    val m = menu
    // closed shop with Scheduled delivery on: items can still go in the cart, checkout offers the time windows
    val canOrder = m != null && (m.isOpen || canOrderWhileClosed(cfg?.delivery, m.open))
    val rating by produceState<com.example.data.model.StoreRatingSummary?>(null, storeId) { value = StoresRepository.ratingSummary(storeId) }
    LaunchedEffect(m, canOrder) {
        val want = PendingStoreAdd.productId
        if (m != null && want != null) {
            PendingStoreAdd.productId = null
            m.products.firstOrNull { it.id == want && it.isAvailable }?.takeIf { canOrder }?.let { p -> if (p.needsQuote) quoting = p else customising = p }
        }
    }
    val mine = cart.filter { it.vendorId == storeId }
    fun qty(id: String) = mine.filter { it.productId == id }.sumOf { it.quantity }
    fun lineUnit(ci: com.example.data.model.CartItem): Double {
        val p = m?.products?.firstOrNull { it.id == ci.productId }
        val extra = if (!ci.customNote.isNullOrBlank() || !ci.customPhotoPath.isNullOrBlank()) (p?.customExtraCharge ?: 0.0) else 0.0
        return ci.quotePrice ?: ((p?.variants?.firstOrNull { it.id == ci.variantId }?.price ?: p?.price ?: 0.0) + extra)
    }
    val cartCount = mine.sumOf { it.quantity }
    val cartTotal = mine.sumOf { lineUnit(it) * it.quantity }
    fun change(p: StoreMenuProduct, delta: Int) {
        if (delta > 0) repository.sessionManager.cacheCartProductSnapshot(p.id, null, p.name, p.imageUrl, p.unit)
        // a shop's minimum order: the first add brings the minimum, and going below it removes the line
        val cur = qty(p.id)
        var d = delta
        if (delta > 0 && cur == 0) d = p.minOrderQty
        if (delta < 0 && cur > 0 && cur - 1 < p.minOrderQty) d = -cur
        val res = repository.addToCart(productId = p.id, vendorId = storeId, cityId = cityId, quantityDelta = d, isHotel = true)
        if (res is AddToCartResult.HotelConflict) conflict = res
        else if (delta > 0) StoreFeedback.add() else StoreFeedback.remove()
    }
    fun addCustom(p: StoreMenuProduct, note: String?, photo: String?, q: Int, variantId: String?) {
        // a plain customisable product already in the cart: only its message / photo change
        if (!p.hasVariants && qty(p.id) > 0) { repository.setCartCustomization(p.id, null, note, photo); StoreFeedback.saved(); return }
        val label = p.availableVariants.firstOrNull { it.id == variantId }?.label
        repository.sessionManager.cacheCartProductSnapshot(p.id, variantId, if (label != null) "${p.name} - $label" else p.name, p.imageUrl, p.unit)
        val res = repository.addToCart(productId = p.id, vendorId = storeId, cityId = cityId, variantId = variantId, quantityDelta = q, isHotel = true, customNote = note, customPhotoPath = photo)
        if (res is AddToCartResult.HotelConflict) conflict = res else StoreFeedback.add()
    }
    fun toggleAlert(p: StoreMenuProduct) {
        val on = p.id !in alerts
        alerts = if (on) alerts + p.id else alerts - p.id
        scope.launch {
            StoresRepository.setStockAlert(p.id, on)
                .onSuccess { if (on) { StoreFeedback.saved(); android.widget.Toast.makeText(ctx, "We'll tell you when ${p.name} is back", android.widget.Toast.LENGTH_SHORT).show() } }
                .onFailure { alerts = if (on) alerts - p.id else alerts + p.id; StoreFeedback.error(); android.widget.Toast.makeText(ctx, "Could not save. Please try again.", android.widget.Toast.LENGTH_SHORT).show() }
        }
    }
    // "Free delivery unlocked!": banner, ding-ding and a buzz when this shop's cart crosses the city's amount
    var unlocked by remember { mutableStateOf<String?>(null) }
    var lastTotal by remember { mutableStateOf<Double?>(null) }
    LaunchedEffect(cartTotal, freeAt) {
        val prev = lastTotal
        lastTotal = cartTotal
        val at = freeAt
        if (prev != null && at != null && at > 0 && prev < at && cartTotal >= at) {
            StoreFeedback.unlock(); unlocked = "Free delivery unlocked!"
        }
    }
    LaunchedEffect(unlocked) { if (unlocked != null) { delay(3200); unlocked = null } }
    val bigShop = m != null && m.products.size >= 30 && m.categories.size >= 3
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Column { Text(m?.name ?: "Shop", fontWeight = FontWeight.Bold, maxLines = 1); if (m?.categoryName != null) Text(m.categoryName, fontSize = 12.sp, color = TextMuted) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") } },
                actions = { if (m?.products?.any { it.needsQuote } == true) TextButton(onClick = onOpenQuotes) { Text("My quotes", fontWeight = FontWeight.Bold, color = StoreAccent) } }
            )
        },
        bottomBar = { StoreBottomBar(cartCount, cartTotal, if (m != null && !m.isOpen) "Order for later" else null, onCheckout) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp).testTag("store_detail_screen"), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
                error?.let { msg -> item { StoresErrorCard(msg, onRetry = { retry++ }) } }
                if (m == null && error == null) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = StoreAccent) }
                if (m != null) {
                    item { StoreHero(m) }
                    item { StoreInfoCard(m, rating) }
                    item { StoreInfoStrip(m, deliveryFee) }
                    if (!m.isOpen) item { ClosedShopNote(m.open, cfg?.delivery) }
                    coupon?.let { c -> if (m.isOpen || canOrder) item { StoreOfferStrip(com.example.util.couponHeadline(c), c.code) } }
                    if (cartTotal > 0) item { FreeDeliveryProgress(cartTotal, freeAt) }
                    rating?.takeIf { it.count > 0 }?.let { r -> item { StoreRatingContent(r) } }
                    // Sponsored card between the shop's info and its products (City Admin: placement "Shop page")
                    if (find.isBlank()) item { com.example.ui.components.SponsoredSlot(repository, cityId, "store_page") }
                    item {
                        OutlinedTextField(
                            value = find, onValueChange = { find = it }, singleLine = true, shape = RoundedCornerShape(24.dp),
                            placeholder = { Text("Search in ${m.name}") },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = { if (find.isNotEmpty()) IconButton(onClick = { find = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") } },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = StoreAccent),
                            modifier = Modifier.fillMaxWidth().testTag("store_find")
                        )
                    }
                    if (find.isBlank()) stickyHeader {
                        Surface(color = androidx.compose.ui.graphics.Color.White, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                StoreCategoryTiles(m, cat) { cat = it }
                                if (bigShop) Surface(
                                    shape = RoundedCornerShape(12.dp), color = StoreAccentSoft,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).clickable { aisleOpen = true }.testTag("open_aisles")
                                ) {
                                    Row(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.ShoppingBasket, contentDescription = null, tint = StoreAccent, modifier = Modifier.size(18.dp))
                                        Text("  Browse all ${m.products.size} items by category", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = StoreAccent, modifier = Modifier.weight(1f))
                                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = StoreAccent)
                                    }
                                }
                            }
                        }
                    }
                    // Top picks = the shop's best picks: products on offer first, then the rest in the shop's own order
                    val shown = when {
                        find.isNotBlank() -> m.products.filter { productMatches(it, find) }
                        cat == null -> m.products.filter { it.isAvailable }.withIndex().sortedWith(compareBy({ if (it.value.mrp != null && it.value.mrp!! > it.value.price) 0 else 1 }, { it.index })).map { it.value }.take(12)
                        else -> m.products.filter { it.categoryId == cat }
                    }
                    if (shown.isEmpty()) item { StoresEmpty(if (find.isNotBlank()) "No match in this shop" else "No products yet", if (find.isNotBlank()) "Try another word." else "This shop has not added products here.") }
                    // three cards per row with ADD on the photo
                    items(shown.chunked(3), key = { row -> row.first().id }) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { p ->
                                StoreGridProductCard(
                                    p, canOrder, qty(p.id), p.id in alerts,
                                    onChange = { d -> change(p, d) }, onChoose = { customising = p }, onQuote = { quoting = p }, onNotify = { toggleAlert(p) }, onOpen = { detail = p },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
            DiscountUnlockedBanner(title = unlocked, subtitle = freeAt?.let { "Your cart from this shop is above ₹${it.toInt()}" }, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
    detail?.let { p ->
        val mm = m
        if (mm != null) ProductDetailSheet(
            p = p, similar = mm.products.filter { it.id != p.id && it.categoryId == p.categoryId && it.isAvailable }, canOrder = canOrder,
            qtyOf = { qty(it) }, alerted = { it in alerts },
            onChange = { pp, d -> change(pp, d) }, onChoose = { pp -> detail = null; customising = pp }, onQuote = { pp -> detail = null; quoting = pp },
            onNotify = { pp -> toggleAlert(pp) }, onOpen = { pp -> detail = pp }, onDismiss = { detail = null }
        )
    }
    if (aisleOpen && m != null) StoreAisleView(
        m = m, startCat = cat, canOrder = canOrder, qtyOf = { qty(it) }, alerted = { it in alerts },
        onChange = { p, d -> change(p, d) }, onChoose = { customising = it }, onQuote = { quoting = it }, onNotify = { toggleAlert(it) }, onOpen = { detail = it },
        cartBar = { StoreBottomBar(cartCount, cartTotal, if (!m.isOpen) "Order for later" else null) { aisleOpen = false; onCheckout() } },
        onDismiss = { aisleOpen = false }
    )
    quoting?.let { p ->
        QuoteRequestSheet(repository, storeId, p, onDismiss = { quoting = null }, onSent = { quoting = null; StoreFeedback.saved(); android.widget.Toast.makeText(ctx, "Request sent. The shop will send you a price.", android.widget.Toast.LENGTH_LONG).show(); onOpenQuotes() })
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
            confirmButton = { TextButton(onClick = { repository.forceClearHotelCartAndAdd(c.pendingItem); conflict = null; StoreFeedback.add() }) { Text("Clear & Add") } },
            dismissButton = { TextButton(onClick = { conflict = null }) { Text("Cancel") } }
        )
    }
}
