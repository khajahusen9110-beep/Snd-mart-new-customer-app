package com.example.ui.screens

import androidx.activity.compose.BackHandler
import com.example.data.analytics.Analytics
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.*
import com.example.data.repository.AddToCartResult
import com.example.data.repository.SndmartRepository
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.util.CategoryTabState
import com.example.util.FoodSounds
import com.example.util.MenuDietFilter
import com.example.util.OfferMilestone
import com.example.util.newlyReachedMilestones
import com.example.util.filterMenuItems
import com.example.util.clockLabel
import com.example.util.isVendorWithinOperatingHours
import com.example.util.isWithinAnySlot
import com.example.util.orderHotelCategoryTabs
import com.example.util.pickDefaultHotelCategoryId
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun getHotelMenuItemTier(prod: ResolvedProduct, isHotelActive: Boolean, vendorSlots: List<OperatingSlot> = emptyList()): Int {
    val isAvail = isHotelActive && prod.isHotelItemAvailable(vendorSlots)
    return when {
        isAvail && prod.isFeatured -> 0
        isAvail -> 1
        else -> 2
    }
}

// Synthetic tab id: not a real category, shows this hotel's real top-selling items (by sales,
// not just featured/recent) instead of filtering allProducts by a real category id.
private const val RECOMMENDED_TAB_ID = "__recommended__"

