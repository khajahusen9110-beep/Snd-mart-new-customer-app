package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.ui.platform.LocalContext
import com.example.data.analytics.Analytics
import com.example.data.model.*
import com.example.data.repository.SndmartRepository
import com.example.data.repository.StoresRepository
import com.example.data.session.UserSessionManager
import com.example.ui.components.AddressPickerDialog
import com.example.ui.components.ErrorCard
import com.example.ui.components.PromoKind
import com.example.ui.components.cartPromoDiscount
import com.example.ui.components.promoFor
import com.example.ui.theme.*
import com.example.util.RazorpayPaymentManager
import com.example.util.RazorpayPaymentResult
import com.example.util.CASHBACK_NOTE_KANNADA
import com.example.util.rupees
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** "Use wallet balance" is remembered while the app is open (default: unchecked). */
private object CheckoutWalletChoice {
    var useWallet = false
}

private val CashbackTeal = Color(0xFF00796B)

private fun Context.findActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutScreen(
    isHotel: Boolean,
    couponCode: String?,
    cityId: String?,
    repository: SndmartRepository,
    sessionManager: UserSessionManager,
    onBack: () -> Unit,
    onOrderPlacedSuccess: (orderId: String, amount: Double?) -> Unit,
    onRequireLogin: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val userId = sessionManager.userId.collectAsState().value
    val isLoggedIn = sessionManager.isLoggedIn.collectAsState().value

    // Address & City resolution
    var addresses by remember { mutableStateOf<List<CustomerAddress>>(emptyList()) }
    var selectedAddressId by remember { mutableStateOf<String?>(null) }
    var isLoadingAddresses by remember { mutableStateOf(true) }

    val selectedAddress = addresses.find { it.id == selectedAddressId }
    var effectiveCityId by remember { mutableStateOf(cityId ?: sessionManager.selectedCity.value?.id) }
    var effectiveCityName by remember { mutableStateOf(sessionManager.selectedCity.value?.name ?: "Current City") }
    var addressDistanceKm by remember { mutableStateOf<Double?>(null) }

    // Live Cart items and Subtotal (fresh fetch)
    var freshItems by remember { mutableStateOf<List<CartItemUi>>(emptyList()) }
    var isLoadingFreshCart by remember { mutableStateOf(true) }
    val subtotal = freshItems.sumOf { it.totalPrice }
    val unavailableItems = freshItems.filter { !it.isPurchasable }
    // Shops (Stores): Express or Scheduled delivery. Food and Grocery never enter this.
    var isStore by remember { mutableStateOf(false) }
    var storeCfg by remember { mutableStateOf<com.example.data.model.StoreDeliveryCfg?>(null) }
    var storeChoice by remember { mutableStateOf(com.example.data.model.StoreDeliveryChoice(false, null)) }
    // Shops: what to do when an item is not available (sent to the shop at the top of the order note)
    var missingChoice by remember { mutableStateOf(com.example.data.model.MissingItemChoice.CALL) }
    var storeLeadHours by remember { mutableIntStateOf(0) }
    val storeVendorId = if (isHotel) (repository.hotelCart.value.firstOrNull()?.vendorId ?: freshItems.firstOrNull { !it.product.vendorId.isNullOrBlank() }?.product?.vendorId) else null
    LaunchedEffect(isHotel, storeVendorId, effectiveCityId) {
        if (!isHotel || storeVendorId.isNullOrBlank()) { isStore = false; return@LaunchedEffect }
        if (!StoresRepository.isStoreVendor(storeVendorId)) { isStore = false; return@LaunchedEffect }
        val d = StoresRepository.getConfig(effectiveCityId ?: "").delivery ?: com.example.data.model.StoreDeliveryCfg.EXPRESS_ONLY
        storeCfg = d
        // made-to-order products need notice: the longest one decides the earliest Scheduled time
        val hrs = StoresRepository.cartLeadHours(repository.hotelCart.value.map { it.productId })
        storeLeadHours = hrs
        storeChoice = com.example.data.model.StoreDeliveryChoice(!d.expressEnabled || hrs > 0, null)
        isStore = true
    }
    // The whole city being closed (daily timings or Emergency Close) blocks every order, grocery or hotel.
    val checkoutCity by sessionManager.selectedCity.collectAsState()
    val cityClosureNow = com.example.util.cityClosure(checkoutCity)
    val hotelClosedMessage = if (cityClosureNow != null) {
        cityClosureNow.title
    } else if (isHotel && !(isStore && storeChoice.scheduled)) {
        freshItems.firstOrNull { it.stateMessage == CART_HOTEL_CLOSED_MESSAGE }?.stateMessage
    } else null

    // ONE Delivery System: "Express Delivery" Only
    var baseDeliveryFee by remember { mutableStateOf<Double?>(null) }
    // The delivery fee is one rule per kind (Food, or Stores: Rs per shop); no extra Express / Scheduled adjustment any more.
    val storeFeeAdj = 0.0
    val calculatedDeliveryFee: Double? = baseDeliveryFee?.let { (it + storeFeeAdj).coerceAtLeast(0.0) }
    var isLoadingDeliveryFee by remember { mutableStateOf(false) }
    var deliveryFeeError by remember { mutableStateOf<String?>(null) }
    // Flat per-order Platform Fee (City Admin). The server charges it, so the estimate must include it.
    var platformFeeBase by remember { mutableStateOf(0.0) }
    var handlingFeeBase by remember { mutableStateOf(5.0) }
    // Fee rules by order amount (City Admin): the server's fees and the "add Rs X more" nudges; null = the old flat fees
    var feeInfo by remember { mutableStateOf<CheckoutFees?>(null) }
    val rulesOn = feeInfo?.rulesEnabled == true
    val handlingFee = if (rulesOn) feeInfo!!.handlingFee else handlingFeeBase
    val platformFee = if (rulesOn) feeInfo!!.platformFee else platformFeeBase
    var cityDeliverySettings by remember { mutableStateOf<CityDeliverySettings?>(null) }
    var isCityActive by remember { mutableStateOf(true) }

    // Coupon handling (authoritative Supabase validation)
    var couponInput by remember { mutableStateOf(couponCode ?: "") }
    var appliedCoupon by remember { mutableStateOf<Coupon?>(null) }
    var authoritativeDiscount by remember { mutableStateOf(0.0) }
    var isValidatingCoupon by remember { mutableStateOf(false) }
    var couponErrorMessage by remember { mutableStateOf<String?>(null) }

    // Cashback coupon (credited to the wallet after delivery) and wallet use, from the server preview.
    // The server calculates everything; these only drive what the bill shows.
    var appliedCashback by remember { mutableStateOf(0.0) }
    var appliedCashbackDays by remember { mutableStateOf<Int?>(null) }
    var walletInfo by remember { mutableStateOf<WalletUsable?>(null) }
    var useWallet by remember { mutableStateOf(CheckoutWalletChoice.useWallet) }
    // Server total differed from the estimate: shown before Razorpay opens.
    var confirmPayOrder by remember { mutableStateOf<Order?>(null) }

    // Payment methods
    val paymentMethods = listOf(
        "cod" to "Cash on Delivery (COD)",
        "upi" to "UPI / Instant Pay"
    )
    var selectedPaymentMethod by remember { mutableStateOf("cod") }
    // Fallback for phones whose in-app payment screen lists no UPI apps: pay on Razorpay's page in the browser.
    var payInBrowser by remember { mutableStateOf(false) }
    // COD is hidden for customers blocked after repeated cancellations (server also enforces it).
    var codAllowed by remember { mutableStateOf(true) }
    LaunchedEffect(userId) {
        val ok = repository.getMyCodAllowed()
        codAllowed = ok
        if (!ok && selectedPaymentMethod == "cod") selectedPaymentMethod = "upi"
    }
    // Several shops in the cart: one order per shop, one rider for all; cash on delivery for now
    val cartForShops by repository.hotelCart.collectAsState()
    val shopCount = if (isHotel) cartForShops.mapNotNull { it.vendorId?.takeIf { v -> v.isNotBlank() } }.distinct().size else 0
    val multiShop = shopCount > 1
    LaunchedEffect(multiShop) { if (multiShop) selectedPaymentMethod = "cod" }
    var etaCfg by remember { mutableStateOf(Triple(20, 10, 3)) }
    LaunchedEffect(effectiveCityId) { effectiveCityId?.let { etaCfg = repository.getDeliveryEtaConfig(it) } }
    val visiblePaymentMethods = (if (codAllowed) paymentMethods else paymentMethods.filter { it.first != "cod" }).let { l -> if (multiShop) l.filter { it.first == "cod" } else l }
    // Cooking (shown to the vendor) + delivery (shown to the partner) instructions.
    var cookingInstructions by remember { mutableStateOf("") }
    var deliveryInstructions by remember { mutableStateOf("") }

    // Order placement state
    val context = LocalContext.current
    var isPlacingOrder by remember { mutableStateOf(false) }
    // WhatsApp offers tick box: starts ticked, unticked only if the customer chose so before
    var offersOn by remember { mutableStateOf(true) }
    var offersTouched by remember { mutableStateOf(false) }
    LaunchedEffect(isLoggedIn) {
        if (isLoggedIn) {
            val c = repository.getOffersChoice()
            if (!offersTouched) offersOn = c
        }
    }
    var placingOrderMessage by remember { mutableStateOf("Placing Order...") }
    var activePaymentOrder by remember { mutableStateOf<Order?>(null) }
    var activePaymentRpData by remember { mutableStateOf<RazorpayOrderResponse?>(null) }
    var placementError by remember { mutableStateOf<String?>(null) }
    var activeMaintenanceMessage by remember { mutableStateOf<String?>(null) }
    var isCheckingMaintenanceOnRetry by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        Analytics.trackEvent("checkout_started", mapOf("subtotal" to subtotal))
    }

    // Listen for Razorpay payment callback results
    LaunchedEffect(Unit) {
        RazorpayPaymentManager.paymentResult.collectLatest { result ->
            val currentOrder = activePaymentOrder ?: return@collectLatest
            val currentRpData = activePaymentRpData
            when (result) {
                is RazorpayPaymentResult.Error -> {
                    val orderId = currentOrder.id ?: ""
                    isPlacingOrder = false
                    activePaymentOrder = null
                    activePaymentRpData = null
                    coroutineScope.launch {
                        // The payment may still have gone through in the UPI app: only then celebrate.
                        val synced = repository.syncRazorpayPayment(orderId).getOrNull()
                        if (synced?.paymentStatus.equals("paid", ignoreCase = true)) {
                            com.example.util.OrderCelebration.show()
                        }
                    }
                    val isDismissOrCancelled = result.code == 0 ||
                        result.response?.contains("cancelled", ignoreCase = true) == true
                    Analytics.trackEvent(
                        "payment_failed",
                        mapOf("method" to "upi", "reason" to if (isDismissOrCancelled) "upi_cancelled" else "upi_error")
                    )
                    if (isDismissOrCancelled) {
                        snackbarHostState.showSnackbar("Payment pending. Complete payment within the time limit.")
                    } else {
                        val errMsg = result.response?.takeIf { it.isNotBlank() }
                            ?: "Payment not completed."
                        snackbarHostState.showSnackbar(errMsg)
                    }
                    if (orderId.isNotBlank()) {
                        onOrderPlacedSuccess(orderId, currentOrder.totalAmount)
                    }
                }
                is RazorpayPaymentResult.Success -> {
                    // Step 4 — Verify the payment server-side and sync
                    placingOrderMessage = "Verifying payment..."
                    isPlacingOrder = true
                    val rzpPaymentId = result.paymentData?.paymentId ?: result.razorpayPaymentId ?: ""
                    val rzpOrderId = result.paymentData?.orderId?.takeIf { it.isNotBlank() }
                        ?: currentRpData?.razorpayOrderId
                        ?: ""
                    val rzpSignature = result.paymentData?.signature
                        ?: result.paymentData?.data?.optString("razorpay_signature")
                        ?: ""

                    val orderId = currentOrder.id ?: ""
                    var isVerified = false
                    if (rzpPaymentId.isNotBlank() && rzpOrderId.isNotBlank()) {
                        val verifyResult = repository.verifyRazorpayPayment(
                            orderId = orderId,
                            razorpayOrderId = rzpOrderId,
                            razorpayPaymentId = rzpPaymentId,
                            razorpaySignature = rzpSignature
                        )
                        isVerified = verifyResult.isSuccess && verifyResult.getOrNull()?.success == true
                    }
                    val synced = repository.syncRazorpayPayment(orderId).getOrNull()
                    val syncedPaid = synced?.paymentStatus.equals("paid", ignoreCase = true)

                    isPlacingOrder = false
                    activePaymentOrder = null
                    activePaymentRpData = null

                    if (!isVerified && !syncedPaid) {
                        Analytics.trackEvent("payment_failed", mapOf("method" to "upi", "reason" to "upi_verification_failed"))
                        snackbarHostState.showSnackbar("Payment received, confirming with your bank... you can check status from your order.")
                    } else {
                        com.example.util.OrderCelebration.show()
                    }
                    onOrderPlacedSuccess(orderId, currentOrder.totalAmount)
                }
            }
        }
    }

    // Add Address Modal state
    var showAddAddressDialog by remember { mutableStateOf(false) }

    if (activeMaintenanceMessage != null) {
        MaintenanceScreen(
            message = activeMaintenanceMessage!!,
            isChecking = isCheckingMaintenanceOnRetry,
            onRetry = {
                coroutineScope.launch {
                    isCheckingMaintenanceOnRetry = true
                    val m = repository.checkMaintenanceMode()
                    isCheckingMaintenanceOnRetry = false
                    if (!m.enabled) {
                        activeMaintenanceMessage = null
                    } else {
                        activeMaintenanceMessage = m.message ?: "Service temporarily unavailable. Please try again shortly."
                    }
                }
            },
            onDismiss = { activeMaintenanceMessage = null }
        )
        return
    }

    var newRecipientName by remember { mutableStateOf(sessionManager.userName.value ?: "") }
    var newPhone by remember { mutableStateOf(sessionManager.userPhone.value ?: "") }
    var newAddressLine by remember { mutableStateOf("") }
    var newLandmark by remember { mutableStateOf("") }
    var newLabel by remember { mutableStateOf("Home") }
    var newLat by remember { mutableStateOf("") }
    var newLng by remember { mutableStateOf("") }

    fun loadAddresses() {
        if (userId.isNullOrBlank()) {
            isLoadingAddresses = false
            return
        }
        coroutineScope.launch {
            isLoadingAddresses = true
            val res = repository.getAddresses(userId)
            if (res.isSuccess) {
                addresses = res.getOrNull() ?: emptyList()
                if (addresses.isNotEmpty() && selectedAddressId == null) {
                    val defaultAddr = addresses.find { it.isDefault } ?: addresses.first()
                    selectedAddressId = defaultAddr.id
                }
            }
            isLoadingAddresses = false
        }
    }

    LaunchedEffect(userId) {
        loadAddresses()
    }

    LaunchedEffect(effectiveCityId) {
        if (!effectiveCityId.isNullOrBlank()) {
            val cityRes = repository.getCity(effectiveCityId!!)
            isCityActive = cityRes.getOrNull()?.status?.lowercase() != "inactive"
        }
    }

    // Fresh price re-fetch
    fun fetchFreshCart() {
        val cid = effectiveCityId ?: return
        coroutineScope.launch {
            isLoadingFreshCart = true
            val res = repository.getFreshCartItems(isHotel = isHotel, cityId = cid)
            if (res.isSuccess) {
                freshItems = res.getOrNull() ?: emptyList()
            }
            isLoadingFreshCart = false
        }
    }

    LaunchedEffect(effectiveCityId, isHotel) {
        fetchFreshCart()
    }

    fun clearCoupon() {
        appliedCoupon = null
        authoritativeDiscount = 0.0
        appliedCashback = 0.0
        appliedCashbackDays = null
    }

    // Uses one server preview result for the coupon (instant discount or wallet cashback).
    fun applyCouponPreview(requestedCode: String, c: CouponPreview?) {
        if (c != null && c.valid) {
            appliedCoupon = Coupon(
                code = c.code.ifBlank { requestedCode.trim().uppercase() },
                rewardType = c.rewardType,
                cashbackValidDays = c.cashbackValidDays
            )
            authoritativeDiscount = if (c.isCashback) 0.0 else c.discount
            appliedCashback = if (c.isCashback) c.cashback else 0.0
            appliedCashbackDays = if (c.isCashback) c.cashbackValidDays else null
            couponErrorMessage = null
        } else {
            clearCoupon()
            couponErrorMessage = c?.error ?: "Coupon is not valid for this order"
        }
    }

    // Coupon check through the server preview (same rules as checkout)
    fun applyCouponCode(code: String) {
        if (effectiveCityId.isNullOrBlank()) return
        if (code.isBlank()) return

        coroutineScope.launch {
            isValidatingCoupon = true
            couponErrorMessage = null
            val payable = ((subtotal - authoritativeDiscount).coerceAtLeast(0.0) + (calculatedDeliveryFee ?: 0.0) + handlingFee + platformFee)
                .coerceAtLeast(0.0)
            val res = repository.previewCheckoutRewards(subtotal, code, payable)
            if (res.isSuccess) {
                val preview = res.getOrNull()!!
                walletInfo = preview.wallet
                applyCouponPreview(code, preview.coupon)
            } else {
                clearCoupon()
                couponErrorMessage = res.exceptionOrNull()?.message ?: "Coupon validation failed"
            }
            isValidatingCoupon = false
        }
    }

    // Initial coupon validation if passed from cart
    LaunchedEffect(couponCode, effectiveCityId, subtotal) {
        if (!couponCode.isNullOrBlank() && !effectiveCityId.isNullOrBlank() && subtotal > 0.0 && appliedCoupon == null) {
            applyCouponCode(couponCode)
        }
    }

    val isAddressCityMismatch = selectedAddress != null &&
            !selectedAddress.cityId.isNullOrBlank() &&
            !effectiveCityId.isNullOrBlank() &&
            selectedAddress.cityId?.removePrefix("eq.")?.trim() != effectiveCityId?.removePrefix("eq.")?.trim()

    val isDeliveryAvailable = selectedAddress != null && !isAddressCityMismatch && isCityActive
    val distanceKm = addressDistanceKm ?: 0.0
    val expressMinutes = cityDeliverySettings?.expressDeliveryMinutes ?: 30
    val freeDeliveryMinOrder = cityDeliverySettings?.effectiveFreeDeliveryMinOrder ?: 199.0
    // Promotional offer (backend-driven) — mirrors the server: computed on the raw subtotal, then
    // subtracted along with any coupon before delivery/handling. The server stays authoritative;
    // after placing, order.totalAmount is what is charged (the differs-check below guards it).
    val checkoutPromo = promoFor(if (isHotel) PromoKind.FOOD else PromoKind.GROCERY)
    val promoDiscount = cartPromoDiscount(subtotal, checkoutPromo)
    val subtotalAfterDiscount = (subtotal - authoritativeDiscount - promoDiscount).coerceAtLeast(0.0)

    // The phone's exact position is REQUIRED to place an order. It is asked for as soon as checkout opens (nobody has to find a
    // button), it is searched at once, and the order button stays off until a position is found. The server keeps the position
    // for the fee, and the rider is sent to it.
    var locAllowed by remember { mutableStateOf(com.example.data.location.HighAccuracyLocationManager.hasAnyLocationPermission(context)) }
    var locSearching by remember { mutableStateOf(false) }
    var locRetryTick by remember { mutableIntStateOf(0) }
    var liveFix by remember { mutableStateOf<android.location.Location?>(null) }
    val locPermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) {
        locAllowed = com.example.data.location.HighAccuracyLocationManager.hasAnyLocationPermission(context)
    }
    val askLocationPermission = { locPermLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)) }
    LaunchedEffect(Unit) { if (!locAllowed) askLocationPermission() }
    // Back from the phone's settings (permission or GPS switched on): look again
    val locLifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(locLifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                locAllowed = com.example.data.location.HighAccuracyLocationManager.hasAnyLocationPermission(context)
                if (locAllowed && liveFix == null && !locSearching) locRetryTick++
            }
        }
        locLifecycleOwner.lifecycle.addObserver(observer)
        onDispose { locLifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(locAllowed, locRetryTick) {
        if (!locAllowed) return@LaunchedEffect
        locSearching = true
        val fix = try { com.example.util.OrderLocationCapture.start(context).await() } catch (e: Exception) { null }
        locSearching = false
        if (fix != null && fix.latitude != 0.0 && fix.longitude != 0.0) {
            repository.recordCheckoutLocation(fix.latitude, fix.longitude, if (fix.hasAccuracy()) fix.accuracy.toDouble() else null)
            liveFix = fix
        }
    }
    val locationReady = liveFix != null

    fun calculateFees() {
        val cid = effectiveCityId ?: return
        val addr = selectedAddress ?: return
        if (!isDeliveryAvailable) {
            baseDeliveryFee = null
            deliveryFeeError = null
            return
        }

        coroutineScope.launch {
            isLoadingDeliveryFee = true
            deliveryFeeError = null

            val hotelVendorId = if (isHotel) {
                repository.hotelCart.value.firstOrNull()?.vendorId
                    ?: freshItems.firstOrNull { !it.cartItem.vendorId.isNullOrBlank() }?.cartItem?.vendorId
                    ?: freshItems.firstOrNull { !it.product.vendorId.isNullOrBlank() }?.product?.vendorId
            } else {
                null
            }

            // Several shops: the distance is to the farthest shop; Food rule for one hotel, Stores rule for shops (Rs per shop)
            val cartVendors = if (isHotel) repository.hotelCart.value.mapNotNull { it.vendorId?.takeIf { v -> v.isNotBlank() } }.distinct().ifEmpty { listOfNotNull(hotelVendorId) } else emptyList()
            val dist = if (cartVendors.size > 1) {
                cartVendors.maxOf { v -> repository.resolveServerDistanceKm(address = addr, cityId = cid, vendorId = v, isHotel = true, live = liveFix) }
            } else repository.resolveServerDistanceKm(
                address = addr,
                cityId = cid,
                vendorId = hotelVendorId,
                isHotel = isHotel,
                live = liveFix
            )
            addressDistanceKm = dist
            val hasFoodShop = cartVendors.any { !com.example.data.repository.StoresRepository.isStoreVendor(it) }
            val feeKind = if (cartVendors.size == 1 && hasFoodShop) "food" else "store"

            val settingsRes = repository.getCityDeliverySettings(cid)
            cityDeliverySettings = settingsRes.getOrNull()

            val handlingRes = repository.getHandlingFee(cid)
            if (handlingRes.isSuccess) {
                handlingFeeBase = handlingRes.getOrNull() ?: 5.0
            }
            platformFeeBase = repository.getPlatformFee(cid)
            feeInfo = com.example.data.repository.StoresRepository.getCheckoutFees(cid, dist, subtotalAfterDiscount, feeKind, cartVendors.size.coerceAtLeast(1), hasFoodShop)

            val feeRes = repository.calculateDeliveryFee(
                cityId = cid,
                distanceKm = dist,
                subtotalAfterDiscount = subtotalAfterDiscount
            )
            val rules = feeInfo
            if (rules?.rulesEnabled == true) {
                baseDeliveryFee = rules.deliveryFee
                deliveryFeeError = null
            } else if (feeRes.isSuccess) {
                baseDeliveryFee = feeRes.getOrNull()
                deliveryFeeError = null
            } else {
                baseDeliveryFee = null
                deliveryFeeError = "Could not calculate delivery fee - tap to retry"
            }
            isLoadingDeliveryFee = false
        }
    }

    LaunchedEffect(selectedAddressId, freshItems, authoritativeDiscount, effectiveCityId, isHotel, isDeliveryAvailable, liveFix) {
        if (isDeliveryAvailable && selectedAddress != null && !effectiveCityId.isNullOrBlank()) {
            calculateFees()
        } else {
            baseDeliveryFee = null
            deliveryFeeError = null
        }
    }

    // Items - instant discount + delivery + handling, before the wallet.
    val payableBeforeWallet = (subtotalAfterDiscount + (calculatedDeliveryFee ?: 0.0) + handlingFee + platformFee).coerceAtLeast(0.0)
    val wallet = walletInfo
    val showWalletRow = wallet != null && wallet.enabled && wallet.balance > 0.0
    val walletApplied = if (wallet != null && showWalletRow && useWallet) minOf(wallet.usable, payableBeforeWallet) else 0.0

    // Estimate only: after placing, the server's order.totalAmount is what is charged.
    val totalAmount = if (calculatedDeliveryFee != null && isDeliveryAvailable) {
        (subtotalAfterDiscount + calculatedDeliveryFee!! + handlingFee + platformFee - walletApplied).coerceAtLeast(0.0)
    } else null

    // Cash on Delivery needs an advance for some orders (first order, big orders): amount to pay now and the rest in cash.
    var codAdvance by remember { mutableStateOf(Pair(0.0, 0.0)) }
    LaunchedEffect(selectedPaymentMethod, totalAmount, effectiveCityId) {
        val t = totalAmount
        if (selectedPaymentMethod != "cod" || t == null || t <= 1.0 || effectiveCityId.isNullOrBlank()) { codAdvance = Pair(0.0, 0.0); return@LaunchedEffect }
        delay(300)
        codAdvance = repository.getCodAdvanceQuote(effectiveCityId!!, t)
    }
    val advanceDue = if (selectedPaymentMethod == "cod" && codAdvance.first > 0.0) codAdvance.first else 0.0

    // Refresh the coupon/wallet preview when the cart, coupon or bill changes (debounced 400 ms).
    LaunchedEffect(subtotal, appliedCoupon?.code, payableBeforeWallet, effectiveCityId) {
        if (subtotal <= 0.0 || effectiveCityId.isNullOrBlank()) return@LaunchedEffect
        delay(400)
        val code = appliedCoupon?.code
        val preview = repository.previewCheckoutRewards(subtotal, code, payableBeforeWallet).getOrNull()
            ?: return@LaunchedEffect
        walletInfo = preview.wallet
        if (code != null && appliedCoupon?.code == code && preview.coupon != null) {
            applyCouponPreview(code, preview.coupon)
        }
    }

    // Opens Razorpay (UPI only) for an order that is already placed (never creates a new order).
    suspend fun startUpiPayment(order: Order) {
        placingOrderMessage = "Initiating UPI payment..."
        val rpRes = repository.createRazorpayOrder(order.id ?: "")
        val rpData = rpRes.getOrNull()
        if (rpRes.isFailure || rpData == null) {
            isPlacingOrder = false
            val err = "Could not start payment. Please try again."
            placementError = err
            snackbarHostState.showSnackbar(err)
            return
        }

        val activity = context.findActivity()
        if (activity == null) {
            isPlacingOrder = false
            snackbarHostState.showSnackbar("Unable to open payment screen. Please try again.")
            return
        }

        if (payInBrowser) {
            // The order is placed and unpaid; the browser page takes the payment and the order screen re-checks it
            // when the customer comes back (it already does that on resume).
            val url = android.net.Uri.Builder().scheme("https").authority("sndmart.in").path("pay")
                .appendQueryParameter("o", rpData.razorpayOrderId)
                .appendQueryParameter("k", rpData.keyId)
                .appendQueryParameter("n", order.orderNumber)
                .build()
            isPlacingOrder = false
            context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, url))
            onOrderPlacedSuccess(order.id ?: "", order.totalAmount)
            return
        }

        activePaymentOrder = order
        activePaymentRpData = rpData

        val openRes = RazorpayPaymentManager.startUpiCheckout(
            activity = activity,
            keyId = rpData.keyId,
            amountInPaise = rpData.amountInPaise,
            currency = rpData.currency,
            razorpayOrderId = rpData.razorpayOrderId,
            orderNumber = order.orderNumber.ifBlank { order.id ?: "" },
            userPhone = sessionManager.userPhone.value,
            userEmail = sessionManager.userEmail.value
        )

        if (openRes.isFailure) {
            isPlacingOrder = false
            activePaymentOrder = null
            activePaymentRpData = null
            val err = "Could not start payment. Please try again."
            placementError = err
            snackbarHostState.showSnackbar(err)
        }
    }

    val isCheckoutDisabled = isPlacingOrder ||
            isLoadingDeliveryFee ||
            calculatedDeliveryFee == null ||
            !isDeliveryAvailable ||
            selectedAddressId == null ||
            effectiveCityId == null ||
            subtotal <= 0.0 ||
            hotelClosedMessage != null ||
            (isStore && storeChoice.scheduled && storeChoice.scheduledFor == null)

    // While unavailable items are in the cart, the button only needs to remove them - skip the
    // address/delivery-fee/subtotal gating above so the customer can always clear a dead cart
    // (e.g. every item turned out to be unavailable, which would otherwise make subtotal 0 and
    // permanently disable the button).
    val isPlaceOrderButtonDisabled = if (unavailableItems.isNotEmpty()) {
        isPlacingOrder || hotelClosedMessage != null
    } else {
        isCheckoutDisabled || !locationReady
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Checkout", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (placementError != null) {
                        Text(
                            text = placementError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    } else if (deliveryFeeError != null) {
                        Text(
                            text = deliveryFeeError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clickable { calculateFees() }
                                .padding(bottom = 8.dp)
                        )
                    } else if (!isDeliveryAvailable && !isLoadingAddresses && addresses.isNotEmpty()) {
                        Text(
                            text = "Delivery isn't currently available in your area",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }
                    com.example.ui.components.WhatsAppOffersCheck(
                        checked = offersOn,
                        onChange = { offersTouched = true; offersOn = it }
                    )
                    Button(
                        onClick = {
                            if (unavailableItems.isNotEmpty()) {
                                repository.removeCartItems(
                                    unavailableItems.map { it.cartItem.productId to it.cartItem.variantId },
                                    isHotel
                                )
                                fetchFreshCart()
                                return@Button
                            }
                            if (!isLoggedIn || userId.isNullOrBlank()) {
                                onRequireLogin()
                                return@Button
                            }
                            if (!locationReady) {
                                if (!locAllowed) askLocationPermission() else locRetryTick++
                                coroutineScope.launch { snackbarHostState.showSnackbar("Your phone's location is needed to place the order") }
                                return@Button
                            }
                            if (selectedAddressId == null) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Please select or add a delivery address")
                                }
                                return@Button
                            }
                            if (effectiveCityId == null) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Please select a serviceable city")
                                }
                                return@Button
                            }
                            if (!isDeliveryAvailable) {
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Delivery isn't currently available in your area")
                                }
                                return@Button
                            }

                            coroutineScope.launch {
                                isPlacingOrder = true
                                placingOrderMessage = "Placing Order..."
                                placementError = null

                                // Pre-checkout maintenance check: prevent order attempt if maintenance mode was turned on
                                val maintenance = repository.checkMaintenanceMode()
                                if (maintenance.enabled) {
                                    isPlacingOrder = false
                                    activeMaintenanceMessage = maintenance.message ?: "Service temporarily unavailable. Please try again shortly."
                                    return@launch
                                }

                                val hotelVendorId = if (isHotel) {
                                    repository.hotelCart.value.firstOrNull()?.vendorId
                                        ?: freshItems.firstOrNull { !it.cartItem.vendorId.isNullOrBlank() }?.cartItem?.vendorId
                                        ?: freshItems.firstOrNull { !it.product.vendorId.isNullOrBlank() }?.product?.vendorId
                                } else {
                                    null
                                }

                                // the exact position of the customer, searched while the order is created (never delays it)
                                val locationCapture = com.example.util.OrderLocationCapture.start(context)
                                // wait a moment for the newest position so the server measures the delivery distance from where the customer is now
                                kotlinx.coroutines.withTimeoutOrNull(3000) { runCatching { locationCapture.await() }.getOrNull() }?.let { f ->
                                    if (f.latitude != 0.0 || f.longitude != 0.0) repository.recordCheckoutLocation(f.latitude, f.longitude, if (f.hasAccuracy()) f.accuracy.toDouble() else null)
                                }
                                val res = repository.placeOrder(
                                    userId = userId,
                                    isHotel = isHotel,
                                    vendorId = hotelVendorId,
                                    cityId = effectiveCityId!!,
                                    addressId = selectedAddressId!!,
                                    paymentMethod = selectedPaymentMethod,
                                    coupon = appliedCoupon,
                                    useWallet = walletApplied > 0.0,
                                    cookingInstructions = if (isStore) com.example.data.model.noteWithMissingChoice(cookingInstructions.take(400), missingChoice).orEmpty() else cookingInstructions,
                                    deliveryInstructions = deliveryInstructions,
                                    storeDelivery = if (isStore) storeChoice else null
                                )

                                if (res.isSuccess) {
                                    val order = res.getOrNull()
                                    order?.id?.takeIf { it.isNotBlank() }?.let { com.example.util.OrderLocationCapture.attach(repository, it, locationCapture) }
                                    launch { repository.setOffersChoice(offersOn, "checkout_app") }
                                    if (order == null) {
                                        isPlacingOrder = false
                                        val err = "Failed to process order details. Please try again."
                                        placementError = err
                                        snackbarHostState.showSnackbar(err)
                                        return@launch
                                    }
                                    // The server's total is the truth; if it differs from the estimate,
                                    // show it before opening Razorpay.
                                    val estimate = totalAmount
                                    val advanceHeld = order.advanceState == "awaiting"
                                    val differs = !advanceHeld && estimate != null && order.totalAmount > 0.0 &&
                                        kotlin.math.abs(order.totalAmount - estimate) > 1.0
                                    if (selectedPaymentMethod == "upi" && differs) {
                                        isPlacingOrder = false
                                        confirmPayOrder = order
                                    } else if (selectedPaymentMethod == "upi" || advanceHeld) {
                                        // Step 2/3 — Create the Razorpay order for this Sndmart order and open UPI
                                        startUpiPayment(order)
                                    } else {
                                        isPlacingOrder = false
                                        com.example.util.OrderCelebration.show()
                                        repository.lastMultiOrderEtaMinutes?.let { m -> android.widget.Toast.makeText(context, "$shopCount shops: delivery in about $m min", android.widget.Toast.LENGTH_LONG).show() }
                                        repository.lastMultiOrderEtaMinutes = null
                                        onOrderPlacedSuccess(order.id ?: "", order.totalAmount)
                                    }
                                } else {
                                    isPlacingOrder = false
                                    val err = res.exceptionOrNull()?.message ?: "Failed to place order"
                                    // Order was never created — a short, non-PII reason tag only.
                                    val reason = if (err.contains("coupon", ignoreCase = true) || err.contains("minimum order amount", ignoreCase = true)) {
                                        "coupon_rejected"
                                    } else if (err.contains("wallet", ignoreCase = true)) {
                                        "wallet_mismatch"
                                    } else {
                                        "order_creation_failed"
                                    }
                                    Analytics.trackEvent("payment_failed", mapOf("method" to selectedPaymentMethod, "reason" to reason))
                                    if (err.contains("coupon", ignoreCase = true) || err.contains("minimum order amount", ignoreCase = true)) {
                                        clearCoupon()
                                        couponErrorMessage = err
                                    }
                                    // An item changed in the last few seconds (RPC re-validates server-side
                                    // even though our own fresh-cart check just passed) - re-sync so it shows
                                    // greyed with the one-tap remove option instead of just a dead error.
                                    if (err.contains("no longer available", ignoreCase = true) ||
                                        err.contains("not available in your city", ignoreCase = true)
                                    ) {
                                        fetchFreshCart()
                                    }
                                    placementError = err
                                    snackbarHostState.showSnackbar(err)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("place_order_button"),
                        enabled = !isPlaceOrderButtonDisabled,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NaturalPrimary,
                            disabledContainerColor = NaturalPrimary.copy(alpha = 0.4f)
                        )
                    ) {
                        if (isPlacingOrder) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(placingOrderMessage)
                        } else if (unavailableItems.isNotEmpty()) {
                            Text("Remove unavailable items & continue", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        } else if (!locationReady) {
                            if (locAllowed && locSearching) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                if (!locAllowed) "Allow location to place order" else if (locSearching) "Getting your location..." else "Turn on GPS to place order",
                                fontWeight = FontWeight.Bold, fontSize = 15.sp
                            )
                        } else if (isLoadingDeliveryFee) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Calculating Delivery...")
                        } else {
                            val totalText = if (totalAmount != null) " • ₹${"%.0f".format(totalAmount)}" else ""
                            if (advanceDue > 0.0) {
                                Text("Pay ₹${"%.0f".format(advanceDue)} advance & place order", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            } else {
                                val actionLabel = if (selectedPaymentMethod == "upi") "Pay via UPI" else "Confirm & Place Order"
                                Text("$actionLabel$totalText", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!isLoggedIn) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = NaturalPrimaryContainer),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = NaturalPrimary)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Sign in to complete order", fontWeight = FontWeight.Bold, color = NaturalOnPrimaryContainer)
                                Text("Verify your mobile/email for live order tracking", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Button(
                                onClick = onRequireLogin,
                                colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.testTag("checkout_signin_button")
                            ) {
                                Text("Sign In")
                            }
                        }
                    }
                }
            }

            item {
                CheckoutLocationGate(
                    allowed = locAllowed, searching = locSearching, ready = locationReady,
                    onAllow = { askLocationPermission() },
                    onRetry = { locRetryTick++ },
                    onSettings = { openLocationSettings(context, !locAllowed) }
                )
            }

            if (placementError != null) {
                item {
                    ErrorCard(message = placementError!!, onRetry = { placementError = null })
                }
            }

            if (hotelClosedMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NaturalBadgeRed.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NaturalBadgeRed.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hotel_closed_checkout_banner")
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = NaturalBadgeRed, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                cityClosureNow?.let { "${it.title}. ${it.message}" } ?: "This hotel is currently closed. You can't place this order right now.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = NaturalBadgeRed
                            )
                        }
                    }
                }
            } else if (unavailableItems.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NaturalBadgeRed.copy(alpha = 0.12f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NaturalBadgeRed.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unavailable_items_checkout_banner")
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = NaturalBadgeRed, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                "${unavailableItems.size} item(s) in your cart are not available right now. Tap the button below to remove them and continue.",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = NaturalBadgeRed
                            )
                        }
                    }
                }
            }

            // City Indicator
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = NaturalPrimary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Delivering in: $effectiveCityName",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                    if (addressDistanceKm != null && addressDistanceKm!! > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "(~${"%.1f".format(addressDistanceKm)} km away)",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Delivery Address Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Delivery Address",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { showAddAddressDialog = true },
                                    modifier = Modifier.testTag("detect_address_button"),
                                    colors = ButtonDefaults.textButtonColors(contentColor = NaturalPrimary)
                                ) {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Detect GPS", fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    onClick = { showAddAddressDialog = true },
                                    modifier = Modifier.testTag("add_address_button"),
                                    colors = ButtonDefaults.textButtonColors(contentColor = NaturalPrimary)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add New", fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        if (isLoadingAddresses) {
                            CircularProgressIndicator(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .align(Alignment.CenterHorizontally),
                                color = NaturalPrimary
                            )
                        } else if (addresses.isEmpty()) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Text(
                                    "No address added yet. Use GPS to detect exact doorstep location.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = { showAddAddressDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(46.dp)
                                ) {
                                    Icon(Icons.Default.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Detect My Location", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else {
                            addresses.forEach { addr ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectedAddressId = addr.id }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    RadioButton(
                                        selected = selectedAddressId == addr.id,
                                        onClick = { selectedAddressId = addr.id },
                                        colors = RadioButtonDefaults.colors(selectedColor = NaturalPrimary),
                                        modifier = Modifier.testTag("address_radio_${addr.id}")
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                color = NaturalPrimaryContainer,
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = addr.label.uppercase(),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = NaturalOnPrimaryContainer
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(addr.recipientName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(addr.addressLine, style = MaterialTheme.typography.bodySmall)
                                        if (!addr.landmark.isNullOrBlank()) {
                                            Text("Landmark: ${addr.landmark}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                        }
                                        Text("Phone: ${addr.phone}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Delivery Method Section - ONE Delivery System: "Express Delivery" Only
            if (isStore && storeCfg != null) {
                item {
                    StoreDeliveryCard(
                        cfg = storeCfg!!,
                        shopOpen = freshItems.none { it.stateMessage == CART_HOTEL_CLOSED_MESSAGE },
                        leadHours = storeLeadHours,
                        choice = storeChoice,
                        onChange = { storeChoice = it }
                    )
                }
                item { MissingItemChoiceCard(missingChoice, onChange = { missingChoice = it }) }
            }
            item {
                if (!isStore) Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("delivery_method_section"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Delivery Option",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (isLoadingDeliveryFee) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = NaturalPrimary)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Calculating...", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (!isDeliveryAvailable) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Outlined.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        "Delivery isn't currently available in your area",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        } else {
                            // Fixed Card: "Express Delivery - arrives in about {N} min", plus fee ("FREE" when 0)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = androidx.compose.foundation.BorderStroke(
                                    width = 1.5.dp,
                                    color = NaturalPrimary.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("express_delivery_card")
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color(0xFFFF9800).copy(alpha = 0.15f),
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Default.Bolt,
                                                        contentDescription = null,
                                                        tint = Color(0xFFE65100),
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    "Express Delivery",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    "Arrives in about $expressMinutes min",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = TextSecondary
                                                )
                                            }
                                        }

                                        if (isLoadingDeliveryFee) {
                                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = NaturalPrimary)
                                        } else if (deliveryFeeError != null) {
                                            TextButton(
                                                onClick = { calculateFees() },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    "Retry",
                                                    color = MaterialTheme.colorScheme.error,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        } else if (calculatedDeliveryFee == 0.0) {
                                            Surface(
                                                color = NaturalPrimary.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    "FREE",
                                                    color = NaturalPrimary,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        } else if (calculatedDeliveryFee != null) {
                                            Text(
                                                "₹${"%.0f".format(calculatedDeliveryFee)}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = TextPrimary
                                            )
                                        }
                                    }

                                    if (deliveryFeeError != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = deliveryFeeError!!,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.clickable { calculateFees() }
                                        )
                                    }

                                    if (addressDistanceKm != null && addressDistanceKm!! > 0.0) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                Icons.Outlined.Navigation,
                                                contentDescription = null,
                                                tint = TextSecondary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "Distance: ~${"%.1f".format(distanceKm)} km from ${if (isHotel) "hotel" else "city dispatch hub"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }

                                    // Free-delivery hint
                                    if (freeDeliveryMinOrder > 0.0) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        val isFreeUnlocked = subtotalAfterDiscount >= freeDeliveryMinOrder
                                        val neededMore = (freeDeliveryMinOrder - subtotalAfterDiscount).coerceAtLeast(0.0)
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isFreeUnlocked) PastelSage else PastelPeach.copy(alpha = 0.7f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (isFreeUnlocked) Icons.Default.CheckCircle else Icons.Default.Info,
                                                    contentDescription = null,
                                                    tint = if (isFreeUnlocked) DarkGreenText else Color(0xFFBF360C),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = if (isFreeUnlocked) {
                                                        "FREE Express Delivery unlocked! (Order > ₹${"%.0f".format(freeDeliveryMinOrder)})"
                                                    } else {
                                                        "Add ₹${"%.0f".format(neededMore)} more for FREE Express Delivery"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isFreeUnlocked) DarkGreenText else Color(0xFFBF360C),
                                                    fontWeight = FontWeight.SemiBold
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

            // Coupon Code Section
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Have a Coupon?",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (appliedCoupon != null) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = NaturalPrimaryContainer.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = NaturalPrimary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                "Coupon ${appliedCoupon!!.code} Applied!",
                                                fontWeight = FontWeight.Bold,
                                                color = NaturalOnPrimaryContainer,
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                            if (appliedCoupon!!.isCashback) {
                                                Text(
                                                    "🎁 ${rupees(appliedCashback)} cashback after delivery" +
                                                        (appliedCashbackDays?.let { " (valid $it days)" } ?: ""),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = CashbackTeal
                                                )
                                            } else {
                                                Text(
                                                    "You save ${rupees(authoritativeDiscount)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = NaturalPrimary
                                                )
                                            }
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            clearCoupon()
                                            couponInput = ""
                                            couponErrorMessage = null
                                        },
                                        modifier = Modifier.testTag("remove_coupon_button")
                                    ) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            if (appliedCoupon!!.isCashback) {
                                // Kannada note: the bill is not reduced now; cashback comes after delivery.
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = CASHBACK_NOTE_KANNADA,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    lineHeight = 21.sp,
                                    modifier = Modifier.testTag("cashback_kannada_note")
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = couponInput,
                                    onValueChange = {
                                        couponInput = it.uppercase()
                                        couponErrorMessage = null
                                    },
                                    placeholder = { Text("Enter Coupon Code") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("coupon_input"),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    trailingIcon = {
                                        if (isValidatingCoupon) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        }
                                    }
                                )
                                Button(
                                    onClick = { applyCouponCode(couponInput) },
                                    enabled = couponInput.isNotBlank() && !isValidatingCoupon,
                                    modifier = Modifier.testTag("apply_coupon_checkout_button"),
                                    colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Apply")
                                }
                            }
                            if (couponErrorMessage != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = couponErrorMessage!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            // Cooking + Delivery Instructions (optional)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Instructions (optional)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = cookingInstructions,
                            onValueChange = { if (it.length <= 500) cookingInstructions = it },
                            label = { Text("Cooking instructions (for the shop)") },
                            placeholder = { Text("e.g. kam teekha, pyaaz nahi") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 1,
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = deliveryInstructions,
                            onValueChange = { if (it.length <= 500) deliveryInstructions = it },
                            label = { Text("Delivery instructions (for the partner)") },
                            placeholder = { Text("e.g. gate pe call karein, 2nd floor") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 1,
                            maxLines = 3,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }

            // Payment Selection
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Payment Method",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        liveFix?.let { f ->
                            val a = selectedAddress
                            val farM = if (a?.lat != null && a.lng != null) FloatArray(1).also { android.location.Location.distanceBetween(f.latitude, f.longitude, a.lat, a.lng, it) }[0] else 0f
                            Surface(shape = RoundedCornerShape(12.dp), color = if (farM > 300f) androidx.compose.ui.graphics.Color(0xFFFFF3E0) else androidx.compose.ui.graphics.Color(0xFFE8F5E9), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp).testTag("live_location_note")) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("📍 ಡೆಲಿವರಿ ದೂರ ಮತ್ತು ಶುಲ್ಕ ನಿಮ್ಮ ಫೋನ್‌ನ ಈಗಿನ ಸ್ಥಳದಿಂದ ಲೆಕ್ಕ ಹಾಕಲಾಗುತ್ತದೆ.", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("Delivery distance and fee are measured from your phone's current location, and the rider is sent there.", fontSize = 12.sp)
                                    if (farM > 300f) Text("You are ${if (farM >= 1000f) "%.1f km".format(farM / 1000f) else "${farM.toInt()} m"} away from the saved address. The order will come to where you are now.", fontSize = 12.sp, color = androidx.compose.ui.graphics.Color(0xFFB45309), fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        if (multiShop) {
                            Surface(shape = RoundedCornerShape(12.dp), color = androidx.compose.ui.graphics.Color(0xFFEDE9FE), modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("$shopCount shops · one delivery", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                                    Text("Delivery in about ${etaCfg.first + etaCfg.second * shopCount} min. One rider brings everything once every shop has accepted. Cash on delivery for now. Delivery and handling are charged once.", fontSize = 12.sp)
                                    if (!codAllowed) Text("Cash on delivery is not available for your account, so please order from one shop at a time.", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        visiblePaymentMethods.forEach { (methodKey, label) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPaymentMethod = methodKey
                                        Analytics.trackEvent("payment_method_selected", mapOf("method" to methodKey))
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selectedPaymentMethod == methodKey,
                                    onClick = {
                                        selectedPaymentMethod = methodKey
                                        Analytics.trackEvent("payment_method_selected", mapOf("method" to methodKey))
                                    },
                                    colors = RadioButtonDefaults.colors(selectedColor = NaturalPrimary),
                                    modifier = Modifier.testTag("payment_radio_$methodKey")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selectedPaymentMethod == methodKey) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                        if (selectedPaymentMethod == "upi") {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { payInBrowser = !payInBrowser }.padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = payInBrowser, onCheckedChange = { payInBrowser = it })
                                Text("UPI app ಕಾಣುತ್ತಿಲ್ಲವೇ? Browser ನಲ್ಲಿ pay ಮಾಡಿ", fontSize = 13.sp)
                            }
                        }
                        if (advanceDue > 0.0) {
                            val rest = codAdvance.second
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("cod_advance_note"),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9))
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text("ಮುಂಗಡ ಪಾವತಿ ₹${"%.0f".format(advanceDue)} (ಉಳಿದ ₹${"%.0f".format(rest)} ಡೆಲಿವರಿ ಸಮಯದಲ್ಲಿ ಕ್ಯಾಶ್)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = CashbackTeal)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        "ನಿಮ್ಮ ಹಣ ಸಂಪೂರ್ಣ ಸುರಕ್ಷಿತ. ತಪ್ಪುದಾರಿಗೆಳೆಯುವ (ನಕಲಿ) ಆರ್ಡರ್‌ಗಳಿಂದ ನಮ್ಮ ಹಣ ಮತ್ತು ಅಂಗಡಿಯವರ ಶ್ರಮ ಉಳಿಸಲು ನಾವು ಮುಂಗಡ ತೆಗೆದುಕೊಳ್ಳುತ್ತಿದ್ದೇವೆ. ಈ ಹಣ ನಿಮ್ಮ ಬಿಲ್‌ನಲ್ಲೇ ಸೇರುತ್ತದೆ. ಅಂಗಡಿ ಆರ್ಡರ್ ಒಪ್ಪದಿದ್ದರೆ ಅಥವಾ ವಸ್ತು ಇಲ್ಲದಿದ್ದರೆ ನಿಮ್ಮ ಮುಂಗಡ ಹಣ ವಾಲೆಟ್‌ಗೆ ಹಿಂತಿರುಗುತ್ತದೆ.",
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                        if (!codAllowed) {
                            Text(
                                text = "ಕ್ಯಾಶ್ ಆನ್ ಡೆಲಿವರಿ ನಿಮ್ಮ ಖಾತೆಯಲ್ಲಿ ಸದ್ಯಕ್ಕೆ ಲಭ್ಯವಿಲ್ಲ (ಹಿಂದಿನ ರದ್ದಾದ ಆರ್ಡರ್‌ಗಳ ಕಾರಣದಿಂದ). ದಯವಿಟ್ಟು UPI ಮೂಲಕ ಪಾವತಿಸಿ.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NaturalBadgeRed,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                    }
                }
            }

            // Use Wallet Balance (only when the wallet is on and has money)
            if (showWalletRow && wallet != null) {
                item {
                    val canUse = wallet.usable > 0.0
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canUse) {
                                    useWallet = !useWallet
                                    CheckoutWalletChoice.useWallet = useWallet
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Checkbox(
                                checked = useWallet && canUse,
                                onCheckedChange = {
                                    useWallet = it
                                    CheckoutWalletChoice.useWallet = it
                                },
                                enabled = canUse,
                                colors = CheckboxDefaults.colors(checkedColor = NaturalPrimary),
                                modifier = Modifier.testTag("use_wallet_checkbox")
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = NaturalPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Use Wallet Balance", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    if (canUse) "Use ${rupees(wallet.usable)} from wallet (Balance ${rupees(wallet.balance)})"
                                    else "Balance ${rupees(wallet.balance)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!canUse && !wallet.reason.isNullOrBlank()) {
                                    Text(wallet.reason, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                Text(
                                    "Up to ${wallet.maxUsePercent.toInt()}% of item total per order",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }

            // Bill Summary
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OutlineSoft)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // The bill is closed by default: only the full amount to pay shows. Tap to see every line (item total, store fee,
                        // delivery fee, fees and other charges) - like Swiggy. The To Pay amount always includes all of them.
                        var billOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                        val billChevron by androidx.compose.animation.core.animateFloatAsState(if (billOpen) 180f else 0f, label = "billChevron")
                        val billSaved = authoritativeDiscount + promoDiscount
                        Row(
                            modifier = Modifier.fillMaxWidth()
                                .clickable(interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, indication = null) { billOpen = !billOpen }
                                .testTag("bill_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("To Pay", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 8.dp))
                                    if (totalAmount != null && isDeliveryAvailable) {
                                        if (billSaved > 0) Text(
                                            "₹${"%.0f".format(totalAmount + billSaved)}",
                                            color = TextMuted,
                                            textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        Text("₹${"%.0f".format(totalAmount)}", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge, color = NaturalPrimary)
                                    } else {
                                        Text("--", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    }
                                }
                                if (totalAmount != null && isDeliveryAvailable && billSaved > 0) {
                                    Text("🎉 ${rupees(billSaved)} saved on the total!", color = NaturalPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                }
                                Text(if (billOpen) "Hide bill" else "View detailed bill", color = NaturalPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                            }
                            Icon(
                                androidx.compose.material.icons.Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (billOpen) "Hide bill" else "Show bill",
                                modifier = Modifier.rotate(billChevron)
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        feeInfo?.nudges?.firstOrNull()?.takeIf { rulesOn }?.let { n ->
                            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFECFDF5), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF34D399)), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("🎉 ${n.text}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF047857))
                                    Text("You save ₹${"%.0f".format(n.saves)}. Go back and add items.", fontSize = 12.sp, color = Color(0xFF065F46))
                                }
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(visible = billOpen) {
                        Column {
                        HorizontalDivider(modifier = Modifier.padding(bottom = 10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Item total", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            Text("₹${"%.0f".format(subtotal)}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                        }

                        if (authoritativeDiscount > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Coupon discount (${appliedCoupon?.code ?: ""})", color = NaturalPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text("-₹${"%.0f".format(authoritativeDiscount)}", color = NaturalPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        if (promoDiscount > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Offer ${Math.round(checkoutPromo?.percent ?: 0.0).toInt()}% OFF", color = SuccessGreen, style = MaterialTheme.typography.bodyMedium)
                                Text("−₹${"%.0f".format(promoDiscount)}", color = SuccessGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        // The server's delivery fee includes the store fee; the bill shows them as two lines (the total is unchanged)
                        val storeFeeLine = if (rulesOn && calculatedDeliveryFee != null) minOf(feeInfo?.storeFee ?: 0.0, calculatedDeliveryFee!!) else 0.0
                        val deliveryOnlyLine = calculatedDeliveryFee?.let { maxOf(it - storeFeeLine, 0.0) }
                        if (storeFeeLine > 0.0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(if (shopCount > 1) "Store fee ($shopCount stores)" else "Store fee", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                                Text("₹${"%.0f".format(storeFeeLine)}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Delivery Fee", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                            if (isLoadingDeliveryFee) {
                                Text("Calculating...", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                            } else if (!isDeliveryAvailable) {
                                Text("Unavailable", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            } else if (deliveryFeeError != null) {
                                Text(
                                    "Error (tap to retry)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.clickable { calculateFees() }
                                )
                            } else if (deliveryOnlyLine == 0.0) {
                                Text("FREE", color = NaturalPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            } else if (deliveryOnlyLine != null) {
                                Text("₹${"%.0f".format(deliveryOnlyLine)}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                Text("--", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        // Handling + platform fee sit under one "Fees & Other Charges" row; tap to see each (the To Pay total includes them)
                        TaxesChargesRow(handlingFee = handlingFee, platformFee = platformFee)

                        if (walletApplied > 0.0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Wallet", color = NaturalPrimary, style = MaterialTheme.typography.bodyMedium)
                                Text("−${rupees(walletApplied)}", color = NaturalPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        }
                        }
                        if (appliedCashback > 0.0) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                "🎁 ${rupees(appliedCashback)} cashback after delivery",
                                color = CashbackTeal,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }
        }
    }

    // Final amount from the server differs from the estimate: confirm before opening UPI.
    confirmPayOrder?.let { pending ->
        AlertDialog(
            modifier = com.example.ui.components.globalTapFeedbackModifier,
            onDismissRequest = {
                confirmPayOrder = null
                onOrderPlacedSuccess(pending.id ?: "", pending.totalAmount)
            },
            title = { Text("Amount to pay") },
            text = {
                Text("Your order ${pending.orderNumber} is placed. The final amount to pay is ${rupees(pending.totalAmount)}.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmPayOrder = null
                        coroutineScope.launch {
                            isPlacingOrder = true
                            startUpiPayment(pending)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary)
                ) {
                    Text("Pay ${rupees(pending.totalAmount)} via UPI")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    confirmPayOrder = null
                    onOrderPlacedSuccess(pending.id ?: "", pending.totalAmount)
                }) {
                    Text("Later")
                }
            }
        )
    }

    // Add Address Dialog with Google Maps and Places Autocomplete
    if (showAddAddressDialog) {
        val userName = sessionManager.userName.collectAsState().value ?: ""
        val userPhone = sessionManager.userPhone.collectAsState().value ?: ""
        val selectedCity = sessionManager.selectedCity.collectAsState().value
        AddressPickerDialog(
            repository = repository,
            userId = userId ?: "user",
            defaultRecipientName = newRecipientName.ifBlank { userName },
            defaultPhone = newPhone.ifBlank { userPhone },
            cityCenter = selectedCity?.centerLat?.let { lat ->
                selectedCity.centerLng?.let { lng -> com.example.ui.components.map.GeoLatLng(lat, lng) }
            },
            onDismiss = { showAddAddressDialog = false },
            onSaved = { saved ->
                showAddAddressDialog = false
                loadAddresses()
                selectedAddressId = saved.id
            }
        )
    }
}
