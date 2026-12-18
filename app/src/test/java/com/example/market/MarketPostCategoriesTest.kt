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
 {"id":"veh_car","parent_id":"vehicles","name_en":"Cars","listing_kind":"item","min_price":0,"sort_order":8},
 {"id":"veh_commercial","parent_id":"vehicles","name_en":"Auto, Tempo, Pickup & Tractors","listing_kind":"item","min_price":0,"sort_order":8},
 {"id":"mobiles","parent_id":null,"name_en":"Mobiles & Tech","listing_kind":"item","min_price":0,"sort_order":9},
 {"id":"mob_phone","parent_id":"mobiles","name_en":"Smartphones & Tablets","listing_kind":"item","min_price":0,"sort_order":10},
 {"id":"mob_laptop","parent_id":"mobiles","name_en":"Laptops & Desktops","listing_kind":"item","min_price":0,"sort_order":10},
 {"id":"mob_camera","parent_id":"mobiles","name_en":"Cameras & Audio","listing_kind":"item","min_price":0,"sort_order":10},
 {"id":"appliances","parent_id":null,"name_en":"Home Appliances & Furniture","listing_kind":"item","min_price":0,"sort_order":11},
 {"id":"app_heavy","parent_id":"appliances","name_en":"AC, Fridge, Washing Machine, TV, Inverter","listing_kind":"item","min_price":0,"sort_order":12},
 {"id":"app_furniture","parent_id":"appliances","name_en":"Furniture","listing_kind":"item","min_price":0,"sort_order":12}]"""

/** Generated from supabase/migrations/20261220000000_marketplace_item_fields.sql (City Admin repo): the item questions as they will be live. */
private val ITEM_FIELDS = mapOf(
  "veh_two" to """[
   {"key":"vehicle_type","label_en":"Type","field_type":"select","options":["Bike","Scooter","Electric scooter","Electric bike","Moped"],"is_required":true,"placeholder_en":null},
   {"key":"brand","label_en":"Brand","field_type":"select","options":["Hero","Honda","Bajaj","TVS","Royal Enfield","Yamaha","Suzuki","KTM","Ather","Ola","Other"],"is_required":true,"placeholder_en":null},
   {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":true,"placeholder_en":"Example: Splendor Plus"},
   {"key":"year","label_en":"Year","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 2019"},
   {"key":"km_driven","label_en":"KM driven","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 25000"},
   {"key":"owners","label_en":"Owner","field_type":"select","options":["1st owner","2nd owner","3rd owner or more"],"is_required":true,"placeholder_en":null},
   {"key":"rc_available","label_en":"RC available","field_type":"yesno","options":null,"is_required":true,"placeholder_en":null},
   {"key":"insurance","label_en":"Insurance","field_type":"select","options":["Valid","Expired","Not sure"],"is_required":false,"placeholder_en":null},
   {"key":"loan_pending","label_en":"Bank loan pending","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "veh_car" to """[
   {"key":"brand","label_en":"Brand","field_type":"select","options":["Maruti Suzuki","Hyundai","Tata","Mahindra","Toyota","Honda","Kia","Renault","Ford","Volkswagen","Skoda","MG","Nissan","Other"],"is_required":true,"placeholder_en":null},
   {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":true,"placeholder_en":"Example: Swift VXI"},
   {"key":"year","label_en":"Year","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 2018"},
   {"key":"km_driven","label_en":"KM driven","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 60000"},
   {"key":"fuel","label_en":"Fuel","field_type":"select","options":["Petrol","Diesel","CNG","Petrol + CNG","Electric"],"is_required":true,"placeholder_en":null},
   {"key":"gear","label_en":"Gear","field_type":"select","options":["Manual","Automatic"],"is_required":false,"placeholder_en":null},
   {"key":"owners","label_en":"Owner","field_type":"select","options":["1st owner","2nd owner","3rd owner or more"],"is_required":true,"placeholder_en":null},
   {"key":"rc_available","label_en":"RC available","field_type":"yesno","options":null,"is_required":true,"placeholder_en":null},
   {"key":"insurance","label_en":"Insurance","field_type":"select","options":["Comprehensive","Third party only","Expired","Not sure"],"is_required":false,"placeholder_en":null},
   {"key":"loan_pending","label_en":"Bank loan pending","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "veh_commercial" to """[
   {"key":"vehicle_type","label_en":"Type","field_type":"select","options":["Passenger auto","Goods auto","Tempo / Mini truck","Pickup","Tractor","Trailer / Trolley","Harvester","Other"],"is_required":true,"placeholder_en":null},
   {"key":"brand","label_en":"Brand","field_type":"select","options":["Mahindra","Bajaj","Piaggio (Ape)","Tata","Ashok Leyland","Eicher","Swaraj","Sonalika","John Deere","New Holland","Massey Ferguson","Kubota","Other"],"is_required":true,"placeholder_en":null},
   {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":false,"placeholder_en":"Example: Arjun 605"},
   {"key":"year","label_en":"Year","field_type":"number","options":null,"is_required":true,"placeholder_en":"Example: 2017"},
   {"key":"km_driven","label_en":"KM driven","field_type":"number","options":null,"is_required":false,"placeholder_en":"Example: 40000"},
   {"key":"hours_used","label_en":"Hours used (tractor)","field_type":"number","options":null,"is_required":false,"placeholder_en":"Example: 1500"},
   {"key":"fuel","label_en":"Fuel","field_type":"select","options":["Diesel","Petrol","CNG","Electric"],"is_required":true,"placeholder_en":null},
   {"key":"owners","label_en":"Owner","field_type":"select","options":["1st owner","2nd owner","3rd owner or more"],"is_required":true,"placeholder_en":null},
   {"key":"rc_available","label_en":"RC available","field_type":"yesno","options":null,"is_required":true,"placeholder_en":null},
   {"key":"permit","label_en":"Permit","field_type":"select","options":["Goods permit","Passenger permit","No permit","Not needed"],"is_required":false,"placeholder_en":null},
   {"key":"insurance","label_en":"Insurance","field_type":"select","options":["Valid","Expired","Not sure"],"is_required":false,"placeholder_en":null},
   {"key":"loan_pending","label_en":"Bank loan pending","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "mob_phone" to """[
   {"key":"device_type","label_en":"Type","field_type":"select","options":["Phone","Tablet"],"is_required":true,"placeholder_en":null},
   {"key":"brand","label_en":"Brand","field_type":"select","options":["Samsung","Apple (iPhone / iPad)","Vivo","Oppo","Realme","Redmi / Xiaomi","OnePlus","Motorola","iQOO","Nothing","Google Pixel","Other"],"is_required":true,"placeholder_en":null},
   {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":true,"placeholder_en":"Example: Galaxy A35"},
   {"key":"storage","label_en":"Storage","field_type":"select","options":["32 GB or less","64 GB","128 GB","256 GB","512 GB or more"],"is_required":false,"placeholder_en":null},
   {"key":"ram","label_en":"RAM","field_type":"select","options":["2 GB","3 GB","4 GB","6 GB","8 GB","12 GB or more"],"is_required":false,"placeholder_en":null},
   {"key":"age","label_en":"How old","field_type":"select","options":["Less than 6 months","6-12 months","1-2 years","2-5 years","5+ years"],"is_required":false,"placeholder_en":null},
   {"key":"screen","label_en":"Screen","field_type":"select","options":["No scratches","Small scratches","Cracked"],"is_required":false,"placeholder_en":null},
   {"key":"bill_available","label_en":"Bill available","field_type":"yesno","options":null,"is_required":true,"placeholder_en":null},
   {"key":"box_available","label_en":"Box available","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null},
   {"key":"under_warranty","label_en":"Under warranty","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "mob_laptop" to """[
   {"key":"device_type","label_en":"Type","field_type":"select","options":["Laptop","Desktop / PC","All-in-one","Monitor"],"is_required":true,"placeholder_en":null},
   {"key":"brand","label_en":"Brand","field_type":"select","options":["HP","Dell","Lenovo","Asus","Acer","Apple (MacBook / iMac)","MSI","Samsung","Assembled PC","Other"],"is_required":true,"placeholder_en":null},
   {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":false,"placeholder_en":"Example: IdeaPad Slim 3"},
   {"key":"processor","label_en":"Processor","field_type":"select","options":["Intel i3","Intel i5","Intel i7 / i9","AMD Ryzen 3","AMD Ryzen 5","AMD Ryzen 7 / 9","Apple M series","Celeron / Pentium","Other"],"is_required":false,"placeholder_en":null},
   {"key":"ram","label_en":"RAM","field_type":"select","options":["4 GB","8 GB","16 GB","32 GB or more"],"is_required":false,"placeholder_en":null},
   {"key":"storage","label_en":"Storage","field_type":"select","options":["128 GB SSD","256 GB SSD","512 GB SSD","1 TB SSD or more","Hard disk (HDD) only"],"is_required":false,"placeholder_en":null},
   {"key":"age","label_en":"How old","field_type":"select","options":["Less than 6 months","6-12 months","1-2 years","2-5 years","5+ years"],"is_required":false,"placeholder_en":null},
   {"key":"bill_available","label_en":"Bill available","field_type":"yesno","options":null,"is_required":true,"placeholder_en":null},
   {"key":"charger_included","label_en":"Charger included","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null},
   {"key":"under_warranty","label_en":"Under warranty","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "mob_camera" to """[
   {"key":"item_type","label_en":"Type","field_type":"select","options":["DSLR / Mirrorless camera","Camera lens","Action camera","Drone","Speaker / Home theatre","DJ / Sound system","Headphones / Earbuds","CCTV camera","Other"],"is_required":true,"placeholder_en":null},
   {"key":"brand","label_en":"Brand","field_type":"text","options":null,"is_required":true,"placeholder_en":"Example: Canon, JBL, Sony"},
   {"key":"model","label_en":"Model","field_type":"text","options":null,"is_required":false,"placeholder_en":"Example: EOS 1500D"},
   {"key":"age","label_en":"How old","field_type":"select","options":["Less than 6 months","6-12 months","1-2 years","2-5 years","5+ years"],"is_required":false,"placeholder_en":null},
   {"key":"comes_with","label_en":"Comes with","field_type":"text","options":null,"is_required":false,"placeholder_en":"Example: charger, bag, 2 batteries"},
   {"key":"bill_available","label_en":"Bill available","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null},
   {"key":"under_warranty","label_en":"Under warranty","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "app_heavy" to """[
   {"key":"appliance_type","label_en":"Type","field_type":"select","options":["AC","Fridge","Washing machine","TV","Inverter / Battery","Air cooler","Water purifier","Microwave / Oven","Geyser","Other"],"is_required":true,"placeholder_en":null},
   {"key":"brand","label_en":"Brand","field_type":"text","options":null,"is_required":true,"placeholder_en":"Example: LG, Samsung, Voltas"},
   {"key":"capacity","label_en":"Size / capacity","field_type":"text","options":null,"is_required":false,"placeholder_en":"Example: 1.5 ton, 190 L, 43 inch, 7 kg"},
   {"key":"age","label_en":"How old","field_type":"select","options":["Less than 6 months","6-12 months","1-2 years","2-5 years","5+ years"],"is_required":false,"placeholder_en":null},
   {"key":"working","label_en":"Working condition","field_type":"select","options":["Working perfectly","Needs small repair","Not working (for parts)"],"is_required":true,"placeholder_en":null},
   {"key":"star_rating","label_en":"Star rating","field_type":"select","options":["1 star","2 star","3 star","4 star","5 star","No rating"],"is_required":false,"placeholder_en":null},
   {"key":"under_warranty","label_en":"Under warranty","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null},
   {"key":"bill_available","label_en":"Bill available","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null},
   {"key":"can_deliver","label_en":"Seller can deliver","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
  "app_furniture" to """[
   {"key":"furniture_type","label_en":"Type","field_type":"select","options":["Sofa","Bed / Cot","Mattress","Dining table","Wardrobe / Almirah","Table / Desk","Chairs","Shelf / Rack","Office furniture","Other"],"is_required":true,"placeholder_en":null},
   {"key":"material","label_en":"Material","field_type":"select","options":["Wood","Engineered wood","Steel / Metal","Plastic","Cane / Bamboo","Glass","Other"],"is_required":false,"placeholder_en":null},
   {"key":"size","label_en":"Size","field_type":"text","options":null,"is_required":false,"placeholder_en":"Example: 3 seater, 6 x 4 ft"},
   {"key":"age","label_en":"How old","field_type":"select","options":["Less than 6 months","6-12 months","1-2 years","2-5 years","5+ years"],"is_required":false,"placeholder_en":null},
   {"key":"can_deliver","label_en":"Seller can deliver","field_type":"yesno","options":null,"is_required":false,"placeholder_en":null}]""",
)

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
  in ITEM_FIELDS -> ITEM_FIELDS.getValue(cat)
  else -> "[]"
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class MarketPostCategoriesTest {
  @get:Rule val rule = createComposeRule()
  private lateinit var session: UserSessionManager
  /** true = the database before the "item fields" SQL: it has no placeholder_en column, so asking for it fails. */
  @Volatile private var oldDb = false

  @Before fun setup() {
    val fake = OkHttpClient.Builder().addInterceptor { chain ->
      val u = chain.request().url; val p = u.encodedPath
      if (oldDb && u.queryParameter("select").orEmpty().contains("placeholder_en")) {
        return@addInterceptor Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(400).message("Bad Request")
          .body("""{"code":"42703","message":"column mp_category_fields.placeholder_en does not exist"}""".toResponseBody("application/json".toMediaType())).build()
      }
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
  @Test fun bike() = form("Vehicles", "Two-Wheelers (Bikes & Scooters)", "Owner", "20_post_bike")
  @Test fun car() = form("Vehicles", "Cars", "Fuel", "20b_post_car")
  @Test fun tractor_auto() = form("Vehicles", "Auto, Tempo, Pickup & Tractors", "Hours used", "20c_post_tractor_auto")
  @Test fun phone() = form("Mobiles & Tech", "Smartphones & Tablets", "Screen", "21_post_mobile")
  @Test fun laptop() = form("Mobiles & Tech", "Laptops & Desktops", "Processor", "21b_post_laptop")
  @Test fun camera_audio() = form("Mobiles & Tech", "Cameras & Audio", "Comes with", "21c_post_camera_audio")
  @Test fun furniture() = form("Home Appliances & Furniture", "Furniture", "Material", "22b_post_furniture")

  /** The model year must be a real one; the example text helps the seller. */
  @Test fun bike_year_must_be_real() {
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle()
    rule.onNodeWithText("Vehicles").performClick(); rule.waitForIdle()
    rule.onNodeWithText("Two-Wheelers (Bikes & Scooters)").performClick(); waitText("KM driven"); rule.waitForIdle()
    rule.onAllNodesWithText("Example: Splendor Plus").assertCountEquals(1)
    val max = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) + 1
    val yearBox = hasSetTextAction() and hasText("Example: 2019")
    rule.onNode(yearBox).performScrollTo().performTextInput("2099"); rule.waitForIdle()
    rule.onNodeWithText("Enter a year from 1950 to $max").assertExists()
    shot("20d_post_bike_wrong_year")
    rule.onNode(hasSetTextAction() and hasText("2099")).performTextReplacement("2019"); rule.waitForIdle()
    rule.onAllNodesWithText("Enter a year from 1950 to $max").assertCountEquals(0)
  }

  /** Before the SQL runs there is no example text column: the questions must still show. */
  @Test fun old_database_still_shows_the_questions() {
    oldDb = true
    rule.setContent { SndmartTheme { MarketPostScreen(session, {}, {}) } }
    waitText("What are you posting"); rule.waitForIdle()
    rule.onNodeWithText("Vehicles").performClick(); rule.waitForIdle()
    rule.onNodeWithText("Cars").performClick(); waitText("Fuel"); rule.waitForIdle()
    rule.onNodeWithText("RC available *").assertExists()
  }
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
