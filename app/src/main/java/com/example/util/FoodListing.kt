package com.example.util

import com.example.data.model.ResolvedProduct
import com.example.data.model.Vendor
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Food home listing helpers (sort, filter chips, distance and delivery-time estimates, veg mode).
 * Pure functions only, so the rules can be unit tested without the UI.
 */
enum class FoodListSort(val label: String) {
    /** The app's own order: Featured + open first, then open, then closed (see HotelComparator). */
    RELEVANCE("Relevance"),
    RATING("Rating: High to Low"),
    DISTANCE("Distance: Nearest first"),
    COST_LOW("Cost: Low to High"),
    COST_HIGH("Cost: High to Low")
}

data class FoodListFilters(
    val sort: FoodListSort = FoodListSort.RELEVANCE,
    val ratingFourPlus: Boolean = false,
    val openNow: Boolean = false,
    val nearby: Boolean = false,
    val favouritesOnly: Boolean = false
) {
    /** True when anything other than the default order is applied (the list is then shown flat). */
    val isActive: Boolean
        get() = sort != FoodListSort.RELEVANCE || ratingFourPlus || openNow || nearby || favouritesOnly

    val activeCount: Int
        get() = listOf(sort != FoodListSort.RELEVANCE, ratingFourPlus, openNow, nearby, favouritesOnly).count { it }
}

/** Distance under which a restaurant counts as "Nearby". */
const val NEARBY_KM = 3.0

/** Rank of a hotel's price tier for cost sorting; unknown tiers sit in the middle. */
fun priceTierRank(tier: String?): Int = when (tier?.lowercase()) {
    "low_budget", "low", "budget" -> 0
    "medium", "mid" -> 1
    "luxury", "premium", "high" -> 2
    else -> 1
}

/** "₹ · Budget", "₹₹ · Mid-range", "₹₹₹ · Premium", or null when the tier isn't known. */
fun priceTierLabel(tier: String?): String? = when (tier?.lowercase()) {
    "low_budget", "low", "budget" -> "₹ · Budget"
    "medium", "mid" -> "₹₹ · Mid-range"
    "luxury", "premium", "high" -> "₹₹₹ · Premium"
    else -> null
}

/**
 * Applies the filter chips and the chosen sort. [isOpen] decides "Open now"; [ratings] holds the
 * average rating per hotel (0 or missing = no reviews yet); [distancesKm] the distance from the
 * customer's delivery address (missing = unknown, sorted last).
 */
fun applyFoodListFilters(
    hotels: List<Vendor>,
    filters: FoodListFilters,
    ratings: Map<String, Double>,
    distancesKm: Map<String, Double>,
    favourites: Set<String>,
    isOpen: (Vendor) -> Boolean
): List<Vendor> {
    var list = hotels
    if (filters.openNow) list = list.filter(isOpen)
    if (filters.ratingFourPlus) list = list.filter { (ratings[it.id] ?: 0.0) >= 4.0 }
    if (filters.nearby) list = list.filter { (distancesKm[it.id] ?: Double.MAX_VALUE) <= NEARBY_KM }
    if (filters.favouritesOnly) list = list.filter { it.id in favourites }

    // Closed restaurants always go below open ones, whatever the sort.
    val openFirst = compareBy<Vendor> { if (isOpen(it)) 0 else 1 }
    return when (filters.sort) {
        FoodListSort.RELEVANCE -> list
        FoodListSort.RATING -> list.sortedWith(
            openFirst.thenByDescending { ratings[it.id] ?: 0.0 }.thenBy { it.name.lowercase() }
        )
        FoodListSort.DISTANCE -> list.sortedWith(
            openFirst.thenBy { distancesKm[it.id] ?: Double.MAX_VALUE }.thenBy { it.name.lowercase() }
        )
        FoodListSort.COST_LOW -> list.sortedWith(
            openFirst.thenBy { priceTierRank(it.effectivePriceTier) }.thenBy { it.name.lowercase() }
        )
        FoodListSort.COST_HIGH -> list.sortedWith(
            openFirst.thenByDescending { priceTierRank(it.effectivePriceTier) }.thenBy { it.name.lowercase() }
        )
    }
}

/** Great-circle distance in kilometres between two points. */
fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLng = Math.toRadians(lng2 - lng1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2) * sin(dLng / 2)
    return 2 * r * asin(sqrt(a.coerceIn(0.0, 1.0)))
}

/** Distance from the customer to each hotel that has coordinates. */
fun hotelDistancesKm(hotels: List<Vendor>, userLat: Double?, userLng: Double?): Map<String, Double> {
    if (userLat == null || userLng == null) return emptyMap()
    return hotels.mapNotNull { v ->
        val lat = v.latitude
        val lng = v.longitude
        if (lat == null || lng == null || (lat == 0.0 && lng == 0.0)) null
        else v.id to haversineKm(userLat, userLng, lat, lng)
    }.toMap()
}

/** "1.2 km" or "450 m". */
fun distanceLabel(km: Double): String =
    if (km < 1.0) "${(km * 1000).roundToInt().coerceAtLeast(50) / 50 * 50} m" else "%.1f km".format(km)

/**
 * Rough delivery time range from distance: about 15 minutes to prepare plus about 4 minutes per km,
 * rounded to 5 minutes, shown as a 5-minute window ("25-30 min"). It is only an estimate, so the UI
 * never presents it as a promise.
 */
fun deliveryEtaLabel(distanceKm: Double?): String? {
    if (distanceKm == null || distanceKm.isNaN() || distanceKm < 0) return null
    val minutes = 15.0 + distanceKm * 4.0
    val low = ((minutes / 5.0).roundToInt() * 5).coerceIn(15, 90)
    return "$low-${low + 5} min"
}

/** True / false when a dish is marked veg or non-veg; null when it isn't marked at all. */
fun ResolvedProduct.vegFlag(): Boolean? {
    isVeg?.let { return it }
    val t = foodType?.trim()?.lowercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
    return when (t) {
        "veg", "vegetarian", "pure_veg", "vegan", "jain" -> true
        "non_veg", "nonveg", "non_vegetarian", "egg", "eggetarian", "chicken", "mutton", "fish" -> false
        else -> null
    }
}

/** Veg mode keeps only dishes marked veg (unmarked dishes are hidden, since we can't vouch for them). */
fun List<ResolvedProduct>.vegOnly(enabled: Boolean): List<ResolvedProduct> =
    if (!enabled) this else filter { it.vegFlag() == true }

/** Menu filter chips on a restaurant's page. */
enum class MenuDietFilter { ALL, VEG, NON_VEG }

fun filterMenuItems(
    items: List<ResolvedProduct>,
    diet: MenuDietFilter,
    bestsellerOnly: Boolean
): List<ResolvedProduct> = items.filter { p ->
    val dietOk = when (diet) {
        MenuDietFilter.ALL -> true
        MenuDietFilter.VEG -> p.vegFlag() == true
        MenuDietFilter.NON_VEG -> p.vegFlag() == false
    }
    dietOk && (!bestsellerOnly || p.isFeatured)
}
