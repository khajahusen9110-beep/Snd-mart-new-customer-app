package com.example.market

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.session.UserSessionManager
import com.example.ui.screens.market.MarketPostScreen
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

private const val CITY2 = "a5cd2248-f0f9-41b4-ad54-a31293a8257f"

// The real category names and fields of the live database. Vehicles, Mobiles and Appliances are switched OFF in the live
// database for now; they are shown here as they will look when the Super Admin switches them ON.
private val ALL_CATS = """[
 {"id":"property","parent_id":null,"name_en":"Property","listing_kind":"property","min_price":0,"sort_order":1},
 {"id":"rent_house","parent_id":"property","name_en":"Houses & Flats (Rent)","listing_kind":"property","min_price":0,"sort_order":2},
 {"id":"pg_room","parent_id":"property","name_en":"PG, Hostels & Single Rooms","listing_kind":"property","min_price":0,"sort_order":3},
 {"id":"plots_land","parent_id":"property","name_en":"Plots & Land","listing_kind":"property","min_price":0,"sort_order":4},
 {"id":"jobs","parent_id":null,"name_en":"Jobs","listing_kind":"job","min_price":0,"sort_order":5},
 {"id":"job_shop","parent_id":"jobs","name_en":"Shop Helper, Counter Staff & Salesman","listing_kind":"job","min_price":0,"sort_order":6},
 {"id":"vehicles","parent_id":null,"name_en":"Vehicles","listing_kind":"item","min_price":0,"sort_order":7},
 {"id":"veh_two","parent_id":"vehicles","name_en":"Two-Wheelers (Bikes & Scooters)","listing_kind":"item","min_price":0,"sort_order":8},
 {"id":"mobiles","parent_id":null,"name_en":"Mobiles & Tech","listing_kind":"item","min_price":0,"sort_order":9},
 {"id":"mob_phone","parent_id":"mobiles","name_en":"Smartphones & Tablets","listing_kind":"item","min_price":0,"sort_order":10},
 {"id":"appliances","parent_id":null,"name_en":"Home Appliances & Furniture","listing_kind":"item","min_price":0,"sort_order":11},
 {"id":"app_heavy","parent_id":"appliances","name_en":"AC, Fridge, Washing Machine, TV, Inverter","listing_kind":"item","min_price":0,"sort_order":12}]"""

