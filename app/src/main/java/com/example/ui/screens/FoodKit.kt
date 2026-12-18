package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.OperatingSlot
import com.example.data.model.Product
import com.example.data.model.Vendor
import com.example.data.model.sortTier
import com.example.data.repository.SndmartRepository
import com.example.ui.components.ProductImage
import com.example.util.isVendorWithinOperatingHours
import com.example.util.isWithinAnySlot
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.time.LocalTime

// The redesigned Food home: greeting card with live numbers and "Surprise me", favourites and "Order again" rows,
// sticky filter + sort chips, and the new restaurant card. Kept out of HomeScreen (that function is at the
// compiler's size limit); HomeScreen only calls these.

/** Filters, ratings, favourites and past orders for the Food list. */
class FoodKit(
    val filters: FoodFilters,
    val setFilters: (FoodFilters) -> Unit,
    val ratings: Map<String, Double>,
    val favs: Set<String>,
    val ordered: Map<String, Int>
)

@Composable
fun rememberFoodKit(hotels: List<Vendor>, repository: SndmartRepository): FoodKit {
    var filters by remember { mutableStateOf(FoodFilters()) }
    val favs by rememberShopPrefs().favHotels.collectAsState()
    val ordered = rememberOrderedVendors(repository)
    val ids = remember(hotels) { hotels.map { it.id } }
    // Ratings are already fetched in batches for the cards, so this reads the cache.
    val ratings by produceState(emptyMap<String, Double>(), ids) {
        value = coroutineScope { ids.map { id -> async { id to (repository.getVendorAverageRating(id).getOrNull() ?: 0.0) } }.awaitAll().toMap() }
    }
    return FoodKit(filters, { filters = it }, ratings, favs, ordered)
}

private fun Vendor.openNow() = sortTier <= 1

/** Greeting card at the top of the food home, with live numbers and "Surprise me". */
internal fun LazyListScope.foodHomeHero(cityName: String?, hotels: List<Vendor>, hasMore: Boolean, kit: FoodKit, onOpen: (Vendor) -> Unit) {
    item(key = "food_hero") {
        val part = DayPart.at(LocalTime.now().hour)
        FoodHero(part, cityName, hotels, hasMore, kit, onOpen)
    }
}

@Composable
fun FoodHero(part: DayPart, cityName: String?, hotels: List<Vendor>, hasMore: Boolean, kit: FoodKit, onOpen: (Vendor) -> Unit) {
    val open = hotels.filter { it.openNow() }
    val more = if (hasMore) "+" else ""
    SkHero(
        eyebrow = part.greeting,
        title = part.foodLine + (cityName?.let { " in $it" } ?: ""),
        sub = "Hot food from local hotels, delivered by SND Mart riders",
        emoji = part.emoji,
        stats = buildList {
            add("${open.size}$more" to "open now")
            add("${hotels.size}$more" to "restaurants")
            if (kit.favs.isNotEmpty()) add("${kit.favs.size}" to "favourites")
        },
        tag = "food_hero"
    ) {
        if (open.isNotEmpty()) SkHeroButton("Surprise me", Icons.Filled.Casino, onClick = { onOpen(open.random()) }, tag = "food_surprise")
        if (kit.favs.isNotEmpty()) SkHeroButton(
            if (kit.filters.favourites) "All restaurants" else "My favourites", Icons.Filled.Favorite,
            onClick = { kit.setFilters(kit.filters.copy(favourites = !kit.filters.favourites)) }, main = false, tag = "food_hero_favs"
        )
    }
}

/** "Your favourites" and "Order again" rows (only when there is something to show). */
internal fun LazyListScope.foodQuickRails(hotels: List<Vendor>, kit: FoodKit, onOpen: (Vendor) -> Unit) {
    val favHotels = hotels.filter { it.id in kit.favs }
    if (favHotels.isNotEmpty()) item(key = "food_favourites_rail") {
        HotelRail("Your favourites", "Saved on this phone", favHotels, { v -> if (v.openNow()) "Open now" else "Closed now" }, null, onOpen, "food_favourites_rail")
    }
    val again = hotels.filter { (kit.ordered[it.id] ?: 0) > 0 }.sortedByDescending { kit.ordered[it.id] ?: 0 }
    if (again.isNotEmpty()) item(key = "food_order_again_rail") {
        HotelRail("Order again", "From your delivered orders", again, { v -> priceTierLabel(v.effectivePriceTier) ?: if (v.openNow()) "Open now" else "Closed now" }, { v -> "${kit.ordered[v.id]}× ordered" }, onOpen, "food_order_again_rail")
    }
}

