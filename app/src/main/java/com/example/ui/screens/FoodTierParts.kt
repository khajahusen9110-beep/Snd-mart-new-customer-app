package com.example.ui.screens

import com.example.ui.theme.InkGreen
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.RamenDining
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.City
import com.example.data.model.FoodHomeMeta
import com.example.data.model.TodayDiscountRow
import com.example.data.model.Vendor
import com.example.data.model.isEffectivelyOpenNow
import com.example.data.repository.SndmartRepository
import com.example.ui.components.ProductImage
import com.example.ui.theme.OutlineSoft
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Food home "restaurants by budget" pieces. Kept out of HomeScreen.kt on purpose: that file's main
 * function is already so large that the Kotlin compiler runs out of memory when more is added to it.
 */

enum class PriceTier(
    val key: String,
    val label: String,
    val shortLabel: String,
    val heading: String,
    val icon: ImageVector,
    val start: Color,
    val end: Color,
    val accent: Color
) {
    LUXURY("luxury", "Luxury", "Luxury", "Luxury Restaurants", Icons.Outlined.WorkspacePremium, Color(0xFF17241C), Color(0xFF17241C), Color(0xFFFBE9B7)),
    MEDIUM("medium", "Medium-range", "Medium", "Medium-range Restaurants", Icons.Outlined.RamenDining, Color(0xFFC2500F), Color(0xFFC2500F), Color(0xFFFFFFFF)),
    LOW_BUDGET("low_budget", "Low-budget", "Low", "Low-budget Restaurants", Icons.Outlined.Restaurant, Color(0xFF177A48), Color(0xFF177A48), Color(0xFFFFFFFF))
}

internal fun FoodHomeMeta?.countFor(tier: PriceTier): Int? = this?.let {
    when (tier) {
        PriceTier.LUXURY -> it.tierCounts.luxury
        PriceTier.MEDIUM -> it.tierCounts.medium
        PriceTier.LOW_BUDGET -> it.tierCounts.lowBudget
    }
}

/** The tier's real price band, from the city's thresholds. */
internal fun PriceTier.band(meta: FoodHomeMeta?): String {
    val low = (meta?.lowThreshold ?: 100.0).toInt()
    val high = (meta?.highThreshold ?: 200.0).toInt()
    return when (this) {
        PriceTier.LUXURY -> "Dishes mostly above ₹$high"
        PriceTier.MEDIUM -> "Dishes mostly ₹$low–₹$high"
        PriceTier.LOW_BUDGET -> "Dishes mostly up to ₹$low"
    }
}

class FoodHomeExtras(val meta: FoodHomeMeta?, val topHotels: List<Pair<Vendor, Int>>, val discounts: List<TodayDiscountRow> = emptyList(), val tierPhotos: Map<String, String> = emptyMap())

/** Price-tier bands + counts and the Top Hotels row for the food home of this city. */
@Composable
fun rememberFoodHomeExtras(repository: SndmartRepository, cityId: String?): FoodHomeExtras {
    var meta by remember(cityId) { mutableStateOf<FoodHomeMeta?>(null) }
    var top by remember(cityId) { mutableStateOf<List<Pair<Vendor, Int>>>(emptyList()) }
    var discounts by remember(cityId) { mutableStateOf<List<TodayDiscountRow>>(emptyList()) }
    var tierPhotos by remember(cityId) { mutableStateOf<Map<String, String>>(emptyMap()) }
    LaunchedEffect(cityId) {
        if (cityId == null) return@LaunchedEffect
        discounts = repository.getTodaysDiscounts(cityId)
    }
    LaunchedEffect(cityId) {
        if (cityId == null) return@LaunchedEffect
        tierPhotos = repository.getTierPhotos(cityId)
    }
    LaunchedEffect(cityId) {
        if (cityId == null) return@LaunchedEffect
        val m = repository.getFoodHomeMeta(cityId) ?: return@LaunchedEffect
        meta = m
        top = repository.getTopHotels(m)
    }
    return FoodHomeExtras(meta, top, discounts, tierPhotos)
}

/**
 * Everything the food home needs for "restaurants by budget" in one object, so HomeScreen reads plain
 * properties instead of repeating nullable checks (the compiler runs out of memory on that function).
 */
class FoodTierUi(
    val tier: PriceTier?,
    val hotels: List<Vendor>,
    val loading: Boolean,
    val extras: FoodHomeExtras,
    /** Hotels of each tier for the "Hotels for every budget" shelves on the food home. */
    val shelves: Map<PriceTier, List<Vendor>> = emptyMap()
) {
    val open: Boolean get() = tier != null
    val heading: String get() = tier?.heading ?: ""
}

/** A typed search wins over a chosen tier. */
@Composable
fun rememberFoodTierUi(repository: SndmartRepository, cityId: String?, selectedKey: String?, searchBlank: Boolean): FoodTierUi {
    val extras = rememberFoodHomeExtras(repository, cityId)
    val tier = if (searchBlank) PriceTier.values().firstOrNull { it.key == selectedKey } else null
    val loaded = rememberTierHotels(repository, cityId, tier)
    val shelves = rememberBudgetShelves(repository, cityId, active = searchBlank)
    return FoodTierUi(tier, loaded.hotels, loaded.loading, extras, shelves)
}

