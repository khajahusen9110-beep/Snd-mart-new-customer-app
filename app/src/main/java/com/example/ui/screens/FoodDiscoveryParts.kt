package com.example.ui.screens

import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.shadow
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
import com.example.ui.components.noTapFeedback
import com.example.ui.components.photoShade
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
private val RatingGreen = Color(0xFF177A48)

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
        // asked together, the repository makes one request of them
        val fetched = coroutineScope { ids.filter { it !in ratings }.map { id -> async { id to repository.getVendorRatingSummary(id) } }.awaitAll() }
        ratings.putAll(fetched)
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
            shape = RoundedCornerShape(50),
            color = SurfaceVariantLight,
            contentColor = TextSecondary,
            modifier = modifier
        ) {
            Text(
                "New",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        return
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        com.example.ui.components.RatingPill("%.1f".format(rating))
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
        shape = RoundedCornerShape(50),
        color = if (selected) NaturalPrimary else Color.White,
        contentColor = if (selected) Color.White else TextPrimary,
        modifier = Modifier.height(40.dp).testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp)
        ) {
            if (leading != null) {
                leading()
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(text, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, maxLines = 1)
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
        shape = RoundedCornerShape(50),
        color = if (enabled) NaturalPrimaryContainer else Color.White,
        onClick = { onChange(!enabled) },
        modifier = modifier.height(40.dp).testTag("veg_mode_switch")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 13.dp, end = 7.dp)
        ) {
            VegMark(isVeg = true, size = 12)
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                "Veg only",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) VegGreen else TextPrimary
            )
            Spacer(modifier = Modifier.width(7.dp))
            // Small custom toggle (a full-size Switch would make the chip much taller than the others).
            Box(
                modifier = Modifier
                    .padding(end = 5.dp)
                    .size(width = 30.dp, height = 17.dp)
                    .clip(RoundedCornerShape(12.dp))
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
        containerColor = com.example.ui.theme.BackgroundLight,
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
                            .clip(RoundedCornerShape(14.dp))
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
 * "What do you feel like?" photo tiles. Two rows that scroll sideways together when there are more
 * than six; tapping one filters the restaurants to those that serve it (tap again to clear).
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
        ListingSectionHeader("What do you feel like?")
        Spacer(modifier = Modifier.height(10.dp))
        val columns = if (categories.size > 6) categories.chunked(2) else categories.map { listOf(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            columns.forEach { col ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    col.forEach { cat ->
                        val selected = selectedName.equals(cat.name, ignoreCase = true)
                        com.example.ui.components.PhotoTile(
                            cat.name, cat.imageUrl, com.example.ui.components.artForFood(cat.name), { onSelect(if (selected) null else cat.name) },
                            Modifier.size(width = 104.dp, height = 92.dp).testTag("food_mind_${cat.id}"), selected = selected
                        )
                    }
                }
            }
        }
    }
}

/** Big left-aligned heading above a list. */
@Composable
fun ListingSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        title, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary,
        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
    )
}

// ---------------------------------------------------------------------------------------------
// Restaurant list
// ---------------------------------------------------------------------------------------------

private class ListingGroup(val tier: Int, val title: String)

