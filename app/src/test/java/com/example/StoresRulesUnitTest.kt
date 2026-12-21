package com.example

import com.example.data.model.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Stores v2 rules: opening-time text, closed-shop ordering, delivery time, filters, free delivery, searches, server answers. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StoresRulesUnitTest {
    // 20 Dec 2026, 10:00 PM India time (16:30 UTC)
    private val now = parseIsoMs("2026-12-20T16:30:00+00:00")!!

    @Test fun parsesServerTimes() {
        assertEquals(parseIsoMs("2026-12-21T01:30:00Z"), parseIsoMs("2026-12-21T01:30:00.123456+00:00"))
        assertNull(parseIsoMs(null)); assertNull(parseIsoMs("not a time"))
    }

    @Test fun opensLabel_todayTomorrowUsualAndUnknown() {
        assertEquals("Opens tomorrow at 7 AM", opensLabel(StoreOpenInfo("closed", "2026-12-21T01:30:00+00:00", false), now))
        assertEquals("Usually opens tomorrow at 7:30 AM", opensLabel(StoreOpenInfo("closed", "2026-12-21T02:00:00+00:00", true), now))
        assertEquals("Opens at 11 PM", opensLabel(StoreOpenInfo("closed", "2026-12-20T17:30:00+00:00", false), now))
        assertTrue(opensLabel(StoreOpenInfo("closed", "2026-12-23T01:30:00+00:00", false), now)!!.startsWith("Opens Wed at 7 AM"))
        assertNull(opensLabel(StoreOpenInfo("closed", null, false), now))
        assertNull(opensLabel(StoreOpenInfo("open", null, false), now))
        assertEquals("Shops are closed in your city right now", opensLabel(StoreOpenInfo("city_closed", null, false), now))
    }

    @Test fun closedShopOrdersForLaterOnlyWithScheduledDelivery() {
        val cfg = StoreDeliveryCfg(true, 0.0, true, 0.0, 8, 21, 120, 120, 2)
        val closed = StoreOpenInfo("closed", "2026-12-21T01:30:00+00:00", false)
        assertTrue(canOrderWhileClosed(cfg, closed, now))
        assertEquals("Tomorrow, 8 AM - 10 AM", scheduledHint(cfg, closed, now))
        assertFalse(canOrderWhileClosed(cfg.copy(scheduledEnabled = false), closed, now))
        assertNull(scheduledHint(cfg.copy(scheduledEnabled = false), closed, now))
        assertFalse(canOrderWhileClosed(cfg, StoreOpenInfo("city_closed", null, false), now))
        assertFalse(canOrderWhileClosed(null, closed, now))
        // the shop opens at 11 AM: the first window starts after it opens
        assertEquals("Tomorrow, 12 PM - 2 PM", scheduledHint(cfg, StoreOpenInfo("closed", "2026-12-21T05:30:00+00:00", false), now))
    }

    @Test fun etaWindowFromPackingAndDistance() {
        assertEquals("25-35 min", storeEtaLabel(10, 2.0))
        assertEquals("15-25 min", storeEtaLabel(null, 0.0))
        assertNull(storeEtaLabel(10, null))
        assertEquals("120-130 min", storeEtaLabel(500, 100.0))
    }

    private fun shop(id: String, open: Boolean, km: Double?) = StoreListItem(id, "Shop $id", null, null, "c", "Kirana", km, open, false)

    @Test fun filtersCombineAndNearestReorders() {
        val list = listOf(shop("a", true, 3.0), shop("b", false, 1.0), shop("c", true, 0.5))
        val info = mapOf(
            "a" to StoreCardInfo("a", 4.5, 10, true, 199.0),
            "b" to StoreCardInfo("b", 4.8, 2, false, null),
            "c" to StoreCardInfo("c", 3.9, 30, false, null)
        )
        assertEquals(listOf("a", "c"), applyShopFilters(list, info, setOf(ShopFilter.OPEN_NOW), emptySet()).map { it.storeId })
        assertEquals(listOf("a"), applyShopFilters(list, info, setOf(ShopFilter.FREE_DELIVERY), emptySet()).map { it.storeId })
        // "b" has too few ratings to count as 4★
        assertEquals(listOf("a"), applyShopFilters(list, info, setOf(ShopFilter.RATED_4), emptySet()).map { it.storeId })
        assertEquals(listOf("c", "b", "a"), applyShopFilters(list, info, setOf(ShopFilter.NEAREST), emptySet()).map { it.storeId })
        assertEquals(listOf("b"), applyShopFilters(list, info, setOf(ShopFilter.FAVOURITES), setOf("b")).map { it.storeId })
        assertEquals(3, applyShopFilters(list, info, emptySet(), emptySet()).size)
    }

    @Test fun freeDeliveryAndRecentSearches() {
        assertEquals(40.0, freeDeliveryLeft(159.0, 199.0)!!, 0.001)
        assertNull(freeDeliveryLeft(199.0, 199.0)); assertNull(freeDeliveryLeft(10.0, null)); assertNull(freeDeliveryLeft(10.0, 0.0))
        assertEquals(listOf("Milk", "atta"), addRecentSearch(listOf("atta", "milk"), "Milk"))
        assertEquals(listOf("x"), addRecentSearch(listOf("x"), " a "))
        assertEquals(8, addRecentSearch((1..8).map { "item$it" }, "new").size)
    }

    @Test fun shopAndProductMatching() {
        val list = listOf(shop("a", true, 1.0).copy(name = "Sri Balaji Kirana"), shop("b", true, 1.0).copy(name = "Fresh Veg", categoryName = "Sabzi"))
        assertEquals(listOf("a"), matchShops(list, "balaji").map { it.storeId })
        assertEquals(listOf("b"), matchShops(list, "sabzi").map { it.storeId })
        assertTrue(matchShops(list, "b").isEmpty())
        val p = StoreMenuProduct("p", "Toor Dal", null, 120.0, null, "1 kg", null, null, null, true, nameKn = "ತೊಗರಿ ಬೇಳೆ", brand = "Tata")
        assertTrue(productMatches(p, "dal")); assertTrue(productMatches(p, "ತೊಗರಿ")); assertTrue(productMatches(p, "tata")); assertFalse(productMatches(p, "rice"))
    }

    @Test fun missingItemChoiceGoesFirstInTheNote() {
        assertEquals("If an item is not available: please call me", noteWithMissingChoice(" ", MissingItemChoice.CALL))
        assertEquals("If an item is not available: remove it from the order\nRing the bell", noteWithMissingChoice("Ring the bell", MissingItemChoice.REMOVE))
        assertNull(noteWithMissingChoice(null, null))
    }

    @Test fun readsV2ServerAnswers() {
        val info = StoreCardInfo.mapFrom(JSONArray("""[{"store_id":"s1","avg_rating":null,"review_count":0,"free_delivery":false,"free_over":null,"verified":true,"prep_minutes":15,
            "open_state":"closed","opens_at":"2026-12-21T01:30:00+00:00","opens_usual":true,"top_products":[{"id":"p1","name":"Sugar","image_url":"x.jpg","price":45}]}]"""))["s1"]!!
        assertTrue(info.verified); assertEquals(15, info.prepMinutes); assertTrue(info.open.usual); assertEquals(1, info.topProducts.size)
        // an older server sends none of these: no tick, nothing invented
        val old = StoreCardInfo.mapFrom(JSONArray("""[{"store_id":"s2","review_count":0,"free_delivery":false}]"""))["s2"]!!
        assertFalse(old.verified); assertNull(old.prepMinutes); assertNull(old.open.state); assertTrue(old.topProducts.isEmpty())

        val menu = StoreMenu.from(JSONObject("""{"store":{"id":"s1","name":"Shop","is_open":false,"is_verified":true,"open_state":"city_closed"},"categories":[],
            "products":[{"id":"p","name":"Dal","price":100,"name_kn":"ಬೇಳೆ","brand":"Tata","description":"Good","is_available":false}]}"""))
        assertTrue(menu.isVerified); assertTrue(menu.open.cityClosed)
        assertEquals("ಬೇಳೆ", menu.products[0].nameKn); assertEquals("Tata", menu.products[0].brand); assertEquals("Good", menu.products[0].description)

        val items = StoreQuickItem.listFrom(JSONArray("""[{"product_id":"p","name":"Sugar","image_url":null,"price":45,"mrp":50,"unit":"1 kg","store_id":"s","store_name":"Shop","is_open":false,"needs_choice":false,"min_order_qty":2}]"""))
        assertEquals(10, items[0].discountPercent); assertFalse(items[0].isOpen); assertEquals(2, items[0].minOrderQty); assertNull(items[0].imageUrl)
    }
}
