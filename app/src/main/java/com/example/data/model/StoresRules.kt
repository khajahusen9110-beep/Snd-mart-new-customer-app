package com.example.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

// Small pure rules of the Stores screens (opening-time text, delivery time, shop filters, free-delivery progress,
// recent searches). Kept apart from the UI so unit tests can check them. Same rules as the website's lib/storesRules.ts.

private val IST: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

/** Parses the server's ISO time ("2026-12-21T01:30:00+00:00", with or without fractions); null when it can't. */
fun parseIsoMs(iso: String?): Long? {
    if (iso.isNullOrBlank()) return null
    val clean = iso.trim().replace(Regex("\\.\\d+"), "").replace(Regex("Z$"), "+00:00").replace(Regex("([+-]\\d{2}):(\\d{2})$"), "$1$2")
    return runCatching { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US).parse(clean)?.time }.getOrNull()
}

private fun clockText(ms: Long): String {
    val c = Calendar.getInstance(IST).apply { timeInMillis = ms }
    val h = c.get(Calendar.HOUR_OF_DAY); val m = c.get(Calendar.MINUTE)
    return "${if (h % 12 == 0) 12 else h % 12}${if (m != 0) ":%02d".format(m) else ""} ${if (h < 12) "AM" else "PM"}"
}

private fun dayIndex(ms: Long): Long = (ms + IST.getOffset(ms)) / 86_400_000L

/** "Opens at 7 AM", "Opens tomorrow at 7 AM", "Opens Mon at 7 AM", "Usually opens at 7 AM"; null when the time is not known. */
fun opensLabel(info: StoreOpenInfo, nowMs: Long = System.currentTimeMillis()): String? {
    if (info.cityClosed) return "Shops are closed in your city right now"
    if (info.state != "closed") return null
    val at = parseIsoMs(info.opensAtIso) ?: return null
    val days = dayIndex(at) - dayIndex(nowMs)
    val time = clockText(at)
    val day = when (days) {
        0L -> "at $time"
        1L -> "tomorrow at $time"
        else -> SimpleDateFormat("EEE", Locale.ENGLISH).apply { timeZone = IST }.format(java.util.Date(at)) + " at $time"
    }
    return (if (info.usual) "Usually opens " else "Opens ") + day
}

/** The first delivery window a closed shop can take now ("Tomorrow, 8 AM - 10 AM"), or null when scheduled delivery is off. */
fun scheduledHint(cfg: StoreDeliveryCfg?, info: StoreOpenInfo, nowMs: Long = System.currentTimeMillis()): String? {
    if (!canOrderWhileClosed(cfg, info, nowMs)) return null
    val opensAt = parseIsoMs(info.opensAtIso)
    val days = buildStoreSlots(cfg!!, nowMs)
    for (d in days) for (s in d.slots) {
        val start = parseIsoMs(s.startIso) ?: continue
        if (opensAt == null || start >= opensAt) return "${d.label}, ${s.label}"
    }
    return null
}

/** A closed shop still takes orders for later when the city has Scheduled delivery on and the city is not closed. */
fun canOrderWhileClosed(cfg: StoreDeliveryCfg?, info: StoreOpenInfo, nowMs: Long = System.currentTimeMillis()): Boolean =
    cfg != null && cfg.scheduledEnabled && !info.cityClosed && buildStoreSlots(cfg, nowMs).isNotEmpty()

/** Rough delivery time: packing minutes + about 4 min per km + 6 min to pick up, as a 10-minute window ("25-35 min"). */
fun storeEtaLabel(prepMinutes: Int?, km: Double?): String? {
    if (km == null || km.isNaN() || km < 0) return null
    val total = (prepMinutes ?: 10).coerceIn(0, 120) + 6 + km * 4
    val low = (Math.round(total / 5.0) * 5).toInt().coerceIn(10, 120)
    return "$low-${low + 10} min"
}

/** Quick filters above the shop list. */
enum class ShopFilter(val label: String) { OPEN_NOW("Open now"), FREE_DELIVERY("Free delivery"), RATED_4("4★ & above"), NEAREST("Nearest"), FAVOURITES("My shops") }

