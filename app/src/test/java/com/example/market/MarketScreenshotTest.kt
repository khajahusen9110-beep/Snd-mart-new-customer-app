package com.example.market

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.session.UserSessionManager
import com.example.ui.screens.HomeModeTabs
import com.example.ui.screens.market.*
import com.example.ui.theme.SndmartTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.swipeUp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performScrollToIndex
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

private const val CITY = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"
private const val ME = "11111111-1111-4111-8111-111111111111"
private const val OTHER = "22222222-2222-4222-8222-222222222222"

private fun nearby() = """[
 {"id":"l1","title":"2 BHK house for rent, Gandhi Nagar","price":6500,"price_period":"month","condition":null,"locality":"Gandhi Nagar","category_id":"c1","category_name":"House for rent","seller_name":"Basavaraj K","seller_verified":true,"distance_km":0.8,"cover_bucket":"mp-listing-media","cover_path":"x/1.jpg","has_video":true,"badges":["phone_verified","selfie_verified","sndmart_checked"],"needs_confirmation":false,"total_count":3,"lat":15.77,"lng":76.76,"featured":true,"seller_rating":4.6,"seller_rating_count":12},
 {"id":"l2","title":"Accountant needed - Shree Hotel","price":12000,"price_period":"month","condition":null,"locality":"Main Road","category_id":"j1","category_name":"Jobs","seller_name":"Shree Hotel","seller_verified":true,"distance_km":1.6,"cover_bucket":"mp-listing-media","cover_path":"x/2.jpg","has_video":false,"badges":["phone_verified","selfie_verified"],"needs_confirmation":false,"total_count":3,"lat":15.78,"lng":76.77,"featured":false,"seller_rating":4.1,"seller_rating_count":5},
 {"id":"l3","title":"1 BHK near bus stand","price":4500,"price_period":"month","condition":null,"locality":"Bus Stand Road","category_id":"c1","category_name":"House for rent","seller_name":"Ramesh P","seller_verified":false,"distance_km":2.4,"cover_bucket":"mp-listing-media","cover_path":"x/3.jpg","has_video":false,"badges":[],"needs_confirmation":true,"total_count":3,"lat":15.76,"lng":76.75,"featured":false,"seller_rating":null,"seller_rating_count":0}]"""

private val CATS = """[
 {"id":"p","parent_id":null,"name_en":"Property","listing_kind":"property","min_price":0,"sort_order":1},
 {"id":"c1","parent_id":"p","name_en":"House for rent","listing_kind":"property","min_price":0,"sort_order":2},
 {"id":"c2","parent_id":"p","name_en":"Shop for rent","listing_kind":"property","min_price":0,"sort_order":3},
 {"id":"j","parent_id":null,"name_en":"Jobs","listing_kind":"job","min_price":0,"sort_order":4},
 {"id":"j1","parent_id":"j","name_en":"Shop / Hotel jobs","listing_kind":"job","min_price":0,"sort_order":5}]"""

private val FIELDS = """[
 {"key":"bhk","label_en":"BHK / Type","field_type":"select","options":["1 BHK","2 BHK","3 BHK","Independent house"],"is_required":true},
 {"key":"furnishing","label_en":"Furnishing","field_type":"select","options":["Unfurnished","Semi-furnished","Fully furnished"],"is_required":false},
 {"key":"area_sqft","label_en":"Area (sq ft)","field_type":"number","options":null,"is_required":false}]"""

// a bike post: the details come from the database in jsonb order (shortest key first); the page must show them in the
// order of the category's questions, with their labels
private val BIKE_FIELDS = """[
 {"key":"vehicle_type","label_en":"Type","field_type":"select","options":["Bike","Scooter"],"is_required":true,"placeholder_en":null},
 {"key":"brand","label_en":"Brand","field_type":"select","options":["Hero","Honda","Other"],"is_required":true,"placeholder_en":null},
 {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":true,"placeholder_en":"Example: Splendor Plus"},
 {"key":"year","label_en":"Year","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 2019"},
 {"key":"km_driven","label_en":"KM driven","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 25000"},
 {"key":"owners","label_en":"Owner","field_type":"select","options":["1st owner","2nd owner"],"is_required":true,"placeholder_en":null},
 {"key":"rc_available","label_en":"RC available","field_type":"yesno","options":null,"is_required":true,"placeholder_en":null},
 {"key":"insurance","label_en":"Insurance","field_type":"select","options":["Valid","Expired"],"is_required":false,"placeholder_en":null}]"""

