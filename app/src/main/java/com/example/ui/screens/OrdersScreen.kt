package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.Order
import com.example.data.repository.SndmartRepository
import com.example.data.session.UserSessionManager
import com.example.ui.components.ErrorCard
import com.example.ui.components.OrderListSkeleton
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    repository: SndmartRepository,
    sessionManager: UserSessionManager,
    onNavigateToDetail: (orderId: String) -> Unit,
    onRequireLogin: () -> Unit
) {
    val PAGE_SIZE = 20
    val coroutineScope = rememberCoroutineScope()
    val userId = sessionManager.userId.collectAsState().value
    val isLoggedIn = sessionManager.isLoggedIn.collectAsState().value

    var orders by remember { mutableStateOf<List<Order>>(emptyList()) }
    var vendorNames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var vendorPhotos by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var hasMore by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun loadOrders(reset: Boolean = true) {
        if (!isLoggedIn || userId.isNullOrBlank()) {
            isLoading = false
            return
        }
        coroutineScope.launch {
            if (reset) {
                isLoading = true
                errorMessage = null
            } else {
                isLoadingMore = true
            }

            val offset = if (reset) 0 else orders.size
            val res = repository.getOrders(userId, limit = PAGE_SIZE, offset = offset)
            if (res.isSuccess) {
                val loaded = res.getOrNull() ?: emptyList()
                if (reset) {
                    orders = loaded
                } else {
                    orders = orders + loaded
                }
                hasMore = loaded.size >= PAGE_SIZE

                // Rule 3: Batch resolve hotel names for hotel orders (single query using .in() instead of looping)
                val hotelVendorIds = loaded.mapNotNull { it.vendorId }.distinct()
                if (hotelVendorIds.isNotEmpty()) {
                    val resolved = repository.getVendorNames(hotelVendorIds)
                    vendorNames = vendorNames + resolved
                    vendorPhotos = vendorPhotos + repository.getVendorPhotos(hotelVendorIds)
                }
            } else {
                if (reset) {
                    errorMessage = res.exceptionOrNull()?.message
                }
            }
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(userId, isLoggedIn) {
        loadOrders(reset = true)
    }

    // Notifications permission banner: re-checked on resume so it disappears right after the
    // customer grants it from Settings and comes back, with no extra tap needed.
    val context = LocalContext.current
    var permissionRecheckTrigger by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRecheckTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationsDenied = remember(permissionRecheckTrigger) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
    }

    Scaffold(
        topBar = {
            com.example.ui.components.SheetTopBar(
                title = { com.example.ui.components.ScreenTitle("My orders") },
                actions = {
                    if (isLoggedIn) {
                        IconButton(onClick = { loadOrders(reset = true) }, modifier = Modifier.testTag("refresh_orders_button")) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Orders")
                        }
                    }
                },
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isLoggedIn && notificationsDenied) {
                EnableNotificationsBanner(
                    onOpenSettings = {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        } else {
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .setData(Uri.fromParts("package", context.packageName, null))
                        }
                        context.startActivity(intent)
                    }
                )
            }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (!isLoggedIn) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.BrandEmpty(com.example.R.drawable.art_orders, "Sign in to view your orders", "Track active deliveries and view past invoices")
                    Button(
                        onClick = onRequireLogin,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().heightIn(min = 52.dp).testTag("orders_signin_button")
                    ) { Text("Sign in now", fontWeight = FontWeight.Bold) }
                }
            } else if (isLoading && orders.isEmpty()) {
                // Rule 7: Skeleton loader instead of a single spinner
                OrderListSkeleton(count = 4)
            } else if (errorMessage != null && orders.isEmpty()) {
                ErrorCard(
                    message = errorMessage!!,
                    onRetry = { loadOrders(reset = true) },
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (orders.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.example.ui.components.BrandEmpty(com.example.R.drawable.art_orders, "No orders yet", "Your placed orders will appear here with live tracking.")
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    // orders on the way first, each as one big card; then the past ones, two in a row
                    val (running, past) = orders.partition { isRunningOrder(it.status) }
                    if (running.isNotEmpty()) item(key = "running_title") { com.example.ui.components.BlockTitle("On now") }
                    items(running, key = { it.id ?: it.orderNumber }) { order ->
                        OrderCardItem(
                            order = order,
                            hotelName = order.vendorId?.let { vendorNames[it] },
                            photoUrl = order.vendorId?.let { vendorPhotos[it] },
                            onClick = { order.id?.let { onNavigateToDetail(it) } }
                        )
                    }
                    if (past.isNotEmpty()) item(key = "past_title") { com.example.ui.components.BlockTitle("Past orders", Modifier.padding(top = if (running.isEmpty()) 0.dp else 8.dp)) }
                    items(past.chunked(2), key = { row -> "past_" + (row.first().id ?: row.first().orderNumber) }) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { order ->
                                PastOrderCard(
                                    order = order,
                                    hotelName = order.vendorId?.let { vendorNames[it] },
                                    photoUrl = order.vendorId?.let { vendorPhotos[it] },
                                    onClick = { order.id?.let { onNavigateToDetail(it) } },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }

                    if (hasMore) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(28.dp),
                                        strokeWidth = 2.5.dp,
                                        color = NaturalPrimary
                                    )
                                } else {
                                    OutlinedButton(
                                        onClick = { loadOrders(reset = false) },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.testTag("load_more_orders_button")
                                    ) {
                                        Text("Load more orders")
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
}

@Composable
fun EnableNotificationsBanner(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("enable_notifications_banner"),
        shape = RoundedCornerShape(16.dp),
        color = PastelPeach
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.NotificationsNone,
                contentDescription = null,
                tint = NaturalPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Turn on notifications",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = TextPrimary
                )
                Text(
                    text = "Get live order status updates",
                    fontSize = 11.sp,
                    color = TextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            TextButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("enable_notifications_button")
            ) {
                Text("Enable", fontWeight = FontWeight.Bold, color = NaturalPrimary)
            }
        }
    }
}

