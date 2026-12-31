package com.example.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Scale
import com.example.data.model.City
import com.example.service.InAppNotification
import com.example.ui.theme.*


private val OffBadgeBg = PastelPeach
private val OffBadgeText = Color(0xFFA63A06)

/** White card on the cream page, used app-wide: big round corners, no border. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(22.dp),
    containerColor: Color = Color.White,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    if (onClick != null) {
        Surface(
            onClick = onClick, modifier = modifier, shape = shape, color = containerColor
        ) { Column(content = content) }
    } else {
        Surface(
            modifier = modifier, shape = shape, color = containerColor
        ) { Column(content = content) }
    }
}

/** Count badge: white ring around the orange pill, pops in when it appears or changes. */
@Composable
fun AppBadgeCount(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val scale = remember { androidx.compose.animation.core.Animatable(0.4f) }
    LaunchedEffect(count) {
        scale.snapTo(0.4f)
        scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f))
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = BrandOrange,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White),
        modifier = modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 19.dp, minHeight = 19.dp).padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (count > 99) "99+" else "$count",
                color = InkOnOrange,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** Round header action button: white on the cream page. */
@Composable
private fun HeaderCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        modifier = Modifier.size(42.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, tint = TextPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SndmartTopBar(
    currentCity: City?,
    cartCount: Int,
    deliveryAddressLabel: String? = null,
    unreadNotificationCount: Int = 0,
    navigationIcon: (@Composable () -> Unit)? = null,
    onCityClick: () -> Unit,
    onCartClick: () -> Unit,
    onNotificationsClick: (() -> Unit)? = null,
    onSettingsClick: (() -> Unit)? = null,
    onRefresh: (() -> Unit)? = null,
    // Sndmart Wallet chip (shown only when there is a balance)
    walletBalance: Double? = null,
    onWalletClick: (() -> Unit)? = null
) {
    val displayDeliverTo = remember(currentCity, deliveryAddressLabel) {
        val cityName = currentCity?.name ?: "Select City"
        if (!deliveryAddressLabel.isNullOrBlank()) {
            "$deliveryAddressLabel • $cityName"
        } else {
            cityName
        }
    }

    Column {
    TopAppBar(
        navigationIcon = {
            navigationIcon?.invoke()
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onCityClick() }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("city_selector_topbar")
            ) {
                HeaderCircle(Icons.Default.LocationOn, "Delivery location")
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = "Deliver to",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = TextSecondary.copy(alpha = 0.8f)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = displayDeliverTo,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select City",
                            modifier = Modifier.size(16.dp),
                            tint = NaturalPrimary
                        )
                    }
                }
            }
        },
        actions = {
            if (walletBalance != null && walletBalance > 0.0 && onWalletClick != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = PastelSage,
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onWalletClick() }
                        .testTag("topbar_wallet_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = "Myzaar Wallet",
                            tint = DarkGreenText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = com.example.util.rupees(walletBalance),
                            color = DarkGreenText,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onRefresh != null) {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.size(42.dp).testTag("topbar_refresh_button")
                ) {
                    HeaderCircle(Icons.Default.Refresh, "Refresh")
                }
            }
            if (onNotificationsClick != null) {
                IconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.size(42.dp).testTag("topbar_notifications_button")
                ) {
                    Box {
                        HeaderCircle(Icons.Outlined.Notifications, "Notifications")
                        AppBadgeCount(unreadNotificationCount, Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = (-4).dp))
                    }
                }
            }
            if (onSettingsClick != null) {
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.testTag("topbar_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = "Connection Settings",
                        tint = TextSecondary
                    )
                }
            }
            IconButton(
                onClick = onCartClick,
                modifier = Modifier.size(42.dp).testTag("topbar_cart_button")
            ) {
                Box {
                    HeaderCircle(Icons.Outlined.ShoppingCart, "Cart")
                    AppBadgeCount(cartCount, Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = (-4).dp))
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = BackgroundLight
        )
    )
    }
}

/**
 * Add button and quantity stepper: a soft green pill with a round green +. Once something is added it shows − and +
 * with the number between them; the number pops on change. Plays the add/remove sound + vibration
 * itself, so the global tap tick is switched off for it (noTapFeedback).
 */