/** Switcher while a tier is open; otherwise the budget cards and the Top Hotels row. */
fun LazyListScope.foodTierSection(
    ui: FoodTierUi,
    searchBlank: Boolean,
    city: City?,
    repository: SndmartRepository,
    onSelect: (PriceTier?) -> Unit,
    onOpenHotel: (Vendor) -> Unit,
    listing: FoodListingState? = null
) {
    val active = ui.tier
    if (active != null) {
        item(key = "food_tier_tabs") { TierTabs(active = active, meta = ui.extras.meta, onSelect = onSelect) }
    } else if (searchBlank) {
        if (ui.extras.discounts.isNotEmpty()) {
            item(key = "food_todays_discounts") {
                val scope = androidx.compose.runtime.rememberCoroutineScope()
                var showAll by remember { mutableStateOf(false) }
                val openDiscount: (TodayDiscountRow) -> Unit = { d -> scope.launch { repository.getHotelForMenu(d.vendorId)?.let { showAll = false; onOpenHotel(it) } } }
                TodaysDiscountsRow(items = ui.extras.discounts, onOpen = openDiscount, onViewAll = { showAll = true })
                if (showAll) AllDiscountsScreen(repository = repository, cityId = city?.id, onBack = { showAll = false }, onOpen = openDiscount)
            }
        }
        if (ui.shelves.values.any { it.isNotEmpty() }) {
            // Luxury, Medium and Low budget shelves with their own look; "See all" opens the tier.
            item(key = "food_budget_shelves") {
                BudgetShelves(
                    shelves = ui.shelves,
                    meta = ui.extras.meta,
                    city = city,
                    repository = repository,
                    listing = listing,
                    onSeeAll = { t -> onSelect(t) },
                    onOpen = onOpenHotel
                )
            }
        } else {
            item(key = "food_tier_cards") { PriceTierCards(meta = ui.extras.meta, photos = ui.extras.tierPhotos, onSelect = { t -> onSelect(t) }) }
        }
        // Sponsored card between the budget section and Top Hotels (City Admin: placement "Food home, middle")
        item(key = "food_middle_ad") { com.example.ui.components.SponsoredSlot(repository, city?.id, "food_middle", Modifier.padding(bottom = 10.dp)) }
        if (ui.extras.topHotels.size >= 3) {
            item(key = "food_top_hotels") {
                TopHotelsRow(hotels = ui.extras.topHotels, city = city, repository = repository, onOpen = onOpenHotel)
            }
        }
    }
}

class TierHotels(val hotels: List<Vendor>, val loading: Boolean)

/** Every hotel of the chosen tier (null tier = nothing to load). */
@Composable
fun rememberTierHotels(repository: SndmartRepository, cityId: String?, tier: PriceTier?): TierHotels {
    var loaded by remember(cityId, tier) { mutableStateOf<List<Vendor>?>(null) }
    LaunchedEffect(cityId, tier) {
        if (cityId == null || tier == null) return@LaunchedEffect
        loaded = repository.getHotelsByTier(cityId, tier.key).getOrNull() ?: emptyList()
    }
    return TierHotels(loaded.orEmpty(), tier != null && loaded == null)
}

