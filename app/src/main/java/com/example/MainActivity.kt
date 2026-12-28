package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.data.analytics.Analytics
import com.example.data.location.LocationDetector
import com.example.data.model.*
import com.example.data.repository.SndmartRepository
import com.example.service.CustomerFcmService
import com.example.service.InAppNotification
import com.example.service.PushTokenManager
import com.example.service.SndmartMessagingService
import com.example.ui.components.InAppNotificationBanner
import com.example.ui.components.LocalActivePromo
import com.example.ui.components.LocationDetectionState
import com.example.ui.components.LocationRequirementDialog
import com.example.ui.components.OfferRibbon
import com.example.ui.components.navIconScale
import com.example.ui.components.navTopIndicator
import com.example.ui.components.PromoState
import com.example.ui.screens.*
import com.example.ui.theme.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import com.example.util.RazorpayPaymentManager

sealed class Screen(val route: String, val title: String) {
    object Home : Screen("home", "Home")
    object Cart : Screen("cart", "Cart")
    object Orders : Screen("orders", "Orders")
    object Profile : Screen("profile", "Profile")
    object HotelMenu : Screen("hotel_menu/{vendorId}/{vendorName}", "Menu") {
        fun createRoute(vendorId: String, vendorName: String): String {
            val encodedName = java.net.URLEncoder.encode(vendorName.ifBlank { "Hotel" }, "UTF-8").replace("+", "%20")
            return "hotel_menu/$vendorId/$encodedName"
        }
    }
    object Checkout : Screen("checkout/{isHotel}/{couponCode}", "Checkout") {
        fun createRoute(isHotel: Boolean, couponCode: String?) =
            "checkout/$isHotel/${couponCode ?: "none"}"
    }
    object OrderDetail : Screen("order_detail/{orderId}", "Order Details") {
        fun createRoute(orderId: String) = "order_detail/$orderId"
    }
    object Wallet : Screen("wallet", "Wallet")
    object Helper : Screen("helper", "Quick Helper")
    object Stores : Screen("stores", "Stores")
    object StoreCategory : Screen("store_category/{categoryId}", "Shops") {
        fun createRoute(categoryId: String) = "store_category/$categoryId"
    }
    object Quotes : Screen("quotes", "My price quotes")
    object StoreDetail : Screen("store/{storeId}", "Shop") {
        fun createRoute(storeId: String) = "store/$storeId"
    }
    object ReferEarn : Screen("refer_earn", "Refer & Earn")
    object AgentCode : Screen("agent_code", "Agent Code")
    object MyReviews : Screen("my_reviews", "My Reviews")
    object AddressBook : Screen("address_book", "Saved Addresses")
    object EditProfile : Screen("edit_profile", "Edit Profile")
    object HelpSupport : Screen("help_support/{orderNumber}", "Help & Support") {
        fun createRoute(orderNumber: String? = null) = "help_support/${orderNumber ?: "none"}"
    }
    object Auth : Screen("auth", "Account")
    object LocationOnboarding : Screen("location_onboarding", "Delivery Location")
    object Notifications : Screen("notifications", "Notifications")
    object Market : Screen("market", "Marketplace")
    object Deals : Screen("deals", "Online Deals")
    object DealsList : Screen("deals_list?cat={cat}&store={store}&q={q}&title={title}&ending={ending}", "Deals") {
        fun createRoute(a: com.example.ui.screens.deals.DealsListArgs) = "deals_list?cat=${android.net.Uri.encode(a.category.orEmpty())}&store=${android.net.Uri.encode(a.storeId.orEmpty())}" +
            "&q=${android.net.Uri.encode(a.query.orEmpty())}&title=${android.net.Uri.encode(a.title)}&ending=${a.ending}"
    }
    object DealDetail : Screen("deal/{dealId}", "Deal") {
        fun createRoute(id: String) = "deal/$id"
    }
    object MarketDetail : Screen("market_listing/{listingId}", "Listing") {
        fun createRoute(id: String) = "market_listing/$id"
    }
    // section = property / item / job when opened from that section's page; auto = go straight to the post form
    object MarketSell : Screen("market_sell?section={section}&auto={auto}", "Sell") {
        fun createRoute(section: String? = null, auto: Boolean = false) = "market_sell?section=${section.orEmpty()}&auto=$auto"
    }
    object MarketPost : Screen("market_post?section={section}", "New listing") {
        fun createRoute(section: String? = null) = "market_post?section=${section.orEmpty()}"
    }
    object MarketOffers : Screen("market_offers", "My offers")
    object MarketApplications : Screen("market_applications", "My applications")
    object MarketSaved : Screen("market_saved", "Saved")
    object MarketDashboard : Screen("market_dashboard", "My dashboard")
    object MarketMap : Screen("market_map", "City map")
    object MarketCompare : Screen("market_compare/{items}", "Compare") {
        fun createRoute(items: List<String>) = "market_compare/" + android.net.Uri.encode(items.joinToString(","))
    }
    // The all-in-one home: every section's tile and a short look at each; Food/Grocery live on "home" now
    object Hub : Screen("hub", "Home")
    object HubSearch : Screen("hub_search", "Search")
    object Jobs : Screen("jobs", "Jobs")
    object MarketSection : Screen("market_section/{kind}", "Market") {
        fun createRoute(kind: String) = "market_section/$kind"
    }
}

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

    private val pendingOrderId = mutableStateOf<String?>(null)
    private val pendingOpenOrders = mutableStateOf(false)
    // a helper / quote push opens that screen ("helper" or "quotes")
    private val pendingOpenScreen = mutableStateOf<String?>(null)
    // a Marketplace link (https://sndmart.in/market/<id> shared on WhatsApp, or the website's "Open in app")
    private val pendingMarketLink = mutableStateOf<com.example.ui.screens.market.MarketLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle deep link / notification extra
        handleIntent(intent)

        val app = application as SndmartApp
        val sessionManager = app.sessionManager
        val repository = SndmartRepository(sessionManager = sessionManager)

        setContent {
            // Phones with a big "Font size" and/or "Display size" setting (many budget phones allow both,
            // and they compound) leave the app a much narrower, text-heavy screen than the design was made
            // for, and fixed-size layouts break. Two guards, applied app-wide:
            //  1. Font scale is kept within 0.85x - 1.15x.
            //  2. If "Display size" makes the screen narrower than 360dp, the density is lowered so the app
            //     always lays out as if the screen were 360dp wide (everything shrinks a little instead of
            //     wrapping or being cut off).
            val baseDensity = LocalDensity.current
            val screenWidthDp = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.toFloat()
            val narrowFix = if (screenWidthDp > 0f && screenWidthDp < 360f) screenWidthDp / 360f else 1f
            val clampedDensity = Density(
                density = baseDensity.density * narrowFix,
                fontScale = baseDensity.fontScale.coerceIn(0.85f, 1.15f)
            )
            CompositionLocalProvider(LocalDensity provides clampedDensity) {
            SndmartTheme {
                val navController = rememberNavController()
                val currentBackStack by navController.currentBackStackEntryAsState()
                val currentDestination = currentBackStack?.destination?.route

                // the Marketplace's own bottom bar: one copy of each tab, Home stays under the others
                val goMarketTab: (com.example.ui.screens.market.MarketTab) -> Unit = { tab ->
                    val route = when (tab) {
                        com.example.ui.screens.market.MarketTab.Home -> Screen.Market.route
                        com.example.ui.screens.market.MarketTab.Saved -> Screen.MarketSaved.route
                        com.example.ui.screens.market.MarketTab.Sell -> Screen.MarketSell.createRoute()
                        com.example.ui.screens.market.MarketTab.Offers -> Screen.MarketOffers.route
                    }
                    if (tab != com.example.ui.screens.market.MarketTab.Home && !sessionManager.isLoggedIn.value) navController.navigate(Screen.Auth.route)
                    else navController.navigate(route) {
                        popUpTo(Screen.Market.route)
                        launchSingleTop = true
                    }
                }

                val selectedCity by sessionManager.selectedCity.collectAsState()
                val userId by sessionManager.userId.collectAsState()

                // Remote control (banners, notices, flags from the City Admin): load now, refresh when the city changes and about hourly
                val remoteContext = androidx.compose.ui.platform.LocalContext.current
                LaunchedEffect(selectedCity?.id) {
                    com.example.remote.RemoteConfigStore.load(remoteContext)
                    while (true) {
                        com.example.remote.RemoteConfigStore.refresh(remoteContext, minGapMs = 30 * 60_000L) {
                            com.example.data.repository.StoresRepository.getRemoteConfigRaw(selectedCity?.id, com.example.BuildConfig.VERSION_CODE)
                        }
                        kotlinx.coroutines.delay(60 * 60_000L)
                    }
                }
                // a banner button opens an app screen by name
                LaunchedEffect(Unit) {
                    com.example.remote.RemoteActions.handler = { name ->
                        runCatching {
                            when (name) {
                                "helper" -> navController.navigate(Screen.Helper.route)
                                "stores", "grocery" -> navController.navigate(Screen.Stores.route)
                                "quotes" -> navController.navigate(Screen.Quotes.route)
                                "orders" -> navController.navigate(Screen.Orders.route)
                                "cart" -> navController.navigate(Screen.Cart.route)
                            }
                        }
                    }
                }

                // Analytics: one session per process lifetime, tracked regardless of login state
                // (mirrors the website's initAnalyticsSession()); keep the user id in sync as it
                // changes (login/logout) and track every screen change as a page view.
                LaunchedEffect(Unit) {
                    Analytics.init(sessionManager.userId.value)
                }
                LaunchedEffect(userId) {
                    Analytics.setUserId(userId)
                }
                LaunchedEffect(currentDestination) {
                    currentDestination?.let { Analytics.trackPageView(it) }
                }

                // Promotional offer state (backend-driven). Refreshed on city change, each time the app
                // comes back to the front, and every 5 min while it is open (was every minute, even in
                // the background). The ribbon/countdown still hide themselves at ends_at on the phone.
                val foodPromo by repository.foodPromo.collectAsState()
                val groceryPromo by repository.groceryPromo.collectAsState()
                val promoState = remember(foodPromo, groceryPromo) { PromoState(food = foodPromo, grocery = groceryPromo) }
                val promoLifecycleOwner = LocalLifecycleOwner.current
                LaunchedEffect(selectedCity?.id) {
                    promoLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                        while (true) {
                            repository.refreshPromos(selectedCity?.id)
                            delay(5 * 60_000L)
                        }
                    }
                }
                var showCityPicker by remember { mutableStateOf(false) }
                var showSupabaseSettings by remember { mutableStateOf(false) }

                val context = LocalContext.current
                val locationDetector = remember { LocationDetector(context) }
                val coroutineScope = rememberCoroutineScope()

                var showLocationDialog by remember { mutableStateOf(false) }
                var locationDetectionState by remember { mutableStateOf(LocationDetectionState.PERMISSION_REQUIRED) }
                var detectedCityName by remember { mutableStateOf<String?>(null) }
                var assignedCityName by remember { mutableStateOf<String?>(null) }
                var activeCitiesSummary by remember { mutableStateOf("") }
                var hasDeniedLocationThisSession by remember { mutableStateOf(false) }
                var lastDetectionTimeMs by remember { mutableStateOf(0L) }
                var pendingAutoCityChange by remember { mutableStateOf<City?>(null) }
                val snackbarHostState = remember { SnackbarHostState() }
                var snackbarMessage by remember { mutableStateOf<String?>(null) }
                var isNavGraphReady by remember { mutableStateOf(false) }

                // App Startup Checks (App version & Maintenance mode)
                var startupCheckResult by remember { mutableStateOf<StartupCheckResult?>(null) }
                var isCheckingStartup by remember { mutableStateOf(false) }

                fun executeStartupChecks() {
                    if (isCheckingStartup) return
                    coroutineScope.launch {
                        isCheckingStartup = true
                        val result = repository.runStartupChecks()
                        startupCheckResult = result
                        isCheckingStartup = false
                    }
                }

                LaunchedEffect(Unit) {
                    executeStartupChecks()
                }

                fun applyDetectedCity(city: City) {
                    val currentCity = sessionManager.selectedCity.value
                    val cartCount = repository.getCartCount()

                    if (currentCity != null && currentCity.id != city.id && cartCount > 0) {
                        // Cart has items and city is changing — warn before clearing
                        showLocationDialog = false
                        pendingAutoCityChange = city
                    } else {
                        // Apply directly (same city, empty cart, or first launch)
                        if (currentCity == null || currentCity.id != city.id) {
                            sessionManager.setSelectedCity(city)
                            repository.clearAllCarts()
                            // Silently update profile city_id if logged in
                            val userId = sessionManager.userId.value
                            if (!userId.isNullOrBlank()) {
                                coroutineScope.launch {
                                    try { repository.updateProfileCityId(userId, city.id) } catch (e: Exception) {}
                                }
                            }
                        }
                        assignedCityName = city.name
                        locationDetectionState = LocationDetectionState.SUCCESS
                        showCityPicker = false
                    }
                }

                fun recheckLocationSilently() {
                    coroutineScope.launch {
                        lastDetectionTimeMs = System.currentTimeMillis()
                        if (!locationDetector.hasLocationPermission() || hasDeniedLocationThisSession) return@launch

                        val coordinates = locationDetector.getCurrentCoordinates()
                        val lat = coordinates?.latitude
                        val lng = coordinates?.longitude

                        if (lat != null && lng != null) {
                            val rpcResult = repository.findCityForLocation(lat, lng)
                            val rpcCity = rpcResult.getOrNull()

                            if (rpcResult.isSuccess && rpcCity != null) {
                                val currentCity = sessionManager.selectedCity.value
                                if (currentCity == null || currentCity.id != rpcCity.id) {
                                    if (repository.getCartCount() > 0) {
                                        pendingAutoCityChange = rpcCity
                                    } else {
                                        sessionManager.setSelectedCity(rpcCity)
                                        val userId = sessionManager.userId.value
                                        if (!userId.isNullOrBlank()) {
                                            try { repository.updateProfileCityId(userId, rpcCity.id) } catch (e: Exception) {}
                                        }
                                        snackbarMessage = "Your delivery city has been updated to ${rpcCity.name}"
                                    }
                                }
                            }
                        }
                    }
                }

                fun performLocationDetectionAndCityAssignment() {
                    coroutineScope.launch {
                        showLocationDialog = true
                        locationDetectionState = LocationDetectionState.DETECTING
                        lastDetectionTimeMs = System.currentTimeMillis()

                        val coordinates = locationDetector.getCurrentCoordinates()
                        val lat = coordinates?.latitude
                        val lng = coordinates?.longitude

                        if (lat != null && lng != null) {
                            // Primary: backend RPC for authoritative city detection
                            val rpcResult = repository.findCityForLocation(lat, lng)
                            val rpcCity = rpcResult.getOrNull()

                            if (rpcResult.isSuccess && rpcCity != null) {
                                // City found via backend RPC
                                applyDetectedCity(rpcCity)
                            } else if (rpcResult.isSuccess && rpcCity == null) {
                                // Location not serviceable — no city covers this area
                                detectedCityName = null
                                locationDetectionState = LocationDetectionState.UNSUPPORTED_AREA
                            } else {
                                // RPC failed — fall back to geocoding + client-side matching
                                val geoCity = locationDetector.getCityNameFromCoordinates(lat, lng)
                                detectedCityName = geoCity
                                val citiesResult = repository.getActiveCities()
                                val backendCities = citiesResult.getOrNull()?.filter { it.status == "active" } ?: emptyList()
                                if (backendCities.isNotEmpty()) {
                                    activeCitiesSummary = backendCities.joinToString(", ") { it.name }
                                    val matchedCity = locationDetector.matchWithBackendCities(geoCity, lat, lng, backendCities)
                                    if (matchedCity != null) {
                                        applyDetectedCity(matchedCity)
                                    } else {
                                        locationDetectionState = LocationDetectionState.UNSUPPORTED_AREA
                                    }
                                } else {
                                    if (selectedCity != null) {
                                        showLocationDialog = false
                                    } else {
                                        locationDetectionState = LocationDetectionState.UNSUPPORTED_AREA
                                    }
                                }
                            }
                        } else {
                            // Location unavailable
                            if (selectedCity != null) {
                                showLocationDialog = false
                            } else {
                                locationDetectionState = LocationDetectionState.UNSUPPORTED_AREA
                                activeCitiesSummary = "Unable to determine your location."
                            }
                        }
                    }
                }

                // Kick off the first-time city detection flow (permission prompt -> GPS ->
                // find_city_for_location RPC). Sets the dialog visible synchronously so the
                // city-picker fallback doesn't race in while detection is starting.
                fun startFirstTimeCityDetection() {
                    showLocationDialog = true
                    if (!locationDetector.hasLocationPermission()) {
                        locationDetectionState = LocationDetectionState.PERMISSION_REQUIRED
                    } else {
                        performLocationDetectionAndCityAssignment()
                    }
                }

                val locationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { permissions ->
                    val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
                    val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                    if (fineGranted || coarseGranted) {
                        performLocationDetectionAndCityAssignment()
                    } else {
                        locationDetectionState = LocationDetectionState.PERMISSION_DENIED
                        hasDeniedLocationThisSession = true
                    }
                }

                // City detection runs AFTER login (or a restored session), not on every app
                // open. If the user already has a city (locally or on profiles.city_id), skip
                // straight to Home. Only when profiles.city_id is null do we run the first-time
                // GPS detection flow. Re-detection otherwise happens only on a >30min resume
                // (see lifecycle observer below) or an explicit "Update my location" tap.
                LaunchedEffect(userId) {
                    val currentUserId = userId ?: return@LaunchedEffect
                    val cityAtStart = selectedCity
                    if (cityAtStart == null) {
                        val profileCity = repository.resolveUserCity(currentUserId).getOrNull()
                        if (profileCity != null) {
                            sessionManager.setSelectedCity(profileCity)
                        }
                    } else {
                        // Only id/name/state are persisted across app restarts (see
                        // UserSessionManager.loadSelectedCity), so serviceMode/openTime/
                        // closeTime/emergencyClosed would otherwise silently sit at their
                        // model defaults forever instead of reflecting City Admin changes.
                        val freshCity = repository.getCity(cityAtStart.id, forceRefresh = true).getOrNull()
                        if (freshCity != null) {
                            sessionManager.setSelectedCity(freshCity)
                        }
                    }
                    val addresses = repository.getAddresses(currentUserId).getOrNull()
                    if (addresses != null) {
                        if (addresses.isNotEmpty()) {
                            val def = addresses.firstOrNull { it.isDefault } ?: addresses.first()
                            sessionManager.setHasSavedAddress(true, def.label)
                        } else {
                            sessionManager.setHasSavedAddress(false)
                        }
                    }
                }

                // Rehydrate the user's cart from the cart_items table at session start.
                // Clear any leftover memory state before syncing for the current user.
                LaunchedEffect(userId) {
                    repository.resetInMemoryCart()
                    if (userId != null) {
                        repository.syncCartFromBackend()
                    }
                }

                // Android 13+ Notification Permission Prompt - asked only after login (not on
                // the very first screen), since it means nothing to a customer who hasn't signed
                // in yet and a denial here shouldn't block anything: the token still gets
                // registered either way (data pushes still work, and a later permission grant
                // just starts showing them).
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { /* Permission response handled by system; registration doesn't depend on it */ }

                LaunchedEffect(userId) {
                    val currentUserId = userId ?: return@LaunchedEffect
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    PushTokenManager.ensurePushTokenRegistered(this@MainActivity, sessionManager, repository)
                    // Fetch latest unread notifications count
                    repository.refreshUnreadNotificationCount(currentUserId)
                }

                // Re-check location and ensure session validity when app is resumed
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            Analytics.resumeHeartbeat()
                            val currentUserId = sessionManager.userId.value
                            if (!currentUserId.isNullOrBlank()) {
                                coroutineScope.launch {
                                    repository.refreshUnreadNotificationCount(currentUserId)
                                }
                                coroutineScope.launch {
                                    val pendingOrdersRes = repository.getPendingUpiOrders(currentUserId)
                                    pendingOrdersRes.getOrNull()?.forEach { pendingOrder ->
                                        val pOrderId = pendingOrder.id
                                        if (!pOrderId.isNullOrBlank()) {
                                            repository.syncRazorpayPayment(pOrderId)
                                        }
                                    }
                                }
                                coroutineScope.launch {
                                    PushTokenManager.ensurePushTokenRegistered(this@MainActivity, sessionManager, repository)
                                }
                            }
                            coroutineScope.launch {
                                try {
                                    repository.ensureValidSession()
                                } catch (e: Exception) {
                                    // Handled in repository
                                }
                            }
                            val elapsed = System.currentTimeMillis() - lastDetectionTimeMs
                            if (lastDetectionTimeMs > 0 && elapsed > 30 * 60 * 1000L) {
                                recheckLocationSilently()
                            }
                        } else if (event == Lifecycle.Event.ON_PAUSE) {
                            Analytics.pauseHeartbeat()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                    }
                }

                // Periodic Single Device Session Check (every 5 minutes, only while the app is open)
                // Ensures that if the account is logged in on another device, this device
                // is promptly logged out even if the user stays continuously on the same screen.
                LaunchedEffect(userId) {
                    val currentUserId = userId ?: return@LaunchedEffect
                    // Only while the app is on screen (was every 2 min, also in the background)
                    lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (isActive) {
                        delay(5 * 60 * 1000L) // 5 minutes
                        try {
                            repository.checkStillActiveDevice()
                        } catch (e: Exception) {
                            android.util.Log.w("MainActivity", "Periodic session check failed: ${e.message}")
                        }
                    }
                    }
                }

                var pendingSessionExpired by remember { mutableStateOf<String?>(null) }

                // Redirect to login when session expires
                LaunchedEffect(Unit) {
                    sessionManager.sessionExpiredEvent.collectLatest { message ->
                        if (isNavGraphReady) {
                            snackbarMessage = message
                            if (currentDestination != Screen.Auth.route) {
                                try {
                                    navController.navigate(Screen.Auth.route) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                } catch (e: Exception) {
                                    android.util.Log.w("MainActivity", "Failed to navigate to Auth: ${e.message}")
                                }
                            }
                        } else {
                            pendingSessionExpired = message
                        }
                    }
                }

                // Handle session expired that occurred while startup checks were running
                LaunchedEffect(isNavGraphReady, pendingSessionExpired) {
                    val pendingMsg = pendingSessionExpired
                    if (isNavGraphReady && pendingMsg != null) {
                        pendingSessionExpired = null
                        snackbarMessage = pendingMsg
                        if (currentDestination != Screen.Auth.route) {
                            try {
                                navController.navigate(Screen.Auth.route) {
                                    popUpTo(0) { inclusive = true }
                                }
                            } catch (e: Exception) {
                                android.util.Log.w("MainActivity", "Failed to navigate to Auth on pending session: ${e.message}")
                            }
                        }
                    }
                }

                // Show snackbar for city updates / notifications
                LaunchedEffect(snackbarMessage) {
                    snackbarMessage?.let {
                        snackbarHostState.showSnackbar(it)
                        snackbarMessage = null
                    }
                }

                // In-app notification from FCM
                var activeNotification by remember { mutableStateOf<InAppNotification?>(null) }

                // Collect in-app push messages
                LaunchedEffect(Unit) {
                    CustomerFcmService.inAppEvents.collectLatest { notification ->
                        activeNotification = notification
                    }
                }

                // A Quick Helper or price-quote push opens its own screen
                val openScreenName by pendingOpenScreen
                LaunchedEffect(openScreenName, currentDestination, isNavGraphReady) {
                    val name = openScreenName ?: return@LaunchedEffect
                    if (!isNavGraphReady || currentDestination == null || currentDestination == Screen.Auth.route || currentDestination == Screen.LocationOnboarding.route) return@LaunchedEffect
                    try {
                        navController.navigate(when (name) { "quotes" -> Screen.Quotes.route; "market_offers" -> Screen.MarketOffers.route; "market_applications" -> Screen.MarketApplications.route; "market_sell" -> Screen.MarketSell.createRoute(); "market_saved" -> Screen.MarketSaved.route; "market_dashboard" -> Screen.MarketDashboard.route; else -> Screen.Helper.route })
                    } catch (e: Exception) {
                        android.util.Log.w("MainActivity", "Failed to open $name: ${e.message}")
                    }
                    pendingOpenScreen.value = null
                }

                // A Marketplace link opens that post (or the Marketplace screen it names), after login and location
                val marketLink by pendingMarketLink
                LaunchedEffect(marketLink, currentDestination, isNavGraphReady) {
                    val link = marketLink ?: return@LaunchedEffect
                    if (!isNavGraphReady || currentDestination == null || currentDestination == Screen.Auth.route || currentDestination == Screen.LocationOnboarding.route) return@LaunchedEffect
                    val route = when (link) {
                        is com.example.ui.screens.market.MarketLink.Listing -> Screen.MarketDetail.createRoute(link.id)
                        com.example.ui.screens.market.MarketLink.Offers -> Screen.MarketOffers.route
                        com.example.ui.screens.market.MarketLink.Saved -> Screen.MarketSaved.route
                        com.example.ui.screens.market.MarketLink.Map -> Screen.MarketMap.route
                        com.example.ui.screens.market.MarketLink.Dashboard -> Screen.MarketDashboard.route
                        com.example.ui.screens.market.MarketLink.Home -> Screen.Market.route
                    }
                    try {
                        navController.navigate(route) { launchSingleTop = true }
                    } catch (e: Exception) {
                        android.util.Log.w("MainActivity", "Failed to open market link: ${e.message}")
                    }
                    pendingMarketLink.value = null
                }

                // Navigation if opened with deep link or notification extra
                val targetOrderId by pendingOrderId
                val shouldOpenOrders by pendingOpenOrders
                LaunchedEffect(targetOrderId, shouldOpenOrders, currentDestination, isNavGraphReady) {
                    if (!isNavGraphReady || currentDestination == null) return@LaunchedEffect
                    val orderId = targetOrderId
                    if (!orderId.isNullOrBlank() && currentDestination != Screen.Auth.route && currentDestination != Screen.LocationOnboarding.route) {
                        try {
                            navController.navigate(Screen.OrderDetail.createRoute(orderId))
                            pendingOrderId.value = null
                        } catch (e: Exception) {
                            android.util.Log.w("MainActivity", "Failed to navigate to OrderDetail: ${e.message}")
                        }
                    } else if (shouldOpenOrders && currentDestination != Screen.Auth.route && currentDestination != Screen.LocationOnboarding.route) {
                        try {
                            navController.navigate(Screen.Orders.route)
                            pendingOpenOrders.value = false
                        } catch (e: Exception) {
                            android.util.Log.w("MainActivity", "Failed to navigate to Orders: ${e.message}")
                        }
                    }
                }

                // City picker at MainActivity level should NEVER be shown when on Auth screen, when user is not logged in, or on LocationOnboarding screen
                val isAuthenticated = !userId.isNullOrBlank() && sessionManager.hasSavedSession()
                val canShowGlobalCityPicker = isAuthenticated &&
                        currentDestination != null &&
                        currentDestination != Screen.Auth.route &&
                        currentDestination != Screen.LocationOnboarding.route

                LaunchedEffect(selectedCity, showLocationDialog, currentDestination, isAuthenticated) {
                    if (!canShowGlobalCityPicker) {
                        showCityPicker = false
                        showLocationDialog = false
                    } else if (selectedCity == null && !showLocationDialog && (currentDestination == Screen.Home.route || currentDestination == Screen.Hub.route)) {
                        showCityPicker = true
                    }
                }

                // Bottom bar visible only on top-level tabs
                val isTopLevelDestination = currentDestination in listOf(
                    Screen.Hub.route,
                    Screen.Home.route,
                    Screen.Cart.route,
                    Screen.Orders.route,
                    Screen.Profile.route,
                    Screen.Stores.route
                )

                when (val startupState = startupCheckResult) {
                    is StartupCheckResult.BlockingUpdate -> {
                        BlockingUpdateScreen(
                            updateMessage = startupState.updateMessage,
                            updateUrl = startupState.updateUrl
                        )
                    }
                    is StartupCheckResult.Maintenance -> {
                        MaintenanceScreen(
                            message = startupState.message,
                            isChecking = isCheckingStartup,
                            onRetry = { executeStartupChecks() }
                        )
                    }
                    null -> {
                        com.example.ui.components.BrandSplash()
                    }
                    is StartupCheckResult.Passed -> {
                        Scaffold(
                            modifier = Modifier.fillMaxSize().then(com.example.ui.components.globalTapFeedbackModifier),
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                            bottomBar = {
                                if (isTopLevelDestination) {
                                    Column {
                                    HorizontalDivider(color = com.example.ui.theme.OutlineSoft, thickness = 1.dp)
                                    NavigationBar(
                                        containerColor = Color.White,
                                        tonalElevation = 0.dp
                                    ) {
                                        val groceryCart by repository.groceryCart.collectAsState()
                                        val hotelCart by repository.hotelCart.collectAsState()
                                        val cartCount = groceryCart.sumOf { it.quantity } + hotelCart.sumOf { it.quantity }

                                        val navItemColors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = NaturalPrimary,
                                            selectedTextColor = NaturalPrimary,
                                            indicatorColor = NaturalPrimaryContainer,
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )

                                NavigationBarItem(
                                    selected = (currentDestination == Screen.Hub.route || currentDestination == Screen.Home.route || currentDestination == Screen.Stores.route),
                                    onClick = {
                                        // Home always goes back to the all-in-one home (Food and Stores are sections inside it)
                                        if (currentDestination != Screen.Hub.route) navController.navigate(Screen.Hub.route) {
                                            popUpTo(Screen.Hub.route) { inclusive = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    icon = {
Box(Modifier.navIconScale((currentDestination == Screen.Hub.route || currentDestination == Screen.Home.route || currentDestination == Screen.Stores.route))) {
                                        Icon(
                                            if ((currentDestination == Screen.Hub.route || currentDestination == Screen.Home.route || currentDestination == Screen.Stores.route)) Icons.Filled.Storefront else Icons.Outlined.Storefront,
                                            contentDescription = "Home"
                                        )
                                    }
                                    },
                                    label = { Text("Home", fontWeight = if ((currentDestination == Screen.Hub.route || currentDestination == Screen.Home.route || currentDestination == Screen.Stores.route)) FontWeight.Bold else FontWeight.Medium, fontSize = 11.sp) },
                                    colors = navItemColors,
                                    modifier = Modifier.navTopIndicator((currentDestination == Screen.Hub.route || currentDestination == Screen.Home.route || currentDestination == Screen.Stores.route)).testTag("nav_item_home")
                                )

                                NavigationBarItem(
                                    selected = currentDestination == Screen.Cart.route,
                                    onClick = {
                                        navController.navigate(Screen.Cart.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
Box(Modifier.navIconScale(currentDestination == Screen.Cart.route)) {
                                        BadgedBox(
                                            badge = {
                                                if (cartCount > 0) {
                                                    Badge(containerColor = NaturalBadgeRed, contentColor = Color.White) {
                                                        Text("$cartCount", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                if (currentDestination == Screen.Cart.route) Icons.Filled.ShoppingCart else Icons.Outlined.ShoppingCart,
                                                contentDescription = "Cart"
                                            )
                                        }
                                    }
                                    },
                                    label = { Text("Cart", fontWeight = if (currentDestination == Screen.Cart.route) FontWeight.Bold else FontWeight.Medium, fontSize = 11.sp) },
                                    colors = navItemColors,
                                    modifier = Modifier.navTopIndicator(currentDestination == Screen.Cart.route).testTag("nav_item_cart")
                                )

                                NavigationBarItem(
                                    selected = currentDestination == Screen.Orders.route,
                                    onClick = {
                                        navController.navigate(Screen.Orders.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
Box(Modifier.navIconScale(currentDestination == Screen.Orders.route)) {
                                        Icon(
                                            if (currentDestination == Screen.Orders.route) Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                            contentDescription = "Orders"
                                        )
                                    }
                                    },
                                    label = { Text("Orders", fontWeight = if (currentDestination == Screen.Orders.route) FontWeight.Bold else FontWeight.Medium, fontSize = 11.sp) },
                                    colors = navItemColors,
                                    modifier = Modifier.navTopIndicator(currentDestination == Screen.Orders.route).testTag("nav_item_orders")
                                )

                                NavigationBarItem(
                                    selected = currentDestination == Screen.Profile.route,
                                    onClick = {
                                        navController.navigate(Screen.Profile.route) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
Box(Modifier.navIconScale(currentDestination == Screen.Profile.route)) {
                                        Icon(
                                            if (currentDestination == Screen.Profile.route) Icons.Filled.Person else Icons.Outlined.Person,
                                            contentDescription = "Profile"
                                        )
                                    }
                                    },
                                    label = { Text("Profile", fontWeight = if (currentDestination == Screen.Profile.route) FontWeight.Bold else FontWeight.Medium, fontSize = 11.sp) },
                                    colors = navItemColors,
                                    modifier = Modifier.navTopIndicator(currentDestination == Screen.Profile.route).testTag("nav_item_profile")
                                )
                            }
                                    }
                        }
                    }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        var verifiedHasAddress by remember { mutableStateOf<Boolean?>(null) }

                        LaunchedEffect(Unit) {
                            if (sessionManager.hasSavedSession()) {
                                val currentUserId = sessionManager.getUserId()
                                if (currentUserId != null) {
                                    val result = repository.getCustomerAddressCount(currentUserId)
                                    val actuallyHasAddress = (result.getOrNull() ?: 0) > 0
                                    if (actuallyHasAddress != sessionManager.hasSavedAddress()) {
                                        sessionManager.setHasSavedAddress(actuallyHasAddress)
                                    }
                                    verifiedHasAddress = actuallyHasAddress
                                } else {
                                    verifiedHasAddress = sessionManager.hasSavedAddress()
                                }
                            } else {
                                verifiedHasAddress = false
                            }
                        }

                        if (sessionManager.hasSavedSession() && verifiedHasAddress == null) {
                            com.example.ui.components.BrandSplash()
                        } else {
                            val startDestination = remember(verifiedHasAddress) {
                                if (!sessionManager.hasSavedSession()) {
                                    Screen.Auth.route
                                } else if (sessionManager.selectedCity.value != null && (verifiedHasAddress ?: sessionManager.hasSavedAddress())) {
                                    Screen.Hub.route
                                } else {
                                    Screen.LocationOnboarding.route
                                }
                            }
                            CompositionLocalProvider(LocalActivePromo provides promoState) {
                            Column(modifier = Modifier.fillMaxSize()) {
                            OfferRibbon()
                            NavHost(
                                navController = navController,
                                startDestination = startDestination,
                                modifier = Modifier.weight(1f)
                            ) {
                            composable(Screen.Hub.route) {
                                val hubCity by sessionManager.selectedCity.collectAsState()
                                val hubStores = rememberStoresConfig(hubCity?.id)
                                val hubHelper = rememberHelperEnabled(hubCity?.id)
                                val hubMode = hubCity?.serviceMode ?: "both"
                                val hubDeals = com.example.ui.screens.rememberDealsEnabled()
                                val hubMarketOn by produceState<Boolean>(true, hubCity?.id) {
                                    value = hubCity?.id?.let { com.example.data.repository.MarketRepository.settings(it).getOrNull()?.enabled } ?: true
                                }
                                fun openFood(mode: BrowsingMode) {
                                    HomeRequest.mode = mode
                                    navController.navigate(Screen.Home.route) { launchSingleTop = true }
                                }
                                com.example.ui.screens.hub.HubHomeScreen(
                                    repository = repository,
                                    tiles = com.example.ui.screens.hub.HubTiles(
                                        food = hubMode != "grocery_only",
                                        stores = hubMode != "food_only",
                                        storesAreShops = hubStores.enabled,
                                        deals = hubDeals, // shows once Online Deals is switched on in City Admin
                                        market = hubMarketOn,
                                        helper = hubHelper,
                                    ),
                                    actions = com.example.ui.screens.hub.HubActions(
                                        openSection = { s ->
                                            when (s) {
                                                com.example.ui.screens.hub.HubSection.Food -> openFood(BrowsingMode.HOTELS)
                                                com.example.ui.screens.hub.HubSection.Stores ->
                                                    if (hubStores.enabled) navController.navigate(Screen.Stores.route) { launchSingleTop = true } else openFood(BrowsingMode.GROCERY)
                                                com.example.ui.screens.hub.HubSection.Deals -> navController.navigate(Screen.Deals.route)
                                                com.example.ui.screens.hub.HubSection.Jobs -> navController.navigate(Screen.Jobs.route)
                                                com.example.ui.screens.hub.HubSection.Property -> navController.navigate(Screen.MarketSection.createRoute("property"))
                                                com.example.ui.screens.hub.HubSection.SecondHand -> navController.navigate(Screen.MarketSection.createRoute("item"))
                                                com.example.ui.screens.hub.HubSection.Helper -> navController.navigate(Screen.Helper.route)
                                            }
                                        },
                                        openSearch = { navController.navigate(Screen.HubSearch.route) },
                                        openHotel = { id, name -> navController.navigate(Screen.HotelMenu.createRoute(id, name)) },
                                        openStore = { navController.navigate(Screen.StoreDetail.createRoute(it)) },
                                        openListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                        openGovtJobs = {
                                            com.example.ui.screens.market.JobsRequest.tab = com.example.ui.screens.market.JobsTab.Government
                                            navController.navigate(Screen.Jobs.route)
                                        },
                                        openApplications = { navController.navigate(Screen.MarketApplications.route) },
                                        openAddress = { navController.navigate(Screen.AddressBook.route) },
                                        openNotifications = { navController.navigate(Screen.Notifications.route) },
                                        openProfile = {
                                            navController.navigate(Screen.Profile.route) {
                                                popUpTo(Screen.Hub.route) { saveState = true }
                                                launchSingleTop = true
                                            }
                                        },
                                    ),
                                )
                            }

                            composable(Screen.HubSearch.route) {
                                val searchCity by sessionManager.selectedCity.collectAsState()
                                val searchStores = rememberStoresConfig(searchCity?.id)
                                com.example.ui.screens.hub.HubSearchScreen(
                                    repository = repository,
                                    storesOn = searchStores.enabled,
                                    onBack = { navController.popBackStack() },
                                    onOpenHotel = { id, name -> navController.navigate(Screen.HotelMenu.createRoute(id, name)) },
                                    onOpenStore = { navController.navigate(Screen.StoreDetail.createRoute(it)) },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onOpenGovtJobs = {
                                        com.example.ui.screens.market.JobsRequest.tab = com.example.ui.screens.market.JobsTab.Government
                                        navController.navigate(Screen.Jobs.route)
                                    },
                                )
                            }

                            composable(Screen.Jobs.route) {
                                com.example.ui.screens.market.JobsScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onPostWork = { if (sessionManager.isLoggedIn.value) navController.navigate(Screen.MarketSell.createRoute("job", auto = true)) else navController.navigate(Screen.Auth.route) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                    onReport = { navController.navigate(Screen.HelpSupport.createRoute()) },
                                )
                            }

                            composable(
                                route = Screen.MarketSection.route,
                                arguments = listOf(navArgument("kind") { type = NavType.StringType })
                            ) { entry ->
                                val sectionKind = entry.arguments?.getString("kind")
                                val sellIn: () -> Unit = { if (sessionManager.isLoggedIn.value) navController.navigate(Screen.MarketSell.createRoute(sectionKind, auto = true)) else navController.navigate(Screen.Auth.route) }
                                // Property and Second-hand have their own pages; anything else keeps the Marketplace page
                                if (sectionKind == "item") com.example.ui.screens.market.SecondHandScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onSell = sellIn,
                                    onSaved = { navController.navigate(Screen.MarketSaved.route) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                ) else if (sectionKind == "property") com.example.ui.screens.market.PropertyScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onSell = sellIn,
                                    onSaved = { navController.navigate(Screen.MarketSaved.route) },
                                    onMap = { navController.navigate(Screen.MarketMap.route) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                ) else com.example.ui.screens.market.MarketScreen(
                                    sessionManager = sessionManager,
                                    section = sectionKind,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onSell = sellIn,
                                    onOffers = { if (sessionManager.isLoggedIn.value) navController.navigate(Screen.MarketOffers.route) else navController.navigate(Screen.Auth.route) },
                                    onSaved = { navController.navigate(Screen.MarketSaved.route) },
                                    onMap = { navController.navigate(Screen.MarketMap.route) },
                                    onDashboard = { navController.navigate(Screen.MarketDashboard.route) },
                                    onCompare = { navController.navigate(Screen.MarketCompare.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }

                            composable(Screen.Home.route) {
                                val defaultAddressLabel by sessionManager.defaultAddressLabel.collectAsState()
                                // opened from a tile on the all-in-one home: show only that section, back returns there
                                val homeFromHub = androidx.compose.runtime.saveable.rememberSaveable { navController.previousBackStackEntry?.destination?.route == Screen.Hub.route }
                                HomeScreen(
                                    onExitSection = if (homeFromHub) ({ navController.popBackStack(); Unit }) else null,
                                    repository = repository,
                                    selectedCity = selectedCity,
                                    deliveryAddressLabel = defaultAddressLabel,
                                    onCityChangeRequested = { showCityPicker = true },
                                    onNavigateToCart = { navController.navigate(Screen.Cart.route) },
                                    onNavigateToHotelMenu = { vendorId, vendorName ->
                                        navController.navigate(Screen.HotelMenu.createRoute(vendorId, vendorName))
                                    },
                                    onOpenSettings = if (com.example.BuildConfig.DEBUG) { { showSupabaseSettings = true } } else null,
                                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                                    onProceedToCheckout = { isHotel ->
                                        navController.navigate(Screen.Checkout.createRoute(isHotel, null))
                                    },
                                    onNavigateToWallet = { navController.navigate(Screen.Wallet.route) },
                                    onNavigateToHelper = { navController.navigate(Screen.Helper.route) },
                                    onNavigateToMarket = { navController.navigate(Screen.Market.route) },
                                    onNavigateToDeals = { navController.navigate(Screen.Deals.route) },
                                    onNavigateToOrder = { id -> navController.navigate(Screen.OrderDetail.createRoute(id)) },
                                    onNavigateToStores = {
                                        navController.navigate(Screen.Stores.route) { popUpTo(Screen.Home.route) { inclusive = true } }
                                    },
                                    onNavigateToHelp = { navController.navigate(Screen.HelpSupport.createRoute()) },
                                    onNavigateToReferEarn = { navController.navigate(Screen.ReferEarn.route) }
                                )
                            }

                            composable(Screen.LocationOnboarding.route) {
                                LocationOnboardingScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onComplete = {
                                        navController.navigate(Screen.Hub.route) {
                                            popUpTo(Screen.LocationOnboarding.route) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(
                                route = Screen.HotelMenu.route,
                                arguments = listOf(
                                    navArgument("vendorId") { type = NavType.StringType },
                                    navArgument("vendorName") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val vendorId = backStackEntry.arguments?.getString("vendorId") ?: ""
                                val rawVendorName = backStackEntry.arguments?.getString("vendorName") ?: "Hotel"
                                val vendorName = try {
                                    java.net.URLDecoder.decode(rawVendorName, "UTF-8")
                                } catch (e: Exception) {
                                    rawVendorName
                                }
                                HotelMenuScreen(
                                    vendorId = vendorId,
                                    vendorName = vendorName,
                                    cityId = selectedCity?.id ?: "",
                                    repository = repository,
                                    onBack = { navController.popBackStack() },
                                    onNavigateToCart = { navController.navigate(Screen.Cart.route) },
                                    onProceedToCheckout = { isHotel ->
                                        navController.navigate(Screen.Checkout.createRoute(isHotel, null))
                                    }
                                )
                            }

                            composable(Screen.Cart.route) {
                                CartScreen(
                                    cityId = selectedCity?.id,
                                    repository = repository,
                                    onBack = { navController.popBackStack() },
                                    onProceedToCheckout = { isHotel, coupon ->
                                        navController.navigate(Screen.Checkout.createRoute(isHotel, coupon))
                                    }
                                )
                            }

                            composable(
                                route = Screen.Checkout.route,
                                arguments = listOf(
                                    navArgument("isHotel") { type = NavType.BoolType },
                                    navArgument("couponCode") { type = NavType.StringType }
                                )
                            ) { backStackEntry ->
                                val isHotel = backStackEntry.arguments?.getBoolean("isHotel") ?: false
                                val coupon = backStackEntry.arguments?.getString("couponCode")?.takeIf { it != "none" }
                                CheckoutScreen(
                                    isHotel = isHotel,
                                    couponCode = coupon,
                                    cityId = selectedCity?.id,
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOrderPlacedSuccess = { orderId, amount ->
                                        // Fires only here — the single real order-success callback
                                        // every placement path (COD, UPI, pending-sync) routes
                                        // through — never on a payment-method click or form submit.
                                        Analytics.trackEvent("order_placed", mapOf("order_id" to orderId, "amount" to amount))
                                        navController.navigate(Screen.OrderDetail.createRoute(orderId)) {
                                            popUpTo(Screen.Hub.route)
                                        }
                                    },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }

                            composable(Screen.Orders.route) {
                                OrdersScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onNavigateToDetail = { orderId ->
                                        navController.navigate(Screen.OrderDetail.createRoute(orderId))
                                    },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }

                            composable(
                                route = Screen.OrderDetail.route,
                                arguments = listOf(navArgument("orderId") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val orderId = backStackEntry.arguments?.getString("orderId") ?: ""
                                OrderDetailScreen(
                                    orderId = orderId,
                                    cityId = selectedCity?.id,
                                    repository = repository,
                                    onBack = { navController.popBackStack() },
                                    onNavigateToCart = { navController.navigate(Screen.Cart.route) }
                                )
                            }

                            composable(Screen.Profile.route) {
                                ProfileScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onNavigateToCityPicker = { showCityPicker = true },
                                    onNavigateToWallet = { navController.navigate(Screen.Wallet.route) },
                                    onNavigateToReferEarn = { navController.navigate(Screen.ReferEarn.route) },
                                    onNavigateToAgentCode = { navController.navigate(Screen.AgentCode.route) },
                                    onNavigateToMarket = { navController.navigate(Screen.Market.route) },
                                    onNavigateToEditProfile = { navController.navigate(Screen.EditProfile.route) },
                                    onNavigateToAddresses = { navController.navigate(Screen.AddressBook.route) },
                                    onNavigateToMyReviews = { navController.navigate(Screen.MyReviews.route) },
                                    onNavigateToHelp = { navController.navigate(Screen.HelpSupport.createRoute()) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                    onOpenSettings = if (com.example.BuildConfig.DEBUG) { { showSupabaseSettings = true } } else null,
                                    onNavigateToNotifications = { navController.navigate(Screen.Notifications.route) },
                                    onLogoutSuccess = {
                                        navController.navigate(Screen.Auth.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }

                            composable(Screen.Deals.route) {
                                com.example.ui.screens.deals.DealsHomeScreen(
                                    onBack = { navController.popBackStack() },
                                    onOpenDeal = { navController.navigate(Screen.DealDetail.createRoute(it)) },
                                    onOpenList = { navController.navigate(Screen.DealsList.createRoute(it)) }
                                )
                            }
                            composable(
                                Screen.DealsList.route,
                                arguments = listOf("cat", "store", "q", "title", "ending").map { k ->
                                    androidx.navigation.navArgument(k) { type = androidx.navigation.NavType.StringType; defaultValue = "" }
                                }
                            ) { entry ->
                                val a = entry.arguments
                                com.example.ui.screens.deals.DealsListScreen(
                                    args = com.example.ui.screens.deals.DealsListArgs(
                                        category = a?.getString("cat")?.takeIf { it.isNotBlank() },
                                        storeId = a?.getString("store")?.takeIf { it.isNotBlank() },
                                        query = a?.getString("q")?.takeIf { it.isNotBlank() },
                                        title = a?.getString("title")?.takeIf { it.isNotBlank() } ?: "Deals",
                                        ending = a?.getString("ending") == "true"
                                    ),
                                    onBack = { navController.popBackStack() },
                                    onOpenDeal = { navController.navigate(Screen.DealDetail.createRoute(it)) }
                                )
                            }
                            composable(
                                Screen.DealDetail.route,
                                arguments = listOf(androidx.navigation.navArgument("dealId") { type = androidx.navigation.NavType.StringType })
                            ) { entry ->
                                com.example.ui.screens.deals.DealDetailScreen(
                                    dealId = entry.arguments?.getString("dealId").orEmpty(),
                                    onBack = { navController.popBackStack() },
                                    onOpenDeal = { navController.navigate(Screen.DealDetail.createRoute(it)) }
                                )
                            }
                            composable(Screen.Market.route) {
                                com.example.ui.screens.market.MarketScreen(
                                    onTab = goMarketTab,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onSell = { if (sessionManager.isLoggedIn.value) navController.navigate(Screen.MarketSell.createRoute()) else navController.navigate(Screen.Auth.route) },
                                    onOffers = { if (sessionManager.isLoggedIn.value) navController.navigate(Screen.MarketOffers.route) else navController.navigate(Screen.Auth.route) },
                                    onSaved = { navController.navigate(Screen.MarketSaved.route) },
                                    onMap = { navController.navigate(Screen.MarketMap.route) },
                                    onDashboard = { navController.navigate(Screen.MarketDashboard.route) },
                                    onCompare = { navController.navigate(Screen.MarketCompare.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }
                            composable(Screen.MarketSaved.route) {
                                com.example.ui.screens.market.MarketSavedScreen(
                                    onTab = goMarketTab,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }
                            composable(Screen.MarketDashboard.route) {
                                com.example.ui.screens.market.MarketDashboardScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }
                            composable(
                                Screen.MarketCompare.route,
                                arguments = listOf(androidx.navigation.navArgument("items") { type = androidx.navigation.NavType.StringType })
                            ) { entry ->
                                val parts = entry.arguments?.getString("items").orEmpty().split(",").filter { it.isNotBlank() }.map { it.split("~") }
                                com.example.ui.screens.market.MarketCompareScreen(
                                    ids = parts.map { it[0] },
                                    distances = parts.mapNotNull { p -> p.getOrNull(1)?.toDoubleOrNull()?.let { p[0] to it } }.toMap(),
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) }
                                )
                            }
                            composable(Screen.MarketMap.route) {
                                com.example.ui.screens.market.MarketMapScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    mapSlot = { pins, cLat, cLng ->
                                        val mapState = com.example.ui.components.map.rememberSndmartMapState(com.example.ui.components.map.GeoLatLng(cLat, cLng), 13f)
                                        val mapProvider = com.example.data.maps.rememberMapProviderState(repository)
                                        com.example.ui.components.map.SndmartMap(
                                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                                            state = mapState,
                                            mapProviderState = mapProvider,
                                            markers = pins.map {
                                                com.example.ui.components.map.SndmartMarker(
                                                    id = it.id, position = com.example.ui.components.map.GeoLatLng(it.lat, it.lng), title = it.title, snippet = it.snippet,
                                                    tint = if (it.featured) com.example.ui.components.map.MarkerTint.ORANGE else com.example.ui.components.map.MarkerTint.RED,
                                                )
                                            },
                                            myLocationEnabled = true,
                                            testTag = "market_city_map",
                                        )
                                    }
                                )
                            }
                            composable(
                                Screen.MarketDetail.route,
                                arguments = listOf(androidx.navigation.navArgument("listingId") { type = androidx.navigation.NavType.StringType })
                            ) { entry ->
                                com.example.ui.screens.market.MarketDetailScreen(
                                    listingId = entry.arguments?.getString("listingId").orEmpty(),
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                    onOffers = { navController.navigate(Screen.MarketOffers.route) },
                                    onApplications = { navController.navigate(Screen.MarketApplications.route) },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    mapSlot = { lat, lng ->
                                        val mapState = com.example.ui.components.map.rememberSndmartMapState(com.example.ui.components.map.GeoLatLng(lat, lng), 16f)
                                        val mapProvider = com.example.data.maps.rememberMapProviderState(repository)
                                        com.example.ui.components.map.SndmartMap(
                                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                                            state = mapState,
                                            mapProviderState = mapProvider,
                                            markers = listOf(com.example.ui.components.map.SndmartMarker(id = "item", position = com.example.ui.components.map.GeoLatLng(lat, lng), title = "Around here")),
                                            testTag = "market_detail_map",
                                        )
                                    }
                                )
                            }
                            composable(
                                Screen.MarketSell.route,
                                arguments = listOf(
                                    navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null },
                                    navArgument("auto") { type = NavType.BoolType; defaultValue = false },
                                ),
                            ) { entry ->
                                val sellSection = entry.arguments?.getString("section")?.takeIf { it.isNotBlank() }
                                com.example.ui.screens.market.MarketSellScreen(
                                    // a section's own Sell page has no Marketplace tabs
                                    onTab = if (sellSection == null) goMarketTab else null,
                                    sessionManager = sessionManager,
                                    section = sellSection,
                                    autoPost = entry.arguments?.getBoolean("auto") == true,
                                    onBack = { navController.popBackStack() },
                                    onPost = { navController.navigate(Screen.MarketPost.createRoute(sellSection)) },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) }
                                )
                            }
                            composable(
                                Screen.MarketPost.route,
                                arguments = listOf(navArgument("section") { type = NavType.StringType; nullable = true; defaultValue = null }),
                            ) { entry ->
                                com.example.ui.screens.market.MarketPostScreen(
                                    sessionManager = sessionManager,
                                    section = entry.arguments?.getString("section")?.takeIf { it.isNotBlank() },
                                    onBack = { navController.popBackStack() },
                                    onPosted = { navController.popBackStack() },
                                    pinSlot = { lat, lng, onPick ->
                                        val mapState = com.example.ui.components.map.rememberSndmartMapState(com.example.ui.components.map.GeoLatLng(lat, lng), 16f)
                                        val mapProvider = com.example.data.maps.rememberMapProviderState(repository)
                                        com.example.ui.components.map.SndmartMap(
                                            modifier = androidx.compose.ui.Modifier.fillMaxSize(),
                                            state = mapState,
                                            mapProviderState = mapProvider,
                                            markers = listOf(com.example.ui.components.map.SndmartMarker(
                                                id = "pin", position = com.example.ui.components.map.GeoLatLng(lat, lng), title = "The item is here", draggable = true,
                                                onDragEnd = { onPick(it.lat, it.lng) },
                                            )),
                                            onMapClick = { onPick(it.lat, it.lng) },
                                            myLocationEnabled = true,
                                            testTag = "market_pin_map",
                                        )
                                    }
                                )
                            }
                            composable(Screen.MarketOffers.route) {
                                com.example.ui.screens.market.MarketOffersScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                    onTab = goMarketTab,
                                )
                            }
                            composable(Screen.MarketApplications.route) {
                                com.example.ui.screens.market.MarketOffersScreen(
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenListing = { navController.navigate(Screen.MarketDetail.createRoute(it)) },
                                    onRequireLogin = { navController.navigate(Screen.Auth.route) },
                                    startTab = 1,
                                    onTab = goMarketTab,
                                )
                            }

                            composable(Screen.Notifications.route) {
                                NotificationsScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onNavigateToOrder = { orderId ->
                                        navController.navigate(Screen.OrderDetail.createRoute(orderId))
                                    },
                                    onBack = { navController.popBackStack() },
                                    onNavigateToWallet = { navController.navigate(Screen.Wallet.route) }
                                )
                            }

                            composable(Screen.Stores.route) {
                                val storesHelperOn = rememberHelperEnabled(selectedCity?.id)
                                val storesFromHub = androidx.compose.runtime.saveable.rememberSaveable { navController.previousBackStackEntry?.destination?.route == Screen.Hub.route }
                                StoresScreen(
                                    showModeTabs = !storesFromHub,
                                    repository = repository,
                                    cityId = selectedCity?.id,
                                    cityName = selectedCity?.name,
                                    helperOn = storesHelperOn,
                                    onOpenCategory = { navController.navigate(Screen.StoreCategory.createRoute(it)) },
                                    onOpenStore = { navController.navigate(Screen.StoreDetail.createRoute(it)) },
                                    onOpenGrocery = {
                                        HomeRequest.mode = BrowsingMode.GROCERY
                                        navController.navigate(Screen.Home.route) { popUpTo(Screen.Stores.route) { inclusive = true } }
                                    },
                                    onOpenFood = {
                                        HomeRequest.mode = BrowsingMode.HOTELS
                                        navController.navigate(Screen.Home.route) { popUpTo(Screen.Stores.route) { inclusive = true } }
                                    },
                                    onOpenHelper = { navController.navigate(Screen.Helper.route) },
                                    onOpenMarket = { navController.navigate(Screen.Market.route) },
                                    onOpenDeals = { navController.navigate(Screen.Deals.route) },
                                    onOpenAddresses = { navController.navigate(Screen.AddressBook.route) },
                                    onNotAvailable = {
                                        navController.navigate(Screen.Home.route) { popUpTo(Screen.Stores.route) { inclusive = true } }
                                    },
                                    onOpenQuotes = { navController.navigate(Screen.Quotes.route) },
                                    onChangeCity = { showCityPicker = true },
                                    onOpenNotifications = { navController.navigate(Screen.Notifications.route) },
                                    onOpenWallet = { navController.navigate(Screen.Wallet.route) },
                                    onOpenReferEarn = { navController.navigate(Screen.ReferEarn.route) },
                                    onOpenHelp = { navController.navigate(Screen.HelpSupport.createRoute()) },
                                    onOpenCart = { navController.navigate(Screen.Checkout.createRoute(true, null)) }
                                )
                            }

                            composable(
                                route = Screen.StoreCategory.route,
                                arguments = listOf(androidx.navigation.navArgument("categoryId") { type = androidx.navigation.NavType.StringType })
                            ) { entry ->
                                StoreCategoryScreen(
                                    repository = repository,
                                    cityId = selectedCity?.id,
                                    categoryId = entry.arguments?.getString("categoryId").orEmpty(),
                                    onBack = { navController.popBackStack() },
                                    onOpenStore = { navController.navigate(Screen.StoreDetail.createRoute(it)) },
                                    onOpenCart = { navController.navigate(Screen.Checkout.createRoute(true, null)) }
                                )
                            }

                            composable(
                                route = Screen.StoreDetail.route,
                                arguments = listOf(androidx.navigation.navArgument("storeId") { type = androidx.navigation.NavType.StringType })
                            ) { entry ->
                                StoreDetailScreen(
                                    repository = repository,
                                    cityId = selectedCity?.id,
                                    storeId = entry.arguments?.getString("storeId").orEmpty(),
                                    onBack = { navController.popBackStack() },
                                    onCheckout = { navController.navigate(Screen.Checkout.createRoute(true, null)) },
                                    onOpenQuotes = { navController.navigate(Screen.Quotes.route) }
                                )
                            }

                            composable(Screen.Quotes.route) {
                                MyQuotesScreen(
                                    repository = repository,
                                    cityId = selectedCity?.id,
                                    onBack = { navController.popBackStack() },
                                    onOpenCart = { navController.navigate(Screen.Cart.route) },
                                    onOpenOrder = { navController.navigate(Screen.OrderDetail.createRoute(it)) }
                                )
                            }

                            composable(Screen.Helper.route) {
                                val helperPhone by sessionManager.userPhone.collectAsState()
                                HelperScreen(
                                    repository = repository,
                                    cityId = selectedCity?.id,
                                    userPhone = helperPhone,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Screen.Wallet.route) {
                                WalletScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() },
                                    onOpenOrder = { orderId ->
                                        navController.navigate(Screen.OrderDetail.createRoute(orderId))
                                    }
                                )
                            }

                            composable(Screen.ReferEarn.route) {
                                ReferEarnScreen(
                                    repository = repository,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Screen.AgentCode.route) {
                                AgentCodeScreen(
                                    repository = repository,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Screen.MyReviews.route) {
                                MyReviewsScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Screen.AddressBook.route) {
                                AddressBookScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Screen.EditProfile.route) {
                                EditProfileScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(
                                route = Screen.HelpSupport.route,
                                arguments = listOf(navArgument("orderNumber") { type = NavType.StringType })
                            ) { backStackEntry ->
                                val orderNumber = backStackEntry.arguments?.getString("orderNumber")?.takeIf { it != "none" }
                                HelpSupportScreen(
                                    orderNumber = orderNumber,
                                    onBack = { navController.popBackStack() }
                                )
                            }

                            composable(Screen.Auth.route) {
                                AuthScreen(
                                    repository = repository,
                                    sessionManager = sessionManager,
                                    onNavigateToHome = {
                                        navController.navigate(Screen.Hub.route) {
                                            popUpTo(Screen.Auth.route) { inclusive = true }
                                        }
                                    },
                                    onNavigateToCityOnboarding = {
                                        navController.navigate(Screen.LocationOnboarding.route) {
                                            popUpTo(Screen.Auth.route) { inclusive = true }
                                        }
                                    },
                                    onBack = {
                                        if (navController.previousBackStackEntry != null) {
                                            navController.popBackStack()
                                        }
                                    },
                                    canGoBack = false
                                )
                            }
                        }

                            }
                            }

                        LaunchedEffect(Unit) { isNavGraphReady = true }
                        DisposableEffect(Unit) { onDispose { isNavGraphReady = false } }

                        // Top-floating in-app push notification banner
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                        ) {
                            InAppNotificationBanner(
                                notification = activeNotification,
                                onDismiss = { activeNotification = null },
                                onNavigateToOrder = { orderId ->
                                    try {
                                        navController.navigate(Screen.OrderDetail.createRoute(orderId))
                                    } catch (e: Exception) {
                                        android.util.Log.w("MainActivity", "Failed to navigate to OrderDetail from banner: ${e.message}")
                                    }
                                },
                                onNavigateToInbox = {
                                    try {
                                        navController.navigate(Screen.Notifications.route)
                                    } catch (e: Exception) {
                                        android.util.Log.w("MainActivity", "Failed to navigate to Notifications from banner: ${e.message}")
                                    }
                                }
                            )
                        }

                        // Location Requirement & Auto-Detection Dialog
                        if (showLocationDialog && canShowGlobalCityPicker) {
                            LocationRequirementDialog(
                                state = locationDetectionState,
                                detectedCityName = detectedCityName,
                                assignedCityName = assignedCityName,
                                activeCitiesSummary = activeCitiesSummary,
                                onRequestPermission = {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                },
                                onManualSelect = {
                                    showLocationDialog = false
                                    showCityPicker = true
                                },
                                onDismiss = {
                                    showLocationDialog = false
                                },
                                onNotifyMe = {
                                    showLocationDialog = false
                                    snackbarMessage = "We'll notify you when Sndmart launches in your area!"
                                    showCityPicker = true
                                }
                            )
                        }

                        // Cart-clear warning when auto-detected city differs from current
                        if (pendingAutoCityChange != null) {
                            val newCity = pendingAutoCityChange!!
                            AlertDialog(
                                modifier = com.example.ui.components.globalTapFeedbackModifier,
                                onDismissRequest = { pendingAutoCityChange = null },
                                title = { Text("Switch to ${newCity.name}?", fontWeight = FontWeight.Bold) },
                                text = {
                                    Text("Your location suggests you're in ${newCity.name}. Switching your delivery city will clear your current cart items, as prices and stock are city-specific. Do you wish to continue?")
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val c = newCity
                                            pendingAutoCityChange = null
                                            coroutineScope.launch {
                                                sessionManager.setSelectedCity(c)
                                                repository.clearAllCarts()
                                                val userId = sessionManager.userId.value
                                                if (!userId.isNullOrBlank()) {
                                                    try { repository.updateProfileCityId(userId, c.id) } catch (e: Exception) {}
                                                }
                                                snackbarMessage = "Delivery city updated to ${c.name}"
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text("Switch & Clear Cart")
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingAutoCityChange = null }) {
                                        Text("Stay in Current City")
                                    }
                                }
                            )
                        }

                        // City Picker Bottom Sheet
                        if (showCityPicker && canShowGlobalCityPicker) {
                            CityPickerSheet(
                                repository = repository,
                                sessionManager = sessionManager,
                                onDismiss = { showCityPicker = false },
                                onCitySelected = { showCityPicker = false },
                                onTriggerLocationDetect = {
                                    showCityPicker = false
                                    if (!locationDetector.hasLocationPermission()) {
                                        locationDetectionState = LocationDetectionState.PERMISSION_REQUIRED
                                        showLocationDialog = true
                                    } else {
                                        performLocationDetectionAndCityAssignment()
                                    }
                                }
                            )
                        }

                        // "Order placed" celebration (full-screen dialog; shown via OrderCelebration.show())
                        com.example.ui.components.OrderSuccessHost()

                        // First-visit tour; Profile > App tour shows it again
                        com.example.ui.components.AppTourHost(
                            cityId = selectedCity?.id,
                            homeVisible = currentDestination == Screen.Home.route,
                            onOpenHelper = { navController.navigate(Screen.Helper.route) }
                        )

                        // Supabase Settings Dialog (debug only)
                        if (com.example.BuildConfig.DEBUG && showSupabaseSettings) {
                            SupabaseSettingsDialog(
                                sessionManager = sessionManager,
                                onDismiss = { showSupabaseSettings = false }
                            )
                        }
                    }
                }
            }
        }
    }
        }
            }
    }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        intent.getStringExtra("open_screen")?.takeIf { it.isNotBlank() }?.let { name ->
            intent.removeExtra("open_screen")
            pendingOpenScreen.value = name
            return
        }
        intent.data?.let { uri -> com.example.ui.screens.market.MarketLink.parse(uri.scheme, uri.host, uri.pathSegments.orEmpty()) }?.let { link ->
            pendingMarketLink.value = link
            intent.data = null // a screen rotation must not open it again
            return
        }
        val orderIdFromExtra = intent.getStringExtra("order_id")
            ?: intent.getStringExtra("orderId")
            ?: intent.getStringExtra("id")
            ?: intent.extras?.getString("order_id")
            ?: intent.extras?.getString("orderId")
            ?: intent.extras?.getString("id")
        if (!orderIdFromExtra.isNullOrBlank()) {
            pendingOrderId.value = orderIdFromExtra
            return
        }
        val data: Uri? = intent.data
        if (data != null && data.scheme == "sndmart" && data.host == "order") {
            val orderId = data.lastPathSegment
            if (!orderId.isNullOrBlank()) {
                pendingOrderId.value = orderId
                return
            }
        }
        val fromNotification = intent.getBooleanExtra("from_notification", false) ||
            intent.hasExtra("google.message_id")
        if (fromNotification) {
            pendingOpenOrders.value = true
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        RazorpayPaymentManager.onPaymentSuccess(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        RazorpayPaymentManager.onPaymentError(code, response, paymentData)
    }
}

