package com.example.hub

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.model.PromoBanner
import com.example.data.model.StoreListItem
import com.example.data.model.Vendor
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.GovtJob
import com.example.data.repository.MarketCategory
import com.example.data.repository.MarketListing
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.screens.hub.*
import com.example.ui.screens.market.*
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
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

private fun post(id: String, title: String, price: Double, period: String, cat: String, catName: String, kind: String, km: Double, where: String, seller: String) =
    MarketListing(
        id = id, title = title, price = price, period = period, condition = null, locality = where, categoryName = catName, sellerName = seller,
        sellerVerified = true, distanceKm = km, coverUrl = null, hasVideo = false, badges = listOf("phone_verified"), needsConfirmation = false,
        kind = kind, categoryId = cat,
    )

private val LOCAL_CATS = listOf(
    MarketCategory("jobs", null, "Jobs", "job", 0.0),
    MarketCategory("job_local_construction", "jobs", "Construction & Mason Helper", "job", 0.0),
    MarketCategory("job_local_farm", "jobs", "Farm Work", "job", 0.0),
    MarketCategory("job_local_loading", "jobs", "Loading & Unloading", "job", 0.0),
    MarketCategory("job_local_other", "jobs", "Other Daily Work", "job", 0.0),
    MarketCategory("job_shop", "jobs", "Shop Helper, Counter Staff & Salesman", "job", 0.0),
    MarketCategory("job_driver", "jobs", "Driver & Delivery", "job", 0.0),
)
private val TYPES = mapOf(
    "job_local_construction" to "local", "job_local_farm" to "local", "job_local_loading" to "local", "job_local_other" to "local",
    "job_shop" to "private", "job_driver" to "private",
)
private val JOBS = listOf(
    post("j1", "Construction, 2 people", 700.0, "day", "job_local_construction", "Construction & Mason Helper", "job", 0.6, "Gandhi Nagar", "Mallikarjun"),
    post("j2", "Paddy cutting, 6 people", 550.0, "day", "job_local_farm", "Farm Work", "job", 3.2, "Raichur Road", "Shivappa"),
    post("j3", "Lorry unloading, 4 people", 600.0, "day", "job_local_loading", "Loading & Unloading", "job", 1.4, "APMC Yard", "Sri Traders"),
    post("j4", "Billing staff - Shree Hotel", 12000.0, "month", "job_shop", "Shop Helper, Counter Staff & Salesman", "job", 1.1, "Main Road", "Shree Hotel"),
    post("j5", "Delivery boy, own bike", 11000.0, "month", "job_driver", "Driver & Delivery", "job", 2.0, "KHB Colony", "Fresh Mart"),
)
private val GOVT = listOf(
    GovtJob("g1", "Village Accountant (Grama Adalitha Adhikari)", "Revenue Department, Karnataka", "karnataka", 1000, "2026-12-15", "2027-01-20",
        "Written exam", "18 to 35 years", "PUC pass", "Rs 500 (SC/ST Rs 250)", "https://kea.kar.nic.in/va2026", "kea.kar.nic.in", "2026-12-20"),
    GovtJob("g2", "Constable (GD)", "Staff Selection Commission", "central", 39481, "2026-12-05", "2026-12-31",
        "Computer test + physical", "18 to 23 years", "10th pass", "Rs 100", "https://ssc.gov.in/gd2026", "ssc.gov.in", "2026-12-20"),
    GovtJob("g3", "Clerk (CRP XVI)", "IBPS", "bank", 6128, "2026-12-10", "2027-01-05",
        null, "20 to 28 years", "Any degree", "Rs 850", "https://www.ibps.in/crp-clerk", "www.ibps.in", "2026-12-19"),
)
private val PROPERTY = listOf(
    post("p1", "2 BHK house for rent, Gandhi Nagar", 6500.0, "month", "rent_house", "House for rent", "property", 0.8, "Gandhi Nagar", "Basavaraj K"),
    post("p2", "Shop for rent, Main Road", 9500.0, "month", "rent_shop", "Shop for rent", "property", 1.3, "Main Road", "Ramesh P"),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class HubJobsScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var session: UserSessionManager
    private lateinit var repo: SndmartRepository

    @Before fun setup() {
        // Nothing is loaded from a server here: the screens get sample data, and any other call answers "[]".
        val fake = OkHttpClient.Builder().addInterceptor { chain ->
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body("[]".toResponseBody("application/json".toMediaType())).build()
        }.build()
        val api = Retrofit.Builder().baseUrl("https://fake.example/").client(fake)
            .addConverterFactory(MoshiConverterFactory.create(SupabaseClient.moshi)).build().create(SupabaseApi::class.java)
        val f = SupabaseClient::class.java.getDeclaredField("api\$delegate"); f.isAccessible = true
        val lz = f.get(SupabaseClient)!!
        lz.javaClass.getDeclaredField("_value").apply { isAccessible = true; set(lz, api) }
        lz.javaClass.getDeclaredField("initializer").apply { isAccessible = true; set(lz, null) }
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        session = UserSessionManager(ctx)
        session.saveSession("tok", "ref", "11111111-1111-4111-8111-111111111111", "me@example.com", "Me", "9876543210")
        session.setSelectedCity(City(id = "a5cd2248-f0f9-41b4-ad54-a31293a8257f", name = "Sindhanur", state = "Karnataka"))
        repo = SndmartRepository(api = api, sessionManager = session)
    }

    private fun shot(name: String) = rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/hub/$name.png")
    @OptIn(ExperimentalRoborazziApi::class)
    private fun screen(name: String) = captureScreenRoboImage(filePath = "src/test/screenshots/hub/$name.png")
    private fun settle() { rule.mainClock.advanceTimeBy(1500); rule.waitForIdle() }

    private val noop = HubActions({}, {}, { _, _ -> }, {}, {}, {}, {}, {}, {}, {})
    private val hubPreview = HubPreviewData(
        banners = listOf(PromoBanner(id = "b1", title = "Free delivery above Rs 199", subtitle = "On food and groceries, this week", placement = "both")),
        reorders = listOf(Reorder("v1", "Shree Hotel", false, 240.0), Reorder("s1", "Fresh Mart", true, 612.0)),
        hotels = listOf(Vendor(id = "v1", name = "Shree Hotel", address = "Main Road"), Vendor(id = "v2", name = "Annapurna Veg", address = "Gandhi Circle")),
        stores = listOf(StoreListItem("s1", "Fresh Mart", null, "KHB Colony", "c", "Grocery", 1.2, true, true)),
        jobs = JOBS.take(2), govt = GOVT.take(1), property = PROPERTY,
    )

    @Test fun hubHome() {
        rule.setContent { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true), preview = hubPreview) }
        settle(); shot("01_hub_home_top")
        rule.onNodeWithTag("hub_home").performScrollToKey("food"); settle(); shot("02_hub_home_food_stores")
        rule.onNodeWithTag("hub_home").performScrollToKey("jobs"); settle(); shot("03_hub_home_jobs_property")
        rule.onNodeWithTag("hub_home").performScrollToKey("foot"); settle(); shot("04_hub_home_bottom")
    }

    @Test fun jobsTabs() {
        val sample = JobsSample(LOCAL_CATS, TYPES, JOBS, GOVT)
        var tab by androidx.compose.runtime.mutableStateOf(JobsTab.Local)
        rule.setContent {
            androidx.compose.runtime.key(tab) { JobsScreen(session, {}, {}, {}, {}, sample = sample, startTab = tab) }
        }
        settle(); shot("05_jobs_local_work")
        tab = JobsTab.Private; settle(); shot("06_jobs_private")
        tab = JobsTab.Government; settle(); shot("07_jobs_government")
    }

    @Test fun govtSheet() {
        rule.setContent { GovtJobSheet(GOVT[0], {}, {}) }
        settle(); screen("08_govt_job_sheet")
    }

    @Test fun voiceSheet() {
        rule.setContent {
            VoicePostSheet(LOCAL_CATS.filter { TYPES[it.id] == "local" }, {}, {}, {}, startHeard = "Naale ibbaru kooli beku gaare kelasa, dina 700 rupayi, Ward 12")
        }
        settle(); screen("09_voice_post_heard")
    }
}
