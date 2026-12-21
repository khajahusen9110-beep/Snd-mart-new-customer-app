package com.example.deals

import com.example.data.model.*

/** Sample deals for tests and screenshots (stores and offers like the ones Cuelinks sends). */
object DealsSample {
    private fun inDays(n: Int): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        .apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Kolkata") }.format(java.util.Date(System.currentTimeMillis() + n * 86_400_000L))

    val categories = listOf(
        DealCategory("mobiles", "Mobiles", "ಮೊಬೈಲ್", "phone", 0xFF2563EB, 18),
        DealCategory("electronics", "Electronics", null, "tv", 0xFF0891B2, 26),
        DealCategory("fashion_men", "Men's Fashion", null, "shirt", 0xFF1D4ED8, 41),
        DealCategory("fashion_women", "Women's Fashion", null, "dress", 0xFFDB2777, 57),
        DealCategory("footwear", "Footwear", null, "shoe", 0xFFB45309, 22),
        DealCategory("watches", "Watches & Bags", null, "watch", 0xFF7C3AED, 15),
        DealCategory("beauty", "Beauty", null, "beauty", 0xFFE11D48, 33),
        DealCategory("home_kitchen", "Home & Kitchen", null, "home", 0xFF059669, 29),
        DealCategory("kids", "Kids & Baby", null, "baby", 0xFFF59E0B, 12),
        DealCategory("health", "Health & Fitness", null, "health", 0xFFDC2626, 9),
        DealCategory("books", "Books & Courses", null, "book", 0xFF4F46E5, 7),
        DealCategory("travel", "Travel", null, "plane", 0xFF0EA5E9, 6),
    )
    val stores = listOf(
        DealStore("ajio", "Ajio", "logo/Ajio", 64), DealStore("myntra", "Myntra", "logo/Myntra", 52), DealStore("amazon", "Amazon", "logo/Amazon", 47),
        DealStore("tatacliq", "Tata Cliq", "logo/Tata", 21), DealStore("pepperfry", "Pepperfry", "logo/Pepperfry", 14), DealStore("firstcry", "FirstCry", "logo/FirstCry", 12),
        DealStore("plum", "Plum", "logo/Plum", 9),
    )

    private var n = 0
    fun d(store: String, cat: String, title: String, pct: Int? = null, price: Double? = null, mrp: Double? = null, code: String? = null,
          img: Boolean = false, ends: Int? = null, featured: Boolean = false): DealCard {
        val s = stores.first { it.id == store }
        n++
        return DealCard("d$n", title, cat, s.id, s.name, s.logoUrl, if (img) "img/$title" else null, code != null, code, mrp, price, pct, ends?.let(::inDays), featured)
    }

    val featured = listOf(
        d("ajio", "fashion_men", "Flat 50-80% off on top brands. Extra 10% with code", 80, code = "AJIO10", featured = true),
        d("amazon", "mobiles", "Redmi Note 14 5G (8 GB, 128 GB) at its lowest price", 31, 13999.0, 20299.0, img = true, featured = true),
        d("myntra", "fashion_women", "End of Reason Sale: up to 70% off on ethnic wear", 70, featured = true),
    )
    val ending = listOf(
        d("myntra", "footwear", "Puma & Adidas running shoes, up to 60% off", 60, ends = 0),
        d("tatacliq", "watches", "Fossil & Titan watches, flat 40% off", 40, 4797.0, 7995.0, img = true, ends = 1),
        d("plum", "beauty", "Buy 2 get 2 free on all skincare", null, code = "B2G2", ends = 2),
        d("pepperfry", "home_kitchen", "Sofas from ₹14,999 + extra ₹2,000 off", 45, ends = 1),
    )
    val mobiles = listOf(
        featured[1],
        d("amazon", "mobiles", "Samsung Galaxy M35 5G (6 GB, 128 GB)", 28, 14499.0, 19999.0, img = true),
        d("tatacliq", "mobiles", "iPhone 15 (128 GB) with bank offer", 12, 61999.0, 69900.0, img = true, ends = 4),
        d("amazon", "mobiles", "Up to ₹3,000 off on realme phones", null),
    )
    val fashionWomen = listOf(
        featured[2],
        d("ajio", "fashion_women", "Kurtas & kurta sets under ₹599", 65, code = "KURTA15"),
        d("myntra", "fashion_women", "Biba, W & Aurelia: min. 50% off", 50),
        d("ajio", "fashion_women", "Save up to 70% on premium lingerie", 70, ends = 5),
    )
    val beauty = listOf(
        d("plum", "beauty", "Vitamin C face serum 30 ml", 25, 486.0, 649.0, img = true),
        ending[2],
        d("myntra", "beauty", "Lakme & Maybelline: up to 40% off", 40),
    )

    val home = DealsHome(
        enabled = true, disclosure = DealsJson.DEFAULT_DISCLOSURE, total = 275, categories = categories, stores = stores,
        featured = featured, endingSoon = ending,
        shelves = listOf(DealShelf("mobiles", "Mobiles", mobiles), DealShelf("fashion_women", "Women's Fashion", fashionWomen), DealShelf("beauty", "Beauty", beauty)),
    )

    val listMen = listOf(
        featured[0],
        d("myntra", "fashion_men", "Roadster & HRX t-shirts, buy 3 for ₹999", 55, code = "TEE3"),
        d("ajio", "fashion_men", "Levi's jeans, flat 40% off", 40, 1799.0, 2999.0, img = true),
        d("tatacliq", "fashion_men", "Allen Solly formal shirts from ₹899", 45, ends = 3),
        d("ajio", "fashion_men", "Men's winter jackets, 60-80% off", 80, ends = 0),
        d("amazon", "fashion_men", "US Polo Assn. polos, up to 60% off", 60, 699.0, 1749.0, img = true),
    )

    val detailCoupon = DealDetail(
        card = featured[0], description = "Shop top brands like Levi's, Puma, US Polo Assn. and more at 50 to 80% off. Use the code at checkout for an extra 10% off on orders above ₹1,499.",
        terms = "Valid on select styles. Extra 10% off up to ₹500 on orders above ₹1,499. One use per customer.",
        disclosure = DealsJson.DEFAULT_DISCLOSURE, similar = listMen.drop(1).take(4),
    )
    val detailProduct = DealDetail(card = featured[1], description = null, terms = "Price as shown on Amazon. Bank offers may apply.", disclosure = DealsJson.DEFAULT_DISCLOSURE, similar = mobiles.drop(1))
}
