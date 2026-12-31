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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.PromoBanner
import com.example.data.model.StoreListItem
import com.example.data.model.Vendor
import com.example.data.repository.GovtJob
import com.example.data.repository.MarketApplication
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
enum class HubSection { Food, Stores, Deals, Jobs, Property, SecondHand, Helper }

/** Everything the home needs from the app, so the screen itself has no navigation code (and tests can pass fakes). */
class HubActions(
    val openSection: (HubSection) -> Unit,
    val openSearch: () -> Unit,
    val openHotel: (id: String, name: String) -> Unit,
    val openStore: (id: String) -> Unit,
    val openListing: (id: String) -> Unit,
    val openGovtJobs: () -> Unit,
    val openApplications: () -> Unit,
    val openAddress: () -> Unit,
    val openNotifications: () -> Unit,
    val openProfile: () -> Unit,
)

/** What one section preview shows. Loaded on its own; a section with nothing to show hides itself. */
private sealed interface Preview<out T> {
    data object Loading : Preview<Nothing>
    data class Ready<T>(val items: List<T>, val total: Int = items.size) : Preview<T>
}

/** Which tiles this city has. Food, Stores and Helper follow the city's own switches. */
data class HubTiles(
    val food: Boolean = true, val stores: Boolean = true, val storesAreShops: Boolean = false, val deals: Boolean = false,
    val market: Boolean = true, val helper: Boolean = false,
)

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

    // the app's own bottom bar (Home, Cart, Orders, Profile) sits under this screen
    Scaffold(containerColor = Mk.Canvas, contentWindowInsets = WindowInsets(0)) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize().testTag("hub_home"), contentPadding = PaddingValues(bottom = 24.dp)) {
            item("header") { HubHeader(addressLabel, city?.name, city?.state, unread, actions) }
            item("grid") { SectionGrid(tiles, tileImages, actions.openSection, Modifier.padding(top = 16.dp)) }
            item("offers") { OffersRow(repository, cityId, city?.name, preview?.banners, actions, Modifier.padding(top = 12.dp)) }
            if (userId != null || preview != null) item("forYou") { ForYou(repository, userId, preview, actions) }
            if (tiles.food) item("food") { FoodPreview(repository, cityId, preview?.hotels, actions) }
            if (tiles.stores && tiles.storesAreShops) item("stores") { StoresPreview(repository, cityId, preview?.stores, actions) }
            if (tiles.market) {
                item("jobs") { JobsPreview(cityId, preview, actions) }
                item("property") { MarketPreview("property", cityId, preview?.property, actions) }
                item("second") { MarketPreview("item", cityId, preview?.secondHand, actions) }
            }
            item("soon") { ComingSoonStrip(Modifier.padding(horizontal = MkGutter).padding(top = 24.dp)) }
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
    val application: MarketApplication? = null,
    val hotels: List<Vendor> = emptyList(),
    val stores: List<StoreListItem> = emptyList(),
    val jobs: List<MarketListing> = emptyList(),
    val govt: List<GovtJob> = emptyList(),
    val property: List<MarketListing> = emptyList(),
    val secondHand: List<MarketListing> = emptyList(),
    /** Section key (food, jobs, second_hand ...) to photo address. */
    val tileImages: Map<String, String> = emptyMap(),
)

/** The key City Admin uses for this section's photo. */
internal val HubSection.photoKey: String get() = if (this == HubSection.SecondHand) "second_hand" else name.lowercase()

/** One "Order again" card: the shop or hotel of a past order. */
data class Reorder(val vendorId: String, val name: String, val isStore: Boolean, val lastTotal: Double)

// ------------------------------------------------------------------------------------------------ header, search

