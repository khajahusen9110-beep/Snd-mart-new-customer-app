package com.example.market

import com.example.data.repository.MarketListing
import com.example.data.repository.MarketRepository
import com.example.ui.screens.market.*
import org.junit.Assert.*
import org.junit.Test

/** Plain rules behind the launch features (filters, jobs, renew, trust words). No screen, no server. */
class MarketLaunchTest {

    @Test fun emptyFilterSendsTheOldCall() {
        val f = MarketFilter()
        assertEquals(0, f.activeCount)
        assertTrue(f.toArgs().isEmpty)
        assertEquals("nearest", f.serverSort(haveLocation = true))
        assertEquals("newest", f.serverSort(haveLocation = false))
    }

    @Test fun filterCountsAndArgs() {
        val f = MarketFilter(maxPrice = 6000.0, attrs = mapOf("bhk" to setOf("1 BHK", "2 BHK"), "furnishing" to emptySet()), sellerType = "owner", radiusKm = 5.0, sort = "price_low")
        // price, posted by, distance, sort, one detail with a value
        assertEquals(5, f.activeCount)
        val a = f.toArgs()
        assertFalse(a.isEmpty)
        assertEquals(6000.0, a.maxPrice!!, 0.0)
        assertEquals(setOf("bhk"), a.attrs.keys) // empty picks are not sent
        assertEquals("owner", a.sellerType)
        assertEquals("price_low", f.serverSort(true))
    }

    @Test fun distanceAndSortAloneNeedNoNewServer() {
        // radius and order are old arguments, so they work before the launch SQL
        assertTrue(MarketFilter(radiusKm = 3.0, sort = "newest").toArgs().isEmpty)
    }

    @Test fun pricePresetsFitTheKind() {
        assertTrue(pricePresets("job", false).first().first.contains("10,000"))
        assertTrue(pricePresets("property", true).first().first.contains("lakh"))
        assertTrue(pricePresets("property", false).first().first.contains("3,000"))
        // every preset is a real range
        listOf("job", "item", "property").forEach { k ->
            pricePresets(k, false).forEach { (_, r) -> assertTrue(r.first != null || r.second != null) }
        }
    }

    @Test fun onlyShortChoicesBecomeFilters() {
        val fields = listOf(
            MarketRepository.MarketField("employer_name", "Employer", "text", emptyList(), true),
            MarketRepository.MarketField("bhk", "BHK", "select", listOf("1 BHK", "2 BHK", "3 BHK"), true),
            MarketRepository.MarketField("area_sqft", "Area", "number", emptyList(), false),
            MarketRepository.MarketField("food_included", "Food included", "yesno", emptyList(), false),
            MarketRepository.MarketField("trade", "Trade", "select", (1..14).map { "T$it" }, false),
        )
        assertEquals(listOf("bhk", "food_included"), filterableFields(fields).map { it.key })
    }

    @Test fun trustWordsArePlain() {
        val base = MarketListing("x", "t", 1.0, "once", null, null, "c", null, false, null, null, false, emptyList(), false)
        assertEquals("New seller", trustTemperature(base).label)
        assertEquals("Ask first", trustTemperature(base.copy(needsConfirmation = true)).label)
        val checked = trustTemperature(base.copy(badges = listOf("phone_verified", "selfie_verified", "sndmart_checked", "documents_checked")))
        assertEquals("Very trusted", checked.label)
        assertFalse(checked.label.contains("°"))
        assertTrue(trustReasons(checked).all { it.startsWith("✓") })
        assertTrue(trustReasons(trustTemperature(base)).single().contains("new"))
    }

    @Test fun endsSoonOnlyForLivePostsInTheLastDays() {
        val now = java.time.Instant.parse("2026-12-19T06:00:00Z")
        assertEquals("Ends tomorrow. Renew it to keep it.", endsSoonText("2026-12-20T12:00:00Z", "live", now))
        assertEquals("Ends in 2 days. Renew it to keep it.", endsSoonText("2026-12-21T12:00:00+00:00", "live", now))
        assertNull(endsSoonText("2026-12-30T12:00:00Z", "live", now))
        assertNull(endsSoonText("2026-12-20T12:00:00Z", "expired", now))
        assertNull(endsSoonText(null, "live", now))
        assertNull(endsSoonText("not a date", "live", now))
    }

    @Test fun reviewTimeWords() {
        assertEquals("1 hour", reviewTimeText(1))
        assertEquals("6 hours", reviewTimeText(6))
        assertEquals("1 day", reviewTimeText(24))
        assertEquals("2 days", reviewTimeText(48))
        assertEquals("30 hours", reviewTimeText(30))
    }

    @Test fun applicationWords() {
        assertEquals("New", applicationStatusText("applied", employerSide = true).first)
        assertEquals("Applied", applicationStatusText("applied", employerSide = false).first)
        assertEquals("Shortlisted", applicationStatusText("shortlisted", employerSide = false).first)
        assertEquals("Not selected", applicationStatusText("rejected", employerSide = false).first)
    }

    @Test fun phoneDigitsDropTheCountryCode() {
        assertEquals("9900000001", phoneDigits("+91 99000 00001"))
        assertEquals("9900000001", phoneDigits("919900000001"))
        assertEquals("9900000001", phoneDigits("9900000001"))
    }

    @Test fun sellerWords() {
        assertEquals("Broker", sellerTypeLabel("broker"))
        assertEquals("Person", sellerTypeLabel(null))
        assertEquals("Member since Dec 2026", memberSince("2026-12-01T10:00:00+00:00"))
        assertNull(memberSince(null))
    }

    @Test fun distanceWords() {
        assertEquals("Under 1 km", distanceText(0.4))
        assertEquals("2.3 km", distanceText(2.34))
        assertEquals("12 km", distanceText(12.4))
        // Sindhanur bus stand to Gandhi Circle is about 1-2 km; the formula should agree with a known pair of points
        val d = distanceKm(15.77, 76.76, 15.78, 76.77)
        assertTrue(d in 1.4..1.7)
    }
}
