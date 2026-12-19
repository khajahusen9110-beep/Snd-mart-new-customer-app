package com.example.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.*
import com.example.data.remote.SupabaseApi
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.FoodListFilters
import com.example.util.MenuDietFilter
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Response
import java.lang.reflect.Proxy

/** Renders the new food screens with sample data (photos are blank: no images are bundled with the app). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h1500dp-xxhdpi", sdk = [36])
class FoodScreensPreviewTest {
    @get:Rule val rule = createComposeRule()

    private fun repo(): SndmartRepository {
        val context: Context = ApplicationProvider.getApplicationContext()
        val api = Proxy.newProxyInstance(SupabaseApi::class.java.classLoader, arrayOf(SupabaseApi::class.java)) { _, _, _ ->
            Response.success(emptyList<Any>())
        } as SupabaseApi
        return SndmartRepository(api = api, sessionManager = UserSessionManager(context))
    }

    private fun dish(id: String, name: String, price: Double, veg: Boolean, featured: Boolean = false, desc: String? = null, mrp: Double? = null) =
        ResolvedProduct(
            baseProduct = Product(id = id, name = name, price = price, isVeg = veg, isFeatured = featured, description = desc, vendorId = "v1"),
            effectivePrice = price,
            effectiveMrp = mrp,
            effectiveStock = 50,
            effectiveIsAvailable = true
        )

    private fun state(favs: Set<String> = setOf("v1")) = FoodListingState(
        filters = FoodListFilters(ratingFourPlus = true),
        setFilters = {},
        ratings = mapOf("v1" to (4.3 to 128), "v2" to (4.1 to 54), "v3" to (0.0 to 0)),
        distancesKm = mapOf("v1" to 1.8, "v2" to 3.4),
        favourites = favs,
        vegMode = false,
        setVegMode = {},
        toggleFavourite = {}
    )

    @Test
    fun food_home() {
        val r = repo()
        val s = state()
        rule.setContent {
            SndmartTheme {
                Column(
                    Modifier.fillMaxSize().background(BackgroundLight).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(shape = RoundedCornerShape(14.dp), color = Color.White, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Icon(Icons.Default.Search, contentDescription = null, tint = NaturalPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Search \"biryani\"", color = TextMuted, fontSize = 15.sp)
                        }
                    }
                    FoodMindCategories(
                        categories = listOf("Biryani", "Pizza", "Burger", "Dosa", "Rolls", "Cake", "Thali", "Chinese")
                            .mapIndexed { i, n -> Category(id = "c$i", name = n) },
                        selectedName = "Biryani",
                        onSelect = {}
                    )
                    FoodFilterChipsBar(state = s)
                    ListingSectionHeader("2 restaurants")
                    RestaurantListingCard(
                        vendor = Vendor(id = "v1", name = "Bawarchi Family Restaurant", isFeatured = true, effectivePriceTier = "medium", address = "Station Road, Sindhanur"),
                        repository = r,
                        rating = 4.3 to 128,
                        distanceKm = 1.8,
                        offerText = "50% OFF up to ₹100",
                        isFavourite = true,
                        onToggleFavourite = {},
                        onClick = {}
                    )
                    RestaurantListingCard(
                        vendor = Vendor(id = "v2", name = "Udupi Grand", effectivePriceTier = "low_budget", address = "Gandhi Circle", isOpen = false, openingTime = "07:00:00", closingTime = "22:00:00"),
                        repository = r,
                        rating = 4.1 to 54,
                        distanceKm = 3.4,
                        offerText = "50% OFF up to ₹100",
                        isFavourite = false,
                        onToggleFavourite = {},
                        onClick = {}
                    )
                }
            }
        }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/food_home_new.png")
    }

    @Test
    fun restaurant_page() {
        rule.setContent {
            SndmartTheme {
                Box(Modifier.fillMaxSize().background(BackgroundLight)) {
                    Column(
                        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RestaurantInfoCard(
                            name = "Bawarchi Family Restaurant",
                            rating = 4.3 to 128,
                            isOpen = true,
                            hoursLabel = "11:00 AM - 11:00 PM",
                            address = "Station Road, Sindhanur",
                            cuisines = listOf("Biryani", "Starters", "Tandoor", "Chinese"),
                            distanceKm = 1.8,
                            offers = listOf("50% OFF up to ₹100 · use SND50", "Free delivery above ₹199"),
                            priceTier = "medium"
                        )
                        MenuFilterChips(diet = MenuDietFilter.ALL, onDiet = {}, bestsellerOnly = false, onBestseller = {})
                        Text("Biryani (3)", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                        Column {
                            MenuDishRow(
                                product = dish("d1", "Chicken Dum Biryani", 220.0, veg = false, featured = true,
                                    desc = "Slow-cooked basmati rice layered with tender chicken, saffron and fried onions. Serves 1.", mrp = 260.0),
                                quantityInCart = 1, isHotelActive = true, vendorSlots = emptyList(),
                                onIncrease = {}, onDecrease = {}, onView = {}
                            )
                            MenuDishRow(
                                product = dish("d2", "Paneer Biryani", 180.0, veg = true,
                                    desc = "Fragrant rice with paneer cubes, mint and whole spices, with raita."),
                                quantityInCart = 0, isHotelActive = true, vendorSlots = emptyList(),
                                onIncrease = {}, onDecrease = {}, onView = {}
                            )
                            MenuDishRow(
                                product = dish("d3", "Egg Biryani", 150.0, veg = false),
                                quantityInCart = 0, isHotelActive = true, vendorSlots = emptyList(),
                                onIncrease = {}, onDecrease = {}, onView = {}
                            )
                        }
                    }
                    MenuBrowseButton(onClick = {}, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 24.dp))
                }
            }
        }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/food_restaurant_page_new.png")
    }

    @Test
    fun budget_shelves() {
        val r = repo()
        rule.mainClock.autoAdvance = false
        val lux = listOf(
            Vendor(id = "l1", name = "The Royal Darbar", effectivePriceTier = "luxury", latitude = 15.77, longitude = 76.46),
            Vendor(id = "l2", name = "Taj Grand Kitchen", effectivePriceTier = "luxury", latitude = 15.78, longitude = 76.47)
        )
        val med = listOf(
            Vendor(id = "m1", name = "Bawarchi Family Restaurant", effectivePriceTier = "medium", latitude = 15.775, longitude = 76.462),
            Vendor(id = "m2", name = "Spice Junction", effectivePriceTier = "medium", isOpen = false)
        )
        val low = listOf(
            Vendor(id = "b1", name = "Udupi Grand", effectivePriceTier = "low_budget", latitude = 15.771, longitude = 76.461),
            Vendor(id = "b2", name = "Annapurna Mess", effectivePriceTier = "low_budget")
        )
        val listing = FoodListingState(
            filters = FoodListFilters(), setFilters = {},
            ratings = mapOf("l1" to (4.6 to 210), "l2" to (4.4 to 95), "m1" to (4.3 to 128), "m2" to (4.0 to 40), "b1" to (4.1 to 54), "b2" to (3.9 to 22)),
            distancesKm = emptyMap(), favourites = emptySet(), vegMode = false, setVegMode = {}, toggleFavourite = {},
            customerLatLng = 15.765 to 76.455
        )
        rule.setContent {
            SndmartTheme {
                Column(Modifier.fillMaxSize().background(BackgroundLight).padding(horizontal = 16.dp, vertical = 12.dp)) {
                    BudgetShelves(
                        shelves = mapOf(PriceTier.LUXURY to lux, PriceTier.MEDIUM to med, PriceTier.LOW_BUDGET to low),
                        meta = FoodHomeMeta(lowThreshold = 120.0, highThreshold = 250.0, tierCounts = TierCounts(luxury = 4, medium = 12, lowBudget = 9)),
                        city = null,
                        repository = r,
                        listing = listing,
                        onSeeAll = {},
                        onOpen = {}
                    )
                }
            }
        }
        rule.mainClock.advanceTimeBy(1100)
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/food_budget_shelves_new.png")
    }

    @Test
    fun offer_popup_and_unlocked_banner() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            SndmartTheme {
                Box(Modifier.fillMaxSize().background(Color(0x99000000))) {
                    ConfettiBurst(modifier = Modifier.fillMaxSize())
                    Column(
                        Modifier.fillMaxSize().padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        OfferCard(
                            headline = "50% OFF up to ₹100",
                            terms = "On orders above ₹199 · Valid till 31 Dec, 11:59 PM · Once per customer",
                            code = "SND50",
                            copied = false,
                            soundsOn = true,
                            onToggleSound = {},
                            onCopy = {},
                            onDismiss = {},
                            ctaLabel = "Start ordering"
                        )
                        DiscountUnlockedCard(title = "Free delivery unlocked!", subtitle = "Your cart is above ₹199")
                        Box(Modifier.padding(horizontal = 16.dp)) {
                            UnlockNudge("Add ₹60 more to unlock 50% OFF up to ₹100")
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeBy(900)
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/food_offer_popups_new.png")
    }
}
