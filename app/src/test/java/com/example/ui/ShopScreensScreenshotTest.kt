package com.example.ui

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.screens.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.captureRoboImage
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

// The redesigned Food and Stores screens, drawn whole from a fake server (same data shapes as the real one), on a tall
// phone so one picture shows the full page. Photos do not load in tests, so cards show their placeholder.

private const val CITY = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"
private const val ME = "11111111-1111-4111-8111-111111111111"

private val STORES_CONFIG = """{"stores_enabled":true,"replace_grocery":false,"radius_km":5,"categories":[
 {"id":"k1","key":"grocery","name":"Kirana & Grocery","name_kn":null,"image_url":null,"template":"standard","store_count":2},
 {"id":"k2","key":"veg","name":"Vegetables & Fruits","name_kn":null,"image_url":null,"template":"standard","store_count":1},
 {"id":"k3","key":"bakery","name":"Bakery & Cakes","name_kn":null,"image_url":null,"template":"standard","store_count":1},
 {"id":"k4","key":"dairy","name":"Dairy & Milk","name_kn":null,"image_url":null,"template":"standard","store_count":1},
 {"id":"k5","key":"mobiles","name":"Mobiles","name_kn":null,"image_url":null,"template":"standard","store_count":1}]}"""

private val STORES = """[
 {"store_id":"s1","name":"Sri Balaji Kirana","banner_url":null,"address":"Main Road","category_id":"k1","category_name":"Kirana & Grocery","distance_km":0.4,"is_open":true,"is_nearest":true},
 {"store_id":"s2","name":"HKGN Fruits & Vegetables","banner_url":null,"address":"Gandhi Circle","category_id":"k2","category_name":"Vegetables & Fruits","distance_km":1.4,"is_open":true,"is_nearest":false},
 {"store_id":"s3","name":"Sweet Home Bakery","banner_url":null,"address":"Bus Stand Road","category_id":"k3","category_name":"Bakery & Cakes","distance_km":2.6,"is_open":true,"is_nearest":false},
 {"store_id":"s4","name":"Nandi Dairy","banner_url":null,"address":"Station Road","category_id":"k4","category_name":"Dairy & Milk","distance_km":3.1,"is_open":false,"is_nearest":false}]"""

private val CARD_INFO = """[
 {"store_id":"s1","avg_rating":4.6,"review_count":18,"free_delivery":true,"free_over":199,"popular":true,"logo_url":null},
 {"store_id":"s2","avg_rating":4.3,"review_count":9,"free_delivery":false,"free_over":null,"popular":false,"logo_url":null},
 {"store_id":"s3","avg_rating":null,"review_count":0,"free_delivery":true,"free_over":null,"popular":false,"logo_url":null},
 {"store_id":"s4","avg_rating":4.1,"review_count":5,"free_delivery":false,"free_over":null,"popular":false,"logo_url":null}]"""

private val MENU = """{"store":{"id":"s1","name":"Sri Balaji Kirana","banner_url":null,"address":"Main Road, Sindhanur","category_name":"Kirana & Grocery","is_open":true,"prep_minutes":15,"phone":null,"logo_url":null},
 "categories":[{"id":"m1","name":"Rice & Atta"},{"id":"m2","name":"Oil & Ghee"},{"id":"m3","name":"Snacks"}],
 "products":[
  {"id":"p1","name":"Sona Masoori Rice","image_url":null,"price":62,"mrp":70,"unit":"1 kg","unit_price":null,"unit_label":null,"category_id":"m1","is_available":true},
  {"id":"p2","name":"Aashirvaad Atta","image_url":null,"price":285,"mrp":320,"unit":"5 kg","unit_price":57,"unit_label":"kg","category_id":"m1","is_available":true},
  {"id":"p3","name":"Sunflower Oil","image_url":null,"price":155,"mrp":null,"unit":"1 L","unit_price":null,"unit_label":null,"category_id":"m2","is_available":true},
  {"id":"p4","name":"Pure Cow Ghee","image_url":null,"price":340,"mrp":380,"unit":"500 ml","unit_price":null,"unit_label":null,"category_id":"m2","is_available":true},
  {"id":"p5","name":"Masala Peanuts","image_url":null,"price":40,"mrp":null,"unit":"200 g","unit_price":null,"unit_label":null,"category_id":"m3","is_available":false},
  {"id":"p6","name":"Toor Dal","image_url":null,"price":95,"mrp":120,"unit":"1 kg","unit_price":null,"unit_label":null,"category_id":"m1","is_available":true}]}"""

