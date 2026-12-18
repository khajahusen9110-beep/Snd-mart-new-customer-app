package com.example.ui.screens

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.MIN_REVIEWS_FOR_STARS
import com.example.data.model.OperatingSlot
import com.example.data.model.ResolvedProduct
import com.example.data.model.StoreCardInfo
import com.example.data.model.StoreListItem
import com.example.data.model.StoreMenuProduct
import com.example.data.model.Vendor
import com.example.data.model.sortTier
import com.example.data.repository.SndmartRepository
import com.example.util.clockLabel
import com.example.util.parseTimeString
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalTime

// The rules behind the redesigned Food and Stores screens: time of day, filters, sorting, opening times,
// favourites and recent searches. Plain functions (tested in ShopLogicTest); the screens only show the result.
// Nothing here is invented: every filter works on data the app already has.

/** Part of the day, for the greeting at the top of Food and Stores. */
enum class DayPart(val greeting: String, val foodLine: String, val shopLine: String, val emoji: String) {
    BREAKFAST("Good morning", "Breakfast time", "Fresh milk, bread & veggies", "☀️"),
    LUNCH("Good afternoon", "Lunch time", "Everything for today's cooking", "🍛"),
    SNACKS("Good evening", "Snack time", "Snacks, bakery & daily needs", "☕"),
    DINNER("Good evening", "Dinner time", "Last-minute shopping, delivered", "🌙"),
    LATE("Hello", "Late-night cravings", "Shops open near you", "🌃");

    companion object {
        fun at(hour: Int): DayPart = when (hour) {
            in 5..10 -> BREAKFAST
            in 11..14 -> LUNCH
            in 15..18 -> SNACKS
            in 19..22 -> DINNER
            else -> LATE
        }
    }
}

// ---------------------------------------------------------------------------------------------- Food list

enum class FoodSort(val label: String) { RECOMMENDED("Recommended"), RATING("Rating"), NAME("Name A–Z") }

/** A rating at or above this counts as "Top rated". */
const val TOP_RATED_MIN = 4.0

/** Hotels within this many kilometres count as "Nearby" (Stores). */
const val NEARBY_KM = 2.0

data class FoodFilters(
    val openNow: Boolean = false,
    val topRated: Boolean = false,
    val featured: Boolean = false,
    val budget: Boolean = false,
    val favourites: Boolean = false,
    val sort: FoodSort = FoodSort.RECOMMENDED
) {
    val count: Int get() = listOf(openNow, topRated, featured, budget, favourites).count { it }
    val active: Boolean get() = count > 0 || sort != FoodSort.RECOMMENDED
}

/**
 * The hotels to show for [f]. Open hotels always stay before closed ones. RECOMMENDED keeps the incoming order
 * (featured + open first, as the list already is); RATING and NAME re-sort inside the open / closed groups.
 */
fun applyFoodFilters(
    hotels: List<Vendor>,
    f: FoodFilters,
    ratings: Map<String, Double>,
    favs: Set<String>,
    isOpen: (Vendor) -> Boolean = { it.sortTier <= 1 }
): List<Vendor> {
    val kept = hotels.filter { v ->
        (!f.openNow || isOpen(v)) &&
            (!f.topRated || (ratings[v.id] ?: 0.0) >= TOP_RATED_MIN) &&
            (!f.featured || v.isFeatured == true) &&
            (!f.budget || v.effectivePriceTier == "low_budget") &&
            (!f.favourites || v.id in favs)
    }
    val openFirst = compareBy<Vendor> { if (isOpen(it)) 0 else 1 }
    return when (f.sort) {
        FoodSort.RECOMMENDED -> kept
        FoodSort.RATING -> kept.sortedWith(openFirst.thenByDescending { ratings[it.id] ?: 0.0 }.thenBy { it.name.lowercase() })
        FoodSort.NAME -> kept.sortedWith(openFirst.thenBy { it.name.lowercase() })
    }
}