@Composable
fun QuantityStepper(
    quantity: Int,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "qty"
) {
    val inc = {
        com.example.util.AppFeedback.add()
        onIncrease()
    }
    val dec = {
        com.example.util.AppFeedback.remove()
        onDecrease()
    }
    if (quantity == 0) {
        Surface(
            onClick = inc,
            modifier = modifier
                .height(36.dp)
                .noTapFeedback()
                .testTag("${testTagPrefix}_add"),
            shape = RoundedCornerShape(50),
            color = NaturalPrimaryContainer,
            contentColor = NaturalPrimaryDark
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(start = 14.dp, end = 4.dp)
            ) {
                Text("Add", fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, softWrap = false)
                Spacer(modifier = Modifier.width(8.dp))
                StepCircle(Icons.Default.Add, "Add", filled = true)
            }
        }
    } else {
        val popped = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(quantity) {
            popped.snapTo(1.4f)
            popped.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 500f))
        }
        Surface(
            modifier = modifier
                .height(36.dp)
                .noTapFeedback(),
            shape = RoundedCornerShape(50),
            color = NaturalPrimaryContainer,
            contentColor = TextPrimary
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 1.dp)
            ) {
                Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = dec).testTag("${testTagPrefix}_minus"), contentAlignment = Alignment.Center) {
                    StepCircle(Icons.Default.Remove, "Decrease", filled = false)
                }
                Text(
                    text = "$quantity",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .padding(horizontal = 5.dp)
                        .graphicsLayer { scaleX = popped.value; scaleY = popped.value }
                        .testTag("${testTagPrefix}_count")
                )
                Box(Modifier.size(34.dp).clip(CircleShape).clickable(onClick = inc).testTag("${testTagPrefix}_plus"), contentAlignment = Alignment.Center) {
                    StepCircle(Icons.Default.Add, "Increase", filled = true)
                }
            }
        }
    }
}

/** The round − and + inside the soft green pill: + is filled green, − is white. */
@Composable
private fun StepCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, filled: Boolean) {
    Box(Modifier.size(28.dp).clip(CircleShape).background(if (filled) NaturalPrimary else Color.White), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = description, tint = if (filled) Color.White else NaturalPrimary, modifier = Modifier.size(17.dp))
    }
}

/**
 * ADD button for products with sizes/variants: soft green "Add ⌄", or a filled "N in cart" once
 * something is in the cart. Opens the size picker; the picker itself handles add/remove feedback.
 */
