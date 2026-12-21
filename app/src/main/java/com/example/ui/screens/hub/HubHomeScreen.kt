package com.example.ui.screens.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.example.ui.screens.market.*
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

// =====================================================================================================================
// The app home: one place for every Sndmart section. It shows only an overview (a search over everything, the section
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
            item("header") { HubHeader(addressLabel ?: "Choose your address", city?.name, unread > 0, actions) }
            item("search") { HubSearchBar(actions.openSearch, Modifier.padding(horizontal = MkGutter).padding(top = 4.dp)) }
            item("grid") { SectionGrid(tiles, tileImages, actions.openSection, Modifier.padding(top = 18.dp)) }
            item("soon") { ComingSoonStrip(Modifier.padding(horizontal = MkGutter).padding(top = 14.dp)) }
            item("offers") { OffersRow(repository, cityId, preview?.banners, actions, Modifier.padding(top = 20.dp)) }
            if (userId != null || preview != null) item("forYou") { ForYou(repository, userId, preview, actions) }
            if (tiles.food) item("food") { FoodPreview(repository, cityId, preview?.hotels, actions) }
            if (tiles.stores && tiles.storesAreShops) item("stores") { StoresPreview(repository, cityId, preview?.stores, actions) }
            if (tiles.market) {
                item("jobs") { JobsPreview(cityId, preview, actions) }
                item("property") { MarketPreview("property", cityId, preview?.property, actions) }
                item("second") { MarketPreview("item", cityId, preview?.secondHand, actions) }
            }
            item("foot") {
                Text("Sndmart · made for ${city?.name ?: "your city"}", style = MkType.Caption, color = Mk.Ink3, modifier = Modifier.fillMaxWidth().padding(top = 28.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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

@Composable
private fun HubHeader(address: String, cityName: String?, unread: Boolean, actions: HubActions) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).clip(MkShape.Md).clickable(onClick = actions.openAddress).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Place, null, tint = Mk.Brand, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(address, style = MkType.Title.copy(fontSize = 17.sp), color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = Mk.Ink)
                }
                if (cityName != null) Text(cityName, style = MkType.Caption, color = Mk.Ink3, maxLines = 1)
            }
        }
        IconButton(onClick = actions.openNotifications, modifier = Modifier.testTag("hub_bell")) {
            BadgedBox(badge = { if (unread) Badge(containerColor = Mk.Heart) }) { Icon(Icons.Outlined.Notifications, "Notifications", tint = Mk.Ink2) }
        }
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(Mk.Brand).clickable(onClick = actions.openProfile).testTag("hub_profile"),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Person, "Account", tint = Color.White, modifier = Modifier.size(22.dp)) }
    }
}

@Composable
private fun HubSearchBar(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = MkShape.Pill, color = Mk.Surface, border = androidx.compose.foundation.BorderStroke(1.dp, Mk.LineStrong), modifier = modifier.fillMaxWidth().height(52.dp).testTag("hub_search")) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = Mk.Ink)
            Spacer(Modifier.width(12.dp))
            Text("Search food, shops, jobs, homes", style = MkType.Body, color = Mk.Ink3, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Icon(Icons.Rounded.Mic, null, tint = Mk.Brand)
        }
    }
}

// ------------------------------------------------------------------------------------------------ section tiles

private data class Tile(val section: HubSection, val emoji: String, val title: String, val sub: String, val bg: Color, val tag: String? = null)