/** "₹ Budget", "₹₹ Mid-range", "₹₹₹ Premium" from the hotel's price tier; null when unknown. */
fun priceTierLabel(tier: String?): String? = when (tier) {
    "low_budget" -> "₹ Budget"
    "medium" -> "₹₹ Mid-range"
    "luxury" -> "₹₹₹ Premium"
    else -> null
}

// ---------------------------------------------------------------------------------------------- Opening times

private fun minutesOf(t: LocalTime) = t.hour * 60 + t.minute

/**
 * Minutes until the hotel stops taking orders, when it is open now and has hours; null otherwise.
 * Handles overnight hours (18:00 to 02:00) and several slots (the latest closing wins).
 */
fun minutesUntilClose(slots: List<OperatingSlot>, now: LocalTime = LocalTime.now()): Int? {
    val n = minutesOf(now)
    return slots.mapNotNull { s ->
        val open = parseTimeString(s.startTime)?.let(::minutesOf) ?: return@mapNotNull null
        val close = parseTimeString(s.endTime)?.let(::minutesOf) ?: return@mapNotNull null
        when {
            open <= close && n in open..close -> close - n
            open > close && n >= open -> 1440 - n + close
            open > close && n <= close -> close - n
            else -> null
        }
    }.maxOrNull()
}

/** "Opens 7:00 AM" / "Opens tomorrow 7:00 AM" for a hotel closed now; null when it has no hours. */
fun nextOpenLabel(slots: List<OperatingSlot>, now: LocalTime = LocalTime.now()): String? {
    val n = minutesOf(now)
    val starts = slots.mapNotNull { s -> parseTimeString(s.startTime)?.let { it to minutesOf(it) } }
    if (starts.isEmpty()) return null
    val later = starts.filter { it.second > n }.minByOrNull { it.second }
    if (later != null) return "Opens ${clockLabel(later.first.toString())}"
    val first = starts.minBy { it.second }
    return "Opens tomorrow ${clockLabel(first.first.toString())}"
}

/** The hotel's hours as one line: "7:00 AM – 10:00 PM" (several slots joined with a comma); null when none. */
fun hoursLine(slots: List<OperatingSlot>): String? =
    slots.mapNotNull { s -> clockLabel(s.startTime)?.let { a -> clockLabel(s.endTime)?.let { b -> "$a – $b" } } }
        .takeIf { it.isNotEmpty() }?.joinToString(", ")

/** Slots from the hotel's own list, else its opening / closing time, else none. */
fun effectiveSlots(vendor: Vendor, slots: List<OperatingSlot>): List<OperatingSlot> = when {
    slots.isNotEmpty() -> slots
    !vendor.openingTime.isNullOrBlank() && !vendor.closingTime.isNullOrBlank() ->
        listOf(OperatingSlot(vendorId = vendor.id, startTime = vendor.openingTime, endTime = vendor.closingTime))
    else -> emptyList()
}

// ---------------------------------------------------------------------------------------------- Hotel menu

enum class DishSort(val label: String) { RECOMMENDED("Recommended"), PRICE_LOW("Price: low to high"), PRICE_HIGH("Price: high to low") }

/** What the veg filter can offer for one menu: PURE_VEG (only veg marked), MIXED (both), UNKNOWN (nothing marked). */
enum class MenuVegKind { PURE_VEG, MIXED, UNKNOWN }

fun menuVegKind(products: List<ResolvedProduct>): MenuVegKind {
    val marked = products.mapNotNull { it.isVeg }
    return when {
        marked.isEmpty() -> MenuVegKind.UNKNOWN
        marked.all { it } -> MenuVegKind.PURE_VEG
        else -> MenuVegKind.MIXED
    }
}

/**
 * Veg-only and price order for the dishes of one tab. Dishes that cannot be ordered now stay last (same rule as
 * the menu). RECOMMENDED keeps the incoming order.
 */
