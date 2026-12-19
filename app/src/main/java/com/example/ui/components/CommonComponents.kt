package com.example.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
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


private val OffBadgeBg = Color(0xFFE6F6EC)
private val OffBadgeText = Color(0xFF15803D)

/** White card surface used app-wide (website: .card): hairline border, 16dp radius, soft shadow. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    containerColor: Color = Color.White,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSoft)
    if (onClick != null) {
        Surface(
            onClick = onClick, modifier = modifier, shape = shape, color = containerColor,
            border = border, shadowElevation = 1.5.dp
        ) { Column(content = content) }
    } else {
        Surface(
            modifier = modifier, shape = shape, color = containerColor,
            border = border, shadowElevation = 1.5.dp
        ) { Column(content = content) }
    }
}

/** Count badge: white ring around the red pill, pops in when it appears or changes. */
@Composable
fun AppBadgeCount(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    val scale = remember { androidx.compose.animation.core.Animatable(0.4f) }
    LaunchedEffect(count) {
        scale.snapTo(0.4f)
        scale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.45f, stiffness = 500f))
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NaturalBadgeRed,
        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White),
        modifier = modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minWidth = 19.dp, minHeight = 19.dp).padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (count > 99) "99+" else "$count",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/** Round header action button: white with a hairline border (website: .icon-circle-btn). */
@Composable
private fun HeaderCircle(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String) {
    Surface(
        shape = CircleShape,
        color = Color.White,
        border = androidx.compose.foundation.BorderStroke(1.dp, OutlineSoft),
        shadowElevation = 1.dp,
        modifier = Modifier.size(38.dp)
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
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onCityClick() }
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("city_selector_topbar")
            ) {
                HeaderCircle(Icons.Default.LocationOn, "Delivery location")
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = "DELIVER TO",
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
                    shape = RoundedCornerShape(17.dp),
                    color = PastelSage,
                    modifier = Modifier
                        .padding(end = 2.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .clickable { onWalletClick() }
                        .testTag("topbar_wallet_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AccountBalanceWallet,
                            contentDescription = "Sndmart Wallet",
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
            containerColor = Color.White
        )
    )
    HorizontalDivider(color = OutlineSoft, thickness = 1.dp)
    }
}