@Composable
private fun HotelRail(title: String, sub: String, list: List<Vendor>, line: (Vendor) -> String, badge: ((Vendor) -> String)?, onOpen: (Vendor) -> Unit, tag: String) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SkSectionTitle(title, sub = sub)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)) {
            items(list, key = { it.id }) { v ->
                SkMiniCard(v.name, line(v), v.bannerUrl, v.openNow(), Icons.Filled.Restaurant, onClick = { onOpen(v) }, badge = badge?.invoke(v), tag = "food_rail_${v.id}")
            }
        }
    }
}

/** Sticky filter + sort chips over the restaurant list. */
@Composable
fun FoodFilterBar(kit: FoodKit, resultCount: Int, modifier: Modifier = Modifier) {
    val f = kit.filters
    Column(modifier.fillMaxWidth().background(Sk.Page).testTag("food_filter_bar")) {
        SkChipRow(Modifier.testTag("food_filter_chips")) {
            item { SkSortChip(f.sort, FoodSort.entries, { it.label }, { kit.setFilters(f.copy(sort = it)) }, tag = "food_sort") }
            item { SkChip("Open now", f.openNow, { kit.setFilters(f.copy(openNow = !f.openNow)) }, icon = Icons.Filled.AccessTime, tag = "food_filter_open") }
            item { SkChip("Rating 4.0+", f.topRated, { kit.setFilters(f.copy(topRated = !f.topRated)) }, icon = Icons.Filled.Star, tag = "food_filter_rating") }
            item { SkChip("Featured", f.featured, { kit.setFilters(f.copy(featured = !f.featured)) }, icon = Icons.Filled.WorkspacePremium, tag = "food_filter_featured") }
            item { SkChip("Budget", f.budget, { kit.setFilters(f.copy(budget = !f.budget)) }, icon = Icons.Filled.CurrencyRupee, tag = "food_filter_budget") }
            if (kit.favs.isNotEmpty() || f.favourites) item {
                SkChip("Favourites", f.favourites, { kit.setFilters(f.copy(favourites = !f.favourites)) }, icon = Icons.Filled.Favorite, tag = "food_filter_favs")
            }
        }
        if (f.active) Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$resultCount restaurant${if (resultCount == 1) "" else "s"}", fontSize = 12.5.sp, color = Sk.Sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Clear all", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Sk.Brand,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { kit.setFilters(FoodFilters()) }.padding(horizontal = 6.dp, vertical = 6.dp).testTag("food_filters_clear")
            )
        }
    }
}

private val SectionTitles = listOf(
    0 to "Featured Hotels – Open Now",
    1 to "Open Hotels",
    2 to "Featured Hotels – Closed",
    3 to "Closed Hotels"
)

/**
 * The restaurant list: sticky filters, then the 4 sections (featured + open, open, featured + closed, closed) in the
 * usual order, or one list when sorted by rating / name.
 */
@OptIn(ExperimentalFoundationApi::class)
internal fun LazyListScope.foodRestaurantsSection(
    hotels: List<Vendor>,
    kit: FoodKit,
    repository: SndmartRepository,
    showFilters: Boolean,
    tierHeading: String?,
    onOpen: (Vendor) -> Unit
) {
    val shown = applyFoodFilters(hotels, kit.filters, kit.ratings, kit.favs)
    if (showFilters && hotels.isNotEmpty()) stickyHeader(key = "food_filters") { FoodFilterBar(kit, shown.size) }
    if (tierHeading != null) item(key = "tier_heading") { SkSectionTitle(tierHeading, sub = "${shown.size} place${if (shown.size == 1) "" else "s"}") }
    if (shown.isEmpty() && hotels.isNotEmpty()) {
        item(key = "food_filters_empty") {
            SkEmpty("🍽️", "No restaurants match", "Try removing a filter to see more places.", action = "Clear filters", onAction = { kit.setFilters(FoodFilters()) }, tag = "food_filters_empty")
        }
        return
    }
    val card: @Composable (Vendor) -> Unit = { h ->
        FoodHotelCard(h, repository, isFav = h.id in kit.favs, onToggleFav = { ShopPrefs.toggleHotel(h.id) }, orderedCount = kit.ordered[h.id] ?: 0, onClick = { onOpen(h) })
    }
    if (kit.filters.sort == FoodSort.RECOMMENDED) {
        SectionTitles.forEach { (tier, title) ->
            val list = shown.filter { it.sortTier == tier }
            if (list.isNotEmpty()) {
                item(key = "hotel_section_$tier") { SkSectionTitle(title, sub = "${list.size} place${if (list.size == 1) "" else "s"}") }
                items(list, key = { it.id }) { h -> card(h) }
            }
        }
    } else {
        item(key = "hotel_sorted_header") { SkSectionTitle("Restaurants", sub = "Sorted by ${kit.filters.sort.label.lowercase()} · open first") }
        items(shown, key = { it.id }) { h -> card(h) }
    }
}

