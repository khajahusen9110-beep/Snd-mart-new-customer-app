package com.example.ui.screens

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.*
import com.example.data.repository.StoresRepository
import com.example.ui.components.noTapFeedback
import com.example.ui.theme.*
import com.example.util.StoreFeedback

// Stores v2 pieces: one look for the whole section (the app's purple; green only for "open" and savings), compact shop
// cards with a product strip, error card with Retry, cart bar, closed-shop note with the opening time, 3-across product
// grid with ADD on the photo, product detail sheet, aisle view (left rail) for big shops, filters, shelves, search
// suggestions and voice search. Every badge comes from real data; nothing is invented.

internal val StoreAccent = NaturalPrimary
internal val StoreAccentSoft = NaturalPrimaryContainer
internal val SaveGreen = Color(0xFF15803D)
internal val SaveGreenSoft = Color(0xFFDCFCE7)
private val ClosedGrey = Color(0xFF6B7280)

/** Plain words for an error (never the technical message), with a Retry button. */
@Composable
fun StoresErrorCard(message: String?, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val offline = message.orEmpty().let { m -> listOf("resolve host", "timeout", "timed out", "failed to connect", "network", "unreachable", "connection").any { m.contains(it, true) } }
    Surface(shape = RoundedCornerShape(18.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = modifier.fillMaxWidth().testTag("stores_error_card")) {
        Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(StoreAccentSoft), contentAlignment = Alignment.Center) {
                Icon(if (offline) Icons.Filled.WifiOff else Icons.Filled.CloudOff, contentDescription = null, tint = StoreAccent, modifier = Modifier.size(26.dp))
            }
            Text(if (offline) "No internet connection" else "Couldn't load this right now", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, textAlign = TextAlign.Center)
            Text(if (offline) "Check your mobile data or Wi-Fi, then try again." else "Please try again in a moment.", fontSize = 13.sp, color = TextMuted, textAlign = TextAlign.Center)
            Button(onClick = onRetry, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = StoreAccent), modifier = Modifier.padding(top = 6.dp).testTag("stores_retry")) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Try again", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Floating cart bar for the Stores home and category screens: items, shops and the estimated total. */
@Composable
fun StoresCartBar(cart: List<CartItem>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val lines = cart.filter { it.quantity > 0 }
    if (lines.isEmpty()) return
    val count = lines.sumOf { it.quantity }
    val shops = lines.mapNotNull { it.vendorId }.distinct()
    // total from the shop menus already on the phone; left out when a price is not known (checkout shows the real bill)
    val total = remember(lines) {
        var sum = 0.0
        var known = true
        for (ci in lines) {
            val p = ci.vendorId?.let { StoresRepository.peekMenu(it) }?.products?.firstOrNull { it.id == ci.productId }
            val price = ci.quotePrice ?: p?.variants?.firstOrNull { it.id == ci.variantId }?.price ?: p?.price
            if (price == null) { known = false; break }
            sum += price * ci.quantity
        }
        if (known) sum else null
    }
    Surface(
        shape = RoundedCornerShape(18.dp), color = StoreAccent, shadowElevation = 12.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).testTag("stores_cart_bar")
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("$count item${if (count == 1) "" else "s"}" + (total?.let { " · ${rupee(it)}" } ?: ""), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                Text(if (shops.size > 1) "From ${shops.size} shops" else "Ready for checkout", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
            }
            Text("View cart", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = Color.White)
        }
    }
}