private val BIKE_DETAIL = """[{"id":"l7","seller_id":"$OTHER","category_id":"veh_two","title":"Hero Splendor Plus 2019, single owner","description":"Good mileage, new tyres, all papers clear.","price":42000,"price_period":"once","deposit":null,"condition":"good","locality":"Station Road",
 "attributes":{"year":"2019","brand":"Hero","model":"Splendor Plus","owners":"1st owner","insurance":"Valid","km_driven":"25000","rc_available":"Yes","vehicle_type":"Bike"},
 "status":"live","seller_name":"Imran","seller_verified":true,"needs_confirmation":false,"last_confirmed_at":"2026-12-16T10:00:00Z","lat":15.77,"lng":76.76,
 "mp_categories":{"name_en":"Two-Wheelers (Bikes & Scooters)"},"mp_listing_media":[],"mp_listing_events":[]}]"""

private val DETAIL = """[{"id":"l1","seller_id":"$OTHER","title":"2 BHK house for rent, Gandhi Nagar","description":"Ground floor, 2 rooms, kitchen, 24 hour water. Near Gandhi Circle. Bachelors not allowed.","price":6500,"price_period":"month","deposit":20000,"condition":null,"locality":"Gandhi Nagar","attributes":{"bhk":"2 BHK","furnishing":"Semi-furnished","poster_type":"Owner"},"status":"live","seller_name":"Basavaraj K","seller_verified":true,"needs_confirmation":false,"last_confirmed_at":"2026-12-16T10:00:00Z","lat_public":15.77,"lng_public":76.76,
 "mp_categories":{"name_en":"House for rent","listing_kind":"property"},"mp_listing_media":[{"kind":"photo","storage_bucket":"mp-listing-media","storage_path":"x/1.jpg","sort_order":0},{"kind":"video","storage_bucket":"mp-listing-media","storage_path":"x/v.mp4","sort_order":0}],
 "mp_listing_events":[{"event_type":"posted","old_value":null,"new_value":{"price":7000},"created_at":"2026-12-10T09:00:00Z"},{"event_type":"price_changed","old_value":{"price":7000},"new_value":{"price":6500},"created_at":"2026-12-14T09:00:00Z"},{"event_type":"confirmed_available","old_value":null,"new_value":null,"created_at":"2026-12-16T10:00:00Z"}]}]"""

 // a job post: people apply, no price offers
private val JOB_DETAIL = """[{"id":"l8","seller_id":"$OTHER","category_id":"j1","title":"Billing staff needed - Shree Hotel","description":"Billing and counter work. 10 am to 8 pm, Sunday off. Food given.","price":12000,"price_period":"month","deposit":null,"condition":null,"locality":"Main Road",
 "attributes":{"shift":"Full-time","experience":"Fresher","food_stay":"Food","vacancies":"2"},"status":"live","seller_name":"Shree Hotel","seller_verified":true,"needs_confirmation":false,"last_confirmed_at":"2026-12-18T10:00:00Z","lat_public":15.77,"lng_public":76.76,
 "mp_categories":{"name_en":"Shop Helper, Counter Staff & Salesman","listing_kind":"job"},"mp_listing_media":[],"mp_listing_events":[]}]"""

private val SELLER_CARD = """[{"display_name":"Basavaraj K","seller_type":"owner","verified":true,"member_since":"2026-11-02T10:00:00Z","rating_avg":4.6,"rating_count":12,"live_posts":3,"sold_posts":5,"badges":["phone_verified"]}]"""

