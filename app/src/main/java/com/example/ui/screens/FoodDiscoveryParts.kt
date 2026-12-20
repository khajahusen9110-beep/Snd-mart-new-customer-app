package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FoodPrefs
import com.example.data.model.*
import com.example.data.repository.SndmartRepository
import com.example.ui.components.ProductImage
import com.example.ui.theme.*
import com.example.util.FoodListFilters
import com.example.util.FoodListSort
import com.example.util.applyFoodListFilters
import com.example.util.deliveryEtaLabel
import com.example.util.distanceLabel
import com.example.util.hotelDistancesKm
import com.example.util.isVendorWithinOperatingHours
import com.example.util.isWithinAnySlot
import com.example.util.priceTierLabel
import com.example.util.vegFlag
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/*
 * Food delivery discovery UI (layout inspired by the big Indian food apps: location + search on top,
 * "What's on your mind?" dish circles, sticky filter chips with a Sort sheet, large restaurant cards
 * with rating badge, delivery time, distance and offer strip). Everything uses Sndmart's own colours
 * and assets.
 */

/** Veg marks follow the Indian food-labelling convention (green = veg, red-brown = non-veg). */
private val VegGreen = Color(0xFF0F8A3B)
private val NonVegRed = Color(0xFFB3261E)
private val RatingGreen = Color(0xFF1F7A3A)

// ---------------------------------------------------------------------------------------------
// State
// ---------------------------------------------------------------------------------------------

class FoodListingState(
    val filters: FoodListFilters,
    val setFilters: (FoodListFilters) -> Unit,
    /** Average rating and rating count per hotel (missing = still loading). */
    val ratings: Map<String, Pair<Double, Int>>,
    val distancesKm: Map<String, Double>,
    val favourites: Set<String>,
    val vegMode: Boolean,
    val setVegMode: (Boolean) -> Unit,
    val toggleFavourite: (String) -> Unit,
    /** The customer's delivery pin, when known (for distances on other rows). */
    val customerLatLng: Pair<Double, Double>? = null
) {
    fun filterHotels(hotels: List<Vendor>, city: City?): List<Vendor> =
        applyFoodListFilters(
            hotels = hotels,
            filters = filters,
            ratings = ratings.mapValues { it.value.first },
            distancesKm = distancesKm,
            favourites = favourites
        ) { it.isEffectivelyOpenNow(city) }
}

/**
 * The customer's delivery point for distance and time estimates: their default saved address in
 * this city (or any saved address in it). Null when signed out or no address has a map pin.
 */
@Composable
fun rememberCustomerLatLng(repository: SndmartRepository, cityId: String?): Pair<Double, Double>? {
    var latLng by remember(cityId) { mutableStateOf<Pair<Double, Double>?>(null) }
    LaunchedEffect(cityId) {
        val uid = repository.sessionManager.getUserId()
        if (uid.isNullOrBlank()) return@LaunchedEffect
        val pinned = repository.getAddresses(uid).getOrNull().orEmpty()
            .filter { it.lat != null && it.lng != null }
            .filter { cityId == null || it.cityId == null || it.cityId == cityId }
        val pick = pinned.firstOrNull { it.isDefault } ?: pinned.firstOrNull()
        val lat = pick?.lat
        val lng = pick?.lng
        latLng = if (lat != null && lng != null) lat to lng else null
    }
    return latLng
}