/** Applies the chosen filters (all must match); NEAREST only changes the order. */
fun applyShopFilters(list: List<StoreListItem>, info: Map<String, StoreCardInfo>, filters: Set<ShopFilter>, favourites: Set<String>): List<StoreListItem> {
    var out = list.filter { s ->
        val i = info[s.storeId]
        (ShopFilter.OPEN_NOW !in filters || s.isOpen) &&
            (ShopFilter.FREE_DELIVERY !in filters || i?.freeDelivery == true) &&
            (ShopFilter.RATED_4 !in filters || (i?.avgRating != null && i.reviewCount >= MIN_REVIEWS_FOR_STARS && i.avgRating >= 4.0)) &&
            (ShopFilter.FAVOURITES !in filters || s.storeId in favourites)
    }
    if (ShopFilter.NEAREST in filters) out = out.sortedWith(compareBy<StoreListItem>({ it.distanceKm ?: 999.0 }, { it.name }))
    return out
}

/** How much more to add for free delivery (null when there is no threshold or it is already reached). */
fun freeDeliveryLeft(cartTotal: Double, threshold: Double?): Double? =
    if (threshold == null || threshold <= 0 || cartTotal >= threshold) null else threshold - cartTotal

/** Recent searches: newest first, no repeats (case ignored), at most [max]. */
fun addRecentSearch(list: List<String>, term: String, max: Int = 8): List<String> {
    val t = term.trim()
    if (t.length < 2) return list
    return (listOf(t) + list.filter { !it.equals(t, ignoreCase = true) }).take(max)
}

/** Shops whose name matches the typed text (so "Sri Balaji" finds the shop, not only its products). */
fun matchShops(list: List<StoreListItem>, query: String): List<StoreListItem> {
    val q = query.trim()
    if (q.length < 2) return emptyList()
    return list.filter { it.name.contains(q, ignoreCase = true) || it.categoryName.contains(q, ignoreCase = true) }.take(5)
}

/** In-shop search: product name, Kannada name or brand. */
fun productMatches(p: StoreMenuProduct, query: String): Boolean {
    val q = query.trim()
    if (q.isEmpty()) return true
    return p.name.contains(q, true) || (p.nameKn?.contains(q, true) == true) || (p.brand?.contains(q, true) == true)
}

/** "If an item is not available" choice for a shop order; written at the top of the order note for the shop. */
enum class MissingItemChoice(val label: String, val note: String) {
    CALL("Call me", "If an item is not available: please call me"),
    SIMILAR("Give similar", "If an item is not available: give a similar item at the same or lower price"),
    REMOVE("Remove it", "If an item is not available: remove it from the order")
}

fun noteWithMissingChoice(note: String?, choice: MissingItemChoice?): String? {
    val n = note?.trim().orEmpty()
    if (choice == null) return n.ifBlank { null }
    return if (n.isBlank()) choice.note else "${choice.note}\n$n"
}

/** A product row of "Buy again" and the home shelves ("Under ₹99", "Below MRP"). */
data class StoreQuickItem(
    val productId: String, val name: String, val imageUrl: String?, val price: Double, val mrp: Double?, val unit: String?,
    val storeId: String, val storeName: String, val isOpen: Boolean, val needsChoice: Boolean, val minOrderQty: Int, val distanceKm: Double? = null
) {
    val discountPercent: Int get() = if (mrp != null && mrp > price) Math.round((mrp - price) * 100 / mrp).toInt() else 0
    companion object {
        fun listFrom(a: JSONArray): List<StoreQuickItem> = (0 until a.length()).map { i ->
            val o: JSONObject = a.getJSONObject(i)
            StoreQuickItem(
                o.getString("product_id"), o.optString("name"), o.optString("image_url").takeIf { !o.isNull("image_url") && it.isNotBlank() },
                o.optDouble("price", 0.0), if (o.isNull("mrp")) null else o.optDouble("mrp"), o.optString("unit").takeIf { !o.isNull("unit") && it.isNotBlank() },
                o.getString("store_id"), o.optString("store_name"), if (o.has("is_open")) o.optBoolean("is_open", true) else true,
                o.optBoolean("needs_choice", false) || o.optBoolean("needs_quote", false), maxOf(1, o.optInt("min_order_qty", 1)),
                if (o.isNull("distance_km") || !o.has("distance_km")) null else o.optDouble("distance_km")
            )
        }
    }
}