private val RATING = """{"avg_rating":4.6,"review_count":18,"distribution":{"1":0,"2":1,"3":1,"4":4,"5":12},"recent":[{"name":"Ravi","rating":5,"comment":"Quick delivery, fresh stock."}]}"""

private val ORDERS = """[
 {"id":"o1","order_number":"SND1","customer_id":"$ME","vendor_id":"s1","status":"delivered","total_amount":420},
 {"id":"o2","order_number":"SND2","customer_id":"$ME","vendor_id":"s1","status":"delivered","total_amount":250},
 {"id":"o3","order_number":"SND3","customer_id":"$ME","vendor_id":"h2","status":"delivered","total_amount":310},
 {"id":"o4","order_number":"SND4","customer_id":"$ME","vendor_id":"h2","status":"cancelled","total_amount":180}]"""

private val ADDRESSES = """[{"id":"a1","user_id":"$ME","recipient_name":"Me","phone":"9876543210","address_line":"Main Road","lat":15.77,"lng":76.76,"city_id":"$CITY","is_default":true}]"""

private val HOTELS = """[
 {"id":"h1","name":"Hotel Udupi Grand","vendor_type":"hotel","address":"Main Road, Sindhanur","is_open":true,"is_active":true,"banner_url":null,"opening_time":"00:00:00","closing_time":"23:59:00","is_featured":true,"effective_price_tier":"medium"},
 {"id":"h2","name":"Amma Mess","vendor_type":"hotel","address":"Gandhi Circle","is_open":true,"is_active":true,"banner_url":null,"opening_time":"00:00:00","closing_time":"23:59:00","is_featured":false,"effective_price_tier":"low_budget"},
 {"id":"h3","name":"Royal Biryani House","vendor_type":"hotel","address":"Bus Stand Road","is_open":true,"is_active":true,"banner_url":null,"opening_time":"00:00:00","closing_time":"23:59:00","is_featured":false,"effective_price_tier":"luxury"},
 {"id":"h4","name":"Night Dhaba","vendor_type":"hotel","address":"Station Road","is_open":false,"is_active":true,"banner_url":null,"opening_time":"19:00:00","closing_time":"23:00:00","is_featured":false,"effective_price_tier":"medium"}]"""

private val REVIEWS = """[{"vendor_id":"h1","rating":5},{"vendor_id":"h1","rating":4},{"vendor_id":"h2","rating":4},{"vendor_id":"h2","rating":5},{"vendor_id":"h3","rating":3},{"vendor_id":"h3","rating":4}]"""

private val MENU_CATS = """[{"id":"c1","name":"Tiffins","image_url":null,"vendor_id":"h1","is_active":true,"sort_order":1},{"id":"c2","name":"Meals","image_url":null,"vendor_id":"h1","is_active":true,"sort_order":2},{"id":"c3","name":"Chinese","image_url":null,"vendor_id":"h1","is_active":true,"sort_order":3}]"""