/** Green block with round bottom corners: the name, where to deliver, the bell; the search box sits half over its edge. */
@Composable
private fun HubHeader(address: String?, cityName: String?, state: String?, unread: Int, actions: HubActions) {
    Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = 29.dp).clip(RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)).greenHeaderPattern()
                .padding(start = 20.dp, end = 14.dp, top = 10.dp, bottom = 45.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BrandWordmark(34.dp, onGreen = true)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Row(
                        Modifier.heightIn(min = 40.dp).clip(MkShape.Pill).background(Mk.BrandDeep).clickable(onClick = actions.openAddress).padding(start = 10.dp, end = 8.dp).testTag("hub_address"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Place, null, tint = Color.White, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(address ?: cityName ?: "Add address", style = MkType.Label.copy(fontSize = 14.sp), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 124.dp).weight(1f, fill = false))
                        Icon(Icons.Rounded.KeyboardArrowDown, "Change address", tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.width(8.dp))
                RoundIconButton(Icons.Outlined.Notifications, "Notifications", actions.openNotifications, Modifier.testTag("hub_bell"), size = 40.dp, badge = unread)
            }
            Spacer(Modifier.height(18.dp))
            // Kannada first where people speak it, plain English elsewhere
            Text(if (state.equals("Karnataka", ignoreCase = true)) "ಇಂದು ಏನು ಬೇಕು?" else "What do you need today?", style = MkType.H1.copy(fontSize = 24.sp, lineHeight = 32.sp), color = Color.White)
            Text("Food, shops, jobs and homes in your town", style = MkType.BodySm, color = Color(0xFFD9EFE1))
        }
        HubSearchBar(actions.openSearch, Modifier.align(Alignment.BottomCenter).padding(horizontal = MkGutter))
    }
}

@Composable
private fun HubSearchBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = MkShape.Pill, color = Mk.Surface, shadowElevation = 6.dp, modifier = modifier.fillMaxWidth().height(58.dp).testTag("hub_search")) {
        Row(Modifier.padding(start = 18.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Mk.Brand, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(10.dp))
            Text("Search food, shops, jobs, homes", style = MkType.Body, color = Mk.Ink3, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.size(42.dp).clip(CircleShape).background(Mk.Orange), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Mic, null, tint = Color.White, modifier = Modifier.size(23.dp)) }
        }
    }
}

// ------------------------------------------------------------------------------------------------ section tiles

private data class Tile(val section: HubSection, val art: Int, val title: String, val sub: String, val bg: Color = Color.White, val tag: String? = null)

/** Food and shops big on top, everything else as small white tiles under them. Only what this city has. */
@Composable
private fun SectionGrid(t: HubTiles, images: Map<String, String>, onOpen: (HubSection) -> Unit, modifier: Modifier = Modifier) {
    val big = buildList {
        if (t.food) add(Tile(HubSection.Food, R.drawable.art_biryani, "Food", "Hotels near you", PastelPeach))
        if (t.stores) add(Tile(HubSection.Stores, R.drawable.art_veg, if (t.storesAreShops) "Stores" else "Grocery", "Kirana, sabzi", PastelMint))
    }
    val small = buildList {
        if (t.market) {
            add(Tile(HubSection.Jobs, R.drawable.art_jobs, "Jobs", "Work near you"))
            add(Tile(HubSection.Property, R.drawable.art_home, "Property", "Rent, buy, plots"))
            add(Tile(HubSection.SecondHand, R.drawable.art_used, "Second-hand", "Buy & sell"))
        }
        if (t.deals) add(Tile(HubSection.Deals, R.drawable.art_deal, "Deals", "Online offers", tag = "NEW"))
        if (t.helper) add(Tile(HubSection.Helper, R.drawable.art_helper, "Helper", "Quick help"))
    }
    Column(modifier.padding(horizontal = MkGutter), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (big.isNotEmpty()) Row(Modifier.fillMaxWidth().height(164.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            big.forEachIndexed { i, tile -> BigTile(tile, images[tile.section.photoKey], Modifier.weight(if (i == 0 && big.size == 2) 1.72f else 1f).fillMaxHeight(), arrow = i == 0) { onOpen(tile.section) } }
        }
        // 3 in a row; 4 tiles go 2 + 2
        small.chunked(if (small.size == 4) 2 else 3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { tile -> SmallTile(tile, images[tile.section.photoKey], Modifier.weight(1f)) { onOpen(tile.section) } }
            }
        }
    }
}

