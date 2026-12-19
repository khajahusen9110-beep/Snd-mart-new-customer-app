package com.example.market

import android.net.Uri
import com.example.ui.screens.market.MarketLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The links people share (https://sndmart.in/market/<id>) and the website's "Open in app" link open the right screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MarketLinksTest {
    private val id = "3f2a9c1e-7b4d-4e8a-9c21-5d6e7f809a1b"

    private fun parse(link: String): MarketLink? = Uri.parse(link).let { MarketLink.parse(it.scheme, it.host, it.pathSegments) }

    @Test fun shared_post_link_opens_the_post() {
        assertEquals(MarketLink.Listing(id), parse("https://sndmart.in/market/$id"))
        assertEquals(MarketLink.Listing(id), parse("https://www.sndmart.in/market/$id?utm_source=whatsapp"))
        assertEquals(MarketLink.Listing(id), parse("https://sndmart.in/market/${id.uppercase()}/"))
    }

    @Test fun open_in_app_button_link_opens_the_post() {
        assertEquals(MarketLink.Listing(id), parse("sndmart://market/$id"))
    }

    @Test fun other_marketplace_pages_open_their_screen() {
        assertEquals(MarketLink.Home, parse("https://sndmart.in/market"))
        assertEquals(MarketLink.Offers, parse("https://sndmart.in/market/offers"))
        assertEquals(MarketLink.Saved, parse("https://sndmart.in/market/saved"))
        assertEquals(MarketLink.Map, parse("https://sndmart.in/market/map"))
        assertEquals(MarketLink.Dashboard, parse("https://sndmart.in/market/dashboard"))
        assertEquals(MarketLink.Home, parse("https://sndmart.in/market/compare?ids=a,b"))
        assertEquals(MarketLink.Home, parse("https://sndmart.in/market/not-a-real-id"))
    }

    @Test fun other_links_are_left_alone() {
        assertNull(parse("sndmart://order/123"))
        assertNull(parse("https://sndmart.in/orders/123"))
        assertNull(parse("https://example.com/market/$id"))
        assertNull(parse("https://sndmart.in.evil.com/market/$id"))
    }
}
