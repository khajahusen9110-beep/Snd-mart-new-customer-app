package com.example

import com.example.data.model.OperatingSlot
import com.example.data.model.Product
import com.example.data.model.ResolvedProduct
import com.example.data.model.StoreCardInfo
import com.example.data.model.StoreListItem
import com.example.data.model.StoreMenuProduct
import com.example.data.model.StoreVariant
import com.example.data.model.Vendor
import com.example.ui.screens.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

/** The rules behind the redesigned Food and Stores screens (ShopLogic.kt). */
class ShopLogicTest {

  @Test fun day_parts() {
    assertEquals(DayPart.BREAKFAST, DayPart.at(7))
    assertEquals(DayPart.LUNCH, DayPart.at(13))
    assertEquals(DayPart.SNACKS, DayPart.at(17))
    assertEquals(DayPart.DINNER, DayPart.at(20))
    assertEquals(DayPart.LATE, DayPart.at(23))
    assertEquals(DayPart.LATE, DayPart.at(2))
  }

  private fun hotel(id: String, name: String, open: Boolean = true, featured: Boolean = false, tier: String? = null) =
    Vendor(id = id, name = name, isOpen = open, isFeatured = featured, effectivePriceTier = tier)

  @Test fun food_filters_and_sort() {
    val list = listOf(hotel("a", "Zara", featured = true), hotel("b", "Amma", tier = "low_budget"), hotel("c", "Moti", open = false, tier = "low_budget"), hotel("d", "Bindu"))
    val ratings = mapOf("a" to 4.5, "b" to 3.9, "c" to 4.8, "d" to 4.0)
    // nothing on: the list as it came
    assertEquals(listOf("a", "b", "c", "d"), applyFoodFilters(list, FoodFilters(), ratings, emptySet()).map { it.id })
    assertEquals(listOf("a", "b", "d"), applyFoodFilters(list, FoodFilters(openNow = true), ratings, emptySet()).map { it.id })
    assertEquals(listOf("a", "c", "d"), applyFoodFilters(list, FoodFilters(topRated = true), ratings, emptySet()).map { it.id })
    assertEquals(listOf("a"), applyFoodFilters(list, FoodFilters(featured = true), ratings, emptySet()).map { it.id })
    assertEquals(listOf("b", "c"), applyFoodFilters(list, FoodFilters(budget = true), ratings, emptySet()).map { it.id })
    assertEquals(listOf("d"), applyFoodFilters(list, FoodFilters(favourites = true), ratings, setOf("d")).map { it.id })
    // sorting keeps open hotels first: the closed 4.8 one stays last
    assertEquals(listOf("a", "d", "b", "c"), applyFoodFilters(list, FoodFilters(sort = FoodSort.RATING), ratings, emptySet()).map { it.id })
    assertEquals(listOf("b", "d", "a", "c"), applyFoodFilters(list, FoodFilters(sort = FoodSort.NAME), ratings, emptySet()).map { it.id })
    assertEquals(2, FoodFilters(openNow = true, budget = true).count)
  }

  @Test fun price_tier_labels() {
    assertEquals("₹ Budget", priceTierLabel("low_budget"))
    assertEquals("₹₹₹ Premium", priceTierLabel("luxury"))
    assertNull(priceTierLabel(null))
  }

  private fun slot(a: String, b: String) = OperatingSlot(vendorId = "v", startTime = a, endTime = b)

  @Test fun closing_and_opening_times() {
    val day = listOf(slot("07:00:00", "22:00:00"))
    assertEquals(30, minutesUntilClose(day, LocalTime.of(21, 30)))
    assertNull(minutesUntilClose(day, LocalTime.of(23, 0)))
    // overnight hours, both sides of midnight
    val night = listOf(slot("18:00", "02:00"))
    assertEquals(150, minutesUntilClose(night, LocalTime.of(23, 30)))
    assertEquals(60, minutesUntilClose(night, LocalTime.of(1, 0)))
    // two slots: lunch and dinner
    val two = listOf(slot("11:00", "15:00"), slot("19:00", "23:00"))
    assertEquals("Opens 7:00 PM", nextOpenLabel(two, LocalTime.of(16, 0)))
    assertEquals("Opens tomorrow 11:00 AM", nextOpenLabel(two, LocalTime.of(23, 30)))
    assertEquals("11:00 AM – 3:00 PM, 7:00 PM – 11:00 PM", hoursLine(two))
    assertNull(nextOpenLabel(emptyList(), LocalTime.NOON))
    // a hotel with only opening / closing time
    assertEquals(1, effectiveSlots(Vendor(id = "v", openingTime = "08:00", closingTime = "21:00"), emptyList()).size)
    assertEquals(0, effectiveSlots(Vendor(id = "v"), emptyList()).size)
  }

  private fun dish(id: String, price: Double, veg: Boolean?) =
    ResolvedProduct(Product(id = id, name = id, price = price, isVeg = veg), price, null, 10, true)

