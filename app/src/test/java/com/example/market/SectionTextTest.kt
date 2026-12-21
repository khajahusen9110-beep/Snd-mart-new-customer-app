package com.example.market

import com.example.data.repository.MarketListing
import com.example.ui.screens.market.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionTextTest {
  private fun post(attrs: Map<String, String>, condition: String? = null) = MarketListing(
    id = "x", title = "t", price = 1.0, period = "once", condition = condition, locality = null, categoryName = "c",
    sellerName = null, sellerVerified = false, distanceKm = null, coverUrl = null, hasVideo = false, badges = emptyList(),
    needsConfirmation = false, attrs = attrs,
  )

  @Test fun ago() {
    val now = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
      .parse("2026-12-21T12:00:00")!!.time
    assertEquals("Just now", postedAgo("2026-12-21T11:59:30.123+00:00", now))
    assertEquals("40 min ago", postedAgo("2026-12-21T11:20:00+00:00", now))
    assertEquals("3 h ago", postedAgo("2026-12-21 09:00:00+00", now))
    assertEquals("1 day ago", postedAgo("2026-12-20T10:00:00Z", now))
    assertEquals("5 days ago", postedAgo("2026-12-16T12:00:00Z", now))
    assertEquals("", postedAgo(null, now))
    assertEquals("", postedAgo("bad", now))
  }

  @Test fun bike_and_phone_facts() {
    assertEquals("2019 · 25,000 km · 1st owner", itemFacts(post(mapOf("year" to "2019", "km_driven" to "25000", "owners" to "1st owner", "brand" to "Hero"))))
    assertEquals("Samsung · 128 GB · Like new", itemFacts(post(mapOf("brand" to "Samsung", "storage" to "128 GB"), "like_new")))
    assertEquals("Gear cycle", itemFacts(post(mapOf("item_type" to "Gear cycle"))))
    assertNull(itemFacts(post(emptyMap())))
  }

  @Test fun property_facts() {
    assertEquals("2 BHK · 850 sq ft · Semi-furnished", propertyFacts(post(mapOf("bhk" to "2 BHK", "area_sqft" to "850", "furnishing" to "Semi-furnished", "rent_to" to "Family"))))
    assertEquals("2 BHK · Family", propertyFacts(post(mapOf("bhk" to "2 BHK", "furnishing" to "Unfurnished", "rent_to" to "Family"))))
    assertEquals("Residential plot · 1,200 sq ft", propertyFacts(post(mapOf("plot_type" to "Residential plot", "area" to "1200", "area_unit" to "Sq ft"))))
    assertEquals("Boys · 2 sharing · Food included", propertyFacts(post(mapOf("for_whom" to "Boys", "sharing" to "2 sharing", "food_included" to "Yes"))))
  }

  @Test fun quick_chips_add_and_remove_only_their_part() {
    val chips = propertyQuickChips("rent_house")
    val under = chips.first { it.label == "Under ₹8,000" }
    val owner = chips.first { it.label == "Owner only" }
    var f = MarketFilter()
    f = under.toggle(f); f = owner.toggle(f)
    assertEquals(8_000.0, f.maxPrice)
    assertEquals(setOf("Owner"), f.attrs["poster_type"])
    assertTrue(under.isOn(f) && owner.isOn(f))
    f = owner.toggle(f)
    assertFalse(owner.isOn(f))
    assertTrue(under.isOn(f))
    assertFalse(f.attrs.containsKey("poster_type"))
    assertTrue(propertyQuickChips(null).isEmpty())
  }

  @Test fun labels() {
    assertEquals("Bikes", secondHandLabel("veh_two", "Bikes & Scooters"))
    assertEquals("Something new", secondHandLabel("new_slug", "Something new"))
    assertEquals("Buy house", propertyLabel("sale_house", "Houses & Flats (Sale)"))
    assertEquals("Sell an item", postButtonText("item"))
    assertEquals("Post a property", postButtonText("property"))
  }

  @Test fun lakh_prices() {
    assertEquals("₹28 lakh", lakhPrice(2_800_000.0, "once"))
    assertEquals("₹3.95 lakh", lakhPrice(395_000.0, "once"))
    assertEquals("₹1.2 crore", lakhPrice(12_000_000.0, "once"))
    assertNull(lakhPrice(95_000.0, "once"))
    assertNull(lakhPrice(150_000.0, "month"))
  }
}
