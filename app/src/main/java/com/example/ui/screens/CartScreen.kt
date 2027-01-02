package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.CART_HOTEL_CLOSED_MESSAGE
import com.example.data.model.CartAvailabilityState
import com.example.data.model.CartItemUi
import com.example.data.model.ResolvedProduct
import com.example.data.repository.SndmartRepository
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    cityId: String?,
    repository: SndmartRepository,
    onBack: () -> Unit,
    onProceedToCheckout: (isHotel: Boolean, couponCode: String?) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // Toggle between Grocery Cart and Hotel Cart (strictly separate checkouts!)
    var isHotelCartSelected by remember { mutableStateOf(false) }

    val rawGroceryCart by repository.groceryCart.collectAsState()
    val rawHotelCart by repository.hotelCart.collectAsState()

    // Free delivery threshold from city_delivery_settings
    var freeDeliveryThreshold by remember { mutableStateOf<Double?>(null) }

    LaunchedEffect(cityId) {
        if (!cityId.isNullOrBlank()) {
            freeDeliveryThreshold = repository.getFreeDeliveryThreshold(cityId)
        }
    }

    // Fresh resolved items for current render
    var freshItems by remember { mutableStateOf<List<CartItemUi>>(emptyList()) }
    var isLoadingFreshPrices by remember { mutableStateOf(true) }
    var errorLoadingPrices by remember { mutableStateOf<String?>(null) }

    // Function to re-fetch live prices at render time
    fun fetchFreshCart() {
        if (cityId == null) return
        coroutineScope.launch {
            isLoadingFreshPrices = true
            errorLoadingPrices = null
            val res = repository.getFreshCartItems(isHotel = isHotelCartSelected, cityId = cityId)
            if (res.isSuccess) {
                freshItems = res.getOrNull() ?: emptyList()
            } else {
                errorLoadingPrices = res.exceptionOrNull()?.message
            }
            isLoadingFreshPrices = false
        }
    }

    // Trigger fresh price re-fetch whenever the selected cart changes or raw cart changes
    LaunchedEffect(isHotelCartSelected, rawGroceryCart, rawHotelCart, cityId) {
        fetchFreshCart()
    }

    // Also re-check availability on resume, so an item turned off/on while the app was
    // backgrounded is reflected without the customer having to do anything.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                fetchFreshCart()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // "Add more items" recommendations: popular items from the same hotel not already in the cart.
    var recommendations by remember { mutableStateOf<List<ResolvedProduct>>(emptyList()) }
    val hotelVendorId = rawHotelCart.firstOrNull { !it.vendorId.isNullOrBlank() }?.vendorId
    val hotelCartIdsKey = rawHotelCart.joinToString(",") { it.productId }
    LaunchedEffect(isHotelCartSelected, hotelVendorId, hotelCartIdsKey, cityId) {
        recommendations = emptyList()
        if (isHotelCartSelected && !hotelVendorId.isNullOrBlank() && !cityId.isNullOrBlank()) {
            val res = repository.getHotelProducts(vendorId = hotelVendorId, cityId = cityId, limit = 20)
            if (res.isSuccess) {
                val inCart = rawHotelCart.map { it.productId }.toSet()
                recommendations = (res.getOrNull() ?: emptyList())
                    .filter { it.id !in inCart && it.effectivePrice > 0 && it.isHotelItemAvailable }
                    .take(10)
            }
        }
    }

    // Calculate totals from fresh prices - unavailable/out-of-stock rows contribute 0
    // (CartItemUi.totalPrice already excludes them), so this naturally matches rule 2.
    val subtotal = freshItems.sumOf { it.totalPrice }
    // Promotional offer (backend-driven). Vendor is paid in full; Sndmart bears the discount.
    val cartPromo = promoFor(if (isHotelCartSelected) PromoKind.FOOD else PromoKind.GROCERY)
    val promoDiscount = cartPromoDiscount(subtotal, cartPromo)

    // Auto-applied coupon preview: the city's current promo coupon is checked (real server
    // validation, same RPC checkout uses) as soon as items are in the cart, so the discount is
    // visible here instead of only appearing after the customer reaches Checkout.
    var autoCouponCode by remember { mutableStateOf<String?>(null) }
    var autoCouponDiscount by remember { mutableStateOf(0.0) }
    LaunchedEffect(cityId, subtotal) {
        if (cityId.isNullOrBlank() || subtotal <= 0.0) {
            autoCouponCode = null
            autoCouponDiscount = 0.0
            return@LaunchedEffect
        }
        val coupon = repository.getPromoCoupon(cityId)
        if (coupon == null) {
            autoCouponCode = null
            autoCouponDiscount = 0.0
            return@LaunchedEffect
        }
        val res = repository.previewCheckoutRewards(subtotal, coupon.code, subtotal)
        val preview = res.getOrNull()?.coupon
        if (preview?.valid == true) {
            autoCouponCode = preview.code
            autoCouponDiscount = preview.discount
        } else {
            autoCouponCode = null
            autoCouponDiscount = 0.0
        }
    }

    val payable = (subtotal - promoDiscount - autoCouponDiscount).coerceAtLeast(0.0)
    // "Add Rs X more" nudge for the platform fee (the delivery nudge needs the address, so it shows at checkout)
    var feeNudge by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(cityId, payable) {
        if (cityId.isNullOrBlank() || payable <= 0.0) { feeNudge = null; return@LaunchedEffect }
        kotlinx.coroutines.delay(300)
        val f = com.example.data.repository.StoresRepository.getCheckoutFees(cityId, null, payable)
        feeNudge = if (f?.rulesEnabled == true) f.nudges.firstOrNull { it.kind == "platform_fee" }?.text else null
    }
    val unavailableItems = freshItems.filter { !it.isPurchasable }
    // The whole city being closed (daily timings or Emergency Close) blocks every cart, grocery or hotel.
    val cartCity by repository.sessionManager.selectedCity.collectAsState()
    val cityClosureNow = com.example.util.cityClosure(cartCity)
    val hotelClosedMessage = if (cityClosureNow != null) {
        cityClosureNow.title
    } else if (isHotelCartSelected) {
        freshItems.firstOrNull { it.stateMessage == CART_HOTEL_CLOSED_MESSAGE }?.stateMessage
    } else null
    // When the whole hotel is closed every item carries the same sentinel reason - show one
    // banner instead of labelling each row individually.
    val perItemUnavailable = if (hotelClosedMessage != null) emptyList() else unavailableItems

    Scaffold(
        topBar = {
            com.example.ui.components.SheetTopBar(
                title = { com.example.ui.components.ScreenTitle("Your cart") },
                navigationIcon = {
                    com.example.ui.components.RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = onBack, modifier = Modifier.padding(start = 12.dp, end = 6.dp), size = 42.dp)
                },
                actions = {
                    if (freshItems.isNotEmpty()) {
                        IconButton(
                            onClick = { fetchFreshCart() },
                            modifier = Modifier.testTag("refresh_cart_button")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Cart")
                        }
                        IconButton(
                            onClick = {
                                repository.clearCart(isHotelCartSelected)
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Cart cleared")
                                }
                            },
                            modifier = Modifier.testTag("clear_cart_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear Cart")
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (freshItems.isNotEmpty()) {
                // dark green sheet: what to pay and the orange button (the 22dp below is the round cart button of the menu)
                Surface(
                    modifier = Modifier.fillMaxWidth(), shape = com.example.ui.components.SheetTop, shadowElevation = 12.dp,
                    color = NaturalPrimaryDark, contentColor = Color.White
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 14.dp, bottom = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.padding(end = 14.dp)) {
                            Text("To pay", fontSize = 14.sp, lineHeight = 18.sp, color = Color(0xFFD3EBDC))
                            Text("₹${"%.0f".format(payable)}", fontSize = 27.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                        }
                        Button(
                            onClick = {
                                if (unavailableItems.isNotEmpty()) {
                                    repository.removeCartItems(
                                        unavailableItems.map { it.cartItem.productId to it.cartItem.variantId },
                                        isHotelCartSelected
                                    )
                                } else {
                                    onProceedToCheckout(isHotelCartSelected, autoCouponCode)
                                }
                            },
                            enabled = hotelClosedMessage == null,
                            modifier = Modifier.weight(1f).heightIn(min = 58.dp).testTag("proceed_to_checkout_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandOrange, contentColor = InkOnOrange,
                                disabledContainerColor = Color(0xFF2C6447), disabledContentColor = Color(0xFFD3EBDC)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            if (unavailableItems.isNotEmpty()) {
                                Text("Remove unavailable items & continue", fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            } else {
                                Text("Checkout", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Cart Mode Selector: Grocery vs Hotel Cart
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp).testTag("cart_type_tabs")) {
                com.example.ui.components.UnderlineTab("Grocery (${rawGroceryCart.sumOf { it.quantity }})", !isHotelCartSelected, { isHotelCartSelected = false }, Modifier.testTag("tab_grocery_cart"))
                com.example.ui.components.UnderlineTab("Hotel food (${rawHotelCart.sumOf { it.quantity }})", isHotelCartSelected, { isHotelCartSelected = true }, Modifier.testTag("tab_hotel_cart"))
            }

            if (isLoadingFreshPrices && freshItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NaturalPrimary)
                }
            } else if (errorLoadingPrices != null && freshItems.isEmpty()) {
                ErrorCard(message = errorLoadingPrices!!, onRetry = { fetchFreshCart() })
            } else if (freshItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.BrandEmpty(
                        com.example.R.drawable.art_basket,
                        title = if (isHotelCartSelected) "Your hotel cart is empty" else "Your grocery cart is empty",
                        body = "Explore items in your city and add them to cart.",
                        action = "Start shopping", onAction = onBack
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (errorLoadingPrices != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Could not update prices: $errorLoadingPrices",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { fetchFreshCart() }) {
                                        Text("Retry", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = DarkGreenText, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Prices checked just now", fontSize = 13.5.sp, color = DarkGreenText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (hotelClosedMessage != null) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = NaturalBadgeRed.copy(alpha = 0.12f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, NaturalBadgeRed.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hotel_closed_cart_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = NaturalBadgeRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = cityClosureNow?.let { "${it.title}. ${it.message}" } ?: "This hotel is currently closed. You can't place this order right now.",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = NaturalBadgeRed
                                    )
                                }
                            }
                        }
                    } else if (perItemUnavailable.isNotEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = NaturalBadgeRed.copy(alpha = 0.12f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, NaturalBadgeRed.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("unavailable_items_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Info,
                                        contentDescription = null,
                                        tint = NaturalBadgeRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "${perItemUnavailable.size} item(s) are not available right now",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = NaturalBadgeRed,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            repository.removeCartItems(
                                                perItemUnavailable.map { it.cartItem.productId to it.cartItem.variantId },
                                                isHotelCartSelected
                                            )
                                        },
                                        modifier = Modifier.testTag("remove_unavailable_items_button")
                                    ) {
                                        Text("Remove unavailable items", color = NaturalBadgeRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Free Delivery Hint: "Add Rs X more for FREE Express Delivery"
                    if (freeDeliveryThreshold != null && freeDeliveryThreshold!! > 0.0) {
                        val threshold = freeDeliveryThreshold!!
                        item {
                            val isFreeUnlocked = subtotal >= threshold
                            val amountNeeded = (threshold - subtotal).coerceAtLeast(0.0)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isFreeUnlocked) PastelSage else PastelPeach,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("free_delivery_hint_cart")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isFreeUnlocked) Icons.Default.CheckCircle else Icons.Default.Bolt,
                                        contentDescription = null,
                                        tint = if (isFreeUnlocked) DarkGreenText else Color(0xFFE65100),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (isFreeUnlocked) {
                                            "You've unlocked FREE Express Delivery!"
                                        } else {
                                            "Add ₹${"%.0f".format(amountNeeded)} more for FREE Express Delivery"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFreeUnlocked) DarkGreenText else Color(0xFFBF360C)
                                    )
                                }
                            }
                        }
                    }

                    // Cart Items List
                    items(freshItems, key = { "${it.cartItem.productId}_${it.cartItem.variantId ?: "base"}" }) { itemUi ->
                        CartItemRow(
                            item = itemUi,
                            onIncrease = {
                                repository.updateCartItemQuantity(
                                    productId = itemUi.cartItem.productId,
                                    isHotel = isHotelCartSelected,
                                    newQty = itemUi.cartItem.quantity + 1,
                                    variantId = itemUi.cartItem.variantId
                                )
                            },
                            onDecrease = {
                                repository.updateCartItemQuantity(
                                    productId = itemUi.cartItem.productId,
                                    isHotel = isHotelCartSelected,
                                    newQty = itemUi.cartItem.quantity - 1,
                                    variantId = itemUi.cartItem.variantId
                                )
                            },
                            onRemove = {
                                repository.removeCartItems(
                                    listOf(itemUi.cartItem.productId to itemUi.cartItem.variantId),
                                    isHotelCartSelected
                                )
                            }
                        )
                    }

                    // "Add more items" — popular items from the same hotel not in the cart
                    if (recommendations.isNotEmpty()) {
                        item {
                            Column {
                                Text(
                                    "Add more items",
                                    fontSize = 20.sp, lineHeight = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(recommendations, key = { it.id }) { p ->
                                        RecommendedFoodCard(
                                            product = p,
                                            onAdd = {
                                                repository.addToCart(
                                                    productId = p.id,
                                                    vendorId = hotelVendorId,
                                                    cityId = cityId,
                                                    isHotel = true,
                                                    productForSnapshot = p
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bill Breakdown
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = null
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    "Bill",
                                    fontSize = 20.sp, lineHeight = 26.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                feeNudge?.let { t ->
                                    Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFECFDF5), border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF34D399)), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                        Text(t, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF047857), modifier = Modifier.padding(10.dp))
                                    }
                                }
                                BillRow("Items", "₹${"%.2f".format(subtotal)}")
                                if (promoDiscount > 0) {
                                    BillRow(
                                        "Offer ${Math.round(cartPromo?.percent ?: 0.0).toInt()}% OFF",
                                        "−₹${"%.2f".format(promoDiscount)}",
                                        color = SuccessGreen
                                    )
                                }
                                if (autoCouponDiscount > 0) {
                                    BillRow(
                                        "Coupon $autoCouponCode applied",
                                        "−₹${"%.2f".format(autoCouponDiscount)}",
                                        color = SuccessGreen
                                    )
                                }
                                BillRow("Delivery fee", "Calculated at checkout", color = TextSecondary)
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                BillRow(
                                    "To pay",
                                    "₹${"%.2f".format(payable)}",
                                    isBold = true,
                                    fontSize = 19.sp,
                                    color = TextPrimary
                                )
                                if (promoDiscount > 0 || autoCouponDiscount > 0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "You save ₹${"%.0f".format(promoDiscount + autoCouponDiscount)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SuccessGreen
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

@Composable
fun CartItemRow(
    item: CartItemUi,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    onRemove: () -> Unit
) {
    val tagSuffix = "${item.cartItem.productId}${item.cartItem.variantId?.let { "_$it" } ?: ""}"
    val isPurchasable = item.isPurchasable
    // The hotel-closed sentinel is shown once at the top of the cart, not repeated per row.
    val rowMessage = item.stateMessage?.takeIf { it != CART_HOTEL_CLOSED_MESSAGE }
    val messageColor = when (item.availabilityState) {
        CartAvailabilityState.QTY_REDUCED -> Color(0xFFE65100)
        else -> NaturalBadgeRed
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isPurchasable) 1f else 0.6f)
            .testTag("cart_item_$tagSuffix"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (!isPurchasable) androidx.compose.foundation.BorderStroke(1.dp, NaturalBadgeRed.copy(alpha = 0.4f)) else null
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(Modifier.width(112.dp).fillMaxHeight().heightIn(min = 118.dp)) {
                ProductImage(url = item.product.imageUrl, contentDescription = item.product.name, modifier = Modifier.matchParentSize())
            }
            Column(modifier = Modifier.weight(1f).padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
                Text(
                    text = item.displayName,
                    fontSize = 16.5.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!item.cartItem.customNote.isNullOrBlank() || !item.cartItem.customPhotoPath.isNullOrBlank()) {
                    Text(
                        text = listOfNotNull(item.cartItem.customNote?.takeIf { it.isNotBlank() }?.let { "Note: $it" }, item.cartItem.customPhotoPath?.takeIf { it.isNotBlank() }?.let { "Photo added" }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isPurchasable) {
                    Text(
                        text = "₹${"%.0f".format(item.effectivePrice)}${if (item.variant != null) "" else if (!item.product.unit.isNullOrBlank()) " / ${item.product.unit}" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (rowMessage != null) {
                    Text(
                        text = rowMessage,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = messageColor
                    )
                }
                Spacer(Modifier.weight(1f).heightIn(min = 8.dp))
            if (isPurchasable && !item.cartItem.quoteId.isNullOrBlank()) {
                // a quoted line: the quantity and price were agreed with the shop, only removing is possible
                Column {
                    Text("₹${"%.0f".format(item.totalPrice)}", fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                    Text("Qty ${item.cartItem.quantity} · quoted price", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    TextButton(onClick = onRemove) { Text("Remove", color = NaturalBadgeRed) }
                }
            } else if (isPurchasable) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("₹${"%.0f".format(item.totalPrice)}", fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, maxLines = 1, modifier = Modifier.weight(1f))
                QuantityStepper(
                    quantity = item.cartItem.quantity,
                    onIncrease = onIncrease,
                    onDecrease = onDecrease,
                    testTagPrefix = "cart_item_$tagSuffix"
                )
                }
            } else {
                OutlinedButton(
                    onClick = onRemove,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NaturalBadgeRed),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NaturalBadgeRed.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("remove_cart_item_$tagSuffix")
                ) {
                    Text("Remove", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            }
        }
    }
}


@Composable
private fun RecommendedFoodCard(product: ResolvedProduct, onAdd: () -> Unit) {
    var added by remember { mutableStateOf(false) }
    Column(Modifier.width(150.dp).clip(RoundedCornerShape(20.dp)).background(Color.White).padding(7.dp)) {
        ProductImage(url = product.imageUrl, contentDescription = product.name, modifier = Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(14.dp)))
        Text(product.name, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 14.5.sp, lineHeight = 19.sp, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 7.dp))
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("₹${"%.0f".format(product.effectivePrice)}", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 21.sp, maxLines = 1, modifier = Modifier.weight(1f))
            Surface(
                onClick = { onAdd(); added = true }, shape = RoundedCornerShape(50), color = if (added) NaturalPrimary else NaturalPrimaryContainer, contentColor = if (added) Color.White else NaturalPrimaryDark,
            ) { Text(if (added) "Added" else "+ Add", fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) }
        }
    }
}