/** Place of the menu groups in the list: after the photo and the intro. */
private const val MENU_TABS_INDEX = 2

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HotelMenuScreen(
    vendorId: String,
    vendorName: String,
    cityId: String,
    repository: SndmartRepository,
    onBack: () -> Unit,
    onNavigateToCart: () -> Unit,
    onProceedToCheckout: (isHotel: Boolean) -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var vendor by remember { mutableStateOf<Vendor?>(null) }
    var operatingSlots by remember { mutableStateOf<List<OperatingSlot>>(emptyList()) }
    // Top dish photos for the hero's Swiggy-style auto-sliding banner; falls back to the plain
    // static banner below when there are fewer than 2.
    var heroTopItems by remember(vendorId) { mutableStateOf<List<Product>>(emptyList()) }
    LaunchedEffect(vendorId) {
        heroTopItems = repository.getHotelTopItems(vendorId).getOrNull() ?: emptyList()
    }
    // City's free-delivery order amount, for the cart bar's progress strip.
    var freeDeliveryAt by remember(cityId) { mutableStateOf<Double?>(null) }
    LaunchedEffect(cityId) {
        freeDeliveryAt = repository.getFreeDeliveryThreshold(cityId)
    }
    // City Admin's Operating Hours / Emergency Close — caps this hotel's own hours.
    var city by remember(cityId) { mutableStateOf<com.example.data.model.City?>(null) }
    LaunchedEffect(cityId) {
        city = repository.getCity(cityId).getOrNull()
    }
    val effectiveSlots by remember(operatingSlots, vendor) {
        derivedStateOf {
            if (operatingSlots.isNotEmpty()) {
                operatingSlots
            } else if (!vendor?.openingTime.isNullOrBlank() && !vendor?.closingTime.isNullOrBlank()) {
                listOf(
                    OperatingSlot(
                        vendorId = vendor?.id ?: "",
                        startTime = vendor!!.openingTime!!,
                        endTime = vendor!!.closingTime!!
                    )
                )
            } else {
                emptyList()
            }
        }
    }
    var categories by remember(vendorId) {
        mutableStateOf(repository.getCachedHotelCategories(vendorId) ?: emptyList())
    }
    var allProducts by remember(vendorId) { mutableStateOf<List<ResolvedProduct>>(emptyList()) }
    var selectedCategoryId by remember(vendorId) {
        mutableStateOf(categories.firstOrNull()?.id)
    }
    var hasUserSelectedCategory by remember(vendorId) { mutableStateOf(false) }
    var dishQuery by remember(vendorId) { mutableStateOf("") }
    var timeTick by remember { mutableStateOf(0L) }
    var isLoadingCategories by remember { mutableStateOf(categories.isEmpty()) }
    var isLoadingProducts by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val menuListState = rememberLazyListState()
    val tabListState = rememberLazyListState()

    // Veg mode (shared with the food home), the menu's Veg / Non-veg / Bestseller chips, rating,
    // distance and the city's offer for the restaurant info card, and the floating Menu sheet.
    remember { com.example.data.local.FoodPrefs.load(context); true }
    val vegModeOn by com.example.data.local.FoodPrefs.vegMode.collectAsState()
    var menuDiet by remember(vendorId) {
        mutableStateOf(if (com.example.data.local.FoodPrefs.vegMode.value) MenuDietFilter.VEG else MenuDietFilter.ALL)
    }
    LaunchedEffect(vegModeOn) { if (vegModeOn) menuDiet = MenuDietFilter.VEG }
    var bestsellerOnly by remember(vendorId) { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var ratingSummary by remember(vendorId) { mutableStateOf<Pair<Double, Int>?>(null) }
    LaunchedEffect(vendorId) { ratingSummary = repository.getVendorRatingSummary(vendorId) }
    val customerLatLng = rememberCustomerLatLng(repository, cityId)
    var menuCoupon by remember(cityId) { mutableStateOf<Coupon?>(null) }
    LaunchedEffect(cityId) {
        menuCoupon = try {
            if (cityId.isBlank()) null else repository.getPromoCoupon(cityId)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    val hotelCart by repository.hotelCart.collectAsState()
    var pendingConflict by remember { mutableStateOf<AddToCartResult.HotelConflict?>(null) }

    val thisHotelCartItems = remember(hotelCart, vendorId) {
        hotelCart.filter { it.vendorId == vendorId || it.vendorId.isNullOrBlank() }
    }
    val thisHotelItemCount = thisHotelCartItems.sumOf { it.quantity }

    var freshHotelCartItems by remember { mutableStateOf<List<CartItemUi>>(emptyList()) }
    LaunchedEffect(hotelCart, cityId) {
        if (cityId.isNotBlank() && hotelCart.isNotEmpty()) {
            val res = repository.getFreshCartItems(isHotel = true, cityId = cityId)
            if (res.isSuccess) {
                freshHotelCartItems = res.getOrNull() ?: emptyList()
            }
        } else {
            freshHotelCartItems = emptyList()
        }
    }

    val thisHotelTotalPrice = remember(thisHotelCartItems, freshHotelCartItems, allProducts) {
        val freshForThis = freshHotelCartItems.filter { it.cartItem.vendorId == vendorId || it.cartItem.vendorId.isNullOrBlank() }
        if (freshForThis.isNotEmpty()) {
            freshForThis.sumOf { it.totalPrice }
        } else {
            thisHotelCartItems.sumOf { item ->
                val prod = allProducts.find { it.id == item.productId }
                (prod?.effectivePrice ?: 0.0) * item.quantity
            }
        }
    }

    // "Yay! Free delivery unlocked" / "50% OFF unlocked" banner when this cart crosses an offer's amount.
    val offerMilestones = remember(freeDeliveryAt, menuCoupon) {
        buildList {
            freeDeliveryAt?.takeIf { it > 0 }?.let { amt ->
                add(OfferMilestone("free_delivery", amt, "Free delivery unlocked!", "Your cart is above ₹${amt.toInt()}"))
            }
            menuCoupon?.let { c ->
                val min = c.minOrderAmount ?: 0.0
                if (min > 0 && c.code.isNotBlank()) {
                    add(OfferMilestone("coupon_${c.code}", min, "${couponHeadline(c)} unlocked!", "Apply ${c.code} at checkout"))
                }
            }
        }
    }
    var lastCartTotal by remember(vendorId) { mutableStateOf<Double?>(null) }
    var unlockedOffer by remember { mutableStateOf<OfferMilestone?>(null) }
    LaunchedEffect(thisHotelTotalPrice, offerMilestones) {
        val previous = lastCartTotal
        lastCartTotal = thisHotelTotalPrice
        if (previous == null) return@LaunchedEffect
        val hit = newlyReachedMilestones(previous, thisHotelTotalPrice, offerMilestones).maxByOrNull { it.amount }
        if (hit != null) {
            unlockedOffer = hit
            FoodSounds.unlock()
            com.example.util.AppFeedback.success()
        }
    }
    LaunchedEffect(unlockedOffer) {
        if (unlockedOffer != null) {
            delay(3800)
            unlockedOffer = null
        }
    }

    BackHandler {
        onBack()
    }

    // Option A: fetch ALL of this hotel's menu products once (not paginated per category), so
    // category switching is instant and every tab's "available now" status can be computed
    // upfront (tabs and items share isHotelItemAvailable, so they never disagree).
    fun loadInitialData(forceRefresh: Boolean = false) {
        if (!forceRefresh && categories.isNotEmpty() && vendor != null && allProducts.isNotEmpty()) {
            return
        }
        coroutineScope.launch {
            if (categories.isEmpty()) {
                isLoadingCategories = true
            }
            if (allProducts.isEmpty()) {
                isLoadingProducts = true
            }
            errorMessage = null
            coroutineScope {
                val vDeferred = async { repository.getVendor(vendorId, forceRefresh = forceRefresh) }
                val sDeferred = async { repository.getVendorOperatingSlots(vendorId) }
                val cDeferred = async { repository.getHotelCategories(vendorId, forceRefresh = forceRefresh) }
                val pDeferred = async {
                    repository.getHotelProducts(
                        vendorId = vendorId,
                        cityId = cityId,
                        categoryId = null,
                        limit = 500,
                        offset = 0,
                        forceRefresh = forceRefresh
                    )
                }

                val vRes = vDeferred.await()
                if (vRes.isSuccess) {
                    vendor = vRes.getOrNull()
                }

                val sRes = sDeferred.await()
                if (sRes.isSuccess) {
                    operatingSlots = sRes.getOrNull() ?: emptyList()
                }

                val cRes = cDeferred.await()
                if (cRes.isSuccess) {
                    categories = cRes.getOrNull() ?: emptyList()
                } else {
                    errorMessage = cRes.exceptionOrNull()?.message
                }

                val pRes = pDeferred.await()
                if (pRes.isSuccess) {
                    allProducts = pRes.getOrNull() ?: emptyList()
                } else if (errorMessage == null) {
                    errorMessage = pRes.exceptionOrNull()?.message
                }
            }
            isLoadingCategories = false
            isLoadingProducts = false
        }
    }

    LaunchedEffect(vendorId, cityId) {
        loadInitialData()
    }

    // Recalculate category availability/order once a minute, and immediately on resume.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            timeTick = System.currentTimeMillis()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                timeTick = System.currentTimeMillis()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isHotelActive = vendor?.isActive ?: true
    val isWithinHours = isWithinAnySlot(effectiveSlots)
    val isHotelOpen = isHotelActive && isWithinHours && com.example.util.isCityOpenNow(city)

    // Category tab ordering/availability (spec rules 1-2): recomputed whenever the underlying
    // data, hotel-open state, or timeTick (minute tick / resume) changes.
    val realTabs = remember(categories, allProducts, effectiveSlots, isHotelOpen, timeTick) {
        orderHotelCategoryTabs(categories, allProducts, effectiveSlots, isHotelOpen)
    }
    // This hotel's real top-selling items (by sales), for the "Recommended" tab — sits first,
    // ahead of the real categories, and only appears once there's real sales data to show.
    var vendorTopProducts by remember(vendorId) { mutableStateOf<List<ResolvedProduct>>(emptyList()) }
    LaunchedEffect(vendorId, cityId) {
        vendorTopProducts = repository.getVendorTopProducts(vendorId, cityId).getOrNull() ?: emptyList()
    }
    val orderedTabs = remember(realTabs, vendorTopProducts, isHotelOpen) {
        if (vendorTopProducts.isEmpty()) realTabs
        else listOf(
            CategoryTabState(
                category = Category(id = RECOMMENDED_TAB_ID, name = "Recommended", sortOrder = -1),
                isAvailableNow = isHotelOpen
            )
        ) + realTabs
    }

    // Default-selection (spec rule 3): only while the customer hasn't tapped a tab themselves.
    LaunchedEffect(orderedTabs, vendor?.defaultCategoryId) {
        if (!hasUserSelectedCategory) {
            val defaultId = pickDefaultHotelCategoryId(orderedTabs, vendor?.defaultCategoryId, isHotelOpen)
            if (defaultId != null) {
                selectedCategoryId = defaultId
            }
        }
    }

    // Auto-scroll the tab row so the selected tab is fully visible, and the item list to the top.
    LaunchedEffect(selectedCategoryId, orderedTabs) {
        val idx = orderedTabs.indexOfFirst { it.category.id == selectedCategoryId }
        if (idx >= 0) {
            tabListState.animateScrollToItem(idx)
        }
    }

    LaunchedEffect(selectedCategoryId) {
        // a new group starts at its first dish; opening the page itself stays at the photo
        if (hasUserSelectedCategory && menuListState.firstVisibleItemIndex >= MENU_TABS_INDEX) menuListState.scrollToItem(MENU_TABS_INDEX)
    }

    // Single-hotel conflict dialog
    if (pendingConflict != null) {
        val conflict = pendingConflict!!
        AlertDialog(
            modifier = com.example.ui.components.globalTapFeedbackModifier,
            onDismissRequest = { pendingConflict = null },
            title = { Text("Start a new food cart?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Your cart already has the most shops you can order from at once (3). Clear existing items and add from $vendorName?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        repository.forceClearHotelCartAndAdd(conflict.pendingItem)
                        pendingConflict = null
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Cart cleared and item added")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Text("Clear & Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConflict = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Share, refresh and cart, on the photo and again on the bar that appears once the photo has scrolled away
    val shareHotel = {
        val url = "https://sndmart.in/hotel/$vendorId?name=${java.net.URLEncoder.encode(vendorName, "UTF-8")}"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Order from $vendorName on Myzaar!\n$url")
        }
        context.startActivity(Intent.createChooser(sendIntent, "Share $vendorName"))
    }
    val cartCountAll = hotelCart.sumOf { it.quantity }
    var openDish by remember { mutableStateOf<ResolvedProduct?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AnimatedVisibility(
                visible = thisHotelItemCount > 0,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                FloatingCartButton(
                    itemCount = thisHotelItemCount,
                    totalPrice = thisHotelTotalPrice,
                    onClick = { onProceedToCheckout(true) },
                    testTag = "hotel_floating_checkout_button",
                    freeDeliveryAt = freeDeliveryAt
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (((isLoadingCategories || isLoadingProducts) && allProducts.isEmpty()) || (errorMessage != null && allProducts.isEmpty())) {
                Column(Modifier.fillMaxSize()) {
                    SheetTopBar(vendorName, onBack)
                    if (errorMessage != null && !isLoadingProducts) ErrorCard(message = errorMessage!!, onRetry = { loadInitialData(forceRefresh = true) }, modifier = Modifier.padding(16.dp))
                    else OrderListSkeleton(count = 5)
                }
            } else {
                // Filter items reacting to the selected category 
                // The item grid should always be filtered to whichever category is currently selected - never show all of this hotel's items unfiltered.
                // Preserving existing sort logic: available+featured first, unavailable last
                val categoryProducts = remember(allProducts, selectedCategoryId, isHotelOpen, effectiveSlots, vendorTopProducts) {
                    if (selectedCategoryId == RECOMMENDED_TAB_ID) {
                        // Recommended's whole point is sales ranking — keep it in that order
                        // instead of re-sorting by price/name; only the availability tier wins.
                        vendorTopProducts.sortedBy { getHotelMenuItemTier(it, isHotelOpen, effectiveSlots) }
                    } else {
                        allProducts
                            .filter { it.categoryId == selectedCategoryId }
                            .sortedWith(
                                compareBy<ResolvedProduct> { getHotelMenuItemTier(it, isHotelOpen, effectiveSlots) }
                                    .thenByDescending { it.isFeatured }
                                    .thenBy { it.effectivePrice }
                                    .thenBy { it.name.lowercase() }
                            )
                    }
                }
                // Filters the already-loaded category's items for THIS hotel only — no server
                // round trip, the category's menu is small enough to filter on every keystroke.
                val trimmedQuery = dishQuery.trim()
                // A typed search looks through the whole menu (name or description), not just the open tab.
                val searchedProducts = remember(categoryProducts, allProducts, trimmedQuery, isHotelOpen, effectiveSlots) {
                    if (trimmedQuery.isBlank()) categoryProducts
                    else allProducts
                        .filter {
                            it.name.contains(trimmedQuery, ignoreCase = true) ||
                                (it.description?.contains(trimmedQuery, ignoreCase = true) == true)
                        }
                        .sortedBy { getHotelMenuItemTier(it, isHotelOpen, effectiveSlots) }
                }
                val menuFiltersOn = menuDiet != MenuDietFilter.ALL || bestsellerOnly
                val displayedProducts = remember(searchedProducts, menuDiet, bestsellerOnly) {
                    filterMenuItems(searchedProducts, menuDiet, bestsellerOnly)
                }

                // Same add / remove / view behaviour for the dish grid and the Featured row.
                val addProduct: (ResolvedProduct) -> Unit = { product ->
                    FoodSounds.pop()
                    val res = repository.addToCart(
                        productId = product.id,
                        vendorId = vendorId,
                        cityId = cityId,
                        quantityDelta = 1,
                        isHotel = true,
                        productForSnapshot = product
                    )
                    if (res is AddToCartResult.HotelConflict) {
                        pendingConflict = res
                    }
                }
                val removeProduct: (ResolvedProduct) -> Unit = { product ->
                    repository.addToCart(
                        productId = product.id,
                        vendorId = vendorId,
                        cityId = cityId,
                        quantityDelta = -1,
                        isHotel = true
                    )
                }
                val viewProduct: (ResolvedProduct) -> Unit = { product ->
                    Analytics.trackEvent(
                        "product_view",
                        mapOf("product_id" to product.id, "category" to "hotel")
                    )
                }

                // "Featured": this hotel's featured items that can be ordered right now (max 10), from
                // the already loaded menu (same rule as the website's featuredNow).
                val featuredNow = remember(allProducts, isHotelOpen, effectiveSlots, timeTick) {
                    if (!isHotelOpen) emptyList()
                    else allProducts.filter { it.isFeatured && it.isHotelItemAvailable(effectiveSlots) }.take(10)
                }

                val showBar by remember { derivedStateOf { menuListState.firstVisibleItemIndex > 0 || menuListState.firstVisibleItemScrollOffset > 180 } }
                val tabsPinned by remember { derivedStateOf { menuListState.firstVisibleItemIndex >= MENU_TABS_INDEX } }
                LazyColumn(
                    state = menuListState,
                    modifier = Modifier.fillMaxSize().testTag("hotel_menu_items_list"),
                    contentPadding = PaddingValues(bottom = 110.dp),
                ) {
                    // 1. the photo, and under it the hotel's own block: name and three facts
                    item(key = "hotel_banner_header") {
                        val vLat = vendor?.latitude
                        val vLng = vendor?.longitude
                        val distanceKm = if (customerLatLng != null && vLat != null && vLng != null && !(vLat == 0.0 && vLng == 0.0)) {
                            com.example.util.haversineKm(customerLatLng.first, customerLatLng.second, vLat, vLng).takeIf { it <= 50.0 }
                        } else null
                        fun pretty(t: String?) = clockLabel(t) ?: t.orEmpty()
                        Column {
                            // the buttons stand on the green band; the hotel's own banner under them is a complete picture
                            PageHero(
                                vendor?.bannerUrl, artForFood(vendorName), if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700) 172.dp else 204.dp,
                                media = if (heroTopItems.isEmpty() || !vendor?.bannerUrl.isNullOrBlank()) null else {
                                    { HotelItemsCarousel(heroTopItems, vendorName, isHotelOpen, Modifier.fillMaxSize(), intervalMs = 3200L) }
                                },
                            ) {
                                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, Modifier.testTag("hotel_menu_back_button"), size = 42.dp)
                                Spacer(Modifier.weight(1f))
                                RoundIconButton(Icons.Default.Share, "Share hotel", shareHotel, size = 42.dp)
                                RoundIconButton(Icons.Default.Refresh, "Refresh Menu", { loadInitialData(forceRefresh = true) }, Modifier.testTag("hotel_menu_refresh_button"), size = 42.dp)
                                RoundIconButton(Icons.Default.ShoppingCart, "View Cart", onNavigateToCart, size = 42.dp, badge = cartCountAll)
                            }
                            HotelSheetHead(
                                name = vendor?.name?.takeIf { it.isNotBlank() } ?: vendorName,
                                rating = ratingSummary,
                                isOpen = isHotelOpen,
                                hoursLabel = effectiveSlots.takeIf { it.isNotEmpty() }?.map { "${pretty(it.startTime)} - ${pretty(it.endTime)}" }?.distinct()?.joinToString(", "),
                                address = vendor?.address,
                                cuisines = realTabs.map { it.category.name }.filter { it.isNotBlank() }.distinct(),
                                distanceKm = distanceKm,
                                freeDeliveryAt = freeDeliveryAt,
                                couponText = menuCoupon?.let { c -> couponHeadline(c) + if (c.code.isNotBlank()) " · use ${c.code}" else "" },
                                priceTier = vendor?.effectivePriceTier,
                                modifier = Modifier.padding(horizontal = 14.dp).padding(top = 12.dp, bottom = 14.dp), tint = com.example.ui.components.BlockTints.of(vendorId),
                            )
                        }
                    }

                    // 2. everything that is not a dish: closed note, offers, search, chips, featured dishes
                    item(key = "hotel_intro") {
                        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!isHotelOpen) Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = PastelCoral) {
                                Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Info, contentDescription = null, tint = NaturalBadgeRed, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(10.dp))
                                val cityClosureNow = com.example.util.cityClosure(city)
                                val bannerMessage = when {
                                    cityClosureNow != null -> "${cityClosureNow.title}. ${cityClosureNow.message}"
                                    !isWithinHours && operatingSlots.isNotEmpty() ->
                                        "This hotel is currently closed outside operating hours (${operatingSlots.joinToString(", ") { "${it.startTime}-${it.endTime}" }}). Ordering is unavailable."
                                    !isWithinHours && !vendor?.openingTime.isNullOrBlank() ->
                                        "This hotel is currently closed. Opens at ${vendor?.openingTime}."
                                    !isWithinHours ->
                                        "This hotel is currently closed outside operating hours. Ordering is unavailable."
                                    else ->
                                        "This restaurant is currently closed. You can browse the menu, but ordering is unavailable."
                                }
                                    Text(bannerMessage, fontSize = 13.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, color = NaturalBadgeRed)
                                }
                            }
                            OfferBanner(kind = PromoKind.FOOD)
                            // "Add ₹60 more to unlock 50% OFF" while this cart is below the coupon's minimum.
                            val nudgeCoupon = menuCoupon
                            val nudgeMin = nudgeCoupon?.minOrderAmount ?: 0.0
                            if (nudgeCoupon != null && nudgeMin > 0 && thisHotelItemCount > 0 && thisHotelTotalPrice < nudgeMin) {
                                UnlockNudge("Add ₹${kotlin.math.ceil(nudgeMin - thisHotelTotalPrice).toInt()} more to unlock ${couponHeadline(nudgeCoupon)}")
                            }
                            HomePillSearch(dishQuery, { dishQuery = it }, "Search for dishes", tag = "hotel_dish_search_input")
                            if (allProducts.isNotEmpty()) MenuFilterChips(
                                diet = menuDiet, onDiet = { menuDiet = it },
                                bestsellerOnly = bestsellerOnly, onBestseller = { bestsellerOnly = !bestsellerOnly },
                            )
                            if (featuredNow.isNotEmpty() && trimmedQuery.isBlank()) Column(modifier = Modifier.testTag("hotel_featured_row").padding(top = 6.dp)) {
                                Text("Featured", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(featuredNow, key = { "featured_${it.id}" }) { product ->
                                        DishPhotoCard(
                                            product = product, quantityInCart = hotelCart.find { it.productId == product.id }?.quantity ?: 0,
                                            isHotelActive = isHotelOpen, vendorSlots = effectiveSlots, modifier = Modifier.width(158.dp), tagPrefix = "featured_",
                                            onIncrease = { addProduct(product) }, onDecrease = { removeProduct(product) }, onView = { viewProduct(product); openDish = product },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 3. the menu groups stay on top while the dishes scroll
                    stickyHeader(key = "hotel_menu_tabs") {
                        Column(Modifier.fillMaxWidth().background(BackgroundLight)) {
                            if (tabsPinned) Spacer(Modifier.height(58.dp))
                            if (categories.isNotEmpty() && trimmedQuery.isBlank()) HotelCategoryTabsRow(
                                tabs = orderedTabs, selectedCategoryId = selectedCategoryId, listState = tabListState,
                                onCategorySelected = { selectedCategoryId = it; hasUserSelectedCategory = true },
                            )
                        }
                    }

                    if (displayedProducts.isEmpty()) item(key = "menu_empty") {
                        BrandEmpty(
                            com.example.R.drawable.art_search,
                            when {
                                categories.isEmpty() && allProducts.isEmpty() -> "No menu items currently listed for this hotel."
                                trimmedQuery.isNotBlank() -> "No dishes match \"$trimmedQuery\"."
                                menuFiltersOn -> "No dishes in this category match these filters."
                                else -> "No items found in this category."
                            },
                            null,
                        )
                    } else {
                        item(key = "menu_list_heading") {
                            val heading = if (trimmedQuery.isNotBlank()) "Results for \"$trimmedQuery\""
                            else orderedTabs.firstOrNull { it.category.id == selectedCategoryId }?.category?.name ?: "Menu"
                            Text(
                                "$heading (${displayedProducts.size})", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextMuted,
                                modifier = Modifier.padding(start = 20.dp, top = 8.dp, bottom = 8.dp),
                            )
                        }
                        // two photos in a row
                        items(displayedProducts.chunked(2), key = { row -> "dish_${row.first().id}" }) { row ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { product ->
                                    DishPhotoCard(
                                        product = product, quantityInCart = hotelCart.find { it.productId == product.id }?.quantity ?: 0,
                                        isHotelActive = isHotelOpen, vendorSlots = effectiveSlots, modifier = Modifier.weight(1f),
                                        onIncrease = { addProduct(product) }, onDecrease = { removeProduct(product) }, onView = { viewProduct(product); openDish = product },
                                    )
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                // the name with the back button and the cart, once the photo is gone
                AnimatedVisibility(showBar, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        Modifier.fillMaxWidth().height(58.dp).background(BandGreen).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = 40.dp)
                        Text(vendorName, color = Color.White, fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
                        RoundIconButton(Icons.Default.ShoppingCart, "View Cart", onNavigateToCart, size = 40.dp, badge = cartCountAll)
                    }
                }

                openDish?.let { dish ->
                    DishSheet(
                        product = dish, quantityInCart = hotelCart.find { it.productId == dish.id }?.quantity ?: 0,
                        isAvailable = isHotelOpen && dish.isHotelItemAvailable(effectiveSlots), isHotelOpen = isHotelOpen,
                        onIncrease = { addProduct(dish) }, onDecrease = { removeProduct(dish) }, onDismiss = { openDish = null },
                    )
                }
            }

            DiscountUnlockedBanner(
                title = unlockedOffer?.title,
                subtitle = unlockedOffer?.subtitle,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Floating "Menu" button: lists the categories with item counts and jumps to one.
            if (orderedTabs.size > 1 && allProducts.isNotEmpty()) {
                MenuBrowseButton(
                    onClick = { showMenuSheet = true },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 18.dp)
                )
            }
            if (showMenuSheet) {
                MenuCategorySheet(
                    entries = orderedTabs.map { tab ->
                        val id = tab.category.id
                        val count = if (id == RECOMMENDED_TAB_ID) vendorTopProducts.size
                        else allProducts.count { it.categoryId == id }
                        Triple(id, tab.category.name, count)
                    },
                    selectedId = selectedCategoryId,
                    onSelect = { id ->
                        selectedCategoryId = id
                        hasUserSelectedCategory = true
                        dishQuery = ""
                        showMenuSheet = false
                    },
                    onDismiss = { showMenuSheet = false }
                )
            }
        }
    }
}

/** The menu groups as words in one row; the open one is green with a line under it. Groups that cannot be ordered now are faded. */
@Composable
fun HotelCategoryTabsRow(
    tabs: List<CategoryTabState>,
    selectedCategoryId: String?,
    onCategorySelected: (String) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth().testTag("hotel_category_tabs_row"),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(tabs, key = { it.category.id }) { tab ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                UnderlineTab(tab.category.name, tab.category.id == selectedCategoryId, { onCategorySelected(tab.category.id) }, Modifier.testTag("hotel_category_tab_${tab.category.id}"), dimmed = !tab.isAvailableNow)
                if (!tab.isAvailableNow && !tab.availableFromHint.isNullOrBlank()) Text(tab.availableFromHint, fontSize = 11.sp, lineHeight = 13.sp, color = TextMuted, maxLines = 1)
            }
        }
    }
}
