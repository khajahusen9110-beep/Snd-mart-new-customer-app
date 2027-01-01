package com.example.ui.screens.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.City
import com.example.data.model.PromoBanner
import com.example.data.model.StoreListItem
import com.example.data.model.Vendor
import com.example.data.model.isEffectivelyOpenNow
import com.example.data.repository.MarketListing
import com.example.data.repository.MarketRepository
import com.example.data.repository.SndmartRepository
import com.example.data.repository.StoresRepository
import com.example.R
import com.example.ui.components.*
import com.example.ui.screens.market.*
import com.example.ui.theme.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

// =====================================================================================================================
// The app home: one place for every section. It shows only an overview (a search over everything, the section
// tiles, offers, "For you" and a short look at each section); tapping a tile opens that section in full.
// Kept light for low-cost phones and slow internet: each preview loads on its own, only when it scrolls into view.
// =====================================================================================================================

/** The sections a tile can open. The app (MainActivity) decides where each one goes. */
enum class HubSection { Food, Stores, Property, SecondHand, Helper }

/** Everything the home needs from the app, so the screen itself has no navigation code (and tests can pass fakes). */
class HubActions(
    val openSection: (HubSection) -> Unit,
    val openSearch: () -> Unit,
    val openHotel: (id: String, name: String) -> Unit,
    val openStore: (id: String) -> Unit,
    val openListing: (id: String) -> Unit,
    val openAddress: () -> Unit,
    val openNotifications: () -> Unit,
    val openProfile: () -> Unit,
    /** Start a new post (Property or Second-hand). */
    val postAd: () -> Unit = {},
)

/** What one section preview shows. Loaded on its own; a section with nothing to show hides itself. */
private sealed interface Preview<out T> {
    data object Loading : Preview<Nothing>
    data class Ready<T>(val items: List<T>, val total: Int = items.size) : Preview<T>
}

/** Which tiles this city has. Food, Stores and Helper follow the city's own switches. */
data class HubTiles(
    val food: Boolean = true, val stores: Boolean = true, val storesAreShops: Boolean = false,
    val market: Boolean = true, val helper: Boolean = false,
) {
    /** Food or Stores is on. Off = the home is only Property and Second-hand, with nothing about orders or delivery. */
    val shopping: Boolean get() = food || stores
}