/** The restaurant card; loads its hours, rating and top dishes (cached, fetched in batches for the list). */
@Composable
fun FoodHotelCard(vendor: Vendor, repository: SndmartRepository, isFav: Boolean, onToggleFav: () -> Unit, orderedCount: Int, onClick: () -> Unit) {
    var slots by remember(vendor.id) { mutableStateOf<List<OperatingSlot>>(emptyList()) }
    var rating by remember(vendor.id) { mutableStateOf(0.0) }
    var top by remember(vendor.id) { mutableStateOf<List<Product>>(emptyList()) }
    LaunchedEffect(vendor.id) {
        launch { slots = repository.getVendorOperatingSlots(vendor.id).getOrNull().orEmpty() }
        launch { rating = repository.getVendorAverageRating(vendor.id).getOrNull() ?: 0.0 }
        launch { top = repository.getHotelTopItems(vendor.id).getOrNull().orEmpty() }
    }
    val withinHours = if (slots.isNotEmpty()) isWithinAnySlot(slots) else isVendorWithinOperatingHours(vendor.openingTime, vendor.closingTime)
    FoodHotelCardContent(vendor, effectiveSlots(vendor, slots), rating, top, vendor.isOpen && vendor.isActive && withinHours, isFav, onToggleFav, orderedCount, onClick)
}

/** What the card looks like, from plain data (also used by the screenshot tests). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FoodHotelCardContent(
    vendor: Vendor,
    slots: List<OperatingSlot>,
    rating: Double,
    topItems: List<Product>,
    isOpen: Boolean,
    isFav: Boolean,
    onToggleFav: () -> Unit,
    orderedCount: Int,
    onClick: () -> Unit,
    now: LocalTime = LocalTime.now()
) {
    val shape = RoundedCornerShape(24.dp)
    val closeIn = if (isOpen) minutesUntilClose(slots, now) else null
    Surface(
        shape = shape, color = Color.White, border = BorderStroke(1.dp, if (isOpen) Sk.BrandLine else Sk.Line),
        modifier = Modifier.fillMaxWidth()
            .shadow(if (isOpen) 10.dp else 2.dp, shape, ambientColor = Sk.Brand, spotColor = Sk.Brand)
            .clip(shape).clickable(onClick = onClick).testTag("hotel_card_${vendor.id}")
    ) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1.95f)) {
                if (topItems.isNotEmpty()) HotelItemsCarousel(topItems = topItems, vendorName = vendor.name, isOpen = isOpen, modifier = Modifier.fillMaxSize())
                else ProductImage(url = vendor.bannerUrl, contentDescription = vendor.name, modifier = Modifier.fillMaxSize(), colorFilter = if (isOpen) null else Sk.greyscale)
                // dark shade only helps over real photos; on the plain placeholder it just looks dirty
                if (vendor.bannerUrl != null || topItems.any { it.imageUrl != null })
                    Box(Modifier.fillMaxWidth().height(70.dp).background(Brush.verticalGradient(listOf(Color(0x73000000), Color.Transparent))))
                Row(Modifier.align(Alignment.TopStart).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    when {
                        !vendor.isActive -> SkStatusPill("Currently closed", open = false)
                        isOpen && closeIn != null && closeIn <= 45 -> SkStatusPill("Closes in $closeIn min", open = true, warn = true)
                        isOpen -> SkStatusPill("Open now", open = true)
                        else -> SkStatusPill(nextOpenLabel(slots, now)?.let { "Closed · $it" } ?: "Closed", open = false)
                    }
                    if (vendor.isFeatured == true) SkGoldTag("★ FEATURED")
                }
                SkHeart(isFav, onToggleFav, Modifier.align(Alignment.TopEnd).padding(2.dp), tag = "hotel_fav_${vendor.id}")
            }
            Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            vendor.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = if (vendor.isActive) Sk.Ink else Sk.Muted,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(5.dp))
                        Icon(Icons.Filled.Verified, "Verified", tint = Sk.Brand, modifier = Modifier.size(18.dp))
                    }
                    if (rating > 0) { Spacer(Modifier.width(8.dp)); SkRating(rating) }
                }
                if (topItems.isNotEmpty()) Text(
                    "Popular: " + topItems.take(3).joinToString(" · ") { it.name }, fontSize = 12.5.sp, color = Sk.Sub, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    priceTierLabel(vendor.effectivePriceTier)?.let { SkMeta(it) }
                    hoursLine(slots)?.let { SkMeta(it, Icons.Filled.Schedule, bg = Color(0xFFF4F3F8), fg = Sk.Sub) }
                    if (orderedCount > 0) SkMeta("You ordered here $orderedCount×", Icons.Filled.Replay, bg = Sk.AmberSoft, fg = Sk.AmberInk)
                }
                if (!vendor.address.isNullOrBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocationOn, null, tint = Sk.Muted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text(vendor.address, fontSize = 12.sp, color = Sk.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