/** True while an order still moves: placed, cooking or on the way. */
internal fun isRunningOrder(status: String): Boolean = status.lowercase() !in setOf("delivered", "cancelled", "rejected")

private fun orderTimeText(order: Order): String? = (order.placedAt ?: order.createdAt)?.takeIf { it.isNotBlank() }?.take(16)?.replace("T", " ")

/** An order that is on now: photo, state in big words, the four steps and the total on one dark green card. */
@Composable
fun OrderCardItem(
    order: Order,
    hotelName: String?,
    onClick: () -> Unit,
    photoUrl: String? = null
) {
    val isUpiPaymentPending = order.paymentMethod.lowercase() == "upi" &&
        (order.paymentStatus.lowercase() == "pending" || order.paymentStatus.lowercase() == "failed") &&
        order.status.lowercase() == "pending"
    Surface(
        onClick = onClick, shape = RoundedCornerShape(26.dp), color = NaturalPrimaryDark, contentColor = Color.White,
        modifier = Modifier.fillMaxWidth().testTag("order_card_${order.orderNumber}")
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(148.dp)) {
                com.example.ui.components.FillPhoto(
                    photoUrl, if (hotelName != null) com.example.ui.components.artForFood(hotelName) else com.example.R.drawable.art_veg,
                    hotelName ?: order.orderNumber, Modifier.matchParentSize(), artSize = 104.dp
                )
                Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(0f to Color.Transparent, 0.15f to Color.Transparent, 1f to NaturalPrimaryDark)))
                if (isUpiPaymentPending) com.example.ui.components.PhotoChip(
                    "Payment pending", Modifier.align(Alignment.TopStart).padding(12.dp).testTag("order_item_payment_pending_badge"),
                    icon = null, container = BrandOrange, content = InkOnOrange
                )
                Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp)) {
                    Text(orderHeadline(order.status), fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        listOfNotNull(hotelName?.takeIf { it.isNotBlank() }, order.orderNumber).joinToString("  ·  "),
                        fontSize = 14.sp, lineHeight = 19.sp, color = Color(0xFFD3EBDC), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
            OrderStepBar(orderStepIndex(order.status, emptyList()), Modifier.padding(top = 14.dp))
            Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("₹${"%.2f".format(order.totalAmount)}", fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold)
                    if ((order.walletUsedAmount ?: 0.0) > 0.0) Text("Wallet used −${com.example.util.rupees(order.walletUsedAmount ?: 0.0)}", fontSize = 13.sp, color = Color(0xFFD3EBDC))
                    orderTimeText(order)?.let { Text(it, fontSize = 13.sp, color = Color(0xFFD3EBDC)) }
                }
                Row(Modifier.clip(RoundedCornerShape(16.dp)).background(BrandOrange).padding(start = 16.dp, end = 10.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("View details", fontSize = 15.sp, color = InkOnOrange, fontWeight = FontWeight.ExtraBold)
                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = InkOnOrange, modifier = Modifier.size(19.dp))
                }
            }
        }
    }
}

/** A finished order: the hotel's photo with its state, then name, total and day. */
@Composable
fun PastOrderCard(order: Order, hotelName: String?, photoUrl: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(onClick = onClick, shape = RoundedCornerShape(24.dp), color = Color.White, modifier = modifier.testTag("order_card_${order.orderNumber}")) {
        Column {
            Box(Modifier.fillMaxWidth().height(112.dp)) {
                com.example.ui.components.FillPhoto(
                    photoUrl, if (hotelName != null) com.example.ui.components.artForFood(hotelName) else com.example.R.drawable.art_veg,
                    hotelName ?: order.orderNumber, Modifier.matchParentSize(), artSize = 80.dp
                )
                Box(Modifier.padding(9.dp)) { OrderStatusBadge(order.status) }
            }
            Column(Modifier.padding(horizontal = 13.dp, vertical = 10.dp)) {
                Text(hotelName?.takeIf { it.isNotBlank() } ?: order.orderNumber, fontSize = 15.5.sp, lineHeight = 21.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                if (!hotelName.isNullOrBlank()) Text(order.orderNumber, fontSize = 12.5.sp, lineHeight = 17.sp, color = TextSecondary, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                orderTimeText(order)?.let { Text(it, fontSize = 12.5.sp, lineHeight = 17.sp, color = TextMuted, maxLines = 1) }
                Text("₹${"%.2f".format(order.totalAmount)}", fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                com.example.ui.components.CashbackNote(order)
            }
        }
    }
}

@Composable
fun OrderStatusBadge(status: String) {
    val (bgColor, textColor, text) = when (status.lowercase()) {
        "pending" -> Triple(PastelPeach, TextPrimary, "Pending")
        "confirmed" -> Triple(PastelSage, DarkGreenText, "Confirmed")
        "preparing" -> Triple(PastelPeach, TextPrimary, "Preparing")
        "ready" -> Triple(PastelMint, DarkGreenText, "Ready")
        "out_for_delivery" -> Triple(BrandOrange, InkOnOrange, "On the way")
        "delivered" -> Triple(PastelSage, DarkGreenText, "Delivered")
        "cancelled" -> Triple(PastelCoral, NaturalBadgeRed, "Cancelled")
        "rejected" -> Triple(PastelCoral, NaturalBadgeRed, "Rejected")
        else -> Triple(PastelSand, TextPrimary, status.replaceFirstChar { it.uppercase() })
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