@Composable
fun HubHomeScreen(
    repository: SndmartRepository,
    actions: HubActions,
    tiles: HubTiles,
    /** For tests and screenshots: show these instead of loading (null = load from the server). */
    preview: HubPreviewData? = null,
) = MarketTheme {
    val session = repository.sessionManager
    val city by session.selectedCity.collectAsState()
    val userId by session.userId.collectAsState()
    val addressLabel by session.defaultAddressLabel.collectAsState()
    val unread by session.unreadNotificationCount.collectAsState()
    val cityId = city?.id
    // photos the city admin set for the tiles; until they load (or when none is set) the tiles show their icon
    val tileImages by produceState(preview?.tileImages ?: emptyMap(), cityId, preview) {
        if (preview == null) value = MarketRepository.hubTileImages(cityId)
    }

    // the hotels of this city: the first open one with a photo is the big picture, the rest are the "Open now" cards
    var hotels by remember(cityId) { mutableStateOf<Preview<Vendor>>(preview?.hotels?.let { Preview.Ready(it) } ?: Preview.Loading) }
    LaunchedEffect(cityId, tiles.food) {
        if (preview != null || cityId == null || !tiles.food) return@LaunchedEffect
        val list = repository.getHotels(cityId, limit = 30).getOrNull().orEmpty().filter { it.isActive }
        hotels = Preview.Ready(list, list.size)
    }

    // the app's own bottom bar (Home, Search, Cart, Orders, Account) sits under this screen
    Scaffold(containerColor = Mk.Canvas, contentWindowInsets = WindowInsets(0)) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().testTag("hub_home"), contentPadding = PaddingValues(bottom = 24.dp)) {
            item("header") { HubHero(tiles, tileImages, hotels, city, addressLabel, unread, actions) }
            item("grid") { SectionTiles(tiles, tileImages, actions.openSection) }
            // the offers, "Order again" and "Coming soon" are all about orders and delivery
            if (tiles.shopping) item("offers") { OffersRow(repository, cityId, preview?.banners, actions, Modifier.padding(top = 18.dp)) }
            if (tiles.shopping && (userId != null || preview != null)) item("forYou") { ForYou(repository, userId, preview, hotels, actions) }
            if (!tiles.shopping && tiles.market) item("easyPost") { EasyPostCard(actions.postAd, Modifier.padding(horizontal = MkGutter).padding(top = 6.dp)) }
            if (tiles.food) item("food") { FoodPreview(hotels, city, actions) }
            if (tiles.stores && tiles.storesAreShops) item("stores") { StoresPreview(repository, cityId, preview?.stores, actions) }
            if (tiles.market) {
                item("property") { MarketPreview("property", cityId, preview?.property, actions) }
                item("second") { MarketPreview("item", cityId, preview?.secondHand, actions) }
            }
            if (tiles.shopping) item("soon") { ComingSoonStrip(Modifier.padding(horizontal = MkGutter).padding(top = 24.dp)) }
            item("foot") {
                Text("Myzaar · made for ${city?.name ?: "your city"}", style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.fillMaxWidth().padding(top = 28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** Sample data for screenshots and tests. */
data class HubPreviewData(
    val banners: List<PromoBanner> = emptyList(),
    val reorders: List<Reorder> = emptyList(),
    val hotels: List<Vendor> = emptyList(),
    val stores: List<StoreListItem> = emptyList(),
    val property: List<MarketListing> = emptyList(),
    val secondHand: List<MarketListing> = emptyList(),
    /** Section key (food, property, second_hand ...) to photo address. */
    val tileImages: Map<String, String> = emptyMap(),
)

/** The key City Admin uses for this section's photo. */
internal val HubSection.photoKey: String get() = if (this == HubSection.SecondHand) "second_hand" else name.lowercase()

/** One "Order again" card: the shop or hotel of a past order. */
data class Reorder(val vendorId: String, val name: String, val isStore: Boolean, val lastTotal: Double)

// ------------------------------------------------------------------------------------------------ header, search

/**
 * The big photo on top: a real food photo of this city with what is open right now and one button to order.
 * The cream sheet with the search box and the section tiles slides over its lower edge.
 */
@Composable
private fun HubHero(tiles: HubTiles, images: Map<String, String>, hotels: Preview<Vendor>, city: City?, address: String?, unread: Int, actions: HubActions) {
    val small = LocalConfiguration.current.screenHeightDp < 700
    val list = (hotels as? Preview.Ready)?.items.orEmpty()
    val open = list.count { it.isEffectivelyOpenNow(city) }
    val closure = com.example.util.cityClosure(city)
    val cityName = city?.name
    // the photo City Admin set for Food, else the first open hotel that has a photo; with Food and Stores off, the Property photo
    val photo = if (!tiles.shopping) images[HubSection.Property.photoKey]
        else images[HubSection.Food.photoKey] ?: list.filter { !it.bannerUrl.isNullOrBlank() }.maxByOrNull { it.isEffectivelyOpenNow(city) }?.bannerUrl
    // Kannada first where people speak it, plain English elsewhere
    val kannada = city?.state.equals("Karnataka", ignoreCase = true)
    Column(Modifier.fillMaxWidth()) {
        PhotoHero(photo, if (tiles.food) R.drawable.art_biryani else if (tiles.stores) R.drawable.art_veg else R.drawable.art_home, if (small) 286.dp else 346.dp) {
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 14.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BrandWordmark(34.dp, onGreen = true)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        Modifier.heightIn(min = 44.dp).clip(MkShape.Pill).clickable(onClick = actions.openAddress).padding(start = 10.dp, end = 8.dp).testTag("hub_address"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Place, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(address ?: cityName ?: "Add address", style = MkType.Label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 124.dp).weight(1f, fill = false))
                        Icon(Icons.Rounded.KeyboardArrowDown, "Change address", tint = Color.White, modifier = Modifier.size(19.dp))
                    }
                }
                Spacer(Modifier.width(4.dp))
                RoundIconButton(Icons.Outlined.Notifications, "Notifications", actions.openNotifications, Modifier.testTag("hub_bell"), size = 42.dp, badge = unread, tint = Color.White, container = Color.White.copy(alpha = 0.2f))
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 38.dp)) {
                Text(
                    when {
                        tiles.food -> if (kannada) "ಬಿಸಿ ಬಿಸಿ ಊಟ ಬೇಕಾ?" else "Hungry? Hot food near you"
                        tiles.stores -> if (kannada) "ಇಂದು ಏನು ಬೇಕು?" else "What do you need today?"
                        else -> if (kannada) "ಮನೆ ಬೇಕಾ? ಬೈಕ್ ಮಾರಬೇಕಾ?" else "Homes and second-hand near you"
                    },
                    style = MkType.Display.copy(lineHeight = 38.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when {
                        !tiles.shopping -> "Rent, buy or sell in ${cityName ?: "your town"}. Post free."
                        closure != null -> closure.title
                        !tiles.food -> "Shops, homes and more in your town"
                        open == 1 -> "1 hotel open now"
                        open >= 30 -> "30+ hotels open now" // the list asks for 30
                        open > 1 -> "$open hotels open now"
                        else -> "Hotels of ${cityName ?: "your town"}, at your door"
                    },
                    style = MkType.Label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color(0xFFE9F3EC),
                )
                Spacer(Modifier.height(10.dp))
                if (tiles.shopping) {
                    val section = if (tiles.food) HubSection.Food else HubSection.Stores
                    Row(
                        Modifier.height(46.dp).clip(MkShape.Pill).background(Mk.Orange).clickable { actions.openSection(section) }.padding(start = 20.dp, end = 12.dp).testTag("hub_tile_${section.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (tiles.food) "Order food" else "See shops", style = MkType.Title, color = InkOnOrange)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = InkOnOrange)
                    }
                } else Row(
                    Modifier.height(46.dp).clip(MkShape.Pill).background(Mk.Orange).clickable(onClick = actions.postAd).padding(start = 14.dp, end = 18.dp).testTag("hub_post_ad"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = InkOnOrange)
                    Spacer(Modifier.width(6.dp))
                    Text("Post free ad", style = MkType.Title, color = InkOnOrange)
                }
            }
        }
        Column(Modifier.offset(y = (-26).dp).clip(SheetTop).background(Mk.Canvas).padding(top = 16.dp)) {
            HubSearchBar(actions.openSearch, Modifier.padding(horizontal = MkGutter), if (tiles.shopping) "Search food, shops, homes" else "Search homes, plots, bikes, mobiles")
        }
    }
}

@Composable
private fun HubSearchBar(onClick: () -> Unit, modifier: Modifier = Modifier, hint: String = "Search food, shops, homes") {
    Surface(onClick = onClick, shape = MkShape.Md, color = Mk.Surface, modifier = modifier.fillMaxWidth().height(52.dp).testTag("hub_search")) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Mk.Brand, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Text(hint, style = MkType.Body, color = Mk.Ink3, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.Mic, null, tint = Mk.Brand, modifier = Modifier.size(23.dp))
        }
    }
}