// Same order as Vendor.sortTier: Featured+Open, Open, Featured+Closed, Closed.
private val ListingGroups = listOf(
    ListingGroup(0, "Featured, open now"),
    ListingGroup(1, "Open now"),
    ListingGroup(2, "Featured, closed now"),
    ListingGroup(3, "Closed now")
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
                    OutlinedButton(onClick = { state.setFilters(FoodListFilters()) }, shape = RoundedCornerShape(50)) {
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
 * A restaurant as one big photo (its dishes slide by): time and heart on top, name, rating and one line of facts on
 * the photo itself.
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

    Box(
        Modifier.fillMaxWidth().height(212.dp).clip(RoundedCornerShape(26.dp)).clickable { onClick() }.testTag("hotel_card_${vendor.id}")
    ) {
        if (topItems.isNotEmpty()) HotelItemsCarousel(topItems, vendor.name, isOpen, Modifier.fillMaxSize(), showCaption = false)
        else ProductImage(url = vendor.bannerUrl, contentDescription = vendor.name, modifier = Modifier.fillMaxSize(), colorFilter = if (isOpen) null else grayscale)
        Box(Modifier.fillMaxSize().photoShade(if (isOpen) 0.28f else 0f))
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            // delivery time (only when it can be worked out from the distance), or when a closed place opens
            val eta = if (isOpen) deliveryEtaLabel(distanceKm) else null
            val chip = when {
                eta != null -> eta
                isOpen -> "Open now"
                !vendor.isActive -> "Currently closed"
                opensAt != null -> "Closed now · Opens $opensAt"
                else -> "Closed now"
            }
            com.example.ui.components.PhotoChip(chip, iconTint = if (isOpen) RatingGreen else NonVegRed)
            if (vendor.isFeatured == true && isOpen) com.example.ui.components.PhotoChip("Featured", icon = null, container = InkGreen, content = Color.White)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(Color.White).clickable(onClick = onToggleFavourite).testTag("hotel_fav_${vendor.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavourite) "Remove from favourites" else "Add to favourites",
                    tint = if (isFavourite) OfferRed else TextPrimary, modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 16.dp, end = 14.dp, bottom = 14.dp)) {
            if (isOpen && !offerText.isNullOrBlank()) Row(
                Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(50)).background(BrandOrange).padding(horizontal = 11.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = InkOnOrange, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text(offerText, color = InkOnOrange, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(vendor.name, fontSize = 20.sp, lineHeight = 27.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.width(8.dp))
                RatingBadge(rating = rating?.first)
            }
            val meta = listOfNotNull(distanceKm?.let { distanceLabel(it) }, priceTierLabel(vendor.effectivePriceTier), vendor.address?.takeIf { it.isNotBlank() })
            if (meta.isNotEmpty()) Text(
                meta.joinToString("  ·  "), fontSize = 14.sp, lineHeight = 19.sp, color = Color(0xFFE9F3EC), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 34.dp)
            )
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Restaurant page (menu)
// ---------------------------------------------------------------------------------------------

/** On the cream sheet under the hotel's photo: name, what they cook, three facts, hours, address and offers. */
@Composable
fun HotelSheetHead(
    name: String, rating: Pair<Double, Int>?, isOpen: Boolean, hoursLabel: String?, address: String?, cuisines: List<String>,
    distanceKm: Double?, freeDeliveryAt: Double?, couponText: String?, priceTier: String?, modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth().clip(com.example.ui.components.SheetTop).background(BackgroundLight).padding(horizontal = 16.dp).padding(top = 20.dp).testTag("restaurant_info_card")) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, fontSize = 23.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = NaturalPrimary, modifier = Modifier.size(20.dp))
        }
        if (cuisines.isNotEmpty()) Text(cuisines.take(4).joinToString(", "), fontSize = 14.5.sp, lineHeight = 20.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(12.dp))
        val eta = if (isOpen) deliveryEtaLabel(distanceKm) else null
        com.example.ui.components.FactStrip(
            listOfNotNull(
                rating?.takeIf { it.first > 0 }?.let { "★ %.1f".format(it.first) to if (it.second == 1) "1 rating" else "${it.second} ratings" } ?: ("New" to "no ratings yet"),
                if (eta != null) eta to "to reach you" else (if (isOpen) "Open" else "Closed") to "right now",
                freeDeliveryAt?.takeIf { it > 0 }?.let { "₹${it.toInt()}+" to "free delivery" } ?: distanceKm?.let { distanceLabel(it) to "away" } ?: priceTierLabel(priceTier)?.let { it.substringBefore(" ·") to it.substringAfter("· ") },
            )
        )
        Spacer(Modifier.height(10.dp))
        val lines = listOfNotNull(
            hoursLabel?.takeIf { it.isNotBlank() }?.let { Icons.Outlined.Schedule to it },
            (listOfNotNull(address?.takeIf { it.isNotBlank() }, distanceKm?.takeIf { freeDeliveryAt != null }?.let { distanceLabel(it) + " away" }).joinToString(" · ")).takeIf { it.isNotBlank() }?.let { Icons.Outlined.LocationOn to it },
        )
        lines.forEach { (icon, text) ->
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Text(text, fontSize = 13.5.sp, lineHeight = 18.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (!couponText.isNullOrBlank()) Row(
            Modifier.padding(top = 8.dp).clip(RoundedCornerShape(14.dp)).background(PastelPeach).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.LocalOffer, contentDescription = null, tint = NaturalOceanBlue, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(7.dp))
            Text(couponText, fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
 * One dish as a photo with the Add button on it; under it the name and the price. Tapping the photo opens the dish
 * with a bigger photo and its description.
 */
@Composable
fun DishPhotoCard(
    product: ResolvedProduct, quantityInCart: Int, isHotelActive: Boolean, vendorSlots: List<OperatingSlot>,
    onIncrease: () -> Unit, onDecrease: () -> Unit, onView: () -> Unit, modifier: Modifier = Modifier,
    /** Keeps test tags apart when the same dish is shown twice (Featured row and menu). */
    tagPrefix: String = ""
) {
    val isAvailable = isHotelActive && product.isHotelItemAvailable(vendorSlots)
    Column(modifier.testTag("${tagPrefix}menu_item_${product.id}")) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.12f).clip(RoundedCornerShape(22.dp)).clickable(onClick = onView)) {
            ProductImage(url = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxSize().alpha(if (isAvailable) 1f else 0.55f))
            if (product.isFeatured && isAvailable) Row(
                Modifier.align(Alignment.TopStart).padding(9.dp).clip(RoundedCornerShape(50)).background(BrandOrange).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Whatshot, contentDescription = null, tint = InkOnOrange, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text("Bestseller", color = InkOnOrange, fontSize = 11.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            if (isAvailable) PhotoStepperPill(quantityInCart, onIncrease, onDecrease, Modifier.align(Alignment.BottomEnd).padding(8.dp), "${tagPrefix}hotel_item_${product.id}")
            else Text(
                if (!isHotelActive) "Closed" else "Not available now", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomStart).padding(9.dp).clip(RoundedCornerShape(50)).background(Color(0xE617241C)).padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
        Row(Modifier.padding(start = 4.dp, end = 2.dp, top = 8.dp), verticalAlignment = Alignment.Top) {
            product.vegFlag()?.let { VegMark(isVeg = it, modifier = Modifier.padding(top = 4.dp), size = 13); Spacer(Modifier.width(6.dp)) }
            Text(product.name, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, color = if (isAvailable) TextPrimary else TextMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        DishPrice(product, Modifier.padding(start = 4.dp, top = 2.dp), 16.5f)
        dishHours(product)?.let { Text(it, fontSize = 12.sp, lineHeight = 16.sp, color = if (isAvailable) NaturalPrimary else NonVegRed, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp)) }
    }
}

/** "7:00 AM - 11:00 AM" for a dish that is made only at some hours. */
private fun dishHours(product: ResolvedProduct): String? {
    val from = product.baseProduct.availableFrom?.takeIf { it.isNotBlank() } ?: return null
    val until = product.baseProduct.availableUntil?.takeIf { it.isNotBlank() } ?: return "From ${com.example.util.clockLabel(from) ?: from}"
    return "${com.example.util.clockLabel(from) ?: from} - ${com.example.util.clockLabel(until) ?: until}"
}

@Composable
private fun DishPrice(product: ResolvedProduct, modifier: Modifier = Modifier, size: Float) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("₹${formatRupees(product.startingPrice ?: product.effectivePrice)}", fontSize = size.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
        val mrp = product.effectiveMrp
        if (mrp != null && mrp > product.effectivePrice) {
            Spacer(modifier = Modifier.width(6.dp))
            Text("₹${formatRupees(mrp)}", fontSize = (size * 0.8f).sp, color = TextMuted, textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)
        }
    }
}

/** A round white + on a photo; once something is added it opens to − 1 +. */
@Composable
fun PhotoStepperPill(quantity: Int, onIncrease: () -> Unit, onDecrease: () -> Unit, modifier: Modifier = Modifier, testTagPrefix: String = "qty") {
    val inc = { com.example.util.AppFeedback.add(); onIncrease() }
    val dec = { com.example.util.AppFeedback.remove(); onDecrease() }
    if (quantity == 0) Box(
        modifier.size(44.dp).noTapFeedback().shadow(4.dp, CircleShape).clip(CircleShape).background(Color.White).clickable(onClick = inc).testTag("${testTagPrefix}_add"),
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Default.Add, contentDescription = "Add", tint = NaturalPrimary, modifier = Modifier.size(26.dp)) }
    else Row(
        modifier.height(44.dp).noTapFeedback().shadow(4.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = dec).testTag("${testTagPrefix}_minus"), contentAlignment = Alignment.Center) { Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = NaturalPrimary, modifier = Modifier.size(21.dp)) }
        Text("$quantity", fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, modifier = Modifier.testTag("${testTagPrefix}_count"))
        Box(Modifier.size(42.dp).clip(CircleShape).clickable(onClick = inc).testTag("${testTagPrefix}_plus"), contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, contentDescription = "Increase", tint = NaturalPrimary, modifier = Modifier.size(21.dp)) }
    }
}

