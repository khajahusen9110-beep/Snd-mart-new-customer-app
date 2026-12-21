package com.example.ui.screens.market

import com.example.data.repository.MarketListing

// Words, pictures and quick filters for the Property and Second-hand pages. Plain functions, so tests can check them.

/** A short name and a picture for each Second-hand group or type (the server's slug). Unknown ones use the name. */
internal fun secondHandLabel(slug: String?, name: String): String = when (slug) {
    "veh_two" -> "Bikes"
    "vehicles" -> "Cars & autos"
    "farm" -> "Tractor & farm"
    "mob_phone" -> "Mobiles"
    "mobiles" -> "Electronics"
    "app_furniture" -> "Furniture"
    "app_heavy" -> "Appliances"
    "other_items" -> "More items"
    else -> name
}

internal fun secondHandEmoji(slug: String?, name: String = ""): String = when (slug) {
    "veh_two" -> "🏍️"
    "vehicles", "veh_car" -> "🚗"
    "veh_commercial" -> "🛺"
    "farm", "farm_tractor" -> "🚜"
    "farm_tools" -> "🌾"
    "mob_phone" -> "📱"
    "mobiles", "mob_laptop" -> "💻"
    "mob_camera" -> "📷"
    "app_furniture" -> "🛋️"
    "app_heavy" -> "📺"
    "other_cycle" -> "🚲"
    "other_kids" -> "🧸"
    "other_books" -> "📚"
    "other_sports" -> "🏏"
    "other_home" -> "🍳"
    else -> if ("bike" in name.lowercase()) "🏍️" else "📦"
}

/** Property types: a short name and a picture. */
internal fun propertyLabel(slug: String?, name: String): String = when (slug) {
    "rent_house" -> "House for rent"
    "pg_room" -> "PG / Room"
    "rent_commercial" -> "Shop for rent"
    "sale_house" -> "Buy house"
    "sale_commercial" -> "Buy shop"
    "plots_land" -> "Plots & land"
    else -> name
}

internal fun propertyEmoji(slug: String?): String = when (slug) {
    null -> "🏘️"
    "rent_house" -> "🔑"
    "pg_room" -> "🛏️"
    "rent_commercial" -> "🏪"
    "sale_house" -> "🏡"
    "sale_commercial" -> "🏢"
    "plots_land" -> "📐"
    else -> "🏠"
}

/** "Just now", "40 min ago", "3 h ago", "2 days ago", or "" when the time cannot be read. */
internal fun postedAgo(iso: String?, nowMs: Long = System.currentTimeMillis()): String {
    if (iso.isNullOrBlank() || iso.length < 19) return ""
    val ms = runCatching {
        val f = java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }
        // the server sends "2026-12-21T10:00:00.123+00:00": the first 19 characters are the UTC time
        f.parse(iso.replace(' ', 'T').substring(0, 19))!!.time
    }.getOrNull() ?: return ""
    val min = (nowMs - ms) / 60_000
    return when {
        min < 2 -> "Just now"
        min < 60 -> "$min min ago"
        min < 24 * 60 -> "${min / 60} h ago"
        min < 2 * 24 * 60 -> "1 day ago"
        min < 30 * 24 * 60 -> "${min / (24 * 60)} days ago"
        else -> shortDate(iso)
    }
}

private val CONDITION_TEXT = mapOf("new" to "New", "like_new" to "Like new", "good" to "Good", "fair" to "Fair")

/** The one line that tells a used thing apart: "2019 · 25,000 km", "Redmi · 128 GB", "Like new". */
internal fun itemFacts(l: MarketListing): String? {
    val a = l.attrs
    val parts = buildList {
        a["year"]?.let { add(it) }
        a["km_driven"]?.let { add(attrValue("km_driven", it) + " km") }
        a["hours_used"]?.let { add(attrValue("hours_used", it) + " hours") }
        if (a["year"] == null) a["brand"]?.takeIf { it != "Other" }?.let { add(it) }
        a["storage"]?.let { add(it) }
        a["item_type"]?.takeIf { it != "Other" && size < 2 }?.let { add(it) }
        a["owners"]?.takeIf { size < 3 }?.let { add(it) }
        l.condition?.let { CONDITION_TEXT[it] }?.takeIf { size < 3 }?.let { add(it) }
    }
    return parts.take(3).joinToString(" · ").ifBlank { null }
}

/** "2 BHK · 850 sq ft · Family", "Boys · 2 sharing · Food", "1,200 Sq ft · Residential plot". */
internal fun propertyFacts(l: MarketListing): String? {
    val a = l.attrs
    val parts = buildList {
        (a["bhk"] ?: a["property_type"]?.takeIf { a["bhk"] == null })?.let { add(it) }
        a["for_whom"]?.let { add(it) }
        a["sharing"]?.let { add(it) }
        a["space_type"]?.let { add(it) }
        a["plot_type"]?.let { add(it) }
        (a["area_sqft"] ?: a["built_area"])?.let { add(attrValue("area_sqft", it) + " sq ft") }
        a["area"]?.let { add(attrValue("area", it) + " " + (a["area_unit"] ?: "sq ft").lowercase()) }
        a["furnishing"]?.takeIf { it != "Unfurnished" }?.let { add(it) }
        a["rent_to"]?.let { add(it) }
        if (a["food_included"] == "Yes") add("Food included")
    }
    return parts.take(3).joinToString(" · ").ifBlank { null }
}