@Composable
fun rememberFoodListingState(
    repository: SndmartRepository,
    cityId: String?,
    hotels: List<Vendor>
): FoodListingState {
    val context = LocalContext.current
    remember { FoodPrefs.load(context); true }
    val vegMode by FoodPrefs.vegMode.collectAsState()
    val favourites by FoodPrefs.favourites.collectAsState()
    var filters by remember(cityId) { mutableStateOf(FoodListFilters()) }

    val ratings = remember(cityId) { mutableStateMapOf<String, Pair<Double, Int>>() }
    val ids = remember(hotels) { hotels.map { it.id } }
    LaunchedEffect(ids) {
        val missing = ids.filter { it !in ratings }
        missing.chunked(6).forEach { chunk ->
            val fetched = coroutineScope {
                chunk.map { id -> async { id to repository.getVendorRatingSummary(id) } }.awaitAll()
            }
            fetched.forEach { (id, summary) -> ratings[id] = summary }
        }
    }

    val latLng = rememberCustomerLatLng(repository, cityId)
    val distances = remember(hotels, latLng) {
        // Over 50 km means the saved address isn't really in this city: show no distance at all.
        hotelDistancesKm(hotels, latLng?.first, latLng?.second).filterValues { it <= 50.0 }
    }

    return FoodListingState(
        filters = filters,
        setFilters = { filters = it },
        ratings = ratings,
        distancesKm = distances,
        favourites = favourites,
        vegMode = vegMode,
        setVegMode = { FoodPrefs.setVegMode(context, it) },
        toggleFavourite = { FoodPrefs.toggleFavourite(context, it) },
        customerLatLng = latLng
    )
}

// ---------------------------------------------------------------------------------------------
// Small shared pieces
// ---------------------------------------------------------------------------------------------

/** Green rating badge ("4.3 ★"), or a quiet "NEW" when a restaurant has no ratings yet. */
@Composable
fun RatingBadge(rating: Double?, modifier: Modifier = Modifier, count: Int? = null) {
    if (rating == null) return
    if (rating <= 0.0) {
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = SurfaceVariantLight,
            contentColor = TextSecondary,
            modifier = modifier
        ) {
            Text(
                "NEW",
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(7.dp))
                .background(RatingGreen)
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = "%.1f".format(rating),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(Icons.Default.Star, contentDescription = "rating", tint = Color.White, modifier = Modifier.size(12.dp))
        }
        if (count != null && count > 0) {
            Text(
                text = if (count == 1) "1 rating" else "$count ratings",
                fontSize = 10.sp,
                color = TextMuted,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/** Square veg / non-veg mark with a dot inside. */
@Composable
fun VegMark(isVeg: Boolean, modifier: Modifier = Modifier, size: Int = 14) {
    val c = if (isVeg) VegGreen else NonVegRed
    Box(
        modifier = modifier
            .size(size.dp)
            .border(BorderStroke(1.4.dp, c), RoundedCornerShape(3.dp))
            .testTag(if (isVeg) "veg_mark" else "non_veg_mark"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size((size * 0.45f).dp)
                .clip(CircleShape)
                .background(c)
        )
    }
}

@Composable
private fun FoodChipPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NaturalPrimaryContainer else Color.White,
        contentColor = if (selected) NaturalPrimary else TextPrimary,
        border = BorderStroke(1.dp, if (selected) NaturalPrimary.copy(alpha = 0.6f) else OutlineBorder),
        modifier = Modifier.height(34.dp).testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 11.dp)
        ) {
            if (leading != null) {
                leading()
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(text, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
            if (trailing != null) {
                Spacer(modifier = Modifier.width(3.dp))
                trailing()
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Food home: Veg mode, filter chips, sort sheet, "What's on your mind?"
// ---------------------------------------------------------------------------------------------

/** Compact "VEG" switch that turns Veg mode on for the food home and every restaurant menu. */
@Composable
fun VegModeSwitch(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) VegGreen.copy(alpha = 0.10f) else Color.White,
        border = BorderStroke(1.dp, if (enabled) VegGreen.copy(alpha = 0.6f) else OutlineBorder),
        onClick = { onChange(!enabled) },
        modifier = modifier.height(34.dp).testTag("veg_mode_switch")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 9.dp, end = 4.dp)
        ) {
            VegMark(isVeg = true, size = 12)
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                "VEG",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = if (enabled) VegGreen else TextPrimary
            )
            Spacer(modifier = Modifier.width(7.dp))
            // Small custom toggle (a full-size Switch would make the chip much taller than the others).
            Box(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(width = 30.dp, height = 17.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (enabled) VegGreen else OutlineBorder)
                    .clickable { onChange(!enabled) }
                    .padding(2.dp),
                contentAlignment = if (enabled) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(modifier = Modifier.size(13.dp).clip(CircleShape).background(Color.White))
            }
        }
    }
}