// ------------------------------------------------------------------------------------------------ section tiles

private data class Tile(val section: HubSection, val art: Int, val title: String, val bg: Color)

/** Everything besides food as a row of photo tiles. Only what this city has. Food is the big photo above. */
@Composable
private fun SectionTiles(t: HubTiles, images: Map<String, String>, onOpen: (HubSection) -> Unit) {
    val list = buildList {
        if (t.stores && t.food) add(Tile(HubSection.Stores, R.drawable.art_veg, if (t.storesAreShops) "Stores" else "Grocery", PastelMint))
        if (t.market) {
            add(Tile(HubSection.Property, R.drawable.art_home, "Property", PastelSky))
            add(Tile(HubSection.SecondHand, R.drawable.art_used, "Second-hand", PastelMist))
        }
        if (t.helper) add(Tile(HubSection.Helper, R.drawable.art_helper, "Helper", PastelPeach))
    }
    if (list.isEmpty()) return
    val perRow = if (list.size == 4 || list.size == 2) 2 else 3
    Column(Modifier.offset(y = (-12).dp).padding(horizontal = MkGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    PhotoTile(tile.title, images[tile.section.photoKey], tile.art, { onOpen(tile.section) }, Modifier.weight(1f).height(if (list.size == 2) 116.dp else if (perRow == 2) 92.dp else 108.dp).testTag("hub_tile_${tile.section.name.lowercase()}"), background = tile.bg, artSize = 56.dp)
                }
            }
        }
    }
}

