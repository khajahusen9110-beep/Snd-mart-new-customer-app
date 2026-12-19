package com.example.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.FloatingCartButton
import com.example.ui.components.ProductImage
import com.example.ui.components.ProductImagePreview
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.util.CategoryTabState
import com.example.util.FoodListFilters
import com.example.util.MenuDietFilter
import com.example.util.filterMenuItems
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import retrofit2.Response
import java.lang.reflect.Proxy

/**
 * Ten phone-size screens of the new food section, built from the app's real components with sample
 * data. Photos are simple drawn food illustrations (FoodArtPainter), not real restaurant photos.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class FoodPhoneScreensTest {
    @get:Rule val rule = createComposeRule()

    @Before fun art() { ProductImagePreview.painterFor = { foodArtFor(it) } }
    @After fun noArt() { ProductImagePreview.painterFor = null }

    private fun repo(): SndmartRepository {
        val context: Context = ApplicationProvider.getApplicationContext()
        val api = Proxy.newProxyInstance(SupabaseApi::class.java.classLoader, arrayOf(SupabaseApi::class.java)) { _, _, _ ->
            Response.success(emptyList<Any>())
        } as SupabaseApi
        return SndmartRepository(api = api, sessionManager = UserSessionManager(context))
    }

    // ---------------- sample data ----------------
    private fun v(id: String, name: String, tier: String, art: String, address: String, featured: Boolean = false, open: Boolean = true) =
        Vendor(id = id, name = name, effectivePriceTier = tier, bannerUrl = "art://$art/${id.hashCode() % 7}",
            address = address, isFeatured = featured, isOpen = open, openingTime = if (open) null else "07:00:00", closingTime = if (open) null else "22:00:00")

    private val luxury = listOf(
        v("l1", "The Royal Darbar", "luxury", "biryani", "MG Road", featured = true),
        v("l2", "Taj Grand Kitchen", "luxury", "thali", "Station Road"),
        v("l3", "Saffron Skies", "luxury", "curry", "Lake View"),
        v("l4", "Maharaja Courtyard", "luxury", "pizza", "Civil Lines", open = false)
    )
    private val medium = listOf(
        v("m1", "Bawarchi Family Restaurant", "medium", "biryani", "Station Road, Sindhanur", featured = true),
        v("m2", "Spice Junction", "medium", "noodles", "Bus Stand Road"),
        v("m3", "Pizza Corner", "medium", "pizza", "Gandhi Circle"),
        v("m4", "Burger Point", "medium", "burger", "College Road", open = false)
    )
    private val low = listOf(
        v("b1", "Udupi Grand", "low_budget", "dosa", "Gandhi Circle"),
        v("b2", "Annapurna Mess", "low_budget", "thali", "Market Road"),
        v("b3", "Rolls & More", "low_budget", "rolls", "Bus Stand"),
        v("b4", "Sweet Treats Bakery", "low_budget", "cake", "Main Bazaar", open = false)
    )
    private val all = luxury + medium + low
    private val meta = FoodHomeMeta(lowThreshold = 120.0, highThreshold = 250.0, tierCounts = TierCounts(luxury = 4, medium = 12, lowBudget = 9))
    private val coupon = Coupon(id = "c1", code = "SND50", discountType = "percentage", discountValue = 50.0, maxDiscountAmount = 100.0, minOrderAmount = 599.0)

    private fun listing(filters: FoodListFilters = FoodListFilters(), veg: Boolean = false) = FoodListingState(
        filters = filters, setFilters = {},
        ratings = mapOf(
            "l1" to (4.6 to 210), "l2" to (4.4 to 95), "l3" to (4.5 to 61), "l4" to (4.2 to 30),
            "m1" to (4.3 to 128), "m2" to (4.0 to 40), "m3" to (4.1 to 77), "m4" to (3.9 to 19),
            "b1" to (4.1 to 54), "b2" to (4.2 to 88), "b3" to (3.8 to 12), "b4" to (0.0 to 0)
        ),
        distancesKm = mapOf("l1" to 2.4, "l2" to 3.1, "l3" to 4.2, "l4" to 5.0, "m1" to 1.3, "m2" to 2.0, "m3" to 0.8, "m4" to 1.9, "b1" to 0.9, "b2" to 1.6, "b3" to 0.6, "b4" to 2.2),
        favourites = setOf("m1", "b1"), vegMode = veg, setVegMode = {}, toggleFavourite = {}
    )

    private fun dish(id: String, name: String, price: Double, veg: Boolean, art: String, featured: Boolean = false, desc: String? = null, mrp: Double? = null, cat: String = "c1") =
        ResolvedProduct(
            baseProduct = Product(id = id, name = name, price = price, isVeg = veg, isFeatured = featured, description = desc,
                vendorId = "m1", categoryId = cat, imageUrl = "art://$art/${id.length}"),
            effectivePrice = price, effectiveMrp = mrp, effectiveStock = 50, effectiveIsAvailable = true
        )

    private val menu = listOf(
        dish("d1", "Chicken Dum Biryani", 220.0, false, "biryani", featured = true, mrp = 260.0,
            desc = "Slow-cooked basmati rice layered with tender chicken, saffron and fried onions. Serves 1."),
        dish("d2", "Paneer Biryani", 180.0, true, "biryani", desc = "Fragrant rice with paneer cubes, mint and whole spices, with raita."),
        dish("d3", "Mutton Biryani", 320.0, false, "biryani", featured = true, desc = "Tender mutton pieces cooked dum style with long-grain rice."),
        dish("d4", "Veg Biryani", 150.0, true, "biryani", desc = "Seasonal vegetables and basmati rice, cooked with whole spices."),
        dish("d5", "Paneer Butter Masala", 210.0, true, "curry", featured = true, desc = "Soft paneer in a rich tomato and butter gravy.", cat = "c2"),
        dish("d6", "Paneer Tikka Roll", 120.0, true, "rolls", desc = "Smoky paneer tikka wrapped in a soft roomali roti.", cat = "c3")
    )
    private val tabs = listOf(
        CategoryTabState(Category(id = "c1", name = "Biryani", imageUrl = "art://biryani/2"), true),
        CategoryTabState(Category(id = "c2", name = "Curries", imageUrl = "art://curry/3"), true),
        CategoryTabState(Category(id = "c3", name = "Rolls", imageUrl = "art://rolls/4"), true),
        CategoryTabState(Category(id = "c4", name = "Desserts", imageUrl = "art://cake/5"), true),
        CategoryTabState(Category(id = "c5", name = "Chinese", imageUrl = "art://noodles/6"), true)
    )

    // ---------------- shared screen parts ----------------
    @Composable
    private fun FoodHomeFrame(state: LazyListState, back: Boolean = false, content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit) {
        Column(Modifier.fillMaxSize().background(BackgroundLight)) {
            HomeBrandHeader(
                cityName = "Sindhanur", unreadCount = 2, onMenu = {}, onCity = {}, onBell = {}, onWhatsApp = {},
                leading = if (back) ({
                    IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White) }
                }) else null
            )
            HomeModeTabs(foodSelected = true, onGrocery = {}, onFood = {})
            HomePillSearch(value = "", onChange = {}, hint = "Search products, stores or food", modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp), onFilter = {})
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                state = state,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize(),
                content = content
            )
        }
    }

    @Composable
    private fun HomeTop(r: SndmartRepository, firstItem: Int) {
        val st = rememberLazyListState(initialFirstVisibleItemIndex = firstItem)
        FoodHomeFrame(st) {
            item(key = "promo") {
                FoodPromoBanner(threshold = 199.0, dishImageUrl = "art://thali/2", onOrder = {}, coupon = coupon)
            }
            item(key = "mind") {
                FoodMindCategories(
                    categories = listOf("Biryani" to "biryani", "Pizza" to "pizza", "Burger" to "burger", "Dosa" to "dosa",
                        "Rolls" to "rolls", "Cake" to "cake", "Thali" to "thali", "Noodles" to "noodles")
                        .mapIndexed { i, (n, a) -> Category(id = "k$i", name = n, imageUrl = "art://$a/$i") },
                    selectedName = null, onSelect = {}
                )
            }
            item(key = "shelf_head") { ListingSectionHeader("Restaurants for every budget") }
            item(key = "shelf_lux") { BudgetShelf(PriceTier.LUXURY, luxury, meta, null, r, listing(), {}, {}) }
            item(key = "shelf_med") { BudgetShelf(PriceTier.MEDIUM, medium, meta, null, r, listing(), {}, {}) }
            item(key = "shelf_low") { BudgetShelf(PriceTier.LOW_BUDGET, low, meta, null, r, listing(), {}, {}) }
            restaurantListing(all.sortedWith(HotelComparator), listing(), r, null, "50% OFF up to ₹100", true) {}
        }
    }

    private fun shoot(name: String, screen: Boolean = false, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { SndmartTheme { content() } }
        rule.mainClock.advanceTimeBy(1400)
        if (screen) captureScreenRoboImage(filePath = "src/test/screenshots/$name.png")
        else rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/$name.png")
    }

    // ---------------- the ten screens ----------------

    @Test fun s01_food_home() { val r = repo(); shoot("phone_01_food_home") { HomeTop(r, 0) } }

    @Test fun s02_budget_luxury_medium() { val r = repo(); shoot("phone_02_budget_luxury_medium") { HomeTop(r, 2) } }

    @Test fun s03_budget_low_and_restaurants() { val r = repo(); shoot("phone_03_budget_low_and_restaurants") { HomeTop(r, 5) } }

    private fun seeAll(name: String, tier: PriceTier, hotels: List<Vendor>) {
        val r = repo()
        shoot(name) {
            val st = rememberLazyListState()
            FoodHomeFrame(st, back = true) {
                item(key = "tabs") { TierTabs(active = tier, meta = meta, onSelect = {}) }
                item(key = "head") { ListingSectionHeader(tier.heading) }
                restaurantListing(hotels.sortedWith(HotelComparator), listing(), r, null, "50% OFF up to ₹100", true) {}
            }
        }
    }

    @Test fun s04_see_all_luxury() = seeAll("phone_04_see_all_luxury", PriceTier.LUXURY, luxury)

    @Test fun s05_see_all_medium() = seeAll("phone_05_see_all_medium", PriceTier.MEDIUM, medium)

    @Test fun s06_see_all_low_budget() = seeAll("phone_06_see_all_low_budget", PriceTier.LOW_BUDGET, low)

    @Composable
    private fun RestaurantPage(
        query: String = "",
        diet: MenuDietFilter = MenuDietFilter.ALL,
        firstItem: Int = 0,
        cart: Map<String, Int> = emptyMap(),
        banner: Pair<String, String>? = null,
        nudge: String? = null
    ) {
        val items = if (query.isBlank()) menu.filter { it.categoryId == "c1" } else menu.filter { it.name.contains(query, true) }
        val shown = filterMenuItems(items, diet, false)
        val count = cart.values.sum()
        val total = menu.sumOf { (cart[it.id] ?: 0) * it.effectivePrice }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Bawarchi Family Restaurant", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Default.Verified, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(16.dp))
                            }
                            Text("Open Now · 11:00 AM - 11:00 PM", style = MaterialTheme.typography.labelSmall, color = SuccessGreen, fontWeight = FontWeight.Bold)
                        }
                    },
                    navigationIcon = { IconButton(onClick = {}) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) } },
                    actions = {
                        IconButton(onClick = {}) { Icon(Icons.Default.Share, contentDescription = null) }
                        IconButton(onClick = {}) { Icon(Icons.Default.ShoppingCart, contentDescription = null) }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
                )
            },
            bottomBar = {
                if (count > 0) FloatingCartButton(itemCount = count, totalPrice = total, onClick = {}, freeDeliveryAt = 199.0)
            }
        ) { pad ->
            Box(Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background)) {
                Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = query, onValueChange = {},
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        placeholder = { Text("Search for dishes", color = TextSecondary) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                        trailingIcon = if (query.isNotEmpty()) ({ Icon(Icons.Default.Clear, contentDescription = null, tint = TextSecondary) }) else null,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = SurfaceVariantLight, unfocusedBorderColor = Color.Transparent),
                        singleLine = true
                    )
                    MenuFilterChips(diet = diet, onDiet = {}, bestsellerOnly = false, onBestseller = {},
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp))
                    HotelCategoryTabsRow(tabs = tabs, selectedCategoryId = "c1", onCategorySelected = {}, listState = rememberLazyListState(), modifier = Modifier.fillMaxWidth())
                    HorizontalDivider(color = OutlineSoft)
                    LazyColumn(
                        state = rememberLazyListState(initialFirstVisibleItemIndex = firstItem),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 110.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (query.isBlank()) {
                            item(key = "banner") {
                                Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp))) {
                                    ProductImage(url = "art://biryani/5", contentDescription = null, modifier = Modifier.fillMaxSize())
                                }
                            }
                            item(key = "info") {
                                RestaurantInfoCard(
                                    name = "Bawarchi Family Restaurant", rating = 4.3 to 128, isOpen = true, hoursLabel = "11:00 AM - 11:00 PM",
                                    address = "Station Road, Sindhanur", cuisines = listOf("Biryani", "Curries", "Rolls", "Desserts", "Chinese"),
                                    distanceKm = 1.3, offers = listOf("50% OFF up to ₹100 · use SND50", "Free delivery above ₹199"), priceTier = "medium"
                                )
                            }
                        }
                        if (nudge != null) item(key = "nudge") { UnlockNudge(nudge) }
                        item(key = "heading") {
                            Text(
                                (if (query.isBlank()) "Biryani" else "Results for \"$query\"") + " (${shown.size})",
                                fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(shown, key = { it.id }) { p ->
                            MenuDishRow(product = p, quantityInCart = cart[p.id] ?: 0, isHotelActive = true, vendorSlots = emptyList(),
                                onIncrease = {}, onDecrease = {}, onView = {})
                        }
                    }
                }
                if (banner != null) {
                    DiscountUnlockedCard(title = banner.first, subtitle = banner.second, modifier = Modifier.align(Alignment.TopCenter))
                }
                MenuBrowseButton(onClick = {}, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 18.dp))
            }
        }
    }

    @Test fun s07_restaurant_page() = shoot("phone_07_restaurant_page") { RestaurantPage() }

    @Test fun s08_menu_search_veg() = shoot("phone_08_menu_search_veg") { RestaurantPage(query = "paneer", diet = MenuDietFilter.VEG) }

    @Test fun s09_cart_free_delivery_unlocked() = shoot("phone_09_cart_free_delivery_unlocked") {
        RestaurantPage(
            firstItem = 2,
            cart = mapOf("d1" to 1, "d3" to 1),
            banner = "Free delivery unlocked!" to "Your cart is above ₹199",
            nudge = "Add ₹59 more to unlock 50% OFF up to ₹100"
        )
    }

    @Test fun s10_offer_popup() {
        val r = repo()
        shoot("phone_10_offer_popup", screen = true) {
            HomeTop(r, 0)
            OfferCelebrationDialog(
                headline = "50% OFF up to ₹100",
                terms = "On orders above ₹599 · Valid till 31 Dec, 11:59 PM · Once per customer",
                code = "SND50",
                onCopyCode = {},
                onDismiss = {},
                ctaLabel = "Start ordering"
            )
        }
    }
}