@Composable
fun PriceTierCards(meta: FoodHomeMeta?, photos: Map<String, String> = emptyMap(), onSelect: (PriceTier) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
        Text(
            text = "Hotels for every budget",
            fontSize = 18.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
            PriceTier.values().forEach { tier ->
                val count = meta.countFor(tier)
                val empty = count == 0
                val shape = RoundedCornerShape(24.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(136.dp)
                        .alpha(if (empty) 0.5f else 1f)
                        .clip(shape)
                        .background(Brush.linearGradient(listOf(tier.start, tier.end)))
                        .clickable(enabled = !empty) { onSelect(tier) }
                ) {
                    // a real dish photo of this budget, under a tier-coloured shade so the text stays easy to read
                    val photo = photos[tier.key]
                    if (photo != null) {
                        ProductImage(url = photo, contentDescription = tier.label, modifier = Modifier.fillMaxSize())
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(tier.start.copy(alpha = 0.6f), tier.end.copy(alpha = 0.93f)))
                            )
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxSize().padding(start = 11.dp, end = 8.dp, top = 10.dp, bottom = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tier.icon, contentDescription = null, tint = tier.accent, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            tier.label,
                            color = tier.accent,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            tier.band(meta),
                            color = Color.White.copy(alpha = 0.9f),
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.weight(1f))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (tier == PriceTier.LUXURY) Color(0xFFFBE9B7) else Color.White.copy(alpha = 0.92f))
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    count == null -> "Explore"
                                    empty -> "None yet"
                                    else -> "$count ${if (count == 1) "place" else "places"}"
                                },
                                color = if (tier == PriceTier.LUXURY) Color(0xFF17241C) else Color(0xFF17241C),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                            if (!empty) {
                                Icon(
                                    Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = if (tier == PriceTier.LUXURY) Color(0xFF17241C) else Color(0xFF17241C),
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** While one tier is showing: a compact switcher between the three (tap the active one to clear). */
@Composable
fun TierTabs(active: PriceTier, meta: FoodHomeMeta?, onSelect: (PriceTier?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PriceTier.values().forEach { tier ->
            val on = tier == active
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .then(
                        if (on) Modifier.background(Brush.linearGradient(listOf(tier.start, tier.end))) else Modifier
                    )
                    .clickable { onSelect(if (on) null else tier) }
                    .padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    tier.icon,
                    contentDescription = null,
                    tint = if (on) tier.accent else TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    tier.shortLabel,
                    color = if (on) tier.accent else TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                meta.countFor(tier)?.let { c ->
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "$c",
                        color = if (on) Color.White else TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.07f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

/** "Top hotels": the hotels this city orders from most (real order counts), best first. */
@Composable
fun TopHotelsRow(
    hotels: List<Pair<Vendor, Int>>,
    city: City?,
    repository: SndmartRepository,
    onOpen: (Vendor) -> Unit
) {
    if (hotels.size < 3) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Top hotels", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
            Text(
                "Most ordered" + (city?.name?.let { " in $it" } ?: ""),
                fontSize = 12.sp,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
        ) {
            items(hotels.size, key = { hotels[it].first.id }) { index ->
                val (vendor, orders) = hotels[index]
                val open = vendor.isEffectivelyOpenNow(city)
                var rating by remember(vendor.id) { mutableStateOf(0.0) }
                LaunchedEffect(vendor.id) {
                    rating = repository.getVendorAverageRating(vendor.id).getOrNull() ?: 0.0
                }
                com.example.ui.components.PhotoDealCard(
                    vendor.name, "$orders orders", vendor.bannerUrl, { onOpen(vendor) }, Modifier.width(166.dp),
                    tag = if (open) "#${index + 1}" else "Closed", tagColor = InkGreen, tagText = Color.White,
                    rating = if (rating > 0) "%.1f".format(rating) else null, dimmed = !open
                )
            }
        }
    }
}

/**
 * "Today's Discounts": dishes with a big discount, the biggest discount first. The server sends at most 3 dishes per hotel.
 * A tap opens that hotel's menu.
 */
@Composable
fun TodaysDiscountsRow(items: List<TodayDiscountRow>, onOpen: (TodayDiscountRow) -> Unit, onViewAll: () -> Unit = {}) {
    if (items.isEmpty()) return
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Today's discounts", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
            Row(
                modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onViewAll).padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("View all", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = com.example.ui.theme.NaturalPrimary)
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = com.example.ui.theme.NaturalPrimary, modifier = Modifier.size(16.dp))
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp)
        ) {
            items(items.size, key = { items[it].productId }) { i -> DiscountCard(items[i], Modifier.width(158.dp), onOpen) }
        }
    }
}

/** "View all": every discounted dish of every open hotel in a full-screen grid, the biggest discount first. */
@Composable
fun AllDiscountsScreen(repository: SndmartRepository, cityId: String?, onBack: () -> Unit, onOpen: (TodayDiscountRow) -> Unit) {
    var items by remember(cityId) { mutableStateOf<List<TodayDiscountRow>?>(null) }
    LaunchedEffect(cityId) {
        items = if (cityId == null) emptyList() else repository.getAllTodaysDiscounts(cityId)
    }
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onBack,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        androidx.compose.material3.Surface(modifier = Modifier.fillMaxSize(), color = com.example.ui.theme.BackgroundLight) {
            Column(Modifier.fillMaxSize()) {
                com.example.ui.components.SheetTopBar("Today's discounts", onBack, items?.let { "${it.size} dishes on offer" } ?: "Loading...")
                val list = items
                when {
                    list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator(color = com.example.ui.theme.NaturalPrimary)
                    }
                    list.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No discounts right now. Please check again later.", color = TextSecondary)
                    }
                    else -> androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                        columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(2),
                        contentPadding = PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(list.size, key = { list[it].productId }) { i -> DiscountCard(list[i], Modifier.fillMaxWidth(), onOpen) }
                    }
                }
            }
        }
    }
}

/** One discounted dish: photo with a % OFF badge, name, hotel, price and the cut old price. */
@Composable
fun DiscountCard(d: TodayDiscountRow, modifier: Modifier, onOpen: (TodayDiscountRow) -> Unit) = com.example.ui.components.PhotoDealCard(
    d.name, d.vendorName, d.imageUrl, { onOpen(d) }, modifier, price = "\u20B9${d.price.toLong()}", oldPrice = "\u20B9${d.mrp.toLong()}", tag = "${d.discountPct}% OFF"
)