fun applyDishControls(
    dishes: List<ResolvedProduct>,
    vegOnly: Boolean,
    sort: DishSort,
    isAvailable: (ResolvedProduct) -> Boolean
): List<ResolvedProduct> {
    val kept = if (vegOnly) dishes.filter { it.isVeg == true } else dishes
    val price = { p: ResolvedProduct -> p.startingPrice ?: p.effectivePrice }
    val availableFirst = compareBy<ResolvedProduct> { if (isAvailable(it)) 0 else 1 }
    return when (sort) {
        DishSort.RECOMMENDED -> kept
        DishSort.PRICE_LOW -> kept.sortedWith(availableFirst.thenBy(price))
        DishSort.PRICE_HIGH -> kept.sortedWith(availableFirst.thenByDescending(price))
    }
}

// ---------------------------------------------------------------------------------------------- Stores list

enum class StoreSort(val label: String) { RECOMMENDED("Recommended"), NEAREST("Nearest"), RATING("Top rated") }

data class StoreFilters(
    val openNow: Boolean = false,
    val nearby: Boolean = false,
    val topRated: Boolean = false,
    val freeDelivery: Boolean = false,
    val favourites: Boolean = false,
    val sort: StoreSort = StoreSort.RECOMMENDED
) {
    val count: Int get() = listOf(openNow, nearby, topRated, freeDelivery, favourites).count { it }
    val active: Boolean get() = count > 0 || sort != StoreSort.RECOMMENDED
}

/** A shop's stars count only with enough reviews (same rule as the card's "New"). */
fun StoreCardInfo?.shownRating(): Double? = this?.avgRating?.takeIf { reviewCount >= MIN_REVIEWS_FOR_STARS }

fun applyStoreFilters(
    shops: List<StoreListItem>,
    f: StoreFilters,
    info: Map<String, StoreCardInfo>,
    favs: Set<String>
): List<StoreListItem> {
    val kept = shops.filter { s ->
        (!f.openNow || s.isOpen) &&
            (!f.nearby || (s.distanceKm != null && s.distanceKm <= NEARBY_KM)) &&
            (!f.topRated || (info[s.storeId].shownRating() ?: 0.0) >= TOP_RATED_MIN) &&
            (!f.freeDelivery || info[s.storeId]?.freeDelivery == true) &&
            (!f.favourites || s.storeId in favs)
    }
    val openFirst = compareBy<StoreListItem> { if (it.isOpen) 0 else 1 }
    return when (f.sort) {
        StoreSort.RECOMMENDED -> kept
        StoreSort.NEAREST -> kept.sortedWith(openFirst.thenBy { it.distanceKm ?: Double.MAX_VALUE }.thenBy { it.name.lowercase() })
        StoreSort.RATING -> kept.sortedWith(openFirst.thenByDescending { info[it.storeId].shownRating() ?: 0.0 }.thenBy { it.distanceKm ?: Double.MAX_VALUE })
    }
}

// ---------------------------------------------------------------------------------------------- Shop products

enum class ProductSort(val label: String) { RECOMMENDED("Popular"), PRICE_LOW("Price: low to high"), PRICE_HIGH("Price: high to low"), DISCOUNT("Biggest discount") }

/** Order (and the "On offer" filter) of a shop's products; out-of-stock ones always last. */
fun sortStoreProducts(products: List<StoreMenuProduct>, sort: ProductSort, offersOnly: Boolean): List<StoreMenuProduct> {
    val kept = if (offersOnly) products.filter { it.discountPercent > 0 } else products
    val inStockFirst = compareBy<StoreMenuProduct> { if (it.isAvailable) 0 else 1 }
    return when (sort) {
        ProductSort.RECOMMENDED -> kept.sortedWith(inStockFirst)
        ProductSort.PRICE_LOW -> kept.sortedWith(inStockFirst.thenBy { it.fromPrice })
        ProductSort.PRICE_HIGH -> kept.sortedWith(inStockFirst.thenByDescending { it.fromPrice })
        ProductSort.DISCOUNT -> kept.sortedWith(inStockFirst.thenByDescending { it.discountPercent })
    }
}