private fun fieldsFor(cat: String) = when (cat) {
  "plots_land" -> """[
   {"key":"area","label_en":"Plot area","field_type":"number","options":null,"is_required":true},
   {"key":"area_unit","label_en":"Area unit","field_type":"select","options":["Sq ft","Sq yard","Guntha","Acre"],"is_required":true},
   {"key":"plot_type","label_en":"Plot type","field_type":"select","options":["Residential","Commercial","Agricultural"],"is_required":true},
   {"key":"facing","label_en":"Facing","field_type":"select","options":["East","West","North","South"],"is_required":false},
   {"key":"khata","label_en":"Khata","field_type":"select","options":["A Khata","B Khata","Panchayat","Agricultural RTC"],"is_required":true},
   {"key":"dc_converted","label_en":"DC converted","field_type":"select","options":["Yes","No","Not needed"],"is_required":false},
   {"key":"road_width","label_en":"Road width (feet)","field_type":"number","options":null,"is_required":false},
   {"key":"corner_plot","label_en":"Corner plot","field_type":"yesno","options":null,"is_required":false},
   {"key":"poster_type","label_en":"Posted by","field_type":"select","options":["Owner","Agent"],"is_required":true}]"""
  "pg_room" -> """[
   {"key":"for_whom","label_en":"For whom","field_type":"select","options":["Boys","Girls","Anyone"],"is_required":true},
   {"key":"sharing","label_en":"Sharing","field_type":"select","options":["Single","2 sharing","3 sharing"],"is_required":true},
   {"key":"food_included","label_en":"Food included","field_type":"yesno","options":null,"is_required":false}]"""
  "job_shop" -> """[
   {"key":"employer_name","label_en":"Shop / company name","field_type":"text","options":null,"is_required":true},
   {"key":"shift","label_en":"Shift","field_type":"select","options":["Day","Night","Part time"],"is_required":true},
   {"key":"experience","label_en":"Experience","field_type":"select","options":["Fresher","1-2 years","3+ years"],"is_required":false},
   {"key":"vacancies","label_en":"Vacancies","field_type":"number","options":null,"is_required":false}]"""
  "veh_two" -> """[
   {"key":"brand_model","label_en":"Brand and model","field_type":"text","options":null,"is_required":true},
   {"key":"year","label_en":"Year","field_type":"number","options":null,"is_required":true},
   {"key":"km_driven","label_en":"Km driven","field_type":"number","options":null,"is_required":true},
   {"key":"rc_available","label_en":"RC available","field_type":"yesno","options":null,"is_required":true}]"""
  "mob_phone" -> """[
   {"key":"brand_model","label_en":"Brand and model","field_type":"text","options":null,"is_required":true},
   {"key":"storage","label_en":"Storage","field_type":"select","options":["32 GB","64 GB","128 GB","256 GB"],"is_required":false},
   {"key":"bill_available","label_en":"Bill available","field_type":"yesno","options":null,"is_required":true},
   {"key":"box_available","label_en":"Box available","field_type":"yesno","options":null,"is_required":false}]"""
  "app_heavy" -> """[
   {"key":"brand","label_en":"Brand","field_type":"text","options":null,"is_required":true},
   {"key":"age_years","label_en":"Age (years)","field_type":"number","options":null,"is_required":false}]"""
  else -> "[]"
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class MarketPostCategoriesTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var session: UserSessionManager

  @Before fun setup() {
    val fake = OkHttpClient.Builder().addInterceptor { chain ->
      val u = chain.request().url; val p = u.encodedPath
      val body = when {
        p.endsWith("/mp_categories") -> ALL_CATS
        p.endsWith("/mp_category_fields") -> fieldsFor(u.queryParameter("category_id").orEmpty().removePrefix("eq."))
        p.endsWith("/mp_settings") -> """[{"marketplace_enabled":true,"post_radius_km":5}]"""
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
    session = UserSessionManager(ApplicationProvider.getApplicationContext<Context>())
    session.saveSession("tok", "ref", "11111111-1111-4111-8111-111111111111", "me@example.com", "Me", "9876543210")
    session.setSelectedCity(City(id = CITY2, name = "Sindhanur", state = "Karnataka"))
  }

  private fun shot(name: String) = rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/market/$name.png")
  private fun waitText(t: String) = rule.waitUntil(20_000) { rule.onAllNodesWithText(t, substring = true).fetchSemanticsNodes().isNotEmpty() }

  /** Picks a main category, then a sub category, then scrolls to [scrollTo] and takes the picture. */
  private fun form(parent: String, child: String, scrollTo: String, name: String) {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle()
    rule.onNodeWithText(parent).performClick(); rule.waitForIdle()
    rule.onNodeWithText(child).performClick(); waitText(scrollTo); rule.waitForIdle()
    rule.onAllNodesWithText(scrollTo, substring = true).onFirst().performScrollTo(); rule.waitForIdle(); shot(name)
  }

  @Test fun plots_land() = form("Property", "Plots & Land", "Khata", "17_post_plots_land")
  @Test fun pg_room() = form("Property", "PG, Hostels & Single Rooms", "Sharing", "18_post_pg_room")
  @Test fun job_shop() = form("Jobs", "Shop Helper, Counter Staff & Salesman", "Shift", "19_post_job")
  @Test fun bike() = form("Vehicles", "Two-Wheelers (Bikes & Scooters)", "Km driven", "20_post_bike")
  @Test fun phone() = form("Mobiles & Tech", "Smartphones & Tablets", "Storage", "21_post_mobile")
  /** "Salesman" has the word "sale" inside it, but it is a job: it must ask for a salary per month, not a one-time price. */
  @Test fun salesman_job_asks_salary_per_month() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle()
    rule.onNodeWithText("Jobs").performClick(); rule.waitForIdle()
    rule.onNodeWithText("Shop Helper, Counter Staff & Salesman").performClick(); waitText("Salary"); rule.waitForIdle()
    rule.onNodeWithText("Per month").assertExists()
  }
  /** Plots are sold once: one price, no "per month", no deposit. */
  @Test fun plots_are_one_price() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle()
    rule.onNodeWithText("Property").performClick(); rule.waitForIdle()
    rule.onNodeWithText("Plots & Land").performClick(); waitText("Khata"); rule.waitForIdle()
    rule.onAllNodesWithText("Per month").assertCountEquals(0)
    rule.onAllNodesWithText("Deposit", substring = true).assertCountEquals(0)
  }
  @Test fun appliance() = form("Home Appliances & Furniture", "AC, Fridge, Washing Machine, TV, Inverter", "Brand", "22_post_appliance")
}