private val MY_APPS = """[
 {"id":"a1","listing_id":"l8","title":"Billing staff needed - Shree Hotel","employer_name":"Shree Hotel","salary":12000,"price_period":"month","locality":"Main Road","listing_status":"live","status":"shortlisted","employer_phone":"9900000001","created_at":"2026-12-18T09:00:00Z"},
 {"id":"a2","listing_id":"l9","title":"Delivery boy, own bike","employer_name":"Fresh Mart","salary":11000,"price_period":"month","locality":"Gandhi Nagar","listing_status":"live","status":"applied","employer_phone":null,"created_at":"2026-12-17T09:00:00Z"},
 {"id":"a3","listing_id":"l10","title":"Cook helper for wedding season","employer_name":"Annapurna Caterers","salary":600,"price_period":"day","locality":"KHB Colony","listing_status":"expired","status":"rejected","employer_phone":null,"created_at":"2026-12-10T09:00:00Z"}]"""

private val APPLICANTS = """[
 {"id":"p1","name":"Ravi Kumar","phone":"9900000002","experience":"1-3 years","note":"I can join on Monday. I worked at a medical shop for 2 years.","status":"applied","is_new":true,"created_at":"2026-12-18T09:00:00Z"},
 {"id":"p2","name":"Asha B","phone":"9900000003","experience":"Fresher","note":null,"status":"shortlisted","is_new":false,"created_at":"2026-12-17T15:00:00Z"},
 {"id":"p3","name":"Imran Pasha","phone":"9900000004","experience":"3+ years","note":"Tally and GST known.","status":"applied","is_new":false,"created_at":"2026-12-17T11:00:00Z"}]"""

private val OFFERS = """[
 {"id":"o1","listing_id":"l1","amount":6000,"message":"Can you do 6000? I can move next week.","made_by":"buyer","status":"countered","buyer_id":"$ME","created_at":"2026-12-16T10:00:00Z","mp_listings":{"title":"2 BHK house for rent, Gandhi Nagar","seller_id":"$OTHER"}},
 {"id":"o2","listing_id":"l1","amount":6300,"message":null,"made_by":"seller","status":"pending","buyer_id":"$ME","created_at":"2026-12-16T11:00:00Z","mp_listings":{"title":"2 BHK house for rent, Gandhi Nagar","seller_id":"$OTHER"}},
 {"id":"o4","listing_id":"l1","amount":6200,"message":null,"made_by":"buyer","status":"accepted","buyer_id":"$ME","created_at":"2026-12-17T09:00:00Z","mp_listings":{"title":"2 BHK house for rent, Gandhi Nagar","seller_id":"$OTHER"}},
 {"id":"o3","listing_id":"l9","amount":9000,"message":"Interested","made_by":"buyer","status":"pending","buyer_id":"$OTHER","created_at":"2026-12-16T12:00:00Z","mp_listings":{"title":"Shop for rent, Main Road","seller_id":"$ME"}}]"""

private val MINE = """[
 {"id":"m1","title":"Shop for rent, Main Road","price":9500,"price_period":"month","locality":"Main Road","status":"live","seller_name":"Me","seller_verified":true,"needs_confirmation":true,"mp_categories":{"name_en":"Shop for rent"},"mp_listing_media":[]},
 {"id":"m2","title":"Cook needed","price":9000,"price_period":"month","locality":"Gandhi Nagar","status":"live","seller_name":"Me","seller_verified":true,"needs_confirmation":false,"expires_at":"2026-12-20T10:00:00Z","mp_categories":{"name_en":"Jobs","listing_kind":"job"},"mp_listing_media":[]},
 {"id":"m3","title":"Room for rent near college","price":3000,"price_period":"month","locality":"College Road","status":"hidden","review_reason":"no_confirmation","seller_name":"Me","seller_verified":true,"needs_confirmation":true,"mp_categories":{"name_en":"PG & Rooms"},"mp_listing_media":[]},
 {"id":"m4","title":"Office space, first floor","price":12000,"price_period":"month","locality":"Main Road","status":"hidden","review_reason":"auto_hidden_reports","seller_name":"Me","seller_verified":true,"needs_confirmation":false,"mp_categories":{"name_en":"Shop for rent"},"mp_listing_media":[]},
 {"id":"m5","title":"Delivery boy","price":10000,"price_period":"month","locality":"Gandhi Nagar","status":"rejected","review_reason":"Photo is not clear.","seller_name":"Me","seller_verified":true,"needs_confirmation":false,"mp_categories":{"name_en":"Jobs"},"mp_listing_media":[]}]"""

