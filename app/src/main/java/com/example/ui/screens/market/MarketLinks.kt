package com.example.ui.screens.market

/**
 * Marketplace links that open inside the app:
 *   https://sndmart.in/market/<listing id>   (the link people share on WhatsApp)
 *   https://sndmart.in/market/offers | saved | map | dashboard | compare
 *   sndmart://market/<listing id>            (the website's "Open in app" button)
 * Anything else is not a Marketplace link (null), so the normal order / notification handling runs.
 */
sealed class MarketLink {
    data class Listing(val id: String) : MarketLink()
    object Home : MarketLink()
    object Offers : MarketLink()
    object Saved : MarketLink()
    object Map : MarketLink()
    object Dashboard : MarketLink()

    companion object {
        private val UUID = Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")
        private val HOSTS = setOf("sndmart.in", "www.sndmart.in")

        /** [segments] are the path parts, e.g. ["market", "<id>"] for https://sndmart.in/market/<id>. */
        fun parse(scheme: String?, host: String?, segments: List<String>): MarketLink? {
            val s = scheme?.lowercase()
            val h = host?.lowercase()
            val parts = when {
                s == "sndmart" && h == "market" -> segments
                (s == "https" || s == "http") && h in HOSTS && segments.firstOrNull() == "market" -> segments.drop(1)
                else -> return null
            }
            val first = parts.firstOrNull()?.trim().orEmpty()
            return when {
                first.isEmpty() -> Home
                UUID.matches(first) -> Listing(first.lowercase())
                first == "offers" -> Offers
                first == "saved" -> Saved
                first == "map" -> Map
                first == "dashboard" -> Dashboard
                else -> Home // compare, an old or broken link: the Marketplace home
            }
        }
    }
}