/** Small pill: icon + text, used on cards and strips. */
@Composable
internal fun StorePill(text: String, fg: Color, bg: Color, icon: androidx.compose.ui.graphics.vector.ImageVector? = null, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(12.dp)); Spacer(Modifier.width(3.dp)) }
        Text(text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

/**
 * Compact shop card: photo on the left, name with the real verified tick, rating / New, delivery time or opening time,
 * free delivery, then a strip of up to 4 product photos and the city's offer. About a third of the old card's height.
 */
@Composable
fun ShopCardV2(
    s: StoreListItem, info: StoreCardInfo?, cfg: StoreDeliveryCfg?, favourite: Boolean, offer: String?,
    onFavourite: () -> Unit, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val hasRating = info?.avgRating != null && info.reviewCount >= MIN_REVIEWS_FOR_STARS
    val openInfo = info?.open ?: StoreOpenInfo.UNKNOWN
    val eta = if (s.isOpen) storeEtaLabel(info?.prepMinutes, s.distanceKm) else null
    val opens = if (!s.isOpen) opensLabel(openInfo) else null
    val later = if (!s.isOpen) scheduledHint(cfg, openInfo) else null
    Surface(
        shape = shape, color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft),
        modifier = Modifier.fillMaxWidth().shadow(if (s.isOpen) 6.dp else 0.dp, shape, ambientColor = StoreAccent.copy(alpha = 0.4f), spotColor = StoreAccent.copy(alpha = 0.4f))
            .clip(shape).clickable(onClick = onClick).testTag("store_card")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Box(Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)).background(StoreAccentSoft)) {
                    val img = info?.logoUrl ?: s.bannerUrl
                    if (img != null) AsyncImage(
                        model = img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                        colorFilter = if (s.isOpen) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
                    ) else Icon(Icons.Filled.Storefront, contentDescription = null, tint = StoreAccent, modifier = Modifier.align(Alignment.Center).size(34.dp))
                    if (!s.isOpen) Text("Closed", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC374151)).padding(vertical = 3.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (info?.verified == true) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.Verified, contentDescription = "Verified by SND Mart", tint = StoreAccent, modifier = Modifier.size(17.dp).testTag("store_verified"))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (hasRating) Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = SaveGreen, modifier = Modifier.size(14.dp))
                            Text(" %.1f".format(info!!.avgRating!!), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                            Text(" (${info.reviewCount})", fontSize = 12.sp, color = TextMuted)
                        } else if (info != null) Text("New", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StoreAccent)
                        Text("· " + s.categoryName + (s.distanceKm?.let { " · ${kmLabel(it)}" } ?: ""), fontSize = 12.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (eta != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                        Text(" $eta", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    if (opens != null) Text(opens, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ClosedGrey, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("store_opens_at"))
                    if (later != null) Text("Order now for $later", fontSize = 12.sp, color = StoreAccent, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("store_order_later"))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (info?.freeDelivery == true) StorePill("Free delivery" + (info.freeOver?.let { " ₹${it.toInt()}+" } ?: ""), SaveGreen, SaveGreenSoft, Icons.Filled.TwoWheeler)
                        if (info?.popular == true) StorePill("Popular", StoreAccent, StoreAccentSoft, Icons.Filled.Whatshot)
                        if (s.isNearest) StorePill("Nearest", TextSecondary, SurfaceVariantLight, Icons.Filled.NearMe)
                    }
                }
                IconButton(onClick = onFavourite, modifier = Modifier.size(34.dp).noTapFeedback().testTag("store_favourite")) {
                    Icon(if (favourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, contentDescription = if (favourite) "Remove from my shops" else "Add to my shops",
                        tint = if (favourite) Color(0xFFE11D48) else TextMuted, modifier = Modifier.size(22.dp))
                }
            }
            val thumbs = info?.topProducts.orEmpty()
            if (thumbs.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                thumbs.take(4).forEach { t ->
                    Column(Modifier.weight(1f)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(SurfaceVariantLight)) {
                            AsyncImage(model = t.imageUrl, contentDescription = t.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                        Text(rupee(t.price), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, modifier = Modifier.padding(top = 2.dp))
                    }
                }
                repeat(4 - thumbs.take(4).size) { Spacer(Modifier.weight(1f)) }
            }
            if (offer != null && s.isOpen) Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Brush.horizontalGradient(listOf(StoreAccentSoft, Color.White))).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = StoreAccent, modifier = Modifier.size(14.dp))
                Text("  $offer", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StoreAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Quick filters above the shop list. */
@Composable
fun ShopFilterRow(selected: Set<ShopFilter>, showFavourites: Boolean, onToggle: (ShopFilter) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("shop_filters"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShopFilter.values().filter { it != ShopFilter.FAVOURITES || showFavourites }.forEach { f ->
            val on = f in selected
            Surface(
                shape = RoundedCornerShape(999.dp), color = if (on) StoreAccentSoft else SurfaceLight,
                border = BorderStroke(1.dp, if (on) StoreAccent else OutlineSoft),
                modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable { onToggle(f) }
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (on) { Icon(Icons.Filled.Check, contentDescription = null, tint = StoreAccent, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
                    Text(f.label, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (on) StoreAccent else TextSecondary)
                }
            }
        }
    }
}

/** Recent searches and what people near you order most, under the search box. */
@Composable
fun SearchSuggestions(recent: List<String>, trending: List<String>, onPick: (String) -> Unit, onClearRecent: () -> Unit) {
    if (recent.isEmpty() && trending.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.testTag("search_suggestions")) {
        if (recent.isNotEmpty()) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recent", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.weight(1f))
            Text("Clear", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StoreAccent, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable(onClick = onClearRecent).padding(4.dp))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            recent.forEach { SuggestionChip(it, Icons.Filled.History) { onPick(it) } }
            trending.filter { t -> recent.none { it.equals(t, true) } }.forEach { SuggestionChip(it, Icons.Filled.LocalFireDepartment) { onPick(it) } }
        }
    }
}

@Composable
private fun SuggestionChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(shape = RoundedCornerShape(999.dp), color = SurfaceVariantLight, modifier = Modifier.clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = TextMuted, modifier = Modifier.size(14.dp))
            Text(" " + text.replaceFirstChar { it.uppercase() }, fontSize = 13.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Shops whose name matches the search, above the products. */
@Composable
fun ShopNameHits(shops: List<StoreListItem>, onOpen: (String) -> Unit) {
    if (shops.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Shops", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = TextSecondary)
        shops.forEach { s ->
            Surface(shape = RoundedCornerShape(14.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onOpen(s.storeId) }.testTag("search_shop_hit")) {
                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    StorePhoto(s.bannerUrl, 44)
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(s.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(s.categoryName + (s.distanceKm?.let { " · ${kmLabel(it)}" } ?: "") + if (s.isOpen) "" else " · Closed", fontSize = 12.sp, color = TextMuted, maxLines = 1)
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
                }
            }
        }
    }
}

/** A horizontal shelf of products ("Buy again", "Under ₹99", "Deals"). */
@Composable
fun QuickItemShelf(title: String, subtitle: String?, items: List<StoreQuickItem>, inCart: (StoreQuickItem) -> Int, onAdd: (StoreQuickItem) -> Unit, onOpenStore: (String) -> Unit, tag: String) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag(tag)) {
        Column {
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = TextMuted)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(items, key = { it.storeId + ":" + it.productId }) { q -> QuickItemTile(q, inCart(q), { onAdd(q) }, { onOpenStore(q.storeId) }) }
        }
    }
}