@Composable
private fun SectionGrid(t: HubTiles, images: Map<String, String>, onOpen: (HubSection) -> Unit, modifier: Modifier = Modifier) {
    val list = buildList {
        if (t.food) add(Tile(HubSection.Food, "🍛", "Food", "Hotels near you", Color(0xFFFFE6DC)))
        if (t.stores) add(Tile(HubSection.Stores, "🛒", if (t.storesAreShops) "Stores" else "Grocery", "Kirana, sabzi", Color(0xFFE3F5E8)))
        if (t.deals) add(Tile(HubSection.Deals, "🏷️", "Deals", "Online offers", Color(0xFFFDE7EC), "NEW"))
        if (t.market) {
            add(Tile(HubSection.Jobs, "💼", "Jobs", "Work near you", Color(0xFFDDEFFC), "NEW"))
            add(Tile(HubSection.Property, "🏠", "Property", "Rent, PG, plots", Color(0xFFFFF2D6)))
            add(Tile(HubSection.SecondHand, "♻️", "Second-hand", "Buy & sell", Color(0xFFE9E3FF)))
        }
        if (t.helper) add(Tile(HubSection.Helper, "🧰", "Helper", "Quick help", Color(0xFFE0E2EC)))
    }
    Column(modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        list.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { tile -> SectionTile(tile, images[tile.section.photoKey], Modifier.weight(1f)) { onOpen(tile.section) } }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SectionTile(t: Tile, photo: String?, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(MkShape.Md).clickable(onClick = onClick).padding(vertical = 2.dp).testTag("hub_tile_${t.section.name.lowercase()}"), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(t.bg), contentAlignment = Alignment.Center) {
                // the icon stays underneath, so it shows while the photo loads and if it cannot be loaded
                Text(t.emoji, fontSize = 30.sp)
                if (photo != null) AsyncImage(photo, t.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            }
            if (t.tag != null) Text(
                t.tag, color = Color.White, fontSize = 9.sp, style = MkType.Micro,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp).clip(RoundedCornerShape(6.dp)).background(Mk.Heart).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(t.title, style = MkType.Label.copy(fontSize = 13.sp), color = Mk.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(t.sub, style = MkType.Micro.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ComingSoonStrip(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(MkShape.Md).background(Mk.Surface).border(1.dp, Mk.LineStrong, MkShape.Md).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Coming soon", style = MkType.Caption.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Mk.Ink)
        Spacer(Modifier.width(8.dp))
        Text("💊 Medicine · 🛺 Pickup & Drop · 🌾 Kisan", style = MkType.Caption, color = Mk.Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    if (banners.isEmpty()) {
        WelcomeBanner(modifier.padding(horizontal = MkGutter)) { actions.openSection(HubSection.Food) }
        return
    }
    LazyRow(modifier, contentPadding = PaddingValues(horizontal = MkGutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(banners, key = { it.id }) { b ->
            Box(
                Modifier.width(320.dp).height(140.dp).clip(RoundedCornerShape(22.dp)).background(Mk.BrandSoft).clickable {
                    when (b.linkType) {
                        "hotel" -> b.linkValue?.let { actions.openHotel(it, b.title ?: "Hotel") } ?: actions.openSection(HubSection.Food)
                        "category" -> actions.openSection(HubSection.Stores)
                        else -> actions.openSection(if (b.placement == "food") HubSection.Food else HubSection.Stores)
                    }
                },
            ) {
                AsyncImage(b.imageUrl, b.title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
                if (b.showText && !b.title.isNullOrBlank()) Column(
                    Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(Color(0xCC1B0F45), Color.Transparent))).padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(b.title!!, style = MkType.H2.copy(fontSize = 19.sp), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.7f))
                    b.subtitle?.let { Text(it, style = MkType.Caption, color = Color.White.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(0.7f)) }
                }
            }
        }
    }
}

@Composable
private fun WelcomeBanner(modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Mk.Brand, Color(0xFF3B1FA6)))).clickable(onClick = onClick).padding(18.dp),
    ) {
        Text("One app for Sindhanur", style = MkType.Micro, color = Color.White.copy(alpha = 0.85f))
        Text("Food, shops, jobs and homes near you", style = MkType.H2.copy(fontSize = 20.sp), color = Color.White, modifier = Modifier.padding(top = 4.dp))
        Text("Order now →", style = MkType.Label, color = Mk.Brand, modifier = Modifier.padding(top = 12.dp).clip(MkShape.Pill).background(Color.White).padding(horizontal = 14.dp, vertical = 6.dp))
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
                        Box(Modifier.size(48.dp).clip(MkShape.Md).background(if (r.isStore) Color(0xFFE3F5E8) else Color(0xFFFFE6DC)), contentAlignment = Alignment.Center) {
                            Text(if (r.isStore) "🛒" else "🍛", fontSize = 26.sp)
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
                    Box(Modifier.size(40.dp).clip(MkShape.Md).background(Color(0xFFDDEFFC)), contentAlignment = Alignment.Center) { Text("💼", fontSize = 20.sp) }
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
    Row(Modifier.fillMaxWidth().padding(start = MkGutter, end = 6.dp, top = 24.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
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
                    PreviewCard(v.bannerUrl, "🍛", Color(0xFFFFE6DC), v.name, if (v.isOpen) "Open now" else "Closed now", if (v.isOpen) Mk.Success else Mk.Ink3) { actions.openHotel(v.id, v.name) }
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
                    PreviewCard(st.bannerUrl, "🛒", Color(0xFFE3F5E8), st.name, sub.ifBlank { if (st.isOpen) "Open now" else "Closed now" }, Mk.Ink3) { actions.openStore(st.storeId) }
                }
            }
        }
    }
}

@Composable
private fun PreviewCard(image: String?, emoji: String, bg: Color, title: String, sub: String, subColor: Color, onClick: () -> Unit) {
    MkCard(Modifier.width(152.dp), padding = 0.dp, onClick = onClick) {
        Box(Modifier.fillMaxWidth().height(92.dp).background(bg), contentAlignment = Alignment.Center) {
            if (image.isNullOrBlank()) Text(emoji, fontSize = 40.sp)
            else AsyncImage(image, title, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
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
            InviteCard("💼", "Need workers? Post a job free", "Local work, shop jobs and government jobs, all in Jobs.") { actions.openSection(HubSection.Jobs) }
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
                JobRow(if (local) "🧱" else "🧾", if (local) Color(0xFFFFF2D6) else Color(0xFFDDEFFC), l.title, rupees(l.price, l.period),
                    listOfNotNull(l.locality, l.distanceKm?.let { distanceText(it) }).joinToString(" · "), if (local) "Local work" to Tone.Warn else "Private" to Tone.Info) { actions.openListing(l.id) }
            }
            govt.firstOrNull()?.let { g ->
                if (rows.isNotEmpty()) MkDivider()
                JobRow("🏛️", Color(0xFFE3F5E8), g.title, "Last date " + (runCatching { java.time.LocalDate.parse(g.lastDate.take(10)).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)) }.getOrNull() ?: g.lastDate),
                    g.department, "Government" to Tone.Success, actions.openGovtJobs)
            }
        }
    }
}