/** What the customer saves against MRP on the plain (no size option) products in the cart. */
fun cartSavings(lines: List<Pair<StoreMenuProduct?, Int>>): Double =
    lines.sumOf { (p, q) -> if (p != null && !p.hasVariants && p.mrp != null && p.mrp > p.price) (p.mrp - p.price) * q else 0.0 }

// ---------------------------------------------------------------------------------------------- Recent searches + favourites

/** [q] first, no duplicates (any case), at most [max]. Queries shorter than 2 letters are not kept. */
fun pushRecent(list: List<String>, q: String, max: Int = 6): List<String> {
    val t = q.trim()
    if (t.length < 2) return list
    return (listOf(t) + list.filterNot { it.equals(t, ignoreCase = true) }).take(max)
}

/** Favourite hotels and shops, and recent shop searches, kept on this phone only. */
object ShopPrefs {
    private var prefs: SharedPreferences? = null
    val favHotels = MutableStateFlow<Set<String>>(emptySet())
    val favShops = MutableStateFlow<Set<String>>(emptySet())
    val recentStoreSearches = MutableStateFlow<List<String>>(emptyList())

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("sndmart_shop_prefs", Context.MODE_PRIVATE)
        prefs = p
        favHotels.value = p.getStringSet("fav_hotels", emptySet()).orEmpty().toSet()
        favShops.value = p.getStringSet("fav_shops", emptySet()).orEmpty().toSet()
        recentStoreSearches.value = p.getString("recent_store_searches", "").orEmpty().split('\n').filter { it.isNotBlank() }
    }

    fun toggleHotel(id: String) {
        favHotels.value = favHotels.value.let { if (id in it) it - id else it + id }
        prefs?.edit()?.putStringSet("fav_hotels", favHotels.value)?.apply()
    }

    fun toggleShop(id: String) {
        favShops.value = favShops.value.let { if (id in it) it - id else it + id }
        prefs?.edit()?.putStringSet("fav_shops", favShops.value)?.apply()
    }

    fun addStoreSearch(q: String) {
        val next = pushRecent(recentStoreSearches.value, q)
        if (next == recentStoreSearches.value) return
        recentStoreSearches.value = next
        prefs?.edit()?.putString("recent_store_searches", next.joinToString("\n"))?.apply()
    }

    fun clearStoreSearches() {
        recentStoreSearches.value = emptyList()
        prefs?.edit()?.remove("recent_store_searches")?.apply()
    }
}

@Composable
fun rememberShopPrefs(): ShopPrefs {
    val ctx = LocalContext.current
    remember { ShopPrefs.init(ctx) }
    return ShopPrefs
}

/** Delivered orders of this customer, counted per hotel / shop (empty when logged out). Read once per 5 minutes. */
object OrderedVendors {
    @Volatile private var cache: Triple<String, Long, Map<String, Int>>? = null

    suspend fun load(repository: SndmartRepository): Map<String, Int> {
        val uid = repository.sessionManager.getUserId()?.takeIf { it.isNotBlank() } ?: return emptyMap()
        cache?.let { (u, at, m) -> if (u == uid && System.currentTimeMillis() - at < 5 * 60_000) return m }
        val orders = repository.getOrders(uid, limit = 60).getOrNull() ?: return emptyMap()
        val m = orders.filter { it.status == "delivered" }.mapNotNull { it.vendorId?.takeIf { v -> v.isNotBlank() } }
            .groupingBy { it }.eachCount()
        cache = Triple(uid, System.currentTimeMillis(), m)
        return m
    }
}

@Composable
fun rememberOrderedVendors(repository: SndmartRepository): Map<String, Int> {
    val m by produceState(emptyMap<String, Int>(), repository) { value = OrderedVendors.load(repository) }
    return m
}
