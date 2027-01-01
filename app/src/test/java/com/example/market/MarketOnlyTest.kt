package com.example.market

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.CitySections
import com.example.data.repository.MarketListing
import com.example.data.repository.SndmartRepository
import com.example.data.sections.AppSections
import com.example.data.session.UserSessionManager
import com.example.ui.components.BrandBottomBar
import com.example.ui.components.BrandTab
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.hub.*
import com.example.ui.screens.market.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

// Myzaar with only Property and Second-hand (City Admin's Food and Stores switches off), and the short post form.
// The categories and required questions are as they are after 20270101000000_market_only_easy_post.sql. Posts are samples.

private const val M_CITY = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"
private const val M_ME = "11111111-1111-4111-8111-111111111111"

private fun mc(id: String, parent: String?, name: String, kind: String, ord: Int) =
  """{"id":"$id","parent_id":${parent?.let { "\"$it\"" } ?: "null"},"slug":"$id","name_en":"$name","listing_kind":"$kind","min_price":0,"sort_order":$ord}"""

private val M_CATS = "[" + listOf(
  mc("property", null, "Property", "property", 10),
  mc("rent_house", "property", "Houses & Flats (Rent)", "property", 11), mc("pg_room", "property", "PG, Hostels & Single Rooms", "property", 12),
  mc("rent_commercial", "property", "Commercial Spaces (Rent)", "property", 13), mc("sale_house", "property", "Houses & Flats (Sale)", "property", 14),
  mc("sale_commercial", "property", "Commercial Spaces (Sale)", "property", 15), mc("plots_land", "property", "Plots & Land", "property", 16),
  mc("veh_two", null, "Bikes & Scooters", "item", 30), mc("vehicles", null, "Cars & Autos", "item", 32),
  mc("veh_car", "vehicles", "Cars", "item", 1), mc("veh_commercial", "vehicles", "Auto, Tempo & Pickup", "item", 2),
  mc("farm", null, "Tractor & Farm", "item", 34), mc("farm_tractor", "farm", "Tractors & Harvesters", "item", 1), mc("farm_tools", "farm", "Farm Machinery & Tools", "item", 2),
  mc("mob_phone", null, "Mobiles & Tablets", "item", 36), mc("mobiles", null, "Electronics", "item", 38),
  mc("mob_laptop", "mobiles", "Laptops & Computers", "item", 1), mc("mob_camera", "mobiles", "Cameras, Audio & Gadgets", "item", 2),
  mc("app_furniture", null, "Furniture", "item", 40), mc("app_heavy", null, "Appliances", "item", 42),
  mc("other_items", null, "More items", "item", 46), mc("other_cycle", "other_items", "Bicycles", "item", 1), mc("other_misc", "other_items", "Anything else", "item", 6),
).joinToString(",") + "]"

private fun f(key: String, label: String, type: String, req: Boolean, options: String = "null", ph: String? = null) =
  """{"key":"$key","label_en":"$label","field_type":"$type","options":$options,"is_required":$req,"placeholder_en":${ph?.let { "\"$it\"" } ?: "null"}}"""

/** The questions after the SQL: required ones first on the page, the rest behind "Add more details". */
private val M_FIELDS = mapOf(
  "veh_two" to "[" + listOf(
    f("vehicle_type", "Type", "select", true, """["Bike","Scooter","Electric scooter"]"""),
    f("brand", "Brand", "select", true, """["Hero","Honda","Bajaj","TVS","Royal Enfield","Other"]"""),
    f("model", "Model", "text", false, ph = "Example: Splendor Plus"),
    f("year", "Year", "number", true, ph = "Example: 2019"),
    f("km_driven", "KM driven", "number", true, ph = "Example: 25000"),
    f("owners", "Owner", "select", false, """["1st owner","2nd owner","3rd owner or more"]"""),
    f("rc_available", "RC available", "yesno", false),
    f("insurance", "Insurance", "select", false, """["Valid","Expired","Not sure"]"""),
  ).joinToString(",") + "]",
  "rent_house" to "[" + listOf(
    f("bhk", "BHK / Type", "select", true, """["1 BHK","2 BHK","3 BHK","4+ BHK","Independent house"]"""),
    f("furnishing", "Furnishing", "select", false, """["Unfurnished","Semi-furnished","Fully furnished"]"""),
    f("area_sqft", "Area (sq ft)", "number", false),
    f("poster_type", "Posted by", "select", true, """["Owner","Broker"]"""),
    f("rent_to", "Rent to", "select", false, """["Family","Bachelors (boys)","Bachelors (girls)","Anyone"]"""),
  ).joinToString(",") + "]",
)

