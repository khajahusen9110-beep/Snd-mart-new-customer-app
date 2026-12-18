package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StoreCardInfo
import com.example.data.model.StoreListItem
import com.example.data.repository.SndmartRepository

// The redesigned Stores home: greeting card with live numbers, recent searches, favourite shops, "Shop again",
// and sticky filter + sort chips over the shop list. StoresScreens.kt puts these together.

/** Filters, favourites and past orders for the shop list. */
class StoreKit(
    val filters: StoreFilters,
    val setFilters: (StoreFilters) -> Unit,
    val favs: Set<String>,
    val ordered: Map<String, Int>
)

@Composable
fun rememberStoreKit(repository: SndmartRepository): StoreKit {
    var filters by remember { mutableStateOf(StoreFilters()) }
    val favs by rememberShopPrefs().favShops.collectAsState()
    val ordered = rememberOrderedVendors(repository)
    return StoreKit(filters, { filters = it }, favs, ordered)
}

/** Purple greeting card of the Stores home. [shops] is the full list within the radius (the server sends all of them). */
@Composable
fun StoresHero(part: DayPart, cityName: String?, shops: List<StoreListItem>?, radiusKm: Double, onQuotes: () -> Unit, favCount: Int, favOn: Boolean, onFavs: () -> Unit) {
    val list = shops.orEmpty()
    val open = list.count { it.isOpen }
    val nearest = list.filter { it.isOpen }.mapNotNull { it.distanceKm }.minOrNull()
    SkHero(
        eyebrow = part.greeting,
        title = "Local shops" + (cityName?.let { " of $it" } ?: "") + ", delivered",
        sub = part.shopLine + " · within ${radiusKm.toInt()} km",
        emoji = "🛍️",
        stats = if (shops == null) emptyList() else buildList {
            add("$open" to "open now")
            add("${list.size}" to "shops near you")
            if (nearest != null) add(kmLabel(nearest) to "nearest")
        },
        tag = "stores_hero"
    ) {
        SkHeroButton("My price quotes", Icons.Filled.RequestQuote, onClick = onQuotes, tag = "my_quotes_entry")
        if (favCount > 0) SkHeroButton(if (favOn) "All shops" else "Favourites", Icons.Filled.Favorite, onClick = onFavs, main = false, tag = "stores_hero_favs")
    }
}

/** Recent searches under the search box (kept on this phone), with "Clear". */
@Composable
fun RecentSearchesRow(list: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    if (list.isEmpty()) return
    Column(Modifier.fillMaxWidth().testTag("recent_searches")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.History, null, tint = Sk.Muted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Recent searches", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Sk.Sub, modifier = Modifier.weight(1f))
            Text("Clear", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Sk.Brand, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClear).padding(6.dp).testTag("recent_searches_clear"))
        }
        SkChipRow {
            items(list) { q -> SkChip(q, false, { onPick(q) }, icon = Icons.Filled.History) }
        }
    }
}

/** "Your favourite shops" / "Shop again" row. */
@Composable
fun ShopRail(title: String, sub: String, shops: List<StoreListItem>, badge: (StoreListItem) -> String?, onOpen: (String) -> Unit, tag: String) {
    Column(Modifier.fillMaxWidth().testTag(tag), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SkSectionTitle(title, sub = sub)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp)) {
            items(shops, key = { it.storeId }) { s ->
                SkMiniCard(
                    s.name, listOfNotNull(s.categoryName.takeIf { it.isNotBlank() }, s.distanceKm?.let { kmLabel(it) }).joinToString(" · "),
                    s.bannerUrl, s.isOpen, Icons.Filled.Storefront, onClick = { onOpen(s.storeId) }, badge = badge(s), tag = "shop_rail_${s.storeId}"
                )
            }
        }
    }
}

/** Sticky filter + sort chips over the shop list, with the count and "Clear all" while any is on. */
@Composable
fun StoreFilterBar(kit: StoreKit, hasLocation: Boolean, resultCount: Int, modifier: Modifier = Modifier) {
    val f = kit.filters
    Column(modifier.fillMaxWidth().background(Sk.Page).testTag("store_filter_bar")) {
        SkChipRow(Modifier.testTag("store_filter_chips")) {
            item { SkSortChip(f.sort, if (hasLocation) StoreSort.entries else StoreSort.entries - StoreSort.NEAREST, { it.label }, { kit.setFilters(f.copy(sort = it)) }, tag = "store_sort") }
            item { SkChip("Open now", f.openNow, { kit.setFilters(f.copy(openNow = !f.openNow)) }, icon = Icons.Filled.AccessTime, tag = "store_filter_open") }
            if (hasLocation) item { SkChip("Within ${NEARBY_KM.toInt()} km", f.nearby, { kit.setFilters(f.copy(nearby = !f.nearby)) }, icon = Icons.Filled.NearMe, tag = "store_filter_near") }
            item { SkChip("Rating 4.0+", f.topRated, { kit.setFilters(f.copy(topRated = !f.topRated)) }, icon = Icons.Filled.Star, tag = "store_filter_rating") }
            item { SkChip("Free delivery", f.freeDelivery, { kit.setFilters(f.copy(freeDelivery = !f.freeDelivery)) }, icon = Icons.Filled.TwoWheeler, tag = "store_filter_free") }
            if (kit.favs.isNotEmpty() || f.favourites) item { SkChip("Favourites", f.favourites, { kit.setFilters(f.copy(favourites = !f.favourites)) }, icon = Icons.Filled.Favorite, tag = "store_filter_favs") }
        }
        if (f.active) Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("$resultCount shop${if (resultCount == 1) "" else "s"}", fontSize = 12.5.sp, color = Sk.Sub, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Clear all", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Sk.Brand,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { kit.setFilters(StoreFilters()) }.padding(6.dp).testTag("store_filters_clear")
            )
        }
    }
}

/** Sort + "On offer" chips over a shop's products. */
@Composable
fun ProductControlsRow(sort: ProductSort, onSort: (ProductSort) -> Unit, offersOnly: Boolean, onOffers: (Boolean) -> Unit, hasOffers: Boolean) {
    SkChipRow(Modifier.testTag("store_product_controls")) {
        item { SkSortChip(sort, ProductSort.entries, { it.label }, onSort, tag = "store_product_sort") }
        if (hasOffers || offersOnly) item { SkChip("On offer", offersOnly, { onOffers(!offersOnly) }, icon = Icons.Filled.LocalOffer, tag = "store_offers_only") }
    }
}

/** Card info for a shop with the rating rule applied, so the card and the filters agree. */
internal fun StoreCardInfo?.hasStars(): Boolean = shownRating() != null

/** One "Saved" line under the checkout bar: what the customer saves against MRP. */
@Composable
fun SavingsNote(savings: Double, modifier: Modifier = Modifier) {
    if (savings <= 0.0) return
    Surface(shape = RoundedCornerShape(999.dp), color = Color(0xFFFFE9EF), modifier = modifier) {
        Text("🎉 You save ${rupee(savings)} on this order", color = Sk.Rose, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
    }
}