private val DISHES = """[
 {"id":"d1","category_id":"c1","vendor_id":"h1","name":"Masala Dosa","price":60,"mrp":70,"stock_qty":50,"is_available":true,"is_active":true,"is_featured":true,"is_veg":true},
 {"id":"d2","category_id":"c1","vendor_id":"h1","name":"Idli Vada","price":45,"mrp":null,"stock_qty":50,"is_available":true,"is_active":true,"is_featured":false,"is_veg":true},
 {"id":"d3","category_id":"c1","vendor_id":"h1","name":"Egg Dosa","price":75,"mrp":null,"stock_qty":50,"is_available":true,"is_active":true,"is_featured":false,"is_veg":false},
 {"id":"d4","category_id":"c1","vendor_id":"h1","name":"Set Dosa","price":55,"mrp":null,"stock_qty":50,"is_available":true,"is_active":true,"is_featured":false,"is_veg":true},
 {"id":"d5","category_id":"c2","vendor_id":"h1","name":"South Indian Meals","price":120,"mrp":null,"stock_qty":50,"is_available":true,"is_active":true,"is_featured":false,"is_veg":true},
 {"id":"d6","category_id":"c3","vendor_id":"h1","name":"Chicken Fried Rice","price":160,"mrp":180,"stock_qty":50,"is_available":true,"is_active":true,"is_featured":false,"is_veg":false}]"""

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h2100dp-xhdpi", sdk = [36])
class ShopScreensScreenshotTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var session: UserSessionManager
  private lateinit var repo: SndmartRepository

  @Before fun setup() {
    // answers on the test's own thread (see MarketScreenshotTest)
    val sameThread = object : java.util.concurrent.AbstractExecutorService() {
      @Volatile private var down = false
      override fun execute(command: Runnable) = command.run()
      override fun shutdown() { down = true }
      override fun shutdownNow(): MutableList<Runnable> { down = true; return mutableListOf() }
      override fun isShutdown() = down
      override fun isTerminated() = down
      override fun awaitTermination(timeout: Long, unit: java.util.concurrent.TimeUnit) = true
    }
    val fake = OkHttpClient.Builder().dispatcher(Dispatcher(sameThread)).addInterceptor { chain ->
      val u = chain.request().url; val p = u.encodedPath; val sel = u.queryParameter("select").orEmpty()
      val body = when {
        p.endsWith("rpc/get_city_stores_config") -> STORES_CONFIG
        p.endsWith("rpc/stores_list") -> STORES
        p.endsWith("rpc/stores_card_info") -> CARD_INFO
        p.endsWith("rpc/get_store_menu") -> MENU
        p.endsWith("rpc/store_rating_summary") -> RATING
        p.endsWith("rpc/get_checkout_fees_v2") -> """{"rules_enabled":true,"delivery_fee":20,"handling_fee":0,"platform_fee":0,"nudges":[]}"""
        p.endsWith("rpc/my_pending_review") -> "null"
        p.endsWith("rpc/get_remote_config") -> "{}"
        p.endsWith("/orders") -> ORDERS
        p.endsWith("/customer_addresses") -> ADDRESSES
        p.endsWith("/vendors") && sel.contains("products") -> "[]"
        p.endsWith("/vendors") && u.queryParameter("id") == "eq.h1" -> "[" + HOTELS.substringAfter("[").substringBefore("},") + "}]"
        p.endsWith("/vendors") -> HOTELS
        p.endsWith("/vendor_reviews") -> REVIEWS
        p.endsWith("/categories") -> MENU_CATS
        p.endsWith("/products") -> DISHES
        else -> "[]"
      }
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody("application/json".toMediaType())).build()
    }.build()
    val api = Retrofit.Builder().baseUrl("https://fake.example/").client(fake)
      .addConverterFactory(MoshiConverterFactory.create(SupabaseClient.moshi)).build().create(SupabaseApi::class.java)
    val f = SupabaseClient::class.java.getDeclaredField("api\$delegate"); f.isAccessible = true
    val lz = f.get(SupabaseClient)!!
    lz.javaClass.getDeclaredField("_value").apply { isAccessible = true; set(lz, api) }
    lz.javaClass.getDeclaredField("initializer").apply { isAccessible = true; set(lz, null) }
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    session = UserSessionManager(ctx)
    session.saveSession("tok", "ref", ME, "me@example.com", "Me", "9876543210")
    session.setSelectedCity(City(id = CITY, name = "Sindhanur", state = "Karnataka"))
    repo = SndmartRepository(api, session)
    ShopPrefs.init(ctx)
    ShopPrefs.favHotels.value = setOf("h3")
    ShopPrefs.favShops.value = setOf("s2")
    ShopPrefs.recentStoreSearches.value = listOf("toor dal", "milk", "cake")
  }

  private fun shot(name: String) = rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/shop/$name.png")

  /** The screens have looping animations, so the clock is driven by hand instead of waiting for idle. */
  private fun pump(t: String) {
    val end = System.currentTimeMillis() + 15000
    while (System.currentTimeMillis() < end) {
      rule.mainClock.advanceTimeBy(100); Thread.sleep(30)
      if (rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()) break
    }
    rule.mainClock.advanceTimeBy(900)
    if (rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isEmpty())
      throw AssertionError("'$t' did not show. Screen:\n" + rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 30))
  }

  @Test fun a_food_home() {
    rule.mainClock.autoAdvance = false
    HomeRequest.mode = BrowsingMode.HOTELS
    rule.setContent {
      SndmartTheme {
        HomeScreen(repository = repo, selectedCity = City(id = CITY, name = "Sindhanur", state = "Karnataka"), onCityChangeRequested = {}, onNavigateToCart = {}, onNavigateToHotelMenu = { _, _ -> })
      }
    }
    pump("Royal Biryani House"); pump("Your favourites")
    shot("1_food_home")
    // a filter on: only the 4.0+ rated places stay, with the count and "Clear all"
    rule.onNodeWithTag("food_filter_rating").performClick(); pump("Clear all")
    shot("2_food_home_rating_filter")
  }

  @Test fun b_hotel_menu() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { HotelMenuScreen(vendorId = "h1", vendorName = "Hotel Udupi Grand", cityId = CITY, repository = repo, onBack = {}, onNavigateToCart = {}) } }
    pump("Masala Dosa")
    shot("3_hotel_menu")
    rule.onNodeWithTag("hotel_menu_veg_only").performClick(); pump("Set Dosa")
    rule.onAllNodesWithText("Egg Dosa").assertCountEquals(0)
    shot("4_hotel_menu_veg_only")
  }

  @Test fun c_stores_home() {
    rule.mainClock.autoAdvance = false
    rule.setContent {
      SndmartTheme {
        StoresScreen(repository = repo, cityId = CITY, cityName = "Sindhanur", helperOn = false, onOpenCategory = {}, onOpenStore = {}, onOpenGrocery = {}, onOpenFood = {}, onOpenHelper = {}, onOpenAddresses = {}, onNotAvailable = {})
      }
    }
    pump("Sweet Home Bakery"); pump("Shop again")
    shot("5_stores_home")
    // performScrollToNode never settles with the clock paused, so jump the chip row with the plain semantics action
    rule.onNodeWithTag("store_filter_chips").performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.ScrollToIndex) { it(4) }
    pump("Free delivery")
    rule.onNodeWithTag("store_filter_free").performClick(); pump("Clear all")
    shot("6_stores_free_delivery_filter")
  }

  @Test fun d_store_detail() {
    rule.mainClock.autoAdvance = false
    repo.addToCart(productId = "p1", vendorId = "s1", cityId = CITY, quantityDelta = 2, isHotel = true)
    repo.addToCart(productId = "p6", vendorId = "s1", cityId = CITY, quantityDelta = 1, isHotel = true)
    rule.setContent { SndmartTheme { StoreDetailScreen(repository = repo, cityId = CITY, storeId = "s1", onBack = {}, onCheckout = {}) } }
    pump("Toor Dal"); pump("You save")
    shot("7_store_detail")
  }
}
