package com.example.market

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.session.UserSessionManager
import com.example.ui.screens.market.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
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

// The Property and Second-hand pages and their post forms, with the categories as they are after the SQL
// 20261227000000_market_property_secondhand.sql. Posts are samples.

private const val S_CITY = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"
private const val S_ME = "11111111-1111-4111-8111-111111111111"

private fun c(id: String, parent: String?, name: String, kind: String, ord: Int) =
  """{"id":"$id","parent_id":${parent?.let { "\"$it\"" } ?: "null"},"slug":"$id","name_en":"$name","listing_kind":"$kind","min_price":0,"sort_order":$ord}"""

private val S_CATS = "[" + listOf(
  c("property", null, "Property", "property", 10),
  c("rent_house", "property", "Houses & Flats (Rent)", "property", 11), c("pg_room", "property", "PG, Hostels & Single Rooms", "property", 12),
  c("rent_commercial", "property", "Commercial Spaces (Rent)", "property", 13), c("sale_house", "property", "Houses & Flats (Sale)", "property", 14),
  c("sale_commercial", "property", "Commercial Spaces (Sale)", "property", 15), c("plots_land", "property", "Plots & Land", "property", 16),
  c("jobs", null, "Jobs", "job", 20), c("job_shop", "jobs", "Shop Helper, Counter Staff & Salesman", "job", 21),
  c("veh_two", null, "Bikes & Scooters", "item", 30), c("vehicles", null, "Cars & Autos", "item", 32),
  c("veh_car", "vehicles", "Cars", "item", 1), c("veh_commercial", "vehicles", "Auto, Tempo & Pickup", "item", 2),
  c("farm", null, "Tractor & Farm", "item", 34), c("farm_tractor", "farm", "Tractors & Harvesters", "item", 1), c("farm_tools", "farm", "Farm Machinery & Tools", "item", 2),
  c("mob_phone", null, "Mobiles & Tablets", "item", 36), c("mobiles", null, "Electronics", "item", 38),
  c("mob_laptop", "mobiles", "Laptops & Computers", "item", 1), c("mob_camera", "mobiles", "Cameras, Audio & Gadgets", "item", 2),
  c("app_furniture", null, "Furniture", "item", 40), c("app_heavy", null, "Appliances", "item", 42),
  c("other_items", null, "More items", "item", 46), c("other_cycle", "other_items", "Bicycles", "item", 1), c("other_books", "other_items", "Books & Study", "item", 3),
).joinToString(",") + "]"

private fun p(id: String, title: String, price: Int, period: String, cat: String, catName: String, kind: String, km: Double, where: String, verified: Boolean, attrs: String, cond: String? = null, ago: String = "2026-12-21T09:00:00+00:00") =
  """{"id":"$id","title":"$title","price":$price,"price_period":"$period","condition":${cond?.let { "\"$it\"" } ?: "null"},"locality":"$where","category_id":"$cat","category_name":"$catName","seller_name":"Seller","seller_verified":$verified,"distance_km":$km,"cover_bucket":null,"cover_path":null,"has_video":false,"badges":[],"needs_confirmation":false,"total_count":6,"lat":15.77,"lng":76.76,"featured":false,"seller_rating":null,"seller_rating_count":0,"listing_kind":"$kind","photo_count":3,"published_at":"$ago","attributes":$attrs}"""