@Composable
private fun BigTile(t: Tile, photo: String?, modifier: Modifier, arrow: Boolean, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(26.dp)).background(t.bg).clickable(onClick = onClick).testTag("hub_tile_${t.section.name.lowercase()}")) {
        // the drawing stays underneath, so it shows while the photo loads and if it cannot be loaded
        Box(Modifier.align(Alignment.BottomEnd).padding(end = if (arrow) 8.dp else 12.dp, bottom = if (arrow) 0.dp else 8.dp)) {
            Art(t.art, if (arrow) 116.dp else 88.dp)
            if (photo != null) AsyncImage(photo, t.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().padding(6.dp).clip(RoundedCornerShape(22.dp)))
        }
        Column(Modifier.padding(start = if (arrow) 18.dp else 14.dp, top = 14.dp, end = 8.dp)) {
            Text(t.title, style = MkType.H1, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.sub, style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (arrow) Box(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 16.dp).size(width = 42.dp, height = 28.dp).clip(MkShape.Pill).background(Mk.Ink), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SmallTile(t: Tile, photo: String?, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(22.dp)).background(t.bg).clickable(onClick = onClick).testTag("hub_tile_${t.section.name.lowercase()}")) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 11.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(contentAlignment = Alignment.Center) {
                Art(t.art, 46.dp)
                if (photo != null) AsyncImage(photo, t.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)))
            }
            Spacer(Modifier.height(6.dp))
            Text(t.title, style = MkType.Label.copy(fontSize = if (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp < 350) 12.5.sp else 14.sp), color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (t.tag != null) Text(
            t.tag, color = InkOnOrange, style = MkType.Micro.copy(fontSize = 10.sp),
            modifier = Modifier.align(Alignment.TopEnd).padding(7.dp).clip(MkShape.Pill).background(Mk.Orange).padding(horizontal = 6.dp),
        )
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
private fun OffersRow(repository: SndmartRepository, cityId: String?, cityName: String?, sample: List<PromoBanner>?, actions: HubActions, modifier: Modifier) {
    var banners by remember(cityId) { mutableStateOf(sample ?: emptyList()) }
    LaunchedEffect(cityId) {
        if (sample != null || cityId == null) return@LaunchedEffect
        // offers from every section in one row: food, grocery and stores banners together (each once)
        banners = coroutineScope {
            listOf("food", "grocery", "stores").map { p -> async { repository.getPromoBanners(cityId, p) } }.flatMap { it.await() }
        }.distinctBy { it.id }.sortedBy { it.sortOrder }.take(8)
    }
    if (banners.isEmpty()) {
        WelcomeBanner(cityName, modifier.padding(horizontal = MkGutter)) { actions.openSection(HubSection.Food) }
        return
    }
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

/** Shown while the city has no offers: a friendly line, no promise. */
@Composable
private fun WelcomeBanner(cityName: String?, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Mk.Orange).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Art(R.drawable.art_scooter, 58.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Order from your own town", style = MkType.Title, color = InkOnOrange)
            Text(if (cityName != null) "Hotels and shops of $cityName, at your door" else "Hotels and shops near you, at your door", style = MkType.Caption, color = Color(0xFF3D1E02))
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = InkOnOrange)
    }
}

// ------------------------------------------------------------------------------------------------ for you

@Composable
private fun ForYou(repository: SndmartRepository, userId: String?, sample: HubPreviewData?, actions: HubActions) {
    var reorders by remember(userId) { mutableStateOf(sample?.reorders ?: emptyList()) }
    var application by remember(userId) { mutableStateOf(sample?.application) }
    LaunchedEffect(userId) {
        if (sample != null || userId == null) return@LaunchedEffect
        coroutineScope {
            val apps = async { MarketRepository.myApplications().getOrNull().orEmpty() }
            val orders = repository.getMyOrders(userId, limit = 15).getOrNull().orEmpty()
                .filter { it.status == "delivered" && it.vendorId != null }.distinctBy { it.vendorId }.take(3)
            if (orders.isNotEmpty()) {
                val names = repository.getVendorNames(orders.mapNotNull { it.vendorId })
                reorders = orders.mapNotNull { o ->
                    val id = o.vendorId ?: return@mapNotNull null
                    Reorder(id, names[id] ?: return@mapNotNull null, StoresRepository.isStoreVendor(id), o.totalAmount)
                }
            }
            application = apps.await().firstOrNull { it.status != "withdrawn" && it.listingStatus == "live" }
        }
    }
    if (reorders.isEmpty() && application == null) return
    Column {
        HubSectionHead("For you", "Based on what you use most", null) {}
        if (reorders.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(reorders, key = { it.vendorId }) { r ->
                MkCard(Modifier.width(250.dp), padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(MkShape.Md).background(if (r.isStore) PastelMint else PastelPeach), contentAlignment = Alignment.Center) {
                            Art(if (r.isStore) R.drawable.art_veg else R.drawable.art_biryani, 36.dp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.name, style = MkType.Label, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("Last order " + rupees(r.lastTotal), style = MkType.Caption, color = Mk.Ink3)
                        }
                    }
                    MkSecondaryButton("Order again", { if (r.isStore) actions.openStore(r.vendorId) else actions.openHotel(r.vendorId, r.name) }, Modifier.fillMaxWidth().padding(top = 10.dp), icon = Icons.Rounded.Replay, tint = Mk.Brand, compact = true)
                }
            }
        }
        application?.let { a ->
            MkCard(Modifier.padding(horizontal = MkGutter).padding(top = 10.dp), padding = 12.dp, onClick = actions.openApplications) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(MkShape.Md).background(Mk.Sunken), contentAlignment = Alignment.Center) { Art(R.drawable.art_jobs, 28.dp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.title + (a.employerName?.let { " at $it" } ?: ""), style = MkType.Label, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(applicationWords(a.status), style = MkType.Caption, color = Mk.Ink3)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Mk.Ink3)
                }
            }
        }
    }
}