@Composable
private fun JobRow(emoji: String, bg: Color, title: String, pay: String, meta: String, tag: Pair<String, Tone>, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(MkShape.Md).background(bg), contentAlignment = Alignment.Center) { Text(emoji, fontSize = 22.sp) }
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
        val all = MarketRepository.categories().getOrNull().orEmpty()
        // Property has one main category; Second-hand has several (vehicles, mobiles, furniture...)
        val parent = all.filter { it.parentId == null && it.kind == kind }.singleOrNull()
        val fix = LastFix.value
        val list = MarketRepository.nearby(cityId, fix?.lat, fix?.lng, 30.0, parent?.id, "", if (fix != null) "nearest" else "newest", 0, if (parent == null) 30 else 10)
            .getOrNull()?.first.orEmpty().filter { it.kind == kind }
        state = Preview.Ready(list.take(6), list.size)
    }
    val title = if (kind == "property") "Property" else "Second-hand"
    val section = if (kind == "property") HubSection.Property else HubSection.SecondHand
    val s = state
    Column {
        HubSectionHead(title, if (kind == "property") "Rent, PG, plots and houses" else "Buy and sell in your city", "See all") { actions.openSection(section) }
        when {
            s is Preview.Loading -> PreviewSkeletonRow()
            s is Preview.Ready && s.items.isEmpty() -> InviteCard(
                if (kind == "property") "🏠" else "♻️",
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
                        Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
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
private fun InviteCard(emoji: String, title: String, body: String, onClick: () -> Unit) {
    MkCard(Modifier.padding(horizontal = MkGutter), padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MkType.Label, color = Mk.Ink)
                Text(body, style = MkType.Caption, color = Mk.Ink3)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = Mk.Ink3)
        }
    }
}