private val ITEMS = "[" + listOf(
  p("i1", "Hero Splendor Plus, single owner", 38000, "once", "veh_two", "Bikes & Scooters", "item", 2.1, "Station Road", true, """{"year":"2019","km_driven":"25000","owners":"1st owner"}""", "good", "2026-12-20T09:00:00+00:00"),
  p("i2", "Sofa set 3+1, good condition", 6500, "once", "app_furniture", "Furniture", "item", 0.7, "Gandhi Nagar", false, """{"furniture_type":"Sofa","material":"Wood"}""", "good"),
  p("i3", "Redmi Note 12, 6/128", 8000, "once", "mob_phone", "Mobiles & Tablets", "item", 1.5, "Bus Stand", true, """{"brand":"Redmi / Xiaomi","storage":"128 GB"}""", "like_new", "2026-12-21T07:00:00+00:00"),
  p("i4", "Rotavator 7 ft, Shaktiman", 240000, "once", "farm_tools", "Farm Machinery & Tools", "item", 9.0, "Jawalagera", false, """{"item_type":"Rotavator","size":"7 ft"}"""),
  p("i5", "Gear cycle for school kids", 2500, "once", "other_cycle", "Bicycles", "item", 1.1, "KHB Colony", false, """{"item_type":"Gear cycle"}""", "good"),
  p("i6", "Swift VXI 2016 petrol", 395000, "once", "veh_car", "Cars", "item", 3.4, "Raichur Road", true, """{"year":"2016","km_driven":"68000","owners":"2nd owner"}"""),
).joinToString(",") + "]"