@Composable
private fun QuickItemTile(item: StoreQuickItem, qty: Int, onAdd: () -> Unit, onOpen: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = Modifier.width(128.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onOpen)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(SurfaceVariantLight)) {
                if (item.imageUrl != null) AsyncImage(item.imageUrl, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Filled.Storefront, null, tint = StoreAccent, modifier = Modifier.align(Alignment.Center))
                if (item.discountPercent > 0) DiscountRibbon(item.discountPercent, Modifier.align(Alignment.TopStart))
                if (item.isOpen) AddPill(qty = qty, onAdd = onAdd, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
            }
            Text(item.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
            if (item.unit != null) Text(item.unit, fontSize = 11.sp, color = TextMuted, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(rupee(item.price), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                if (item.mrp != null && item.mrp > item.price) Text(" " + rupee(item.mrp), fontSize = 11.sp, color = TextMuted, textDecoration = TextDecoration.LineThrough)
            }
            Text(item.storeName + if (item.isOpen) "" else " · Closed", fontSize = 10.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun DiscountRibbon(percent: Int, modifier: Modifier = Modifier) {
    Text("$percent% OFF", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black,
        modifier = modifier.clip(RoundedCornerShape(bottomEnd = 10.dp)).background(StoreAccent).padding(horizontal = 6.dp, vertical = 2.dp))
}

/** "ADD" button on a product photo (shows "2 in cart" style count once added). */
@Composable
internal fun AddPill(qty: Int, onAdd: () -> Unit, modifier: Modifier = Modifier, label: String = "ADD") {
    Surface(
        shape = RoundedCornerShape(10.dp), color = if (qty > 0) StoreAccent else Color.White, border = BorderStroke(1.dp, StoreAccent), shadowElevation = 3.dp,
        modifier = modifier.noTapFeedback().clip(RoundedCornerShape(10.dp)).clickable { onAdd() }.testTag("store_add_pill")
    ) {
        Text(if (qty > 0) "$qty ✓" else label, color = if (qty > 0) Color.White else StoreAccent, fontWeight = FontWeight.Black, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

/** − qty + stepper sitting on a product photo. */
@Composable
internal fun PhotoStepper(qty: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(10.dp), color = StoreAccent, shadowElevation = 3.dp, modifier = modifier.noTapFeedback()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Remove, contentDescription = "Remove one", tint = Color.White, modifier = Modifier.clickable { onChange(-1) }.padding(6.dp).size(16.dp).testTag("store_minus"))
            Text("$qty", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 2.dp))
            Icon(Icons.Filled.Add, contentDescription = "Add one", tint = Color.White, modifier = Modifier.clickable { onChange(1) }.padding(6.dp).size(16.dp).testTag("store_plus"))
        }
    }
}

/** What a product card / sheet can do, from the product and the shop's state. */
internal enum class ProductAction { ADD, CHOOSE, QUOTE, NOTIFY, NONE }

internal fun productAction(p: StoreMenuProduct, canOrder: Boolean): ProductAction = when {
    !p.isAvailable -> ProductAction.NOTIFY
    !canOrder -> ProductAction.NONE
    p.needsQuote -> ProductAction.QUOTE
    p.isCustomizable || p.hasVariants -> ProductAction.CHOOSE
    else -> ProductAction.ADD
}

/** 3-across product card: photo with ADD on its corner, discount ribbon, unit, name (+ Kannada), price and MRP. */
@Composable
fun StoreGridProductCard(
    p: StoreMenuProduct, canOrder: Boolean, quantity: Int, alerted: Boolean,
    onChange: (Int) -> Unit, onChoose: () -> Unit, onQuote: () -> Unit, onNotify: () -> Unit, onOpen: () -> Unit, modifier: Modifier = Modifier
) {
    val action = productAction(p, canOrder)
    Column(modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpen).padding(bottom = 6.dp).testTag("store_menu_product"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(SurfaceVariantLight).border(1.dp, OutlineSoft, RoundedCornerShape(14.dp))) {
            if (p.imageUrl != null) AsyncImage(
                model = p.imageUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                colorFilter = if (p.isAvailable) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            ) else Icon(Icons.Filled.Storefront, contentDescription = null, tint = StoreAccent.copy(alpha = 0.6f), modifier = Modifier.align(Alignment.Center).size(28.dp))
            if (p.discountPercent > 0 && p.isAvailable) DiscountRibbon(p.discountPercent, Modifier.align(Alignment.TopStart))
            val corner = Modifier.align(Alignment.BottomEnd).padding(5.dp)
            when (action) {
                ProductAction.ADD -> if (quantity > 0) PhotoStepper(quantity, onChange, corner) else AddPill(0, { onChange(1) }, corner)
                ProductAction.CHOOSE -> AddPill(quantity, onChoose, corner, label = if (p.hasVariants) "ADD +" else "ADD")
                ProductAction.QUOTE -> AddPill(0, onQuote, corner, label = "QUOTE")
                ProductAction.NOTIFY -> Surface(
                    shape = RoundedCornerShape(10.dp), color = if (alerted) SaveGreen else Color.White, border = BorderStroke(1.dp, if (alerted) SaveGreen else TextMuted),
                    modifier = corner.noTapFeedback().clip(RoundedCornerShape(10.dp)).clickable(onClick = onNotify).testTag("store_notify_me")
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (alerted) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone, contentDescription = null, tint = if (alerted) Color.White else TextSecondary, modifier = Modifier.size(13.dp))
                        Text(if (alerted) " Notified" else " Notify", color = if (alerted) Color.White else TextSecondary, fontWeight = FontWeight.Black, fontSize = 11.sp)
                    }
                }
                ProductAction.NONE -> {}
            }
            if (!p.isAvailable) Text("Out of stock", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xCC374151)).padding(horizontal = 6.dp, vertical = 2.dp))
        }
        Spacer(Modifier.height(2.dp))
        val unitLine = listOfNotNull(p.unit, p.unitPrice?.let { "${rupee(it)}/${p.unitLabel}" }).joinToString(" · ")
        if (unitLine.isNotBlank()) Text(unitLine, fontSize = 10.5.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(p.name, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
        if (p.nameKn != null) Text(p.nameKn, fontSize = 11.sp, color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (p.minOrderQty > 1) Text("Min ${p.minOrderQty}", fontSize = 10.sp, color = TextMuted)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (p.hasVariants) "from ${rupee(p.fromPrice)}" else rupee(p.price), fontSize = 13.5.sp, fontWeight = FontWeight.Black, color = TextPrimary)
            if (!p.hasVariants && p.mrp != null && p.mrp > p.price) Text(" " + rupee(p.mrp), fontSize = 11.sp, color = TextMuted, textDecoration = TextDecoration.LineThrough)
        }
    }
}

