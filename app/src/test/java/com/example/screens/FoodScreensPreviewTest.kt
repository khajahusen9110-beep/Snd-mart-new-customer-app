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
}
