package com.example.hub

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.model.PromoBanner
import com.example.data.model.StoreListItem
import com.example.data.model.Vendor
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.MarketListing
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.screens.hub.*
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

private fun post(id: String, title: String, price: Double, period: String, cat: String, catName: String, kind: String, km: Double, where: String, seller: String) =
    MarketListing(
        id = id, title = title, price = price, period = period, condition = null, locality = where, categoryName = catName, sellerName = seller,
        sellerVerified = true, distanceKm = km, coverUrl = null, hasVideo = false, badges = listOf("phone_verified"), needsConfirmation = false,
        kind = kind, categoryId = cat,
    )

private val PROPERTY = listOf(
    post("p1", "2 BHK house for rent, Gandhi Nagar", 6500.0, "month", "rent_house", "House for rent", "property", 0.8, "Gandhi Nagar", "Basavaraj K"),
    post("p2", "Shop for rent, Main Road", 9500.0, "month", "rent_shop", "Shop for rent", "property", 1.3, "Main Road", "Ramesh P"),
)

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class HubHomeScreenshotTest {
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
    private fun settle() { rule.mainClock.advanceTimeBy(1500); rule.waitForIdle() }

    private val noop = HubActions({}, {}, { _, _ -> }, {}, {}, {}, {}, {})
    private val hubPreview = HubPreviewData(
        banners = listOf(PromoBanner(id = "b1", title = "Free delivery above Rs 199", subtitle = "On food and groceries, this week", placement = "both")),
        reorders = listOf(Reorder("v1", "Shree Hotel", false, 240.0), Reorder("s1", "Fresh Mart", true, 612.0)),
        hotels = listOf(Vendor(id = "v1", name = "Shree Hotel", address = "Main Road"), Vendor(id = "v2", name = "Annapurna Veg", address = "Gandhi Circle")),
        stores = listOf(StoreListItem("s1", "Fresh Mart", null, "KHB Colony", "c", "Grocery", 1.2, true, true)),
        property = PROPERTY,
    )

    @Test fun hubHome() {
        rule.setContent { HubHomeScreen(repo, noop, HubTiles(storesAreShops = true), preview = hubPreview) }
        settle(); shot("01_hub_home_top")
        rule.onNodeWithTag("hub_home").performScrollToKey("food"); settle(); shot("02_hub_home_food_stores")
        rule.onNodeWithTag("hub_home").performScrollToKey("property"); settle(); shot("03_hub_home_property")
        rule.onNodeWithTag("hub_home").performScrollToKey("foot"); settle(); shot("04_hub_home_bottom")
    }
}
