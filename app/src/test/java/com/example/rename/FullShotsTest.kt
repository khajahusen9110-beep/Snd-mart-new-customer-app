package com.example.rename

import android.content.Context
import android.graphics.*
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.test.core.app.ApplicationProvider
import coil.Coil
import coil.ImageLoader
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ErrorResult
import coil.request.ImageResult
import coil.request.SuccessResult
import com.example.data.model.*
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.components.BrandSplash
import com.example.ui.components.FloatingCartButton
import com.example.ui.screens.*
import com.example.ui.screens.hub.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

private const val CITY = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"
private const val UID = "11111111-1111-4111-8111-111111111111"
private const val H1 = "22222222-2222-4222-8222-222222222201"
private const val H2 = "22222222-2222-4222-8222-222222222202"
private const val H3 = "22222222-2222-4222-8222-222222222203"
private const val O1 = "33333333-3333-4333-8333-333333333301"
private const val SMALL = "w320dp-h680dp-xhdpi"
private const val PHONE = "w360dp-h780dp-xhdpi"

/** Phone pictures of the app's main screens with made-up sample rows from a fake server. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE, sdk = [36])
class FullShotsTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var session: UserSessionManager
    private lateinit var repo: SndmartRepository
    private lateinit var ctx: Context
    @Volatile private var empty = false

    private fun q(k: String, v: Any?) = "\"$k\":" + when (v) { null -> "null"; is String -> "\"$v\""; else -> "$v" }
    private fun o(vararg p: Pair<String, Any?>) = p.joinToString(",", "{", "}") { q(it.first, it.second) }
    private fun iso(minAgo: Long) = java.time.Instant.now().minusSeconds(minAgo * 60).toString()

    private val hotels = listOf(
        Triple(H1, "ಅನ್ನಪೂರ್ಣ ಊಟದ ಮನೆ", "p"), Triple(H2, "Demo Biryani House", "p"), Triple(H3, "Sample Tiffin Room", "p"),
        Triple("22222222-2222-4222-8222-222222222204", "Test Dosa Corner", null),
    )
    private fun hotel(h: Triple<String, String, String?>, i: Int) = o("id" to h.first, "name" to h.second, "vendor_type" to "hotel", "address" to "Main road", "is_open" to (i != 3), "is_active" to true,
        "approval_status" to "approved", "banner_url" to h.third?.let { "https://img.example/$i.jpg" }, "city_id" to CITY, "effective_price_tier" to listOf("medium", "low_budget", "luxury", "medium")[i], "is_featured" to (i == 0))
    private val dishes = listOf(
        listOf("d1", "Masala dosa", 60, 80, "veg", null), listOf("d2", "Veg biryani", 120, null, "veg", "https://img.example/b.jpg"), listOf("d3", "Chicken biryani (Full)", 180, 220, "non_veg", null),
        listOf("d4", "ಜೋಳದ ರೊಟ್ಟಿ ಊಟ", 90, null, "veg", null), listOf("d5", "Chapati meals", 80, null, "veg", "https://img.example/c.jpg"), listOf("d6", "Idli vada", 40, null, "veg", null),
    )
    private fun dish(d: List<Any?>, vendor: String = H1) = o("id" to d[0], "category_id" to (if ((d[0] as String) < "d4") "c1" else "c2"), "vendor_id" to vendor, "name" to d[1], "price" to d[2], "mrp" to d[3], "is_veg" to (d[4] == "veg"), "food_type" to d[4],
        "image_url" to d[5], "is_available" to true, "is_active" to true, "stock_qty" to 50, "description" to "Freshly made when you order")
    private fun order(id: String, n: String, st: String, total: Int, min: Long) = o("id" to id, "order_number" to n, "customer_id" to UID, "vendor_id" to H1, "status" to st, "payment_method" to "cod", "payment_status" to "pending", "address_id" to "a1",
        "subtotal" to total - 25, "delivery_fee" to 20, "handling_fee" to 5, "total_amount" to total, "city_id" to CITY, "placed_at" to iso(min), "created_at" to iso(min), "updated_at" to iso(min))
    private val addresses get() = "[" + listOf(
        o("id" to "a1", "user_id" to UID, "label" to "Home", "recipient_name" to "Test Customer", "phone" to "9000000000", "address_line" to "12, Gandhi Nagar", "landmark" to "Near the school", "lat" to 15.77, "lng" to 76.75, "city_id" to CITY, "is_default" to true),
        o("id" to "a2", "user_id" to UID, "label" to "Work", "recipient_name" to "Test Customer", "phone" to "9000000000", "address_line" to "Market road, 2nd floor", "lat" to 15.76, "lng" to 76.76, "city_id" to CITY, "is_default" to false)).joinToString(",") + "]"

    private fun body(u: HttpUrl): String {
        val p = u.encodedPath.substringAfterLast('/')
        val qs = u.query.orEmpty()
        if (empty) return when (p) { "get_my_wallet" -> o("enabled" to true, "balance" to 0); else -> if (u.encodedPath.contains("/rpc/")) "[]" else "[]" }
        return when (p) {
            "vendors" -> when {
                "top_products" in qs || "products" in qs -> "[" + hotels.take(3).joinToString(",") { """{"id":"${it.first}","products":[${dishes.take(4).joinToString(",") { d -> dish(d, it.first) }}]}""" } + "]"
                Regex("(^|&)id=eq").containsMatchIn(qs) -> "[" + hotel(hotels[0], 0) + "]"
                else -> "[" + hotels.mapIndexed { i, h -> hotel(h, i) }.joinToString(",") + "]"
            }
            "categories" -> "[" + listOf(o("id" to "c1", "name" to "Biryani", "vendor_id" to H1, "is_active" to true, "sort_order" to 1), o("id" to "c2", "name" to "Meals", "vendor_id" to H1, "is_active" to true, "sort_order" to 2), o("id" to "c3", "name" to "Dosa", "vendor_id" to H1, "is_active" to true, "sort_order" to 3)).joinToString(",") + "]"
            "products" -> "[" + dishes.joinToString(",") { dish(it) } + "]"
            "vendor_reviews" -> "[" + hotels.take(3).flatMapIndexed { i, h -> List(4) { k -> o("vendor_id" to h.first, "customer_id" to UID, "order_id" to O1, "rating" to (if (k == 0) 4 else 5 - i % 2), "comment" to "Food was hot and fresh", "created_at" to iso(3000)) } }.joinToString(",") + "]"
            "vendor_operating_hours" -> "[" + hotels.joinToString(",") { o("id" to "s", "vendor_id" to it.first, "start_time" to "00:00", "end_time" to "23:59", "is_active" to true) } + "]"
            "customer_addresses" -> addresses
            "cities" -> "[" + o("id" to CITY, "name" to "Sindhanur", "state" to "Karnataka", "status" to "active", "open_time" to "00:00", "close_time" to "23:59") + "," + o("id" to "b", "name" to "Raichur", "state" to "Karnataka", "status" to "coming_soon") + "]"
            "orders" -> if (Regex("(^|&)id=eq").containsMatchIn(qs)) "[" + order(O1, "DEMO1024", "out_for_delivery", 265, 25) + "]" else "[" + listOf(order(O1, "DEMO1024", "out_for_delivery", 265, 25), order("33333333-3333-4333-8333-333333333302", "DEMO1011", "delivered", 185, 4000), order("33333333-3333-4333-8333-333333333303", "DEMO1002", "cancelled", 145, 9000)).joinToString(",") + "]"
            "order_items" -> "[" + listOf(o("id" to "i1", "order_id" to O1, "product_id" to "d1", "product_name" to "Masala dosa", "quantity" to 2, "unit_price" to 60, "total_price" to 120, "vendor_id" to H1), o("id" to "i2", "order_id" to O1, "product_id" to "d2", "product_name" to "Veg biryani", "quantity" to 1, "unit_price" to 120, "total_price" to 120, "vendor_id" to H1)).joinToString(",") + "]"
            "order_status_history" -> "[" + listOf("pending" to 25L, "confirmed" to 22L, "preparing" to 18L, "ready" to 10L, "out_for_delivery" to 5L).joinToString(",") { o("order_id" to O1, "status" to it.first, "created_at" to iso(it.second)) } + "]"
            "delivery_assignments" -> "[" + o("order_id" to O1, "delivery_partner_id" to "r1", "status" to "picked_up", "estimated_delivery_minutes" to 15, "delivery_otp" to "4821", "accepted_at" to iso(8)) + "]"
            "get_order_rider" -> o("id" to "r1", "name" to "Test Rider", "phone" to "9000000001", "vehicle_type" to "Bike", "vehicle_number" to "KA 00 X 0000")
            "notifications" -> "[" + listOf(o("id" to "n1", "user_id" to UID, "title" to "Your order is on the way", "body" to "The rider has picked up your food.", "order_id" to O1, "is_read" to false, "created_at" to iso(5)), o("id" to "n2", "user_id" to UID, "title" to "ಆರ್ಡರ್ ತಲುಪಿದೆ", "body" to "Order DEMO1011 was delivered.", "is_read" to true, "created_at" to iso(4000))).joinToString(",") + "]"
            "get_my_wallet" -> """{"enabled":true,"balance":45,"pending_cashback":10,"total_cashback_earned":120,"total_used":75,"max_use_percent":20,"min_order":99,"expiring_soon":{"amount":15,"first_expiry":"${java.time.Instant.now().plusSeconds(400000)}"},"lots":[],"pending":[{"amount":10,"order_number":"DEMO1024","created_at":"${iso(25)}"}]}"""
            "get_my_wallet_history" -> "[" + listOf(o("id" to "w1", "entry_type" to "cashback", "amount" to 20, "note" to "Cashback", "order_number" to "DEMO1011", "created_at" to iso(4000)), o("id" to "w2", "entry_type" to "spend", "amount" to -15, "note" to "Used on an order", "order_number" to "DEMO1002", "created_at" to iso(9000))).joinToString(",") + "]"
            "get_my_referral_stats_v2" -> "[" + o("referral_code" to "DEMO123", "total_referred" to 3, "total_rewarded" to 2, "total_earned" to 100, "referrer_reward" to 50, "friend_reward" to 30, "min_order_amount" to 99) + "]"
            "get_checkout_fees", "get_checkout_fees_v2" -> """{"rules_enabled":true,"delivery_fee":20,"handling_fee":5,"platform_fee":0,"nudges":[]}"""
            "get_handling_fee" -> "5.0"
            "calculate_delivery_fee" -> "20.0"
            "city_delivery_settings" -> "[" + o("city_id" to CITY, "handling_fee" to 5, "platform_fee" to 0) + "]"
            "get_active_promo" -> "[]"
            "get_top_food_products" -> "[" + dishes.take(4).mapIndexed { i, d -> o("product_id" to d[0], "vendor_id" to H1, "vendor_name" to hotels[0].second, "units_sold" to 40 - i * 7) }.joinToString(",") + "]"
            "get_budget_food_products" -> "[" + dishes.filter { (it[2] as Int) < 100 }.joinToString(",") { o("product_id" to it[0], "vendor_id" to H2, "vendor_name" to hotels[1].second, "name" to it[1], "price" to it[2], "image_url" to it[5]) } + "]"
            "get_todays_discounts" -> "[" + listOf(dishes[0], dishes[2]).joinToString(",") { o("product_id" to it[0], "vendor_id" to H1, "vendor_name" to hotels[0].second, "name" to it[1], "price" to it[2], "mrp" to it[3], "discount_pct" to 20, "is_veg" to (it[4] == "veg")) } + "]"
            "get_food_home_meta" -> """{"low_threshold":100,"high_threshold":200,"tier_counts":{"luxury":1,"medium":2,"low_budget":1},"top_hotels":[{"vendor_id":"$H1","orders":40},{"vendor_id":"$H2","orders":25}]}"""
            "my_cod_status" -> """{"allowed":true}"""
            "helper_get_config" -> """{"enabled":true,"max_photos":3,"banned_note":"No illegal or unsafe work.","rate_per_30":60,"payment_mode":"both","categories":[{"id":"h1","key":"shifting","name":"Lifting & shifting","name_kn":"ಸಾಮಾನು ಸಾಗಣೆ","emoji":"📦","description":"Move things at home or shop","prices":{"30":60,"60":110},"rules":[]},{"id":"h2","key":"queue","name":"Stand in a queue","name_kn":"ಸಾಲಿನಲ್ಲಿ ನಿಲ್ಲಲು","emoji":"🧍","description":"Bank, ration or office line","prices":{"30":50,"60":90},"rules":[]}]}"""
            "get_city_stores_config" -> """{"stores_enabled":true,"radius_km":5,"categories":[{"id":"k1","key":"kirana","name":"Kirana","name_kn":"ಕಿರಾಣಿ"},{"id":"k2","key":"veg","name":"Vegetables","name_kn":"ತರಕಾರಿ"},{"id":"k3","key":"bakery","name":"Bakery","name_kn":"ಬೇಕರಿ"},{"id":"k4","key":"medical","name":"Books","name_kn":"ಪುಸ್ತಕ"}],"delivery":{"express_enabled":true}}"""
            "stores_list" -> "[" + listOf(o("store_id" to "s1", "name" to "Sample Kirana Store", "address" to "Gandhi Circle", "category_id" to "k1", "category_name" to "Kirana", "distance_km" to 0.8, "is_open" to true, "is_nearest" to true, "banner_url" to "https://img.example/k.jpg"), o("store_id" to "s2", "name" to "Sample Sabzi Mart", "address" to "Market road", "category_id" to "k2", "category_name" to "Vegetables", "distance_km" to 1.6, "is_open" to true, "is_nearest" to false, "banner_url" to "https://img.example/s.jpg"), o("store_id" to "s3", "name" to "ಮಾದರಿ ಬೇಕರಿ", "address" to "Main road", "category_id" to "k3", "category_name" to "Bakery", "distance_km" to 2.4, "is_open" to false, "is_nearest" to false)).joinToString(",") + "]"
            "stores_card_info" -> """[{"store_id":"s1","avg_rating":4.6,"review_count":28,"free_delivery":true,"free_over":199,"verified":true,"prep_minutes":10,"top_products":[{"id":"p1","name":"Toor dal 1 kg","image_url":"https://img.example/t.jpg","price":140},{"id":"p2","name":"Sugar","image_url":"https://img.example/o.jpg","price":46},{"id":"p3","name":"Tea powder","image_url":"https://img.example/u.jpg","price":120},{"id":"p4","name":"Rice 5 kg","image_url":"https://img.example/v.jpg","price":310}]},{"store_id":"s2","review_count":0,"prep_minutes":15,"top_products":[{"id":"p1","name":"Tomato","image_url":"https://img.example/t.jpg","price":30},{"id":"p2","name":"Onion","image_url":"https://img.example/o.jpg","price":35},{"id":"p3","name":"Banana","image_url":"https://img.example/u.jpg","price":60},{"id":"p4","name":"ಮೆಂತ್ಯ ಸೊಪ್ಪು","image_url":"https://img.example/v.jpg","price":10}]},{"store_id":"s3","review_count":0,"top_products":[{"id":"p1","name":"Rusk","image_url":"https://img.example/t.jpg","price":40},{"id":"p2","name":"Sweet bun","image_url":"https://img.example/o.jpg","price":20},{"id":"p3","name":"Cake","image_url":"https://img.example/u.jpg","price":250},{"id":"p4","name":"Biscuit","image_url":"https://img.example/v.jpg","price":60}]}]"""
            "get_store_menu" -> """{"store":{"id":"s2","name":"Sample Sabzi Mart","banner_url":"https://img.example/s.jpg","address":"Market road","is_verified":true,"category_name":"Vegetables","is_open":true,"prep_minutes":15},"categories":[{"id":"v1","name":"Vegetables"},{"id":"v2","name":"Fruits"},{"id":"v3","name":"Leafy greens"}],"products":[${listOf(listOf("p1","Tomato","https://img.example/t.jpg",30,40,"1 kg","v1"),listOf("p2","Onion",null,35,null,"1 kg","v1"),listOf("p3","Banana (Yelakki)","https://img.example/b.jpg",60,75,"1 dozen","v2"),listOf("p4","ಮೆಂತ್ಯ ಸೊಪ್ಪು",null,10,null,"1 bunch","v3")).joinToString(",") { o("id" to it[0], "name" to it[1], "image_url" to it[2], "price" to it[3], "mrp" to it[4], "unit" to it[5], "category_id" to it[6], "is_available" to (it[0] != "p2")) }}]}"""
            "is_store_vendor" -> "false"
            else -> if (u.encodedPath.contains("/rpc/")) "[]" else "[]"
        }
    }

    @Before fun setup() {
        val fake = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .header("Content-Range", "0-1/1").body(body(chain.request().url).toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://fake.example/").client(fake)
            .addConverterFactory(MoshiConverterFactory.create(SupabaseClient.moshi)).build().create(SupabaseApi::class.java)
        val f = SupabaseClient::class.java.getDeclaredField("api\$delegate"); f.isAccessible = true
        val lz = f.get(SupabaseClient)!!
        lz.javaClass.getDeclaredField("_value").apply { isAccessible = true; set(lz, api) }
        lz.javaClass.getDeclaredField("initializer").apply { isAccessible = true; set(lz, null) }
        ctx = ApplicationProvider.getApplicationContext()
        session = UserSessionManager(ctx)
        SupabaseClient.customAnonKey = "test-key"
        repo = SndmartRepository(api = api, sessionManager = session)
        Coil.setImageLoader(ImageLoader.Builder(ctx).components { add(object : Interceptor {
            override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
                val key = chain.request.data.toString()
                if (!key.startsWith("https://img.example")) return ErrorResult(chain.request.error, chain.request, Exception("no photo"))
                if (Regex("/([0-9]|k|s|m)\\.jpg").containsMatchIn(key)) return SuccessResult(BitmapDrawable(ctx.resources, sign(key)), chain.request, DataSource.MEMORY_CACHE)
                if ("/art_" in key) return SuccessResult(BitmapDrawable(ctx.resources, drawn(key)), chain.request, DataSource.MEMORY_CACHE)
                // a plain drawn "photo" of a plate, so cards with a photo can be judged too
                val b = Bitmap.createBitmap(640, 400, Bitmap.Config.ARGB_8888); val c = Canvas(b)
                val pt = Paint(Paint.ANTI_ALIAS_FLAG)
                pt.shader = LinearGradient(0f, 0f, 640f, 400f, 0xFF6B4A2E.toInt(), 0xFF3B2A1C.toInt(), Shader.TileMode.CLAMP); c.drawRect(0f, 0f, 640f, 400f, pt); pt.shader = null
                pt.color = 0xFFF3EFE6.toInt(); c.drawCircle(320f, 215f, 165f, pt); pt.color = 0xFFD98B2B.toInt(); c.drawCircle(320f, 215f, 118f, pt)
                pt.color = 0xFFB5541C.toInt(); c.drawCircle(290f, 190f, 40f, pt); c.drawCircle(362f, 236f, 34f, pt); pt.color = 0xFF3E8E3A.toInt(); c.drawCircle(340f, 178f, 15f, pt)
                return SuccessResult(BitmapDrawable(ctx.resources, b), chain.request, DataSource.MEMORY_CACHE)
            }
        }) }.build())
    }
    /** One of the app's own drawings on a plain wall and floor, as a stand-in for a seller's photo. */
    private fun drawn(key: String): Bitmap {
        val b = Bitmap.createBitmap(640, 420, Bitmap.Config.ARGB_8888); val c = Canvas(b); val pt = Paint(Paint.ANTI_ALIAS_FLAG)
        val n = key.substringAfterLast('/').substringBefore('.').substringBefore('-'); val v = key.substringAfterLast('-', "0").take(1)
        pt.color = when (v) { "1" -> 0xFFBFD9E8.toInt(); "2" -> 0xFFE8D2B0.toInt(); "3" -> 0xFFC9D8BE.toInt(); else -> 0xFFD9CFE6.toInt() }; c.drawRect(0f, 0f, 640f, 300f, pt)
        pt.color = when (v) { "1" -> 0xFF8FA98A.toInt(); "2" -> 0xFFB79267.toInt(); "3" -> 0xFF8D9C7C.toInt(); else -> 0xFF9C93AB.toInt() }; c.drawRect(0f, 300f, 640f, 420f, pt)
        val d = androidx.core.content.ContextCompat.getDrawable(ctx, ctx.resources.getIdentifier(n, "drawable", ctx.packageName))!!
        d.setBounds(165, 65, 475, 375); d.draw(c)
        return b
    }
    /** A drawn "shop front" with a big sign on it, like the real photos shops upload. */
    private fun sign(key: String): Bitmap {
        val b = Bitmap.createBitmap(800, 420, Bitmap.Config.ARGB_8888); val c = Canvas(b); val pt = Paint(Paint.ANTI_ALIAS_FLAG)
        val k = key.substringAfterLast('/').first()
        val (wall, board, words) = when (k) {
            '0' -> Triple(0xFF7A5230.toInt(), 0xFF7B1E1E.toInt(), "ಅನ್ನಪೂರ್ಣ" to "VEG MEALS  TIFFIN  TEA")
            '1' -> Triple(0xFF3B4A5A.toInt(), 0xFF1F1F1F.toInt(), "DEMO BIRYANI" to "FAMILY RESTAURANT")
            '2' -> Triple(0xFFB08A55.toInt(), 0xFF0F4C81.toInt(), "SAMPLE TIFFIN" to "DOSA  IDLI  COFFEE")
            'k' -> Triple(0xFF8B8F7A.toInt(), 0xFFC62828.toInt(), "SAMPLE KIRANA" to "WE SELL ALL DAILY ITEMS")
            's' -> Triple(0xFF4E6B3A.toInt(), 0xFFF9A825.toInt(), "SABZI MART" to "FRESH VEGETABLES")
            'm' -> Triple(0xFFCFD8DC.toInt(), 0xFF6D4C41.toInt(), "HOUSE" to "SAMPLE PHOTO")
            else -> Triple(0xFF6A5D7B.toInt(), 0xFF2E7D32.toInt(), "TEST DOSA" to "OPEN DAILY")
        }
        c.drawColor(wall); pt.color = 0x33FFFFFF; for (x in 0..800 step 100) c.drawRect(x.toFloat(), 210f, x + 60f, 420f, pt)
        pt.color = 0xFFEFE3C8.toInt(); c.drawRect(90f, 240f, 330f, 420f, pt); c.drawRect(470f, 240f, 710f, 420f, pt); pt.color = board; c.drawRect(20f, 24f, 780f, 190f, pt)
        pt.color = 0xFFFFF59D.toInt(); pt.textAlign = Paint.Align.CENTER; pt.isFakeBoldText = true; pt.textSize = 88f; c.drawText(words.first, 400f, 112f, pt)
        pt.color = -1; pt.textSize = 36f; c.drawText(words.second, 400f, 165f, pt)
        return b
    }
    @After fun done() = Coil.reset()

    private val city = City(id = CITY, name = "Sindhanur", state = "Karnataka", openTime = "00:00", closeTime = "23:59")
    private fun login() {
        session.saveSession("tok", "ref", UID, "Test Customer", "", "9000000000")
        session.setSelectedCity(city)
    }
    private fun settle(n: Int = 40) = repeat(n) {
        rule.mainClock.advanceTimeBy(100)
        Thread.sleep(8)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    private fun show(name: String, screen: Boolean = false, act: () -> Unit = {}, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { SndmartTheme { Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) { content() } } }
        settle(); act(); settle(15)
        val f = "src/test/screenshots/rename/$name.png"
        if (screen) captureScreenRoboImage(filePath = f) else rule.onRoot().captureRoboImage(filePath = f)
    }
    private fun fillCart() = runBlocking {
        repo.addToCart("d1", H1, CITY, 2, true); repo.addToCart("d4", H1, CITY, 1, true); Unit
    }

    @Test fun a01_launcher() {
        val icon = androidx.core.content.ContextCompat.getDrawable(ctx, com.example.R.mipmap.ic_launcher)!!.toBitmap(288, 288).asImageBitmap()
        val label = ctx.packageManager.getApplicationLabel(ctx.applicationInfo).toString()
        rule.setContent {
            Column(Modifier.background(androidx.compose.ui.graphics.Color(0xFF26324A)).padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Image(icon, null, Modifier.size(96.dp)); Spacer(Modifier.height(8.dp)); Text(label, color = androidx.compose.ui.graphics.Color.White, fontSize = 16.sp)
            }
        }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/rename/a01_launcher.png")
    }
    @Test fun a02_splash() = show("a02_splash") { BrandSplash() }
    @Test fun a03_login() = show("a03_login") { AuthScreen(repo, session, {}, {}, {}) }
    @Test @Config(qualifiers = SMALL) fun a03s_login() = show("a03s_login") { AuthScreen(repo, session, {}, {}, {}) }

     private val noop = HubActions({}, {}, { _, _ -> }, {}, {}, {}, {}, {})
    private fun post(id: String, title: String, price: Double, period: String, cat: String, kind: String, photo: String?) = com.example.data.repository.MarketListing(
        id, title, price, period, null, "Gandhi Nagar", cat, "Test Seller", id.endsWith("1"), 0.8, photo?.let { "https://img.example/$it.jpg" }, false, emptyList(), false, kind = kind)
    private fun hubData() = HubPreviewData(
        hotels = hotels.mapIndexed { i, h -> Vendor(id = h.first, name = h.second, isOpen = i != 3, bannerUrl = h.third?.let { "https://img.example/$i.jpg" }) },
        stores = listOf(StoreListItem("s1", "Demo Kirana Store", null, null, "k1", "Kirana", 0.8, true, true), StoreListItem("s2", "Sample Sabzi Mart", "https://img.example/s.jpg", null, "k2", "Vegetables", 1.6, true, false)),
        reorders = listOf(Reorder(H1, hotels[0].second, false, 185.0), Reorder(H2, hotels[1].second, false, 240.0)),
        property = listOf(post("p1", "2 BHK house near bus stand", 7000.0, "month", "House for rent", "property", "m"), post("p2", "ಮನೆ ಬಾಡಿಗೆಗೆ", 4500.0, "month", "House for rent", "property", null)),
        secondHand = listOf(post("i1", "Bike, good condition", 32000.0, "once", "Bikes", "item", null), post("i2", "Mobile 128 GB", 6500.0, "once", "Mobiles", "item", null)),
    )
    @Test fun b01_home() { login(); show("b01_home") { WithBar { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true), preview = hubData()) } } }
    @Test @Config(qualifiers = SMALL) fun b01s_home() { login(); show("b01s_home") { WithBar { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true, helper = true), preview = hubData()) } } }
    @Test fun b02_home_more() { login(); show("b02_home_more", act = { rule.onNodeWithTag("hub_home").performScrollToKey("food"); settle(10) }) { WithBar { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true), preview = hubData()) } } }
     @Test fun b03_search() { login(); show("b03_search") { HubSearchScreen(repo, true, true, {}, { _, _ -> }, {}, {}) } }

    private fun food(name: String, act: () -> Unit = {}) { login(); HomeRequest.mode = BrowsingMode.HOTELS
        show(name, act = { runCatching { rule.onNodeWithTag("rate_us_maybe_later_button").performClick() }; settle(10); act() }) { HomeScreen(repo, city, "Gandhi Nagar", {}, {}, { _, _ -> }, onExitSection = {}) } }
    @Test fun c01_food() = food("c01_food")
    @Test @Config(qualifiers = SMALL) fun c01s_food() = food("c01s_food")
    @Test @Config(qualifiers = "w360dp-h2600dp-xhdpi") fun c02_food_long() = food("c02_food_long")
    @Test fun c03_food_cart() { login(); fillCart(); food("c03_food_cart") }
    @Test fun i02_rate_popup() { login(); HomeRequest.mode = BrowsingMode.HOTELS; show("i02_rate_popup", screen = true) { HomeScreen(repo, city, "Gandhi Nagar", {}, {}, { _, _ -> }, onExitSection = {}) } }
    @Test fun c04_grocery() { login(); HomeRequest.mode = BrowsingMode.GROCERY; show("c04_grocery", act = { runCatching { rule.onNodeWithTag("rate_us_maybe_later_button").performClick() }; settle(10) }) { HomeScreen(repo, city, "Gandhi Nagar", {}, {}, { _, _ -> }, onNavigateToMarket = {}) } }
    @Test fun d01_hotel() { login(); fillCart(); show("d01_hotel") { HotelMenuScreen(H1, hotels[0].second, CITY, repo, {}, {}) } }
    @Test @Config(qualifiers = SMALL) fun d01s_hotel() { login(); show("d01s_hotel") { HotelMenuScreen(H1, hotels[0].second, CITY, repo, {}, {}) } }
    @Test @Config(qualifiers = "w360dp-h1500dp-xhdpi") fun d02_stores() { login(); show("d02_stores") { StoresScreen(repo, CITY, "Sindhanur", false, {}, {}, {}, {}, {}, {}, {}, showModeTabs = false) } }

    @Test @Config(qualifiers = "w360dp-h1500dp-xhdpi") fun e01_cart() { login(); fillCart(); show("e01_cart", act = { rule.onNodeWithTag("tab_hotel_cart").performClick(); settle(20) }) { CartScreen(CITY, repo, {}, { _, _ -> }) } }
    @Test @Config(qualifiers = SMALL) fun e01s_cart() { login(); fillCart(); show("e01s_cart", act = { rule.onNodeWithTag("tab_hotel_cart").performClick(); settle(20) }) { CartScreen(CITY, repo, {}, { _, _ -> }) } }
    @Test fun e02_cart_empty() { login(); empty = true; show("e02_cart_empty") { CartScreen(CITY, repo, {}, { _, _ -> }) } }
    @Test @Config(qualifiers = "w360dp-h2300dp-xhdpi") fun e03_checkout() { login(); fillCart(); show("e03_checkout") { CheckoutScreen(true, null, CITY, repo, session, {}, { _, _ -> }, {}) } }
    @Test @Config(qualifiers = SMALL) fun e03s_checkout() { login(); fillCart(); show("e03s_checkout") { CheckoutScreen(true, null, CITY, repo, session, {}, { _, _ -> }, {}) } }

    @Test fun f01_orders() { login(); show("f01_orders") { OrdersScreen(repo, session, {}, {}) } }
    @Test fun f02_orders_empty() { login(); empty = true; show("f02_orders_empty") { OrdersScreen(repo, session, {}, {}) } }
    @Test @Config(qualifiers = "w360dp-h2300dp-xhdpi") fun f03_order_detail() { login(); show("f03_order_detail") { OrderDetailScreen(O1, CITY, repo, {}, {}) } }
    @Test @Config(qualifiers = "w360dp-h1300dp-xhdpi") fun g01_profile() { login(); show("g01_profile") { ProfileScreen(repo, session, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) } }
    @Test @Config(qualifiers = SMALL) fun g01s_profile() { login(); show("g01s_profile") { ProfileScreen(repo, session, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) } }
    @Test fun g02_wallet() { login(); show("g02_wallet") { WalletScreen(repo, session, {}) }; settle(20); rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/rename/g02_wallet_late.png") }
    
    
    
    
    
    
    @Test fun g03_refer() { login(); show("g03_refer") { ReferEarnScreen(repo, {}) } }
    @Test fun g04_notifications() { login(); show("g04_notifications") { NotificationsScreen(repo, session, {}, {}) } }
    @Test fun g05_notifications_empty() { login(); empty = true; show("g05_notifications_empty") { NotificationsScreen(repo, session, {}, {}) } }
    @Test fun g06_help() { login(); show("g06_help") { HelpSupportScreen(null) {} } }
    @Test fun g07_addresses() { login(); show("g07_addresses") { AddressBookScreen(repo, session, {}) } }
    @Test fun g08_edit_profile() { login(); show("g08_edit_profile") { EditProfileScreen(repo, session, {}) } }
    @Test fun g09_reviews() { login(); show("g09_reviews") { MyReviewsScreen(repo, session, {}) } }
    @Test fun g10_agent() { login(); show("g10_agent") { AgentCodeScreen(repo, {}) } }
    @Test fun g11_quotes() { login(); show("g11_quotes") { MyQuotesScreen(repo, CITY, {}, {}, {}) } }
    @Test fun h01_helper() { login(); show("h01_helper") { HelperScreen(repo, CITY, "9000000000") {} } }
    @Test fun h02_onboarding() { login(); show("h02_onboarding") { LocationOnboardingScreen(repo, session) {} } }
    @Test fun h03_city_picker() { login(); show("h03_city_picker", screen = true) { CityPickerSheet(repo, session, {}, {}) } }
    @Test fun h04_maintenance() = show("h04_maintenance") { MaintenanceScreen("We are fixing something small. Please come back in some time.", onRetry = {}) }
    @Test fun h05_update() = show("h05_update") { BlockingUpdateScreen("A new version is ready. Please update to keep ordering.") }
    @Test fun h06_menu_sheet() = show("h06_menu_sheet", screen = true) { HomeMenuSheet(listOf("Wallet" to {}, "Refer & Earn" to {}, "Help & Support" to {}), {}) }
    
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi") fun b04_home_long() { login(); show("b04_home_long") { WithBar { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true), preview = hubData()) } } }
    
    @Test fun d01b_hotel_scrolled() { login(); fillCart(); show("d01b_hotel_scrolled", act = { rule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.1f) }; settle(20) }) { HotelMenuScreen(H1, hotels[0].second, CITY, repo, {}, {}) } }
    
    @Test fun d03_store() { login(); show("d03_store") { StoreDetailScreen(repo, CITY, "s2", {}, {}) } }
    
    @Test @Config(qualifiers = "w360dp-h1300dp-xhdpi") fun d03b_store_long() { login(); show("d03b_store_long") { StoreDetailScreen(repo, CITY, "s2", {}, {}) } }
    
    @Test fun e04_cart_tab() { login(); fillCart(); show("e04_cart_tab", act = { rule.onNodeWithTag("tab_hotel_cart").performClick(); settle(20) }) { WithBar(2) { CartScreen(CITY, repo, {}, { _, _ -> }) } } }
    
    @Test fun f04_orders_tab() { login(); show("f04_orders_tab") { WithBar(3) { OrdersScreen(repo, session, {}, {}) } } }
    
    @Test fun g12_account_tab() { login(); show("g12_account_tab") { WithBar(4) { ProfileScreen(repo, session, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) } } }
    
    @Test fun g13_account_guest() { session.setSelectedCity(city); show("g13_account_guest") { WithBar(4) { ProfileScreen(repo, session, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) } } }
    
    @Test fun i01_order_placed() = show("i01_order_placed") { com.example.ui.components.OrderSuccessScreen(onClick = {}) }

    private fun allOn() = HubPreviewData(
        banners = listOf(com.example.data.model.PromoBanner("b1", placement = "food", imageUrl = "https://img.example/b.jpg", title = "Sample offer", subtitle = "Your offer banner shows here"),
            com.example.data.model.PromoBanner("b2", placement = "stores", imageUrl = "https://img.example/k.jpg", title = "Sample shop offer", subtitle = "Second banner")),
        hotels = hotels.mapIndexed { i, h -> Vendor(id = h.first, name = h.second, isOpen = i != 3, address = listOf("Main road", "Gandhi Circle", "Bus stand road", "Market road")[i], bannerUrl = "https://img.example/$i.jpg") },
        stores = listOf(StoreListItem("s1", "Sample Kirana Store", "https://img.example/k.jpg", null, "k1", "Kirana", 0.8, true, true), StoreListItem("s2", "Sample Sabzi Mart", "https://img.example/s.jpg", null, "k2", "Vegetables", 1.6, true, false),
            StoreListItem("s3", "ಮಾದರಿ ಬೇಕರಿ", null, null, "k3", "Bakery", 2.4, true, false)),
        reorders = listOf(Reorder(H1, hotels[0].second, false, 185.0), Reorder(H2, hotels[1].second, false, 240.0), Reorder("s1", "Sample Kirana Store", true, 320.0)),
        property = listOf(post("p1", "2 BHK house near bus stand", 7000.0, "month", "House for rent", "property", "art_home-1"), post("p2", "ಮನೆ ಬಾಡಿಗೆಗೆ", 4500.0, "month", "House for rent", "property", "art_home-2"), post("p3", "30x40 plot", 900000.0, "once", "Plots & Land", "property", null)),
        secondHand = listOf(post("i1", "Bike, good condition", 32000.0, "once", "Bikes", "item", "art_used-3"), post("i2", "Mobile 128 GB", 6500.0, "once", "Mobiles", "item", "art_phone-2"), post("i3", "Sofa set 3+1", 8000.0, "once", "Furniture", "item", null)),
    )
    private val allTiles = HubTiles(food = true, stores = true, storesAreShops = true, market = true)
    @Test @Config(qualifiers = "w360dp-h2900dp-xhdpi") fun y00_home_full() { login(); show("y00_home_full") { HubHomeScreen(repo, noop, allTiles, preview = allOn()) } }
    @Test fun y01_home_scroll() {
        login(); show("y01_home_1") { WithBar { HubHomeScreen(repo, noop, allTiles, preview = allOn()) } }
        for (i in 2..6) {
            rule.onNodeWithTag("hub_home").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollBy) { it(0f, 1200f) }
            settle(25); rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/rename/y01_home_$i.png")
        }
    }

    private val marketOnly = HubTiles(food = false, stores = false)
    @Test @Config(qualifiers = "w360dp-h1100dp-xhdpi") fun b05_home_market() { login(); show("b05_home_market") { WithBar { HubHomeScreen(repo, noop, marketOnly, preview = hubData()) } } }
    @Test @Config(qualifiers = SMALL) fun b05s_home_market() { login(); show("b05s_home_market") { WithBar { HubHomeScreen(repo, noop, marketOnly, preview = hubData()) } } }
    private fun bigFont() = org.robolectric.RuntimeEnvironment.setFontScale(1.3f)
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi") fun x01_home_big() { bigFont(); login(); show("x01_home_big") { WithBar { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true), preview = hubData()) } } }
    @Test @Config(qualifiers = "w360dp-h2600dp-xhdpi") fun x02_food_big() { bigFont(); food("x02_food_big") }
    @Test @Config(qualifiers = "w360dp-h4600dp-xhdpi") fun c05_food_list() = food("c05_food_list")
    @Test @Config(qualifiers = "w320dp-h5200dp-xhdpi") fun x08s_food_list_big() { bigFont(); food("x08s_food_list_big") }
    @Test @Config(qualifiers = "w360dp-h1700dp-xhdpi") fun x03_stores_big() { bigFont(); login(); show("x03_stores_big") { StoresScreen(repo, CITY, "Sindhanur", false, {}, {}, {}, {}, {}, {}, {}, showModeTabs = false) } }
    @Test @Config(qualifiers = "w360dp-h1500dp-xhdpi") fun x04_hotel_big() { bigFont(); login(); show("x04_hotel_big") { HotelMenuScreen(H1, hotels[0].second, CITY, repo, {}, {}) } }
    @Test @Config(qualifiers = "w360dp-h1300dp-xhdpi") fun x05_store_big() { bigFont(); login(); show("x05_store_big") { StoreDetailScreen(repo, CITY, "s2", {}, {}) } }
    @Test @Config(qualifiers = "w360dp-h1000dp-xhdpi") fun x06_profile_big() { bigFont(); login(); show("x06_profile_big") { WithBar(4) { ProfileScreen(repo, session, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) } } }
    @Test @Config(qualifiers = SMALL) fun x06s_profile_big() { bigFont(); login(); show("x06s_profile_big") { WithBar(4) { ProfileScreen(repo, session, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}) } } }
    @Test @Config(qualifiers = "w360dp-h1500dp-xhdpi") fun d01c_hotel_long() { login(); show("d01c_hotel_long") { HotelMenuScreen(H2, hotels[1].second, CITY, repo, {}, {}) } }
    @Test @Config(qualifiers = "w320dp-h1500dp-xhdpi") fun x07s_stores_small() { login(); show("x07s_stores_small") { StoresScreen(repo, CITY, "Sindhanur", false, {}, {}, {}, {}, {}, {}, {}, showModeTabs = false) } }
}

/** The app's bottom menu under a home screen, as MainActivity draws it. */
@Composable
private fun WithBar(sel: Int = 0, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().padding(bottom = 62.dp)) { content() }
        Box(Modifier.align(Alignment.BottomCenter)) {
         com.example.ui.components.BrandBottomBar(listOf(com.example.ui.components.BrandTab(com.example.R.drawable.nav_home, "Home", "a") {}, com.example.ui.components.BrandTab(com.example.R.drawable.nav_search, "Search", "s") {}, com.example.ui.components.BrandTab(com.example.R.drawable.nav_cart, "Cart", "c", badge = 2) {}, com.example.ui.components.BrandTab(com.example.R.drawable.nav_orders, "Orders", "b") {}, com.example.ui.components.BrandTab(com.example.R.drawable.nav_user, "Account", "d") {}), sel)
        }
    }
}
