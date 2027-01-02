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
            if (!tiles.shopping && tiles.market) item("easyPost") { EasyPostCard(actions.postAd, Modifier.padding(horizontal = MkGutter).padding(top = 18.dp)) }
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
 * The green top: name, address, search, one line on what is open right now and one button. Under it a real photo of this
 * city as a complete picture with clean edges; no words and no shade on it.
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
    val art = if (tiles.food) R.drawable.art_biryani else if (tiles.stores) R.drawable.art_veg else R.drawable.art_home
    PageHero(
        photo, art, if (small) 136.dp else 172.dp,
        above = {
            HubSearchBar(actions.openSearch, Modifier.padding(horizontal = MkGutter).padding(top = 2.dp), if (tiles.shopping) "Search food, shops, homes" else "Search homes, plots, bikes, mobiles")
            Text(
                when {
                    tiles.food -> if (kannada) "ಬಿಸಿ ಬಿಸಿ ಊಟ ಬೇಕಾ?" else "Hungry? Hot food near you"
                    tiles.stores -> if (kannada) "ಇಂದು ಏನು ಬೇಕು?" else "What do you need today?"
                    else -> if (kannada) "ಮನೆ ಬೇಕಾ? ಬೈಕ್ ಮಾರಬೇಕಾ?" else "Homes and second-hand near you"
                },
                style = MkType.Display.copy(fontSize = 25.sp, lineHeight = 34.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 12.dp),
            )
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 16.dp, top = 2.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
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
                    style = MkType.Label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = Color(0xFFE9F3EC), maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                if (tiles.shopping) {
                    val section = if (tiles.food) HubSection.Food else HubSection.Stores
                    Row(
                        Modifier.height(46.dp).clip(MkShape.Pill).background(Mk.Orange).clickable { actions.openSection(section) }.padding(start = 18.dp, end = 10.dp).testTag("hub_tile_${section.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (tiles.food) "Order food" else "See shops", style = MkType.Title, color = InkOnOrange, maxLines = 1)
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = InkOnOrange)
                    }
                } else Row(
                    Modifier.height(46.dp).clip(MkShape.Pill).background(Mk.Orange).clickable(onClick = actions.postAd).padding(start = 12.dp, end = 16.dp).testTag("hub_post_ad"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = InkOnOrange)
                    Spacer(Modifier.width(5.dp))
                    Text("Post free ad", style = MkType.Title, color = InkOnOrange, maxLines = 1)
                }
            }
        },
    ) {
        BrandWordmark(34.dp, onGreen = true)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Row(
                Modifier.heightIn(min = 44.dp).clip(MkShape.Pill).clickable(onClick = actions.openAddress).padding(start = 10.dp, end = 4.dp).testTag("hub_address"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Place, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(address ?: cityName ?: "Add address", style = MkType.Label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 124.dp).weight(1f, fill = false))
                Icon(Icons.Rounded.KeyboardArrowDown, "Change address", tint = Color.White, modifier = Modifier.size(19.dp))
            }
        }
        RoundIconButton(Icons.Outlined.Notifications, "Notifications", actions.openNotifications, Modifier.testTag("hub_bell"), size = 42.dp, badge = unread, tint = Color.White, container = Color.White.copy(alpha = 0.2f))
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
    Column(Modifier.padding(horizontal = MkGutter).padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        list.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile ->
                    PhotoTile(tile.title, images[tile.section.photoKey], tile.art, { onOpen(tile.section) }, Modifier.weight(1f).height(if (list.size == 2) 124.dp else if (perRow == 2) 104.dp else 116.dp).testTag("hub_tile_${tile.section.name.lowercase()}"), background = tile.bg, artSize = 56.dp)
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
                // an offer with words: the words on a plain green panel, the picture clean beside them
                if (!b.showText || b.title.isNullOrBlank()) AsyncImage(b.imageUrl, b.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                else Row(Modifier.matchParentSize().background(Mk.BrandDeep)) {
                    Column(Modifier.weight(1.15f).fillMaxHeight().padding(start = 16.dp, end = 10.dp), verticalArrangement = Arrangement.Center) {
                        Text(b.title!!, style = MkType.H2.copy(fontSize = 19.sp), color = Color.White, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        b.subtitle?.let { Text(it, style = MkType.Caption, color = Color(0xFFD3EBDC), maxLines = 2, overflow = TextOverflow.Ellipsis) }
                    }
                    AsyncImage(b.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.weight(1f).fillMaxHeight())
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
    val photos = (hotels as? Preview.Ready)?.items.orEmpty().associate { it.id to it.bannerUrl }
    SectionBlock("Order again", BlockTints.Mint, HubBlock) {
        LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(reorders, key = { it.vendorId }) { r ->
                Column(Modifier.width(156.dp).clip(MkShape.Md).background(Mk.Surface).clickable { if (r.isStore) actions.openStore(r.vendorId) else actions.openHotel(r.vendorId, r.name) }.padding(7.dp).testTag("hub_reorder")) {
                    FillPhoto(photos[r.vendorId], if (r.isStore) R.drawable.art_veg else artForFood(r.name), r.name, Modifier.fillMaxWidth().height(88.dp).clip(RoundedCornerShape(13.dp)), artSize = 68.dp)
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 7.dp, bottom = 3.dp)) {
                        Text(r.name, style = MkType.Label.copy(fontSize = 15.sp, lineHeight = 21.sp), color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Last time " + rupees(r.lastTotal), style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------------------------ section previews

/** The outer edge of a section block on the home, with a clear gap before it. */
private val HubBlock = Modifier.padding(horizontal = 10.dp).padding(top = 18.dp)

/** Heading on the page itself, for the hotels: each hotel under it is a block of its own. */
@Composable
private fun HubSectionHead(title: String, action: String, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = MkGutter + 2.dp, end = 6.dp, top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MkType.H2, color = Mk.Ink, modifier = Modifier.weight(1f))
        TextButton(onClick = onAction) {
            Text(action, style = MkType.Label, color = Mk.Brand)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Mk.Brand, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PreviewSkeletonRow() {
    LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), userScrollEnabled = false) {
        items(3) { Box(Modifier.width(152.dp).height(160.dp).clip(MkShape.Md).background(Color.White.copy(alpha = 0.6f))) }
    }
}

/** The hotels, open ones first: each one a block in its own colour with a clear gap between two. */
@Composable
private fun FoodPreview(s: Preview<Vendor>, city: City?, actions: HubActions) {
    if (s is Preview.Ready && s.items.isEmpty()) return
    Column {
        val anyOpen = (s as? Preview.Ready)?.items?.any { it.isEffectivelyOpenNow(city) } != false
        HubSectionHead(if (anyOpen) "Open now" else "Hotels near you", "See all") { actions.openSection(HubSection.Food) }
        when (s) {
            Preview.Loading -> Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(2) { Box(Modifier.fillMaxWidth().height(188.dp).clip(MkShape.Lg).background(Mk.Sunken)) }
            }
            is Preview.Ready -> Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                s.items.sortedByDescending { it.isEffectivelyOpenNow(city) }.take(4).forEach { v ->
                    val open = v.isEffectivelyOpenNow(city)
                    WidePhotoCard(
                        v.name, listOfNotNull(v.address?.takeIf { it.isNotBlank() }).joinToString(), v.bannerUrl, artForFood(v.name), { actions.openHotel(v.id, v.name) },
                        chip = if (open) "Open now" else "Closed now", dimmed = !open, tint = remember(v.id) { BlockTints.of(v.id) },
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
    SectionBlock("Shops near you", BlockTints.Teal, HubBlock, action = "See all", onAction = { actions.openSection(HubSection.Stores) }) {
        when (s) {
            Preview.Loading -> PreviewSkeletonRow()
            is Preview.Ready -> LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.items, key = { it.storeId }) { st ->
                    val sub = listOfNotNull(st.categoryName.takeIf { it.isNotBlank() }, st.distanceKm?.let { distanceText(it) }).joinToString(" · ")
                    PreviewCard(st.bannerUrl, R.drawable.art_veg, pastelFor(st.name), st.name, sub.ifBlank { if (st.isOpen) "Open now" else "Closed now" }) { actions.openStore(st.storeId) }
                }
            }
        }
    }
}

/** A white card for a row that slides sideways: a clean photo with the name under it. */
@Composable
private fun PreviewCard(image: String?, art: Int, bg: Color, title: String, sub: String, onClick: () -> Unit) {
    Column(Modifier.width(158.dp).clip(MkShape.Md).background(Mk.Surface).clickable(onClick = onClick).padding(7.dp)) {
        FillPhoto(image, art, title, Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(13.dp)), artSize = 80.dp, background = bg)
        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 7.dp, bottom = 3.dp)) {
            Text(title, style = MkType.Label.copy(fontSize = 15.sp, lineHeight = 21.sp), color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    SectionBlock(
        title, if (kind == "property") BlockTints.Sky else BlockTints.Honey, HubBlock,
        sub = if (kind == "property") "Rent, buy, PG and plots" else "Buy and sell in your city", action = "See all", onAction = { actions.openSection(section) },
    ) {
        when {
            s is Preview.Loading -> PreviewSkeletonRow()
            s is Preview.Ready && s.items.isEmpty() -> InviteCard(
                if (kind == "property") R.drawable.art_home else R.drawable.art_used,
                if (kind == "property") "Have a house or shop to rent?" else "Sell what you don't use",
                if (kind == "property") "Post it free. People near you see it first." else "Bikes, mobiles, furniture. Post free, meet near home.",
            ) { actions.openSection(section) }
            s is Preview.Ready -> LazyRow(contentPadding = PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.items, key = { it.id }) { l ->
                    Column(Modifier.width(if (kind == "property") 206.dp else 162.dp).clip(MkShape.Md).background(Mk.Surface).clickable { actions.openListing(l.id) }.padding(7.dp)) {
                        ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName), Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(13.dp)))
                        Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 7.dp, bottom = 3.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(rupees(l.price, l.period), style = MkType.Title, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                if (l.sellerVerified) Icon(Icons.Rounded.Verified, "Verified", tint = Mk.Brand, modifier = Modifier.size(19.dp))
                            }
                            Text(l.title, style = MkType.Caption, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val where = listOfNotNull(l.locality, l.distanceKm?.let { distanceText(it) }).joinToString(" · ")
                            Text(where, style = MkType.Micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteCard(art: Int, title: String, body: String, onClick: () -> Unit) {
    MkCard(Modifier.padding(horizontal = 14.dp), padding = 14.dp, onClick = onClick) {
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