/** Big photo, name, Kannada name, brand, unit, description, price and the add buttons; then similar items from the same shop. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailSheet(
    p: StoreMenuProduct, similar: List<StoreMenuProduct>, canOrder: Boolean, qtyOf: (String) -> Int, alerted: (String) -> Boolean,
    onChange: (StoreMenuProduct, Int) -> Unit, onChoose: (StoreMenuProduct) -> Unit, onQuote: (StoreMenuProduct) -> Unit, onNotify: (StoreMenuProduct) -> Unit,
    onOpen: (StoreMenuProduct) -> Unit, onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, modifier = com.example.ui.components.globalTapFeedbackModifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp).testTag("product_detail_sheet"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(20.dp)).background(SurfaceVariantLight)) {
                if (p.imageUrl != null) AsyncImage(p.imageUrl, null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                else Icon(Icons.Filled.Storefront, null, tint = StoreAccent, modifier = Modifier.align(Alignment.Center).size(56.dp))
                if (p.discountPercent > 0) DiscountRibbon(p.discountPercent, Modifier.align(Alignment.TopStart))
            }
            if (p.brand != null) Text(p.brand.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextMuted)
            Text(p.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            if (p.nameKn != null) Text(p.nameKn, fontSize = 14.sp, color = TextSecondary)
            val unitLine = listOfNotNull(p.unit, p.unitPrice?.let { "${rupee(it)}/${p.unitLabel}" }).joinToString(" · ")
            if (unitLine.isNotBlank()) Text(unitLine, fontSize = 13.sp, color = TextMuted)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (p.hasVariants) "from ${rupee(p.fromPrice)}" else rupee(p.price), fontSize = 22.sp, fontWeight = FontWeight.Black)
                if (!p.hasVariants && p.mrp != null && p.mrp > p.price) {
                    Text("  MRP " + rupee(p.mrp), fontSize = 13.sp, color = TextMuted, textDecoration = TextDecoration.LineThrough)
                    Spacer(Modifier.width(8.dp)); StorePill("Save ${rupee(p.mrp - p.price)}", SaveGreen, SaveGreenSoft)
                }
            }
            if (p.description != null) Text(p.description, fontSize = 14.sp, color = TextSecondary, lineHeight = 20.sp)
            if (p.minOrderQty > 1) Text("Minimum order ${p.minOrderQty}", fontSize = 12.sp, color = TextMuted)
            val q = qtyOf(p.id)
            when (productAction(p, canOrder)) {
                ProductAction.ADD -> if (q > 0) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$q in cart", fontWeight = FontWeight.Bold)
                    PhotoStepper(q, { onChange(p, it) })
                } else Button(onClick = { onChange(p, 1) }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = StoreAccent), modifier = Modifier.fillMaxWidth().height(50.dp).noTapFeedback().testTag("sheet_add")) {
                    Text("Add to cart", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }
                ProductAction.CHOOSE -> Button(onClick = { onChoose(p) }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = StoreAccent), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text(if (p.hasVariants) "Choose an option" else "Customise and add", fontWeight = FontWeight.ExtraBold)
                }
                ProductAction.QUOTE -> Button(onClick = { onQuote(p) }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = StoreAccent), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                    Text("Ask the shop for a price", fontWeight = FontWeight.ExtraBold)
                }
                ProductAction.NOTIFY -> OutlinedButton(onClick = { onNotify(p) }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp).noTapFeedback()) {
                    Icon(if (alerted(p.id)) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsNone, null)
                    Text(if (alerted(p.id)) "  We'll tell you when it's back" else "  Notify me when it's back", fontWeight = FontWeight.Bold)
                }
                ProductAction.NONE -> Text("This shop is closed now.", color = TextMuted, fontSize = 13.sp)
            }
            if (similar.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("Similar items", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(similar.take(10), key = { it.id }) { s ->
                        StoreGridProductCard(s, canOrder, qtyOf(s.id), alerted(s.id), { d -> onChange(s, d) }, { onChoose(s) }, { onQuote(s) }, { onNotify(s) }, { onOpen(s) }, Modifier.width(112.dp))
                    }
                }
            }
        }
    }
}

/**
 * Aisle view for a big shop: categories in a rail on the left, the products 3 across on the right, brand chips on top
 * when the category has two or more brands. Opens full screen over the shop page.
 */
