package com.example.deals

import com.example.data.model.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DealsModelsUnitTest {
    @Test fun parsesHome() {
        val raw = """{"enabled":true,"disclosure":"Note text that is long enough","total":3,
          "categories":[{"id":"mobiles","name":"Mobiles","name_kn":null,"icon":"phone","color":"#2563EB","count":2}],
          "stores":[{"id":"s1","name":"Ajio","logo_url":null,"count":3}],
          "featured":[{"id":"a","title":"Big sale","category_id":"mobiles","store_id":"s1","store_name":"Ajio","store_logo":null,"image_url":null,
             "offer_type":"coupon","coupon_code":"SAVE10","original_price":null,"deal_price":null,"percent_off":40.0,"ends_on":"2026-12-31","featured":true}],
          "ending_soon":[],
          "shelves":[{"category_id":"mobiles","name":"Mobiles","deals":[{"id":"b","title":"Phone","category_id":"mobiles","store_name":"Ajio","percent_off":null,"deal_price":999.5,"original_price":1500}]},
                     {"category_id":"beauty","name":"Beauty","deals":[]}]}"""
        val h = DealsJson.home(JSONObject(raw))
        assertTrue(h.enabled)
        assertEquals(0xFF2563EBL, h.categories[0].color)
        assertEquals("SAVE10", h.featured[0].couponCode)
        assertTrue(h.featured[0].isCoupon)
        assertEquals(40, h.featured[0].percentOff)
        assertEquals(1, h.shelves.size) // empty shelf dropped
        assertEquals(999.5, h.shelves[0].deals[0].dealPrice!!, 0.001)
    }

    @Test fun switchedOff() {
        assertFalse(DealsJson.home(JSONObject("""{"enabled":false}""")).enabled)
        assertFalse(DealsJson.home(JSONObject()).enabled)
    }

    @Test fun texts() {
        assertEquals("₹1,29,999", DealText.rupees(129999.0))
        assertEquals("₹486", DealText.rupees(486.0))
        assertNull(DealText.rupees(0.0))
        assertEquals("Ends today", DealText.endsLabel("2026-12-21", "2026-12-21"))
        assertEquals("Ends tomorrow", DealText.endsLabel("2026-12-22", "2026-12-21"))
        assertEquals("3 days left", DealText.endsLabel("2026-12-24", "2026-12-21"))
        assertNull(DealText.endsLabel("2027-01-30", "2026-12-21"))
        assertNull(DealText.endsLabel("2026-12-20", "2026-12-21"))
        val c = DealsSample.featured[0]
        assertEquals("80% OFF", DealText.headline(c))
        assertEquals("₹3,000 OFF", DealText.headline(c.copy(percentOff = null, title = "Up to ₹3,000 off on realme phones")))
        assertEquals("COUPON", DealText.headline(c.copy(percentOff = null, title = "Buy 2 get 2 free")))
    }

    @Test fun badColourFallsBackToPurple() {
        assertEquals(0xFF6236D9L, DealsJson.color("nope"))
        assertEquals(0xFF6236D9L, DealsJson.color(null))
    }
}