/**
 * ADD / quantity stepper (website: .stepper-add -> .stepper). Outlined white "ADD +" that turns into
 * a filled primary stepper; the quantity pops on change. Plays the add/remove sound + vibration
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
                .height(34.dp)
                .noTapFeedback()
                .testTag("${testTagPrefix}_add"),
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            contentColor = NaturalPrimary,
            border = androidx.compose.foundation.BorderStroke(1.5.dp, NaturalPrimary.copy(alpha = 0.4f)),
            shadowElevation = 1.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 14.dp)
            ) {
                Text("ADD", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 0.4.sp)
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(15.dp))
            }
        }
    } else {
        val popped = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(quantity) {
            popped.snapTo(1.5f)
            popped.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 500f))
        }
        Surface(
            modifier = modifier
                .height(34.dp)
                .noTapFeedback(),
            shape = RoundedCornerShape(10.dp),
            color = NaturalPrimary,
            contentColor = Color.White,
            shadowElevation = 3.dp
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 4.dp)
            ) {
                IconButton(
                    onClick = dec,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("${testTagPrefix}_minus")
                ) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = Color.White, modifier = Modifier.size(16.dp))
                }
                Text(
                    text = "$quantity",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .graphicsLayer { scaleX = popped.value; scaleY = popped.value }
                        .testTag("${testTagPrefix}_count")
                )
                IconButton(
                    onClick = inc,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("${testTagPrefix}_plus")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Increase", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/**
 * ADD button for products with sizes/variants: outlined "ADD ⌄", or "N in cart" (tinted) once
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
        modifier = modifier.height(34.dp).testTag(testTag),
        shape = RoundedCornerShape(10.dp),
        color = if (quantityInCart > 0) NaturalPrimaryContainer else Color.White,
        contentColor = NaturalPrimary,
        border = androidx.compose.foundation.BorderStroke(
            1.5.dp, if (quantityInCart > 0) NaturalPrimary else NaturalPrimary.copy(alpha = 0.4f)
        ),
        shadowElevation = 1.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                if (quantityInCart > 0) "$quantityInCart in cart" else "ADD",
                fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, letterSpacing = 0.3.sp
            )
            Spacer(modifier = Modifier.width(3.dp))
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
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
                    .clip(RoundedCornerShape(6.dp))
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
                    shape = RoundedCornerShape(6.dp),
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

object ProductImagePreview {
    var painterFor: ((String?) -> androidx.compose.ui.graphics.painter.Painter?)? = null
}

@Composable
fun ProductImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null
) {
    // Screenshot-only hook (temporary branch): draw sample illustrations instead of network photos.
    ProductImagePreview.painterFor?.invoke(url)?.let { painter ->
        androidx.compose.foundation.Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter
        )
        return
    }
    if (!url.isNullOrBlank()) {
        val fallbackPainter = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Outlined.Fastfood)
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current)
                .data(url)
                .crossfade(300)
                .scale(Scale.FILL)
                .build(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            placeholder = fallbackPainter,
            error = fallbackPainter
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Fastfood,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(36.dp)
            )
        }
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
                shape = RoundedCornerShape(12.dp),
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = PastelCoral.copy(alpha = 0.6f),
            contentColor = TextPrimary
        ),
        border = CardDefaults.outlinedCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = "Error",
                tint = NaturalBadgeRed,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Live Supabase Error",
                fontWeight = FontWeight.Bold,
                color = NaturalBadgeRed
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
                    colors = ButtonDefaults.buttonColors(containerColor = NaturalPrimary),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("error_retry_button")
                ) {
                    Text("Retry Live Query")
                }
                if (onConfigureKey != null) {
                    OutlinedButton(
                        onClick = onConfigureKey,
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text("⚙️ Supabase Key")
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
 * Pinned floating cart bar displayed near the bottom of browsing screens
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
            .padding(top = 18.dp)
    ) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (goal != null) Color.White else Color.Transparent,
        shadowElevation = if (goal != null) 16.dp else 0.dp,
        border = if (goal != null) androidx.compose.foundation.BorderStroke(1.dp, NaturalPrimary.copy(alpha = 0.25f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Column {
            if (goal != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (left <= 0.0) Color(0xFFECFDF3) else Color(0xFFFFF8E6))
                        .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (left <= 0.0) {
                        Text(
                            "🎉 FREE delivery amount reached",
                            color = Color(0xFF15803D),
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                append("Add ")
                                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.ExtraBold, color = TextPrimary))
                                append("₹${"%.0f".format(left)}")
                                pop()
                                append(" more for FREE delivery")
                            },
                            color = Color(0xFF7A4A00),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.Black.copy(alpha = 0.10f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(pct)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (left <= 0.0) androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFF22C55E), Color(0xFF22C55E)))
                                    else androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xFFF59E0B), Color(0xFF22C55E)))
                                )
                        )
                    }
                }
            }
            // With the strip above, the button is the bottom half of one card: flush, square, no shadow of its own.
            Surface(
                onClick = onClick,
                shape = if (goal != null) RoundedCornerShape(0.dp) else RoundedCornerShape(16.dp),
                color = Color.Transparent,
                contentColor = Color.White,
                shadowElevation = if (goal != null) 0.dp else 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (goal != null) 52.dp else 56.dp)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(androidx.compose.ui.graphics.lerp(NaturalPrimary, Color.White, 0.12f), NaturalPrimary)
                            )
                        )
                        .padding(horizontal = 22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$itemCount item${if (itemCount > 1) "s" else ""} • ₹${"%.0f".format(totalPrice)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.graphicsLayer { scaleX = bump.value; scaleY = bump.value }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Checkout",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Proceed to Checkout",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
    }
}



/**
 * Bottom-nav active tab marker, like the website's .bottom-link.active::before: a 3dp primary bar
 * hugging the top edge, rounded at the bottom, that grows out from the centre when selected.
 */
@Composable
fun Modifier.navTopIndicator(selected: Boolean): Modifier {
    val width by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (selected) 28.dp else 0.dp,
        animationSpec = androidx.compose.animation.core.tween(250),
        label = "navIndicatorWidth"
    )
    return this.drawBehind {
        val w = width.toPx()
        if (w > 0f) {
            val r = 3.dp.toPx()
            val left = (size.width - w) / 2f
            val path = androidx.compose.ui.graphics.Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        left = left, top = 0f, right = left + w, bottom = 3.dp.toPx(),
                        topLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                        topRightCornerRadius = androidx.compose.ui.geometry.CornerRadius.Zero,
                        bottomLeftCornerRadius = androidx.compose.ui.geometry.CornerRadius(r),
                        bottomRightCornerRadius = androidx.compose.ui.geometry.CornerRadius(r)
                    )
                )
            }
            drawPath(path, NaturalPrimary)
        }
    }
}

/** Selected bottom-nav icon scales up a little with a spring (website: translateY(-1px) scale(1.06)). */
@Composable
fun Modifier.navIconScale(selected: Boolean): Modifier {
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.5f, stiffness = 400f),
        label = "navIconScale"
    )
    return this.graphicsLayer { scaleX = scale; scaleY = scale }
}