@Composable
fun StoreAisleView(
    m: StoreMenu, startCat: String?, canOrder: Boolean, qtyOf: (String) -> Int, alerted: (String) -> Boolean,
    onChange: (StoreMenuProduct, Int) -> Unit, onChoose: (StoreMenuProduct) -> Unit, onQuote: (StoreMenuProduct) -> Unit, onNotify: (StoreMenuProduct) -> Unit,
    onOpen: (StoreMenuProduct) -> Unit, cartBar: @Composable () -> Unit, onDismiss: () -> Unit
) {
    var cat by remember { mutableStateOf(startCat ?: m.categories.firstOrNull()?.first) }
    var brand by remember(cat) { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(color = Color.White, modifier = Modifier.fillMaxSize().testTag("store_aisle_view")) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Column(Modifier.weight(1f)) {
                        Text(m.categories.firstOrNull { it.first == cat }?.second ?: "All items", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, maxLines = 1)
                        Text(m.name, fontSize = 12.sp, color = TextMuted, maxLines = 1)
                    }
                }
                HorizontalDivider(color = OutlineSoft)
                Row(Modifier.weight(1f)) {
                    LazyColumn(Modifier.width(86.dp).fillMaxHeight().background(SurfaceVariantLight).testTag("aisle_rail")) {
                        items(m.categories, key = { it.first }) { (id, name) ->
                            val on = id == cat
                            val photo = m.products.firstOrNull { it.categoryId == id && it.imageUrl != null }?.imageUrl
                            Row(Modifier.fillMaxWidth().background(if (on) Color.White else Color.Transparent).clickable { cat = id }) {
                                Box(Modifier.width(3.dp).height(84.dp).background(if (on) StoreAccent else Color.Transparent))
                                Column(Modifier.weight(1f).padding(vertical = 8.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(Modifier.size(46.dp).clip(CircleShape).background(if (on) StoreAccentSoft else Color.White), contentAlignment = Alignment.Center) {
                                        if (photo != null) AsyncImage(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) else Text(name.take(1), fontWeight = FontWeight.Black, color = StoreAccent)
                                    }
                                    Text(name, fontSize = 10.5.sp, fontWeight = if (on) FontWeight.ExtraBold else FontWeight.Medium, color = if (on) StoreAccent else TextSecondary,
                                        maxLines = 2, textAlign = TextAlign.Center, lineHeight = 12.sp, modifier = Modifier.padding(top = 3.dp))
                                }
                            }
                        }
                    }
                    val inCat = m.products.filter { it.categoryId == cat }
                    val brands = inCat.mapNotNull { it.brand?.trim()?.takeIf { b -> b.isNotEmpty() } }.distinct().sorted()
                    val shown = if (brand == null) inCat else inCat.filter { it.brand?.trim() == brand }
                    Column(Modifier.weight(1f)) {
                        if (brands.size >= 2) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StoreChip("All", brand == null) { brand = null }
                            brands.forEach { b -> StoreChip(b, brand == b) { brand = b } }
                        }
                        if (shown.isEmpty()) StoresEmpty("Nothing here yet", "This shop has not added products in this category.")
                        LazyVerticalGrid(columns = GridCells.Fixed(2), contentPadding = PaddingValues(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            items(shown, key = { it.id }) { p ->
                                StoreGridProductCard(p, canOrder, qtyOf(p.id), alerted(p.id), { d -> onChange(p, d) }, { onChoose(p) }, { onQuote(p) }, { onNotify(p) }, { onOpen(p) })
                            }
                        }
                        cartBar()
                    }
                }
            }
        }
    }
}

