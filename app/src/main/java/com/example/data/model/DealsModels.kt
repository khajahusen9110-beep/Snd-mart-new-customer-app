package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject

// Online Deals: offers from Ajio, Myntra, Amazon and other online stores. Sndmart earns a commission on each sale
// made through these links; the customer pays the store's own price. The server (aff_* functions) sends only deals
// that a City Admin approved and that are still valid; the store link itself is built at the moment of the tap.

data class DealCategory(val id: String, val name: String, val nameKn: String?, val icon: String, val color: Long, val count: Int, val imageUrl: String? = null)

data class DealStore(val id: String, val name: String, val logoUrl: String?, val count: Int, val coverUrl: String? = null)

data class DealCard(
    val id: String,
    val title: String,
    val categoryId: String,
    val storeId: String?,
    val storeName: String,
    val storeLogo: String?,
    val imageUrl: String?,
    val isCoupon: Boolean,
    val couponCode: String?,
    val originalPrice: Double?,
    val dealPrice: Double?,
    val percentOff: Int?,
    /** yyyy-MM-dd, the last day the deal is valid */
    val endsOn: String?,
    val featured: Boolean,
    /** The store's cover photo and the category photo, set in City Admin (the network sends no product photos). */
    val storeCover: String? = null,
    val categoryImage: String? = null,
) {
    /** The deal's own photo (a product shot, shown whole) or else a scene photo (store cover, then category), shown full-bleed. */
    val productPhoto: String? get() = imageUrl
    val scenePhoto: String? get() = if (imageUrl != null) null else storeCover ?: categoryImage
}

data class DealShelf(val categoryId: String, val name: String, val deals: List<DealCard>)

data class DealsHome(
    val enabled: Boolean,
    val disclosure: String,
    val total: Int,
    val categories: List<DealCategory>,
    val stores: List<DealStore>,
    val featured: List<DealCard>,
    val endingSoon: List<DealCard>,
    val shelves: List<DealShelf>,
)

data class DealDetail(val card: DealCard, val description: String?, val terms: String?, val disclosure: String, val similar: List<DealCard>)

data class DealsPage(val total: Int, val deals: List<DealCard>)

enum class DealSort(val key: String, val label: String) {
    TOP("top", "Popular"), DISCOUNT("discount", "Biggest discount"), PRICE_LOW("price_low", "Price: low to high"),
    PRICE_HIGH("price_high", "Price: high to low"), ENDING("ending", "Ending soon"), NEW("new", "Newest")
}

object DealsJson {
    const val DEFAULT_DISCLOSURE = "Sndmart earns a small commission when you buy through these links. Your price stays the same."