private val STATS = """[
 {"listing_id":"m1","title":"Shop for rent, Main Road","status":"live","price":9500,"featured_until":null,"views_total":146,"views_7d":38,"favourites":9,"offers_total":5,"offers_pending":2},
 {"listing_id":"m3","title":"2 BHK house, Gandhi Nagar","status":"live","price":6500,"featured_until":"2999-01-01T00:00:00Z","views_total":410,"views_7d":120,"favourites":22,"offers_total":11,"offers_pending":0},
 {"listing_id":"m2","title":"Cook needed","status":"pending_review","price":9000,"featured_until":null,"views_total":0,"views_7d":0,"favourites":0,"offers_total":0,"offers_pending":0}]"""

private val FAVS = """[
 {"created_at":"2026-12-17T09:00:00Z","mp_listings":{"id":"l1","title":"2 BHK house for rent, Gandhi Nagar","price":6500,"price_period":"month","locality":"Gandhi Nagar","status":"live","seller_name":"Basavaraj K","seller_verified":true,"needs_confirmation":false,"featured_until":null,"seller_rating":4.6,"seller_rating_count":12,"lat":15.77,"lng":76.76,"mp_categories":{"name_en":"House for rent"},"mp_listing_media":[]}},
 {"created_at":"2026-12-16T09:00:00Z","mp_listings":{"id":"l5","title":"Hero Splendor bike 2019","price":42000,"price_period":"once","locality":"Station Road","status":"sold","seller_name":"Imran","seller_verified":true,"needs_confirmation":false,"featured_until":null,"seller_rating":null,"seller_rating_count":0,"lat":15.77,"lng":76.76,"mp_categories":{"name_en":"Bikes"},"mp_listing_media":[]}}]"""