/** One dish, big: photo across the top, name, description, price and the Add button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DishSheet(
    product: ResolvedProduct, quantityInCart: Int, isAvailable: Boolean, isHotelOpen: Boolean,
    onIncrease: () -> Unit, onDecrease: () -> Unit, onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss, containerColor = BackgroundLight, dragHandle = null, shape = com.example.ui.components.SheetTop,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        modifier = Modifier.testTag("dish_sheet").then(com.example.ui.components.globalTapFeedbackModifier)
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth().height(270.dp)) {
                ProductImage(url = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxSize())
                com.example.ui.components.RoundIconButton(Icons.Default.Close, "Close", onDismiss, Modifier.align(Alignment.TopEnd).padding(14.dp), size = 42.dp)
                com.example.ui.components.SheetLip(Modifier.align(Alignment.BottomCenter))
            }
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    product.vegFlag()?.let { VegMark(isVeg = it, size = 17); Spacer(Modifier.width(9.dp)) }
                    Text(product.name, fontSize = 22.sp, lineHeight = 30.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                }
                dishHours(product)?.let { Text("Made from $it", fontSize = 13.5.sp, color = TextMuted, modifier = Modifier.padding(top = 2.dp)) }
                val desc = product.description
                if (!desc.isNullOrBlank()) Text(desc, fontSize = 15.sp, lineHeight = 22.sp, color = TextSecondary, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    DishPrice(product, Modifier.weight(1f), 25f)
                    when {
                        !isAvailable -> Text(if (!isHotelOpen) "Closed now" else "Not available now", fontWeight = FontWeight.Bold, color = NonVegRed)
                        quantityInCart == 0 -> Button(
                            onClick = { com.example.util.AppFeedback.add(); onIncrease() }, shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange), contentPadding = PaddingValues(horizontal = 26.dp),
                            modifier = Modifier.height(52.dp).testTag("dish_sheet_add")
                        ) { Text("Add to cart", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp) }
                        else -> PhotoStepperPill(quantityInCart, onIncrease, onDecrease, testTagPrefix = "dish_sheet")
                    }
                }
            }
        }
    }
}

private fun formatRupees(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)

/** Dark floating "Menu" button above the cart bar; opens the category list. */
@Composable
fun MenuBrowseButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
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
        containerColor = com.example.ui.theme.BackgroundLight,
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
                        .clip(RoundedCornerShape(14.dp))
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