  @Test fun dish_veg_and_sort() {
    val dishes = listOf(dish("biryani", 220.0, false), dish("dosa", 60.0, true), dish("meals", 120.0, true))
    assertEquals(MenuVegKind.MIXED, menuVegKind(dishes))
    assertEquals(MenuVegKind.PURE_VEG, menuVegKind(dishes.filter { it.isVeg == true }))
    assertEquals(MenuVegKind.UNKNOWN, menuVegKind(listOf(dish("x", 1.0, null))))
    assertEquals(listOf("dosa", "meals"), applyDishControls(dishes, vegOnly = true, sort = DishSort.RECOMMENDED) { true }.map { it.id })
    assertEquals(listOf("dosa", "meals", "biryani"), applyDishControls(dishes, false, DishSort.PRICE_LOW) { true }.map { it.id })
    // a dish that cannot be ordered now stays last even when it is the cheapest
    assertEquals(listOf("meals", "biryani", "dosa"), applyDishControls(dishes, false, DishSort.PRICE_LOW) { it.id != "dosa" }.map { it.id })
    assertEquals(listOf("biryani", "meals", "dosa"), applyDishControls(dishes, false, DishSort.PRICE_HIGH) { true }.map { it.id })
  }

  private fun shop(id: String, km: Double?, open: Boolean = true) = StoreListItem(id, id, null, null, "c", "Grocery", km, open, false)

  @Test fun store_filters_and_sort() {
    val shops = listOf(shop("a", 3.5), shop("b", 0.6), shop("c", 1.2, open = false), shop("d", null))
    val info = mapOf(
      "a" to StoreCardInfo("a", 4.6, 12, true, 199.0),
      "b" to StoreCardInfo("b", 4.9, 2, false, null), // too few reviews: does not count as rated
      "c" to StoreCardInfo("c", 4.2, 5, true, null)
    )
    assertEquals(listOf("a", "b", "d"), applyStoreFilters(shops, StoreFilters(openNow = true), info, emptySet()).map { it.storeId })
    assertEquals(listOf("b", "c"), applyStoreFilters(shops, StoreFilters(nearby = true), info, emptySet()).map { it.storeId })
    assertEquals(listOf("a", "c"), applyStoreFilters(shops, StoreFilters(topRated = true), info, emptySet()).map { it.storeId })
    assertEquals(listOf("a", "c"), applyStoreFilters(shops, StoreFilters(freeDelivery = true), info, emptySet()).map { it.storeId })
    assertEquals(listOf("b", "a", "d", "c"), applyStoreFilters(shops, StoreFilters(sort = StoreSort.NEAREST), info, emptySet()).map { it.storeId })
    assertEquals(listOf("a", "b", "d", "c"), applyStoreFilters(shops, StoreFilters(sort = StoreSort.RATING), info, emptySet()).map { it.storeId })
    assertEquals(listOf("d"), applyStoreFilters(shops, StoreFilters(favourites = true), info, setOf("d")).map { it.storeId })
  }

  private fun product(id: String, price: Double, mrp: Double? = null, available: Boolean = true, variants: List<StoreVariant> = emptyList()) =
    StoreMenuProduct(id, id, null, price, mrp, null, null, null, null, available, variants = variants)

  @Test fun shop_products_sort_offers_and_savings() {
    val list = listOf(product("rice", 60.0, 70.0), product("oil", 150.0), product("sugar", 45.0, 60.0, available = false), product("dal", 90.0, 120.0))
    assertEquals(listOf("rice", "oil", "dal", "sugar"), sortStoreProducts(list, ProductSort.RECOMMENDED, false).map { it.id })
    assertEquals(listOf("rice", "dal", "oil", "sugar"), sortStoreProducts(list, ProductSort.PRICE_LOW, false).map { it.id })
    assertEquals(listOf("oil", "dal", "rice", "sugar"), sortStoreProducts(list, ProductSort.PRICE_HIGH, false).map { it.id })
    assertEquals(listOf("dal", "rice", "oil", "sugar"), sortStoreProducts(list, ProductSort.DISCOUNT, false).map { it.id })
    assertEquals(listOf("rice", "dal", "sugar"), sortStoreProducts(list, ProductSort.RECOMMENDED, true).map { it.id })
    // savings: (70-60)*2 + (120-90)*1; a product with sizes and an unknown product are left out
    val sized = product("cake", 300.0, 400.0, variants = listOf(StoreVariant("v", "1 kg", 300.0, true)))
    assertEquals(50.0, cartSavings(listOf(list[0] to 2, list[3] to 1, list[1] to 3, sized to 1, null to 4)), 0.001)
  }

  @Test fun recent_searches() {
    var l = pushRecent(emptyList(), " Rice ")
    l = pushRecent(l, "oil")
    l = pushRecent(l, "rice")
    assertEquals(listOf("rice", "oil"), l)
    assertEquals(l, pushRecent(l, "a"))
    assertEquals(6, (1..10).fold(emptyList<String>()) { acc, i -> pushRecent(acc, "item $i") }.size)
  }
}
