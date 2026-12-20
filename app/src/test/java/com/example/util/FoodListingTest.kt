package com.example.util

import com.example.data.model.Product
import com.example.data.model.ResolvedProduct
import com.example.data.model.Vendor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodListingTest {

    private fun v(id: String, name: String = id, tier: String? = null) =
        Vendor(id = id, name = name, effectivePriceTier = tier)

    private fun dish(id: String, isVeg: Boolean? = null, foodType: String? = null, featured: Boolean = false) =
        ResolvedProduct(
            baseProduct = Product(id = id, name = id, isVeg = isVeg, foodType = foodType, isFeatured = featured),
            effectivePrice = 100.0,
            effectiveMrp = null,
            effectiveStock = 10,
            effectiveIsAvailable = true
        )

    private val hotels = listOf(v("a", "Alpha", "luxury"), v("b", "Bravo", "low_budget"), v("c", "Charlie", "medium"))
    private val ratings = mapOf("a" to 4.5, "b" to 3.9, "c" to 4.1)
    private val distances = mapOf("a" to 5.0, "c" to 1.2)
    private val open = setOf("a", "b", "c")

    private fun run(filters: FoodListFilters, openIds: Set<String> = open, favs: Set<String> = emptySet()) =
        applyFoodListFilters(hotels, filters, ratings, distances, favs) { it.id in openIds }.map { it.id }

    @Test
    fun relevance_keepsTheGivenOrder() {
        assertEquals(listOf("a", "b", "c"), run(FoodListFilters()))
        assertFalse(FoodListFilters().isActive)
    }

    @Test
    fun ratingFourPlus_dropsLowerRatedRestaurants() {
        assertEquals(listOf("a", "c"), run(FoodListFilters(ratingFourPlus = true)))
    }

    @Test
    fun openNow_and_nearby_filters() {
        assertEquals(listOf("a", "c"), run(FoodListFilters(openNow = true), openIds = setOf("a", "c")))
        // b has no distance (unknown) and a is 5 km away: only c is nearby.
        assertEquals(listOf("c"), run(FoodListFilters(nearby = true)))
    }

    @Test
    fun favouritesOnly_keepsHeartedRestaurants() {
        assertEquals(listOf("b"), run(FoodListFilters(favouritesOnly = true), favs = setOf("b")))
    }

    @Test
    fun sorts_putClosedRestaurantsLast() {
        assertEquals(listOf("a", "c", "b"), run(FoodListFilters(sort = FoodListSort.RATING)))
        assertEquals(listOf("c", "a", "b"), run(FoodListFilters(sort = FoodListSort.DISTANCE)))
        assertEquals(listOf("b", "c", "a"), run(FoodListFilters(sort = FoodListSort.COST_LOW)))
        assertEquals(listOf("a", "c", "b"), run(FoodListFilters(sort = FoodListSort.COST_HIGH)))
        // a closed: it drops below the open ones even though it is rated highest.
        assertEquals(listOf("c", "b", "a"), run(FoodListFilters(sort = FoodListSort.RATING), openIds = setOf("b", "c")))
    }

    @Test
    fun activeCount_countsEveryChip() {
        val f = FoodListFilters(sort = FoodListSort.RATING, openNow = true, ratingFourPlus = true)
        assertTrue(f.isActive)
        assertEquals(3, f.activeCount)
    }

    @Test
    fun distance_eta_and_labels() {
        // Bengaluru MG Road to Indiranagar is roughly 4 km.
        val km = haversineKm(12.9756, 77.6050, 12.9784, 77.6408)
        assertTrue(km in 3.5..4.5)
        assertEquals("1.2 km", distanceLabel(1.23))
        assertEquals("450 m", distanceLabel(0.45))
        assertEquals("20-25 min", deliveryEtaLabel(1.0))
        assertEquals("30-35 min", deliveryEtaLabel(4.0))
        assertNull(deliveryEtaLabel(null))
        assertEquals("₹₹ · Mid-range", priceTierLabel("medium"))
        assertNull(priceTierLabel(null))
    }

    @Test
    fun hotelDistances_skipHotelsWithoutCoordinates() {
        val list = listOf(
            Vendor(id = "x", latitude = 12.97, longitude = 77.60),
            Vendor(id = "y", latitude = null, longitude = 77.6),
            Vendor(id = "z", latitude = 0.0, longitude = 0.0)
        )
        val d = hotelDistancesKm(list, 12.97, 77.60)
        assertEquals(setOf("x"), d.keys)
        assertTrue(hotelDistancesKm(list, null, null).isEmpty())
    }

    @Test
    fun vegFlag_readsIsVegThenFoodType() {
        assertEquals(true, dish("1", isVeg = true).vegFlag())
        assertEquals(false, dish("2", isVeg = false, foodType = "veg").vegFlag())
        assertEquals(false, dish("3", foodType = "Non-Veg").vegFlag())
        assertEquals(true, dish("4", foodType = "veg").vegFlag())
        assertNull(dish("5").vegFlag())
    }

    @Test
    fun vegOnly_and_menuFilters() {
        val items = listOf(dish("v", isVeg = true, featured = true), dish("n", isVeg = false), dish("u"))
        assertEquals(listOf("v"), items.vegOnly(true).map { it.id })
        assertEquals(3, items.vegOnly(false).size)
        assertEquals(listOf("n"), filterMenuItems(items, MenuDietFilter.NON_VEG, false).map { it.id })
        assertEquals(listOf("v"), filterMenuItems(items, MenuDietFilter.ALL, true).map { it.id })
        assertEquals(3, filterMenuItems(items, MenuDietFilter.ALL, false).size)
    }

    @Test
    fun offerMilestones_fireOnlyWhenCrossingUpwards() {
        val m = listOf(
            OfferMilestone("free", 199.0, "Free delivery unlocked!", ""),
            OfferMilestone("coupon", 299.0, "50% OFF unlocked!", "")
        )
        assertEquals(listOf("free"), newlyReachedMilestones(150.0, 220.0, m).map { it.key })
        assertEquals(listOf("free", "coupon"), newlyReachedMilestones(100.0, 300.0, m).map { it.key })
        assertTrue(newlyReachedMilestones(220.0, 250.0, m).isEmpty())
        assertTrue(newlyReachedMilestones(320.0, 150.0, m).isEmpty())
        assertEquals(listOf("coupon"), newlyReachedMilestones(298.0, 299.0, m).map { it.key })
    }

    @Test
    fun synthesizedChime_isShortAndNotClipped() {
        val pcm = FoodSounds.synthesize(listOf(FoodSounds.Tone(880.0, 0.0, 0.2), FoodSounds.Tone(1320.0, 0.1, 0.3)))
        // about 0.42 s at 44.1 kHz
        assertTrue(pcm.size in 17000..20000)
        val peak = pcm.maxOf { kotlin.math.abs(it.toInt()) }
        assertTrue(peak in 10000..Short.MAX_VALUE.toInt())
        assertTrue(FoodSounds.synthesize(emptyList()).isEmpty())
    }
}
