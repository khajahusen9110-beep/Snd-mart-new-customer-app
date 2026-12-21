package com.example.hub

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.City
import com.example.data.remote.SupabaseApi
import com.example.data.remote.SupabaseClient
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.screens.BrowsingMode
import com.example.ui.screens.HomeRequest
import com.example.ui.screens.HomeScreen
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

/** Food opened from a tile on the all-in-one home: only Food, no old Grocery/Food/Market/Deals tabs, and back goes home. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class HubSectionPageTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var repo: SndmartRepository
    private val city = City(id = "a5cd2248-f0f9-41b4-ad54-a31293a8257f", name = "Sindhanur", state = "Karnataka")

    @Before fun setup() {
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
        val session = UserSessionManager(ApplicationProvider.getApplicationContext<Context>())
        session.setSelectedCity(city)
        repo = SndmartRepository(api = api, sessionManager = session)
    }

    private fun settle() {
        repeat(30) {
            rule.mainClock.advanceTimeBy(100)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
    }

    private fun food(onExit: (() -> Unit)?) {
        rule.mainClock.autoAdvance = false // the home's rotating search hint never goes idle
        HomeRequest.mode = BrowsingMode.HOTELS
        rule.setContent {
            HomeScreen(
                repository = repo, selectedCity = city, deliveryAddressLabel = "Gandhi Nagar", onCityChangeRequested = {},
                onNavigateToCart = {}, onNavigateToHotelMenu = { _, _ -> }, onNavigateToMarket = {}, onNavigateToDeals = {},
                onExitSection = onExit,
            )
        }
        settle()
    }

    @Test fun foodFromHomeTileShowsOnlyFood() {
        var exits = 0
        food { exits++ }
        assertEquals(0, rule.onAllNodesWithTag("home_mode_toggle").fetchSemanticsNodes().size) // no old section tabs
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/hub/11_food_from_home_tile.png")
        rule.onNodeWithTag("hotels_back_button").performClick()
        settle()
        assertEquals(1, exits) // the back arrow returns to the all-in-one home
    }

    @Test fun foodOpenedElsewhereKeepsTheTabs() {
        food(null)
        assertEquals(1, rule.onAllNodesWithTag("home_mode_toggle").fetchSemanticsNodes().size)
    }
}