private fun applicationWords(s: String) = when (s) {
    "shortlisted" -> "You are shortlisted. Their number is in My applications."
    "hired" -> "You are hired. Their number is in My applications."
    "rejected" -> "Not picked this time"
    "seen", "viewed" -> "Your application was seen"
    else -> "Application sent"
}

// ------------------------------------------------------------------------------------------------ section previews

@Composable
private fun HubSectionHead(title: String, sub: String?, action: String?, onAction: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = MkGutter + 2.dp, end = 6.dp, top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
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

@Composable
private fun FoodPreview(repository: SndmartRepository, cityId: String?, sample: List<Vendor>?, actions: HubActions) {
    var state by remember(cityId) { mutableStateOf<Preview<Vendor>>(sample?.let { Preview.Ready(it) } ?: Preview.Loading) }
    LaunchedEffect(cityId) {
        if (sample != null || cityId == null) return@LaunchedEffect
        val list = repository.getHotels(cityId, limit = 10).getOrNull().orEmpty().filter { it.isActive }
        state = Preview.Ready(list.sortedByDescending { it.isOpen }.take(6), list.size)
    }
    val s = state
    if (s is Preview.Ready && s.items.isEmpty()) return
    Column {
        HubSectionHead("Food near you", (s as? Preview.Ready)?.let { "${it.items.count { v -> v.isOpen }} open now" }, "See all") { actions.openSection(HubSection.Food) }
        when (s) {
            Preview.Loading -> PreviewSkeletonRow()
            is Preview.Ready -> LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.items, key = { it.id }) { v ->
                    PreviewCard(v.bannerUrl, artForFood(v.name), pastelFor(v.name), v.name, if (v.isOpen) "Open now" else "Closed now", if (v.isOpen) Mk.Success else Mk.Ink3) { actions.openHotel(v.id, v.name) }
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
        HubSectionHead("Shops near you", (s as? Preview.Ready)?.let { "${it.total} shops deliver to you" }, "See all") { actions.openSection(HubSection.Stores) }
        when (s) {
            Preview.Loading -> PreviewSkeletonRow()
            is Preview.Ready -> LazyRow(contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(s.items, key = { it.storeId }) { st ->
                    val sub = listOfNotNull(st.categoryName.takeIf { it.isNotBlank() }, st.distanceKm?.let { distanceText(it) }).joinToString(" · ")
                    PreviewCard(st.bannerUrl, R.drawable.art_veg, pastelFor(st.name), st.name, sub.ifBlank { if (st.isOpen) "Open now" else "Closed now" }, Mk.Ink3) { actions.openStore(st.storeId) }
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(image: String?, art: Int, bg: Color, title: String, sub: String, subColor: Color, onClick: () -> Unit) {
    MkCard(Modifier.width(160.dp), padding = 0.dp, onClick = onClick) {
        Box(Modifier.fillMaxWidth().height(96.dp).background(bg), contentAlignment = Alignment.Center) {
            Art(art, 80.dp)
            if (!image.isNullOrBlank()) AsyncImage(image, title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
            Text(title, style = MkType.Label, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MkType.Caption, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Jobs near you: two posts and the nearest government last date, in one small card. */
@Composable
private fun JobsPreview(cityId: String?, sample: HubPreviewData?, actions: HubActions) {
    var jobs by remember(cityId) { mutableStateOf<Preview<MarketListing>>(sample?.let { Preview.Ready(it.jobs) } ?: Preview.Loading) }
    var govt by remember(cityId) { mutableStateOf(sample?.govt ?: emptyList()) }
    var types by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(cityId) {
        if (sample != null || cityId == null) return@LaunchedEffect
        coroutineScope {
            val g = async { MarketRepository.govtJobs(cityId).getOrNull().orEmpty() }
            val t = async { MarketRepository.jobTypes() }
            val parent = MarketRepository.categories().getOrNull().orEmpty().firstOrNull { it.parentId == null && it.kind == "job" }
            val fix = LastFix.value
            val list = if (parent == null) emptyList() else MarketRepository.nearby(cityId, fix?.lat, fix?.lng, 30.0, parent.id, "", if (fix != null) "nearest" else "newest", 0, 10).getOrNull()?.first.orEmpty()
            types = t.await(); govt = g.await()
            jobs = Preview.Ready(list.take(2), list.size)
        }
    }
    val s = jobs
    val rows = (s as? Preview.Ready)?.items.orEmpty()
    if (s is Preview.Ready && rows.isEmpty() && govt.isEmpty()) {
        Column {
            HubSectionHead("Jobs near you", null, "Open") { actions.openSection(HubSection.Jobs) }
            InviteCard(R.drawable.art_work, "Need workers? Post a job free", "Local work, shop jobs and government jobs, all in Jobs.") { actions.openSection(HubSection.Jobs) }
        }
        return
    }
    Column {
        HubSectionHead("Jobs near you", if (s is Preview.Ready && s.total > 0) "${s.total} posts in your city" else null, "See all") { actions.openSection(HubSection.Jobs) }
        if (s is Preview.Loading) { PreviewSkeletonRow(); return@Column }
        MkCard(Modifier.padding(horizontal = MkGutter), padding = 0.dp) {
            rows.forEachIndexed { i, l ->
                if (i > 0) MkDivider()
                val local = l.categoryId != null && types[l.categoryId] == "local"
                JobRow(if (local) R.drawable.art_work else R.drawable.art_jobs, if (local) PastelMist else PastelSand, l.title, rupees(l.price, l.period),
                    listOfNotNull(l.locality, l.distanceKm?.let { distanceText(it) }).joinToString(" · "), if (local) "Local work" to Tone.Warn else "Private" to Tone.Info) { actions.openListing(l.id) }
            }
            govt.firstOrNull()?.let { g ->
                if (rows.isNotEmpty()) MkDivider()
                JobRow(R.drawable.art_govt, PastelMint, g.title, "Last date " + (runCatching { java.time.LocalDate.parse(g.lastDate.take(10)).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)) }.getOrNull() ?: g.lastDate),
                    g.department, "Government" to Tone.Success, actions.openGovtJobs)
            }
        }
    }
}

@Composable
private fun JobRow(art: Int, bg: Color, title: String, pay: String, meta: String, tag: Pair<String, Tone>, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(MkShape.Md).background(bg), contentAlignment = Alignment.Center) { Art(art, 28.dp) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MkType.Label, color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row {
                Text(pay, style = MkType.Caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Mk.Success, maxLines = 1)
                if (meta.isNotBlank()) Text(" · $meta", style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(6.dp))
        MkTag(tag.first, tag.second)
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
                    MkCard(Modifier.width(if (kind == "property") 190.dp else 150.dp), padding = 0.dp, onClick = { actions.openListing(l.id) }) {
                        Box(Modifier.fillMaxWidth().height(96.dp)) {
                            ListingImage(l.coverUrl, l.title, categoryIcon(l.categoryName), Modifier.matchParentSize())
                            if (l.sellerVerified) MkTag("Verified", Tone.Brand, Modifier.align(Alignment.TopStart).padding(6.dp))
                        }
                        Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                            Text(rupees(l.price, l.period), style = MkType.Label.copy(fontSize = 15.sp), color = Mk.Ink, maxLines = 1)
                            Text(l.title, style = MkType.Caption, color = Mk.Ink2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val where = listOfNotNull(l.locality, l.distanceKm?.let { distanceText(it) }).joinToString(" · ")
                            if (where.isNotBlank()) Text(where, style = MkType.Micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