/** Horizontally scrolling chips under the search bar: Veg mode, Sort, Nearby, Rating 4.0+, Open now, Favourites. */
@Composable
fun FoodFilterChipsBar(state: FoodListingState, modifier: Modifier = Modifier) {
    var showSort by remember { mutableStateOf(false) }
    val f = state.filters
    val hasDistances = state.distancesKm.isNotEmpty()
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier.fillMaxWidth()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("food_filter_chips")
        ) {
            item(key = "veg") { VegModeSwitch(enabled = state.vegMode, onChange = state.setVegMode) }
            item(key = "sort") {
                FoodChipPill(
                    text = if (f.sort == FoodListSort.RELEVANCE) "Sort" else f.sort.label.substringBefore(":"),
                    selected = f.sort != FoodListSort.RELEVANCE,
                    onClick = { showSort = true },
                    testTag = "food_chip_sort",
                    leading = { Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(15.dp)) },
                    trailing = { Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            if (hasDistances) {
                item(key = "nearby") {
                    FoodChipPill(
                        text = "Nearby",
                        selected = f.nearby,
                        onClick = { state.setFilters(f.copy(nearby = !f.nearby)) },
                        testTag = "food_chip_nearby"
                    )
                }
            }
            item(key = "rating") {
                FoodChipPill(
                    text = "Rating 4.0+",
                    selected = f.ratingFourPlus,
                    onClick = { state.setFilters(f.copy(ratingFourPlus = !f.ratingFourPlus)) },
                    testTag = "food_chip_rating"
                )
            }
            item(key = "open") {
                FoodChipPill(
                    text = "Open now",
                    selected = f.openNow,
                    onClick = { state.setFilters(f.copy(openNow = !f.openNow)) },
                    testTag = "food_chip_open"
                )
            }
            if (state.favourites.isNotEmpty() || f.favouritesOnly) {
                item(key = "fav") {
                    FoodChipPill(
                        text = "Favourites",
                        selected = f.favouritesOnly,
                        onClick = { state.setFilters(f.copy(favouritesOnly = !f.favouritesOnly)) },
                        testTag = "food_chip_favourites",
                        leading = {
                            Icon(
                                Icons.Default.Favorite,
                                contentDescription = null,
                                tint = OfferRed,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    )
                }
            }
            if (f.isActive) {
                item(key = "clear") {
                    FoodChipPill(
                        text = "Clear (${f.activeCount})",
                        selected = false,
                        onClick = { state.setFilters(FoodListFilters()) },
                        testTag = "food_chip_clear",
                        leading = { Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    )
                }
            }
        }
    }
    if (showSort) {
        FoodSortSheet(
            current = f.sort,
            hasDistances = hasDistances,
            onSelect = { state.setFilters(f.copy(sort = it)); showSort = false },
            onDismiss = { showSort = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodSortSheet(
    current: FoodListSort,
    hasDistances: Boolean,
    onSelect: (FoodListSort) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        modifier = Modifier.testTag("food_sort_sheet").then(com.example.ui.components.globalTapFeedbackModifier)
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Text("Sort by", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
            Spacer(modifier = Modifier.height(10.dp))
            FoodListSort.values()
                .filter { it != FoodListSort.DISTANCE || hasDistances }
                .forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(option) }
                            .padding(vertical = 10.dp)
                            .testTag("food_sort_${option.name.lowercase()}")
                    ) {
                        RadioButton(
                            selected = option == current,
                            onClick = { onSelect(option) },
                            colors = RadioButtonDefaults.colors(selectedColor = NaturalPrimary)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            option.label,
                            fontSize = 15.sp,
                            fontWeight = if (option == current) FontWeight.Bold else FontWeight.Normal,
                            color = TextPrimary
                        )
                    }
                }
            if (!hasDistances) {
                Text(
                    "Add a map pin to your delivery address to sort by distance.",
                    fontSize = 12.sp,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

/**
 * "What's on your mind?" dish circles. Two rows that scroll sideways together when there are more
 * than six; tapping a circle filters the restaurants to those that serve it (tap again to clear).
 */
@Composable
fun FoodMindCategories(
    categories: List<Category>,
    selectedName: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    if (categories.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth().testTag("food_mind_categories")) {
        ListingSectionHeader("WHAT'S ON YOUR MIND?")
        Spacer(modifier = Modifier.height(10.dp))
        val columns = if (categories.size > 6) categories.chunked(2) else categories.map { listOf(it) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState())
        ) {
            columns.forEach { col ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    col.forEach { cat ->
                        val selected = selectedName.equals(cat.name, ignoreCase = true)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(78.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(if (selected) null else cat.name) }
                                .testTag("food_mind_${cat.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .border(
                                        BorderStroke(if (selected) 2.5.dp else 0.dp, if (selected) NaturalPrimary else Color.Transparent),
                                        CircleShape
                                    )
                                    .padding(if (selected) 3.dp else 0.dp)
                                    .clip(CircleShape)
                                    .background(SurfaceVariantLight)
                            ) {
                                ProductImage(url = cat.imageUrl, contentDescription = cat.name, modifier = Modifier.fillMaxSize())
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                cat.name,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) NaturalPrimary else TextSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Spaced capital heading with hairlines on both sides ("ALL RESTAURANTS"). */
@Composable
fun ListingSectionHeader(title: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = OutlineBorder)
        Text(
            title.uppercase(),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 2.sp,
            color = TextMuted,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp).widthIn(max = 280.dp)
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = OutlineBorder)
    }
}

// ---------------------------------------------------------------------------------------------
// Restaurant list
// ---------------------------------------------------------------------------------------------

private class ListingGroup(val tier: Int, val title: String)

// Same order as Vendor.sortTier: Featured+Open, Open, Featured+Closed, Closed.
private val ListingGroups = listOf(
    ListingGroup(0, "Featured Hotels – Open Now"),
    ListingGroup(1, "Open Hotels"),
    ListingGroup(2, "Featured Hotels – Closed"),
    ListingGroup(3, "Closed Hotels")
)

/**
 * The restaurant cards. With no filter or sort chosen it keeps the app's four groups (featured and
 * open first); once a chip is on, it shows one flat list with a count, like the big food apps do.
 */
@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.restaurantListing(
    hotels: List<Vendor>,
    state: FoodListingState,
    repository: SndmartRepository,
    city: City?,
    offerText: String?,
    showFilterBar: Boolean,
    onOpen: (Vendor) -> Unit
) {
    if (showFilterBar) {
        stickyHeader(key = "food_filter_bar") { FoodFilterChipsBar(state = state) }
    }
    val shown = state.filterHotels(hotels, city)
    val card: @Composable (Vendor) -> Unit = { v ->
        RestaurantListingCard(
            vendor = v,
            repository = repository,
            rating = state.ratings[v.id],
            distanceKm = state.distancesKm[v.id],
            offerText = offerText,
            isFavourite = v.id in state.favourites,
            onToggleFavourite = { state.toggleFavourite(v.id) },
            onClick = { onOpen(v) }
        )
    }
    if (shown.isEmpty()) {
        if (hotels.isNotEmpty()) {
            item(key = "food_filters_empty") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                ) {
                    Text("No restaurants match these filters.", color = TextSecondary, fontSize = 15.sp)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(onClick = { state.setFilters(FoodListFilters()) }, shape = RoundedCornerShape(20.dp)) {
                        Text("Clear filters")
                    }
                }
            }
        }
        return
    }
    if (state.filters.isActive) {
        item(key = "food_listing_count") {
            ListingSectionHeader(if (shown.size == 1) "1 restaurant" else "${shown.size} restaurants")
        }
        items(shown, key = { "r_${it.id}" }) { v -> card(v) }
    } else {
        ListingGroups.forEach { group ->
            val groupHotels = shown.filter { it.sortTier == group.tier }
            if (groupHotels.isNotEmpty()) {
                item(key = "hotel_section_${group.tier}") { ListingSectionHeader(group.title) }
                items(groupHotels, key = { it.id }) { v -> card(v) }
            }
        }
    }
}

/**
 * Large restaurant card: dish photos across the top with an offer strip and a heart, then name with
 * a green rating badge, and a line with delivery time, distance and price range.
 */
@Composable
fun RestaurantListingCard(
    vendor: Vendor,
    repository: SndmartRepository,
    rating: Pair<Double, Int>?,
    distanceKm: Double?,
    offerText: String?,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onClick: () -> Unit
) {
    var operatingSlots by remember(vendor.id) { mutableStateOf<List<OperatingSlot>>(emptyList()) }
    var topItems by remember(vendor.id) { mutableStateOf<List<Product>>(emptyList()) }
    LaunchedEffect(vendor.id) {
        operatingSlots = repository.getVendorOperatingSlots(vendor.id).getOrNull() ?: emptyList()
    }
    LaunchedEffect(vendor.id) {
        topItems = repository.getHotelTopItems(vendor.id).getOrNull() ?: emptyList()
    }
    val isWithinHours = if (operatingSlots.isNotEmpty()) isWithinAnySlot(operatingSlots)
    else isVendorWithinOperatingHours(vendor.openingTime, vendor.closingTime)
    val isOpen = vendor.isOpen && vendor.isActive && isWithinHours
    val grayscale = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) }

    fun pretty(t: String?) = com.example.util.clockLabel(t) ?: t.orEmpty()
    val opensAt: String? = when {
        operatingSlots.isNotEmpty() -> operatingSlots.firstOrNull()?.startTime?.let { pretty(it) }
        !vendor.openingTime.isNullOrBlank() -> pretty(vendor.openingTime)
        else -> null
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("hotel_card_${vendor.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, OutlineSoft),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
                if (topItems.isNotEmpty()) {
                    HotelItemsCarousel(
                        topItems = topItems,
                        vendorName = vendor.name,
                        isOpen = isOpen,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    ProductImage(
                        url = vendor.bannerUrl,
                        contentDescription = vendor.name,
                        modifier = Modifier.fillMaxSize(),
                        colorFilter = if (isOpen) null else grayscale
                    )
                }
                if (!isOpen) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color.White, contentColor = TextPrimary) {
                            Text(
                                text = when {
                                    !vendor.isActive -> "Currently closed"
                                    opensAt != null -> "Closed now · Opens $opensAt"
                                    else -> "Closed now"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                if (vendor.isFeatured == true) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 0.dp, bottomEnd = 10.dp, topEnd = 0.dp, bottomStart = 0.dp),
                        color = NaturalPrimaryDark.copy(alpha = 0.85f),
                        contentColor = Color.White,
                        modifier = Modifier.align(Alignment.TopStart)
                    ) {
                        Text(
                            "FEATURED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    onClick = onToggleFavourite,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(34.dp)
                        .testTag("hotel_fav_${vendor.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFavourite) "Remove from favourites" else "Add to favourites",
                            tint = if (isFavourite) OfferRed else TextPrimary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                if (isOpen && !offerText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(bottom = 30.dp)
                            .clip(RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp))
                            .background(Brush.horizontalGradient(listOf(NaturalPrimary, NaturalPrimary.copy(alpha = 0.75f))))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(offerText, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 13.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = vendor.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (vendor.isActive) TextPrimary else TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    RatingBadge(rating = rating?.first)
                }
                val meta = listOfNotNull(
                    if (isOpen) deliveryEtaLabel(distanceKm) else null,
                    distanceKm?.let { distanceLabel(it) },
                    priceTierLabel(vendor.effectivePriceTier)
                )
                if (meta.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = RatingGreen, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            meta.joinToString("  •  "),
                            fontSize = 13.sp,
                            color = TextSecondary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!vendor.address.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            vendor.address,
                            fontSize = 12.5.sp,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Restaurant page (menu)
// ---------------------------------------------------------------------------------------------

/** Name, rating, cuisines, open hours, distance and offers at the top of a restaurant's menu. */
@Composable
fun RestaurantInfoCard(
    name: String,
    rating: Pair<Double, Int>?,
    isOpen: Boolean,
    hoursLabel: String?,
    address: String?,
    cuisines: List<String>,
    distanceKm: Double?,
    offers: List<String>,
    priceTier: String?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth().testTag("restaurant_info_card"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, OutlineSoft),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(name, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (cuisines.isNotEmpty()) {
                        Text(
                            cuisines.take(4).joinToString(", "),
                            fontSize = 13.sp,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                RatingBadge(rating = rating?.first, count = rating?.second)
            }
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = OutlineSoft)
            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = RatingGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                val timeBits = listOfNotNull(
                    if (isOpen) deliveryEtaLabel(distanceKm) else null,
                    distanceKm?.let { distanceLabel(it) + " away" },
                    priceTierLabel(priceTier)
                )
                Text(
                    text = if (timeBits.isEmpty()) (if (isOpen) "Open now" else "Closed now") else timeBits.joinToString("  •  "),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (isOpen) "Open now" else "Closed now",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOpen) RatingGreen else NonVegRed
                )
                if (!hoursLabel.isNullOrBlank()) {
                    Text(" · $hoursLabel", fontSize = 12.5.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (!address.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = TextMuted, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(address, fontSize = 12.5.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (offers.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState())
                ) {
                    offers.forEach { o ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NaturalPrimaryContainer,
                            border = BorderStroke(1.dp, NaturalPrimary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(o, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = NaturalOnPrimaryContainer, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Veg / Non-veg / Bestseller chips on a restaurant's menu. */
@Composable
fun MenuFilterChips(
    diet: com.example.util.MenuDietFilter,
    onDiet: (com.example.util.MenuDietFilter) -> Unit,
    bestsellerOnly: Boolean,
    onBestseller: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.horizontalScroll(rememberScrollState()).testTag("menu_filter_chips")
    ) {
        val veg = diet == com.example.util.MenuDietFilter.VEG
        val nonVeg = diet == com.example.util.MenuDietFilter.NON_VEG
        FoodChipPill(
            text = "Veg",
            selected = veg,
            onClick = { onDiet(if (veg) com.example.util.MenuDietFilter.ALL else com.example.util.MenuDietFilter.VEG) },
            testTag = "menu_chip_veg",
            leading = { VegMark(isVeg = true, size = 12) }
        )
        FoodChipPill(
            text = "Non-veg",
            selected = nonVeg,
            onClick = { onDiet(if (nonVeg) com.example.util.MenuDietFilter.ALL else com.example.util.MenuDietFilter.NON_VEG) },
            testTag = "menu_chip_non_veg",
            leading = { VegMark(isVeg = false, size = 12) }
        )
        FoodChipPill(
            text = "Bestseller",
            selected = bestsellerOnly,
            onClick = onBestseller,
            testTag = "menu_chip_bestseller",
            leading = { Icon(Icons.Default.Whatshot, contentDescription = null, tint = Color(0xFFC2410C), modifier = Modifier.size(14.dp)) }
        )
    }
}

/**
 * One dish in a restaurant's menu: veg mark, Bestseller tag, name, price and description on the
 * left; the photo on the right with the ADD / quantity button sitting over its bottom edge.
 */
@Composable
fun MenuDishRow(
    product: ResolvedProduct,
    quantityInCart: Int,
    isHotelActive: Boolean,
    vendorSlots: List<OperatingSlot>,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onView: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAvailable = isHotelActive && product.isHotelItemAvailable(vendorSlots)
    var expanded by remember(product.id) { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth().testTag("menu_item_${product.id}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded; onView() }
                .padding(top = 4.dp, bottom = 6.dp)
                .alpha(if (isAvailable) 1f else 0.6f),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val veg = product.vegFlag()
                    if (veg != null) {
                        VegMark(isVeg = veg)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    if (product.isFeatured) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = Color(0xFFFFEDD5),
                            contentColor = Color(0xFFC2410C)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)) {
                                Icon(Icons.Default.Whatshot, contentDescription = null, modifier = Modifier.size(11.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("Bestseller", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    product.name,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "₹${formatRupees(product.startingPrice ?: product.effectivePrice)}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    val mrp = product.effectiveMrp
                    if (mrp != null && mrp > product.effectivePrice) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "₹${formatRupees(mrp)}",
                            fontSize = 12.5.sp,
                            color = TextMuted,
                            textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                        )
                    }
                }
                if (!product.baseProduct.availableFrom.isNullOrBlank() && !product.baseProduct.availableUntil.isNullOrBlank()) {
                    Text(
                        "Available ${com.example.util.clockLabel(product.baseProduct.availableFrom) ?: product.baseProduct.availableFrom}" +
                            " - ${com.example.util.clockLabel(product.baseProduct.availableUntil) ?: product.baseProduct.availableUntil}",
                        fontSize = 11.5.sp,
                        color = if (isAvailable) NaturalPrimary else NonVegRed,
                        modifier = Modifier.padding(top = 3.dp)
                    )
                }
                val desc = product.description
                if (!desc.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(
                        desc,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = TextSecondary,
                        maxLines = if (expanded) 8 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(modifier = Modifier.width(124.dp), contentAlignment = Alignment.TopCenter) {
                Box(
                    modifier = Modifier
                        .size(width = 124.dp, height = 116.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    ProductImage(url = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxSize())
                }
                Box(modifier = Modifier.padding(top = 98.dp).width(100.dp)) {
                    if (isAvailable) {
                        com.example.ui.components.QuantityStepper(
                            quantity = quantityInCart,
                            onIncrease = onIncrease,
                            onDecrease = onDecrease,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "hotel_item_${product.id}"
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, OutlineBorder),
                            modifier = Modifier.fillMaxWidth().height(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    if (!isHotelActive) "Closed" else "Unavailable",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(color = OutlineSoft)
    }
}

private fun formatRupees(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)

/** Dark floating "Menu" button above the cart bar; opens the category list. */
@Composable
fun MenuBrowseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = TextPrimary,
        contentColor = Color.White,
        shadowElevation = 8.dp,
        modifier = modifier.testTag("menu_browse_button")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp)) {
            Icon(Icons.Default.RestaurantMenu, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Menu", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Category list with item counts; tapping one jumps to it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuCategorySheet(
    entries: List<Triple<String, String, Int>>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        modifier = Modifier.testTag("menu_category_sheet").then(com.example.ui.components.globalTapFeedbackModifier)
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 28.dp)) {
            Text("Menu", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            entries.forEach { (id, name, count) ->
                val selected = id == selectedId
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(id) }
                        .padding(vertical = 12.dp, horizontal = 4.dp)
                ) {
                    Text(
                        name,
                        fontSize = 15.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                        color = if (selected) NaturalPrimary else TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text("$count", fontSize = 14.sp, color = if (selected) NaturalPrimary else TextMuted, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