private val HOMES = "[" + listOf(
  p("h1", "2 BHK house near Gandhi Circle", 6500, "month", "rent_house", "Houses & Flats (Rent)", "property", 0.9, "Ward 3", true, """{"bhk":"2 BHK","area_sqft":"850","rent_to":"Family","poster_type":"Owner"}"""),
  p("h2", "2 BHK first floor with car parking", 8000, "month", "rent_house", "Houses & Flats (Rent)", "property", 2.4, "Raichur Road", false, """{"bhk":"2 BHK","furnishing":"Semi-furnished","poster_type":"Broker"}"""),
  p("h3", "Boys PG with food, near college", 3500, "month", "pg_room", "PG, Hostels & Single Rooms", "property", 0.6, "College Road", false, """{"for_whom":"Boys","sharing":"2 sharing","food_included":"Yes"}"""),
  p("h4", "Independent house, A Khata", 2800000, "once", "sale_house", "Houses & Flats (Sale)", "property", 3.0, "Kushtagi Road", true, """{"property_type":"Independent house","bhk":"3 BHK","built_area":"1400","khata":"A Khata","poster_type":"Owner"}"""),
  p("h5", "30x40 corner site", 950000, "once", "plots_land", "Plots & Land", "property", 4.2, "Ekta Nagar", false, """{"plot_type":"Residential plot","area":"1200","area_unit":"Sq ft","corner_plot":"Yes","poster_type":"Broker"}"""),
).joinToString(",") + "]"

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class SectionScreenshotTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var session: UserSessionManager
  /** what the app asked mp_nearby_listings for, last time */
  @Volatile private var lastNearby = ""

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
      val sent = okio.Buffer().also { b -> chain.request().body?.writeTo(b) }.readUtf8()
      val body = when {
        path.endsWith("mp_nearby_listings") -> {
          lastNearby = sent
          // like the server, every row carries how many posts the whole list has
          fun counted(list: String) = list.replace("\"total_count\":6", "\"total_count\":" + Regex("\"total_count\"").findAll(list).count())
          counted(when {
            sent.contains("\"item\"") && sent.contains("veh_two") -> "[" + ITEMS.removePrefix("[").substringBefore("},") + "}]"
            sent.contains("\"item\"") -> ITEMS
            sent.contains("rent_house") -> "[" + HOMES.removePrefix("[").split("},").take(2).joinToString("},") + "}]"
            sent.contains("\"property\"") -> HOMES
            else -> "[]"
          })
        }
        path.endsWith("/mp_settings") -> """[{"marketplace_enabled":true,"post_radius_km":5,"banner_title":null,"banner_subtitle":null,"contact_unlock_enabled":false,"contact_unlock_amount":0,"boost_enabled":false,"boost_price":0,"boost_days":7,"seller_review_hours":6,"require_listing_video":false,"require_place_selfie":false}]"""
        path.endsWith("mp_category_counts") -> """[{"category_id":"property","n":5},{"category_id":"rent_house","n":2},{"category_id":"veh_two","n":1}]"""
        path.endsWith("/mp_categories") -> S_CATS
        path.endsWith("/mp_favorites") -> """[{"listing_id":"i3"}]"""
        path.endsWith("/mp_seller_profiles") -> """[{"status":"verified","display_name":"Me","rejection_reason":null}]"""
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
    LastFix.value = null
    session = UserSessionManager(ctx)
    session.saveSession("tok", "ref", S_ME, "me@example.com", "Me", "9876543210")
    session.setSelectedCity(City(id = S_CITY, name = "Sindhanur", state = "Karnataka"))
  }

  private fun shot(name: String) = rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/sections/$name.png")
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

  @Test fun a_second_hand_home() {
    rule.setContent { SndmartTheme { SecondHandScreen(session, {}, {}, {}) } }
    waitText("Hero Splendor"); rule.waitForIdle()
    // the page asks the server for Second-hand posts only
    org.junit.Assert.assertTrue(lastNearby, lastNearby.contains("\"p_listing_kind\":\"item\""))
    rule.onNodeWithText("Tractor & farm").assertExists()
    rule.onNodeWithText("2019 · 25,000 km · 1st owner").assertExists()
    shot("01_second_hand_home")
    rule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(6); rule.waitForIdle(); shot("02_second_hand_grid")
  }

  @Test fun b_second_hand_group() {
    rule.setContent { SndmartTheme { SecondHandScreen(session, {}, {}, {}) } }
    waitText("Hero Splendor"); rule.waitForIdle()
    rule.onNodeWithText("Cars & autos").performClick(); waitText("Auto, Tempo & Pickup"); rule.waitForIdle()
    shot("03_second_hand_cars_types")
  }

  @Test fun c_property_home() {
    rule.setContent { SndmartTheme { PropertyScreen(session, {}, {}, {}) } }
    waitText("Gandhi Circle"); rule.waitForIdle()
    org.junit.Assert.assertTrue(lastNearby, lastNearby.contains("\"p_listing_kind\":\"property\""))
    rule.onNodeWithText("2 BHK · 850 sq ft · Family").assertExists()
    // the "All" tile and the list count the same posts
    rule.onNodeWithText("5 posts").assertExists()
    rule.onAllNodesWithTag("tile_count", useUnmergedTree = true).assertAny(hasText("5"))
    // type names are shown whole, not cut short
    listOf("House for rent", "PG / Room").forEach { name ->
      val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
      rule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
      org.junit.Assert.assertFalse("$name is cut short", layout.first().hasVisualOverflow)
    }
    shot("04_property_home")
    rule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(6); rule.waitForIdle(); shot("05_property_list_bottom")
  }

  @Test fun d_property_rent_house() {
    rule.setContent { SndmartTheme { PropertyScreen(session, {}, {}, {}) } }
    waitText("Gandhi Circle"); rule.waitForIdle()
    rule.onNodeWithText("House for rent").performClick(); waitText("Under ₹8,000"); rule.waitForIdle()
    rule.onNodeWithText("Owner only").performClick(); rule.waitForIdle()
    waitText("Gandhi Circle")
    org.junit.Assert.assertTrue(lastNearby, lastNearby.contains("poster_type"))
    shot("06_property_rent_owner_only")
  }

  @Test fun e_post_second_hand() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}, section = "item") } }
    waitText("What are you selling"); rule.waitForIdle()
    rule.onAllNodesWithText("Property").assertCountEquals(0)
    rule.onAllNodesWithText("Jobs").assertCountEquals(0)
    rule.onNodeWithText("Tractor & Farm").assertExists()
    shot("07_post_second_hand_choose")
    rule.onNodeWithText("More items").performClick(); waitText("Bicycles"); rule.waitForIdle()
    rule.onNodeWithText("Bicycles").performScrollTo(); rule.waitForIdle(); shot("08_post_second_hand_more_items")
  }

  @Test fun f_post_property() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}, section = "property") } }
    // Property has one main group, so its types show at once; buying a house is there now
    waitText("Houses & Flats (Sale)"); rule.waitForIdle()
    rule.onAllNodesWithText("Bikes & Scooters").assertCountEquals(0)
    shot("09_post_property_types")
  }
}