/** Who posted a property, as the seller said it: Owner, Broker or Builder. */
internal fun posterOf(l: MarketListing): String? = l.attrs["poster_type"]?.takeIf { it in setOf("Owner", "Broker", "Builder") }

/** A one-tap filter above the list. It only ever adds or removes its own part of the filter. */
internal data class QuickChip(
    val label: String,
    val maxPrice: Double? = null,
    val attrKey: String? = null,
    val attrValues: Set<String> = emptySet(),
) {
    fun isOn(f: MarketFilter): Boolean =
        (maxPrice == null || f.maxPrice == maxPrice) && (attrKey == null || f.attrs[attrKey].orEmpty().containsAll(attrValues))

    fun toggle(f: MarketFilter): MarketFilter {
        val on = isOn(f)
        var next = f
        if (maxPrice != null) next = next.copy(minPrice = null, maxPrice = if (on) null else maxPrice)
        if (attrKey != null) {
            val now = next.attrs[attrKey].orEmpty()
            val set = if (on) now - attrValues else now + attrValues
            next = next.copy(attrs = if (set.isEmpty()) next.attrs - attrKey else next.attrs + (attrKey to set))
        }
        return next
    }
}

private val OWNER = QuickChip("Owner only", attrKey = "poster_type", attrValues = setOf("Owner"))
private val GOOD_PAPERS = QuickChip("A / E-Khata", attrKey = "khata", attrValues = setOf("A Khata", "E-Khata"))
private val LOAN = QuickChip("Bank loan possible", attrKey = "loan_ok", attrValues = setOf("Yes"))

/** Quick filters for the property type that is picked (null = all property). */
internal fun propertyQuickChips(slug: String?): List<QuickChip> = when (slug) {
    "rent_house" -> listOf(
        QuickChip("Under ₹8,000", maxPrice = 8_000.0), QuickChip("2 BHK", attrKey = "bhk", attrValues = setOf("2 BHK")),
        QuickChip("Family", attrKey = "rent_to", attrValues = setOf("Family")), OWNER,
        QuickChip("Furnished", attrKey = "furnishing", attrValues = setOf("Semi-furnished", "Fully furnished")),
    )
    "pg_room" -> listOf(
        QuickChip("Under ₹4,000", maxPrice = 4_000.0), QuickChip("Boys", attrKey = "for_whom", attrValues = setOf("Boys")),
        QuickChip("Girls", attrKey = "for_whom", attrValues = setOf("Girls")), QuickChip("Food included", attrKey = "food_included", attrValues = setOf("Yes")),
    )
    "rent_commercial" -> listOf(
        QuickChip("Under ₹15,000", maxPrice = 15_000.0), QuickChip("Shop", attrKey = "space_type", attrValues = setOf("Shop")),
        QuickChip("Office", attrKey = "space_type", attrValues = setOf("Office")), QuickChip("Godown", attrKey = "space_type", attrValues = setOf("Godown / Warehouse")),
    )
    "sale_house" -> listOf(QuickChip("Under ₹30 lakh", maxPrice = 3_000_000.0), GOOD_PAPERS, OWNER, LOAN)
    "sale_commercial" -> listOf(QuickChip("Shop", attrKey = "space_type", attrValues = setOf("Shop")), GOOD_PAPERS, OWNER, LOAN)
    "plots_land" -> listOf(
        QuickChip("Residential plot", attrKey = "plot_type", attrValues = setOf("Residential plot")),
        QuickChip("Farm land", attrKey = "plot_type", attrValues = setOf("Agricultural land", "Farm house land")),
        GOOD_PAPERS, QuickChip("Corner plot", attrKey = "corner_plot", attrValues = setOf("Yes")), OWNER,
    )
    else -> emptyList()
}

/** Quick price steps for Second-hand. */
internal val SECOND_HAND_QUICK = listOf(
    QuickChip("Under ₹2,000", maxPrice = 2_000.0),
    QuickChip("Under ₹10,000", maxPrice = 10_000.0),
    QuickChip("Under ₹50,000", maxPrice = 50_000.0),
)

/** Big sale prices the way people say them: ₹28 lakh, ₹3.95 lakh, ₹1.2 crore. null = show the normal price. */
internal fun lakhPrice(price: Double, period: String): String? {
    if (period != "once" || price < 100_000) return null
    fun trim(v: Double) = ("%.2f".format(java.util.Locale.US, v)).trimEnd('0').trimEnd('.')
    return if (price >= 10_000_000) "₹${trim(price / 10_000_000)} crore" else "₹${trim(price / 100_000)} lakh"
}