@Composable
fun VariantAddButton(
    quantityInCart: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "variant_add"
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp).testTag(testTag),
        shape = RoundedCornerShape(50),
        color = if (quantityInCart > 0) NaturalPrimary else NaturalPrimaryContainer,
        contentColor = if (quantityInCart > 0) Color.White else NaturalPrimaryDark
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(start = 14.dp, end = 10.dp)
        ) {
            Text(
                if (quantityInCart > 0) "$quantityInCart in cart" else "Add",
                fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, softWrap = false
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun PriceDisplay(
    price: Double,
    mrp: Double?,
    unit: String? = null,
    modifier: Modifier = Modifier,
    kind: PromoKind? = null
) {
    // When a promotional offer is running for this section, the customer sees the discounted price
    // with the normal price struck through and a "X% OFF" badge. When no offer is active (kind null
    // or no promo), this is identical to the original price display — existing rates are unchanged.
    val promo = if (kind != null) promoFor(kind) else null
    if (promo != null && promo.percent > 0) {
        val discounted = offerPrice(price, promo.percent)
        val pct = Math.round(promo.percent).toInt()
        Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "₹${"%.0f".format(discounted)}",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "₹${"%.0f".format(price)}",
                style = MaterialTheme.typography.bodySmall,
                textDecoration = TextDecoration.LineThrough,
                color = TextMuted
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$pct% OFF",
                fontSize = 10.5.sp,
                color = OffBadgeText,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(OffBadgeBg)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            if (!unit.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "/ $unit",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
        return
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "₹${"%.0f".format(price)}",
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary
        )
        if (mrp != null && mrp > price) {
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "₹${"%.0f".format(mrp)}",
                style = MaterialTheme.typography.bodySmall,
                textDecoration = TextDecoration.LineThrough,
                color = TextMuted
            )
            val discountPercent = (((mrp - price) / mrp) * 100).toInt()
            if (discountPercent > 0) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = OffBadgeBg
                ) {
                    Text(
                        text = "$discountPercent% OFF",
                        fontSize = 10.5.sp,
                        color = OffBadgeText,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (!unit.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "/ $unit",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
fun ProductImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null
) {
    // the drawing sits underneath, so a dish without a photo, or with one that does not load, still has a picture
    var loaded by remember(url) { mutableStateOf(false) }
    Box(modifier = modifier.background(pastelFor(contentDescription)), contentAlignment = Alignment.Center) {
        if (!loaded) androidx.compose.foundation.Image(
            androidx.compose.ui.res.painterResource(artForFood(contentDescription)), contentDescription = if (url.isNullOrBlank()) contentDescription else null,
            colorFilter = colorFilter, modifier = Modifier.fillMaxSize(0.78f)
        )
        if (!url.isNullOrBlank()) AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .crossfade(300)
                .scale(Scale.FILL)
                .build(),
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            onSuccess = { loaded = true }
        )
    }
}

@Composable
fun InAppNotificationBanner(
    notification: InAppNotification?,
    onDismiss: () -> Unit,
    onNavigateToOrder: (String) -> Unit,
    onNavigateToInbox: (() -> Unit)? = null
) {
    AnimatedVisibility(
        visible = notification != null,
        enter = slideInVertically() + fadeIn(),
        exit = slideOutVertically() + fadeOut()
    ) {
        if (notification != null) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clickable {
                        if (!notification.orderId.isNullOrBlank()) {
                            onNavigateToOrder(notification.orderId)
                        } else if (onNavigateToInbox != null) {
                            onNavigateToInbox()
                        }
                        onDismiss()
                    }
                    .testTag("in_app_notification_banner"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = EmeraldGreenDark,
                    contentColor = Color.White
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = TangerineOrange,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = notification.title,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = notification.body,
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Dismiss",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onConfigureKey: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
            .testTag("error_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = SurfaceLight,
            contentColor = TextPrimary
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Art(com.example.R.drawable.art_offline, 64.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Something went wrong",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = BrandOrange, contentColor = InkOnOrange),
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Text("Try again", fontWeight = FontWeight.Bold)
                }
                if (onConfigureKey != null) {
                    OutlinedButton(
                        onClick = onConfigureKey,
                        shape = RoundedCornerShape(26.dp)
                    ) {
                        Text("Supabase Key")
                    }
                }
            }
        }
    }
}

@Composable
fun BillRow(
    label: String,
    value: String,
    isBold: Boolean = false,
    fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
    color: Color = TextPrimary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.Normal,
            color = if (isBold) TextPrimary else TextSecondary
        )
        Text(
            text = value,
            fontSize = fontSize,
            fontWeight = if (isBold) FontWeight.Bold else FontWeight.SemiBold,
            color = color
        )
    }
}

/**
 * Dark green floating cart bar displayed near the bottom of browsing screens
 * (Home screen grocery grid, hotel menu) when items exist in the active cart.
 * Shows item count and total price on the left, and a direct "Checkout →" action on the right.
 */
@Composable
fun FloatingCartButton(
    itemCount: Int,
    totalPrice: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "floating_cart_button",
    /** City's free-delivery order amount; shows a progress strip towards it when set (same as the website). */
    freeDeliveryAt: Double? = null
) {
    if (itemCount <= 0) return

    val goal = freeDeliveryAt?.takeIf { it > 0.0 }
    val left = if (goal != null) kotlin.math.max(0.0, kotlin.math.ceil(goal - totalPrice)) else 0.0
    val pct by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (goal != null) (totalPrice / goal).toFloat().coerceIn(0f, 1f) else 0f,
        animationSpec = androidx.compose.animation.core.tween(450),
        label = "freeDeliveryProgress"
    )
    // The count "bumps" every time it changes.
    val bump = remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(itemCount) {
        bump.snapTo(1.18f)
        bump.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f))
    }

    // Soft fade behind the bar so page content does not show through next to it and blend with it.
    val pageBg = MaterialTheme.colorScheme.background
    Box(
        modifier
            .fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.Transparent, pageBg.copy(alpha = 0.94f))))
            .padding(top = 18.dp, bottom = 8.dp, start = 14.dp, end = 14.dp)
    ) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(22.dp),
            color = NaturalPrimaryDark,
            contentColor = Color.White,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth().testTag(testTag)
        ) {
            Column {
                if (goal != null) {
                    Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 11.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (left <= 0.0) "Free delivery amount reached" else "Add ₹${"%.0f".format(left)} more for free delivery",
                            color = Color(0xFFD9EFE1), fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 16.sp
                        )
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.22f))) {
                            Box(Modifier.fillMaxWidth(pct).fillMaxHeight().clip(RoundedCornerShape(3.dp)).background(BrandOrange))
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(62.dp).padding(start = 20.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$itemCount item${if (itemCount > 1) "s" else ""} · ₹${"%.0f".format(totalPrice)}",
                        fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).graphicsLayer { scaleX = bump.value; scaleY = bump.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f) }
                    )
                    Row(
                        Modifier.height(46.dp).clip(RoundedCornerShape(17.dp)).background(BrandOrange).padding(start = 18.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Checkout", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = InkOnOrange, maxLines = 1, softWrap = false)
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Proceed to Checkout", tint = InkOnOrange, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