private fun mp(id: String, title: String, price: Int, period: String, cat: String, catName: String, kind: String, km: Double, where: String) =
  MarketListing(
    id = id, title = title, price = price.toDouble(), period = period, condition = null, locality = where, categoryName = catName, sellerName = "Seller",
    sellerVerified = true, distanceKm = km, coverUrl = null, hasVideo = false, badges = emptyList(), needsConfirmation = false, kind = kind, categoryId = cat,
  )

private val M_HOMES = listOf(
  mp("h1", "2 BHK house near Gandhi Circle", 6500, "month", "rent_house", "Houses & Flats (Rent)", "property", 0.9, "Ward 3"),
  mp("h2", "30x40 corner site", 950000, "once", "plots_land", "Plots & Land", "property", 4.2, "Ekta Nagar"),
)
private val M_ITEMS = listOf(
  mp("i1", "Hero Splendor Plus, single owner", 38000, "once", "veh_two", "Bikes & Scooters", "item", 2.1, "Station Road"),
  mp("i2", "Sofa set 3+1", 6500, "once", "app_furniture", "Furniture", "item", 0.7, "Gandhi Nagar"),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class MarketOnlyTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var session: UserSessionManager
  private lateinit var repo: SndmartRepository
  /** City Admin's two video switches, as the server sends them. */
  @Volatile private var showSellerVideo = false
  @Volatile private var showListingVideo = false
  /** null = not a seller yet */
  @Volatile private var sellerStatus: String? = "verified"

  @Before fun setup() {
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
      val u = chain.request().url; val path = u.encodedPath
      val body = when {
        path.endsWith("/mp_settings") -> """[{"marketplace_enabled":true,"post_radius_km":5,"banner_title":null,"banner_subtitle":null,"contact_unlock_enabled":false,"contact_unlock_amount":0,"boost_enabled":false,"boost_price":0,"boost_days":7,"seller_review_hours":6,"require_listing_video":true,"require_place_selfie":false,"show_seller_video":$showSellerVideo,"show_listing_video":$showListingVideo}]"""
        path.endsWith("/mp_categories") -> M_CATS
        path.endsWith("/mp_category_fields") -> M_FIELDS[u.queryParameter("category_id").orEmpty().removePrefix("eq.")] ?: "[]"
        path.endsWith("/mp_seller_profiles") -> sellerStatus?.let { """[{"status":"$it","display_name":"Me","rejection_reason":null}]""" } ?: "[]"
        path.endsWith("/city_sections") -> """[{"food_on":false,"stores_on":false}]"""
        else -> "[]"
      }
      Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
        .body(body.toResponseBody("application/json".toMediaType())).build()
    }.build()
    val api = Retrofit.Builder().baseUrl("https://fake.example/").client(fake)
      .addConverterFactory(MoshiConverterFactory.create(SupabaseClient.moshi)).build().create(SupabaseApi::class.java)
    val fd = SupabaseClient::class.java.getDeclaredField("api\$delegate"); fd.isAccessible = true
    val lz = fd.get(SupabaseClient)!!
    lz.javaClass.getDeclaredField("_value").apply { isAccessible = true; set(lz, api) }
    lz.javaClass.getDeclaredField("initializer").apply { isAccessible = true; set(lz, null) }
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    LastFix.value = null
    session = UserSessionManager(ctx)
    session.saveSession("tok", "ref", M_ME, "me@example.com", "Me", "9876543210")
    session.setSelectedCity(City(id = M_CITY, name = "Sindhanur", state = "Karnataka"))
    repo = SndmartRepository(api = api, sessionManager = session)
    AppSections.set(CitySections())
  }

  @After fun reset() { AppSections.set(CitySections()) }

  private fun shot(name: String) = rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/market-only/$name.png")
  private fun waitText(t: String) {
    repeat(800) {
      androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      rule.mainClock.advanceTimeByFrame()
      if (rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()) return
      Thread.sleep(25)
    }
    throw AssertionError("'$t' did not show. Screen:\n" + rule.onRoot(useUnmergedTree = true).printToString(maxDepth = 40))
  }
  private fun none(t: String) = rule.onAllNodesWithText(t, substring = true).assertCountEquals(0)

  private val noop = HubActions({}, {}, { _, _ -> }, {}, {}, {}, {}, {})

  // ------------------------------------------------------------------------------------------------ home

  @Test fun a_home_has_only_property_and_second_hand() {
    val preview = HubPreviewData(
      // even with offers and past orders in the data, the home shows neither while Food and Stores are off
      banners = listOf(com.example.data.model.PromoBanner(id = "b1", title = "Free delivery above Rs 199", placement = "both")),
      reorders = listOf(Reorder("v1", "Shree Hotel", false, 240.0)),
      property = M_HOMES, secondHand = M_ITEMS,
    )
    rule.setContent { HubHomeScreen(repo, noop, HubTiles(food = false, stores = false, market = true), preview = preview) }
    waitText("Post free ad")
    shot("01_home_top")
    none("Order food"); none("See shops"); none("Free delivery"); none("Order again"); none("Coming soon"); none("Hungry")
    rule.onNodeWithTag("hub_tile_property").assertExists()
    rule.onNodeWithTag("hub_tile_secondhand").assertExists()
    rule.onNodeWithTag("hub_easy_post").assertExists()
    rule.onNodeWithTag("hub_home").performScrollToKey("second"); rule.waitForIdle()
    shot("02_home_lists")
  }

  @Test fun b_bottom_bar_has_post_and_my_ads() {
    rule.setContent {
      SndmartTheme {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
          BrandBottomBar(
            tabs = listOf(
              BrandTab(com.example.R.drawable.nav_home, "Home", "nav_item_home") {},
              BrandTab(com.example.R.drawable.nav_search, "Search", "nav_item_search") {},
              BrandTab(com.example.R.drawable.nav_post, "Post ad", "nav_item_post") {},
              BrandTab(com.example.R.drawable.nav_ads, "My ads", "nav_item_my_ads") {},
              BrandTab(com.example.R.drawable.nav_user, "Account", "nav_item_profile") {},
            ),
            selected = 0,
          )
        }
      }
    }
    rule.waitForIdle()
    rule.onNodeWithText("Post ad").assertExists(); rule.onNodeWithText("My ads").assertExists()
    none("Cart"); none("Orders")
    shot("03_bottom_bar")
  }

  @Test fun c_search_talks_only_about_homes_and_things() {
    rule.setContent { HubSearchScreen(repo, storesOn = false, foodOn = false, onBack = {}, onOpenHotel = { _, _ -> }, onOpenStore = {}, onOpenListing = {}) }
    waitText("Search homes, plots, bikes, mobiles")
    rule.onNodeWithText("Plot").assertExists()
    none("Biryani"); none("Milk")
    shot("04_search")
  }

  @Test fun d_account_keeps_orders_and_adds_my_ads() {
    rule.setContent { SndmartTheme { ProfileScreen(repo, session, {}, {}, {}, {}, onNavigateToEditProfile = {}, onNavigateToAddresses = {}, onNavigateToMyReviews = {}, onNavigateToHelp = {}, onRequireLogin = {}) } }
    waitText("My ads")
    rule.onNodeWithText("Past orders").assertExists()
    rule.onNodeWithText("Your city").assertExists()
    none("Where we deliver"); none("Delivery city")
    shot("05_account")
  }

  // ------------------------------------------------------------------------------------------------ posting

  /** From Second-hand's own Post button: only Second-hand groups, then 3 steps with the optional questions folded. */
  @Test fun e_post_second_hand_in_three_steps() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}, section = "item") } }
    waitText("What are you selling"); rule.waitForIdle()
    rule.onNodeWithText("Step 1 of 3", substring = true).assertExists()
    none("Property"); none("Houses & Flats")
    rule.onNodeWithText("Tractor & Farm").assertExists()
    shot("06_post_item_1_type")
    rule.onNodeWithText("Bikes & Scooters").performClick(); waitText("About it"); rule.waitForIdle()
    rule.onNodeWithText("Step 2 of 3", substring = true).assertExists()
    rule.onNodeWithText("Title (optional)").assertExists()
    // RC and owner are optional now, behind one tap
    none("RC available"); none("Insurance")
    rule.onNodeWithTag("post_more_details").assertExists()
    shot("07_post_item_2_details")
    // the required answers: price, type, brand, year, km
    rule.onNode(hasSetTextAction() and hasText("0")).performScrollTo().performTextInput("38000")
    rule.onNodeWithText("Bike").performScrollTo().performClick()
    rule.onNodeWithText("Honda").performScrollTo().performClick()
    rule.onNode(hasSetTextAction() and hasText("Example: 2019")).performScrollTo().performTextInput("2019")
    rule.onNode(hasSetTextAction() and hasText("Example: 25000")).performScrollTo().performTextInput("25000")
    rule.waitForIdle()
    // the title is made from the answers when left empty
    rule.onAllNodesWithText("Honda · Bike · 2019 · Bikes & Scooters", substring = true).onFirst().assertExists()
    rule.onNodeWithText("Next").performClick(); waitText("Photos and post"); rule.waitForIdle()
    rule.onNodeWithText("Step 3 of 3", substring = true).assertExists()
    // video switch off: no video step at all (even though the city once made the video required); no selfie
    none("video"); none("Video"); none("Selfie")
    rule.onNodeWithText("Add 2 photos", substring = true).assertExists()
    rule.onNodeWithTag("post_submit").assertIsNotEnabled()
    shot("08_post_item_3_photos")
  }

  @Test fun f_post_property_in_three_steps() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}, section = "property") } }
    waitText("Houses & Flats (Rent)"); rule.waitForIdle()
    none("Bikes & Scooters")
    shot("09_post_property_1_type")
    rule.onNodeWithText("Houses & Flats (Rent)").performClick(); waitText("About it"); rule.waitForIdle()
    rule.onNodeWithText("Add more details (optional, 3)").assertExists()
    none("Furnishing")
    shot("10_post_property_2_details")
    rule.onNodeWithTag("post_more_details").performScrollTo().performClick(); waitText("Furnishing")
    rule.onNodeWithText("Furnishing").performScrollTo(); rule.waitForIdle()
    shot("11_post_property_2_more_details")
  }

  @Test fun g_video_switch_on_shows_the_video_step() {
    showListingVideo = true
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}, section = "item") } }
    waitText("What are you selling"); rule.waitForIdle()
    rule.onNodeWithText("Bikes & Scooters").performClick(); waitText("About it"); rule.waitForIdle()
    rule.onNode(hasSetTextAction() and hasText("0")).performScrollTo().performTextInput("38000")
    rule.onNodeWithText("Bike").performScrollTo().performClick()
    rule.onNodeWithText("Honda").performScrollTo().performClick()
    rule.onNode(hasSetTextAction() and hasText("Example: 2019")).performScrollTo().performTextInput("2019")
    rule.onNode(hasSetTextAction() and hasText("Example: 25000")).performScrollTo().performTextInput("25000")
    rule.onNodeWithText("Next").performClick(); waitText("Photos and post"); rule.waitForIdle()
    // shown and required by the city: the video is asked for
    rule.onNodeWithText("Explain video").assertExists()
    rule.onNodeWithText("a short video", substring = true).assertExists()
    shot("12_post_video_switch_on")
  }

  @Test fun h_new_seller_without_and_with_the_selfie_video() {
    sellerStatus = null
    rule.setContent { SndmartTheme { MarketSellScreen(session, onBack = {}, onPost = {}, onOpenListing = {}, onRequireLogin = {}, section = "property") } }
    waitText("Become a trusted seller"); rule.waitForIdle()
    none("Selfie video"); none("video")
    rule.onNodeWithText("ID photo (optional)").assertExists()
    shot("13_new_seller_switch_off")
  }

  @Test fun i_new_seller_with_the_selfie_video_switch_on() {
    sellerStatus = null; showSellerVideo = true
    rule.setContent { SndmartTheme { MarketSellScreen(session, onBack = {}, onPost = {}, onOpenListing = {}, onRequireLogin = {}, section = "property") } }
    waitText("Become a trusted seller"); waitText("Selfie video"); rule.waitForIdle()
    rule.onNodeWithText("Selfie video (optional)").assertExists()
    shot("14_new_seller_switch_on")
  }

  @Test fun j_my_ads_page() {
    rule.setContent { SndmartTheme { MarketSellScreen(session, onBack = {}, onPost = {}, onOpenListing = {}, onRequireLogin = {}, title = "My ads") } }
    waitText("Nothing posted yet"); rule.waitForIdle()
    rule.onNodeWithText("My ads").assertExists()
    shot("15_my_ads")
  }
}