/** With only Property and Second-hand: how short posting is, with one button to start. */
@Composable
private fun EasyPostCard(onPost: () -> Unit, modifier: Modifier = Modifier) {
    MkCard(modifier.testTag("hub_easy_post"), padding = 14.dp, onClick = onPost) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sell or rent out in 3 steps", style = MkType.Title, color = Mk.Ink)
                Spacer(Modifier.height(2.dp))
                Text("Pick the type, add price and photos. It is free.", style = MkType.Caption, color = Mk.Ink2)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(44.dp).clip(CircleShape).background(Mk.Orange), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, "Post free ad", tint = InkOnOrange)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("1" to "Type", "2" to "Price", "3" to "Photos").forEach { (n, t) ->
                Row(Modifier.clip(MkShape.Pill).background(Mk.BrandSoft).padding(horizontal = 10.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(n, style = MkType.Micro, color = Mk.BrandDeep)
                    Spacer(Modifier.width(5.dp))
                    Text(t, style = MkType.Micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Mk.BrandDeep, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ComingSoonStrip(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(MkShape.Md).background(PastelMist).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(R.drawable.art_medicine, 30.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text("Coming soon", style = MkType.Label, color = Mk.Ink)
            Text("Medicine · Pickup & Drop · Kisan", style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ------------------------------------------------------------------------------------------------ offers

@Composable
private fun OffersRow(repository: SndmartRepository, cityId: String?, sample: List<PromoBanner>?, actions: HubActions, modifier: Modifier) {
    var banners by remember(cityId) { mutableStateOf(sample ?: emptyList()) }
    LaunchedEffect(cityId) {
        if (sample != null || cityId == null) return@LaunchedEffect
        // offers from every section in one row: food, grocery and stores banners together (each once)
        banners = coroutineScope {
            listOf("food", "grocery", "stores").map { p -> async { repository.getPromoBanners(cityId, p) } }.flatMap { it.await() }
        }.distinctBy { it.id }.sortedBy { it.sortOrder }.take(8)
    }
    if (banners.isEmpty()) return
    LazyRow(modifier, contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(banners, key = { it.id }) { b ->
            Box(
                Modifier.width(320.dp).height(140.dp).clip(RoundedCornerShape(26.dp)).background(Mk.BrandSoft).clickable {
                    when (b.linkType) {
                        "hotel" -> b.linkValue?.let { actions.openHotel(it, b.title ?: "Hotel") } ?: actions.openSection(HubSection.Food)
                        "category" -> actions.openSection(HubSection.Stores)
                        else -> actions.openSection(if (b.placement == "food") HubSection.Food else HubSection.Stores)
                    }
                },
            ) {
                AsyncImage(b.imageUrl, b.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                if (b.showText && !b.title.isNullOrBlank()) Column(
                    Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xCC0A2E1C), Color.Transparent))).padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(b.title!!, style = MkType.H2.copy(fontSize = 19.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.7f))
                    b.subtitle?.let { Text(it, style = MkType.Caption, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.7f)) }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ for you

@Composable
private fun ForYou(repository: SndmartRepository, userId: String?, sample: HubPreviewData?, hotels: Preview<Vendor>, actions: HubActions) {
    var reorders by remember(userId) { mutableStateOf(sample?.reorders ?: emptyList()) }
    LaunchedEffect(userId) {
        if (sample != null || userId == null) return@LaunchedEffect
        coroutineScope {
            val orders = repository.getMyOrders(userId, limit = 15).getOrNull().orEmpty()
                .filter { it.status == "delivered" && it.vendorId != null }.distinctBy { it.vendorId }.take(3)
            if (orders.isNotEmpty()) {
                val names = repository.getVendorNames(orders.mapNotNull { it.vendorId })
                reorders = orders.mapNotNull { o ->
                    val id = o.vendorId ?: return@mapNotNull null
                    Reorder(id, names[id] ?: return@mapNotNull null, StoresRepository.isStoreVendor(id), o.totalAmount)
                }
            }
        }
    }
    if (reorders.isEmpty()) return
    Column {
        HubSectionHead("Order again", null, null) {}
        val photos = (hotels as? Preview.Ready)?.items.orEmpty().associate { it.id to it.bannerUrl }
        LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(reorders, key = { it.vendorId }) { r ->
                Box(Modifier.size(width = 156.dp, height = 148.dp).clip(MkShape.Lg).clickable { if (r.isStore) actions.openStore(r.vendorId) else actions.openHotel(r.vendorId, r.name) }.testTag("hub_reorder")) {
                    FillPhoto(photos[r.vendorId], if (r.isStore) R.drawable.art_veg else artForFood(r.name), r.name, Modifier.matchParentSize(), artSize = 76.dp, artBias = 0f)
                    Box(Modifier.matchParentSize().photoShade(0.15f))
                    PhotoChip("Order again", Modifier.align(Alignment.TopStart).padding(9.dp), icon = Icons.Rounded.Replay)
                    Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Text(r.name, style = MkType.Label.copy(fontSize = 15.sp, lineHeight = 21.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Last time " + rupees(r.lastTotal), style = MkType.Caption, color = Color(0xFFE9F3EC))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ section previews

@Composable
private fun HubSectionHead(title: String, sub: String?, action: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = MkGutter + 2.dp, end = 6.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MkType.H2, color = Mk.Ink)
            if (sub != null) Text(sub, style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (action != null) TextButton(onClick = onAction) {
            Text(action, style = MkType.Label, color = Mk.Brand)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Mk.Brand, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PreviewSkeletonRow() {
    LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp), userScrollEnabled = false) {
        items(3) { Box(Modifier.width(152.dp).height(160.dp).clip(MkShape.Lg).background(Mk.Sunken)) }
    }
}

/** The hotels as wide photos, open ones first. */
@Composable
private fun FoodPreview(s: Preview<Vendor>, city: City?, actions: HubActions) {
    if (s is Preview.Ready && s.items.isEmpty()) return
    Column {
        val anyOpen = (s as? Preview.Ready)?.items?.any { it.isEffectivelyOpenNow(city) } != false
        HubSectionHead(if (anyOpen) "Open now" else "Hotels near you", null, "See all") { actions.openSection(HubSection.Food) }
        when (s) {
            Preview.Loading -> Column(Modifier.padding(horizontal = MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) { Box(Modifier.fillMaxWidth().height(188.dp).clip(MkShape.Lg).background(Mk.Sunken)) }
            }
            is Preview.Ready -> Column(Modifier.padding(horizontal = MkGutter), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                s.items.sortedByDescending { it.isEffectivelyOpenNow(city) }.take(4).forEach { v ->
                    val open = v.isEffectivelyOpenNow(city)
                    WidePhotoCard(
                        v.name, listOfNotNull(v.address?.takeIf { it.isNotBlank() }).joinToString(), v.bannerUrl, artForFood(v.name), { actions.openHotel(v.id, v.name) },
                        chip = if (open) "Open now" else "Closed now", dimmed = !open,
                    )
                }
            }
        }
    }
}

@Composable
private fun StoresPreview(repository: SndmartRepository, cityId: String?, sample: List<StoreListItem>?, actions: HubActions) {
    var state by remember(cityId) { mutableStateOf<Preview<StoreListItem>>(sample?.let { Preview.Ready(it) } ?: Preview.Loading) }
    LaunchedEffect(cityId) {
        if (sample != null || cityId == null) return@LaunchedEffect
        val loc = StoresRepository.customerLocation(repository)
        val list = StoresRepository.listStores(cityId, loc, null).getOrNull().orEmpty()
        state = Preview.Ready(list.sortedWith(compareByDescending<StoreListItem> { it.isOpen }.thenBy { it.distanceKm ?: 1e9 }).take(6), list.size)
    }
    val s = state
    if (s is Preview.Ready && s.items.isEmpty()) return
    Column {
        HubSectionHead("Shops near you", null, "See all") { actions.openSection(HubSection.Stores) }
        when (s) {
            Preview.Loading -> PreviewSkeletonRow()
            is Preview.Ready -> LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.items, key = { it.storeId }) { st ->
                    val sub = listOfNotNull(st.categoryName.takeIf { it.isNotBlank() }, st.distanceKm?.let { distanceText(it) }).joinToString(" · ")
                    PreviewCard(st.bannerUrl, R.drawable.art_veg, pastelFor(st.name), st.name, sub.ifBlank { if (st.isOpen) "Open now" else "Closed now" }) { actions.openStore(st.storeId) }
                }
            }
        }
    }
}

/** A tall photo with the name on it, for a row that slides sideways. */
@Composable
private fun PreviewCard(image: String?, art: Int, bg: Color, title: String, sub: String, onClick: () -> Unit) {
    Box(Modifier.size(width = 158.dp, height = 176.dp).clip(MkShape.Lg).clickable(onClick = onClick)) {
        FillPhoto(image, art, title, Modifier.matchParentSize(), artSize = 88.dp, background = bg, artBias = -0.4f)
        Box(Modifier.matchParentSize().photoShade(0.35f))
        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 13.dp, vertical = 11.dp)) {
            Text(title, style = MkType.Label.copy(fontSize = 15.sp, lineHeight = 21.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MkType.Caption, color = Color(0xFFE9F3EC), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Property or Second-hand: a short row of the closest posts. */
@Composable
private fun MarketPreview(kind: String, cityId: String?, sample: List<MarketListing>?, actions: HubActions) {
    var state by remember(cityId) { mutableStateOf<Preview<MarketListing>>(sample?.let { Preview.Ready(it) } ?: Preview.Loading) }
    LaunchedEffect(cityId) {
        if (sample != null || cityId == null) return@LaunchedEffect
        // only this section's posts (Property, or Second-hand with its many groups)
        val fix = LastFix.value
        val list = MarketRepository.nearby(cityId, fix?.lat, fix?.lng, 30.0, null, "", if (fix != null) "nearest" else "newest", 0, 10, kind = kind)
            .getOrNull()?.first.orEmpty().filter { it.kind == null || it.kind == kind }
        state = Preview.Ready(list.take(6), list.size)
    }
    val title = if (kind == "property") "Property" else "Second-hand"
    val section = if (kind == "property") HubSection.Property else HubSection.SecondHand
    val s = state
    Column {
        HubSectionHead(title, if (kind == "property") "Rent, buy, PG and plots" else "Buy and sell in your city", "See all") { actions.openSection(section) }
        when {
            s is Preview.Loading -> PreviewSkeletonRow()
            s is Preview.Ready && s.items.isEmpty() -> InviteCard(
                if (kind == "property") R.drawable.art_home else R.drawable.art_used,
                if (kind == "property") "Have a house or shop to rent?" else "Sell what you don't use",
                if (kind == "property") "Post it free. People near you see it first." else "Bikes, mobiles, furniture. Post free, meet near home.",
            ) { actions.openSection(section) }
            s is Preview.Ready -> LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.items, key = { it.id }) { l ->
                    Box(Modifier.size(width = if (kind == "property") 214.dp else 158.dp, height = 176.dp).clip(MkShape.Lg).clickable { actions.openListing(l.id) }) {
                        ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName), Modifier.matchParentSize(), iconBias = -0.35f)
                        Box(Modifier.matchParentSize().photoShade(0.25f))
                        if (l.sellerVerified) MkTag("Verified", Tone.Brand, Modifier.align(Alignment.TopStart).padding(9.dp))
                        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 13.dp, vertical = 11.dp)) {
                            Text(rupees(l.price, l.period), style = MkType.Title, color = Color.White, maxLines = 1)
                            Text(l.title, style = MkType.Caption, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val where = listOfNotNull(l.locality, l.distanceKm?.let { distanceText(it) }).joinToString(" · ")
                            if (where.isNotBlank()) Text(where, style = MkType.Micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Color(0xFFD9E7DE), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteCard(art: Int, title: String, body: String, onClick: () -> Unit) {
    MkCard(Modifier.padding(horizontal = MkGutter), padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Art(art, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MkType.Label, color = Mk.Ink)
                Text(body, style = MkType.Caption, color = Mk.Ink3)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Mk.Ink3)
        }
    }
}