/** "Closed now · Opens tomorrow at 7 AM" and, when allowed, "You can still order for Tomorrow, 8 AM - 10 AM". */
@Composable
fun ClosedShopNote(info: StoreOpenInfo, cfg: StoreDeliveryCfg?, modifier: Modifier = Modifier) {
    val opens = opensLabel(info)
    val later = scheduledHint(cfg, info)
    Surface(shape = RoundedCornerShape(16.dp), color = Color(0xFFF3F4F6), border = BorderStroke(1.dp, Color(0xFFE5E7EB)), modifier = modifier.fillMaxWidth().testTag("closed_shop_note")) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Schedule, contentDescription = null, tint = ClosedGrey, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Closed now" + (opens?.let { " · $it" } ?: ""), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = TextPrimary)
                Text(
                    when {
                        later != null -> "You can still order now for $later."
                        info.cityClosed -> "Please check again later."
                        else -> "Add items now and order when the shop opens."
                    },
                    fontSize = 13.sp, color = if (later != null) StoreAccent else TextSecondary, fontWeight = if (later != null) FontWeight.SemiBold else FontWeight.Normal
                )
            }
        }
    }
}

/** "Add ₹40 more for free delivery" with a progress bar; turns green when reached. */
@Composable
fun FreeDeliveryProgress(cartTotal: Double, threshold: Double?, modifier: Modifier = Modifier) {
    if (threshold == null || threshold <= 0 || cartTotal <= 0) return
    val left = freeDeliveryLeft(cartTotal, threshold)
    val progress by animateFloatAsState((cartTotal / threshold).toFloat().coerceIn(0f, 1f), label = "free_delivery_progress")
    Surface(shape = RoundedCornerShape(14.dp), color = if (left == null) SaveGreenSoft else StoreAccentSoft, modifier = modifier.fillMaxWidth().animateContentSize().testTag("free_delivery_progress")) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (left == null) Icons.Filled.CheckCircle else Icons.Filled.TwoWheeler, contentDescription = null, tint = if (left == null) SaveGreen else StoreAccent, modifier = Modifier.size(18.dp))
                Text(
                    if (left == null) "  You get free delivery on this order" else "  Add ${rupee(Math.ceil(left))} more for free delivery",
                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (left == null) SaveGreen else StoreAccent
                )
            }
            LinearProgressIndicator(progress = { progress }, color = if (left == null) SaveGreen else StoreAccent, trackColor = Color.White, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)))
        }
    }
}