    private fun JSONObject.str(k: String): String? = if (!has(k) || isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
    private fun JSONObject.dbl(k: String): Double? = if (!has(k) || isNull(k)) null else optDouble(k).takeIf { !it.isNaN() }

    /** "#2563EB" -> 0xFF2563EB; anything odd -> Sndmart purple. */
    fun color(hex: String?): Long = try {
        val h = hex?.trim()?.removePrefix("#").orEmpty()
        if (h.length == 6) (0xFF000000L or h.toLong(16)) else 0xFF6236D9L
    } catch (_: Exception) { 0xFF6236D9L }

    fun card(o: JSONObject): DealCard = DealCard(
        id = o.optString("id"),
        title = o.optString("title"),
        categoryId = o.str("category_id") ?: "other",
        storeId = o.str("store_id"),
        storeName = o.str("store_name") ?: "Online store",
        storeLogo = o.str("store_logo"),
        imageUrl = o.str("image_url"),
        isCoupon = o.str("offer_type") == "coupon" || o.str("coupon_code") != null,
        couponCode = o.str("coupon_code"),
        originalPrice = o.dbl("original_price"),
        dealPrice = o.dbl("deal_price"),
        percentOff = o.dbl("percent_off")?.toInt()?.takeIf { it in 1..99 },
        endsOn = o.str("ends_on")?.take(10),
        featured = o.optBoolean("featured", false),
        storeCover = o.str("store_cover"),
        categoryImage = o.str("category_image"),
    )

    private fun cards(a: JSONArray?): List<DealCard> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::card) }.filter { it.id.isNotBlank() }

    fun home(o: JSONObject): DealsHome {
        if (!o.optBoolean("enabled", false)) return DealsHome(false, DEFAULT_DISCLOSURE, 0, emptyList(), emptyList(), emptyList(), emptyList(), emptyList())
        val cats = o.optJSONArray("categories") ?: JSONArray()
        val stores = o.optJSONArray("stores") ?: JSONArray()
        val shelves = o.optJSONArray("shelves") ?: JSONArray()
        return DealsHome(
            enabled = true,
            disclosure = o.str("disclosure") ?: DEFAULT_DISCLOSURE,
            total = o.optInt("total", 0),
            categories = (0 until cats.length()).mapNotNull { i ->
                cats.optJSONObject(i)?.let { c -> DealCategory(c.optString("id"), c.optString("name"), c.str("name_kn"), c.str("icon") ?: "tag", color(c.str("color")), c.optInt("count", 0), c.str("image_url")) }
            },
            stores = (0 until stores.length()).mapNotNull { i ->
                stores.optJSONObject(i)?.let { s -> DealStore(s.optString("id"), s.optString("name"), s.str("logo_url"), s.optInt("count", 0), s.str("cover_url")) }
            },
            featured = cards(o.optJSONArray("featured")),
            endingSoon = cards(o.optJSONArray("ending_soon")),
            shelves = (0 until shelves.length()).mapNotNull { i ->
                shelves.optJSONObject(i)?.let { s -> DealShelf(s.optString("category_id"), s.optString("name"), cards(s.optJSONArray("deals"))) }
            }.filter { it.deals.isNotEmpty() },
        )
    }

    fun page(o: JSONObject) = DealsPage(o.optInt("total", 0), cards(o.optJSONArray("deals")))

    fun detail(o: JSONObject) = DealDetail(card(o), o.str("description"), o.str("terms"), o.str("disclosure") ?: DEFAULT_DISCLOSURE, cards(o.optJSONArray("similar")))
}

/** Unsplash photos come in any size we ask for; uploads from City Admin are already small. */
fun dealPhotoSized(url: String?, width: Int): String? =
    if (url == null) null else if (url.startsWith("https://images.unsplash.com/")) url + (if ('?' in url) "&" else "?") + "w=$width&q=75&auto=format&fit=crop" else url

/** Words shown on a card: "₹1,299", "Ends today", "3 days left". */
object DealText {
    fun rupees(v: Double?): String? {
        if (v == null || v <= 0) return null
        // Indian grouping (1,29,999) by hand, so it looks the same on every phone
        val whole = kotlin.math.floor(v).toLong()
        val paise = kotlin.math.round((v - whole) * 100).toInt()
        val digits = whole.toString()
        val grouped = if (digits.length <= 3) digits else {
            val head = digits.dropLast(3)
            head.reversed().chunked(2).joinToString(",").reversed() + "," + digits.takeLast(3)
        }
        return "₹" + grouped + if (paise > 0) "." + paise.toString().padStart(2, '0') else ""
    }

    /** null when there is no end date or it is more than a week away. */
    fun endsLabel(endsOn: String?, todayIst: String = todayIst()): String? {
        if (endsOn == null) return null
        return try {
            val f = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata") }
            val days = ((f.parse(endsOn)!!.time - f.parse(todayIst)!!.time) / 86_400_000L).toInt()
            when {
                days < 0 -> null
                days == 0 -> "Ends today"
                days == 1 -> "Ends tomorrow"
                days <= 7 -> "$days days left"
                else -> null
            }
        } catch (_: Exception) { null }
    }

    fun todayIst(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        .apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata") }.format(java.util.Date())

    /** The big line on a card that has no product photo: "60% OFF", "₹500 OFF" or "DEAL". */
    fun headline(d: DealCard): String {
        d.percentOff?.let { return "$it% OFF" }
        Regex("""(?:₹|rs\.?\s?)\s?([\d,]{2,7})\s*off""", RegexOption.IGNORE_CASE).find(d.title)?.let { return "₹${it.groupValues[1]} OFF" }
        Regex("""(\d{1,2})\s?%""").find(d.title)?.let { return "${it.groupValues[1]}% OFF" }
        return if (d.isCoupon) "COUPON" else "DEAL"
    }
}