private val SAVED = """[
 {"id":"s1","label":"House for rent · 2 BHK","city_id":"a5cd2248-f0f9-41b4-ad54-a31293a8257f","category_id":"c1","query":"2 BHK","max_price":null},
 {"id":"s2","label":"Bikes up to ₹40,000","city_id":"a5cd2248-f0f9-41b4-ad54-a31293a8257f","category_id":null,"query":"bike","max_price":40000}]"""

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class MarketScreenshotTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var session: UserSessionManager
  @Volatile private var sellerJson = """[{"status":"verified","display_name":"Me","rejection_reason":null}]"""
  // true = the server has the launch SQL (city settings for videos, review time); false = the server as it is today
  @Volatile private var launchSettings = false
  // a brand-new city: no posts at all
  @Volatile private var emptyCity = false

  @Before fun setup() {
    // The fake server answers on the test's own thread (OkHttp normally uses its own threads). With a background thread
    // the answer sometimes never reached the screen in a full test run: a different screen stayed on its loading
    // spinner in each CI run, for the whole 20 seconds.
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
 p.endsWith("mp_nearby_listings") -> if (emptyCity) "[]" else nearby()
        p.endsWith("mp_seller_card") -> SELLER_CARD
        p.endsWith("mp_my_applications") -> MY_APPS
        p.endsWith("mp_job_applicants") -> APPLICANTS
        p.endsWith("mp_job_applicant_counts") -> """[{"listing_id":"m2","total":3,"new_count":1}]"""
        p.endsWith("mp_my_blocks") -> """[{"blocked_id":"x9","display_name":"Quick Rooms Broker","created_at":"2026-12-15T10:00:00Z"}]"""
        p.endsWith("/mp_settings") && launchSettings -> """[{"marketplace_enabled":true,"post_radius_km":5,"banner_title":null,"banner_subtitle":null,"contact_unlock_enabled":false,"contact_unlock_amount":0,"boost_enabled":false,"boost_price":0,"boost_days":7,"seller_review_hours":6,"require_listing_video":false,"require_place_selfie":false}]"""
        p.endsWith("/mp_settings") -> """[{"marketplace_enabled":true,"post_radius_km":5,"banner_title":null,"banner_subtitle":null,"contact_unlock_enabled":true,"contact_unlock_amount":9,"boost_enabled":true,"boost_price":49,"boost_days":7}]"""
        // Jobs has no live post, so it must not be shown on the home
 p.endsWith("mp_category_counts") && emptyCity -> """[{"category_id":"p","n":0},{"category_id":"j","n":0}]"""
        p.endsWith("mp_category_counts") -> """[{"category_id":"p","n":3},{"category_id":"c1","n":3},{"category_id":"j","n":0},{"category_id":"j1","n":0}]"""
        p.endsWith("mp_unlock_info") -> """[{"required":true,"amount":9,"paid":false}]"""
        p.endsWith("mp_seller_stats") -> STATS
        p.endsWith("/mp_favorites") -> if (sel.contains("mp_listings")) FAVS else """[{"listing_id":"l1"}]"""
        p.endsWith("/mp_saved_searches") -> SAVED
        p.endsWith("/mp_categories") -> CATS
        p.endsWith("/mp_category_fields") -> if (u.queryParameter("category_id") == "eq.veh_two") BIKE_FIELDS else FIELDS
        p.endsWith("/mp_badges") -> """[{"badge":"phone_verified"},{"badge":"selfie_verified"},{"badge":"sndmart_checked"}]"""
        p.endsWith("/mp_listings") && sel.contains("mp_listing_events") && u.queryParameter("id") == "eq.l7" -> BIKE_DETAIL
        p.endsWith("/mp_listings") && sel.contains("mp_listing_events") && u.queryParameter("id") == "eq.l8" -> JOB_DETAIL
        p.endsWith("/mp_listings") && sel.contains("mp_listing_events") && u.queryParameter("id") == "eq.l2" -> DETAIL.replace("\"id\":\"l1\"", "\"id\":\"l2\"").replace("2 BHK house for rent, Gandhi Nagar", "1 BHK near bus stand").replace("6500", "4500").replace("Basavaraj K", "Ramesh P").replace("\"deposit\":20000", "\"deposit\":10000").replace("Semi-furnished", "Unfurnished")
        p.endsWith("/mp_listings") && sel.contains("mp_listing_events") -> DETAIL
        p.endsWith("/mp_listings") -> MINE
        p.endsWith("/mp_offers") -> OFFERS
        p.endsWith("/mp_seller_profiles") -> sellerJson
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
    LastFix.value = null // no phone location unless a test sets one
    session = UserSessionManager(ctx)
    session.saveSession("tok", "ref", ME, "me@example.com", "Me", "9876543210")
    session.setSelectedCity(City(id = CITY, name = "Sindhanur", state = "Karnataka"))
  }

  private fun shot(name: String) = rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/market/$name.png")
  // Waits up to about 20 seconds of real time. Each round runs what is waiting on the main thread and moves the test clock
  // one frame; the short sleep keeps the wait in real seconds, whatever the test clock does.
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

  @Test fun a_home_tabs() {
    rule.setContent { SndmartTheme { HomeModeTabs(foodSelected = false, groceryTitle = "Stores", grocerySub = "Shops & Grocery", onGrocery = {}, onFood = {}, marketCityId = CITY, onMarket = {}) } }
    waitText("Market"); rule.waitForIdle(); shot("1_home_tabs_stores_food_market")
  }
  /** The home has looping animations, so the clock is driven by hand instead of waiting for idle. */
  private fun pump(t: String) {
    val end = System.currentTimeMillis() + 10000
    while (System.currentTimeMillis() < end) {
      rule.mainClock.advanceTimeBy(100); Thread.sleep(30)
      if (rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty()) break
    }
    rule.mainClock.advanceTimeBy(700)
  }
  @Test fun b_market_home() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketScreen(session, {}, {}, {}, {}) } }
    pump("2 BHK house"); shot("2_market_home")
    rule.onNodeWithText("Jobs").assertExists() // a category with no live post still shows, and invites the first post
    rule.onNodeWithText("Be the first to post").assertExists()
    rule.onAllNodesWithText("Saved").assertCountEquals(0) // no round shortcut buttons at the top any more
    rule.onNodeWithText("Today's top posts").assertExists()
    rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction()).onFirst().performScrollToIndex(5); pump("Post it free"); shot("2c_market_cards")
    rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction()).onFirst().performScrollToIndex(0); pump("Property")
    rule.onNodeWithText("Property").performClick(); pump("House for rent"); shot("2b_market_home_property_selected")
    rule.onNodeWithText("Property").performClick(); pump("Today's top posts")
    rule.onNodeWithText("View all").performClick(); pump("All posts"); rule.onNodeWithText("All posts").assertExists(); shot("2d_market_view_all")
  }
  @Test fun c_detail() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketDetailScreen("l1", session, {}, {}, {}) } }
    pump("Listing history"); shot("3_listing_detail")
    rule.onNode(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange, androidx.compose.ui.semantics.ScrollAxisRange({ 0f }, { 0f })).let { androidx.compose.ui.test.SemanticsMatcher("vertical scroll") { n -> n.config.contains(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange) } }).performTouchInput { swipeUp() }; rule.mainClock.advanceTimeBy(700); shot("3b_listing_detail_bottom")
  }
  @Test fun c2_offer_dialog() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketDetailScreen("l1", session, {}, {}, {}) } }
    pump("Listing history")
    rule.onAllNodes(hasText("Make an offer") and hasClickAction()).onFirst().performClick() // the button in the bottom bar
    rule.mainClock.advanceTimeBy(600); shot("4a_safety_kannada_english")
    rule.onNodeWithText("I have read this and I agree.", substring = true).performClick(); rule.mainClock.advanceTimeBy(300)
    rule.onNodeWithText("I agree, make an offer").performClick()
    rule.mainClock.advanceTimeBy(600); shot("4_make_offer")
  }
  @Test fun d_report() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketDetailScreen("l1", session, {}, {}, {}) } }
    pump("Report listing")
    rule.onNode(androidx.compose.ui.test.SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange, androidx.compose.ui.semantics.ScrollAxisRange({ 0f }, { 0f })).let { androidx.compose.ui.test.SemanticsMatcher("vertical scroll") { n -> n.config.contains(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange) } }).performTouchInput { swipeUp() }; rule.mainClock.advanceTimeBy(700)
    rule.onNodeWithText("Report listing").performScrollTo(); rule.mainClock.advanceTimeBy(300)
    rule.onNodeWithText("Report listing").performClick(); rule.mainClock.advanceTimeBy(700); shot("5_report")
  }
  @Test fun e_offers() {
    rule.setContent { SndmartTheme { MarketOffersScreen(session, {}, {}, {}) } }
    waitText("Buyer offered"); rule.waitForIdle(); shot("6_my_offers")
  }
  @Test fun e2_whatsapp_fee() {
    rule.setContent { SndmartTheme { MarketOffersScreen(session, {}, {}, {}) } }
    waitText("Offers on your posts"); rule.waitForIdle()
    // the list only builds what is on the screen, so go to the card first
    rule.onNode(hasScrollToKeyAction()).performScrollToNode(hasText("WhatsApp the seller", substring = true)); rule.waitForIdle()
    // the new Offers / Job applications tabs push this button just below the screen edge
    rule.onNodeWithText("WhatsApp the seller", substring = true).performScrollTo(); rule.waitForIdle()
    rule.onNodeWithText("WhatsApp the seller", substring = true).performClick()
    waitText("Unlock fee"); rule.waitForIdle(); shot("6b_whatsapp_fee_safety")
  }
  @Test fun f_sell_home() {
    rule.setContent { SndmartTheme { MarketSellScreen(session, {}, {}, {}, {}) } }
    waitText("Post a new listing"); rule.waitForIdle(); shot("7_sell_my_listings")
    // the reported and the rejected post say why, and have no "Still available" button (checked on the screenshot)
    rule.onNode(hasScrollToKeyAction()).performScrollToKey("m5"); rule.waitForIdle()
    rule.onNodeWithText("Hidden while Myzaar checks reports from buyers. We will tell you.").assertExists()
    rule.onNodeWithText("Not approved: Photo is not clear. Fix it and post again.").assertExists()
    shot("7b_sell_hidden_rejected")
  }
  @Test fun g_become_seller() {
    sellerJson = "[]"
    rule.setContent { SndmartTheme { MarketSellScreen(session, {}, {}, {}, {}) } }
    waitText("Become a trusted seller"); rule.waitForIdle(); shot("8_become_seller")
  }
  @Test fun h_pending_seller() {
    sellerJson = """[{"status":"pending","display_name":"Me","rejection_reason":null}]"""
    // the test moves the clock itself: in a busy suite the rule's clock sometimes left the loading spinner on screen
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketSellScreen(session, {}, {}, {}, {}) } }
    pump("We are checking you"); rule.onNodeWithText("We are checking you", substring = true).assertExists(); shot("9_seller_pending")
  }
  @Test fun i_post() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle(); shot("10_post_start")
    rule.onNodeWithText("Property").performClick(); rule.waitForIdle(); shot("10b_post_choose_type")
    rule.onNodeWithText("House for rent").performClick(); waitText("BHK / Type"); rule.waitForIdle(); shot("11_post_form")
    // fill the must-have details, then go to step 3 (photos and video)
    val boxes = rule.onAllNodes(hasSetTextAction())
    boxes[0].performTextInput("2 BHK house near bus stand"); boxes[2].performTextInput("6500")
    rule.onNodeWithText("2 BHK").performScrollTo().performClick(); rule.waitForIdle()
    rule.onNodeWithText("Next").assertIsEnabled().performClick()
    waitText("Selfie at the place"); rule.waitForIdle(); shot("11b_post_photos_video")
    rule.onNodeWithText("Next").assertIsNotEnabled() // photos, selfie and video are still missing
  }
  @Test fun j_saved() {
    rule.setContent { SndmartTheme { MarketSavedScreen(session, {}, {}, {}) } }
    waitText("Bikes up to"); waitText("Hero Splendor"); rule.waitForIdle(); shot("12_saved_posts_and_alerts")
  }
  @Test fun k_compare() {
    // the test moves the clock itself (like the home and detail tests): with the loading shimmer, letting the rule move it
    // sometimes left the old frame on screen in a busy suite
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketCompareScreen(listOf("l1", "l2"), mapOf("l1" to 0.8, "l2" to 2.4), {}, {}) } }
    pump("Lowest price"); rule.onAllNodesWithText("Lowest price").assertCountEquals(1); shot("13_compare_posts_side_by_side")
  }
  /** Item details: real labels, in the order of the questions, big numbers with commas. */
  @Test fun o_item_detail_bike() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketDetailScreen("l7", session, {}, {}, {}) } }
    pump("KM driven")
    rule.onNodeWithText("KM driven").performScrollTo(); rule.mainClock.advanceTimeBy(700)
    rule.onNodeWithText("25,000").assertExists()
    rule.onNodeWithText("Owner").assertExists()
    rule.onAllNodesWithText("Km driven").assertCountEquals(0)
    // Type comes before Brand, Brand before Year (the database order would be year, brand, model, ...)
    val top = { s: String -> rule.onNodeWithText(s).fetchSemanticsNode().positionInRoot.let { it.y * 10000 + it.x } }
    org.junit.Assert.assertTrue("details are not in question order", top("Type") < top("Brand") && top("Brand") < top("Year") && top("Year") < top("Insurance"))
    shot("23_item_detail_bike")
  }
  @Test fun l_dashboard_boost() {
    rule.setContent { SndmartTheme { MarketDashboardScreen(session, {}, {}, {}) } }
    waitText("Boost this post"); rule.waitForIdle(); shot("14_seller_dashboard")
    rule.onAllNodesWithText("Boost this post", substring = true).onFirst().performClick(); rule.waitForIdle()
    waitText("Fee:"); rule.waitForIdle(); shot("14b_boost_dialog")
  }
  @Test fun m_city_map() {
    rule.setContent {
      SndmartTheme {
        MarketMapScreen(session, {}, {}, mapSlot = { pins, _, _ ->
          androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Text("Map tiles load on a real phone\n${pins.size} pins: ${pins.joinToString { it.snippet }}")
          }
        })
      }
    }
    waitText("posts on the map"); rule.waitForIdle(); shot("15_city_map")
  }
  @Test fun n_post_pin() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle()
    rule.onNodeWithText("Property").performClick(); rule.waitForIdle()
    rule.onNodeWithText("House for rent").performClick(); waitText("BHK / Type"); rule.waitForIdle()
    waitText("Item location pin")
    rule.onNodeWithText("Waiting for your phone location", substring = true).performScrollTo(); rule.waitForIdle(); shot("16_post_item_pin")
  }

  // ---------------------------------------------------------------- launch features

  @Test fun p_home_with_tabs_and_filters() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketScreen(session, {}, {}, {}, {}, onTab = {}) } }
    pump("2 BHK house"); shot("30_market_home_new")
    rule.onAllNodesWithText("Under 1 km away").onFirst().assertExists() // distance badge on the photo
    rule.onNodeWithText("Property").performClick(); pump("House for rent")
    rule.onNodeWithText("House for rent").performClick(); rule.mainClock.advanceTimeBy(500)
    rule.onNodeWithText("Filters").performScrollTo().performClick(); rule.mainClock.advanceTimeBy(800)
    pump("Furnishing"); rule.onNodeWithText("Show posts").assertExists(); rule.mainClock.advanceTimeBy(500)
    shot("31_filter_sheet")
  }
  @Test fun q_job_detail_apply() {
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketDetailScreen("l8", session, {}, {}, {}) } }
    pump("How applying works"); shot("32_job_detail")
    rule.onAllNodesWithText("Make an offer").assertCountEquals(0)
    rule.onAllNodes(hasText("Apply") and hasClickAction()).onFirst().performClick(); rule.mainClock.advanceTimeBy(800)
    pump("Your name"); rule.onNodeWithText("Send application").assertExists(); rule.mainClock.advanceTimeBy(800)
    shot("33_apply_sheet")
  }
  @Test fun r_my_applications() {
    rule.setContent { SndmartTheme { MarketOffersScreen(session, {}, {}, {}, startTab = 1, onTab = {}) } }
    waitText("Shortlisted"); waitText("Cook helper"); rule.waitForIdle(); shot("34_my_applications")
  }
  @Test fun s_applicants() {
    rule.setContent { SndmartTheme { MarketTheme { ApplicantsSheet("m2", "Cook needed") {} } } }
    waitText("Ravi Kumar"); rule.waitForIdle(); shot("35_job_applicants")
  }
  @Test fun t_new_city_cold_start() {
    emptyCity = true
    rule.mainClock.autoAdvance = false
    rule.setContent { SndmartTheme { MarketScreen(session, {}, {}, {}, {}, onTab = {}) } }
    pump("Be the first in Sindhanur"); shot("36_new_city_cold_start")
  }
  // A tall screen shows the seller card and the approximate location without scrolling
  // (scrolling to them with performScrollTo never finished on this page in Robolectric).
  @Test @Config(qualifiers = "w411dp-h2000dp-xxhdpi") fun u_detail_seller_card_and_area() {
    rule.mainClock.autoAdvance = false
    LastFix.value = Fix(15.78, 76.77, false) // the buyer's phone, about 1.5 km from the post's area
    rule.setContent { SndmartTheme { MarketDetailScreen("l1", session, {}, {}, {}) } }
    pump("Member since")
    rule.onNodeWithText("Approximate location").assertExists()
    rule.onNodeWithText("1.5 km from you").assertExists()
    shot("37_seller_card_and_area")
  }
  @Test fun v_sell_with_applicants_and_renew() {
    launchSettings = true
    rule.setContent { SndmartTheme { MarketSellScreen(session, {}, {}, {}, {}, onTab = {}) } }
    waitText("3 applied"); rule.waitForIdle(); shot("38_sell_applicants_renew")
  }
  @Test fun w_become_seller_light() {
    sellerJson = "[]"; launchSettings = true
    rule.setContent { SndmartTheme { MarketSellScreen(session, {}, {}, {}, {}) } }
    waitText("Selfie video (optional)"); rule.waitForIdle(); shot("39_become_seller_light")
  }
  @Test fun x_saved_with_blocked() {
    rule.setContent { SndmartTheme { MarketSavedScreen(session, {}, {}, {}, onTab = {}) } }
    waitText("Hero Splendor"); rule.waitForIdle()
    rule.onNode(hasScrollToKeyAction()).performScrollToKey("bx9"); rule.waitForIdle()
    waitText("Quick Rooms Broker"); shot("40_saved_blocked_sellers")
  }
}