/** The city's live offer as a strip; a tap copies the code. */
@Composable
fun StoreOfferStrip(headline: String, code: String?, modifier: Modifier = Modifier) {
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val ctx = LocalContext.current
    Surface(
        shape = RoundedCornerShape(14.dp), color = Color.Transparent,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(enabled = code != null) {
            clip.setText(androidx.compose.ui.text.AnnotatedString(code!!))
            StoreFeedback.saved()
            android.widget.Toast.makeText(ctx, "Code $code copied", android.widget.Toast.LENGTH_SHORT).show()
        }.testTag("store_offer_strip")
    ) {
        Row(Modifier.background(Brush.horizontalGradient(listOf(StoreAccent, Color(0xFF8B5CF6)))).padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(headline, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (code != null) Text("Use code $code at checkout · tap to copy", color = Color.White.copy(alpha = 0.88f), fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

/** Mic button for voice search: Kannada, Hindi or English, using the phone's own speech typing (no extra permission). */
@Composable
fun rememberVoiceSearch(onResult: (String) -> Unit): (String) -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        if (!text.isNullOrBlank()) onResult(text)
    }
    return { lang ->
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say what you want to buy")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try { launcher.launch(intent) } catch (e: Exception) {
            StoreFeedback.error()
            android.widget.Toast.makeText(ctx, "Voice search is not available on this phone", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
}

/** Language picker for voice search (Kannada first). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceLanguageSheet(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, modifier = com.example.ui.components.globalTapFeedbackModifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp).testTag("voice_language_sheet"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Search by voice", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            Text("Choose the language you will speak in", fontSize = 13.sp, color = TextMuted)
            listOf("kn-IN" to "ಕನ್ನಡ  Kannada", "hi-IN" to "हिंदी  Hindi", "en-IN" to "English").forEach { (code, label) ->
                Surface(shape = RoundedCornerShape(14.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(code) }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Mic, contentDescription = null, tint = StoreAccent)
                        Text("  $label", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}

/** "If an item is not available" choice on the checkout of a shop order. */
@Composable
fun MissingItemChoiceCard(choice: MissingItemChoice, onChange: (MissingItemChoice) -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(16.dp), color = SurfaceLight, border = BorderStroke(1.dp, OutlineSoft), modifier = modifier.fillMaxWidth().testTag("missing_item_choice")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("If an item is not available", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            Text("Local shops sometimes run out. Tell the shop what to do.", fontSize = 12.sp, color = TextMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MissingItemChoice.values().forEach { c ->
                    val on = c == choice
                    Surface(
                        shape = RoundedCornerShape(12.dp), color = if (on) StoreAccentSoft else SurfaceLight, border = BorderStroke(if (on) 1.5.dp else 1.dp, if (on) StoreAccent else OutlineSoft),
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { onChange(c) }
                    ) {
                        Column(Modifier.padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(when (c) { MissingItemChoice.CALL -> Icons.Filled.Call; MissingItemChoice.SIMILAR -> Icons.Filled.SwapHoriz; MissingItemChoice.REMOVE -> Icons.Filled.RemoveShoppingCart },
                                contentDescription = null, tint = if (on) StoreAccent else TextSecondary, modifier = Modifier.size(20.dp))
                            Text(c.label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (on) StoreAccent else TextSecondary, textAlign = TextAlign.Center, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