/** Plain rules, no screen. */
class MarketOnlyRulesTest {
  @Test fun market_tour_has_no_food_words() {
    for (lang in listOf("en", "kn")) for (k in listOf("mkWelcomeT", "mkWelcomeB", "mkPostT", "mkPostB", "mkSafeT", "mkSafeB", "mkStart")) {
      val text = com.example.data.model.TourText.t(lang, k)
      assertNotEquals(k, text)
      if (lang == "en") listOf("food", "grocer", "hotel", "order").forEach { assertEquals(false, text.lowercase().contains(it)) }
    }
  }

  @Test fun shopping_is_food_or_stores() {
    assertEquals(false, CitySections().shopping)
    assertEquals(true, CitySections(food = true).shopping)
    assertEquals(true, CitySections(stores = true).shopping)
  }

  @Test fun search_words_follow_the_switches() {
    assertEquals("Search homes, plots, bikes, mobiles", searchHint(foodOn = false, storesOn = false))
    assertEquals("Search food, shops, homes", searchHint(foodOn = true, storesOn = true))
    assertEquals(listOf("2 BHK", "Bike", "Plot", "Mobile", "Shop for rent"), searchTries(foodOn = false, storesOn = false))
    assertEquals(listOf("Biryani", "Milk", "2 BHK", "Bike"), searchTries(foodOn = true, storesOn = true))
  }

  @Test fun title_is_made_from_the_answers() {
    assertEquals("2 BHK · Houses & Flats (Rent) · Gandhi Nagar", autoTitle("Houses & Flats (Rent)", mapOf("bhk" to "2 BHK", "poster_type" to "Owner"), "Gandhi Nagar"))
    assertEquals("Honda · Activa · Scooter · Bikes & Scooters", autoTitle("Bikes & Scooters", mapOf("brand" to "Honda", "model" to "Activa", "vehicle_type" to "Scooter", "year" to "2019"), ""))
    assertEquals("1200 Sq ft · Plots & Land", autoTitle("Plots & Land", mapOf("area" to "1200", "area_unit" to "Sq ft"), " "))
    assertEquals("Anything else", autoTitle("Anything else", emptyMap(), ""))
    assertEquals("Post", autoTitle(null, emptyMap(), ""))
    assert(autoTitle("x".repeat(200), emptyMap(), "").length <= 120)
  }
}
